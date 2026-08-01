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
package dev.glint.compose.core

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * DESIGN §11.1: "reduceMotion = true ⇒ every effect reports a static target state".
 *
 * The mid-session case below is a regression test for a real defect. Both platform
 * `actual`s observed the OS setting correctly and [GlintProvider] republished it
 * correctly, but effects still ignored it: [LocalMotionPreference] was a
 * `staticCompositionLocalOf` sampled once inside `restart()`, and because modifier
 * `equals` returns true when only the preference changed, `update()` never fired and
 * `restart()` never ran again. Reduce Motion was therefore honoured only if it was
 * already on when the effect attached — while the README advertised it as a headline
 * feature.
 *
 * The fix is an observable local plus `ObserverModifierNode.observeReads`. If someone
 * reverts either half, `togglingReduceMotionMidSessionStopsTheFrameLoop` fails.
 */
@OptIn(ExperimentalTestApi::class)
class MotionPreferenceTest {
    @Test
    fun motionAllowedByDefaultDrivesFrames() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            val node = RecordingEffectNode()

            setContent {
                Box(Modifier.size(50.dp).then(RecordingEffectElement(node)))
            }

            repeat(5) { mainClock.advanceTimeByFrame() }
            assertTrue(node.frames > 0, "effect never animated with motion allowed")
        }

    @Test
    fun reduceMotionOnAtAttachHoldsStaticState() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            val node = RecordingEffectNode()

            setContent {
                GlintProvider(MotionPreference(reduceMotion = true)) {
                    Box(Modifier.size(50.dp).then(RecordingEffectElement(node)))
                }
            }

            repeat(10) { mainClock.advanceTimeByFrame() }
            assertEquals(0, node.frames, "effect animated despite reduceMotion = true")
            assertTrue(node.staticStates > 0, "effect never entered its static state")
        }

    @Test
    fun togglingReduceMotionMidSessionStopsTheFrameLoop() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            val node = RecordingEffectNode()
            var reduce by mutableStateOf(false)

            setContent {
                GlintProvider(MotionPreference(reduceMotion = reduce)) {
                    Box(Modifier.size(50.dp).then(RecordingEffectElement(node)))
                }
            }

            repeat(5) { mainClock.advanceTimeByFrame() }
            assertTrue(node.frames > 0, "effect never animated before the toggle")

            // The user opens Settings and turns Reduce Motion on, mid-animation.
            reduce = true
            waitForIdle()
            repeat(2) { mainClock.advanceTimeByFrame() }

            val framesAfterToggle = node.frames
            repeat(20) { mainClock.advanceTimeByFrame() }

            assertEquals(
                framesAfterToggle,
                node.frames,
                "effect kept animating after Reduce Motion was switched on mid-session. " +
                    "LocalMotionPreference must stay observable (compositionLocalOf, not " +
                    "staticCompositionLocalOf) and AnimatedEffectNode must read it inside " +
                    "observeReads.",
            )
            assertTrue(node.staticStates > 0, "effect never entered its static state")
        }

    @Test
    fun togglingReduceMotionBackOnResumesTheFrameLoop() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            val node = RecordingEffectNode()
            var reduce by mutableStateOf(true)

            setContent {
                GlintProvider(MotionPreference(reduceMotion = reduce)) {
                    Box(Modifier.size(50.dp).then(RecordingEffectElement(node)))
                }
            }

            repeat(5) { mainClock.advanceTimeByFrame() }
            assertEquals(0, node.frames, "effect animated while reduced")

            reduce = false
            waitForIdle()
            repeat(5) { mainClock.advanceTimeByFrame() }

            assertTrue(node.frames > 0, "effect did not resume when Reduce Motion went off")
        }
}
