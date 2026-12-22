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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.OneShotEffectNode
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit

/**
 * A number whose digits roll to their new value, like the wheels of an odometer. For balances,
 * scores, prices and counters.
 *
 * ```
 * RollingNumber(balance, style = MaterialTheme.typography.displaySmall, format = { "$it EGP" })
 * ```
 *
 * Only the digits that changed move. They roll up when the number grows and down when it shrinks,
 * the last digit first. A number that changes again on the way goes on from where it is.
 *
 * [format] adds whatever you want around the digits: separators, decimals, a currency. All of that
 * slides and fades. Digits of every script roll, so a format that returns ١٬٢٥٠ just works.
 *
 * It is one line high, stands on the same baseline as normal text, and grows and shrinks smoothly
 * with the number. The first value is simply shown.
 *
 * Screen readers get the final value only. It looks the same on every Android version and on iOS.
 * Under reduced motion the digits that changed fade in without moving.
 *
 * @param style give it a color. Like every `BasicText`, it is black otherwise.
 * @param format turns the value into what is shown.
 * @param spec the speed and the edges.
 */
@ExperimentalGlintApi
@Composable
public fun RollingNumber(
    value: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    format: (Long) -> String = { it.toString() },
    spec: RollingNumberSpec = RollingNumberDefaults.Spec,
) {
    RollingText(format(value), value, modifier, style, spec)
}

/** The same for an [Int]. */
@ExperimentalGlintApi
@Composable
public fun RollingNumber(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    format: (Int) -> String = { it.toString() },
    spec: RollingNumberSpec = RollingNumberDefaults.Spec,
) {
    RollingText(format(value), value.toLong(), modifier, style, spec)
}

/** The same for a [Double]. Only you know how many decimals it needs, so [format] has no default. */
@ExperimentalGlintApi
@Composable
public fun RollingNumber(
    value: Double,
    format: (Double) -> String,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    spec: RollingNumberSpec = RollingNumberDefaults.Spec,
) {
    RollingText(format(value), value, modifier, style, spec)
}

/** Shared instances, so a call that passes nothing never builds a new spec. */
public object RollingNumberDefaults {
    /** Lets people see that the number changed, and where it goes. For balances and totals. */
    public val Spec: RollingNumberSpec = RollingNumberSpec()

    /** For numbers that change often, such as a score, a timer or the count next to a like. */
    public val Quick: RollingNumberSpec = RollingNumberSpec(duration = 400.milliseconds, stagger = 20.milliseconds)
}

@Composable
private fun RollingText(
    text: String,
    value: Number,
    modifier: Modifier,
    style: TextStyle,
    spec: RollingNumberSpec,
) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val directed = remember(style) { style.withOwnDirection() }
    Layout(
        modifier =
            modifier
                .semantics { this.text = AnnotatedString(text) }
                .then(RollingNumberElement(text, value, directed, spec, measurer)),
        measurePolicy = { _, constraints -> layout(constraints.minWidth, constraints.minHeight) {} },
    )
}

private class RollingNumberElement(
    private val text: String,
    private val value: Number,
    private val style: TextStyle,
    private val spec: RollingNumberSpec,
    private val measurer: TextMeasurer,
) : ModifierNodeElement<RollingNumberNode>() {
    override fun create() = RollingNumberNode(text, value, style, spec, measurer)

    override fun update(node: RollingNumberNode) = node.update(text, value, style, spec, measurer)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RollingNumberElement) return false
        return text == other.text &&
            value == other.value &&
            style == other.style &&
            spec == other.spec &&
            measurer === other.measurer
    }

    override fun hashCode(): Int = 31 * (31 * text.hashCode() + style.hashCode()) + spec.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "rollingNumber"
        properties["value"] = value
        properties["spec"] = spec
    }
}

