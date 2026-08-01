package dev.glint.compose.core

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * A clock shared by every effect beneath a grouping composable, or `null` when an
 * effect should drive its own.
 */
@ExperimentalGlintApi
public val LocalSharedEffectClock: ProvidableCompositionLocal<SharedEffectClock?> =
    staticCompositionLocalOf { null }

/**
 * Creates a [SharedEffectClock] and drives it from the host frame clock.
 *
 * DESIGN §1.5 item 4 — ten shimmering skeleton rows should share one clock and
 * produce one continuous sweep across the group, not ten independent animations
 * that visibly disagree. No other Compose effects library does this.
 *
 * Despite living in composition, this costs **zero recompositions per frame**: the
 * frame callback writes a plain `Long` and invokes listeners, none of which touch
 * snapshot state.
 */
@ExperimentalGlintApi
@Composable
public fun rememberSharedEffectClock(): SharedEffectClock {
    val clock = remember { SharedEffectClock() }
    LaunchedEffect(clock) {
        while (true) {
            withInfiniteAnimationFrameNanos { nanos -> clock.onFrame(nanos) }
        }
    }
    return clock
}
