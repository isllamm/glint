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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.AnimatedEffectNode
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.phaseOf
import dev.glint.compose.core.prefersReducedMotion
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

/**
 * Light that passes through the letters themselves: "Thinking…" in every good AI app.
 *
 * ```
 * Text("Thinking…", Modifier.textShine(enabled = isThinking))
 * ```
 *
 * Give the text its normal, full color. The effect dims it a little and the light brings the full
 * color back, so the same call works for white text on black and for black text on white. Only the
 * letters change, never the space around them. Icons and emoji inside the element shine too.
 *
 * Put it on an element that is as wide as its text. On a wider one the light spends time crossing
 * empty space.
 *
 * Turning [enabled] on or off fades, so nothing jumps. The light moves from right to left in
 * right-to-left layouts.
 *
 * It needs no shader, so every Android version and iOS draw the same thing. Under reduced motion
 * the light rests in the middle of the text.
 */
@ExperimentalGlintApi
public fun Modifier.textShine(spec: TextShineSpec = TextShineDefaults.Spec, enabled: Boolean = true): Modifier =
    this then TextShineElement(spec, enabled)

/** Shared instances, so a call that passes nothing never builds a new spec. */
public object TextShineDefaults {
    /** A calm light in the color of the text, for text that says something is being worked on. */
    public val Spec: TextShineSpec = TextShineSpec()

    /** A warm light that comes by now and then, for a title or a price that should feel precious. */
    public val Gold: TextShineSpec =
        TextShineSpec(
            color = Color(0xFFFFD27A),
            width = 0.6f,
            period = 1800.milliseconds,
            pause = 1200.milliseconds,
            restingAlpha = 0.75f,
        )
}

private class TextShineElement(
    private val spec: TextShineSpec,
    private val enabled: Boolean,
) : ModifierNodeElement<TextShineNode>() {
    override fun create() = TextShineNode(spec, enabled)

    override fun update(node: TextShineNode) = node.update(spec, enabled)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TextShineElement) return false
        return spec == other.spec && enabled == other.enabled
    }

    override fun hashCode(): Int = 31 * spec.hashCode() + enabled.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "textShine"
        properties["spec"] = spec
        properties["enabled"] = enabled
    }
}

@OptIn(InternalGlintApi::class)
private class TextShineNode(
    private var spec: TextShineSpec,
    private var enabled: Boolean,
) : AnimatedEffectNode(),
    DrawModifierNode {
    /** Where the light is on its way, from 0 to 1. It is outside the element at both ends. */
    private var progress = Middle

    /** Zero when off, one when on, and in between while fading. */
    private val strength = Animatable(if (enabled) 1f else 0f)
    private var fading = false
    private val band = LightBand()

    // Keeps running while the light fades out, then stops asking for frames.
    override val effectEnabled: Boolean get() = enabled || fading

    override fun onFrame(frameTimeNanos: Long) {
        progress = shineProgress(phaseOf(frameTimeNanos, spec.period + spec.pause), spec)
        invalidateDraw()
    }

    override fun onStaticState() {
        progress = Middle
        invalidateDraw()
    }

    override fun onAttach() {
        super.onAttach()
        // A fade that was cut short by leaving the screen would otherwise stay half-way.
        fading = false
        coroutineScope.launch { strength.snapTo(if (enabled) 1f else 0f) }
    }

    fun update(newSpec: TextShineSpec, newEnabled: Boolean) {
        val toggled = newEnabled != enabled
        val needsRestart = toggled || newSpec.period != spec.period || newSpec.pause != spec.pause
        spec = newSpec
        enabled = newEnabled
        if (toggled) {
            fading = true
            coroutineScope.launch {
                val target = if (newEnabled) 1f else 0f
                if (prefersReducedMotion()) {
                    strength.snapTo(target)
                } else {
                    // Starting a new fade cancels this one here, so only the last one goes on.
                    strength.animateTo(target, tween(durationMillis = 350))
                }
                fading = false
                restart()
            }
        }
        if (needsRestart) restart() else invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        val now = strength.value
        if (now <= 0f || size.width <= 0f || size.height <= 0f) {
            drawContent()
            return
        }
        band.resize(size.width, size.height, maxOverhang = MaxOverhang.toPx(), spec)
        val canvas = drawContext.canvas
        // On a layer of its own, so the light can tell letters from the background.
        canvas.saveLayer(band.layer, band.layerPaint)
        drawContent()
        band.draw(canvas, progress, now, rtl = layoutDirection == LayoutDirection.Rtl)
        canvas.restore()
    }

    private companion object {
        const val Middle = 0.5f

        /** Enough for the largest headings, and little enough to keep the layer of a long text small. */
        val MaxOverhang = 32.dp
    }
}