@OptIn(InternalGlintApi::class)
private class RollingNumberNode(
    private var text: String,
    private var value: Number,
    private var style: TextStyle,
    private var spec: RollingNumberSpec,
    private var measurer: TextMeasurer,
) : OneShotEffectNode(),
    LayoutModifierNode,
    DrawModifierNode {
    private var font = NumberFont(measurer, style)
    private var line = font.line(text)

    /** From left to right, those that are leaving included. */
    private val columns = mutableListOf<NumberColumn>()
    private val window = NumberWindow()

    /** Seconds of the current run that the columns have already seen. */
    private var seen = 0f
    private var measuredWidth = -1

    init {
        show(forward = true)
        finish()
    }

    // Everything that needs a new layout or picture asks for it here.
    override val shouldAutoInvalidate: Boolean get() = false

    fun update(
        newText: String,
        newValue: Number,
        newStyle: TextStyle,
        newSpec: RollingNumberSpec,
        newMeasurer: TextMeasurer,
    ) {
        // A new color must not stop the wheels: turning green on the way up is what many apps do.
        val sameFont = newMeasurer === measurer && newStyle.hasSameLayoutAffectingAttributes(style)
        val sameText = newText == text
        val forward = !newValue.isLessThan(value)
        text = newText
        value = newValue
        style = newStyle
        spec = newSpec
        measurer = newMeasurer
        if (sameFont && sameText) {
            invalidateDraw()
            return
        }
        if (sameFont) {
            line = font.line(text)
            show(forward)
            if (!isPlaying) {
                seen = 0f
                play()
            }
            if (isPlaying && calm) finishWithFade()
        } else {
            lookAgain()
        }
        invalidateMeasurement()
        invalidateDraw()
    }

    /** Starts over at rest, with a new font, text size or screen density. */
    private fun lookAgain() {
        font = NumberFont(measurer, style)
        line = font.line(text)
        columns.clear()
        show(forward = true)
        finish()
        if (isPlaying) rest()
    }

    /** Tells every column where it belongs now that the number is [text]. */
    private fun show(forward: Boolean) {
        val direction = if (forward) 1f else -1f
        val parts = line.placedParts(text)
        val old = columns.toList()
        val leaving = old.filter { column -> !column.isLeaving && parts.none { it.part.key == column.key } }
        // The change runs from the last digit to the first, as it does when one carries over.
        val changing = parts.filter { changes(it.part, old) }.map { it.part.key } + leaving.map { it.key }
        val order = changing.map { it.place }.distinct().sorted()
        val stagger = spec.stagger.toDouble(DurationUnit.SECONDS).toFloat()

        fun delayOf(column: NumberColumn) = order.indexOf(column.key.place).coerceAtLeast(0) * stagger
        val new =
            parts.mapIndexed { i, placed ->
                val part = placed.part
                val known = old.find { it.key == part.key }
                val column = known ?: NumberColumn(part.key).also { it.startClosed() }
                val end = if (i < parts.lastIndex) parts[i + 1].box.left else placed.box.right
                val wheel = column.fill(part, known != null, forward)
                column.direction = direction
                column.aim(wheel, end - placed.box.left, open = true, delay = delayOf(column))
                column
            }
        for (column in leaving) {
            column.direction = direction
            column.aim(column.stop.toFloat(), column.finalRoom, open = false, delay = delayOf(column))
        }
        val merged = mergeLeaving(old, new)
        columns.clear()
        columns += merged
    }

    private fun changes(part: NumberPart, old: List<NumberColumn>): Boolean {
        val column = old.find { it.key == part.key } ?: return true
        return column.isLeaving || (part.digit >= 0 && column.stop.mod(10) != part.digit)
    }

    /** Gives the column its digit or sign. Returns where its wheel has to stop. */
    private fun NumberColumn.fill(
        part: NumberPart,
        known: Boolean,
        forward: Boolean,
    ): Float {
        if (part.digit < 0) {
            show(font.sign(text.substring(part.start, part.end), line.getBidiRunDirection(part.start)))
            return 0f
        }
        digits = font.wheel(text[part.start] - part.digit)
        if (!known) wheel.snapTo(part.digit.toFloat())
        return if (known) wheelStop(stop, part.digit, forward).toFloat() else part.digit.toFloat()
    }

    private fun finish() {
        columns.removeAll { it.isLeaving }
        for (column in columns) column.finish()
    }

    /** Reduced motion: everything is in its place at once, and what is new fades in there. */
    private fun finishWithFade() {
        columns.removeAll { it.isLeaving }
        for (column in columns) column.finishWithFade()
    }

    override fun onPlay(seconds: Float): Boolean {
        val pace = Spring.paceFor(spec.duration.toDouble(DurationUnit.SECONDS).toFloat())
        val passed = seconds - seen
        seen = seconds
        var busy = false
        for (i in columns.indices.reversed()) {
            if (columns[i].step(passed, pace)) {
                busy = true
            } else if (columns[i].isGone) {
                columns.removeAt(i)
            }
        }
        if (ceil(shownWidth()).toInt() != measuredWidth) invalidateMeasurement()
        invalidateDraw()
        return busy
    }

    override fun onRest() {
        finish()
        if (!isAttached) return
        if (ceil(shownWidth()).toInt() != measuredWidth) invalidateMeasurement()
        invalidateDraw()
    }

    private fun shownWidth(): Float {
        var width = 0f
        for (i in columns.indices) width += columns[i].width
        return width
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        // Fonts can arrive late. Asking here is what brings us back when they do.
        if (line.multiParagraph.intrinsics.hasStaleResolvedFonts) lookAgain()
        measuredWidth = ceil(shownWidth()).toInt()
        val width = constraints.constrainWidth(measuredWidth)
        val height = constraints.constrainHeight(line.size.height)
        val placeable = measurable.measure(Constraints.fixed(width, height))
        val baselines =
            mapOf<AlignmentLine, Int>(
                FirstBaseline to line.firstBaseline.roundToInt(),
                LastBaseline to line.lastBaseline.roundToInt(),
            )
        return layout(width, height, baselines) { placeable.place(0, 0) }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val brush = style.brush
        if (brush == null) {
            drawNumber()
        } else {
            // Through a layer, so that a gradient runs across the whole number and not each digit.
            val canvas = drawContext.canvas
            window.resize(size.width, line.size.height.toFloat())
            window.open(canvas)
            drawNumber()
            drawRect(brush, alpha = style.alpha.takeUnless { it.isNaN() } ?: 1f, blendMode = BlendMode.SrcIn)
            canvas.restore()
        }
    }

    private fun ContentDrawScope.drawNumber() {
        val canvas = drawContext.canvas
        val height = line.size.height.toFloat()
        val shown = shownWidth()
        val start = (size.width - shown) * alignment()
        val tooWide = shown > size.width + 1f
        if (tooWide) {
            canvas.save()
            canvas.clipRect(0f, 0f, size.width, size.height)
        }
        window.resize(size.width, height)
        var moving = false
        var x = start
        for (i in columns.indices) {
            val column = columns[i]
            if (column.isMoving) moving = true else column.draw(canvas, x, height)
            x += column.width
        }
        if (moving) {
            window.soften(line.firstBaseline, letterSize(style), spec.edgeFade)
            window.open(canvas)
            x = start
            for (i in columns.indices) {
                val column = columns[i]
                if (column.isMoving) {
                    column.draw(canvas, x, height)
                    window.dim(canvas, x, x + column.width, column.haze)
                }
                x += column.width
            }
            window.close(canvas)
        }
        if (tooWide) canvas.restore()
    }

    /** 0 when the number stands on the left of its element, 1 on the right. */
    private fun alignment(): Float {
        val fromRight = line.getParagraphDirection(0) == ResolvedTextDirection.Rtl
        return when (style.textAlign) {
            TextAlign.Left -> 0f
            TextAlign.Right -> 1f
            TextAlign.Center -> 0.5f
            TextAlign.End -> if (fromRight) 0f else 1f
            else -> if (fromRight) 1f else 0f
        }
    }

    private fun NumberColumn.draw(
        canvas: Canvas,
        x: Float,
        height: Float,
    ) {
        val seen = visibility
        if (seen <= 0f) return
        if (seen < 1f) window.fade(canvas, seen)
        // It comes from where the wheels come from and leaves to where they go.
        val slide = (if (isLeaving) -direction else direction) * (1f - seen) * height * Slide
        val wheelDigits = digits
        if (wheelDigits == null) {
            drawSign(canvas, x, slide, height)
        } else {
            val at = floor(wheel.value).toInt()
            val part = wheel.value - at
            drawDigit(canvas, wheelDigits, at, x, slide - part * height)
            if (part > 0f) drawDigit(canvas, wheelDigits, at + 1, x, slide + (1f - part) * height)
        }
        if (seen < 1f) canvas.restore()
    }

    private fun NumberColumn.drawDigit(
        canvas: Canvas,
        wheelDigits: Array<Glyph>,
        place: Int,
        x: Float,
        y: Float,
    ) {
        val glyph = wheelDigits[place.mod(10)]
        // The digit it stops at has the width it gets in the finished line, which can be a little
        // less than its own. The others are centered in the column.
        val own = if (place.mod(10) == stop.mod(10)) finalRoom else glyph.width
        paint(canvas, glyph, x + (room - own) / 2f, y)
    }

    private fun NumberColumn.drawSign(
        canvas: Canvas,
        x: Float,
        y: Float,
        height: Float,
    ) {
        val new = swap.value
        val old = oldSign
        val current = sign ?: return
        if (old == null || new >= 1f) {
            paint(canvas, current, x, y)
            return
        }
        window.fade(canvas, 1f - new)
        paint(canvas, old, x, y - direction * new * height * Slide)
        canvas.restore()
        window.fade(canvas, new)
        paint(canvas, current, x, y + direction * (1f - new) * height * Slide)
        canvas.restore()
    }

    private fun paint(
        canvas: Canvas,
        glyph: Glyph,
        x: Float,
        y: Float,
    ) {
        canvas.save()
        canvas.translate(x - glyph.left, y + line.firstBaseline - glyph.baseline)
        glyph.layout.multiParagraph.paint(
            canvas = canvas,
            color = if (style.brush == null) style.color.takeOrElse { Color.Black } else Color.Black,
            shadow = style.shadow,
            decoration = style.textDecoration,
            drawStyle = style.drawStyle,
        )
        canvas.restore()
    }

    private companion object {
        /** How far things that come and go slide, as a part of the line height. */
        const val Slide = 0.5f
    }
}

