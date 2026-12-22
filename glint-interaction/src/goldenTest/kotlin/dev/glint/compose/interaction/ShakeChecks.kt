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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReusableContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
class ShakeChecks {
    private var problem by mutableStateOf<Any?>(null)

    @Test
    fun everyPreset() {
        for (spec in listOf(ShakeDefaults.Spec, ShakeDefaults.Gentle, ShakeDefaults.Strong)) {
            problem = 0
            checkOneShotEffect(
                bleed = spec.distance,
                within = 2f,
                start = { problem = problem as Int + 1 },
            ) { Field(spec) }
        }
    }

    @Test
    fun aScreenThatOpensWithAnErrorStaysQuiet() {
        problem = "Wrong password"
        Page { Field() }.use { page ->
            assertEquals(1, page.firstFrames.distinct().size)
            assertTrue(!page.wantsFrames)
        }
    }

    @Test
    fun anErrorTextShakesAndClearingItDoesNot() =
        Page { Field() }.use { page ->
            val before = page.frames(count = 2).last()
            problem = "Wrong password"
            assertTrue(page.frames(count = 5).any { it != before }, "a new error did not shake")
            page.frames(count = 60)
            problem = null
            assertEquals(listOf(before), page.frames(count = 8).distinct(), "shook when the error was gone")
        }

    /** A list gives the node of a row that scrolled away to a new row, together with its state. */
    @Test
    fun aReusedRowDoesNotShake() {
        var row by mutableStateOf(0)
        Page {
            ReusableContent(row) { Box(Modifier.size(40.dp).shake("Row $row").background(Color.Red)) }
        }.use { page ->
            val before = page.frames(count = 2).last()
            row = 1
            assertEquals(listOf(before), page.frames(count = 6).distinct(), "the new row shook by itself")
            assertTrue(!page.wantsFrames)
        }
    }

    @Test
    fun theFirstSwingIsMirroredInRightToLeft() {
        for (rtl in listOf(false, true)) {
            problem = null
            Page(rtl = rtl) { Field() }.use { page ->
                val before = left(page.frames(count = 2).last())
                problem = "Wrong password"
                val moved = left(page.frames(count = 3).last()) - before
                assertTrue(if (rtl) moved < 0 else moved > 0, "moved $moved pixels with rtl = $rtl")
            }
        }
    }

    /** One wrong try after the other must look like one long shake, without a jump in between. */
    @Test
    fun aSecondMistakeCarriesOnFromWhereItIs() {
        for (wait in listOf(20, 45, 90, 160)) {
            problem = null
            Page { Field(ShakeDefaults.Strong) }.use { page ->
                val before = page.frames(count = 2).last()
                problem = 1
                var last = left(page.frames(count = wait, step = 1).last())
                assertNotEquals(left(before), last, "did not move at all")
                problem = 2
                for (frame in page.frames(count = 40, step = 1)) {
                    val now = left(frame)
                    assertTrue(abs(now - last) <= 5, "jumped from $last to $now after $wait milliseconds")
                    last = now
                }
                assertEquals(before, page.frames(count = 60, step = 20).last())
                assertTrue(!page.wantsFrames)
            }
        }
    }

    @Test
    fun reducedMotionDimsItAndKeepsItInPlace() =
        Page(reduceMotion = true) { Field() }.use { page ->
            val before = page.frames(count = 2).last()
            problem = "Wrong password"
            val frames = page.frames(count = 45)
            assertEquals(setOf(left(before)), frames.map { left(it) }.toSet(), "it moved")
            val darkest = frames.minOf { it.colorAt(it.width / 2, it.height / 2).red }
            assertTrue(darkest in 0.3f..0.6f, "dimmed to $darkest")
            assertEquals(before, frames.last())
        }

    @Test
    fun takenAwayWhileItShakes() =
        Page { Field() }.use { page ->
            val before = page.frames(count = 2).last()
            problem = "Wrong password"
            page.frames(count = 4)
            page.present = false
            page.frames(count = 3)
            assertTrue(!page.wantsFrames)
            page.present = true
            assertEquals(listOf(before), page.frames(count = 5).distinct())
        }

    @Composable
    private fun Field(spec: ShakeSpec = ShakeDefaults.Spec) {
        Box(Modifier.size(120.dp, 40.dp).shake(problem, spec).background(Color.Red))
    }

    /** The first pixel of the field on the middle line. */
    private fun left(frame: Frame): Int =
        (0 until frame.width).first { x -> frame.colorAt(x, frame.height / 2) != Color.Black }
}
