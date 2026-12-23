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

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.OneShotEffectNode
import dev.glint.compose.core.prefersReducedMotion
import kotlin.math.max
import kotlin.math.min
import kotlin.time.DurationUnit

/**
 * Text that arrives in pieces, such as the answer of an AI. New words fade in softly, one after
 * the other, and everything that was already there stays perfectly still.
 *
 * ```
 * val answer by viewModel.answer.collectAsState("")
 * StreamingText(answer, style = MaterialTheme.typography.bodyLarge)
 * ```
 *
 * Keep passing the whole text so far. Only what was added at the end animates. A text that is
 * already complete when it first appears is shown at once, so scrolling back through a chat never
 * replays it. The same goes for a text that is replaced by a different one. If the first words
 * should fade in as well, put this on the screen with an empty text before they arrive.
 *
 * The text is laid out as a whole and never cut into letters, so Arabic stays joined and mixed
 * languages and emoji keep their order. Unless [style] sets a direction, each text decides for
 * itself: an Arabic answer runs from right to left, also in an English app.
 *
 * Screen readers always get the full plain text. It looks the same on every Android version and on
 * iOS. Under reduced motion new words simply appear.
 *
 * @param text everything that has arrived so far.
 * @param style give it a color. Like every `BasicText`, it is black otherwise.
 * @param spec how new words fade in.
 * @param onTextLayout called with each new layout, the same as in `BasicText`.
 */
@ExperimentalGlintApi
@Composable
public fun StreamingText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    spec: StreamingTextSpec = StreamingTextDefaults.Spec,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    StreamingText(remember(text) { AnnotatedString(text) }, modifier, style, spec, overflow, maxLines, onTextLayout)
}

/** The same for text with styles and links, for example an answer turned from Markdown into an [AnnotatedString]. */
@ExperimentalGlintApi
@Composable
public fun StreamingText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    spec: StreamingTextSpec = StreamingTextDefaults.Spec,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val holder = remember { LayoutHolder() }
    val directed = remember(style) { style.withOwnDirection() }
    BasicText(
        text = text,
        modifier = modifier then StreamingTextElement(text.text, directed, spec, holder),
        style = directed,
        onTextLayout =
            remember(holder, onTextLayout) {
                { result: TextLayoutResult ->
                    holder.layout = result
                    onTextLayout?.invoke(result)
                }
            },
        overflow = overflow,
        maxLines = maxLines,
    )
}

/** Shared instances, so a call that passes nothing never builds a new spec. */
public object StreamingTextDefaults {
    public val Spec: StreamingTextSpec = StreamingTextSpec()
}

/** Lets the text pick its direction, unless the app already did. */
internal fun TextStyle.withOwnDirection(): TextStyle =
    if (textDirection == TextDirection.Unspecified) copy(textDirection = TextDirection.Content) else this

private class StreamingTextElement(
    private val text: String,
    private val style: TextStyle,
    private val spec: StreamingTextSpec,
    private val holder: LayoutHolder,
) : ModifierNodeElement<StreamingTextNode>() {
    override fun create() = StreamingTextNode(text, style, spec, holder)

    override fun update(node: StreamingTextNode) = node.update(text, style, spec, holder)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StreamingTextElement) return false
        return text == other.text && style == other.style && spec == other.spec && holder === other.holder
    }

    override fun hashCode(): Int = 31 * text.hashCode() + spec.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "streamingText"
        properties["spec"] = spec
    }
}

@OptIn(InternalGlintApi::class)
private class StreamingTextNode(
    private var text: String,
    private var style: TextStyle,
    private var spec: StreamingTextSpec,
    private var holder: LayoutHolder,
) : OneShotEffectNode(),
    DrawModifierNode {
    private val words = WordQueue()
    private val covers = WordCovers()
    private var now = 0f

    fun update(
        newText: String,
        newStyle: TextStyle,
        newSpec: StreamingTextSpec,
        newHolder: LayoutHolder,
    ) {
        style = newStyle
        spec = newSpec
        holder = newHolder
        if (newText == text) return
        val from = newTextStart(text, newText)
        text = newText
        covers.forget()
        if (from < 0 || !isAttached || prefersReducedMotion()) {
            words.clear()
            if (isAttached) rest()
        } else {
            words.trim(from)
            if (from < text.length) appear(from)
        }
    }

    /** Lets everything from [from] on fade in. */
    private fun appear(from: Int) {
        if (!isPlaying) {
            words.clear()
            now = 0f
            play()
        }
        words.add(text, from, now, spec.stagger.toDouble(DurationUnit.SECONDS).toFloat())
    }

    override fun onPlay(seconds: Float): Boolean {
        now = seconds
        invalidateDraw()
        return words.advance(now, fade)
    }

    override fun onRest() {
        words.clear()
        covers.forget()
        if (isAttached) invalidateDraw()
    }

    private val fade: Float get() = spec.fade.toDouble(DurationUnit.SECONDS).toFloat()

    override fun ContentDrawScope.draw() {
        val layout = holder.layout
        if (words.isEmpty || layout == null) {
            drawContent()
            return
        }
        covers.update(layout, words)
        val pictures = covers.pictures
        val room = pictures.room
        val canvas = drawContext.canvas
        // Lines that are finished are drawn straight to the screen. Only the few lines below them
        // need a layer, so a long answer costs no more than a short one.
        with(pictures) { drawLinesBefore(covers.line, style) }
        for (line in covers.line until min(covers.line + pictures.count, layout.lineCount)) {
            canvas.save()
            canvas.clipRect(-room, pictures.topOf(line), size.width + room, size.height + room)
            canvas.saveLayer(covers.layer, covers.layerPaint)
            with(pictures) { drawPicture(pictureOf(line), style) }
            covers.erase(canvas, pictures.pictureOf(line), words, now, fade)
            canvas.restore()
            canvas.restore()
        }
    }
}

