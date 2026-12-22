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
package dev.glint.compose.particles

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * What the app asked for. [origin] and [target] are fractions of the element, so one throw works
 * at any size.
 *
 * @param target when set, the pieces are thrown at this point instead of along [angle]. A cannon in
 *   a corner needs that: the way to the middle depends on how tall the element is.
 * @param stretch seconds between the first and the last piece leaving the origin.
 * @param share the part of the pieces that belongs to this throw, when several make up one.
 * @param bias below 1 most pieces fly far, at 1 they are spread evenly along the way.
 */
internal class ConfettiThrow(
    val origin: Offset,
    val angle: Float,
    val spread: Float,
    val count: Int?,
    val power: Float,
    val seed: Int,
    val target: Offset = Offset.Unspecified,
    val stretch: Float = 0.05f,
    val share: Float = 1f,
    val bias: Float = 0.6f,
)

/** How much of its way a piece has flown, 0 to 1. Air stops paper quickly: most of it happens at once. */
internal fun flown(age: Float, drag: Float): Float = 1f - exp(-drag * age)

/** How far a piece has fallen. Slow at first, then steady at [speed], because paper cannot fall faster. */
internal fun fallen(age: Float, speed: Float): Float = speed * (age - SETTLE * (1f - exp(-age / SETTLE)))

/** Seconds until a falling piece reaches its steady speed. */
private const val SETTLE = 0.45f

/**
 * The pieces of one throw.
 *
 * Every random choice is made once, in [fill]. From then on the place, turn and size of a piece
 * depend on nothing but its age, so a slow phone and a fast one draw the same picture, and a
 * dropped frame cannot change where a piece lands.
 *
 * Lives in flat arrays and is used again for later throws, so nothing is created while drawing.
 */
internal class ConfettiBurst {
    var count = 0
        private set

    /** Seconds on the clock of the node when this was thrown. */
    var startedAt = 0f
        private set

    /** Set by the painter once every piece has left the element. */
    var gone = true

    /** Size of a piece compared to one on a phone screen. The same paper would bury a small card. */
    var fit = 1f
        private set

    private var life = 0f
    private var calm = false
    private var request: ConfettiThrow? = null

    // Where from and which way. Known only once the size of the element is.
    private var originX = 0f
    private var originY = 0f
    private var mirror = 1f
    private var dp = 1f
    private var pull = 1f
    private var aimedAt = Size.Unspecified

    private var turn = FloatArray(0)
    private var speed = FloatArray(0)
    private var wayX = FloatArray(0)
    private var wayY = FloatArray(0)
    private var delay = FloatArray(0)
    private var drag = FloatArray(0)
    private var fall = FloatArray(0)
    private var sway = FloatArray(0)
    private var swayRate = FloatArray(0)
    private var swayStart = FloatArray(0)
    private var flip = FloatArray(0)
    private var flipRate = FloatArray(0)
    private var flipKick = FloatArray(0)
    private var rock = FloatArray(0)
    private var spin = FloatArray(0)
    private var spinRate = FloatArray(0)
    private var spinKick = FloatArray(0)
    private var stay = FloatArray(0)

    /** Turn of the piece on its own plane before it flips. Makes a flip look skewed, not squeezed. */
    var roll = FloatArray(0)
        private set

    /** Size compared to a typical piece. Rises with the index, so near pieces are drawn last, on top. */
    var depth = FloatArray(0)
        private set

    /** Picks a color and a shape. */
    var pick = IntArray(0)
        private set

    fun fill(
        request: ConfettiThrow,
        pieces: Int,
        spec: ConfettiSpec,
        startedAt: Float,
        life: Float,
        calm: Boolean = false,
    ) {
        this.request = request
        this.startedAt = startedAt
        this.life = life
        this.calm = calm
        count = pieces
        gone = false
        aimedAt = Size.Unspecified
        if (turn.size < pieces) grow(pieces)

        val random = Random(request.seed)

        fun between(from: Float, to: Float) = from + (to - from) * random.nextFloat()
        for (i in 0 until pieces) {
            val near = i / pieces.toFloat()
            val isClose = near >= CloseFrom
            depth[i] = if (isClose) between(1.6f, 2.2f) else (0.68f + 0.46f * near) * between(0.88f, 1.16f)
            val parallax = sqrt(depth[i])

            // The sum of two random numbers is most often in the middle, so a throw is dense along
            // its axis and thins out to the sides. A flat choice draws a cone with hard edges.
            val aside = random.nextFloat() + random.nextFloat() - 1f
            turn[i] = request.spread * 0.5f * aside * abs(aside).pow(-0.3f)
            val fast = random.nextFloat()
            speed[i] = (0.2f + 0.8f * fast.pow(request.bias)) * parallax * spec.power * request.power
            val late = random.nextFloat()
            delay[i] = request.stretch * late * late
            drag[i] = between(4.2f, 6.6f)
            fall[i] = between(175f, 310f) * parallax * spec.gravity

            sway[i] = between(6f, 25f) * parallax
            swayRate[i] = between(3.2f, 6.4f)
            swayStart[i] = between(0f, Turn)

            // Some pieces tumble, others rock like a falling leaf. Every mix in between exists.
            val tumble = random.nextFloat()
            flip[i] = between(0f, Turn)
            flipRate[i] = (1.2f + 9.5f * tumble * tumble) * random.nextSign()
            flipKick[i] = between(4f, 15f) * random.nextSign()
            rock[i] = 1.25f * (1f - tumble)
            spin[i] = between(0f, 360f)
            spinRate[i] = between(-95f, 95f)
            spinKick[i] = between(-420f, 420f)
            roll[i] = between(-38f, 38f)
            stay[i] = between(0.8f, 1f)
            pick[i] = random.nextInt(0, Int.MAX_VALUE)
        }
    }

