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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The orb without a shader. Everything is measured in parts of the ball, so each gradient is built
 * once and only the canvas is scaled.
 */
internal class OrbGradients {
    private val quietHalo = List(2) { Paint() }
    private val loudHalo = List(2) { Paint() }
    private val glass = Paint()
    private val veils = List(Veils) { Paint().apply { blendMode = BlendMode.Screen } }
    private val core = Paint().apply { blendMode = BlendMode.Screen }
    private val rim = Paint()
    private val highlight = Paint()
    private val bends = FloatArray(VeilPoints)
    private var colors: List<Color> = emptyList()

    /**
     * @param level how bright the voice makes it, from 0 to 1.
     * @param stir how much the voice moves it, from 0 to 1.
     */
    fun draw(
        scope: DrawScope,
        spec: OrbSpec,
        phase: Float,
        level: Float,
        stir: Float,
        strength: Float,
    ) {
        if (spec.colors != colors) mix(spec.colors)
        val t = TAU * phase
        val unit = scope.size.minDimension / 2f
        val radius = 0.60f + 0.010f * sin(t) + 0.05f * stir
        with(scope.drawContext.canvas) {
            save()
            translate(scope.size.width / 2f, scope.size.height / 2f)
            scale(unit, unit)
            for (i in 0..1) {
                // Two lights of different colors circle the ball. The space they need for that is
                // taken from their size, so they still end exactly at the edge of the element.
                val away = 0.2f * (1f - radius)
                val angle = t + 0.8f + i * TAU / 2f
                val at = Offset(away * cos(angle), away * sin(angle))
                val reach = Size(1f - away, 1f - away)
                quietHalo[i].alpha = strength * spec.glow * 0.44f * (1f - level)
                loudHalo[i].alpha = strength * spec.glow * 0.90f * level
                drawSoftLight(quietHalo[i], at, reach)
                drawSoftLight(loudHalo[i], at, reach)
            }
            scale(radius, radius)
            // A circle cannot ripple, but it can stretch a little to and fro, like a drop.
            val stretch = 0.004f + 0.022f * stir
            val axis = 180f * phase
            rotate(axis)
            scale(1f + stretch, 1f - stretch)
            rotate(-axis)

            glass.alpha = strength
            drawCircle(Offset.Zero, 1f, glass)
            for (i in 0 until Veils) drawVeil(i, t, level, stir, strength)
            core.alpha = strength * (0.06f + 0.74f * level * level)
            val coreSize = 0.42f + 0.30f * level
            drawSoftLight(core, Offset.Zero, Size(coreSize, coreSize))
            rim.alpha = strength
            drawCircle(Offset.Zero, 1f, rim)
            highlight.alpha = strength
            drawCircle(Offset.Zero, 1f, highlight)
            restore()
        }
    }

    /** One bent sheet of light through the ball, sharp on one side and fading on the other. */
    private fun Canvas.drawVeil(
        index: Int,
        t: Float,
        level: Float,
        stir: Float,
        strength: Float,
    ) {
        val way = if (index % 2 == 0) 1f else -1f
        val last = VeilPoints - 1
        val step = 2f * VeilReach / last
        for (i in 0..last) {
            val x = -VeilReach + i * step
            bends[i] =
                (0.20f + 0.12f * stir) * sin(2.4f * x + way * t + 1.7f * index) +
                (0.04f + 0.08f * stir) * sin(4.6f * x - way * 2f * t + 2.9f * index)
        }
        save()
        rotate((0.92f * index + way * t + 0.6f * stir) * 360f / TAU)
        for (i in 0..last) {
            val x = -VeilReach + i * step
            val alpha = strength * (1f - smoothStep(0.25f, 0.95f, abs(x))) * (0.32f + 0.22f * level)
            if (alpha < 0.01f) continue
            veils[index].alpha = alpha
            val before = max(i - 1, 0)
            val after = min(i + 1, last)
            val lean = (bends[after] - bends[before]) / ((after - before) * step)
            val at = Offset(x, bends[i])
            drawSoftLight(veils[index], at, Size(0.34f, 0.17f), lean, half = Half.Above)
            drawSoftLight(veils[index], at, Size(0.34f, 0.46f), lean, half = Half.Below)
        }
        restore()
    }

    private fun mix(wanted: List<Color>) {
        colors = wanted
        val second = wanted[1 % wanted.size]
        for (i in 0..1) {
            val color = wanted[(2 * i + 1) % wanted.size].copy(alpha = 1f)
            quietHalo[i].shader = haloShader(color, falloff = 4.6f)
            loudHalo[i].shader = haloShader(color, falloff = 2.4f)
        }
        val deep = wanted.first().copy(alpha = 1f).shade(lightness = 0.36f, chroma = 0.95f)
        val clear = lerp(wanted.first(), second, 0.5f).copy(alpha = 1f).shade(lightness = 0.64f, chroma = 0.95f)
        glass.shader =
            RadialGradientShader(
                center = Offset(0f, -0.30f),
                radius = 1.32f,
                colors = listOf(deep, lerp(deep, clear, 0.3f), clear),
                colorStops = listOf(0.15f, 0.62f, 1f),
            )
        for (i in 0 until Veils) {
            veils[i].shader = softLight(wanted[i % wanted.size].copy(alpha = 1f), falloff = 3f)
        }
        core.shader = softLight(wanted[2 % wanted.size].copy(alpha = 1f).brighter(0.55f), falloff = 3.4f)
        val edge = second.copy(alpha = 1f).brighter(0.5f)
        rim.shader =
            RadialGradientShader(
                center = Offset.Zero,
                radius = 1f,
                colors = RimAlphas.map { edge.copy(alpha = it) },
                colorStops = RimStops,
            )
        // A window of light at the top. It is a ring around a point below the middle, cut by the ball.
        highlight.shader =
            RadialGradientShader(
                center = Offset(0f, 0.34f),
                radius = 1.34f,
                colors = HighlightAlphas.map { Color.White.copy(alpha = it) },
                colorStops = HighlightStops,
            )
    }

    /** Light around a ball of radius 0.55 that is exactly zero at 1. */
    private fun haloShader(color: Color, falloff: Float): Shader {
        val steps = List(HaloSteps) { it / (HaloSteps - 1f) }
        return RadialGradientShader(
            center = Offset.Zero,
            radius = 1f,
            colors = steps.map { color.copy(alpha = exp(-falloff * it) * (1f - smoothStep(0.5f, 1f, it))) },
            colorStops = steps.map { 0.55f + 0.45f * it },
        )
    }

    private companion object {
        const val Veils = 4
        const val VeilPoints = 9
        const val VeilReach = 0.80f
        const val HaloSteps = 9
        val RimStops = listOf(0.62f, 0.80f, 0.93f, 1f)
        val RimAlphas = listOf(0f, 0.05f, 0.26f, 0.80f)
        val HighlightStops = listOf(0.66f, 0.76f, 0.85f, 0.925f, 0.97f, 1f)
        val HighlightAlphas = listOf(0f, 0.08f, 0.30f, 0.61f, 0.38f, 0.09f)
    }
}
