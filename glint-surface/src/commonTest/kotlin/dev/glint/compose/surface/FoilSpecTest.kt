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

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class FoilSpecTest {
    @Test
    fun everyFieldCounts() {
        val spec = FoilSpec()
        assertEquals(spec, FoilSpec())
        assertEquals(spec.hashCode(), FoilSpec().hashCode())
        assertEquals(spec, spec.copy())
        val changed =
            listOf(
                spec.copy(pattern = FoilPattern.Prism),
                spec.copy(intensity = 0.1f),
                spec.copy(scale = 2f),
                spec.copy(glare = 0.1f),
            )
        for (other in changed) assertNotEquals(spec, other)
        assertEquals(changed.size, changed.toSet().size)
    }

    @Test
    fun badValuesAreReportedByName() {
        for (bad in listOf(-0.1f, 1.1f, Float.NaN)) {
            assertContains(rejected { FoilSpec(intensity = bad) }, "intensity")
            assertContains(rejected { FoilSpec(glare = bad) }, "glare")
        }
        for (bad in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertContains(rejected { FoilSpec(scale = bad) }, "scale")
        }
    }

    @Test
    fun aBrokenSensorMeansNoLight() {
        for (bad in listOf(Offset.Unspecified, Offset(Float.NaN, 0f), Offset(0f, Float.POSITIVE_INFINITY))) {
            assertEquals(Offset.Zero, insideTheCard(bad))
        }
        assertEquals(Offset(1f, -1f), insideTheCard(Offset(7f, -7f)))
    }

    @Test
    fun aHeldCardHasItsLightRightUnderTheFinger() {
        assertEquals(Offset(0.3f, 0.2f), lightPosition(Offset(0.3f, 0.2f), awake = 1f))
    }

    /** A phone lying flat passes the middle all the time. The light must not jump there. */
    @Test
    fun theLightNeverJumps() {
        var before = Offset.Unspecified
        for (step in -200..200) {
            val asked = Offset(step / 200f, 0f)
            val at = lightPosition(asked, awakeAt(asked))
            if (step > -200) {
                val moved = (at - before).getDistance()
                assertTrue(moved < 0.02f && at.x >= before.x, "moved by $moved at ${asked.x}")
            }
            before = at
        }
        assertTrue(abs(before.x - 1f) < 0.001f)
    }

    private fun rejected(block: () -> Unit): String =
        assertFailsWith<IllegalArgumentException> { block() }.message.orEmpty()
}
