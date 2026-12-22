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
 * Says which column of a number something belongs to, so that it is recognized in the next number.
 *
 * Digits count from the decimal point, because that is what stays when a number grows. A sign
 * between two digits belongs to the digit after it. Everything before the first and after the last
 * digit counts outwards from there, so a currency stays when the number next to it gets longer.
 */
internal data class ColumnKey(
    val kind: Kind,
    val place: Int,
    val index: Int = 0,
) {
    enum class Kind { Digit, Between, Before, After }
}

/** A digit or a sign in a formatted number, from [start] until [end]. */
internal class NumberPart(
    val key: ColumnKey,
    val start: Int,
    val end: Int,
    /** From 0 to 9, or -1 when this is not a digit. */
    val digit: Int,
)

/**
 * Takes a formatted number apart. Digits of every script are digits, for example ٣ and ३. Letters
 * that stand together stay together, so Arabic words keep their shape.
 */
internal fun numberParts(text: String): List<NumberPart> {
    val pieces = mutableListOf<IntRange>()
    var at = 0
    while (at < text.length) {
        val end = text.partEnd(at)
        pieces += at until end
        at = end
    }
    val isDigit = pieces.map { it.first == it.last && text[it.first].isDigit() }
    val firstDigit = isDigit.indexOf(true)
    val lastDigit = isDigit.lastIndexOf(true)
    var place = isDigit.count { it } - decimalsIn(text)
    return pieces.mapIndexed { i, piece ->
        val key =
            when {
                isDigit[i] -> {
                    ColumnKey(ColumnKey.Kind.Digit, --place)
                }

                i < firstDigit -> {
                    ColumnKey(ColumnKey.Kind.Before, 0, firstDigit - 1 - i)
                }

                i > lastDigit -> {
                    ColumnKey(ColumnKey.Kind.After, 0, i - 1 - lastDigit)
                }

                else -> {
                    val next = (i..lastDigit).first { isDigit[it] }
                    ColumnKey(ColumnKey.Kind.Between, place - 1, next - 1 - i)
                }
            }
        NumberPart(
            key = key,
            start = piece.first,
            end = piece.last + 1,
            digit = if (isDigit[i]) text[piece.first].digitToInt() else -1,
        )
    }
}

private fun String.partEnd(start: Int): Int {
    var end = characterEnd(start)
    if (this[start].isLetter()) {
        while (end < length && this[end].isLetter()) end = characterEnd(end)
    }
    return end
}

/**
 * How many digits stand after the decimal point. A single kind of separator with three digits
 * after it, as in 1,234, is taken for thousands.
 */
internal fun decimalsIn(text: String): Int {
    val point = text.indices.lastOrNull { text[it] in DECIMAL_POINTS && text.isBetweenDigits(it) } ?: return 0
    val after = text.substring(point + 1).takeWhile { it.isDigit() }.length
    val others = (0 until point).any { text[it] != text[point] && text.isBetweenDigits(it) }
    val thousands = after == 3 && !others && text[point] != ARABIC_POINT
    return if (thousands) 0 else text.substring(point + 1).count { it.isDigit() }
}

private fun String.isBetweenDigits(index: Int): Boolean =
    index in 1 until lastIndex && !this[index].isDigit() && this[index - 1].isDigit() && this[index + 1].isDigit()

/**
 * Where a digit wheel has to stop so that it shows [digit], when it now heads for [from].
 *
 * It turns forward when the number grows and back when it shrinks, like the wheels of an odometer:
 * from 9 to 0 is one step forward.
 */
internal fun wheelStop(
    from: Int,
    digit: Int,
    forward: Boolean,
): Int = if (forward) from + (digit - from).mod(10) else from - (from - digit).mod(10)

private const val ARABIC_POINT = '\u066B'
private const val DECIMAL_POINTS = ".,\u066B"
