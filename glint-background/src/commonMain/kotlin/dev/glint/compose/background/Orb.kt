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

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import dev.glint.compose.core.EffectFrames
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.prefersReducedMotion
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderPainter
import dev.glint.compose.shader.ShaderSource
import dev.glint.compose.shader.ShaderSupport
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.time.Duration

/**
 * The voice of an assistant: a glass ball of light that breathes while it waits and comes alive when
 * someone speaks.
 *
 * ```
 * Box(Modifier.size(200.dp).orb(level = { recorder.level }))
 * ```
 *
 * [level] is how loud the voice is, from 0 to 1. Pass the raw value of a microphone or a player: the
 * orb smooths it, and values outside the range or NaN do no harm. It is read while drawing, so
 * nothing recomposes when it changes. The louder it is, the more the ball ripples, the light inside
 * swirls and the halo grows.
 *
 * The ball and its halo fit into the smaller side of the element, and nothing is drawn outside. The
 * ball itself takes about 60 percent of that side. The content is drawn on top.
 *
 * Turning [enabled] off lets the orb shrink and fade away.
 *
 * | Device | What is drawn |
 * |---|---|
 * | iOS, Android 13+ | One shader: glass with moving light inside, a highlight, a rim and a halo |
 * | Android 12 and older | The same ball from soft gradients. It does not ripple, it only stretches |
 *
 * Under reduced motion the orb stands still, but its brightness still follows [level], because that
 * tells people they are being heard.
 */
@ExperimentalGlintApi
public fun Modifier.orb(
    level: () -> Float = { 0f },
    spec: OrbSpec = OrbDefaults.Spec,
    enabled: Boolean = true,
): Modifier = this then OrbElement(level, spec, enabled)

/** Ready-made orbs. Change one with `copy`, for example `OrbDefaults.Mint.copy(glow = 0.4f)`. */
public object OrbDefaults {
    /** Blue, violet, pink and cyan. */
    public val Spec: OrbSpec = OrbSpec()

    /** Orange, rose and gold, like glowing coal. */
    public val Ember: OrbSpec =
        OrbSpec(colors = listOf(Color(0xFFFF7A45), Color(0xFFFF4F8B), Color(0xFFFFC15C), Color(0xFFB14BFF)))

    /** Teal, blue and fresh green. */
    public val Mint: OrbSpec =
        OrbSpec(colors = listOf(Color(0xFF12B5A6), Color(0xFF3B82F6), Color(0xFF7CF7C5), Color(0xFF22D3EE)))

    /** Clear glass with cool white light, for apps that already have a strong color. */
    public val Silver: OrbSpec =
        OrbSpec(colors = listOf(Color(0xFF8E9BB8), Color(0xFFDCE6FF), Color(0xFF6F7FA8), Color(0xFFFFFFFF)))
}

private class OrbElement(
    private val level: () -> Float,
    private val spec: OrbSpec,
    private val enabled: Boolean,
) : ModifierNodeElement<OrbNode>() {
    override fun create() = OrbNode(level, spec, enabled)

    override fun update(node: OrbNode) = node.update(level, spec, enabled)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OrbElement) return false
        return level === other.level && spec == other.spec && enabled == other.enabled
    }

    override fun hashCode(): Int {
        var result = level.hashCode()
        result = 31 * result + spec.hashCode()
        result = 31 * result + enabled.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "orb"
        properties["level"] = level
        properties["spec"] = spec
        properties["enabled"] = enabled
    }
}

