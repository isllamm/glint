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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SweepGradientShader
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.AnimatedEffectNode
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.phaseOf
import dev.glint.compose.core.prefersReducedMotion
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderPainter
import dev.glint.compose.shader.ShaderSource
import dev.glint.compose.shader.ShaderSupport
import kotlinx.coroutines.launch

/**
 * Light that travels around the edge of this element: the look people now read as "AI is
 * working here".
 *
 * ```
 * TextField(
 *     ...,
 *     modifier = Modifier.glowBorder(RoundedCornerShape(28.dp), enabled = isThinking),
 * )
 * ```
 *
 * Turning [enabled] on or off fades the light, so it never pops in or out.
 *
 * **It draws outside the element**, the way `Modifier.shadow` does: up to [GlowSpec.radius] on
 * every side. Leave that much space, and do not put `Modifier.clip` before it.
 *
 * | Device | What is drawn |
 * |---|---|
 * | iOS, Android 13+ | One shader, with light that swells and thins as it travels |
 * | Android 12 and older, or a shape that is not a rounded rectangle | Soft layered strokes in the same colors |
 *
 * Under reduced motion the light stays on and stands still.
 */
@ExperimentalGlintApi
public fun Modifier.glowBorder(
    shape: Shape = RoundedCornerShape(16.dp),
    spec: GlowSpec = GlowDefaults.Spec,
    enabled: Boolean = true,
): Modifier = this then GlowBorderElement(shape, spec, enabled)

/** Shared instances, so a call that passes nothing never builds a new spec. */
public object GlowDefaults {
    public val Spec: GlowSpec = GlowSpec()
}

private class GlowBorderElement(
    private val shape: Shape,
    private val spec: GlowSpec,
    private val enabled: Boolean,
) : ModifierNodeElement<GlowBorderNode>() {
    override fun create() = GlowBorderNode(shape, spec, enabled)

    override fun update(node: GlowBorderNode) = node.update(shape, spec, enabled)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GlowBorderElement) return false
        return shape == other.shape && spec == other.spec && enabled == other.enabled
    }

    override fun hashCode(): Int {
        var result = shape.hashCode()
        result = 31 * result + spec.hashCode()
        result = 31 * result + enabled.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "glowBorder"
        properties["shape"] = shape
        properties["spec"] = spec
        properties["enabled"] = enabled
    }
}

@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
private class GlowBorderNode(
    private var shape: Shape,
    private var spec: GlowSpec,
    private var enabled: Boolean,
) : AnimatedEffectNode(),
    DrawModifierNode {
    private var phase = 0f

    /** Zero when off, one when on, and in between while fading. */
    private val light = Animatable(if (enabled) 1f else 0f)
    private var fading = false
    private val painter = ShaderPainter(GlowShader)
    private val colors = FloatArray(GlowSpec.MaxColors * 4)
    private val strokes = StrokeGlow()

    // Keeps running while the light fades out, then stops asking for frames.
    override val effectEnabled: Boolean get() = enabled || fading

    override fun onFrame(frameTimeNanos: Long) {
        phase = phaseOf(frameTimeNanos, spec.period)
        invalidateDraw()
    }

    override fun onStaticState() {
        phase = 0f
        invalidateDraw()
    }

    override fun onAttach() {
        super.onAttach()
        // A fade that was cut short by leaving the screen would otherwise stay half-way.
        fading = false
        coroutineScope.launch { light.snapTo(if (enabled) 1f else 0f) }
    }

    fun update(
        newShape: Shape,
        newSpec: GlowSpec,
        newEnabled: Boolean,
    ) {
        val toggled = newEnabled != enabled
        val needsRestart = toggled || newSpec.period != spec.period
        shape = newShape
        spec = newSpec
        enabled = newEnabled
        if (toggled) {
            fading = true
            coroutineScope.launch {
                val target = if (newEnabled) 1f else 0f
                if (prefersReducedMotion()) {
                    light.snapTo(target)
                } else {
                    // Starting a new fade cancels this one here, so only the last one goes on.
                    light.animateTo(target, tween(durationMillis = 450))
                }
                fading = false
                restart()
            }
        }
        if (needsRestart) restart() else invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val strength = light.value
        if (strength <= 0f || size.width <= 0f || size.height <= 0f) return

        val outline = shape.createOutline(size, layoutDirection, this)
        val shadersRun = currentValueOf(LocalShaderSupport) == ShaderSupport.Full
        if (shadersRun && outline !is Outline.Generic) {
            drawWithShader(outline, strength)
        } else {
            strokes.draw(this, outline, spec, phase, strength)
        }
    }

    private fun ContentDrawScope.drawWithShader(outline: Outline, strength: Float) {
        val bleed = spec.radius.toPx()
        val count = spec.colors.size
        for (i in 0 until GlowSpec.MaxColors) {
            val color = spec.colors[i % count]
            colors[i * 4] = color.red
            colors[i * 4 + 1] = color.green
            colors[i * 4 + 2] = color.blue
            colors[i * 4 + 3] = color.alpha
        }
        val corners = (outline as? Outline.Rounded)?.roundRect
        with(painter.uniforms) {
            set("size", size.width + 2f * bleed, size.height + 2f * bleed)
            set("bleed", bleed)
            set(
                "corners",
                corners?.topLeftCornerRadius.pixels(),
                corners?.topRightCornerRadius.pixels(),
                corners?.bottomRightCornerRadius.pixels(),
                corners?.bottomLeftCornerRadius.pixels(),
            )
            set("stroke", spec.strokeWidth.toPx())
            set("intensity", spec.intensity)
            set("phase", phase)
            set("colors", colors)
            set("colorCount", count.toFloat())
        }
        painter.draw(this, bleed = bleed, alpha = strength)
    }

    private fun CornerRadius?.pixels(): Float = this?.x ?: 0f
}

