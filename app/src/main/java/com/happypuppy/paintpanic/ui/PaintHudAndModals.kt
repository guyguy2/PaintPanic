package com.happypuppy.paintpanic.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.paintpanic.render.PaintSprites
import com.happypuppy.paintpanic.sim.ControlLayout
import com.happypuppy.paintpanic.sim.CrewMember
import com.happypuppy.paintpanic.sim.GamePhase
import com.happypuppy.paintpanic.sim.HouseCatalog
import com.happypuppy.paintpanic.sim.MusicStyle
import com.happypuppy.paintpanic.sim.PaintEngine
import com.happypuppy.paintpanic.sim.PaintWorld
import com.happypuppy.paintpanic.sim.Ruleset
import kotlin.math.ceil

data class AppBuildInfo(
    val versionName: String = "1.0.0",
    val versionCode: Long = 1L,
    val systemReducedMotion: Boolean = false,
    val systemReducedMotionProvider: () -> Boolean = { systemReducedMotion },
)

enum class ModalOverlay {
    NONE,
    SETTINGS,
    ABOUT,
    RESET_CONFIRM,
}

sealed interface HudAction {
    data object Play : HudAction
    data class StartHouse(val tier: Int, val houseIndex: Int) : HudAction
    data class SelectRuleset(val ruleset: Ruleset) : HudAction
    data object CycleCrew : HudAction
    data object OpenTierSelect : HudAction
    data object OpenMottoGallery : HudAction
    data object OpenSettings : HudAction
    data object OpenAbout : HudAction
    data object CloseOverlay : HudAction
    data object BackToMenu : HudAction
    data object Pause : HudAction
    data object Resume : HudAction
    data object Restart : HudAction
    data object NextHouse : HudAction
    data object CycleMusicStyle : HudAction
    data object ToggleSound : HudAction
    data object ToggleHaptics : HudAction
    data object ToggleControlLayout : HudAction
    data object ToggleReducedMotion : HudAction
    data object RequestResetProgress : HudAction
    data object ConfirmResetProgress : HudAction
    data object CancelResetProgress : HudAction
    data object RateApp : HudAction
    data object OpenPrivacyPolicy : HudAction
    data object SkipIntro : HudAction
}

/**
 * Option A dark-first HUD bar (52 u) and modal cards for Paint Panic.
 * Every interactive target is >= 48 u and consumes all pointer events when an overlay is open.
 */
