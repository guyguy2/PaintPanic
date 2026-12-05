package com.happypuppy.paintpanic.data

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences
import com.happypuppy.paintpanic.sim.PaintSaveCodec
import com.happypuppy.paintpanic.sim.PersistedProgress
import com.happypuppy.paintpanic.sim.SettingsData

/**
 * Corruption-safe local Preferences persistence backed by PaintSaveCodec.
 */
class GameRepository {
    private val prefs: Preferences by lazy {
        Gdx.app.getPreferences(PREFS_NAME)
    }

    fun loadProgress(): PersistedProgress =
        try {
            val raw = prefs.getString(KEY_SAVE_DATA, "")
            PaintSaveCodec.decode(raw)
        } catch (_: Exception) {
            PersistedProgress()
        }

    fun saveProgress(progress: PersistedProgress) {
        try {
            prefs.putString(KEY_SAVE_DATA, PaintSaveCodec.encode(progress))
            prefs.flush()
        } catch (_: Exception) {
            // Ignore storage write errors gracefully
        }
    }

    fun saveSettings(current: PersistedProgress, settings: SettingsData): PersistedProgress {
        val updated = current.copy(settings = settings)
        saveProgress(updated)
        return updated
    }

    companion object {
        private const val PREFS_NAME = "paint_panic_prefs"
        private const val KEY_SAVE_DATA = "save_v1"
    }
}
