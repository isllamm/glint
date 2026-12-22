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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.abs

/** One piece of text that is laid out once and then only moved. */
internal class Glyph(
    val layout: TextLayoutResult,
) {
    val width: Float = layout.getLineRight(0) - layout.getLineLeft(0)
    val left: Float = layout.getLineLeft(0)
    val baseline: Float = layout.firstBaseline
}

/** One column of the number: a wheel with ten digits, or a sign such as a comma or a currency. */
internal class NumberColumn(
    val key: ColumnKey,
) {
    /** Which digit is in the middle of the wheel. It counts on past 9, one turn is 10. */
    val wheel = Spring(0f)

    /** How wide the column is when it is open. */
    private val space = Spring(0f)

    /** 1 while the column is open, 0 when it is closed and takes no space. */
    private val opening = Spring(1f)

    /** Only moves under reduced motion, where a change fades in and nothing else happens. */
    private val fade = Spring(1f)

    /** Digits only: the ten digits in the script of the number. */
    var digits: Array<Glyph>? = null

    /** Signs only: what is shown, and what it replaces until [swap] has gone from 0 to 1. */
    var sign: Glyph? = null
        private set
    var oldSign: Glyph? = null
        private set
    val swap = Spring(1f)

    /** 1 when everything moves up, because the number grows, and -1 when it moves down. */
    var direction = 0f

    // Where to go as soon as the wait is over.
    private var nextWheel = 0f
    private var nextRoom = 0f
    private var nextOpening = 1f
    private var wait = 0f

    var isMoving = false
        private set
    val isLeaving: Boolean get() = nextOpening == 0f
    val isGone: Boolean get() = opening.value == 0f && opening.target == 0f

    /** The digit it stops at, as a place on the wheel. */
    val stop: Int get() = nextWheel.toInt()
    val room: Float get() = space.value
    val finalRoom: Float get() = nextRoom
    val width: Float get() = space.value * opening.value

    /**
     * How much of the digit can be seen while the column opens or closes. It is there only while
     * there is room for it, so it never stands on top of the digit next to it.
     */
    val visibility: Float get() = smoothStep((opening.value - Closed) / (1f - Closed)) * fade.value

    /** From 0 to 1. A real wheel gets fainter the faster it spins. One that does not, flickers. */
    val haze: Float get() = ((abs(wheel.speed) - CalmSpeed) / (FastSpeed - CalmSpeed)).coerceIn(0f, 1f)

    /** It stays closed until its turn comes, so that there is room before the digit appears. */
    fun startClosed() {
        opening.snapTo(0f)
    }

    fun show(newSign: Glyph) {
        if (sign != null && sign !== newSign) {
            // A sign that has hardly appeared yet is replaced without a trace.
            if (swap.value > 0.5f) oldSign = sign
            swap.startFrom(0f)
            swap.target = 1f
        }
        sign = newSign
    }

    fun aim(
        newWheel: Float,
        newRoom: Float,
        open: Boolean,
        delay: Float,
    ) {
        nextWheel = newWheel
        nextRoom = newRoom
        nextOpening = if (open) 1f else 0f
        // Something that already moves must not stop for a new number, or it would never arrive
        // when numbers come quickly.
        if (wait <= 0f && !isMoving) wait = delay
        if (wait <= 0f) go()
    }

    private fun go() {
        wait = 0f
        wheel.target = nextWheel
        // While it is closed nobody sees how wide it would be.
        if (opening.value == 0f) space.snapTo(nextRoom) else space.target = nextRoom
        opening.target = nextOpening
        // Never more than one turn behind, however fast the numbers come.
        while (wheel.value < wheel.target - TurnLimit) wheel.skip(Turn)
        while (wheel.value > wheel.target + TurnLimit) wheel.skip(-Turn)
    }

    /** Moves on by [seconds]. Returns false when there is nothing left to do. */
    fun step(seconds: Float, pace: Float): Boolean {
        if (wait > 0f) {
            wait -= seconds
            if (wait <= 0f) go()
        }
        val rolls = wheel.step(seconds, pace, precision = 0.002f)
        val resizes = space.step(seconds, pace, precision = 0.05f)
        // It opens quickly, because the new digit has to wait for the space.
        val opens = opening.step(seconds, if (isLeaving) pace else pace * OpenFaster, precision = 0.002f)
        val swaps = swap.step(seconds, pace, precision = 0.005f)
        val fades = fade.step(seconds, pace, precision = 0.005f)
        if (!swaps) oldSign = null
        isMoving = rolls || opens || swaps || fades
        return isMoving || resizes || wait > 0f
    }

    /** Goes to where it was going, at once. */
    fun finish() {
        go()
        wheel.snapTo(nextWheel)
        space.snapTo(nextRoom)
        opening.snapTo(nextOpening)
        swap.snapTo(1f)
        fade.snapTo(1f)
        oldSign = null
        isMoving = false
    }

    /** The same, but what is new fades in at its place. */
    fun finishWithFade() {
        val isNew = opening.value < 1f || swap.value < 1f || wheel.value != nextWheel
        finish()
        if (isNew) fade.startFrom(0f)
    }

    private companion object {
        const val Turn = 10f
        const val TurnLimit = 10.5f

        /** Up to here a column is too narrow for its digit. */
        const val Closed = 0.75f
        const val OpenFaster = 1.6f

        // Digits per second.
        const val CalmSpeed = 6f
        const val FastSpeed = 30f
    }
}

