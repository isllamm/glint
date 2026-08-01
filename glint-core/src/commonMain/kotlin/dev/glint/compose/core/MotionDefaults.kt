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

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Motion tuned once, reused everywhere. Centralising this is what makes a set of
 * unrelated effects feel like one library rather than a pile of gists.
 */
public object MotionDefaults {
    /** Snappy, no overshoot - press-down feedback. */
    public val PressSpring: AnimationSpec<Float> =
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        )

    /** Deliberate overshoot - bounce, elastic. */
    public val BounceSpring: AnimationSpec<Float> =
        spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        )

    /** Default sweep period for loading effects. */
    public val LoadingPeriod: Duration = 1200.milliseconds

    /** Slow ambient motion: breathing, floating. */
    public val AmbientPeriod: Duration = 4000.milliseconds
}
