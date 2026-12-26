package com.happypuppy.paintpanic.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.happypuppy.paintpanic.sim.ElevatorCabState
import com.happypuppy.paintpanic.sim.GameEvent
import com.happypuppy.paintpanic.sim.GamePhase
import com.happypuppy.paintpanic.sim.MusicCue
import com.happypuppy.paintpanic.sim.MusicStyle
import com.happypuppy.paintpanic.sim.PaintMixerState
import com.happypuppy.paintpanic.sim.SettingsData

/**
 * Cooldown-throttled 16-bit SFX pool, managed elevator/mixer loops,
 * live-switchable Nutcracker Suite (16-Bit Orchestra vs Atari POKEY Classic vs Off),
 * and reducedMotion-gated screen shake + haptics.
 */
class PaintAudioController {
    private val sfxMap = HashMap<String, Sound>(28)
    private val lastPlayTimeMs = HashMap<String, Long>(28)
    private val musicTracks = HashMap<String, Music>(12)
    private var activeMusicKey: String? = null

    private var elevatorHumSound: Sound? = null
    private var elevatorHumStreamId: Long = -1L
    private var mixerSpinSound: Sound? = null
    private var mixerSpinStreamId: Long = -1L

    var trauma: Float = 0f
        private set

    init {
        val sfxNames = listOf(
            "brush_wet_swish", "brush_dry_scrape", "roller_wide_coat", "vat_dip_glug",
            "room_complete_chord", "dark_wall_sonar", "ladder_clack", "jump_hop",
            "steam_hiss", "steam_trip", "elevator_bell", "shaft_fall_whistle",
            "shaft_land_thud", "pint_buzz_bonk", "bucket_clang_steal", "roller_pickup",
            "betsy_giggle", "handprint_slap", "candy_cane_pickup", "betsy_pacify_chime",
            "mixer_activate", "boss_trapped_bonus", "timer_urgent_tick", "ui_click",
            "elevator_hum_loop", "mixer_spin_loop",
        )
        for (name in sfxNames) {
            val f = Gdx.files.internal("sfx/$name.wav")
            if (f.exists()) {
                val snd = Gdx.audio.newSound(f)
                sfxMap[name] = snd
                if (name == "elevator_hum_loop") elevatorHumSound = snd
                if (name == "mixer_spin_loop") mixerSpinSound = snd
            }
        }

        val trackBases = listOf(
            "nutcracker_march",
            "nutcracker_trepak",
            "nutcracker_chinese",
            "nutcracker_overture",
            "nutcracker_sugarplum",
            "nutcracker_fanfare",
        )
        for (base in trackBases) {
            for (suffix in listOf("", "_pokey")) {
                val key = "$base$suffix"
                val f = Gdx.files.internal("music/$key.wav")
                if (f.exists()) {
                    musicTracks[key] = Gdx.audio.newMusic(f)
                }
            }
        }
    }

    fun stepJuice(
        dt: Float,
        phase: GamePhase,
        cue: MusicCue,
        cabs: List<ElevatorCabState>,
        mixers: List<PaintMixerState>,
        settings: SettingsData,
        effectiveReducedMotion: Boolean,
        introActive: Boolean,
    ) {
        if (effectiveReducedMotion) {
            trauma = 0f
        } else if (trauma > 0f) {
            trauma = (trauma - dt * 2.2f).coerceAtLeast(0f)
        }

        val allowLoops = phase == GamePhase.PLAYING && settings.soundEnabled && !introActive
        var anyMovingElevator = false
        if (allowLoops) {
            for (i in cabs.indices) {
                if (cabs[i].isMoving) {
                    anyMovingElevator = true
                    break
                }
            }
        }
        var anySpinningMixer = false
        if (allowLoops) {
            for (i in mixers.indices) {
                if (mixers[i].isSpinning) {
                    anySpinningMixer = true
                    break
                }
            }
        }

        elevatorHumStreamId = syncLoop(
            sound = elevatorHumSound,
            currentId = elevatorHumStreamId,
            active = anyMovingElevator,
            vol = 0.24f,
        )
        mixerSpinStreamId = syncLoop(
            sound = mixerSpinSound,
            currentId = mixerSpinStreamId,
            active = anySpinningMixer,
            vol = 0.42f,
        )

        val desiredTrack: String? = if (introActive || settings.musicStyle == MusicStyle.OFF || phase == GamePhase.PAUSED || phase == GamePhase.GAME_OVER) {
            null
        } else {
            val base = when (cue) {
                MusicCue.OVERTURE -> "nutcracker_overture"
                MusicCue.MARCH -> "nutcracker_march"
                MusicCue.CHINESE -> "nutcracker_chinese"
                MusicCue.TREPAK -> "nutcracker_trepak"
                MusicCue.SUGARPLUM -> "nutcracker_sugarplum"
                MusicCue.FANFARE -> "nutcracker_fanfare"
            }
            if (settings.musicStyle == MusicStyle.POKEY_CLASSIC) "${base}_pokey" else base
        }
        syncMusic(desiredTrack)
    }

