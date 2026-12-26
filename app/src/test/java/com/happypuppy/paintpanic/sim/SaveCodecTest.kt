package com.happypuppy.paintpanic.sim

import com.happypuppy.paintpanic.ui.AppBuildInfo
import com.happypuppy.paintpanic.ui.StartupSplashController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveCodecTest {

    @Test
    fun roundTripPreservesScoresUnlocksMottosAndSettings() {
        val mottos = MutableList(48) { it % 3 == 0 }
        val original = PersistedProgress(
            arcadeHighScore = 18450,
            classicHighScore = 9200,
            highestUnlockedHouseByTier = listOf(8, 5, 3, 2, 1, 4),
            mottoWordsUnlocked = mottos,
            selectedRuleset = Ruleset.CLASSIC_1983,
            selectedCrew = CrewMember.PABLO,
            settings = SettingsData(
                musicStyle = MusicStyle.POKEY_CLASSIC,
                soundEnabled = false,
                hapticsEnabled = true,
                controlLayout = ControlLayout.LEFT_ACTION_RIGHT_DPAD,
                reducedMotion = true,
            ),
        )
        val encoded = PaintSaveCodec.encode(original)
        val decoded = PaintSaveCodec.decode(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun decodeHandlesEmptyNullAndCorruptStringsGracefully() {
        assertEquals(PersistedProgress(), PaintSaveCodec.decode(null))
        assertEquals(PersistedProgress(), PaintSaveCodec.decode(""))
        assertEquals(PersistedProgress(), PaintSaveCodec.decode("garbled_data_123"))
        val partial = PaintSaveCodec.decode("v1|ah=abc;rs=UNKNOWN;un=99,-5;mt=bad")
        assertEquals(0, partial.arcadeHighScore)
        assertEquals(Ruleset.ARCADE_16BIT, partial.selectedRuleset)
        assertEquals(listOf(8, 1, 1, 1, 1, 1), partial.highestUnlockedHouseByTier)
        assertEquals(48, partial.mottoWordsUnlocked.size)
    }

    @Test
    fun resetProgressPreservesSettingsWhileClearingScoresAndUnlocks() {
        val engine = PaintEngine(
            initialProgress = PersistedProgress(
                arcadeHighScore = 5000,
                classicHighScore = 3000,
                highestUnlockedHouseByTier = listOf(4, 2, 1, 1, 1, 1),
                mottoWordsUnlocked = List(48) { true },
                settings = SettingsData(musicStyle = MusicStyle.POKEY_CLASSIC, reducedMotion = true),
            )
        )
        engine.resetProgressData()
        assertEquals(0, engine.progress.arcadeHighScore)
        assertEquals(0, engine.progress.classicHighScore)
        assertEquals(listOf(1, 1, 1, 1, 1, 1), engine.progress.highestUnlockedHouseByTier)
        assertTrue(engine.progress.mottoWordsUnlocked.none { it })
        assertEquals(MusicStyle.POKEY_CLASSIC, engine.progress.settings.musicStyle)
        assertTrue(engine.progress.settings.reducedMotion)
    }

    @Test
    fun startupSplashClampsColdStartFrameSpikeAndSupportsSkip() {
        val splash = StartupSplashController()
        // Huge 5.0s spike should clamp to 0.05s and keep splash active
        splash.step(5.0f, reducedMotion = false)
        assertTrue(splash.isActive)
        assertTrue(splash.skip())
        assertFalse(splash.isActive)
        assertFalse(splash.skip())
    }

    @Test
    fun startupSplashHonorsReducedMotion() {
        val splash = StartupSplashController()
        splash.step(0.05f, reducedMotion = true)
        assertEquals(1f, splash.contentAlpha, 0.001f)
        assertEquals(1f, splash.contentScale, 0.001f)
    }

    @Test
    fun startupSplashEntersRevealWindowWhileActiveSoTitleFadesInSmoothly() {
        val splash = StartupSplashController()
        val engine = PaintEngine()
        assertEquals(GamePhase.INTRO, engine.phase)

        // Step into the final fade-out reveal window (contentOutEnd = 0.22 + 0.90 + 0.14 = 1.26s)
        repeat(26) { // 26 * 0.05 = 1.30s
            splash.step(0.05f, reducedMotion = false)
            if (!splash.isActive || splash.isRevealingUnderlying) {
                engine.finishIntro()
            }
        }
        assertTrue("Splash should still be active during backdrop reveal", splash.isActive)
        assertTrue("Splash should be revealing underlying title screen", splash.isRevealingUnderlying)
        assertTrue("Backdrop alpha should be mid-fade", splash.backdropAlpha in 0.01f..0.99f)
        assertEquals(
            "Engine must already be in READY phase during reveal so title modal fades in smoothly",
            GamePhase.READY,
            engine.phase,
        )

        // Finish fade-out
        repeat(5) {
            splash.step(0.05f, reducedMotion = false)
        }
        assertFalse(splash.isActive)
        assertEquals(0f, splash.backdropAlpha, 0.001f)
    }

    @Test
    fun appBuildInfoProviderUsesCachedValueWithoutExtraQueries() {
        var reads = 0
        var cached = false
        val info = AppBuildInfo(
            versionName = "1.0.2",
            versionCode = 3L,
            systemReducedMotion = cached,
            systemReducedMotionProvider = {
                reads++
                cached
            },
        )
        assertFalse(info.systemReducedMotionProvider())
        cached = true
        assertTrue(info.systemReducedMotionProvider())
        assertEquals(2, reads)
    }

    @Test
    fun splitMix64IsDeterministic() {
        val a = SplitMix64(42L)
        val b = SplitMix64(42L)
        repeat(20) {
            assertEquals(a.nextLong(), b.nextLong())
        }
    }
}
