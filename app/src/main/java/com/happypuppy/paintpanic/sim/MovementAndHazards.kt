package com.happypuppy.paintpanic.sim

import kotlin.math.abs

/**
 * Pure-Kotlin traversal, ladder snap, jump arc, cyclic elevators, open shaft falls,
 * and rhythmic steam pipes. Zero android.* or com.badlogic.gdx.* imports.
 */
object MovementAndHazards {
    const val WALK_SPEED = 185f
    const val ROLLER_SPEED_MULT = 1.20f
    const val CLIMB_SPEED = 140f
    const val JUMP_VY = 290f
    const val GRAVITY = -820f
    const val INPUT_BUFFER_SEC = 0.12f

    const val LADDER_SNAP_ARCADE = 14f
    const val LADDER_SNAP_CLASSIC = 6f

    const val PIPE_IDLE_SEC = 2.4f
    const val PIPE_TELEGRAPH_SEC = 0.6f
    const val PIPE_ACTIVE_SEC = 1.2f
    const val PIPE_CYCLE_SEC = PIPE_IDLE_SEC + PIPE_TELEGRAPH_SEC + PIPE_ACTIVE_SEC
    const val PIPE_JUMP_CLEAR_HEIGHT = 22f
    const val PIPE_STUN_SEC = 0.75f
    const val PIPE_GRACE_SEC = 0.65f

    const val SHAFT_FALL_HALF_W_RATIO = 0.42f
    const val CAB_ALIGN_TOLERANCE = 16f
    const val SHAFT_STUN_ARCADE_SEC = 1.1f
    const val SHAFT_STUN_CLASSIC_SEC = 1.0f

    fun stepElevators(
        dt: Float,
        house: HouseSpec,
        cabs: MutableList<ElevatorCabState>,
        events: MutableList<GameEvent>,
    ) {
        for (cab in cabs) {
            if (cab.dwellTimer > 0f) {
                cab.dwellTimer = (cab.dwellTimer - dt).coerceAtLeast(0f)
                cab.isMoving = false
                if (cab.dwellTimer == 0f) {
                    var nextFloor = cab.targetFloor + cab.direction
                    if (nextFloor > cab.def.maxFloor) {
                        cab.direction = -1
                        nextFloor = cab.targetFloor - 1
                    } else if (nextFloor < cab.def.minFloor) {
                        cab.direction = 1
                        nextFloor = cab.targetFloor + 1
                    }
                    cab.targetFloor = nextFloor.coerceIn(cab.def.minFloor, cab.def.maxFloor)
                    cab.isMoving = true
                }
                continue
            }

            val targetY = house.floors[cab.targetFloor].y
            val diff = targetY - cab.y
            val step = cab.def.speed * dt
            if (abs(diff) <= step) {
                cab.y = targetY
                cab.isMoving = false
                cab.dwellTimer = cab.def.dwellSec
                events.add(GameEvent.ElevatorBell(cab.def.x, targetY))
            } else {
                cab.isMoving = true
                cab.y += if (diff > 0f) step else -step
            }
        }
    }

    fun stepSteamPipes(
        dt: Float,
        house: HouseSpec,
        pipes: MutableList<SteamPipeState>,
        events: MutableList<GameEvent>,
    ) {
        for (pipe in pipes) {
            val prevPhase = pipe.phase
            pipe.cycleTimer = (pipe.cycleTimer + dt) % PIPE_CYCLE_SEC
            val newPhase = when {
                pipe.cycleTimer < PIPE_IDLE_SEC -> SteamPipePhase.IDLE
                pipe.cycleTimer < PIPE_IDLE_SEC + PIPE_TELEGRAPH_SEC -> SteamPipePhase.TELEGRAPH
                else -> SteamPipePhase.ACTIVE
            }
            pipe.phase = newPhase
            if (prevPhase == SteamPipePhase.IDLE && newPhase == SteamPipePhase.TELEGRAPH) {
                val fy = house.floors[pipe.def.floorIndex].y
                events.add(GameEvent.SteamHiss(pipe.def.x, fy))
            }
        }
    }

