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
package dev.glint.compose.interaction

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireFraction
import dev.glint.compose.core.requireNotNegative
import dev.glint.compose.core.requirePositive
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * The look of [Modifier.shockwave].
 *
 * @param radius how far a wave travels before it has died out. It gets weaker on the way.
 * @param strength how far the wave pushes the pixels under it. 0 leaves only the light.
 * @param width from the front of the wave to its first trough. A wave much narrower than six times
 *   [strength] folds the picture over itself, like thick glass.
 * @param duration time from the tap until the wave is gone.
 * @param chromatic how far the wave pulls the colors apart at its edges, from 0 to 1.
 */
@Immutable
public class ShockwaveSpec(
    public val radius: Dp = 340.dp,
    public val strength: Dp = 10.dp,
    public val width: Dp = 60.dp,
    public val duration: Duration = 1000.milliseconds,
    public val chromatic: Float = 0.5f,
) {
    init {
        @OptIn(InternalGlintApi::class)
        run {
            requirePositive(radius.value, "radius")
            requireNotNegative(strength, "strength")
            requirePositive(width.value, "width")
            requireValidPeriod(duration, "duration")
            requireFraction(chromatic, "chromatic")
        }
    }

    public fun copy(
        radius: Dp = this.radius,
        strength: Dp = this.strength,
        width: Dp = this.width,
        duration: Duration = this.duration,
        chromatic: Float = this.chromatic,
    ): ShockwaveSpec = ShockwaveSpec(radius, strength, width, duration, chromatic)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShockwaveSpec) return false
        return radius == other.radius &&
            strength == other.strength &&
            width == other.width &&
            duration == other.duration &&
            chromatic == other.chromatic
    }

    override fun hashCode(): Int {
        var result = radius.hashCode()
        result = 31 * result + strength.hashCode()
        result = 31 * result + width.hashCode()
        result = 31 * result + duration.hashCode()
        result = 31 * result + chromatic.hashCode()
        return result
    }

    override fun toString(): String =
        "ShockwaveSpec(radius=$radius, strength=$strength, width=$width, duration=$duration, chromatic=$chromatic)"
}
