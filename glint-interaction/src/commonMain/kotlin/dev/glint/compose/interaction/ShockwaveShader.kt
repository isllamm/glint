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
package dev.glint.compose.interaction

import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.shader.ShaderSource

/**
 * Rings on water, seen from above. Each wave is a raised ring with smaller ones behind it. Where the
 * surface leans, it shows the picture from a little further along, and catches or loses light.
 */
@OptIn(ExperimentalGlintApi::class)
internal val ShockwaveShader =
    ShaderSource(
        """
        uniform shader content;
        uniform float2 size;
        // Center x and y, how far the front has come, and how strong it still is (0 is no wave).
        uniform float4 waves[4];
        uniform float strength;
        uniform float width;
        uniform float chromatic;

        // How the surface leans, from how far the crest has already passed, measured in widths.
        // Up in front of the crest, down behind it, then a few ripples that die out.
        float lean(float u) {
            float front = -sin(6.2831853 * clamp(u, -0.5, 0.0));
            float behind = max(u, 0.0);
            return front - 1.15 * exp(-2.3 * behind) * sin(5.8 * behind);
        }

        half4 main(float2 p) {
            float2 bend = float2(0.0);
            float light = 0.0;
            float rim = 0.0;
            for (int i = 0; i < 4; i++) {
                float2 away = p - waves[i].xy;
                float r = length(away);
                float u = (waves[i].z - r) / width;
                // In the very middle every direction meets, so nothing may lean there.
                float grip = smoothstep(0.0, width * 0.4, r);
                float s = lean(u) * waves[i].w * grip;
                float2 outward = away / max(r, 0.001);
                bend -= outward * s;
                // The lamp stands to the top left.
                light += s * dot(outward, float2(-0.6, -0.8));
                float line = (u + 0.34) * 9.0;
                rim += waves[i].w * grip * exp(-line * line);
            }
            bend *= strength;

            float2 last = size - 0.5;
            float split = 0.32 * chromatic;
            half4 middle = content.eval(clamp(p + bend, float2(0.5), last));
            half4 red = content.eval(clamp(p + bend * (1.0 + split), float2(0.5), last));
            half4 blue = content.eval(clamp(p + bend * (1.0 - split), float2(0.5), last));

            // Next to a round corner one of the three may miss the element. Its color then comes from the
            // middle one, because a missing color would draw a dark line along the edge.
            float alpha = middle.a;
            float3 color = float3(red.r + middle.r * (1.0 - red.a), middle.g, blue.b + middle.b * (1.0 - blue.a));
            color = min(color, float3(alpha));
            color *= 1.0 + 0.45 * clamp(light, -1.0, 0.0);
            color += (alpha - color) * clamp(0.3 * max(light, 0.0) + 0.3 * rim, 0.0, 1.0);
            return half4(half3(color), half(alpha));
        }
        """,
    )
