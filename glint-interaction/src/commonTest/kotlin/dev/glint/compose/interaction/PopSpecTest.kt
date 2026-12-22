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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class PopSpecTest {
    @Test
    fun everySettingCounts() {
        val spec = PopSpec()
        assertEquals(spec, spec.copy())
        assertEquals(spec.hashCode(), spec.copy().hashCode())
        val others =
            listOf(
                spec.copy(colors = listOf(Color.Red)),
                spec.copy(radius = 5.dp),
                spec.copy(count = 3),
                spec.copy(bounce = 0f),
                spec.copy(duration = 1.seconds),
            )
        for (other in others) assertNotEquals(spec, other)
        assertEquals(others.size, others.toSet().size)
    }

    @Test
    fun mistakesNameTheSetting() {
        rejects("colors") { PopSpec(colors = emptyList()) }
        for (radius in listOf((-1).dp, Dp.Unspecified, Dp.Infinity)) rejects("radius") { PopSpec(radius = radius) }
        for (count in listOf(-1, PopSpec.MaxCount + 1)) rejects("count") { PopSpec(count = count) }
        for (bounce in listOf(-0.1f, 1.1f, Float.NaN)) rejects("bounce") { PopSpec(bounce = bounce) }
        for (time in listOf(Duration.ZERO, Duration.INFINITE)) rejects("duration") { PopSpec(duration = time) }
    }

    @Test
    fun aPopEndsAtExactlyFullSize() {
        for (bounce in listOf(0f, 0.3f, 0.72f, 1f)) {
            for (from in listOf(1f, 0.4f, 1.3f)) {
                assertEquals(from, popScale(0f, from, 0.42f, bounce))
                assertEquals(1f, popScale(1f, from, 0.42f, bounce))
            }
        }
    }

    @Test
    fun aPopNeverJumps() {
        for (bounce in listOf(0f, 0.72f, 1f)) {
            var last = popScale(0f, 1.2f, 0.42f, bounce)
            for (step in 1..400) {
                val size = popScale(step / 400f, 1.2f, 0.42f, bounce)
                assertTrue(abs(size - last) < 0.06f, "jumps from $last to $size at $step with bounce $bounce")
                last = size
            }
        }
    }

    @Test
    fun bounceDecidesHowFarItOvershoots() {
        fun largest(bounce: Float) = (0..200).maxOf { popScale(it / 200f, 1f, 0.42f, bounce) }
        assertEquals(1f, largest(0f), absoluteTolerance = 0.01f)
        assertTrue(largest(0.72f) in 1.15f..1.3f, "the default grows to ${largest(0.72f)}")
        assertTrue(largest(1f) in largest(0.72f)..1.5f)
    }

    @Test
    fun dotsLeaveACircleInAllDirections() {
        for (step in 0 until 8) {
            val way = aroundPill(step / 8f, straight = 0f, round = 30f)
            assertEquals(0f, way.x, absoluteTolerance = 0.001f)
            assertEquals(step / 8f * 2f * PI.toFloat(), way.y, absoluteTolerance = 0.001f)
        }
    }

    /** Even steps around a wide button, without gaps where a straight edge meets a round end. */
    @Test
    fun dotsLeaveAPillInEvenSteps() {
        val straight = 50f
        val round = 20f

        fun point(turn: Float): Pair<Float, Float> {
            val way = aroundPill(turn, straight, round)
            return way.x + sin(way.y) * round to -cos(way.y) * round
        }
        val step = (4f * straight + 2f * PI.toFloat() * round) / 200f
        for (i in 0 until 200) {
            val (x0, y0) = point(i / 200f)
            val (x1, y1) = point((i + 1) / 200f)
            assertEquals(step, hypot(x1 - x0, y1 - y0), absoluteTolerance = 0.05f)
        }
    }

    private fun rejects(name: String, block: () -> Unit) {
        val message = assertFailsWith<IllegalArgumentException> { block() }.message.orEmpty()
        assertTrue(message.startsWith(name), "\"$message\" does not start with $name")
    }
}
