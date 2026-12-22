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
package dev.glint.compose.interaction

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class ShakeSpecTest {
    @Test
    fun everySettingCounts() {
        val spec = ShakeSpec()
        assertEquals(spec, spec.copy())
        assertEquals(spec.hashCode(), spec.copy().hashCode())
        val others = listOf(spec.copy(distance = 3.dp), spec.copy(cycles = 3f), spec.copy(duration = 3.seconds))
        for (other in others) assertNotEquals(spec, other)
        assertEquals(others.size, others.toSet().size)
    }

    @Test
    fun mistakesNameTheSetting() {
        for (size in listOf((-1).dp, Dp.Unspecified, Dp.Infinity)) rejects("distance") { ShakeSpec(distance = size) }
        for (cycles in listOf(
            0f,
            -1f,
            Float.NaN,
            Float.POSITIVE_INFINITY,
        )) {
            rejects("cycles") { ShakeSpec(cycles = cycles) }
        }
        for (time in listOf(Duration.ZERO, Duration.INFINITE)) rejects("duration") { ShakeSpec(duration = time) }
    }

    @Test
    fun aShakeStartsAndEndsWhereTheElementBelongs() {
        for (cycles in listOf(0.2f, 1f, 2.5f, 4f, 9f)) {
            assertEquals(0f, shakeAt(0f, cycles))
            assertEquals(0f, shakeAt(1f, cycles))
            assertTrue(abs(shakeAt(0.999f, cycles)) < 0.02f, "jumps at the end with $cycles cycles")
        }
    }

    @Test
    fun theFirstSwingGoesAllTheWayAndEveryNextOneIsSmaller() {
        for (cycles in listOf(1f, 2.5f, 4f, 9f)) {
            // One value per half swing: the furthest it gets on that side.
            val peaks =
                (0..4000)
                    .groupBy { (it / 4000f * cycles * 2f).toInt() }
                    .map { (_, steps) -> steps.maxOf { abs(shakeAt(it / 4000f, cycles)) } }
            assertEquals(1f, peaks.first(), absoluteTolerance = 0.001f)
            assertEquals(peaks.sortedDescending(), peaks, "grows again with $cycles cycles")
        }
    }

    private fun rejects(name: String, block: () -> Unit) {
        val message = assertFailsWith<IllegalArgumentException> { block() }.message.orEmpty()
        assertTrue(message.startsWith(name), "\"$message\" does not start with $name")
    }
}
