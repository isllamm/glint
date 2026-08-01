package dev.glint.compose.core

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

    public var frameTimeNanos: Long = 0L
        private set

    public fun addListener(listener: (Long) -> Unit) {
        listeners += listener
        if (frameTimeNanos != 0L) listener(frameTimeNanos)
    }

    public fun removeListener(listener: (Long) -> Unit) {
        listeners -= listener
    }

    internal fun onFrame(nanos: Long) {
        frameTimeNanos = nanos
        // Indexed loop: avoids an iterator allocation 60-120x per second.
        for (i in listeners.indices) listeners[i](nanos)
    }
}
