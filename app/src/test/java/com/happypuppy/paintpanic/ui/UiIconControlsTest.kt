package com.happypuppy.paintpanic.ui

import com.happypuppy.paintpanic.sim.ControlLayout
import com.happypuppy.paintpanic.sim.MusicStyle
import com.happypuppy.paintpanic.sim.PaintWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max

class UiIconControlsTest {

    private data class ViewportCfg(val worldW: Float, val worldH: Float) {
        val leftX: Float get() = (PaintWorld.WORLD_W - worldW) * 0.5f
        val bottomY: Float get() = (PaintWorld.WORLD_H - worldH) * 0.5f
        override fun toString(): String = "${worldW.toInt()}x${worldH.toInt()}"
    }

    private val viewports = listOf(
        ViewportCfg(960f, 540f),
        ViewportCfg(1080f, 540f),
        ViewportCfg(1200f, 540f),
        ViewportCfg(960f, 600f),
        ViewportCfg(1280f, 720f),
    )

    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "src/main/java").exists()) cwd else File(cwd, "app")
    }

    private fun loadFontAdvances(): Map<Char, Int> {
        val fnt = File(resolveAppDir(), "src/main/assets/fonts/arcade_ui.fnt")
        val map = HashMap<Char, Int>()
        fnt.readLines().filter { it.startsWith("char ") }.forEach { line ->
            val fields = line.split(Regex("\\s+")).mapNotNull { token ->
                val parts = token.split("=")
                if (parts.size == 2) parts[0] to parts[1] else null
            }.toMap()
            val id = fields["id"]?.toIntOrNull() ?: return@forEach
            val adv = fields["xadvance"]?.toIntOrNull() ?: return@forEach
            map[id.toChar()] = adv
        }
        return map
    }

    private fun textWidth(advances: Map<Char, Int>, text: String, scale: Float): Float {
        val atlasPx = text.sumOf { ch -> advances[ch] ?: 16 } + 4
        return atlasPx * scale
    }

    private fun computeGroup(ui: PaintUiLayout, group: PaintControlGroup, vp: ViewportCfg) {
        when (group) {
            PaintControlGroup.HUD -> ui.computeHud(vp.leftX, vp.bottomY, vp.worldW, vp.worldH, usesDryBrush = true)
            PaintControlGroup.GAMEPLAY -> ui.computeControls(vp.leftX, vp.bottomY, vp.worldW, ControlLayout.LEFT_DPAD_RIGHT_ACTION)
            PaintControlGroup.TITLE -> ui.computeTitle(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            PaintControlGroup.TIER_SELECT -> ui.computeTierSelect(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            PaintControlGroup.MOTTO_GALLERY -> ui.computeMottoGallery(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            PaintControlGroup.HOUSE_COMPLETE -> ui.computeHouseComplete(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            PaintControlGroup.PAUSE -> ui.computePause(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            PaintControlGroup.GAME_OVER -> ui.computeGameOver(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            PaintControlGroup.SETTINGS -> ui.computeSettings(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            PaintControlGroup.ABOUT -> ui.computeAbout(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
        }
    }

    @Test
    fun registryIsPureKotlinWithNoAndroidOrGdxImports() {
        val src = File(
            resolveAppDir(),
            "src/main/java/com/happypuppy/paintpanic/ui/PaintUiControls.kt",
        ).readText()
        assertFalse("PaintUiControls.kt must not import android.*", src.contains("import android."))
        assertFalse("PaintUiControls.kt must not import com.badlogic.gdx.*", src.contains("import com.badlogic.gdx."))
    }

    @Test
    fun allControlsHaveUniqueIdsDescriptionsAndAccessibleTouchTargets() {
        val ids = PaintUiControls.ALL.map { it.id }
        assertEquals("Control IDs must be unique", ids.size, ids.toSet().size)
        assertTrue("Registry must cover all icon controls", PaintUiControls.ALL.size >= 21)

        val gameplaySpecs = PaintUiControls.ALL.filter { it.group == PaintControlGroup.GAMEPLAY }
        assertEquals(setOf("gameplay_jump", "gameplay_use"), gameplaySpecs.map { it.id }.toSet())
        assertTrue(gameplaySpecs.all { it.tier == PaintControlTier.ICON_ONLY })

        val ui = PaintUiLayout()
        for (vp in viewports) {
            for ((group, specs) in PaintUiControls.ALL.groupBy { it.group }) {
                val layoutModes = if (group == PaintControlGroup.GAMEPLAY) {
                    ControlLayout.entries
                } else {
                    listOf(ControlLayout.LEFT_DPAD_RIGHT_ACTION)
                }
                for (layoutMode in layoutModes) {
                    if (group == PaintControlGroup.GAMEPLAY) {
                        ui.computeControls(vp.leftX, vp.bottomY, vp.worldW, layoutMode)
                    } else {
                        computeGroup(ui, group, vp)
                    }
                    for (spec in specs) {
                        assertTrue("${spec.id} contentDescription must be non-blank", spec.contentDescription.isNotBlank())
                        val r = spec.boundsProvider(ui)
                        assertTrue("$vp $layoutMode ${spec.id} width ${r.w} >= ${spec.minWidth}", r.w >= spec.minWidth)
                        assertTrue("$vp $layoutMode ${spec.id} height ${r.h} >= ${spec.minHeight}", r.h >= spec.minHeight)
                        assertTrue("$vp $layoutMode ${spec.id} within horizontal viewport", r.x >= vp.leftX && r.right <= vp.leftX + vp.worldW)
                        assertTrue("$vp $layoutMode ${spec.id} within vertical viewport", r.y >= vp.bottomY && r.top <= vp.bottomY + vp.worldH)
                    }

                    // Same-group controls must never overlap and maintain >= 8u separation
                    for (i in specs.indices) {
                        for (j in i + 1 until specs.size) {
                            val a = specs[i].boundsProvider(ui)
                            val b = specs[j].boundsProvider(ui)
                            assertFalse("$vp $layoutMode $group ${specs[i].id} overlaps ${specs[j].id}", a.overlaps(b))
                            val dx = max(0f, max(a.x - b.right, b.x - a.right))
                            val dy = max(0f, max(a.y - b.top, b.y - a.top))
                            val sep = max(dx, dy)
                            assertTrue("$vp $layoutMode $group ${specs[i].id} vs ${specs[j].id} gap=$sep < ${PaintUiControls.MIN_GAP}", sep >= PaintUiControls.MIN_GAP)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun modalCloseXButtonsClearCenteredTitlesAndStayInsideCards() {
        val ui = PaintUiLayout()
        for (vp in viewports) {
            ui.computeSettings(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertTrue("Settings close X inside card", ui.settingsCloseXBtn.right <= ui.cardRect.right - 8f && ui.settingsCloseXBtn.top <= ui.cardRect.top - 8f)
            assertTrue("Settings close X clears centered title", ui.settingsCloseXBtn.x - ui.cardRect.centerX >= 200f)
            assertFalse("Settings close X clears music button", ui.settingsCloseXBtn.overlaps(ui.soundBtn))

            ui.computeAbout(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertTrue("About close X inside card", ui.aboutCloseXBtn.right <= ui.cardRect.right - 8f && ui.aboutCloseXBtn.top <= ui.cardRect.top - 8f)
            assertTrue("About close X clears centered logo", ui.aboutCloseXBtn.x - ui.cardRect.centerX >= 160f)
            assertFalse("About close X clears trust pill", ui.aboutCloseXBtn.overlaps(ui.aboutTrustPill))
        }
    }

    @Test
    fun iconPlusLabelButtonsClearLeadingIconWithoutOverflow() {
        val advances = loadFontAdvances()
        val ui = PaintUiLayout()
        ui.computeSettings(0f, 0f, 960f, 540f)

        fun assertIconClearsText(label: String, scale: Float, rect: HitRect) {
            val iconRight = rect.x + PaintUiControls.ICON_INSET_X + 11f
            val w = textWidth(advances, label, scale)
            val textCenterX = rect.centerX + PaintUiControls.ICON_TEXT_SHIFT_X
            val textLeft = textCenterX - w * 0.5f
            val textRight = textCenterX + w * 0.5f
            assertTrue("'$label' left ($textLeft) must clear leading icon ($iconRight)", textLeft >= iconRight + 6f)
            assertTrue("'$label' right ($textRight) must clear button right (${rect.right})", textRight <= rect.right - 8f)
        }

        for (style in MusicStyle.entries) {
            assertIconClearsText("MUSIC: ${style.label.uppercase()}", PaintTypography.ROW_LABEL, ui.musicStyleBtn)
        }
        assertIconClearsText("SFX: OFF", PaintTypography.ROW_LABEL, ui.soundBtn)
        assertIconClearsText("HAPTICS: OFF", PaintTypography.ROW_LABEL, ui.hapticsBtn)
        assertIconClearsText("TOUCH: LEFT D-PAD", PaintTypography.ROW_LABEL, ui.controlsBtn)
        assertIconClearsText("TOUCH: RIGHT D-PAD", PaintTypography.ROW_LABEL, ui.controlsBtn)
        assertIconClearsText("REDUCED MOTION: ON (SYSTEM)", PaintTypography.ROW_LABEL, ui.reducedMotionBtn)
        assertIconClearsText("ABOUT PAINT PANIC", PaintTypography.ROW_LABEL, ui.settingsAboutBtn)

        ui.computeTitle(0f, 0f, 960f, 540f)
        assertIconClearsText("TIER SELECT (48)", PaintTypography.ROW_LABEL, ui.tierSelectBtn)
        assertIconClearsText("MOTTO GALLERY", PaintTypography.ROW_LABEL, ui.mottoBtn)
        assertIconClearsText("SETTINGS", PaintTypography.ROW_LABEL, ui.settingsBtn)
        assertIconClearsText("ABOUT", PaintTypography.ROW_LABEL, ui.aboutBtn)

        ui.computePause(0f, 0f, 960f, 540f)
        assertIconClearsText("RESTART HOUSE", PaintTypography.BUTTON_LABEL, ui.pauseRestartBtn)
        assertIconClearsText("SETTINGS", PaintTypography.BUTTON_LABEL, ui.pauseSettingsBtn)
        assertIconClearsText("MAIN MENU", PaintTypography.BUTTON_LABEL, ui.pauseMenuBtn)
    }
}
