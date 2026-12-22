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

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderPainter
import dev.glint.compose.shader.ShaderSource
import dev.glint.compose.shader.ShaderSupport
import kotlin.time.Duration

/**
 * Northern lights behind this element: tall curtains of light that sway slowly. Made for a hero, an
 * onboarding page or a paywall.
 *
 * ```
 * Column(Modifier.fillMaxSize().aurora()) {
 *     Text("Sleep better tonight")
 * }
 * ```
 *
 * It draws behind the content and never outside the element. For rounded corners, put
 * `Modifier.clip` before it.
 *
 * Turning [enabled] off fades the light away and leaves the background, so text on top of it stays
 * readable.
 *
 * | Device | What is drawn |
 * |---|---|
 * | iOS, Android 13+ | One shader: folded curtains with single rays, and a little grain |
 * | Android 12 and older | The same curtains, built from soft gradients and without the fine rays |
 *
 * Under reduced motion the curtains stand still.
 */
@ExperimentalGlintApi
public fun Modifier.aurora(spec: AuroraSpec = AuroraDefaults.Spec, enabled: Boolean = true): Modifier =
    this then AuroraElement(spec, enabled)

/** Ready-made skies. Change one with `copy`, for example `AuroraDefaults.Arctic.copy(intensity = 0.6f)`. */
public object AuroraDefaults {
    /** Green, blue and violet in front of the night. */
    public val Spec: AuroraSpec = AuroraSpec()

    /** Gold, coral and violet, like the last light of a warm evening. */
    public val Sunset: AuroraSpec =
        AuroraSpec(
            colors = listOf(Color(0xFFFFD27A), Color(0xFFFF7A59), Color(0xFFF0438A), Color(0xFF7A3CFF)),
            background = Color(0xFF120818),
        )

    /** Pale ice at the edge and deep blue above it. */
    public val Arctic: AuroraSpec =
        AuroraSpec(
            colors = listOf(Color(0xFFA6EEFF), Color(0xFF4FD2FF), Color(0xFF3E8BFF), Color(0xFF5A3FE6)),
            background = Color(0xFF050B16),
        )

    /** Soft pastel light in front of white, for apps with a light theme. */
    public val Daylight: AuroraSpec =
        AuroraSpec(
            colors = listOf(Color(0xFF38E0B0), Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFFE879F9)),
            background = Color.White,
        )
}

private class AuroraElement(
    private val spec: AuroraSpec,
    private val enabled: Boolean,
) : ModifierNodeElement<AuroraNode>() {
    override fun create() = AuroraNode(spec, enabled)

    override fun update(node: AuroraNode) = node.update(spec, enabled)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AuroraElement) return false
        return spec == other.spec && enabled == other.enabled
    }

    override fun hashCode(): Int = 31 * spec.hashCode() + enabled.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "aurora"
        properties["spec"] = spec
        properties["enabled"] = enabled
    }
}

@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
private class AuroraNode(
    private var spec: AuroraSpec,
    enabled: Boolean,
) : FadingEffectNode(enabled, stillPhase = 0.25f) {
    private val curtains = Curtains()
    private val painter = ShaderPainter(AuroraShader)
    private val beams = AuroraBeams()
    private var palette = spec.colors.toOklab(AuroraSpec.MaxColors)
    private var sky = spec.background.convert(ColorSpaces.Srgb)

    override val period: Duration get() = spec.period

    fun update(newSpec: AuroraSpec, newEnabled: Boolean) {
        val old = spec
        spec = newSpec
        if (newSpec.colors != old.colors) palette = newSpec.colors.toOklab(AuroraSpec.MaxColors)
        sky = newSpec.background.convert(ColorSpaces.Srgb)
        onUpdated(newEnabled, periodChanged = newSpec.period != old.period)
    }

    override fun ContentDrawScope.draw() {
        val strength = spec.intensity * light
        if (strength > 0f && !size.isEmpty()) {
            curtains.shape(phase, spec.softness)
            mirroredInRtl {
                if (currentValueOf(LocalShaderSupport) == ShaderSupport.Full) {
                    drawWithShader(strength)
                } else {
                    drawRect(sky)
                    beams.draw(this, curtains, spec.colors, strength)
                }
            }
        } else {
            drawRect(sky)
        }
        drawContent()
    }

    private fun DrawScope.drawWithShader(strength: Float) {
        with(painter.uniforms) {
            set("phase", phase)
            set("palette", palette)
            set("colorCount", spec.colors.size.toFloat())
            set("sky", sky)
            set("intensity", strength)
            set("blur", 0.45f + 1.95f * spec.softness)
            set("path", curtains.path)
            set("rays", curtains.rays)
            set("haze", curtains.haze)
        }
        painter.drawSoft(this, requireGraphicsContext())
    }

    override fun onDetach() {
        painter.release()
        super.onDetach()
    }
}

