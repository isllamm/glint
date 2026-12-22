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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.collectLatest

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
 *
 * The clock only ticks while something listens. When every effect beneath it is disabled,
 * off-screen or stopped by reduced motion, it asks for no frames at all, so the screen can
 * go idle. A plain `while (true)` here would keep the display awake for nothing.
 */
@ExperimentalGlintApi
@Composable
public fun rememberSharedEffectClock(): SharedEffectClock {
    val clock = remember { SharedEffectClock() }
    LaunchedEffect(clock) {
        clock.hasListeners.collectLatest { active ->
            while (active) {
                withInfiniteAnimationFrameNanos { nanos -> clock.onFrame(nanos) }
            }
        }
    }
    return clock
}
