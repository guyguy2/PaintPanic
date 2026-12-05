package com.happypuppy.paintpanic.input

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.paintpanic.sim.ControlLayout
import com.happypuppy.paintpanic.sim.InputSnapshot
import com.happypuppy.paintpanic.ui.GameUiPrimitives
import com.happypuppy.paintpanic.ui.HitRect
import com.happypuppy.paintpanic.ui.PaintUiPalette
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Pointer-isolated virtual touch controls (D-pad + JUMP + USE/MIX) with 1-tap handedness swap,
 * hardware keyboard bindings, and zero per-frame allocations.
 */
class PaintInputController {
    private var dpadPointerId: Int = -1
    private var jumpPointerId: Int = -1
    private var usePointerId: Int = -1

    private var dpadCenterX: Float = 86f
    private var dpadCenterY: Float = 88f
    private val dpadRadius: Float = 54f
    private val deadzone: Float = 0.12f

    private var knobX: Float = 0f
    private var knobY: Float = 0f
    private var dpadNormX: Float = 0f
    private var dpadNormY: Float = 0f

    private var jumpJustPressed: Boolean = false
    private var useJustPressed: Boolean = false
    private var jumpKeyboardHeld: Boolean = false
    private var useKeyboardHeld: Boolean = false

    val jumpBtn = HitRect()
    val useBtn = HitRect()
    private val scratchVec = Vector2()

    private val padBgColor = Color(0.067f, 0.094f, 0.173f, 0.56f)
    private val padRimColor = Color(0.169f, 0.227f, 0.361f, 0.80f)
    private val padKnobColor = Color(0.133f, 0.827f, 0.933f, 0.78f)
    private val jumpBgColor = Color(0.133f, 0.827f, 0.933f, 0.78f)
    private val jumpActiveColor = Color(0.204f, 0.827f, 0.600f, 0.90f)
    private val useBgColor = Color(0.094f, 0.133f, 0.239f, 0.78f)
    private val useHighlightColor = Color(0.961f, 0.620f, 0.043f, 0.88f)

    fun updateLayout(
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        layout: ControlLayout,
    ) {
        val marginX = 24f
        val marginY = 22f
        val rightX = leftX + worldW
        if (layout == ControlLayout.LEFT_DPAD_RIGHT_ACTION) {
            dpadCenterX = leftX + marginX + dpadRadius
            dpadCenterY = bottomY + marginY + dpadRadius
            jumpBtn.set(rightX - marginX - 68f, bottomY + marginY + 12f, 68f, 68f)
            useBtn.set(rightX - marginX - 144f, bottomY + marginY + 8f, 56f, 56f)
        } else {
            dpadCenterX = rightX - marginX - dpadRadius
            dpadCenterY = bottomY + marginY + dpadRadius
            jumpBtn.set(leftX + marginX, bottomY + marginY + 12f, 68f, 68f)
            useBtn.set(leftX + marginX + 78f, bottomY + marginY + 8f, 56f, 56f)
        }
    }

    fun clearAll() {
        dpadPointerId = -1
        jumpPointerId = -1
        usePointerId = -1
        knobX = 0f
        knobY = 0f
        dpadNormX = 0f
        dpadNormY = 0f
        jumpJustPressed = false
        useJustPressed = false
    }

    fun onTouchDown(viewport: Viewport, screenX: Int, screenY: Int, pointer: Int): Boolean {
        viewport.unproject(scratchVec.set(screenX.toFloat(), screenY.toFloat()))
        val wx = scratchVec.x
        val wy = scratchVec.y

        if (jumpPointerId < 0 && jumpBtn.contains(wx, wy)) {
            jumpPointerId = pointer
            jumpJustPressed = true
            return true
        }
        if (usePointerId < 0 && useBtn.contains(wx, wy)) {
            usePointerId = pointer
            useJustPressed = true
            return true
        }
        val dist = hypot(wx - dpadCenterX, wy - dpadCenterY)
        if (dpadPointerId < 0 && dist <= dpadRadius * 1.45f) {
            dpadPointerId = pointer
            updateDpadFromWorld(wx, wy)
            return true
        }
        return false
    }

    fun onTouchDragged(viewport: Viewport, screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (pointer != dpadPointerId) return false
        viewport.unproject(scratchVec.set(screenX.toFloat(), screenY.toFloat()))
        updateDpadFromWorld(scratchVec.x, scratchVec.y)
        return true
    }

    fun onTouchUp(pointer: Int) {
        if (pointer == dpadPointerId) {
            dpadPointerId = -1
            knobX = 0f
            knobY = 0f
            dpadNormX = 0f
            dpadNormY = 0f
        }
        if (pointer == jumpPointerId) {
            jumpPointerId = -1
        }
        if (pointer == usePointerId) {
            usePointerId = -1
        }
    }

