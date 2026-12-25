package com.happypuppy.paintpanic.ui

import com.happypuppy.paintpanic.sim.ControlLayout
import com.happypuppy.paintpanic.sim.PaintWorld

/**
 * Axis-aligned hit rectangle in world units (Y-up).
 * Pure Kotlin (zero android.* or com.badlogic.gdx.* imports) for deterministic JVM layout tests.
 */
data class HitRect(
    var x: Float = 0f,
    var y: Float = 0f,
    var w: Float = 0f,
    var h: Float = 0f,
) {
    val right: Float
        get() = x + w

    val top: Float
        get() = y + h

    val centerX: Float
        get() = x + w * 0.5f

    val centerY: Float
        get() = y + h * 0.5f

    fun set(nx: Float, ny: Float, nw: Float, nh: Float): HitRect {
        x = nx
        y = ny
        w = nw
        h = nh
        return this
    }

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= x + w && py >= y && py <= y + h

    fun overlaps(other: HitRect): Boolean =
        x < other.right && right > other.x && y < other.top && top > other.y
}

/**
 * Pure-Kotlin typography tokens for arcade_ui.fnt (36px atlas, 960x540 landscape virtual world).
 * Effective equivalent sp on Pixel 10 landscape (~411dp short side): eqSp ~= 27.43 * scale.
 */
object PaintTypography {
    const val FONT_EM_SIZE = 36f
    const val FONT_CAP_HEIGHT = 27f
    const val FONT_DESCENT = 7f
    const val FONT_LINE_HEIGHT = 44f
    const val OPTICAL_CENTER_Y_OFFSET = 10.5f
    const val MIN_TOUCH_TARGET = 48f

    // Modal & screen titles (0.66 - 0.74 -> 18.1 - 20.3 sp)
    const val TITLE_HERO = 0.74f
    const val MODAL_TITLE = 0.70f
    const val ABOUT_APP_NAME = 0.70f
    const val COMPLETE_TITLE = 0.68f
    const val WIDE_TITLE = 0.66f

    // Primary CTAs (0.56 - 0.62 -> 15.4 - 17.0 sp)
    const val CTA_HERO = 0.62f
    const val CTA_PRIMARY = 0.60f
    const val CTA_CONFIRM = 0.58f
    const val CTA_DIALOG = 0.56f

    // Menu, settings, and modal button/row labels (0.50 - 0.54 -> 13.7 - 14.8 sp)
    const val BUTTON_LABEL = 0.52f
    const val ROW_LABEL = 0.50f
    const val SCORE_HIGHLIGHT = 0.52f

    // Subtitles, headers, body, and About version/trust/footer (0.42 - 0.46 -> 11.5 - 12.6 sp)
    const val SUBTITLE_EMPHASIS = 0.46f
    const val SECTION_HEADER = 0.44f
    const val BODY_SECONDARY = 0.42f

    // HUD & Gameplay
    const val HUD_VALUE = 0.48f
    const val HUD_BUTTON = 0.44f
    const val HUD_STAGE = 0.42f
    const val HUD_BADGE = 0.38f
    const val CONTROL_JUMP = 0.50f
    const val CONTROL_USE = 0.48f
    const val WORLD_POPUP = 0.44f
}

/**
 * Pure-Kotlin, zero-allocation layout geometry for all Paint Panic screens, modals, HUD, and touch controls.
 * Shared directly by PaintHudAndModals, PaintInputController, and JVM glyph-fit unit tests.
 */
class PaintUiLayout {
    val cardRect = HitRect()

    // Top HUD
    var hudY: Float = 0f
    var hudMargin: Float = 14f
    var hudBrushIconX: Float = 0f
    var hudBrushTextX: Float = 0f
    var hudStageX: Float = 0f
    var hudStageY: Float = 0f
    var hudTwistY: Float = 0f
    var hudRollerBadgeX: Float = 0f
    var hudBarX: Float = 0f
    var hudBarY: Float = 0f
    var hudBarW: Float = 0f
    var hudDryBarX: Float = 0f
    var hudDryBarW: Float = 0f
    var hudStatusY: Float = 0f
    var hudTimerX: Float = 0f
    var hudScoreRightX: Float = 0f
    val pauseBtn = HitRect()

    // Intro
    var introCenterX: Float = 0f
    var introLogoY: Float = 0f
    var introPresentsY: Float = 0f
    var introTitleY: Float = 0f
    var introEditionY: Float = 0f
    var introProgressBarY: Float = 0f
    var introSkipY: Float = 0f

