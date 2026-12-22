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
package dev.glint.compose.sensors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class PhoneTiltSpecTest {
    private val spec = PhoneTiltSpec()

    @Test
    fun equalWhenEverySettingIsEqual() {
        assertEquals(spec, PhoneTiltSpec())
        assertEquals(spec.hashCode(), PhoneTiltSpec().hashCode())
        assertNotEquals(spec, spec.copy(range = 40f))
        assertNotEquals(spec, spec.copy(recenter = 2.seconds))
    }

    @Test
    fun badValuesNameTheParameter() {
        for (range in listOf(0f, 4.9f, 91f, -20f, Float.NaN, Float.POSITIVE_INFINITY)) {
            val message = assertFailsWith<IllegalArgumentException> { PhoneTiltSpec(range = range) }.message.orEmpty()
            assertTrue(message.startsWith("range ") && "$range" in message, message)
        }
        for (recenter in listOf(Duration.ZERO, (-1).seconds, Duration.INFINITE)) {
            val error = assertFailsWith<IllegalArgumentException> { PhoneTiltSpec(recenter = recenter) }
            val message = error.message.orEmpty()
            assertTrue(message.startsWith("recenter "), message)
        }
    }
}
