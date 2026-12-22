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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.checks.checkOneShotEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalGlintApi::class)
class DisintegrateTest {
    private var progress by mutableFloatStateOf(0f)
    private val spec = DisintegrateSpec(particleSize = 2.dp, spread = 40.dp)

    /** The left half red and the right half blue, 60 dp high. */
    @Composable
    private fun Flag(modifier: Modifier, width: Dp = 100.dp) {
        Row(modifier) {
            Box(Modifier.size(width / 2, 60.dp).background(Color.Red))
            Box(Modifier.size(width / 2, 60.dp).background(Color.Blue))
        }
    }

    private val plain: Frame by lazy { Page { Flag(Modifier) }.use { it.frames(count = 1).last() } }
    private val empty: Frame by lazy { Page { Box(Modifier.size(100.dp, 60.dp)) }.use { it.frames(count = 1).last() } }

    private fun everyDevice(check: (name: String, shaders: Boolean, reduced: Boolean) -> Unit) {
        for (shaders in listOf(true, false)) {
            for (reduced in listOf(false, true)) {
                progress = 0f
                check("shaders $shaders, reduced motion $reduced", shaders, reduced)
            }
        }
    }

    @Test
    fun keepsEveryPromiseOfAnEffect() =
        checkOneShotEffect(
            bleed = 40.dp,
            usesShaders = true,
            endsAsItStarted = false,
            start = { tap(50f, 30f) },
        ) {
            var deleted by remember { mutableStateOf(false) }
            val gone = animateFloatAsState(if (deleted) 1f else 0f, DisintegrateDefaults.Timing)
            Flag(
                Modifier
                    .pointerInput(Unit) { detectTapGestures { deleted = true } }
                    .disintegrate(spec) { gone.value },
            )
        }

    @Test
    fun atZeroNothingChangesAndNothingIsAskedFor() =
        everyDevice { name, shaders, reduced ->
            Page(shaders, reduced) { Flag(Modifier.disintegrate(spec) { progress }) }.use { page ->
                for (value in listOf(0f, -1f, Float.NaN)) {
                    progress = 0.4f
                    page.frames(count = 3)
                    progress = value
                    assertEquals(plain, page.frames(count = 1).last(), "$name: changed at $value")
                    page.frames(count = 2)
                    assertFalse(page.wantsFrames, "$name: asks for frames at $value")
                }
            }
        }

    @Test
    fun atOneNothingIsLeft() =
        everyDevice { name, shaders, reduced ->
            Page(shaders, reduced) { Flag(Modifier.disintegrate(spec) { progress }) }.use { page ->
                for (value in listOf(1f, 1.5f)) {
                    progress = value
                    assertEquals(empty, page.frames(count = 1).last(), "$name: something is left at $value")
                }
                // Just before the end there must be next to nothing, or it would seem to be cut off.
                progress = 0.985f
                val end = page.frames(count = 4).last()
                assertTrue(light(page, end) < 0.02f * light(page, plain), "$name: too much is left at the end")
            }
        }

    @Test
    fun theDustLeavesTheElementButNotUnderReducedMotion() =
        everyDevice { name, shaders, reduced ->
            progress = 0.5f
            Page(shaders, reduced) { Flag(Modifier.disintegrate(spec) { progress }) }.use { page ->
                val frame = page.frames(count = 4).last()
                val outside = page.pixelsOutside(frame, 0.dp)
                if (reduced) {
                    assertEquals(0, outside, "$name: moved")
                    val left =
                        frame.colorAt(
                            page.bounds.left.toInt() + 40,
                            page.bounds.center.y
                                .toInt(),
                        )
                    assertTrue(abs(left.red - 0.5f) < 0.02f && left.blue == 0f, "$name: should be half faded, is $left")
                } else {
                    assertTrue(outside > 300, "$name: only $outside pixels of dust left the element")
                }
            }
        }

    /** The element is redrawn through a layer from the first moment. That must not be visible. */
    @Test
    fun whatHasNotStartedYetStaysPixelForPixelTheSame() =
        everyDevice { name, shaders, reduced ->
            if (reduced) return@everyDevice
            progress = 0.15f
            val spec = spec.copy(windAngle = 180f)
            Page(shaders) { Flag(Modifier.disintegrate(spec) { progress }) }.use { page ->
                val frame = page.frames(count = 4).last()
                assertEquals(0f, changed(page, frame, plain, 0.75f..1f), "$name: the far side changed too early")
                assertTrue(changed(page, frame, plain, 0f..0.1f) > 0.5f, "$name: the near side has not started")
            }
        }

