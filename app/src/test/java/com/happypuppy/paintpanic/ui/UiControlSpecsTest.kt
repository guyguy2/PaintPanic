package com.happypuppy.paintpanic.ui

import com.happypuppy.paintpanic.sim.ControlLayout
import com.happypuppy.paintpanic.sim.HouseCatalog
import com.happypuppy.paintpanic.sim.PaintWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies physical >= 48dp hit targets (>= 64u on 411dp Pixel 10 landscape height),
 * zero overlap between expanded hit rects, display-cutout safe-area inset propagation,
 * and pre-sorted elevator shafts across all 48 houses.
 */
class UiControlSpecsTest {

    private data class ViewportCfg(val worldW: Float, val worldH: Float) {
        val leftX: Float get() = (PaintWorld.WORLD_W - worldW) * 0.5f
        val bottomY: Float get() = (PaintWorld.WORLD_H - worldH) * 0.5f
        val rightX: Float get() = leftX + worldW
        val topY: Float get() = bottomY + worldH
        override fun toString(): String = "${worldW.toInt()}x${worldH.toInt()}"
    }

    private val viewports = listOf(
        ViewportCfg(960f, 540f),
        ViewportCfg(1080f, 540f),
        ViewportCfg(1200f, 540f),
        ViewportCfg(960f, 600f),
        ViewportCfg(1280f, 720f),
    )

    private val pixel10ShortSideDp = 411.4f
    private val minDpTarget = 48.0f

    private fun expanded(rect: HitRect): HitRect = rect.writeExpandedHitRect(HitRect())

    private fun assertPhysicalHitGroup(
        tag: String,
        vp: ViewportCfg,
        hitTargets: List<Pair<String, HitRect>>,
    ) {
        val dpPerWorldUnit = pixel10ShortSideDp / PaintWorld.WORLD_H
        for ((name, hit) in hitTargets) {
            assertTrue(
                "$tag $name hit width ${hit.w}u must be >= ${PaintUiControls.MIN_PHYSICAL_HIT_TARGET}u",
                hit.w >= PaintUiControls.MIN_PHYSICAL_HIT_TARGET,
            )
            assertTrue(
                "$tag $name hit height ${hit.h}u must be >= ${PaintUiControls.MIN_PHYSICAL_HIT_TARGET}u",
                hit.h >= PaintUiControls.MIN_PHYSICAL_HIT_TARGET,
            )
            val widthDp = hit.w * dpPerWorldUnit
            val heightDp = hit.h * dpPerWorldUnit
            assertTrue(
                "$tag $name physical width ${widthDp}dp must be >= ${minDpTarget}dp on Pixel 10",
                widthDp >= minDpTarget,
            )
            assertTrue(
                "$tag $name physical height ${heightDp}dp must be >= ${minDpTarget}dp on Pixel 10",
                heightDp >= minDpTarget,
            )
            assertTrue(
                "$tag $name hit rect [${hit.x}, ${hit.right}] within viewport [${vp.leftX}, ${vp.rightX}]",
                hit.x >= vp.leftX && hit.right <= vp.rightX,
            )
            assertTrue(
                "$tag $name hit rect [${hit.y}, ${hit.top}] within viewport [${vp.bottomY}, ${vp.topY}]",
                hit.y >= vp.bottomY && hit.top <= vp.topY,
            )
        }

        for (i in hitTargets.indices) {
            for (j in i + 1 until hitTargets.size) {
                val (n1, r1) = hitTargets[i]
                val (n2, r2) = hitTargets[j]
                assertFalse(
                    "$tag expanded hit rects $n1 ($r1) and $n2 ($r2) must not overlap",
                    r1.overlaps(r2),
                )
            }
        }
    }

