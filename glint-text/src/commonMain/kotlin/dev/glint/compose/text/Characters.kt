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
 * Where the character that starts at [start] ends, counting characters the way people do.
 *
 * A letter with its marks, a flag, or a family emoji is one character, although it is several
 * `Char`s long. The rules are Unicode's (UAX #29). They live here instead of coming from the phone,
 * because older Android versions cut newer emoji into pieces.
 */
internal fun CharSequence.characterEnd(start: Int): Int {
    val first = codeAt(start)
    val character = OpenCharacter(first)
    var end = start + codeLength(first)
    while (end < length) {
        val next = codeAt(end)
        if (!character.take(next)) break
        end += codeLength(next)
    }
    return end
}

/**
 * Like [characterEnd], but also keeps an Arabic lam and the alef after it together. Every font
 * draws that pair as one shape (لا), so half of it would look like a broken letter.
 */
internal fun CharSequence.shapeEnd(start: Int): Int {
    val end = characterEnd(start)
    val isLam = this[start] == LAM && this[end - 1].code != NON_JOINER
    return if (isLam && end < length && this[end] in ALEFS) characterEnd(end) else end
}

/** True for letters that belong to a script written from right to left. */
internal fun isRightToLeft(char: Char): Boolean =
    char in '\u0590'..'\u08FF' || char in '\uFB1D'..'\uFDFF' || char in '\uFE70'..'\uFEFE'

/** A character that is still being read, and what it needs to know about its parts so far. */
private class OpenCharacter(
    first: Int,
) {
    private var before = first

    /** Two regional letters make one flag, so a row of flags has to be counted in pairs. */
    private var openFlag = isFlagLetter(first)
    private var pictograph = isPictograph(first)
    private var consonant = isIndicConsonant(first)
    private var linked = false

    /** Adds [next] if it belongs to this character. Returns false if a new one starts there. */
    fun take(next: Int): Boolean {
        if (!joins(next)) return false
        if (!extends(next)) {
            openFlag = !isFlagLetter(before) && isFlagLetter(next)
            pictograph = isPictograph(next)
            consonant = isIndicConsonant(next)
            linked = false
        } else if (next == NON_JOINER) {
            consonant = false
        } else if (isIndicLinker(next)) {
            linked = true
        }
        before = next
        return true
    }

    private fun joins(next: Int): Boolean =
        when {
            before == CARRIAGE_RETURN -> next == LINE_FEED
            isControl(before) || isControl(next) -> false
            extends(next) || isPrefix(before) -> true
            before == JOINER && pictograph -> isPictograph(next)
            isFlagLetter(before) -> openFlag && isFlagLetter(next)
            linked && consonant -> isIndicConsonant(next)
            else -> joinsHangul(before, next)
        }
}

private fun CharSequence.codeAt(index: Int): Int {
    val high = this[index]
    val low = if (high.isHighSurrogate() && index + 1 < length) this[index + 1] else high
    return if (low.isLowSurrogate() && low != high) {
        ((high.code - 0xD800) shl 10) + (low.code - 0xDC00) + 0x10000
    } else {
        high.code
    }
}

private fun codeLength(code: Int) = if (code >= 0x10000) 2 else 1

private const val CARRIAGE_RETURN = 0x0D
private const val LINE_FEED = 0x0A
private const val LAM = '\u0644'
private const val ALEFS = "\u0622\u0623\u0625\u0627\u0671\u0672\u0673\u0675"
