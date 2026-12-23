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

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * An Arabic letter looks different at the end of a word than in the middle. An effect that adds one
 * letter after the other therefore draws shapes that are not in the finished text.
 *
 * White text on black makes that easy to find: while the text appears, no pixel may ever be
 * brighter than it is in the end.
 */
@OptIn(ExperimentalGlintApi::class)
class LettersKeepTheirShapeTest {
    private val style = TextStyle(color = Color.White, fontSize = 22.sp)

    // As high as the finished text, so that the first line does not move when the last one arrives.
    private val area = Modifier.size(230.dp, 130.dp)
    private val texts =
        listOf(
            "كل حرف في مكانه، والحروف متصلة ببعضها",
            "السَّلامُ عليكم في 2026 مع Compose يا أصدقاء",
            "Every letter in its place, and no word ever jumps",
        )

    @Test
    fun whileTyping() {
        for (text in texts) {
            Page { TypewriterText(text, area, style, TypewriterDefaults.WithoutCursor) }.use { page ->
                assertAppears(text, page.firstFrames + page.frames(count = 280))
            }
        }
    }

    @Test
    fun whileStreaming() {
        for (text in texts) {
            val arrived = mutableStateOf("")
            Page { StreamingText(arrived.value, area, style) }.use { page ->
                val frames =
                    text.indices.step(4).flatMap {
                        // Slow enough that half a word would be seen, if it did not wait for its other half.
                        arrived.value = text.take(it)
                        page.frames(count = 5)
                    }
                arrived.value = text
                assertAppears(text, frames + page.frames(count = 80))
            }
        }
    }

    private fun assertAppears(text: String, frames: List<Frame>) {
        val plain = picture { BasicText(text, area, style.withOwnDirection()) }
        assertEquals(plain, frames.last(), "\"$text\" ends differently from plain text")
        assertTrue(frames.distinct().size > 5, "\"$text\" does not appear step by step")
        for (frame in frames.distinct()) {
            val stray = strayInk(frame, plain)
            assertEquals(0, stray, "\"$text\" shows $stray pixels that are not in the finished text")
        }
    }
}

/** How many pixels of white ink are in [frame] but not in [finished]. */
internal fun strayInk(frame: Frame, finished: Frame): Int {
    var count = 0
    for (y in 0 until frame.height) {
        for (x in 0 until frame.width) {
            // Layers round a little.
            if (frame.colorAt(x, y).red > finished.colorAt(x, y).red + 0.02f) count++
        }
    }
    return count
}

/** What [content] looks like when it is left alone for a while. */
internal fun picture(content: @Composable () -> Unit): Frame =
    Page(content = content).use { it.frames(count = 10, step = 500).last() }