    @Test
    fun allInteractiveControlHitTargetsMeet48dpPhysicalMinimumWithoutOverlap() {
        val ui = PaintUiLayout()
        for (vp in viewports) {
            // HUD
            ui.computeHud(vp.leftX, vp.bottomY, vp.worldW, vp.worldH, usesDryBrush = true)
            assertPhysicalHitGroup("HUD[$vp]", vp, listOf("pause" to ui.pauseHitRect))
            assertTrue(
                "HUD[$vp] pauseHitRect must contain visual pauseBtn",
                ui.pauseHitRect.contains(ui.pauseBtn.x, ui.pauseBtn.y) &&
                    ui.pauseHitRect.contains(ui.pauseBtn.right, ui.pauseBtn.top),
            )

            // Touch Controls (both handedness layouts)
            for (mode in ControlLayout.entries) {
                ui.computeControls(vp.leftX, vp.bottomY, vp.worldW, mode)
                assertPhysicalHitGroup(
                    "Controls[$vp,$mode]",
                    vp,
                    listOf("jump" to ui.jumpBtn, "use" to ui.useBtn),
                )
            }

            // Title
            ui.computeTitle(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertPhysicalHitGroup(
                "Title[$vp]",
                vp,
                listOf(
                    "arcade" to expanded(ui.arcadeBtn),
                    "classic" to expanded(ui.classicBtn),
                    "crew" to expanded(ui.crewBtn),
                    "play" to expanded(ui.playBtn),
                    "tierSelect" to expanded(ui.tierSelectBtn),
                    "motto" to expanded(ui.mottoBtn),
                    "settings" to expanded(ui.settingsBtn),
                    "about" to expanded(ui.aboutBtn),
                ),
            )

            // Tier Select
            ui.computeTierSelect(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertPhysicalHitGroup(
                "TierSelect[$vp]",
                vp,
                buildList {
                    ui.tierTabBtns.forEachIndexed { i, r -> add("tab${i + 1}" to expanded(r)) }
                    ui.houseBtns.forEachIndexed { i, r -> add("house${i + 1}" to expanded(r)) }
                    add("back" to expanded(ui.tierBackBtn))
                },
            )

            // Motto Gallery
            ui.computeMottoGallery(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertPhysicalHitGroup("MottoGallery[$vp]", vp, listOf("back" to expanded(ui.mottoBackBtn)))

            // House Complete
            ui.computeHouseComplete(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertPhysicalHitGroup(
                "HouseComplete[$vp]",
                vp,
                listOf("menu" to expanded(ui.completeMenuBtn), "next" to expanded(ui.nextHouseBtn)),
            )

            // Pause
            ui.computePause(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertPhysicalHitGroup(
                "Pause[$vp]",
                vp,
                listOf(
                    "resume" to expanded(ui.resumeBtn),
                    "restart" to expanded(ui.pauseRestartBtn),
                    "settings" to expanded(ui.pauseSettingsBtn),
                    "menu" to expanded(ui.pauseMenuBtn),
                ),
            )

            // Game Over
            ui.computeGameOver(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertPhysicalHitGroup(
                "GameOver[$vp]",
                vp,
                listOf("retry" to expanded(ui.retryBtn), "menu" to expanded(ui.gameOverMenuBtn)),
            )

            // Settings
            ui.computeSettings(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertPhysicalHitGroup(
                "Settings[$vp]",
                vp,
                listOf(
                    "music" to expanded(ui.musicStyleBtn),
                    "sound" to expanded(ui.soundBtn),
                    "haptics" to expanded(ui.hapticsBtn),
                    "controls" to expanded(ui.controlsBtn),
                    "reducedMotion" to expanded(ui.reducedMotionBtn),
                    "reset" to expanded(ui.resetBtn),
                    "about" to expanded(ui.settingsAboutBtn),
                    "done" to expanded(ui.settingsCloseBtn),
                    "closeX" to expanded(ui.settingsCloseXBtn),
                ),
            )

            // Reset Confirm
            ui.computeResetConfirm(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertPhysicalHitGroup(
                "ResetConfirm[$vp]",
                vp,
                listOf("cancel" to expanded(ui.resetCancelBtn), "confirm" to expanded(ui.resetConfirmBtn)),
            )

            // About
            ui.computeAbout(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
            assertPhysicalHitGroup(
                "About[$vp]",
                vp,
                listOf(
                    "privacy" to expanded(ui.privacyBtn),
                    "rate" to expanded(ui.rateBtn),
                    "close" to expanded(ui.aboutCloseBtn),
                    "closeX" to expanded(ui.aboutCloseXBtn),
                ),
            )
        }
    }

    @Test
    fun safeAreaInsetsShiftHudControlsAndModalsInwardWithoutOverlap() {
        val vp = ViewportCfg(1200f, 540f) // Pixel 10 20:9 landscape
        // Simulate 120px left display cutout + 48px bottom gesture bar on 2400x1080 display
        val insets = SafeAreaInsets().setFromPixels(
            leftPx = 120,
            rightPx = 0,
            topPx = 0,
            bottomPx = 48,
            screenW = 2400,
            screenH = 1080,
            worldW = vp.worldW,
            worldH = vp.worldH,
        )
        assertEquals(60f, insets.left, 0.01f)
        assertEquals(0f, insets.right, 0.01f)
        assertEquals(0f, insets.top, 0.01f)
        assertEquals(24f, insets.bottom, 0.01f)

        val baseUi = PaintUiLayout()
        val insetUi = PaintUiLayout()

        // HUD shifts inward from left cutout
        baseUi.computeHud(vp.leftX, vp.bottomY, vp.worldW, vp.worldH, usesDryBrush = true)
        insetUi.computeHud(vp.leftX, vp.bottomY, vp.worldW, vp.worldH, usesDryBrush = true, safeInsets = insets)
        assertEquals(baseUi.hudBrushIconX + 60f, insetUi.hudBrushIconX, 0.01f)
        assertTrue("HUD brush icon clears left cutout", insetUi.hudBrushIconX >= vp.leftX + insets.left)

        // Right-side cutout shifts pause button inward
        val rightCutout = SafeAreaInsets(right = 60f, top = 12f)
        insetUi.computeHud(vp.leftX, vp.bottomY, vp.worldW, vp.worldH, usesDryBrush = true, safeInsets = rightCutout)
        assertEquals(baseUi.pauseBtn.x - 60f, insetUi.pauseBtn.x, 0.01f)
        assertEquals(baseUi.hudY - 12f, insetUi.hudY, 0.01f)
        assertTrue("Pause hit rect clears right cutout", insetUi.pauseHitRect.right <= vp.rightX - rightCutout.right)

        // Controls shift inward for both handedness layouts
        for (mode in ControlLayout.entries) {
            baseUi.computeControls(vp.leftX, vp.bottomY, vp.worldW, mode)
            insetUi.computeControls(vp.leftX, vp.bottomY, vp.worldW, mode, safeInsets = insets)
            assertEquals(baseUi.dpadCenterY + 24f, insetUi.dpadCenterY, 0.01f)
            assertEquals(baseUi.jumpBtn.y + 24f, insetUi.jumpBtn.y, 0.01f)
            assertEquals(baseUi.useBtn.y + 24f, insetUi.useBtn.y, 0.01f)
            assertFalse("Jump and use do not overlap with insets", insetUi.jumpBtn.overlaps(insetUi.useBtn))
            if (mode == ControlLayout.LEFT_DPAD_RIGHT_ACTION) {
                assertEquals(baseUi.dpadCenterX + 60f, insetUi.dpadCenterX, 0.01f)
            } else {
                assertEquals(baseUi.jumpBtn.x + 60f, insetUi.jumpBtn.x, 0.01f)
            }
        }

        // Wide modal shifts right to stay centered in safe horizontal area
        baseUi.computeSettings(vp.leftX, vp.bottomY, vp.worldW, vp.worldH)
        insetUi.computeSettings(vp.leftX, vp.bottomY, vp.worldW, vp.worldH, safeInsets = insets)
        assertTrue("Settings card shifts rightward away from left cutout", insetUi.cardRect.x > baseUi.cardRect.x)
        assertTrue("Settings card clears left cutout", insetUi.cardRect.x >= vp.leftX + insets.left)
    }

    @Test
    fun all48HousesPreSortElevatorsByX() {
        for (house in HouseCatalog.ALL_HOUSES) {
            val xs = house.elevators.map { it.x }
            assertEquals(
                "T${house.tier}-H${house.houseIndex} elevators must be pre-sorted by x",
                xs.sorted(),
                xs,
            )
        }
    }
}
