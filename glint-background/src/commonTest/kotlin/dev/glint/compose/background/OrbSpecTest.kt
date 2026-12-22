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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class OrbSpecTest {
    private val base = OrbSpec()

    @Test
    fun everyFieldCounts() =
        assertEveryFieldCounts(
            base = base,
            same = OrbSpec(),
            changed =
                mapOf(
                    "colors" to base.copy(colors = listOf(Color.Red, Color.Blue)),
                    "glow" to base.copy(glow = 0.1f),
                    "period" to base.copy(period = 3.seconds),
                ),
        )

    @Test
    fun badValuesAreRejected() {
        assertRejects("colors") { OrbSpec(colors = emptyList()) }
        assertRejects("colors") { OrbSpec(colors = listOf(Color.Red)) }
        assertRejects("colors") { OrbSpec(colors = List(OrbSpec.MaxColors + 1) { Color.Red }) }
        assertRejects("colors") { OrbSpec(colors = listOf(Color.Red, Color.Unspecified)) }
        for (value in BadFractions) assertRejects("glow") { OrbSpec(glow = value) }
        for (period in BadPeriods) assertRejects("period") { base.copy(period = period) }
    }

    @Test
    fun edgeValuesAreAccepted() {
        OrbSpec(glow = 0f)
        OrbSpec(glow = 1f, colors = List(OrbSpec.MaxColors) { Color.Red })
    }

    @Test
    fun copyKeepsTheRest() {
        val copy = OrbDefaults.Mint.copy(glow = 0.1f)
        assertEquals(OrbDefaults.Mint, copy.copy(glow = OrbDefaults.Mint.glow))
    }

    /** The array in the shader has a fixed length that Kotlin has to fill exactly. */
    @Test
    fun theShaderHasRoomForEveryColor() = assertTrue("palette[${OrbSpec.MaxColors}]" in OrbShader.sksl)
}
