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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** People pass the raw level of a microphone, so this has to cope with everything one can send. */
class VoiceLevelTest {
    private fun VoiceLevel.hear(
        target: Float,
        seconds: Float,
        framesPerSecond: Int = 60,
    ) = repeat((seconds * framesPerSecond).toInt()) { follow(target, 1f / framesPerSecond) }

    @Test
    fun risesFastAndFallsSlowly() {
        val voice = VoiceLevel()
        voice.hear(1f, seconds = 0.15f)
        assertTrue(voice.value > 0.8f, "was only ${voice.value} after 150 ms of voice")
        voice.hear(0f, seconds = 0.15f)
        assertTrue(voice.value > 0.45f, "fell to ${voice.value} within one short pause")
    }

    @Test
    fun looksTheSameAtEveryFrameRate() {
        val slow = VoiceLevel()
        val fast = VoiceLevel()
        for (target in listOf(0.9f, 0.2f, 0.6f, 0f)) {
            slow.hear(target, seconds = 0.2f, framesPerSecond = 30)
            fast.hear(target, seconds = 0.2f, framesPerSecond = 120)
            assertEquals(slow.value, fast.value, absoluteTolerance = 0.005f)
        }
    }

    /** Without this, a tiny rest would change every loop of an orb that nobody talks to any more. */
    @Test
    fun comesToRestExactlyOnTheTarget() {
        val voice = VoiceLevel()
        voice.hear(0.7f, seconds = 1f)
        assertEquals(0.7f, voice.value)
        assertTrue(voice.isAt(0.7f))
        voice.hear(0f, seconds = 3f)
        assertEquals(0f, voice.value)
        assertFalse(voice.isAt(0.7f))
    }

    @Test
    fun badLevelsDoNoHarm() {
        val voice = VoiceLevel()
        voice.hear(Float.NaN, seconds = 1f)
        assertEquals(0f, voice.value)
        voice.hear(40f, seconds = 1f)
        assertEquals(1f, voice.value)
        voice.hear(Float.POSITIVE_INFINITY, seconds = 1f)
        assertEquals(1f, voice.value)
        voice.hear(-3f, seconds = 3f)
        assertEquals(0f, voice.value)
        assertTrue(voice.isAt(Float.NaN) && voice.isAt(Float.NEGATIVE_INFINITY))
    }

    @Test
    fun aClockThatStandsStillChangesNothing() {
        val voice = VoiceLevel()
        voice.hear(0.5f, seconds = 0.05f)
        val before = voice.value
        voice.follow(1f, seconds = 0f)
        voice.follow(1f, seconds = -1f)
        assertEquals(before, voice.value)
    }
}
