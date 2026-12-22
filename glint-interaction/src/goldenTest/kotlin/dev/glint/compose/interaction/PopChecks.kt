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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReusableContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.checks.checkOneShotEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalGlintApi::class)
class PopChecks {
    private var liked by mutableStateOf(false)

    @Test
    fun turningOn() = check(from = false, bleed = PopDefaults.Spec.radius)

    /** No ring and no dots, so nothing leaves the element. */
    @Test
    fun turningOff() = check(from = true, bleed = 0.dp)

    @Test
    fun onAWideButton() = check(from = false, bleed = PopDefaults.Spec.radius, width = 150.dp)

    private fun check(
        from: Boolean,
        bleed: Dp,
        width: Dp = 40.dp,
    ) = checkOneShotEffect(bleed = bleed, within = 2f, start = { tap(20f, 20f) }) {
        var on by remember { mutableStateOf(from) }
        Box(
            Modifier
                .size(width, 40.dp)
                .clickable(null, null) { on = !on }
                .pop(on)
                .background(Color.Red),
        )
    }

    @Test
    fun aListThatIsAlreadyLikedOpensQuietly() {
        liked = true
        Page { Heart() }.use { page ->
            assertEquals(1, page.firstFrames.distinct().size, "something moved while the page opened")
            assertTrue(!page.wantsFrames)
        }
    }

    /** A list gives the node of a row that scrolled away to a new row, together with its state. */
    @Test
    fun aReusedRowDoesNotPop() {
        var row by mutableStateOf(0)
        Page { ReusableContent(row) { Box(Modifier.size(40.dp).pop(row == 1).background(Color.Red)) } }.use { page ->
            val before = page.frames(count = 2).last()
            row = 1
            assertEquals(listOf(before), page.frames(count = 6).distinct(), "the new row popped by itself")
            assertTrue(!page.wantsFrames)
        }
    }

    @Test
    fun aReusedRowStillAnswersAfterThat() {
        var row by mutableStateOf(0)
        Page { ReusableContent(row) { Heart() } }.use { page ->
            row = 1
            val before = page.frames(count = 3).last()
            liked = true
            assertTrue(page.frames(count = 8).any { it != before }, "the first tap after reuse was lost")
        }
    }

    /** On, off, on and off again, each while the last one is still running. */
    @Test
    fun changingYourMindQuicklyEndsAtFullSize() {
        for (wait in listOf(1, 3, 8, 15)) {
            liked = false
            Page { Heart() }.use { page ->
                val before = page.frames(count = 2).last()
                repeat(4) {
                    liked = !liked
                    page.frames(count = wait)
                }
                assertEquals(before, page.frames(count = 60, step = 40).last(), "stuck when toggled every $wait frames")
                assertTrue(!page.wantsFrames)
            }
        }
    }

    /** The square itself must never jump, also not when the second tap comes in the middle of the first pop. */
    @Test
    fun aSecondTapCarriesOnFromTheSizeItHas() {
        Page { Heart(48.dp, 48.dp) }.use { page ->
            page.frames(count = 2)
            liked = true
            var last = redWidth(page.frames(count = 16).last())
            liked = false
            for (frame in page.frames(count = 20, step = 1)) {
                val width = redWidth(frame)
                assertTrue(abs(width - last) <= 4, "jumped from $last to $width pixels within a millisecond")
                last = width
            }
        }
    }

    @Test
    fun reducedMotionShowsTheRingButKeepsTheSize() =
        Page(reduceMotion = true) { Heart(48.dp, 48.dp) }.use { page ->
            val before = page.frames(count = 2).last()
            liked = true
            for (frame in page.frames(count = 30)) assertEquals(redWidth(before), redWidth(frame), "the size changed")
            liked = false
            page.frames(count = 80)
            liked = true
            assertNotEquals(before, page.frames(count = 15).last(), "nothing to see")
        }

    @Composable
    private fun Heart(width: Dp = 40.dp, height: Dp = 40.dp) {
        Box(Modifier.size(width, height).pop(liked).background(Color.Red))
    }

    /** Pixels of the red square on the middle line. The burst uses other reds. */
    private fun redWidth(frame: Frame): Int {
        val y = frame.height / 2
        return (0 until frame.width).count { x -> frame.colorAt(x, y) == Color.Red }
    }
}
