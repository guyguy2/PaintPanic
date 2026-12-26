package com.happypuppy.paintpanic.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.paintpanic.sim.CrewMember
import com.happypuppy.paintpanic.sim.EnemyKind
import com.happypuppy.paintpanic.sim.GameEvent
import com.happypuppy.paintpanic.sim.HouseSpec
import com.happypuppy.paintpanic.sim.PaintEngine
import com.happypuppy.paintpanic.sim.PaintWorld
import com.happypuppy.paintpanic.sim.PanelState
import com.happypuppy.paintpanic.sim.PickupKind
import com.happypuppy.paintpanic.sim.PlayerAnim
import com.happypuppy.paintpanic.sim.Ruleset
import com.happypuppy.paintpanic.sim.SteamPipePhase
import com.happypuppy.paintpanic.ui.GameUiPrimitives
import com.happypuppy.paintpanic.ui.PaintTypography
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cutaway multi-story house, wall coats, varnish sheen, Dark House headlamp + sonar,
 * hazards, pickups, enemies, Pip crew tinting, and pooled FX.
 * Zero per-frame heap allocations.
 */
class HouseAndEntityRenderer(private val sprites: PaintSprites) {

    private class FxItem(
        var active: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var age: Float = 0f,
        var maxAge: Float = 0.4f,
        var kind: Int = 0, // 0=splash, 1=steam, 2=sparkle, 3=sonar
        var colorHex: Int = 0x22D3EE,
    )

    private class ScorePopup(
        var active: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var age: Float = 0f,
        var text: String = "",
        var color: Color = Color.WHITE,
    )

    private val fxPool = Array(48) { FxItem() }
    private val popupPool = Array(16) { ScorePopup() }

    private val scratchColor = Color()
    private val crewTint = Color()
    private val layout = GlyphLayout()

    private val exteriorBrickColor = Color(0.24f, 0.16f, 0.15f, 1f)
    private val roofColor = Color(0.32f, 0.14f, 0.16f, 1f)
    private val roofTrimColor = Color(0.85f, 0.72f, 0.48f, 1f)
    private val unpaintedColor = Color(0.84f, 0.78f, 0.69f, 1f)
    private val unpaintedBorder = Color(0.68f, 0.61f, 0.52f, 1f)
    private val floorTimberColor = Color(0.38f, 0.24f, 0.14f, 1f)
    private val floorHighlightColor = Color(0.55f, 0.37f, 0.22f, 1f)
    private val shaftBgColor = Color(0.06f, 0.09f, 0.15f, 0.92f)
    private val cableColor = Color(0.45f, 0.55f, 0.68f, 0.75f)
    private val beaconWarnColor = Color(0.96f, 0.62f, 0.04f, 0.72f)
    private val varnishSheenColor = Color(0.85f, 0.97f, 1f, 0.18f)
    private val paintSheenColor = Color(1f, 1f, 1f, 0.12f)
    private val varnishDiagColor = Color(1f, 1f, 1f, 0.25f)
    private val headlampHaloColor = Color(0.98f, 0.90f, 0.65f, 0.11f)
    private val rollerAuraColor = Color(0.96f, 0.75f, 0.14f, 0.32f)
    private val leverGlowColor = Color(0.20f, 0.83f, 0.60f, 0.55f)
    private val darkArcadeShroud = Color(0.025f, 0.035f, 0.075f, 0.88f)
    private val darkClassicShroud = Color(0.015f, 0.02f, 0.045f, 0.94f)
    private val sonarRingColor = Color(0.13f, 0.83f, 0.93f, 0.75f)
    private val popupSuccessColor = Color.valueOf("34D399")
    private val popupPrimaryColor = Color.valueOf("22D3EE")
    private val popupWarnColor = Color.valueOf("F59E0B")
    private val popupDangerColor = Color.valueOf("FB7185")

    private var fxCursor = 0
    private var popupCursor = 0
    private var pulseClock = 0f

