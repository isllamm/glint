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

/**
 * Where the word that starts at [start] ends, with the spaces after it, but never past [limit].
 *
 * Chinese, Japanese, Thai and their neighbors write without spaces, so there every character is
 * a word of its own. Without that, a whole paragraph would appear in one piece.
 */
internal fun CharSequence.wordEnd(start: Int, limit: Int = length): Int {
    var end = start
    // Spaces first: the text can go on with one after a pause.
    while (end < limit && this[end].isWhitespace()) end++
    while (end < limit && !this[end].isWhitespace()) {
        val alone = isWrittenWithoutSpaces(this[end])
        end = characterEnd(end).coerceAtMost(limit)
        val isOver =
            if (alone) {
                !continuesAfterSpacelessLetter(end, limit)
            } else {
                end < limit && isWrittenWithoutSpaces(this[end])
            }
        if (isOver) break
    }
    while (end < limit && this[end].isWhitespace()) end++
    return end
}

/**
 * True when nothing that arrives later can change how the text up to [end] looks: it ends with a
 * space or a punctuation mark, or its letters stand alone.
 *
 * It matters most in Arabic, where a letter changes its shape as soon as another one follows it.
 */
internal fun CharSequence.isWordComplete(end: Int): Boolean {
    if (end <= 0) return true
    val last = this[end - 1]
    return when {
        last.isHighSurrogate() || last.code == JOINER -> false
        isWrittenWithoutSpaces(last) -> true
        else -> !last.isLetterOrDigit() && last.category !in MarkCategories
    }
}

/** Closing punctuation stays with the letter before it, as it does at the end of a line. */
private fun CharSequence.continuesAfterSpacelessLetter(end: Int, limit: Int): Boolean {
    if (end >= limit) return false
    return when (this[end].category) {
        CharCategory.END_PUNCTUATION,
        CharCategory.FINAL_QUOTE_PUNCTUATION,
        CharCategory.OTHER_PUNCTUATION,
        -> true

        else -> false
    }
}

private fun isWrittenWithoutSpaces(char: Char): Boolean =
    char in '\u0E00'..'\u0EFF' || // Thai and Lao
        char in '\u1000'..'\u109F' || // Burmese
        char in '\u1780'..'\u17FF' || // Khmer
        char in '\u3040'..'\u30FF' || // Japanese kana
        char in '\u3400'..'\u4DBF' || // Chinese characters
        char in '\u4E00'..'\u9FFF' ||
        char in '\uF900'..'\uFAFF'
