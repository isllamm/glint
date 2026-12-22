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

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CurtainsTest {
    private fun shapeAt(phase: Float) = Curtains().also { it.shape(phase, softness = 0.25f) }

    private fun largestStep(from: FloatArray, to: FloatArray) = from.indices.maxOf { abs(from[it] - to[it]) }

    /** The loop has no visible restart only if its end is its beginning. */
    @Test
    fun theLoopEndsWhereItStarted() {
        val start = shapeAt(0f)
        val end = shapeAt(1f)
        assertTrue(largestStep(start.path, end.path) < 0.0005f)
        assertTrue(largestStep(start.rays, end.rays) < 0.0005f)
        assertTrue(largestStep(start.haze, end.haze) < 0.0005f)
    }

    /** At the default speed this is what changes from one frame to the next. More would look like a jerk. */
    @Test
    fun nothingJumpsWithinTheLoop() {
        val frames = 16 * 60
        for (frame in 0 until frames step 7) {
            val now = shapeAt(frame / frames.toFloat())
            val next = shapeAt((frame + 1f) / frames)
            assertTrue(largestStep(now.path, next.path) < 0.01f, "the path jumps after frame $frame")
            assertTrue(largestStep(now.rays, next.rays) < 0.03f, "the rays jump after frame $frame")
        }
    }

    /** The arrays in the shader have a fixed length, so the curtains have to fill them exactly. */
    @Test
    fun theCurtainsFillTheArraysOfTheShader() {
        assertEquals(Curtains.Points, Curtains.Lines.sumOf { it.points })
        assertEquals(Curtains.Hazes, Curtains.Lines.sumOf { it.hazes })
        assertTrue("path[${Curtains.Points + 1}]" in AuroraShader.sksl)
        assertTrue("rays[${Curtains.Points + 1}]" in AuroraShader.sksl)
        assertTrue("haze[${Curtains.Hazes}]" in AuroraShader.sksl)
        assertTrue("palette[${AuroraSpec.MaxColors}]" in AuroraShader.sksl)
    }

    @Test
    fun onlyTheFirstPointOfACurtainIsMarked() {
        val path = shapeAt(0.4f).path
        val marked = (0..Curtains.Points).filter { path[it * 4 + 3] < 0f }
        assertEquals(listOf(0, 12, 27, Curtains.Points), marked)
    }

    @Test
    fun softnessMeltsTheRaysTogether() {
        fun contrast(softness: Float): Float {
            val rays = Curtains().also { it.shape(0.2f, softness) }.rays.take(Curtains.Points * 4)
            return rays.max() - rays.min()
        }
        assertTrue(contrast(1f) < 0.001f)
        assertTrue(contrast(0.5f) < contrast(0f))
    }
}
