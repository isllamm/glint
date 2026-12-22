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
package dev.glint.compose.text

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NumberColumnTest {
    private val pace = Spring.paceFor(0.8f)
    private val column = NumberColumn(ColumnKey(ColumnKey.Kind.Digit, 0))

    /** Two digits that are both solid must never stand on top of each other. */
    @Test
    fun anArrivingDigitWaitsForItsSpace() {
        for (delay in listOf(0f, 0.2f)) {
            val column = NumberColumn(ColumnKey(ColumnKey.Kind.Digit, 3))
            column.startClosed()
            column.aim(newWheel = 3f, newRoom = 40f, open = true, delay = delay)
            var frames = 0
            while (column.step(Frame, pace)) {
                if (column.visibility > 0f) assertTrue(column.width >= 30f, "visible with ${column.width} of 40")
                frames++
            }
            assertTrue(frames > 10)
            assertEquals(40f, column.width)
            assertEquals(1f, column.visibility)
        }
    }

    @Test
    fun aLeavingDigitIsGoneBeforeItsSpace() {
        open(wheel = 3f)
        column.aim(newWheel = 3f, newRoom = 40f, open = false, delay = 0f)
        while (column.step(Frame, pace)) if (column.width < 30f) assertEquals(0f, column.visibility)
        assertTrue(column.isGone)
    }

    /** Numbers can come faster than a wheel turns, and each one asks it to wait for its turn. */
    @Test
    fun aNewNumberOnTheWayNeitherStopsNorJumps() {
        open(wheel = 0f)
        column.aim(newWheel = 5f, newRoom = 40f, open = true, delay = 0f)
        repeat(8) { column.step(Frame, pace) }
        val at = column.wheel.value
        val speed = column.wheel.speed
        column.aim(newWheel = 8f, newRoom = 40f, open = true, delay = 0.3f)
        column.step(Frame, pace)
        assertTrue(column.wheel.value > at, "it stopped")
        assertTrue(abs(column.wheel.value - at - speed * Frame) < 0.1f, "it jumped")
    }

    @Test
    fun isNeverMoreThanOneTurnBehind() {
        open(wheel = 4f)
        column.aim(newWheel = 304f, newRoom = 40f, open = true, delay = 0f)
        assertTrue(column.wheel.target - column.wheel.value <= 10.5f)
        assertEquals(4f, column.wheel.value.mod(10f), "a skipped turn can be seen")
    }

    @Test
    fun aSpringArrivesInTimeAndNeverGoesTooFar() {
        val spring = Spring(0f)
        spring.target = 1f
        repeat(50) {
            spring.step(Frame, pace, precision = 0f)
            assertTrue(spring.value <= 1f)
        }
        assertTrue(spring.value > 0.995f)
        while (spring.step(Frame, pace, precision = 0.002f)) Unit
        assertEquals(1f, spring.value)
        assertFalse(spring.step(Frame, pace, precision = 0.002f))
    }

    @Test
    fun aSpringLooksTheSameAtEveryFrameRate() {
        val slow = Spring(0f).apply { target = 1f }
        val fast = Spring(0f).apply { target = 1f }
        repeat(10) { slow.step(1 / 30f, pace, precision = 0f) }
        repeat(40) { fast.step(1 / 120f, pace, precision = 0f) }
        assertTrue(abs(slow.value - fast.value) < 0.001f)
    }

    private fun open(wheel: Float) {
        column.aim(newWheel = wheel, newRoom = 40f, open = true, delay = 0f)
        column.finish()
    }

    private companion object {
        const val Frame = 0.016f
    }
}
