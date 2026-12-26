package com.happypuppy.paintpanic

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.paintpanic.audio.PaintAudioController
import com.happypuppy.paintpanic.data.GameRepository
import com.happypuppy.paintpanic.input.PaintInputController
import com.happypuppy.paintpanic.render.HouseAndEntityRenderer
import com.happypuppy.paintpanic.render.NeighborhoodBackdropRenderer
import com.happypuppy.paintpanic.render.PaintSprites
import com.happypuppy.paintpanic.sim.ControlLayout
import com.happypuppy.paintpanic.sim.CrewMember
import com.happypuppy.paintpanic.sim.GamePhase
import com.happypuppy.paintpanic.sim.InputSnapshot
import com.happypuppy.paintpanic.sim.MusicStyle
import com.happypuppy.paintpanic.sim.PaintEngine
import com.happypuppy.paintpanic.sim.PaintWorld
import com.happypuppy.paintpanic.ui.AppBuildInfo
import com.happypuppy.paintpanic.ui.HudAction
import com.happypuppy.paintpanic.ui.ModalOverlay
import com.happypuppy.paintpanic.ui.PaintHudAndModals
import com.happypuppy.paintpanic.ui.SafeAreaInsets
import com.happypuppy.paintpanic.ui.StartupSplashController
import kotlin.math.abs

/**
 * Thin libGDX ApplicationAdapter wiring ExtendViewport(960f, 540f),
 * pure-Kotlin PaintEngine, painters, input isolation, adaptive audio, and lifecycle hygiene.
 */
