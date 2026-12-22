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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.dp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.checks.checkOneShotEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** A red card of 160 x 100 dp on a black page. Every case ends with the same question: is it back at rest? */
@OptIn(ExperimentalGlintApi::class)
class TiltTest {
    private lateinit var tilt: TiltState
    private var enabled by mutableStateOf(true)

    @Composable
    private fun Card(spec: TiltSpec = TiltDefaults.Spec, inside: Modifier = Modifier) {
        tilt = rememberTiltState()
        Box(
            Modifier
                .tilt(tilt, spec, enabled)
                .size(160.dp, 100.dp)
                .background(Color.Red)
                .then(inside),
        )
    }

    private fun Page.settle(): Frame = frames(count = 160).last()

    private fun assertAtRest(page: Page, before: Frame) {
        val end = page.settle()
        assertEquals(Triple(0f, 0f, 0f), Triple(tilt.x, tilt.y, tilt.lift))
        assertEquals(before, end, "looks different from before the touch")
        assertFalse(page.wantsFrames, "still asks for frames")
    }

    /** How many pixels of this column belong to the card. */
    private fun Frame.redIn(x: Int): Int = (0 until height).count { colorAt(x, it).red > 0.5f }

    private fun Frame.leftAndRight(): Pair<Int, Int> {
        val columns = (0 until width).filter { redIn(it) > 40 }
        return redIn(columns.first() + 6) to redIn(columns.last() - 6)
    }

    @Test
    fun keepsEveryPromiseOfAnEffect() =
        checkOneShotEffect(
            bleed = 12.dp,
            start = {
                press(150f, 10f)
                frames(count = 6)
                move(20f, 90f)
                frames(count = 6)
                release(20f, 90f)
            },
        ) { Card() }

    @Test
    fun theTouchedSideSinksAway() {
        Page { Card() }.use { page ->
            page.press(150f, 50f)
            val (left, right) = page.settle().leftAndRight()
            assertTrue(right < left - 6, "right side is $right px high, left side $left px")
            assertFalse(page.wantsFrames, "a finger that holds still needs no frames")
            page.move(10f, 50f)
            val (left2, right2) = page.settle().leftAndRight()
            assertTrue(left2 < right2 - 6, "after moving over: left $left2 px, right $right2 px")
        }
    }

    @Test
    fun aNegativeAngleRaisesTheTouchedSide() {
        Page { Card(TiltSpec(maxAngle = -14f)) }.use { page ->
            page.press(150f, 50f)
            val (left, right) = page.settle().leftAndRight()
            assertTrue(right > left + 6, "right side is $right px high, left side $left px")
        }
    }

    @Test
    fun followsTheFingerInRightToLeftToo() {
        val frames =
            listOf(false, true).map { rtl ->
                Page(rtl = rtl) { Card() }.use { page ->
                    page.press(150f, 20f)
                    page.settle().also { assertTrue(tilt.x > 0.8f, "leans to ${tilt.x}") }
                }
            }
        assertEquals(frames[0], frames[1], "a finger is where it is, whatever the language")
    }

    @Test
    fun aClickableCardTiltsAndIsStillClicked() {
        var clicks = 0
        Page { Card(inside = Modifier.clickable(null, null) { clicks++ }) }.use { page ->
            val before = page.settle()
            page.press(140f, 50f)
            page.frames(count = 6)
            assertTrue(tilt.lift > 0.1f, "did not answer the touch")
            page.release(140f, 50f)
            assertAtRest(page, before)
            assertEquals(1, clicks)
        }
    }

    @Test
    fun aListThatStartsToScrollTakesTheFingerAway() {
        val scroll = ScrollState(0)
        Page { InAList(scroll) }.use { page ->
            page.press(80f, 90f)
            page.frames(count = 4)
            assertTrue(tilt.lift > 0f, "did not answer the touch")
            repeat(8) {
                page.move(80f, 90f - it * 8f)
                page.frames(count = 1)
            }
            // The finger is still down here.
            page.settle()
            assertTrue(scroll.value > 0, "the list did not scroll")
            assertEquals(0f, tilt.lift, "the card should have let go")
            page.release(80f, 34f)
            page.settle()
            assertEquals(Triple(0f, 0f, 0f), Triple(tilt.x, tilt.y, tilt.lift))
        }
    }

    @Test
    fun aFingerThatOnlyStopsAMovingListDoesNotTilt() {
        val scroll = ScrollState(0)
        Page { InAList(scroll) }.use { page ->
            page.press(80f, 90f)
            repeat(6) {
                page.move(80f, 90f - it * 14f)
                page.frames(count = 1)
            }
            page.release(80f, 20f)
            page.frames(count = 3)
            val still = scroll.value
            page.frames(count = 1)
            assertNotEquals(still, scroll.value, "the list should still be moving")
            page.press(80f, 60f)
            val caught = scroll.value
            page.settle()
            assertEquals(caught, scroll.value, "the finger should have stopped the list")
            assertEquals(0f, tilt.lift, "this finger was meant for the list")
            page.release(80f, 60f)
        }
    }

