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

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.shader.BlurredPicture
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The same glass without a shader, for Android 12 and older and for free-form shapes.
 *
 * A shader bends the edge pixel by pixel. Here the edge is cut into rings, and each one shows the
 * picture a little larger than the ring inside of it, which pulls it inwards. From one ring to the next
 * that is always the same small step, so the rings are narrow at the edge, where the glass is steep.
 */
@OptIn(InternalGlintApi::class)
internal class RingGlass {
    private val soft = BlurredPicture()
    private val rings = ArrayList<Path>()
    private var light: Brush? = null
    private var builtFor: Outline? = null
    private var builtSize = Size.Unspecified
    private var builtRim = 0f
    private var builtSteps = 0
    private var builtShine = 0f

    /** @param behind draws what is behind the glass, with its `0, 0` at the top left corner of the glass. */
    fun draw(
        scope: DrawScope,
        context: GraphicsContext,
        outline: Outline,
        spec: LiquidGlassSpec,
        behind: DrawScope.() -> Unit,
    ) = with(scope) {
        build(outline, spec)
        val radius = spec.blur.toPx()
        val pad = ceil(2f * radius) + 1f
        val pixels = IntSize(ceil(size.width + 2f * pad).toInt(), ceil(size.height + 2f * pad).toInt())
        val picture = soft.record(this, context, pixels, radius) { translate(pad, pad, behind) }
        val steps = rings.size - 1
        for (i in rings.indices) {
            val pull = if (i == steps) 0f else spec.bend.toPx() * (1f - (i + 0.5f) / steps)
            clipPath(rings[i]) {
                scale(larger(size.width, pull) * spec.zoom, larger(size.height, pull) * spec.zoom) {
                    translate(-pad, -pad) { drawLayer(picture) }
                }
            }
        }
        drawPath(rings[0], spec.tint)
        drawLight(spec)
    }

    fun release() = soft.release()

    private fun DrawScope.drawLight(spec: LiquidGlassSpec) {
        val brush = light ?: return
        clipPath(rings[0]) {
            // White glass on white would vanish without a hint of shade.
            drawPath(rings[0], Color.Black, alpha = 0.10f * spec.shine, style = Stroke(5.dp.toPx()))
            // Only the inner half of a stroke is inside the glass.
            for (i in 1..Glow) {
                drawPath(rings[0], brush, alpha = 0.03f, style = Stroke(spec.rim.toPx() * i / Glow))
            }
            drawPath(rings[0], brush, style = Stroke(2.dp.toPx()))
        }
    }

    private fun DrawScope.build(outline: Outline, spec: LiquidGlassSpec) {
        val rim = min(spec.rim.toPx(), size.minDimension / 2f)
        val bends = rim >= 1f && outline !is Outline.Generic
        val steps = if (bends) ceil(spec.bend / StepSize).toInt().coerceAtMost(MostSteps) else 0
        val sameShape = outline == builtFor && size == builtSize
        val sameLook = rim == builtRim && steps == builtSteps && spec.shine == builtShine
        if (sameShape && sameLook) return
        builtFor = outline
        builtSize = size
        builtRim = rim
        builtSteps = steps
        builtShine = spec.shine
        rings.clear()
        if (outline is Outline.Generic) {
            rings += outline.path
        } else {
            val edge = (outline as? Outline.Rounded)?.roundRect ?: RoundRect(size.toRect())
            for (i in 0..steps) {
                val inwards = if (steps == 0) 0f else rim * whereBent(1f - i / steps.toFloat())
                rings += Path().apply { addRoundRect(edge.inset(inwards)) }
            }
        }
        light = lightOn(spec.shine)
    }

    private fun DrawScope.lightOn(shine: Float): Brush? =
        if (shine <= 0f) {
            null
        } else {
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.9f * shine),
                0.4f to Color.White.copy(alpha = 0.16f * shine),
                0.7f to Color.White.copy(alpha = 0.14f * shine),
                1f to Color.White.copy(alpha = 0.55f * shine),
                start = Offset(size.width * 0.3f, 0f),
                end = Offset(size.width * 0.7f, size.height),
            )
        }

    private companion object {
        /** Small enough to disappear in the blur. */
        val StepSize = 1.1.dp
        const val MostSteps = 28
        const val Glow = 10

        /**
         * How far into the curved edge [bend] is left of the full bend. 0 is the edge itself, 1 is where the
         * flat middle begins. The curve is a quarter of a circle, as in the shader.
         */
        fun whereBent(bend: Float): Float = 1f - sqrt(max(1f - (1f - bend) * (1f - bend), 0f))

        /** A picture this much larger shows at the edge what was [pull] pixels further in. */
        fun larger(length: Float, pull: Float): Float {
            val half = length / 2f
            return half / max(half - pull, half * 0.4f)
        }

        fun RoundRect.inset(by: Float) =
            RoundRect(
                left + by,
                top + by,
                right - by,
                bottom - by,
                topLeftCornerRadius.inset(by),
                topRightCornerRadius.inset(by),
                bottomRightCornerRadius.inset(by),
                bottomLeftCornerRadius.inset(by),
            )

        // Not down to nothing: a sharp corner in one ring next to a round one would show.
        fun CornerRadius.inset(by: Float) = max(x - by, min(x, by) * 0.5f).let { CornerRadius(it, it) }
    }
}
