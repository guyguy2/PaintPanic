package com.happypuppy.paintpanic.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.paintpanic.render.PaintSprites
import com.happypuppy.paintpanic.sim.ControlLayout
import com.happypuppy.paintpanic.sim.GamePhase
import com.happypuppy.paintpanic.sim.HouseCatalog
import com.happypuppy.paintpanic.sim.MusicStyle
import com.happypuppy.paintpanic.sim.PaintEngine
import com.happypuppy.paintpanic.sim.PaintWorld
import com.happypuppy.paintpanic.sim.Ruleset
import java.util.Locale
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
    private val ui = PaintUiLayout()

    // Cached HUD strings to eliminate per-frame formatting & string allocations
    private var cachedBrushes: Int = Int.MIN_VALUE
    private var cachedBrushesText: String = ""
    private var cachedStageTier: Int = Int.MIN_VALUE
    private var cachedStageHouse: Int = Int.MIN_VALUE
    private var cachedStageText: String = ""
    private var cachedStatusPct: Int = Int.MIN_VALUE
    private var cachedStatusCharges: Int = Int.MIN_VALUE
    private var cachedStatusDry: Boolean = false
    private var cachedStatusText: String = ""
    private var cachedTimerSec: Int = Int.MIN_VALUE
    private var cachedTimerText: String = "00:00"
    private var cachedScore: Int = Int.MIN_VALUE
    private var cachedScoreText: String = "000000"

    // Scratch colors for zero-GC intro fade rendering
    private val introScratchColor = Color()
    private val introTextColor = Color()
    private val introAccentColor = Color()
    private val introMutedColor = Color()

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
                if (ui.resetCancelBtn.hitContains(wx, wy)) {
                    modalOverlay = ModalOverlay.SETTINGS
                    return HudAction.CancelResetProgress
                }
                if (ui.resetConfirmBtn.hitContains(wx, wy)) {
                    modalOverlay = ModalOverlay.SETTINGS
                    return HudAction.ConfirmResetProgress
                }
                return null
            }
            ModalOverlay.ABOUT -> {
                if (ui.privacyBtn.hitContains(wx, wy)) return HudAction.OpenPrivacyPolicy
                if (ui.rateBtn.hitContains(wx, wy)) return HudAction.RateApp
                if (ui.aboutCloseBtn.hitContains(wx, wy) || ui.aboutCloseXBtn.hitContains(wx, wy) || !ui.cardRect.contains(wx, wy)) {
                    modalOverlay = ModalOverlay.NONE
                    return HudAction.CloseOverlay
                }
                return null
            }
            ModalOverlay.SETTINGS -> {
                if (ui.musicStyleBtn.hitContains(wx, wy)) return HudAction.CycleMusicStyle
                if (ui.soundBtn.hitContains(wx, wy)) return HudAction.ToggleSound
                if (ui.hapticsBtn.hitContains(wx, wy)) return HudAction.ToggleHaptics
                if (ui.controlsBtn.hitContains(wx, wy)) return HudAction.ToggleControlLayout
                if (ui.reducedMotionBtn.hitContains(wx, wy)) return HudAction.ToggleReducedMotion
                if (ui.resetBtn.hitContains(wx, wy)) {
                    modalOverlay = ModalOverlay.RESET_CONFIRM
                    return HudAction.RequestResetProgress
                }
                if (ui.settingsAboutBtn.hitContains(wx, wy)) {
                    modalOverlay = ModalOverlay.ABOUT
                    return HudAction.OpenAbout
                }
                if (ui.settingsCloseBtn.hitContains(wx, wy) || ui.settingsCloseXBtn.hitContains(wx, wy) || !ui.cardRect.contains(wx, wy)) {
                    modalOverlay = ModalOverlay.NONE
                    return HudAction.CloseOverlay
                }
                return null
            }
            ModalOverlay.NONE -> Unit
        }

        return when (engine.phase) {
            GamePhase.PLAYING -> {
                if (ui.pauseHitRect.contains(wx, wy)) HudAction.Pause else null
            }
            GamePhase.READY -> {
                when {
                    ui.arcadeBtn.hitContains(wx, wy) -> HudAction.SelectRuleset(Ruleset.ARCADE_16BIT)
                    ui.classicBtn.hitContains(wx, wy) -> HudAction.SelectRuleset(Ruleset.CLASSIC_1983)
                    ui.crewBtn.hitContains(wx, wy) -> HudAction.CycleCrew
                    ui.playBtn.hitContains(wx, wy) -> HudAction.Play
                    ui.tierSelectBtn.hitContains(wx, wy) -> HudAction.OpenTierSelect
                    ui.mottoBtn.hitContains(wx, wy) -> HudAction.OpenMottoGallery
                    ui.settingsBtn.hitContains(wx, wy) -> {
                        modalOverlay = ModalOverlay.SETTINGS
                        HudAction.OpenSettings
                    }
                    ui.aboutBtn.hitContains(wx, wy) -> {
                        modalOverlay = ModalOverlay.ABOUT
                        HudAction.OpenAbout
                    }
                    else -> null
                }
            }
            GamePhase.TIER_SELECT -> {
                for (i in 0 until 6) {
                    if (ui.tierTabBtns[i].hitContains(wx, wy)) {
                        selectedTierTab = i + 1
                        return null
                    }
                }
                for (i in 0 until 8) {
                    if (ui.houseBtns[i].hitContains(wx, wy)) {
                        val hIdx = i + 1
                        val unlocked = hIdx == 1 || engine.progress.isHouseUnlocked(selectedTierTab, hIdx)
                        if (unlocked) {
                            return HudAction.StartHouse(selectedTierTab, hIdx)
                        }
                        return null
                    }
                }
                if (ui.tierBackBtn.hitContains(wx, wy)) HudAction.BackToMenu else null
            }
            GamePhase.MOTTO_GALLERY -> {
                if (ui.mottoBackBtn.hitContains(wx, wy)) HudAction.BackToMenu else null
            }
            GamePhase.HOUSE_COMPLETE, GamePhase.TIER_COMPLETE -> {
                when {
                    ui.nextHouseBtn.hitContains(wx, wy) -> HudAction.NextHouse
                    ui.completeMenuBtn.hitContains(wx, wy) -> HudAction.BackToMenu
                    else -> null
                }
            }
            GamePhase.PAUSED -> {
                when {
                    ui.resumeBtn.hitContains(wx, wy) -> HudAction.Resume
                    ui.pauseRestartBtn.hitContains(wx, wy) -> HudAction.Restart
                    ui.pauseSettingsBtn.hitContains(wx, wy) -> {
                        modalOverlay = ModalOverlay.SETTINGS
                        HudAction.OpenSettings
                    }
                    ui.pauseMenuBtn.hitContains(wx, wy) -> HudAction.BackToMenu
                    else -> null
                }
            }
            GamePhase.GAME_OVER -> {
                when {
                    ui.retryBtn.hitContains(wx, wy) -> HudAction.Restart
                    ui.gameOverMenuBtn.hitContains(wx, wy) -> HudAction.BackToMenu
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
        safeInsets: SafeAreaInsets = SafeAreaInsets.ZERO,
    ) {
        val usesDryBrush = engine.house.twist.usesDryBrush
        ui.computeHud(leftX, bottomY, worldW, worldH, usesDryBrush, safeInsets)
        val topY = bottomY + worldH

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = PaintUiPalette.SURFACE_HUD
        shapes.rect(leftX, ui.hudY, worldW, topY - ui.hudY)
        shapes.color = PaintUiPalette.BORDER_SUBTLE
        shapes.rect(leftX, ui.hudY, worldW, 2f)

        // House progress bar in center
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, ui.hudBarX, ui.hudBarY, ui.hudBarW, 14f, 7f, PaintUiPalette.SURFACE_ELEVATED
        )
        val pct = engine.paintedPercent
        val fillW = (ui.hudBarW * (pct / 100f)).coerceIn(0f, ui.hudBarW)
        if (fillW > 2f) {
            val barCol = if (pct >= 100) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.ACCENT_PRIMARY
            GameUiPrimitives.drawRoundedRectFilled(shapes, ui.hudBarX, ui.hudBarY, fillW, 14f, 7f, barCol)
        }

        // Dry Brush tank gauge beside progress bar (non-overlapping)
        if (usesDryBrush) {
            GameUiPrimitives.drawRoundedRectFilled(
                shapes, ui.hudDryBarX, ui.hudBarY, ui.hudDryBarW, 14f, 7f, PaintUiPalette.SURFACE_ELEVATED
            )
            val ratio = engine.player.brushCharges / PaintWorld.MAX_DRY_CHARGES.toFloat()
            if (ratio > 0f) {
                val dryCol = if (engine.player.brushCharges <= 2) PaintUiPalette.ACCENT_DANGER else PaintUiPalette.ACCENT_WARN
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes, ui.hudDryBarX, ui.hudBarY, ui.hudDryBarW * ratio, 14f, 7f, dryCol
                )
            }
        }

        // Pause button (Tier 1 vector icon)
        GameUiPrimitives.drawButtonFilled(
            shapes, ui.pauseBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE, radius = 10f
        )
        PaintUiIcons.drawPauseIcon(shapes, ui.pauseBtn.centerX, ui.pauseBtn.centerY, PaintUiPalette.TEXT_PRIMARY)
        shapes.end()

        val font = sprites.font
        batch.begin()
        // Left: brushes + stage pill + twist badge
        if (engine.brushes != cachedBrushes) {
            cachedBrushes = engine.brushes
            cachedBrushesText = "x${engine.brushes}"
        }
        if (engine.selectedTier != cachedStageTier || engine.selectedHouseIndex != cachedStageHouse) {
            cachedStageTier = engine.selectedTier
            cachedStageHouse = engine.selectedHouseIndex
            cachedStageText = "T${engine.selectedTier}-H${engine.selectedHouseIndex}"
        }
        batch.draw(sprites.hudBrushIcon, ui.hudBrushIconX, ui.hudY + 13f, 26f, 26f)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, cachedBrushesText,
            ui.hudBrushTextX, ui.hudY + 26f, scale = PaintTypography.HUD_VALUE,
            color = if (engine.brushes <= 2) PaintUiPalette.ACCENT_DANGER else PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, cachedStageText,
            ui.hudStageX, ui.hudStageY, scale = PaintTypography.HUD_STAGE, color = PaintUiPalette.ACCENT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, engine.house.twist.badgeLabel,
            ui.hudStageX, ui.hudTwistY, scale = PaintTypography.HUD_BADGE, color = PaintUiPalette.ACCENT_WARN,
        )
        if (engine.player.rollerTimer > 0f) {
            batch.draw(sprites.hudRollerBadge, ui.hudRollerBadgeX, ui.hudY + 13f, 26f, 26f)
        }

        // Center: % painted + timer
        val charges = engine.player.brushCharges
        if (pct != cachedStatusPct || charges != cachedStatusCharges || usesDryBrush != cachedStatusDry) {
            cachedStatusPct = pct
            cachedStatusCharges = charges
            cachedStatusDry = usesDryBrush
            cachedStatusText = if (usesDryBrush) {
                "PAINT $pct% DRY $charges/8"
            } else {
                "PAINTED $pct%"
            }
        }
        GameUiPrimitives.drawLeftText(
            batch, font, layout, cachedStatusText,
            ui.hudBarX, ui.hudStatusY, scale = PaintTypography.HUD_BADGE, color = PaintUiPalette.TEXT_PRIMARY,
        )
        val sec = ceil(engine.timeRemaining.toDouble()).toInt().coerceAtLeast(0)
        if (sec != cachedTimerSec) {
            cachedTimerSec = sec
            val mm = sec / 60
            val ss = sec % 60
            cachedTimerText = String.format(Locale.ROOT, "%02d:%02d", mm, ss)
        }
        GameUiPrimitives.drawLeftText(
            batch, font, layout, cachedTimerText,
            ui.hudTimerX, ui.hudY + 26f, scale = PaintTypography.HUD_VALUE,
            color = if (sec <= 20) PaintUiPalette.ACCENT_DANGER else PaintUiPalette.TEXT_PRIMARY,
        )

        // Right: Score (Pause uses Tier 1 vector icon)
        if (engine.score != cachedScore) {
            cachedScore = engine.score
            cachedScoreText = String.format(Locale.ROOT, "%06d", engine.score)
        }
        GameUiPrimitives.drawRightText(
            batch, font, layout, cachedScoreText,
            ui.hudScoreRightX, ui.hudY + 26f, scale = PaintTypography.HUD_VALUE, color = PaintUiPalette.ACCENT_SUCCESS,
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
        ui.computeIntro(leftX, bottomY, worldW, worldH)
        val cx = ui.introCenterX
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        introScratchColor.set(0.043f, 0.063f, 0.125f, splash.backdropAlpha)
        shapes.color = introScratchColor
        shapes.rect(leftX, bottomY, worldW, worldH)
        shapes.end()

        val cAlpha = splash.contentAlpha
        if (cAlpha <= 0.01f) return

        // Progress bar
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        introScratchColor.set(0.094f, 0.133f, 0.239f, cAlpha)
        shapes.color = introScratchColor
        shapes.rect(cx - 110f, ui.introProgressBarY, 220f, 6f)
        introScratchColor.set(0.133f, 0.827f, 0.933f, cAlpha)
        shapes.color = introScratchColor
        shapes.rect(cx - 110f, ui.introProgressBarY, 220f * splash.progress, 6f)
        shapes.end()

        val font = sprites.font
        batch.begin()
        val logoTex = sprites.happyPuppyLogo
        val scale = splash.contentScale
        val logoH = 88f * scale
        val logoW = logoTex.width * (logoH / logoTex.height.toFloat())
        batch.setColor(1f, 1f, 1f, cAlpha)
        batch.draw(logoTex, cx - logoW * 0.5f, ui.introLogoY, logoW, logoH)
        batch.draw(sprites.hudRollerBadge, cx - 210f, ui.introTitleY - 22f, 44f, 44f)
        batch.draw(sprites.hudBrushIcon, cx + 166f, ui.introTitleY - 22f, 44f, 44f)
        batch.color = Color.WHITE

        introTextColor.set(0.97f, 0.98f, 0.99f, cAlpha)
        introAccentColor.set(0.133f, 0.827f, 0.933f, cAlpha)
        introMutedColor.set(0.58f, 0.64f, 0.72f, cAlpha)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "HAPPY PUPPY APPS PRESENTS", cx, ui.introPresentsY, PaintTypography.SECTION_HEADER, introMutedColor
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PAINT PANIC", cx, ui.introTitleY, PaintTypography.TITLE_HERO * scale, introAccentColor
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "16-BIT CUTAWAY HOUSE EDITION", cx, ui.introEditionY, PaintTypography.SECTION_HEADER, introTextColor
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TAP TO SKIP", cx, ui.introSkipY, PaintTypography.BODY_SECONDARY, introMutedColor
        )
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
        safeInsets: SafeAreaInsets = SafeAreaInsets.ZERO,
        systemReducedMotion: Boolean = buildInfo.systemReducedMotion,
    ) {
        when (modalOverlay) {
            ModalOverlay.SETTINGS -> {
                drawSettingsModal(shapes, batch, engine, leftX, bottomY, worldW, worldH, safeInsets, systemReducedMotion)
                return
            }
            ModalOverlay.ABOUT -> {
                drawAboutModal(shapes, batch, leftX, bottomY, worldW, worldH, safeInsets)
                return
            }
            ModalOverlay.RESET_CONFIRM -> {
                drawResetConfirmModal(shapes, batch, leftX, bottomY, worldW, worldH, safeInsets)
                return
            }
            ModalOverlay.NONE -> Unit
        }

        when (engine.phase) {
            GamePhase.READY -> drawTitleScreen(shapes, batch, engine, leftX, bottomY, worldW, worldH, safeInsets)
            GamePhase.TIER_SELECT -> drawTierSelectScreen(shapes, batch, engine, leftX, bottomY, worldW, worldH, safeInsets)
            GamePhase.MOTTO_GALLERY -> drawMottoGalleryScreen(shapes, batch, engine, leftX, bottomY, worldW, worldH, safeInsets)
            GamePhase.HOUSE_COMPLETE, GamePhase.TIER_COMPLETE ->
                drawHouseCompleteModal(shapes, batch, engine, leftX, bottomY, worldW, worldH, safeInsets)
            GamePhase.PAUSED -> drawPauseModal(shapes, batch, engine, leftX, bottomY, worldW, worldH, safeInsets)
            GamePhase.GAME_OVER -> drawGameOverModal(shapes, batch, engine, leftX, bottomY, worldW, worldH, safeInsets)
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
        safeInsets: SafeAreaInsets,
    ) {
        ui.computeTitle(leftX, bottomY, worldW, worldH, safeInsets)
        val cx = ui.cardRect.centerX
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes, leftX, bottomY, worldW, worldH, ui.cardRect, PaintUiPalette.ACCENT_PRIMARY
        )

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(
            shapes, ui.arcadeBtn,
            if (engine.ruleset == Ruleset.ARCADE_16BIT) PaintUiPalette.ACCENT_PRIMARY else PaintUiPalette.SURFACE_ELEVATED,
            PaintUiPalette.BORDER_SUBTLE,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, ui.classicBtn,
            if (engine.ruleset == Ruleset.CLASSIC_1983) PaintUiPalette.ACCENT_WARN else PaintUiPalette.SURFACE_ELEVATED,
            PaintUiPalette.BORDER_SUBTLE,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.crewBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, ui.playBtn, PaintUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawButtonFilled(shapes, ui.tierSelectBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawGridIcon(
            shapes, ui.tierSelectBtn.x + PaintUiControls.ICON_INSET_X, ui.tierSelectBtn.centerY,
            PaintUiPalette.ACCENT_PRIMARY, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.mottoBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawStarIcon(
            shapes, ui.mottoBtn.x + PaintUiControls.ICON_INSET_X, ui.mottoBtn.centerY,
            PaintUiPalette.ACCENT_WARN, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.settingsBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawSettingsGearIcon(
            shapes, ui.settingsBtn.x + PaintUiControls.ICON_INSET_X, ui.settingsBtn.centerY,
            PaintUiPalette.TEXT_PRIMARY, PaintUiPalette.SURFACE_ELEVATED, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.aboutBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawInfoIcon(
            shapes, ui.aboutBtn.x + PaintUiControls.ICON_INSET_X, ui.aboutBtn.centerY,
            PaintUiPalette.ACCENT_PRIMARY, PaintUiPalette.SURFACE_ELEVATED, scale = 0.82f,
        )
        shapes.end()

        val font = sprites.font
        batch.begin()
        batch.draw(sprites.hudRollerBadge, ui.cardRect.x + 32f, ui.titleY - 22f, 44f, 44f)
        batch.draw(sprites.hudBrushIcon, ui.cardRect.right - 76f, ui.titleY - 22f, 44f, 44f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PAINT PANIC", cx, ui.titleY, PaintTypography.TITLE_HERO, PaintUiPalette.TEXT_PRIMARY
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "48 CUTAWAY HOUSES - NUTCRACKER SUITE SOUNDTRACK",
            cx, ui.titleSubtitleY, PaintTypography.BODY_SECONDARY, PaintUiPalette.TEXT_SECONDARY,
        )
        val best = engine.progress.highScoreFor(engine.ruleset)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "BEST (${engine.ruleset.label}): $best",
            cx, ui.titleBestY, PaintTypography.SECTION_HEADER, PaintUiPalette.ACCENT_WARN,
        )

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ARCADE 16-BIT",
            ui.arcadeBtn.centerX, ui.arcadeBtn.centerY, PaintTypography.ROW_LABEL,
            if (engine.ruleset == Ruleset.ARCADE_16BIT) PaintUiPalette.TEXT_ON_ACCENT else PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "CLASSIC 1983",
            ui.classicBtn.centerX, ui.classicBtn.centerY, PaintTypography.ROW_LABEL,
            if (engine.ruleset == Ruleset.CLASSIC_1983) PaintUiPalette.TEXT_ON_ACCENT else PaintUiPalette.TEXT_PRIMARY,
        )

        // Crew colorway preview
        batch.draw(sprites.pipIdle, ui.crewBtn.x + 14f, ui.crewBtn.y + 7f, 18f, 38f)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PAINTER: ${engine.selectedCrew.displayName.uppercase()}",
            ui.crewBtn.centerX + 12f, ui.crewBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PLAY",
            ui.playBtn.centerX, ui.playBtn.centerY, PaintTypography.CTA_HERO, PaintUiPalette.TEXT_ON_ACCENT,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TIER SELECT (48)",
            ui.tierSelectBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.tierSelectBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MOTTO GALLERY",
            ui.mottoBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.mottoBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SETTINGS",
            ui.settingsBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.settingsBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ABOUT",
            ui.aboutBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.aboutBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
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
        safeInsets: SafeAreaInsets,
    ) {
        ui.computeTierSelect(leftX, bottomY, worldW, worldH, safeInsets)
        val cx = ui.cardRect.centerX
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes, leftX, bottomY, worldW, worldH, ui.cardRect, PaintUiPalette.ACCENT_PRIMARY
        )

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in 0 until 6) {
            val active = selectedTierTab == i + 1
            GameUiPrimitives.drawButtonFilled(
                shapes, ui.tierTabBtns[i],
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
                shapes, ui.houseBtns[i],
                if (unlocked) PaintUiPalette.SURFACE_ELEVATED else PaintUiPalette.BG_CANVAS,
                border, radius = 10f,
            )
        }
        GameUiPrimitives.drawButtonFilled(shapes, ui.tierBackBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawBackArrowIcon(
            shapes, ui.tierBackBtn.x + PaintUiControls.ICON_INSET_X, ui.tierBackBtn.centerY,
            PaintUiPalette.TEXT_PRIMARY, scale = 0.86f,
        )
        shapes.end()

        val tierSpec = HouseCatalog.tierSpec(selectedTierTab)
        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SELECT TIER & HOUSE (48 STRUCTURES)",
            cx, ui.tierTitleY, PaintTypography.WIDE_TITLE, PaintUiPalette.TEXT_PRIMARY,
        )
        for (i in 0 until 6) {
            val active = selectedTierTab == i + 1
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "TIER ${i + 1}",
                ui.tierTabBtns[i].centerX, ui.tierTabBtns[i].centerY, PaintTypography.ROW_LABEL,
                if (active) PaintUiPalette.TEXT_ON_ACCENT else PaintUiPalette.TEXT_PRIMARY,
            )
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TIER ${tierSpec.tier}: ${tierSpec.name.uppercase()} - ${tierSpec.twist.badgeLabel}",
            cx, ui.tierSubtitleY, PaintTypography.SECTION_HEADER, PaintUiPalette.ACCENT_WARN,
        )

        for (i in 0 until 8) {
            val hIdx = i + 1
            val house = HouseCatalog.getHouse(selectedTierTab, hIdx)
            val unlocked = hIdx == 1 || engine.progress.isHouseUnlocked(selectedTierTab, hIdx)
            val cleared = engine.progress.isMottoWordUnlocked(selectedTierTab, hIdx)
            val btn = ui.houseBtns[i]
            val bx = btn.centerX
            val by = btn.y
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, "T${selectedTierTab}-H$hIdx",
                bx, by + 70f, PaintTypography.SECTION_HEADER,
                if (unlocked) PaintUiPalette.ACCENT_PRIMARY else PaintUiPalette.TEXT_SECONDARY,
            )
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, house.templateName.uppercase(),
                bx, by + 46f, PaintTypography.BODY_SECONDARY,
                if (unlocked) PaintUiPalette.TEXT_PRIMARY else PaintUiPalette.TEXT_SECONDARY,
            )
            val sub = when {
                cleared -> "CLEARED (${house.panels.size}p)"
                unlocked -> "${house.panels.size} PANELS"
                else -> "LOCKED"
            }
            GameUiPrimitives.drawCenteredText(
                batch, font, layout, sub,
                bx, by + 22f, PaintTypography.BODY_SECONDARY,
                if (cleared) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.TEXT_SECONDARY,
            )
        }

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "BACK",
            ui.tierBackBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.tierBackBtn.centerY, PaintTypography.BUTTON_LABEL, PaintUiPalette.TEXT_PRIMARY,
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
        safeInsets: SafeAreaInsets,
    ) {
        ui.computeMottoGallery(leftX, bottomY, worldW, worldH, safeInsets)
        val cx = ui.cardRect.centerX
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes, leftX, bottomY, worldW, worldH, ui.cardRect, PaintUiPalette.ACCENT_SUCCESS
        )

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in 0 until 6) {
            val row = ui.mottoRowRects[i]
            GameUiPrimitives.drawRoundedRectFilled(
                shapes, row.x, row.y, row.w, row.h, 10f, PaintUiPalette.SURFACE_ELEVATED
            )
        }
        GameUiPrimitives.drawButtonFilled(shapes, ui.mottoBackBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawBackArrowIcon(
            shapes, ui.mottoBackBtn.x + PaintUiControls.ICON_INSET_X, ui.mottoBackBtn.centerY,
            PaintUiPalette.TEXT_PRIMARY, scale = 0.86f,
        )
        shapes.end()

        val unlockedTotal = engine.progress.mottoWordsUnlocked.count { it }
        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "HIDDEN MOTTO GALLERY ($unlockedTotal / 48 WORDS)",
            cx, ui.mottoTitleY, PaintTypography.WIDE_TITLE, PaintUiPalette.TEXT_PRIMARY,
        )
        for (t in 1..6) {
            val tierSpec = HouseCatalog.tierSpec(t)
            val ry = ui.mottoRowRects[t - 1].centerY
            val words = (1..8).joinToString(" ") { h ->
                if (engine.progress.isMottoWordUnlocked(t, h)) tierSpec.mottoWords[h - 1].uppercase() else "____"
            }
            GameUiPrimitives.drawLeftText(
                batch, font, layout, "T$t:",
                ui.mottoTagX, ry, PaintTypography.SECTION_HEADER, PaintUiPalette.ACCENT_WARN,
            )
            GameUiPrimitives.drawLeftText(
                batch, font, layout, words,
                ui.mottoWordsX, ry, PaintTypography.BODY_SECONDARY, PaintUiPalette.TEXT_PRIMARY,
            )
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "BACK",
            ui.mottoBackBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.mottoBackBtn.centerY, PaintTypography.BUTTON_LABEL, PaintUiPalette.TEXT_PRIMARY,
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
        safeInsets: SafeAreaInsets,
    ) {
        val summary = engine.lastCompleteSummary ?: return
        ui.computeHouseComplete(leftX, bottomY, worldW, worldH, safeInsets)
        val cx = ui.cardRect.centerX
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes, leftX, bottomY, worldW, worldH, ui.cardRect, PaintUiPalette.ACCENT_SUCCESS
        )

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            ui.completeMottoBox.x, ui.completeMottoBox.y, ui.completeMottoBox.w, ui.completeMottoBox.h,
            12f, PaintUiPalette.SURFACE_ELEVATED,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.completeMenuBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawHomeIcon(
            shapes, ui.completeMenuBtn.x + PaintUiControls.ICON_INSET_X, ui.completeMenuBtn.centerY,
            PaintUiPalette.TEXT_PRIMARY, PaintUiPalette.SURFACE_ELEVATED, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.nextHouseBtn, PaintUiPalette.ACCENT_SUCCESS)
        shapes.end()

        val font = sprites.font
        batch.begin()
        val heading = if (summary.isTierFinal) "TIER ${summary.tier} COMPLETE!" else "HOUSE CLEARED!"
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, heading, cx, ui.completeTitleY, PaintTypography.COMPLETE_TITLE, PaintUiPalette.ACCENT_SUCCESS
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "T${summary.tier}-H${summary.houseIndex} ${summary.templateName.uppercase()}",
            cx, ui.completeSubtitleY, PaintTypography.SECTION_HEADER, PaintUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TIME BONUS: +${summary.timeBonusScore} (${summary.timeRemainingSec}s)   +${summary.brushesEarned} BRUSHES",
            cx, ui.completeBonusY, PaintTypography.BODY_SECONDARY, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SCORE: ${summary.totalScore}",
            cx, ui.completeScoreY, PaintTypography.SCORE_HIGHLIGHT, PaintUiPalette.ACCENT_WARN,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MOTTO WORD UNLOCKED: \"${summary.revealedWord.uppercase()}\"",
            cx, ui.completeMottoHeaderY, PaintTypography.SECTION_HEADER, PaintUiPalette.ACCENT_PRIMARY,
        )
        val line = summary.fullMottoWords.indices.joinToString(" ") { idx ->
            if (summary.mottoRevealedMask.getOrElse(idx) { false }) summary.fullMottoWords[idx].uppercase() else "____"
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, line, cx, ui.completeMottoLineY, PaintTypography.BODY_SECONDARY, PaintUiPalette.TEXT_PRIMARY
        )

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MENU",
            ui.completeMenuBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.completeMenuBtn.centerY, PaintTypography.BUTTON_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, if (summary.isTierFinal) "NEXT TIER" else "NEXT HOUSE",
            ui.nextHouseBtn.centerX, ui.nextHouseBtn.centerY, PaintTypography.CTA_CONFIRM, PaintUiPalette.TEXT_ON_ACCENT,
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
        safeInsets: SafeAreaInsets,
    ) {
        ui.computePause(leftX, bottomY, worldW, worldH, safeInsets)
        val cx = ui.cardRect.centerX
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes, leftX, bottomY, worldW, worldH, ui.cardRect, PaintUiPalette.ACCENT_PRIMARY
        )

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, ui.resumeBtn, PaintUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, ui.pauseRestartBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawRestartIcon(
            shapes, ui.pauseRestartBtn.x + PaintUiControls.ICON_INSET_X, ui.pauseRestartBtn.centerY,
            PaintUiPalette.ACCENT_PRIMARY, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.pauseSettingsBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawSettingsGearIcon(
            shapes, ui.pauseSettingsBtn.x + PaintUiControls.ICON_INSET_X, ui.pauseSettingsBtn.centerY,
            PaintUiPalette.TEXT_PRIMARY, PaintUiPalette.SURFACE_ELEVATED, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.pauseMenuBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawHomeIcon(
            shapes, ui.pauseMenuBtn.x + PaintUiControls.ICON_INSET_X, ui.pauseMenuBtn.centerY,
            PaintUiPalette.TEXT_PRIMARY, PaintUiPalette.SURFACE_ELEVATED, scale = 0.82f,
        )
        shapes.end()

        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PAUSED", cx, ui.pauseTitleY, PaintTypography.MODAL_TITLE, PaintUiPalette.TEXT_PRIMARY
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "T${engine.selectedTier}-H${engine.selectedHouseIndex}  ${engine.paintedPercent}% PAINTED",
            cx, ui.pauseSubtitleY, PaintTypography.SECTION_HEADER, PaintUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RESUME", ui.resumeBtn.centerX, ui.resumeBtn.centerY, PaintTypography.CTA_PRIMARY, PaintUiPalette.TEXT_ON_ACCENT
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RESTART HOUSE", ui.pauseRestartBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.pauseRestartBtn.centerY, PaintTypography.BUTTON_LABEL, PaintUiPalette.TEXT_PRIMARY
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SETTINGS", ui.pauseSettingsBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.pauseSettingsBtn.centerY, PaintTypography.BUTTON_LABEL, PaintUiPalette.TEXT_PRIMARY
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MAIN MENU", ui.pauseMenuBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.pauseMenuBtn.centerY, PaintTypography.BUTTON_LABEL, PaintUiPalette.TEXT_PRIMARY
        )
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
        safeInsets: SafeAreaInsets,
    ) {
        ui.computeGameOver(leftX, bottomY, worldW, worldH, safeInsets)
        val cx = ui.cardRect.centerX
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes, leftX, bottomY, worldW, worldH, ui.cardRect, PaintUiPalette.ACCENT_DANGER
        )

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, ui.retryBtn, PaintUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, ui.gameOverMenuBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawHomeIcon(
            shapes, ui.gameOverMenuBtn.x + PaintUiControls.ICON_INSET_X, ui.gameOverMenuBtn.centerY,
            PaintUiPalette.TEXT_PRIMARY, PaintUiPalette.SURFACE_ELEVATED, scale = 0.82f,
        )
        shapes.end()

        val best = engine.progress.highScoreFor(engine.ruleset)
        val isNewBest = engine.score > 0 && engine.score >= best
        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "GAME OVER", cx, ui.gameOverTitleY, PaintTypography.MODAL_TITLE, PaintUiPalette.ACCENT_DANGER
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SCORE: ${engine.score}", cx, ui.gameOverScoreY, PaintTypography.SCORE_HIGHLIGHT, PaintUiPalette.TEXT_PRIMARY
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, if (isNewBest) "NEW BEST: $best!" else "BEST: $best",
            cx, ui.gameOverBestY, PaintTypography.SUBTITLE_EMPHASIS,
            if (isNewBest) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PLAY AGAIN", ui.retryBtn.centerX, ui.retryBtn.centerY, PaintTypography.CTA_PRIMARY, PaintUiPalette.TEXT_ON_ACCENT
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MAIN MENU", ui.gameOverMenuBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.gameOverMenuBtn.centerY, PaintTypography.BUTTON_LABEL, PaintUiPalette.TEXT_PRIMARY
        )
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
        safeInsets: SafeAreaInsets,
        systemReducedMotion: Boolean,
    ) {
        ui.computeSettings(leftX, bottomY, worldW, worldH, safeInsets)
        val cx = ui.cardRect.centerX
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes, leftX, bottomY, worldW, worldH, ui.cardRect, PaintUiPalette.ACCENT_PRIMARY
        )

        val s = engine.progress.settings
        val sysReduced = systemReducedMotion
        val musicOn = s.musicStyle != MusicStyle.OFF
        val reducedActive = s.reducedMotion || sysReduced
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, ui.settingsCloseXBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE, radius = 10f)
        PaintUiIcons.drawCloseIcon(shapes, ui.settingsCloseXBtn.centerX, ui.settingsCloseXBtn.centerY, PaintUiPalette.TEXT_PRIMARY, scale = 0.88f)

        GameUiPrimitives.drawButtonFilled(
            shapes, ui.musicStyleBtn,
            if (musicOn) PaintUiPalette.SURFACE_ELEVATED else PaintUiPalette.BG_CANVAS,
            PaintUiPalette.ACCENT_PRIMARY,
        )
        PaintUiIcons.drawMusicIcon(
            shapes, ui.musicStyleBtn.x + PaintUiControls.ICON_INSET_X, ui.musicStyleBtn.centerY,
            if (musicOn) PaintUiPalette.ACCENT_PRIMARY else PaintUiPalette.TEXT_SECONDARY,
            muted = !musicOn, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, ui.soundBtn, PaintUiPalette.SURFACE_ELEVATED,
            if (s.soundEnabled) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.BORDER_SUBTLE,
        )
        PaintUiIcons.drawSpeakerIcon(
            shapes, ui.soundBtn.x + PaintUiControls.ICON_INSET_X, ui.soundBtn.centerY,
            if (s.soundEnabled) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.TEXT_SECONDARY,
            muted = !s.soundEnabled, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, ui.hapticsBtn, PaintUiPalette.SURFACE_ELEVATED,
            if (s.hapticsEnabled) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.BORDER_SUBTLE,
        )
        PaintUiIcons.drawHapticsIcon(
            shapes, ui.hapticsBtn.x + PaintUiControls.ICON_INSET_X, ui.hapticsBtn.centerY,
            if (s.hapticsEnabled) PaintUiPalette.ACCENT_SUCCESS else PaintUiPalette.TEXT_SECONDARY,
            PaintUiPalette.SURFACE_ELEVATED, muted = !s.hapticsEnabled, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.controlsBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.ACCENT_PRIMARY)
        PaintUiIcons.drawSwapIcon(
            shapes, ui.controlsBtn.x + PaintUiControls.ICON_INSET_X, ui.controlsBtn.centerY,
            PaintUiPalette.ACCENT_PRIMARY, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, ui.reducedMotionBtn, PaintUiPalette.SURFACE_ELEVATED,
            if (reducedActive) PaintUiPalette.ACCENT_WARN else PaintUiPalette.BORDER_SUBTLE,
        )
        PaintUiIcons.drawMotionIcon(
            shapes, ui.reducedMotionBtn.x + PaintUiControls.ICON_INSET_X, ui.reducedMotionBtn.centerY,
            if (reducedActive) PaintUiPalette.ACCENT_WARN else PaintUiPalette.TEXT_SECONDARY,
            reduced = reducedActive, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.resetBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawButtonFilled(shapes, ui.settingsAboutBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        PaintUiIcons.drawInfoIcon(
            shapes, ui.settingsAboutBtn.x + PaintUiControls.ICON_INSET_X, ui.settingsAboutBtn.centerY,
            PaintUiPalette.ACCENT_PRIMARY, PaintUiPalette.SURFACE_ELEVATED, scale = 0.82f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.settingsCloseBtn, PaintUiPalette.ACCENT_PRIMARY)
        shapes.end()

        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SETTINGS", cx, ui.settingsTitleY, PaintTypography.MODAL_TITLE, PaintUiPalette.TEXT_PRIMARY
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "AUDIO, CLASSICAL MUSIC & CONTROLS",
            ui.settingsHeaderX, ui.settingsHeaderY, PaintTypography.SECTION_HEADER, PaintUiPalette.TEXT_SECONDARY,
        )

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "MUSIC: ${s.musicStyle.label.uppercase()}",
            ui.musicStyleBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.musicStyleBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "SFX: ${if (s.soundEnabled) "ON" else "OFF"}",
            ui.soundBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.soundBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "HAPTICS: ${if (s.hapticsEnabled) "ON" else "OFF"}",
            ui.hapticsBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.hapticsBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        val layoutShort = if (s.controlLayout == ControlLayout.LEFT_DPAD_RIGHT_ACTION) "LEFT D-PAD" else "RIGHT D-PAD"
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TOUCH: $layoutShort",
            ui.controlsBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.controlsBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        val rmText = if (sysReduced) "REDUCED MOTION: ON (SYSTEM)" else "REDUCED MOTION: ${if (s.reducedMotion) "ON" else "OFF"}"
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, rmText,
            ui.reducedMotionBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.reducedMotionBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RESET PROGRESS",
            ui.resetBtn.centerX, ui.resetBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.ACCENT_DANGER,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ABOUT PAINT PANIC",
            ui.settingsAboutBtn.centerX + PaintUiControls.ICON_TEXT_SHIFT_X, ui.settingsAboutBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "DONE",
            ui.settingsCloseBtn.centerX, ui.settingsCloseBtn.centerY, PaintTypography.CTA_CONFIRM, PaintUiPalette.TEXT_ON_ACCENT,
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
        safeInsets: SafeAreaInsets,
    ) {
        ui.computeResetConfirm(leftX, bottomY, worldW, worldH, safeInsets)
        val cx = ui.cardRect.centerX
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes, leftX, bottomY, worldW, worldH, ui.cardRect, PaintUiPalette.ACCENT_DANGER
        )

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, ui.resetCancelBtn, PaintUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, ui.resetConfirmBtn, PaintUiPalette.ACCENT_DANGER)
        shapes.end()

        val font = sprites.font
        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RESET ALL PROGRESS?", cx, ui.resetTitleY, PaintTypography.WIDE_TITLE, PaintUiPalette.ACCENT_DANGER
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "CLEARS HIGH SCORES, UNLOCKS,", cx, ui.resetBodyLine1Y, PaintTypography.SECTION_HEADER, PaintUiPalette.TEXT_PRIMARY
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "AND MOTTO WORDS.", cx, ui.resetBodyLine2Y, PaintTypography.SECTION_HEADER, PaintUiPalette.TEXT_PRIMARY
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "CANCEL", ui.resetCancelBtn.centerX, ui.resetCancelBtn.centerY, PaintTypography.CTA_DIALOG, PaintUiPalette.TEXT_ON_ACCENT
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RESET", ui.resetConfirmBtn.centerX, ui.resetConfirmBtn.centerY, PaintTypography.CTA_DIALOG, PaintUiPalette.TEXT_ON_ACCENT
        )
        batch.end()
    }

    private fun drawAboutModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        safeInsets: SafeAreaInsets,
    ) {
        ui.computeAbout(leftX, bottomY, worldW, worldH, safeInsets)
        val cx = ui.cardRect.centerX
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes, leftX, bottomY, worldW, worldH, ui.cardRect, PaintUiPalette.ACCENT_PRIMARY
        )

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, ui.aboutCloseXBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE, radius = 10f)
        PaintUiIcons.drawCloseIcon(shapes, ui.aboutCloseXBtn.centerX, ui.aboutCloseXBtn.centerY, PaintUiPalette.TEXT_PRIMARY, scale = 0.88f)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            ui.aboutTrustPill.x, ui.aboutTrustPill.y, ui.aboutTrustPill.w, ui.aboutTrustPill.h,
            ui.aboutTrustPill.h * 0.5f, PaintUiPalette.SURFACE_ELEVATED,
        )
        GameUiPrimitives.drawButtonFilled(shapes, ui.privacyBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, ui.rateBtn, PaintUiPalette.SURFACE_ELEVATED, PaintUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, ui.aboutCloseBtn, PaintUiPalette.ACCENT_PRIMARY)
        shapes.end()

        val font = sprites.font
        batch.begin()
        val logoTex = sprites.happyPuppyLogo
        val logoH = ui.aboutLogoH
        val logoW = logoTex.width * (logoH / logoTex.height.toFloat())
        batch.draw(logoTex, cx - logoW * 0.5f, ui.aboutLogoY, logoW, logoH)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PAINT PANIC", cx, ui.aboutAppNameY, PaintTypography.ABOUT_APP_NAME, PaintUiPalette.TEXT_PRIMARY
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "v${buildInfo.versionName} (${buildInfo.versionCode}) - HAPPY PUPPY APPS",
            cx, ui.aboutVersionY, PaintTypography.SECTION_HEADER, PaintUiPalette.TEXT_SECONDARY,
        )
        val trustText = "OFFLINE - AD-FREE - NO DATA COLLECTED"
        val trustMaxW = ui.aboutTrustPill.w - 24f
        font.data.setScale(PaintTypography.BODY_SECONDARY)
        layout.setText(font, trustText)
        val trustScale = if (layout.width > trustMaxW && layout.width > 0f) {
            PaintTypography.BODY_SECONDARY * (trustMaxW / layout.width)
        } else {
            PaintTypography.BODY_SECONDARY
        }
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, trustText,
            cx, ui.aboutTrustPill.centerY, trustScale, PaintUiPalette.ACCENT_SUCCESS,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "INSPIRED BY 1983 BRISTLES & TCHAIKOVSKY",
            cx, ui.aboutFooterY, PaintTypography.BODY_SECONDARY, PaintUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PRIVACY POLICY",
            ui.privacyBtn.centerX, ui.privacyBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "RATE ON PLAY",
            ui.rateBtn.centerX, ui.rateBtn.centerY, PaintTypography.ROW_LABEL, PaintUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "CLOSE",
            ui.aboutCloseBtn.centerX, ui.aboutCloseBtn.centerY, PaintTypography.CTA_CONFIRM, PaintUiPalette.TEXT_ON_ACCENT,
        )
        batch.end()
    }
}
