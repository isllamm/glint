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

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Bad values must fail where the caller wrote them, with a message naming the parameter.
 * A one-color shimmer used to be accepted and then crash the app inside `draw()`.
 */
@OptIn(ExperimentalGlintApi::class)
class LoadingInputChecksTest {
    @Test
    fun shimmerSpecRejectsBadValues() {
        assertRejects("colors") { ShimmerSpec(colors = emptyList()) }
        assertRejects("colors") { ShimmerSpec(colors = listOf(Color.White)) }
        assertRejects("bandWidthFraction") { ShimmerSpec(bandWidthFraction = 0f) }
        assertRejects("bandWidthFraction") { ShimmerSpec(bandWidthFraction = Float.NaN) }
        assertRejects("angle") { ShimmerSpec(angle = Float.NaN) }
        assertRejects("phaseOffset") { ShimmerSpec(phaseOffset = Float.POSITIVE_INFINITY) }
        for (period in badPeriods) assertRejects("period") { ShimmerSpec(period = period) }
    }

    @Test
    fun copyIsCheckedToo() {
        assertRejects("colors") { ShimmerSpec().copy(colors = listOf(Color.White)) }
    }

    @Test
    fun ambientEffectsRejectBadValues() {
        assertRejects("amplitude") { Modifier.breathing(amplitude = 1.5f) }
        assertRejects("minAlpha") { Modifier.pulse(minAlpha = -0.1f) }
        assertRejects("minAlpha") { Modifier.pulse(minAlpha = Float.NaN) }
        assertRejects("amplitude") { Modifier.floating(amplitude = Dp.Unspecified) }
        for (period in badPeriods) {
            assertRejects("period") { Modifier.breathing(period = period) }
            assertRejects("period") { Modifier.pulse(period = period) }
            assertRejects("period") { Modifier.floating(period = period) }
        }
    }

    @Test
    fun edgeValuesAreAccepted() {
        ShimmerSpec(colors = listOf(Color.White, Color.Black), phaseOffset = -0.25f, angle = -360f)
        Modifier.breathing(amplitude = 0f).pulse(minAlpha = 0f).pulse(minAlpha = 1f)
    }

    private val badPeriods = listOf(Duration.ZERO, (-1).milliseconds, Duration.INFINITE)

    private fun assertRejects(parameter: String, block: () -> Unit) {
        val message = assertFailsWith<IllegalArgumentException> { block() }.message.orEmpty()
        assertTrue(message.startsWith(parameter), "the message should name '$parameter', was: $message")
    }
}
