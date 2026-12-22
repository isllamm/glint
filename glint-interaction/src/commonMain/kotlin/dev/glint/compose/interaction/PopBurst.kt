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
package dev.glint.compose.interaction

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Where [part] is between [from] and [until], as 0..1. */
internal fun stretch(
    part: Float,
    from: Float,
    until: Float,
): Float = ((part - from) / (until - from)).coerceIn(0f, 1f)

internal fun smooth(x: Float): Float = x * x * (3f - 2f * x)

/** Fast at first and slow at the end. A higher [power] brakes harder. */
internal fun easeOut(x: Float, power: Float): Float = 1f - (1f - x).pow(power)

/**
 * Size of the element during a pop: pressed together from [from] to [low], let go, and swinging
 * around 1 until it rests there.
 *
 * @param part 0 at the start of the run, 1 at the end, where the answer is exactly 1.
 * @param squeeze how much of the run goes into pressing it together.
 * @param tempo speed of the swing. Slightly different values for width and height make it wobble
 *   like something soft.
 */
internal fun popScale(
    part: Float,
    from: Float,
    low: Float,
    bounce: Float,
    squeeze: Float = 0.11f,
    tempo: Float = 1f,
): Float {
    if (part <= squeeze) return from + (low - from) * smooth(max(part, 0f) / squeeze)
    val since = stretch(part, squeeze, 1f)
    val damping = max(1f - bounce, 0.12f)
    val speed = SPRING_SPEED * tempo
    val swing = speed * sqrt(max(1f - damping * damping, 1e-4f))
    val left = exp(-damping * speed * since) * (cos(swing * since) + damping * speed / swing * sin(swing * since))
    // A spring never quite stops. Fading the last bit out makes the end exact.
    return 1f + (low - 1f) * left * (1f - smooth(stretch(since, 0.6f, 1f)))
}

/**
 * A walk around the outline of a pill, in even steps, so dots leave a wide button on all sides just
 * as they leave a round icon.
 *
 * @param turn 0..1 once around, clockwise from the middle of the top edge.
 * @param straight half the length of the straight edges. 0 makes it a circle.
 * @param round radius of the round ends.
 * @return x: the place on the straight middle line of the pill, y: the way out from there, as an
 *   angle in radians from straight up.
 */
internal fun aroundPill(
    turn: Float,
    straight: Float,
    round: Float,
): Offset {
    val halfTurn = PI.toFloat()
    val cap = halfTurn * round
    val along = turn * (4f * straight + 2f * cap)
    return when {
        along < straight -> Offset(along, 0f)
        along < straight + cap -> Offset(straight, (along - straight) / round)
        along < 3f * straight + cap -> Offset(2f * straight + cap - along, halfTurn)
        along < 3f * straight + 2f * cap -> Offset(-straight, halfTurn + (along - 3f * straight - cap) / round)
        else -> Offset(along - 4f * straight - 2f * cap, 0f)
    }
}

/** Chosen so the element is at its largest a quarter of a second in, right when the ring opens. */
private const val SPRING_SPEED = 14.6f

/** Draws the ring and the dots of [Modifier.pop]. Creates nothing while drawing. */
internal class PopBurst {
    private val ring = Paint().apply { style = PaintingStyle.Stroke }
    private val dot =
        Paint().apply {
            style = PaintingStyle.Stroke
            strokeCap = StrokeCap.Round
        }

    // Half the size of the element, and how much of that is a straight edge instead of a round end.
    private var half = 0f
    private var straightX = 0f
    private var straightY = 0f

    /**
     * @param part 0 at the start of the run, 1 at the end.
     * @param strength multiplies the opacity of everything.
     */
    fun draw(
        scope: DrawScope,
        spec: PopSpec,
        part: Float,
        strength: Float,
    ) = with(scope) {
        measure()
        val reach = spec.radius.toPx()
        drawRing(spec, reach, part, strength)
        drawDots(spec, reach, part, strength)
    }

    /**
     * Everything at once and standing still, for people who asked for less motion. The ring and the
     * dots are at their best at different moments, so this shows each at its own.
     */
    fun drawStill(
        scope: DrawScope,
        spec: PopSpec,
        strength: Float,
    ) = with(scope) {
        measure()
        val reach = spec.radius.toPx()
        drawRing(spec, reach, 0.37f, strength)
        drawDots(spec, reach, 0.52f, strength)
    }

