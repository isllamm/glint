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
package dev.glint.compose.surface

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The foil for devices without shaders.
 *
 * Everything that costs time is built once per size: gradients, flakes and facets. When the light
 * moves, only a matrix and a few opacities change. The picture shapes the foil through three blend
 * modes: `Darken` tints light parts, `Overlay` colors what is in between, and a little `Screen` puts a
 * faint coat on dark parts.
 */
internal class GradientFoil {
    private val layer = Paint()
    private val mask = Paint().apply { blendMode = BlendMode.DstIn }
    private val place = Matrix()
    private var bounds = Rect.Zero
    private var unit = 0f

    /** Rings in the colors of light, with the light itself in the middle. */
    private var rings: ShaderBrush? = null
    private var streaks: ShaderBrush? = null
    private var glare: ShaderBrush? = null
    private var shade: ShaderBrush? = null
    private var flakes: Flakes? = null
    private var facets: Facets? = null

    fun ContentDrawScope.draw(
        spec: FoilSpec,
        light: Offset,
        awake: Float,
    ) {
        prepare(size, spec.scale * 1.dp.toPx())
        val power = spec.intensity * (0.62f + 0.38f * awake)
        val canvas = drawContext.canvas
        canvas.saveLayer(bounds, layer)
        drawContent()
        when (spec.pattern) {
            FoilPattern.Rainbow -> bands(light, power)
            FoilPattern.Glitter -> sparkle(light, power)
            FoilPattern.Prism -> crystal(light, power)
        }
        shine(light, spec.glare, awake)
        // The colors above were painted over the whole rectangle. Keep them only where there is a picture.
        canvas.saveLayer(bounds, mask)
        drawContent()
        canvas.restore()
        canvas.restore()
    }

    private fun prepare(size: Size, wantedUnit: Float) {
        if (bounds.size == size && unit == wantedUnit) return
        bounds = size.toRect()
        unit = wantedUnit
        rings = null
        streaks = null
        glare = null
        shade = null
        flakes = null
        facets = null
    }

    private fun DrawScope.bands(light: Offset, power: Float) {
        val colors = ringsAt(light)
        drawRect(colors, alpha = 0.30f * power, blendMode = BlendMode.Darken)
        drawRect(colors, alpha = 0.85f * power, blendMode = BlendMode.Overlay)
        drawRect(colors, alpha = 0.17f * power, blendMode = BlendMode.Screen)
        val brushed = streaks ?: streaks().also { streaks = it }
        drawRect(brushed, alpha = 0.75f * power, blendMode = BlendMode.Overlay)
    }

    private fun DrawScope.sparkle(light: Offset, power: Float) {
        val colors = ringsAt(light)
        drawRect(colors, alpha = 0.22f * power, blendMode = BlendMode.Darken)
        drawRect(colors, alpha = 0.50f * power, blendMode = BlendMode.Overlay)
        drawRect(colors, alpha = 0.08f * power, blendMode = BlendMode.Screen)
        (flakes ?: Flakes(size, unit).also { flakes = it }).draw(drawContext.canvas, light, power)
    }

    private fun DrawScope.crystal(light: Offset, power: Float) {
        (facets ?: Facets(size, unit).also { facets = it }).draw(this, light, power)
    }

    private fun DrawScope.shine(
        light: Offset,
        strength: Float,
        awake: Float,
    ) {
        val reach = 0.62f * size.minDimension
        val spot = glare ?: fade(reach, Color.White).also { glare = it }
        val edge = shade ?: fade(1.5f * size.maxDimension, Color.Transparent, Color.Black).also { shade = it }
        moveTo(light)
        edge.transform = place
        drawRect(edge, alpha = 0.12f * strength * awake)
        spot.transform = place
        drawRect(spot, alpha = strength * (0.16f + 0.26f * awake), blendMode = BlendMode.Screen)
    }

