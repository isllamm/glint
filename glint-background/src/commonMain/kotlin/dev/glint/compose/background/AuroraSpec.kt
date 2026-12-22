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
package dev.glint.compose.background

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireFraction
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The look of [Modifier.aurora]. [AuroraDefaults] has ready-made ones.
 *
 * @param colors 2 to 5 colors, from the lower edge of the curtains up to their tips. Do not change
 *   this list after passing it.
 * @param background the sky behind the light. Use [Color.Transparent] to lay the light over
 *   something else. In front of a dark background the brightest folds glow white.
 * @param intensity brightness of the light, from 0 (only the background) to 1.
 * @param softness 0 shows sharp single rays, 1 melts them into one soft veil.
 * @param period one full loop. The curtains sway there and back in that time.
 */
@Immutable
public class AuroraSpec(
    public val colors: List<Color> = DefaultColors,
    public val background: Color = DefaultBackground,
    public val intensity: Float = 0.9f,
    public val softness: Float = 0.25f,
    public val period: Duration = 16.seconds,
) {
    init {
        requireColors(colors, min = 2, max = MaxColors)
        require(background.isSpecified) { "background must be a color, was $background" }
        @OptIn(InternalGlintApi::class)
        run {
            requireFraction(intensity, "intensity")
            requireFraction(softness, "softness")
            requireValidPeriod(period)
        }
    }

    public fun copy(
        colors: List<Color> = this.colors,
        background: Color = this.background,
        intensity: Float = this.intensity,
        softness: Float = this.softness,
        period: Duration = this.period,
    ): AuroraSpec =
        AuroraSpec(
            colors = colors,
            background = background,
            intensity = intensity,
            softness = softness,
            period = period,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AuroraSpec) return false
        return colors == other.colors &&
            background == other.background &&
            intensity == other.intensity &&
            softness == other.softness &&
            period == other.period
    }

    override fun hashCode(): Int {
        var result = colors.hashCode()
        result = 31 * result + background.hashCode()
        result = 31 * result + intensity.hashCode()
        result = 31 * result + softness.hashCode()
        result = 31 * result + period.hashCode()
        return result
    }

    override fun toString(): String =
        "AuroraSpec(colors=$colors, background=$background, intensity=$intensity, " +
            "softness=$softness, period=$period)"

    public companion object {
        /** The shader reads a fixed number of colors, so a longer list cannot be drawn. */
        public const val MaxColors: Int = 5

        /** Green at the lower edge, then teal, blue, violet and a breath of pink: the order seen in the sky. */
        public val DefaultColors: List<Color> =
            listOf(
                Color(0xFF4DFFA6),
                Color(0xFF1FD6C1),
                Color(0xFF4C7DFF),
                Color(0xFF9A5BFF),
                Color(0xFFFF63C3),
            )

        /** A night sky that is not quite black. */
        public val DefaultBackground: Color = Color(0xFF050814)
    }
}
