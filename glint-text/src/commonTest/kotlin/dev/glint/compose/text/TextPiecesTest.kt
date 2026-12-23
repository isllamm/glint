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

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.fail

/**
 * What belongs to one piece of text. No test here can lay out text on Android, so all lines are made up.
 *
 * The first tests are about the end of a line. The next line starts there, and Android then answers
 * with both of them. The others are about lines with both Arabic and English words.
 */
class TextPiecesTest {
    @Test
    fun aLineThatEndsWithASpace() {
        val page = AndroidPage("one two ", "three")
        assertEquals(Rect(0f, 0f, 70f, 20f), page.boxOf(0, 8))
        assertEquals(Rect(40f, 0f, 70f, 20f), page.boxOf(4, 8))
        assertEquals(Rect.Zero, page.boxOf(7, 8), "only the space, which nobody can see")
    }

    @Test
    fun aLineThatEndsWithALineBreak() {
        val page = AndroidPage("one\n", "\n", "two\n", "")
        assertEquals(Rect(0f, 0f, 30f, 20f), page.boxOf(0, 4))
        assertEquals(Rect.Zero, page.boxOf(4, 5), "an empty line")
        assertEquals(Rect(0f, 40f, 30f, 60f), page.boxOf(5, 9))
    }

    @Test
    fun aLineThatEndsInTheMiddleOfAWord() {
        val page = AndroidPage("wonder", "ful")
        assertEquals(Rect(0f, 0f, 60f, 20f), page.boxOf(0, 6))
        assertEquals(Rect(50f, 0f, 60f, 20f), page.boxOf(5, 6))
    }

    /** An emoji is two `Char`s long, and only both together can be measured. */
    @Test
    fun aLineThatEndsWithAnEmoji() {
        val page = AndroidPage("🎉🎉", "🎉")
        assertEquals(Rect(0f, 0f, 40f, 20f), page.boxOf(0, 4))
        assertEquals(Rect(20f, 0f, 40f, 20f), page.boxOf(2, 4))
    }

    @Test
    fun textThatDoesNotReachTheNextLine() {
        val page = AndroidPage("one two ", "three")
        assertEquals(Rect(0f, 0f, 40f, 20f), page.boxOf(0, 4))
        assertEquals(Rect(0f, 20f, 50f, 40f), page.boxOf(8, 13))
    }

    /** The full stop stands on the left of all English words, and so does the space after it. */
    @Test
    fun englishWordsInAnArabicLine() {
        val line = MixedLine("قال ", "by the sea", ". ")
        assertEquals(listOf("by "), line.pieces("by "))
        assertEquals(listOf("sea", ". "), line.pieces("sea. "))
        assertEquals(listOf(" sea", "."), line.pieces(" sea."))
    }

    /** The comma stands on the right of all Arabic words, and so does the space after it. */
    @Test
    fun arabicWordsInAnEnglishLine() {
        val line = MixedLine("Say ", "نعم يا قمر", ", then")
        assertEquals(listOf("يا "), line.pieces("يا "))
        assertEquals(listOf("قمر", ", "), line.pieces("قمر, "))
    }

    /** The number stands on the left of the Arabic word, and the letter after it on the right. */
    @Test
    fun aNumberAfterAnArabicWordInAnEnglishLine() {
        val line = MixedLine("The ", "جيل ", "5G phone")
        assertEquals(listOf("5", "G "), line.pieces("5G "))
    }

    @Test
    fun aLetterKeepsItsMarks() {
        val line = MixedLine("Say ", "نَعَمْ", ", then")
        assertEquals(listOf("نَعَمْ", ", "), line.pieces("نَعَمْ, "))
    }

    /** Nothing can stand in between there, and with a long text it takes time to ask. */
    @Test
    fun aLineWithOneDirectionIsNotCut() {
        val text = "by 5G, at sea. "
        val end = text.pieceEnd(0, text.length, rightToLeft = false, lineHasBothDirections = false) { fail() }
        assertEquals(text.length, end)
    }

    /** The [parts] with Arabic letters run from right to left. The ones without any letters run like the first one. */
    private class MixedLine(
        private vararg val parts: String,
    ) {
        private val text = parts.joinToString("")

        /** What [word] is cut into. */
        fun pieces(word: String): List<String> {
            val pieces = mutableListOf<String>()
            var from = text.indexOf(word)
            val end = from + word.length
            while (from < end) {
                val rightToLeft = runsRightToLeft(from)
                val to = text.pieceEnd(from, end, rightToLeft, lineHasBothDirections = true, ::runsRightToLeft)
                pieces += text.substring(from, to)
                from = to
            }
            return pieces
        }

        private fun runsRightToLeft(index: Int): Boolean {
            assertNotEquals(CharCategory.NON_SPACING_MARK, text[index].category, "it belongs to the letter before it")
            val part = parts.indices.last { parts.take(it).sumOf(String::length) <= index }
            return isRightToLeft(parts[part].firstOrNull { it.isLetter() } ?: text[0])
        }
    }

    /** Every `Char` is 10 wide, every line is 20 high, and the page is 100 wide. */
    private class AndroidPage(
        private vararg val lines: String,
    ) {
        private val text = lines.joinToString("")

        fun boxOf(start: Int, end: Int): Rect =
            boxInLine(
                text = text,
                start = start,
                end = end,
                visibleEnd = startOf(lineOf(start)) + lines[lineOf(start)].trimEnd().length,
                lineHeight = 20f,
                boxOf = ::answerOfAndroid,
                boxOfOne = { realBox(it, text.characterEnd(it)) },
            )

        private fun answerOfAndroid(from: Int, to: Int): Rect {
            val isOneLine = lineOf(from) == lineOf(to)
            return if (isOneLine) realBox(from, to) else Rect(0f, lineOf(from) * 20f, 100f, lineOf(to) * 20f + 20f)
        }

        private fun realBox(from: Int, to: Int): Rect {
            val line = lineOf(from)
            val start = startOf(line)
            return Rect((from - start) * 10f, line * 20f, (to - start) * 10f, line * 20f + 20f)
        }

        /** The place between two lines belongs to the second one. */
        private fun lineOf(index: Int) = lines.indices.last { startOf(it) <= index }

        private fun startOf(line: Int) = lines.take(line).sumOf { it.length }
    }
}
