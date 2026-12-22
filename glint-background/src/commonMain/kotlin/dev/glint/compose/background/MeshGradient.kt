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
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderPainter
import dev.glint.compose.shader.ShaderSource
import dev.glint.compose.shader.ShaderSupport
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.time.Duration

/**
 * A few colors that flow into each other like silk, behind this element. Made for a card, a music
 * player or the top of a page.
 *
 * ```
 * Box(
 *     Modifier
 *         .clip(RoundedCornerShape(24.dp))
 *         .meshGradient(MeshGradientDefaults.Ocean),
 * ) { ... }
 * ```
 *
 * It fills the element and never draws outside it. For rounded corners, put `Modifier.clip` before it.
 *
 * Turning [enabled] off fades it to a flat area in the first color, so content on top stays readable.
 *
 * | Device | What is drawn |
 * |---|---|
 * | iOS, Android 13+ | One shader: folded cloth with light and shade along the folds |
 * | Android 12 and older | Large soft lights that drift over the first color, with drawn folds |
 *
 * Under reduced motion the cloth lies still.
 */
@ExperimentalGlintApi
public fun Modifier.meshGradient(
    spec: MeshGradientSpec = MeshGradientDefaults.Spec,
    enabled: Boolean = true,
): Modifier = this then MeshGradientElement(spec, enabled)

/** Ready-made looks. Change one with `copy`, for example `MeshGradientDefaults.Ocean.copy(warp = 0.3f)`. */
public object MeshGradientDefaults {
    /** Indigo, pink, amber and cyan. Loud on purpose. */
    public val Spec: MeshGradientSpec = MeshGradientSpec()

    /** Warm skin and coral tones. Dark text reads well on it. */
    public val Peach: MeshGradientSpec =
        MeshGradientSpec(
            colors =
                listOf(
                    Color(0xFFFFD9B8),
                    Color(0xFFFF9E80),
                    Color(0xFFFF7FA0),
                    Color(0xFFFFE9D2),
                    Color(0xFFFFB88C),
                ),
        )

    /** Deep blue water with light coming through. */
    public val Ocean: MeshGradientSpec =
        MeshGradientSpec(
            colors =
                listOf(
                    Color(0xFF0A2A6B),
                    Color(0xFF0FA3B1),
                    Color(0xFF1C6DD0),
                    Color(0xFF7CF2D3),
                    Color(0xFF083358),
                ),
        )

    /** Mother-of-pearl: white with a hint of lilac, sky and rose. For light pages. */
    public val Pearl: MeshGradientSpec =
        MeshGradientSpec(
            colors =
                listOf(
                    Color(0xFFEDE7FF),
                    Color(0xFFDDF3FF),
                    Color(0xFFFFE8F1),
                    Color(0xFFFFFFFF),
                    Color(0xFFD9DEFF),
                ),
        )
}

private class MeshGradientElement(
    private val spec: MeshGradientSpec,
    private val enabled: Boolean,
) : ModifierNodeElement<MeshGradientNode>() {
    override fun create() = MeshGradientNode(spec, enabled)

    override fun update(node: MeshGradientNode) = node.update(spec, enabled)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MeshGradientElement) return false
        return spec == other.spec && enabled == other.enabled
    }

    override fun hashCode(): Int = 31 * spec.hashCode() + enabled.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "meshGradient"
        properties["spec"] = spec
        properties["enabled"] = enabled
    }
}

@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
private class MeshGradientNode(
    private var spec: MeshGradientSpec,
    enabled: Boolean,
) : FadingEffectNode(enabled, stillPhase = 0.08f) {
    private val painter = ShaderPainter(MeshGradientShader)
    private val fallback = MeshGradientLights()
    private var palette = spec.colors.toOklab(MeshGradientSpec.MaxColors)
    private val places = FloatArray(MeshGradientSpec.MaxColors * 2)
    private val spots = FloatArray(MeshGradientSpec.MaxColors * 2)

    override val period: Duration get() = spec.period

    fun update(newSpec: MeshGradientSpec, newEnabled: Boolean) {
        val old = spec
        spec = newSpec
        if (newSpec.colors != old.colors) palette = newSpec.colors.toOklab(MeshGradientSpec.MaxColors)
        onUpdated(newEnabled, periodChanged = newSpec.period != old.period)
    }

    override fun ContentDrawScope.draw() {
        val strength = light
        if (strength > 0f && !size.isEmpty()) {
            placeColors(phase, places)
            mirroredInRtl {
                if (currentValueOf(LocalShaderSupport) == ShaderSupport.Full) {
                    drawWithShader(strength)
                } else {
                    fallback.draw(this, spec, places, phase, strength)
                }
            }
        } else {
            drawRect(spec.colors.first())
        }
        drawContent()
    }

    private fun DrawScope.drawWithShader(strength: Float) {
        // The shader measures in one unit for both directions, or folds would stretch with the element.
        val unit = sqrt(size.width * size.height)
        for (i in 0 until MeshGradientSpec.MaxColors) {
            spots[i * 2] = places[i * 2] * size.width / unit
            spots[i * 2 + 1] = places[i * 2 + 1] * size.height / unit
        }
        with(painter.uniforms) {
            set("size", size)
            set("phase", phase)
            set("palette", palette)
            set("spots", spots)
            set("colorCount", spec.colors.size.toFloat())
            set("warp", spec.warp)
            set("grain", spec.grain)
            set("strength", strength)
        }
        painter.draw(this)
    }
}

