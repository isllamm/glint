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
import androidx.compose.ui.unit.isSpecified
import kotlin.math.min
import kotlin.math.round

/**
 * Where to cut between [line] and the one below it, so that both keep all of their ink.
 *
 * A line is as tall as its font needs until somebody sets a line height. Then deep letters, such
 * as the Arabic ج and ع, hang into the line below. The cut moves down with them.
 *
 * Always a whole pixel. What is drawn above and below the cut then meets without a seam.
 */
internal fun TextLayoutResult.cutBelow(line: Int): Float {
    val bottom = getLineBottom(line)
    if (line >= lineCount - 1 || !layoutInput.style.lineHeight.isSpecified) return round(bottom)
    val smaller = min(bottom - getLineTop(line), getLineBottom(line + 1) - getLineTop(line + 1))
    return round(bottom + HANGING_INK * smaller)
}

/** How much of a line's height the deepest letters reach below it once a line height is set. */
private const val HANGING_INK = 0.12f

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
        val box = getPathForRange(from, to).getBounds()
        if (box.width > 0f) visit(line, from, to, rightToLeft, box)
        from = to
    }
}
