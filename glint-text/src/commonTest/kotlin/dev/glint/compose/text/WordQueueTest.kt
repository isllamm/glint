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

class WordQueueTest {
    private val queue = WordQueue()

    @Test
    fun wordsStartOneAfterTheOther() {
        queue.add("one two three ", from = 0, now = 1f, stagger = 0.04f)
        assertEquals(3, times().size)
        for ((word, time) in times().withIndex()) assertEquals(1f + word * 0.04f, time, absoluteTolerance = 0.001f)
    }

    @Test
    fun halfAWordWaitsForTheRestAndAppearsAsOne() {
        queue.add("متص", from = 0, now = 0f, stagger = 0.04f)
        assertEquals(WordQueue.HoldBack, queue.timeOf(0))
        queue.add("متصلة ", from = 3, now = 0.05f, stagger = 0.04f)
        assertEquals(1, queue.last - queue.first)
        assertEquals(6, queue.endOf(queue.first))
        assertTrue(queue.timeOf(queue.first) in 0.05f..WordQueue.HoldBack)
    }

    @Test
    fun aLongAnswerThatArrivesAtOnceIsNotLate() {
        val text = "word ".repeat(400)
        queue.add(text, from = 0, now = 0f, stagger = 0.04f)
        assertTrue(queue.last <= 40)
        assertEquals(text.length, queue.endOf(queue.last - 1))
        assertTrue(times().all { it <= WordQueue.MaxDelay + 0.001f })
    }

    @Test
    fun keepsUpWithAFastModel() {
        var text = ""
        for (i in 0 until 200) {
            val now = i * 0.01f
            text += "word "
            queue.advance(now, fade = 0.5f)
            queue.add(text, from = text.length - 5, now = now, stagger = 0.04f)
            assertTrue(queue.timeOf(queue.last - 1) <= now + WordQueue.MaxDelay + 0.001f, "word $i comes too late")
        }
        assertFalse(queue.advance(now = 10f, fade = 0.5f))
        assertTrue(queue.isEmpty)
    }

    @Test
    fun timesNeverMoveBack() {
        queue.add("one two three ", from = 0, now = 0f, stagger = 0.1f)
        val before = times()
        queue.add("one two three four five ", from = 14, now = 0.05f, stagger = 0.1f)
        for ((i, time) in before.withIndex()) assertTrue(queue.timeOf(i) <= time)
    }

    @Test
    fun shorterTextForgetsItsEnd() {
        queue.add("one two three", from = 0, now = 0f, stagger = 0.04f)
        queue.trim(length = 6)
        assertEquals(2, queue.last)
        assertEquals(6, queue.endOf(1))
    }

    @Test
    fun findsWhatIsNew() {
        assertEquals(0, newTextStart("", "Hello"))
        assertEquals(5, newTextStart("Hello", "Hello world"))
        assertEquals(6, newTextStart("Hello **wor", "Hello world"))
        assertEquals(3, newTextStart("Hello", "Hel"))
        assertEquals(-1, newTextStart("Hello world", "Another answer"))
        assertEquals(-1, newTextStart("Hello", "Bye"))
    }

    private fun times() = (queue.first until queue.last).map { queue.timeOf(it) }
}