@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
private class OrbNode(
    private var level: () -> Float,
    private var spec: OrbSpec,
    enabled: Boolean,
) : FadingEffectNode(enabled, stillPhase = 0.12f) {
    private val painter = ShaderPainter(OrbShader)
    private val fallback = OrbGradients()
    private var palette = spec.colors.toOklab(OrbSpec.MaxColors)

    private val voice = VoiceLevel()

    /** What [level] said when the orb was last drawn. */
    private var heard = 0f
    private var settling: Job? = null

    override val period: Duration get() = spec.period

    override fun onStep(seconds: Float) = voice.follow(heard, seconds)

    fun update(
        newLevel: () -> Float,
        newSpec: OrbSpec,
        newEnabled: Boolean,
    ) {
        val old = spec
        level = newLevel
        spec = newSpec
        if (newSpec.colors != old.colors) palette = newSpec.colors.toOklab(OrbSpec.MaxColors)
        onUpdated(newEnabled, periodChanged = newSpec.period != old.period)
    }

    override fun ContentDrawScope.draw() {
        val strength = light
        if (strength > 0f && !size.isEmpty()) {
            heard = level()
            val calm = prefersReducedMotion()
            if (calm) settle()
            // The voice changes the light and the shape. Only the shape counts as motion.
            val stir = if (calm) 0f else voice.value
            scale(0.86f + 0.14f * strength) {
                if (currentValueOf(LocalShaderSupport) == ShaderSupport.Full) {
                    drawWithShader(stir, strength)
                } else {
                    fallback.draw(this, spec, phase, voice.value, stir, strength)
                }
            }
        }
        drawContent()
    }

    /** Follows the voice without the loop, and asks for frames only until the brightness is right. */
    private fun settle() {
        if (voice.isAt(heard) || settling?.isActive == true) return
        settling =
            coroutineScope.launch {
                var last = 0L
                while (!looping && !voice.isAt(heard)) {
                    withFrameNanos { now ->
                        if (last != 0L) voice.follow(heard, (now - last) / 1e9f)
                        last = now
                    }
                    invalidateDraw()
                    EffectFrames.tell()
                }
            }
    }

    private fun DrawScope.drawWithShader(stir: Float, strength: Float) {
        with(painter.uniforms) {
            set("size", size)
            set("phase", phase)
            set("level", voice.value)
            set("stir", stir)
            set("glow", spec.glow)
            set("palette", palette)
            set("colorCount", spec.colors.size.toFloat())
        }
        painter.draw(this, alpha = strength)
    }
}

/**
 * A ball lit from inside. Four veils of light cross in deep glass, a voice twists and brightens
 * them, and the rim, the highlight and the halo are laid on top.
 */
