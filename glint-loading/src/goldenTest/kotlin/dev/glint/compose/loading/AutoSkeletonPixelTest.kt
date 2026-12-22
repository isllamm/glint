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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.checks.checkLoopingEffect
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** What [AutoSkeleton] really paints, looked up pixel by pixel. */
class AutoSkeletonPixelTest {
    // Plain green blocks without light, so every pixel has one right answer.
    private val plain = AutoSkeletonSpec(color = Color.Green, shimmer = null, fade = Duration.ZERO)
    private val sample = TextStyle(color = Color.Red, fontSize = 20.sp, lineHeight = 24.sp)

    /** The color at a position in dp, measured from the top left of the content. */
    private fun Page.colorAt(
        x: Float,
        y: Float,
        frame: Frame = frames(count = 1).last(),
    ) = frame.colorAt((bounds.left + x * Page.Scale).roundToInt(), (bounds.top + y * Page.Scale).roundToInt())

    @Test
    fun keepsEveryPromiseOfAnEffect() =
        checkLoopingEffect { enabled ->
            AutoSkeleton(enabled) {
                Column(
                    Modifier.size(150.dp, 90.dp).background(Color.DarkGray, RoundedCornerShape(12.dp)).padding(12.dp),
                ) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(Color.Red))
                    BasicText("A sample line that wraps onto the next one", style = sample.copy(fontSize = 12.sp))
                }
            }
        }

    @Test
    fun theSampleIsNeverVisibleNotEvenInTheFirstFrame() {
        Page {
            AutoSkeleton(loading = true, spec = plain) {
                Column(Modifier.background(Color.Blue)) {
                    BasicText("Sample", style = sample)
                    Box(Modifier.size(40.dp).background(Color.Red))
                }
            }
        }.use { page ->
            assertTrue(page.firstFrames.isNotEmpty())
            for (frame in page.firstFrames + page.frames(count = 3)) {
                for (y in 0 until frame.height) {
                    for (x in 0 until frame.width) {
                        assertTrue(
                            frame.colorAt(x, y).red < 0.2f,
                            "sample visible at $x, $y",
                        )
                    }
                }
            }
            // The skeleton is complete from the start: a card that arrives a frame later is a flicker.
            assertEquals(page.frames(count = 1).last(), page.firstFrames.first())
        }
    }

    @Test
    fun aCardKeepsItsColorAndItsShape() {
        Page {
            AutoSkeleton(loading = true, spec = plain) {
                Box(Modifier.size(120.dp, 100.dp).background(Color.Blue, RoundedCornerShape(30.dp)).padding(40.dp)) {
                    Box(Modifier.size(20.dp).background(Color.Red))
                }
            }
        }.use { page ->
            assertEquals(Color.Blue, page.colorAt(60f, 10f))
            assertEquals(Color.Black, page.colorAt(2f, 2f))
            assertEquals(Color.Green, page.colorAt(50f, 50f))
        }
    }

    @Test
    fun blocksFollowTheShapeOfTheElement() {
        Page {
            AutoSkeleton(loading = true, spec = plain) {
                Column {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Red))
                    // The same circle written the other way. Its shape is private to `background`.
                    Box(Modifier.size(40.dp).background(Color.Red, CircleShape))
                }
            }
        }.use { page ->
            for (top in listOf(0f, 40f)) {
                assertEquals(Color.Green, page.colorAt(20f, top + 20f))
                assertEquals(Color.Black, page.colorAt(2f, top + 2f))
            }
        }
    }

    @Test
    fun aButtonBecomesOneBlock() {
        Page {
            AutoSkeleton(loading = true, spec = plain) {
                Box(Modifier.size(100.dp, 40.dp).clip(CircleShape).background(Color.Blue), Alignment.Center) {
                    BasicText("Buy", style = sample)
                }
            }
        }.use { page ->
            // Next to the label: inside the button, but not part of the text.
            assertEquals(Color.Green, page.colorAt(15f, 20f))
        }
    }

    @Test
    fun textBecomesOneBarPerLineAndTheLastOneIsShorter() {
        for (rtl in listOf(false, true)) {
            Page(rtl = rtl) {
                AutoSkeleton(loading = true, spec = plain) {
                    BasicText("first\nsecond\nthird", Modifier.width(120.dp), sample)
                }
            }.use { page ->
                val nearStart = if (rtl) 110f else 10f
                val nearEnd = 120f - nearStart
                assertEquals(Color.Green, page.colorAt(nearStart, 12f), "first line, start, rtl=$rtl")
                assertEquals(Color.Green, page.colorAt(nearEnd, 12f), "first line, end, rtl=$rtl")
                assertEquals(Color.Black, page.colorAt(nearStart, 24f), "between the lines, rtl=$rtl")
                assertEquals(Color.Green, page.colorAt(nearStart, 60f), "last line, start, rtl=$rtl")
                assertEquals(Color.Black, page.colorAt(nearEnd, 60f), "last line, end, rtl=$rtl")
            }
        }
    }

    /** Many fonts, Arabic ones above all, are taller than the line height that a design gives them. */
    @Test
    fun barsStayInsideTextWithTightLines() {
        Page {
            AutoSkeleton(loading = true, spec = plain) {
                BasicText("first\nsecond\nthird", Modifier.width(120.dp), sample.copy(lineHeight = 20.sp))
            }
        }.use { page ->
            val frame = page.frames(count = 1).last()
            val x = (page.bounds.left + 10 * Page.Scale).roundToInt()
            val green = (0 until frame.height).filter { frame.colorAt(x, it) == Color.Green }
            // How many bars is a guess that depends on the font of the machine. Where they may be is a promise.
            assertTrue(green.count { it - 1 !in green } > 1, "all lines became one block")
            val above = green.first() - page.bounds.top
            val below = page.bounds.bottom - 1 - green.last()
            assertTrue(abs(above - below) <= 2f, "$above pixels above the first bar, $below below the last one")
        }
    }

    @Test
    fun readsLazyListsAndCutsTheRowAtTheEdge() {
        Page {
            AutoSkeleton(loading = true, spec = plain) {
                LazyColumn(Modifier.size(100.dp, 70.dp)) {
                    items(
                        10,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .padding(bottom = 10.dp)
                                .background(Color.Red),
                        )
                    }
                }
            }
        }.use { page ->
            assertEquals(Color.Green, page.colorAt(50f, 15f))
            assertEquals(Color.Black, page.colorAt(50f, 35f))
            assertEquals(Color.Green, page.colorAt(50f, 60f))
            assertEquals(0, page.pixelsOutside(page.frames(count = 1).last(), 0.dp))
        }
    }

    @Test
    fun hintsCorrectTheGuess() {
        Page {
            AutoSkeleton(loading = true, spec = plain) {
                Column {
                    Box(Modifier.size(40.dp, 20.dp).skeletonHint(SkeletonHint.Hide).background(Color.Red))
                    Column(Modifier.skeletonHint(SkeletonHint.OneBlock).size(100.dp, 90.dp)) {
                        Box(Modifier.size(10.dp).background(Color.Red))
                    }
                }
            }
        }.use { page ->
            assertEquals(Color.Black, page.colorAt(20f, 10f))
            assertEquals(Color.Green, page.colorAt(60f, 70f))
        }
    }

    @Test
    fun spacersAndEmptyBoxesLeaveNoMark() {
        Page {
            AutoSkeleton(loading = true, spec = plain) {
                Column {
                    Spacer(Modifier.size(60.dp))
                    Box(Modifier.size(60.dp).padding(4.dp))
                }
            }
        }.use { page -> assertEquals(Color.Black, page.colorAt(30f, 30f)) }
    }

    @Test
    fun followsContentThatChangesWhileLoading() {
        for (reduceMotion in listOf(false, true)) {
            var more by mutableStateOf(false)
            Page(reduceMotion = reduceMotion) {
                AutoSkeleton(
                    loading = true,
                    spec = plain.copy(shimmer = ShimmerSpec(colors = listOf(Color.Transparent, Color.Transparent))),
                ) {
                    Box(Modifier.size(100.dp)) { if (more) Box(Modifier.size(40.dp).background(Color.Red)) }
                }
            }.use { page ->
                assertEquals(Color.Black, page.colorAt(20f, 20f))
                more = true
                page.frames(count = 20)
                assertEquals(Color.Green, page.colorAt(20f, 20f), "reduceMotion=$reduceMotion")
                if (reduceMotion) assertFalse(page.wantsFrames)
            }
        }
    }

    /** The copy of the card has to stay behind the real one, or the card goes blank half-way. */
    @Test
    fun aCardNeverGoesBlankOrSeeThroughWhileTheContentArrives() {
        var loading by mutableStateOf(true)
        Page(background = Color.White) {
            AutoSkeleton(loading, spec = plain.copy(fade = 400.milliseconds)) {
                Box(Modifier.size(120.dp, 100.dp).background(Color.Blue, RoundedCornerShape(30.dp)).padding(40.dp)) {
                    Box(Modifier.size(20.dp).background(Color.Red))
                }
            }
        }.use { page ->
            loading = false
            for ((i, frame) in page.frames(count = 40).withIndex()) {
                assertEquals(Color.Blue, page.colorAt(60f, 10f, frame), "the card in frame $i")
                val inside = page.colorAt(50f, 50f, frame)
                assertTrue(inside.green + inside.red > 0.2f, "nothing on the card in frame $i: $inside")
            }
            assertEquals(Color.Red, page.colorAt(50f, 50f))
        }
    }

    @Test
    fun oneSkeletonInsideAnotherIsDrawnOnce() {
        val seeThrough = plain.copy(color = Color.Green.copy(alpha = 0.5f))
        Page {
            AutoSkeleton(loading = true, spec = seeThrough) {
                AutoSkeleton(loading = true, spec = seeThrough) {
                    Box(Modifier.size(120.dp, 100.dp)) { Box(Modifier.size(60.dp, 50.dp).background(Color.Red)) }
                }
            }
        }.use { page ->
            // One see-through layer. The blocks of the inner one are hidden along with its content.
            assertEquals(0.5f, page.colorAt(30f, 25f).green, absoluteTolerance = 0.01f)
        }
    }

    @Test
    fun oneBoxThatFillsEverythingStillLooksLoading() {
        Page { AutoSkeleton(loading = true, spec = plain) { Box(Modifier.size(80.dp).background(Color.Red)) } }
            .use { page -> assertEquals(Color.Green, page.colorAt(40f, 40f)) }
    }

    /** Shared element transitions lay everything out one extra time before anything has a place. */
    @Test
    fun isCompleteInTheFirstFrameInsideASharedElementTransition() {
        Page {
            LookaheadScope {
                AutoSkeleton(loading = true, spec = plain) {
                    Column {
                        Box(
                            Modifier
                                .size(
                                    100.dp,
                                    40.dp,
                                ).background(Color.Blue, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                        ) {
                            BasicText("Sample", style = sample)
                        }
                        Box(Modifier.size(40.dp).background(Color.Red, CircleShape))
                    }
                }
            }
        }.use { page ->
            assertEquals(Color.Green, page.colorAt(20f, 60f, page.firstFrames.first()))
            assertEquals(page.frames(count = 5).last(), page.firstFrames.first())
        }
    }

    @Test
    fun aPictureBehindTheWholePageIsLeftOut() {
        val picture = Modifier.size(120.dp).drawBehind { drawRect(Color.Red) }
        Page {
            AutoSkeleton(loading = true, spec = plain) {
                Box {
                    Box(picture)
                    BasicText("Title", style = sample)
                }
            }
        }.use { page ->
            assertEquals(Color.Green, page.colorAt(10f, 12f))
            assertEquals(Color.Black, page.colorAt(60f, 90f))
        }
        // On its own it is the content, so it has to be there.
        Page { AutoSkeleton(loading = true, spec = plain) { Box(picture) } }
            .use { page -> assertEquals(Color.Green, page.colorAt(60f, 90f)) }
    }

    @Test
    fun textWithItsOwnBackgroundIsABadgeOrACard() {
        val badge = Modifier.background(Color.Blue, CircleShape).padding(horizontal = 20.dp, vertical = 6.dp)
        Page { AutoSkeleton(loading = true, spec = plain) { BasicText("New", badge, sample) } }
            .use { page -> assertEquals(Color.Green, page.colorAt(12f, 18f)) }

        val quote = Modifier.background(Color.Blue).padding(20.dp)
        Page { AutoSkeleton(loading = true, spec = plain) { BasicText("first\nsecond\nthird", quote, sample) } }
            .use { page ->
                assertEquals(Color.Blue, page.colorAt(8f, 8f))
                assertEquals(Color.Green, page.colorAt(30f, 32f))
            }
    }

    @Test
    fun textFollowsItsOwnDirectionNotThePage() {
        Page(rtl = true) {
            AutoSkeleton(loading = true, spec = plain) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    BasicText("first\nsecond", Modifier.width(120.dp), sample)
                }
            }
        }.use { page ->
            assertEquals(Color.Green, page.colorAt(10f, 36f))
            assertEquals(Color.Black, page.colorAt(110f, 36f))
        }
    }

    @Test
    fun afterLoadingTheScreenIsExactlyTheContent() {
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            Column(Modifier.background(Color.Blue)) { BasicText("Real", style = sample) }
        }
        val expected = Page(content = content).use { it.frames(count = 1).last() }
        var loading by mutableStateOf(true)
        Page { AutoSkeleton(loading, content = content) }.use { page ->
            loading = false
            val last = page.frames(count = 60).last()
            assertEquals(expected, last)
            assertFalse(page.wantsFrames)
        }
    }
}
