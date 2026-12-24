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
package dev.glint.checks

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

/** A check that never fails proves nothing, so here is one bad effect for each promise. */
class ChecksCatchBadEffectsTest {
    private val box = Modifier.size(100.dp, 50.dp)

    private fun problems(effect: @androidx.compose.runtime.Composable (Boolean) -> Unit): String =
        assertFailsWith<IllegalStateException> { checkLoopingEffect(effect = effect) }.message.orEmpty()

    @Test
    fun nothingHappens() {
        val found = problems { Canvas(box) { drawRect(Color.Red) } }
        assertContains(found, "does not move")
        assertContains(found, "cannot be seen")
    }

    @Test
    fun ignoresReducedMotionAndNeverSleeps() {
        val found =
            problems {
                var now by remember { mutableLongStateOf(0L) }
                LaunchedEffect(Unit) { while (true) withInfiniteAnimationFrameNanos { now = it } }
                Canvas(box) { drawRect(Color.Red.copy(alpha = now / 1_000_000 % 1000 / 1000f)) }
            }
        assertContains(found, "asks for frames while disabled")
        assertContains(found, "moves while disabled")
        assertContains(found, "moves under reduced motion")
        assertContains(found, "asks for frames under reduced motion")
    }

    @Test
    fun recomposesToAnimate() {
        val found =
            problems {
                var now by remember { mutableLongStateOf(0L) }
                LaunchedEffect(Unit) { while (true) withInfiniteAnimationFrameNanos { now = it } }
                Canvas(Modifier.size((50 + now / 1_000_000 % 50).toInt().dp, 50.dp)) { drawRect(Color.Red) }
            }
        assertContains(found, "recomposed")
    }

    @Test
    fun goesOnWhileAListKeepsItForLater() {
        val found =
            problems { enabled ->
                var now by remember { mutableLongStateOf(0L) }
                if (enabled) LaunchedEffect(Unit) { while (true) withInfiniteAnimationFrameNanos { now = it } }
                Canvas(box) { drawRect(Color.Red.copy(alpha = now / 1_000_000 % 1000 / 1000f)) }
            }
        assertContains(found, "while a list keeps it for later")
    }

    @Test
    fun paintsOverItsNeighbours() {
        val found = problems { Canvas(box) { drawCircle(Color.Red, radius = size.width, center = Offset.Zero) } }
        assertContains(found, "outside the element")
    }
}
