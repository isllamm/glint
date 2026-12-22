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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * Draws the part of a finished layout that has been typed. It never touches the letters, it only
 * decides how much of them can be seen, so joined letters are joined from the start.
 */
internal class TypedArea {
    private val outline = Path()
    private val eraser = SoftEraser()
    private val layerPaint = Paint()
    private var layer = Rect.Zero

    private var layout: TextLayoutResult? = null

    // Where each character is. Measured one by one while they are typed, from `first` until `count`.
    private var first = 0
    private var count = 0
    private var starts = FloatArray(0)
    private var ends = FloatArray(0)
    private var lines = IntArray(0)

    fun forget() {
        layout = null
    }

    /** Finds out where everything up to [character] is. */
    fun measure(
        newLayout: TextLayoutResult,
        plan: TypingPlan,
        character: Int,
    ) {
        if (newLayout !== layout || character < first) {
            layout = newLayout
            if (starts.size < plan.size) {
                starts = FloatArray(plan.size)
                ends = FloatArray(plan.size)
                lines = IntArray(plan.size)
            }
            // The lines above are finished, so nobody asks about them.
            val lineStart = newLayout.getLineStart(newLayout.getLineForOffset(plan.startOf(character)))
            first = character
            while (first > 0 && plan.startOf(first - 1) >= lineStart) first--
            count = first
        }
        while (count <= character) {
            place(newLayout, count, plan.startOf(count), plan.endOf(count))
            count++
        }
    }

    private fun place(
        layout: TextLayoutResult,
        character: Int,
        start: Int,
        end: Int,
    ) {
        if (layout.layoutInput.text.text[end - 1] == '\n') {
            // The cursor goes to the new line right away and waits there.
            lines[character] = layout.getLineForOffset(end)
            starts[character] = layout.getHorizontalPosition(end, usePrimaryDirection = true)
            ends[character] = starts[character]
            return
        }
        lines[character] = layout.getLineForOffset(start)
        val box = layout.getPathForRange(start, end).getBounds()
        if (box.width > 0f) {
            val rightToLeft = layout.getBidiRunDirection(start) == ResolvedTextDirection.Rtl
            // Whole pixels, because half a pixel is enough to let a thin line of the next letter through.
            val left = round(box.left)
            val right = round(box.right)
            starts[character] = if (rightToLeft) right else left
            ends[character] = if (rightToLeft) left else right
        } else {
            // An invisible sign. The cursor stays where it was.
            val before = character - 1
            starts[character] = if (before >= first) ends[before] else layout.getLineLeft(lines[character])
            ends[character] = starts[character]
        }
    }

    fun lineOf(character: Int): Int = lines[character]

    /** Where the cursor belongs when [part] of [character] has been typed. */
    fun edge(character: Int, part: Float): Float = starts[character] + (ends[character] - starts[character]) * part

    /** True when the next letter will come on the left of [character]. */
    fun goesLeft(character: Int): Boolean {
        var at = character
        while (at > first && starts[at] == ends[at] && lines[at - 1] == lines[at]) at--
        if (starts[at] != ends[at]) return ends[at] < starts[at]
        return checkNotNull(layout).getParagraphDirection(0) == ResolvedTextDirection.Rtl
    }

