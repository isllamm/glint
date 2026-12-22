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

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Fills an area with a shader. Set [uniforms], then call [draw] or [drawSoft].
 *
 * Keep one per node. Compiling happens on first use, never in the constructor, so a node that
 * draws its fallback never touches the shader classes that older Android does not have.
 */
@OptIn(ExperimentalGlintApi::class)
@InternalGlintApi
public class ShaderPainter(
    private val source: ShaderSource,
) {
    private val program by lazy(LazyThreadSafetyMode.NONE) { RuntimeShaderProgram(source) }
    private val paint = Paint()
    private var layer: GraphicsLayer? = null
    private var owner: GraphicsContext? = null
    private var enlargedFor = 1f

    public val uniforms: ShaderUniforms by lazy(LazyThreadSafetyMode.NONE) {
        ShaderUniforms(program, source.uniformNames)
    }

    /**
     * Fills the scope, plus [bleed] pixels on every side. The shader sees a canvas of that larger
     * size, starting at `0, 0`.
     */
    public fun draw(
        scope: DrawScope,
        bleed: Float = 0f,
        alpha: Float = 1f,
        blendMode: BlendMode = BlendMode.SrcOver,
    ) {
        program.applyTo(paint)
        paint.alpha = alpha
        paint.blendMode = blendMode
        val canvas = scope.drawContext.canvas
        if (bleed != 0f) canvas.translate(-bleed, -bleed)
        canvas.drawRect(0f, 0f, scope.size.width + 2f * bleed, scope.size.height + 2f * bleed, paint)
        if (bleed != 0f) canvas.translate(bleed, bleed)
    }

    /**
     * Fills the scope with a picture made of soft light only, from a shader too heavy for a whole screen.
     *
     * The cost of a shader is its pixels. A large area is computed with fewer of them and scaled up,
     * which cannot be seen where nothing is sharp. The shader has to declare the uniform `size` and
     * measure everything by it. This sets it, so set only the others.
     *
     * Call [release] when the node detaches.
     */
    public fun drawSoft(scope: DrawScope, context: GraphicsContext) {
        val size = scope.size
        val detail = softDetail(size.width * size.height)
        uniforms["size"] = size * detail
        if (detail == 1f) {
            draw(scope)
            return
        }
        val small =
            layer ?: context.createGraphicsLayer().also {
                layer = it
                owner = context
            }
        if (detail != enlargedFor) {
            enlargedFor = detail
            small.enlarge(1f / detail)
        }
        // One pixel more than needed. Scaling up mixes neighbours, and at the edge there would be none.
        val pixels = IntSize(ceil(size.width * detail).toInt() + 1, ceil(size.height * detail).toInt() + 1)
        with(scope) {
            small.record(pixels) { draw(this) }
            clipRect { drawLayer(small) }
        }
    }

    public fun release() {
        layer?.let { owner?.releaseGraphicsLayer(it) }
        layer = null
        owner = null
        enlargedFor = 1f
    }
}

/**
 * How much of the width and height to compute for a soft picture of [pixels] pixels. Up to the size of
 * a card all of it, and never less than half.
 */
internal fun softDetail(pixels: Float): Float = sqrt(SOFT_PIXELS / max(pixels, 1f)).coerceIn(0.5f, 1f)

/** A card as wide as the screen, on a phone with three pixels per dp. */
private const val SOFT_PIXELS = 700_000f

/**
 * Runs an element's own pixels through a shader that declares `uniform shader content;`.
 *
 * Call [release] when the node detaches.
 */
@OptIn(ExperimentalGlintApi::class)
@InternalGlintApi
public class ContentShaderPainter(
    private val source: ShaderSource,
) {
    private val program by lazy(LazyThreadSafetyMode.NONE) { RuntimeShaderProgram(source) }
    private var layer: GraphicsLayer? = null
    private var owner: GraphicsContext? = null

    public val uniforms: ShaderUniforms by lazy(LazyThreadSafetyMode.NONE) {
        ShaderUniforms(program, source.uniformNames)
    }

    /**
     * Draws the content through the shader. The layer is [bleed] pixels larger on every side, so
     * the shader may move pixels that far outside the element. Beyond that they are cut off.
     */
    public fun draw(
        scope: ContentDrawScope,
        context: GraphicsContext,
        bleed: Float = 0f,
    ): Unit = draw(scope, context, bleed) { scope.drawContent() }

    /** The same for any [picture]. Its `0, 0` is the top left corner of the element. */
    public fun draw(
        scope: DrawScope,
        context: GraphicsContext,
        bleed: Float,
        picture: DrawScope.() -> Unit,
    ) {
        val target =
            layer ?: context.createGraphicsLayer().also {
                layer = it
                owner = context
            }
        with(scope) {
            val layerSize = IntSize(ceil(size.width + 2f * bleed).toInt(), ceil(size.height + 2f * bleed).toInt())
            target.record(layerSize) {
                translate(bleed, bleed, picture)
            }
            target.renderEffect = program.contentEffect(ContentName)
            translate(-bleed, -bleed) {
                // Without this, a shader that moves pixels can paint them anywhere on the page.
                clipRect(right = layerSize.width.toFloat(), bottom = layerSize.height.toFloat()) { drawLayer(target) }
            }
        }
    }

    public fun release() {
        layer?.let { owner?.releaseGraphicsLayer(it) }
        layer = null
        owner = null
    }

    private companion object {
        const val ContentName = "content"
    }
}
