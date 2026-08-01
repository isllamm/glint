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
    public val PressSpring: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    /** Deliberate overshoot - bounce, elastic. */
    public val BounceSpring: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow,
    )

    /** Default sweep period for loading effects. */
    public val LoadingPeriod: Duration = 1200.milliseconds

    /** Slow ambient motion: breathing, floating. */
    public val AmbientPeriod: Duration = 4000.milliseconds
}
