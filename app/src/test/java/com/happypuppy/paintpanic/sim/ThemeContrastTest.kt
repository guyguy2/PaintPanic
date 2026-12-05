package com.happypuppy.paintpanic.sim

import com.happypuppy.paintpanic.ui.PaintTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    @Test
    fun primaryTextMeetsWcagAaOnAllSurfaces() {
        val surfaces = listOf(
            PaintTheme.BG_CANVAS,
            PaintTheme.SURFACE_HUD,
            PaintTheme.SURFACE_CARD_ELEVATED,
        )
        for (bg in surfaces) {
            val ratio = PaintTheme.contrastRatio(PaintTheme.TEXT_PRIMARY, bg)
            assertTrue("TEXT_PRIMARY contrast on ${bg.toString(16)} was $ratio", ratio >= 4.5)
        }
    }

    @Test
    fun secondaryTextMeetsWcagAaOnAllSurfaces() {
        val surfaces = listOf(
            PaintTheme.BG_CANVAS,
            PaintTheme.SURFACE_HUD,
            PaintTheme.SURFACE_CARD_ELEVATED,
        )
        for (bg in surfaces) {
            val ratio = PaintTheme.contrastRatio(PaintTheme.TEXT_SECONDARY, bg)
            assertTrue("TEXT_SECONDARY contrast on ${bg.toString(16)} was $ratio", ratio >= 4.5)
        }
    }

    @Test
    fun textOnAccentMeetsWcagAaOnPrimaryButtons() {
        val accents = listOf(
            PaintTheme.ACCENT_PRIMARY,
            PaintTheme.ACCENT_WARN,
            PaintTheme.ACCENT_DANGER,
            PaintTheme.ACCENT_SUCCESS,
        )
        for (accent in accents) {
            val ratio = PaintTheme.contrastRatio(PaintTheme.TEXT_ON_ACCENT, accent)
            assertTrue("TEXT_ON_ACCENT contrast on ${accent.toString(16)} was $ratio", ratio >= 4.5)
        }
    }

    @Test
    fun uiAccentsMeetMinimum3To1AgainstDarkSurfaces() {
        val accents = listOf(
            PaintTheme.ACCENT_PRIMARY,
            PaintTheme.ACCENT_WARN,
            PaintTheme.ACCENT_DANGER,
            PaintTheme.ACCENT_SUCCESS,
        )
        val surfaces = listOf(PaintTheme.BG_CANVAS, PaintTheme.SURFACE_HUD, PaintTheme.SURFACE_CARD_ELEVATED)
        for (accent in accents) {
            for (bg in surfaces) {
                val ratio = PaintTheme.contrastRatio(accent, bg)
                assertTrue("Accent ${accent.toString(16)} on ${bg.toString(16)} was $ratio", ratio >= 3.0)
            }
        }
    }

    @Test
    fun crewColorwaysAvoidPinkAndMagenta() {
        for (crew in CrewMember.entries) {
            for (hex in listOf(crew.capColorHex, crew.overallColorHex)) {
                val r = (hex ushr 16) and 0xFF
                val g = (hex ushr 8) and 0xFF
                val b = hex and 0xFF
                val isMagentaLike = r > 150 && b > 150 && g < minOf(r, b) * 0.65
                assertFalse("Crew ${crew.displayName} has magenta-like color", isMagentaLike)
            }
        }
    }
}
