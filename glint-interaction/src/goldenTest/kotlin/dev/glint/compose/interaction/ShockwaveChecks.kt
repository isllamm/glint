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
package dev.glint.compose.interaction

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.checks.checkOneShotEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.math.hypot
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalGlintApi::class)
class ShockwaveChecks {
    private val state = ShockwaveState()

    @Test
    fun aTap() = checkOneShotEffect(within = 2f, usesShaders = true, start = { tap(40f, 60f) }) { Stripes() }

    @Test
    fun everyPreset() {
        for (spec in listOf(ShockwaveDefaults.Drop, ShockwaveDefaults.Blast, ShockwaveSpec(strength = 0.dp))) {
            checkOneShotEffect(within = 3f, usesShaders = true, start = { tap(40f, 60f) }) { Stripes(spec) }
        }
    }

    @Test
    fun atRestNothingIsDifferent() {
        val with = Page { Stripes() }.use { it.firstFrames.last() }
        val without = Page { Stripes(plain = true) }.use { it.firstFrames.last() }
        assertEquals(without, with)
    }

    @Test
    fun itStartsUnderTheFinger() =
        onBothKindsOfDevices { shaders ->
            Page(shaders = shaders) { Stripes() }.use { page ->
                val before = page.frames(count = 2).last()
                page.tap(20f, 50f)
                val changed = page.changes(before, page.frames(count = 5).last())
                assertTrue(changed.isNotEmpty(), "nothing to see")
                assertTrue(
                    changed.all { it.x < 100f },
                    "already at ${changed.maxOf { it.x }} dp after 80 milliseconds",
                )
            }
        }

    @Test
    fun aButtonInsideStillWorks() {
        var clicks = 0
        Page {
            Stripes { Box(Modifier.offset(20.dp, 20.dp).size(40.dp).clickable(null, null) { clicks++ }) }
        }.use { page ->
            val before = page.frames(count = 2).last()
            page.tap(40f, 40f)
            assertEquals(1, clicks)
            assertNotEquals(before, page.frames(count = 8).last(), "the click started no wave")
        }
    }

    @Test
    fun aDragOrALongPressStartsNothing() =
        Page { Stripes() }.use { page ->
            val before = page.frames(count = 2).last()
            page.press(20f, 50f)
            page.move(70f, 50f)
            page.release(70f, 50f)
            assertEquals(before, page.frames(count = 8).last(), "started by a drag")
            page.press(20f, 50f)
            page.frames(count = 60)
            page.release(20f, 50f)
            assertEquals(before, page.frames(count = 8).last(), "started by a long press")
            assertTrue(!page.wantsFrames)
        }

    @Test
    fun switchedOffNothingStarts() =
        Page {
            Box(
                Modifier.size(160.dp, 100.dp).shockwave(enabled = false, state = state).background(Color.Red),
            )
        }.use { page ->
            val before = page.frames(count = 2).last()
            page.tap(40f, 50f)
            state.trigger()
            assertEquals(listOf(before), page.frames(count = 8).distinct())
        }

    @Test
    fun fromCodeTheOriginIsMirroredInRightToLeft() {
        for (rtl in listOf(false, true)) {
            Page(rtl = rtl) { Stripes() }.use { page ->
                val before = page.frames(count = 2).last()
                state.trigger(Offset(0.1f, 0.5f))
                val changed = page.changes(before, page.frames(count = 7).last())
                val middle = changed.sumOf { it.x.toDouble() } / changed.size
                assertTrue(if (rtl) middle > 80 else middle < 80, "around $middle dp with rtl = $rtl")
            }
        }
    }

    /** Four waves fit. More taps than that replace the oldest and still end cleanly. */
    @Test
    fun drummingOnItEndsCleanly() =
        onBothKindsOfDevices { shaders ->
            Page(shaders = shaders) { Stripes() }.use { page ->
                val before = page.frames(count = 2).last()
                repeat(9) {
                    page.tap(10f + it * 17f, 50f)
                    page.frames(count = 3)
                }
                assertEquals(before, page.frames(count = 40, step = 40).last())
                assertTrue(!page.wantsFrames)
            }
        }