    fun resetFx() {
        for (item in fxPool) item.active = false
        for (pop in popupPool) pop.active = false
    }

    fun consumeEvents(events: List<GameEvent>, reducedMotion: Boolean) {
        for (ev in events) {
            when (ev) {
                is GameEvent.PanelCoated -> {
                    if (!reducedMotion) {
                        spawnFx(ev.x, ev.y, 0f, 22f, 0.32f, 0, ev.colorHex)
                    }
                }
                is GameEvent.RoomCompleted -> {
                    spawnPopup(ev.x, ev.y, "+${ev.bonus} ROOM!", popupSuccessColor)
                    if (!reducedMotion) {
                        spawnFx(ev.x - 14f, ev.y, -18f, 35f, 0.45f, 2, 0xFBBF24)
                        spawnFx(ev.x + 14f, ev.y, 18f, 35f, 0.45f, 2, 0xFBBF24)
                    }
                }
                is GameEvent.DarkWallSonar -> {
                    val col = if (ev.panelState == PanelState.UNPAINTED || ev.panelState == PanelState.SMUDGED) {
                        0x22D3EE
                    } else {
                        0x34D399
                    }
                    spawnFx(ev.x, ev.y, 0f, 0f, 0.75f, 3, col)
                }
                is GameEvent.VatRefilled -> {
                    spawnPopup(ev.x, ev.y + 38f, "REFILL 8/8", popupPrimaryColor)
                }
                is GameEvent.RollerPickedUp -> {
                    spawnPopup(ev.x, ev.y + 34f, "2X ROLLER!", popupWarnColor)
                }
                is GameEvent.CandyCanePickedUp -> {
                    spawnPopup(ev.x, ev.y + 34f, "CANE READY", popupSuccessColor)
                }
                is GameEvent.BetsyPacified -> {
                    spawnPopup(ev.x, ev.y + 42f, "+${ev.score} SWEET!", popupSuccessColor)
                }
                is GameEvent.BossTrapped -> {
                    spawnPopup(ev.x, ev.y + 48f, "+${ev.score} MIXED!", popupPrimaryColor)
                }
                is GameEvent.SteamTrip -> {
                    spawnPopup(ev.x, ev.y + 36f, "STEAM TRIP!", popupDangerColor)
                }
                is GameEvent.HandprintSlap -> {
                    spawnPopup(ev.x, ev.y + 20f, "SMUDGE!", popupWarnColor)
                }
                else -> Unit
            }
        }
    }

    fun stepFx(dt: Float, engine: PaintEngine) {
        pulseClock += dt
        for (fx in fxPool) {
            if (!fx.active) continue
            fx.age += dt
            fx.x += fx.vx * dt
            fx.y += fx.vy * dt
            if (fx.age >= fx.maxAge) fx.active = false
        }
        for (pop in popupPool) {
            if (!pop.active) continue
            pop.age += dt
            pop.y += 28f * dt
            if (pop.age >= 0.95f) pop.active = false
        }
        // Periodic ambient steam puffs for active pipes
        for (pipe in engine.pipes) {
            if (pipe.phase == SteamPipePhase.ACTIVE && ((pulseClock * 12f).toInt() % 3 == 0)) {
                val fy = engine.house.floors[pipe.def.floorIndex].y
                spawnFx(pipe.def.x, fy + 26f, pipe.def.side * 8f, 65f, 0.35f, 1, 0xFFFFFF)
            }
        }
    }

