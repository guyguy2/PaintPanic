package com.happypuppy.paintpanic.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaintingAndTwistsTest {

    @Test
    fun walkingAcrossFloorPaintsPanelsAndAwardsRoomBonusOnce() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        val roomId = engine.panels.first { it.def.floorIndex == 0 }.def.roomId
        val roomPanels = engine.panels.filter { it.def.roomId == roomId }

        // Walk across floor 0
        repeat(240) {
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        }
        assertTrue(roomPanels.all { it.state == PanelState.PAINTED })
        assertTrue(engine.score >= roomPanels.size * PaintWorld.PANEL_SCORE + PaintWorld.ROOM_BONUS_SCORE)

        // Walking back over painted room does not re-award bonus
        val scoreBeforeReturn = engine.score
        repeat(120) {
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = -1f))
        }
        assertEquals(scoreBeforeReturn, engine.score)
    }

    @Test
    fun paintRollerWidensReachAndIncreasesMoveSpeed() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        engine.player.rollerTimer = PaintWorld.ROLLER_DURATION
        val startX = engine.player.x
        repeat(30) {
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        }
        val moved = engine.player.x - startX
        val expected = MovementAndHazards.WALK_SPEED * MovementAndHazards.ROLLER_SPEED_MULT * 0.5f
        assertEquals(expected, moved, 4.0f)
    }

    @Test
    fun clearVarnishMarksPanelsVarnished() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 2, houseIndex = 1)
        assertTrue(engine.house.twist.usesClearVarnish)
        repeat(60) {
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        }
        assertTrue(engine.panels.any { it.state == PanelState.VARNISHED })
    }

    @Test
    fun dryBrushStopsAt8PanelsUntilRefilledAtPaintVat() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 3, houseIndex = 1)
        assertTrue(engine.house.twist.usesDryBrush)
        assertEquals(PaintWorld.MAX_DRY_CHARGES, engine.player.brushCharges)

        // Drain brush completely and walk away from vats
        engine.player.brushCharges = 0
        val panelFarFromVat = engine.panels.first { p ->
            p.def.floorIndex == 0 && engine.house.paintVats.none { v ->
                v.floorIndex == 0 && kotlin.math.abs(v.x - (p.def.x + p.def.width * 0.5f)) < 45f
            }
        }
        engine.player.x = panelFarFromVat.def.x
        val events = engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        assertEquals(PanelState.UNPAINTED, panelFarFromVat.state)
        assertTrue(events.any { it is GameEvent.BrushDryScrape })

        // Walk onto floor 0 Paint Vat to refill to 8/8
        val vat = engine.house.paintVats.first { it.floorIndex == 0 }
        engine.player.x = vat.x
        val refillEvents = engine.step(PaintWorld.FIXED_STEP, InputSnapshot(usePressed = true))
        assertEquals(PaintWorld.MAX_DRY_CHARGES, engine.player.brushCharges)
        assertTrue(refillEvents.any { it is GameEvent.VatRefilled })
    }

    @Test
    fun darkHouseEmitsSonarPingEvents() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 4, houseIndex = 1)
        assertTrue(engine.house.twist.isDarkHouse)
        val collected = mutableListOf<GameEvent>()
        repeat(75) {
            collected.addAll(engine.step(PaintWorld.FIXED_STEP, InputSnapshot()))
        }
        assertTrue(collected.any { it is GameEvent.DarkWallSonar })
    }

    @Test
    fun smudgedPanelPreventsCompletionUntilRepainted() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        for (p in engine.panels) p.state = PanelState.PAINTED
        val last = engine.panels.last()
        last.state = PanelState.SMUDGED

        engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertEquals(GamePhase.PLAYING, engine.phase)

        // Paint over smudged panel
        engine.player.floorIndex = last.def.floorIndex
        engine.player.y = engine.house.floors[last.def.floorIndex].y
        engine.player.x = last.def.x + last.def.width * 0.5f
        engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        assertEquals(GamePhase.HOUSE_COMPLETE, engine.phase)
    }

    @Test
    fun houseCompleteGrantsBonusBrushesTimeScoreAndMottoWord() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        val beforeBrushes = engine.brushes
        for (i in 0 until engine.panels.lastIndex) {
            engine.panels[i].state = PanelState.PAINTED
        }
        val finalPanel = engine.panels.last()
        engine.player.floorIndex = finalPanel.def.floorIndex
        engine.player.y = engine.house.floors[finalPanel.def.floorIndex].y
        engine.player.x = finalPanel.def.x + finalPanel.def.width * 0.5f

        val events = engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        assertEquals(GamePhase.HOUSE_COMPLETE, engine.phase)
        assertEquals(beforeBrushes + PaintWorld.CLEAR_BONUS_BRUSHES, engine.brushes)
        assertTrue(engine.progress.isMottoWordUnlocked(1, 1))
        assertTrue(engine.progress.isHouseUnlocked(1, 2))
        assertTrue(events.any { it is GameEvent.HouseCleared })
        assertEquals(MusicCue.FANFARE, engine.activeMusicCue)
    }

    @Test
    fun eighthHouseCompletionTransitionsToTierComplete() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 8)
        engine.enemies.clear()
        for (i in 0 until engine.panels.lastIndex) {
            engine.panels[i].state = PanelState.PAINTED
        }
        val finalPanel = engine.panels.last()
        engine.player.floorIndex = finalPanel.def.floorIndex
        engine.player.y = engine.house.floors[finalPanel.def.floorIndex].y
        engine.player.x = finalPanel.def.x + finalPanel.def.width * 0.5f

        engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        assertEquals(GamePhase.TIER_COMPLETE, engine.phase)
        assertTrue(engine.lastCompleteSummary?.isTierFinal == true)
    }

    @Test
    fun timerExpirationTriggersGameOver() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        // Run out clock
        var steps = 0
        while (engine.phase == GamePhase.PLAYING && steps < 10_000) {
            engine.step(0.05f, InputSnapshot())
            steps++
        }
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertEquals(0f, engine.timeRemaining, 0.001f)
    }

    @Test
    fun pauseAndResumePreserveExactGameState() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        val savedX = engine.player.x
        val savedTime = engine.timeRemaining

        engine.pauseGame()
        assertEquals(GamePhase.PAUSED, engine.phase)
        repeat(30) {
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        }
        assertEquals(savedX, engine.player.x, 0.001f)
        assertEquals(savedTime, engine.timeRemaining, 0.001f)

        engine.resumeGame()
        assertEquals(GamePhase.PLAYING, engine.phase)
    }

    @Test
    fun restartAfterGameOverResetsScoreAndBrushes() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        engine.enemies.clear()

        // Score points on floor 0
        repeat(60) {
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        }
        assertTrue("Expected positive score before game over", engine.score > 0)

        // Expire clock to trigger GAME_OVER
        var steps = 0
        while (engine.phase == GamePhase.PLAYING && steps < 10_000) {
            engine.step(0.05f, InputSnapshot())
            steps++
        }
        assertEquals(GamePhase.GAME_OVER, engine.phase)

        // PLAY AGAIN must reset score to 0 and brushes to START_BRUSHES
        engine.restartCurrentHouse()
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(0, engine.score)
        assertEquals(PaintWorld.START_BRUSHES, engine.brushes)
    }

    @Test
    fun pauseRestartHouseRevertsScoreAndBrushesToHouseStart() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        engine.enemies.clear()

        // Complete House 1 to establish a non-zero campaign score and bonus brushes
        for (i in 0 until engine.panels.lastIndex) {
            engine.panels[i].state = PanelState.PAINTED
        }
        val finalPanel = engine.panels.last()
        engine.player.floorIndex = finalPanel.def.floorIndex
        engine.player.y = engine.house.floors[finalPanel.def.floorIndex].y
        engine.player.x = finalPanel.def.x + finalPanel.def.width * 0.5f
        engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        assertEquals(GamePhase.HOUSE_COMPLETE, engine.phase)

        engine.advanceNextHouse()
        engine.enemies.clear()
        val house2StartScore = engine.score
        val house2StartBrushes = engine.brushes
        assertTrue("Expected non-zero score entering house 2", house2StartScore > 0)

        // Paint panels in house 2 to earn additional score, then pause and restart house
        repeat(60) {
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        }
        assertTrue("Expected score increase in house 2", engine.score > house2StartScore)

        engine.pauseGame()
        engine.restartCurrentHouse()
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals("Restarting house must revert score to house start", house2StartScore, engine.score)
        assertEquals("Restarting house must revert brushes to house start", house2StartBrushes, engine.brushes)
    }

    @Test
    fun resetProgressDataClearsActiveRunScore() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        engine.enemies.clear()

        repeat(60) {
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot(moveX = 1f))
        }
        assertTrue(engine.score > 0)

        engine.pauseGame()
        engine.resetProgressData()
        assertEquals(0, engine.score)
        assertEquals(0, engine.progress.arcadeHighScore)
    }
}
