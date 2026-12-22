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
package dev.glint.compose.loading

import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The sweep must start just off one side of the drawn square, pass through the middle of
 * the element half-way, and end just off the other side, whatever the element's shape.
 * Pure geometry, so unlike `ShimmerDrawingTest` it runs on Android too.
 */
class ShimmerSweepOffsetTest {
    private val sizes = listOf(300f to 18f, 100f to 100f, 20f to 200f)

    @Test
    fun bandIsCentredOnTheElementHalfWay() =
        forEachSize { width, diagonal, band ->
            val centre = sweepOffset(0.5f, width, diagonal, band) + band / 2f
            assertEquals(width / 2f, centre, absoluteTolerance = 0.01f, message = "width $width")
        }

    @Test
    fun bandStartsAndEndsJustOutsideTheDrawnSquare() =
        forEachSize { width, diagonal, band ->
            val squareLeft = (width - diagonal) / 2f
            val startRightEdge = sweepOffset(0f, width, diagonal, band) + band
            val endLeftEdge = sweepOffset(1f, width, diagonal, band)
            assertEquals(squareLeft, startRightEdge, absoluteTolerance = 0.01f, message = "width $width")
            assertEquals(squareLeft + diagonal, endLeftEdge, absoluteTolerance = 0.01f, message = "width $width")
        }

    private fun forEachSize(check: (width: Float, diagonal: Float, band: Float) -> Unit) {
        for ((width, height) in sizes) {
            val diagonal = sqrt(width * width + height * height)
            check(width, diagonal, diagonal * 0.6f)
        }
    }
}