class PaintHudAndModals(
    private val sprites: PaintSprites,
    private val buildInfo: AppBuildInfo,
) {
    var modalOverlay: ModalOverlay = ModalOverlay.NONE
        private set

    private var selectedTierTab: Int = 1

    private val layout = GlyphLayout()
    private val scratchVec = Vector2()
    private val cardRect = HitRect()

    // Top HUD
    private val pauseBtn = HitRect()

    // Title (READY)
    private val arcadeBtn = HitRect()
    private val classicBtn = HitRect()
    private val crewBtn = HitRect()
    private val playBtn = HitRect()
    private val tierSelectBtn = HitRect()
    private val mottoBtn = HitRect()
    private val settingsBtn = HitRect()
    private val aboutBtn = HitRect()

    // Tier Select (6 tier tabs + 8 house tiles + back)
    private val tierTabBtns = Array(6) { HitRect() }
    private val houseBtns = Array(8) { HitRect() }
    private val tierBackBtn = HitRect()

    // Motto Gallery
    private val mottoBackBtn = HitRect()

    // House Complete / Tier Complete
    private val nextHouseBtn = HitRect()
    private val completeMenuBtn = HitRect()

    // Pause
    private val resumeBtn = HitRect()
    private val pauseRestartBtn = HitRect()
    private val pauseSettingsBtn = HitRect()
    private val pauseMenuBtn = HitRect()

    // Game Over
    private val retryBtn = HitRect()
    private val gameOverMenuBtn = HitRect()

    // Settings
    private val musicStyleBtn = HitRect()
    private val soundBtn = HitRect()
    private val hapticsBtn = HitRect()
    private val controlsBtn = HitRect()
    private val reducedMotionBtn = HitRect()
    private val resetBtn = HitRect()
    private val settingsAboutBtn = HitRect()
    private val settingsCloseBtn = HitRect()

    // Reset Confirm
    private val resetCancelBtn = HitRect()
    private val resetConfirmBtn = HitRect()

    // About
    private val privacyBtn = HitRect()
    private val rateBtn = HitRect()
    private val aboutCloseBtn = HitRect()

    val isBlockingGameplayInput: Boolean
        get() = modalOverlay != ModalOverlay.NONE

    fun openSettings() {
        modalOverlay = ModalOverlay.SETTINGS
    }

    fun closeOverlay() {
        modalOverlay = ModalOverlay.NONE
    }

    fun setTierTab(tier: Int) {
        selectedTierTab = tier.coerceIn(1, 6)
    }

    fun handleTouchDown(
        viewport: Viewport,
        screenX: Int,
        screenY: Int,
        engine: PaintEngine,
        introActive: Boolean,
    ): HudAction? {
        viewport.unproject(scratchVec.set(screenX.toFloat(), screenY.toFloat()))
        val wx = scratchVec.x
        val wy = scratchVec.y

        if (introActive) {
            return HudAction.SkipIntro
        }

        // Modal overlays consume every touch
        when (modalOverlay) {
            ModalOverlay.RESET_CONFIRM -> {
                if (resetCancelBtn.contains(wx, wy)) {
                    modalOverlay = ModalOverlay.SETTINGS
                    return HudAction.CancelResetProgress
                }
                if (resetConfirmBtn.contains(wx, wy)) {
                    modalOverlay = ModalOverlay.SETTINGS
                    return HudAction.ConfirmResetProgress
                }
                return null
            }
            ModalOverlay.ABOUT -> {
                if (privacyBtn.contains(wx, wy)) return HudAction.OpenPrivacyPolicy
                if (rateBtn.contains(wx, wy)) return HudAction.RateApp
                if (aboutCloseBtn.contains(wx, wy) || !cardRect.contains(wx, wy)) {
                    modalOverlay = ModalOverlay.NONE
                    return HudAction.CloseOverlay
                }
                return null
            }
            ModalOverlay.SETTINGS -> {
                if (musicStyleBtn.contains(wx, wy)) return HudAction.CycleMusicStyle
                if (soundBtn.contains(wx, wy)) return HudAction.ToggleSound
                if (hapticsBtn.contains(wx, wy)) return HudAction.ToggleHaptics
                if (controlsBtn.contains(wx, wy)) return HudAction.ToggleControlLayout
                if (reducedMotionBtn.contains(wx, wy)) return HudAction.ToggleReducedMotion
                if (resetBtn.contains(wx, wy)) {
                    modalOverlay = ModalOverlay.RESET_CONFIRM
                    return HudAction.RequestResetProgress
                }
                if (settingsAboutBtn.contains(wx, wy)) {
                    modalOverlay = ModalOverlay.ABOUT
                    return HudAction.OpenAbout
                }
                if (settingsCloseBtn.contains(wx, wy) || !cardRect.contains(wx, wy)) {
                    modalOverlay = ModalOverlay.NONE
                    return HudAction.CloseOverlay
                }
                return null
            }
            ModalOverlay.NONE -> Unit
        }

        return when (engine.phase) {
            GamePhase.PLAYING -> {
                if (pauseBtn.contains(wx, wy)) HudAction.Pause else null
            }
            GamePhase.READY -> {
                when {
                    arcadeBtn.contains(wx, wy) -> HudAction.SelectRuleset(Ruleset.ARCADE_16BIT)
                    classicBtn.contains(wx, wy) -> HudAction.SelectRuleset(Ruleset.CLASSIC_1983)
                    crewBtn.contains(wx, wy) -> HudAction.CycleCrew
                    playBtn.contains(wx, wy) -> HudAction.Play
                    tierSelectBtn.contains(wx, wy) -> HudAction.OpenTierSelect
                    mottoBtn.contains(wx, wy) -> HudAction.OpenMottoGallery
                    settingsBtn.contains(wx, wy) -> {
                        modalOverlay = ModalOverlay.SETTINGS
                        HudAction.OpenSettings
                    }
                    aboutBtn.contains(wx, wy) -> {
                        modalOverlay = ModalOverlay.ABOUT
                        HudAction.OpenAbout
                    }
                    else -> null
                }
            }
            GamePhase.TIER_SELECT -> {
                for (i in 0 until 6) {
                    if (tierTabBtns[i].contains(wx, wy)) {
                        selectedTierTab = i + 1
                        return null
                    }
                }
                for (i in 0 until 8) {
                    if (houseBtns[i].contains(wx, wy)) {
                        val hIdx = i + 1
                        val unlocked = hIdx == 1 || engine.progress.isHouseUnlocked(selectedTierTab, hIdx)
                        if (unlocked) {
                            return HudAction.StartHouse(selectedTierTab, hIdx)
                        }
                        return null
                    }
                }
                if (tierBackBtn.contains(wx, wy)) HudAction.BackToMenu else null
            }
            GamePhase.MOTTO_GALLERY -> {
                if (mottoBackBtn.contains(wx, wy)) HudAction.BackToMenu else null
            }
            GamePhase.HOUSE_COMPLETE, GamePhase.TIER_COMPLETE -> {
                when {
                    nextHouseBtn.contains(wx, wy) -> HudAction.NextHouse
                    completeMenuBtn.contains(wx, wy) -> HudAction.BackToMenu
                    else -> null
                }
            }
            GamePhase.PAUSED -> {
                when {
                    resumeBtn.contains(wx, wy) -> HudAction.Resume
                    pauseRestartBtn.contains(wx, wy) -> HudAction.Restart
                    pauseSettingsBtn.contains(wx, wy) -> {
                        modalOverlay = ModalOverlay.SETTINGS
                        HudAction.OpenSettings
                    }
                    pauseMenuBtn.contains(wx, wy) -> HudAction.BackToMenu
                    else -> null
                }
            }
            GamePhase.GAME_OVER -> {
                when {
                    retryBtn.contains(wx, wy) -> HudAction.Restart
                    gameOverMenuBtn.contains(wx, wy) -> HudAction.BackToMenu
                    else -> null
                }
            }
            GamePhase.INTRO -> HudAction.SkipIntro
        }
    }

    fun drawTopHud(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        engine: PaintEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val topY = bottomY + worldH
        val hudY = topY - PaintWorld.HUD_H
        val rightX = leftX + worldW
        val margin = 16f
        pauseBtn.set(rightX - margin - 92f, hudY + 2f, 92f, 48f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = PaintUiPalette.SURFACE_HUD
        shapes.rect(leftX, hudY, worldW, PaintWorld.HUD_H)
        shapes.color = PaintUiPalette.BORDER_SUBTLE
        shapes.rect(leftX, hudY, worldW, 2f)

        // House progress bar in center
        val centerX = leftX + worldW * 0.5f
        val barW = if (engine.house.twist.usesDryBrush) 108f else 168f
        val barX = centerX - 110f
        val barY = hudY + 12f
        GameUiPrimitives.drawRoundedRectFilled(shapes, barX, barY, barW, 14f, 7f, PaintUiPalette.SURFACE_ELEVATED)
        val pct = engine.paintedPercent
        val fillW = (barW * (pct / 100f)).coerceIn(0f, barW)
        if (fillW > 2f) {
            val barCol = if (pct >= 100) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.ACCENT_PRIMARY
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX, barY, fillW, 14f, 7f, barCol)
        }

        // Dry Brush tank gauge beside progress bar (non-overlapping)
        if (engine.house.twist.usesDryBrush) {
            val dryX = barX + barW + 10f
            val dryW = 72f
            GameUiPrimitives.drawRoundedRectFilled(shapes, dryX, barY, dryW, 14f, 7f, PaintUiPalette.SURFACE_ELEVATED)
            val ratio = engine.player.brushCharges / PaintWorld.MAX_DRY_CHARGES.toFloat()
            if (ratio > 0f) {
                val dryCol = if (engine.player.brushCharges <= 2) PaintUiPalette.ACCENT_DANGER else PaintUiPalette.ACCENT_WARN
                GameUiPrimitives.drawRoundedRectFilled(shapes, dryX, barY, dryW * ratio, 14f, 7f, dryCol)
            }
        }

        // Pause button
        GameUiPrimitives.drawButtonFilled(
            shapes, pauseBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE, radius = 10f
        )
        shapes.end()

        val font = sprites.font
        batch.begin()
        // Left: brushes + stage pill + twist badge
        batch.draw(sprites.hudBrushIcon, leftX + margin, hudY + 13f, 26f, 26f)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "x${engine.brushes}",
            leftX + margin + 32f, hudY + 26f, scale = 0.44f,
            color = if (engine.brushes <= 2) PaintUiPalette.ACCENT_DANGER else PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "T${engine.selectedTier}-H${engine.selectedHouseIndex}",
            leftX + margin + 92f, hudY + 35f, scale = 0.36f, color = PaintUiPalette.ACCENT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, engine.house.twist.badgeLabel,
            leftX + margin + 92f, hudY + 16f, scale = 0.30f, color = PaintUiPalette.ACCENT_WARN,
        )
        if (engine.player.rollerTimer > 0f) {
            batch.draw(sprites.hudRollerBadge, leftX + margin + 210f, hudY + 13f, 26f, 26f)
        }

        // Center: % painted + timer
        val statusLabel = if (engine.house.twist.usesDryBrush) {
            "PAINT $pct%   DRY ${engine.player.brushCharges}/8"
        } else {
            "PAINTED $pct%"
        }
        GameUiPrimitives.drawLeftText(
            batch, font, layout, statusLabel,
            barX, hudY + 37f, scale = 0.30f, color = PaintUiPalette.TEXT_PRIMARY,
        )
        val sec = ceil(engine.timeRemaining.toDouble()).toInt().coerceAtLeast(0)
        val mm = sec / 60
        val ss = sec % 60
        val timerStr = String.format("%02d:%02d", mm, ss)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, timerStr,
            barX + 196f, hudY + 26f, scale = 0.46f,
            color = if (sec <= 20) PaintUiPalette.ACCENT_DANGER else PaintUiPalette.TEXT_PRIMARY,
        )

        // Right: Score + Pause
        val scoreStr = String.format("%06d", engine.score)
        GameUiPrimitives.drawRightText(
            batch, font, layout, scoreStr,
            pauseBtn.x - 16f, hudY + 26f, scale = 0.46f, color = PaintUiPalette.ACCENT_SUCCESS,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PAUSE",
            pauseBtn.x + pauseBtn.w * 0.5f, pauseBtn.y + pauseBtn.h * 0.5f,
            scale = 0.38f, color = PaintUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }

    fun drawIntro(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        splash: StartupSplashController,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = Color(0.043f, 0.063f, 0.125f, splash.backdropAlpha)
        shapes.rect(leftX, bottomY, worldW, worldH)
        shapes.end()

        val cAlpha = splash.contentAlpha
        if (cAlpha <= 0.01f) return

        // Progress bar
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = Color(0.094f, 0.133f, 0.239f, cAlpha)
        shapes.rect(cx - 110f, cy - 110f, 220f, 6f)
        shapes.color = Color(0.133f, 0.827f, 0.933f, cAlpha)
        shapes.rect(cx - 110f, cy - 110f, 220f * splash.progress, 6f)
        shapes.end()

        val font = sprites.font
        batch.begin()
        val logoTex = sprites.happyPuppyLogo
        val scale = splash.contentScale
        val logoH = 88f * scale
        val logoW = logoTex.width * (logoH / logoTex.height.toFloat())
        batch.setColor(1f, 1f, 1f, cAlpha)
        batch.draw(logoTex, cx - logoW * 0.5f, cy + 44f, logoW, logoH)
        batch.draw(sprites.hudRollerBadge, cx - 190f, cy - 34f, 44f, 44f)
        batch.draw(sprites.hudBrushIcon, cx + 146f, cy - 34f, 44f, 44f)
        batch.color = Color.WHITE

        val cText = Color(0.97f, 0.98f, 0.99f, cAlpha)
        val cAccent = Color(0.133f, 0.827f, 0.933f, cAlpha)
        val cMuted = Color(0.58f, 0.64f, 0.72f, cAlpha)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HAPPY PUPPY APPS PRESENTS", cx, cy + 28f, 0.36f, cMuted)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAINT PANIC", cx, cy - 10f, 0.72f * scale, cAccent)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "16-BIT CUTAWAY HOUSE EDITION", cx, cy - 52f, 0.34f, cText)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TAP TO SKIP", cx, cy - 134f, 0.30f, cMuted)
        batch.end()
    }

    fun drawOverlays(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        engine: PaintEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        when (modalOverlay) {
            ModalOverlay.SETTINGS -> {
                drawSettingsModal(shapes, batch, engine, leftX, bottomY, worldW, worldH)
                return
            }
            ModalOverlay.ABOUT -> {
                drawAboutModal(shapes, batch, leftX, bottomY, worldW, worldH)
                return
            }
            ModalOverlay.RESET_CONFIRM -> {
                drawResetConfirmModal(shapes, batch, leftX, bottomY, worldW, worldH)
                return
            }
            ModalOverlay.NONE -> Unit
        }

        when (engine.phase) {
            GamePhase.READY -> drawTitleScreen(shapes, batch, engine, leftX, bottomY, worldW, worldH)
            GamePhase.TIER_SELECT -> drawTierSelectScreen(shapes, batch, engine, leftX, bottomY, worldW, worldH)
            GamePhase.MOTTO_GALLERY -> drawMottoGalleryScreen(shapes, batch, engine, leftX, bottomY, worldW, worldH)
            GamePhase.HOUSE_COMPLETE, GamePhase.TIER_COMPLETE ->
                drawHouseCompleteModal(shapes, batch, engine, leftX, bottomY, worldW, worldH)
            GamePhase.PAUSED -> drawPauseModal(shapes, batch, engine, leftX, bottomY, worldW, worldH)
            GamePhase.GAME_OVER -> drawGameOverModal(shapes, batch, engine, leftX, bottomY, worldW, worldH)
            else -> Unit
        }
    }

    private fun drawTitleScreen(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        engine: PaintEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 310f, cy - 210f, 620f, 420f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, PaintUiPalette.ACCENT_PRIMARY)

        arcadeBtn.set(cx - 270f, cardRect.y + 244f, 256f, 52f)
        classicBtn.set(cx + 14f, cardRect.y + 244f, 256f, 52f)
        crewBtn.set(cx - 270f, cardRect.y + 174f, 256f, 50f)
        playBtn.set(cx + 14f, cardRect.y + 172f, 256f, 54f)

        tierSelectBtn.set(cx - 270f, cardRect.y + 92f, 256f, 48f)
        mottoBtn.set(cx + 14f, cardRect.y + 92f, 256f, 48f)
        settingsBtn.set(cx - 270f, cardRect.y + 28f, 256f, 48f)
        aboutBtn.set(cx + 14f, cardRect.y + 28f, 256f, 48f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(
            shapes, arcadeBtn,
            if (engine.ruleset == Ruleset.ARCADE_16BIT) PaintUiPalette.ACCENT_PRIMARY else PaintUiPalette.SURFACE_ELEVATED,
            PaintUiPalette.BORDER_SUBTLE,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, classicBtn,
            if (engine.ruleset == Ruleset.CLASSIC_1983) PaintUiPalette.ACCENT_WARN else PaintUiPalette.SURFACE_ELEVATED,
            PaintUiPalette.BORDER_SUBTLE,
        )
        GameUiPrimitives.drawButtonFilled(shapes, crewBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, playBtn, PaintUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawButtonFilled(shapes, tierSelectBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, mottoBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, settingsBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, aboutBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        shapes.end()

        val font = sprites.font
        batch.begin()
        batch.draw(sprites.hudRollerBadge, cardRect.x + 28f, cardRect.y + 344f, 42f, 42f)
        batch.draw(sprites.hudBrushIcon, cardRect.x + cardRect.w - 70f, cardRect.y + 344f, 42f, 42f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAINT PANIC", cx, cardRect.y + 372f, 0.72f, PaintUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "48 CUTAWAY HOUSES - NUTCRACKER SUITE SOUNDTRACK",
            cx, cardRect.y + 336f, 0.30f, PaintUiPalette.TEXT_SECONDARY,
        )
        val best = engine.progress.highScoreFor(engine.ruleset)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "BEST (${engine.ruleset.label}): $best",
            cx, cardRect.y + 312f, 0.32f, PaintUiPalette.ACCENT_WARN,
        )

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ARCADE 16-BIT",
            arcadeBtn.x + arcadeBtn.w * 0.5f, arcadeBtn.y + arcadeBtn.h * 0.5f, 0.40f,
            if (engine.ruleset == Ruleset.ARCADE_16BIT) PaintUiPalette.TEXT_ON_ACCENT else PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "CLASSIC 1983",
            classicBtn.x + classicBtn.w * 0.5f, classicBtn.y + classicBtn.h * 0.5f, 0.40f,
            if (engine.ruleset == Ruleset.CLASSIC_1983) PaintUiPalette.TEXT_ON_ACCENT else PaintUiPalette.TEXT_PRIMARY,
        )

        // Crew colorway preview
        batch.draw(sprites.pipIdle, crewBtn.x + 12f, crewBtn.y + 6f, 18f, 38f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PAINTER: ${engine.selectedCrew.displayName.uppercase()}",
            crewBtn.x + crewBtn.w * 0.5f + 12f, crewBtn.y + crewBtn.h * 0.5f, 0.36f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PLAY",
            playBtn.x + playBtn.w * 0.5f, playBtn.y + playBtn.h * 0.5f, 0.54f, PaintUiPalette.TEXT_ON_ACCENT,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TIER SELECT (48)",
            tierSelectBtn.x + tierSelectBtn.w * 0.5f, tierSelectBtn.y + tierSelectBtn.h * 0.5f, 0.36f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MOTTO GALLERY",
            mottoBtn.x + mottoBtn.w * 0.5f, mottoBtn.y + mottoBtn.h * 0.5f, 0.36f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SETTINGS",
            settingsBtn.x + settingsBtn.w * 0.5f, settingsBtn.y + settingsBtn.h * 0.5f, 0.36f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ABOUT",
            aboutBtn.x + aboutBtn.w * 0.5f, aboutBtn.y + aboutBtn.h * 0.5f, 0.36f, PaintUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }

    private fun drawTierSelectScreen(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        engine: PaintEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 390f, cy - 224f, 780f, 448f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, PaintUiPalette.ACCENT_PRIMARY)

        val tabW = 114f
        val tabGap = 10f
        val tabsStartX = cx - (6 * tabW + 5 * tabGap) * 0.5f
        val tabY = cardRect.y + 332f
        for (i in 0 until 6) {
            tierTabBtns[i].set(tabsStartX + i * (tabW + tabGap), tabY, tabW, 48f)
        }

        val tileW = 172f
        val tileH = 82f
        val tileGapX = 14f
        val tileGapY = 14f
        val gridStartX = cx - (4 * tileW + 3 * tileGapX) * 0.5f
        val row1Y = cardRect.y + 196f
        val row2Y = cardRect.y + 100f
        for (i in 0 until 8) {
            val col = i % 4
            val row = i / 4
            val tx = gridStartX + col * (tileW + tileGapX)
            val ty = if (row == 0) row1Y else row2Y
            houseBtns[i].set(tx, ty, tileW, tileH)
        }

        tierBackBtn.set(cx - 110f, cardRect.y + 24f, 220f, 48f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in 0 until 6) {
            val active = selectedTierTab == i + 1
            GameUiPrimitives.drawButtonFilled(
                shapes, tierTabBtns[i],
                if (active) PaintUiPalette.ACCENT_PRIMARY else PaintUiPalette.SURFACE_ELEVATED,
                PaintUiPalette.BORDER_SUBTLE, radius = 10f,
            )
        }
        for (i in 0 until 8) {
            val hIdx = i + 1
            val unlocked = hIdx == 1 || engine.progress.isHouseUnlocked(selectedTierTab, hIdx)
            val cleared = engine.progress.isMottoWordUnlocked(selectedTierTab, hIdx)
            val border = when {
                cleared -> PaintUiPalette.ACCENT_SUCCESS
                unlocked -> PaintUiPalette.ACCENT_PRIMARY
                else -> PaintUiPalette.BORDER_SUBTLE
            }
            GameUiPrimitives.drawButtonFilled(
                shapes, houseBtns[i],
                if (unlocked) PaintUiPalette.SURFACE_ELEVATED else PaintUiPalette.BG_CANVAS,
                border, radius = 10f,
            )
        }
        GameUiPrimitives.drawButtonFilled(shapes, tierBackBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        shapes.end()

        val tierSpec = HouseCatalog.tierSpec(selectedTierTab)
        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SELECT TIER & HOUSE (48 STRUCTURES)",
            cx, cardRect.y + 412f, 0.48f, PaintUiPalette.TEXT_PRIMARY,
        )
        for (i in 0 until 6) {
            val active = selectedTierTab == i + 1
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "TIER ${i + 1}",
                tierTabBtns[i].x + tierTabBtns[i].w * 0.5f, tierTabBtns[i].y + 24f, 0.36f,
                if (active) PaintUiPalette.TEXT_ON_ACCENT else PaintUiPalette.TEXT_PRIMARY,
            )
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TIER ${tierSpec.tier}: ${tierSpec.name.uppercase()} - ${tierSpec.twist.badgeLabel}",
            cx, cardRect.y + 304f, 0.34f, PaintUiPalette.ACCENT_WARN,
        )

        for (i in 0 until 8) {
            val hIdx = i + 1
            val house = HouseCatalog.getHouse(selectedTierTab, hIdx)
            val unlocked = hIdx == 1 || engine.progress.isHouseUnlocked(selectedTierTab, hIdx)
            val cleared = engine.progress.isMottoWordUnlocked(selectedTierTab, hIdx)
            val bx = houseBtns[i].x + houseBtns[i].w * 0.5f
            val by = houseBtns[i].y
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "T${selectedTierTab}-H$hIdx",
                bx, by + 62f, 0.34f,
                if (unlocked) PaintUiPalette.ACCENT_PRIMARY else PaintUiPalette.TEXT_SECONDARY,
            )
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, house.templateName.uppercase(),
                bx, by + 40f, 0.30f,
                if (unlocked) PaintUiPalette.TEXT_PRIMARY else PaintUiPalette.TEXT_SECONDARY,
            )
            val sub = when {
                cleared -> "CLEARED (${house.panels.size}p)"
                unlocked -> "${house.panels.size} PANELS"
                else -> "LOCKED"
            }
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, sub,
                bx, by + 18f, 0.28f,
                if (cleared) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.TEXT_SECONDARY,
            )
        }

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "BACK",
            tierBackBtn.x + tierBackBtn.w * 0.5f, tierBackBtn.y + 24f, 0.40f, PaintUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }

    private fun drawMottoGalleryScreen(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        engine: PaintEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 390f, cy - 224f, 780f, 448f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, PaintUiPalette.ACCENT_SUCCESS)

        mottoBackBtn.set(cx - 110f, cardRect.y + 24f, 220f, 48f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (t in 1..6) {
            val ry = cardRect.y + 340f - (t - 1) * 48f
            GameUiPrimitives.drawRoundedRectFilled(
                shapes, cardRect.x + 28f, ry, cardRect.w - 56f, 40f, 10f, PaintUiPalette.SURFACE_ELEVATED
            )
        }
        GameUiPrimitives.drawButtonFilled(shapes, mottoBackBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        shapes.end()

        val unlockedTotal = engine.progress.mottoWordsUnlocked.count { it }
        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "HIDDEN MOTTO GALLERY ($unlockedTotal / 48 WORDS)",
            cx, cardRect.y + 412f, 0.46f, PaintUiPalette.TEXT_PRIMARY,
        )
        for (t in 1..6) {
            val tierSpec = HouseCatalog.tierSpec(t)
            val ry = cardRect.y + 360f - (t - 1) * 48f
            val words = (1..8).joinToString(" ") { h ->
                if (engine.progress.isMottoWordUnlocked(t, h)) tierSpec.mottoWords[h - 1].uppercase() else "____"
            }
            GameUiPrimitives.drawLeftText(
                batch, font, layout, "T$t:",
                cardRect.x + 42f, ry, 0.34f, PaintUiPalette.ACCENT_WARN,
            )
            GameUiPrimitives.drawLeftText(
                batch, font, layout, words,
                cardRect.x + 86f, ry, 0.30f, PaintUiPalette.TEXT_PRIMARY,
            )
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "BACK",
            mottoBackBtn.x + mottoBackBtn.w * 0.5f, mottoBackBtn.y + 24f, 0.40f, PaintUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }

    private fun drawHouseCompleteModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        engine: PaintEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val summary = engine.lastCompleteSummary ?: return
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 280f, cy - 180f, 560f, 360f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, PaintUiPalette.ACCENT_SUCCESS)

        nextHouseBtn.set(cx + 10f, cardRect.y + 28f, 236f, 52f)
        completeMenuBtn.set(cx - 246f, cardRect.y + 30f, 236f, 48f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, cardRect.x + 28f, cardRect.y + 108f, cardRect.w - 56f, 64f, 12f, PaintUiPalette.SURFACE_ELEVATED
        )
        GameUiPrimitives.drawButtonFilled(shapes, completeMenuBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, nextHouseBtn, PaintUiPalette.ACCENT_SUCCESS)
        shapes.end()

        val font = sprites.font
        batch.begin()
        val heading = if (summary.isTierFinal) "TIER ${summary.tier} COMPLETE!" else "HOUSE CLEARED!"
        GameUiPrimitives.drawCenteredText(batch, font, layout, heading, cx, cardRect.y + 322f, 0.58f, PaintUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "T${summary.tier}-H${summary.houseIndex} ${summary.templateName.uppercase()}",
            cx, cardRect.y + 284f, 0.34f, PaintUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TIME BONUS: +${summary.timeBonusScore} (${summary.timeRemainingSec}s)   +${summary.brushesEarned} BRUSHES",
            cx, cardRect.y + 244f, 0.34f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SCORE: ${summary.totalScore}",
            cx, cardRect.y + 206f, 0.44f, PaintUiPalette.ACCENT_WARN,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MOTTO WORD UNLOCKED: \"${summary.revealedWord.uppercase()}\"",
            cx, cardRect.y + 154f, 0.34f, PaintUiPalette.ACCENT_PRIMARY,
        )
        val line = summary.fullMottoWords.indices.joinToString(" ") { idx ->
            if (summary.mottoRevealedMask.getOrElse(idx) { false }) summary.fullMottoWords[idx].uppercase() else "____"
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, line, cx, cardRect.y + 126f, 0.28f, PaintUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MENU",
            completeMenuBtn.x + completeMenuBtn.w * 0.5f, completeMenuBtn.y + 24f, 0.40f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, if (summary.isTierFinal) "NEXT TIER" else "NEXT HOUSE",
            nextHouseBtn.x + nextHouseBtn.w * 0.5f, nextHouseBtn.y + 26f, 0.42f, PaintUiPalette.TEXT_ON_ACCENT,
        )
        batch.end()
    }

    private fun drawPauseModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        engine: PaintEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 210f, cy - 170f, 420f, 340f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, PaintUiPalette.ACCENT_PRIMARY)

        resumeBtn.set(cx - 160f, cardRect.y + 210f, 320f, 52f)
        pauseRestartBtn.set(cx - 160f, cardRect.y + 148f, 320f, 48f)
        pauseSettingsBtn.set(cx - 160f, cardRect.y + 88f, 320f, 48f)
        pauseMenuBtn.set(cx - 160f, cardRect.y + 28f, 320f, 48f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, resumeBtn, PaintUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, pauseRestartBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, pauseSettingsBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, pauseMenuBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        shapes.end()

        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAUSED", cx, cardRect.y + 306f, 0.58f, PaintUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "T${engine.selectedTier}-H${engine.selectedHouseIndex}  ${engine.paintedPercent}% PAINTED",
            cx, cardRect.y + 276f, 0.32f, PaintUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", cx, resumeBtn.y + 26f, 0.44f, PaintUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESTART HOUSE", cx, pauseRestartBtn.y + 24f, 0.38f, PaintUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", cx, pauseSettingsBtn.y + 24f, 0.38f, PaintUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MAIN MENU", cx, pauseMenuBtn.y + 24f, 0.38f, PaintUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun drawGameOverModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        engine: PaintEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 210f, cy - 160f, 420f, 320f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, PaintUiPalette.ACCENT_DANGER)

        retryBtn.set(cx - 160f, cardRect.y + 92f, 320f, 52f)
        gameOverMenuBtn.set(cx - 160f, cardRect.y + 30f, 320f, 48f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, retryBtn, PaintUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, gameOverMenuBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        shapes.end()

        val best = engine.progress.highScoreFor(engine.ruleset)
        val isNewBest = engine.score > 0 && engine.score >= best
        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "GAME OVER", cx, cardRect.y + 282f, 0.58f, PaintUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SCORE: ${engine.score}", cx, cardRect.y + 234f, 0.44f, PaintUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, if (isNewBest) "NEW BEST: $best!" else "BEST: $best",
            cx, cardRect.y + 194f, 0.36f, if (isNewBest) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PLAY AGAIN", cx, retryBtn.y + 26f, 0.44f, PaintUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MAIN MENU", cx, gameOverMenuBtn.y + 24f, 0.38f, PaintUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun drawSettingsModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        engine: PaintEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 370f, cy - 222f, 740f, 444f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, PaintUiPalette.ACCENT_PRIMARY)

        val colL = cx - 336f
        val colR = cx + 12f
        val btnW = 324f
        musicStyleBtn.set(colL, cardRect.y + 300f, btnW, 48f)
        soundBtn.set(colR, cardRect.y + 300f, btnW, 48f)
        hapticsBtn.set(colL, cardRect.y + 234f, btnW, 48f)
        controlsBtn.set(colR, cardRect.y + 234f, btnW, 48f)
        reducedMotionBtn.set(colL, cardRect.y + 156f, btnW * 2f + 24f, 48f)
        resetBtn.set(colL, cardRect.y + 92f, btnW, 48f)
        settingsAboutBtn.set(colR, cardRect.y + 92f, btnW, 48f)
        settingsCloseBtn.set(cx - 120f, cardRect.y + 26f, 240f, 48f)

        val s = engine.progress.settings
        val sysReduced = buildInfo.systemReducedMotionProvider()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(
            shapes, musicStyleBtn,
            if (s.musicStyle != MusicStyle.OFF) PaintUiPalette.SURFACE_ELEVATED else PaintUiPalette.BG_CANVAS,
            PaintUiPalette.ACCENT_PRIMARY,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, soundBtn, PaintUiPalette.SURFACE_ELEVATED,
            if (s.soundEnabled) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.BORDER_SUBTLE,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, hapticsBtn, PaintUiPalette.SURFACE_ELEVATED,
            if (s.hapticsEnabled) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.BORDER_SUBTLE,
        )
        GameUiPrimitives.drawButtonFilled(shapes, controlsBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(
            shapes, reducedMotionBtn, PaintUiPalette.SURFACE_ELEVATED,
            if (s.reducedMotion || sysReduced) PaintUiPalette.ACCENT_WARN else PaintUiPalette.BORDER_SUBTLE,
        )
        GameUiPrimitives.drawButtonFilled(shapes, resetBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawButtonFilled(shapes, settingsAboutBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, settingsCloseBtn, PaintUiPalette.ACCENT_PRIMARY)
        shapes.end()

        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", cx, cardRect.y + 412f, 0.54f, PaintUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "AUDIO, CLASSICAL MUSIC & CONTROLS", colL, cardRect.y + 368f, 0.30f, PaintUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MUSIC: ${s.musicStyle.label.uppercase()}",
            musicStyleBtn.x + musicStyleBtn.w * 0.5f, musicStyleBtn.y + 24f, 0.30f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SFX: ${if (s.soundEnabled) "ON" else "OFF"}",
            soundBtn.x + soundBtn.w * 0.5f, soundBtn.y + 24f, 0.34f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "HAPTICS: ${if (s.hapticsEnabled) "ON" else "OFF"}",
            hapticsBtn.x + hapticsBtn.w * 0.5f, hapticsBtn.y + 24f, 0.34f, PaintUiPalette.TEXT_PRIMARY,
        )
        val layoutShort = if (s.controlLayout == ControlLayout.LEFT_DPAD_RIGHT_ACTION) "LEFT D-PAD" else "RIGHT D-PAD"
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TOUCH: $layoutShort",
            controlsBtn.x + controlsBtn.w * 0.5f, controlsBtn.y + 24f, 0.34f, PaintUiPalette.TEXT_PRIMARY,
        )
        val rmText = if (sysReduced) "REDUCED MOTION: ON (SYSTEM)" else "REDUCED MOTION: ${if (s.reducedMotion) "ON" else "OFF"}"
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, rmText,
            reducedMotionBtn.x + reducedMotionBtn.w * 0.5f, reducedMotionBtn.y + 24f, 0.34f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RESET PROGRESS",
            resetBtn.x + resetBtn.w * 0.5f, resetBtn.y + 24f, 0.34f, PaintUiPalette.ACCENT_DANGER,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ABOUT PAINT PANIC",
            settingsAboutBtn.x + settingsAboutBtn.w * 0.5f, settingsAboutBtn.y + 24f, 0.34f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "DONE",
            settingsCloseBtn.x + settingsCloseBtn.w * 0.5f, settingsCloseBtn.y + 24f, 0.42f, PaintUiPalette.TEXT_ON_ACCENT,
        )
        batch.end()
    }

    private fun drawResetConfirmModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 220f, cy - 125f, 440f, 250f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, PaintUiPalette.ACCENT_DANGER)

        resetCancelBtn.set(cx - 190f, cardRect.y + 28f, 180f, 48f)
        resetConfirmBtn.set(cx + 10f, cardRect.y + 28f, 180f, 48f)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, resetCancelBtn, PaintUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, resetConfirmBtn, PaintUiPalette.ACCENT_DANGER)
        shapes.end()

        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET ALL PROGRESS?", cx, cardRect.y + 206f, 0.46f, PaintUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLEARS HIGH SCORES, UNLOCKS,", cx, cardRect.y + 154f, 0.32f, PaintUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "AND MOTTO WORDS.", cx, cardRect.y + 124f, 0.32f, PaintUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", resetCancelBtn.x + 90f, resetCancelBtn.y + 24f, 0.38f, PaintUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET", resetConfirmBtn.x + 90f, resetConfirmBtn.y + 24f, 0.38f, PaintUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun drawAboutModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 260f, cy - 196f, 520f, 392f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, PaintUiPalette.ACCENT_PRIMARY)

        privacyBtn.set(cx - 224f, cardRect.y + 94f, 214f, 48f)
        rateBtn.set(cx + 10f, cardRect.y + 94f, 214f, 48f)
        aboutCloseBtn.set(cx - 110f, cardRect.y + 28f, 220f, 48f)

        val trustPillW = 428f
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, cx - trustPillW * 0.5f, cardRect.y + 194f, trustPillW, 34f, 17f, PaintUiPalette.SURFACE_ELEVATED
        )
        GameUiPrimitives.drawButtonFilled(shapes, privacyBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, rateBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, aboutCloseBtn, PaintUiPalette.ACCENT_PRIMARY)
        shapes.end()

        val font = sprites.font
        batch.begin()
        val logoTex = sprites.happyPuppyLogo
        val logoH = 56f
        val logoW = logoTex.width * (logoH / logoTex.height.toFloat())
        batch.draw(logoTex, cx - logoW * 0.5f, cardRect.y + 314f, logoW, logoH)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAINT PANIC", cx, cardRect.y + 292f, 0.50f, PaintUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "v${buildInfo.versionName} (${buildInfo.versionCode}) - HAPPY PUPPY APPS",
            cx, cardRect.y + 256f, 0.30f, PaintUiPalette.TEXT_SECONDARY,
        )
        val trustText = "OFFLINE - AD-FREE - NO DATA COLLECTED"
        val trustMaxW = trustPillW - 24f
        font.data.setScale(0.28f)
        layout.setText(font, trustText)
        val trustScale = if (layout.width > trustMaxW && layout.width > 0f) 0.28f * (trustMaxW / layout.width) else 0.28f
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, trustText,
            cx, cardRect.y + 211f, trustScale, PaintUiPalette.ACCENT_SUCCESS,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "INSPIRED BY 1983 BRISTLES & TCHAIKOVSKY",
            cx, cardRect.y + 168f, 0.28f, PaintUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PRIVACY POLICY",
            privacyBtn.x + privacyBtn.w * 0.5f, privacyBtn.y + 24f, 0.32f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RATE ON PLAY",
            rateBtn.x + rateBtn.w * 0.5f, rateBtn.y + 24f, 0.32f, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "CLOSE",
            aboutCloseBtn.x + aboutCloseBtn.w * 0.5f, aboutCloseBtn.y + 24f, 0.40f, PaintUiPalette.TEXT_ON_ACCENT,
        )
        batch.end()
    }
}
