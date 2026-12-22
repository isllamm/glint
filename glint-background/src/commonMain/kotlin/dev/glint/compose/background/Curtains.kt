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

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

internal const val TAU: Float = (2 * PI).toFloat()

/**
 * Where the light of the aurora hangs at one moment of the loop.
 *
 * Each curtain is one line that winds back and forth, seen from below. Far parts of it are small
 * and low in the sky, near parts are tall. Where the line turns around, the curtain is seen edge-on
 * and lights up. The shader and the fallback draw the same lines, so both show the same sky.
 */
internal class Curtains {
    /**
     * Four numbers per point: x, lower edge, height and brightness. All in parts of the element.
     *
     * The brightness is shared out over the points, so a curtain with more of them is not brighter.
     * A negative one marks the first point of a curtain. The last point is a mark without a curtain.
     */
    val path: FloatArray = FloatArray((Points + 1) * 4).also { it[Points * 4 + 3] = NewCurtain }

    /** How bright the rays are: four samples from each point to the next one. */
    val rays: FloatArray = FloatArray((Points + 1) * 4)

    /** Soft light in the air around the curtains. Four numbers each: x, y, strength, unused. */
    val haze: FloatArray = FloatArray(Hazes * 4)

    fun shape(phase: Float, softness: Float) {
        var point = 0
        var cloud = 0
        for (index in Lines.indices) {
            val line = Lines[index]
            shapeLine(line, point, TAU * phase)
            shapeRays(line, point, TAU * phase, softness)
            shapeHaze(line, point, cloud)
            point += line.points
            cloud += line.hazes
        }
    }

    // `t` turns once per loop and is only used inside sines and cosines, so the loop closes
    // without a jump.
    private fun shapeLine(
        line: CurtainLine,
        first: Int,
        t: Float,
    ) {
        val seed = line.seed
        val pieces = line.points - 1f
        for (i in 0 until line.points) {
            val u = i / pieces
            val at = (first + i) * 4
            val along = line.from + (line.to - line.from) * u
            val fold = line.fold * sin(TAU * line.folds * u + 0.6f * sin(t + seed) + seed)
            val ripple = 0.02f * sin(TAU * 2.3f * line.folds * u - t + 2.7f * seed)
            val wave = sin(TAU * line.depthWaves * u + 0.5f * cos(t + 1.7f * seed) + 3.1f * seed)
            val smallWave = 0.12f * sin(TAU * 2.6f * line.depthWaves * u + t + seed)
            val near = line.near + line.nearChange * (wave + smallWave)
            // Fades to nothing at both ends, so no curtain starts with a hard edge.
            val ends = smoothStep(0f, 0.18f, u) * smoothStep(0f, 0.18f, 1f - u)
            path[at] = along + fold + ripple
            // The lowest fourth of the element stays dark. That is where people put text and buttons.
            path[at + 1] = 0.765f - 0.50f * near
            path[at + 2] = 0.16f + 0.92f * near
            val brightness = line.brightness * (0.72f + 0.28f * sin(TAU * 1.7f * u - t + 5f * seed))
            path[at + 3] = if (i == 0) NewCurtain else brightness * ends / pieces
        }
    }

    private fun shapeRays(
        line: CurtainLine,
        first: Int,
        t: Float,
        softness: Float,
    ) {
        val even = softness * softness
        // The noise is read along a circle, so it ends where it started.
        val x = cos(t)
        val y = sin(t)
        for (i in 0 until line.points * 4) {
            val at = i * RaysPerLine / line.points
            val wide = valueNoise(0.31f * at + 0.6f * x + 17f * line.seed, 3f + 1.3f * y)
            val fine = valueNoise(0.90f * at - 0.9f * y + 31f * line.seed, 9f + 1.9f * x)
            val mixed = 0.6f * wide + 0.4f * fine
            val ray = 1.7f * mixed * mixed
            rays[first * 4 + i] = ray + (0.5f - ray) * even
        }
    }

    /** Puts a soft cloud of light at the center of each part of the line. */
    private fun shapeHaze(
        line: CurtainLine,
        first: Int,
        firstCloud: Int,
    ) {
        for (cloud in 0 until line.hazes) {
            // Never zero, because everything below is divided by it.
            var light = 0.000001f
            var x = 0f
            var y = 0f
            val start = first + cloud * line.points / line.hazes
            val end = first + (cloud + 1) * line.points / line.hazes
            for (i in start until end) {
                val brightness = max(path[i * 4 + 3], 0f)
                light += brightness
                x += brightness * path[i * 4]
                y += brightness * path[i * 4 + 1]
            }
            val at = (firstCloud + cloud) * 4
            haze[at] = x / light
            haze[at + 1] = y / light
            haze[at + 2] = 4f * light
        }
    }

    companion object {
        const val Points: Int = 48
        const val Hazes: Int = 8
        private const val RaysPerLine = 30f
        private const val NewCurtain = -0.00001f

        /** From the far one, low and small, to the near one that fills the sky. */
        val Lines: Array<CurtainLine> =
            arrayOf(
                CurtainLine(
                    points = 12,
                    hazes = 2,
                    from = -0.2f,
                    to = 1.2f,
                    fold = 0.10f,
                    folds = 1.6f,
                    near = 0.13f,
                    nearChange = 0.115f,
                    depthWaves = 1.2f,
                    brightness = 0.8f,
                    seed = 2.0f,
                ),
                CurtainLine(
                    points = 15,
                    hazes = 2,
                    from = 1.3f,
                    to = -0.3f,
                    fold = 0.16f,
                    folds = 1.3f,
                    near = 0.40f,
                    nearChange = 0.20f,
                    depthWaves = 1.0f,
                    brightness = 0.8f,
                    seed = 4.4f,
                ),
                CurtainLine(
                    points = 21,
                    hazes = 4,
                    from = -0.3f,
                    to = 1.3f,
                    fold = 0.24f,
                    folds = 1.35f,
                    near = 0.62f,
                    nearChange = 0.34f,
                    depthWaves = 0.95f,
                    brightness = 1.0f,
                    seed = 0.4f,
                ),
            )
    }
}

/**
 * One curtain.
 *
 * @param from where it starts, in parts of the width. It may start outside and run right to left.
 * @param fold how far it swings back and forth on its way, [folds] times.
 * @param near its distance: 0 is far away at the horizon, 1 is right above.
 */
internal class CurtainLine(
    val points: Int,
    val hazes: Int,
    val from: Float,
    val to: Float,
    val fold: Float,
    val folds: Float,
    val near: Float,
    val nearChange: Float,
    val depthWaves: Float,
    val brightness: Float,
    val seed: Float,
)

/** Smooth random numbers from 0 to 1 that depend on nothing but the position. */
internal fun valueNoise(x: Float, y: Float): Float {
    val column = floor(x)
    val row = floor(y)
    val u = smoothStep(0f, 1f, x - column)
    val v = smoothStep(0f, 1f, y - row)
    val i = column.toInt()
    val j = row.toInt()
    val upper = randomAt(i, j) + (randomAt(i + 1, j) - randomAt(i, j)) * u
    val lower = randomAt(i, j + 1) + (randomAt(i + 1, j + 1) - randomAt(i, j + 1)) * u
    return upper + (lower - upper) * v
}

/** The same number for the same position, on every device. */
internal fun randomAt(x: Int, y: Int): Float {
    var hash = x * 374761393 + y * 668265263
    hash = (hash xor (hash ushr 13)) * 1274126177
    return ((hash xor (hash ushr 16)) and 0xFFFFFF) / 16777215f
}
