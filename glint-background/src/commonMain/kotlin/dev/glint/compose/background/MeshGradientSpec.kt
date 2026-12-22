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
 * The look of [Modifier.meshGradient]. [MeshGradientDefaults] has ready-made ones.
 *
 * @param colors 2 to 6 colors that flow into each other. The first one starts at the top left and
 *   is what remains when the effect is switched off. Do not change this list after passing it.
 * @param warp how much the cloth is folded, from 0 (a smooth blur of colors) to 1 (deep folds).
 * @param grain film grain, from 0 (only enough to hide banding) to 1.
 * @param period one full loop.
 */
@Immutable
public class MeshGradientSpec(
    public val colors: List<Color> = DefaultColors,
    public val warp: Float = 0.75f,
    public val grain: Float = 0.12f,
    public val period: Duration = 16.seconds,
) {
    init {
        requireColors(colors, min = 2, max = MaxColors)
        @OptIn(InternalGlintApi::class)
        run {
            requireFraction(warp, "warp")
            requireFraction(grain, "grain")
            requireValidPeriod(period)
        }
    }

    public fun copy(
        colors: List<Color> = this.colors,
        warp: Float = this.warp,
        grain: Float = this.grain,
        period: Duration = this.period,
    ): MeshGradientSpec = MeshGradientSpec(colors = colors, warp = warp, grain = grain, period = period)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MeshGradientSpec) return false
        return colors == other.colors &&
            warp == other.warp &&
            grain == other.grain &&
            period == other.period
    }

    override fun hashCode(): Int {
        var result = colors.hashCode()
        result = 31 * result + warp.hashCode()
        result = 31 * result + grain.hashCode()
        result = 31 * result + period.hashCode()
        return result
    }

    override fun toString(): String = "MeshGradientSpec(colors=$colors, warp=$warp, grain=$grain, period=$period)"

    public companion object {
        /** The shader reads a fixed number of colors, so a longer list cannot be drawn. */
        public const val MaxColors: Int = 6

        /** Indigo, pink, amber, cyan and violet: bright, and still clean where they meet. */
        public val DefaultColors: List<Color> =
            listOf(
                Color(0xFF5B5BFF),
                Color(0xFFFF5FA8),
                Color(0xFFFFC061),
                Color(0xFF22D3EE),
                Color(0xFF8B5CFF),
            )
    }
}