    private fun updateDpadFromWorld(wx: Float, wy: Float) {
        val dx = wx - dpadCenterX
        val dy = wy - dpadCenterY
        val dist = hypot(dx, dy)
        val clamped = dist.coerceAtMost(dpadRadius)
        val angle = kotlin.math.atan2(dy, dx)
        knobX = kotlin.math.cos(angle) * clamped
        knobY = kotlin.math.sin(angle) * clamped

        val normMag = (dist / dpadRadius).coerceIn(0f, 1f)
        if (normMag < deadzone) {
            dpadNormX = 0f
            dpadNormY = 0f
        } else {
            val nx = kotlin.math.cos(angle) * ((normMag - deadzone) / (1f - deadzone))
            val ny = kotlin.math.sin(angle) * ((normMag - deadzone) / (1f - deadzone))
            dpadNormX = if (abs(nx) >= abs(ny) * 0.65f) nx.coerceIn(-1f, 1f) else 0f
            dpadNormY = if (abs(ny) > abs(nx) * 0.75f) ny.coerceIn(-1f, 1f) else 0f
        }
    }

    fun sampleAndConsume(): InputSnapshot {
        var kx = dpadNormX
        var ky = dpadNormY

        if (Gdx.input.isKeyPressed(Input.Keys.LEFT) || Gdx.input.isKeyPressed(Input.Keys.A)) kx -= 1f
        if (Gdx.input.isKeyPressed(Input.Keys.RIGHT) || Gdx.input.isKeyPressed(Input.Keys.D)) kx += 1f
        if (Gdx.input.isKeyPressed(Input.Keys.UP) || Gdx.input.isKeyPressed(Input.Keys.W)) ky += 1f
        if (Gdx.input.isKeyPressed(Input.Keys.DOWN) || Gdx.input.isKeyPressed(Input.Keys.S)) ky -= 1f

        val jKey = Gdx.input.isKeyPressed(Input.Keys.SPACE) || Gdx.input.isKeyPressed(Input.Keys.Z)
        val uKey = Gdx.input.isKeyPressed(Input.Keys.E) || Gdx.input.isKeyPressed(Input.Keys.X)

        val jumpNow = jumpJustPressed || (jKey && !jumpKeyboardHeld)
        val useNow = useJustPressed || (uKey && !useKeyboardHeld)

        jumpKeyboardHeld = jKey
        useKeyboardHeld = uKey
        jumpJustPressed = false
        useJustPressed = false

        return InputSnapshot(
            moveX = kx.coerceIn(-1f, 1f),
            moveY = ky.coerceIn(-1f, 1f),
            jumpPressed = jumpNow,
            usePressed = useNow,
        )
    }

    fun draw(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        useHighlighted: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // D-pad base
        shapes.color = padRimColor
        shapes.circle(dpadCenterX, dpadCenterY, dpadRadius + 2f, 32)
        shapes.color = padBgColor
        shapes.circle(dpadCenterX, dpadCenterY, dpadRadius, 32)
        // Cross arrows hint
        shapes.color = padRimColor
        shapes.rect(dpadCenterX - 6f, dpadCenterY - dpadRadius * 0.65f, 12f, dpadRadius * 1.3f)
        shapes.rect(dpadCenterX - dpadRadius * 0.65f, dpadCenterY - 6f, dpadRadius * 1.3f, 12f)
        // Knob
        shapes.color = padKnobColor
        shapes.circle(dpadCenterX + knobX, dpadCenterY + knobY, 20f, 24)

        // JUMP button
        GameUiPrimitives.drawButtonFilled(
            shapes = shapes,
            rect = jumpBtn,
            bg = if (jumpPointerId >= 0) jumpActiveColor else jumpBgColor,
            border = PaintUiPalette.TEXT_PRIMARY,
            radius = 34f,
        )

        // USE / MIX button
        GameUiPrimitives.drawButtonFilled(
            shapes = shapes,
            rect = useBtn,
            bg = if (useHighlighted || usePointerId >= 0) useHighlightColor else useBgColor,
            border = if (useHighlighted) PaintUiPalette.TEXT_PRIMARY else PaintUiPalette.BORDER_SUBTLE,
            radius = 28f,
        )
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "JUMP",
            jumpBtn.x + jumpBtn.w * 0.5f,
            jumpBtn.y + jumpBtn.h * 0.5f,
            scale = 0.42f,
            color = PaintUiPalette.TEXT_ON_ACCENT,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "USE",
            useBtn.x + useBtn.w * 0.5f,
            useBtn.y + useBtn.h * 0.5f,
            scale = 0.36f,
            color = if (useHighlighted) PaintUiPalette.TEXT_ON_ACCENT else PaintUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }
}
