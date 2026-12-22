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

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireNotNegative
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * The look of [AutoSkeleton].
 *
 * @param color of every block. The default is a see-through grey that works on light and dark pages.
 * @param cornerRadius for blocks whose element has no rounded shape of its own.
 * @param shimmer the light that passes over all blocks together, or null for none.
 * @param fade how long the skeleton takes to turn into the real screen, and back. Zero switches at once.
 */
@Immutable
public class AutoSkeletonSpec(
    public val color: Color = SkeletonDefaults.PlaceholderColor,
    public val cornerRadius: Dp = 6.dp,
    public val shimmer: ShimmerSpec? = ShimmerDefaults.Spec,
    public val fade: Duration = 350.milliseconds,
) {
    init {
        @OptIn(InternalGlintApi::class)
        requireNotNegative(cornerRadius, "cornerRadius")
        require(!fade.isNegative() && fade.isFinite()) { "fade must be zero or more and finite, was $fade" }
    }

    public fun copy(
        color: Color = this.color,
        cornerRadius: Dp = this.cornerRadius,
        shimmer: ShimmerSpec? = this.shimmer,
        fade: Duration = this.fade,
    ): AutoSkeletonSpec =
        AutoSkeletonSpec(
            color = color,
            cornerRadius = cornerRadius,
            shimmer = shimmer,
            fade = fade,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AutoSkeletonSpec) return false
        return color == other.color &&
            cornerRadius == other.cornerRadius &&
            shimmer == other.shimmer &&
            fade == other.fade
    }

    override fun hashCode(): Int {
        var result = color.hashCode()
        result = 31 * result + cornerRadius.hashCode()
        result = 31 * result + shimmer.hashCode()
        result = 31 * result + fade.hashCode()
        return result
    }

    override fun toString(): String =
        "AutoSkeletonSpec(color=$color, cornerRadius=$cornerRadius, shimmer=$shimmer, fade=$fade)"
}

/** Shared instances, so a call that passes nothing never builds a new spec. */
public object AutoSkeletonDefaults {
    public val Spec: AutoSkeletonSpec = AutoSkeletonSpec()
}
