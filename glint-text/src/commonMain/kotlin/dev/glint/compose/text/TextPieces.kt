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
        val box = getPathForRange(from, to).getBounds()
        if (box.width > 0f) visit(line, from, to, rightToLeft, box)
        from = to
    }
}
