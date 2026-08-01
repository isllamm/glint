package dev.glint.compose.loading

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.LocalSharedEffectClock
import dev.glint.compose.core.rememberSharedEffectClock

/**
 * Puts every [shimmer] beneath it on a single shared clock, so a list of skeleton
 * rows reads as one continuous sweep rather than N animations that visibly
 * disagree with each other.
 *
 * ```
 * ShimmerGroup {
 *     Column {
 *         repeat(6) {
 *             Box(Modifier.fillMaxWidth().height(72.dp).skeleton().shimmer())
 *         }
 *     }
 * }
 * ```
 *
 * Stagger individual children with `ShimmerSpec.phaseOffset` for a cascade.
 *
 * DESIGN §1.5 item 4 — no other Compose effects library does this, and it is the
 * single most visible quality difference in a loading screen.
 *
 * TODO(v0.5): reimplement discovery with `TraversableNode` so grouping works
 *   through arbitrary layout boundaries without a CompositionLocal.
 */
@ExperimentalGlintApi
@Composable
public fun ShimmerGroup(content: @Composable () -> Unit) {
    val clock = rememberSharedEffectClock()
    CompositionLocalProvider(
        LocalSharedEffectClock provides clock,
        content = content,
    )
}