/** Lays out numbers in one style. Everything it has laid out once is kept. */
internal class NumberFont(
    private val measurer: TextMeasurer,
    private val style: TextStyle,
) {
    private val signs = mutableMapOf<String, Glyph>()
    private val wheels = mutableMapOf<Char, Array<Glyph>>()
    private val fromLeft = style.copy(textDirection = TextDirection.Ltr, textAlign = TextAlign.Left)
    private val fromRight = style.copy(textDirection = TextDirection.Rtl, textAlign = TextAlign.Left)

    /** The whole number, for the order and the place of everything in it. */
    fun line(text: String): TextLayoutResult = measure(text, style)

    /** The digits from 0 to 9 of the script in which [zero] is the zero. */
    fun wheel(zero: Char): Array<Glyph> =
        wheels.getOrPut(zero) { Array(10) { Glyph(measure((zero + it).toString(), fromLeft)) } }

    /** A sign on its own. Brackets and the like need to know which way they face. */
    fun sign(text: String, direction: ResolvedTextDirection): Glyph {
        val right = direction == ResolvedTextDirection.Rtl
        return signs.getOrPut(if (right) "\u200F$text" else text) {
            Glyph(measure(text, if (right) fromRight else fromLeft))
        }
    }

    private fun measure(text: String, style: TextStyle) =
        measurer.measure(text, style, overflow = TextOverflow.Visible, softWrap = false, maxLines = 1)
}

/** A part of the number together with where it is on the finished line. */
internal class PlacedPart(
    val part: NumberPart,
    val box: Rect,
)

/** The visible parts of [text] from left to right, whatever direction it is written in. */
internal fun TextLayoutResult.placedParts(text: String): List<PlacedPart> =
    numberParts(text)
        .map { PlacedPart(it, getPathForRange(it.start, it.end).getBounds()) }
        // Signs that only steer the text direction have no width.
        .filter { it.box.width > 0f }
        .sortedBy { it.box.left }

/**
 * The columns that stay or come, from left to right, with those that leave still at their old place
 * between them.
 */
internal fun <T> mergeLeaving(old: List<T>, new: List<T>): List<T> {
    val merged = new.toMutableList()
    var after = -1
    for (column in old) {
        val at = merged.indexOf(column)
        if (at >= 0) {
            after = at
        } else {
            after++
            merged.add(after, column)
        }
    }
    return merged
}
