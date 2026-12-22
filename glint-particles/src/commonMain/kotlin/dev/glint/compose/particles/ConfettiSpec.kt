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
package dev.glint.compose.particles

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireAtLeast
import dev.glint.compose.core.requireFraction
import dev.glint.compose.core.requirePositive
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What a piece of confetti is cut to. */
public enum class ConfettiShape {
    /** A short strip of paper, the classic. */
    Rectangle,
    Square,
    Circle,
    Star,

    /** A curled paper streamer, about three times as long as the other pieces. */
    Ribbon,
}

/**
 * The look and the physics of [Modifier.confetti].
 *
 * @param colors each piece gets one of these. Do not change this list after passing it.
 * @param shapes each piece gets one of these. List a shape twice to see it twice as often. Do not
 *   change this list after passing it.
 * @param count pieces in one burst, from 1 to [MaxCount]. 100 to 200 looks full and stays smooth
 *   on a mid-range phone.
 * @param size length of a typical piece on a full phone screen. Smaller elements get smaller pieces,
 *   about 10 dp on a card, so a throw never buries them. A few pieces are much larger, for depth.
 * @param power how far the pieces fly before the air stops them. 1 fits any element, 2 is twice as far.
 * @param gravity how fast they fall. 1 is paper, 2 falls twice as fast, 0 hangs in the air.
 * @param lifetime the longest a piece can stay. Most have left the element before that.
 * @param shine how brightly a piece flashes when it turns towards the light, from 0 (matt paper)
 *   to 1 (metal foil).
 */
@Immutable
public class ConfettiSpec(
    public val colors: List<Color> = DefaultColors,
    public val shapes: List<ConfettiShape> = DefaultShapes,
    public val count: Int = 180,
    public val size: Dp = 14.dp,
    public val power: Float = 1f,
    public val gravity: Float = 1f,
    public val lifetime: Duration = 5.seconds,
    public val shine: Float = 0.5f,
) {
    init {
        @OptIn(InternalGlintApi::class)
        run {
            requireAtLeast(colors.size, 1, "colors")
            requireAtLeast(shapes.size, 1, "shapes")
            requirePositive(size.value, "size")
            requirePositive(power, "power")
            requireValidPeriod(lifetime, "lifetime")
            requireFraction(shine, "shine")
        }
        requireCount(count)
        require(gravity.isFinite() && gravity >= 0f) { "gravity must be zero or more, was $gravity" }
    }

    @Suppress("LongParameterList") // One for every setting, like the constructor.
    public fun copy(
        colors: List<Color> = this.colors,
        shapes: List<ConfettiShape> = this.shapes,
        count: Int = this.count,
        size: Dp = this.size,
        power: Float = this.power,
        gravity: Float = this.gravity,
        lifetime: Duration = this.lifetime,
        shine: Float = this.shine,
    ): ConfettiSpec =
        ConfettiSpec(
            colors = colors,
            shapes = shapes,
            count = count,
            size = size,
            power = power,
            gravity = gravity,
            lifetime = lifetime,
            shine = shine,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ConfettiSpec) return false
        return colors == other.colors &&
            shapes == other.shapes &&
            count == other.count &&
            size == other.size &&
            power == other.power &&
            gravity == other.gravity &&
            lifetime == other.lifetime &&
            shine == other.shine
    }

    override fun hashCode(): Int {
        var result = colors.hashCode()
        result = 31 * result + shapes.hashCode()
        result = 31 * result + count
        result = 31 * result + size.hashCode()
        result = 31 * result + power.hashCode()
        result = 31 * result + gravity.hashCode()
        result = 31 * result + lifetime.hashCode()
        result = 31 * result + shine.hashCode()
        return result
    }

    override fun toString(): String =
        "ConfettiSpec(colors=$colors, shapes=$shapes, count=$count, size=$size, power=$power, " +
            "gravity=$gravity, lifetime=$lifetime, shine=$shine)"

    public companion object {
        /** More pieces than this in one burst would cost frames and add nothing to see. */
        public const val MaxCount: Int = 400

        /** Six party colors that stay apart from each other on a black page and on a white one. */
        public val DefaultColors: List<Color> =
            listOf(
                Color(0xFFFF5C8D),
                Color(0xFFFFB92E),
                Color(0xFF27D3A2),
                Color(0xFF3D9BFF),
                Color(0xFF9A6BFF),
                Color(0xFFFF7A45),
            )

        /** Mostly strips of paper, some squares and dots, and a few ribbons. */
        public val DefaultShapes: List<ConfettiShape> =
            listOf(
                ConfettiShape.Rectangle,
                ConfettiShape.Square,
                ConfettiShape.Rectangle,
                ConfettiShape.Circle,
                ConfettiShape.Rectangle,
                ConfettiShape.Square,
                ConfettiShape.Rectangle,
                ConfettiShape.Circle,
                ConfettiShape.Ribbon,
            )
    }
}

internal fun requireCount(count: Int) {
    require(count in 1..ConfettiSpec.MaxCount) { "count must be in 1..${ConfettiSpec.MaxCount}, was $count" }
}
