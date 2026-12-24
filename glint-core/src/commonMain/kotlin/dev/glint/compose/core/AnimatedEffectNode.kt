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
package dev.glint.compose.core

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.observeReads
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Base class for every continuously-animating Glint effect.
 *
 * This class exists so correct behaviour is the *default* rather than a matter of
 * per-effect discipline (DESIGN §12 Milestone 1). Subclasses get, for free:
 *
 *  - **Zero recomposition.** The frame loop lives in the node's own coroutine
 *    scope and hands you a plain `Long`. Store derived values in plain `var`s and
 *    call `invalidateDraw()`. Never a `MutableState`. (DESIGN §5.1, §5.2)
 *  - **A pausable, testable clock.** `withInfiniteAnimationFrameNanos` is driven by
 *    the host `MonotonicFrameClock`, so it stops when the window is backgrounded,
 *    and it is fully deterministic under `mainClock.autoAdvance = false`. This is
 *    exactly why `delay()` loops and `System.nanoTime()` are banned (DESIGN §5.5).
 *  - **Reduced-motion handling.** [onStaticState] runs instead of a loop. Effects
 *    hold a mid-cycle state; they never vanish. (DESIGN §2.5) The preference is
 *    *observed*, not sampled once, so toggling the OS setting mid-session takes
 *    effect immediately — and still without recomposing.
 *  - **Off-screen suspension.** The job is cancelled while out of view, and while a
 *    list only keeps the row for later. On mobile that is arguably a headline feature,
 *    not an optimisation. (DESIGN §5.11) A subclass that overrides [onPlaced],
 *    [onGloballyPositioned] or [onUnplaced] has to call `super`, or it loses this.
 *
 * Frame budget: `withInfiniteAnimationFrameNanos` fires at up to 120 fps on
 * ProMotion hardware, so [onFrame] has ~8.3 ms, not 16.7 ms. Never assume 60 Hz.
 * (DESIGN §5.7)
 */
@OptIn(InternalGlintApi::class)
@ExperimentalGlintApi
public abstract class AnimatedEffectNode :
    Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    LayoutAwareModifierNode,
    GlobalPositionAwareModifierNode,
    UnplacedAwareModifierNode,
    ObserverModifierNode {
    private var job: Job? = null

    /** False before the element has a place on the page, and while a list keeps its row for later. */
    private var placed: Boolean = false

    /** Null until the first look at that place. A list composes rows before it shows them. */
    private var onScreen: Boolean? = null
    private var sharedClock: SharedEffectClock? = null
    private var sharedListener: ((Long) -> Unit)? = null

    /** When false the effect holds [onStaticState] and burns no frames. */
    protected abstract val effectEnabled: Boolean

    /** Set false only when the motion itself carries information. */
    protected open val respectMotionPreference: Boolean get() = true

    protected open val pauseWhenOffscreen: Boolean get() = true

    /** Compose tests skip animations that never end. False means this one does end. */
    internal open val endless: Boolean get() = true

    /**
     * An external clock to follow instead of driving one, so a group of effects
     * shares a single continuous sweep. See `ShimmerGroup`.
     */
    protected open val clock: SharedEffectClock? get() = null

    /** Called once per frame. Do the cheapest possible work, then invalidate. */
    protected abstract fun onFrame(frameTimeNanos: Long)

    /** Called instead of animating: reduced motion, disabled, or off-screen. */
    protected abstract fun onStaticState()

    override fun onAttach() {
        // A row that was kept for later starts over. One that got new content without losing its
        // place is not told about that place again, so what is known about it stays.
        if (!placed) onScreen = null
        restart()
    }

    override fun onDetach() {
        stop()
    }

    /** Call from `update()` whenever a change affects the animation. */
    protected fun restart() {
        stop()

        // Read inside observeReads so a later change to the motion setting calls
        // onObservedReadsChanged() rather than being silently missed. Sampling the
        // value directly is the bug this replaces: modifier `equals` returns true when
        // only the preference changed, so `update()` never fires and a running effect
        // would ignore the OS setting for the rest of the session.
        //
        // `effectEnabled` is read in here too, so an effect may depend on state or on a
        // composition local and still start or stop by itself when that changes.
        var reduced = false
        var enabled = false
        observeReads {
            enabled = effectEnabled
            reduced = respectMotionPreference && prefersReducedMotion()
        }

        val suspendedOffscreen = pauseWhenOffscreen && onScreen == false
        // Nobody can see it yet. Its first place starts it, so a run that was asked for too early is not lost.
        val waits = pauseWhenOffscreen && onScreen == null
        when {
            !enabled || reduced || suspendedOffscreen -> onStaticState()
            !waits -> start()
        }
    }

    /** Follows the shared clock if there is one, or asks for frames itself. */
    private fun start() {
        val shared = clock
        if (shared != null) {
            val listener: (Long) -> Unit = { step(it) }
            shared.addListener(listener)
            sharedClock = shared
            sharedListener = listener
            return
        }

        job =
            coroutineScope.launch {
                while (isActive) {
                    if (endless) {
                        withInfiniteAnimationFrameNanos { nanos -> step(nanos) }
                    } else {
                        withFrameNanos { nanos -> step(nanos) }
                    }
                }
            }
    }

    private fun step(frameTimeNanos: Long) {
        onFrame(frameTimeNanos)
        EffectFrames.tell()
    }

    private fun stop() {
        job?.cancel()
        job = null
        sharedListener?.let { listener -> sharedClock?.removeListener(listener) }
        sharedListener = null
        sharedClock = null
    }

    /**
     * The OS reduced-motion setting changed. Re-resolve and either start or stop the
     * loop — no recomposition, no node recreation, no restart stutter for effects
     * that were already in the right state.
     */
    override fun onObservedReadsChanged() {
        restart()
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        placed = true
        look(coordinates)
    }

    /**
     * Only for a row that comes back. The row itself is placed again then, but [onPlaced] does not
     * reach every element inside of it.
     */
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (placed) return
        placed = true
        look(coordinates)
    }

    /**
     * The list took the row away. It may keep it for later, still attached and with a position that
     * never changes again, so nothing else would stop the effect.
     */
    override fun onUnplaced() {
        placed = false
        if (!pauseWhenOffscreen) return
        onScreen = false
        stop()
        onStaticState()
    }

    private fun look(coordinates: LayoutCoordinates) {
        if (!pauseWhenOffscreen) return
        // boundsInWindow() returns *clipped* bounds, so a node scrolled fully out
        // of view collapses to zero area.
        val bounds = coordinates.boundsInWindow()
        val visible = bounds.width > 0f && bounds.height > 0f
        if (visible != onScreen) {
            onScreen = visible
            restart()
        }
    }
}
