package com.happypuppy.paintpanic.sim

import kotlin.math.ceil
import kotlin.math.min

/**
 * Pure-Kotlin fixed-timestep simulation engine for Paint Panic.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
class PaintEngine(
    initialProgress: PersistedProgress = PersistedProgress(),
    seed: Long = 19830901L,
) {
    var progress: PersistedProgress = initialProgress
        private set

    var phase: GamePhase = GamePhase.INTRO
        private set

    var ruleset: Ruleset = initialProgress.selectedRuleset
    var selectedCrew: CrewMember = initialProgress.selectedCrew
    var selectedTier: Int = 1
        private set
    var selectedHouseIndex: Int = 1
        private set

    var house: HouseSpec = HouseCatalog.getHouse(1, 1)
        private set

    var score: Int = 0
        private set
    var brushes: Int = PaintWorld.START_BRUSHES
        private set
    var timeRemaining: Float = house.timeLimitSec
        private set
    var roomCombo: Int = 0
        private set

    val player: PlayerState = PlayerState()
    val panels: MutableList<WallPanelState> = mutableListOf()
    val cabs: MutableList<ElevatorCabState> = mutableListOf()
    val pipes: MutableList<SteamPipeState> = mutableListOf()
    val mixers: MutableList<PaintMixerState> = mutableListOf()
    val enemies: MutableList<EnemyState> = mutableListOf()
    val pickups: MutableList<PickupState> = mutableListOf()

    var lastCompleteSummary: HouseCompleteSummary? = null
        private set

    var activeMusicCue: MusicCue = MusicCue.OVERTURE
        private set

    private val completedRooms = mutableSetOf<Int>()
    private val rng = SplitMix64(seed)
    private var accumulator: Float = 0f
    private var sonarTimer: Float = 0.8f
    private val pickupSpawnState = PickupSpawnState(
        rollerSpawnTimer = 7.5f,
        caneSpawnTimer = 4.0f,
        nextPickupId = 1,
    )
    private var brushLostStingerTimer: Float = 0f
    private var lastUrgentSecond: Int = -1
    private val eventQueue = mutableListOf<GameEvent>()

    private var houseStartScore: Int = 0
    private var houseStartBrushes: Int = PaintWorld.START_BRUSHES
    private var pendingJumpPressed: Boolean = false
    private var pendingUsePressed: Boolean = false
    private val stepInput = InputSnapshot()

    private val onBrushLostCallback: () -> Unit = { handleBrushLost() }
    private val onComboBreakCallback: () -> Unit = { roomCombo = 0 }
    private val onPaintingScoreCallback: (Int) -> Unit = { pts ->
        val mult = if (ruleset == Ruleset.ARCADE_16BIT && pts == PaintWorld.ROOM_BONUS_SCORE) {
            roomCombo++
            1 + (roomCombo - 1).coerceAtMost(2)
        } else {
            1
        }
        score += pts * mult
    }
    private val onEnemyScoreCallback: (Int) -> Unit = { pts -> score += pts }

    fun finishIntro() {
        if (phase == GamePhase.INTRO) {
            phase = GamePhase.READY
            activeMusicCue = MusicCue.OVERTURE
        }
    }

    fun openTierSelect() {
        phase = GamePhase.TIER_SELECT
        activeMusicCue = MusicCue.OVERTURE
    }

    fun openMottoGallery() {
        phase = GamePhase.MOTTO_GALLERY
        activeMusicCue = MusicCue.OVERTURE
    }

    fun returnToMenu() {
        clearPendingInput()
        phase = GamePhase.READY
        activeMusicCue = MusicCue.OVERTURE
    }

    fun pauseGame() {
        if (phase == GamePhase.PLAYING) {
            clearPendingInput()
            phase = GamePhase.PAUSED
        }
    }

    fun resumeGame() {
        if (phase == GamePhase.PAUSED) {
            clearPendingInput()
            phase = GamePhase.PLAYING
        }
    }

    fun startNewCampaign(
        tier: Int = 1,
        houseIndex: Int = 1,
        chosenRuleset: Ruleset = ruleset,
        chosenCrew: CrewMember = selectedCrew,
    ) {
        ruleset = chosenRuleset
        selectedCrew = chosenCrew
        score = 0
        brushes = PaintWorld.START_BRUSHES
        houseStartScore = 0
        houseStartBrushes = PaintWorld.START_BRUSHES
        loadHouse(tier, houseIndex)
        phase = GamePhase.PLAYING
    }

    fun restartCurrentHouse() {
        if (phase == GamePhase.GAME_OVER) {
            score = 0
            brushes = PaintWorld.START_BRUSHES
            houseStartScore = 0
            houseStartBrushes = PaintWorld.START_BRUSHES
        } else {
            score = houseStartScore
            brushes = houseStartBrushes
        }
        loadHouse(selectedTier, selectedHouseIndex)
        phase = GamePhase.PLAYING
    }

    fun advanceNextHouse() {
        val nextH = if (selectedHouseIndex < 8) selectedHouseIndex + 1 else 1
        val nextT = if (selectedHouseIndex < 8) selectedTier else (selectedTier % 6) + 1
        houseStartScore = score
        houseStartBrushes = brushes
        loadHouse(nextT, nextH)
        phase = GamePhase.PLAYING
    }

    fun updateSettings(newSettings: SettingsData) {
        progress = progress.copy(settings = newSettings)
    }

    fun updateSelectionProgress(chosenRuleset: Ruleset, chosenCrew: CrewMember) {
        ruleset = chosenRuleset
        selectedCrew = chosenCrew
        progress = progress.copy(selectedRuleset = chosenRuleset, selectedCrew = chosenCrew)
    }

    fun resetProgressData() {
        score = 0
        houseStartScore = 0
        progress = PersistedProgress(
            selectedRuleset = ruleset,
            selectedCrew = selectedCrew,
            settings = progress.settings,
        )
    }

    private fun clearPendingInput() {
        pendingJumpPressed = false
        pendingUsePressed = false
    }

    fun loadHouse(tier: Int, houseIndex: Int) {
        selectedTier = tier.coerceIn(1, 6)
        selectedHouseIndex = houseIndex.coerceIn(1, 8)
        house = HouseCatalog.getHouse(selectedTier, selectedHouseIndex)

        timeRemaining = house.timeLimitSec
        roomCombo = 0
        accumulator = 0f
        clearPendingInput()
        sonarTimer = 0.8f
        pickupSpawnState.rollerSpawnTimer = 6.5f
        pickupSpawnState.caneSpawnTimer = 3.5f
        brushLostStingerTimer = 0f
        lastUrgentSecond = -1
        completedRooms.clear()
        eventQueue.clear()

        // Reset player
        player.x = house.spawnX
        player.y = house.floors[house.spawnFloor].y
        player.vx = 0f
        player.vy = 0f
        player.floorIndex = house.spawnFloor
        player.facing = 1
        player.grounded = true
        player.onLadderId = -1
        player.onElevatorId = -1
        player.fallingShaft = false
        player.fallStartFloor = 0
        player.stunTimer = 0f
        player.invulnTimer = 0f
        player.rollerTimer = 0f
        player.hasPeppermintCane = false
        player.brushCharges = PaintWorld.MAX_DRY_CHARGES
        player.jumpBufferTimer = 0f
        player.climbBufferTimer = 0f
        player.paintFlashTimer = 0f
        player.dryScrapeCooldown = 0f
        player.anim = PlayerAnim.IDLE
        player.animTime = 0f

        panels.clear()
        for (def in house.panels) {
            panels.add(WallPanelState(def = def, state = PanelState.UNPAINTED))
        }

        cabs.clear()
        for (def in house.elevators) {
            val span = (def.maxFloor - def.minFloor).coerceAtLeast(1)
            val startFloor = ((def.initialPhaseOffset * 1.3f).toInt() % (span + 1)).coerceIn(def.minFloor, def.maxFloor)
            cabs.add(
                ElevatorCabState(
                    def = def,
                    y = house.floors[startFloor].y,
                    targetFloor = startFloor,
                    direction = if (startFloor >= def.maxFloor) -1 else 1,
                    dwellTimer = def.dwellSec * 0.5f,
                    isMoving = false,
                )
            )
        }

        pipes.clear()
        for (def in house.steamPipes) {
            pipes.add(
                SteamPipeState(
                    def = def,
                    cycleTimer = def.phaseOffset % MovementAndHazards.PIPE_CYCLE_SEC,
                    phase = SteamPipePhase.IDLE,
                )
            )
        }

        mixers.clear()
        for (def in house.paintMixers) {
            mixers.add(PaintMixerState(def = def))
        }

        enemies.clear()
        for (def in house.enemies) {
            enemies.add(
                EnemyState(
                    id = def.id,
                    kind = def.kind,
                    x = def.x,
                    y = house.floors[def.floorIndex].y,
                    floorIndex = def.floorIndex,
                    dir = def.initialDir,
                    speed = def.speed,
                    bobPhase = def.id * 0.9f,
                )
            )
        }

        pickups.clear()
        updateMusicCue()
    }

    fun step(rawDt: Float, input: InputSnapshot): List<GameEvent> {
        eventQueue.clear()
        if (phase != GamePhase.PLAYING) {
            clearPendingInput()
            updateMusicCue()
            return eventQueue
        }

        if (input.jumpPressed) pendingJumpPressed = true
        if (input.usePressed) pendingUsePressed = true

        val clampedDt = min(rawDt.coerceAtLeast(0f), PaintWorld.MAX_DT)
        accumulator += clampedDt
        var substeps = 0
        while (accumulator >= PaintWorld.FIXED_STEP && substeps < PaintWorld.MAX_SUBSTEPS) {
            stepInput.moveX = input.moveX
            stepInput.moveY = input.moveY
            stepInput.jumpPressed = pendingJumpPressed
            stepInput.usePressed = pendingUsePressed
            pendingJumpPressed = false
            pendingUsePressed = false
            stepFixed(PaintWorld.FIXED_STEP, stepInput)
            accumulator -= PaintWorld.FIXED_STEP
            substeps++
            if (phase != GamePhase.PLAYING) break
        }
        updateMusicCue()
        return eventQueue
    }

    private fun stepFixed(dt: Float, input: InputSnapshot) {
        brushLostStingerTimer = (brushLostStingerTimer - dt).coerceAtLeast(0f)

        val prevTime = timeRemaining
        timeRemaining = (timeRemaining - dt).coerceAtLeast(0f)
        val wholeSec = ceil(timeRemaining.toDouble()).toInt()
        if (timeRemaining > 0f && wholeSec in 1..15 && wholeSec != lastUrgentSecond && prevTime > timeRemaining) {
            lastUrgentSecond = wholeSec
            eventQueue.add(GameEvent.TimerUrgentTick)
        }

        MovementAndHazards.stepElevators(dt, house, cabs, eventQueue)
        MovementAndHazards.stepSteamPipes(dt, house, pipes, eventQueue)
        MovementAndHazards.stepPlayer(
            dt = dt,
            ruleset = ruleset,
            house = house,
            player = player,
            cabs = cabs,
            pipes = pipes,
            input = input,
            events = eventQueue,
            onBrushLost = onBrushLostCallback,
            onComboBreak = onComboBreakCallback,
        )

        sonarTimer = PaintingSystem.stepPainting(
            dt = dt,
            house = house,
            player = player,
            panels = panels,
            completedRooms = completedRooms,
            input = input,
            sonarTimer = sonarTimer,
            events = eventQueue,
            onScore = onPaintingScoreCallback,
        )

        EnemyAndTrapAi.stepEnemiesAndPickups(
            dt = dt,
            ruleset = ruleset,
            house = house,
            player = player,
            panels = panels,
            cabs = cabs,
            mixers = mixers,
            enemies = enemies,
            pickups = pickups,
            input = input,
            rng = rng,
            spawnState = pickupSpawnState,
            events = eventQueue,
            onBrushLost = onBrushLostCallback,
            onScore = onEnemyScoreCallback,
            onComboBreak = onComboBreakCallback,
        )

        if (brushes <= 0 || timeRemaining <= 0f) {
            triggerGameOver()
            return
        }

        if (PaintingSystem.isHouseComplete(panels)) {
            triggerHouseComplete()
        }
    }

    private fun handleBrushLost() {
        brushes = (brushes - 1).coerceAtLeast(0)
        brushLostStingerTimer = 3.2f
    }

    private fun triggerGameOver() {
        recordHighScore()
        phase = GamePhase.GAME_OVER
        eventQueue.add(GameEvent.GameOver)
    }

    private fun triggerHouseComplete() {
        val remSec = ceil(timeRemaining.toDouble()).toInt().coerceAtLeast(0)
        val timeBonus = remSec * PaintWorld.TIME_BONUS_PER_SEC
        score += timeBonus
        brushes += PaintWorld.CLEAR_BONUS_BRUSHES

        val unlockedList = progress.highestUnlockedHouseByTier.toMutableList()
        while (unlockedList.size < 6) unlockedList.add(1)
        val tierIdx = selectedTier - 1
        if (selectedHouseIndex < 8) {
            unlockedList[tierIdx] = maxOf(unlockedList[tierIdx], selectedHouseIndex + 1).coerceIn(1, 8)
        } else {
            unlockedList[tierIdx] = 8
        }

        val mottos = progress.mottoWordsUnlocked.toMutableList()
        while (mottos.size < 48) mottos.add(false)
        mottos[house.globalHouseIndex] = true

        progress = progress.copy(
            highestUnlockedHouseByTier = unlockedList,
            mottoWordsUnlocked = mottos,
        )
        recordHighScore()

        val tierSpec = HouseCatalog.tierSpec(selectedTier)
        val tierMask = (0 until 8).map { mottos[(selectedTier - 1) * 8 + it] }
        val isTierFinal = selectedHouseIndex == 8
        lastCompleteSummary = HouseCompleteSummary(
            tier = selectedTier,
            houseIndex = selectedHouseIndex,
            tierName = house.tierName,
            templateName = house.templateName,
            timeRemainingSec = remSec,
            timeBonusScore = timeBonus,
            brushesEarned = PaintWorld.CLEAR_BONUS_BRUSHES,
            totalScore = score,
            revealedWord = house.mottoWord,
            fullMottoWords = tierSpec.mottoWords,
            mottoRevealedMask = tierMask,
            isTierFinal = isTierFinal,
        )

        phase = if (isTierFinal) GamePhase.TIER_COMPLETE else GamePhase.HOUSE_COMPLETE
        eventQueue.add(GameEvent.HouseCleared)
    }

    private fun recordHighScore() {
        progress = when (ruleset) {
            Ruleset.ARCADE_16BIT ->
                if (score > progress.arcadeHighScore) progress.copy(arcadeHighScore = score) else progress
            Ruleset.CLASSIC_1983 ->
                if (score > progress.classicHighScore) progress.copy(classicHighScore = score) else progress
        }
    }

    private fun updateMusicCue() {
        activeMusicCue = when (phase) {
            GamePhase.INTRO, GamePhase.READY, GamePhase.TIER_SELECT, GamePhase.MOTTO_GALLERY -> MusicCue.OVERTURE
            GamePhase.HOUSE_COMPLETE, GamePhase.TIER_COMPLETE -> MusicCue.FANFARE
            GamePhase.PAUSED, GamePhase.GAME_OVER -> activeMusicCue
            GamePhase.PLAYING -> {
                var betsyActive = false
                for (i in enemies.indices) {
                    val e = enemies[i]
                    if (e.kind == EnemyKind.BETSY_IMP && !e.isIncapacitated) {
                        betsyActive = true
                        break
                    }
                }
                when {
                    brushLostStingerTimer > 0f || timeRemaining <= 30f -> MusicCue.TREPAK
                    betsyActive -> MusicCue.CHINESE
                    house.twist.isDarkHouse -> MusicCue.SUGARPLUM
                    else -> MusicCue.MARCH
                }
            }
        }
    }

    val paintedPercent: Int
        get() {
            if (panels.isEmpty()) return 0
            return (PaintingSystem.coatedCount(panels) * 100) / panels.size
        }
}
