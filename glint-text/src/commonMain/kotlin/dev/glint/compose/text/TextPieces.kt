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
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import kotlin.math.max
import kotlin.math.min

/**
 * Calls [visit] for every part of [start] until [end] that is one unbroken rectangle on screen.
 *
 * A word is normally one. It is more when it wraps, and it can be more in a line with both Arabic and
 * Latin text. Those run in opposite directions, so other words can stand between two parts of a word.
 * When an Arabic sentence ends with "by the sea.", the full stop is not next to "sea". It stands at
 * the other end of the line, in front of "by".
 */
internal inline fun TextLayoutResult.forEachPiece(
    start: Int,
    end: Int,
    visit: (line: Int, from: Int, to: Int, rightToLeft: Boolean, box: Rect) -> Unit,
) {
    val text = layoutInput.text.text
    // Text after the last line that fits is not on screen at all.
    val visible = min(end, min(text.length, getLineEnd(lineCount - 1)))
    var from = start
    while (from < visible) {
        val line = getLineForOffset(from)
        val lineEnd = getLineEnd(line).coerceAtLeast(from + 1)
        val rightToLeft = runsRightToLeft(from)
        val to =
            text.pieceEnd(from, min(visible, lineEnd), rightToLeft, hasBothDirections(line)) { runsRightToLeft(it) }
        val box = boxOf(line, from, to)
        if (box.width > 0f) visit(line, from, to, rightToLeft, box)
        from = to
    }
}

/**
 * Where the piece that starts at [from] ends, at [end] or before.
 *
 * Text that runs the other way can be somewhere else in the line, so it is another piece. A letter
 * says which way it runs. A space or a mark does not, so [runsRightToLeft] has to ask the layout.
 *
 * What comes after a number can be somewhere else although it runs the same way: in an English line
 * the 5 of "5G" goes to the left of the Arabic words before it, and the G to their right.
 */
internal inline fun CharSequence.pieceEnd(
    from: Int,
    end: Int,
    rightToLeft: Boolean,
    lineHasBothDirections: Boolean,
    runsRightToLeft: (index: Int) -> Boolean,
): Int {
    // Never between a letter and its marks: they have one place on screen, and the marks alone have none.
    var to = characterEnd(from)
    while (to < end) {
        val next = this[to]
        val runsBack =
            if (next.isLetterOrDigit()) {
                isRightToLeft(next) != rightToLeft
            } else {
                lineHasBothDirections && runsRightToLeft(to) != rightToLeft
            }
        val isAfterNumber = lineHasBothDirections && this[to - 1].isDigit() && !next.isDigit()
        if (runsBack || isAfterNumber) break
        to = characterEnd(to)
    }
    return min(to, end)
}

/** True when some letters or digits in [line] do not run in the direction of its paragraph. */
internal fun TextLayoutResult.hasBothDirections(line: Int): Boolean {
    val text = layoutInput.text.text
    val start = getLineStart(line)
    val rightToLeft = getParagraphDirection(start) == ResolvedTextDirection.Rtl
    // Only what can be seen: on Android the last line can go on until the end of a long text that is cut off.
    val seen = start until getLineEnd(line, visibleEnd = true)
    return seen.any { text[it].isLetterOrDigit() && isRightToLeft(text[it]) != rightToLeft }
}

/** Which way the text goes at [index]. Spaces and marks follow the letters around them. */
internal fun TextLayoutResult.runsRightToLeft(index: Int): Boolean =
    getBidiRunDirection(index) == ResolvedTextDirection.Rtl

/** Where the text from [start] until [end] is on screen. All of it has to be in [line]. */
internal fun TextLayoutResult.boxOf(
    line: Int,
    start: Int,
    end: Int,
): Rect =
    boxInLine(
        text = layoutInput.text.text,
        start = start,
        end = end,
        visibleEnd = getLineEnd(line, visibleEnd = true),
        lineHeight = multiParagraph.getLineHeight(line),
        boxOf = { from, to -> getPathForRange(from, to).getBounds() },
        boxOfOne = { getBoundingBox(it) },
    )

/**
 * Where a part of one line is, without anything of the next line.
 *
 * Where a line ends the next one starts. When Android is asked where the text up to that point is,
 * it answers with all of both lines. iOS answers with only the text, so there the first answer stays.
 *
 * @param visibleEnd where the line ends without the space or the line break at its end.
 * @param boxOf asks where a part of the text is, and [boxOfOne] where the character at an index is.
 */
internal inline fun boxInLine(
    text: CharSequence,
    start: Int,
    end: Int,
    visibleEnd: Int,
    lineHeight: Float,
    boxOf: (from: Int, to: Int) -> Rect,
    boxOfOne: (index: Int) -> Rect,
): Rect {
    var box = boxOf(start, end)
    if (box.height > lineHeight + 1f) {
        // Nobody can see the space at the end, and without it the text does not reach the next line.
        val seen = min(end, visibleEnd)
        box = if (seen > start) boxOf(start, seen) else Rect.Zero
        if (box.height > lineHeight + 1f) {
            // It still does, because this line ends in the middle of a word. The answer for a single
            // character is always right on Android, so the last one is asked for on its own.
            var last = start
            while (text.characterEnd(last) < seen) last = text.characterEnd(last)
            box = boxOfOne(last)
            if (last > start) {
                val before = boxOf(start, last)
                box = Rect(min(before.left, box.left), box.top, max(before.right, box.right), box.bottom)
            }
        }
    }
    return box
}
