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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.lerp
import kotlin.math.exp

// The fallbacks are drawn with one brush stroke, used many times: a soft round light that is cut in
// half and stretched. Placed along a curve, it gives light that is sharp on one side of the curve
// and fades on the other. That is how curtains, folds and veils look, and it needs no shader. The
// gradients have a radius of 1 and are built once. After that only the canvas moves.

/**
 * Draws the round gradient in [paint] around [center], stretched to [radii].
 *
 * @param lean how much the light tilts to follow a slope: 1 is one pixel down for each one right.
 * @param slant how much it leans sideways with its height, like a ray that is not upright.
 */
internal fun Canvas.drawSoftLight(
    paint: Paint,
    center: Offset,
    radii: Size,
    lean: Float = 0f,
    slant: Float = 0f,
    half: Half = Half.Both,
) {
    save()
    translate(center.x, center.y)
    if (lean != 0f || slant != 0f) skew(slant, lean)
    scale(radii.width, radii.height)
    val top = if (half == Half.Below) 0f else -1f
    val bottom = if (half == Half.Above) 0f else 1f
    drawRect(-1f, top, 1f, bottom, paint)
    restore()
}

/** A round light of radius 1 in one [color] that fades to nothing. Larger [falloff] is tighter. */
internal fun softLight(color: Color, falloff: Float): Shader = softLight(falloff) { color }

/** The same, with a color that changes from the middle (0) to the outside (1). */
internal inline fun softLight(falloff: Float, color: (at: Float) -> Color): Shader {
    val stops = List(SOFT_STOPS) { it / (SOFT_STOPS - 1f) }
    val colors =
        stops.map { at ->
            val here = color(at)
            here.copy(alpha = here.alpha * softness(at, falloff))
        }
    return RadialGradientShader(Offset.Zero, 1f, colors, stops)
}

/** One in the middle, exactly zero at the outside, and no visible ring in between. */
internal fun softness(at: Float, falloff: Float): Float = exp(-falloff * at * at) * (1f - smoothStep(0.6f, 1f, at))

/** Like the shader function: 0 below [from], 1 above [to], and a soft S in between. */
internal fun smoothStep(
    from: Float,
    to: Float,
    value: Float,
): Float {
    val x = ((value - from) / (to - from)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** Mixes in some white, for light that is brighter than its color can be. */
internal fun Color.brighter(amount: Float): Color = lerp(this, Color.White, amount)

private const val SOFT_STOPS = 11