/** The opening through which moving digits are seen, with soft edges at the top and the bottom. */
private class NumberWindow {
    private val plain = Paint()
    private val faint = Paint()
    private val shade = Paint().apply { blendMode = BlendMode.DstOut }
    private val edges = Paint().apply { blendMode = BlendMode.DstIn }
    private var area = Rect.Zero
    private var height = 0f
    private var solidTop = -1f
    private var solidBottom = -1f

    fun resize(width: Float, newHeight: Float) {
        if (area.right == width + newHeight && height == newHeight) return
        height = newHeight
        area = Rect(-newHeight, 0f, width + newHeight, newHeight)
        solidTop = -1f
    }

    /** Fits the soft edges into the space that a resting digit leaves free above and below. */
    fun soften(
        baseline: Float,
        letter: Float,
        softness: Float,
    ) {
        val newTop = softness * ((baseline - DigitHeight * letter) / height).coerceIn(0f, 0.45f)
        val newBottom = 1f - softness * ((height - baseline) / height).coerceIn(0f, 0.45f)
        if (newTop == solidTop && newBottom == solidBottom) return
        solidTop = newTop
        solidBottom = newBottom
        edges.shader =
            LinearGradientShader(
                from = Offset.Zero,
                to = Offset(0f, height),
                colors =
                    Curve.map { Color.Black.copy(alpha = it) } + Curve.reversed().map { Color.Black.copy(alpha = it) },
                colorStops =
                    Curve.indices.map { newTop * it / Curve.lastIndex } +
                        Curve.indices.map { newBottom + (1f - newBottom) * it / Curve.lastIndex },
            )
    }

    fun open(canvas: Canvas) = canvas.saveLayer(area, plain)

    fun close(canvas: Canvas) {
        canvas.drawRect(area, edges)
        canvas.restore()
    }

    /** Makes what is between [left] and [right] fainter. */
    fun dim(
        canvas: Canvas,
        left: Float,
        right: Float,
        haze: Float,
    ) {
        if (haze <= 0f) return
        shade.alpha = haze * MaxHaze
        canvas.drawRect(left, 0f, right, height, shade)
    }

    /** Everything until the next restore is drawn with [alpha]. */
    fun fade(canvas: Canvas, alpha: Float) {
        faint.alpha = alpha
        canvas.saveLayer(area, faint)
    }

    private companion object {
        /** From the baseline to the top of a digit, as a part of the font size. */
        const val DigitHeight = 0.74f

        const val MaxHaze = 0.5f

        /** A soft start and a soft end, so the edge has no visible line where it begins. */
        val Curve = listOf(0f, 0.16f, 0.5f, 0.84f, 1f)
    }
}

/** Whether this comes before [other]. Large whole numbers are too precise for a [Double]. */
private fun Number.isLessThan(other: Number): Boolean =
    if (this is Long && other is Long) this < other else toDouble() < other.toDouble()
