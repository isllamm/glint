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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.floor
import kotlin.time.Duration

/**
 * Derives an animation phase in `0f..1f` from an **absolute** frame timestamp.
 *
 * DESIGN §5.2, point 3: phase is *derived*, never accumulated. A dropped frame
 * therefore causes a visual skip rather than permanent drift, and independent
 * effects sharing a clock stay in sync forever without coordination.
 *
 * @param frameTimeNanos the value handed to you by `withInfiniteAnimationFrameNanos`.
 * @param period one full cycle.
 * @param phaseOffset shifts the cycle, in `0f..1f`. Used to stagger a group.
 */
public fun phaseOf(
    frameTimeNanos: Long,
    period: Duration,
    phaseOffset: Float = 0f,
): Float {
    val periodNanos = period.inWholeNanoseconds
    if (periodNanos <= 0L) return 0f
    val raw = frameTimeNanos % periodNanos
    val positive = if (raw < 0L) raw + periodNanos else raw
    val phase = positive.toFloat() / periodNanos.toFloat() + phaseOffset
    return phase - floor(phase)
}

/**
 * A frame-time source that several effect nodes can share, so a group of effects
 * produces one continuous sweep instead of N independent ones.
 *
 * Holds a plain `Long`, **not** a `MutableState` — see DESIGN §5.2, point 1. A
 * state read here would drag composition into every frame and defeat the whole
 * design. Listeners are invoked synchronously inside the frame callback and are
 * expected to do nothing beyond `invalidateDraw()`.
 */
@ExperimentalGlintApi
public class SharedEffectClock {
    private val listeners = mutableListOf<(Long) -> Unit>()

    /** True while [onFrame] is walking [listeners]; see the re-entrancy note there. */
    private var dispatching: Boolean = false
    private var listenersChangedDuringDispatch: Boolean = false

    /**
     * Whether anything is listening, so the driver can sleep when nothing is. Written only
     * when a listener comes or goes, never per frame.
     */
    internal val hasListeners: MutableStateFlow<Boolean> = MutableStateFlow(false)

    public var frameTimeNanos: Long = 0L
        private set

    public fun addListener(listener: (Long) -> Unit) {
        if (dispatching) listenersChangedDuringDispatch = true
        listeners += listener
        hasListeners.value = true
        if (frameTimeNanos != 0L) listener(frameTimeNanos)
    }

    public fun removeListener(listener: (Long) -> Unit) {
        if (dispatching) listenersChangedDuringDispatch = true
        listeners -= listener
        hasListeners.value = listeners.isNotEmpty()
    }

    internal fun onFrame(nanos: Long) {
        frameTimeNanos = nanos
        dispatching = true
        try {
            // Indexed loop: avoids an iterator allocation 60-120x per second, which is
            // the whole point of this class. But `addListener`/`removeListener` are
            // public, so a listener may legally detach itself or a sibling from inside
            // this callback — re-read `size` every step and bail out if the list moved
            // under us, rather than indexing past the end.
            //
            // Bailing costs the remaining listeners one frame on a structural change
            // the caller is already causing (imperceptible in a 1200 ms sweep) and
            // keeps the steady state allocation-free. Copying the list instead would
            // deliver every listener but allocate on every frame — the opposite trade.
            var i = 0
            while (i < listeners.size) {
                listeners[i](nanos)
                if (listenersChangedDuringDispatch) return
                i++
            }
        } finally {
            dispatching = false
            listenersChangedDuringDispatch = false
        }
    }
}
