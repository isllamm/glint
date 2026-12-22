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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import dev.glint.checks.Page
import dev.glint.checks.checkLoopingEffect
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.seconds

/** Runs real shaders and looks at the pixels. */
class ShaderModifiersPixelTest {
    private val grey = SolidColor(Color.Gray)
    private val square = Modifier.size(100.dp)

    /** Red shows `phase`, green shows how far right we are, blue is always on. */
    private val clock =
        ShaderSource(
            """
            uniform float2 size;
            uniform float phase;
            half4 main(float2 xy) { return half4(phase, xy.x / size.x, 1, 1); }
            """,
        )

    private val moveRight =
        ShaderSource(
            """
            uniform shader content;
            uniform float shift;
            half4 main(float2 xy) { return content.eval(xy - float2(shift, 0)); }
            """,
        )

    private fun Page.colorAt(x: Float, y: Float): Color {
        val left = bounds.left + x * Page.Scale
        val top = bounds.top + y * Page.Scale
        return frames(count = 1).last().colorAt(left.roundToInt(), top.roundToInt())
    }

    @Test
    fun backgroundKeepsEveryPromiseOfAnEffect() =
        // A still shader looks the same whether motion is reduced or the effect is off.
        checkLoopingEffect(usesShaders = false, visibleWhenStill = false) { enabled ->
            Box(square.shaderBackground(clock, grey, period = 2.seconds, enabled = enabled))
        }

    @Test
    fun effectKeepsEveryPromiseOfAnEffect() {
        val wave =
            ShaderSource(
                """
                uniform shader content;
                uniform float phase;
                half4 main(float2 xy) { return content.eval(xy + float2(10 * sin(phase * 6.2832), 0)); }
                """,
            )
        checkLoopingEffect(bleed = 8.dp, visibleWhenStill = false) { enabled ->
            Box(square.shaderEffect(wave, bleed = 8.dp, period = 2.seconds, enabled = enabled).background(Color.Red))
        }
    }

    @Test
    fun fillsInTheSize() {
        Page { Box(square.shaderBackground(clock, grey)) }.use { page ->
            assertEquals(0f, page.colorAt(1f, 50f).green, absoluteTolerance = 0.03f)
            assertEquals(0.5f, page.colorAt(50f, 50f).green, absoluteTolerance = 0.03f)
            assertEquals(1f, page.colorAt(99f, 50f).green, absoluteTolerance = 0.03f)
        }
    }

    @Test
    fun aShaderWithoutTimeAsksForNoFrames() {
        val still = ShaderSource("half4 main(float2 xy) { return half4(0, 1, 0, 1); }")
        Page { Box(square.shaderBackground(still, grey)) }.use { page ->
            assertEquals(Color.Green, page.colorAt(50f, 50f))
            assertFalse(page.wantsFrames)
        }
    }

    @Test
    fun withoutShadersTheFallbackIsDrawnAndNothingRuns() {
        Page(shaders = false) { Box(square.shaderBackground(clock, SolidColor(Color.Red))) }.use { page ->
            assertEquals(Color.Red, page.colorAt(50f, 50f))
            assertFalse(page.wantsFrames)
        }
        Page(shaders = false) {
            Box(square.shaderEffect(moveRight) { this["shift"] = 40f }.background(Color.Red))
        }.use { page -> assertEquals(Color.Red, page.colorAt(2f, 50f)) }
    }

    @Test
    fun contentMayMoveIntoTheBleedAndNoFurther() {
        val moved = square.shaderEffect(moveRight, bleed = 10.dp) { this["shift"] = 30f * Page.Scale }
        Page { Box(moved.background(Color.Red)) }.use { page ->
            assertEquals(Color.Black, page.colorAt(20f, 50f))
            assertEquals(Color.Red, page.colorAt(40f, 50f))
            assertEquals(Color.Red, page.colorAt(108f, 50f))
            assertEquals(Color.Black, page.colorAt(112f, 50f))
        }
    }

    @Test
    fun changingAnInputRedrawsWithoutRecomposing() {
        var shift by mutableFloatStateOf(0f)
        Page { Box(square.shaderEffect(moveRight) { this["shift"] = shift }.background(Color.Red)) }.use { page ->
            assertEquals(Color.Red, page.colorAt(10f, 50f))
            val composed = page.compositions
            shift = 40f
            assertEquals(Color.Black, page.colorAt(10f, 50f))
            assertEquals(composed, page.compositions)
        }
    }

    @Test
    fun aNewShaderReplacesTheOldOne() {
        fun plain(color: String) = ShaderSource("half4 main(float2 xy) { return half4($color, 1); }")
        val red = plain("1, 0, 0")
        val green = plain("0, 1, 0")
        var source by mutableStateOf(red)
        Page { Box(square.shaderBackground(source, grey)) }.use { page ->
            assertEquals(Color.Red, page.colorAt(50f, 50f))
            source = green
            assertEquals(Color.Green, page.colorAt(50f, 50f))
        }
    }

    /** iOS ignores a wrong name and Android throws. Both have to say the same helpful thing. */
    @Test
    fun aMisspelledInputIsReportedByName() {
        val problem =
            assertFailsWith<IllegalArgumentException> {
                Page { Box(square.shaderEffect(moveRight) { this["shfit"] = 1f }) }.close()
            }
        assertContains(problem.message.orEmpty(), "was \"shfit\"")
        assertContains(problem.message.orEmpty().substringAfter("Declared:"), "shift")
    }

    @Test
    fun colorsAndListsArriveInTheRightOrder() {
        val source =
            ShaderSource(
                """
                uniform float4 tint;
                uniform float2 points[2];
                uniform float3 three;
                half4 main(float2 xy) {
                    if (xy.x < points[1].x) return half4(tint);
                    return half4(three, 1);
                }
                """,
            )
        Page {
            Box(
                square.shaderBackground(source, grey) {
                    this["tint"] = Color.Yellow
                    this["points"] = floatArrayOf(0f, 0f, 100f, 0f)
                    set("three", 0f, 1f, 1f)
                },
            )
        }.use { page ->
            assertEquals(Color.Yellow, page.colorAt(20f, 50f))
            assertEquals(Color.Cyan, page.colorAt(80f, 50f))
        }
    }
}