    fun handleEvents(
        events: List<GameEvent>,
        settings: SettingsData,
        effectiveReducedMotion: Boolean,
    ) {
        for (ev in events) {
            when (ev) {
                is GameEvent.PanelCoated -> {
                    val key = if (ev.wideRoller) "roller_wide_coat" else "brush_wet_swish"
                    playSfx(key, 0.60f, 50L, settings)
                }
                GameEvent.BrushDryScrape -> playSfx("brush_dry_scrape", 0.72f, 180L, settings)
                is GameEvent.VatRefilled -> playSfx("vat_dip_glug", 0.85f, 160L, settings)
                is GameEvent.RoomCompleted -> {
                    playSfx("room_complete_chord", 0.88f, 180L, settings)
                    vibrate(25, settings)
                }
                is GameEvent.DarkWallSonar -> playSfx("dark_wall_sonar", 0.55f, 220L, settings)
                GameEvent.LadderStep -> playSfx("ladder_clack", 0.42f, 65L, settings)
                GameEvent.JumpHop -> playSfx("jump_hop", 0.65f, 80L, settings)
                is GameEvent.SteamHiss -> playSfx("steam_hiss", 0.68f, 260L, settings)
                is GameEvent.SteamTrip -> {
                    playSfx("steam_trip", 0.85f, 150L, settings)
                    addTrauma(0.35f, effectiveReducedMotion)
                    vibrate(30, settings)
                }
                is GameEvent.ElevatorBell -> playSfx("elevator_bell", 0.52f, 220L, settings)
                GameEvent.ShaftFallWhistle -> playSfx("shaft_fall_whistle", 0.88f, 200L, settings)
                is GameEvent.ShaftLandThud -> {
                    playSfx("shaft_land_thud", 0.90f, 180L, settings)
                    addTrauma(0.65f, effectiveReducedMotion)
                    vibrate(45, settings)
                }
                is GameEvent.PintBuzzBonk -> {
                    playSfx("pint_buzz_bonk", 0.82f, 120L, settings)
                    addTrauma(0.42f, effectiveReducedMotion)
                    vibrate(35, settings)
                }
                GameEvent.BucketClangSteal -> {
                    playSfx("bucket_clang_steal", 0.92f, 160L, settings)
                    addTrauma(0.55f, effectiveReducedMotion)
                    vibrate(45, settings)
                }
                is GameEvent.RollerPickedUp -> playSfx("roller_pickup", 0.85f, 150L, settings)
                GameEvent.RollerSwallowed -> playSfx("bucket_clang_steal", 0.65f, 140L, settings)
                is GameEvent.HandprintSlap -> playSfx("handprint_slap", 0.78f, 120L, settings)
                GameEvent.BetsyGiggle -> playSfx("betsy_giggle", 0.72f, 600L, settings)
                is GameEvent.CandyCanePickedUp -> playSfx("candy_cane_pickup", 0.85f, 150L, settings)
                is GameEvent.BetsyPacified -> {
                    playSfx("betsy_pacify_chime", 0.90f, 220L, settings)
                    vibrate(30, settings)
                }
                is GameEvent.MixerActivated -> playSfx("mixer_activate", 0.85f, 180L, settings)
                is GameEvent.BossTrapped -> {
                    playSfx("boss_trapped_bonus", 0.95f, 250L, settings)
                    addTrauma(0.40f, effectiveReducedMotion)
                    vibrate(45, settings)
                }
                GameEvent.TimerUrgentTick -> playSfx("timer_urgent_tick", 0.70f, 450L, settings)
                GameEvent.HouseCleared, GameEvent.GameOver -> Unit
            }
        }
    }

    fun playUiClick(settings: SettingsData) {
        playSfx("ui_click", 0.65f, 45L, settings)
    }

    fun stopAllLoopsAndMusic() {
        elevatorHumStreamId = syncLoop(elevatorHumSound, elevatorHumStreamId, false, 0f)
        mixerSpinStreamId = syncLoop(mixerSpinSound, mixerSpinStreamId, false, 0f)
        syncMusic(null)
    }

    private fun syncLoop(
        sound: Sound?,
        currentId: Long,
        active: Boolean,
        vol: Float,
    ): Long {
        if (sound == null) return currentId
        if (active && currentId < 0L) {
            return sound.loop(vol)
        } else if (!active && currentId >= 0L) {
            sound.stop(currentId)
            return -1L
        }
        return currentId
    }

    private fun playSfx(name: String, volume: Float, cooldownMs: Long, settings: SettingsData) {
        if (!settings.soundEnabled) return
        val snd = sfxMap[name] ?: return
        val now = System.currentTimeMillis()
        val prev = lastPlayTimeMs[name] ?: 0L
        if (now - prev < cooldownMs) return
        lastPlayTimeMs[name] = now
        snd.play(volume)
    }

    private fun syncMusic(desired: String?) {
        if (activeMusicKey == desired) return
        activeMusicKey?.let { oldKey ->
            musicTracks[oldKey]?.stop()
        }
        activeMusicKey = desired
        if (desired != null) {
            musicTracks[desired]?.apply {
                isLooping = !desired.startsWith("nutcracker_fanfare")
                volume = 0.52f
                play()
            }
        }
    }

    private fun addTrauma(amount: Float, reducedMotion: Boolean) {
        if (reducedMotion) return
        trauma = (trauma + amount).coerceAtMost(1f)
    }

    private fun vibrate(ms: Int, settings: SettingsData) {
        if (!settings.hapticsEnabled) return
        try {
            Gdx.input.vibrate(ms)
        } catch (_: Exception) {
            // Safe fallback on devices without vibrator
        }
    }

    fun dispose() {
        stopAllLoopsAndMusic()
        sfxMap.values.forEach { it.dispose() }
        sfxMap.clear()
        musicTracks.values.forEach { it.dispose() }
        musicTracks.clear()
    }
}
