/*
 * Copyright 2026 The Glint Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.glint.compose.particles

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the pieces of a burst as paper in the light: narrow when seen from the edge, darker on the
 * back, and flashing for a moment when they face the lamp.
 *
 * One object draws everything. It only moves the canvas and fills plain shapes, which phones do
 * in one go, and it creates nothing while drawing.
 */
internal class ConfettiPainter {
    private val paint = Paint()
    private val front = Path()
    private val back = Path()
    private val star = Path()
    private val glint = Path()

    private var tintsOf: List<Color>? = null

    /** How different the sides of a piece look. Metal is all contrast, matt paper scatters the light. */
    private var contrast = 1f

    /** Front, then back, of every color: red, green, blue, alpha. */
    private var tints = FloatArray(0)

    fun draw(
        scope: DrawScope,
        burst: ConfettiBurst,
        spec: ConfettiSpec,
        now: Float,
    ) {
        mix(spec.colors)
        contrast = min(1f, 0.15f + 1.7f * spec.shine)
        val canvas = scope.drawContext.canvas
        val right = scope.size.width
        val bottom = scope.size.height
        val half = with(scope) { spec.size.toPx() } * 0.5f * burst.fit
        var left = 0
        for (i in 0 until burst.count) {
            val age = burst.ageOf(i, now)
            val strength = burst.strength(i, max(age, 0f), now)
            val x = burst.x(i, age)
            val y = burst.y(i, age)
            // A ribbon reaches further from its middle than any other shape.
            val edge = half * burst.depth[i] * RibbonLength
            val hasLeft = strength <= 0f || (y > bottom + edge && age > Rising)
            if (!hasLeft) left++
            val isInside = x > -edge && x < right + edge && y > -edge && y < bottom + edge
            if (!hasLeft && isInside && age > 0f) {
                canvas.save()
                canvas.translate(x, y)
                // Growing out of the origin hides that all pieces start in the same spot.
                val size = half * burst.depth[i] * min(1f, 0.3f + age * 9f) * (0.5f + 0.5f * strength)
                drawPiece(canvas, burst, spec, i, age, size, strength)
                canvas.restore()
            }
        }
        burst.gone = left == 0
    }

    private fun drawPiece(
        canvas: Canvas,
        burst: ConfettiBurst,
        spec: ConfettiSpec,
        i: Int,
        age: Float,
        size: Float,
        strength: Float,
    ) {
        val shape = spec.shapes[burst.pick[i] % spec.shapes.size]
        val tint = (burst.pick[i] / 97) % spec.colors.size
        val flip = burst.flip(i, age)
        val spin = burst.spin(i, age)
        val slim = max(EdgeOn, abs(cos(flip)))
        val flash = flash(flip, spin) * spec.shine

        if (flash > GlintFrom && burst.pick[i] % 3 == 0) drawGlint(canvas, tint, size, flash, strength)
        if (burst.depth[i] >= CloseDepth) {
            canvas.rotate(spin)
            paint.color = light(tint, flip, spin, flash, strength)
            drawOutOfFocus(canvas, size, size * slim, isRound = shape == ConfettiShape.Circle)
        } else if (shape == ConfettiShape.Ribbon) {
            canvas.rotate(spin * 0.4f)
            drawRibbon(canvas, tint, size, flip, strength)
        } else {
            canvas.rotate(spin)
            canvas.scale(1f, slim)
            canvas.rotate(burst.roll[i])
            paint.color = light(tint, flip, spin, flash, strength)
            drawFlat(canvas, shape, size)
        }
    }

    private fun drawFlat(
        canvas: Canvas,
        shape: ConfettiShape,
        size: Float,
    ) {
        when (shape) {
            ConfettiShape.Rectangle -> {
                canvas.drawRect(-size, -size * 0.52f, size, size * 0.52f, paint)
            }

            ConfettiShape.Square -> {
                canvas.drawRect(-size * 0.76f, -size * 0.76f, size * 0.76f, size * 0.76f, paint)
            }

            ConfettiShape.Star -> {
                canvas.scale(size * 1.25f, size * 1.25f)
                canvas.drawPath(star(), paint)
            }

            else -> {
                canvas.drawCircle(Offset.Zero, size * 0.8f, paint)
            }
        }
    }

