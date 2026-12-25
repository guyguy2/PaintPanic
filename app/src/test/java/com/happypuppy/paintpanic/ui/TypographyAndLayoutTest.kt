package com.happypuppy.paintpanic.ui

import com.happypuppy.paintpanic.sim.ControlLayout
import com.happypuppy.paintpanic.sim.CrewMember
import com.happypuppy.paintpanic.sim.HouseCatalog
import com.happypuppy.paintpanic.sim.MusicStyle
import com.happypuppy.paintpanic.sim.PaintWorld
import com.happypuppy.paintpanic.sim.Ruleset
import com.happypuppy.paintpanic.sim.TwistType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Verifies enlarged typography tokens, real `arcade_ui.fnt` glyph fit, non-overlap,
 * card containment, and >= 48u touch targets across all Paint Panic screens and viewports.
 */
class TypographyAndLayoutTest {

    private data class ViewportCfg(val worldW: Float, val worldH: Float) {
        val leftX: Float get() = (PaintWorld.WORLD_W - worldW) * 0.5f
        val bottomY: Float get() = (PaintWorld.WORLD_H - worldH) * 0.5f
        val rightX: Float get() = leftX + worldW
        val topY: Float get() = bottomY + worldH
        override fun toString(): String = "${worldW.toInt()}x${worldH.toInt()}"
    }

    private val viewports = listOf(
        ViewportCfg(960f, 540f),   // Canonical 16:9 landscape
        ViewportCfg(1080f, 540f),  // 18:9 landscape
        ViewportCfg(1200f, 540f),  // 20:9 Pixel 10 landscape
        ViewportCfg(960f, 600f),   // 16:10 tablet landscape
        ViewportCfg(1280f, 720f),  // Wide high-res viewport
    )

    private val advances: Map<Char, Int> by lazy { loadFontAdvances() }

