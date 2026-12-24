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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.checks.KeptForLater
import dev.glint.checks.Page
import dev.glint.checks.checkLoopingEffect
import dev.glint.checks.checkOneShotEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The promises every effect makes, checked in light text on a black page. */
@OptIn(ExperimentalGlintApi::class)
class TextEffectChecks {
    private val style = TextStyle(color = Color.White, fontSize = 20.sp)

    @Test
    fun textShine() =
        checkLoopingEffect { enabled -> BasicText("Thinking", Modifier.textShine(enabled = enabled), style) }

    @Test
    fun goldenTextShineOnArabic() =
        // Plain Arabic text already hangs a little out of its own box. The light must follow it there.
        checkLoopingEffect(bleed = 4.dp) { enabled ->
            BasicText("جارٍ التفكير", Modifier.textShine(TextShineDefaults.Gold, enabled), style)
        }

    @Test
    fun streamingText() =
        check(before = "Start ", after = "Start at the Citadel, ابدأ من القلعة ") {
            StreamingText(it, Modifier.width(220.dp).height(80.dp), style)
        }

    @Test
    fun typewriterText() =
        check(before = false, after = true) { TypewriterText("Hello, أهلًا", style = style, playing = it) }

    @Test
    fun typewriterTextThatKeepsItsCursor() =
        check(before = false, after = true) {
            TypewriterText("Hello", style = style, spec = TypewriterSpec(keepCursor = true), playing = it)
        }

    @Test
    fun rollingNumber() =
        check(before = 1_111L, after = 23_456L) { number ->
            RollingNumber(number, style = style, format = { "$it EGP" })
        }

    /** Changes one value on the page and expects exactly one animation from it. */
    private fun <T> check(
        before: T,
        after: T,
        effect: @Composable (T) -> Unit,
    ) {
        lateinit var value: MutableState<T>
        checkOneShotEffect(endsAsItStarted = false, start = { value.value = after }) {
            value = remember { mutableStateOf(before) }
            effect(value.value)
        }
    }

    /** Text often waits below the edge of the screen until somebody scrolls. */
    @Test
    fun startsWhenItIsScrolledIntoView() {
        val effects =
            mapOf<String, @Composable () -> Unit>(
                "textShine" to { BasicText("Thinking", Modifier.textShine(), style) },
                "TypewriterText" to { TypewriterText("Hello", style = style) },
            )
        for ((name, effect) in effects) {
            val scroll = ScrollState(0)
            Page {
                Column(Modifier.width(200.dp).height(100.dp).verticalScroll(scroll)) {
                    Spacer(Modifier.height(300.dp))
                    Box { effect() }
                }
            }.use { page ->
                page.frames(count = 10)
                assertFalse(page.wantsFrames, "$name runs although nobody can see it")
                scroll.dispatchRawDelta(1000f)
                val frames = page.frames(count = 40, step = 60)
                assertTrue(frames.distinct().size > 4, "$name does not move after scrolling to it")
            }
        }
    }

    @Test
    fun typingWaitsWhileAListKeepsItsRowForLater() {
        var shown by mutableStateOf(false)
        var finished = 0
        Page { KeptForLater(shown) { TypewriterText("Hello", style = style) { finished++ } } }.use { page ->
            page.frames(count = 200, step = 40)
            assertEquals(0, finished, "typed before anybody could see it")
            shown = true
            page.frames(count = 4)
            shown = false
            page.frames(count = 200, step = 40)
            assertEquals(0, finished, "went on typing after its row left")
            assertFalse(page.wantsFrames, "asks for frames while it waits")
            shown = true
            page.frames(count = 200, step = 40)
            assertEquals(1, finished, "did not go on when its row came back")
        }
    }

    @Test
    fun typingIsReportedOnce() {
        for (reduced in listOf(false, true)) {
            var finished = 0
            Page(reduceMotion = reduced) { TypewriterText("Hello", style = style) { finished++ } }.use { page ->
                page.frames(count = 200, step = 40)
                assertEquals(1, finished, "reduced motion: $reduced")
            }
        }
    }
}