    @Test
    fun theWindIsMirroredInRightToLeft() =
        everyDevice { name, shaders, reduced ->
            if (reduced) return@everyDevice
            val spec = spec.copy(windAngle = 180f)
            val content: @Composable (Modifier) -> Unit = { Box(it.size(100.dp, 60.dp).background(Color.White)) }
            val whole = Page { content(Modifier) }.use { it.frames(count = 1).last() }
            progress = 0.15f
            for (rtl in listOf(false, true)) {
                Page(shaders, rtl = rtl) { content(Modifier.disintegrate(spec) { progress }) }.use { page ->
                    val frame = page.frames(count = 4).last()
                    val left = changed(page, frame, whole, 0f..0.1f)
                    val right = changed(page, frame, whole, 0.9f..1f)
                    if (rtl) {
                        assertTrue(right > 0.5f && left == 0f, "$name: right to left, $left left and $right right")
                    } else {
                        assertTrue(left > 0.5f && right == 0f, "$name: left to right, $left left and $right right")
                    }
                }
            }
        }

    @Test
    fun theDustKeepsTheColorsAndGoesWithTheWind() =
        everyDevice { name, shaders, reduced ->
            if (reduced) return@everyDevice
            progress = 0.5f
            val spec = spec.copy(windAngle = 90f)
            Page(shaders) { Flag(Modifier.disintegrate(spec) { progress }) }.use { page ->
                val frame = page.frames(count = 4).last()
                val (red, blue) = above(page, frame, 0f..0.3f)
                assertTrue(red > 5f && red > 4f * blue, "$name: above the red half are $red red and $blue blue")
                val (otherRed, otherBlue) = above(page, frame, 0.7f..1f)
                assertTrue(
                    otherBlue > 5f && otherBlue > 4f * otherRed,
                    "$name: above the blue half: $otherRed, $otherBlue",
                )
            }
        }

    @Test
    fun theSeedPicksThePattern() {
        for (shaders in listOf(true, false)) {
            progress = 0.4f
            val (first, again, other) =
                listOf(1, 1, 2).map { seed ->
                    Page(shaders) { Flag(Modifier.disintegrate(spec.copy(seed = seed)) { progress }) }
                        .use { it.frames(count = 4).last() }
                }
            assertEquals(first, again, "shaders $shaders: the same seed looks different")
            assertNotEquals(first, other, "shaders $shaders: the seed does nothing")
        }
    }

    @Test
    fun survivesANewSizeAndLeavingInTheMiddle() =
        everyDevice { name, shaders, reduced ->
            var width by mutableStateOf(100.dp)
            Page(shaders, reduced) { Flag(Modifier.disintegrate(spec) { progress }, width) }.use { page ->
                progress = 0.3f
                page.frames(count = 1)
                width = 60.dp
                page.frames(count = 3)
                width = 0.dp
                page.frames(count = 2)
                page.present = false
                page.frames(count = 2)
                page.present = true
                width = 100.dp
                assertNotEquals(plain, page.frames(count = 3).last(), "$name: does not go on")
                progress = 0f
                assertEquals(plain, page.frames(count = 1).last(), "$name: does not come back")
            }
        }

    /** The light of the whole page, as a number to compare. */
    private fun light(page: Page, frame: Frame): Float {
        var sum = 0f
        val area = page.bounds.inflate(80f)
        for (y in area.top.toInt() until area.bottom.toInt()) {
            for (x in area.left.toInt() until area.right.toInt()) {
                sum += frame.colorAt(x, y).let { it.red + it.green + it.blue }
            }
        }
        return sum
    }

    /** Which part of the pixels in this slice of the element is not like in [other]. */
    private fun changed(
        page: Page,
        frame: Frame,
        other: Frame,
        slice: ClosedFloatingPointRange<Float>,
    ): Float {
        var count = 0
        var all = 0
        val left = page.bounds.left + page.bounds.width * slice.start
        val right = page.bounds.left + page.bounds.width * slice.endInclusive
        for (y in page.bounds.top.toInt() until page.bounds.bottom.toInt()) {
            for (x in left.toInt() until right.toInt()) {
                all++
                if (frame.colorAt(x, y) != other.colorAt(x, y)) count++
            }
        }
        return count / all.toFloat()
    }

    /** How much red and blue there is above this slice of the element. */
    private fun above(
        page: Page,
        frame: Frame,
        slice: ClosedFloatingPointRange<Float>,
    ): Pair<Float, Float> {
        var red = 0f
        var blue = 0f
        val left = page.bounds.left + page.bounds.width * slice.start
        val right = page.bounds.left + page.bounds.width * slice.endInclusive
        for (y in page.bounds.top.toInt() - 70 until page.bounds.top.toInt() - 2) {
            for (x in left.toInt() until right.toInt()) {
                val color = frame.colorAt(x, y)
                red += color.red
                blue += color.blue
            }
        }
        return red to blue
    }
}
