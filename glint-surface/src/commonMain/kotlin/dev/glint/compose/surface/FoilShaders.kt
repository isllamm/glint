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

// One shader per pattern, so a phone only compiles the one that is on screen.

@OptIn(ExperimentalGlintApi::class)
internal fun foilShader(pattern: FoilPattern): ShaderSource =
    when (pattern) {
        FoilPattern.Rainbow -> RainbowFoil
        FoilPattern.Glitter -> GlitterFoil
        FoilPattern.Prism -> PrismFoil
    }

/**
 * Real foil is a grating: grooves so fine that each color of light leaves at its own angle. So the
 * color here comes from how far the light has to travel, not from a painted rainbow.
 */
private const val GRATING =
    """
        uniform shader content;
        uniform float2 size;
        uniform float2 light;
        uniform float awake;
        uniform float unit;
        uniform float intensity;
        uniform float glare;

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

        float3 bump(float3 x, float3 low) {
            return clamp(1.0 - x * x - low, 0.0, 1.0);
        }

        // Violet at 0, red at 1, black outside: the colors white light splits into.
        float3 spectrum(float x) {
            return bump(float3(3.5459, 2.9323, 2.4159) * (x - float3(0.6955, 0.4923, 0.2770)), float3(0.0231, 0.1523, 0.5261))
                + bump(float3(3.9031, 3.2118, 3.9659) * (x - float3(0.1175, 0.8676, 0.6608)), float3(0.8490, 0.8845, 0.7395));
        }

        // A grating shows a color where the path of the light is a whole number of its wavelengths.
        // At the mirror angle itself every color comes back at once, which is white.
        float3 diffraction(float path) {
            float3 sum = float3(0.85 * exp(-path * path * 14.0));
            for (int n = 1; n <= 4; n++) {
                float order = float(n);
                sum += spectrum((path / order - 0.40) / 0.30) * (1.15 - 0.15 * order);
            }
            return sum;
        }

        float luminance(float3 c) { return dot(c, float3(0.299, 0.587, 0.114)); }
    """

/**
 * Lays the foil under the picture. The picture works like clear ink on a mirror: it filters the
 * light that comes back, so dark ink stays dark and light ink takes on the color of the foil.
 */
private const val CARD =
    """
        half4 main(float2 xy) {
            float4 art = content.eval(xy);
            if (art.a <= 0.0) { return half4(0.0); }
            float3 c = art.rgb / art.a;

            // The slope of the picture's own brightness, so the foil looks pressed into the drawing.
            float e = 1.2 * unit;
            float l = luminance(c);
            float lx = luminance(content.eval(xy + float2(e, 0.0)).rgb);
            float ly = luminance(content.eval(xy + float2(0.0, e)).rgb);
            float2 slope = float2(lx, ly) - l * art.a;

            float shorter = min(size.x, size.y);
            float2 here = (xy - 0.5 * size) / shorter;
            float2 spot = light * 0.5 * size / shorter;
            float2 p = (xy - 0.5 * size) / unit;

            float2 h = (spot - here) * 1.25 + light * 0.35;
            float relief = l * 0.20 + clamp(dot(slope, float2(0.86, 0.51)), -0.35, 0.35) * 0.35;
            float3 f = pattern(p, h, relief);

            float d = length(here - spot);
            float near = exp(-d * d * 1.7);
            float power = intensity * mix(0.62, 1.0, awake) * (0.45 + 0.55 * near);

            // Transparent ink on a mirror: paint filters the light that comes back, black still shows a faint coat.
            float3 lit = c * (1.0 - 0.21 * power) + c * f * (1.45 * power) + f * power * 0.13;
            float shade = 1.0 + glare * awake * (0.20 * near - 0.11);
            lit *= shade;
            float shine = glare * mix(0.12, 0.34, awake) * exp(-d * d * 9.0);
            lit += shine * (0.25 + 0.75 * l);

            // Roll off instead of clipping, so highlights keep their color. Only as far as there is foil.
            float peak = max(lit.r, max(lit.g, lit.b));
            float over = max(peak - 0.80, 0.0);
            float soft = 0.80 + 0.20 * (1.0 - exp(-over / 0.20));
            float3 rolled = mix(lit * soft / max(peak, 0.001), float3(soft), 0.45 * (1.0 - exp(-over * 0.9)));
            lit = mix(lit, rolled, step(0.80, peak) * clamp(3.0 * (power + shine), 0.0, 1.0));

            lit += (hash1(xy) - 0.5) * 0.012;
            lit = clamp(lit, 0.0, 1.0);
            return half4(half3(lit * art.a), half(art.a));
        }
    """

