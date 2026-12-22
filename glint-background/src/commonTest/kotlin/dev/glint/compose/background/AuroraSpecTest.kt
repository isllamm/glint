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
import kotlin.time.Duration.Companion.seconds

class AuroraSpecTest {
    private val base = AuroraSpec()

    @Test
    fun everyFieldCounts() =
        assertEveryFieldCounts(
            base = base,
            same = AuroraSpec(),
            changed =
                mapOf(
                    "colors" to base.copy(colors = listOf(Color.Red, Color.Blue)),
                    "background" to base.copy(background = Color.Transparent),
                    "intensity" to base.copy(intensity = 0.3f),
                    "softness" to base.copy(softness = 0.9f),
                    "period" to base.copy(period = 3.seconds),
                ),
        )

    @Test
    fun badValuesAreRejected() {
        assertRejects("colors") { AuroraSpec(colors = emptyList()) }
        assertRejects("colors") { AuroraSpec(colors = listOf(Color.Red)) }
        assertRejects("colors") { AuroraSpec(colors = List(AuroraSpec.MaxColors + 1) { Color.Red }) }
        assertRejects("colors") { AuroraSpec(colors = listOf(Color.Red, Color.Unspecified)) }
        assertRejects("background") { AuroraSpec(background = Color.Unspecified) }
        for (value in BadFractions) {
            assertRejects("intensity") { AuroraSpec(intensity = value) }
            assertRejects("softness") { base.copy(softness = value) }
        }
        for (period in BadPeriods) assertRejects("period") { AuroraSpec(period = period) }
    }

    @Test
    fun edgeValuesAreAccepted() {
        AuroraSpec(intensity = 0f, softness = 0f)
        AuroraSpec(intensity = 1f, softness = 1f)
        AuroraSpec(colors = List(AuroraSpec.MaxColors) { Color.Red }, background = Color.Transparent)
    }

    @Test
    fun copyKeepsTheRest() {
        val copy = AuroraDefaults.Sunset.copy(intensity = 0.4f)
        assertEquals(AuroraDefaults.Sunset, copy.copy(intensity = AuroraDefaults.Sunset.intensity))
    }
}