    private fun DrawScope.moveTo(light: Offset) {
        place.reset()
        place.translate(size.width * (0.5f + 0.5f * light.x), size.height * (0.5f + 0.5f * light.y))
    }

    private fun DrawScope.ringsAt(light: Offset): ShaderBrush {
        val brush = rings ?: rings(1.55f * size.maxDimension).also { rings = it }
        moveTo(light)
        // Stretched along the grooves, so they read as long bands and not as a target.
        place.rotateZ(GrooveDegrees)
        place.scale(1f, 2.1f)
        brush.transform = place
        return brush
    }

    private fun rings(reach: Float) =
        ShaderBrush(
            RadialGradientShader(
                center = Offset.Zero,
                radius = reach,
                colors =
                    listOf(Color.White, Color(0xFFB9A8FF)) + Spectrum + Spectrum + Spectrum.dropLast(1) +
                        Color(0xFF9E8CFF),
                tileMode = TileMode.Clamp,
            ),
        )

    /** Uneven light and dark lines, as if the foil had been brushed. */
    private fun streaks(): ShaderBrush {
        val random = Random(7)
        val colors =
            List(24) {
                val bright = random.nextFloat()
                if (bright > 0.5f) Color.White.copy(alpha = bright - 0.45f) else Color.Black.copy(alpha = 0.5f - bright)
            }
        val along = GrooveDegrees / 180f * PI.toFloat()
        val end = Offset(cos(along), sin(along)) * (17f * 24f * unit * 0.6f)
        return ShaderBrush(LinearGradientShader(Offset.Zero, end, colors, tileMode = TileMode.Mirror))
    }

    private fun fade(
        reach: Float,
        middle: Color,
        edge: Color = Color.Transparent,
    ): ShaderBrush {
        // Eased by hand. A straight fade has a visible rim.
        val stops = List(9) { it / 8f }
        val clear = middle == Color.Transparent
        val solid = if (clear) edge else middle
        val colors =
            stops.map {
                val eased = it * it * (3f - 2f * it)
                solid.copy(alpha = if (clear) eased else (1f - eased))
            }
        return ShaderBrush(RadialGradientShader(Offset.Zero, reach, colors, stops))
    }

    private companion object {
        /** The direction across the brushed grooves, the same as in the shader. */
        const val GrooveDegrees = 35f
    }
}

/** The colors white light splits into, from violet to red and back to violet. */
private val Spectrum =
    listOf(
        Color(0xFF6A4DFF),
        Color(0xFF2F8BFF),
        Color(0xFF22E0E6),
        Color(0xFF52F08C),
        Color(0xFFFFF066),
        Color(0xFFFF9A45),
        Color(0xFFFF4D88),
        Color(0xFFC65BFF),
    )

/** Tiny specks in groups. Each group waits for the light in one place of its own. */
private class Flakes(
    size: Size,
    unit: Float,
) {
    private val paint = Paint().apply { strokeCap = StrokeCap.Square }
    private val groups: List<FloatArray>
    private val flakeSize = 1.25f * unit

    init {
        val random = Random(11)
        // A larger card gets sparser flakes instead of more of them.
        val count = min(size.width * size.height / (13f * unit * unit), MaxFlakes).toInt()
        val points = List(Columns * Rows) { ArrayList<Float>() }
        repeat(count) {
            val x = random.nextFloat()
            val y = random.nextFloat()
            // Most flakes shine when the light is close, and a few when it is far away.
            val wantsX = x + (random.nextFloat() - 0.5f) * 0.9f
            val wantsY = y + (random.nextFloat() - 0.5f) * 0.9f
            val column = floor(wantsX * Columns).toInt().coerceIn(0, Columns - 1)
            val row = floor(wantsY * Rows).toInt().coerceIn(0, Rows - 1)
            points[row * Columns + column] += listOf(x * size.width, y * size.height)
        }
        groups = points.map { it.toFloatArray() }
    }

    fun draw(
        canvas: Canvas,
        light: Offset,
        power: Float,
    ) {
        for (i in groups.indices) {
            val awayX = (i % Columns + 0.5f) / Columns * 2f - 1f - light.x
            val awayY = (i / Columns + 0.5f) / Rows * 2f - 1f - light.y
            val flash = exp(-3.2f * (awayX * awayX + awayY * awayY))
            paint.color = Spectrum[i * 3 % Spectrum.size]
            paint.strokeWidth = flakeSize * (0.8f + 0.35f * flash)
            // Once for light parts of the picture and once for dark ones.
            paint.alpha = (power * (0.10f + 0.6f * flash)).coerceIn(0f, 1f)
            paint.blendMode = BlendMode.Darken
            canvas.drawRawPoints(PointMode.Points, groups[i], paint)
            paint.alpha = (power * (0.14f + 1.1f * flash)).coerceIn(0f, 1f)
            paint.blendMode = BlendMode.Screen
            canvas.drawRawPoints(PointMode.Points, groups[i], paint)
        }
    }

    private companion object {
        const val Columns = 6
        const val Rows = 5
        const val MaxFlakes = 3000f
    }
}

