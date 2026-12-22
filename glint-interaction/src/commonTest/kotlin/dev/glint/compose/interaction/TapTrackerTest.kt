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

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TapTrackerTest {
    private val taps = TapTracker()

    @Test
    fun aShortTouchIsATap() {
        taps.down(1, 10f, 10f, time = 0)
        moves(1, 13f, 12f)
        assertTrue(leaves(1, time = 90))
        assertFalse(leaves(1, time = 95), "one touch counted twice")
    }

    @Test
    fun aLongPressIsNot() {
        taps.down(1, 10f, 10f, time = 0)
        assertFalse(leaves(1, time = 500))
    }

    @Test
    fun aDragIsNot() {
        taps.down(1, 10f, 10f, time = 0)
        moves(1, 40f, 10f)
        moves(1, 10f, 10f)
        assertFalse(leaves(1, time = 90), "came back to where it started, but it was a drag")
    }

    /** A list that scrolls says so by consuming the movement, however small it was. */
    @Test
    fun aScrollIsNot() {
        taps.down(1, 10f, 10f, time = 0)
        moves(1, 11f, 10f, isUsed = true)
        assertFalse(leaves(1, time = 90))
    }

    @Test
    fun twoFingersDoNotDisturbEachOther() {
        taps.down(1, 10f, 10f, time = 0)
        taps.down(2, 90f, 10f, time = 20)
        moves(1, 60f, 10f)
        assertTrue(leaves(2, time = 80))
        assertFalse(leaves(1, time = 90))
    }

    @Test
    fun aFingerItNeverSawIsNoTap() {
        assertFalse(leaves(7, time = 10))
        moves(7, 0f, 0f)
        taps.down(1, 0f, 0f, time = 0)
        taps.forgetAll()
        assertFalse(leaves(1, time = 10))
    }

    @Test
    fun moreFingersThanAnyoneHasAreIgnored() {
        for (id in 0L until 14L) taps.down(id, 0f, 0f, time = 0)
        assertTrue(leaves(9, time = 10))
        assertFalse(leaves(13, time = 10))
        for (id in 0L until 9L) assertTrue(leaves(id, time = 10))
    }

    private fun moves(
        id: Long,
        x: Float,
        y: Float,
        isUsed: Boolean = false,
    ) = taps.move(id, x, y, isUsed, slop = 18f)

    private fun leaves(id: Long, time: Long) = taps.up(id, time, longPress = 400)
}
