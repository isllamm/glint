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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class LiquidGlassSpecTest {
    @Test
    fun everyFieldCounts() {
        val spec = LiquidGlassSpec()
        assertEquals(spec, LiquidGlassSpec())
        assertEquals(spec.hashCode(), LiquidGlassSpec().hashCode())
        assertEquals(spec, spec.copy())
        val changed =
            listOf(
                spec.copy(blur = 1.dp),
                spec.copy(rim = 1.dp),
                spec.copy(bend = 1.dp),
                spec.copy(fringe = 0.9f),
                spec.copy(zoom = 2f),
                spec.copy(shine = 0.1f),
                spec.copy(tint = Color.Red),
            )
        for (other in changed) assertNotEquals(spec, other)
        assertEquals(changed.size, changed.toSet().size)
    }

    @Test
    fun badValuesAreReportedByName() {
        for (bad in listOf((-1).dp, Dp.Unspecified, Dp.Infinity)) {
            assertContains(rejected { LiquidGlassSpec(blur = bad) }, "blur")
            assertContains(rejected { LiquidGlassSpec(rim = bad) }, "rim")
            assertContains(rejected { LiquidGlassSpec(bend = bad) }, "bend")
        }
        for (bad in listOf(-0.1f, 1.1f, Float.NaN)) {
            assertContains(rejected { LiquidGlassSpec(fringe = bad) }, "fringe")
            assertContains(rejected { LiquidGlassSpec(shine = bad) }, "shine")
        }
        for (bad in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertContains(rejected { LiquidGlassSpec(zoom = bad) }, "zoom")
        }
        assertContains(rejected { LiquidGlassSpec(tint = Color.Unspecified) }, "tint")
    }

    private fun rejected(block: () -> Unit): String =
        assertFailsWith<IllegalArgumentException> {
            block()
        }.message.orEmpty()
}
