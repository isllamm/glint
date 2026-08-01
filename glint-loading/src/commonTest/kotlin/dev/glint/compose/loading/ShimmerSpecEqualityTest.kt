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
package dev.glint.compose.loading

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.time.Duration.Companion.milliseconds

/**
 * The highest-value test in the project (DESIGN §11.1).
 *
 * `ShimmerElement` is diffed by equality, so a field accidentally omitted from
 * `ShimmerSpec.equals` means the node is recreated on every recomposition, the
 * animation restarts, and users see a stutter. Because `equals` is hand-written
 * (see ShimmerSpec's KDoc for why), that omission is invisible in code review and
 * will not fail any other test.
 *
 * **When you add a field to ShimmerSpec, add a case here.** The `copy`-based shape
 * below makes that a one-line change.
 */
class ShimmerSpecEqualityTest {
    private val base = ShimmerSpec()

    private val mutations: List<Pair<String, ShimmerSpec>> =
        listOf(
            "period" to base.copy(period = 999.milliseconds),
            "angle" to base.copy(angle = 45f),
            "colors" to base.copy(colors = listOf(Color.Red, Color.Blue)),
            "bandWidthFraction" to base.copy(bandWidthFraction = 0.9f),
            "phaseOffset" to base.copy(phaseOffset = 0.25f),
            "direction" to base.copy(direction = SweepDirection.Reverse),
            "blendMode" to base.copy(blendMode = BlendMode.Overlay),
        )

    @Test
    fun everyFieldParticipatesInEquals() {
        for ((field, mutated) in mutations) {
            assertNotEquals(
                base,
                mutated,
                "ShimmerSpec.equals ignores '$field'. The shimmer node will be " +
                    "recreated on every recomposition and the animation will restart.",
            )
        }
    }

    @Test
    fun everyFieldParticipatesInHashCode() {
        for ((field, mutated) in mutations) {
            assertNotEquals(
                base.hashCode(),
                mutated.hashCode(),
                "ShimmerSpec.hashCode ignores '$field'.",
            )
        }
    }

    @Test
    fun equalSpecsAreEqualAndShareHashCode() {
        val a = ShimmerSpec(period = 800.milliseconds, angle = 30f)
        val b = ShimmerSpec(period = 800.milliseconds, angle = 30f)
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
    }

    @Test
    fun copyPreservesUntouchedFields() {
        val changed = base.copy(angle = 42f)
        assertEquals(base.period, changed.period)
        assertEquals(base.colors, changed.colors)
        assertEquals(base.blendMode, changed.blendMode)
        assertEquals(42f, changed.angle)
    }

    @Test
    fun specIsNotEqualToOtherTypes() {
        assertNotEquals<Any?>(base, "not a spec")
    }
}
