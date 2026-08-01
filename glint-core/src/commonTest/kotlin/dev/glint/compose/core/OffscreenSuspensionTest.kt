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
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * DESIGN §5.11 calls off-screen suspension "arguably a headline feature rather than an
 * optimization" — a screen with 30 shimmering placeholders and 6 visible should run 6
 * animations, not 30. `AnimatedEffectNode.onPlaced` implements it and nothing asserted
 * it, so a refactor could have quietly reverted the battery win.
 *
 * Scope note: this covers the zero-area branch of the visibility check, which is what
 * `boundsInWindow()` collapses to when a node is fully clipped out of view. It does not
 * simulate scrolling a real `LazyColumn` — that needs the v0.2 screenshot harness. The
 * arithmetic and the start/stop plumbing are what regress; this pins both.
 */
@OptIn(ExperimentalTestApi::class)
class OffscreenSuspensionTest {
    @Test
    fun zeroAreaNodeStopsBurningFrames() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            val visible = RecordingEffectNode()
            val collapsed = RecordingEffectNode()

            setContent {
                Box(Modifier.size(50.dp).then(RecordingEffectElement(visible)))
                Box(Modifier.size(0.dp).then(RecordingEffectElement(collapsed)))
            }

            repeat(10) { mainClock.advanceTimeByFrame() }
            val collapsedFrames = collapsed.frames

            repeat(20) { mainClock.advanceTimeByFrame() }

            assertTrue(visible.frames > 0, "the visible node should be animating")
            assertEquals(
                collapsedFrames,
                collapsed.frames,
                "a zero-area (fully clipped) node kept driving frames. onPlaced must stop " +
                    "the loop when boundsInWindow collapses — see DESIGN §5.11.",
            )
            assertTrue(
                collapsed.staticStates > 0,
                "the suspended node never entered its static state, so it would render as " +
                    "blank rather than frozen mid-cycle",
            )
        }
}
