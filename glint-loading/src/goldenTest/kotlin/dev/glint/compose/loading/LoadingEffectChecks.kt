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
package dev.glint.compose.loading

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.glint.checks.Page
import dev.glint.checks.checkLoopingEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalGlintApi::class)
class LoadingEffectChecks {
    private val box = Modifier.size(120.dp, 60.dp)

    @Test
    fun shimmer() = checkLoopingEffect { enabled -> Box(box.skeleton(color = Color.DarkGray).shimmer(enabled)) }

    @Test
    fun pulse() =
        checkLoopingEffect(visibleWhenStill = false) { enabled ->
            Box(box.pulse(enabled = enabled).background(Color.Red))
        }

    @Test
    fun breathing() =
        checkLoopingEffect(bleed = 2.dp, visibleWhenStill = false) { enabled ->
            Box(box.breathing(enabled = enabled).background(Color.Red))
        }

    @Test
    fun floating() =
        checkLoopingEffect(bleed = 8.dp, visibleWhenStill = false) { enabled ->
            Box(box.floating(enabled = enabled).background(Color.Red))
        }

    @Test
    fun atRestTheElementLooksUntouched() {
        val plain = Page { Box(box.background(Color.Red)) }.use { it.frames(count = 1).last() }
        val effects =
            mapOf<String, (Boolean) -> Modifier>(
                "pulse" to { Modifier.pulse(enabled = it) },
                "breathing" to { Modifier.breathing(enabled = it) },
                "floating" to { Modifier.floating(enabled = it) },
            )
        for ((name, effect) in effects) {
            var enabled by mutableStateOf(true)
            Page { Box(box.then(effect(enabled)).background(Color.Red)) }.use { page ->
                assertNotEquals(plain, page.frames(count = 10, step = 90).last(), "$name: cannot be seen")
                enabled = false
                assertEquals(plain, page.frames(count = 2).last(), "$name: switched off, but not back at rest")
            }
            Page(reduceMotion = true) { Box(box.then(effect(true)).background(Color.Red)) }.use { page ->
                assertEquals(plain, page.frames(count = 2).last(), "$name: changes the element under reduced motion")
            }
        }
    }
}