/**
 * The same light built from plain strokes, for devices without shaders and for free-form shapes.
 *
 * Each stroke is wider and fainter than the one before it, which reads as blur. Only the color
 * wheel moves, by turning a matrix, so the brush is built once.
 */
private class StrokeGlow {
    private var brush: ShaderBrush? = null
    private var colors: List<Color> = emptyList()
    private var center = Offset.Unspecified
    private val turn = Matrix()

    fun draw(
        scope: ContentDrawScope,
        outline: Outline,
        spec: GlowSpec,
        phase: Float,
        strength: Float,
    ) = with(scope) {
        val wheel = wheel(spec.colors, size.center())
        turn.reset()
        turn.translate(center.x, center.y)
        // Stretch the wheel to the element. A round one on a wide element would change every
        // color in the middle of the long sides and leave the rest flat.
        turn.scale(size.width / size.height, 1f)
        turn.rotateZ(phase * 360f)
        turn.translate(-center.x, -center.y)
        wheel.transform = turn

        val line = spec.strokeWidth.toPx()
        val reach = spec.radius.toPx()
        for (i in Layers downTo 1) {
            val part = i / Layers.toFloat()
            drawOutline(
                outline = outline,
                brush = wheel,
                alpha = strength * spec.intensity * 0.13f * (1.15f - part),
                // Half of a stroke lies outside the edge, so this one ends exactly at `reach`.
                style = Stroke(width = line + part * (2f * reach - line).coerceAtLeast(0f)),
            )
        }
        if (line > 0f) drawOutline(outline, wheel, alpha = strength, style = Stroke(line))
    }

    private fun wheel(wanted: List<Color>, at: Offset): ShaderBrush {
        brush?.let { if (wanted == colors && at == center) return it }
        // The first color again at the end, so the wheel has no seam.
        val loop = wanted + wanted.first()
        return ShaderBrush(SweepGradientShader(at, loop)).also {
            brush = it
            colors = wanted
            center = at
        }
    }

    private fun androidx.compose.ui.geometry.Size.center() = Offset(width / 2f, height / 2f)

    private companion object {
        const val Layers = 10
    }
}

/**
 * Distance to a rounded rectangle gives the line and the falloff. The angle around the center
 * picks the color. Every wave uses a whole number of turns, so the loop has no visible restart.
 */
@OptIn(ExperimentalGlintApi::class)
internal val GlowShader =
    ShaderSource(
        """
        uniform float2 size;
        uniform float bleed;
        uniform float4 corners;
        uniform float stroke;
        uniform float intensity;
        uniform float phase;
        uniform float4 colors[6];
        uniform float colorCount;

        const float TAU = 6.2831853;

        float edge(float2 p, float2 halfSize) {
            float right = step(0.0, p.x);
            float bottom = step(0.0, p.y);
            float r = mix(mix(corners.x, corners.y, right), mix(corners.w, corners.z, right), bottom);
            float2 q = abs(p) - halfSize + r;
            return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;
        }

        float4 wheel(float t) {
            float at = fract(t) * colorCount;
            float4 sum = float4(0.0);
            for (int i = 0; i < 6; i++) {
                float slot = float(i);
                float gap = abs(at - slot);
                gap = min(gap, colorCount - gap);
                sum += colors[i] * max(0.0, 1.0 - gap) * step(slot + 0.5, colorCount);
            }
            return sum;
        }

        half4 main(float2 xy) {
            float2 halfSize = size * 0.5 - bleed;
            float2 p = xy - size * 0.5;
            float d = edge(p, halfSize);

            float turn = atan(p.y / halfSize.y, p.x / halfSize.x) / TAU;
            float4 tint = wheel(turn - phase);

            float swell = 0.62
                + 0.24 * sin(TAU * (2.0 * turn - 2.0 * phase))
                + 0.14 * sin(TAU * (3.0 * turn + phase) + 1.7);

            float reach = max(bleed, 1.0);
            float outside = exp(-max(d, 0.0) / (reach * (0.20 + 0.22 * swell)));
            float inside = exp(min(d, 0.0) / (reach * (0.10 + 0.22 * swell)));
            float soft = (d > 0.0 ? outside : inside * 0.85) * (0.35 + 0.65 * swell) * intensity;
            soft *= 1.0 - smoothstep(0.72, 1.0, d / reach);

            float line = 1.0 - smoothstep(stroke * 0.5 - 0.5, stroke * 0.5 + 0.5, abs(d));
            line *= 0.55 + 0.45 * swell;

            float a = clamp(max(line, soft), 0.0, 1.0) * tint.a;
            float3 color = mix(tint.rgb, float3(1.0), line * 0.35 * swell);
            float grain = fract(sin(dot(xy, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
            a = clamp(a + grain * 0.012 * step(0.004, a), 0.0, 1.0);
            return half4(half3(color * a), half(a));
        }
        """,
    )