    // Title (READY)
    var titleY: Float = 0f
    var titleSubtitleY: Float = 0f
    var titleBestY: Float = 0f
    val arcadeBtn = HitRect()
    val classicBtn = HitRect()
    val crewBtn = HitRect()
    val playBtn = HitRect()
    val tierSelectBtn = HitRect()
    val mottoBtn = HitRect()
    val settingsBtn = HitRect()
    val aboutBtn = HitRect()

    // Tier Select
    var tierTitleY: Float = 0f
    var tierSubtitleY: Float = 0f
    val tierTabBtns = Array(6) { HitRect() }
    val houseBtns = Array(8) { HitRect() }
    val tierBackBtn = HitRect()

    // Motto Gallery
    var mottoTitleY: Float = 0f
    val mottoRowRects = Array(6) { HitRect() }
    var mottoTagX: Float = 0f
    var mottoWordsX: Float = 0f
    val mottoBackBtn = HitRect()

    // House Complete / Tier Complete
    var completeTitleY: Float = 0f
    var completeSubtitleY: Float = 0f
    var completeBonusY: Float = 0f
    var completeScoreY: Float = 0f
    val completeMottoBox = HitRect()
    var completeMottoHeaderY: Float = 0f
    var completeMottoLineY: Float = 0f
    val completeMenuBtn = HitRect()
    val nextHouseBtn = HitRect()

    // Pause
    var pauseTitleY: Float = 0f
    var pauseSubtitleY: Float = 0f
    val resumeBtn = HitRect()
    val pauseRestartBtn = HitRect()
    val pauseSettingsBtn = HitRect()
    val pauseMenuBtn = HitRect()

    // Game Over
    var gameOverTitleY: Float = 0f
    var gameOverScoreY: Float = 0f
    var gameOverBestY: Float = 0f
    val retryBtn = HitRect()
    val gameOverMenuBtn = HitRect()

    // Settings
    var settingsTitleY: Float = 0f
    var settingsHeaderX: Float = 0f
    var settingsHeaderY: Float = 0f
    val musicStyleBtn = HitRect()
    val soundBtn = HitRect()
    val hapticsBtn = HitRect()
    val controlsBtn = HitRect()
    val reducedMotionBtn = HitRect()
    val resetBtn = HitRect()
    val settingsAboutBtn = HitRect()
    val settingsCloseBtn = HitRect()
    val settingsCloseXBtn = HitRect()

    // Reset Confirm
    var resetTitleY: Float = 0f
    var resetBodyLine1Y: Float = 0f
    var resetBodyLine2Y: Float = 0f
    val resetCancelBtn = HitRect()
    val resetConfirmBtn = HitRect()

    // About
    var aboutLogoY: Float = 0f
    var aboutLogoH: Float = 58f
    var aboutAppNameY: Float = 0f
    var aboutVersionY: Float = 0f
    val aboutTrustPill = HitRect()
    var aboutFooterY: Float = 0f
    val privacyBtn = HitRect()
    val rateBtn = HitRect()
    val aboutCloseBtn = HitRect()
    val aboutCloseXBtn = HitRect()

    // Touch Controls
    var dpadCenterX: Float = 86f
    var dpadCenterY: Float = 88f
    var dpadRadius: Float = 54f
    val jumpBtn = HitRect()
    val useBtn = HitRect()

    fun computeHud(leftX: Float, bottomY: Float, worldW: Float, worldH: Float, usesDryBrush: Boolean) {
        val topY = bottomY + worldH
        hudY = topY - PaintWorld.HUD_H
        val rightX = leftX + worldW
        hudMargin = 14f
        pauseBtn.set(
            rightX - hudMargin - PaintUiControls.PAUSE_BTN_W,
            hudY + 2f,
            PaintUiControls.PAUSE_BTN_W,
            PaintUiControls.PAUSE_BTN_H,
        )

        hudBrushIconX = leftX + hudMargin
        hudBrushTextX = leftX + hudMargin + 30f
        hudStageX = leftX + hudMargin + 80f
        hudStageY = hudY + 36f
        hudTwistY = hudY + 15f
        hudRollerBadgeX = leftX + hudMargin + 206f

        val centerX = leftX + worldW * 0.5f
        hudBarW = if (usesDryBrush) 108f else 168f
        hudBarX = centerX - 144f
        hudBarY = hudY + 10f
        hudDryBarX = hudBarX + hudBarW + 10f
        hudDryBarW = 72f
        hudStatusY = hudY + 37f
        hudTimerX = hudBarX + 206f
        hudScoreRightX = pauseBtn.x - 16f
    }

    fun computeIntro(leftX: Float, bottomY: Float, worldW: Float, worldH: Float) {
        introCenterX = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        introLogoY = cy + 64f
        introPresentsY = cy + 34f
        introTitleY = cy - 8f
        introEditionY = cy - 54f
        introProgressBarY = cy - 104f
        introSkipY = cy - 134f
    }