    fun draw(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        engine: PaintEngine,
        font: BitmapFont,
    ) {
        val house = engine.house
        val baseFloor = house.floors[0]
        val houseLeft = baseFloor.leftX - 8f
        val houseRight = baseFloor.rightX + 8f
        val houseWidth = houseRight - houseLeft
        val topFloor = house.floors.last()
        val ceilingY = topFloor.y + house.panelHeight + 14f

        // 1. Cutaway House Frame, Wall Panels, Shafts & Floor Beams (ShapeRenderer)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Outer building shell & pitched roof
        shapes.color = exteriorBrickColor
        shapes.rect(houseLeft, baseFloor.y - 8f, houseWidth, ceilingY - baseFloor.y + 10f)

        val roofPeakY = (ceilingY + 34f).coerceAtMost(PaintWorld.STAGE_TOP)
        shapes.color = roofColor
        shapes.triangle(
            houseLeft - 14f, ceilingY,
            houseRight + 14f, ceilingY,
            (houseLeft + houseRight) * 0.5f, roofPeakY,
        )
        shapes.color = roofTrimColor
        shapes.rect(houseLeft - 14f, ceilingY - 4f, houseWidth + 28f, 6f)

        // Wall Panels
        for (panel in engine.panels) {
            val fy = house.floors[panel.def.floorIndex].y
            val ph = house.panelHeight
            when (panel.state) {
                PanelState.UNPAINTED -> {
                    shapes.color = unpaintedBorder
                    shapes.rect(panel.def.x, fy, panel.def.width, ph)
                    shapes.color = unpaintedColor
                    shapes.rect(panel.def.x + 1.5f, fy + 2f, panel.def.width - 3f, ph - 4f)
                }
                PanelState.PAINTED -> {
                    setColorHex(scratchColor, panel.def.coatColorHex, 1f)
                    shapes.color = scratchColor
                    shapes.rect(panel.def.x, fy, panel.def.width, ph)
                    // Subtle vertical brush sheen
                    shapes.color = paintSheenColor
                    shapes.rect(panel.def.x + 3f, fy + 4f, (panel.def.width - 6f) * 0.35f, ph - 8f)
                }
                PanelState.VARNISHED -> {
                    shapes.color = unpaintedColor
                    shapes.rect(panel.def.x, fy, panel.def.width, ph)
                    if (engine.ruleset == Ruleset.ARCADE_16BIT) {
                        shapes.color = varnishSheenColor
                        shapes.rect(panel.def.x + 2f, fy + 3f, panel.def.width - 4f, ph - 6f)
                        shapes.color = varnishDiagColor
                        shapes.rectLine(
                            panel.def.x + 4f, fy + 6f,
                            panel.def.x + panel.def.width - 4f, fy + ph - 6f,
                            2.5f,
                        )
                    }
                }
                PanelState.SMUDGED -> {
                    if (house.twist.usesClearVarnish) {
                        shapes.color = unpaintedColor
                    } else {
                        setColorHex(scratchColor, panel.def.coatColorHex, 1f)
                        shapes.color = scratchColor
                    }
                    shapes.rect(panel.def.x, fy, panel.def.width, ph)
                }
            }
        }

        // Elevator Shafts & Threshold Beacons
        for (cab in engine.cabs) {
            val sx = cab.def.x - cab.def.width * 0.45f
            val sw = cab.def.width * 0.90f
            val minY = house.floors[cab.def.minFloor].y
            val maxY = house.floors[cab.def.maxFloor].y + house.panelHeight
            shapes.color = shaftBgColor
            shapes.rect(sx, minY, sw, maxY - minY)
            shapes.color = cableColor
            shapes.rect(cab.def.x - 1.5f, minY, 3f, maxY - minY)

            if (engine.ruleset == Ruleset.ARCADE_16BIT) {
                val pulse = 0.45f + 0.35f * sin(pulseClock * 5f)
                beaconWarnColor.a = pulse
                for (f in 1 until house.floors.size) {
                    val fy = house.floors[f].y
                    if (abs(cab.y - fy) > 16f) {
                        shapes.color = beaconWarnColor
                        shapes.rect(sx - 2f, fy, 4f, 10f)
                        shapes.rect(sx + sw - 2f, fy, 4f, 10f)
                    }
                }
            }
        }

        // Floor Beams (broken cleanly across upper-floor elevator shafts)
        for (floor in house.floors) {
            drawFloorBeamSegments(shapes, house, floor.floorIndex, floor.y, floor.leftX, floor.rightX)
        }

        // Interactive lever glow / Roller aura
        for (mixer in engine.mixers) {
            val fy = house.floors[mixer.def.floorIndex].y
            if (!mixer.isSpinning && engine.player.floorIndex == mixer.def.floorIndex &&
                abs(engine.player.x - mixer.def.leverX) <= 52f
            ) {
                shapes.color = leverGlowColor
                shapes.circle(mixer.def.leverX, fy + 22f, 18f, 20)
            }
        }
        if (engine.player.rollerTimer > 0f) {
            shapes.color = rollerAuraColor
            shapes.circle(engine.player.x, engine.player.y + 26f, 26f, 20)
        }

        shapes.end()

        // 2. Architectural Props, Sprites, Characters & Pooled Sprite FX (SpriteBatch)
        batch.begin()

        // Windows & Doors
        for ((fIdx, wx) in house.windowPositions) {
            val fy = house.floors[fIdx].y
            batch.draw(sprites.windowFrame, wx - 22f, fy + 16f, 44f, 42f)
        }
        for ((fIdx, dx) in house.doorPositions) {
            val fy = house.floors[fIdx].y
            batch.draw(sprites.doorFrame, dx - 17f, fy, 34f, 52f)
        }

        // Handprint Smudge Decals
        for (panel in engine.panels) {
            if (panel.state == PanelState.SMUDGED) {
                val fy = house.floors[panel.def.floorIndex].y
                val tex = if (panel.def.id % 2 == 0) sprites.handprint1 else sprites.handprint2
                batch.draw(
                    tex,
                    panel.def.x + panel.def.width * 0.5f - 13f,
                    fy + house.panelHeight * 0.45f - 13f,
                    26f,
                    26f,
                )
            }
        }

        // Ladders tiled cleanly across floors
        for (ladder in house.ladders) {
            val bY = house.floors[ladder.bottomFloor].y
            val tY = house.floors[ladder.topFloor].y
            var curY = bY
            val segH = 38f
            while (curY < tY - 4f) {
                val drawH = minOf(segH, tY - curY)
                batch.draw(sprites.ladderSeg, ladder.x - 14f, curY, 28f, drawH)
                curY += segH - 2f
            }
        }

        // Elevator Cabs
        for (cab in engine.cabs) {
            batch.draw(sprites.elevatorCab, cab.def.x - 24f, cab.y, 48f, 58f)
        }

        // Steam Pipes
        for (pipe in engine.pipes) {
            val fy = house.floors[pipe.def.floorIndex].y
            val tex = if (pipe.phase == SteamPipePhase.IDLE) sprites.steamPipeIdle else sprites.steamPipeHiss
            drawFlipped(batch, tex, pipe.def.x, fy, 32f, 38f, flipX = pipe.def.side < 0)
        }

        // Paint Vats
        for (vat in house.paintVats) {
            val fy = house.floors[vat.floorIndex].y
            batch.draw(sprites.paintVat, vat.x - 19f, fy, 38f, 44f)
        }

        // Paint Mixers
        for (mixer in engine.mixers) {
            val fy = house.floors[mixer.def.floorIndex].y
            val tex = if (mixer.isSpinning) {
                if ((pulseClock * 12f).toInt() % 2 == 0) sprites.mixerSpin1 else sprites.mixerSpin2
            } else {
                sprites.mixerIdle
            }
            batch.draw(tex, mixer.def.x - 30f, fy, 60f, 60f)
        }

        // Pickups
        for (p in engine.pickups) {
            val bob = sin(p.age * 4f) * 3.5f
            val tex = if (p.kind == PickupKind.PAINT_ROLLER) sprites.pickupRoller else sprites.pickupCane
            batch.draw(tex, p.x - 17f, p.y + 8f + bob, 34f, 34f)
        }

        // Enemies
        for (enemy in engine.enemies) {
            drawEnemy(batch, enemy)
        }

        // Pip the Painter
        drawPlayer(batch, engine.player, engine.selectedCrew)

        // Pooled Sprite FX
        for (fx in fxPool) {
            if (!fx.active) continue
            val u = 1f - (fx.age / fx.maxAge).coerceIn(0f, 1f)
            when (fx.kind) {
                0 -> {
                    val tex = if (fx.colorHex % 2 == 0) sprites.splash1 else sprites.splash2
                    batch.setColor(1f, 1f, 1f, u)
                    batch.draw(tex, fx.x - 14f, fx.y - 14f, 28f, 28f)
                }
                1 -> {
                    batch.setColor(1f, 1f, 1f, u * 0.85f)
                    batch.draw(sprites.steamPuff, fx.x - 16f, fx.y - 10f, 32f, 24f)
                }
                2 -> {
                    batch.setColor(1f, 1f, 1f, u)
                    batch.draw(sprites.sparkleStar, fx.x - 12f, fx.y - 12f, 24f, 24f)
                }
            }
        }
        batch.color = Color.WHITE
        batch.end()

        // 3. Dark House Headlamp / Blackout + Sonar Rings (ShapeRenderer)
        if (house.twist.isDarkHouse || fxPool.any { it.active && it.kind == 3 }) {
            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            if (house.twist.isDarkHouse) {
                drawDarkHouseOverlay(shapes, engine)
            }
            for (fx in fxPool) {
                if (fx.active && fx.kind == 3) {
                    val u = (fx.age / fx.maxAge).coerceIn(0f, 1f)
                    val radius = 10f + u * 54f
                    setColorHex(sonarRingColor, fx.colorHex, (1f - u) * 0.72f)
                    shapes.color = sonarRingColor
                    // Crisp ring approximation via 4 arc arcs
                    val segs = 20
                    for (i in 0 until segs) {
                        val a0 = (i / segs.toFloat()) * 6.28318f
                        val a1 = ((i + 1) / segs.toFloat()) * 6.28318f
                        shapes.rectLine(
                            fx.x + cos(a0) * radius, fx.y + sin(a0) * radius,
                            fx.x + cos(a1) * radius, fx.y + sin(a1) * radius,
                            2.5f,
                        )
                    }
                }
            }
            shapes.end()
        }

        // 4. Floating Score Popups (SpriteBatch)
        if (popupPool.any { it.active }) {
            batch.begin()
            for (pop in popupPool) {
                if (!pop.active) continue
                val alpha = (1f - pop.age / 0.95f).coerceIn(0f, 1f)
                scratchColor.set(pop.color.r, pop.color.g, pop.color.b, alpha)
                GameUiPrimitives.drawCenteredText(
                    batch, font, layout, pop.text, pop.x, pop.y, scale = PaintTypography.WORLD_POPUP, color = scratchColor
                )
            }
            batch.end()
        }
    }

