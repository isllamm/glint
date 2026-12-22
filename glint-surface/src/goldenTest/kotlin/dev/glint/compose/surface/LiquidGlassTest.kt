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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Everything here is 200 x 120 dp, with red on the left half and blue on the right one. */
@OptIn(ExperimentalGlintApi::class)
class LiquidGlassTest {
    private val clear = LiquidGlassSpec(blur = 0.dp, bend = 0.dp, fringe = 0f, shine = 0f, tint = Color.Transparent)

    @Composable
    private fun RedAndBlue(modifier: Modifier = Modifier) =
        Row(modifier.size(200.dp, 120.dp)) {
            Box(Modifier.width(100.dp).fillMaxHeight().background(Color.Red))
            Box(Modifier.width(100.dp).fillMaxHeight().background(Color.Blue))
        }

    private fun Page.colorAt(
        frame: Frame,
        x: Float,
        y: Float,
    ): Color = frame.colorAt((bounds.left + x * Page.Scale).roundToInt(), (bounds.top + y * Page.Scale).roundToInt())

    private fun withAndWithoutShaders(check: (name: String, shaders: Boolean) -> Unit) {
        check("with shaders", true)
        check("without shaders", false)
    }

    @Test
    fun aFlatClearPaneChangesNothing() =
        withAndWithoutShaders { name, shaders ->
            Page(shaders) {
                val glass = rememberGlassState()
                RedAndBlue(Modifier.behindGlass(glass))
                Box(Modifier.offset(50.dp, 30.dp).size(100.dp, 60.dp).liquidGlass(glass, spec = clear))
            }.use { page ->
                val frame = page.frames(count = 2).last()
                assertTrue(page.colorAt(frame, 70f, 60f).red > 0.95f, "$name: ${page.colorAt(frame, 70f, 60f)}")
                assertTrue(page.colorAt(frame, 130f, 60f).blue > 0.95f, "$name: ${page.colorAt(frame, 130f, 60f)}")
            }
        }

    @Test
    fun theEdgeShowsWhatIsFurtherIn() =
        withAndWithoutShaders { name, shaders ->
            Page(shaders) {
                val glass = rememberGlassState()
                RedAndBlue(Modifier.behindGlass(glass))
                // Its left edge is 10 dp left of the line between the colors.
                val spec = clear.copy(rim = 20.dp, bend = 40.dp)
                Box(Modifier.offset(90.dp, 20.dp).size(80.dp, 80.dp).liquidGlass(glass, RoundedCornerShape(4.dp), spec))
            }.use { page ->
                val frame = page.frames(count = 2).last()
                assertTrue(page.colorAt(frame, 91f, 60f).blue > 0.8f, "$name: ${page.colorAt(frame, 91f, 60f)}")
                assertTrue(page.colorAt(frame, 88f, 60f).red > 0.95f, "$name: changed something outside of the glass")
            }
        }

    @Test
    fun blurMixesTheColorsNextToEachOther() =
        withAndWithoutShaders { name, shaders ->
            Page(shaders) {
                val glass = rememberGlassState()
                RedAndBlue(Modifier.behindGlass(glass))
                Box(
                    Modifier
                        .offset(
                            50.dp,
                            30.dp,
                        ).size(100.dp, 60.dp)
                        .liquidGlass(glass, spec = clear.copy(blur = 16.dp)),
                )
            }.use { page ->
                val frame = page.frames(count = 2).last()
                val nearTheLine = page.colorAt(frame, 95f, 60f)
                assertTrue(nearTheLine.red in 0.3f..0.9f && nearTheLine.blue in 0.1f..0.7f, "$name: $nearTheLine")
            }
        }