@OptIn(ExperimentalGlintApi::class)
private val RainbowFoil =
    ShaderSource(
        GRATING +
            """
            // p: position in dp from the center. h: how far a mirror here would have to lean to catch the light.
            float3 pattern(float2 p, float2 h, float relief) {
                float2 across = float2(0.8192, 0.5736);
                float along = dot(p, across);
                float beam = along / 17.0;
                float id = floor(beam);
                float part = fract(beam);
                float a = hash1(float2(id, 3.0));
                float b = hash1(float2(id + 1.0, 3.0));
                float smoothBeam = mix(a, b, part * part * (3.0 - 2.0 * part));
                float straight = abs(dot(h, across));
                float path = mix(straight, length(h), 0.45) * 1.30 + (smoothBeam - 0.5) * 0.30 + relief;
                float line = 0.92 + 0.08 * sin(along * 2.1);
                return diffraction(path) * (0.62 + 0.60 * smoothBeam) * line;
            }
            """ +
            CARD,
    )

@OptIn(ExperimentalGlintApi::class)
private val GlitterFoil =
    ShaderSource(
        GRATING +
            """
            float3 flakes(float2 p, float2 h, float cell, float seed) {
                float2 at = p / cell;
                float2 id = floor(at) + seed;
                float2 r = hash2(id);
                float2 q = hash2(id + 41.7);
                float2 away = abs(fract(at) - 0.5 - (r - 0.5) * 0.25);
                float body = 1.0 - smoothstep(0.30, 0.46, max(away.x, away.y) + 0.12 * q.x);
                float2 lean = (float2(r.x + q.x, r.y + q.y) - 1.0) * 1.7;
                float2 miss = lean - h;
                float flash = exp(-dot(miss, miss) * 14.0);
                float3 tint = diffraction(0.42 + fract(q.y + 0.45 * dot(h, float2(0.7, 0.7))) * 0.95);
                return body * (tint * (0.26 * q.x * r.y + 2.6 * flash) + float3(1.4 * flash * flash));
            }

            float3 pattern(float2 p, float2 h, float relief) {
                float path = mix(abs(dot(h, float2(0.8, 0.6))), length(h), 0.5) * 1.15 + relief;
                float3 base = diffraction(path) * 0.42;
                float2 p1 = float2(p.x * 0.9397 - p.y * 0.3420, p.x * 0.3420 + p.y * 0.9397);
                float2 p2 = float2(p.x * 0.5736 - p.y * 0.8192, p.x * 0.8192 + p.y * 0.5736);
                return base + flakes(p1, h, 2.3, 0.0) + 0.8 * flakes(p2, h, 1.5, 311.0);
            }
            """ +
            CARD,
    )

@OptIn(ExperimentalGlintApi::class)
private val PrismFoil =
    ShaderSource(
        GRATING +
            """
            // Creases that run straight through the card. Each one bends the foil a little, so the pieces between
            // them are flat mirrors that lean differently from their neighbours.
            float4 crease(float2 p, float2 normal, float gap, float seed) {
                float t = dot(p, normal) / gap + 20.0;
                float id = floor(t);
                float at = 0.5 + (hash1(float2(id, seed)) - 0.5) * 0.8;
                float past = t - id - at;
                float side = id + step(0.0, past);
                float bend = hash1(float2(side, seed + 13.0)) - 0.5;
                return float4(normal * bend, abs(past) * gap, side);
            }

            float3 pattern(float2 p, float2 h, float relief) {
                float4 a = crease(p, float2(0.9903, 0.1392), 44.0, 1.0);
                float4 b = crease(p, float2(0.5299, 0.8480), 39.0, 2.0);
                float4 c = crease(p, float2(-0.4384, 0.8988), 47.0, 3.0);
                float4 d = crease(p, float2(-0.8829, 0.4695), 52.0, 4.0);
                float2 lean = (a.xy + b.xy + c.xy + d.xy) * 1.15;
                float2 id = float2(a.w + 7.0 * b.w, c.w + 11.0 * d.w);
                float2 r = hash2(id);
                float2 miss = h - lean;
                float turn = r.x * 6.2832;
                float path = 0.38 + 0.75 * abs(dot(miss, float2(cos(turn), sin(turn)))) + 0.55 * r.y + relief;
                float facing = exp(-dot(miss, miss) * 2.2);
                float3 face = diffraction(path) * (0.35 + 1.15 * facing);
                float glint = 1.0 - smoothstep(0.0, 0.8, min(min(a.z, b.z), min(c.z, d.z)));
                return face + glint * (0.06 + 0.45 * facing);
            }
            """ +
            CARD,
    )
