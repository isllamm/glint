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

class MeshGradientSpecTest {
    private val base = MeshGradientSpec()

    @Test
    fun everyFieldCounts() =
        assertEveryFieldCounts(
            base = base,
            same = MeshGradientSpec(),
            changed =
                mapOf(
                    "colors" to base.copy(colors = listOf(Color.Red, Color.Blue)),
                    "warp" to base.copy(warp = 0.2f),
                    "grain" to base.copy(grain = 0.7f),
                    "period" to base.copy(period = 3.seconds),
                ),
        )

    @Test
    fun badValuesAreRejected() {
        assertRejects("colors") { MeshGradientSpec(colors = emptyList()) }
        assertRejects("colors") { MeshGradientSpec(colors = listOf(Color.Red)) }
        assertRejects("colors") { MeshGradientSpec(colors = List(MeshGradientSpec.MaxColors + 1) { Color.Red }) }
        assertRejects("colors") { MeshGradientSpec(colors = listOf(Color.Unspecified, Color.Red)) }
        for (value in BadFractions) {
            assertRejects("warp") { MeshGradientSpec(warp = value) }
            assertRejects("grain") { base.copy(grain = value) }
        }
        for (period in BadPeriods) assertRejects("period") { MeshGradientSpec(period = period) }
    }

    @Test
    fun edgeValuesAreAccepted() {
        MeshGradientSpec(warp = 0f, grain = 0f)
        MeshGradientSpec(warp = 1f, grain = 1f, colors = List(MeshGradientSpec.MaxColors) { Color.Red })
    }

    @Test
    fun copyKeepsTheRest() {
        val copy = MeshGradientDefaults.Ocean.copy(warp = 0.1f)
        assertEquals(MeshGradientDefaults.Ocean, copy.copy(warp = MeshGradientDefaults.Ocean.warp))
    }
}
