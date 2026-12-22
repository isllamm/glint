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
package dev.glint.compose.sensors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LeanFilterTest {
    private val filter = LeanFilter(range = 25f, recenter = 6f)

    /** Turns the phone for [seconds], one reading every 20 milliseconds like a real sensor. */
    private fun turn(
        speedX: Float,
        speedY: Float,
        seconds: Float,
    ): Int = (1..(seconds / Step).toInt()).count { filter.turn(speedX, speedY, Step) }

    @Test
    fun theCardKeepsFacingThePerson() {
        // Around the vertical axis: the right edge of the phone moves away, so the card brings its
        // right edge closer, which `TiltState` calls -1.
        turn(speedX = 0f, speedY = 1f, seconds = 0.3f)
        assertTrue(filter.x < -0.5f, "x was ${filter.x}")
        assertEquals(0f, filter.y)

        filter.reset()
        // Around the horizontal axis: the top edge of the phone comes closer, so the card's top moves away.
        turn(speedX = 1f, speedY = 0f, seconds = 0.3f)
        assertTrue(filter.y < -0.5f, "y was ${filter.y}")
        assertEquals(0f, filter.x)
    }

    @Test
    fun neverLeansFurtherThanAllTheWay() {
        turn(speedX = -20f, speedY = 20f, seconds = 3f)
        assertTrue(filter.x in -1f..-0.9f, "x was ${filter.x}")
        assertTrue(filter.y in 0.9f..1f, "y was ${filter.y}")
    }

    @Test
    fun answersAtOnceWhenThePhoneTurnsBack() {
        turn(speedX = 0f, speedY = 20f, seconds = 3f)
        val furthest = filter.x
        turn(speedX = 0f, speedY = -1f, seconds = 0.1f)
        assertTrue(filter.x > furthest + 0.15f, "went from $furthest to ${filter.x}")
    }

    @Test
    fun comesToRestExactlyInTheMiddle() {
        turn(speedX = 1f, speedY = 1f, seconds = 0.4f)
        turn(speedX = 0f, speedY = 0f, seconds = 15f)
        assertEquals(0f, filter.x)
        assertEquals(0f, filter.y)
        assertEquals(0, turn(speedX = 0f, speedY = 0f, seconds = 1f), "should be silent once at rest")
    }

    @Test
    fun aPhoneOnATableChangesNothing() {
        assertEquals(0, turn(speedX = 0.015f, speedY = -0.015f, seconds = 60f))
    }

    @Test
    fun aLongPauseDoesNotThrowTheCard() {
        filter.turn(speedX = 0f, speedY = 2f, seconds = 90f)
        assertTrue(filter.x > -0.6f, "x was ${filter.x}")
    }

    @Test
    fun brokenReadingsAreIgnored() {
        assertFalse(filter.turn(Float.NaN, Float.POSITIVE_INFINITY, Step))
        assertFalse(filter.turn(1f, 1f, seconds = 0f))
        assertFalse(filter.turn(1f, 1f, seconds = -1f))
        assertFalse(filter.turn(1f, 1f, seconds = Float.NaN))
        assertEquals(0f, filter.x)
        assertEquals(0f, filter.y)
    }

    private companion object {
        const val Step = 0.02f
    }
}
