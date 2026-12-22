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
package dev.glint.compose.shader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import dev.glint.compose.core.InternalGlintApi
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A picture with a blur over it, on every Android version.
 *
 * iOS and Android 12 blur by themselves. Below that the picture is made half as large a few times and
 * then twice as large just as often. Every step mixes neighbours, and because most of them happen in a
 * tiny picture, a strong blur costs hardly more than a weak one.
 *
 * Keep one per node, and call [release] when the node detaches.
 *
 * @param canBlur false always takes the second way, so that it can be tested on a new phone.
 */
@InternalGlintApi
public class BlurredPicture(
    private val canBlur: Boolean = true,
) {
    private val down = ArrayList<GraphicsLayer>()
    private val up = ArrayList<GraphicsLayer>()
    private var owner: GraphicsContext? = null
    private var blurredBy = 0f

    /**
     * Records [picture], blurred by about [radius] pixels, and returns it ready for `drawLayer`.
     *
     * @param size of the picture in pixels, from `0, 0`.
     */
    public fun record(
        scope: DrawScope,
        context: GraphicsContext,
        size: IntSize,
        radius: Float,
        picture: DrawScope.() -> Unit,
    ): GraphicsLayer {
        prepare(context, radius)
        with(scope) {
            down[0].record(size, picture)
            for (step in 1 until down.size) {
                down[step].record(size.halved(step)) { scale(0.5f, Offset.Zero) { drawLayer(down[step - 1]) } }
            }
            // `up[n]` has the size of `down[n]`, and shows the next smaller one enlarged.
            for (step in up.indices.reversed()) {
                val smaller = if (step == up.lastIndex) down.last() else up[step + 1]
                up[step].record(size.halved(step)) { drawLayer(smaller) }
            }
        }
        return up.firstOrNull() ?: down[0]
    }

    public fun release() {
        val context = owner ?: return
        down.forEach(context::releaseGraphicsLayer)
        up.forEach(context::releaseGraphicsLayer)
        down.clear()
        up.clear()
        owner = null
    }

    private fun prepare(context: GraphicsContext, radius: Float) {
        if (owner != null && radius == blurredBy) return
        val effect = if (radius > 0f) BlurEffect(radius, radius, TileMode.Clamp) else null
        val halves = effect != null && !(canBlur && effect.isSupported())
        val steps = if (halves) halvings(radius) else 0
        if (steps + 1 != down.size) release()
        owner = context
        blurredBy = radius
        while (down.size <= steps) down += context.offscreenLayer()
        while (up.size < steps) up += context.offscreenLayer()
        if (halves) {
            // Everything that is shown larger than it is.
            if (steps > 0) down.last().enlarge(2f)
            for (step in 1 until up.size) up[step].enlarge(2f)
        } else {
            down[0].renderEffect = effect
        }
    }

    private fun GraphicsContext.offscreenLayer() =
        createGraphicsLayer().apply { compositingStrategy = CompositingStrategy.Offscreen }

    private fun IntSize.halved(times: Int) =
        if (times == 0) this else IntSize(max(width shr times, 1) + 1, max(height shr times, 1) + 1)
}

/** Every halving doubles the blur. One already blurs by about two pixels. */
internal fun halvings(radius: Float): Int = if (radius < 1f) 0 else log2(radius).roundToInt().coerceIn(1, 5)
