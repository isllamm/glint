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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.withSave
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.round

/**
 * A text as two pictures: one has only its even lines, the other only its odd ones.
 *
 * Lines cannot be cut apart like strips of paper. The Arabic ج hangs down into the next line, and
 * the hamza of أ stands in the line before. With a small line height both are at the same height,
 * so no cut between the two lines is right. In these pictures every line has an empty one on both
 * sides, and a cut through the middle of that never touches any ink.
 *
 * Each picture is laid out like the text itself, so all letters are exactly where they belong.
 */
internal class LinePictures {
    private var layout: TextLayoutResult? = null
    private var even: TextLayoutResult? = null
    private var odd: TextLayoutResult? = null

    /** The first line that is in the pictures. */
    var first = 0
        private set

    /** The top of both pictures, measured from the top of the text. */
    private var offset = 0f

    /** How far ink may reach outside the text's own box. */
    var room = 0f
        private set

    /** A text with a single line is its own picture. */
    val count: Int get() = if (odd == null) 1 else 2

    fun forget() {
        layout = null
        even = null
        odd = null
    }

    /** @param from the first line that is needed. Leaving out what is above keeps long texts cheap. */
    fun update(newLayout: TextLayoutResult, from: Int = 0) {
        if (newLayout === layout) return
        forget()
        layout = newLayout
        room = newLayout.getLineBottom(0) - newLayout.getLineTop(0)
        if (newLayout.lineCount > 1) {
            first = newLayout.startOfTail(from)
            if (!split(newLayout, from) && first > 0) {
                first = 0
                split(newLayout, from)
            }
        }
    }

    private fun split(text: TextLayoutResult, from: Int): Boolean {
        val picture = text.everyOtherLine(first, rest = 0)
        offset = text.offsetOf(picture, first, from) ?: return false
        even = picture
        odd = text.everyOtherLine(first, rest = 1)
        return true
    }

    /** Which picture has [line]. */
    fun pictureOf(line: Int): Int = if (count == 1) 0 else line % 2

    /** Where [line] starts in its picture. Everything above belongs to the lines before it. A whole pixel. */
    fun topOf(line: Int): Float {
        val text = checkNotNull(layout)
        return when {
            line < count -> -room
            line >= text.lineCount -> text.size.height + room
            count == 1 -> round(text.getLineTop(line))
            else -> round((text.getLineTop(line - 1) + text.getLineBottom(line - 1)) / 2f)
        }
    }

    /** Where [line] ends in its picture. */
    fun bottomOf(line: Int): Float = topOf(line + count)

    /** Draws all lines before [line], in full. Only the last of them can reach down to [line]. */
    fun ContentDrawScope.drawLinesBefore(line: Int, style: TextStyle) {
        if (line == 0) return
        val top = topOf(line)
        val canvas = drawContext.canvas
        canvas.withSave {
            canvas.clipRect(-room, -room, size.width + room, top)
            drawContent()
        }
        canvas.withSave {
            canvas.clipRect(-room, top, size.width + room, bottomOf(line - 1))
            drawPicture(pictureOf(line - 1), style)
        }
    }

    /** Draws one picture, in the same way as `BasicText` draws the whole text. */
    fun ContentDrawScope.drawPicture(picture: Int, style: TextStyle) {
        val lines = if (picture == 0) even else odd
        if (count == 1 || lines == null) {
            drawContent()
            return
        }
        val shadow = style.shadow ?: Shadow.None
        val decoration = style.textDecoration ?: TextDecoration.None
        val drawStyle = style.drawStyle ?: Fill
        val brush = style.brush
        translate(top = offset) {
            if (brush != null) {
                drawText(lines, brush, Offset.Zero, style.alpha, shadow, decoration, drawStyle)
            } else {
                val color = style.color.takeOrElse { Color.Black }
                drawText(lines, color, shadow = shadow, textDecoration = decoration, drawStyle = drawStyle)
            }
        }
    }
}

/**
 * The first line that has to be laid out again, when nothing above [line] is needed.
 *
 * It starts a paragraph. Whatever is above that has no say in how the text from there on is laid
 * out, unless the text is cut off somewhere or has one gradient all over. And it is not [line]
 * itself, because the first line of a text is not always placed like the others.
 */
private fun TextLayoutResult.startOfTail(line: Int): Int {
    val text = layoutInput.text
    val gradient = layoutInput.style.brush != null || text.spanStyles.any { it.item.brush != null }
    val needsAll = gradient || hasVisualOverflow || layoutInput.placeholders.isNotEmpty()
    if (needsAll || line < 2) return 0
    var first = line - 1
    while (first > 0 && text[getLineStart(first) - 1] != '\n') first--
    return first
}

/** The text from line [first] on, with ink only in the even lines, or in the odd ones when [rest] is 1. */
private fun TextLayoutResult.everyOtherLine(first: Int, rest: Int): TextLayoutResult {
    val input = layoutInput
    val from = getLineStart(first)
    val length = input.text.length
    val text =
        buildAnnotatedString {
            append(input.text.subSequence(from, length))
            for (line in first until lineCount) {
                if (line % 2 == rest) continue
                val end = if (line == lineCount - 1) length else getLineEnd(line)
                if (end > getLineStart(line)) addStyle(NoInk, getLineStart(line) - from, end - from)
            }
        }
    val width = ceil(multiParagraph.width).toInt()
    return TextMeasurer(input.fontFamilyResolver, input.density, input.layoutDirection, cacheSize = 0).measure(
        text = text,
        style = if (first == 0) input.style else input.style.copy(textDirection = directionFrom(first)),
        overflow = input.overflow,
        softWrap = input.softWrap,
        maxLines = input.maxLines,
        placeholders = input.placeholders,
        constraints = Constraints.fitPrioritizingWidth(width, width, 0, input.constraints.maxHeight),
    )
}

/** Without the words above it a text could decide for another direction. */
private fun TextLayoutResult.directionFrom(first: Int): TextDirection {
    val direction = getParagraphDirection(getLineStart(first))
    for (line in first until lineCount) {
        if (getParagraphDirection(getLineStart(line)) != direction) return layoutInput.style.textDirection
    }
    return if (direction == ResolvedTextDirection.Rtl) TextDirection.Rtl else TextDirection.Ltr
}

/**
 * How far [tail], which begins with line [first], has to move down to be where this text has it.
 * Null when a line from [from] on does not fit exactly.
 */
private fun TextLayoutResult.offsetOf(
    tail: TextLayoutResult,
    first: Int,
    from: Int,
): Float? {
    if (tail.lineCount != lineCount - first) return null
    val start = getLineStart(first)
    val offset = getLineBaseline(from) - tail.getLineBaseline(from - first)
    val fits =
        (from until lineCount).all { line ->
            val same = line - first
            getLineEnd(line) == tail.getLineEnd(same) + start &&
                abs(getLineLeft(line) - tail.getLineLeft(same)) < 0.01f &&
                abs(getLineRight(line) - tail.getLineRight(same)) < 0.01f &&
                abs(getLineBaseline(line) - tail.getLineBaseline(same) - offset) < 0.01f &&
                getParagraphDirection(getLineStart(line)) == tail.getParagraphDirection(tail.getLineStart(same))
        }
    return if (fits) offset else null
}

/**
 * Leaves the space of the letters, but nothing to see. A clear color would do, if a color could win
 * over the gradient of a text.
 */
private val NoInk =
    SpanStyle(
        brush = Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)),
        alpha = 0f,
        background = Color.Transparent,
        textDecoration = TextDecoration.None,
        shadow = Shadow(Color.Transparent),
    )