    private fun drawFloorBeamSegments(
        shapes: ShapeRenderer,
        house: HouseSpec,
        floorIndex: Int,
        y: Float,
        leftX: Float,
        rightX: Float,
    ) {
        if (floorIndex == 0 || house.elevators.isEmpty()) {
            shapes.color = floorTimberColor
            shapes.rect(leftX, y - 9f, rightX - leftX, 9f)
            shapes.color = floorHighlightColor
            shapes.rect(leftX, y - 2f, rightX - leftX, 2f)
            return
        }
        var cur = leftX
        val elevators = house.elevators
        for (i in elevators.indices) {
            val shaft = elevators[i]
            val gapL = (shaft.x - shaft.width * 0.45f).coerceIn(leftX, rightX)
            val gapR = (shaft.x + shaft.width * 0.45f).coerceIn(leftX, rightX)
            if (gapL > cur) {
                shapes.color = floorTimberColor
                shapes.rect(cur, y - 9f, gapL - cur, 9f)
                shapes.color = floorHighlightColor
                shapes.rect(cur, y - 2f, gapL - cur, 2f)
            }
            cur = maxOf(cur, gapR)
        }
        if (rightX > cur) {
            shapes.color = floorTimberColor
            shapes.rect(cur, y - 9f, rightX - cur, 9f)
            shapes.color = floorHighlightColor
            shapes.rect(cur, y - 2f, rightX - cur, 2f)
        }
    }

