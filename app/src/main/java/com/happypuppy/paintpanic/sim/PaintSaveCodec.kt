package com.happypuppy.paintpanic.sim

/**
 * Corruption-safe pure-Kotlin persistence codec for Paint Panic.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
object PaintSaveCodec {
    private const val PREFIX = "v1|"

    fun encode(p: PersistedProgress): String {
        val unlocks = (0 until 6).joinToString(",") { p.unlockedHousesForTier(it + 1).toString() }
        val mottos = (0 until 48).joinToString("") { if (p.mottoWordsUnlocked.getOrElse(it) { false }) "1" else "0" }
        return buildString {
            append(PREFIX)
            append("ah=").append(p.arcadeHighScore).append(';')
            append("ch=").append(p.classicHighScore).append(';')
            append("un=").append(unlocks).append(';')
            append("mt=").append(mottos).append(';')
            append("rs=").append(p.selectedRuleset.name).append(';')
            append("cw=").append(p.selectedCrew.name).append(';')
            append("ms=").append(p.settings.musicStyle.name).append(';')
            append("se=").append(if (p.settings.soundEnabled) 1 else 0).append(';')
            append("he=").append(if (p.settings.hapticsEnabled) 1 else 0).append(';')
            append("cl=").append(p.settings.controlLayout.name).append(';')
            append("rm=").append(if (p.settings.reducedMotion) 1 else 0)
        }
    }

    fun decode(raw: String?): PersistedProgress {
        if (raw.isNullOrBlank() || !raw.startsWith(PREFIX)) return PersistedProgress()
        return try {
            val map = HashMap<String, String>(16)
            val body = raw.substring(PREFIX.length)
            for (entry in body.split(';')) {
                val eq = entry.indexOf('=')
                if (eq > 0) {
                    map[entry.substring(0, eq)] = entry.substring(eq + 1)
                }
            }
            val ah = map["ah"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val ch = map["ch"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0

            val unlockParts = map["un"]?.split(',') ?: emptyList()
            val unlocks = (0 until 6).map { idx ->
                unlockParts.getOrNull(idx)?.toIntOrNull()?.coerceIn(1, 8) ?: 1
            }

            val mottoRaw = map["mt"] ?: ""
            val mottos = (0 until 48).map { idx ->
                mottoRaw.getOrNull(idx) == '1'
            }

            val ruleset = parseEnum(map["rs"], Ruleset.ARCADE_16BIT)
            val crew = parseEnum(map["cw"], CrewMember.PIP)
            val musicStyle = parseEnum(map["ms"], MusicStyle.ORCHESTRA_16BIT)
            val soundEnabled = (map["se"] ?: "1") != "0"
            val hapticsEnabled = (map["he"] ?: "1") != "0"
            val controlLayout = parseEnum(map["cl"], ControlLayout.LEFT_DPAD_RIGHT_ACTION)
            val reducedMotion = (map["rm"] ?: "0") == "1"

            PersistedProgress(
                arcadeHighScore = ah,
                classicHighScore = ch,
                highestUnlockedHouseByTier = unlocks,
                mottoWordsUnlocked = mottos,
                selectedRuleset = ruleset,
                selectedCrew = crew,
                settings = SettingsData(
                    musicStyle = musicStyle,
                    soundEnabled = soundEnabled,
                    hapticsEnabled = hapticsEnabled,
                    controlLayout = controlLayout,
                    reducedMotion = reducedMotion,
                ),
            )
        } catch (_: Exception) {
            PersistedProgress()
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }
}