    private fun Random.nextSign(): Float = if (nextBoolean()) 1f else -1f

    /** Turns fractions into pixels. Does nothing until the size of the element changes. */
    fun aim(
        size: Size,
        density: Float,
        rtl: Boolean,
    ) {
        val request = request ?: return
        val side = if (rtl) -1f else 1f
        if (size == aimedAt && density == dp && side == mirror) return
        aimedAt = size
        dp = density
        mirror = side
        originX = size.width * (if (rtl) 1f - request.origin.x else request.origin.x)
        originY = size.height * request.origin.y
        val typical = sqrt(size.width * size.height)
        fit = sqrt(typical / density / PhoneSize).coerceIn(0.4f, 1.3f)
        // On a card the same speed would be over in a second, on a tablet it would take forever.
        pull = sqrt(size.height / density / PhoneHeight).coerceIn(0.5f, 1.3f)

        val angle: Float
        val reachX: Float
        val reachY: Float
        val target = request.target
        if (target.isSpecified) {
            val across = (target.x - request.origin.x) * size.width
            val up = (request.origin.y - target.y) * size.height
            angle = atan2(up, across)
            reachX = hypot(across, up)
            reachY = reachX
        } else {
            // Leans towards the longer side, so a burst fills a tall phone as well as a wide card.
            angle = request.angle * PI.toFloat() / 180f
            reachX = 0.32f * size.width + 0.28f * typical
            reachY = 0.42f * size.height + 0.2f * typical
        }
        for (i in 0 until count) {
            val way = angle + turn[i] * PI.toFloat() / 180f
            wayX[i] = cos(way) * reachX * speed[i] * side
            wayY[i] = -sin(way) * reachY * speed[i]
        }
    }

    /** Seconds since piece [i] left the origin. Negative before that, and always the same when calm. */
    fun ageOf(i: Int, now: Float): Float = if (calm) minOf(StillAt, life * 0.5f) else now - startedAt - delay[i]

    fun x(i: Int, age: Float): Float {
        val settled = 1f - exp(-1.7f * age)
        val swing = sway[i] * settled * sin(swayRate[i] * age + swayStart[i])
        return originX + wayX[i] * flown(age, drag[i]) + mirror * swing * fit * dp
    }

    fun y(i: Int, age: Float): Float {
        // Paper falls in steps: it brakes when flat and slips when on edge, twice in every flip.
        val speed = fall[i] * pull
        val step = 0.05f * speed * (1f - exp(-1.7f * age)) * sin(2f * flip(i, age))
        return originY + wayY[i] * flown(age, drag[i]) + (fallen(age, speed) + step) * dp
    }

    /** Turn around the axis that lies in the screen, in radians. Shows the front, the edge, the back. */
    fun flip(i: Int, age: Float): Float =
        flip[i] + flipRate[i] * age + flipKick[i] * flown(age, drag[i]) +
            rock[i] * sin(swayRate[i] * age + swayStart[i])

    /** Turn on the screen, in degrees. */
    fun spin(i: Int, age: Float): Float =
        spin[i] + spinRate[i] * age + spinKick[i] * flown(age, drag[i]) +
            16f * sin(swayRate[i] * age + swayStart[i] + 0.6f)

    /** 1 while the piece is there, falling to 0 at the end of its life. */
    fun strength(
        i: Int,
        age: Float,
        now: Float,
    ): Float {
        if (calm) {
            val since = now - startedAt
            return minOf(since / 0.25f, (CalmLife - since) / 0.7f).coerceIn(0f, 1f)
        }
        val left = 1f - age / (life * stay[i])
        return (left / FadePart).coerceIn(0f, 1f)
    }

    fun isOver(now: Float): Boolean {
        // Calm pieces never leave, they only fade, so for them the time alone decides.
        if (calm) return now - startedAt > CalmLife
        return gone || now - startedAt > life + (request?.stretch ?: 0f)
    }

    private fun grow(size: Int) {
        turn = FloatArray(size)
        speed = FloatArray(size)
        wayX = FloatArray(size)
        wayY = FloatArray(size)
        delay = FloatArray(size)
        drag = FloatArray(size)
        fall = FloatArray(size)
        sway = FloatArray(size)
        swayRate = FloatArray(size)
        swayStart = FloatArray(size)
        flip = FloatArray(size)
        flipRate = FloatArray(size)
        flipKick = FloatArray(size)
        rock = FloatArray(size)
        spin = FloatArray(size)
        spinRate = FloatArray(size)
        spinKick = FloatArray(size)
        stay = FloatArray(size)
        roll = FloatArray(size)
        depth = FloatArray(size)
        pick = IntArray(size)
    }

    companion object {
        /** The last part of the pieces is much nearer to the eye than the rest. */
        const val CloseFrom = 0.94f

        /** Share of its life over which a piece fades. */
        private const val FadePart = 0.18f

        /** Under reduced motion: the moment of the flight that is shown, and for how long. */
        private const val StillAt = 0.9f
        private const val CalmLife = 1.9f

        private const val Turn = 6.2831853f

        /** Height of a phone screen in dp, and the side of a square of the same area. */
        private const val PhoneHeight = 800f
        private const val PhoneSize = 560f
    }
}