/**
 * Adds up the light of every piece of curtain above, below or beside the pixel. Each piece knows its
 * own height and rays. Pieces seen edge-on are narrow, so the same light lands on fewer pixels and
 * the fold shines.
 */
@OptIn(ExperimentalGlintApi::class)
internal val AuroraShader =
    ShaderSource(
        """
        $SHADER_COLORS
        uniform float2 size;
        uniform float phase;
        uniform float4 palette[5];
        uniform float colorCount;
        uniform float4 sky;
        uniform float intensity;
        uniform float blur;
        uniform float4 path[49];
        uniform float4 rays[49];
        uniform float4 haze[8];

        float4 pick(float t) {
            float at = clamp(t, 0.0, 1.0) * (colorCount - 1.0);
            float4 sum = float4(0.0);
            for (int i = 0; i < 5; i++) {
                sum += palette[i] * max(0.0, 1.0 - abs(at - float(i)));
            }
            return sum;
        }

        half4 main(float2 xy) {
            float2 p = xy / size;
            // Rays lean towards a point high above, as they do in the sky.
            p.x = 0.5 + (p.x - 0.5) * (1.0 + 0.24 * (0.75 - p.y));

            float2 sum = float2(0.0);
            float4 before = path[0];
            float4 last = path[0];
            float4 next = path[1];
            float4 lastRays = rays[0];
            float4 nextRays = rays[1];
            for (int i = 2; i < 49; i++) {
                float4 after = path[i];
                float w = (0.006 + 0.012 * max(last.z, next.z)) * blur;
                // A negative brightness starts a new curtain, so nothing connects these two points.
                if (next.w >= 0.0 && p.x > min(last.x, next.x) - w && p.x < max(last.x, next.x) + w) {
                    float dx = next.x - last.x;
                    dx += dx < 0.0 ? -0.0005 : 0.0005;
                    float2 off = p.x - float2(last.x, next.x);
                    float2 side = smoothstep(-w, w, off);
                    // The part of this piece whose light reaches the pixel.
                    float2 ends = clamp((off.x + float2(-w, w)) / dx, 0.0, 1.0);
                    float k = 0.5 * (ends.x + ends.y);
                    // A curve through the points. Straight lines would show their corners.
                    float2 a = last.w < 0.0 ? last.yz : before.yz;
                    float2 d = after.w < 0.0 ? next.yz : after.yz;
                    float2 here = last.yz + 0.5 * k * (next.yz - a
                        + k * (2.0 * a - 5.0 * last.yz + 4.0 * next.yz - d
                        + k * (3.0 * (last.yz - next.yz) + d - a)));
                    float4 near = clamp(1.0 - abs(4.0 * k - float4(0.0, 1.0, 2.0, 3.0)), 0.0, 1.0);
                    near = near * near * (3.0 - 2.0 * near);
                    float ray = dot(near, lastRays) + smoothstep(3.0, 4.0, 4.0 * k) * nextRays.x;
                    float above = here.x - p.y;
                    float steep = 0.5 * abs(ends.y - ends.x) * abs(next.y - last.y);
                    float v = above / (here.y * (0.40 + 0.95 * ray));
                    float up = exp(-2.2 * max(v, 0.0)) * (1.0 - smoothstep(0.9, 1.9, v));
                    float on = smoothstep(-0.010 - steep, 0.030 * here.y + 0.010 + steep, above);
                    float light = up * on * (0.30 + 1.1 * ray) * (side.x - side.y) / dx * mix(max(last.w, 0.0), next.w, k);
                    sum += float2(light, light * clamp(v, 0.0, 1.2));
                }
                before = last;
                last = next;
                next = after;
                lastRays = nextRays;
                nextRays = rays[i];
            }

            float glow = 0.0;
            for (int i = 0; i < 8; i++) {
                float2 d = (p - haze[i].xy) * float2(4.6, p.y < haze[i].y ? 2.6 : 6.0);
                glow += haze[i].z * exp(-dot(d, d));
            }
            glow *= 0.045;

            float light = sum.x + glow;
            float at = (sum.y + 0.35 * glow) / max(light, 0.0001);
            light *= intensity;
            float4 lab = pick(at * 1.15 + 0.14 * sin(6.2831853 * phase + p.x * 4.0));
            float a = (1.0 - exp(-2.8 * light)) * lab.w;
            float3 rgb = toRgb(lab.xyz);
            // White-hot folds look right in a dark sky only. On a light page they would be holes.
            float dark = sky.a * (1.0 - dot(sky.rgb, float3(0.3, 0.6, 0.1)));
            rgb = mix(rgb, float3(1.0), 0.45 * dark * smoothstep(0.7, 2.4, light));

            float alpha = sky.a * (1.0 - a) + a;
            float3 color = sky.rgb * sky.a * (1.0 - a) + rgb * a;
            float grain = (hash(xy) - 0.5) * 0.02;
            color = clamp(color + grain * alpha, 0.0, alpha);
            return half4(half3(color), half(alpha));
        }
        """,
    )
