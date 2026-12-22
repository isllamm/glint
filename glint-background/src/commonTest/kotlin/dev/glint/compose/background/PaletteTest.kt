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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.lerp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaletteTest {
    private val blue = Color(0xFF2050FF)
    private val orange = Color(0xFFFF9020)

    private fun strengthOf(color: Color): Float {
        val lab = color.convert(ColorSpaces.Oklab)
        return hypot(lab.green, lab.blue)
    }

    private fun assertClose(expected: Color, actual: Color) {
        val gap =
            maxOf(
                abs(expected.red - actual.red),
                abs(expected.green - actual.green),
                abs(expected.blue - actual.blue),
            )
        assertTrue(gap < 0.012f, "expected $expected, was $actual")
    }

    @Test
    fun oppositeColorsDoNotMeetInGrey() {
        val plain = lerp(blue, orange, 0.5f)
        assertTrue(strengthOf(vividMix(blue, orange, 0.5f)) > 1.4f * strengthOf(plain))
    }

    @Test
    fun aVividMixStartsAndEndsAtTheRealColors() {
        assertClose(blue, vividMix(blue, orange, 0f))
        assertClose(orange, vividMix(blue, orange, 1f))
        // Lightness just above 1 is possible after rounding, and must not fail.
        assertClose(Color.White, vividMix(Color.White, Color.White, 0.5f))
    }

    @Test
    fun aCoverGivesTheColorItWasMadeFor() {
        for (step in 2..10) {
            val share = step / 10f
            val wanted = lerp(blue, orange, 0.5f * share)
            val cover = coverThat(blue, share, wanted)
            val shown =
                Color(
                    red = cover.red * share + blue.red * (1f - share),
                    green = cover.green * share + blue.green * (1f - share),
                    blue = cover.blue * share + blue.blue * (1f - share),
                )
            assertClose(wanted, shown)
        }
    }

    @Test
    fun aShortListRepeatsToFillTheShader() {
        val values = listOf(Color.White, Color.Black).toOklab(slots = 5)
        assertEquals(20, values.size)
        assertEquals(listOf(1f, 0f, 1f, 0f, 1f), List(5) { values[it * 4] }.map { if (it > 0.5f) 1f else 0f })
    }

    @Test
    fun softLightEndsAtExactlyZero() {
        assertEquals(1f, softness(0f, 3f))
        assertEquals(0f, softness(1f, 3f))
        assertTrue((1..20).all { softness(it / 20f, 3f) <= softness((it - 1) / 20f, 3f) })
    }

    /** Two colors that meet at the same place would leave part of the gradient empty. */
    @Test
    fun theColorsOfTheMeshNeverMeet() {
        val places = FloatArray(MeshGradientSpec.MaxColors * 2)
        for (step in 0 until 200) {
            placeColors(step / 200f, places)
            for (a in 0 until MeshGradientSpec.MaxColors) {
                for (b in 0 until a) {
                    val gap = hypot(places[a * 2] - places[b * 2], places[a * 2 + 1] - places[b * 2 + 1])
                    assertTrue(gap > 0.1f, "colors $a and $b meet at step $step, $gap apart")
                }
            }
        }
    }

    @Test
    fun theColorsReturnToWhereTheyStarted() {
        val start = FloatArray(12).also { placeColors(0f, it) }
        val end = FloatArray(12).also { placeColors(1f, it) }
        for (i in start.indices) assertEquals(start[i], end[i], absoluteTolerance = 0.0001f)
    }

    /** The arrays in the shader have a fixed length that Kotlin has to fill exactly. */
    @Test
    fun theShaderHasRoomForEveryColor() {
        assertTrue("palette[${MeshGradientSpec.MaxColors}]" in MeshGradientShader.sksl)
        assertTrue("spots[${MeshGradientSpec.MaxColors}]" in MeshGradientShader.sksl)
    }
}
