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
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.OneShotEffectNode
import kotlin.math.ceil
import kotlin.math.max
import kotlin.time.DurationUnit

/**
 * Types a sentence, with a cursor, the way a person would: a little unevenly, and with a short
 * rest after each comma and full stop.
 *
 * ```
 * TypewriterText("What can I help you with?", style = MaterialTheme.typography.headlineMedium)
 * ```
 *
 * The whole text is laid out before the first letter appears. So the element has its final size
 * from the start, nothing around it moves, and no word ever jumps to the next line.
 *
 * It counts characters the way people do: a family emoji or a letter with its marks is one step.
 * Arabic is typed from the right with its letters already joined, and the cursor is always on the
 * side where the next letter will be, also where the direction changes inside a line. Unless
 * [style] sets a direction, the text decides for itself.
 *
 * Typing starts when the text comes into view and waits while it is out of view. A finished text
 * stays finished when the phone is rotated or a list scrolls back to it. A new [text] is typed from
 * its beginning.
 *
 * Screen readers get the whole text at once. It looks the same on every Android version and on
 * iOS. Under reduced motion the whole text appears at once, without a cursor that blinks.
 *
 * @param style give it a color. Like every `BasicText`, it is black otherwise.
 * @param spec the speed and the cursor.
 * @param playing false before the start keeps the text invisible, but its space taken. False later
 *   pauses the typing.
 * @param onFinished called once, when the last character is there. Also under reduced motion.
 */
@ExperimentalGlintApi
@Composable
public fun TypewriterText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    spec: TypewriterSpec = TypewriterDefaults.Spec,
    playing: Boolean = true,
    onFinished: (() -> Unit)? = null,
) {
    val holder = remember { LayoutHolder() }
    // Only read outside of composition, so finishing does not recompose anything.
    val finished = rememberSaveable(text) { mutableStateOf(false) }
    val directed = remember(style) { style.withOwnDirection() }
    val room = remember(spec.cursor, directed) { if (spec.cursor) roomForCursor(directed, holder) else Modifier }
    BasicText(
        text = text,
        modifier =
            modifier then room then
                TypewriterElement(text, directed, spec, playing, holder, finished, onFinished),
        style = directed,
        onTextLayout = remember(holder) { { holder.layout = it } },
    )
}

/** Shared instances, so a call that passes nothing never builds a new spec. */
public object TypewriterDefaults {
    public val Spec: TypewriterSpec = TypewriterSpec()

    /** Only the letters, for a place where a cursor would suggest that one can type there. */
    public val WithoutCursor: TypewriterSpec = TypewriterSpec(cursor = false)
}

/**
 * Makes the element a little wider than its text. Without that the cursor would stand on the last
 * letter of the longest line, or outside the element.
 */
private fun roomForCursor(style: TextStyle, holder: LayoutHolder): Modifier =
    Modifier.layout { measurable, constraints ->
        val room = ceil(cursorGap(style) + cursorWidth(style)).toInt()
        // Centered text stays in the middle, so it gets the same room on both sides.
        val centered = style.textAlign == TextAlign.Center
        val total = if (centered) room * 2 else room
        val text = measurable.measure(constraints.offset(horizontal = -total))
        val fromRight = holder.layout?.getParagraphDirection(0) == ResolvedTextDirection.Rtl
        layout(constraints.constrainWidth(text.width + total), text.height) {
            text.place(x = if (centered || fromRight) room else 0, y = 0)
        }
    }

internal fun Density.letterSize(style: TextStyle): Float = (if (style.fontSize.isSp) style.fontSize else 14.sp).toPx()

private fun Density.cursorWidth(style: TextStyle): Float = (letterSize(style) * 0.07f).coerceAtLeast(2.dp.toPx())

private fun Density.cursorGap(style: TextStyle): Float = letterSize(style) * 0.1f

private class TypewriterElement(
    private val text: String,
    private val style: TextStyle,
    private val spec: TypewriterSpec,
    private val playing: Boolean,
    private val holder: LayoutHolder,
    private val finished: MutableState<Boolean>,
    private val onFinished: (() -> Unit)?,
) : ModifierNodeElement<TypewriterNode>() {
    override fun create() = TypewriterNode(text, style, spec, playing, holder, finished, onFinished)

    override fun update(node: TypewriterNode) {
        node.onFinished = onFinished
        node.update(text, style, spec, playing, holder, finished)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TypewriterElement) return false
        return text == other.text &&
            style == other.style &&
            spec == other.spec &&
            playing == other.playing &&
            holder === other.holder &&
            finished === other.finished &&
            onFinished === other.onFinished
    }

    override fun hashCode(): Int = 31 * (31 * text.hashCode() + spec.hashCode()) + playing.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "typewriterText"
        properties["spec"] = spec
        properties["playing"] = playing
    }
}