    @Test
    fun blurDoesNotMoveThePicture() =
        withAndWithoutShaders { name, shaders ->
            for (blur in listOf(2, 4, 8, 16, 24)) {
                Page(shaders) {
                    val glass = rememberGlassState()
                    RedAndBlue(Modifier.behindGlass(glass))
                    Box(
                        Modifier
                            .offset(
                                30.dp,
                                20.dp,
                            ).size(140.dp, 80.dp)
                            .liquidGlass(glass, spec = clear.copy(blur = blur.dp)),
                    )
                }.use { page ->
                    val frame = page.frames(count = 2).last()
                    // Half red, half blue is where the line was. Found by looking for it.
                    val line = (60..140).minBy { abs(page.colorAt(frame, it.toFloat(), 60f).run { red - blue }) }
                    assertTrue(line in 99..101, "$name, blur of $blur dp: the line moved from 100 to $line")
                }
            }
        }

    @Test
    fun followsWhatMovesBehindItWithoutRecomposing() =
        withAndWithoutShaders { name, shaders ->
            // Once drawn by the marked element itself, and once in a layer of its own, which can change
            // without the marked element being drawn again.
            for (ownLayer in listOf(false, true)) {
                var shift by mutableFloatStateOf(0f)
                Page(shaders) {
                    val glass = rememberGlassState()
                    Box(Modifier.size(200.dp, 120.dp).behindGlass(glass)) {
                        val moves =
                            if (ownLayer) {
                                Modifier.graphicsLayer { translationX = shift }
                            } else {
                                Modifier.offset { IntOffset(shift.roundToInt(), 0) }
                            }
                        RedAndBlue(moves)
                    }
                    Box(Modifier.offset(50.dp, 30.dp).size(100.dp, 60.dp).liquidGlass(glass, spec = clear))
                }.use { page ->
                    val before = page.frames(count = 2).last()
                    assertTrue(page.colorAt(before, 120f, 60f).blue > 0.95f, name)
                    val composed = page.compositions
                    shift = 40f * Page.Scale
                    val after = page.frames(count = 2).last()
                    val color = page.colorAt(after, 120f, 60f)
                    assertTrue(color.red > 0.95f, "$name, own layer $ownLayer: still shows the old picture, $color")
                    assertEquals(composed, page.compositions, "$name, own layer $ownLayer: recomposed")
                }
            }
        }

    @Test
    fun showsWhatIsBehindItAfterItMoved() =
        withAndWithoutShaders { name, shaders ->
            for (ownLayer in listOf(false, true)) {
                var x by mutableFloatStateOf(10f)
                Page(shaders) {
                    val glass = rememberGlassState()
                    RedAndBlue(Modifier.behindGlass(glass))
                    val moves =
                        if (ownLayer) {
                            Modifier.graphicsLayer { translationX = x * density }
                        } else {
                            Modifier.offset { IntOffset((x * density).roundToInt(), 0) }
                        }
                    Box(moves.offset(y = 40.dp).size(40.dp).liquidGlass(glass, CircleShape, clear))
                }.use { page ->
                    page.frames(count = 2)
                    x = 150f
                    val color = page.colorAt(page.frames(count = 2).last(), 170f, 60f)
                    assertTrue(color.blue > 0.95f && color.red < 0.05f, "$name, own layer $ownLayer: $color")
                }
            }
        }

    @Test
    fun asksForNoFramesAtRest() =
        withAndWithoutShaders { name, shaders ->
            Page(shaders) {
                val glass = rememberGlassState()
                RedAndBlue(Modifier.behindGlass(glass))
                Box(Modifier.offset(50.dp, 30.dp).size(100.dp, 60.dp).liquidGlass(glass))
            }.use { page ->
                assertEquals(1, page.frames(count = 4).distinct().size, "$name: moves")
                assertFalse(page.wantsFrames, "$name: asks for frames")
            }
        }

