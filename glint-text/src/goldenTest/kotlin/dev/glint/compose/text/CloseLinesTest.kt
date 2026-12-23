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

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/**
 * The Arabic ج hangs down into the next line, and the hamza of أ stands in the line before. With a
 * small line height they are even at the same height. Still every line has to appear with all of
 * its own ink, and without any ink of a line that comes later.
 */
@OptIn(ExperimentalGlintApi::class)
class CloseLinesTest {
    private class Case(
        val lines: List<String>,
        val style: TextStyle,
        val modifier: Modifier,
    ) {
        override fun toString() = "\"${lines[0]}\" with a line height of ${style.lineHeight}"
    }

    private val area = Modifier.size(230.dp, 190.dp)
    private val arabic = listOf("جمع عج جمع", "أآأ لأ عج", "لأ حج أع", "أإأ ج أ", "حج لأ أ")
    private val latin = listOf("gjpqy gjpqy", "ÅÉÎg 🎉", "gÅj Épqy", "ÅÉg 🎉", "Égj ÅÕ")
    private val white = TextStyle(Color.White, fontSize = 22.sp)
    private val gradient = TextStyle(Brush.linearGradient(listOf(Color.White, Color.Gray)), fontSize = 22.sp)

    /** Hides letters, but leaves their space. A clear color would not win over a gradient. */
    private val hidden =
        SpanStyle(
            brush = Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)),
            alpha = 0f,
            textDecoration = TextDecoration.None,
        )

    private val cases =
        listOf(
            Case(arabic, white, area),
            // Only as wide as its longest line, which is the first one.
            Case(arabic, white.copy(lineHeight = 20.sp), Modifier.height(190.dp)),
            Case(arabic, white.copy(lineHeight = 27.sp, textAlign = TextAlign.Center), area),
            Case(arabic, gradient.copy(lineHeight = 20.sp, textDecoration = TextDecoration.Underline), area),
            Case(latin, white.copy(lineHeight = 17.sp), area),
        )

    @Test
    fun hiddenLinesCannotBeSeen() {
        val empty = picture { }
        for (case in cases) assertEquals(empty, case.page(0), "$case leaves ink behind")
    }

    @Test
    fun whileTyping() {
        val spec = TypewriterSpec(perCharacter = 24.milliseconds, cursor = false)
        for (case in cases) {
            Page { TypewriterText(case.lines.joinToString("\n"), case.modifier, case.style, spec) }.use { page ->
                val frames = page.firstFrames + page.frames(count = 190)
                var from = 0
                for (count in 1..case.lines.size) {
                    val before = case.page(count - 1)
                    val after = case.page(count)
                    val until = (from until frames.size).firstOrNull { frames[it] looksLike after }
                    assertTrue(until != null, "$case is never seen with only $count lines")
                    for (frame in frames.subList(from, until).distinct()) {
                        assertBetween(before, frame, after, "$case, line $count")
                    }
                    from = until
                }
            }
        }
    }

    @Test
    fun whileStreaming() {
        for (case in cases) {
            val arrived = mutableStateOf(case.lines[0])
            Page { StreamingText(arrived.value, case.modifier, case.style) }.use { page ->
                for (count in 2..case.lines.size) {
                    // A gradient reaches over all lines there are, so only count those that have arrived.
                    val sofar = Case(case.lines.take(count), case.style, case.modifier)
                    arrived.value = sofar.lines.joinToString("\n")
                    val frames = page.frames(count = 30, step = 32)
                    assertAppears(sofar.page(count - 1), frames, sofar.page(count), "$case, line $count")
                }
            }
        }
    }

    /** Only the end of a long answer is laid out again. It has to fit to the rest without a seam. */
    @Test
    fun whileALongAnswerArrives() =
        assertArrives(
            maxLines = Int.MAX_VALUE,
            "أول يوم في أسوان: إبدأ من أجمل مكان، وارجع قبل الزحمة عشان تلحق أحسن أكل.",
            "\n\nThen take a long, quiet sail",
            " around the islands, with أكل and جوج حج until the evening.",
            "\nإلحق أجمل ضوء عند الغروب",
            "، وارجع عشان أجمل أكل في البلد.",
        )

    /** When the text is cut off, all of it is laid out again. */
    @Test
    fun whileAnAnswerIsCutOff() =
        assertArrives(
            maxLines = 3,
            "أول يوم في أسوان: إبدأ من أجمل مكان،",
            " وارجع قبل الزحمة عشان تلحق أحسن أكل.",
            " إلحق أجمل ضوء عند الغروب، وارجع عشان أجمل أكل في البلد.",
            " حج جوج وارجع",
        )

    /** The full stop, the space or the number of a new word can stand on the other side of older words. */
    @Test
    fun whileWordsOfBothDirectionsArrive() {
        assertArrives(Int.MAX_VALUE, "أول يوم take a long,", " quiet", " sail.", " وارجع before 15,", " أو")
        assertArrives(Int.MAX_VALUE, "أول يوم take a long, ", "quiet ", "sail. ", "وارجع ", "before ", "15, ")
        assertArrives(Int.MAX_VALUE, "Say السلام عليكم", " يا", " بلد,", " then", " شكرا", " جدا!")
        assertArrives(Int.MAX_VALUE, "Say السلام عليكم ", "يا ", "بلد, ", "then ", "شكرا ", "جدا ")
    }

    private fun assertArrives(maxLines: Int, vararg pieces: String) {
        val box = Modifier.size(200.dp, 190.dp)
        val style = white.copy(fontSize = 15.sp, lineHeight = 15.sp)
        val cut = TextOverflow.Ellipsis
        val arrived = mutableStateOf("")

        fun plain(from: Int) =
            picture {
                BasicText(hide(arrived.value, from), box, style.withOwnDirection(), overflow = cut, maxLines = maxLines)
            }
        Page { StreamingText(arrived.value, box, style, overflow = cut, maxLines = maxLines) }.use { page ->
            for (piece in pieces) {
                val old = arrived.value
                arrived.value += piece
                val frames = page.frames(count = 40, step = 32)
                val before = plain(from = old.length)
                val after = plain(from = arrived.value.length)
                // The new words begin where the last old one ends, so they may cover the edge of its last letter.
                assertAppears(before, frames, after, "\"$piece\"", steady = plain(from = old.lastIndexOf(' ') + 1))
            }
        }
    }

    /** The text with ink only in its first [count] lines. The others are hidden, but keep their place. */
    private fun Case.page(count: Int): Frame {
        val text = hide(lines.joinToString("\n"), from = lines.take(count).joinToString("\n").length)
        return picture { BasicText(text, modifier, style.withOwnDirection()) }
    }

    private fun hide(text: String, from: Int) =
        buildAnnotatedString {
            append(text)
            addStyle(hidden, from, length)
        }

    /** @param steady the part of [before] that has to stay as it is all the time. */
    private fun assertAppears(
        before: Frame,
        frames: List<Frame>,
        after: Frame,
        name: String,
        steady: Frame = before,
    ) {
        assertEquals(0, strayInk(frames.first(), before), "$name shows ink the moment it arrives")
        assertEquals(0, strayInk(steady, frames.first()), "$name takes ink away from the words before it")
        for (frame in frames.distinct()) assertBetween(steady, frame, after, name)
        assertTrue(frames.last() looksLike after, "$name does not end like plain text")
    }

    /** Each pixel goes from what it was to what it becomes, and is never darker or brighter than both. */
    private fun assertBetween(
        before: Frame,
        frame: Frame,
        after: Frame,
        name: String,
    ) {
        var stray = 0
        for (y in 0 until frame.height) {
            for (x in 0 until frame.width) {
                val from = before.colorAt(x, y).red
                val to = after.colorAt(x, y).red
                // Layers round a little.
                if (frame.colorAt(x, y).red !in min(from, to) - 0.02f..max(from, to) + 0.02f) stray++
            }
        }
        assertEquals(0, stray, "$name has $stray pixels that belong to another line")
    }

    private infix fun Frame.looksLike(other: Frame) = strayInk(this, other) == 0 && strayInk(other, this) == 0
}
