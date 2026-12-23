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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** With so little space between them, the hamzas of the second line stand in the first one. */
@OptIn(ExperimentalTestApi::class, ExperimentalGlintApi::class)
class LinePicturesTest {
    private val lines = listOf("جمع عج", "أآأ لأ", "لأ حج", "أإأ ج", "حج لأ")
    private val style = TextStyle(Color.White, fontSize = 32.sp, lineHeight = 28.sp)
    private val area = Modifier.size(150.dp, 190.dp)

    @Test
    fun aTypedLineIsSeenWithoutTheNextOne() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            setContent {
                Row(Modifier.background(Color.Black), Arrangement.spacedBy(8.dp)) {
                    TypewriterText(
                        lines.joinToString("\n"),
                        area.testTag("effect"),
                        style,
                        TypewriterDefaults.WithoutCursor,
                    )
                    for (count in 1..lines.size) FirstLines(count)
                }
            }
            val expected = (1..lines.size).map { capture("$it") }
            var seen = 0
            repeat(200) {
                mainClock.advanceTimeByFrame()
                if (seen < lines.size && capture("effect") looksLike expected[seen]) seen++
            }
            assertEquals(lines.size, seen, "line ${seen + 1} is never seen alone")
        }

    @Test
    fun aNewLineIsInvisibleWhenItArrives() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            var arrived by mutableStateOf(lines[0])
            setContent {
                Row(Modifier.background(Color.Black), Arrangement.spacedBy(8.dp)) {
                    StreamingText(arrived, area.testTag("effect"), style)
                    for (count in 1..lines.size) FirstLines(count)
                }
            }
            for (count in 1 until lines.size) {
                arrived = lines.take(count + 1).joinToString("\n")
                mainClock.advanceTimeByFrame()
                assertTrue(capture("effect") looksLike capture("$count"), "line ${count + 1} is there at once")
                mainClock.advanceTimeBy(2_000)
                assertTrue(capture("effect") looksLike capture("${count + 1}"), "line ${count + 1} never appears")
            }
        }

    @Test
    fun onlyTheEndOfALongTextIsLaidOutAgain() =
        runComposeUiTest {
            var layout: TextLayoutResult? = null
            val paragraph = "أول يوم في أسوان أجمل من آخر يوم"
            val threeTimes = "$paragraph\n$paragraph\n$paragraph"
            setContent {
                BasicText(threeTimes, Modifier.width(200.dp), style, onTextLayout = { layout = it })
            }
            waitForIdle()
            val text = checkNotNull(layout)
            val start = text.getLineForOffset(text.layoutInput.text.lastIndexOf('\n') + 1)
            assertTrue(start < text.lineCount - 1, "the last paragraph should have more than one line")

            val pictures = LinePictures()
            pictures.update(text, from = text.lineCount - 1)
            assertEquals(2, pictures.count)
            assertEquals(start, pictures.first)
        }

    /** The whole text, but only its first [count] lines can be seen. */
    @Composable
    private fun FirstLines(count: Int) =
        BasicText(
            buildAnnotatedString {
                append(lines.joinToString("\n"))
                addStyle(SpanStyle(Color.Transparent), lines.take(count).joinToString("\n").length, length)
            },
            area.testTag("$count"),
            style.withOwnDirection(),
        )

    private fun ComposeUiTest.capture(tag: String): PixelMap = onNodeWithTag(tag).captureToImage().toPixelMap()

    private infix fun PixelMap.looksLike(other: PixelMap): Boolean {
        for (y in 0 until height) {
            for (x in 0 until width) {
                // Layers round a little.
                if (abs(this[x, y].red - other[x, y].red) > 0.02f) return false
            }
        }
        return true
    }
}
