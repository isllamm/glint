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

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.AnimatedEffectNode
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.phaseOf
import dev.glint.compose.core.requireNotNegative
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

/**
 * Fills the background with your own shader.
 *
 * Declare any of these uniforms and Glint fills them in for you:
 *  - `float2 size`: the element's size in pixels
 *  - `float phase`: goes from 0 to 1 once per [period], then starts again
 *  - `float time`: the same thing in seconds
 *
 * A shader that uses neither `phase` nor `time` is drawn once and asks for no frames.
 *
 * ```
 * Box(Modifier.fillMaxSize().shaderBackground(Stripes, fallback = SolidColor(Color.Black)))
 * ```
 *
 * @param fallback drawn on Android 12 and older, where shaders do not exist. Pick something that
 *   looks finished: about 1 in 5 Android phones will show it.
 * @param period one full loop.
 * @param uniforms sets your own inputs. Runs while drawing, so reading state here never recomposes.
 */
@ExperimentalGlintApi
public fun Modifier.shaderBackground(
    source: ShaderSource,
    fallback: Brush,
    period: Duration = DefaultPeriod,
    enabled: Boolean = true,
    uniforms: ShaderUniforms.() -> Unit = NoUniforms,
): Modifier {
    @OptIn(InternalGlintApi::class)
    requireValidPeriod(period)
    return this then ShaderElement(source, fallback, 0.dp, period, enabled, uniforms)
}

/**
 * Runs this element, with everything inside it, through your own shader.
 *
 * The shader must declare `uniform shader content;` and reads the element's pixels with
 * `content.eval(xy)`. `size`, `phase` and `time` work as in [shaderBackground].
 *
 * On Android 12 and older the element is drawn unchanged.
 *
 * @param bleed how far outside the element the shader may draw. `size` includes it on every side.
 */
@ExperimentalGlintApi
public fun Modifier.shaderEffect(
    source: ShaderSource,
    bleed: Dp = 0.dp,
    period: Duration = DefaultPeriod,
    enabled: Boolean = true,
    uniforms: ShaderUniforms.() -> Unit = NoUniforms,
): Modifier {
    require("content" in source.uniformNames) {
        "source must declare \"uniform shader content;\", its uniforms are ${source.uniformNames}"
    }
    @OptIn(InternalGlintApi::class)
    requireNotNegative(bleed, "bleed")
    @OptIn(InternalGlintApi::class)
    requireValidPeriod(period)
    return this then ShaderElement(source, null, bleed, period, enabled, uniforms)
}

private val DefaultPeriod = 10.seconds
private val NoUniforms: ShaderUniforms.() -> Unit = {}

/** [fallback] is null for [shaderEffect], which filters the content instead of drawing behind it. */
private class ShaderElement(
    private val source: ShaderSource,
    private val fallback: Brush?,
    private val bleed: Dp,
    private val period: Duration,
    private val enabled: Boolean,
    private val uniforms: ShaderUniforms.() -> Unit,
) : ModifierNodeElement<ShaderNode>() {
    override fun create() = ShaderNode(source, fallback, bleed, period, enabled, uniforms)

    override fun update(node: ShaderNode) = node.update(source, fallback, bleed, period, enabled, uniforms)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShaderElement) return false
        return source == other.source &&
            fallback == other.fallback &&
            bleed == other.bleed &&
            period == other.period &&
            enabled == other.enabled &&
            uniforms === other.uniforms
    }

    override fun hashCode(): Int {
        var result = source.hashCode()
        result = 31 * result + fallback.hashCode()
        result = 31 * result + bleed.hashCode()
        result = 31 * result + period.hashCode()
        result = 31 * result + enabled.hashCode()
        result = 31 * result + uniforms.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = if (fallback != null) "shaderBackground" else "shaderEffect"
        properties["period"] = period.toString()
        properties["enabled"] = enabled
    }
}

@OptIn(InternalGlintApi::class)
private class ShaderNode(
    private var source: ShaderSource,
    private var fallback: Brush?,
    private var bleed: Dp,
    private var period: Duration,
    private var enabled: Boolean,
    private var uniforms: ShaderUniforms.() -> Unit,
) : AnimatedEffectNode(),
    DrawModifierNode {
    private var phase = 0f
    private var background = ShaderPainter(source)
    private var filter = ContentShaderPainter(source)

    private val shadersRun: Boolean get() = currentValueOf(LocalShaderSupport) == ShaderSupport.Full

    override val effectEnabled: Boolean
        get() = enabled && shadersRun && ("phase" in source.uniformNames || "time" in source.uniformNames)

    override fun onFrame(frameTimeNanos: Long) {
        phase = phaseOf(frameTimeNanos, period)
        invalidateDraw()
    }

    override fun onStaticState() {
        phase = 0f
        invalidateDraw()
    }

    override fun onDetach() {
        super.onDetach()
        filter.release()
    }

    fun update(
        newSource: ShaderSource,
        newFallback: Brush?,
        newBleed: Dp,
        newPeriod: Duration,
        newEnabled: Boolean,
        newUniforms: ShaderUniforms.() -> Unit,
    ) {
        val needsRestart = newSource != source || newPeriod != period || newEnabled != enabled
        if (newSource != source) {
            filter.release()
            background = ShaderPainter(newSource)
            filter = ContentShaderPainter(newSource)
        }
        source = newSource
        fallback = newFallback
        bleed = newBleed
        period = newPeriod
        enabled = newEnabled
        uniforms = newUniforms
        if (needsRestart) restart() else invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        if (size.width <= 0f || size.height <= 0f) return drawContent()
        val brush = fallback
        if (brush != null) {
            if (shadersRun) {
                fill(background.uniforms, size.width, size.height)
                background.draw(this)
            } else {
                drawRect(brush)
            }
            drawContent()
        } else if (shadersRun && enabled) {
            val extra = bleed.toPx()
            fill(filter.uniforms, size.width + 2f * extra, size.height + 2f * extra)
            filter.draw(this, requireGraphicsContext(), extra)
        } else {
            drawContent()
        }
    }

    private fun fill(
        target: ShaderUniforms,
        width: Float,
        height: Float,
    ) {
        if (target.declares("size")) target.set("size", width, height)
        if (target.declares("phase")) target["phase"] = phase
        if (target.declares("time")) target["time"] = phase * period.toDouble(DurationUnit.SECONDS).toFloat()
        target.uniforms()
    }
}
