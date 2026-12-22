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
package dev.glint.compose.text

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TypingPlanTest {
    @Test
    fun lamAndAlefAreTypedInOneStep() = assertEquals(3, TypingPlan("سلام", 0.05f).size)

    @Test
    fun findsTheCharacterOfEveryMoment() {
        val plan = TypingPlan("Hello, كيف الحال؟", 0.05f)
        for (character in 0 until plan.size) {
            assertEquals(character, plan.characterAt(plan.timeOf(character) + 0.001f, from = 0))
            assertEquals(0f, plan.progress(character, plan.timeOf(character)))
            assertEquals(1f, plan.progress(character, plan.doneAt(character)))
        }
        assertEquals(17, plan.endOf(plan.size - 1))
        assertTrue(plan.duration >= plan.doneAt(plan.size - 1))
    }

    @Test
    fun restsAfterCommasAndSentences() {
        val text = "Yes, 3.5. «نعم.» لا، "
        val sentence = text.beatsAt(8, 9)
        val comma = text.beatsAt(3, 4)
        assertTrue(sentence > comma && comma > 2f)
        assertEquals(comma, text.beatsAt(19, 20))
        // The full stop is inside the quotes, so the rest comes after them.
        assertTrue(text.beatsAt(14, 15) < 2f)
        assertEquals(sentence, text.beatsAt(15, 16))
        // A decimal point is not the end of anything.
        assertTrue(text.beatsAt(6, 7) < 2f)
    }

    @Test
    fun nothingToType() {
        val plan = TypingPlan("", 0.05f)
        assertEquals(0, plan.size)
        assertEquals(0f, plan.duration)
    }

    @Test
    fun theCursorFadesWithoutAJump() {
        for (keep in listOf(true, false)) {
            var before = cursorAlpha(0f, keep)
            assertEquals(1f, before)
            for (i in 1..5000) {
                val alpha = cursorAlpha(i / 1000f, keep)
                assertTrue(abs(alpha - before) < 0.02f, "jumps from $before to $alpha after $i ms")
                before = alpha
            }
            assertEquals(if (keep) 1f else 0f, before)
        }
    }
}