    private fun loadFontAdvances(): Map<Char, Int> {
        val candidates = listOf(
            File("src/main/assets/fonts/arcade_ui.fnt"),
            File("app/src/main/assets/fonts/arcade_ui.fnt"),
        )
        val fnt = candidates.firstOrNull { it.exists() }
            ?: error("arcade_ui.fnt not found from ${File(".").absolutePath}")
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

    /**
     * Exact GlyphLayout width in world units using real arcade_ui.fnt xadvance values
     * plus the +4 atlas px horizontal overhang (every visible glyph has xoffset=-2, width=xadvance+4).
     */
    private fun textWidth(text: String, scale: Float): Float {
        val atlasPx = text.sumOf { ch ->
            advances[ch] ?: error("Glyph '$ch' missing from arcade_ui.fnt")
        } + 4
        return atlasPx * scale
    }

    private fun capHeight(scale: Float): Float = PaintTypography.FONT_CAP_HEIGHT * scale

    private fun inkTop(centerY: Float, scale: Float): Float = centerY + capHeight(scale) * 0.5f

    private fun inkBottom(centerY: Float, scale: Float): Float =
        centerY - capHeight(scale) * 0.5f - PaintTypography.FONT_DESCENT * scale

    private fun assertTouchTarget(tag: String, name: String, rect: HitRect) {
        assertTrue(
            "$tag $name width ${rect.w} must be >= ${PaintTypography.MIN_TOUCH_TARGET}",
            rect.w >= PaintTypography.MIN_TOUCH_TARGET,
        )
        assertTrue(
            "$tag $name height ${rect.h} must be >= ${PaintTypography.MIN_TOUCH_TARGET}",
            rect.h >= PaintTypography.MIN_TOUCH_TARGET,
        )
    }

    private fun assertFitsButton(tag: String, label: String, scale: Float, rect: HitRect, minPadX: Float = 16f) {
        val w = textWidth(label, scale)
        assertTrue("$tag '$label' width $w must fit ${rect.w} (pad $minPadX)", w <= rect.w - minPadX)
        assertTrue("$tag '$label' height ${capHeight(scale)} must fit ${rect.h}", capHeight(scale) <= rect.h - 14f)
    }

    private fun assertInsideViewport(tag: String, vp: ViewportCfg, card: HitRect) {
        assertTrue("$tag card left ${card.x} >= viewport left ${vp.leftX}", card.x >= vp.leftX + 12f)
        assertTrue("$tag card right ${card.right} <= viewport right ${vp.rightX}", card.right <= vp.rightX - 12f)
        assertTrue("$tag card bottom ${card.y} >= viewport bottom ${vp.bottomY}", card.y >= vp.bottomY + 12f)
        assertTrue("$tag card top ${card.top} <= viewport top ${vp.topY}", card.top <= vp.topY - 12f)
    }

    private fun assertInsideCard(tag: String, name: String, rect: HitRect, card: HitRect) {
        assertTrue("$tag $name left inside card", rect.x >= card.x + 8f)
        assertTrue("$tag $name right inside card", rect.right <= card.right - 8f)
        assertTrue("$tag $name bottom inside card", rect.y >= card.y + 8f)
        assertTrue("$tag $name top inside card", rect.top <= card.top - 8f)
    }

    private fun assertNoRectOverlaps(tag: String, rects: List<Pair<String, HitRect>>) {
        for (i in rects.indices) {
            for (j in i + 1 until rects.size) {
                val (n1, r1) = rects[i]
                val (n2, r2) = rects[j]
                assertFalse("$tag $n1 overlaps $n2", r1.overlaps(r2))
            }
        }
    }

    private fun assertVerticalOrder(tag: String, bands: List<Triple<String, Float, Float>>) {
        for (i in 0 until bands.size - 1) {
            val (upperName, _, upperBottom) = bands[i]
            val (lowerName, lowerTop, _) = bands[i + 1]
            assertTrue(
                "$tag $upperName bottom ($upperBottom) must clear $lowerName top ($lowerTop)",
                upperBottom >= lowerTop + 2f,
            )
        }
    }

    @Test
    fun typographyTokensMeetTargetRangesAndDownsampleCrisply() {
        // Modal / screen titles: 0.66 - 0.74
        for (scale in listOf(
            PaintTypography.TITLE_HERO,
            PaintTypography.MODAL_TITLE,
            PaintTypography.COMPLETE_TITLE,
            PaintTypography.WIDE_TITLE,
        )) {
            assertTrue("Title scale $scale must be in 0.66..0.74", scale in 0.66f..0.74f)
        }
        assertTrue("About app name scale must be in 0.66..0.72", PaintTypography.ABOUT_APP_NAME in 0.66f..0.72f)

        // Primary CTAs: 0.56 - 0.62
        for (scale in listOf(
            PaintTypography.CTA_HERO,
            PaintTypography.CTA_PRIMARY,
            PaintTypography.CTA_CONFIRM,
            PaintTypography.CTA_DIALOG,
        )) {
            assertTrue("CTA scale $scale must be in 0.56..0.62", scale in 0.56f..0.62f)
        }

        // Settings/Menu row & button labels: 0.50 - 0.54
        for (scale in listOf(PaintTypography.BUTTON_LABEL, PaintTypography.ROW_LABEL)) {
            assertTrue("Row/Button scale $scale must be in 0.50..0.54", scale in 0.50f..0.54f)
        }

        // Subtitles/headers/body/About ver+trust+footer: 0.42 - 0.46
        for (scale in listOf(
            PaintTypography.SUBTITLE_EMPHASIS,
            PaintTypography.SECTION_HEADER,
            PaintTypography.BODY_SECONDARY,
        )) {
            assertTrue("Subtitle/Body scale $scale must be in 0.42..0.46", scale in 0.42f..0.46f)
        }

        // HUD twist/paint%: 0.38 - 0.40
        assertTrue("HUD badge scale must be in 0.38..0.40", PaintTypography.HUD_BADGE in 0.38f..0.40f)

        // JUMP / USE: 0.48 - 0.52
        assertTrue("JUMP scale must be in 0.48..0.52", PaintTypography.CONTROL_JUMP in 0.48f..0.52f)
        assertTrue("USE scale must be in 0.48..0.52", PaintTypography.CONTROL_USE in 0.48f..0.52f)

        // All scales strictly downsample the 36px atlas
        assertTrue(PaintTypography.TITLE_HERO <= 1.0f)
    }

    @Test
    fun settingsModalFitsAllStatesAndTargets() {
        val ui = PaintUiLayout()
        for (vp in viewports) {
            val tag = "Settings[$vp]"
            ui.computeSettings(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertInsideViewport(tag, vp, ui.cardRect)
            assertTrue("$tag width widened to 840..860", ui.cardRect.w in 840f..860f)

            val buttons = listOf(
                "music" to ui.musicStyleBtn,
                "sound" to ui.soundBtn,
                "haptics" to ui.hapticsBtn,
                "controls" to ui.controlsBtn,
                "reducedMotion" to ui.reducedMotionBtn,
                "reset" to ui.resetBtn,
                "about" to ui.settingsAboutBtn,
                "done" to ui.settingsCloseBtn,
            )
            buttons.forEach { (name, rect) ->
                assertTouchTarget(tag, name, rect)
                assertInsideCard(tag, name, rect, ui.cardRect)
            }
            assertNoRectOverlaps(tag, buttons)

            assertTrue("$tag title fits", textWidth("SETTINGS", PaintTypography.MODAL_TITLE) <= ui.cardRect.w - 48f)
            assertTrue(
                "$tag header fits",
                ui.settingsHeaderX + textWidth("AUDIO, CLASSICAL MUSIC & CONTROLS", PaintTypography.SECTION_HEADER) <= ui.cardRect.right - 24f,
            )

            for (style in MusicStyle.entries) {
                assertFitsButton(tag, "MUSIC: ${style.label.uppercase()}", PaintTypography.ROW_LABEL, ui.musicStyleBtn)
            }
            assertFitsButton(tag, "SFX: OFF", PaintTypography.ROW_LABEL, ui.soundBtn)
            assertFitsButton(tag, "HAPTICS: OFF", PaintTypography.ROW_LABEL, ui.hapticsBtn)
            for (label in listOf("TOUCH: LEFT D-PAD", "TOUCH: RIGHT D-PAD")) {
                assertFitsButton(tag, label, PaintTypography.ROW_LABEL, ui.controlsBtn)
            }
            for (label in listOf("REDUCED MOTION: ON (SYSTEM)", "REDUCED MOTION: OFF")) {
                assertFitsButton(tag, label, PaintTypography.ROW_LABEL, ui.reducedMotionBtn)
            }
            assertFitsButton(tag, "RESET PROGRESS", PaintTypography.ROW_LABEL, ui.resetBtn)
            assertFitsButton(tag, "ABOUT PAINT PANIC", PaintTypography.ROW_LABEL, ui.settingsAboutBtn)
            assertFitsButton(tag, "DONE", PaintTypography.CTA_CONFIRM, ui.settingsCloseBtn)

            assertVerticalOrder(
                tag,
                listOf(
                    Triple("cardTop", ui.cardRect.top, ui.cardRect.top),
                    Triple("title", inkTop(ui.settingsTitleY, PaintTypography.MODAL_TITLE), inkBottom(ui.settingsTitleY, PaintTypography.MODAL_TITLE)),
                    Triple("header", inkTop(ui.settingsHeaderY, PaintTypography.SECTION_HEADER), inkBottom(ui.settingsHeaderY, PaintTypography.SECTION_HEADER)),
                    Triple("row1", ui.musicStyleBtn.top, ui.musicStyleBtn.y),
                    Triple("row2", ui.hapticsBtn.top, ui.hapticsBtn.y),
                    Triple("row3", ui.reducedMotionBtn.top, ui.reducedMotionBtn.y),
                    Triple("row4", ui.resetBtn.top, ui.resetBtn.y),
                    Triple("done", ui.settingsCloseBtn.top, ui.settingsCloseBtn.y),
                    Triple("cardBottom", ui.cardRect.y, ui.cardRect.y),
                ),
            )
        }
    }

    @Test
    fun aboutModalFitsCardTrustPillAndStack() {
        val ui = PaintUiLayout()
        for (vp in viewports) {
            val tag = "About[$vp]"
            ui.computeAbout(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertInsideViewport(tag, vp, ui.cardRect)
            assertTrue("$tag card width >= 600", ui.cardRect.w >= 600f)
            assertTrue("$tag card height >= 420", ui.cardRect.h >= 420f)
            assertTrue("$tag trust pill >= 520", ui.aboutTrustPill.w >= 520f)

            val buttons = listOf(
                "privacy" to ui.privacyBtn,
                "rate" to ui.rateBtn,
                "close" to ui.aboutCloseBtn,
            )
            buttons.forEach { (name, rect) ->
                assertTouchTarget(tag, name, rect)
                assertInsideCard(tag, name, rect, ui.cardRect)
            }
            assertInsideCard(tag, "trustPill", ui.aboutTrustPill, ui.cardRect)
            assertNoRectOverlaps(tag, buttons + ("trustPill" to ui.aboutTrustPill))

            assertTrue("$tag app name fits", textWidth("PAINT PANIC", PaintTypography.ABOUT_APP_NAME) <= ui.cardRect.w - 48f)
            for (ver in listOf("v1.0.0 (1) - HAPPY PUPPY APPS", "v10.10.10 (1000) - HAPPY PUPPY APPS")) {
                assertTrue("$tag version fits", textWidth(ver, PaintTypography.SECTION_HEADER) <= ui.cardRect.w - 48f)
            }
            // Trust copy fits at full BODY_SECONDARY scale with no auto-shrinking
            assertTrue(
                "$tag trust fits pill without shrink",
                textWidth("OFFLINE - AD-FREE - NO DATA COLLECTED", PaintTypography.BODY_SECONDARY) <= ui.aboutTrustPill.w - 24f,
            )
            assertTrue(
                "$tag trust height fits pill",
                capHeight(PaintTypography.BODY_SECONDARY) <= ui.aboutTrustPill.h - 10f,
            )
            assertTrue(
                "$tag footer fits",
                textWidth("INSPIRED BY 1983 BRISTLES & TCHAIKOVSKY", PaintTypography.BODY_SECONDARY) <= ui.cardRect.w - 40f,
            )
            assertFitsButton(tag, "PRIVACY POLICY", PaintTypography.ROW_LABEL, ui.privacyBtn)
            assertFitsButton(tag, "RATE ON PLAY", PaintTypography.ROW_LABEL, ui.rateBtn)
            assertFitsButton(tag, "CLOSE", PaintTypography.CTA_CONFIRM, ui.aboutCloseBtn)

            assertVerticalOrder(
                tag,
                listOf(
                    Triple("cardTop", ui.cardRect.top, ui.cardRect.top),
                    Triple("logo", ui.aboutLogoY + ui.aboutLogoH, ui.aboutLogoY),
                    Triple("appName", inkTop(ui.aboutAppNameY, PaintTypography.ABOUT_APP_NAME), inkBottom(ui.aboutAppNameY, PaintTypography.ABOUT_APP_NAME)),
                    Triple("version", inkTop(ui.aboutVersionY, PaintTypography.SECTION_HEADER), inkBottom(ui.aboutVersionY, PaintTypography.SECTION_HEADER)),
                    Triple("trustPill", ui.aboutTrustPill.top, ui.aboutTrustPill.y),
                    Triple("footer", inkTop(ui.aboutFooterY, PaintTypography.BODY_SECONDARY), inkBottom(ui.aboutFooterY, PaintTypography.BODY_SECONDARY)),
                    Triple("actions", ui.privacyBtn.top, ui.privacyBtn.y),
                    Triple("close", ui.aboutCloseBtn.top, ui.aboutCloseBtn.y),
                    Triple("cardBottom", ui.cardRect.y, ui.cardRect.y),
                ),
            )
        }
    }

    @Test
    fun titleScreenFitsAllLabelsAndTargets() {
        val ui = PaintUiLayout()
        for (vp in viewports) {
            val tag = "Title[$vp]"
            ui.computeTitle(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertInsideViewport(tag, vp, ui.cardRect)

            val buttons = listOf(
                "arcade" to ui.arcadeBtn,
                "classic" to ui.classicBtn,
                "crew" to ui.crewBtn,
                "play" to ui.playBtn,
                "tierSelect" to ui.tierSelectBtn,
                "motto" to ui.mottoBtn,
                "settings" to ui.settingsBtn,
                "about" to ui.aboutBtn,
            )
            buttons.forEach { (name, rect) ->
                assertTouchTarget(tag, name, rect)
                assertInsideCard(tag, name, rect, ui.cardRect)
            }
            assertNoRectOverlaps(tag, buttons)

            // Title text clears flanking 44u icons (card.x+32..+76 and card.right-76..card.right-32)
            val titleW = textWidth("PAINT PANIC", PaintTypography.TITLE_HERO)
            assertTrue("$tag title clears flanking icons", titleW <= ui.cardRect.w - 180f)
            assertTrue(
                "$tag subtitle fits",
                textWidth("48 CUTAWAY HOUSES - NUTCRACKER SUITE SOUNDTRACK", PaintTypography.BODY_SECONDARY) <= ui.cardRect.w - 40f,
            )
            for (ruleset in Ruleset.entries) {
                assertTrue(
                    "$tag best fits",
                    textWidth("BEST (${ruleset.label}): 999999", PaintTypography.SECTION_HEADER) <= ui.cardRect.w - 40f,
                )
            }
            assertFitsButton(tag, "ARCADE 16-BIT", PaintTypography.ROW_LABEL, ui.arcadeBtn)
            assertFitsButton(tag, "CLASSIC 1983", PaintTypography.ROW_LABEL, ui.classicBtn)
            for (crew in CrewMember.entries) {
                val crewLabel = "PAINTER: ${crew.displayName.uppercase()}"
                val textLeft = ui.crewBtn.centerX + 12f - textWidth(crewLabel, PaintTypography.ROW_LABEL) * 0.5f
                val textRight = ui.crewBtn.centerX + 12f + textWidth(crewLabel, PaintTypography.ROW_LABEL) * 0.5f
                val pipRight = ui.crewBtn.x + 14f + 18f
                assertTrue("$tag '$crewLabel' clears Pip sprite", textLeft >= pipRight + 8f)
                assertTrue("$tag '$crewLabel' clears right edge", textRight <= ui.crewBtn.right - 10f)
            }
            assertFitsButton(tag, "PLAY", PaintTypography.CTA_HERO, ui.playBtn)
            assertFitsButton(tag, "TIER SELECT (48)", PaintTypography.ROW_LABEL, ui.tierSelectBtn)
            assertFitsButton(tag, "MOTTO GALLERY", PaintTypography.ROW_LABEL, ui.mottoBtn)
            assertFitsButton(tag, "SETTINGS", PaintTypography.ROW_LABEL, ui.settingsBtn)
            assertFitsButton(tag, "ABOUT", PaintTypography.ROW_LABEL, ui.aboutBtn)

            assertVerticalOrder(
                tag,
                listOf(
                    Triple("cardTop", ui.cardRect.top, ui.cardRect.top),
                    Triple("title", inkTop(ui.titleY, PaintTypography.TITLE_HERO), inkBottom(ui.titleY, PaintTypography.TITLE_HERO)),
                    Triple("subtitle", inkTop(ui.titleSubtitleY, PaintTypography.BODY_SECONDARY), inkBottom(ui.titleSubtitleY, PaintTypography.BODY_SECONDARY)),
                    Triple("best", inkTop(ui.titleBestY, PaintTypography.SECTION_HEADER), inkBottom(ui.titleBestY, PaintTypography.SECTION_HEADER)),
                    Triple("row1", ui.arcadeBtn.top, ui.arcadeBtn.y),
                    Triple("row2", ui.playBtn.top, ui.playBtn.y),
                    Triple("row3", ui.tierSelectBtn.top, ui.tierSelectBtn.y),
                    Triple("row4", ui.settingsBtn.top, ui.settingsBtn.y),
                    Triple("cardBottom", ui.cardRect.y, ui.cardRect.y),
                ),
            )
        }
    }

    @Test
    fun tierSelectFitsAll48HousesAndTiers() {
        val ui = PaintUiLayout()
        for (vp in viewports) {
            val tag = "TierSelect[$vp]"
            ui.computeTierSelect(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertInsideViewport(tag, vp, ui.cardRect)

            val buttons = buildList {
                ui.tierTabBtns.forEachIndexed { i, r -> add("tab${i + 1}" to r) }
                ui.houseBtns.forEachIndexed { i, r -> add("house${i + 1}" to r) }
                add("back" to ui.tierBackBtn)
            }
            buttons.forEach { (name, rect) ->
                assertTouchTarget(tag, name, rect)
                assertInsideCard(tag, name, rect, ui.cardRect)
            }
            assertNoRectOverlaps(tag, buttons)

            assertTrue(
                "$tag title fits",
                textWidth("SELECT TIER & HOUSE (48 STRUCTURES)", PaintTypography.WIDE_TITLE) <= ui.cardRect.w - 40f,
            )
            for (i in 0 until 6) {
                assertFitsButton(tag, "TIER ${i + 1}", PaintTypography.ROW_LABEL, ui.tierTabBtns[i])
            }
            for (tierSpec in HouseCatalog.TIERS) {
                val sub = "TIER ${tierSpec.tier}: ${tierSpec.name.uppercase()} - ${tierSpec.twist.badgeLabel}"
                assertTrue("$tag tier sub '$sub' fits", textWidth(sub, PaintTypography.SECTION_HEADER) <= ui.cardRect.w - 40f)
            }
            for (house in HouseCatalog.ALL_HOUSES) {
                val tile = ui.houseBtns[house.houseIndex - 1]
                assertTrue("$tag T${house.tier}-H${house.houseIndex} fits", textWidth("T${house.tier}-H${house.houseIndex}", PaintTypography.SECTION_HEADER) <= tile.w - 16f)
                assertTrue("$tag ${house.templateName} fits tile", textWidth(house.templateName.uppercase(), PaintTypography.BODY_SECONDARY) <= tile.w - 16f)
                assertTrue("$tag cleared fits tile", textWidth("CLEARED (${house.panels.size}p)", PaintTypography.BODY_SECONDARY) <= tile.w - 16f)
                assertVerticalOrder(
                    "$tag tile",
                    listOf(
                        Triple("tileTop", tile.top, tile.top),
                        Triple("id", inkTop(tile.y + 70f, PaintTypography.SECTION_HEADER), inkBottom(tile.y + 70f, PaintTypography.SECTION_HEADER)),
                        Triple("name", inkTop(tile.y + 46f, PaintTypography.BODY_SECONDARY), inkBottom(tile.y + 46f, PaintTypography.BODY_SECONDARY)),
                        Triple("sub", inkTop(tile.y + 22f, PaintTypography.BODY_SECONDARY), inkBottom(tile.y + 22f, PaintTypography.BODY_SECONDARY)),
                        Triple("tileBottom", tile.y, tile.y),
                    ),
                )
            }
            assertFitsButton(tag, "BACK", PaintTypography.BUTTON_LABEL, ui.tierBackBtn)

            assertVerticalOrder(
                tag,
                listOf(
                    Triple("cardTop", ui.cardRect.top, ui.cardRect.top),
                    Triple("title", inkTop(ui.tierTitleY, PaintTypography.WIDE_TITLE), inkBottom(ui.tierTitleY, PaintTypography.WIDE_TITLE)),
                    Triple("tabs", ui.tierTabBtns[0].top, ui.tierTabBtns[0].y),
                    Triple("sub", inkTop(ui.tierSubtitleY, PaintTypography.SECTION_HEADER), inkBottom(ui.tierSubtitleY, PaintTypography.SECTION_HEADER)),
                    Triple("row1", ui.houseBtns[0].top, ui.houseBtns[0].y),
                    Triple("row2", ui.houseBtns[4].top, ui.houseBtns[4].y),
                    Triple("back", ui.tierBackBtn.top, ui.tierBackBtn.y),
                    Triple("cardBottom", ui.cardRect.y, ui.cardRect.y),
                ),
            )
        }
    }

    @Test
    fun mottoGalleryFitsAllSixMottos() {
        val ui = PaintUiLayout()
        for (vp in viewports) {
            val tag = "MottoGallery[$vp]"
            ui.computeMottoGallery(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertInsideViewport(tag, vp, ui.cardRect)
            assertTouchTarget(tag, "back", ui.mottoBackBtn)
            assertInsideCard(tag, "back", ui.mottoBackBtn, ui.cardRect)

            assertTrue(
                "$tag title fits",
                textWidth("HIDDEN MOTTO GALLERY (48 / 48 WORDS)", PaintTypography.WIDE_TITLE) <= ui.cardRect.w - 40f,
            )
            assertFitsButton(tag, "BACK", PaintTypography.BUTTON_LABEL, ui.mottoBackBtn)

            val rects = ui.mottoRowRects.mapIndexed { i, r -> "row${i + 1}" to r } + ("back" to ui.mottoBackBtn)
            assertNoRectOverlaps(tag, rects)

            for (t in 1..6) {
                val row = ui.mottoRowRects[t - 1]
                assertInsideCard(tag, "row$t", row, ui.cardRect)
                val tagRight = ui.mottoTagX + textWidth("T$t:", PaintTypography.SECTION_HEADER)
                assertTrue("$tag T$t tag clears motto words", tagRight <= ui.mottoWordsX - 8f)
                val words = HouseCatalog.tierSpec(t).mottoWords.joinToString(" ") { it.uppercase() }
                assertTrue(
                    "$tag tier $t motto fits row",
                    ui.mottoWordsX + textWidth(words, PaintTypography.BODY_SECONDARY) <= row.right - 16f,
                )
                assertTrue("$tag tier $t motto height fits row", capHeight(PaintTypography.BODY_SECONDARY) <= row.h - 14f)
            }
        }
    }

    @Test
    fun houseCompletePauseGameOverAndResetModalsFitCleanly() {
        val ui = PaintUiLayout()
        for (vp in viewports) {
            // House Complete
            val hcTag = "HouseComplete[$vp]"
            ui.computeHouseComplete(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertInsideViewport(hcTag, vp, ui.cardRect)
            assertTouchTarget(hcTag, "menu", ui.completeMenuBtn)
            assertTouchTarget(hcTag, "next", ui.nextHouseBtn)
            assertNoRectOverlaps(hcTag, listOf("menu" to ui.completeMenuBtn, "next" to ui.nextHouseBtn, "mottoBox" to ui.completeMottoBox))
            assertFitsButton(hcTag, "MENU", PaintTypography.BUTTON_LABEL, ui.completeMenuBtn)
            assertFitsButton(hcTag, "NEXT HOUSE", PaintTypography.CTA_CONFIRM, ui.nextHouseBtn)
            assertFitsButton(hcTag, "NEXT TIER", PaintTypography.CTA_CONFIRM, ui.nextHouseBtn)
            for (tierSpec in HouseCatalog.TIERS) {
                val fullLine = tierSpec.mottoWords.joinToString(" ") { it.uppercase() }
                assertTrue("$hcTag motto fits box", textWidth(fullLine, PaintTypography.BODY_SECONDARY) <= ui.completeMottoBox.w - 24f)
                for (word in tierSpec.mottoWords) {
                    assertTrue(
                        "$hcTag unlock header fits box",
                        textWidth("MOTTO WORD UNLOCKED: \"${word.uppercase()}\"", PaintTypography.SECTION_HEADER) <= ui.completeMottoBox.w - 24f,
                    )
                }
            }
            assertVerticalOrder(
                hcTag,
                listOf(
                    Triple("cardTop", ui.cardRect.top, ui.cardRect.top),
                    Triple("title", inkTop(ui.completeTitleY, PaintTypography.COMPLETE_TITLE), inkBottom(ui.completeTitleY, PaintTypography.COMPLETE_TITLE)),
                    Triple("sub", inkTop(ui.completeSubtitleY, PaintTypography.SECTION_HEADER), inkBottom(ui.completeSubtitleY, PaintTypography.SECTION_HEADER)),
                    Triple("bonus", inkTop(ui.completeBonusY, PaintTypography.BODY_SECONDARY), inkBottom(ui.completeBonusY, PaintTypography.BODY_SECONDARY)),
                    Triple("score", inkTop(ui.completeScoreY, PaintTypography.SCORE_HIGHLIGHT), inkBottom(ui.completeScoreY, PaintTypography.SCORE_HIGHLIGHT)),
                    Triple("mottoBox", ui.completeMottoBox.top, ui.completeMottoBox.y),
                    Triple("buttons", ui.nextHouseBtn.top, ui.nextHouseBtn.y),
                    Triple("cardBottom", ui.cardRect.y, ui.cardRect.y),
                ),
            )

            // Pause
            val pTag = "Pause[$vp]"
            ui.computePause(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertInsideViewport(pTag, vp, ui.cardRect)
            val pauseBtns = listOf(
                "resume" to ui.resumeBtn,
                "restart" to ui.pauseRestartBtn,
                "settings" to ui.pauseSettingsBtn,
                "menu" to ui.pauseMenuBtn,
            )
            pauseBtns.forEach { (n, r) ->
                assertTouchTarget(pTag, n, r)
                assertInsideCard(pTag, n, r, ui.cardRect)
            }
            assertNoRectOverlaps(pTag, pauseBtns)
            assertFitsButton(pTag, "RESUME", PaintTypography.CTA_PRIMARY, ui.resumeBtn)
            assertFitsButton(pTag, "RESTART HOUSE", PaintTypography.BUTTON_LABEL, ui.pauseRestartBtn)
            assertFitsButton(pTag, "SETTINGS", PaintTypography.BUTTON_LABEL, ui.pauseSettingsBtn)
            assertFitsButton(pTag, "MAIN MENU", PaintTypography.BUTTON_LABEL, ui.pauseMenuBtn)
            assertVerticalOrder(
                pTag,
                listOf(
                    Triple("cardTop", ui.cardRect.top, ui.cardRect.top),
                    Triple("title", inkTop(ui.pauseTitleY, PaintTypography.MODAL_TITLE), inkBottom(ui.pauseTitleY, PaintTypography.MODAL_TITLE)),
                    Triple("sub", inkTop(ui.pauseSubtitleY, PaintTypography.SECTION_HEADER), inkBottom(ui.pauseSubtitleY, PaintTypography.SECTION_HEADER)),
                    Triple("resume", ui.resumeBtn.top, ui.resumeBtn.y),
                    Triple("restart", ui.pauseRestartBtn.top, ui.pauseRestartBtn.y),
                    Triple("settings", ui.pauseSettingsBtn.top, ui.pauseSettingsBtn.y),
                    Triple("menu", ui.pauseMenuBtn.top, ui.pauseMenuBtn.y),
                    Triple("cardBottom", ui.cardRect.y, ui.cardRect.y),
                ),
            )

            // Game Over
            val goTag = "GameOver[$vp]"
            ui.computeGameOver(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertInsideViewport(goTag, vp, ui.cardRect)
            assertTouchTarget(goTag, "retry", ui.retryBtn)
            assertTouchTarget(goTag, "menu", ui.gameOverMenuBtn)
            assertNoRectOverlaps(goTag, listOf("retry" to ui.retryBtn, "menu" to ui.gameOverMenuBtn))
            assertFitsButton(goTag, "PLAY AGAIN", PaintTypography.CTA_PRIMARY, ui.retryBtn)
            assertFitsButton(goTag, "MAIN MENU", PaintTypography.BUTTON_LABEL, ui.gameOverMenuBtn)
            assertVerticalOrder(
                goTag,
                listOf(
                    Triple("cardTop", ui.cardRect.top, ui.cardRect.top),
                    Triple("title", inkTop(ui.gameOverTitleY, PaintTypography.MODAL_TITLE), inkBottom(ui.gameOverTitleY, PaintTypography.MODAL_TITLE)),
                    Triple("score", inkTop(ui.gameOverScoreY, PaintTypography.SCORE_HIGHLIGHT), inkBottom(ui.gameOverScoreY, PaintTypography.SCORE_HIGHLIGHT)),
                    Triple("best", inkTop(ui.gameOverBestY, PaintTypography.SUBTITLE_EMPHASIS), inkBottom(ui.gameOverBestY, PaintTypography.SUBTITLE_EMPHASIS)),
                    Triple("retry", ui.retryBtn.top, ui.retryBtn.y),
                    Triple("menu", ui.gameOverMenuBtn.top, ui.gameOverMenuBtn.y),
                    Triple("cardBottom", ui.cardRect.y, ui.cardRect.y),
                ),
            )

            // Reset Confirm
            val rcTag = "ResetConfirm[$vp]"
            ui.computeResetConfirm(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertInsideViewport(rcTag, vp, ui.cardRect)
            assertTouchTarget(rcTag, "cancel", ui.resetCancelBtn)
            assertTouchTarget(rcTag, "confirm", ui.resetConfirmBtn)
            assertNoRectOverlaps(rcTag, listOf("cancel" to ui.resetCancelBtn, "confirm" to ui.resetConfirmBtn))
            assertTrue("$rcTag title fits", textWidth("RESET ALL PROGRESS?", PaintTypography.WIDE_TITLE) <= ui.cardRect.w - 40f)
            assertTrue("$rcTag body 1 fits", textWidth("CLEARS HIGH SCORES, UNLOCKS,", PaintTypography.SECTION_HEADER) <= ui.cardRect.w - 40f)
            assertTrue("$rcTag body 2 fits", textWidth("AND MOTTO WORDS.", PaintTypography.SECTION_HEADER) <= ui.cardRect.w - 40f)
            assertFitsButton(rcTag, "CANCEL", PaintTypography.CTA_DIALOG, ui.resetCancelBtn)
            assertFitsButton(rcTag, "RESET", PaintTypography.CTA_DIALOG, ui.resetConfirmBtn)
            assertVerticalOrder(
                rcTag,
                listOf(
                    Triple("cardTop", ui.cardRect.top, ui.cardRect.top),
                    Triple("title", inkTop(ui.resetTitleY, PaintTypography.WIDE_TITLE), inkBottom(ui.resetTitleY, PaintTypography.WIDE_TITLE)),
                    Triple("line1", inkTop(ui.resetBodyLine1Y, PaintTypography.SECTION_HEADER), inkBottom(ui.resetBodyLine1Y, PaintTypography.SECTION_HEADER)),
                    Triple("line2", inkTop(ui.resetBodyLine2Y, PaintTypography.SECTION_HEADER), inkBottom(ui.resetBodyLine2Y, PaintTypography.SECTION_HEADER)),
                    Triple("buttons", ui.resetCancelBtn.top, ui.resetCancelBtn.y),
                    Triple("cardBottom", ui.cardRect.y, ui.cardRect.y),
                ),
            )
        }
    }

    @Test
    fun hudAndTouchControlsHaveZeroOverlapAndAdequateTouchTargets() {
        val ui = PaintUiLayout()
        for (vp in viewports) {
            for (usesDryBrush in listOf(false, true)) {
                val tag = "HUD[$vp,dry=$usesDryBrush]"
                ui.computeHud(vp.leftX, vp.bottomY, vp.worldW, vp.worldH, usesDryBrush)
                assertTouchTarget(tag, "pause", ui.pauseBtn)
                assertFitsButton(tag, "PAUSE", PaintTypography.HUD_BUTTON, ui.pauseBtn)

                // Horizontal clearance across the HUD bar
                val brushesRight = ui.hudBrushTextX + textWidth("x99", PaintTypography.HUD_VALUE)
                assertTrue("$tag brushes clear stage", brushesRight <= ui.hudStageX - 6f)

                val maxTwistW = TwistType.entries.maxOf { textWidth(it.badgeLabel, PaintTypography.HUD_BADGE) }
                val twistRight = ui.hudStageX + maxTwistW
                assertTrue("$tag twist clears roller badge", twistRight <= ui.hudRollerBadgeX - 4f)
                assertTrue("$tag roller badge clears progress bar", ui.hudRollerBadgeX + 26f <= ui.hudBarX - 12f)

                val statusText = if (usesDryBrush) "PAINT 100% DRY 8/8" else "PAINTED 100%"
                val statusRight = ui.hudBarX + textWidth(statusText, PaintTypography.HUD_BADGE)
                assertTrue("$tag status label clears timer", statusRight <= ui.hudTimerX - 12f)
                val barRight = if (usesDryBrush) ui.hudDryBarX + ui.hudDryBarW else ui.hudBarX + ui.hudBarW
                assertTrue("$tag bars clear timer", barRight <= ui.hudTimerX - 10f)

                val timerRight = ui.hudTimerX + textWidth("04:00", PaintTypography.HUD_VALUE)
                val scoreLeft = ui.hudScoreRightX - textWidth("999999", PaintTypography.HUD_VALUE)
                assertTrue("$tag timer clears score", timerRight <= scoreLeft - 16f)

                // Vertical clearance inside 52u HUD bar
                assertVerticalOrder(
                    "$tag leftStack",
                    listOf(
                        Triple("hudTop", ui.hudY + PaintWorld.HUD_H, ui.hudY + PaintWorld.HUD_H),
                        Triple("stage", inkTop(ui.hudStageY, PaintTypography.HUD_STAGE), inkBottom(ui.hudStageY, PaintTypography.HUD_STAGE)),
                        Triple("twist", inkTop(ui.hudTwistY, PaintTypography.HUD_BADGE), inkBottom(ui.hudTwistY, PaintTypography.HUD_BADGE)),
                        Triple("hudBottom", ui.hudY, ui.hudY),
                    ),
                )
                assertVerticalOrder(
                    "$tag centerStack",
                    listOf(
                        Triple("hudTop", ui.hudY + PaintWorld.HUD_H, ui.hudY + PaintWorld.HUD_H),
                        Triple("status", inkTop(ui.hudStatusY, PaintTypography.HUD_BADGE), inkBottom(ui.hudStatusY, PaintTypography.HUD_BADGE)),
                        Triple("bar", ui.hudBarY + 14f, ui.hudBarY),
                        Triple("hudBottom", ui.hudY, ui.hudY),
                    ),
                )
            }

            // Touch controls for both handedness layouts
            for (layoutMode in ControlLayout.entries) {
                val cTag = "Controls[$vp,$layoutMode]"
                ui.computeControls(vp.leftX, vp.bottomY, vp.worldW, layoutMode)
                assertTouchTarget(cTag, "jump", ui.jumpBtn)
                assertTouchTarget(cTag, "use", ui.useBtn)
                assertFalse("$cTag jump and use do not overlap", ui.jumpBtn.overlaps(ui.useBtn))
                assertFitsButton(cTag, "JUMP", PaintTypography.CONTROL_JUMP, ui.jumpBtn, minPadX = 18f)
                assertFitsButton(cTag, "USE", PaintTypography.CONTROL_USE, ui.useBtn, minPadX = 18f)
            }
        }
    }

    @Test
    fun introSplashFitsAndDoesNotOverlap() {
        val ui = PaintUiLayout()
        for (vp in viewports) {
            val tag = "Intro[$vp]"
            ui.computeIntro(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertTrue("$tag presents fits", textWidth("HAPPY PUPPY APPS PRESENTS", PaintTypography.SECTION_HEADER) <= vp.worldW - 48f)
            assertTrue("$tag title fits between badges", textWidth("PAINT PANIC", PaintTypography.TITLE_HERO) <= 320f)
            assertTrue("$tag edition fits", textWidth("16-BIT CUTAWAY HOUSE EDITION", PaintTypography.SECTION_HEADER) <= vp.worldW - 48f)
            assertTrue("$tag skip fits", textWidth("TAP TO SKIP", PaintTypography.BODY_SECONDARY) <= vp.worldW - 48f)
            assertVerticalOrder(
                tag,
                listOf(
                    Triple("vpTop", vp.topY, vp.topY),
                    Triple("logo", ui.introLogoY + 88f, ui.introLogoY),
                    Triple("presents", inkTop(ui.introPresentsY, PaintTypography.SECTION_HEADER), inkBottom(ui.introPresentsY, PaintTypography.SECTION_HEADER)),
                    Triple("title", inkTop(ui.introTitleY, PaintTypography.TITLE_HERO), inkBottom(ui.introTitleY, PaintTypography.TITLE_HERO)),
                    Triple("edition", inkTop(ui.introEditionY, PaintTypography.SECTION_HEADER), inkBottom(ui.introEditionY, PaintTypography.SECTION_HEADER)),
                    Triple("bar", ui.introProgressBarY + 6f, ui.introProgressBarY),
                    Triple("skip", inkTop(ui.introSkipY, PaintTypography.BODY_SECONDARY), inkBottom(ui.introSkipY, PaintTypography.BODY_SECONDARY)),
                    Triple("vpBottom", vp.bottomY, vp.bottomY),
                ),
            )
        }
    }
}
