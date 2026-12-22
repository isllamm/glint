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
package dev.glint.compose.surface

import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.isMotionReduced
import dev.glint.compose.core.requireFinite
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Where a card leans right now. Share one between [Modifier.tilt], which turns the card, and
 * everything that should answer to it, such as [Modifier.foil] or a shadow.
 *
 * [Modifier.tilt] moves it with the finger. An app can also say where the card leans while nobody
 * holds it, for example from a scroll position:
 *
 * ```
 * val tilt = rememberTiltState()
 * LaunchedEffect(tilt) { snapshotFlow { pager.currentPageOffsetFraction }.collect { tilt.restAt(it * 2f, 0f) } }
 * ```
 *
 * Read [x], [y] and [lift] while drawing or in a `graphicsLayer` block. They change on every frame
 * of a movement, so reading them in a composable would recompose it just as often.
 */
@ExperimentalGlintApi
@Stable
public class TiltState internal constructor(
    private val scope: CoroutineScope,
) {
    /** From -1 on the left edge to 1 on the right edge, also in right-to-left layouts. 0 at rest. */
    public var x: Float by mutableFloatStateOf(0f)
        private set

    /** From -1 on the top edge to 1 on the bottom edge. 0 at rest. */
    public var y: Float by mutableFloatStateOf(0f)
        private set

    /** 1 while held, 0 at rest, and in between on the way. Good for a shadow that grows on touch. */
    public var lift: Float by mutableFloatStateOf(0f)
        private set

    /** Set under reduced motion: arrive at once instead of moving there. */
    internal var jumps = false

    // Kept here, so two modifiers made from the same state are equal.
    internal val asLight: () -> Offset = { Offset(x, y) }
    internal val asLift: () -> Float = { lift }

    private var isHeld = false
    private var restX = 0f
    private var restY = 0f

    private val springX = Spring()
    private val springY = Spring()
    private val springLift = Spring()
    private var feel = Follow
    private var motion: Job? = null

    /**
     * Leans toward a point: `-1, -1` is the top left corner, `1, 1` the bottom right one. Values
     * outside of that are brought back to the edge. The card takes a moment to get there, so it is
     * fine to call this as often as new values come in.
     */
    public fun tiltTo(x: Float, y: Float) {
        requirePlace(x, y)
        isHeld = true
        feel = Follow
        aim(x.coerceIn(-1f, 1f), y.coerceIn(-1f, 1f), lift = 1f)
    }

    /** Lets go. The card springs back to where it rests. */
    public fun release() {
        isHeld = false
        feel = Return
        aim(restX, restY, lift = 0f)
    }

    /**
     * Where the card leans while nobody holds it: `0, 0` is flat, the way it starts. Takes the same
     * values as [tiltTo] and may be called just as often.
     *
     * A finger always wins. The card comes here as soon as it is let go.
     */
    public fun restAt(x: Float, y: Float) {
        requirePlace(x, y)
        restX = x.coerceIn(-1f, 1f)
        restY = y.coerceIn(-1f, 1f)
        if (isHeld) return
        // Let the card finish its bounce first when it was let go a moment ago.
        if (springLift.isResting) feel = Follow
        aim(restX, restY, lift = 0f)
    }

    private fun requirePlace(x: Float, y: Float) {
        @OptIn(InternalGlintApi::class)
        run {
            requireFinite(x, "x")
            requireFinite(y, "y")
        }
    }

    private fun aim(
        x: Float,
        y: Float,
        lift: Float,
    ) {
        springX.goal = x
        springY.goal = y
        springLift.goal = lift
        if (jumps) {
            motion?.cancel()
            springX.arrive()
            springY.arrive()
            springLift.arrive()
            publish()
        } else if (motion?.isActive != true) {
            motion = scope.launch { followSprings() }
        }
    }

    // Ends when everything has arrived, so a card at rest, or held still, asks for no frames.
    private suspend fun followSprings() {
        var last = NotStarted
        while (!springX.isResting || !springY.isResting || !springLift.isResting) {
            withFrameNanos { now ->
                if (last == NotStarted) last = now - FirstStepNanos
                // The spring counts whole milliseconds. Carry the rest over to the next frame.
                val millis = (now - last) / NanosPerMilli
                last += millis * NanosPerMilli
                springX.move(millis * NanosPerMilli, feel)
                springY.move(millis * NanosPerMilli, feel)
                springLift.move(millis * NanosPerMilli, feel)
                publish()
            }
        }
    }

    private fun publish() {
        x = springX.at.coerceIn(-1f, 1f)
        y = springY.at.coerceIn(-1f, 1f)
        lift = springLift.at.coerceIn(0f, 1f)
    }

    private companion object {
        /** Quick, with only a trace of overshoot: the card should feel glued to the finger. */
        val Follow = FloatSpringSpec(dampingRatio = 0.8f, stiffness = 400f)

        /** Slower and livelier, so letting go is a small pleasure. */
        val Return = FloatSpringSpec(dampingRatio = 0.5f, stiffness = 160f)

        const val NanosPerMilli = 1_000_000L
        const val FirstStepNanos = 16 * NanosPerMilli
        const val NotStarted = Long.MIN_VALUE
    }
}

/** Remembers a [TiltState] at rest. Leaving the composition ends whatever movement is left. */
@ExperimentalGlintApi
@Composable
public fun rememberTiltState(): TiltState {
    val scope = rememberCoroutineScope()
    val state = remember { TiltState(scope) }

    @OptIn(InternalGlintApi::class)
    val reduceMotion = isMotionReduced()
    SideEffect { state.jumps = reduceMotion }
    return state
}

/** A number on a spring. It keeps its speed when [goal] changes, so a new touch never makes it jump. */
private class Spring {
    var at = 0f
        private set
    var goal = 0f
    private var speed = 0f

    val isResting: Boolean get() = at == goal && speed == 0f

    fun move(nanos: Long, feel: FloatSpringSpec) {
        val next = feel.getValueFromNanos(nanos, at, goal, speed)
        speed = feel.getVelocityFromNanos(nanos, at, goal, speed)
        at = next
        if (abs(goal - at) < CloseEnough && abs(speed) < SlowEnough) arrive()
    }

    fun arrive() {
        at = goal
        speed = 0f
    }

    private companion object {
        const val CloseEnough = 0.001f
        const val SlowEnough = 0.02f
    }
}
