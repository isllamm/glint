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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.MotionDefaults
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration

/** Which way the highlight travels, before RTL mirroring. */
public enum class SweepDirection { Forward, Reverse }

/**
 * Configuration for [Modifier.shimmer].
 *
 * Deliberately **not** a `data class` (DESIGN §2.2): a generated `copy()` changes
 * signature every time a constructor parameter is added, and generated
 * `componentN()` functions can never be removed. Both are binary-compatibility
 * hazards for a library that intends to live for years. Hand-writing `equals`,
 * `hashCode` and `copy` is tedious and correct.
 *
 * `equals` correctness is load-bearing, not cosmetic: `ShimmerElement` is diffed by
 * equality, so a field missing from `equals` means the node is recreated on every
 * recomposition, the animation restarts, and the effect visibly stutters. It is
 * invisible in code review, which is why `ShimmerSpecEqualityTest` exists.
 *
 * Bad values throw [IllegalArgumentException] here rather than later. A gradient needs two
 * colors, for example, and finding that out inside `draw()` crashes the app with a stack
 * trace that never mentions the call site.
 *
 * @param period one full sweep. Must be positive and finite.
 * @param colors the highlight gradient, at least two colors. Do not mutate this list.
 * @param bandWidthFraction highlight width as a fraction of the diagonal. Must be positive.
 */
@Immutable
public class ShimmerSpec(
    public val period: Duration = MotionDefaults.LoadingPeriod,
    public val angle: Float = DefaultAngle,
    public val colors: List<Color> = DefaultColors,
    public val bandWidthFraction: Float = 0.6f,
    public val phaseOffset: Float = 0f,
    public val direction: SweepDirection = SweepDirection.Forward,
    public val blendMode: BlendMode = BlendMode.SrcAtop,
) {
    init {
        @OptIn(InternalGlintApi::class)
        requireValidPeriod(period)
        require(angle.isFinite()) { "angle must be a finite number of degrees, was $angle" }
        require(colors.size >= 2) { "colors needs at least 2 entries to form a gradient, had ${colors.size}" }
        require(bandWidthFraction.isFinite() && bandWidthFraction > 0f) {
            "bandWidthFraction must be positive and finite, was $bandWidthFraction"
        }
        require(phaseOffset.isFinite()) { "phaseOffset must be finite, was $phaseOffset" }
    }

    public fun copy(
        period: Duration = this.period,
        angle: Float = this.angle,
        colors: List<Color> = this.colors,
        bandWidthFraction: Float = this.bandWidthFraction,
        phaseOffset: Float = this.phaseOffset,
        direction: SweepDirection = this.direction,
        blendMode: BlendMode = this.blendMode,
    ): ShimmerSpec =
        ShimmerSpec(
            period = period,
            angle = angle,
            colors = colors,
            bandWidthFraction = bandWidthFraction,
            phaseOffset = phaseOffset,
            direction = direction,
            blendMode = blendMode,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShimmerSpec) return false
        return period == other.period &&
            angle == other.angle &&
            colors == other.colors &&
            bandWidthFraction == other.bandWidthFraction &&
            phaseOffset == other.phaseOffset &&
            direction == other.direction &&
            blendMode == other.blendMode
    }

    override fun hashCode(): Int {
        var result = period.hashCode()
        result = 31 * result + angle.hashCode()
        result = 31 * result + colors.hashCode()
        result = 31 * result + bandWidthFraction.hashCode()
        result = 31 * result + phaseOffset.hashCode()
        result = 31 * result + direction.hashCode()
        result = 31 * result + blendMode.hashCode()
        return result
    }

    override fun toString(): String =
        "ShimmerSpec(period=$period, angle=$angle, colors=$colors, " +
            "bandWidthFraction=$bandWidthFraction, phaseOffset=$phaseOffset, " +
            "direction=$direction, blendMode=$blendMode)"

    public companion object {
        public const val DefaultAngle: Float = 20f

        /**
         * Neutral translucent white. Core takes no Material dependency
         * (DESIGN §4.3), so these are theme-agnostic; pass your own for a
         * design-system-aware highlight, or use `glint-material3` from v0.5.
         */
        public val DefaultColors: List<Color> =
            listOf(
                Color.White.copy(alpha = 0f),
                Color.White.copy(alpha = 0.35f),
                Color.White.copy(alpha = 0f),
            )
    }
}

/** Convenience holders so call sites read like the official Compose APIs. */
public object ShimmerDefaults {
    public val Spec: ShimmerSpec = ShimmerSpec()

    /** The flat state held under reduced motion — the band frozen mid-sweep. */
    public const val StaticPhase: Float = 0.5f
}
