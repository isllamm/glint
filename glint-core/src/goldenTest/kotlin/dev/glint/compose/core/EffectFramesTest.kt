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
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.glint.checks.Page
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An effect changes no state while it runs, except when somebody asked to hear of its frames. */
@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
class EffectFramesTest {
    @Test
    fun aFrameIsOnlyNewsWhileSomebodyWatches() {
        for (inAGroup in listOf(false, true)) {
            val row = CountedRow(0)
            Page {
                val clock = if (inAGroup) rememberSharedEffectClock() else null
                Box(Modifier.size(50.dp).then(CountFramesElement(row, clock = clock)))
            }.use { page ->
                fun newsPerFrame(): Int {
                    var news = 0
                    page.frames(count = 4)
                    val watching = Snapshot.registerApplyObserver { _, _ -> news++ }
                    row.frames = 0
                    page.frames(count = 10)
                    watching.dispose()
                    assertEquals(10, row.frames, "the effect does not run, in a group: $inAGroup")
                    return news / 10
                }
                assertEquals(0, newsPerFrame(), "changes a state although nobody watches, in a group: $inAGroup")
                EffectFrames.watchers++
                try {
                    assertTrue(newsPerFrame() > 0, "nobody hears of its frames, in a group: $inAGroup")
                } finally {
                    EffectFrames.watchers--
                }
                assertEquals(0, newsPerFrame(), "goes on after nobody watches any more, in a group: $inAGroup")
            }
        }
    }
}
