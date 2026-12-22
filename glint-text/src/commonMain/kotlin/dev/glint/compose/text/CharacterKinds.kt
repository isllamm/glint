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

// What Unicode says about single code points, as far as it matters for where a character ends.

/** Signs that end a character and never join one: line breaks and signs that nobody sees. */
internal fun isControl(code: Int): Boolean =
    when {
        code >= 0x10000 || code == JOINER || code == NON_JOINER -> false
        isPrefix(code) -> false
        else -> code.toChar().category in ControlCategories
    }

/** Marks, vowel signs, skin tones and everything else that hangs on to the character before it. */
internal fun extends(code: Int): Boolean =
    when {
        code < 0x300 -> false
        code >= 0x10000 -> code in 0x1F3FB..0x1F3FF || code in 0xE0020..0xE007F || code in 0xE0100..0xE01EF
        code.toChar() in EXTENDING_SIGNS -> true
        else -> code.toChar().category in MarkCategories
    }

/** Arabic signs that are written before the number they enclose. */
internal fun isPrefix(code: Int): Boolean = code in 0x0600..0x0605 || code == 0x06DD || code == 0x070F || code == 0x08E2

internal fun isFlagLetter(code: Int): Boolean = code in 0x1F1E6..0x1F1FF

/** Wider than Unicode's own list. That is safe here: it only matters next to a joiner. */
internal fun isPictograph(code: Int): Boolean =
    when (code) {
        in 0x1F1E6..0x1F1FF, in 0x1F3FB..0x1F3FF -> false
        in 0x1F000..0x1FFFD, in 0x203C..0x2139, in 0x2190..0x2BFF, 0x00A9, 0x00AE -> true
        else -> false
    }

/** The sign that makes two consonants of an Indian script share one shape. */
internal fun isIndicLinker(code: Int): Boolean =
    when (code) {
        0x094D, 0x09CD, 0x0ACD, 0x0B4D, 0x0C4D, 0x0D4D -> true
        else -> false
    }

internal fun isIndicConsonant(code: Int): Boolean {
    // The scripts repeat one layout every 128 places. Tamil, Kannada and others do not stack.
    val place = code and 0x7F
    return when (code shr 7) {
        0x12, 0x13, 0x15, 0x16, 0x18, 0x1A -> place in 0x15..0x39 || place in 0x58..0x5F
        else -> false
    }
}

/** True when two parts of a Korean syllable belong together. */
internal fun joinsHangul(before: Int, next: Int): Boolean {
    val part = hangulPart(next)
    return when (hangulPart(before)) {
        HangulPart.None -> false
        HangulPart.Lead -> part != HangulPart.None && part != HangulPart.Tail
        HangulPart.Vowel, HangulPart.OpenSyllable -> part == HangulPart.Vowel || part == HangulPart.Tail
        HangulPart.Tail, HangulPart.ClosedSyllable -> part == HangulPart.Tail
    }
}

private enum class HangulPart { None, Lead, Vowel, Tail, OpenSyllable, ClosedSyllable }

private fun hangulPart(code: Int): HangulPart =
    when (code) {
        in 0x1100..0x115F, in 0xA960..0xA97C -> HangulPart.Lead
        in 0x1160..0x11A7, in 0xD7B0..0xD7C6 -> HangulPart.Vowel
        in 0x11A8..0x11FF, in 0xD7CB..0xD7FB -> HangulPart.Tail
        in 0xAC00..0xD7A3 -> if ((code - 0xAC00) % 28 == 0) HangulPart.OpenSyllable else HangulPart.ClosedSyllable
        else -> HangulPart.None
    }

internal val MarkCategories: Set<CharCategory> =
    setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK)

private val ControlCategories =
    setOf(
        CharCategory.CONTROL,
        CharCategory.FORMAT,
        CharCategory.LINE_SEPARATOR,
        CharCategory.PARAGRAPH_SEPARATOR,
    )

internal const val JOINER: Int = 0x200D
internal const val NON_JOINER: Int = 0x200C

/** Both joiners, a Thai and a Lao vowel, and two Japanese sound marks. They are not marks by category. */
private const val EXTENDING_SIGNS = "\u200C\u200D\u0E33\u0EB3\uFF9E\uFF9F"
