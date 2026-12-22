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

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.LayoutDirection
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.prefersReducedMotion
import dev.glint.compose.shader.ContentShaderPainter
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderSource
import dev.glint.compose.shader.ShaderSupport
import kotlin.math.ceil

/**
 * Lets this element fall apart into fine dust that drifts away. For deleting something, so people see
 * what is gone.
 *
 * ```
 * val gone by animateFloatAsState(
 *     targetValue = if (message.deleted) 1f else 0f,
 *     animationSpec = DisintegrateDefaults.Timing,
 *     finishedListener = { if (it == 1f) messages.remove(message) },
 * )
 * MessageBubble(message, Modifier.disintegrate { gone })
 * ```
 *
 * The dust carries the colors of the element and starts on the side the wind blows to. The element
 * keeps its place in the layout, and can still be tapped, until you remove it.
 *
 * **It draws outside the element**, up to [DisintegrateSpec.spread] on every side, so do not put
 * `Modifier.clip` before it. Rows of a list are drawn from top to bottom: dust that drifts up passes
 * in front of the rows above, and dust that drifts down passes behind the rows below.
 *
 * | Device | What is drawn |
 * |---|---|
 * | iOS, Android 13+ | One shader that moves every grain on its own path |
 * | Android 12 and older | The element dissolves along a soft edge, and larger grains in its colors leave from there |
 *
 * Under reduced motion the element fades out and nothing moves.
 *
 * @param progress 0 is the untouched element, which costs nothing, and 1 draws nothing at all. Read
 *   while drawing, so animating it does not recompose anything.
 */
@ExperimentalGlintApi
public fun Modifier.disintegrate(spec: DisintegrateSpec = DisintegrateDefaults.Spec, progress: () -> Float): Modifier =
    this then DisintegrateElement(spec, progress)

private class DisintegrateElement(
    private val spec: DisintegrateSpec,
    private val progress: () -> Float,
) : ModifierNodeElement<DisintegrateNode>() {
    override fun create() = DisintegrateNode(spec, progress)

    override fun update(node: DisintegrateNode) {
        node.spec = spec
        node.progress = progress
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DisintegrateElement) return false
        return spec == other.spec && progress == other.progress
    }

    override fun hashCode(): Int = 31 * spec.hashCode() + progress.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "disintegrate"
        properties["spec"] = spec
    }
}

@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
private class DisintegrateNode(
    var spec: DisintegrateSpec,
    var progress: () -> Float,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private val dust = DustPlan()
    private val fading = Paint()
    private var painter: ContentShaderPainter? = null
    private var dots: DotDust? = null

    override fun onDetach() = cleanUp()

    /** An element that is whole, or gone, keeps no copy of itself. */
    private fun cleanUp() {
        painter?.release()
        painter = null
        dots?.release()
        dots = null
    }

    override fun ContentDrawScope.draw() {
        val now = progress()
        when {
            now >= 1f -> {
                cleanUp()
            }

            // Written this way round so that NaN shows the element instead of hiding it.
            !(now > 0f) || size.isEmpty() -> {
                cleanUp()
                drawContent()
            }

            prefersReducedMotion() -> {
                fade(1f - now)
            }

            else -> {
                dust.update(size, spec, this, mirrored = layoutDirection == LayoutDirection.Rtl)
                if (currentValueOf(LocalShaderSupport) == ShaderSupport.Full) drawWithShader(now) else drawDots(now)
            }
        }
    }

    private fun ContentDrawScope.fade(alpha: Float) {
        val room = spec.spread.toPx()
        fading.alpha = alpha
        drawContext.canvas.saveLayer(Rect(-room, -room, size.width + room, size.height + room), fading)
        drawContent()
        drawContext.canvas.restore()
    }

    private fun ContentDrawScope.drawWithShader(now: Float) {
        val shader = painter ?: ContentShaderPainter(DustShader).also { painter = it }
        // Whole pixels, or the part that is still untouched would turn a little blurry.
        val bleed = ceil(spec.spread.toPx())
        with(shader.uniforms) {
            set("size", size.width + 2f * bleed, size.height + 2f * bleed)
            set("grain", dust.grain)
            set("spread", dust.spread)
            set("turn", dust.turn)
            set("wind", dust.windX, dust.windY)
            set("reach", dust.reach)
            set("life", dust.life)
            set("stagger", dust.stagger)
            set("seed", dust.offset)
            set("layers", dust.layers)
            set("progress", now)
        }
        shader.draw(this, requireGraphicsContext(), bleed)
    }

    private fun ContentDrawScope.drawDots(now: Float) {
        val drawing =
            dots ?: DotDust(requireGraphicsContext(), coroutineScope) { invalidateDraw() }.also { dots = it }
        with(drawing) { draw(dust, now) }
    }
}