    private fun drawEnemy(batch: SpriteBatch, enemy: com.happypuppy.paintpanic.sim.EnemyState) {
        val frame = (enemy.animTime * 7f).toInt() % 2
        val flip = enemy.dir < 0
        when (enemy.kind) {
            EnemyKind.ZIPPY_PINT -> {
                val tex = if (frame == 0) sprites.zippyPint1 else sprites.zippyPint2
                drawFlipped(batch, tex, enemy.x, enemy.y, 44f, 36f, flip)
            }
            EnemyKind.SNATCH_BUCKET -> {
                val tex = if (frame == 0) sprites.snatchBucket1 else sprites.snatchBucket2
                drawFlipped(batch, tex, enemy.x, enemy.y, 42f, 44f, flip)
            }
            EnemyKind.BETSY_IMP -> {
                if (enemy.pacifiedTimer > 0f) {
                    drawFlipped(batch, sprites.betsyPacified, enemy.x, enemy.y, 42f, 46f, flip)
                    val sx = enemy.x + cos(pulseClock * 4f) * 18f
                    val sy = enemy.y + 44f + sin(pulseClock * 4f) * 6f
                    batch.draw(sprites.sparkleStar, sx - 8f, sy - 8f, 16f, 16f)
                } else {
                    val tex = if (frame == 0) sprites.betsyWalk1 else sprites.betsyWalk2
                    drawFlipped(batch, tex, enemy.x, enemy.y, 42f, 48f, flip)
                }
            }
            EnemyKind.BUCKET_BOSS -> {
                if (enemy.trappedTimer > 0f) {
                    batch.draw(sprites.bucketBossTrapped, enemy.x - 24f, enemy.y + 12f, 48f, 48f)
                } else {
                    val tex = if (frame == 0) sprites.bucketBoss1 else sprites.bucketBoss2
                    drawFlipped(batch, tex, enemy.x, enemy.y, 52f, 56f, flip)
                }
            }
        }
    }

