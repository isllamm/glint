package dev.glint.compose.loading

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import dev.glint.compose.core.ExperimentalGlintApi

/**
 * Draws a placeholder block. Pair with [shimmer] for the full loading treatment.
 *
 * Intentionally trivial — it exists so call sites read declaratively and so the
 * placeholder colour has one obvious place to be themed, not because drawing a
 * rounded rectangle is hard.
 */
@ExperimentalGlintApi
public fun Modifier.skeleton(
    shape: Shape = RectangleShape,
    color: Color = SkeletonDefaults.color,
): Modifier = this.background(color = color, shape = shape)

public object SkeletonDefaults {
    /** Neutral grey; core is design-system agnostic (DESIGN §4.3). */
    public val color: Color = Color(0x1F000000)
}
