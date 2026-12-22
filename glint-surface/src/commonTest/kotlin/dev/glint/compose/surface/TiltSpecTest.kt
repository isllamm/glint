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

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class TiltSpecTest {
    @Test
    fun everyFieldCounts() {
        val spec = TiltSpec()
        assertEquals(spec, TiltSpec())
        assertEquals(spec.hashCode(), TiltSpec().hashCode())
        assertEquals(spec, spec.copy())
        val changed =
            listOf(spec.copy(maxAngle = 5f), spec.copy(perspective = 0.1f), spec.copy(liftedScale = 1.5f))
        for (other in changed) assertNotEquals(spec, other)
        assertEquals(changed.size, changed.toSet().size)
    }

    @Test
    fun badValuesAreReportedByName() {
        for (bad in listOf(-61f, 61f, Float.NaN)) assertContains(rejected { TiltSpec(maxAngle = bad) }, "maxAngle")
        for (bad in listOf(-0.1f, 1.1f, Float.NaN)) {
            assertContains(rejected { TiltSpec(perspective = bad) }, "perspective")
        }
        for (bad in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertContains(rejected { TiltSpec(liftedScale = bad) }, "liftedScale")
        }
    }

    @Test
    fun aSmallCardLooksAsDeepAsALargeOne() {
        // Twice the size, twice the distance: the angle at which the eye sees it stays the same.
        assertEquals(2f * cameraDistanceFor(0.5f, 300f), cameraDistanceFor(0.5f, 600f), absoluteTolerance = 0.001f)
        assertEquals(1f, cameraDistanceFor(1f, 72f), absoluteTolerance = 0.001f)
    }

    @Test
    fun noPerspectiveIsFarAwayButStillANumber() {
        val far = cameraDistanceFor(0f, 300f)
        assertEquals(true, far.isFinite() && far > 100f * cameraDistanceFor(1f, 300f))
    }

    private fun rejected(block: () -> Unit): String =
        assertFailsWith<IllegalArgumentException> { block() }.message.orEmpty()
}
