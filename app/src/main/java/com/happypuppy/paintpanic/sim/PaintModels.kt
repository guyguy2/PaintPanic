package com.happypuppy.paintpanic.sim

/**
 * Pure-Kotlin domain models, constants, and deterministic PRNG for Paint Panic.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
object PaintWorld {
    const val WORLD_W = 960f
    const val WORLD_H = 540f
    const val HUD_H = 52f
    const val STAGE_X = 12f
    const val STAGE_Y = 12f
    const val STAGE_W = 936f
    const val STAGE_H = 472f
    const val STAGE_RIGHT = STAGE_X + STAGE_W
    const val STAGE_TOP = STAGE_Y + STAGE_H

    const val FIXED_STEP = 1f / 60f
    const val MAX_DT = 0.05f
    const val MAX_SUBSTEPS = 4

    const val START_BRUSHES = 10
    const val CLEAR_BONUS_BRUSHES = 2
    const val MAX_DRY_CHARGES = 8
    const val PANEL_SCORE = 25
    const val ROOM_BONUS_SCORE = 200
    const val TIME_BONUS_PER_SEC = 20
    const val PACIFY_BETSY_SCORE = 500
    const val TRAP_BOSS_SCORE = 1000
    const val ROLLER_DURATION = 6.0f
    const val PACIFY_DURATION = 15.0f
    const val MIXER_TRAP_DURATION = 12.0f
}

enum class Ruleset(val label: String, val subtitle: String) {
    ARCADE_16BIT("ARCADE 16-BIT", "14u ladder snap, varnish sheen, headlamp sonar"),
    CLASSIC_1983("CLASSIC 1983", "6u snap, strict shafts, clear varnish, audio dark"),
}

enum class CrewMember(
    val displayName: String,
    val capColorHex: Int,
    val overallColorHex: Int,
) {
    PIP("Pip", 0xF8FAFC, 0x22D3EE),
    PENNY("Penny", 0xFDE047, 0xFB7185),
    PABLO("Pablo", 0x34D399, 0xF59E0B),
    PERCY("Percy", 0xA78BFA, 0x38BDF8),
}

enum class MusicStyle(val label: String) {
    ORCHESTRA_16BIT("16-Bit Orchestra"),
    POKEY_CLASSIC("Atari POKEY Classic"),
    OFF("Off"),
}

enum class ControlLayout(val label: String) {
    LEFT_DPAD_RIGHT_ACTION("Left D-Pad / Right Action"),
    LEFT_ACTION_RIGHT_DPAD("Left Action / Right D-Pad"),
}

enum class GamePhase {
    INTRO,
    READY,
    TIER_SELECT,
    MOTTO_GALLERY,
    PLAYING,
    PAUSED,
    HOUSE_COMPLETE,
    TIER_COMPLETE,
    GAME_OVER,
}

enum class PanelState {
    UNPAINTED,
    PAINTED,
    VARNISHED,
    SMUDGED,
}

enum class TwistType(val badgeLabel: String) {
    STANDARD("PRIMER COAT"),
    CLEAR_VARNISH("CLEAR VARNISH"),
    DRY_BRUSH("DRY BRUSH"),
    DIMMER_SWITCH("DARK HOUSE"),
    DOUBLE_COAT("VARNISH + DRY"),
    MASTER_DECORATOR("DARK + DRY");

    val usesClearVarnish: Boolean
        get() = this == CLEAR_VARNISH || this == DOUBLE_COAT

    val usesDryBrush: Boolean
        get() = this == DRY_BRUSH || this == DOUBLE_COAT || this == MASTER_DECORATOR

    val isDarkHouse: Boolean
        get() = this == DIMMER_SWITCH || this == MASTER_DECORATOR
}

enum class EnemyKind {
    ZIPPY_PINT,
    SNATCH_BUCKET,
    BETSY_IMP,
    BUCKET_BOSS,
}

enum class PickupKind {
    PAINT_ROLLER,
    PEPPERMINT_CANE,
}

enum class SteamPipePhase {
    IDLE,
    TELEGRAPH,
    ACTIVE,
}

enum class MusicCue {
    OVERTURE,
    MARCH,
    CHINESE,
    TREPAK,
    SUGARPLUM,
    FANFARE,
}

enum class PlayerAnim {
    IDLE,
    WALK,
    CLIMB,
    JUMP,
    PAINT,
    STUN,
    FALLING,
}

data class FloorDef(
    val floorIndex: Int,
    val y: Float,
    val leftX: Float,
    val rightX: Float,
    val roomBreaksX: List<Float> = emptyList(),
)

data class WallPanelDef(
    val id: Int,
    val floorIndex: Int,
    val roomId: Int,
    val x: Float,
    val width: Float,
    val coatColorHex: Int,
)

data class WallPanelState(
    val def: WallPanelDef,
    var state: PanelState = PanelState.UNPAINTED,
) {
    val isCleanlyCoated: Boolean
        get() = state == PanelState.PAINTED || state == PanelState.VARNISHED
}

data class LadderDef(
    val id: Int,
    val x: Float,
    val bottomFloor: Int,
    val topFloor: Int,
)

data class ElevatorShaftDef(
    val id: Int,
    val x: Float,
    val width: Float,
    val minFloor: Int,
    val maxFloor: Int,
    val speed: Float = 110f,
    val dwellSec: Float = 0.65f,
    val initialPhaseOffset: Float = 0f,
)

data class ElevatorCabState(
    val def: ElevatorShaftDef,
    var y: Float,
    var targetFloor: Int,
    var direction: Int,
    var dwellTimer: Float = 0f,
    var isMoving: Boolean = false,
)

data class SteamPipeDef(
    val id: Int,
    val floorIndex: Int,
    val x: Float,
    val side: Int = 1,
    val phaseOffset: Float = 0f,
)

data class SteamPipeState(
    val def: SteamPipeDef,
    var cycleTimer: Float = 0f,
    var phase: SteamPipePhase = SteamPipePhase.IDLE,
)

data class PaintVatDef(
    val id: Int,
    val floorIndex: Int,
    val x: Float,
)

data class PaintMixerDef(
    val id: Int,
    val floorIndex: Int,
    val x: Float,
    val leverX: Float,
)

data class PaintMixerState(
    val def: PaintMixerDef,
    var trappedBossId: Int = -1,
    var spinTimer: Float = 0f,
) {
    val isSpinning: Boolean
        get() = spinTimer > 0f
}

data class EnemySpawnDef(
    val id: Int,
    val kind: EnemyKind,
    val floorIndex: Int,
    val x: Float,
    val speed: Float,
    val initialDir: Int = 1,
)

data class HouseSpec(
    val tier: Int,
    val houseIndex: Int,
    val templateName: String,
    val tierName: String,
    val backdropKey: String,
    val twist: TwistType,
    val mottoWord: String,
    val timeLimitSec: Float,
    val floorHeight: Float,
    val panelHeight: Float,
    val spawnFloor: Int,
    val spawnX: Float,
    val floors: List<FloorDef>,
    val panels: List<WallPanelDef>,
    val ladders: List<LadderDef>,
    val elevators: List<ElevatorShaftDef>,
    val steamPipes: List<SteamPipeDef>,
    val paintVats: List<PaintVatDef>,
    val paintMixers: List<PaintMixerDef>,
    val enemies: List<EnemySpawnDef>,
    val windowPositions: List<Pair<Int, Float>>,
    val doorPositions: List<Pair<Int, Float>>,
) {
    val globalHouseIndex: Int
        get() = (tier - 1) * 8 + (houseIndex - 1)

    fun floorByIndex(index: Int): FloorDef = floors[index]
}

data class PlayerState(
    var x: Float = 100f,
    var y: Float = 32f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var floorIndex: Int = 0,
    var facing: Int = 1,
    var grounded: Boolean = true,
    var onLadderId: Int = -1,
    var onElevatorId: Int = -1,
    var fallingShaft: Boolean = false,
    var fallStartFloor: Int = 0,
    var stunTimer: Float = 0f,
    var invulnTimer: Float = 0f,
    var rollerTimer: Float = 0f,
    var hasPeppermintCane: Boolean = false,
    var brushCharges: Int = PaintWorld.MAX_DRY_CHARGES,
    var jumpBufferTimer: Float = 0f,
    var climbBufferTimer: Float = 0f,
    var paintFlashTimer: Float = 0f,
    var dryScrapeCooldown: Float = 0f,
    var anim: PlayerAnim = PlayerAnim.IDLE,
    var animTime: Float = 0f,
)

data class EnemyState(
    val id: Int,
    val kind: EnemyKind,
    var x: Float,
    var y: Float,
    var floorIndex: Int,
    var dir: Int,
    val speed: Float,
    var onLadderId: Int = -1,
    var onElevatorId: Int = -1,
    var pacifiedTimer: Float = 0f,
    var trappedMixerId: Int = -1,
    var trappedTimer: Float = 0f,
    var smudgeCooldown: Float = 0f,
    var bobPhase: Float = 0f,
    var animTime: Float = 0f,
) {
    val isIncapacitated: Boolean
        get() = pacifiedTimer > 0f || trappedTimer > 0f
}

data class PickupState(
    val id: Int,
    val kind: PickupKind,
    val floorIndex: Int,
    val x: Float,
    val y: Float,
    var age: Float = 0f,
)

data class InputSnapshot(
    var moveX: Float = 0f,
    var moveY: Float = 0f,
    var jumpPressed: Boolean = false,
    var usePressed: Boolean = false,
)

data class PickupSpawnState(
    var rollerSpawnTimer: Float = 6.5f,
    var caneSpawnTimer: Float = 3.5f,
    var nextPickupId: Int = 1,
)

sealed interface GameEvent {
    data class PanelCoated(val x: Float, val y: Float, val colorHex: Int, val wideRoller: Boolean) : GameEvent
    data object BrushDryScrape : GameEvent
    data class VatRefilled(val x: Float, val y: Float) : GameEvent
    data class RoomCompleted(val roomId: Int, val x: Float, val y: Float, val bonus: Int) : GameEvent
    data class DarkWallSonar(val x: Float, val y: Float, val panelState: PanelState) : GameEvent
    data object LadderStep : GameEvent
    data object JumpHop : GameEvent
    data class SteamHiss(val x: Float, val y: Float) : GameEvent
    data class SteamTrip(val x: Float, val y: Float) : GameEvent
    data class ElevatorBell(val x: Float, val y: Float) : GameEvent
    data object ShaftFallWhistle : GameEvent
    data class ShaftLandThud(val brushLost: Boolean) : GameEvent
    data class PintBuzzBonk(val brushLost: Boolean) : GameEvent
    data object BucketClangSteal : GameEvent
    data class RollerPickedUp(val x: Float, val y: Float) : GameEvent
    data object RollerSwallowed : GameEvent
    data class HandprintSlap(val x: Float, val y: Float) : GameEvent
    data object BetsyGiggle : GameEvent
    data class CandyCanePickedUp(val x: Float, val y: Float) : GameEvent
    data class BetsyPacified(val x: Float, val y: Float, val score: Int) : GameEvent
    data class MixerActivated(val x: Float, val y: Float) : GameEvent
    data class BossTrapped(val x: Float, val y: Float, val score: Int) : GameEvent
    data object TimerUrgentTick : GameEvent
    data object HouseCleared : GameEvent
    data object GameOver : GameEvent
}

data class SettingsData(
    val musicStyle: MusicStyle = MusicStyle.ORCHESTRA_16BIT,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val controlLayout: ControlLayout = ControlLayout.LEFT_DPAD_RIGHT_ACTION,
    val reducedMotion: Boolean = false,
)

data class PersistedProgress(
    val arcadeHighScore: Int = 0,
    val classicHighScore: Int = 0,
    val highestUnlockedHouseByTier: List<Int> = List(6) { 1 },
    val mottoWordsUnlocked: List<Boolean> = List(48) { false },
    val selectedRuleset: Ruleset = Ruleset.ARCADE_16BIT,
    val selectedCrew: CrewMember = CrewMember.PIP,
    val settings: SettingsData = SettingsData(),
) {
    fun unlockedHousesForTier(tier: Int): Int =
        highestUnlockedHouseByTier.getOrElse(tier - 1) { 1 }.coerceIn(1, 8)

    fun isHouseUnlocked(tier: Int, houseIndex: Int): Boolean =
        houseIndex in 1..unlockedHousesForTier(tier)

    fun isMottoWordUnlocked(tier: Int, houseIndex: Int): Boolean {
        val idx = (tier - 1) * 8 + (houseIndex - 1)
        return mottoWordsUnlocked.getOrElse(idx) { false }
    }

    fun highScoreFor(ruleset: Ruleset): Int = when (ruleset) {
        Ruleset.ARCADE_16BIT -> arcadeHighScore
        Ruleset.CLASSIC_1983 -> classicHighScore
    }
}

data class HouseCompleteSummary(
    val tier: Int,
    val houseIndex: Int,
    val tierName: String,
    val templateName: String,
    val timeRemainingSec: Int,
    val timeBonusScore: Int,
    val brushesEarned: Int,
    val totalScore: Int,
    val revealedWord: String,
    val fullMottoWords: List<String>,
    val mottoRevealedMask: List<Boolean>,
    val isTierFinal: Boolean,
)

/**
 * Deterministic 64-bit SplitMix64 PRNG so simulations and tests stay reproducible.
 */
class SplitMix64(seed: Long) {
    private var state: Long = seed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        val r = (nextLong() ushr 1) % bound.toLong()
        return r.toInt()
    }

    fun nextFloat(): Float {
        return ((nextLong() ushr 40) and 0xFFFFFFL).toFloat() / 16777216f
    }
}