    private fun DrawScope.measure() {
        half = min(size.width, size.height) / 2f
        straightX = size.width / 2f - half
        straightY = size.height / 2f - half
    }

    private fun DrawScope.drawRing(
        spec: PopSpec,
        reach: Float,
        part: Float,
        strength: Float,
    ) {
        val open = stretch(part, 0.05f, 0.42f)
        val hole = stretch(part, 0.16f, 0.52f)
        if (open <= 0f || hole >= 1f) return
        val from = half * 0.2f
        val outer = from + (half + reach * RingReach - from) * easeOut(open, 3f)
        val thickness = outer * (1f - easeOut(hole, 2.6f))
        val middle = outer - thickness / 2f
        val color = lerp(spec.colors[0], spec.colors[1 % spec.colors.size], smooth(stretch(part, 0.08f, 0.5f)))
        ring.strokeWidth = thickness
        ring.color = color.copy(alpha = color.alpha * strength * min(1f, thickness))
        drawContext.canvas.drawRoundRect(
            center.x - straightX - middle,
            center.y - straightY - middle,
            center.x + straightX + middle,
            center.y + straightY + middle,
            middle,
            middle,
            ring,
        )
    }

    private fun DrawScope.drawDots(
        spec: PopSpec,
        reach: Float,
        part: Float,
        strength: Float,
    ) {
        val largest = min((half * 0.17f).coerceIn(1.5.dp.toPx(), 4.5.dp.toPx()), reach * 0.5f)
        for (i in 0 until spec.count * 2) drawDot(spec, reach, largest, i, part, strength)
    }

    /** Even dots fly far and are large, the odd one next to each is smaller and stays closer. */
    private fun DrawScope.drawDot(
        spec: PopSpec,
        reach: Float,
        largest: Float,
        i: Int,
        part: Float,
        strength: Float,
    ) {
        val isLarge = i % 2 == 0
        val flight = stretch(part, 0.27f, if (isLarge) 1f else 0.93f)
        val size = min(1f, flight / 0.08f) * (1f - smooth(stretch(flight, if (isLarge) 0.4f else 0.28f, 1f)))
        if (flight <= 0f || size <= 0f) return
        // No two dots are quite alike, but dot number 3 is the same one every time.
        val odd = (i * 0.618034f) % 1f
        val width = largest * size * (if (isLarge) 1f else 0.64f) * (0.86f + 0.28f * odd)

        // They break loose from the ring, so the ring has to be thin by then.
        val start = half + reach * RingReach * 0.8f
        val end = half + (reach - largest) * (if (isLarge) 1f else 0.7f) * (1f - 0.1f * odd)
        val at = start + (end - start) * easeOut(flight, 4.5f)
        // Where it was a moment ago. A fast dot is a streak, a slow one is round.
        val tail = start + (end - start) * easeOut(max(flight - 0.06f * (1f - flight) * (1f - flight), 0f), 4.5f)

        // The small ones fall back a little, which gives the whole burst a twist.
        val behind = if (isLarge) 0f else 0.2f + 0.16f * easeOut(flight, 2f)
        val turn = (i / 2 + behind) / max(spec.count, 1)
        val from = aroundPill(turn, max(straightX, straightY), half + reach * 0.5f)
        // A tall element is a wide one with left and top swapped.
        val isTall = straightY > straightX
        val outX = if (isTall) -cos(from.y) else sin(from.y)
        val outY = if (isTall) sin(from.y) else -cos(from.y)
        val x = center.x + if (isTall) 0f else from.x
        val y = center.y + if (isTall) from.x else 0f

        // One color for its whole way. Mixing two far apart ones passes through grey.
        val color = spec.colors[(i / 2 + (if (isLarge) 0 else 2)) % spec.colors.size]
        dot.color = color.copy(alpha = color.alpha * strength)
        dot.strokeWidth = width * 2f
        val head = Offset(x + outX * at, y + outY * at)
        drawContext.canvas.drawLine(head, Offset(x + outX * tail, y + outY * tail), dot)
    }

    private companion object {
        /** How far the ring gets, compared to the dots. */
        const val RingReach = 0.4f
    }
}
