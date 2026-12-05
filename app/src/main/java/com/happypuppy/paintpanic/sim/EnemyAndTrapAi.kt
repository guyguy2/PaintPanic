package com.happypuppy.paintpanic.sim

import kotlin.math.abs
import kotlin.math.sin

/**
 * Pure-Kotlin AI for Zippy Pints, Snatch Buckets, Betsy the Imp (+ Peppermint Cane),
 * Bucket Boss (+ Paint Mixer trap), and deterministic pickup spawning.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
object EnemyAndTrapAi {
    const val INVULN_GRACE_SEC = 1.8f
    const val ROLLER_SPAWN_INTERVAL = 16.0f
    const val CANE_SPAWN_INTERVAL = 11.5f

    fun stepEnemiesAndPickups(
        dt: Float,
        ruleset: Ruleset,
        house: HouseSpec,
        player: PlayerState,
        panels: MutableList<WallPanelState>,
        cabs: List<ElevatorCabState>,
        mixers: MutableList<PaintMixerState>,
        enemies: MutableList<EnemyState>,
        pickups: MutableList<PickupState>,
        input: InputSnapshot,
        rng: SplitMix64,
        rollerSpawnTimer: Float,
        caneSpawnTimer: Float,
        nextPickupId: Int,
        events: MutableList<GameEvent>,
        onBrushLost: () -> Unit,
        onScore: (Int) -> Unit,
        onComboBreak: () -> Unit,
    ): Triple<Float, Float, Int> {
        var rTimer = rollerSpawnTimer - dt
        var cTimer = caneSpawnTimer - dt
        var pId = nextPickupId

        // 1. Update Paint Mixers (trap countdown)
        for (mixer in mixers) {
            if (mixer.spinTimer > 0f) {
                mixer.spinTimer = (mixer.spinTimer - dt).coerceAtLeast(0f)
                if (mixer.spinTimer == 0f) {
                    val trapped = enemies.firstOrNull { it.id == mixer.trappedBossId }
                    if (trapped != null) {
                        trapped.trappedMixerId = -1
                        trapped.trappedTimer = 0f
                    }
                    mixer.trappedBossId = -1
                }
            }
        }

        // 2. Spawn pickups deterministically
        if (rTimer <= 0f && pickups.none { it.kind == PickupKind.PAINT_ROLLER } && player.rollerTimer <= 0f) {
            val floorIdx = rng.nextInt(house.floors.size)
            val floor = house.floors[floorIdx]
            val px = floor.leftX + 52f + rng.nextFloat() * ((floor.rightX - floor.leftX - 104f).coerceAtLeast(20f))
            pickups.add(
                PickupState(
                    id = pId++,
                    kind = PickupKind.PAINT_ROLLER,
                    floorIndex = floorIdx,
                    x = px,
                    y = floor.y,
                )
            )
            rTimer = ROLLER_SPAWN_INTERVAL
        }

        val hasActiveBetsy = enemies.any { it.kind == EnemyKind.BETSY_IMP }
        if (hasActiveBetsy && !player.hasPeppermintCane && cTimer <= 0f && pickups.none { it.kind == PickupKind.PEPPERMINT_CANE }) {
            val floorIdx = rng.nextInt(house.floors.size)
            val floor = house.floors[floorIdx]
            val px = floor.leftX + 56f + rng.nextFloat() * ((floor.rightX - floor.leftX - 112f).coerceAtLeast(20f))
            pickups.add(
                PickupState(
                    id = pId++,
                    kind = PickupKind.PEPPERMINT_CANE,
                    floorIndex = floorIdx,
                    x = px,
                    y = floor.y,
                )
            )
            cTimer = CANE_SPAWN_INTERVAL
        }

        for (p in pickups) {
            p.age += dt
        }

        // 3. Player pickup collection
        val pickupIter = pickups.iterator()
        while (pickupIter.hasNext()) {
            val p = pickupIter.next()
            if (abs(player.x - p.x) <= 24f && abs(player.y - p.y) <= 30f && !player.fallingShaft) {
                when (p.kind) {
                    PickupKind.PAINT_ROLLER -> {
                        player.rollerTimer = PaintWorld.ROLLER_DURATION
                        onScore(100)
                        events.add(GameEvent.RollerPickedUp(p.x, p.y))
                    }
                    PickupKind.PEPPERMINT_CANE -> {
                        player.hasPeppermintCane = true
                        onScore(100)
                        events.add(GameEvent.CandyCanePickedUp(p.x, p.y))
                    }
                }
                pickupIter.remove()
            }
        }

        // 4. Check interactive Paint Mixer activation
        for (mixer in mixers) {
            if (mixer.isSpinning) continue
            val mFloorY = house.floors[mixer.def.floorIndex].y
            val playerNearLever = player.floorIndex == mixer.def.floorIndex &&
                abs(player.y - mFloorY) <= 18f &&
                ((input.usePressed && abs(player.x - mixer.def.leverX) <= 48f) ||
                    abs(player.x - mixer.def.leverX) <= 14f)
            if (playerNearLever) {
                val boss = enemies.firstOrNull {
                    it.kind == EnemyKind.BUCKET_BOSS &&
                        !it.isIncapacitated &&
                        it.floorIndex == mixer.def.floorIndex &&
                        abs(it.x - mixer.def.x) <= 32f
                }
                if (boss != null) {
                    mixer.trappedBossId = boss.id
                    mixer.spinTimer = PaintWorld.MIXER_TRAP_DURATION
                    boss.trappedMixerId = mixer.def.id
                    boss.trappedTimer = PaintWorld.MIXER_TRAP_DURATION
                    boss.x = mixer.def.x
                    boss.y = mFloorY
                    onScore(PaintWorld.TRAP_BOSS_SCORE)
                    events.add(GameEvent.MixerActivated(mixer.def.x, mFloorY))
                    events.add(GameEvent.BossTrapped(mixer.def.x, mFloorY, PaintWorld.TRAP_BOSS_SCORE))
                } else if (input.usePressed) {
                    events.add(GameEvent.MixerActivated(mixer.def.x, mFloorY))
                }
            }
        }

        // 5. Update every enemy
        for (enemy in enemies) {
            enemy.animTime += dt
            enemy.smudgeCooldown = (enemy.smudgeCooldown - dt).coerceAtLeast(0f)

            if (enemy.pacifiedTimer > 0f) {
                enemy.pacifiedTimer = (enemy.pacifiedTimer - dt).coerceAtLeast(0f)
                continue
            }
            if (enemy.trappedTimer > 0f) {
                enemy.trappedTimer = (enemy.trappedTimer - dt).coerceAtLeast(0f)
                continue
            }

            when (enemy.kind) {
                EnemyKind.ZIPPY_PINT -> stepZippyPint(dt, house, enemy)
                EnemyKind.SNATCH_BUCKET -> stepSnatchBucket(dt, house, enemy, cabs, pickups, events)
                EnemyKind.BETSY_IMP -> stepBetsyImp(dt, house, enemy, panels, events)
                EnemyKind.BUCKET_BOSS -> stepBucketBoss(dt, house, player, enemy, cabs)
            }

            // Player vs Enemy collision
            if (!player.fallingShaft && abs(player.x - enemy.x) <= 22f && abs(player.y - enemy.y) <= 28f) {
                handlePlayerEnemyContact(ruleset, player, enemy, events, onBrushLost, onScore, onComboBreak)
            }
        }

        return Triple(rTimer, cTimer, pId)
    }

    private fun stepZippyPint(dt: Float, house: HouseSpec, enemy: EnemyState) {
        val floor = house.floors[enemy.floorIndex]
        enemy.x += enemy.dir * enemy.speed * dt
        if (enemy.x <= floor.leftX + 20f) {
            enemy.x = floor.leftX + 20f
            enemy.dir = 1
        } else if (enemy.x >= floor.rightX - 20f) {
            enemy.x = floor.rightX - 20f
            enemy.dir = -1
        }
        enemy.bobPhase += dt * 4.2f
        enemy.y = floor.y + 24f + sin(enemy.bobPhase) * 10f
    }

    private fun stepSnatchBucket(
        dt: Float,
        house: HouseSpec,
        enemy: EnemyState,
        cabs: List<ElevatorCabState>,
        pickups: MutableList<PickupState>,
        events: MutableList<GameEvent>,
    ) {
        // Ride elevator if already inside one
        if (enemy.onElevatorId > 0) {
            val cab = cabs.firstOrNull { it.def.id == enemy.onElevatorId }
            if (cab != null) {
                enemy.x = cab.def.x
                enemy.y = cab.y
                val aligned = house.floors.firstOrNull { abs(cab.y - it.y) <= 6f }
                if (aligned != null && !cab.isMoving && aligned.floorIndex != enemy.floorIndex) {
                    enemy.floorIndex = aligned.floorIndex
                    enemy.y = aligned.y
                    enemy.onElevatorId = -1
                    enemy.x += enemy.dir * 26f
                }
                return
            } else {
                enemy.onElevatorId = -1
            }
        }

        val floor = house.floors[enemy.floorIndex]
        enemy.x += enemy.dir * enemy.speed * dt
        if (enemy.x <= floor.leftX + 18f) {
            enemy.x = floor.leftX + 18f
            enemy.dir = 1
        } else if (enemy.x >= floor.rightX - 18f) {
            enemy.x = floor.rightX - 18f
            enemy.dir = -1
        }
        enemy.y = floor.y

        // Board an aligned elevator cab occasionally when passing
        for (cab in cabs) {
            if (!cab.isMoving && abs(cab.y - floor.y) <= 8f && abs(enemy.x - cab.def.x) <= 10f) {
                enemy.onElevatorId = cab.def.id
                return
            }
        }

        // Swallow unclaimed Paint Rollers
        val it = pickups.iterator()
        while (it.hasNext()) {
            val p = it.next()
            if (p.kind == PickupKind.PAINT_ROLLER && p.floorIndex == enemy.floorIndex && abs(p.x - enemy.x) <= 20f) {
                it.remove()
                events.add(GameEvent.RollerSwallowed)
            }
        }
    }

    private fun stepBetsyImp(
        dt: Float,
        house: HouseSpec,
        enemy: EnemyState,
        panels: MutableList<WallPanelState>,
        events: MutableList<GameEvent>,
    ) {
        if (enemy.onLadderId > 0) {
            val ladder = house.ladders.firstOrNull { it.id == enemy.onLadderId }
            if (ladder == null) {
                enemy.onLadderId = -1
            } else {
                val targetPanel = panels.firstOrNull { it.isCleanlyCoated }
                val desiredFloor = targetPanel?.def?.floorIndex ?: enemy.floorIndex
                val targetY = house.floors[desiredFloor.coerceIn(ladder.bottomFloor, ladder.topFloor)].y
                val diff = targetY - enemy.y
                val step = enemy.speed * 0.9f * dt
                if (abs(diff) <= step) {
                    enemy.y = targetY
                    enemy.floorIndex = house.floors.minByOrNull { abs(it.y - targetY) }?.floorIndex ?: enemy.floorIndex
                    enemy.onLadderId = -1
                } else {
                    enemy.y += if (diff > 0f) step else -step
                }
                return
            }
        }

        val floor = house.floors[enemy.floorIndex]
        val coatedOnFloor = panels.filter { it.def.floorIndex == enemy.floorIndex && it.isCleanlyCoated }
        if (coatedOnFloor.isNotEmpty()) {
            val target = coatedOnFloor.minByOrNull { abs((it.def.x + it.def.width * 0.5f) - enemy.x) }!!
            val tx = target.def.x + target.def.width * 0.5f
            enemy.dir = if (tx >= enemy.x) 1 else -1
            enemy.x = (enemy.x + enemy.dir * enemy.speed * dt).coerceIn(floor.leftX + 18f, floor.rightX - 18f)
            enemy.y = floor.y
            if (abs(enemy.x - tx) <= 14f && enemy.smudgeCooldown <= 0f) {
                target.state = PanelState.SMUDGED
                enemy.smudgeCooldown = 1.6f
                events.add(GameEvent.HandprintSlap(tx, floor.y + house.panelHeight * 0.55f))
                events.add(GameEvent.BetsyGiggle)
            }
        } else {
            // Seek a ladder to another floor with painted panels
            val anyCoated = panels.firstOrNull { it.isCleanlyCoated }
            if (anyCoated != null && anyCoated.def.floorIndex != enemy.floorIndex) {
                val wantUp = anyCoated.def.floorIndex > enemy.floorIndex
                val ladder = house.ladders
                    .filter { l ->
                        enemy.floorIndex in l.bottomFloor..l.topFloor &&
                            ((wantUp && enemy.floorIndex < l.topFloor) || (!wantUp && enemy.floorIndex > l.bottomFloor))
                    }
                    .minByOrNull { abs(it.x - enemy.x) }
                if (ladder != null) {
                    enemy.dir = if (ladder.x >= enemy.x) 1 else -1
                    enemy.x += enemy.dir * enemy.speed * dt
                    enemy.y = floor.y
                    if (abs(enemy.x - ladder.x) <= 8f) {
                        enemy.x = ladder.x
                        enemy.onLadderId = ladder.id
                    }
                    return
                }
            }
            // Patrol
            enemy.x += enemy.dir * enemy.speed * 0.85f * dt
            if (enemy.x <= floor.leftX + 20f) {
                enemy.x = floor.leftX + 20f
                enemy.dir = 1
            } else if (enemy.x >= floor.rightX - 20f) {
                enemy.x = floor.rightX - 20f
                enemy.dir = -1
            }
            enemy.y = floor.y
        }
    }

    private fun stepBucketBoss(
        dt: Float,
        house: HouseSpec,
        player: PlayerState,
        enemy: EnemyState,
        cabs: List<ElevatorCabState>,
    ) {
        if (enemy.onLadderId > 0) {
            val ladder = house.ladders.firstOrNull { it.id == enemy.onLadderId }
            if (ladder == null) {
                enemy.onLadderId = -1
            } else {
                val targetFloor = player.floorIndex.coerceIn(ladder.bottomFloor, ladder.topFloor)
                val targetY = house.floors[targetFloor].y
                val diff = targetY - enemy.y
                val step = enemy.speed * 0.92f * dt
                if (abs(diff) <= step) {
                    enemy.y = targetY
                    enemy.floorIndex = targetFloor
                    enemy.onLadderId = -1
                } else {
                    enemy.y += if (diff > 0f) step else -step
                }
                return
            }
        }

        if (enemy.onElevatorId > 0) {
            val cab = cabs.firstOrNull { it.def.id == enemy.onElevatorId }
            if (cab != null) {
                enemy.x = cab.def.x
                enemy.y = cab.y
                val aligned = house.floors.firstOrNull { abs(cab.y - it.y) <= 6f }
                if (aligned != null && !cab.isMoving && aligned.floorIndex == player.floorIndex) {
                    enemy.floorIndex = aligned.floorIndex
                    enemy.y = aligned.y
                    enemy.onElevatorId = -1
                }
                return
            } else {
                enemy.onElevatorId = -1
            }
        }

        val floor = house.floors[enemy.floorIndex]
        if (player.floorIndex != enemy.floorIndex) {
            val wantUp = player.floorIndex > enemy.floorIndex
            val ladder = house.ladders
                .filter { l ->
                    enemy.floorIndex in l.bottomFloor..l.topFloor &&
                        ((wantUp && enemy.floorIndex < l.topFloor) || (!wantUp && enemy.floorIndex > l.bottomFloor))
                }
                .minByOrNull { abs(it.x - enemy.x) }
            if (ladder != null) {
                enemy.dir = if (ladder.x >= enemy.x) 1 else -1
                enemy.x = (enemy.x + enemy.dir * enemy.speed * dt).coerceIn(floor.leftX + 18f, floor.rightX - 18f)
                enemy.y = floor.y
                if (abs(enemy.x - ladder.x) <= 9f) {
                    enemy.x = ladder.x
                    enemy.onLadderId = ladder.id
                }
                return
            }
        }

        // Chase player horizontally on current floor
        enemy.dir = if (player.x >= enemy.x) 1 else -1
        enemy.x = (enemy.x + enemy.dir * enemy.speed * dt).coerceIn(floor.leftX + 18f, floor.rightX - 18f)
        enemy.y = floor.y
    }

    private fun handlePlayerEnemyContact(
        ruleset: Ruleset,
        player: PlayerState,
        enemy: EnemyState,
        events: MutableList<GameEvent>,
        onBrushLost: () -> Unit,
        onScore: (Int) -> Unit,
        onComboBreak: () -> Unit,
    ) {
        when (enemy.kind) {
            EnemyKind.BETSY_IMP -> {
                if (player.hasPeppermintCane) {
                    player.hasPeppermintCane = false
                    enemy.pacifiedTimer = PaintWorld.PACIFY_DURATION
                    enemy.onLadderId = -1
                    onScore(PaintWorld.PACIFY_BETSY_SCORE)
                    events.add(GameEvent.BetsyPacified(enemy.x, enemy.y, PaintWorld.PACIFY_BETSY_SCORE))
                }
            }
            EnemyKind.ZIPPY_PINT -> {
                if (player.invulnTimer <= 0f) {
                    player.stunTimer = 0.65f
                    player.invulnTimer = INVULN_GRACE_SEC
                    onComboBreak()
                    val loseBrush = ruleset == Ruleset.CLASSIC_1983
                    if (loseBrush) onBrushLost()
                    events.add(GameEvent.PintBuzzBonk(brushLost = loseBrush))
                }
            }
            EnemyKind.SNATCH_BUCKET -> {
                if (player.invulnTimer <= 0f) {
                    player.invulnTimer = INVULN_GRACE_SEC
                    onComboBreak()
                    onBrushLost()
                    events.add(GameEvent.BucketClangSteal)
                }
            }
            EnemyKind.BUCKET_BOSS -> {
                if (player.invulnTimer <= 0f) {
                    player.stunTimer = 0.80f
                    player.invulnTimer = INVULN_GRACE_SEC
                    onComboBreak()
                    onBrushLost()
                    events.add(GameEvent.BucketClangSteal)
                }
            }
        }
    }
}