    private fun drawPlayer(
        batch: SpriteBatch,
        player: com.happypuppy.paintpanic.sim.PlayerState,
        crew: CrewMember,
    ) {
        val frame = (player.animTime * 9f).toInt() % 2
        val tex = when (player.anim) {
            PlayerAnim.IDLE -> sprites.pipIdle
            PlayerAnim.WALK -> if (frame == 0) sprites.pipWalk1 else sprites.pipWalk2
            PlayerAnim.CLIMB -> if (frame == 0) sprites.pipClimb1 else sprites.pipClimb2
            PlayerAnim.JUMP, PlayerAnim.FALLING -> sprites.pipJump
            PlayerAnim.PAINT -> sprites.pipPaint
            PlayerAnim.STUN -> sprites.pipStun
        }

        val w = tex.width * (56f / tex.height.toFloat())
        val h = 56f
        val blinkOff = player.invulnTimer > 0f && ((pulseClock * 16f).toInt() % 2 == 0)
        val alpha = if (blinkOff) 0.45f else 1f
        if (crew == CrewMember.PIP) {
            crewTint.set(1f, 1f, 1f, alpha)
        } else {
            // Subtle crew colorway tint over Pip sprite
            setColorHex(crewTint, crew.overallColorHex, alpha)
            crewTint.lerp(Color.WHITE, 0.45f)
            crewTint.a = alpha
        }
        batch.color = crewTint
        val drawX = player.x - w * 0.5f
        if (player.facing < 0 && player.anim != PlayerAnim.CLIMB) {
            batch.draw(tex, drawX + w, player.y, -w, h)
        } else {
            batch.draw(tex, drawX, player.y, w, h)
        }
        batch.color = Color.WHITE

        if (player.hasPeppermintCane) {
            batch.draw(sprites.pickupCane, player.x + 12f, player.y + 38f, 20f, 22f)
        }
    }

