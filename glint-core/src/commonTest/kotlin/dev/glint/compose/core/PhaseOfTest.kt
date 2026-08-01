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
package dev.glint.compose.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class PhaseOfTest {
    private val period = 1000.milliseconds

    @Test
    fun phaseIsZeroAtCycleStart() {
        assertEquals(0f, phaseOf(0L, period))
    }

    @Test
    fun phaseIsHalfwayAtHalfPeriod() {
        assertEquals(0.5f, phaseOf(500_000_000L, period), absoluteTolerance = 1e-5f)
    }

    @Test
    fun phaseWrapsAtPeriodBoundary() {
        assertEquals(phaseOf(0L, period), phaseOf(1_000_000_000L, period))
    }

    @Test
    fun phaseStaysInRangeForNegativeTimestamps() {
        // Frame clocks are monotonic but not guaranteed to start at zero, and on
        // some hosts the first value can precede our reference point.
        val phase = phaseOf(-250_000_000L, period)
        assertTrue(phase in 0f..1f, "phase was $phase")
    }

    @Test
    fun phaseOffsetStaggersWithoutLeavingRange() {
        repeat(20) { i ->
            val phase = phaseOf(i * 137_000_000L, period, phaseOffset = 0.75f)
            assertTrue(phase in 0f..1f, "phase was $phase")
        }
    }

    @Test
    fun zeroPeriodDoesNotDivideByZero() {
        assertEquals(0f, phaseOf(123L, kotlin.time.Duration.ZERO))
    }

    /**
     * The reason phase is *derived* from absolute time rather than accumulated
     * (DESIGN §5.2 point 3). An accumulating implementation drifts; this must not,
     * even after simulating hours of frames.
     */
    @Test
    fun phaseDoesNotDriftOverManyCycles() {
        val p = 1.seconds
        val oneHourOfFrames = 60L * 60L * 1_000_000_000L
        assertEquals(
            phaseOf(0L, p),
            phaseOf(oneHourOfFrames, p),
            absoluteTolerance = 1e-4f,
        )
    }
}