    private fun drawRibbon(
        canvas: Canvas,
        tint: Int,
        size: Float,
        turned: Float,
        strength: Float,
    ) {
        layRibbon(size, turned)
        paint.color = shade(tint, isBack = true, 0.95f, 0f, strength)
        canvas.drawPath(back, paint)
        paint.color = shade(tint, isBack = false, 1f, 0f, strength)
        canvas.drawPath(front, paint)
    }

    /**
     * A piece so close to the eye that it is blurred. A real blur per piece costs far too much, so
     * this stacks a few see-through copies, each a little smaller than the one below.
     */
    private fun drawOutOfFocus(
        canvas: Canvas,
        length: Float,
        width: Float,
        isRound: Boolean,
    ) {
        val color = paint.color
        val soft = length * 0.34f
        val halfWidth = length * 0.8f
        val halfHeight = width * if (isRound) 0.8f else 0.56f
        for (layer in SoftLayers.indices) {
            val grow = soft * (1f - 2f * layer / (SoftLayers.size - 1f))
            val right = max(halfWidth + grow, 0f)
            val bottom = max(halfHeight + grow, 0f)
            val corner = if (isRound) right else min(soft + grow, min(right, bottom))
            paint.color = color.copy(alpha = color.alpha * SoftLayers[layer])
            canvas.drawRoundRect(-right, -bottom, right, bottom, corner, if (isRound) bottom else corner, paint)
        }
    }

    /** The color of a flat piece, from the way it faces. The lamp hangs in front, up and to the left. */
    private fun light(
        tint: Int,
        flip: Float,
        spin: Float,
        flash: Float,
        alpha: Float,
    ): Color {
        val lit = max(0f, facing(flip, spin, -0.46f, -0.62f, 0.635f))
        return shade(tint, isBack = cos(flip) < 0f, 1f + contrast * (0.34f * lit - 0.26f), flash, alpha)
    }

    /** 1 at the moment a piece mirrors the lamp into the eye, and almost 0 the rest of the time. */
    private fun flash(flip: Float, spin: Float): Float {
        var flash = max(0f, facing(flip, spin, -0.254f, -0.343f, 0.904f))
        repeat(4) { flash *= flash }
        return flash
    }

    /** How directly the visible side of a piece looks along a direction, from -1 to 1. */
    private fun facing(
        flip: Float,
        spin: Float,
        x: Float,
        y: Float,
        eye: Float,
    ): Float {
        val around = spin * PI.toFloat() / 180f
        val lean = if (cos(flip) < 0f) -sin(flip) else sin(flip)
        return (x * sin(around) - y * cos(around)) * lean + eye * abs(cos(flip))
    }

    /** The four-pointed sparkle of metal foil that catches the light. */
    private fun drawGlint(
        canvas: Canvas,
        tint: Int,
        size: Float,
        flash: Float,
        strength: Float,
    ) {
        if (glint.isEmpty) {
            glint.moveTo(0f, -1f)
            glint.quadraticTo(0.06f, -0.06f, 1f, 0f)
            glint.quadraticTo(0.06f, 0.06f, 0f, 1f)
            glint.quadraticTo(-0.06f, 0.06f, -1f, 0f)
            glint.quadraticTo(-0.06f, -0.06f, 0f, -1f)
            glint.close()
        }
        val amount = (flash - GlintFrom) / (1f - GlintFrom)
        paint.color = shade(tint, isBack = false, 1f, 1f, amount * strength)
        val reach = size * (1.4f + 1.4f * amount)
        canvas.save()
        canvas.scale(reach, reach)
        canvas.drawPath(glint, paint)
        canvas.restore()
    }

