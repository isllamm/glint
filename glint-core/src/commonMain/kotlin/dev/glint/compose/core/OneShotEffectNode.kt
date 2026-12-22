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

/**
 * Base class for effects that play once and then rest, such as a burst after a tap.
 *
 * Call [play]. [onPlay] then runs once per frame until it returns false. Whatever happens in
 * between (the element scrolls away, is removed, or is played again) the effect always ends in
 * [onRest], and a resting effect asks for no frames.
 *
 * Reduced motion does not cancel the run, because the event still happened and deserves an
 * answer. It sets [calm] instead: fade, never move.
 */
@OptIn(ExperimentalGlintApi::class)
@InternalGlintApi
public abstract class OneShotEffectNode : AnimatedEffectNode() {
    private var startNanos = NotStarted

    /** True from [play] until [onRest]. */
    protected var isPlaying: Boolean = false
        private set

    /** True when the person asked their phone for less motion. Set before the first [onPlay]. */
    protected var calm: Boolean = false
        private set

    /**
     * Draws one frame of the run, [seconds] after it started. Change plain fields and invalidate.
     * Return false once nothing is left to show.
     */
    protected abstract fun onPlay(seconds: Float): Boolean

    /** Puts everything back. Runs after every run, and may run when nothing was playing. */
    protected abstract fun onRest()

    /** Starts from the beginning, also when a run is already going. */
    protected fun play() {
        if (!isAttached) return
        startNanos = NotStarted
        calm = prefersReducedMotion()
        isPlaying = true
        restart()
    }

    /** Ends the run now. */
    protected fun rest() {
        isPlaying = false
        restart()
    }

    final override val effectEnabled: Boolean get() = isPlaying

    // `calm` replaces the default behaviour, which would be to show nothing at all.
    final override val respectMotionPreference: Boolean get() = false

    // A run has an end, so tests that wait for the screen to settle should wait for it too.
    internal final override val endless: Boolean get() = false

    final override fun onFrame(frameTimeNanos: Long) {
        if (startNanos == NotStarted) startNanos = frameTimeNanos
        if (!onPlay((frameTimeNanos - startNanos) / NanosPerSecond)) rest()
    }

    final override fun onStaticState() {
        // Reached when the run ended, and also when the element left the screen half-way.
        isPlaying = false
        onRest()
    }

    override fun onDetach() {
        super.onDetach()
        isPlaying = false
        onRest()
    }

    private companion object {
        const val NotStarted = Long.MIN_VALUE
        const val NanosPerSecond = 1e9f
    }
}