@OptIn(InternalGlintApi::class)
private class TypewriterNode(
    private var text: String,
    private var style: TextStyle,
    private var spec: TypewriterSpec,
    private var playing: Boolean,
    private var holder: LayoutHolder,
    private var finished: MutableState<Boolean>,
    var onFinished: (() -> Unit)?,
) : OneShotEffectNode(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode {
    private var plan = newPlan()
    private val typed = TypedArea()

    /** Seconds since the first character, without the time it was paused. */
    private var time = if (finished.value) end else 0f

    /** What [time] was when the current run started. */
    private var resumedAt = 0f
    private var character = 0
    private var visible = false

    /** When nothing changes any more: the text is there and the cursor has come to rest. */
    private val end: Float get() = plan.duration + if (spec.cursor) cursorLife(spec.keepCursor) else 0f

    // Handled here instead: out of view the typing has to wait, not end.
    override val pauseWhenOffscreen: Boolean get() = false

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val bounds = coordinates.boundsInWindow()
        visible = bounds.width > 0f && bounds.height > 0f
        follow()
    }

    override fun onUnplaced() {
        visible = false
        follow()
    }

    override fun onDetach() {
        super.onDetach()
        visible = false
    }

    fun update(
        newText: String,
        newStyle: TextStyle,
        newSpec: TypewriterSpec,
        newPlaying: Boolean,
        newHolder: LayoutHolder,
        newFinished: MutableState<Boolean>,
    ) {
        val otherText = newText != text || newFinished !== finished
        val otherSpeed = newSpec.perCharacter != spec.perCharacter
        val wasOver = time >= end
        text = newText
        style = newStyle
        spec = newSpec
        playing = newPlaying
        holder = newHolder
        finished = newFinished
        if (otherText || otherSpeed) {
            plan = newPlan()
            typed.forget()
        }
        when {
            otherText -> moveTo(if (finished.value) end else 0f)

            wasOver -> moveTo(end)

            // Goes on from the same character at the new speed.
            otherSpeed && !finished.value -> moveTo(if (time > 0f) plan.timeOf(character) else 0f)
        }
        follow()
        invalidateDraw()
    }

    private fun newPlan() = TypingPlan(text, spec.perCharacter.toDouble(DurationUnit.SECONDS).toFloat())

    private fun moveTo(newTime: Float) {
        if (newTime < time) character = 0
        time = newTime
        if (isPlaying) rest()
    }

    /** Runs exactly while there is something to do and somebody to see it. */
    private fun follow() {
        val wanted = isAttached && visible && time < end && (playing || finished.value)
        if (wanted == isPlaying) return
        if (wanted) {
            resumedAt = time
            play()
        } else {
            rest()
        }
    }

    override fun onPlay(seconds: Float): Boolean {
        time = if (calm) end else resumedAt + seconds
        if (time >= plan.duration && !finished.value) {
            finished.value = true
            onFinished?.invoke()
        }
        invalidateDraw()
        return time < end
    }

    override fun onRest() {
        typed.forget()
        if (isAttached) invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        val layout = holder.layout
        if (layout == null || plan.size == 0) {
            drawContent()
            return
        }
        if (time <= 0f && (!isPlaying || calm)) return
        character = plan.characterAt(time, from = character)
        typed.measure(layout, plan, character)
        if (time >= plan.duration) drawContent() else with(typed) { drawTyped(plan, character, time, style) }
        if (spec.cursor) drawCursor(layout)
    }

    private fun ContentDrawScope.drawCursor(layout: TextLayoutResult) {
        val alpha = if (time < plan.duration) 1f else cursorAlpha(time - plan.duration, spec.keepCursor)
        if (alpha <= 0f) return
        val width = cursorWidth(style)
        val gap = cursorGap(style)
        val letter = letterSize(style)
        val edge = typed.edge(character, plan.progress(character, time))
        val left = if (typed.goesLeft(character)) edge - gap - width else edge + gap
        // Spaces at the end of a line can reach further than the element does.
        val fromRight = layout.getParagraphDirection(0) == ResolvedTextDirection.Rtl
        val centered = style.textAlign == TextAlign.Center
        val leftmost = if (centered || fromRight) -gap - width else 0f
        val rightmost = size.width + if (centered || !fromRight) gap else -width
        // A little taller than a capital letter, but never taller than a tight line has room for.
        val baseline = layout.getLineBaseline(typed.lineOf(character))
        val top = (baseline - 0.92f * letter).coerceAtLeast(0f)
        val bottom = (baseline + 0.24f * letter).coerceAtMost(size.height)
        drawRoundRect(
            color = spec.cursorColor.takeOrElse { style.color.takeOrElse { Color.Black } },
            topLeft = Offset(left.coerceIn(leftmost, max(leftmost, rightmost)), top),
            size = Size(width, max(0f, bottom - top)),
            cornerRadius = CornerRadius(width / 2f),
            alpha = alpha,
        )
    }
}

/** How strong the cursor is, [seconds] after the last character. */
internal fun cursorAlpha(seconds: Float, keep: Boolean): Float {
    if (seconds >= cursorLife(keep)) return if (keep) 1f else 0f
    val at = seconds % BLINK_PERIOD
    return when {
        at < BLINK_ON -> 1f
        at < BLINK_ON + BLINK_FADE -> 1f - smoothStep((at - BLINK_ON) / BLINK_FADE)
        at < BLINK_PERIOD - BLINK_FADE -> 0f
        else -> smoothStep((at - (BLINK_PERIOD - BLINK_FADE)) / BLINK_FADE)
    }
}

/** How long the cursor goes on after the last character, until it is gone or stands still. */
internal fun cursorLife(keep: Boolean): Float =
    if (keep) BLINKS * BLINK_PERIOD else (BLINKS - 1) * BLINK_PERIOD + BLINK_ON + BLINK_FADE

private const val BLINKS = 3
private const val BLINK_PERIOD = 1.06f
private const val BLINK_ON = 0.5f
private const val BLINK_FADE = 0.14f
