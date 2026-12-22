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
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireFraction
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The look of [Modifier.orb]. [OrbDefaults] has ready-made ones.
 *
 * @param colors 2 to 4 colors for the glass, the light inside it and the halo. Their transparency is
 *   ignored: a ball of glass is either there or not. Do not change this list after passing it.
 * @param glow brightness of the halo around the ball, from 0 (none) to 1.
 * @param period one full turn of the light inside. The orb also breathes once in that time.
 */
@Immutable
public class OrbSpec(
    public val colors: List<Color> = DefaultColors,
    public val glow: Float = 0.8f,
    public val period: Duration = 8.seconds,
) {
    init {
        requireColors(colors, min = 2, max = MaxColors)
        @OptIn(InternalGlintApi::class)
        run {
            requireFraction(glow, "glow")
            requireValidPeriod(period)
        }
    }

    public fun copy(
        colors: List<Color> = this.colors,
        glow: Float = this.glow,
        period: Duration = this.period,
    ): OrbSpec = OrbSpec(colors = colors, glow = glow, period = period)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OrbSpec) return false
        return colors == other.colors && glow == other.glow && period == other.period
    }

    override fun hashCode(): Int {
        var result = colors.hashCode()
        result = 31 * result + glow.hashCode()
        result = 31 * result + period.hashCode()
        return result
    }

    override fun toString(): String = "OrbSpec(colors=$colors, glow=$glow, period=$period)"

    public companion object {
        /** The shader reads a fixed number of colors, so a longer list cannot be drawn. */
        public const val MaxColors: Int = 4

        /** Blue, violet, pink and cyan: the colors people already connect with an assistant. */
        public val DefaultColors: List<Color> =
            listOf(Color(0xFF5B7CFF), Color(0xFFB06BFF), Color(0xFFFF6FB1), Color(0xFF38D9FF))
    }
}