    private fun shade(
        tint: Int,
        isBack: Boolean,
        lit: Float,
        flash: Float,
        alpha: Float,
    ): Color {
        val at = tint * 8

        fun channel(offset: Int): Float {
            // Brighter first, and only then towards a white that keeps a hint of the color. Straight
            // to plain white turns gold into pink.
            val front = tints[at + offset]
            val own = if (isBack) front + (tints[at + 4 + offset] - front) * contrast else front
            val base = min(1f, own * lit * (1f + 0.35f * flash))
            return base + (0.75f + 0.25f * own - base) * flash * flash
        }
        return Color(channel(0), channel(1), channel(2), tints[at + 3] * alpha)
    }

    /** Works out both sides of every color, only when the colors change. */
    private fun mix(colors: List<Color>) {
        if (colors === tintsOf) return
        tintsOf = colors
        if (tints.size < colors.size * 8) tints = FloatArray(colors.size * 8)
        for (i in colors.indices) {
            val color = colors[i]
            val at = i * 8
            tints[at] = color.red
            tints[at + 1] = color.green
            tints[at + 2] = color.blue
            tints[at + 3] = color.alpha
            // Darker and also deeper. Only darker turns yellow into mud.
            tints[at + 4] = deepen(color.red)
            tints[at + 5] = deepen(color.green)
            tints[at + 6] = deepen(color.blue)
            tints[at + 7] = color.alpha
        }
    }

    private fun deepen(channel: Float): Float = channel * (0.52f + 0.48f * channel) * 0.86f

    /**
     * A curl seen from the side: the strip runs one way with its front showing, turns over, and runs
     * back showing its other side.
     */
    private fun layRibbon(size: Float, turned: Float) {
        front.rewind()
        back.rewind()
        val end = turned + RibbonTurns * Turn
        var at = turned
        while (at < end) {
            val nextFold = (floor(at / HalfTurn + 0.001f) + 1f) * HalfTurn
            val until = min(end, nextFold)
            val side = if (sin((at + until) * 0.5f) > 0f) front else back
            layBand(side, size, turned, at, until)
            at = until
        }
    }

    private fun layBand(
        path: Path,
        size: Float,
        start: Float,
        from: Float,
        until: Float,
    ) {
        val strip = size * 0.5f
        for (corner in 0 until 2 * (BandSteps + 1)) {
            // Along one edge of the strip and back along the other.
            val isBackwards = corner > BandSteps
            val step = if (isBackwards) 2 * BandSteps + 1 - corner else corner
            val angle = from + (until - from) * step / BandSteps
            val along = (angle - start) / (RibbonTurns * Turn)
            // The curl opens towards one end, like paper pulled over a blade.
            val x = size * (0.34f + 0.42f * along) * cos(angle)
            val y = size * RibbonLength * (2f * along - 1f) + if (isBackwards) strip else 0f
            if (corner == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    /** Five points, a little plump, about 1 pixel across. Scaled up by the canvas. */
    private fun star(): Path {
        if (star.isEmpty) {
            for (corner in 0 until 10) {
                val radius = if (corner % 2 == 0) 1f else 0.48f
                val angle = (corner * 36f - 90f) * PI.toFloat() / 180f
                val x = radius * cos(angle)
                val y = radius * sin(angle)
                if (corner == 0) star.moveTo(x, y) else star.lineTo(x, y)
            }
            star.close()
        }
        return star
    }

    private companion object {
        const val Turn = 6.2831853f
        const val HalfTurn = 3.1415927f
        const val RibbonTurns = 1.75f

        /** Half the length of a ribbon, compared to half the length of a normal piece. */
        const val RibbonLength = 1.9f
        const val BandSteps = 6

        /** Paper seen from the edge is still a thin line. */
        const val EdgeOn = 0.08f
        const val CloseDepth = 1.5f

        /** Only foil ever gets this bright, so paper never sparkles. */
        const val GlintFrom = 0.62f

        /** How see-through each copy of a blurred piece is, from the widest to the smallest. */
        val SoftLayers = floatArrayOf(0.03f, 0.07f, 0.12f, 0.17f, 0.22f, 0.26f, 0.29f, 0.3f, 0.28f, 0.22f)

        /** Seconds during which a piece below the bottom edge may still be on its way up. */
        const val Rising = 0.6f
    }
}
