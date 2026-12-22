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
package dev.glint.compose.text

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireFinite
import dev.glint.compose.core.requireFraction
import dev.glint.compose.core.requirePositive
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * The look of [Modifier.textShine].
 *
 * @param color the color of the light. [Color.Unspecified] lights the text in its own color, which
 *   works for light text and for dark text.
 * @param width how wide the light is, as a part of the element's width. It fades out towards both
 *   sides, so the bright part looks about half as wide.
 * @param angle how far the light leans, in degrees. Right-to-left layouts mirror it.
 * @param period how long the light takes to cross the element.
 * @param pause how long the text rests before the next pass.
 * @param restingAlpha how strong the text is where the light is not, from 0 to 1.
 */
@Immutable
public class TextShineSpec(
    public val color: Color = Color.Unspecified,
    public val width: Float = 0.7f,
    public val angle: Float = 20f,
    public val period: Duration = 1500.milliseconds,
    public val pause: Duration = 500.milliseconds,
    public val restingAlpha: Float = 0.45f,
) {
    init {
        @OptIn(InternalGlintApi::class)
        run {
            requirePositive(width, "width")
            requireFinite(angle, "angle")
            requireValidPeriod(period)
            requireFraction(restingAlpha, "restingAlpha")
        }
        require(!pause.isNegative() && pause.isFinite()) { "pause must be zero or more and finite, was $pause" }
    }

    public fun copy(
        color: Color = this.color,
        width: Float = this.width,
        angle: Float = this.angle,
        period: Duration = this.period,
        pause: Duration = this.pause,
        restingAlpha: Float = this.restingAlpha,
    ): TextShineSpec =
        TextShineSpec(
            color = color,
            width = width,
            angle = angle,
            period = period,
            pause = pause,
            restingAlpha = restingAlpha,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TextShineSpec) return false
        return color == other.color &&
            width == other.width &&
            angle == other.angle &&
            period == other.period &&
            pause == other.pause &&
            restingAlpha == other.restingAlpha
    }

    override fun hashCode(): Int {
        var result = color.hashCode()
        result = 31 * result + width.hashCode()
        result = 31 * result + angle.hashCode()
        result = 31 * result + period.hashCode()
        result = 31 * result + pause.hashCode()
        result = 31 * result + restingAlpha.hashCode()
        return result
    }

    override fun toString(): String =
        "TextShineSpec(color=$color, width=$width, angle=$angle, period=$period, " +
            "pause=$pause, restingAlpha=$restingAlpha)"
}
