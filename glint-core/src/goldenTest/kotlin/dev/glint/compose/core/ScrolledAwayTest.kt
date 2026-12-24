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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.glint.checks.Page
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An effect that nobody can see must cost nothing, whatever way it left the screen. */
class ScrolledAwayTest {
    private fun check(
        content: @Composable (Modifier) -> Unit,
        leave: () -> Unit,
        comeBack: () -> Unit,
    ) {
        val node = RecordingEffectNode()
        Page { content(Modifier.size(50.dp).then(RecordingEffectElement(node))) }.use { page ->
            fun framesDuring(change: () -> Unit): Int {
                change()
                page.frames(3)
                val before = node.frames
                page.frames(10)
                return node.frames - before
            }
            assertTrue(framesDuring {} > 0, "should run while it is on screen")
            assertEquals(0, framesDuring(leave), "still runs although nobody can see it")
            assertTrue(framesDuring(comeBack) > 0, "did not start again when it came back")
        }
    }

    @Test
    fun inAScrollingColumn() {
        val scroll = ScrollState(0)
        check(
            content = { effect ->
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    Box(effect)
                    Box(Modifier.height(2000.dp))
                }
            },
            leave = { runBlocking { scroll.scrollTo(600) } },
            comeBack = { runBlocking { scroll.scrollTo(0) } },
        )
    }

    @Test
    fun deepInsideAScrollingColumn() {
        val scroll = ScrollState(0)
        check(
            content = { effect ->
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    Box { Column { Box { Box(effect) } } }
                    Box(Modifier.height(2000.dp))
                }
            },
            leave = { runBlocking { scroll.scrollTo(600) } },
            comeBack = { runBlocking { scroll.scrollTo(0) } },
        )
    }

    @Test
    fun inALazyList() {
        val list = LazyListState()
        check(
            content = { effect ->
                LazyColumn(Modifier.fillMaxSize(), list) {
                    item { Box(effect) }
                    items(50) { Box(Modifier.height(100.dp)) }
                }
            },
            leave = { runBlocking { list.scrollToItem(20) } },
            comeBack = { runBlocking { list.scrollToItem(0) } },
        )
    }

    @Test
    fun movedByAnOffset() {
        var away by mutableStateOf(false)
        check(
            content = { effect ->
                Box(Modifier.offset { IntOffset(if (away) 5000 else 0, 0) }) { Box(effect) }
            },
            leave = { away = true },
            comeBack = { away = false },
        )
    }

    @Test
    fun movedByALayer() {
        var away by mutableStateOf(false)
        check(
            content = { effect ->
                Box(Modifier.graphicsLayer { translationX = if (away) 5000f else 0f }) { Box { Box(effect) } }
            },
            leave = { away = true },
            comeBack = { away = false },
        )
    }
}
