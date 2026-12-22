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

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class ShockwaveSpecTest {
    @Test
    fun everySettingCounts() {
        val spec = ShockwaveSpec()
        assertEquals(spec, spec.copy())
        assertEquals(spec.hashCode(), spec.copy().hashCode())
        val others =
            listOf(
                spec.copy(radius = 5.dp),
                spec.copy(strength = 5.dp),
                spec.copy(width = 5.dp),
                spec.copy(duration = 5.seconds),
                spec.copy(chromatic = 0f),
            )
        for (other in others) assertNotEquals(spec, other)
        assertEquals(others.size, others.toSet().size)
    }

    @Test
    fun mistakesNameTheSetting() {
        for (size in listOf(0.dp, (-1).dp, Dp.Unspecified, Dp.Infinity)) {
            rejects("radius") { ShockwaveSpec(radius = size) }
            rejects("width") { ShockwaveSpec(width = size) }
        }
        for (size in listOf(
            (-1).dp,
            Dp.Unspecified,
            Dp.Infinity,
        )) {
            rejects("strength") { ShockwaveSpec(strength = size) }
        }
        for (time in listOf(Duration.ZERO, Duration.INFINITE)) rejects("duration") { ShockwaveSpec(duration = time) }
        for (part in listOf(-0.1f, 1.1f, Float.NaN)) rejects("chromatic") { ShockwaveSpec(chromatic = part) }
        assertEquals(0.dp, ShockwaveSpec(strength = 0.dp).strength)
    }

    @Test
    fun aWaveOnlyEverMovesOutwards() {
        assertEquals(0f, travelled(0f))
        assertEquals(1f, travelled(1f))
        for (step in 1..100) assertTrue(travelled(step / 100f) > travelled((step - 1) / 100f), "stands still at $step")
    }

    /** It has to start and end at nothing, or it would pop up and be cut off. */
    @Test
    fun strengthComesAndGoesWithoutAJump() {
        for (strength in listOf(::remaining, ::glimpse)) {
            assertEquals(0f, strength(0f), "${strength.name} starts with a jump")
            assertEquals(0f, strength(1f), "${strength.name} ends with a jump")
            assertTrue((0..100).maxOf { strength(it / 100f) } > 0.85f, "${strength.name} is always weak")
            for (step in 1..500) {
                val change = abs(strength(step / 500f) - strength((step - 1) / 500f))
                assertTrue(change < 0.04f, "${strength.name} jumps by $change at $step")
            }
        }
    }

    private fun rejects(name: String, block: () -> Unit) {
        val message = assertFailsWith<IllegalArgumentException> { block() }.message.orEmpty()
        assertTrue(message.startsWith(name), "\"$message\" does not start with $name")
    }
}