/** Triangles that share a few directions. All facets of one direction change color together. */
private class Facets(
    size: Size,
    unit: Float,
) {
    private val groups = List(Directions) { Path() }
    private val creases = Path()
    private val line = Stroke(0.8f * unit)

    init {
        val random = Random(5)
        // Never more than about 300 triangles, whatever the size of the card.
        val cell = max(44f * unit, sqrt(size.width * size.height / 150f))
        val columns = ceil(size.width / cell).toInt() + 1
        val rows = ceil(size.height / cell).toInt() + 1
        val points =
            List((columns + 1) * (rows + 1)) { i ->
                val x = i % (columns + 1) - 0.5f + (random.nextFloat() - 0.5f) * 0.75f
                val y = i / (columns + 1) - 0.5f + (random.nextFloat() - 0.5f) * 0.75f
                Offset(x * cell, y * cell)
            }

        fun facet(
            a: Offset,
            b: Offset,
            c: Offset,
        ) {
            for (path in listOf(groups[random.nextInt(Directions)], creases)) {
                path.moveTo(a.x, a.y)
                path.lineTo(b.x, b.y)
                path.lineTo(c.x, c.y)
                path.close()
            }
        }
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                val i = row * (columns + 1) + column
                val below = i + columns + 1
                if (random.nextBoolean()) {
                    facet(points[i], points[i + 1], points[below])
                    facet(points[i + 1], points[below + 1], points[below])
                } else {
                    facet(points[i], points[i + 1], points[below + 1])
                    facet(points[i], points[below + 1], points[below])
                }
            }
        }
    }

    fun draw(
        scope: DrawScope,
        light: Offset,
        power: Float,
    ) = with(scope) {
        for (i in 0 until Directions) {
            val turn = i * 2.4f
            val facing = light.x * cos(turn) + light.y * sin(turn)
            val color = spectrumAt(i / Directions.toFloat() + 0.45f * facing)
            val bright = 0.45f + 0.55f * exp(-2.2f * (facing - 0.7f) * (facing - 0.7f))
            drawPath(groups[i], color, alpha = 0.30f * power * bright, blendMode = BlendMode.Darken)
            drawPath(groups[i], color, alpha = 0.72f * power * bright, blendMode = BlendMode.Overlay)
            drawPath(groups[i], color, alpha = 0.20f * power * bright, blendMode = BlendMode.Screen)
        }
        drawPath(creases, Color.White, alpha = 0.16f * power, style = line, blendMode = BlendMode.Screen)
    }

    private fun spectrumAt(turn: Float): Color {
        val at = (turn - floor(turn)) * Spectrum.size
        val index = at.toInt().coerceAtMost(Spectrum.size - 1)
        return lerp(Spectrum[index], Spectrum[(index + 1) % Spectrum.size], at - index)
    }

    private companion object {
        const val Directions = 6
    }
}