@OptIn(ExperimentalGlintApi::class)
internal val OrbShader =
    ShaderSource(
        """
        $SHADER_COLORS
        uniform float2 size;
        uniform float phase;
        uniform float level;
        uniform float stir;
        uniform float glow;
        uniform float4 palette[4];
        uniform float colorCount;

        const float TAU = 6.2831853;

        // The colors in a ring, so there is no first and no last one.
        float4 wheel(float t) {
            float at = fract(t) * colorCount;
            float4 sum = float4(0.0);
            for (int i = 0; i < 4; i++) {
                float gap = abs(at - float(i));
                gap = min(gap, colorCount - gap);
                float w = clamp(1.0 - gap, 0.0, 1.0);
                sum += palette[i] * w * w * (3.0 - 2.0 * w) * step(float(i) + 0.5, colorCount);
            }
            return sum;
        }

        half4 main(float2 xy) {
            float t = TAU * phase;
            float unit = 0.5 * min(size.x, size.y);
            float2 p = (xy - 0.5 * size) / unit;
            float r = length(p);
            // The tiny number keeps the exact center away from atan(0, 0), which has no answer.
            float turn = atan(p.y, p.x + 0.00001);

            // The outline wobbles like a drop of water.
            float wave = 0.50 * sin(2.0 * turn + t + 0.6)
                + 0.32 * sin(3.0 * turn - 2.0 * t)
                + 0.18 * sin(5.0 * turn + 3.0 * t + 1.0);
            float edge = 0.60 + 0.010 * sin(t) + 0.05 * stir + (0.002 + 0.017 * stir) * wave;
            float d = r / edge;
            float inside = min(d, 0.9999);
            float z = sqrt(1.0 - inside * inside);

            // The ball magnifies its middle, as glass does.
            float2 q = p / edge * (1.30 - 0.50 * z);
            float middle = dot(q, q);

            float4 deep = wheel(0.16 * q.y - 0.12 * q.x + 0.12 * sin(t));
            float3 light = toLinear(float3(0.27 + 0.08 * z - 0.14 * q.y + 0.05 * level, 0.90 * deep.yz));

            // A loud voice winds the light up. The rim turns further than the middle.
            float twist = 1.5 * stir * middle;
            for (int i = 0; i < 4; i++) {
                float k = float(i);
                float way = mod(k, 2.0) < 0.5 ? 1.0 : -1.0;
                float turned = k * 0.92 + way * t + twist;
                float2 u = float2(
                    q.x * cos(turned) + q.y * sin(turned),
                    q.y * cos(turned) - q.x * sin(turned));
                float bend = (0.22 + 0.14 * stir) * sin(2.4 * u.x + way * t + k * 1.7)
                    + (0.04 + 0.11 * stir) * sin(4.6 * u.x - way * 2.0 * t + k * 2.9);
                float v = (u.y - bend) / (0.24 + 0.05 * sin(t + k * 2.0));
                // Sharp on one side and fading on the other, like cloth seen against the light.
                float veil = v > 0.0 ? exp(-v * (2.2 + 1.2 * level)) : exp(-v * v * 9.0);
                veil *= (1.0 - smoothstep(0.25, 1.15, abs(u.x))) * (0.35 + 0.65 * z);
                float4 tint = wheel((k + 0.5) / 4.0 + 0.08 * sin(t + k));
                light += toLinear(tint.xyz) * veil * (0.80 + 0.90 * level);
            }

            // The voice lights the ball from its middle: first the colors, then nearly white.
            light *= 1.0 + 1.5 * level * exp(-middle * 3.5);
            float3 core = toLinear(float3(0.92, 0.55 * wheel(0.12 * q.x + 0.5 + 0.10 * sin(t)).yz));
            light += core * (0.06 + 1.7 * level * level) * exp(-middle * (22.0 - 9.0 * level));

            float fresnel = pow(1.0 - z, 2.6);
            float up = -p.y / edge;
            float3 rimColor = toLinear(float3(0.88, 0.85 * wheel(turn / TAU - phase).yz));
            light += rimColor * fresnel * (0.55 + 0.35 * up + 0.5 * level);
            // Light that enters at the top gathers near the bottom of the glass.
            float gather = smoothstep(0.45, 0.93, d) * smoothstep(0.1, 0.95, -up) * (1.0 - smoothstep(0.90, 1.0, d));
            light += rimColor * gather * 0.6;
            float crescent = smoothstep(0.66, 0.90, d) * (1.0 - smoothstep(0.90, 0.97, d));
            crescent *= smoothstep(0.40, 1.0, up / max(d, 0.001));
            float2 spot = (p / edge - float2(0.0, -0.62)) * float2(1.5, 3.2);
            light += float3(1.15 * crescent + 0.22 * exp(-dot(spot, spot) * 2.2));

            // Brighter light keeps its color for as long as it can, and only then turns white.
            float peak = max(max(light.r, light.g), max(light.b, 0.0001));
            float3 body = light * (1.0 - exp(-1.5 * peak)) / peak;
            body = mix(body, float3(1.0), 0.85 * (1.0 - exp(-0.22 * max(peak - 0.9, 0.0))));
            body = pow(clamp(body, 0.0, 1.0), float3(1.0 / 2.2));

            float px = 1.0 / unit;
            float solid = 1.0 - smoothstep(edge - px, edge + px, r);
            // The halo reaches exactly zero at the edge of the element.
            float far = clamp((r - edge) / (1.0 - edge), 0.0, 1.0);
            float halo = exp(-far * (5.2 - 2.4 * level)) * (1.0 - smoothstep(0.55, 1.0, far));
            halo *= glow * (0.42 + 0.50 * level) * (0.9 + 0.1 * sin(t));
            float4 haloLab = wheel(turn / TAU + phase);
            float3 haloColor = toRgb(float3(mix(haloLab.x, 0.75, 0.4), haloLab.yz));

            float grain = (hash(xy) - 0.5) * 0.015;
            float a = solid + (1.0 - solid) * halo;
            float3 color = body * solid + haloColor * (1.0 - solid) * halo;
            a = clamp(a + grain * step(0.004, a) * (1.0 - solid), 0.0, 1.0);
            color = clamp(color + grain * step(0.004, a), 0.0, a);
            return half4(half3(color), half(a));
        }
        """,
    )
