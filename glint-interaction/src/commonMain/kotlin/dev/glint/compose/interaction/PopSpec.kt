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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireAtLeast
import dev.glint.compose.core.requireFraction
import dev.glint.compose.core.requireNotNegative
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * The look of [Modifier.pop].
 *
 * @param colors the ring opens in the first color and closes in the second, the dots take turns
 *   with all of them. Do not change this list after passing it.
 * @param radius how far the dots fly past the edge of the element. The ring stays inside that.
 * @param count pairs of dots, one large and one small. 0 leaves only the ring.
 * @param bounce how much the element overshoots before it settles, from 0 (not at all) to 1.
 * @param duration from the first squeeze until everything is still again.
 */
@Immutable
public class PopSpec(
    public val colors: List<Color> = DefaultColors,
    public val radius: Dp = 22.dp,
    public val count: Int = 7,
    public val bounce: Float = 0.72f,
    public val duration: Duration = 800.milliseconds,
) {
    init {
        @OptIn(InternalGlintApi::class)
        run {
            requireAtLeast(colors.size, 1, "colors")
            requireNotNegative(radius, "radius")
            requireFraction(bounce, "bounce")
            requireValidPeriod(duration, "duration")
        }
        require(count in 0..MaxCount) { "count must be in 0..$MaxCount, was $count" }
    }

    public fun copy(
        colors: List<Color> = this.colors,
        radius: Dp = this.radius,
        count: Int = this.count,
        bounce: Float = this.bounce,
        duration: Duration = this.duration,
    ): PopSpec = PopSpec(colors, radius, count, bounce, duration)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PopSpec) return false
        return colors == other.colors &&
            radius == other.radius &&
            count == other.count &&
            bounce == other.bounce &&
            duration == other.duration
    }

    override fun hashCode(): Int {
        var result = colors.hashCode()
        result = 31 * result + radius.hashCode()
        result = 31 * result + count
        result = 31 * result + bounce.hashCode()
        result = 31 * result + duration.hashCode()
        return result
    }

    override fun toString(): String =
        "PopSpec(colors=$colors, radius=$radius, count=$count, bounce=$bounce, duration=$duration)"

    public companion object {
        /** More pairs than this touch each other and look like a second ring. */
        public const val MaxCount: Int = 24

        /** Pink into violet for the ring, then sky, gold and mint among the dots. */
        public val DefaultColors: List<Color> =
            listOf(
                Color(0xFFFF4D8D),
                Color(0xFFB07CFF),
                Color(0xFF4DA8FF),
                Color(0xFFFFC145),
                Color(0xFF3DDC97),
            )
    }
}
