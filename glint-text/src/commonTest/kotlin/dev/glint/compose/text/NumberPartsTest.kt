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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NumberPartsTest {
    @Test
    fun everythingKeepsItsColumnWhenTheNumberGrows() {
        val pairs =
            listOf(
                "999.50" to "1,000.50",
                "\$9" to "\$10",
                "٩٩٩٫٥٠ ج.م." to "١٬٠٠٠٫٥٠ ج.م.",
                "-1,999 EGP" to "-12,000 EGP",
                "9 %" to "100 %",
            )
        for ((small, large) in pairs) {
            val before = numberParts(small).map { it.key }
            val after = numberParts(large).map { it.key }
            assertTrue(after.containsAll(before), "$small to $large")
            assertEquals(after.size, after.toSet().size, "two columns of $large have the same key")
        }
    }

    @Test
    fun theDigitsAroundThePointStayWhereTheyAre() {
        fun digitAt(text: String, place: Int) =
            numberParts(text).single { it.key == ColumnKey(ColumnKey.Kind.Digit, place) }.digit
        for (text in listOf("1,234.56", "1.234,56", "1 234,56", "١٬٢٣٤٫٥٦")) {
            assertEquals(listOf(6, 5, 4, 3, 2, 1), (-2..3).map { digitAt(text, it) }, text)
        }
    }

    @Test
    fun tellsDecimalsFromThousands() {
        val decimals =
            mapOf(
                "1234" to 0,
                "1,234" to 0,
                "1.234.567" to 0,
                "12.5" to 1,
                "1,234.567" to 3,
                "EGP 12.50" to 2,
                "١٬٢٣٤" to 0,
                "١٢٫٣٤٥" to 3,
                "" to 0,
                "no number." to 0,
            )
        for ((text, count) in decimals) assertEquals(count, decimalsIn(text), text)
    }

    @Test
    fun arabicWordsStayInOnePiece() {
        val text = "١٢ جنيه"
        assertEquals(listOf("١", "٢", " ", "جنيه"), numberParts(text).map { text.substring(it.start, it.end) })
    }

    @Test
    fun wheelsTurnTheWayTheNumberGoes() {
        assertEquals(10, wheelStop(from = 9, digit = 0, forward = true))
        assertEquals(-1, wheelStop(from = 0, digit = 9, forward = false))
        assertEquals(12, wheelStop(from = 5, digit = 2, forward = true))
        assertEquals(2, wheelStop(from = 5, digit = 2, forward = false))
        assertEquals(17, wheelStop(from = 17, digit = 7, forward = true))
    }

    @Test
    fun aLeavingColumnKeepsItsNeighbors() {
        assertEquals(listOf("a", "b", "c"), mergeLeaving(old = listOf("a", "b", "c"), new = listOf("a", "c")))
        assertEquals(listOf("x", "y", "a"), mergeLeaving(old = listOf("x", "y", "a"), new = listOf("a")))
        assertEquals(listOf("a", "x", "n"), mergeLeaving(old = listOf("a", "x"), new = listOf("a", "n")))
    }
}