    private fun drawDarkHouseOverlay(shapes: ShapeRenderer, engine: PaintEngine) {
        val sx = PaintWorld.STAGE_X
        val sy = PaintWorld.STAGE_Y
        val sw = PaintWorld.STAGE_W
        val sh = PaintWorld.STAGE_H

        if (engine.ruleset == Ruleset.CLASSIC_1983) {
            shapes.color = darkClassicShroud
            shapes.rect(sx, sy, sw, sh)
            return
        }

        // ARCADE 16-BIT: 4-quad cutout headlamp around Pip + octagonal corner bevel + soft warm halo
        val lx = engine.player.x
        val ly = engine.player.y + 28f
        val holeR = 92f
        val hl = (lx - holeR).coerceIn(sx, sx + sw)
        val hr = (lx + holeR).coerceIn(sx, sx + sw)
        val hb = (ly - holeR).coerceIn(sy, sy + sh)
        val ht = (ly + holeR).coerceIn(sy, sy + sh)

        shapes.color = darkArcadeShroud
        if (ht < sy + sh) shapes.rect(sx, ht, sw, (sy + sh) - ht)
        if (hb > sy) shapes.rect(sx, sy, sw, hb - sy)
        if (hl > sx) shapes.rect(sx, hb, hl - sx, ht - hb)
        if (hr < sx + sw) shapes.rect(hr, hb, (sx + sw) - hr, ht - hb)

        // Bevel the 4 corners of the headlamp window into an octagonal beam
        val bev = (minOf(hr - hl, ht - hb) * 0.30f).coerceAtLeast(0f)
        if (bev > 2f) {
            shapes.triangle(hl, ht, hl + bev, ht, hl, ht - bev)
            shapes.triangle(hr, ht, hr - bev, ht, hr, ht - bev)
            shapes.triangle(hl, hb, hl + bev, hb, hl, hb + bev)
            shapes.triangle(hr, hb, hr - bev, hb, hr, hb + bev)
        }

        // Soft warm tint inside headlamp beam
        shapes.color = headlampHaloColor
        shapes.circle(lx, ly, holeR * 0.85f, 24)
    }

    private fun drawFlipped(
        batch: SpriteBatch,
        tex: Texture,
        centerX: Float,
        bottomY: Float,
        drawW: Float,
        drawH: Float,
        flipX: Boolean,
    ) {
        val x = centerX - drawW * 0.5f
        if (flipX) {
            batch.draw(tex, x + drawW, bottomY, -drawW, drawH)
        } else {
            batch.draw(tex, x, bottomY, drawW, drawH)
        }
    }

    private fun spawnFx(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        maxAge: Float,
        kind: Int,
        colorHex: Int,
    ) {
        val slot = fxPool[fxCursor]
        fxCursor = (fxCursor + 1) % fxPool.size
        slot.active = true
        slot.x = x
        slot.y = y
        slot.vx = vx
        slot.vy = vy
        slot.age = 0f
        slot.maxAge = maxAge
        slot.kind = kind
        slot.colorHex = colorHex
    }

    private fun spawnPopup(x: Float, y: Float, text: String, color: Color) {
        val slot = popupPool[popupCursor]
        popupCursor = (popupCursor + 1) % popupPool.size
        slot.active = true
        slot.x = x
        slot.y = y
        slot.age = 0f
        slot.text = text
        slot.color = color
    }

    private fun setColorHex(out: Color, hex: Int, alpha: Float) {
        out.set(
            ((hex ushr 16) and 0xFF) / 255f,
            ((hex ushr 8) and 0xFF) / 255f,
            (hex and 0xFF) / 255f,
            alpha,
        )
    }
}
