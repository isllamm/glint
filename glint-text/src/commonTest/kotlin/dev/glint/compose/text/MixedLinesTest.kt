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

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Arabic and English words in one line run in opposite directions. So the full stop, the space or the
 * number of a word that arrives can stand far away from it, with older words in between.
 */
@OptIn(ExperimentalTestApi::class)
class MixedLinesTest {
    private val texts =
        listOf(
            "أول يوم take a long, quiet sail. وبعدها (the second sail), ثم open glint.dev/docs/ الآن",
            "استخدم Kotlin version 2.4 و Compose for Android 15, وبعدها the new party 🎉 أو 100% more!",
            "Say السلام عليكم ورحمة الله, then «صباح الخير يا جماعة!» and smile أجمل مكان في البلد. Good",
            "The شبكة الجيل 5G network, عام 2026 is fast. رقم 123, عام ٢٠٢٦, right?",
        )

    /** What the effect hides while a word appears, it hides completely. So no other word may be there. */
    @Test
    fun noOtherWordStandsInAPiece() =
        runComposeUiTest {
            var arrived by mutableStateOf("")
            var layout: TextLayoutResult? = null
            setContent {
                BasicText(
                    arrived,
                    Modifier.width(300.dp),
                    TextStyle(fontSize = 18.sp).withOwnDirection(),
                    onTextLayout = { layout = it },
                )
            }
            for (text in texts) {
                var start = 0
                while (start < text.length) {
                    val end = text.wordEnd(start)
                    // Once without the space after the word, and once with it.
                    for (length in listOf(text.take(end).trimEnd().length, end)) {
                        arrived = text.take(length)
                        waitForIdle()
                        checkNotNull(layout).assertNothingElseInPieces(start, length)
                    }
                    start = end
                }
            }
        }

    private fun TextLayoutResult.assertNothingElseInPieces(start: Int, end: Int) {
        val text = layoutInput.text.text
        forEachPiece(start, end) { line, from, to, _, box ->
            for (index in text.indices) {
                if (index in from until to || text[index].isWhitespace() || getLineForOffset(index) != line) continue
                val other = getBoundingBox(index)
                val shared = min(box.right, other.right) - max(box.left, other.left)
                val piece = text.substring(from, to)
                assertTrue(shared < 1f, "\"$piece\" covers the ${text[index]} at $index of \"$text\"")
            }
        }
    }
}
