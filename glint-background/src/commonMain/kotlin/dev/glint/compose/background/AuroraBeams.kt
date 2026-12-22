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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.abs
import kotlin.math.max

/**
 * The curtains of the aurora without a shader.
 *
 * Every point of a curtain gets one soft beam: tall above the edge and short below it, tilted along
 * the line so that neighbours melt into one veil. The gradient is built once and only moved.
 */
internal class AuroraBeams {
    private val paint = Paint()
    private var colors: List<Color> = emptyList()

    fun draw(
        scope: DrawScope,
        curtains: Curtains,
        wanted: List<Color>,
        strength: Float,
    ) {
        if (wanted != colors) {
            colors = wanted
            // The colors start a little above the edge, or the first one would be hidden in the glow.
            paint.shader = softLight(falloff = 3.6f) { at -> wanted.along((at - 0.1f) * 1.25f) }
        }
        scope.clipRect {
            var first = 0
            for (index in Curtains.Lines.indices) {
                val points = Curtains.Lines[index].points
                for (i in first until first + points) {
                    drawBeam(curtains, i, max(i - 1, first), minOf(i + 1, first + points - 1), strength * (points - 1))
                }
                first += points
            }
        }
    }

    private fun DrawScope.drawBeam(
        curtains: Curtains,
        point: Int,
        before: Int,
        after: Int,
        strength: Float,
    ) {
        val path = curtains.path
        val ray = curtains.rays[point * 4]
        val alpha = strength * path[point * 4 + 3] * (0.30f + 0.62f * ray)
        if (alpha < 0.004f) return
        paint.alpha = alpha.coerceAtMost(1f)

        val x = path[point * 4]
        val height = path[point * 4 + 2]
        val gap = max(abs(x - path[before * 4]), abs(path[after * 4] - x))
        val width = size.width * max(1.7f * gap, 0.042f + 0.049f * height)
        val run = path[after * 4] - path[before * 4]
        val rise = path[after * 4 + 1] - path[before * 4 + 1]
        // Where the line turns around it has no direction, so the tilt fades out there.
        val lean = (rise * run / (run * run + 0.004f)).coerceIn(-1.6f, 1.6f) * size.height / size.width
        val at = Offset(x * size.width, path[point * 4 + 1] * size.height)
        val slant = (x - 0.5f) * 0.17f

        with(drawContext.canvas) {
            val tall = Size(width, size.height * height * (0.75f + 1.3f * ray))
            drawSoftLight(paint, at, tall, lean, slant, Half.Above)
            drawSoftLight(paint, at, Size(width, size.height * 0.045f), lean, slant, Half.Below)
        }
    }
}
