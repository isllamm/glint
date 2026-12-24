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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import dev.glint.checks.Frame
import dev.glint.checks.KeptForLater
import dev.glint.checks.Page
import dev.glint.compose.core.AnimatedEffectNode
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

    /** Menus, popups and dialogs are windows of their own, with their own zero point. */
    private val windows =
        mapOf<String, @Composable (@Composable () -> Unit) -> Unit>(
            "popup" to { content ->
                Popup(offset = IntOffset(50 * Page.Scale, 30 * Page.Scale)) { content() }
            },
            "dialog" to { content -> Dialog(onDismissRequest = {}) { content() } },
        )

    /** A dialog fades in. */
    private fun Page.opened(): Frame = frames(count = 40).last()

    @Test
    fun showsWhatIsBehindItsWindow() =
        withAndWithoutShaders { name, shaders ->
            for ((window, open) in windows) {
                val plain = Page { RedAndBlue() }.use { it.frames(count = 1).last() }
                Page(shaders) {
                    val glass = rememberGlassState()
                    RedAndBlue(Modifier.behindGlass(glass))
                    open {
                        val half = clear.copy(tint = Color.Green.copy(alpha = 0.5f))
                        Box(Modifier.size(100.dp, 60.dp).liquidGlass(glass, RoundedCornerShape(4.dp), half))
                    }
                }.use { page ->
                    val frame = page.opened()
                    assertNotEquals(plain, frame, "$name, $window: cannot be seen")
                    val left = page.colorAt(frame, 98f, 60f)
                    val right = page.colorAt(frame, 102f, 60f)
                    assertTrue(left.red > 0.3f && left.blue < 0.05f && left.green > 0.3f, "$name, $window: left $left")
                    assertTrue(
                        right.blue > 0.3f && right.red < 0.05f && right.green > 0.3f,
                        "$name, $window: right $right",
                    )
                    assertFalse(page.wantsFrames, "$name, $window: asks for frames")
                }
            }
        }

    @Test
    fun inAWindowItFollowsWhatHappensBehindIt() =
        withAndWithoutShaders { name, shaders ->
            for ((window, open) in windows) {
                var shift by mutableFloatStateOf(0f)
                var blueInstead by mutableStateOf(false)
                Page(shaders) {
                    val glass = rememberGlassState()
                    Box(Modifier.size(200.dp, 120.dp).background(Color.Black)) {
                        Box(Modifier.offset { IntOffset(shift.roundToInt(), 0) }.behindGlass(glass)) {
                            RedAndBlue()
                            if (blueInstead) Box(Modifier.size(200.dp, 120.dp).background(Color.Blue))
                        }
                    }
                    open { Box(Modifier.size(100.dp, 60.dp).liquidGlass(glass, RoundedCornerShape(4.dp), clear)) }
                }.use { page ->
                    val before = page.colorAt(page.opened(), 90f, 60f)
                    assertTrue(before.red > 0.95f && before.blue < 0.05f, "$name, $window: $before")
                    shift = -40f * Page.Scale
                    val moved = page.colorAt(page.frames(count = 3).last(), 90f, 60f)
                    assertTrue(moved.blue > 0.95f && moved.red < 0.05f, "$name, $window: did not follow a move, $moved")
                    shift = 0f
                    page.frames(count = 3)
                    blueInstead = true
                    val changed = page.colorAt(page.frames(count = 3).last(), 90f, 60f)
                    assertTrue(
                        changed.blue > 0.95f && changed.red < 0.05f,
                        "$name, $window: shows an old picture, $changed",
                    )
                }
            }
        }

    /** The most natural place for a menu is next to the button that opens it, so inside of the picture. */
    @Test
    fun aWindowCanBeOpenedFromInsideOfThePicture() =
        withAndWithoutShaders { name, shaders ->
            for ((window, open) in windows) {
                Page(shaders) {
                    val glass = rememberGlassState()
                    Box(Modifier.behindGlass(glass)) {
                        RedAndBlue()
                        open { Box(Modifier.size(100.dp, 60.dp).liquidGlass(glass, RoundedCornerShape(4.dp), clear)) }
                    }
                }.use { page ->
                    val frame = page.opened()
                    assertTrue(page.colorAt(frame, 98f, 60f).red > 0.95f, "$name, $window")
                    assertTrue(page.colorAt(frame, 102f, 60f).blue > 0.95f, "$name, $window")
                    assertFalse(page.wantsFrames, "$name, $window: asks for frames")
                }
            }
        }

    /**
     * On a phone every window is drawn on its own, and only when it asks for that. Here all windows of one
     * [Page] are drawn together, so two pages with the same glass stand in for the page and its window.
     */
    private fun onAPhone(
        shaders: Boolean,
        windowFirst: Boolean,
        page: @Composable (GlassState) -> Unit,
        shown: () -> Boolean = { true },
        check: (page: Page, window: Page, colorBehind: () -> Color) -> Unit,
    ) {
        val glass = GlassState()
        val below = Page(shaders) { page(glass) }
        val window =
            Page(shaders) {
                KeptForLater(shown()) {
                    Box(Modifier.size(40.dp).liquidGlass(glass, RoundedCornerShape(4.dp), clear))
                }
            }
        var last = window.firstFrames.last()

        fun tick() {
            for (it in if (windowFirst) listOf(window, below) else listOf(below, window)) {
                if (it.wantsFrames) it.frames(count = 1).last().also { frame -> if (it === window) last = frame }
            }
        }
        check(below, window) {
            repeat(8) { tick() }
            window.colorAt(last, 20f, 20f)
        }
        below.close()
        window.close()
    }

    @Test
    fun inAnotherWindowItFollowsAListThatScrolls() =
        withAndWithoutShaders { name, shaders ->
            for (windowFirst in listOf(false, true)) {
                val list = LazyListState()
                val rows = listOf(Color.Red, Color.Blue, Color.Green)
                onAPhone(
                    shaders = shaders,
                    windowFirst = windowFirst,
                    page = { glass ->
                        Box(Modifier.size(200.dp, 100.dp).behindGlass(glass)) {
                            LazyColumn(state = list) {
                                items(30) { Box(Modifier.size(200.dp, 100.dp).background(rows[it % 3])) }
                            }
                        }
                    },
                ) { page, window, colorBehind ->
                    val what = "$name, window first: $windowFirst"
                    assertEquals(Color.Red, colorBehind(), what)
                    list.dispatchRawDelta(100f * Page.Scale)
                    assertEquals(Color.Blue, colorBehind(), "$what: does not follow the list")
                    assertFalse(page.wantsFrames || window.wantsFrames, "$what: asks for frames at rest")
                    list.dispatchRawDelta(100f * Page.Scale)
                    assertEquals(Color.Green, colorBehind(), "$what: does not follow the list any more")
                    assertFalse(page.wantsFrames || window.wantsFrames, "$what: asks for frames at rest")
                }
            }
        }

    @Test
    fun inAnotherWindowItFollowsAnEffectThatChangesNoState() =
        withAndWithoutShaders { name, shaders ->
            for (windowFirst in listOf(false, true)) {
                val lamp = Lamp()
                onAPhone(
                    shaders = shaders,
                    windowFirst = windowFirst,
                    page = { glass ->
                        // In a layer of its own, like a row of a list. The picture itself is not drawn again.
                        Box(Modifier.behindGlass(glass)) {
                            Box(Modifier.size(200.dp, 100.dp).graphicsLayer().then(lamp))
                        }
                    },
                ) { page, window, colorBehind ->
                    val what = "$name, window first: $windowFirst"
                    assertEquals(Color.Red, colorBehind(), what)
                    lamp.node.shine(Color.Blue)
                    assertEquals(Color.Blue, colorBehind(), "$what: shows an old picture")
                    assertFalse(page.wantsFrames || window.wantsFrames, "$what: asks for frames at rest")
                }
            }
        }

    /**
     * When a layer moves, Android redraws only the first window that shows it. With glass in another window
     * the page beside it would stand still, and so would the glass on the page.
     */
    @Test
    fun inAnotherWindowItHasThePageDrawnAgainToo() =
        withAndWithoutShaders { name, shaders ->
            for (windowFirst in listOf(false, true)) {
                var shift by mutableFloatStateOf(40f * Page.Scale)
                var pictures = 0
                var panes = 0
                onAPhone(
                    shaders = shaders,
                    windowFirst = windowFirst,
                    page = { glass ->
                        Box(Modifier.behindGlass(glass).drawBehind { pictures++ }) {
                            RedAndBlue(Modifier.graphicsLayer { translationX = shift })
                        }
                        // In a layer of its own, as below a shadow. The picture is drawn again without it.
                        val bar = Modifier.graphicsLayer().liquidGlass(glass, CircleShape, clear)
                        Box(bar.drawBehind { panes++ }.size(40.dp))
                    },
                ) { page, window, colorBehind ->
                    val what = "$name, window first: $windowFirst"
                    assertEquals(Color.Red, colorBehind(), what)
                    val before = pictures to panes
                    shift = -40f * Page.Scale
                    assertEquals(Color.Blue, colorBehind(), "$what: did not follow a move")
                    assertTrue(pictures > before.first, "$what: the page would stand still")
                    assertTrue(panes > before.second, "$what: the glass on the page would stand still")
                    assertFalse(page.wantsFrames || window.wantsFrames, "$what: asks for frames at rest")
                }
            }
        }

    /** A dialog can hold a list too, and a list keeps its rows for later. */
    @Test
    fun inAnotherWindowItRestsWhileNobodySeesIt() =
        withAndWithoutShaders { name, shaders ->
            var shown by mutableStateOf(true)
            var color by mutableStateOf(Color.Red)
            onAPhone(
                shaders = shaders,
                windowFirst = false,
                page = { glass -> Box(Modifier.size(200.dp, 100.dp).behindGlass(glass).background(color)) },
                shown = { shown },
            ) { page, window, colorBehind ->
                assertEquals(Color.Red, colorBehind(), name)
                shown = false
                window.frames(count = 4)
                color = Color.Blue
                page.frames(count = 4)
                assertFalse(window.wantsFrames, "$name: asks for frames although nobody sees it")
                shown = true
                assertEquals(Color.Blue, colorBehind(), "$name: shows an old picture when it comes back")
                color = Color.Green
                assertEquals(Color.Green, colorBehind(), "$name: does not follow any more after it came back")
            }
        }

    /** Changes its color with its next frame. It keeps that in a plain field, like every effect in Glint. */
    private class Lamp : ModifierNodeElement<LampNode>() {
        lateinit var node: LampNode

        override fun create() = LampNode().also { node = it }

        override fun update(node: LampNode) = Unit

        override fun equals(other: Any?) = this === other

        override fun hashCode() = 0

        override fun InspectorInfo.inspectableProperties() = Unit
    }

    private class LampNode :
        AnimatedEffectNode(),
        DrawModifierNode {
        private var color = Color.Red
        private var next = Color.Red

        override val effectEnabled: Boolean get() = color != next

        fun shine(newColor: Color) {
            next = newColor
            restart()
        }

        override fun onFrame(frameTimeNanos: Long) {
            color = next
            invalidateDraw()
            restart()
        }

        override fun onStaticState() = Unit

        override fun ContentDrawScope.draw() = drawRect(color)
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