/** Where the words that are still appearing are on screen. Worked out once per layout. */
private class WordCovers {
    val pictures = LinePictures()
    val layerPaint = Paint()
    var layer = Rect.Zero
        private set

    /** All lines before this one have fully appeared. */
    var line = 0
        private set

    private val eraser = SoftEraser()
    private var layout: TextLayoutResult? = null
    private var firstWord = -1
    private var count = 0
    private var words = IntArray(InitialSize)
    private var lines = IntArray(InitialSize)

    /** Where each piece is and when it appears, six numbers in a row. */
    private var pieces = FloatArray(InitialSize * PieceSize)

    fun forget() {
        layout = null
        pictures.forget()
    }

    fun update(newLayout: TextLayoutResult, queue: WordQueue) {
        if (newLayout === layout && queue.first == firstWord) return
        val length = newLayout.layoutInput.text.length
        line = newLayout.getLineForOffset(queue.startOf(queue.first).coerceAtMost(length))
        if (newLayout !== layout) {
            // The deep letters of the line above reach down to it, so that one is needed as well.
            pictures.update(newLayout, from = max(0, line - 1))
            measure(newLayout, queue)
        }
        layout = newLayout
        firstWord = queue.first
        val room = pictures.room
        layer = Rect(-room, pictures.topOf(line), newLayout.size.width + room, newLayout.size.height + room)
    }

    private fun measure(layout: TextLayoutResult, queue: WordQueue) {
        val text = layout.layoutInput.text.text
        val room = pictures.room
        count = 0
        for (word in queue.first until queue.last) {
            val wordStart = queue.startOf(word)
            val wordLength = (queue.endOf(word) - wordStart).toFloat()
            layout.forEachPiece(wordStart, queue.endOf(word)) { line, from, to, rightToLeft, box ->
                // Slanted letters lean over the space before them, so take some of it along.
                val lean = if (from > 0 && text[from - 1].isWhitespace()) box.height * Lean else 0f
                // Nothing stands beyond the ends of a line, so there all of the ink can be covered.
                val opensLeft = box.left <= layout.getLineLeft(line) + 0.5f
                val opensRight = box.right >= layout.getLineRight(line) - 0.5f
                val at = add(word, line)
                pieces[at + Start] = if (rightToLeft) box.right else box.left
                pieces[at + End] = if (rightToLeft) box.left else box.right
                pieces[at + StartPart] = (from - wordStart) / wordLength
                pieces[at + EndPart] = (to - wordStart) / wordLength
                pieces[at + Before] = if (if (rightToLeft) opensRight else opensLeft) room else lean
                pieces[at + After] = if (if (rightToLeft) opensLeft else opensRight) room else 0f
            }
        }
    }

    /** Makes room for one more piece and returns where its numbers go. */
    private fun add(word: Int, line: Int): Int {
        if (count == words.size) {
            words = words.copyOf(count * 2)
            lines = lines.copyOf(count * 2)
            pieces = pieces.copyOf(count * 2 * PieceSize)
        }
        words[count] = word
        lines[count] = line
        return PieceSize * count++
    }

    /** Takes away the part of each word in [picture] that should not be visible yet. */
    fun erase(
        canvas: Canvas,
        picture: Int,
        queue: WordQueue,
        now: Float,
        fade: Float,
    ) {
        for (i in 0 until count) {
            val word = words[i]
            if (word < queue.first || pictures.pictureOf(lines[i]) != picture) continue
            val at = i * PieceSize
            val since = now - queue.timeOf(word)
            val span = queue.spanOf(word)
            eraser.top = pictures.topOf(lines[i])
            eraser.bottom = pictures.bottomOf(lines[i])
            eraser.erase(
                canvas = canvas,
                start = pieces[at + Start],
                end = pieces[at + End],
                startAge = age(since - pieces[at + StartPart] * span, fade),
                endAge = age(since - pieces[at + EndPart] * span, fade),
                before = pieces[at + Before],
                after = pieces[at + After],
            )
        }
    }

    private fun age(since: Float, fade: Float): Float =
        if (fade > 0f) {
            since / fade
        } else if (since >= 0f) {
            1f
        } else {
            0f
        }

    private companion object {
        const val InitialSize = 32
        const val Lean = 0.08f

        const val Start = 0
        const val End = 1
        const val StartPart = 2
        const val EndPart = 3
        const val Before = 4
        const val After = 5
        const val PieceSize = 6
    }
}
