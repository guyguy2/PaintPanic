package com.happypuppy.paintpanic.sim

import kotlin.math.abs

/**
 * Pure-Kotlin wall painting, Paint Roller 2x coverage, Clear Varnish,
 * Dry Brush + Paint Vat refilling, room completion bonuses, and Dark House sonar.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
object PaintingSystem {

    fun stepPainting(
        dt: Float,
        house: HouseSpec,
        player: PlayerState,
        panels: MutableList<WallPanelState>,
        completedRooms: MutableSet<Int>,
        input: InputSnapshot,
        sonarTimer: Float,
        events: MutableList<GameEvent>,
        onScore: (Int) -> Unit,
    ): Float {
        // Paint Vat refill check (walking over vat or pressing USE near vat)
        if (house.twist.usesDryBrush && player.grounded && player.onLadderId < 0 && !player.fallingShaft) {
            for (vat in house.paintVats) {
                if (vat.floorIndex == player.floorIndex && abs(player.x - vat.x) <= 24f) {
                    if (player.brushCharges < PaintWorld.MAX_DRY_CHARGES) {
                        player.brushCharges = PaintWorld.MAX_DRY_CHARGES
                        events.add(GameEvent.VatRefilled(vat.x, house.floors[vat.floorIndex].y))
                    } else if (input.usePressed) {
                        events.add(GameEvent.VatRefilled(vat.x, house.floors[vat.floorIndex].y))
                    }
                }
            }
        }

        var nextSonarTimer = (sonarTimer - dt).coerceAtLeast(0f)

        // Coating panels while moving horizontally along a floor
        val canPaint = player.grounded &&
            player.onLadderId < 0 &&
            player.onElevatorId < 0 &&
            !player.fallingShaft &&
            player.stunTimer <= 0f &&
            abs(player.vx) > 20f

        if (canPaint) {
            val floorY = house.floors[player.floorIndex].y
            val reachHalf = if (player.rollerTimer > 0f) 46f else 18f
            val targetState = if (house.twist.usesClearVarnish) PanelState.VARNISHED else PanelState.PAINTED

            for (panel in panels) {
                if (panel.def.floorIndex != player.floorIndex) continue
                val panelCenter = panel.def.x + panel.def.width * 0.5f
                if (abs(player.x - panelCenter) <= panel.def.width * 0.5f + reachHalf) {
                    if (!panel.isCleanlyCoated) {
                        if (house.twist.usesDryBrush && player.brushCharges <= 0) {
                            if (player.dryScrapeCooldown <= 0f) {
                                events.add(GameEvent.BrushDryScrape)
                                player.dryScrapeCooldown = 0.25f
                            }
                            break
                        }
                        panel.state = targetState
                        if (house.twist.usesDryBrush) {
                            player.brushCharges = (player.brushCharges - 1).coerceAtLeast(0)
                        }
                        player.paintFlashTimer = 0.22f
                        onScore(PaintWorld.PANEL_SCORE)
                        events.add(
                            GameEvent.PanelCoated(
                                x = panelCenter,
                                y = floorY + house.panelHeight * 0.5f,
                                colorHex = panel.def.coatColorHex,
                                wideRoller = player.rollerTimer > 0f,
                            )
                        )
                        checkRoomCompletion(panel.def.roomId, floorY, house.panelHeight, panels, completedRooms, events, onScore)
                    }
                }
            }
        }

        // Dark House periodic sonar ping near current panel
        if (house.twist.isDarkHouse && nextSonarTimer <= 0f && !player.fallingShaft) {
            var nearest: WallPanelState? = null
            var bestDist = Float.MAX_VALUE
            for (i in panels.indices) {
                val p = panels[i]
                if (p.def.floorIndex == player.floorIndex) {
                    val dist = abs(player.x - (p.def.x + p.def.width * 0.5f))
                    if (dist < bestDist) {
                        bestDist = dist
                        nearest = p
                    }
                }
            }
            if (nearest != null) {
                val fy = house.floors[player.floorIndex].y
                events.add(
                    GameEvent.DarkWallSonar(
                        x = nearest.def.x + nearest.def.width * 0.5f,
                        y = fy + house.panelHeight * 0.5f,
                        panelState = nearest.state,
                    )
                )
            }
            nextSonarTimer = 1.05f
        }

        return nextSonarTimer
    }

    private fun checkRoomCompletion(
        roomId: Int,
        floorY: Float,
        panelHeight: Float,
        panels: List<WallPanelState>,
        completedRooms: MutableSet<Int>,
        events: MutableList<GameEvent>,
        onScore: (Int) -> Unit,
    ) {
        if (roomId in completedRooms) return
        var roomCount = 0
        var sumX = 0f
        for (i in panels.indices) {
            val p = panels[i]
            if (p.def.roomId == roomId) {
                if (!p.isCleanlyCoated) return
                roomCount++
                sumX += p.def.x + p.def.width * 0.5f
            }
        }
        if (roomCount > 0) {
            completedRooms.add(roomId)
            val avgX = sumX / roomCount.toFloat()
            onScore(PaintWorld.ROOM_BONUS_SCORE)
            events.add(
                GameEvent.RoomCompleted(
                    roomId = roomId,
                    x = avgX,
                    y = floorY + panelHeight * 0.65f,
                    bonus = PaintWorld.ROOM_BONUS_SCORE,
                )
            )
        }
    }

    fun isHouseComplete(panels: List<WallPanelState>): Boolean {
        if (panels.isEmpty()) return false
        for (i in panels.indices) {
            if (!panels[i].isCleanlyCoated) return false
        }
        return true
    }

    fun coatedCount(panels: List<WallPanelState>): Int {
        var count = 0
        for (i in panels.indices) {
            if (panels[i].isCleanlyCoated) count++
        }
        return count
    }
}
