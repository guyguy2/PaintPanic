package com.happypuppy.paintpanic.ui

/**
 * Pure-Kotlin registry of Paint Panic icon controls per common_ui/STANDARDS.md Section 2.4.
 * Zero android.* or com.badlogic.gdx.* imports so JVM tests verify touch targets, gaps,
 * non-overlap, modal close clearance, and contentDescriptions deterministically.
 */
enum class PaintControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
}

enum class PaintControlGroup {
    HUD,
    GAMEPLAY,
    TITLE,
    TIER_SELECT,
    MOTTO_GALLERY,
    HOUSE_COMPLETE,
    PAUSE,
    GAME_OVER,
    SETTINGS,
    ABOUT,
}

internal data class PaintIconControlSpec(
    val id: String,
    val contentDescription: String,
    val tier: PaintControlTier,
    val group: PaintControlGroup,
    val minWidth: Float = PaintUiControls.MIN_TOUCH_TARGET,
    val minHeight: Float = PaintUiControls.MIN_TOUCH_TARGET,
    val boundsProvider: (PaintUiLayout) -> HitRect,
)

internal object PaintUiControls {
    const val MIN_TOUCH_TARGET = 48f
    const val MIN_PHYSICAL_HIT_TARGET = 64f
    const val MIN_GAP = 8f
    const val PAUSE_BTN_W = 56f
    const val PAUSE_BTN_H = 48f
    const val CLOSE_X_SIZE = 48f
    const val ICON_INSET_X = 24f
    const val ICON_TEXT_SHIFT_X = 12f

    val ALL: List<PaintIconControlSpec> = listOf(
        PaintIconControlSpec(
            id = "hud_pause",
            contentDescription = "Pause game",
            tier = PaintControlTier.ICON_ONLY,
            group = PaintControlGroup.HUD,
            boundsProvider = { it.pauseBtn },
        ),
        PaintIconControlSpec(
            id = "gameplay_jump",
            contentDescription = "Jump",
            tier = PaintControlTier.ICON_ONLY,
            group = PaintControlGroup.GAMEPLAY,
            boundsProvider = { it.jumpBtn },
        ),
        PaintIconControlSpec(
            id = "gameplay_use",
            contentDescription = "Use paint action or pull mixer lever",
            tier = PaintControlTier.ICON_ONLY,
            group = PaintControlGroup.GAMEPLAY,
            boundsProvider = { it.useBtn },
        ),
        PaintIconControlSpec(
            id = "title_tier_select",
            contentDescription = "Open tier select",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.TITLE,
            boundsProvider = { it.tierSelectBtn },
        ),
        PaintIconControlSpec(
            id = "title_motto_gallery",
            contentDescription = "Open motto gallery",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.TITLE,
            boundsProvider = { it.mottoBtn },
        ),
        PaintIconControlSpec(
            id = "title_settings",
            contentDescription = "Open settings",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.TITLE,
            boundsProvider = { it.settingsBtn },
        ),
        PaintIconControlSpec(
            id = "title_about",
            contentDescription = "About Paint Panic",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.TITLE,
            boundsProvider = { it.aboutBtn },
        ),
        PaintIconControlSpec(
            id = "tier_select_back",
            contentDescription = "Back to title menu",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.TIER_SELECT,
            boundsProvider = { it.tierBackBtn },
        ),
        PaintIconControlSpec(
            id = "motto_gallery_back",
            contentDescription = "Back to title menu",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.MOTTO_GALLERY,
            boundsProvider = { it.mottoBackBtn },
        ),
        PaintIconControlSpec(
            id = "house_complete_menu",
            contentDescription = "Main menu",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.HOUSE_COMPLETE,
            boundsProvider = { it.completeMenuBtn },
        ),
        PaintIconControlSpec(
            id = "pause_restart",
            contentDescription = "Restart house",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.PAUSE,
            boundsProvider = { it.pauseRestartBtn },
        ),
        PaintIconControlSpec(
            id = "pause_settings",
            contentDescription = "Open settings",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.PAUSE,
            boundsProvider = { it.pauseSettingsBtn },
        ),
        PaintIconControlSpec(
            id = "pause_main_menu",
            contentDescription = "Main menu",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.PAUSE,
            boundsProvider = { it.pauseMenuBtn },
        ),
        PaintIconControlSpec(
            id = "game_over_main_menu",
            contentDescription = "Main menu",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.GAME_OVER,
            boundsProvider = { it.gameOverMenuBtn },
        ),
        PaintIconControlSpec(
            id = "settings_close_x",
            contentDescription = "Close settings",
            tier = PaintControlTier.ICON_ONLY,
            group = PaintControlGroup.SETTINGS,
            boundsProvider = { it.settingsCloseXBtn },
        ),
        PaintIconControlSpec(
            id = "settings_music",
            contentDescription = "Cycle music style",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.SETTINGS,
            boundsProvider = { it.musicStyleBtn },
        ),
        PaintIconControlSpec(
            id = "settings_sfx",
            contentDescription = "Toggle sound effects",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.SETTINGS,
            boundsProvider = { it.soundBtn },
        ),
        PaintIconControlSpec(
            id = "settings_haptics",
            contentDescription = "Toggle haptics",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.SETTINGS,
            boundsProvider = { it.hapticsBtn },
        ),
        PaintIconControlSpec(
            id = "settings_controls",
            contentDescription = "Swap touch controls layout",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.SETTINGS,
            boundsProvider = { it.controlsBtn },
        ),
        PaintIconControlSpec(
            id = "settings_reduced_motion",
            contentDescription = "Toggle reduced motion",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.SETTINGS,
            boundsProvider = { it.reducedMotionBtn },
        ),
        PaintIconControlSpec(
            id = "settings_about",
            contentDescription = "About Paint Panic",
            tier = PaintControlTier.ICON_AND_LABEL,
            group = PaintControlGroup.SETTINGS,
            boundsProvider = { it.settingsAboutBtn },
        ),
        PaintIconControlSpec(
            id = "about_close_x",
            contentDescription = "Close about",
            tier = PaintControlTier.ICON_ONLY,
            group = PaintControlGroup.ABOUT,
            boundsProvider = { it.aboutCloseXBtn },
        ),
    )
}
