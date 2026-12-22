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
package dev.glint.compose.background

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dev.glint.checks.Frame
import dev.glint.checks.Page
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.assertTrue

/** The largest difference of any channel, from 0 to 1. */
internal infix fun Color.differenceTo(other: Color): Float =
    max(abs(red - other.red), max(abs(green - other.green), abs(blue - other.blue)))

/** How different two frames are on average. Looks at every third pixel, which is plenty for soft light. */
internal fun Frame.differenceTo(other: Frame, mirrored: Boolean = false): Float {
    var sum = 0f
    var count = 0
    for (y in 0 until height step 3) {
        for (x in 0 until width step 3) {
            sum += colorAt(x, y) differenceTo other.colorAt(if (mirrored) width - 1 - x else x, y)
            count++
        }
    }
    return sum / count
}

/** The middle of the element, in pixels. */
internal fun Page.centerOf(frame: Frame): Color = frame.colorAt(bounds.center.x.toInt(), bounds.center.y.toInt())

/**
 * Plays one loop of [effect], which has to last one second, and looks at the steps between frames.
 * Smooth motion speeds up and slows down gradually. A loop that does not close shows up as one step
 * that is much larger than the steps right before and after it.
 */
internal fun assertLoopsWithoutASeam(shaders: Boolean, effect: @Composable () -> Unit) {
    Page(shaders = shaders, content = effect).use { page ->
        val frames = page.frames(count = 44, step = 25)
        val steps = frames.zipWithNext { a, b -> a.differenceTo(b) }
        assertTrue(steps.min() > 0f, "it stands still for a moment (shaders: $shaders): $steps")
        val jump = steps.windowed(3).maxOf { (before, step, after) -> step / max(before, after) }
        // The effects stay below 1.15. Colors that miss their start by a tenth of a turn give 1.7.
        assertTrue(jump < 1.3f, "one step is $jump times its neighbors (shaders: $shaders): $steps")
    }
}

/** A right-to-left page has to show the mirror image, pixel by pixel. */
internal fun assertMirrorsInRtl(shaders: Boolean, effect: @Composable () -> Unit) {
    val leftToRight = Page(shaders = shaders, content = effect).use { it.frames(count = 3).last() }
    val rightToLeft = Page(shaders = shaders, rtl = true, content = effect).use { it.frames(count = 3).last() }
    assertTrue(leftToRight.differenceTo(rightToLeft) > 0.005f, "both directions look the same (shaders: $shaders)")
    val gap = leftToRight.differenceTo(rightToLeft, mirrored = true)
    assertTrue(gap < 0.004f, "is not a mirror image, off by $gap (shaders: $shaders)")
}