/**
 * Where each color has its center: x and y, measured from the middle of the element, where 0.5 is
 * its edge. They circle at the same speed but in different directions, so they never line up.
 */
internal fun placeColors(phase: Float, out: FloatArray) {
    val t = TAU * phase
    for (i in 0 until out.size / 2) {
        val turn = if (i % 2 == 0) -t else t
        out[i * 2] = 0.55f * (Homes[i * 2] + 0.28f * sin(t + 2.4f * i))
        out[i * 2 + 1] = 0.55f * (Homes[i * 2 + 1] + 0.28f * cos(turn + 1.7f * i))
    }
}

/** The corners first and then the middle, so the first few colors are always far apart. */
private val Homes =
    floatArrayOf(-0.62f, -0.55f, 0.60f, 0.50f, 0.62f, -0.55f, -0.58f, 0.58f, 0.02f, -0.02f, 0.0f, 0.9f)

/**
 * Folds the plane a few times, colors it by the nearest centers, and lights it as if the folds were
 * cloth. Without that light it would only be a blur.
 */
@OptIn(ExperimentalGlintApi::class)
internal val MeshGradientShader =
    ShaderSource(
        """
        $SHADER_COLORS
        uniform float2 size;
        uniform float phase;
        uniform float4 palette[6];
        uniform float2 spots[6];
        uniform float colorCount;
        uniform float warp;
        uniform float grain;
        uniform float strength;

        // Where this pixel sits on the cloth once it is folded.
        float2 fold(float2 p) {
            float t = 6.2831853 * phase;
            float2 q = p * 1.6;
            float pull = 0.62 * warp;
            for (int i = 1; i < 5; i++) {
                float k = float(i);
                q.x += pull / k * cos(k * 2.1 * q.y + t + k * 1.3);
                q.y += pull / k * cos(k * 1.7 * q.x - t + k * 2.1);
            }
            return q;
        }

        half4 main(float2 xy) {
            float unit = sqrt(size.x * size.y);
            float2 p = (xy - 0.5 * size) / unit;
            float2 q = fold(p);
            float e = 0.003;
            float s = q.x + q.y;
            float2 qx = fold(p + float2(e, 0.0));
            float2 qy = fold(p + float2(0.0, e));
            float2 along = float2(qx.x + qx.y - s, qy.x + qy.y - s) / e;
            // Tightly pinched folds would turn into hairlines that flicker, so they lose their relief.
            float calm = 1.0 / (1.0 + dot(along, along) / 90.0);
            float2 slope = 0.8 * cos(s) * along * calm;

            float2 at = mix(p, q * 0.44, 0.55);
            float4 lab = float4(0.0);
            float total = 0.0;
            float chroma = 0.0;
            for (int i = 0; i < 6; i++) {
                float2 d = at - spots[i];
                float weight = exp(-6.0 * dot(d, d)) * step(float(i) + 0.5, colorCount) + 0.000001;
                lab += palette[i] * weight;
                chroma += length(palette[i].yz) * weight;
                total += weight;
            }
            lab /= total;
            chroma /= total;
            // Opposite colors cancel to grey half-way. Give some of the color back.
            lab.yz *= mix(1.0, min(chroma / max(length(lab.yz), 0.001), 2.0), 0.6);

            // A surface that leans towards the light is brighter.
            float3 n = normalize(float3(-slope * 0.17 * warp, 1.0));
            float3 l = normalize(float3(-0.45, -0.75, 0.75));
            float diffuse = dot(n, l) - l.z;
            float shine = pow(max(dot(n, normalize(l + float3(0.0, 0.0, 1.0))), 0.0), 40.0);
            shine = max(shine - 0.03, 0.0) * warp;
            // Shadows keep their color, highlights gain some. Changing only the lightness would grey both.
            lab.x += diffuse * (0.05 + 0.26 * lab.x) + 0.10 * shine;
            lab.yz *= 1.0 + diffuse * (diffuse > 0.0 ? 0.5 : 0.1) - 0.25 * shine;

            // Switched off, only the first color is left.
            lab = mix(palette[0], lab, strength);
            float noise = hash(xy) + hash(xy + 71.7) - 1.0;
            float3 rgb = toRgb(lab.xyz) + noise * (0.006 + 0.09 * grain) * strength;
            float a = clamp(lab.w, 0.0, 1.0);
            return half4(half3(clamp(rgb, 0.0, 1.0) * a), half(a));
        }
        """,
    )
