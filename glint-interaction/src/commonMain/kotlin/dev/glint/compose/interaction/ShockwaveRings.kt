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
package dev.glint.compose.interaction

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SweepGradientShader
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws [Modifier.shockwave] without a shader: on Android 12 and older, and as a ring that stands
 * still for people who asked for less motion.
 *
 * No single pixel can be moved here, but the whole content can be drawn a little larger. So the wave
 * is cut into thin rings, and each of them shows the content at its own size.
 */
internal class ShockwaveRings {
    private val circle = Path().apply { addOval(Rect(Offset.Zero, radius = 1f)) }

    // Everything goes through one layer, so the light falls on the content and not on the page behind it.
    private val together = Paint()

    private val lit =
        Paint().apply {
            style = PaintingStyle.Stroke
            blendMode = BlendMode.SrcAtop
            shader = SweepGradientShader(Offset.Zero, LitColors, LitStops)
        }
    private val rim =
        Paint().apply {
            style = PaintingStyle.Stroke
            blendMode = BlendMode.SrcAtop
        }

    private var content: GraphicsLayer? = null
    private var owner: GraphicsContext? = null
    private var area = Rect.Zero

    /** @param waves center x and y, front and strength of every wave, in pixels. */
    fun draw(
        scope: ContentDrawScope,
        context: GraphicsContext,
        waves: FloatArray,
        spec: ShockwaveSpec,
    ) = with(scope) {
        val layer =
            content ?: context.createGraphicsLayer().also {
                // Each ring replaces what is below it. See-through content would show twice otherwise.
                it.blendMode = BlendMode.Src
                content = it
                owner = context
            }
        layer.record(IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())) { this@with.drawContent() }
        asOne {
            drawLayer(layer)
            eachWave(waves) { x, y, front, strength -> bend(layer, x, y, front, strength, spec) }
            eachWave(waves) { x, y, front, strength -> light(x, y, front, strength, spec) }
        }
    }

    fun drawCalm(
        scope: ContentDrawScope,
        waves: FloatArray,
        spec: ShockwaveSpec,
    ) = with(scope) {
        asOne {
            this@with.drawContent()
            eachWave(waves) { x, y, front, strength -> light(x, y, front, strength, spec) }
        }
    }

    fun release() {
        content?.let { owner?.releaseGraphicsLayer(it) }
        content = null
        owner = null
    }

    private inline fun DrawScope.asOne(block: () -> Unit) {
        if (area.width != size.width || area.height != size.height) area = size.toRect()
        val canvas = drawContext.canvas
        canvas.saveLayer(area, together)
        block()
        canvas.restore()
    }

    private inline fun eachWave(
        waves: FloatArray,
        block: (x: Float, y: Float, front: Float, strength: Float) -> Unit,
    ) {
        for (i in waves.indices step 4) {
            if (waves[i + 3] > 0f) block(waves[i], waves[i + 1], waves[i + 2], waves[i + 3])
        }
    }

    private fun DrawScope.bend(
        layer: GraphicsLayer,
        x: Float,
        y: Float,
        front: Float,
        strength: Float,
        spec: ShockwaveSpec,
    ) {
        val width = spec.width.toPx()
        val push = spec.strength.toPx() * strength * 0.7f
        if (push < 0.1f) return
        val canvas = drawContext.canvas
        val slice = width * 1.2f / Slices
        val furthestCorner = hypot(max(x, size.width - x), max(y, size.height - y))
        for (i in 0 until Slices) {
            val outer = front + width * 0.5f - slice * i
            if (outer <= 0f) return
            // This part of the wave has already left the element. Skipping it saves old phones a full draw.
            if (outer - slice >= furthestCorner) continue
            val middle = max(outer - slice / 2f, outer / 2f)
            val height = sin(PI.toFloat() * (i + 0.5f) / Slices)
            // Only ever larger, never smaller: smaller would leave a gap at the edge of the element.
            val moved = push * height * height * smooth(min(1f, middle / (width * 0.4f)))
            val zoom = middle / max(middle - moved, middle * 0.5f)
            canvas.save()
            canvas.translate(x, y)
            canvas.clipCircle(outer, ClipOp.Intersect)
            if (outer > slice) canvas.clipCircle(outer - slice, ClipOp.Difference)
            canvas.scale(zoom, zoom)
            canvas.translate(-x, -y)
            drawLayer(layer)
            canvas.restore()
        }
    }

    private fun Canvas.clipCircle(radius: Float, op: ClipOp) {
        scale(radius, radius)
        clipPath(circle, op)
        scale(1f / radius, 1f / radius)
    }

    private fun DrawScope.light(
        x: Float,
        y: Float,
        front: Float,
        strength: Float,
        spec: ShockwaveSpec,
    ) {
        val width = spec.width.toPx()
        val canvas = drawContext.canvas
        canvas.save()
        canvas.translate(x, y)
        // Up in front of the crest and down behind it, so light and dark change sides there.
        canvas.rotate(LampAngle)
        canvas.softCircle(front + width * 0.24f, width * 0.6f, lit, 0.5f * strength)
        canvas.rotate(180f)
        canvas.softCircle(front - width * 0.2f, width * 0.7f, lit, 0.34f * strength)
        // Glass splits light: a warm line on the outside and a cold one right behind it.
        val apart = width * 0.05f * spec.chromatic
        rim.color = lerp(Color.White, Color(0xFFFFA184), spec.chromatic)
        canvas.softCircle(front + width * 0.34f + apart, width * 0.2f, rim, 0.24f * strength)
        rim.color = lerp(Color.White, Color(0xFF8FB8FF), spec.chromatic)
        canvas.softCircle(front + width * 0.34f - apart, width * 0.2f, rim, 0.24f * strength)
        canvas.restore()
    }

    /** Strokes on top of each other, each a little wider than the last, add up to one with soft edges. */
    private fun Canvas.softCircle(
        radius: Float,
        width: Float,
        paint: Paint,
        strength: Float,
    ) {
        if (radius <= 0f) return
        save()
        // A circle of size 1, scaled, so the gradient never has to be built again.
        scale(radius, radius)
        paint.alpha = min(1f, strength) / Strokes
        for (i in 1..Strokes) {
            paint.strokeWidth = width * i / Strokes / radius
            drawCircle(Offset.Zero, 1f, paint)
        }
        restore()
    }

    private companion object {
        /** More of them bend smoother, and every one draws the content once more. */
        const val Slices = 13
        const val Strokes = 5

        /** The lamp stands to the top left, the same place as in the shader. */
        const val LampAngle = -127f

        // Once around, starting at the lamp: bright, nothing, dark on the far side, nothing, bright.
        val LitColors =
            listOf(0.66f, 0.46f, 0f).map { Color.White.copy(alpha = it) } +
                listOf(0f, 0.7f, 1f, 0.7f, 0f).map { Color.Black.copy(alpha = it) } +
                listOf(0f, 0.46f, 0.66f).map { Color.White.copy(alpha = it) }
        val LitStops = listOf(0f, 0.125f, 0.25f, 0.25f, 0.375f, 0.5f, 0.625f, 0.75f, 0.75f, 0.875f, 1f)
    }
}
