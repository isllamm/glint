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
package dev.glint.compose.surface

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DisintegrateSpecTest {
    @Test
    fun everyFieldCounts() {
        val spec = DisintegrateSpec()
        assertEquals(spec, DisintegrateSpec())
        assertEquals(spec.hashCode(), DisintegrateSpec().hashCode())
        assertEquals(spec, spec.copy())
        val changed =
            listOf(
                spec.copy(particleSize = 5.dp),
                spec.copy(spread = 5.dp),
                spec.copy(windAngle = 5f),
                spec.copy(seed = 5),
            )
        for (other in changed) assertNotEquals(spec, other)
        assertEquals(changed.size, changed.toSet().size)
    }

    @Test
    fun badValuesAreReportedByName() {
        for (bad in listOf(0.dp, (-1).dp, Float.NaN.dp, Float.POSITIVE_INFINITY.dp)) {
            assertContains(rejected { DisintegrateSpec(particleSize = bad) }, "particleSize")
            assertContains(rejected { DisintegrateSpec(spread = bad) }, "spread")
        }
        for (bad in listOf(Float.NaN, Float.NEGATIVE_INFINITY)) {
            assertContains(rejected { DisintegrateSpec(windAngle = bad) }, "windAngle")
        }
    }

    /** If one grain were late, it would vanish in mid-air when the element is removed. */
    @Test
    fun everyGrainHasLandedAtTheEnd() =
        everyPlan { name, plan ->
            for (i in 0 until DustPlan.LayerCount) {
                val oldest = (1f - plan.stagger) / plan.life - plan.layers[i * 4 + 3]
                assertTrue(oldest >= 0.999f, "$name: layer $i is only $oldest of the way")
            }
        }

    @Test
    fun noGrainLeavesTheSpread() =
        everyPlan { name, plan ->
            for (i in 0 until DustPlan.LayerCount) {
                val way = hypot(plan.layers[i * 4], plan.layers[i * 4 + 1])
                for (step in 0..95) {
                    val age = step / 100f
                    val farthest = way * driftAt(age) + plan.turn * 1.4143f * age * age
                    assertTrue(farthest <= plan.spread, "$name: layer $i is at $farthest at age $age")
                }
            }
        }

    @Test
    fun theWindFollowsTheReadingDirection() {
        val ltr = DustPlan().apply { update(Size(200f, 80f), DisintegrateSpec(windAngle = 30f), Density(2f), false) }
        val rtl = DustPlan().apply { update(Size(200f, 80f), DisintegrateSpec(windAngle = 30f), Density(2f), true) }
        assertTrue(ltr.windX > 0f && ltr.windY < 0f, "30 degrees should point to the end and up")
        assertEquals(-ltr.windX, rtl.windX)
        assertEquals(ltr.windY, rtl.windY)
        assertTrue(abs(hypot(ltr.windX, ltr.windY) - 1f) < 0.001f)
    }

    private fun everyPlan(check: (name: String, plan: DustPlan) -> Unit) {
        val plan = DustPlan()
        for (size in listOf(Size(1f, 1f), Size(48f, 48f), Size(900f, 120f), Size(120f, 2400f))) {
            for (spread in listOf(8, 72, 400)) {
                for (angle in 0 until 360 step 45) {
                    val spec = DisintegrateSpec(spread = spread.dp, windAngle = angle.toFloat(), seed = angle)
                    plan.update(size, spec, Density(2.6f), mirrored = false)
                    check("$size, $spec", plan)
                }
            }
        }
    }

    private fun rejected(block: () -> Unit): String =
        assertFailsWith<IllegalArgumentException> { block() }.message.orEmpty()
}
