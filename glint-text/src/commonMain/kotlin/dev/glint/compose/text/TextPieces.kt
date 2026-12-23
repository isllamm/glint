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
 * A word is normally one. It is more when it wraps, or when it mixes Arabic with Latin letters or
 * digits: those run in opposite directions, so another word can stand between its two halves.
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
        val rightToLeft = getBidiRunDirection(from) == ResolvedTextDirection.Rtl
        var to = from + 1
        while (to < visible && to < lineEnd) {
            val next = text[to]
            // Spaces and marks go along with whatever is next to them.
            if (next.isLetterOrDigit() && isRightToLeft(next) != rightToLeft) break
            to++
        }
        val box = boxOf(line, from, to)
        if (box.width > 0f) visit(line, from, to, rightToLeft, box)
        from = to
    }
}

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
