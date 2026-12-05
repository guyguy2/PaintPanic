package com.happypuppy.paintpanic.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnemyAiAndTrapsTest {

    @Test
    fun zippyPintBouncesAtOuterWallsAndHitsPlayerInClassic() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1, chosenRuleset = Ruleset.CLASSIC_1983)
        val pint = engine.enemies.first { it.kind == EnemyKind.ZIPPY_PINT }
        val floor = engine.house.floors[pint.floorIndex]

        // Force wall bounce
        pint.x = floor.leftX + 19f
        pint.dir = -1
        engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertEquals(1, pint.dir)

        // Contact in Classic deducts 1 brush and stuns
        val startBrushes = engine.brushes
        engine.player.floorIndex = pint.floorIndex
        engine.player.x = pint.x
        engine.player.y = pint.y
        val events = engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertEquals(startBrushes - 1, engine.brushes)
        assertTrue(engine.player.stunTimer > 0f)
        assertTrue(events.any { it is GameEvent.PintBuzzBonk && it.brushLost })
    }

    @Test
    fun snatchBucketStealsBrushWithGracePeriod() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        val bucket = engine.enemies.first { it.kind == EnemyKind.SNATCH_BUCKET }
        val startBrushes = engine.brushes

        engine.player.floorIndex = bucket.floorIndex
        engine.player.x = bucket.x
        engine.player.y = bucket.y
        val events = engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertEquals(startBrushes - 1, engine.brushes)
        assertTrue(engine.player.invulnTimer > 1.5f)
        assertTrue(events.any { it is GameEvent.BucketClangSteal })

        // Immediate second tick does not steal another brush due to 1.8s grace
        engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertEquals(startBrushes - 1, engine.brushes)
    }

    @Test
    fun snatchBucketSwallowsUnclaimedPaintRoller() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        val bucket = engine.enemies.first { it.kind == EnemyKind.SNATCH_BUCKET }
        engine.pickups.add(
            PickupState(
                id = 99,
                kind = PickupKind.PAINT_ROLLER,
                floorIndex = bucket.floorIndex,
                x = bucket.x + 4f,
                y = engine.house.floors[bucket.floorIndex].y,
            )
        )
        val events = engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertTrue(engine.pickups.none { it.id == 99 })
        assertTrue(events.any { it is GameEvent.RollerSwallowed })
    }

    @Test
    fun betsyImpSmudgesPaintedPanelAndTriggersChineseDanceCue() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 4)
        val betsy = engine.enemies.first { it.kind == EnemyKind.BETSY_IMP }
        val targetPanel = engine.panels.first { it.def.floorIndex == betsy.floorIndex }
        targetPanel.state = PanelState.PAINTED
        betsy.x = targetPanel.def.x + targetPanel.def.width * 0.5f

        val events = engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertEquals(PanelState.SMUDGED, targetPanel.state)
        assertEquals(MusicCue.CHINESE, engine.activeMusicCue)
        assertTrue(events.any { it is GameEvent.HandprintSlap })
    }

    @Test
    fun peppermintCanePacifiesBetsyFor15SecondsAndAwards500Points() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 4)
        val betsy = engine.enemies.first { it.kind == EnemyKind.BETSY_IMP }
        engine.player.hasPeppermintCane = true
        engine.player.floorIndex = betsy.floorIndex
        engine.player.x = betsy.x
        engine.player.y = betsy.y
        val scoreBefore = engine.score

        val events = engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertFalse(engine.player.hasPeppermintCane)
        assertEquals(PaintWorld.PACIFY_DURATION, betsy.pacifiedTimer, 0.1f)
        assertEquals(scoreBefore + PaintWorld.PACIFY_BETSY_SCORE, engine.score)
        assertTrue(events.any { it is GameEvent.BetsyPacified })
        assertEquals(MusicCue.MARCH, engine.activeMusicCue)
    }

    @Test
    fun bucketBossPursuesAndGetsTrappedInPaintMixerFor12Seconds() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 6)
        val boss = engine.enemies.first { it.kind == EnemyKind.BUCKET_BOSS }
        val mixer = engine.mixers.first()

        // Position boss on mixer and Pip at mixer lever pressing USE
        boss.floorIndex = mixer.def.floorIndex
        boss.x = mixer.def.x
        boss.y = engine.house.floors[mixer.def.floorIndex].y

        engine.player.floorIndex = mixer.def.floorIndex
        engine.player.x = mixer.def.leverX
        engine.player.y = engine.house.floors[mixer.def.floorIndex].y
        val scoreBefore = engine.score

        val events = engine.step(PaintWorld.FIXED_STEP, InputSnapshot(usePressed = true))
        assertTrue(mixer.isSpinning)
        assertEquals(PaintWorld.MIXER_TRAP_DURATION, mixer.spinTimer, 0.1f)
        assertEquals(PaintWorld.MIXER_TRAP_DURATION, boss.trappedTimer, 0.1f)
        assertEquals(scoreBefore + PaintWorld.TRAP_BOSS_SCORE, engine.score)
        assertTrue(events.any { it is GameEvent.BossTrapped })
    }

    @Test
    fun bucketBossReleasesWhenMixerTimerExpires() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 6)
        val boss = engine.enemies.first { it.kind == EnemyKind.BUCKET_BOSS }
        val mixer = engine.mixers.first()
        mixer.trappedBossId = boss.id
        mixer.spinTimer = 0.03f
        boss.trappedMixerId = mixer.def.id
        boss.trappedTimer = 0.03f

        repeat(4) { engine.step(PaintWorld.FIXED_STEP, InputSnapshot()) }
        assertFalse(mixer.isSpinning)
        assertEquals(-1, mixer.trappedBossId)
        assertEquals(0f, boss.trappedTimer, 0.001f)
    }

    @Test
    fun losingAllBrushesTriggersGameOverAndTrepakCue() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 1, houseIndex = 1)
        val bucket = engine.enemies.first { it.kind == EnemyKind.SNATCH_BUCKET }
        // Leave 2 brushes; first hit triggers Trepak stinger, second triggers Game Over
        while (engine.brushes > 2) {
            engine.player.invulnTimer = 0f
            engine.player.floorIndex = bucket.floorIndex
            engine.player.x = bucket.x
            engine.player.y = bucket.y
            engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        }
        assertEquals(MusicCue.TREPAK, engine.activeMusicCue)

        engine.player.invulnTimer = 0f
        engine.player.x = bucket.x
        engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertEquals(1, engine.brushes)

        engine.player.invulnTimer = 0f
        engine.player.x = bucket.x
        engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertEquals(0, engine.brushes)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
    }

    @Test
    fun darkHouseUsesSugarPlumCueDuringCalmGameplay() {
        val engine = PaintEngine()
        engine.startNewCampaign(tier = 4, houseIndex = 1)
        // Pacify Betsy so Sugar Plum Fairy plays cleanly
        engine.enemies.filter { it.kind == EnemyKind.BETSY_IMP }.forEach { it.pacifiedTimer = 10f }
        engine.step(PaintWorld.FIXED_STEP, InputSnapshot())
        assertEquals(MusicCue.SUGARPLUM, engine.activeMusicCue)
    }
}
