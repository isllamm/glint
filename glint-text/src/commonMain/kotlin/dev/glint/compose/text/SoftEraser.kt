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
package dev.glint.compose.text

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Holds back ink that should not be fully visible yet, on a layer that already has the text.
 *
 * Ink has an age: 0 when it starts to appear and 1 when it is completely there. Between the first
 * and the last letter of a stretch the age changes evenly, so the text develops along the line
 * like a wave and not in blocks. In joined Arabic a block would show as a step in the stroke.
 */
internal class SoftEraser {
    /** The height of the line to work on. Set both before [erase]. */
    var top = 0f
    var bottom = 0f

    // No smooth edges: two neighbors would each cover half of the pixels they share, and a thin
    // line of ink would shine through between them.
    private val even =
        Paint().apply {
            blendMode = BlendMode.DstOut
            isAntiAlias = false
        }

    /** One gradient over the ages from 0 to 1. The canvas is stretched to fit it to the text. */
    private val wave =
        Paint().apply {
            blendMode = BlendMode.DstOut
            isAntiAlias = false
            val ages = List(Steps + 1) { it / Steps.toFloat() }
            shader =
                LinearGradientShader(
                    from = Offset.Zero,
                    to = Offset(1f, 0f),
                    colors = ages.map { Color.Black.copy(alpha = 1f - easeOut(it)) },
                    colorStops = ages,
                )
        }

    /**
     * @param start where reading begins. Larger than [end] when it goes from right to left.
     * @param startAge the age at [start], and [endAge] the one at [end].
     * @param before how much further to go at the start, for ink that hangs out, and [after] at the end.
     */
    fun erase(
        canvas: Canvas,
        start: Float,
        end: Float,
        startAge: Float,
        endAge: Float,
        before: Float = 0f,
        after: Float = 0f,
    ) {
        if (start == end || min(startAge, endAge) >= 1f) return
        val forward = if (end > start) 1f else -1f
        val from = start - forward * before
        val to = end + forward * after
        val change = endAge - startAge
        if (max(startAge, endAge) <= 0f || abs(change) < 0.01f) {
            even.alpha = 1f - easeOut(startAge.coerceIn(0f, 1f))
            canvas.drawRect(min(from, to), top, max(from, to), bottom, even)
            return
        }
        val stretch = (end - start) / change
        val zero = start - startAge * stretch
        val fromAge = (from - zero) / stretch
        val toAge = (to - zero) / stretch
        canvas.save()
        canvas.translate(zero, 0f)
        canvas.scale(stretch, 1f)
        canvas.drawRect(min(fromAge, toAge), top, max(fromAge, toAge), bottom, wave)
        canvas.restore()
    }

    private companion object {
        const val Steps = 8
    }
}

/** Quick to be readable, slow to finish, which the eye takes for softness. */
internal fun easeOut(part: Float): Float = 1f - (1f - part) * (1f - part)

/** From 0 to 1 with a soft start and a soft end. */
internal fun smoothStep(part: Float): Float {
    val within = part.coerceIn(0f, 1f)
    return within * within * (3f - 2f * within)
}