    fun stepPlayer(
        dt: Float,
        ruleset: Ruleset,
        house: HouseSpec,
        player: PlayerState,
        cabs: List<ElevatorCabState>,
        pipes: List<SteamPipeState>,
        input: InputSnapshot,
        events: MutableList<GameEvent>,
        onBrushLost: () -> Unit,
        onComboBreak: () -> Unit,
    ) {
        player.invulnTimer = (player.invulnTimer - dt).coerceAtLeast(0f)
        player.rollerTimer = (player.rollerTimer - dt).coerceAtLeast(0f)
        player.paintFlashTimer = (player.paintFlashTimer - dt).coerceAtLeast(0f)
        player.dryScrapeCooldown = (player.dryScrapeCooldown - dt).coerceAtLeast(0f)
        player.jumpBufferTimer = (player.jumpBufferTimer - dt).coerceAtLeast(0f)
        player.climbBufferTimer = (player.climbBufferTimer - dt).coerceAtLeast(0f)

        if (input.jumpPressed) {
            player.jumpBufferTimer = INPUT_BUFFER_SEC
        }
        if (abs(input.moveY) > 0.25f) {
            player.climbBufferTimer = INPUT_BUFFER_SEC
        }

        if (player.stunTimer > 0f) {
            player.stunTimer = (player.stunTimer - dt).coerceAtLeast(0f)
            player.vx = 0f
            player.anim = PlayerAnim.STUN
            player.animTime += dt
            return
        }

        if (player.fallingShaft) {
            player.vy += GRAVITY * dt
            player.y += player.vy * dt
            player.vx = 0f
            player.anim = PlayerAnim.FALLING
            player.animTime += dt
            val groundY = house.floors[0].y
            if (player.y <= groundY) {
                player.y = groundY
                player.vy = 0f
                player.floorIndex = 0
                player.grounded = true
                player.fallingShaft = false
                player.onElevatorId = -1
                val loseBrush = when (ruleset) {
                    Ruleset.CLASSIC_1983 -> true
                    Ruleset.ARCADE_16BIT -> player.fallStartFloor >= 3
                }
                player.stunTimer = when (ruleset) {
                    Ruleset.CLASSIC_1983 -> SHAFT_STUN_CLASSIC_SEC
                    Ruleset.ARCADE_16BIT -> SHAFT_STUN_ARCADE_SEC
                }
                onComboBreak()
                if (loseBrush) {
                    onBrushLost()
                }
                events.add(GameEvent.ShaftLandThud(brushLost = loseBrush))
            }
            return
        }

        // Riding an elevator cab
        if (player.onElevatorId > 0) {
            val cab = cabs.firstOrNull { it.def.id == player.onElevatorId }
            if (cab == null) {
                player.onElevatorId = -1
            } else {
                player.y = cab.y
                player.vy = 0f
                player.grounded = true
                // Check nearest aligned floor
                val alignedFloor = findAlignedFloor(house, cab.y, CAB_ALIGN_TOLERANCE)
                if (alignedFloor >= 0) {
                    player.floorIndex = alignedFloor
                }
                val speed = WALK_SPEED * if (player.rollerTimer > 0f) ROLLER_SPEED_MULT else 1f
                player.vx = input.moveX.coerceIn(-1f, 1f) * speed
                if (abs(input.moveX) > 0.1f) {
                    player.facing = if (input.moveX > 0f) 1 else -1
                }
                player.x += player.vx * dt
                val halfCab = cab.def.width * 0.45f
                if (alignedFloor < 0) {
                    // Cab doors closed between floors: keep Pip safely inside cab
                    player.x = player.x.coerceIn(cab.def.x - halfCab * 0.85f, cab.def.x + halfCab * 0.85f)
                } else if (abs(player.x - cab.def.x) > halfCab) {
                    // Walked cleanly onto the aligned floor
                    player.y = house.floors[alignedFloor].y
                    player.floorIndex = alignedFloor
                    player.onElevatorId = -1
                }
                if (alignedFloor >= 0 && player.jumpBufferTimer > 0f) {
                    player.y = house.floors[alignedFloor].y
                    player.floorIndex = alignedFloor
                    player.onElevatorId = -1
                    player.grounded = false
                    player.vy = JUMP_VY
                    player.jumpBufferTimer = 0f
                    events.add(GameEvent.JumpHop)
                }
                player.anim = if (abs(player.vx) > 8f) PlayerAnim.WALK else PlayerAnim.IDLE
                player.animTime += dt
                return
            }
        }

        // Climbing a ladder
        if (player.onLadderId > 0) {
            val ladder = house.ladders.firstOrNull { it.id == player.onLadderId }
            if (ladder == null) {
                player.onLadderId = -1
            } else {
                val minY = house.floors[ladder.bottomFloor].y
                val maxY = house.floors[ladder.topFloor].y
                player.x = ladder.x
                player.vx = 0f
                if (abs(input.moveY) > 0.15f) {
                    val prevStep = (player.y / 18f).toInt()
                    player.y = (player.y + input.moveY.coerceIn(-1f, 1f) * CLIMB_SPEED * dt).coerceIn(minY, maxY)
                    val newStep = (player.y / 18f).toInt()
                    if (newStep != prevStep) {
                        events.add(GameEvent.LadderStep)
                    }
                    player.anim = PlayerAnim.CLIMB
                } else {
                    player.anim = PlayerAnim.CLIMB
                }

                // Exit ladder onto a floor if pushing left/right near a floor landing or reaching ends
                for (f in ladder.bottomFloor..ladder.topFloor) {
                    val fy = house.floors[f].y
                    if (abs(player.y - fy) <= 7f) {
                        val atBottomExit = f == ladder.bottomFloor && input.moveY < -0.2f && player.y <= fy + 1f
                        val atTopExit = f == ladder.topFloor && input.moveY > 0.2f && player.y >= fy - 1f
                        val sideExit = abs(input.moveX) > 0.35f
                        if (sideExit || atBottomExit || atTopExit) {
                            player.y = fy
                            player.floorIndex = f
                            player.grounded = true
                            player.onLadderId = -1
                            break
                        }
                    }
                }
                if (player.onLadderId > 0 && player.jumpBufferTimer > 0f) {
                    player.floorIndex = nearestFloorIndex(house, player.y)
                    player.onLadderId = -1
                    player.grounded = false
                    player.vy = JUMP_VY * 0.85f
                    player.jumpBufferTimer = 0f
                    events.add(GameEvent.JumpHop)
                }
                player.animTime += dt
                return
            }
        }

        // Try grabbing a ladder while grounded
        val snapTol = if (ruleset == Ruleset.ARCADE_16BIT) LADDER_SNAP_ARCADE else LADDER_SNAP_CLASSIC
        if (player.grounded && (abs(input.moveY) > 0.25f || player.climbBufferTimer > 0f)) {
            val wantUp = input.moveY > 0.25f
            val wantDown = input.moveY < -0.25f
            var candidate: LadderDef? = null
            var bestDist = Float.MAX_VALUE
            val ladders = house.ladders
            for (i in ladders.indices) {
                val l = ladders[i]
                if (player.floorIndex in l.bottomFloor..l.topFloor) {
                    val dist = abs(player.x - l.x)
                    if (dist <= snapTol &&
                        ((wantUp && player.floorIndex < l.topFloor) ||
                            (wantDown && player.floorIndex > l.bottomFloor)) &&
                        dist < bestDist
                    ) {
                        bestDist = dist
                        candidate = l
                    }
                }
            }
            if (candidate != null) {
                player.x = candidate.x
                player.onLadderId = candidate.id
                player.grounded = false
                player.vy = 0f
                player.climbBufferTimer = 0f
                player.anim = PlayerAnim.CLIMB
                player.animTime += dt
                return
            }
        }

        // Standard floor horizontal run & jump
        val floor = house.floors[player.floorIndex]
        val speed = WALK_SPEED * if (player.rollerTimer > 0f) ROLLER_SPEED_MULT else 1f
        player.vx = input.moveX.coerceIn(-1f, 1f) * speed
        if (abs(input.moveX) > 0.1f) {
            player.facing = if (input.moveX > 0f) 1 else -1
        }
        player.x = (player.x + player.vx * dt).coerceIn(floor.leftX + 12f, floor.rightX - 12f)

        if (player.grounded && player.jumpBufferTimer > 0f) {
            player.grounded = false
            player.vy = JUMP_VY
            player.jumpBufferTimer = 0f
            events.add(GameEvent.JumpHop)
        }

        if (!player.grounded) {
            player.vy += GRAVITY * dt
            player.y += player.vy * dt
            if (player.y <= floor.y && player.vy <= 0f) {
                if (player.floorIndex > 0) {
                    val shaft = findShaftAt(cabs, player.x)
                    if (shaft != null) {
                        if (abs(shaft.y - floor.y) <= CAB_ALIGN_TOLERANCE) {
                            player.y = shaft.y
                            player.vy = 0f
                            player.grounded = true
                            player.onElevatorId = shaft.def.id
                        } else {
                            // Landed into open elevator shaft!
                            player.grounded = false
                            player.fallingShaft = true
                            player.fallStartFloor = player.floorIndex
                            player.anim = PlayerAnim.FALLING
                            events.add(GameEvent.ShaftFallWhistle)
                            player.animTime += dt
                            return
                        }
                    } else {
                        player.y = floor.y
                        player.vy = 0f
                        player.grounded = true
                    }
                } else {
                    player.y = floor.y
                    player.vy = 0f
                    player.grounded = true
                }
            }
        } else if (player.floorIndex > 0) {
            // Check stepping onto elevator or into open shaft
            val shaft = findShaftAt(cabs, player.x)
            if (shaft != null) {
                if (abs(shaft.y - floor.y) <= CAB_ALIGN_TOLERANCE) {
                    player.onElevatorId = shaft.def.id
                    player.y = shaft.y
                } else {
                    player.grounded = false
                    player.fallingShaft = true
                    player.fallStartFloor = player.floorIndex
                    player.vy = -40f
                    player.anim = PlayerAnim.FALLING
                    events.add(GameEvent.ShaftFallWhistle)
                    player.animTime += dt
                    return
                }
            }
        }

        // Steam pipe hazard collision (gated on invulnTimer to prevent inescapable double stun-lock)
        if (player.invulnTimer <= 0f) {
            for (i in pipes.indices) {
                val pipe = pipes[i]
                if (pipe.def.floorIndex == player.floorIndex &&
                    pipe.phase == SteamPipePhase.ACTIVE &&
                    abs(player.x - pipe.def.x) <= 16f &&
                    player.y < floor.y + PIPE_JUMP_CLEAR_HEIGHT
                ) {
                    player.stunTimer = PIPE_STUN_SEC
                    player.invulnTimer = maxOf(player.invulnTimer, PIPE_STUN_SEC + PIPE_GRACE_SEC)
                    player.vy = 0f
                    player.y = floor.y
                    player.grounded = true
                    player.anim = PlayerAnim.STUN
                    onComboBreak()
                    events.add(GameEvent.SteamTrip(pipe.def.x, floor.y))
                    player.animTime += dt
                    return
                }
            }
        }

        player.anim = when {
            !player.grounded -> PlayerAnim.JUMP
            player.paintFlashTimer > 0f && abs(player.vx) > 10f -> PlayerAnim.PAINT
            abs(player.vx) > 10f -> PlayerAnim.WALK
            else -> PlayerAnim.IDLE
        }
        player.animTime += dt
    }

    private fun findShaftAt(cabs: List<ElevatorCabState>, x: Float): ElevatorCabState? =
        cabs.firstOrNull { abs(x - it.def.x) < it.def.width * SHAFT_FALL_HALF_W_RATIO }

    private fun findAlignedFloor(house: HouseSpec, y: Float, tol: Float): Int {
        for (f in house.floors) {
            if (abs(y - f.y) <= tol) return f.floorIndex
        }
        return -1
    }

    private fun nearestFloorIndex(house: HouseSpec, y: Float): Int =
        house.floors.minByOrNull { abs(it.y - y) }?.floorIndex ?: 0
}
