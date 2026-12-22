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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireAtLeast
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Rejects a list of colors that a shader with room for [max] of them cannot draw. */
@OptIn(InternalGlintApi::class)
internal fun requireColors(
    colors: List<Color>,
    min: Int,
    max: Int,
) {
    requireAtLeast(colors.size, min, "colors")
    require(colors.size <= max) { "colors can have at most $max entries, had ${colors.size}" }
    require(colors.all { it.isSpecified }) { "colors must not contain Color.Unspecified, was $colors" }
}

/**
 * The colors in OKLab, four numbers each: lightness, two for the hue, and alpha.
 *
 * All mixing happens in OKLab, because the colors half-way stay clean there. In plain RGB, blue
 * and orange meet in grey mud.
 */
internal fun List<Color>.toOklab(slots: Int): FloatArray {
    val values = FloatArray(slots * 4)
    for (slot in 0 until slots) {
        val lab = this[slot % size].convert(ColorSpaces.Oklab)
        values[slot * 4] = lab.red
        values[slot * 4 + 1] = lab.green
        values[slot * 4 + 2] = lab.blue
        values[slot * 4 + 3] = lab.alpha
    }
    return values
}

/** The color at [t] along the list: the first one at 0, the last one at 1. */
internal fun List<Color>.along(t: Float): Color {
    val at = t.coerceIn(0f, 1f) * (size - 1)
    val index = at.toInt().coerceAtMost(size - 2)
    return lerp(this[index], this[index + 1], at - index)
}

/** A color between two others that stays colorful, because opposite colors cancel each other out. */
internal fun vividMix(
    from: Color,
    to: Color,
    t: Float,
): Color {
    val start = from.convert(ColorSpaces.Oklab)
    val stop = to.convert(ColorSpaces.Oklab)
    val a = start.green + (stop.green - start.green) * t
    val b = start.blue + (stop.blue - start.blue) * t
    val before = hypot(start.green, start.blue) * (1f - t) + hypot(stop.green, stop.blue) * t
    val gain = 1f + (min(before / max(hypot(a, b), 0.001f), 2f) - 1f) * 0.6f
    return oklab(
        lightness = start.red + (stop.red - start.red) * t,
        a = a * gain,
        b = b * gain,
        alpha = start.alpha + (stop.alpha - start.alpha) * t,
    )
}

/** The same hue at another [lightness], with [chroma] times as much color. */
internal fun Color.shade(lightness: Float, chroma: Float = 1f): Color {
    val lab = convert(ColorSpaces.Oklab)
    return oklab(lightness, lab.green * chroma, lab.blue * chroma, lab.alpha)
}

private fun oklab(
    lightness: Float,
    a: Float,
    b: Float,
    alpha: Float,
): Color =
    Color(
        red = lightness.coerceIn(0f, 1f),
        green = a.coerceIn(-0.5f, 0.5f),
        blue = b.coerceIn(-0.5f, 0.5f),
        alpha = alpha.coerceIn(0f, 1f),
        colorSpace = ColorSpaces.Oklab,
    ).convert(ColorSpaces.Srgb)

/** Turns OKLab back into the colors of the screen. Every shader of this module starts with it. */
internal const val SHADER_COLORS = """
        float hash(float2 p) {
            float3 q = fract(float3(p.x, p.y, p.x) * 0.1031);
            q += dot(q, q.yzx + 33.33);
            return fract((q.x + q.y) * q.z);
        }

        float3 toLinear(float3 lab) {
            float l = lab.x + 0.3963377774 * lab.y + 0.2158037573 * lab.z;
            float m = lab.x - 0.1055613458 * lab.y - 0.0638541728 * lab.z;
            float s = lab.x - 0.0894841775 * lab.y - 1.2914855480 * lab.z;
            float3 c = float3(l * l * l, m * m * m, s * s * s);
            return max(float3(
                4.0767416621 * c.x - 3.3077115913 * c.y + 0.2309699292 * c.z,
                -1.2684380046 * c.x + 2.6097574011 * c.y - 0.3413193965 * c.z,
                -0.0041960863 * c.x - 0.7034186147 * c.y + 1.7076147010 * c.z), 0.0);
        }

        float3 toRgb(float3 lab) {
            float3 c = min(toLinear(lab), 1.0);
            float3 curve = 1.055 * pow(max(c, 0.0031308), float3(1.0 / 2.4)) - 0.055;
            return mix(c * 12.92, curve, step(0.0031308, c));
        }
"""
