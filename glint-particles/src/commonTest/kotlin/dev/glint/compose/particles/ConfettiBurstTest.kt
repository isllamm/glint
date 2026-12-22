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
package dev.glint.compose.particles

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ConfettiBurstTest {
    private val phone = Size(390f, 800f)
    private val card = Size(360f, 220f)
    private val badge = Size(120f, 120f)

    @Test
    fun airStopsPaperQuickly() {
        assertEquals(0f, flown(0f, 5f))
        assertTrue(flown(0.3f, 5f) > 0.75f, "most of the way belongs to the first moment")
        assertTrue(flown(3f, 5f) in 0.999f..1f)
    }

    @Test
    fun paperReachesASteadySpeedAndKeepsIt() {
        assertEquals(0f, fallen(0f, 200f))
        assertTrue(fallen(0.1f, 200f) < 4f, "it hangs for a moment first")
        assertEquals(200f, fallen(4f, 200f) - fallen(3f, 200f), absoluteTolerance = 0.2f)
    }

    @Test
    fun everyPieceStartsAtTheOrigin() {
        val burst = burst(burstAt(Offset(0.25f, 0.75f)), card)
        for (i in 0 until burst.count) {
            assertEquals(90f, burst.x(i, 0f), absoluteTolerance = 0.01f)
            assertEquals(165f, burst.y(i, 0f), absoluteTolerance = 0.01f)
        }
    }

    @Test
    fun theSameSeedIsTheSameThrow() {
        val one = burst(burstAt(seed = 7), card)
        val same = burst(burstAt(seed = 7), card)
        val other = burst(burstAt(seed = 8), card)
        assertEquals(places(one), places(same))
        assertNotEquals(places(one), places(other))
    }

    /** An array that is used again must not keep anything from the throw before. */
    @Test
    fun aReusedBurstForgetsTheLastThrow() {
        val used = burst(burstAt(seed = 1), card, pieces = 200)
        used.fill(burstAt(seed = 7), pieces = 60, spec = ConfettiSpec(), startedAt = 3f, life = 5f)
        used.aim(card, density = 1f, rtl = false)
        assertEquals(places(burst(burstAt(seed = 7), card)), places(used))
    }

    /** Neither a pile in the middle nor a cloud of which half is cut off. */
    @Test
    fun aBurstFitsAnyElement() {
        for (size in listOf(phone, card, badge)) {
            val burst = burst(burstAt(), size, pieces = 200)
            val inside = burst.places(0.7f).count { it.x in 0f..size.width && it.y in 0f..size.height }
            assertTrue(inside > 160, "only $inside of 200 pieces are inside $size")
            val across = burst.places(0.7f).count { abs(it.x - size.width / 2) > size.width * 0.2f }
            assertTrue(across > 40, "only $across of 200 pieces fly to the sides of $size")
        }
    }

    @Test
    fun rightToLeftMirrorsEveryPiece() {
        val request = burstAt(Offset(0.1f, 0.9f), angle = 40f, spread = 50f)
        val ltr = burst(request, card).places(0.8f)
        val rtl = burst(request, card, rtl = true).places(0.8f)
        for (i in ltr.indices) {
            assertEquals(card.width - ltr[i].x, rtl[i].x, absoluteTolerance = 0.05f)
            assertEquals(ltr[i].y, rtl[i].y, absoluteTolerance = 0.05f)
        }
    }

    @Test
    fun aCannonAimsAtItsTargetInAnyElement() {
        for (size in listOf(phone, card)) {
            val cannon = burstAt(Offset(0f, 1f), spread = 0f, target = Offset(1f, 0f))
            val burst = burst(cannon, size)
            // Without gravity and sway, the pieces lie on the diagonal of the element.
            for (i in 0 until burst.count) {
                val across = burst.x(i, 0.02f) / size.width
                val up = 1f - burst.y(i, 0.02f) / size.height
                assertEquals(across, up, absoluteTolerance = 0.02f)
            }
        }
    }

    @Test
    fun calmPiecesStandStillSpreadOut() {
        val burst = burst(burstAt(), card, calm = true)
        assertEquals(burst.ageOf(0, now = 0.1f), burst.ageOf(0, now = 1.5f))
        assertTrue(burst.ageOf(0, now = 0f) > 0.5f, "they have to be spread out from the first moment")
        assertEquals(0f, burst.strength(0, 0f, now = 0f))
        assertEquals(1f, burst.strength(0, 0f, now = 0.6f))
        assertTrue(!burst.isOver(now = 0.6f))
        assertTrue(burst.isOver(now = 2f))
    }

    @Test
    fun nothingOutlivesItsLifetime() {
        val burst = burst(burstAt(), card)
        for (i in 0 until burst.count) assertEquals(0f, burst.strength(i, 5f, now = 5f))
        assertTrue(burst.isOver(now = 5.2f))
    }

    private fun burstAt(
        origin: Offset = Offset(0.5f, 0.5f),
        angle: Float = 90f,
        spread: Float = 130f,
        seed: Int = 1,
        target: Offset = Offset.Unspecified,
    ) = ConfettiThrow(origin, angle, spread, count = null, power = 1f, seed = seed, target = target)

    private fun burst(
        request: ConfettiThrow,
        size: Size,
        pieces: Int = 60,
        rtl: Boolean = false,
        calm: Boolean = false,
    ) = ConfettiBurst().apply {
        fill(request, pieces, ConfettiSpec(), startedAt = 0f, life = 5f, calm = calm)
        aim(size, density = 1f, rtl = rtl)
    }

    private fun ConfettiBurst.places(age: Float): List<Offset> = List(count) { Offset(x(it, age), y(it, age)) }

    private fun places(burst: ConfettiBurst): List<Offset> = burst.places(0.2f) + burst.places(1f)
}
