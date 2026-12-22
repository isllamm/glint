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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CharactersAndWordsTest {
    @Test
    fun countsCharactersTheWayPeopleDo() {
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
        val thumbWithSkinTone = "\uD83D\uDC4D\uD83C\uDFFD"
        val egypt = "\uD83C\uDDEA\uD83C\uDDEC"
        val palestine = "\uD83C\uDDF5\uD83C\uDDF8"
        val wanted =
            listOf(
                "a",
                "e\u0301",
                family,
                thumbWithSkinTone,
                egypt,
                palestine,
                "بِ",
                "سّ",
                "م",
                "\r\n",
                "각",
                "क्ष",
                "क्\u200Dष",
            )
        assertEquals(wanted, pieces(wanted.joinToString("")) { characterEnd(it) })
    }

    @Test
    fun lamAndAlefAreOneShape() {
        assertEquals(listOf("س", "لا", "م"), pieces("سلام") { shapeEnd(it) })
        assertEquals(listOf("ا", "لأ", "م", "س"), pieces("الأمس") { shapeEnd(it) })
        assertEquals(listOf("لَا"), pieces("لَا") { shapeEnd(it) })
        assertEquals(listOf("ل", "م"), pieces("لم") { shapeEnd(it) })
    }

    @Test
    fun aWordKeepsTheSpaceAfterIt() {
        assertEquals(listOf("one ", "two,  ", "three"), pieces("one two,  three") { wordEnd(it) })
        assertEquals(listOf("مرحبا، ", "كيف ", "الحال؟"), pieces("مرحبا، كيف الحال؟") { wordEnd(it) })
    }

    @Test
    fun textWithoutSpacesIsCutByCharacter() =
        assertEquals(listOf("你", "好，", "世", "界。"), pieces("你好，世界。") { wordEnd(it) })

    @Test
    fun knowsWhenAWordCanStillChange() {
        for (text in listOf("متص", "بِ", "Hel", "2", "\uD83D")) assertFalse(text.isWordComplete(text.length), text)
        for (text in listOf("", "متصلة ", "مرحبا،", "Hello.", "你")) assertTrue(text.isWordComplete(text.length), text)
    }

    private fun pieces(text: String, end: String.(Int) -> Int): List<String> =
        buildList {
            var at = 0
            while (at < text.length) {
                val next = text.end(at)
                add(text.substring(at, next))
                at = next
            }
        }
}
