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

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireAtLeast
import dev.glint.compose.core.requireFraction
import dev.glint.compose.core.requireNotNegative
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The look of [Modifier.glowBorder].
 *
 * @param colors the colors that travel around the edge, 2 to 6 of them. Do not change this list
 *   after passing it.
 * @param strokeWidth the bright line on the edge itself.
 * @param radius how far the soft light reaches outside the element. Leave at least this much room.
 * @param intensity brightness of the soft light, from 0 (only the line) to 1.
 * @param period one trip of the colors around the edge.
 */
@Immutable
public class GlowSpec(
    public val colors: List<Color> = DefaultColors,
    public val strokeWidth: Dp = 2.dp,
    public val radius: Dp = 20.dp,
    public val intensity: Float = 0.85f,
    public val period: Duration = 6.seconds,
) {
    init {
        @OptIn(InternalGlintApi::class)
        run {
            requireAtLeast(colors.size, 2, "colors")
            requireNotNegative(strokeWidth, "strokeWidth")
            requireNotNegative(radius, "radius")
            requireFraction(intensity, "intensity")
            requireValidPeriod(period)
        }
        require(colors.size <= MaxColors) { "colors can have at most $MaxColors entries, had ${colors.size}" }
    }

    public fun copy(
        colors: List<Color> = this.colors,
        strokeWidth: Dp = this.strokeWidth,
        radius: Dp = this.radius,
        intensity: Float = this.intensity,
        period: Duration = this.period,
    ): GlowSpec =
        GlowSpec(
            colors = colors,
            strokeWidth = strokeWidth,
            radius = radius,
            intensity = intensity,
            period = period,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GlowSpec) return false
        return colors == other.colors &&
            strokeWidth == other.strokeWidth &&
            radius == other.radius &&
            intensity == other.intensity &&
            period == other.period
    }

    override fun hashCode(): Int {
        var result = colors.hashCode()
        result = 31 * result + strokeWidth.hashCode()
        result = 31 * result + radius.hashCode()
        result = 31 * result + intensity.hashCode()
        result = 31 * result + period.hashCode()
        return result
    }

    override fun toString(): String =
        "GlowSpec(colors=$colors, strokeWidth=$strokeWidth, radius=$radius, " +
            "intensity=$intensity, period=$period)"

    public companion object {
        /** The shader reads a fixed number of colors, so a longer list cannot be drawn. */
        public const val MaxColors: Int = 6

        /** Blue, violet, pink and gold: reads as "an assistant is working" without any label. */
        public val DefaultColors: List<Color> =
            listOf(Color(0xFF5B7CFF), Color(0xFFB06BFF), Color(0xFFFF6FB1), Color(0xFFFFB35C))
    }
}
