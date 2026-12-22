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

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class ShaderSourceTest {
    private val plain = ShaderSource("half4 main(float2 xy) { return half4(1); }")
    private val filter = ShaderSource("uniform shader content; half4 main(float2 xy) { return content.eval(xy); }")
    private val black = SolidColor(Color.Black)

    @Test
    fun findsEveryUniform() {
        val source =
            ShaderSource(
                """
                uniform shader content;
                uniform float2 size;
                uniform   half4   tint;
                uniform float2 points[8];
                float uniformity(float x) { return x; }
                half4 main(float2 xy) { return content.eval(xy) * tint; }
                """,
            )
        assertEquals(setOf("content", "size", "tint", "points"), source.uniformNames)
        assertEquals(emptySet(), plain.uniformNames)
    }

    @Test
    fun androidMayGetItsOwnText() {
        val other = ShaderSource(sksl = plain.sksl, agsl = "half4 main(float2 xy) { return half4(0); }")
        assertEquals(plain.sksl, plain.agsl)
        assertNotEquals(plain, other)
        assertEquals(plain, ShaderSource(plain.sksl))
        assertEquals(plain.hashCode(), ShaderSource(plain.sksl).hashCode())
    }

    @Test
    fun mistakesAreReportedByNameWhereTheyAreMade() {
        assertContains(rejected { ShaderSource("  ") }, "sksl")
        assertContains(rejected { ShaderSource(plain.sksl, agsl = "") }, "agsl")
        assertContains(rejected { Modifier.shaderEffect(plain) }, "uniform shader content;")
        assertContains(rejected { Modifier.shaderEffect(filter, bleed = (-1).dp) }, "bleed")
        assertContains(rejected { Modifier.shaderEffect(filter, period = Duration.ZERO) }, "period")
        assertContains(rejected { Modifier.shaderBackground(plain, black, period = (-1).seconds) }, "period")
    }

    @Test
    fun theSameSettingsMakeEqualModifiers() {
        assertEquals(Modifier.shaderBackground(plain, black), Modifier.shaderBackground(plain, black))
        assertEquals(Modifier.shaderEffect(filter), Modifier.shaderEffect(filter))
        assertNotEquals(Modifier.shaderEffect(filter), Modifier.shaderEffect(filter, bleed = 4.dp))
        assertNotEquals(
            Modifier.shaderBackground(plain, black),
            Modifier.shaderBackground(plain, SolidColor(Color.Red)),
        )
    }

    private fun rejected(block: () -> Unit): String =
        assertFailsWith<IllegalArgumentException> {
            block()
        }.message.orEmpty()
}