    /** All cards share one state, so it does not matter which of them is under the finger. */
    @Composable
    private fun InAList(scroll: ScrollState) {
        tilt = rememberTiltState()
        Column(Modifier.size(160.dp, 120.dp).verticalScroll(scroll)) {
            repeat(12) { Box(Modifier.tilt(tilt).size(160.dp, 100.dp).background(Color.Red)) }
        }
    }

    @Test
    fun comesBackWhenDisabledWhileHeld() {
        Page { Card() }.use { page ->
            val before = page.settle()
            page.press(150f, 10f)
            page.frames(count = 10)
            enabled = false
            page.frames(count = 1)
            assertAtRest(page, before)
            page.move(20f, 20f)
            assertAtRest(page, before)
        }
    }

    @Test
    fun comesBackWhenRemovedWhileHeld() {
        lateinit var outer: TiltState
        var shown by mutableStateOf(true)
        Page {
            outer = rememberTiltState()
            Box(Modifier.size(160.dp, 100.dp)) {
                if (shown) Box(Modifier.tilt(outer).size(160.dp, 100.dp).background(Color.Red))
            }
        }.use { page ->
            val before = page.settle()
            page.press(150f, 10f)
            page.frames(count = 10)
            assertTrue(outer.lift > 0.5f)
            shown = false
            page.settle()
            assertEquals(0f, outer.lift, "nobody would ever see the release of this touch")
            shown = true
            assertEquals(before, page.settle())
        }
    }

    @Test
    fun anAppCanMoveItWithoutAFinger() {
        Page { Card() }.use { page ->
            val before = page.settle()
            tilt.tiltTo(3f, -3f)
            page.settle()
            assertEquals(1f to -1f, tilt.x to tilt.y, "values past the edge should stop at the edge")
            tilt.release()
            assertAtRest(page, before)
        }
    }

    /** The last frame of a movement and a new target can meet. The new target must not be forgotten. */
    @Test
    fun aNewTargetIsNeverForgotten() {
        for (wait in 1..90) {
            Page { Card() }.use { page ->
                tilt.tiltTo(1f, 0f)
                page.frames(count = wait)
                tilt.release()
                page.settle()
                assertEquals(0f, tilt.x, "was let go after $wait frames")
            }
        }
    }

    @Test
    fun reducedMotionOnlyLifts() {
        Page(reduceMotion = true) { Card() }.use { page ->
            val before = page.settle()
            page.press(150f, 20f)
            val held = page.frames(count = 1).last()
            val (left, right) = held.leftAndRight()
            assertEquals(left, right, "should not turn")
            assertTrue(left > 200, "should be a little larger than 200 px, was $left")
            assertEquals(held, page.settle(), "should be there at once")
            assertFalse(page.wantsFrames)
            page.release(150f, 20f)
            assertAtRest(page, before)
        }
    }

    @Test
    fun aMouseTiltsItByHovering() =
        withMouse(content = { Card() }) {
            send(PointerEventType.Move, 150f, 50f)
            settle()
            assertTrue(tilt.x > 0.8f, "leans to ${tilt.x} with the mouse at the right edge")
            send(PointerEventType.Press, 150f, 50f)
            send(PointerEventType.Release, 150f, 50f)
            settle()
            assertTrue(tilt.x > 0.8f, "a click should not end the hover")
            send(PointerEventType.Move, 250f, 150f)
            settle()
            assertEquals(0f, tilt.lift, "the mouse has left")
            // Press inside, let go outside: there is no second event that says the mouse has left.
            send(PointerEventType.Move, 100f, 50f)
            send(PointerEventType.Press, 100f, 50f)
            send(PointerEventType.Move, 250f, 150f)
            settle()
            send(PointerEventType.Release, 250f, 150f)
            settle()
            assertEquals(0f, tilt.lift, "the button was let go outside of the card")
        }

    @Test
    fun comesBackWhenRemovedUnderTheMouse() {
        lateinit var outer: TiltState
        var shown by mutableStateOf(true)
        withMouse(
            content = {
                outer = rememberTiltState()
                if (shown) Box(Modifier.tilt(outer).size(160.dp, 100.dp))
            },
        ) {
            send(PointerEventType.Move, 150f, 50f)
            settle()
            assertTrue(outer.lift > 0.9f)
            shown = false
            settle()
            assertEquals(0f, outer.lift)
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    private class MousePage(
        private val scene: ImageComposeScene,
    ) {
        private var now = 0L

        fun send(
            type: PointerEventType,
            x: Float,
            y: Float,
        ) {
            scene.sendPointerEvent(type, Offset(x, y), timeMillis = now, type = PointerType.Mouse)
        }

        fun settle() =
            repeat(160) {
                now += 16
                Snapshot.sendApplyNotifications()
                scene.render(now * 1_000_000).close()
            }
    }

    /** One pixel per dp, with the card in the top left corner of a larger page. */
    @OptIn(ExperimentalComposeUiApi::class)
    private fun withMouse(content: @Composable () -> Unit, check: MousePage.() -> Unit) {
        val scene = ImageComposeScene(320, 200, content = content)
        try {
            MousePage(scene).apply { settle() }.check()
        } finally {
            scene.close()
        }
    }
}
