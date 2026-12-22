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
package dev.glint.compose.shader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Large soft pictures are computed small and scaled up. That has to save work, and nobody may notice. */
@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
class SoftPictureTest {
    private val large = DpSize(900.dp, 700.dp)
    private val small = DpSize(300.dp, 200.dp)

    private val sky =
        ShaderSource(
            """
            uniform float2 size;
            half4 main(float2 xy) {
                float2 at = xy / size;
                return half4(at.x, at.y, 0.5 + 0.5 * sin(at.x * 9.0 + at.y * 5.0), 1);
            }
            """,
        )

    /** Black and white columns, one pixel wide. They only stay apart when every pixel is computed. */
    private val comb =
        ShaderSource(
            """
            uniform float2 size;
            half4 main(float2 xy) { return half4(half3(mod(floor(xy.x), 2.0)), 1); }
            """,
        )

    /** Looks at one corner of a picture that is larger than the page. */
    private fun corner(
        of: ShaderSource,
        at: Alignment,
        size: DpSize,
        soft: Boolean,
    ): Frame =
        Page {
            val context = LocalGraphicsContext.current
            val painter = remember { ShaderPainter(of) }
            Box(Modifier.size(Width, Height).clipToBounds()) {
                Canvas(Modifier.wrapContentSize(at, unbounded = true).requiredSize(size)) {
                    if (soft) {
                        painter.drawSoft(this, context)
                    } else {
                        painter.uniforms["size"] = this.size
                        painter.draw(this)
                    }
                }
            }
        }.use { it.frames(count = 1).single() }

    /** The largest difference between two neighbors in one row, from 0 to 1. */
    private fun contrast(frame: Frame): Float {
        val y = frame.height / 2
        val middle = frame.width / 2
        return (middle - 40..middle + 40).maxOf { abs(frame.colorAt(it, y).red - frame.colorAt(it + 1, y).red) }
    }

    @Test
    fun looksTheSameAsInFullUpToTheEdges() {
        for (corner in listOf(Alignment.TopStart, Alignment.BottomEnd)) {
            val full = corner(sky, corner, large, soft = false)
            val soft = corner(sky, corner, large, soft = true)
            val difference =
                (0 until full.height).maxOf { y ->
                    (0 until full.width).maxOf { x ->
                        val a = full.colorAt(x, y)
                        val b = soft.colorAt(x, y)
                        maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
                    }
                }
            assertTrue(difference < 0.02f, "differs by $difference at $corner")
        }
    }

    @Test
    fun computesFewerPixelsForALargeArea() {
        assertEquals(1f, contrast(corner(comb, Alignment.TopStart, large, soft = false)))
        val soft = contrast(corner(comb, Alignment.TopStart, large, soft = true))
        assertTrue(soft < 0.8f, "every pixel was computed, neighbors differ by $soft")
    }

    @Test
    fun computesEveryPixelOfASmallArea() =
        assertEquals(1f, contrast(corner(comb, Alignment.TopStart, small, soft = true)))

    private companion object {
        val Width: Dp = 200.dp
        val Height: Dp = 150.dp
    }
}