    @Test
    fun staysInsideItsShape() =
        withAndWithoutShaders { name, shaders ->
            for (shape in listOf(CircleShape, RoundedCornerShape(0.dp), CutCornerShape(30.dp))) {
                val plain = Page { RedAndBlue() }.use { it.frames(count = 1).last() }
                Page(shaders) {
                    val glass = rememberGlassState()
                    RedAndBlue(Modifier.behindGlass(glass))
                    Box(
                        Modifier
                            .offset(
                                50.dp,
                                10.dp,
                            ).size(100.dp, 100.dp)
                            .liquidGlass(glass, shape, LiquidGlassDefaults.Frosted),
                    )
                }.use { page ->
                    val frame = page.frames(count = 2).last()
                    assertNotEquals(plain, frame, "$name, $shape: cannot be seen")
                    for ((x, y) in listOf(48f to 60f, 152f to 60f, 100f to 7f, 100f to 113f)) {
                        val index =
                            (page.bounds.left + x * Page.Scale).roundToInt() to
                                (page.bounds.top + y * Page.Scale).roundToInt()
                        assertEquals(
                            plain.colorAt(index.first, index.second),
                            frame.colorAt(index.first, index.second),
                            "$name, $shape: painted at $x, $y",
                        )
                    }
                }
            }
        }

    @Test
    fun switchedOffItIsNotThere() =
        withAndWithoutShaders { name, shaders ->
            val plain = Page { RedAndBlue() }.use { it.frames(count = 1).last() }
            var on by mutableStateOf(true)
            Page(shaders) {
                val glass = rememberGlassState()
                RedAndBlue(Modifier.behindGlass(glass))
                Box(Modifier.offset(50.dp, 30.dp).size(100.dp, 60.dp).liquidGlass(glass, enabled = on))
            }.use { page ->
                assertNotEquals(plain, page.frames(count = 2).last(), "$name: cannot be seen")
                on = false
                assertEquals(plain, page.frames(count = 2).last(), "$name: still there")
            }
        }

    @Test
    fun twoPanesShareOnePicture() =
        withAndWithoutShaders { name, shaders ->
            var second by mutableStateOf(true)
            Page(shaders) {
                val glass = rememberGlassState()
                RedAndBlue(Modifier.behindGlass(glass))
                Box(Modifier.offset(10.dp, 40.dp).size(40.dp).liquidGlass(glass, spec = clear))
                if (second) Box(Modifier.offset(150.dp, 40.dp).size(40.dp).liquidGlass(glass, spec = clear))
            }.use { page ->
                val both = page.frames(count = 2).last()
                assertTrue(page.colorAt(both, 30f, 60f).red > 0.95f && page.colorAt(both, 170f, 60f).blue > 0.95f, name)
                second = false
                val one = page.frames(count = 2).last()
                assertTrue(
                    page.colorAt(one, 30f, 60f).red > 0.95f,
                    "$name: the first one broke when the second one left",
                )
            }
        }

    @Test
    fun survivesThatThePictureBehindItComesAndGoes() =
        withAndWithoutShaders { name, shaders ->
            var behind by mutableStateOf(false)
            Page(shaders) {
                val glass = rememberGlassState()
                if (behind) RedAndBlue(Modifier.behindGlass(glass)) else Box(Modifier.size(200.dp, 120.dp))
                Box(Modifier.offset(150.dp, 40.dp).size(40.dp).liquidGlass(glass, spec = clear))
            }.use { page ->
                page.frames(count = 2)
                behind = true
                val shown = page.frames(count = 3).last()
                assertTrue(page.colorAt(shown, 170f, 60f).blue > 0.95f, "$name: did not notice the picture")
                behind = false
                val gone = page.frames(count = 3).last()
                assertEquals(Color.Black, page.colorAt(gone, 170f, 60f), "$name: still shows a picture that is gone")
            }
        }

    @Test
    fun insideOfItsOwnPictureItSaysWhatIsWrong() {
        val error =
            assertFailsWith<IllegalStateException> {
                Page {
                    val glass = rememberGlassState()
                    Box(
                        Modifier.size(200.dp, 120.dp).behindGlass(glass),
                    ) { Box(Modifier.size(40.dp).liquidGlass(glass)) }
                }.use { it.frames(count = 1) }
            }
        assertTrue("next to" in error.message.orEmpty(), error.message)
    }

    private fun Modifier.offset(y: Dp) = offset(0.dp, y)
}
