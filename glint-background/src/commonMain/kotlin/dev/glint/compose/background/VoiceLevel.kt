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

import kotlin.math.abs
import kotlin.math.exp

/**
 * Turns a raw microphone level into one that is good to look at. It rises fast, so the orb answers
 * at once, and falls slowly, so it does not flicker between two words.
 */
internal class VoiceLevel {
    var value: Float = 0f
        private set

    /** True when [follow] would change nothing. */
    fun isAt(target: Float): Boolean = value == clean(target)

    /** Moves towards [target], [seconds] after the last call. */
    fun follow(target: Float, seconds: Float) {
        val wanted = clean(target)
        val time = if (wanted > value) RiseSeconds else FallSeconds
        // This curve is the same at 30, 60 and 120 frames per second.
        val next = wanted + (value - wanted) * exp(-seconds.coerceAtLeast(0f) / time)
        // It would come closer forever. Landing exactly makes the idle loop repeat itself again.
        value = if (abs(next - wanted) < Close) wanted else next
    }

    // A microphone that is not ready yet easily gives NaN, from 0 divided by 0.
    private fun clean(level: Float): Float = if (level.isNaN()) 0f else level.coerceIn(0f, 1f)

    private companion object {
        const val RiseSeconds = 0.07f
        const val FallSeconds = 0.32f
        const val Close = 0.002f
    }
}
