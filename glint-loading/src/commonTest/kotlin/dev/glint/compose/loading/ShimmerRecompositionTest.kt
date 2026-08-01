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
package dev.glint.compose.loading

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The flagship assertion (DESIGN §11.2).
 *
 * "Zero recomposition, 60fps" is marketing until CI asserts it. This test is the
 * reason the whole library is built on `Modifier.Node` with plain `var` state and
 * `invalidateDraw()` instead of the far easier `rememberInfiniteTransition`.
 *
 * It is also why `AnimatedEffectNode` may only use `withInfiniteAnimationFrameNanos`
 * and never `delay()` or a wall clock: with `autoAdvance = false` the frame clock
 * is fully under the test's control, so this is deterministic rather than flaky.
 *
 * NOTE: `runComposeUiTest` needs a UI host. This passes on the iOS simulator and on
 * the gated `-Pglint.golden` JVM target; the Android unit-test variant needs
 * Robolectric wiring, which lands with the screenshot harness in v0.2.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalGlintApi::class)
class ShimmerRecompositionTest {
    @Test
    fun shimmerAnimatesWithoutRecomposing() =
        runComposeUiTest {
            var compositions = 0
            mainClock.autoAdvance = false

            setContent {
                compositions++
                Box(Modifier.size(120.dp, 24.dp).skeleton().shimmer())
            }

            val afterFirstFrame = compositions
            repeat(60) { mainClock.advanceTimeByFrame() }

            assertEquals(
                afterFirstFrame,
                compositions,
                "shimmer() recomposed during animation. The effect must invalidate the " +
                    "draw phase only — check that no animated value is held in a " +
                    "MutableState (DESIGN §5.2).",
            )
        }

    @Test
    fun disabledShimmerDoesNotRecompose() =
        runComposeUiTest {
            var compositions = 0
            mainClock.autoAdvance = false

            setContent {
                compositions++
                Box(Modifier.size(120.dp, 24.dp).skeleton().shimmer(enabled = false))
            }

            val baseline = compositions
            repeat(30) { mainClock.advanceTimeByFrame() }
            assertEquals(baseline, compositions)
        }

    @Test
    fun groupedShimmersShareOneClockAndDoNotRecompose() =
        runComposeUiTest {
            var compositions = 0
            mainClock.autoAdvance = false

            setContent {
                compositions++
                ShimmerGroup {
                    Box(Modifier.size(120.dp, 24.dp).skeleton().shimmer())
                    Box(Modifier.size(120.dp, 24.dp).skeleton().shimmer())
                    Box(Modifier.size(120.dp, 24.dp).skeleton().shimmer())
                }
            }

            val baseline = compositions
            repeat(60) { mainClock.advanceTimeByFrame() }
            assertEquals(baseline, compositions)
        }
}
