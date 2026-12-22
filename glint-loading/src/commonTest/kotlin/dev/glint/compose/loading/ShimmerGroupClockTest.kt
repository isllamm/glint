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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.GlintProvider
import dev.glint.compose.core.LocalSharedEffectClock
import dev.glint.compose.core.MotionPreference
import dev.glint.compose.core.SharedEffectClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * A group's clock must cost nothing when there is nothing to animate. It used to request
 * frames for as long as the group was on screen, even with every shimmer finished loading.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalGlintApi::class)
class ShimmerGroupClockTest {
    private lateinit var clock: SharedEffectClock

    @Test
    fun clockSleepsWhenEveryShimmerIsDisabledAndWakesAgain() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            var loading by mutableStateOf(true)
            setContent {
                ShimmerGroup {
                    clock = LocalSharedEffectClock.current!!
                    Box(Modifier.size(50.dp).shimmer(enabled = loading))
                    Box(Modifier.size(50.dp).shimmer(enabled = loading))
                }
            }
            assertTicking("while loading")

            loading = false
            assertAsleep("after loading finished")

            loading = true
            assertTicking("after loading started again")
        }

    @Test
    fun clockSleepsUnderReducedMotion() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            setContent {
                GlintProvider(MotionPreference(reduceMotion = true)) {
                    ShimmerGroup {
                        clock = LocalSharedEffectClock.current!!
                        Box(Modifier.size(50.dp).shimmer())
                    }
                }
            }
            assertAsleep("under reduced motion")
        }

    private fun ComposeUiTest.assertTicking(moment: String) {
        advance(5)
        val before = clock.frameTimeNanos
        advance(5)
        assertNotEquals(before, clock.frameTimeNanos, "the group clock should tick $moment")
    }

    private fun ComposeUiTest.assertAsleep(moment: String) {
        advance(5)
        val before = clock.frameTimeNanos
        advance(20)
        assertEquals(before, clock.frameTimeNanos, "the group clock kept requesting frames $moment")
    }

    private fun ComposeUiTest.advance(frames: Int) {
        waitForIdle()
        repeat(frames) { mainClock.advanceTimeByFrame() }
    }
}