class PaintPanicGdxGame(
    private val buildInfo: AppBuildInfo = AppBuildInfo(),
    private val onRateApp: () -> Unit = {},
    private val onPrivacyPolicy: () -> Unit = {},
    private val onFirstFrameRendered: () -> Unit = {},
    private val readSafeAreaPixels: (IntArray) -> Unit = { it.fill(0) },
) : ApplicationAdapter() {

    private lateinit var viewport: ExtendViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer
    private lateinit var sprites: PaintSprites
    private lateinit var backdropRenderer: NeighborhoodBackdropRenderer
    private lateinit var houseRenderer: HouseAndEntityRenderer
    private lateinit var inputController: PaintInputController
    private lateinit var audioController: PaintAudioController
    private lateinit var hud: PaintHudAndModals
    private lateinit var repository: GameRepository
    private lateinit var engine: PaintEngine
    private val splashController = StartupSplashController()
    private val inputLayout = GlyphLayout()
    private val emptyInput = InputSnapshot()
    private val safeInsetsPx = IntArray(4)
    private val safeInsets = SafeAreaInsets()

    private var notifiedFirstFrame = false

    override fun create() {
        viewport = ExtendViewport(PaintWorld.WORLD_W, PaintWorld.WORLD_H)
        batch = SpriteBatch()
        shapes = ShapeRenderer()
        sprites = PaintSprites()
        backdropRenderer = NeighborhoodBackdropRenderer(sprites)
        houseRenderer = HouseAndEntityRenderer(sprites)
        inputController = PaintInputController()
        audioController = PaintAudioController()
        hud = PaintHudAndModals(sprites, buildInfo)
        repository = GameRepository()

        engine = PaintEngine(initialProgress = repository.loadProgress())

        Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.inputProcessor = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                val action = hud.handleTouchDown(viewport, screenX, screenY, engine, splashController.isActive)
                if (action != null) {
                    applyHudAction(action)
                    return true
                }
                if (!splashController.isActive && !hud.isBlockingGameplayInput && engine.phase == GamePhase.PLAYING) {
                    return inputController.onTouchDown(viewport, screenX, screenY, pointer)
                }
                return hud.isBlockingGameplayInput
            }

            override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
                if (!splashController.isActive && !hud.isBlockingGameplayInput && engine.phase == GamePhase.PLAYING) {
                    return inputController.onTouchDragged(viewport, screenX, screenY, pointer)
                }
                return false
            }

            override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                inputController.onTouchUp(pointer)
                return false
            }

            override fun keyDown(keycode: Int): Boolean {
                if (splashController.isActive) {
                    if (keycode == Input.Keys.SPACE || keycode == Input.Keys.ENTER || keycode == Input.Keys.ESCAPE) {
                        applyHudAction(HudAction.SkipIntro)
                        return true
                    }
                    return true
                }
                if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE || keycode == Input.Keys.P) {
                    if (hud.modalOverlay != ModalOverlay.NONE) {
                        hud.closeOverlay()
                        return true
                    }
                    when (engine.phase) {
                        GamePhase.PLAYING -> {
                            engine.pauseGame()
                            inputController.clearAll()
                            return true
                        }
                        GamePhase.PAUSED -> {
                            engine.resumeGame()
                            return true
                        }
                        GamePhase.TIER_SELECT, GamePhase.MOTTO_GALLERY -> {
                            engine.returnToMenu()
                            return true
                        }
                        else -> Unit
                    }
                }
                return false
            }
        }
    }

    private fun applyHudAction(action: HudAction) {
        audioController.playUiClick(engine.progress.settings)
        when (action) {
            HudAction.SkipIntro -> {
                if (splashController.skip()) {
                    engine.finishIntro()
                }
            }
            HudAction.Play -> {
                houseRenderer.resetFx()
                inputController.clearAll()
                engine.startNewCampaign(tier = 1, houseIndex = 1)
            }
            is HudAction.StartHouse -> {
                houseRenderer.resetFx()
                inputController.clearAll()
                engine.startNewCampaign(tier = action.tier, houseIndex = action.houseIndex)
            }
            is HudAction.SelectRuleset -> {
                engine.updateSelectionProgress(action.ruleset, engine.selectedCrew)
                repository.saveProgress(engine.progress)
            }
            HudAction.CycleCrew -> {
                val all = CrewMember.entries
                val next = all[(engine.selectedCrew.ordinal + 1) % all.size]
                engine.updateSelectionProgress(engine.ruleset, next)
                repository.saveProgress(engine.progress)
            }
            HudAction.OpenTierSelect -> {
                hud.setTierTab(engine.selectedTier)
                engine.openTierSelect()
            }
            HudAction.OpenMottoGallery -> engine.openMottoGallery()
            HudAction.OpenSettings, HudAction.OpenAbout, HudAction.CloseOverlay -> Unit
            HudAction.BackToMenu -> {
                inputController.clearAll()
                engine.returnToMenu()
            }
            HudAction.Pause -> {
                inputController.clearAll()
                engine.pauseGame()
            }
            HudAction.Resume -> {
                inputController.clearAll()
                engine.resumeGame()
            }
            HudAction.Restart -> {
                houseRenderer.resetFx()
                inputController.clearAll()
                engine.restartCurrentHouse()
            }
            HudAction.NextHouse -> {
                houseRenderer.resetFx()
                inputController.clearAll()
                engine.advanceNextHouse()
            }
            HudAction.CycleMusicStyle -> {
                val cur = engine.progress.settings
                val all = MusicStyle.entries
                val next = all[(cur.musicStyle.ordinal + 1) % all.size]
                val updated = cur.copy(musicStyle = next)
                engine.updateSettings(updated)
                repository.saveProgress(engine.progress)
            }
            HudAction.ToggleSound -> {
                val cur = engine.progress.settings
                engine.updateSettings(cur.copy(soundEnabled = !cur.soundEnabled))
                repository.saveProgress(engine.progress)
            }
            HudAction.ToggleHaptics -> {
                val cur = engine.progress.settings
                engine.updateSettings(cur.copy(hapticsEnabled = !cur.hapticsEnabled))
                repository.saveProgress(engine.progress)
            }
            HudAction.ToggleControlLayout -> {
                val cur = engine.progress.settings
                val next = if (cur.controlLayout == ControlLayout.LEFT_DPAD_RIGHT_ACTION) {
                    ControlLayout.LEFT_ACTION_RIGHT_DPAD
                } else {
                    ControlLayout.LEFT_DPAD_RIGHT_ACTION
                }
                engine.updateSettings(cur.copy(controlLayout = next))
                repository.saveProgress(engine.progress)
            }
            HudAction.ToggleReducedMotion -> {
                val cur = engine.progress.settings
                engine.updateSettings(cur.copy(reducedMotion = !cur.reducedMotion))
                repository.saveProgress(engine.progress)
            }
            HudAction.RequestResetProgress, HudAction.CancelResetProgress -> Unit
            HudAction.ConfirmResetProgress -> {
                engine.resetProgressData()
                repository.saveProgress(engine.progress)
            }
            HudAction.RateApp -> onRateApp()
            HudAction.OpenPrivacyPolicy -> onPrivacyPolicy()
        }
    }

    override fun render() {
        val rawDt = Gdx.graphics.deltaTime
        val sysReduced = buildInfo.systemReducedMotionProvider()
        val effectiveReduced = engine.progress.settings.reducedMotion || sysReduced

        if (splashController.isActive) {
            splashController.step(rawDt, effectiveReduced)
            if (!splashController.isActive || splashController.isRevealingUnderlying) {
                engine.finishIntro()
            }
        }

        val leftX = (PaintWorld.WORLD_W - viewport.worldWidth) * 0.5f
        val bottomY = (PaintWorld.WORLD_H - viewport.worldHeight) * 0.5f
        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight

        readSafeAreaPixels(safeInsetsPx)
        safeInsets.setFromPixels(
            leftPx = safeInsetsPx[0],
            rightPx = safeInsetsPx[1],
            topPx = safeInsetsPx[2],
            bottomPx = safeInsetsPx[3],
            screenW = viewport.screenWidth,
            screenH = viewport.screenHeight,
            worldW = worldW,
            worldH = worldH,
        )

        inputController.updateLayout(leftX, bottomY, worldW, engine.progress.settings.controlLayout, safeInsets)

        // Simulation step
        if (!splashController.isActive && engine.phase == GamePhase.PLAYING && !hud.isBlockingGameplayInput) {
            val prevPhase = engine.phase
            val input = inputController.sampleAndConsume()
            val events = engine.step(rawDt, input)
            houseRenderer.consumeEvents(events, effectiveReduced)
            audioController.handleEvents(events, engine.progress.settings, effectiveReduced)
            if (prevPhase == GamePhase.PLAYING && engine.phase != GamePhase.PLAYING) {
                repository.saveProgress(engine.progress)
                inputController.clearAll()
            }
        } else if (!splashController.isActive && engine.phase == GamePhase.PLAYING) {
            engine.step(0f, emptyInput)
        }

        backdropRenderer.step(rawDt.coerceAtMost(0.05f), effectiveReduced)
        houseRenderer.stepFx(rawDt.coerceAtMost(0.05f), engine)
        audioController.stepJuice(
            dt = rawDt.coerceAtMost(0.05f),
            phase = engine.phase,
            cue = engine.activeMusicCue,
            cabs = engine.cabs,
            mixers = engine.mixers,
            settings = engine.progress.settings,
            effectiveReducedMotion = effectiveReduced,
            introActive = splashController.isActive,
        )

        // Screen shake camera offset (reducedMotion-safe)
        val shakeMag = if (effectiveReduced) 0f else audioController.trauma * audioController.trauma * 7f
        val shakeX = if (shakeMag > 0.05f) MathUtils.random(-shakeMag, shakeMag) else 0f
        val shakeY = if (shakeMag > 0.05f) MathUtils.random(-shakeMag, shakeMag) else 0f
        viewport.camera.position.set(PaintWorld.WORLD_W * 0.5f + shakeX, PaintWorld.WORLD_H * 0.5f + shakeY, 0f)
        viewport.apply()

        Gdx.gl.glClearColor(0.043f, 0.063f, 0.125f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        batch.projectionMatrix = viewport.camera.combined
        shapes.projectionMatrix = viewport.camera.combined

        val drawUnderlying = !splashController.isActive || splashController.isRevealingUnderlying
        if (drawUnderlying) {
            backdropRenderer.draw(batch, shapes, engine.house.backdropKey, leftX, bottomY, worldW, worldH)
            houseRenderer.draw(batch, shapes, engine, sprites.font)
            hud.drawTopHud(shapes, batch, engine, leftX, bottomY, worldW, worldH, safeInsets)

            if (engine.phase == GamePhase.PLAYING && !hud.isBlockingGameplayInput) {
                val useReady = isUseHighlighted()
                inputController.draw(shapes, batch, sprites.font, inputLayout, useReady)
            }
            hud.drawOverlays(shapes, batch, engine, leftX, bottomY, worldW, worldH, safeInsets, sysReduced)
        }

        if (splashController.isActive) {
            hud.drawIntro(shapes, batch, splashController, leftX, bottomY, worldW, worldH)
        }

        if (!notifiedFirstFrame) {
            notifiedFirstFrame = true
            onFirstFrameRendered()
        }
    }

    private fun isUseHighlighted(): Boolean {
        val p = engine.player
        for (m in engine.mixers) {
            if (!m.isSpinning && m.def.floorIndex == p.floorIndex && abs(p.x - m.def.leverX) <= 48f) {
                return true
            }
        }
        for (v in engine.house.paintVats) {
            if (v.floorIndex == p.floorIndex && abs(p.x - v.x) <= 28f) {
                return true
            }
        }
        return false
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    override fun pause() {
        inputController.clearAll()
        if (engine.phase == GamePhase.PLAYING) {
            engine.pauseGame()
        }
        audioController.stopAllLoopsAndMusic()
        repository.saveProgress(engine.progress)
    }

    override fun dispose() {
        repository.saveProgress(engine.progress)
        audioController.dispose()
        sprites.dispose()
        batch.dispose()
        shapes.dispose()
    }
}
