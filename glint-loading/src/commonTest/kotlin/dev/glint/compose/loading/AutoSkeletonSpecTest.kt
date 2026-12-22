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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class AutoSkeletonSpecTest {
    @Test
    fun everyFieldTakesPartInEquality() {
        val spec = AutoSkeletonSpec()
        assertEquals(spec, spec.copy())
        assertEquals(spec.hashCode(), spec.copy().hashCode())
        assertNotEquals(spec, spec.copy(color = Color.Red))
        assertNotEquals(spec, spec.copy(cornerRadius = 1.dp))
        assertNotEquals(spec, spec.copy(shimmer = null))
        assertNotEquals(spec, spec.copy(fade = 1.seconds))
    }

    @Test
    fun badValuesAreRejectedByName() {
        assertContains(rejected { AutoSkeletonSpec(cornerRadius = (-1).dp) }, "cornerRadius")
        assertContains(rejected { AutoSkeletonSpec(fade = (-5).milliseconds) }, "fade")
        assertContains(rejected { AutoSkeletonSpec(fade = Duration.INFINITE) }, "fade")
    }

    /** The old default was a see-through black, which nobody could see on a dark page. */
    @Test
    fun theDefaultColorShowsOnLightAndDarkPages() {
        for (page in listOf(Color.White, Color.Black, Color(0xFF121212))) {
            val block = SkeletonDefaults.PlaceholderColor.compositeOver(page)
            val difference = abs(brightness(block) - brightness(page))
            assertTrue(difference > 0.08f, "on $page the block differs by only $difference")
        }
    }

    @Test
    fun linesAreCountedFromTheBaselines() {
        // Three lines of 24, standing at 19, 43 and 67.
        assertEquals(Lines(3, 24f), linesOf(height = 72, firstBaseline = 19, lastBaseline = 67))
        assertEquals(Lines(1, 24f), linesOf(height = 24, firstBaseline = 19, lastBaseline = 19))
        // Generous line height: the letters sit low, but it is still one line.
        assertEquals(1, linesOf(height = 40, firstBaseline = 26, lastBaseline = 26).count)
        // Noto Sans in 20 sp with lines of 24 sp. The first and the last line stick out of their 24.
        assertEquals(Lines(3, 25f), linesOf(height = 75, firstBaseline = 21, lastBaseline = 69))
    }

    @Test
    fun aBoxTallerThanItsTextDoesNotAddLines() {
        assertEquals(1, linesOf(height = 200, firstBaseline = 19, lastBaseline = 19).count)
        assertEquals(Lines(2, 24f), linesOf(height = 200, firstBaseline = 19, lastBaseline = 43))
    }

    // Closer to what an eye sees than luminance, which calls all dark greys the same.
    private fun brightness(color: Color) = (color.red + color.green + color.blue) / 3f

    private fun rejected(block: () -> Unit): String =
        assertFailsWith<IllegalArgumentException> {
            block()
        }.message.orEmpty()
}