/**
 * Works backwards: which grain has landed on this pixel by now?
 *
 * The element is cut into grains, and every grain belongs to one of 14 layers. A layer moves as one
 * piece, so the question has an exact answer: go back along the path of the layer, and see whether
 * the grain found there belongs to it. Untouched parts return early and stay sharp.
 */
@OptIn(ExperimentalGlintApi::class)
internal val DustShader =
    ShaderSource(
        """
        uniform shader content;
        uniform float2 size;
        uniform float grain;
        uniform float spread;
        uniform float turn;
        uniform float2 wind;
        uniform float reach;
        uniform float life;
        uniform float stagger;
        uniform float seed;
        uniform float4 layers[14];
        uniform float progress;

        float hash1(float2 p) {
            float3 q = fract(p.xyx * 0.1031);
            q += dot(q, q.yzx + 33.33);
            return fract((q.x + q.y) * q.z);
        }

        float2 hash2(float2 p) {
            float3 q = fract(p.xyx * float3(0.1031, 0.1030, 0.0973));
            q += dot(q, q.yzx + 33.33);
            return fract((q.xx + q.yz) * q.zy);
        }

        half4 main(float2 xy) {
            // The side the wind blows to starts first. Two slow waves keep that front from being a line.
            float along = dot(xy - 0.5 * size, wind) / reach;
            float2 q = xy / grain;
            float wave = 0.05 * sin(q.y * 0.19 + seed) + 0.04 * sin(q.x * 0.13 - q.y * 0.11 + seed * 1.7);
            float now = (progress - stagger * (0.82 * (0.5 - along) + 0.09 + wave)) / life;
            if (now <= 0.0) { return half4(content.eval(xy)); }

            float2 swirl = turn * float2(
                sin(xy.y / spread * 3.1 + xy.x / spread * 1.1 + seed),
                cos(xy.x / spread * 2.9 - xy.y / spread * 1.5 + seed)
            );
            float4 sum = float4(0.0);
            for (int i = 0; i < 14; i++) {
                float4 layer = layers[i];
                // A grain found here started further back, so later. That makes its age the solution
                // of a quadratic equation: age + layer.z * (0.3 * age + 0.7 * age * age) = since.
                float since = now - layer.w;
                float b = 1.0 + 0.3 * layer.z;
                float age = 0.0;
                if (since > 0.0) { age = 2.0 * since / (b + sqrt(b * b + 2.8 * layer.z * since)); }
                if (age < 1.0) {
                    float2 from = xy - layer.xy * age * (0.3 + 0.7 * age) - swirl * age * age;
                    // The grid of grains is turned, so it never lines up with text or edges.
                    float2 g = float2(from.x * 0.8480 - from.y * 0.5299, from.x * 0.5299 + from.y * 0.8480) / grain;
                    float2 id = floor(g);
                    float2 h = hash2(id + seed * 7.0);
                    if (floor(h.x * 14.0) == float(i)) {
                        float lived = clamp(age * mix(1.0, 1.35, h.y * h.y), 0.0, 1.0);
                        // Covers its whole cell at first, so nothing changes in the moment it starts.
                        float r = grain * (mix(0.80, 0.20, lived) + 0.4 * (1.0 - smoothstep(0.0, 0.06, age)));
                        float body = 1.0 - smoothstep(r - 0.7, r + 0.7, length(g - id - 0.5) * grain);
                        float alpha = body * (1.0 - smoothstep(0.55, 1.0, lived));
                        if (alpha > 0.0) {
                            float4 c = content.eval(from);
                            float shade = 1.0 + (hash1(id + 3.0) - 0.5) * 0.5 * smoothstep(0.0, 0.3, age);
                            c.rgb = min(c.rgb * shade, float3(c.a));
                            sum += c * alpha * (1.0 - sum.a);
                        }
                    }
                }
            }
            return half4(sum);
        }
        """,
    )
