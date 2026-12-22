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
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class ShineMovementTest {
    private val spec = TextShineSpec(width = 0.5f, angle = 0f, period = 600.milliseconds, pause = 400.milliseconds)

    @Test
    fun startsAndEndsOutsideTheText() {
        assertEquals(-150f, shineOffset(0f, 200f, 20f, spec, rtl = false))
        assertEquals(0f, shineOffset(0.5f, 200f, 20f, spec, rtl = false))
        assertEquals(150f, shineOffset(1f, 200f, 20f, spec, rtl = false))
        // A light that leans has a longer way past the corners of a tall element.
        val leaning = spec.copy(angle = -30f)
        assertTrue(shineOffset(1f, 200f, 200f, leaning, rtl = false) > 150f)
    }

    @Test
    fun runsTheOtherWayInRightToLeftLayouts() {
        for (progress in listOf(0f, 0.2f, 0.7f, 1f)) {
            val forward = shineOffset(progress, 200f, 20f, spec, rtl = false)
            assertEquals(-forward, shineOffset(progress, 200f, 20f, spec, rtl = true))
        }
    }

    @Test
    fun crossesOnceAndThenWaits() {
        var before = 0f
        for (i in 0..100) {
            val progress = shineProgress(i / 100f, spec)
            assertTrue(progress >= before && progress - before < 0.05f)
            before = progress
        }
        assertEquals(0f, shineProgress(0f, spec))
        for (phase in listOf(0.61f, 0.8f, 1f)) assertEquals(1f, shineProgress(phase, spec))
    }

    @Test
    fun theLightHasNoEdge() {
        assertTrue(abs(glow(0f)) < 0.001f && abs(glow(1f)) < 0.001f)
        assertTrue(abs(glow(0.5f) - 1f) < 0.001f)
    }
}
