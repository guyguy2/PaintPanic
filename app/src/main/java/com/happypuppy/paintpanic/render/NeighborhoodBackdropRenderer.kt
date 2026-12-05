package com.happypuppy.paintpanic.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.paintpanic.ui.GameUiPrimitives
import kotlin.math.max

/**
 * Cover-aspect neighborhood backdrop renderer + gentle drifting clouds (respects reducedMotion).
 * Zero per-frame allocations.
 */
class NeighborhoodBackdropRenderer(private val sprites: PaintSprites) {
    private var cloudOffset: Float = 0f
    private val tintColor = Color(0.92f, 0.92f, 0.96f, 1f)
    private val cloudColor = Color(0.95f, 0.97f, 1f, 0.08f)

    fun step(dt: Float, reducedMotion: Boolean) {
        if (!reducedMotion) {
            cloudOffset = (cloudOffset + dt * 9f) % 1200f
        }
    }

    fun draw(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        backdropKey: String,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val tex = sprites.backdropFor(backdropKey)
        val scale = max(worldW / tex.width.toFloat(), worldH / tex.height.toFloat())
        val drawW = tex.width * scale
        val drawH = tex.height * scale
        val dx = leftX + (worldW - drawW) * 0.5f
        val dy = bottomY + (worldH - drawH) * 0.5f

        batch.begin()
        batch.color = tintColor
        batch.draw(tex, dx, dy, drawW, drawH)
        batch.color = Color.WHITE
        batch.end()

        // Subtle atmospheric cloud wisps behind cutaway house
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = cloudColor
        for (i in 0 until 4) {
            val cx = leftX + ((i * 310f + cloudOffset) % (worldW + 160f)) - 80f
            val cy = bottomY + worldH * (0.72f + (i % 2) * 0.11f)
            shapes.ellipse(cx, cy, 110f, 22f)
        }
        shapes.end()
    }
}