/**
 * Two gradients that are built once and then only moved: one takes strength away from the letters
 * outside the light, the other adds the color inside it.
 */
private class LightBand {
    val layerPaint = Paint()
    var layer = Rect.Zero
        private set

    private val shade = Paint().apply { blendMode = BlendMode.DstOut }
    private val tint = Paint().apply { blendMode = BlendMode.SrcAtop }
    private var width = 0f
    private var height = 0f
    private var spec: TextShineSpec? = null

    fun resize(
        newWidth: Float,
        newHeight: Float,
        maxOverhang: Float,
        newSpec: TextShineSpec,
    ) {
        if (newWidth == width && newHeight == height && newSpec == spec) return
        width = newWidth
        height = newHeight
        spec = newSpec
        // Deep and tall letters, common in Arabic, can hang out of the text's own box.
        val overhang = min(height / 2f, maxOverhang)
        layer = Rect(-overhang, -overhang, width + overhang, height + overhang)
        val from = Offset(-newSpec.width * width / 2f, 0f)
        val to = Offset(-from.x, 0f)
        val stops = List(Steps + 1) { it / Steps.toFloat() }
        shade.shader =
            LinearGradientShader(
                from = from,
                to = to,
                colors = stops.map { Color.Black.copy(alpha = (1f - newSpec.restingAlpha) * (1f - glow(it))) },
                colorStops = stops,
            )
        if (newSpec.color.isSpecified) {
            tint.shader =
                LinearGradientShader(
                    from = from,
                    to = to,
                    colors = stops.map { newSpec.color.copy(alpha = newSpec.color.alpha * glow(it)) },
                    colorStops = stops,
                )
        }
    }

    fun draw(
        canvas: Canvas,
        progress: Float,
        strength: Float,
        rtl: Boolean,
    ) {
        val look = spec ?: return
        val angle = if (rtl) -look.angle else look.angle
        val x = shineOffset(progress, width, height, look, rtl)
        // Moving the canvas instead of the gradients keeps this free of allocations. The area is
        // far larger than the element, but the layer already limits what is really painted.
        val far = 2f * (width + height) * (1f + look.width)
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.rotate(angle)
        canvas.translate(x, 0f)
        shade.alpha = strength
        canvas.drawRect(-far, -far, far, far, shade)
        if (look.color.isSpecified) {
            tint.alpha = strength
            canvas.drawRect(-far, -far, far, far, tint)
        }
        canvas.restore()
    }

    private companion object {
        /** Enough steps for a curve that shows no corners in a gradient of straight pieces. */
        const val Steps = 16
    }
}

/** Brightness across the light, from 0 at both edges ([at] 0 and 1) to 1 in the middle. */
internal fun glow(at: Float): Float = 0.5f - 0.5f * cos(2f * PI.toFloat() * at)

/**
 * How far the light has come at [phase] of one full cycle, which is the pass and then the pause.
 * It speeds up a little and slows down again, because constant speed looks mechanical.
 */
internal fun shineProgress(phase: Float, spec: TextShineSpec): Float {
    val pass = (spec.period / (spec.period + spec.pause)).toFloat()
    val along = (phase / pass).coerceAtMost(1f)
    val eased = along * along * (3f - 2f * along)
    return along + (eased - along) * 0.5f
}

/** Center of the light, measured from the center of the element along the way it moves. */
internal fun shineOffset(
    progress: Float,
    width: Float,
    height: Float,
    spec: TextShineSpec,
    rtl: Boolean,
): Float {
    val radians = spec.angle * PI.toFloat() / 180f
    val halfElement = (width * abs(cos(radians)) + height * abs(sin(radians))) / 2f
    val halfLight = spec.width * width / 2f
    val offset = (2f * progress - 1f) * (halfElement + halfLight)
    return if (rtl) -offset else offset
}
