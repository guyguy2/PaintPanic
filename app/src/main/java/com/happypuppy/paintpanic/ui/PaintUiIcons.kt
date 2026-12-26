package com.happypuppy.paintpanic.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation ShapeRenderer vector iconography for Paint Panic HUD,
 * modal close buttons, navigation controls, settings toggles, and menu actions.
 *
 * Caller must have an active ShapeRenderer.begin(ShapeType.Filled) pass.
 */
object PaintUiIcons {
    private const val DEG_TO_RAD = (PI / 180.0).toFloat()
    private const val ARC_STEPS = 72

    // Precomputed trig lookup tables (zero per-frame allocations)
    private val GEAR_COS = FloatArray(8) { i -> cos(i * 45.0 * PI / 180.0).toFloat() }
    private val GEAR_SIN = FloatArray(8) { i -> sin(i * 45.0 * PI / 180.0).toFloat() }
    private val STAR_OUTER_COS = FloatArray(5) { i -> cos((90.0 + i * 72.0) * PI / 180.0).toFloat() }
    private val STAR_OUTER_SIN = FloatArray(5) { i -> sin((90.0 + i * 72.0) * PI / 180.0).toFloat() }
    private val STAR_INNER_COS = FloatArray(5) { i -> cos((126.0 + i * 72.0) * PI / 180.0).toFloat() }
    private val STAR_INNER_SIN = FloatArray(5) { i -> sin((126.0 + i * 72.0) * PI / 180.0).toFloat() }
    private val UNIT_COS = FloatArray(ARC_STEPS + 1) { i -> cos(i * (360.0 / ARC_STEPS) * PI / 180.0).toFloat() }
    private val UNIT_SIN = FloatArray(ARC_STEPS + 1) { i -> sin(i * (360.0 / ARC_STEPS) * PI / 180.0).toFloat() }