    /** Draws everything up to [character], which is the one that is being typed at [time]. */
    fun ContentDrawScope.drawTyped(
        plan: TypingPlan,
        character: Int,
        time: Float,
    ) {
        val text = checkNotNull(layout)
        // The ink of the last few letters is still developing.
        var fresh = character + 1
        while (fresh > first && time < plan.doneAt(fresh - 1) + TypingPlan.Develop) fresh--

        val room = text.getLineBottom(0) - text.getLineTop(0)
        val line = lines[character]
        val firstLine = min(line, if (fresh <= character) lines[fresh] else line)
        val top = if (firstLine == 0) -room else text.cutBelow(firstLine - 1)
        val canvas = drawContext.canvas
        if (firstLine > 0) {
            canvas.save()
            canvas.clipRect(-room, -room, size.width + room, top)
            drawContent()
            canvas.restore()
        }
        trace(text, firstLine, character, room, size.width, size.height)
        canvas.save()
        canvas.clipPath(outline)
        if (fresh > character) {
            drawContent()
        } else {
            canvas.saveLayer(layer(top, size.width, size.height, room), layerPaint)
            drawContent()
            for (at in fresh..character) {
                eraser.top = topOf(text, lines[at], room)
                eraser.bottom = bottomOf(text, lines[at], room, size.height)
                eraser.erase(
                    canvas = canvas,
                    start = starts[at],
                    end = ends[at],
                    startAge = (time - plan.timeOf(at)) / TypingPlan.Develop,
                    endAge = (time - plan.doneAt(at)) / TypingPlan.Develop,
                    before = if (opens(text, lines[at], starts[at])) room else 0f,
                    after = if (opens(text, lines[at], ends[at])) room else 0f,
                )
            }
            canvas.restore()
        }
        canvas.restore()
    }

    /** Puts the outline around all typed characters from [firstLine] until [character]. */
    private fun trace(
        text: TextLayoutResult,
        firstLine: Int,
        character: Int,
        room: Float,
        width: Float,
        height: Float,
    ) {
        outline.rewind()
        val line = lines[character]
        val top = topOf(text, line, room)
        if (firstLine < line) add(-room, topOf(text, firstLine, room), width + room, top)

        var at = character
        while (at > first && lines[at - 1] == line) at--
        val bottom = bottomOf(text, line, room, height)
        // Neighbors become one rectangle. There is more than one when directions mix.
        var left = min(starts[at], ends[at])
        var right = max(starts[at], ends[at])
        while (++at <= character) {
            val nextLeft = min(starts[at], ends[at])
            val nextRight = max(starts[at], ends[at])
            if (abs(nextLeft - right) >= 1f && abs(nextRight - left) >= 1f) {
                addStretch(text, line, left, right, top, bottom)
                left = nextLeft
                right = nextRight
            } else {
                left = min(left, nextLeft)
                right = max(right, nextRight)
            }
        }
        addStretch(text, line, left, right, top, bottom)
    }

    private fun addStretch(
        text: TextLayoutResult,
        line: Int,
        left: Float,
        right: Float,
        top: Float,
        bottom: Float,
    ) {
        if (left == right) return
        val room = bottom - top
        add(
            left = if (opens(text, line, left)) left - room else left,
            top = top,
            right = if (opens(text, line, right)) right + room else right,
            bottom = bottom,
        )
    }

    private fun add(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ) {
        outline.moveTo(left, top)
        outline.lineTo(right, top)
        outline.lineTo(right, bottom)
        outline.lineTo(left, bottom)
        outline.close()
    }

    /** True at both ends of a line. Only ink that hangs out is beyond them, so none has to be cut. */
    private fun opens(
        text: TextLayoutResult,
        line: Int,
        x: Float,
    ): Boolean = x <= text.getLineLeft(line) + 0.5f || x >= text.getLineRight(line) - 0.5f

    private fun topOf(
        text: TextLayoutResult,
        line: Int,
        room: Float,
    ): Float = if (line == 0) -room else text.cutBelow(line - 1)

    private fun bottomOf(
        text: TextLayoutResult,
        line: Int,
        room: Float,
        height: Float,
    ): Float = if (line == text.lineCount - 1) height + room else text.cutBelow(line)

    private fun layer(
        top: Float,
        width: Float,
        height: Float,
        room: Float,
    ): Rect {
        val right = width + room
        val bottom = height + room
        if (layer.topLeft != Offset(-room, top) || layer.bottomRight != Offset(right, bottom)) {
            layer = Rect(-room, top, right, bottom)
        }
        return layer
    }
}
