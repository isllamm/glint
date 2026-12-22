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

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
 *
 * Clips to [shape], so a [shimmer] placed after it follows the same rounded corners.
 * Anything else inside the element is clipped too.
 */
@ExperimentalGlintApi
public fun Modifier.skeleton(
    shape: Shape = RectangleShape,
    color: Color = SkeletonDefaults.PlaceholderColor,
): Modifier {
    // A rectangle needs no clip layer: shimmer already keeps itself inside its bounds.
    val clipped = if (shape == RectangleShape) this else this.clip(shape)
    return clipped.background(color = color, shape = shape)
}

public object SkeletonDefaults {
    /**
     * Neutral grey; core is design-system agnostic (DESIGN §4.3).
     *
     * PascalCase to match [ShimmerDefaults.Spec] and the androidx `*Defaults`
     * convention. Named `PlaceholderColor` rather than `Color` to avoid shadowing the
     * `Color` type at call sites.
     *
     * Mid grey and see-through, so it darkens a light page and lightens a dark one.
     */
    public val PlaceholderColor: Color = Color(0x38808591)
}