    fun drawPauseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val barW = 5.4f * scale
        val barH = 19.0f * scale
        val gap = 6.0f * scale
        val corner = 1.8f * scale
        val bottomY = cy - barH * 0.5f
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - gap * 0.5f - barW, bottomY, barW, barH, corner, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx + gap * 0.5f, bottomY, barW, barH, corner, color)
    }

    fun drawCloseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val d = 7.6f * scale
        val thick = 3.0f * scale
        drawThickLine(shapes, cx - d, cy - d, cx + d, cy + d, thick)
        drawThickLine(shapes, cx - d, cy + d, cx + d, cy - d, thick)
        shapes.circle(cx - d, cy - d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx - d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy - d, thick * 0.5f, 8)
    }

    fun drawBackArrowIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 3.0f * scale
        val leftX = cx - 8.8f * scale
        val rightX = cx + 9.2f * scale
        drawThickLine(shapes, leftX + 1.8f * scale, cy, rightX, cy, thick)
        drawThickLine(shapes, leftX, cy, cx - 1.0f * scale, cy + 7.2f * scale, thick)
        drawThickLine(shapes, leftX, cy, cx - 1.0f * scale, cy - 7.2f * scale, thick)
        shapes.circle(leftX, cy, thick * 0.5f, 8)
        shapes.circle(rightX, cy, thick * 0.5f, 8)
        shapes.circle(cx - 1.0f * scale, cy + 7.2f * scale, thick * 0.5f, 8)
        shapes.circle(cx - 1.0f * scale, cy - 7.2f * scale, thick * 0.5f, 8)
    }

    fun drawSettingsGearIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val innerR = 7.4f * scale
        val outerR = 12.6f * scale
        val halfW = 2.4f * scale
        for (i in 0 until 8) {
            val ux = GEAR_COS[i]
            val uy = GEAR_SIN[i]
            val px = -uy * halfW
            val py = ux * halfW
            val x1 = cx + ux * innerR
            val y1 = cy + uy * innerR
            val x2 = cx + ux * outerR
            val y2 = cy + uy * outerR
            drawQuad(
                shapes,
                x1 - px, y1 - py,
                x1 + px, y1 + py,
                x2 + px * 0.82f, y2 + py * 0.82f,
                x2 - px * 0.82f, y2 - py * 0.82f,
            )
        }
        shapes.circle(cx, cy, 9.2f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 4.3f * scale, 16)
    }

    fun drawInfoIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.circle(cx, cy, 12.2f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 9.8f * scale, 22)

        shapes.color = color
        shapes.circle(cx, cy + 5.2f * scale, 1.85f * scale, 12)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 1.65f * scale,
            cy - 6.6f * scale,
            3.3f * scale,
            8.8f * scale,
            1.4f * scale,
            color,
        )
    }

    fun drawRestartIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val rMid = 9.8f * scale
        val halfThick = 2.0f * scale
        shapes.color = color
        drawArcStrokeLut(shapes, cx, cy, rMid - halfThick, rMid + halfThick, startDeg = 50f, sweepDeg = 290f, steps = 22)
        drawClockwiseArrowhead(shapes, cx, cy, rMid, angleDeg = 50f, tipLen = 6.8f * scale, backLen = 1.6f * scale, barbHalfW = 5.6f * scale)
    }

    fun drawHomeIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.triangle(
            cx - 13.0f * scale, cy + 0.5f * scale,
            cx + 13.0f * scale, cy + 0.5f * scale,
            cx, cy + 11.8f * scale,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 9.2f * scale,
            cy - 10.8f * scale,
            18.4f * scale,
            12.4f * scale,
            2.0f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 3.0f * scale,
            cy - 11.0f * scale,
            6.0f * scale,
            7.6f * scale,
            1.4f * scale,
            bgCutout,
        )
    }

    fun drawSpeakerIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        shapes.rect(cx - 8.5f * scale, cy - 3.6f * scale, 4.2f * scale, 7.2f * scale)
        drawQuad(
            shapes,
            cx - 4.6f * scale, cy - 3.6f * scale,
            cx + 1.0f * scale, cy - 8.2f * scale,
            cx + 1.0f * scale, cy + 8.2f * scale,
            cx - 4.6f * scale, cy + 3.6f * scale,
        )
        if (!muted) {
            drawArcStrokeLut(shapes, cx + 1.6f * scale, cy, 3.2f * scale, 5.0f * scale, startDeg = -48f, sweepDeg = 96f, steps = 8)
            drawArcStrokeLut(shapes, cx + 1.6f * scale, cy, 6.8f * scale, 8.6f * scale, startDeg = -52f, sweepDeg = 104f, steps = 10)
        } else {
            drawThickLine(shapes, cx + 3.4f * scale, cy - 4.2f * scale, cx + 9.6f * scale, cy + 4.2f * scale, 2.3f * scale)
            drawThickLine(shapes, cx + 3.4f * scale, cy + 4.2f * scale, cx + 9.6f * scale, cy - 4.2f * scale, 2.3f * scale)
        }
    }

    fun drawMusicIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx - 5.2f * scale, cy - 5.2f * scale, 3.0f * scale, 12)
        shapes.circle(cx + 4.4f * scale, cy - 3.8f * scale, 3.0f * scale, 12)
        shapes.rect(cx - 3.2f * scale, cy - 5.2f * scale, 2.2f * scale, 12.2f * scale)
        shapes.rect(cx + 6.4f * scale, cy - 3.8f * scale, 2.2f * scale, 12.6f * scale)
        drawQuad(
            shapes,
            cx - 3.2f * scale, cy + 7.0f * scale,
            cx + 8.6f * scale, cy + 9.2f * scale,
            cx + 8.6f * scale, cy + 6.4f * scale,
            cx - 3.2f * scale, cy + 4.2f * scale,
        )
        if (muted) {
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.0f * scale, cx + 9.0f * scale, cy + 8.5f * scale, 2.5f * scale)
        }
    }

    fun drawHapticsIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        muted: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 4.6f * scale, cy - 8.2f * scale, 9.2f * scale, 16.4f * scale, 2.0f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 3.0f * scale, cy - 5.4f * scale, 6.0f * scale, 10.8f * scale, 1.0f * scale, bgCutout)
        shapes.color = color
        if (!muted) {
            shapes.rect(cx - 7.8f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx + 6.0f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx - 10.6f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
            shapes.rect(cx + 9.0f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
        } else {
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.0f * scale, cx + 9.0f * scale, cy + 8.0f * scale, 2.5f * scale)
        }
    }

    fun drawMotionIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, reduced: Boolean, scale: Float = 1f) {
        shapes.color = color
        val r = 5.4f * scale
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale + r, cy, cx + 3.0f * scale, cy - r)
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale - r, cy, cx + 3.0f * scale, cy - r)
        if (!reduced) {
            shapes.rect(cx - 9.4f * scale, cy + 3.2f * scale, 6.6f * scale, 2.0f * scale)
            shapes.rect(cx - 10.8f * scale, cy - 1.0f * scale, 7.6f * scale, 2.0f * scale)
            shapes.rect(cx - 8.4f * scale, cy - 5.2f * scale, 5.6f * scale, 2.0f * scale)
        } else {
            shapes.rect(cx - 9.2f * scale, cy - 1.0f * scale, 5.8f * scale, 2.0f * scale)
        }
    }

    fun drawJumpIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 3.4f * scale
        val capR = thick * 0.5f
        val tipY = cy + 10.8f * scale
        val wingX = 8.6f * scale
        val wingY = cy + 2.0f * scale
        val shaftBottomY = cy - 5.4f * scale

        // Upward arrow shaft and chevron
        drawThickLine(shapes, cx, shaftBottomY, cx, tipY - 1.2f * scale, thick)
        drawThickLine(shapes, cx - wingX, wingY, cx, tipY, thick)
        drawThickLine(shapes, cx + wingX, wingY, cx, tipY, thick)
        shapes.circle(cx, tipY, capR, 10)
        shapes.circle(cx - wingX, wingY, capR, 10)
        shapes.circle(cx + wingX, wingY, capR, 10)
        shapes.circle(cx, shaftBottomY, capR, 10)

        // Takeoff ground bar
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 9.2f * scale,
            cy - 11.4f * scale,
            18.4f * scale,
            2.8f * scale,
            1.4f * scale,
            color,
        )
    }

    fun drawRollerBrushIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val wire = 2.4f * scale
        val capR = wire * 0.5f

        // Roller drum
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 10.2f * scale,
            cy + 3.4f * scale,
            17.2f * scale,
            8.4f * scale,
            2.6f * scale,
            color,
        )

        // Bent wire frame connecting right axle down to centered handle
        val axleX = cx + 6.8f * scale
        val elbowX = cx + 10.4f * scale
        val axleY = cy + 7.6f * scale
        val midY = cy + 0.6f * scale
        val handleX = cx - 1.2f * scale
        val stemBottomY = cy - 2.6f * scale

        drawThickLine(shapes, axleX, axleY, elbowX, axleY, wire)
        drawThickLine(shapes, elbowX, axleY, elbowX, midY, wire)
        drawThickLine(shapes, elbowX, midY, handleX, midY, wire)
        drawThickLine(shapes, handleX, midY, handleX, stemBottomY, wire)
        shapes.circle(elbowX, axleY, capR, 8)
        shapes.circle(elbowX, midY, capR, 8)
        shapes.circle(handleX, midY, capR, 8)

        // Handle grip
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            handleX - 2.8f * scale,
            cy - 11.8f * scale,
            5.6f * scale,
            9.8f * scale,
            2.2f * scale,
            color,
        )
    }

    fun drawGridIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val tile = 8.4f * scale
        val gap = 3.2f * scale
        val corner = 1.8f * scale
        val left = cx - tile - gap * 0.5f
        val right = cx + gap * 0.5f
        val bottom = cy - tile - gap * 0.5f
        val top = cy + gap * 0.5f
        GameUiPrimitives.drawRoundedRectFilled(shapes, left, top, tile, tile, corner, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, right, top, tile, tile, corner, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, left, bottom, tile, tile, corner, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, right, bottom, tile, tile, corner, color)
    }

    fun drawStarIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val outerR = 11.6f * scale
        val innerR = 4.9f * scale
        for (i in 0 until 5) {
            val next = (i + 1) % 5
            val ox1 = cx + STAR_OUTER_COS[i] * outerR
            val oy1 = cy + STAR_OUTER_SIN[i] * outerR
            val ix = cx + STAR_INNER_COS[i] * innerR
            val iy = cy + STAR_INNER_SIN[i] * innerR
            val ox2 = cx + STAR_OUTER_COS[next] * outerR
            val oy2 = cy + STAR_OUTER_SIN[next] * outerR
            shapes.triangle(cx, cy, ox1, oy1, ix, iy)
            shapes.triangle(cx, cy, ix, iy, ox2, oy2)
        }
    }

    fun drawSwapIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 2.5f * scale
        val capR = thick * 0.5f
        val yTop = cy + 4.4f * scale
        val yBot = cy - 4.4f * scale
        val leftX = cx - 9.2f * scale
        val rightX = cx + 9.2f * scale
        val wing = 4.0f * scale

        // Top arrow pointing right
        drawThickLine(shapes, leftX, yTop, rightX - 1.0f * scale, yTop, thick)
        drawThickLine(shapes, rightX, yTop, rightX - wing, yTop + wing, thick)
        drawThickLine(shapes, rightX, yTop, rightX - wing, yTop - wing, thick)
        shapes.circle(leftX, yTop, capR, 8)
        shapes.circle(rightX, yTop, capR, 8)
        shapes.circle(rightX - wing, yTop + wing, capR, 8)
        shapes.circle(rightX - wing, yTop - wing, capR, 8)

        // Bottom arrow pointing left
        drawThickLine(shapes, leftX + 1.0f * scale, yBot, rightX, yBot, thick)
        drawThickLine(shapes, leftX, yBot, leftX + wing, yBot + wing, thick)
        drawThickLine(shapes, leftX, yBot, leftX + wing, yBot - wing, thick)
        shapes.circle(rightX, yBot, capR, 8)
        shapes.circle(leftX, yBot, capR, 8)
        shapes.circle(leftX + wing, yBot + wing, capR, 8)
        shapes.circle(leftX + wing, yBot - wing, capR, 8)
    }

    private fun sampleLutCos(deg: Float): Float {
        var wrapped = deg % 360f
        if (wrapped < 0f) wrapped += 360f
        val idx = ((wrapped / 360f) * ARC_STEPS).toInt().coerceIn(0, ARC_STEPS)
        return UNIT_COS[idx]
    }

    private fun sampleLutSin(deg: Float): Float {
        var wrapped = deg % 360f
        if (wrapped < 0f) wrapped += 360f
        val idx = ((wrapped / 360f) * ARC_STEPS).toInt().coerceIn(0, ARC_STEPS)
        return UNIT_SIN[idx]
    }

    private fun drawArcStrokeLut(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        startDeg: Float,
        sweepDeg: Float,
        steps: Int,
    ) {
        val step = sweepDeg / steps
        var prevCos = sampleLutCos(startDeg)
        var prevSin = sampleLutSin(startDeg)
        for (i in 1..steps) {
            val deg = startDeg + step * i
            val nextCos = sampleLutCos(deg)
            val nextSin = sampleLutSin(deg)
            drawQuad(
                shapes,
                cx + prevCos * rIn, cy + prevSin * rIn,
                cx + prevCos * rOut, cy + prevSin * rOut,
                cx + nextCos * rOut, cy + nextSin * rOut,
                cx + nextCos * rIn, cy + nextSin * rIn,
            )
            prevCos = nextCos
            prevSin = nextSin
        }
    }

    private fun drawClockwiseArrowhead(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rMid: Float,
        angleDeg: Float,
        tipLen: Float,
        backLen: Float,
        barbHalfW: Float,
    ) {
        val rad = angleDeg * DEG_TO_RAD
        val ux = cos(rad)
        val uy = sin(rad)
        val tx = uy
        val ty = -ux
        val ax = cx + ux * rMid
        val ay = cy + uy * rMid
        shapes.triangle(
            ax + tx * tipLen, ay + ty * tipLen,
            ax - tx * backLen + ux * barbHalfW, ay - ty * backLen + uy * barbHalfW,
            ax - tx * backLen - ux * barbHalfW, ay - ty * backLen - uy * barbHalfW,
        )
    }

    private fun drawThickLine(shapes: ShapeRenderer, x1: Float, y1: Float, x2: Float, y2: Float, thickness: Float) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1e-4f) return
        val nx = -dy / len * (thickness * 0.5f)
        val ny = dx / len * (thickness * 0.5f)
        drawQuad(
            shapes,
            x1 - nx, y1 - ny,
            x1 + nx, y1 + ny,
            x2 + nx, y2 + ny,
            x2 - nx, y2 - ny,
        )
    }

    private fun drawQuad(
        shapes: ShapeRenderer,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        x4: Float, y4: Float,
    ) {
        shapes.triangle(x1, y1, x2, y2, x3, y3)
        shapes.triangle(x1, y1, x3, y3, x4, y4)
    }
}
