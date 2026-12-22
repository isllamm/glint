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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Dust for devices without shaders.
 *
 * The element is wiped away along a soft edge. Grains leave from that edge in the colors that were
 * there. To know those colors, the element is drawn once into a tiny picture with one pixel per grain,
 * which costs almost nothing and is ready a frame later.
 */
internal class DotDust(
    private val context: GraphicsContext,
    private val scope: CoroutineScope,
    private val onReady: () -> Unit,
) {
    private var tiny: GraphicsLayer? = null
    private var reading: Job? = null
    private var version = 0
    private var colors = LongArray(0)
    private var columns = 0
    private var cell = 1f

    private val layer = Paint()
    private val place = Matrix()
    private var edge = ShaderBrush(LinearGradientShader(Offset.Zero, Offset(1f, 0f), EdgeColors))
    private var room = Rect.Zero

    fun ContentDrawScope.draw(plan: DustPlan, progress: Float) {
        if (version != plan.version) {
            version = plan.version
            prepare(plan)
        }
        // How far along the wind the front has come. 0.5 is the side where it starts.
        val front = 0.5f - (progress / plan.stagger.coerceAtLeast(0.001f) - 0.09f) / 0.82f
        wipe(plan, front)
        if (colors.isNotEmpty()) grains(plan, progress)
    }

    private fun ContentDrawScope.wipe(plan: DustPlan, front: Float) {
        if (front < -0.5f - SoftEdge) return
        drawContext.canvas.saveLayer(room, layer)
        drawContent()
        place.reset()
        val at = front * plan.reach
        place.translate(size.width / 2f + plan.windX * at, size.height / 2f + plan.windY * at)
        place.rotateZ(atan2(plan.windY, plan.windX) * 180f / PI.toFloat())
        edge.transform = place
        drawRect(edge, room.topLeft, room.size, blendMode = BlendMode.DstIn)
        drawContext.canvas.restore()
    }

    private fun ContentDrawScope.grains(plan: DustPlan, progress: Float) {
        for (i in colors.indices) {
            val color = Color(colors[i].toULong())
            if (color.alpha > 0f) grain(i, color, plan, progress)
        }
    }

    /** Plain numbers from a small generator, so nothing has to be stored for each grain. */
    private fun ContentDrawScope.grain(
        i: Int,
        color: Color,
        plan: DustPlan,
        progress: Float,
    ) {
        val x = (i % columns + 0.5f + 0.6f * (noise(i, 1) - 0.5f)) * cell
        val y = (i / columns + 0.5f + 0.6f * (noise(i, 2) - 0.5f)) * cell
        val along = ((x - size.width / 2f) * plan.windX + (y - size.height / 2f) * plan.windY) / plan.reach
        val begin = plan.stagger * (0.82f * (0.5f - along) + 0.09f)
        val layer = (noise(i, 3) * DustPlan.LayerCount).toInt() * 4
        val age = (progress - begin) / plan.life - plan.layers[layer + 3]
        if (age <= 0f || age >= 1f) return
        val drift = driftAt(age)
        val turn = plan.turn * age * age
        val center =
            Offset(
                x + plan.layers[layer] * drift + turn * sin(y / plan.spread * 3.1f + plan.offset),
                y + plan.layers[layer + 1] * drift + turn * cos(x / plan.spread * 2.9f + plan.offset),
            )
        val radius = cell * (0.30f + 0.24f * noise(i, 4)) * (1f - 0.70f * age)
        // There before the wipe is, where it cannot be seen yet, so the edge never looks empty.
        val alpha = (age * 14f).coerceAtMost(1f) * (1f - age) * (1f + age)
        drawCircle(color, radius, center, alpha = alpha.coerceIn(0f, 1f))
    }

    private fun ContentDrawScope.prepare(plan: DustPlan) {
        room = Rect(-plan.spread, -plan.spread, size.width + plan.spread, size.height + plan.spread)
        edge = ShaderBrush(LinearGradientShader(Offset.Zero, Offset(SoftEdge * plan.reach, 0f), EdgeColors))
        colors = LongArray(0)
        release()
        // Two times the wanted size, because these dots are drawn one by one. Never more than about 1500.
        cell = max(2f * plan.grain, sqrt(size.width * size.height / 1500f))
        columns = ceil(size.width / cell).toInt()
        val rows = ceil(size.height / cell).toInt()
        val target = context.createGraphicsLayer().also { tiny = it }
        target.record(IntSize(columns, rows)) {
            scale(1f / cell, pivot = Offset.Zero) { this@prepare.drawContent() }
        }
        reading =
            scope.launch {
                val picture = target.toImageBitmap().toPixelMap()
                colors = LongArray(columns * rows) { picture[it % columns, it / columns].value.toLong() }
                releaseLayer()
                onReady()
            }
    }

    /** Also stops the reading, which would otherwise go on with a layer that is gone. */
    fun release() {
        reading?.cancel()
        reading = null
        releaseLayer()
    }

    private fun releaseLayer() {
        tiny?.let(context::releaseGraphicsLayer)
        tiny = null
    }

    private fun noise(index: Int, kind: Int): Float {
        val mixed = (index * 374761393 + kind * 668265263).let { (it xor (it ushr 13)) * 1274126177 }
        return ((mixed xor (mixed ushr 16)) and 0xFFFF) / 65536f
    }

    private companion object {
        /** Width of the soft edge, as a part of the element. */
        const val SoftEdge = 0.13f

        val EdgeColors = listOf(Color.Black, Color.Transparent)
    }
}
