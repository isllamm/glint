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

import kotlin.math.min

/**
 * The characters of [text] and the second at which each one is typed. Worked out once, so a frame
 * only has to look things up.
 */
internal class TypingPlan(
    private val text: String,
    perCharacter: Float,
) {
    private val ends = IntArray(text.length)

    /** One more than there are characters: the last one is when another would have come. */
    private val times = FloatArray(text.length + 1)

    /** How many characters there are, the way people count them. */
    var size = 0
        private set

    /** When the last character is completely there. */
    val duration: Float

    init {
        var time = 0f
        var at = 0
        while (at < text.length) {
            val end = text.shapeEnd(at)
            ends[size] = end
            times[size] = time
            time += perCharacter * text.beatsAt(at, end)
            size++
            at = end
        }
        times[size] = time
        duration = if (size == 0) 0f else doneAt(size - 1) + Develop
    }

    fun startOf(character: Int): Int = if (character == 0) 0 else ends[character - 1]

    fun endOf(character: Int): Int = ends[character]

    fun timeOf(character: Int): Float = times[character]

    /**
     * When the cursor has passed [character]. That is when the next one starts, so the cursor glides
     * on without stopping, except before a rest.
     */
    fun doneAt(character: Int): Float = min(times[character + 1], times[character] + MaxGlide)

    /** How far the cursor has come across [character] at [time], from 0 to 1. */
    fun progress(character: Int, time: Float): Float {
        val start = times[character]
        val done = doneAt(character)
        if (time >= done) return 1f
        val part = ((time - start) / (done - start)).coerceAtLeast(0f)
        return if (done < times[character + 1]) easeOut(part) else part
    }

    /** The character that is being typed at [time], searching from [from] on. */
    fun characterAt(time: Float, from: Int): Int {
        var character = from
        while (character + 1 < size && times[character + 1] <= time) character++
        return character
    }

    companion object {
        /** Seconds the ink of a letter takes to reach its full strength. */
        const val Develop = 0.14f

        /** Seconds. Slow typing still puts each letter down in one quick stroke. */
        private const val MaxGlide = 0.09f
    }
}

/**
 * How long to wait after typing the character from [start] to [end], where 1 is a normal letter.
 *
 * People type unevenly and stop to think after a sentence. The unevenness is made from the
 * position, not from chance, so the same text always types the same way.
 */
internal fun CharSequence.beatsAt(start: Int, end: Int): Float {
    // Signs that only steer the text direction take no time, because nobody sees them.
    if (end - start == 1 && this[start].category == CharCategory.FORMAT) return 0f
    // In «Hello.» the rest belongs after the closing mark, not between it and the full stop.
    var mark = end - 1
    while (mark > 0 && this[mark] in CLOSING_MARKS) mark--
    val last = this[mark]
    val closes = end >= length || this[end].isWhitespace() || last in FULL_WIDTH_MARKS
    return when {
        last == '\n' -> SENTENCE_REST
        closes && last in SENTENCE_MARKS -> SENTENCE_REST
        closes && last in COMMA_MARKS -> COMMA_REST
        else -> 0.75f + 0.5f * unevenness(start)
    }
}

/** Looks random, from 0 to 1, but is always the same for the same [position]. */
private fun unevenness(position: Int): Float {
    val mixed = (position + 1) * 0x9E3779B1.toInt()
    return ((mixed xor (mixed ushr 15)) and 0xFFFF) / 65535f
}

private const val SENTENCE_REST = 9f
private const val COMMA_REST = 5f
private const val SENTENCE_MARKS = ".!?…؟۔。！？"
private const val COMMA_MARKS = ",;:،؛–—、，；："
private const val CLOSING_MARKS = "\"')]»”’"
private const val FULL_WIDTH_MARKS = "。！？、，；："
