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
import kotlin.math.exp

/**
 * A value that moves to its target and never past it. The target can change at any moment: the
 * value goes on from where it is, at the speed it has, so nothing ever jumps.
 *
 * This is the exact solution of a critically damped spring, so a slow frame lands on the same
 * curve as many fast ones.
 */
internal class Spring(
    start: Float,
) {
    var value = start
        private set
    var target = start

    /** How much [value] changes in one second. */
    var speed = 0f
        private set

    /** Goes to [newValue] at once and stays there. */
    fun snapTo(newValue: Float) {
        value = newValue
        target = newValue
        speed = 0f
    }

    /** Puts the value somewhere else without changing where it is going. */
    fun startFrom(newValue: Float) {
        value = newValue
        speed = 0f
    }

    /** Leaves out a part of the way at full speed. For a wheel, where a whole turn cannot be seen. */
    fun skip(by: Float) {
        value += by
    }

    /**
     * Moves on by [seconds]. [pace] says how fast, see [paceFor]. Returns false once it has arrived,
     * which is when it is closer than [precision].
     */
    fun step(
        seconds: Float,
        pace: Float,
        precision: Float,
    ): Boolean {
        if (value == target && speed == 0f) return false
        val distance = value - target
        val push = speed + pace * distance
        val fade = exp(-pace * seconds)
        value = target + (distance + push * seconds) * fade
        speed = (speed - pace * push * seconds) * fade
        val hasArrived = abs(value - target) < precision && abs(speed) < precision * pace
        if (hasArrived) snapTo(target)
        return !hasArrived
    }

    companion object {
        /** The pace at which less than half a percent of the way is left after [seconds]. */
        fun paceFor(seconds: Float): Float = 8f / seconds
    }
}
