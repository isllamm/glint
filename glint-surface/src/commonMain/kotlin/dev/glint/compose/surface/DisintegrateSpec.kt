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
package dev.glint.compose.surface

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireFinite
import dev.glint.compose.core.requirePositive

/**
 * The look of [Modifier.disintegrate].
 *
 * @param particleSize size of one grain of dust. Older Android draws fewer and larger grains.
 * @param spread how far the dust drifts, and so how far it may be drawn outside the element.
 * @param windAngle where the dust drifts to, in degrees: 0 is toward the end of a line of text, 90 is
 *   straight up and 180 is back toward the start. The side the wind blows to falls apart first.
 *   Mirrored in right-to-left layouts.
 * @param seed picks another random pattern. Give rows of a list their own, so that two of them never
 *   fall apart in exactly the same way.
 */
@Immutable
public class DisintegrateSpec(
    public val particleSize: Dp = 1.6.dp,
    public val spread: Dp = 72.dp,
    public val windAngle: Float = 128f,
    public val seed: Int = 0,
) {
    init {
        @OptIn(InternalGlintApi::class)
        run {
            requirePositive(particleSize.value, "particleSize")
            requirePositive(spread.value, "spread")
            requireFinite(windAngle, "windAngle")
        }
    }

    public fun copy(
        particleSize: Dp = this.particleSize,
        spread: Dp = this.spread,
        windAngle: Float = this.windAngle,
        seed: Int = this.seed,
    ): DisintegrateSpec =
        DisintegrateSpec(particleSize = particleSize, spread = spread, windAngle = windAngle, seed = seed)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DisintegrateSpec) return false
        return particleSize == other.particleSize &&
            spread == other.spread &&
            windAngle == other.windAngle &&
            seed == other.seed
    }

    override fun hashCode(): Int {
        var result = particleSize.hashCode()
        result = 31 * result + spread.hashCode()
        result = 31 * result + windAngle.hashCode()
        result = 31 * result + seed
        return result
    }

    override fun toString(): String =
        "DisintegrateSpec(particleSize=$particleSize, spread=$spread, windAngle=$windAngle, seed=$seed)"
}

/** Ready-made ways to fall apart, and the timing they were made for. */
public object DisintegrateDefaults {
    /** Fine dust that drifts up and back, for a message or a row in a list. */
    public val Spec: DisintegrateSpec = DisintegrateSpec()

    /** Larger flakes that rise like ash, for a card or a picture. */
    public val Ash: DisintegrateSpec = DisintegrateSpec(particleSize = 3.dp, spread = 108.dp, windAngle = 95f)

    /**
     * A little over a second at an even pace. The dust speeds up by itself, so any other easing on top
     * makes it look rushed.
     */
    public val Timing: AnimationSpec<Float> = tween(durationMillis = 1200, easing = LinearEasing)
}
