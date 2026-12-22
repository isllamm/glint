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
package dev.glint.compose.particles

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.checks.checkOneShotEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalGlintApi::class)
class ParticleEffectChecks {
    private val state = ConfettiState()

    @Test
    fun confetti() =
        checkOneShotEffect(start = { tap(70f, 50f) }) {
            Box(Modifier.size(140.dp, 100.dp).confetti(state).clickable(null, null) { state.burst() })
        }

    @Test
    fun celebration() =
        checkOneShotEffect(start = { state.celebrate() }) {
            Box(Modifier.size(140.dp, 100.dp).confetti(state, ConfettiDefaults.Gold))
        }

    /** Pieces that fade in start invisible. That must not look like the end of the run. */
    @Test
    fun reducedMotionShowsStillPieces() =
        page(reduceMotion = true) {
            val before = frames(count = 2).last()
            state.burst()
            frames(count = 30)
            val first = frames(count = 1).last()
            assertNotEquals(before, first, "nothing to see")
            assertEquals(first, frames(count = 10).last(), "the pieces moved")
        }

    @Test
    fun aSecondThrowDoesNotStopTheFirst() =
        page {
            val before = frames(count = 2).last()
            state.burst(count = 100)
            val first = painted(frames(count = 25).last(), before)
            state.burst(count = 100)
            val both = painted(frames(count = 3).last(), before)
            assertTrue(both > first, "$both painted pixels after a second throw, $first before it")
        }

    @Test
    fun rightToLeftThrowsFromTheOtherSide() {
        fun paintedOnTheLeft(rtl: Boolean): Boolean {
            val page = Page(rtl = rtl) { Target() }
            val before = page.frames(count = 2).last()
            state.burst(origin = Offset(0f, 1f), angle = 60f, spread = 30f)
            val frame = page.frames(count = 12).last()
            page.close()
            val left = painted(frame, before, 0 until frame.width / 2)
            return left > painted(frame, before, frame.width / 2 until frame.width)
        }
        assertTrue(paintedOnTheLeft(rtl = false))
        assertTrue(!paintedOnTheLeft(rtl = true))
    }

    /** Usually the content is a whole screen, far too much to draw again in every frame. */
    @Test
    fun theContentIsNotDrawnAgain() {
        var draws = 0
        page(content = { Box(Modifier.size(140.dp, 100.dp).confetti(state).drawBehind { draws++ }) }) {
            frames(count = 2)
            val before = draws
            state.burst()
            frames(count = 20)
            assertEquals(before, draws)
        }
    }

    @Test
    fun newSettingsMayArriveInMidAir() {
        var spec by mutableStateOf(ConfettiDefaults.Spec)
        page(content = { Target(spec) }) {
            val before = frames(count = 2).last()
            state.celebrate()
            frames(count = 20)
            spec = ConfettiSpec(colors = listOf(Color.White), shapes = listOf(ConfettiShape.Star))
            assertNotEquals(before, frames(count = 2).last())
        }
    }

    @Test
    fun aThrowEndsWhenItsElementLeaves() =
        page {
            val before = frames(count = 2).last()
            state.burst()
            frames(count = 20)
            present = false
            frames(count = 2)
            assertTrue(!wantsFrames)
            present = true
            assertEquals(before, frames(count = 3).last(), "the old throw came back")
            assertTrue(!wantsFrames)
        }

    @Composable
    private fun Target(spec: ConfettiSpec = ConfettiDefaults.Spec) {
        Box(Modifier.size(140.dp, 100.dp).confetti(state, spec).background(Color.DarkGray))
    }

    private fun page(
        reduceMotion: Boolean = false,
        content: @Composable () -> Unit = { Target() },
        block: Page.() -> Unit,
    ) = Page(reduceMotion = reduceMotion, content = content).use(block)

    private fun painted(
        frame: Frame,
        before: Frame,
        columns: IntRange = 0 until frame.width,
    ): Int = (0 until frame.height).sumOf { y -> columns.count { x -> frame.colorAt(x, y) != before.colorAt(x, y) } }
}
