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

import kotlin.math.max
import kotlin.math.min

/**
 * The words that are still appearing, in reading order, and when each one starts.
 *
 * All times are seconds on the clock of one run. Plain arrays, because this is read on every frame.
 */
internal class WordQueue {
    private var starts = IntArray(InitialSize)
    private var ends = IntArray(InitialSize)
    private var arrivals = FloatArray(InitialSize)
    private var times = FloatArray(InitialSize)
    private var spans = FloatArray(InitialSize)

    /** Words before this one have fully appeared. */
    var first = 0
        private set

    /** Index after the last word. */
    var last = 0
        private set

    val isEmpty: Boolean get() = first >= last

    fun startOf(word: Int): Int = starts[word]

    fun endOf(word: Int): Int = ends[word]

    /** When [word] starts to appear. */
    fun timeOf(word: Int): Float = times[word]

    /** How much later than its first letter the last letter of [word] starts. */
    fun spanOf(word: Int): Float = spans[word]

    fun clear() {
        first = 0
        last = 0
    }

    /** Forgets everything from [length] on, for a text that got shorter at its end. */
    fun trim(length: Int) {
        while (last > first && starts[last - 1] >= length) last--
        if (last > first) ends[last - 1] = min(ends[last - 1], length)
    }

    /** Puts [text] from [from] on into the queue. It arrived at [now]. */
    fun add(
        text: CharSequence,
        from: Int,
        now: Float,
        stagger: Float,
    ) {
        dropFinished()
        var at = from
        // A word that came in two parts is shown as one, as long as it is still invisible.
        if (last > first && times[last - 1] > now && !text.isWordComplete(from)) {
            at = text.wordEnd(starts[last - 1])
            ends[last - 1] = at
        }
        val group = wordsPerStep(text, at)
        while (at < text.length) {
            val start = at
            for (word in 0 until group) if (at < text.length) at = text.wordEnd(at)
            push(start, at, now)
        }
        schedule(text, now, stagger)
    }

    /** Moves on to [now]. Returns false when every word has fully appeared. */
    fun advance(now: Float, fade: Float): Boolean {
        while (first < last && now >= times[first] + spans[first] + fade) first++
        return first < last
    }

    /**
     * Gives every word that has not started a time. Words may move closer together to keep up, but
     * a time that was given once is never pushed back.
     */
    private fun schedule(
        text: CharSequence,
        now: Float,
        stagger: Float,
    ) {
        var pending = first
        while (pending < last && times[pending] <= now) pending++
        val count = last - pending
        if (count == 0) return
        var before = if (pending > first) times[pending - 1] else now - stagger
        val room = arrivals[last - 1] + MaxDelay - max(now, before)
        val step = min(stagger, max(0f, room) / count)
        for (word in pending until last) {
            var time = max(now, before + step)
            // Half a word is worth a short wait: Arabic letters change shape when the rest arrives,
            // and a growing word can jump to the next line.
            if (word == last - 1 && !text.isWordComplete(ends[word])) time = max(time, arrivals[word] + HoldBack)
            if (time < times[word]) {
                times[word] = time
                // It ends where the next word begins, so the fade runs through both in one go.
                spans[word] = step
            }
            before = times[word]
        }
    }

    private fun push(
        start: Int,
        end: Int,
        now: Float,
    ) {
        if (last == starts.size) {
            starts = starts.copyOf(last * 2)
            ends = ends.copyOf(last * 2)
            arrivals = arrivals.copyOf(last * 2)
            times = times.copyOf(last * 2)
            spans = spans.copyOf(last * 2)
        }
        starts[last] = start
        ends[last] = end
        arrivals[last] = now
        times[last] = Float.POSITIVE_INFINITY
        spans[last] = 0f
        last++
    }

    private fun dropFinished() {
        if (first == 0) return
        for (word in first until last) {
            val to = word - first
            starts[to] = starts[word]
            ends[to] = ends[word]
            arrivals[to] = arrivals[word]
            times[to] = times[word]
            spans[to] = spans[word]
        }
        last -= first
        first = 0
    }

    /** A long answer that arrives at once fades in by the line, not by the word. */
    private fun wordsPerStep(text: CharSequence, from: Int): Int {
        var words = 0
        var at = from
        while (at < text.length) {
            at = text.wordEnd(at)
            words++
        }
        return (words + MaxSteps - 1) / MaxSteps
    }

    companion object {
        /** Seconds from the moment text arrives until it starts to appear, at most. */
        const val MaxDelay = 0.3f

        /** Seconds an unfinished word waits for its other half. */
        const val HoldBack = 0.15f

        private const val MaxSteps = 40
        private const val InitialSize = 32
    }
}

/**
 * Where the new part of [new] starts when it goes on from [old], or -1 when it is another text.
 *
 * The last word may change, because apps often tidy it up while it is still arriving, for
 * example when `**bol` turns into a bold "bold".
 */
internal fun newTextStart(old: String, new: String): Int {
    val limit = min(old.length, new.length)
    var common = 0
    while (common < limit && old[common] == new[common]) common++
    val goesOn = common == old.length || common == new.length
    // When more than the last word changed, it is not the same text any more.
    val isTidiedUp = common > 0 && (common until old.length).none { old[it].isWhitespace() }
    return if (goesOn || isTidiedUp) common else -1
}
