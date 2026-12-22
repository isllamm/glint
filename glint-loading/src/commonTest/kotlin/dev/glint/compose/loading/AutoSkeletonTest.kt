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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.tooling.LocalInspectionTables
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AutoSkeletonTest {
    private val inProgress =
        SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate)

    @Test
    fun screenReadersHearProgressInsteadOfTheSample() =
        runComposeUiTest {
            var loading by mutableStateOf(true)
            setContent { AutoSkeleton(loading) { BasicText("Sample name") } }
            onAllNodesWithText("Sample name").assertCountEquals(0)
            onAllNodes(inProgress).assertCountEquals(1)

            loading = false
            onNodeWithText("Sample name").assertIsDisplayed()
            onAllNodes(inProgress).assertCountEquals(0)
        }

    @Test
    fun touchesReachTheContentOnlyWhenItIsLoaded() =
        runComposeUiTest {
            var loading by mutableStateOf(true)
            var clicks = 0
            setContent {
                AutoSkeleton(loading, Modifier.testTag("all")) { Box(Modifier.size(100.dp).clickable { clicks++ }) }
            }
            onNodeWithTag("all").performTouchInput { click(center) }
            waitForIdle()
            assertEquals(0, clicks)

            loading = false
            waitForIdle()
            onNodeWithTag("all").performTouchInput { click(center) }
            waitForIdle()
            assertEquals(1, clicks)
        }

    /** Pull-to-refresh and scrolling live around the skeleton and must keep working. */
    @Test
    fun touchesStillReachAParentWhileLoading() =
        runComposeUiTest {
            var clicks = 0
            setContent {
                Box(Modifier.testTag("parent").clickable { clicks++ }) {
                    AutoSkeleton(loading = true) { Box(Modifier.size(100.dp).clickable { }) }
                }
            }
            onNodeWithTag("parent").performTouchInput { click(center) }
            waitForIdle()
            assertEquals(1, clicks)
        }

    @Test
    fun theContentKeepsItsStateWhenLoadingEnds() =
        runComposeUiTest {
            var loading by mutableStateOf(true)
            var created = 0
            setContent {
                AutoSkeleton(loading) {
                    remember { created++ }
                    BasicText("Hello")
                }
            }
            waitForIdle()
            loading = false
            waitForIdle()
            assertEquals(1, created)
        }

    @Test
    fun theContentIsNotRecomposedByTheLight() =
        runComposeUiTest {
            var composed = 0
            mainClock.autoAdvance = false
            setContent {
                AutoSkeleton(loading = true) {
                    composed++
                    BasicText("Hello")
                }
            }
            repeat(5) { mainClock.advanceTimeByFrame() }
            val before = composed
            repeat(60) { mainClock.advanceTimeByFrame() }
            assertEquals(before, composed)
        }

    /** The skeleton is drawn with a layout that cannot answer this question, so it must never be asked. */
    @Test
    fun worksInsideAParentThatAsksForIntrinsicSizes() =
        runComposeUiTest {
            setContent {
                Column(Modifier.width(IntrinsicSize.Max).height(IntrinsicSize.Min).testTag("parent")) {
                    AutoSkeleton(loading = true) { Box(Modifier.size(80.dp, 40.dp)) }
                }
            }
            val size = onNodeWithTag("parent").fetchSemanticsNode().size
            assertEquals(with(density) { 80.dp.roundToPx() }, size.width)
            assertEquals(with(density) { 40.dp.roundToPx() }, size.height)
        }

    /** Compose lists every new row and never takes one off the list again. */
    @Test
    fun rowsThatScrolledAwayAreForgotten() {
        val tables = CompositionTables(outer = null)
        val hashCode = tables.hashCode()
        var made by mutableIntStateOf(0)
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalInspectionTables provides tables) {
                    val list =
                        androidx.compose.foundation.lazy
                            .rememberLazyListState()
                    LaunchedEffect(Unit) { for (i in 0..1500 step 10) list.scrollToItem(i) }
                    LazyColumn(Modifier.size(50.dp, 200.dp), list) {
                        items(2000) {
                            remember { made++ }
                            Box(Modifier.size(20.dp))
                        }
                    }
                }
            }
            waitForIdle()
        }
        assertTrue(made > 500, "the list should have shown many rows, showed $made")
        assertTrue(tables.size < 200, "kept ${tables.size} rows of $made")
        // Compose keeps the list in a HashSet, which breaks when this changes.
        assertEquals(hashCode, tables.hashCode())
    }
}
