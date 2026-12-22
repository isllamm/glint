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

import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.shader.ShaderSource

/**
 * The edge of the glass is curved like the edge of a drop, the middle is flat. A curved surface bends
 * light towards the middle, so near the edge you see what lies further in, squeezed together.
 *
 * `content` is the blurred picture behind the glass, `pad` pixels larger than the glass on every side.
 */
@OptIn(ExperimentalGlintApi::class)
internal val GlassShader =
    ShaderSource(
        """
        uniform shader content;
        uniform float2 size;
        uniform float pad;
        uniform float4 corners;
        uniform float rim;
        uniform float bend;
        uniform float fringe;
        uniform float zoom;
        uniform float shine;
        uniform float hair;
        uniform float4 tint;

        const float2 LIGHT = float2(-0.5145, -0.8575);

        float cornerAt(float2 p) {
            float right = step(0.0, p.x);
            float bottom = step(0.0, p.y);
            return mix(mix(corners.x, corners.y, right), mix(corners.w, corners.z, right), bottom);
        }

        float edge(float2 p, float2 halfSize, float r) {
            float2 q = abs(p) - halfSize + r;
            return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;
        }

        float2 outwards(float2 p, float2 halfSize, float r) {
            float2 q = abs(p) - halfSize + r;
            float2 way = max(q, float2(0.0));
            float2 side = q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
            float reach = length(way);
            return sign(p) * (reach > 0.001 ? way / reach : side);
        }

        half4 main(float2 xy) {
            float2 halfSize = size * 0.5;
            float2 p = xy - pad - halfSize;
            float r = cornerAt(p);
            float d = edge(p, halfSize, r);
            if (d >= 0.5) return half4(0.0);

            float least = min(halfSize.x, halfSize.y);
            float width = min(rim, least);
            float into = clamp(-d / max(width, 0.001), 0.0, 1.0);
            float slope = 1.0 - sqrt(max(1.0 - (1.0 - into) * (1.0 - into), 0.0));

            // Sharp corners would fold the picture along a line, so for the direction they are rounder.
            float2 way = outwards(p, halfSize, clamp(width, r, least));
            float2 pull = -way * bend * slope;
            float2 at = pad + halfSize + p / zoom;

            // Red bends least and blue most. Seven steps in between, so that a letter gets a soft fringe and
            // not three copies of itself.
            float3 color = float3(0.0);
            float3 weights = float3(0.0);
            float solid = 0.0;
            for (int i = 0; i < 7; i++) {
                float hue = float(i) / 6.0;
                float4 seen = float4(content.eval(at + pull * (1.0 + fringe * (hue - 0.5))));
                float3 weight = clamp(float3(1.0 - 2.0 * hue, 1.0 - abs(2.0 * hue - 1.0), 2.0 * hue - 1.0), 0.0, 1.0);
                weight += 0.12;
                color += seen.rgb * weight;
                weights += weight;
                solid += seen.a / 7.0;
            }
            color /= weights;

            float grey = dot(color, float3(0.2126, 0.7152, 0.0722));
            color = max(mix(float3(grey), color, 1.15), float3(0.0));
            color = mix(color, tint.rgb, tint.a);

            float facing = dot(way, LIGHT);
            float glint = facing * facing * (facing > 0.0 ? 1.0 : 0.55);
            float line = 1.0 - smoothstep(0.5, 1.2, abs(d + hair * 0.6) / hair);
            float body = slope * slope;
            // Where the edge does not face the light it gets darker, or white glass on white would vanish.
            color *= 1.0 - shine * (1.0 - glint) * (0.16 * body + 0.12 * line);
            color += shine * (line * (0.18 + 0.82 * glint) + body * 0.3 * glint);

            float cover = clamp(0.5 - d, 0.0, 1.0);
            solid = max(max(solid, tint.a), line * shine);
            return half4(half3(clamp(color, 0.0, solid) * cover), half(cover * solid));
        }
        """,
    )
