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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SoftDetailTest {
    @Test
    fun aCardIsDrawnInFull() = assertEquals(1f, softDetail(1020f * 660f))

    @Test
    fun aWholeScreenIsDrawnInHalfTheSize() = assertEquals(0.5f, softDetail(1080f * 2400f), 0.02f)

    @Test
    fun aTabletIsNeverDrawnInLessThanHalf() = assertEquals(0.5f, softDetail(2560f * 1600f))

    @Test
    fun aLargerAreaNeverGetsMoreDetail() {
        val details = List(60) { softDetail(it * 100_000f) }
        assertTrue(details.zipWithNext().all { (smaller, larger) -> larger <= smaller }, "$details")
        assertTrue(details.all { it in 0.5f..1f }, "$details")
    }
}