    /** The page behind the element is none of its business, also where the element is see-through. */
    @Test
    fun onlyTheContentIsLit() =
        onBothKindsOfDevices { shaders ->
            Page(shaders = shaders) {
                Canvas(Modifier.size(160.dp, 100.dp).shockwave(state = state)) {
                    drawRect(Color.Red, Offset(70.dp.toPx(), 40.dp.toPx()), Size(20.dp.toPx(), 20.dp.toPx()))
                }
            }.use { page ->
                page.frames(count = 2)
                state.trigger(Offset(0.1f, 0.5f))
                for (frame in page.frames(count = 50)) {
                    val lit = page.changes(null, frame)
                    assertTrue(
                        lit.all { it.x in 58f..102f && it.y in 28f..72f },
                        "painted on the page, shaders = $shaders",
                    )
                }
            }
        }

    /** White on white can only turn grey. Any color would be a line around the round corners. */
    @Test
    fun roundCornersGetNoColoredLine() =
        Page(background = Color.White) {
            Box(
                Modifier
                    .size(160.dp, 100.dp)
                    .shockwave(ShockwaveSpec(chromatic = 1f), state = state)
                    .background(Color.White, RoundedCornerShape(40.dp)),
            )
        }.use { page ->
            page.frames(count = 2)
            state.trigger()
            var darkest = 1f
            for (frame in page.frames(count = 30)) {
                for (y in 0 until frame.height) {
                    for (x in 0 until frame.width) {
                        val color = frame.colorAt(x, y)
                        darkest = min(darkest, color.red)
                        assertEquals(color.red, color.blue, absoluteTolerance = 0.02f, "a colored line at $x, $y")
                    }
                }
            }
            assertTrue(darkest < 0.9f, "nothing to see")
        }

    @Test
    fun reducedMotionAnswersWhereTheFingerWas() =
        Page(reduceMotion = true) { Stripes() }.use { page ->
            val before = page.frames(count = 2).last()
            page.tap(50f, 50f)
            val changed = page.frames(count = 45).flatMap { page.changes(before, it) }
            assertTrue(changed.isNotEmpty(), "nothing to see")
            val furthest = changed.maxOf { hypot(it.x - 50f, it.y - 50f) }
            assertTrue(furthest < 70f, "travelled $furthest dp")
        }

    @Test
    fun takenAwayWhileAWaveRuns() =
        onBothKindsOfDevices { shaders ->
            Page(shaders = shaders) { Stripes() }.use { page ->
                val before = page.frames(count = 2).last()
                page.tap(50f, 50f)
                page.frames(count = 5)
                page.present = false
                page.frames(count = 3)
                assertTrue(!page.wantsFrames)
                state.trigger()
                page.present = true
                assertEquals(before, page.frames(count = 3).last(), "came back with half a wave")
            }
        }

    @Composable
    private fun Stripes(
        spec: ShockwaveSpec = ShockwaveDefaults.Spec,
        plain: Boolean = false,
        content: @Composable () -> Unit = {},
    ) {
        val size = Modifier.size(160.dp, 100.dp)
        Box(if (plain) size else size.shockwave(spec, state = state)) {
            Canvas(size) {
                drawRect(Color(0xFF304070))
                for (i in 0 until 10) {
                    drawRect(Color(0xFFE0A030), Offset(0f, i * 10.dp.toPx()), Size(this.size.width, 4.dp.toPx()))
                }
            }
            content()
        }
    }

    private fun onBothKindsOfDevices(check: (shaders: Boolean) -> Unit) = listOf(true, false).forEach(check)

    /** Where [after] differs from [before], or from an empty page, in dp from the corner of the content. */
    private fun Page.changes(before: Frame?, after: Frame): List<Offset> =
        buildList {
            for (y in 0 until after.height step 2) {
                for (x in 0 until after.width step 2) {
                    if (after.colorAt(x, y) != (before?.colorAt(x, y) ?: Color.Black)) {
                        add(Offset(x - bounds.left, y - bounds.top) / Page.Scale.toFloat())
                    }
                }
            }
        }
}
