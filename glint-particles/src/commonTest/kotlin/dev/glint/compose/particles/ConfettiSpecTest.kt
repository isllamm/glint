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
package dev.glint.compose.particles

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalGlintApi::class)
class ConfettiSpecTest {
    @Test
    fun everySettingCounts() {
        val spec = ConfettiSpec()
        assertEquals(spec, spec.copy())
        assertEquals(spec.hashCode(), spec.copy().hashCode())
        val others =
            listOf(
                spec.copy(colors = listOf(Color.Red)),
                spec.copy(shapes = listOf(ConfettiShape.Star)),
                spec.copy(count = 20),
                spec.copy(size = 20.dp),
                spec.copy(power = 1.5f),
                spec.copy(gravity = 0.5f),
                spec.copy(lifetime = 2.seconds),
                spec.copy(shine = 1f),
            )
        for (other in others) assertNotEquals(spec, other)
        assertEquals(others.size, others.toSet().size)
    }

    @Test
    fun mistakesNameTheSetting() {
        rejects("colors") { ConfettiSpec(colors = emptyList()) }
        rejects("shapes") { ConfettiSpec(shapes = emptyList()) }
        for (count in listOf(0, -1, ConfettiSpec.MaxCount + 1)) rejects("count") { ConfettiSpec(count = count) }
        for (size in listOf(0.dp, (-1).dp, Dp.Unspecified)) rejects("size") { ConfettiSpec(size = size) }
        for (power in listOf(0f, -1f, Float.NaN)) rejects("power") { ConfettiSpec(power = power) }
        for (gravity in listOf(-0.1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            rejects("gravity") { ConfettiSpec(gravity = gravity) }
        }
        for (time in listOf(Duration.ZERO, Duration.INFINITE)) rejects("lifetime") { ConfettiSpec(lifetime = time) }
        for (shine in listOf(-0.1f, 1.1f, Float.NaN)) rejects("shine") { ConfettiSpec(shine = shine) }
    }

    @Test
    fun aThrowChecksItsSettingsToo() {
        val state = ConfettiState()
        rejects("origin") { state.burst(origin = Offset.Unspecified) }
        rejects("angle") { state.burst(angle = Float.NaN) }
        for (spread in listOf(-1f, 361f, Float.NaN)) rejects("spread") { state.burst(spread = spread) }
        for (power in listOf(0f, Float.NaN)) rejects("power") { state.burst(power = power) }
        rejects("count") { state.burst(count = 0) }
        rejects("count") { state.celebrate(count = ConfettiSpec.MaxCount + 1) }
    }

    @Test
    fun throwingWithNothingOnTheScreenIsHarmless() {
        val state = ConfettiState()
        state.burst()
        state.celebrate()
    }

    private fun rejects(name: String, block: () -> Unit) {
        val message = assertFailsWith<IllegalArgumentException> { block() }.message.orEmpty()
        assertTrue(message.startsWith(name), "\"$message\" does not start with $name")
    }
}
