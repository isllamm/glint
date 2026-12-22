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
package dev.glint.compose.background

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The mesh gradient without a shader: one large soft light for each color, and a few folds.
 *
 * A fold is a curve with light above it and shade below it, which is enough for the eye to see cloth.
 */
internal class MeshGradientLights {
    private val lights = List(MeshGradientSpec.MaxColors) { Paint() }
    private val shine = Paint()
    private val shade = Paint()
    private val grain = GrainTile()
    private val heights = FloatArray(FoldPoints)
    private var colors: List<Color> = emptyList()

    fun draw(
        scope: DrawScope,
        spec: MeshGradientSpec,
        places: FloatArray,
        phase: Float,
        strength: Float,
    ) {
        if (spec.colors != colors) mix(spec.colors)
        scope.drawRect(colors.first())
        scope.clipRect {
            for (i in DrawOrder) if (i < colors.size) drawColor(i, places, phase, strength)
            if (spec.warp > 0f) for (fold in Folds) drawFold(fold, phase, spec.warp * strength)
            grain.draw(this, spec.grain * strength)
        }
    }

    private fun mix(wanted: List<Color>) {
        colors = wanted
        val base = wanted.first()
        for (i in 1 until wanted.size) lights[i].shader = lightOver(base, wanted[i])
        shine.shader = softLight(Color.White, falloff = 3f)
        shade.shader = softLight(lerp(Color(0xFF0A0620), base, 0.25f), falloff = 3f)
    }

    private fun DrawScope.drawColor(
        i: Int,
        places: FloatArray,
        phase: Float,
        strength: Float,
    ) {
        val paint = lights[i]
        paint.alpha = strength
        val center = Offset(size.width * (0.5f + places[i * 2]), size.height * (0.5f + places[i * 2 + 1]))
        // Tilting back and forth keeps the round light from looking like a spotlight.
        val tilt = 0.35f * sin(TAU * phase + i)
        drawContext.canvas.drawSoftLight(paint, center, Size(size.width * 0.80f, size.height * 0.95f), slant = tilt)
    }

    private fun DrawScope.drawFold(
        fold: Fold,
        phase: Float,
        strength: Float,
    ) {
        val t = TAU * phase
        val last = FoldPoints - 1
        for (i in 0..last) heights[i] = fold.heightAt(i / last.toFloat(), t)
        val step = (fold.toX - fold.fromX) / last
        val width = 1.6f * step * size.width
        for (i in 0..last) {
            val u = i / last.toFloat()
            val ends = smoothStep(0f, 0.2f, u) * smoothStep(0f, 0.2f, 1f - u)
            val alpha = strength * ends * (0.55f + 0.45f * sin(TAU * 1.1f * u - t + 3f * fold.seed))
            if (alpha < 0.02f) continue
            val before = max(i - 1, 0)
            val after = min(i + 1, last)
            val lean = (heights[after] - heights[before]) * size.height / ((after - before) * step * size.width)
            val at = Offset((fold.fromX + i * step) * size.width, heights[i] * size.height)
            shine.alpha = 0.20f * alpha
            shade.alpha = 0.22f * alpha
            with(drawContext.canvas) {
                drawSoftLight(shine, at, Size(width, 0.62f * fold.depth * size.height), lean, half = Half.Above)
                drawSoftLight(shade, at, Size(width, fold.depth * size.height), lean, half = Half.Below)
            }
        }
    }

    private companion object {
        const val FoldPoints = 14

        /** The first color is the ground. The second one goes on top, where it can be seen best. */
        val DrawOrder = intArrayOf(4, 3, 2, 1, 5)

        val Folds =
            arrayOf(
                Fold(fromX = -0.15f, fromY = 0.10f, toX = 1.15f, toY = 0.62f, bend = 0.13f, depth = 0.26f, seed = 0.3f),
                Fold(fromX = -0.15f, fromY = 0.52f, toX = 1.15f, toY = 1.02f, bend = 0.10f, depth = 0.22f, seed = 2.2f),
                Fold(fromX = 0.18f, fromY = -0.14f, toX = 1.15f, toY = 0.24f, bend = 0.07f, depth = 0.18f, seed = 4.1f),
            )
    }
}

/** One fold in the cloth, from edge to edge. Positions are parts of the element. */
private class Fold(
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val bend: Float,
    val depth: Float,
    val seed: Float,
) {
    fun heightAt(u: Float, t: Float): Float =
        fromY + (toY - fromY) * u +
            bend * sin(TAU * 0.85f * u + t + seed) +
            0.035f * sin(TAU * 1.9f * u - t + 2f * seed) +
            0.05f * sin(t + 1.7f * seed)
}

/**
 * A light that takes the short, colorful way from [color] to [base]. A plain fade to transparent
 * mixes in RGB, and blue over orange would turn grey on the way.
 */
private fun lightOver(base: Color, color: Color) =
    softLight(falloff = 2.2f) { at ->
        val share = softness(at, 2.2f)
        if (share < 0.02f) color else coverThat(base, share, vividMix(base, color, share))
    }

/** The color that gives [result] when it is laid over [base] with the opacity [share]. */
internal fun coverThat(
    base: Color,
    share: Float,
    result: Color,
): Color {
    fun channel(under: Float, wanted: Float) = ((wanted - (1f - share) * under) / share).coerceIn(0f, 1f)
    return Color(channel(base.red, result.red), channel(base.green, result.green), channel(base.blue, result.blue))
}

/** Film grain: a small picture of random dots, made once and repeated over the whole element. */
private class GrainTile {
    private var paint: Paint? = null

    fun draw(scope: DrawScope, amount: Float) {
        if (amount <= 0f) return
        val tile = paint ?: createPaint().also { paint = it }
        tile.alpha = 0.2f * amount
        with(scope) { drawContext.canvas.drawRect(0f, 0f, size.width, size.height, tile) }
    }

    private fun createPaint(): Paint {
        val image = ImageBitmap(Size, Size)
        val canvas = Canvas(image)
        val dot =
            Paint().apply {
                isAntiAlias = false
                strokeWidth = 1f
                strokeCap = StrokeCap.Square
            }
        val at = FloatArray(2)
        for (y in 0 until Size) {
            for (x in 0 until Size) {
                // Two random numbers give more small differences than large ones, like real film.
                val noise = randomAt(x, y) + randomAt(x + Size, y) - 1f
                dot.color = if (noise > 0f) Color.White.copy(alpha = noise) else Color.Black.copy(alpha = -noise)
                at[0] = x + 0.5f
                at[1] = y + 0.5f
                canvas.drawRawPoints(PointMode.Points, at, dot)
            }
        }
        return Paint().apply { shader = ImageShader(image, TileMode.Repeated, TileMode.Repeated) }
    }

    private companion object {
        const val Size = 96
    }
}
