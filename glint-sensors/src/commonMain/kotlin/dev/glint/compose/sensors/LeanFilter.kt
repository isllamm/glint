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

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp

/**
 * Turns the speeds of a gyroscope into a lean between -1 and 1.
 *
 * A gyroscope knows how fast the phone turns, not where it points, and that is exactly right here.
 * Nobody holds a phone level, so only the change from the way it is usually held matters. Whatever
 * the phone does, the lean slowly finds its way back to the middle, and that also swallows the small
 * errors that add up in any gyroscope.
 *
 * @param range how far the phone turns, in degrees, for a lean of 1.
 * @param recenter seconds until a phone that is held still counts as level again.
 */
internal class LeanFilter(
    range: Float,
    recenter: Float,
) {
    private val fullTurn = range * PI.toFloat() / 180f

    // After three times this long, 95 percent of the way back is done.
    private val slowness = recenter / 3f

    /** How far the phone has turned around each axis of the screen, in radians. */
    private var aroundX = 0f
    private var aroundY = 0f

    /** From -1 to 1, the same directions as in `TiltState`. */
    var x = 0f
        private set
    var y = 0f
        private set

    /**
     * Takes one reading: speeds in radians per second around the axes of the screen, where x points
     * right and y points up. Returns true when [x] or [y] changed enough to be seen.
     */
    fun turn(
        speedX: Float,
        speedY: Float,
        seconds: Float,
    ): Boolean {
        if (seconds <= 0f) return false
        // Readings pause while the app is in the background. Nobody knows what happened meanwhile.
        val step = seconds.coerceAtMost(LongestStep)
        aroundX = follow(aroundX, speedX, step)
        aroundY = follow(aroundY, speedY, step)
        // The card turns against the phone. It keeps facing the person, as if it floated behind the
        // glass. A card that turns along with the phone looks glued on.
        val newX = (0f - aroundY) / fullTurn
        val newY = (0f - aroundX) / fullTurn
        val isSeen = abs(newX - x) > SmallestChange || abs(newY - y) > SmallestChange
        val isBack = newX == 0f && newY == 0f && (x != 0f || y != 0f)
        if (isSeen || isBack) {
            x = newX
            y = newY
        }
        return isSeen || isBack
    }

    fun reset() {
        aroundX = 0f
        aroundY = 0f
        x = 0f
        y = 0f
    }

    private fun follow(
        angle: Float,
        speed: Float,
        seconds: Float,
    ): Float {
        // A gyroscope never reports a perfect zero. Following that would keep the screen awake while
        // the phone lies on a table.
        val real = if (speed.isFinite() && abs(speed) > Noise) speed * seconds else 0f
        val next = (angle + real) * exp(-seconds / slowness)
        return if (abs(next) < AlmostZero) 0f else next.coerceIn(-fullTurn, fullTurn)
    }

    private companion object {
        /** Radians per second. About one degree per second, slower than any hand. */
        const val Noise = 0.02f
        const val LongestStep = 0.1f

        /** A lean this small moves the edge of a card by less than a pixel. */
        const val SmallestChange = 0.004f
        const val AlmostZero = 0.002f
    }
}
