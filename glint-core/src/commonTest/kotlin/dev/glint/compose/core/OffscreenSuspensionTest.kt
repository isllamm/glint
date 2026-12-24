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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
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
 * animations, not 30. These run on the iOS simulator. `ScrolledAwayTest` and `ListRowsTest`
 * cover many more ways to leave the screen, on the desktop.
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
                "a zero-area (fully clipped) node kept driving frames. The loop must stop when " +
                    "boundsInWindow collapses — see DESIGN §5.11.",
            )
            assertTrue(
                collapsed.staticStates > 0,
                "the suspended node never entered its static state, so it would render as " +
                    "blank rather than frozen mid-cycle",
            )
        }

    /** A list prepares rows ahead and keeps old ones. Those are composed, but nobody can see them. */
    @Test
    fun onlyTheVisibleRowsOfAListRun() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            val rows = List(80) { CountedRow(it) }
            val list = LazyListState()
            setContent {
                LazyColumn(Modifier.size(200.dp), list) {
                    items(rows, contentType = { it.index % 3 }) { row ->
                        Box(Modifier.size(200.dp, 50.dp).then(CountFramesElement(row)))
                    }
                }
            }

            for (far in listOf(0, 90, 130, 350, 900, -700)) {
                runOnUiThread { list.dispatchRawDelta(far * density.density) }
                repeat(20) { mainClock.advanceTimeByFrame() }
                rows.forEach { it.frames = 0 }
                repeat(10) { mainClock.advanceTimeByFrame() }
                val seen = list.layoutInfo.visibleItemsInfo.map { it.index }
                assertEquals(seen, rows.filter { it.frames > 0 }.map { it.index }, "after scrolling by $far dp")
            }
        }
}
