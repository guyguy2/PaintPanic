package com.happypuppy.paintpanic.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MovementAndHazardsTest {

    @Test
    fun horizontalWalkMovesAtExpectedSpeed() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        val startX = engine.player.x
        repeat(30) { // 0.5 seconds
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        }
        val moved = engine.player.x - startX
        assertEquals(MovementAndHazards.WALK_SPEED * 0.5f, moved, 4.0f)
    }

    @Test
    fun jumpArcReachesExpectedHeightAndLandsCleanly() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        val groundY = engine.house.floors[0].y
        var peakY = groundY
        engine.step(PaintWorld.FIXED_STEP, InputSnapshot(jumpPressed = true))
        repeat(60) {
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
            if (engine.player.y > peakY) peakY = engine.player.y
        }
        assertTrue("Jump peak too low: ${peakY - groundY}", peakY - groundY > 45f)
        assertTrue("Jump peak should stay below upper floor", peakY - groundY < 60f)
        assertTrue(engine.player.grounded)
        assertEquals(groundY, engine.player.y, 0.01f)
    }

    @Test
    fun jumpBufferTriggersOnLandingWithin120Ms() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        val groundY = engine.house.floors[0].y
        engine.player.grounded = false
        engine.player.y = groundY + 6f
        engine.player.vy = -120f

        // Press jump mid-air just before landing
        engine.step(PaintWorld.FIXED_STEP, InputSnapshot(jumpPressed = true))
        // Step a few frames to land and consume buffer
        repeat(4) {
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        }
        assertFalse("Buffered jump should launch Pip off the floor", engine.player.grounded)
        assertTrue(engine.player.vy > 150f)
    }

    @Test
    fun arcadeSnapToleranceIs14UnitsWhileClassicIs6Units() {
        val house = HouseCatalog.getHouse(1, 1)
        val ladder = house.ladders.first { it.bottomFloor == 0 }

        // Offset by 11u: Arcade snaps, Classic does not
        val arcade = PaintEngine()
        arcade.startNewCampaign(tier = 1, houseIndex = 1, chosenRuleset = Ruleset.ARCADE_16BIT)
        arcade.player.x = ladder.x + 11f
        arcade.step(PaintWorld.FIXED_STEP, InputSnapshot(moveY = 1f))
        assertEquals(ladder.id, arcade.player.onLadderId)

        val classic = PaintEngine()
        classic.startNewCampaign(tier = 1, houseIndex = 1, chosenRuleset = Ruleset.CLASSIC_1983)
        classic.player.x = ladder.x + 11f
        classic.step(PaintWorld.FIXED_STEP, InputSnapshot(moveY = 1f))
        assertEquals(-1, classic.player.onLadderId)

        // Offset by 4u: Classic snaps too
        classic.player.x = ladder.x + 4f
        classic.step(PaintWorld.FIXED_STEP, InputSnapshot(moveY = 1f))
        assertEquals(ladder.id, classic.player.onLadderId)
    }

    @Test
    fun climbingLadderReachesUpperFloor() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        val ladder = engine.house.ladders.first { it.bottomFloor == 0 }
        engine.player.x = ladder.x
        repeat(100) {
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveY = 1f))
        }
        // Exit right onto floor 1
        engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        assertEquals(ladder.topFloor, engine.player.floorIndex)
        assertEquals(-1, engine.player.onLadderId)
        assertTrue(engine.player.grounded)
    }

    @Test
    fun steamPipeCyclesThroughIdleTelegraphAndActivePhases() {
        val house = HouseCatalog.getHouse(1, 1)
        val pipes = mutableListOf(
            SteamPipeState(SteamPipeDef(1, 1, 300f, phaseOffset = 0f), cycleTimer = 0f, phase = SteamPipePhase.IDLE)
        )
        val events = mutableListOf<GameEvent>()

        MovementAndHazards.stepSteamPipes(2.3f, house, pipes, events)
        assertEquals(SteamPipePhase.IDLE, pipes[0].phase)

        MovementAndHazards.stepSteamPipes(0.2f, house, pipes, events)
        assertEquals(SteamPipePhase.TELEGRAPH, pipes[0].phase)
        assertTrue(events.any { it is GameEvent.SteamHiss })

        MovementAndHazards.stepSteamPipes(0.7f, house, pipes, events)
        assertEquals(SteamPipePhase.ACTIVE, pipes[0].phase)
    }

    @Test
    fun activeSteamPipeTripsGroundedPlayerButJumpClearsSafely() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        val pipe = engine.pipes.first()
        val floorY = engine.house.floors[pipe.def.floorIndex].y
        pipe.phase = SteamPipePhase.ACTIVE
        pipe.cycleTimer = 3.2f

        // Grounded collision trips Pip
        engine.player.floorIndex = pipe.def.floorIndex
        engine.player.y = floorY
        engine.player.x = pipe.def.x
        engine.player.grounded = true
        val ev1 = engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertTrue(engine.player.stunTimer > 0.5f)
        assertTrue(ev1.any { it is GameEvent.SteamTrip })

        // Jumping >= 22u above floor clears safely
        engine.player.stunTimer = 0f
        engine.player.grounded = false
        engine.player.y = floorY + 28f
        engine.player.vy = 20f
        val ev2 = engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertEquals(0f, engine.player.stunTimer, 0.001f)
        assertFalse(ev2.any { it is GameEvent.SteamTrip })
    }

    @Test
    fun elevatorDwellsAndEmitsBellOnFloorArrival() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        val cab = engine.cabs.first()
        cab.dwellTimer = 0f
        cab.targetFloor = 1
        cab.y = engine.house.floors[1].y - 5f

        val events = mutableListOf<GameEvent>()
        repeat(4) {
            events.addAll(engine.step(PaintWorld.FIXED_STEP, InputSnapshot()))
        }
        assertEquals(engine.house.floors[1].y, cab.y, 0.01f)
        assertEquals(cab.def.dwellSec, cab.dwellTimer, 0.05f)
        assertTrue(events.any { it is GameEvent.ElevatorBell })
    }

    @Test
    fun openShaftPlungeCostsBrushInClassicAndStunsOnlyInArcadeLowFloors() {
        // Classic 1983: floor 1 shaft fall costs 1 brush
        val classic = PaintEngine()
        classic.startNewCampaign(tier = 1, houseIndex = 1, chosenRuleset = Ruleset.CLASSIC_1983)
        val shaftC = classic.cabs.first()
        shaftC.y = classic.house.floors[2].y
        shaftC.dwellTimer = 5f
        classic.player.floorIndex = 1
        classic.player.y = classic.house.floors[1].y
        classic.player.x = shaftC.def.x
        classic.player.grounded = true
        val startBrushesC = classic.brushes
        repeat(90) { classic.step(PaintWorld.FIXED_STEP, InputSnapshot()) }
        assertEquals(0, classic.player.floorIndex)
        assertEquals(startBrushesC - 1, classic.brushes)

        // Arcade 16-Bit: floor 1 shaft fall stuns without losing brush
        val arcade = PaintEngine()
        arcade.startNewCampaign(tier = 1, houseIndex = 1, chosenRuleset = Ruleset.ARCADE_16BIT)
        val shaftA = arcade.cabs.first()
        shaftA.y = arcade.house.floors[2].y
        shaftA.dwellTimer = 5f
        arcade.player.floorIndex = 1
        arcade.player.y = arcade.house.floors[1].y
        arcade.player.x = shaftA.def.x
        arcade.player.grounded = true
        val startBrushesA = arcade.brushes
        repeat(90) { arcade.step(PaintWorld.FIXED_STEP, InputSnapshot()) }
        assertEquals(0, arcade.player.floorIndex)
        assertEquals(startBrushesA, arcade.brushes)
    }

    @Test
    fun arcadeHighShaftFallFromFloor3PlusCostsBrush() {
        val arcade = PaintEngine()
        arcade.startNewCampaign(tier = 1, houseIndex = 3, chosenRuleset = Ruleset.ARCADE_16BIT)
        val shaft = arcade.cabs.first()
        shaft.y = arcade.house.floors[0].y
        shaft.dwellTimer = 5f
        arcade.player.floorIndex = 3
        arcade.player.y = arcade.house.floors[3].y
        arcade.player.x = shaft.def.x
        arcade.player.grounded = true
        val startBrushes = arcade.brushes
        repeat(120) { arcade.step(PaintWorld.FIXED_STEP, InputSnapshot()) }
        assertEquals(0, arcade.player.floorIndex)
        assertEquals(startBrushes - 1, arcade.brushes)
    }
}