    fun computeTitle(leftX: Float, bottomY: Float, worldW: Float, worldH: Float) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 350f, cy - 226f, 700f, 452f)

        val btnW = 304f
        val colL = cx - btnW - 10f
        val colR = cx + 10f

        titleY = cardRect.y + 394f
        titleSubtitleY = cardRect.y + 340f
        titleBestY = cardRect.y + 308f

        arcadeBtn.set(colL, cardRect.y + 228f, btnW, 52f)
        classicBtn.set(colR, cardRect.y + 228f, btnW, 52f)
        crewBtn.set(colL, cardRect.y + 158f, btnW, 52f)
        playBtn.set(colR, cardRect.y + 156f, btnW, 56f)
        tierSelectBtn.set(colL, cardRect.y + 88f, btnW, 50f)
        mottoBtn.set(colR, cardRect.y + 88f, btnW, 50f)
        settingsBtn.set(colL, cardRect.y + 24f, btnW, 50f)
        aboutBtn.set(colR, cardRect.y + 24f, btnW, 50f)
    }

    fun computeTierSelect(leftX: Float, bottomY: Float, worldW: Float, worldH: Float) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 430f, cy - 242f, 860f, 484f)

        tierTitleY = cardRect.y + 428f
        tierSubtitleY = cardRect.y + 308f

        val tabW = 126f
        val tabGap = 10f
        val tabsStartX = cx - (6 * tabW + 5 * tabGap) * 0.5f
        val tabY = cardRect.y + 332f
        for (i in 0 until 6) {
            tierTabBtns[i].set(tabsStartX + i * (tabW + tabGap), tabY, tabW, 48f)
        }

        val tileW = 192f
        val tileH = 92f
        val tileGapX = 12f
        val gridStartX = cx - (4 * tileW + 3 * tileGapX) * 0.5f
        val row1Y = cardRect.y + 190f
        val row2Y = cardRect.y + 84f
        for (i in 0 until 8) {
            val col = i % 4
            val row = i / 4
            val tx = gridStartX + col * (tileW + tileGapX)
            val ty = if (row == 0) row1Y else row2Y
            houseBtns[i].set(tx, ty, tileW, tileH)
        }

        tierBackBtn.set(cx - 120f, cardRect.y + 20f, 240f, 48f)
    }

    fun computeMottoGallery(leftX: Float, bottomY: Float, worldW: Float, worldH: Float) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 430f, cy - 238f, 860f, 476f)

        mottoTitleY = cardRect.y + 428f
        mottoTagX = cardRect.x + 44f
        mottoWordsX = cardRect.x + 98f
        for (i in 0 until 6) {
            val ry = cardRect.y + 340f - i * 50f
            mottoRowRects[i].set(cardRect.x + 28f, ry, cardRect.w - 56f, 42f)
        }
        mottoBackBtn.set(cx - 120f, cardRect.y + 20f, 240f, 48f)
    }

    fun computeHouseComplete(leftX: Float, bottomY: Float, worldW: Float, worldH: Float) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 340f, cy - 208f, 680f, 416f)

        completeTitleY = cardRect.y + 356f
        completeSubtitleY = cardRect.y + 298f
        completeBonusY = cardRect.y + 258f
        completeScoreY = cardRect.y + 216f
        completeMottoBox.set(cardRect.x + 28f, cardRect.y + 96f, cardRect.w - 56f, 84f)
        completeMottoHeaderY = cardRect.y + 156f
        completeMottoLineY = cardRect.y + 120f

        completeMenuBtn.set(cx - 296f, cardRect.y + 24f, 286f, 52f)
        nextHouseBtn.set(cx + 10f, cardRect.y + 24f, 286f, 52f)
    }

    fun computePause(leftX: Float, bottomY: Float, worldW: Float, worldH: Float) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 250f, cy - 196f, 500f, 392f)

        pauseTitleY = cardRect.y + 344f
        pauseSubtitleY = cardRect.y + 300f

        val btnW = 380f
        val btnX = cx - btnW * 0.5f
        resumeBtn.set(btnX, cardRect.y + 216f, btnW, 54f)
        pauseRestartBtn.set(btnX, cardRect.y + 152f, btnW, 50f)
        pauseSettingsBtn.set(btnX, cardRect.y + 88f, btnW, 50f)
        pauseMenuBtn.set(btnX, cardRect.y + 24f, btnW, 50f)
    }

    fun computeGameOver(leftX: Float, bottomY: Float, worldW: Float, worldH: Float) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 250f, cy - 180f, 500f, 360f)

        gameOverTitleY = cardRect.y + 304f
        gameOverScoreY = cardRect.y + 236f
        gameOverBestY = cardRect.y + 190f

        val btnW = 380f
        val btnX = cx - btnW * 0.5f
        retryBtn.set(btnX, cardRect.y + 92f, btnW, 54f)
        gameOverMenuBtn.set(btnX, cardRect.y + 26f, btnW, 50f)
    }

    fun computeSettings(leftX: Float, bottomY: Float, worldW: Float, worldH: Float) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 428f, cy - 234f, 856f, 468f)

        val btnW = 390f
        val gap = 20f
        val colL = cx - btnW - gap * 0.5f
        val colR = cx + gap * 0.5f

        settingsTitleY = cardRect.y + 422f
        settingsHeaderX = colL
        settingsHeaderY = cardRect.y + 368f

        musicStyleBtn.set(colL, cardRect.y + 290f, btnW, 52f)
        soundBtn.set(colR, cardRect.y + 290f, btnW, 52f)
        hapticsBtn.set(colL, cardRect.y + 224f, btnW, 52f)
        controlsBtn.set(colR, cardRect.y + 224f, btnW, 52f)
        reducedMotionBtn.set(colL, cardRect.y + 158f, btnW * 2f + gap, 52f)
        resetBtn.set(colL, cardRect.y + 92f, btnW, 52f)
        settingsAboutBtn.set(colR, cardRect.y + 92f, btnW, 52f)
        settingsCloseBtn.set(cx - 130f, cardRect.y + 24f, 260f, 52f)
        settingsCloseXBtn.set(
            cardRect.right - 14f - PaintUiControls.CLOSE_X_SIZE,
            cardRect.top - 14f - PaintUiControls.CLOSE_X_SIZE,
            PaintUiControls.CLOSE_X_SIZE,
            PaintUiControls.CLOSE_X_SIZE,
        )
    }

    fun computeResetConfirm(leftX: Float, bottomY: Float, worldW: Float, worldH: Float) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 280f, cy - 146f, 560f, 292f)

        resetTitleY = cardRect.y + 232f
        resetBodyLine1Y = cardRect.y + 162f
        resetBodyLine2Y = cardRect.y + 124f

        resetCancelBtn.set(cx - 238f, cardRect.y + 26f, 228f, 52f)
        resetConfirmBtn.set(cx + 10f, cardRect.y + 26f, 228f, 52f)
    }

    fun computeAbout(leftX: Float, bottomY: Float, worldW: Float, worldH: Float) {
        val cx = leftX + worldW * 0.5f
        val cy = bottomY + worldH * 0.5f
        cardRect.set(cx - 300f, cy - 210f, 600f, 420f)

        aboutLogoH = 58f
        aboutLogoY = cardRect.y + 326f
        aboutAppNameY = cardRect.y + 294f
        aboutVersionY = cardRect.y + 248f
        aboutTrustPill.set(cx - 260f, cardRect.y + 184f, 520f, 38f)
        aboutFooterY = cardRect.y + 162f

        privacyBtn.set(cx - 272f, cardRect.y + 86f, 264f, 50f)
        rateBtn.set(cx + 8f, cardRect.y + 86f, 264f, 50f)
        aboutCloseBtn.set(cx - 120f, cardRect.y + 20f, 240f, 50f)
        aboutCloseXBtn.set(
            cardRect.right - 14f - PaintUiControls.CLOSE_X_SIZE,
            cardRect.top - 14f - PaintUiControls.CLOSE_X_SIZE,
            PaintUiControls.CLOSE_X_SIZE,
            PaintUiControls.CLOSE_X_SIZE,
        )
    }

    fun computeControls(leftX: Float, bottomY: Float, worldW: Float, layout: ControlLayout) {
        val marginX = 22f
        val marginY = 20f
        val rightX = leftX + worldW
        val jumpSize = 76f
        val useSize = 64f
        val btnGap = 14f
        if (layout == ControlLayout.LEFT_DPAD_RIGHT_ACTION) {
            dpadCenterX = leftX + marginX + dpadRadius
            dpadCenterY = bottomY + marginY + dpadRadius
            jumpBtn.set(rightX - marginX - jumpSize, bottomY + marginY + 10f, jumpSize, jumpSize)
            useBtn.set(jumpBtn.x - btnGap - useSize, bottomY + marginY + 6f, useSize, useSize)
        } else {
            dpadCenterX = rightX - marginX - dpadRadius
            dpadCenterY = bottomY + marginY + dpadRadius
            jumpBtn.set(leftX + marginX, bottomY + marginY + 10f, jumpSize, jumpSize)
            useBtn.set(jumpBtn.right + btnGap, bottomY + marginY + 6f, useSize, useSize)
        }
    }
}
