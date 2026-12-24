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
package dev.glint.compose.core

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReusableContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.glint.checks.KeptForLater
import dev.glint.checks.Page
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A list prepares rows ahead, keeps rows for later and gives old rows new content. Only what is seen may run. */
class ListRowsTest {
    private val rows = List(80) { CountedRow(it) }

    @Test
    fun onlyTheRowsOnTheScreenRun() {
        val list = LazyListState()
        Page {
            LazyColumn(Modifier.fillMaxSize(), list) {
                // Rows of several types, because a list keeps some of every type for later.
                items(rows, contentType = { it.index % 3 }) { row ->
                    Box(Modifier.fillMaxWidth().height(50.dp).then(CountFramesElement(row)))
                }
            }
        }.use { page ->
            fun check(moment: String) {
                page.frames(count = 90)
                rows.forEach { it.frames = 0 }
                page.frames(count = 10)
                val seen = list.layoutInfo.visibleItemsInfo.map { it.index }
                assertEquals(seen, rows.filter { it.frames > 0 }.map { it.index }, moment)
            }

            fun swipe(from: Float, to: Float) {
                page.press(130f, from)
                for (step in 1..8) {
                    page.move(130f, from + (to - from) * step / 8)
                    page.frames(count = 1)
                }
                page.release(130f, to)
            }
            check("when it opens")
            repeat(5) {
                swipe(from = 180f, to = 40f)
                check("after swipe ${it + 1} up")
            }
            repeat(3) {
                swipe(from = 40f, to = 180f)
                check("after swipe ${it + 1} down")
            }
            for (far in listOf(350f, 900f, -700f)) {
                list.dispatchRawDelta(far)
                check("after a jump of $far pixels")
            }
            runBlocking { list.scrollToItem(60) }
            check("after going to a row")
        }
    }

    @Test
    fun aRowPreparedAheadWaitsUntilItIsShown() {
        var shown by mutableStateOf(false)
        val row = CountedRow(0)
        Page { KeptForLater(shown) { Box(Modifier.size(50.dp).then(CountFramesElement(row))) } }.use { page ->
            page.frames(count = 10)
            assertEquals(0, row.frames, "runs before anybody can see it")
            shown = true
            page.frames(count = 10)
            assertTrue(row.frames > 0, "did not start when it was shown")
        }
    }

    /** A row that comes back is placed again, but Compose tells little of that to what is inside of it. */
    @Test
    fun aRowThatComesBackGoesOnWhereverTheEffectStands() {
        val places =
            mapOf<String, (Modifier) -> Modifier>(
                "alone" to { Modifier.size(50.dp).then(it) },
                "before a padding" to { Modifier.size(50.dp).then(it).padding(8.dp) },
                "after a padding" to { Modifier.size(50.dp).padding(8.dp).then(it) },
                "before the size" to { it.size(50.dp) },
                "in a layer" to {
                    Modifier
                        .size(50.dp)
                        .graphicsLayer()
                        .then(it)
                        .padding(8.dp)
                },
            )
        for ((where, modifier) in places) {
            for (depth in 0..2) {
                val what = "$where, $depth deep"
                var shown by mutableStateOf(true)
                var away by mutableStateOf(false)
                val row = CountedRow(0)
                Page {
                    KeptForLater(shown, Modifier.offset { IntOffset(if (away) 5000 else 0, 0) }) {
                        Nested(depth) { Box(modifier(CountFramesElement(row))) }
                    }
                }.use { page ->
                    fun framesAfter(change: () -> Unit): Int {
                        change()
                        page.frames(count = 4)
                        row.frames = 0
                        page.frames(count = 10)
                        return row.frames
                    }
                    repeat(2) {
                        assertEquals(0, framesAfter { shown = false }, "$what: runs while it is kept for later")
                        assertTrue(framesAfter { shown = true } > 0, "$what: did not start when it came back")
                        assertEquals(0, framesAfter { away = true }, "$what: runs while it is off the page")
                        assertTrue(framesAfter { away = false } > 0, "$what: did not start when it moved back")
                        // Both at once: it comes back to a place that nobody can see.
                        shown = false
                        assertEquals(0, framesAfter { away = true }, "$what: runs while it is kept and off the page")
                        assertEquals(0, framesAfter { shown = true }, "$what: came back out of sight and runs")
                        assertTrue(framesAfter { away = false } > 0, "$what: did not start after both")
                    }
                }
            }
        }
    }

    /** Compose does not report the place again to an effect that takes care of its own updates. */
    @Test
    fun newContentInTheSamePlaceGoesOn() {
        for (alone in listOf(false, true)) {
            var content by mutableIntStateOf(0)
            val row = CountedRow(0)
            Page {
                ReusableContent(content) { Box(Modifier.size(50.dp).then(CountFramesElement(row, alone))) }
            }.use { page ->
                page.frames(count = 10)
                for (next in 1..3) {
                    content = next
                    page.frames(count = 4)
                    row.frames = 0
                    page.frames(count = 10)
                    assertTrue(row.frames > 0, "stopped when it got new content, alone: $alone")
                }
            }
        }
    }

    @Composable
    private fun Nested(depth: Int, content: @Composable () -> Unit) {
        if (depth == 0) content() else Box { Nested(depth - 1, content) }
    }
}
