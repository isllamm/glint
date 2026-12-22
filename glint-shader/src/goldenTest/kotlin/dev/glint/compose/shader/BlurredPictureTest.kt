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
package dev.glint.compose.shader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.compose.core.InternalGlintApi
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Android 11 and older have no blur, so there it is made by hand. It has to look like the real one. */
@OptIn(InternalGlintApi::class)
class BlurredPictureTest {
    /** 200 x 120 dp, black on the left half and white on the right one. */
    private fun blurred(radius: Float, canBlur: Boolean): Frame =
        Page {
            val context = LocalGraphicsContext.current
            val blur = remember { BlurredPicture(canBlur) }
            Canvas(Modifier.size(200.dp, 120.dp)) {
                val pixels = IntSize(size.width.roundToInt(), size.height.roundToInt())
                val layer =
                    blur.record(this, context, pixels, radius) {
                        drawRect(Color.White, Offset(size.width / 2f, 0f), Size(size.width / 2f, size.height))
                    }
                drawLayer(layer)
            }
        }.use { it.frames(count = 2).last() }

    /** Brightness along the middle row, from 0 to 1. The line between black and white is at 0. */
    private fun Frame.at(x: Int): Float = colorAt(width / 2 + x, height / 2).red

    @Test
    fun theLineStaysWhereItWas() {
        for (radius in listOf(2f, 4f, 9f, 16f, 40f, 64f)) {
            val frame = blurred(radius, canBlur = false)
            val line = (-60..60).minBy { abs(frame.at(it) - 0.5f) }
            assertTrue(abs(line) <= 3, "blurred by $radius, the line moved by $line pixels")
        }
    }

    @Test
    fun getsSofterTheMoreItIsBlurred() {
        val softness =
            listOf(0f, 3f, 8f, 20f, 48f).map { radius ->
                val frame = blurred(radius, canBlur = false)
                (-100..100).count { frame.at(it) in 0.1f..0.9f }
            }
        assertEquals(softness.sorted(), softness)
        assertEquals(softness.size, softness.toSet().size, "$softness")
    }

    @Test
    fun looksLikeTheBlurOfNewerPhones() {
        for (radius in listOf(8f, 16f, 32f)) {
            val byHand = blurred(radius, canBlur = false)
            val real = blurred(radius, canBlur = true)
            val difference = (-70..70).maxOf { abs(byHand.at(it) - real.at(it)) }
            assertTrue(difference < 0.2f, "blurred by $radius, it differs by $difference")
        }
    }
}
