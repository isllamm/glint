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
package dev.glint.compose.text

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalGlintApi::class, ExperimentalTestApi::class)
class RollingNumberTest {
    private val style = TextStyle(color = Color.White, fontSize = 30.sp)

    @Test
    fun endsLikeANumberThatWasAlwaysThere() {
        for ((from, to) in listOf(999 to 1_000, 1_000 to 999, 19 to 20, -3 to 3, 123_456 to 7)) {
            val value = mutableStateOf(from)
            Page { RollingNumber(value.value, style = style) }.use { page ->
                value.value = to
                val moving = page.frames(count = 100)
                assertTrue(moving.distinct().size > 10, "$from to $to does not roll")
                assertEquals(picture { RollingNumber(to, style = style) }, moving.last(), "$from to $to")
            }
        }
    }

    @Test
    fun endsRightWhenNumbersComeQuickly() {
        val value = mutableStateOf(0)
        Page { RollingNumber(value.value, style = style) }.use { page ->
            for (i in 1..60) {
                value.value = i * 37 % 1_200
                page.frames(count = 1)
            }
            value.value = 1_024
            assertEquals(picture { RollingNumber(1_024, style = style) }, page.frames(count = 100).last())
        }
    }

    /** Every digit is drawn on its own, so its place, its order and its baseline can all be wrong. */
    @Test
    fun looksLikePlainTextAtRest() {
        for (text in listOf("1,250.75 EGP", "-$17", "١٬٢٥٠٫٧٥ ج.م.", "(42%)")) {
            val plain = picture { BasicText(text, style = style.withOwnDirection()) }
            val rolling = picture { RollingNumber(1L, style = style, format = { text }) }
            val different = differentPixels(plain, rolling)
            assertTrue(different < 40, "\"$text\" has $different pixels that differ from plain text")
        }
    }

    @Test
    fun screenReadersGetTheFinalValue() =
        runComposeUiTest {
            val value = mutableStateOf(1_250)
            setContent { RollingNumber(value.value, style = style, format = { "$it EGP" }) }
            onNodeWithText("1250 EGP").assertExists()
            mainClock.autoAdvance = false
            value.value = 1_307
            mainClock.advanceTimeBy(100)
            onNodeWithText("1307 EGP").assertExists()
        }

    private fun differentPixels(one: Frame, other: Frame): Int {
        var count = 0
        for (y in 0 until one.height) {
            for (x in 0 until one.width) {
                if (abs(one.colorAt(x, y).red - other.colorAt(x, y).red) > 0.3f) count++
            }
        }
        return count
    }
}
