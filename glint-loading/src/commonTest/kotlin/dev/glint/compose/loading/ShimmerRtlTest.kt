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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * DESIGN §11.1: "RTL mirroring: a 20° sweep in LTR equals its mirrored equivalent in
 * RTL", and §1.5 item 5 — directional effects mirroring correctly is one of the five
 * USPs. Nobody else does it, which also means nobody will report it broken; only a test
 * will.
 *
 * These assert the pure geometry rather than pixels, so they run on every target with
 * no UI host, no screenshot harness, and no flake.
 */
class ShimmerRtlTest {
    @Test
    fun sweepAngleMirrorsUnderRtl() {
        assertEquals(20f, sweepAngle(20f, rtl = false))
        assertEquals(-20f, sweepAngle(20f, rtl = true))
    }

    @Test
    fun zeroAngleIsUnaffectedByDirection() {
        // absoluteTolerance, not plain equality: negating 0f yields -0f, which is
        // numerically equal to 0f but not `equals` to it.
        assertEquals(
            sweepAngle(0f, rtl = false),
            sweepAngle(0f, rtl = true),
            absoluteTolerance = 0f,
        )
    }

    @Test
    fun ltrProgressIsMirroredByRtlProgress() {
        // The defining property: at any phase, RTL sits exactly as far from the far end
        // as LTR sits from the near end.
        for (step in 0..10) {
            val phase = step / 10f
            val ltr = sweepProgress(phase, SweepDirection.Forward, rtl = false)
            val rtl = sweepProgress(phase, SweepDirection.Forward, rtl = true)
            assertEquals(1f - ltr, rtl, absoluteTolerance = 1e-6f, message = "phase $phase")
        }
    }

    @Test
    fun reverseDirectionIsTheMirrorOfForward() {
        for (step in 0..10) {
            val phase = step / 10f
            assertEquals(
                sweepProgress(phase, SweepDirection.Forward, rtl = true),
                sweepProgress(phase, SweepDirection.Reverse, rtl = false),
                absoluteTolerance = 1e-6f,
                message = "phase $phase",
            )
        }
    }

    @Test
    fun rtlReverseCancelsBackToForwardLtr() {
        // Two mirrorings compose back to the identity; if this fails, one of the two
        // negations was dropped and RTL layouts sweep the wrong way.
        for (step in 0..10) {
            val phase = step / 10f
            assertEquals(
                sweepProgress(phase, SweepDirection.Forward, rtl = false),
                sweepProgress(phase, SweepDirection.Reverse, rtl = true),
                absoluteTolerance = 1e-6f,
                message = "phase $phase",
            )
        }
    }

    @Test
    fun progressStaysInRange() {
        for (step in 0..10) {
            val phase = step / 10f
            for (direction in SweepDirection.entries) {
                for (rtl in listOf(false, true)) {
                    val progress = sweepProgress(phase, direction, rtl)
                    assertTrue(progress in 0f..1f, "progress was $progress")
                }
            }
        }
    }
}
