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

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Effects compare specs to find out whether anything changed. A field that is missing in `equals`
 * is a setting that does nothing once the effect is on the screen.
 */
class TextSpecsTest {
    @Test
    fun everyFieldOfTextShineSpecCounts() {
        val base = TextShineSpec()
        assertEveryFieldCounts(
            base,
            base.copy(),
            "color" to base.copy(color = Color.Red),
            "width" to base.copy(width = 0.3f),
            "angle" to base.copy(angle = 45f),
            "period" to base.copy(period = 999.milliseconds),
            "pause" to base.copy(pause = 1.milliseconds),
            "restingAlpha" to base.copy(restingAlpha = 0.9f),
        )
    }

    @Test
    fun everyFieldOfStreamingTextSpecCounts() {
        val base = StreamingTextSpec()
        assertEveryFieldCounts(
            base,
            base.copy(),
            "fade" to base.copy(fade = 999.milliseconds),
            "stagger" to base.copy(stagger = 1.milliseconds),
        )
    }

    @Test
    fun everyFieldOfTypewriterSpecCounts() {
        val base = TypewriterSpec()
        assertEveryFieldCounts(
            base,
            base.copy(),
            "perCharacter" to base.copy(perCharacter = 999.milliseconds),
            "cursor" to base.copy(cursor = false),
            "cursorColor" to base.copy(cursorColor = Color.Red),
            "keepCursor" to base.copy(keepCursor = true),
        )
    }

    @Test
    fun everyFieldOfRollingNumberSpecCounts() {
        val base = RollingNumberSpec()
        assertEveryFieldCounts(
            base,
            base.copy(),
            "duration" to base.copy(duration = 999.milliseconds),
            "stagger" to base.copy(stagger = 1.milliseconds),
            "edgeFade" to base.copy(edgeFade = 0.5f),
        )
    }

    @Test
    fun badValuesAreRejectedByName() {
        for (bad in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertRejects("width") { TextShineSpec(width = bad) }
        }
        for (bad in listOf(-0.1f, 1.1f, Float.NaN)) {
            assertRejects("restingAlpha") { TextShineSpec(restingAlpha = bad) }
            assertRejects("edgeFade") { RollingNumberSpec(edgeFade = bad) }
        }
        assertRejects("angle") { TextShineSpec(angle = Float.NaN) }
        for (bad in listOf(Duration.ZERO, (-1).milliseconds, Duration.INFINITE)) {
            assertRejects("period") { TextShineSpec(period = bad) }
            assertRejects("perCharacter") { TypewriterSpec(perCharacter = bad) }
            assertRejects("duration") { RollingNumberSpec(duration = bad) }
        }
        for (bad in listOf((-1).milliseconds, Duration.INFINITE)) {
            assertRejects("pause") { TextShineSpec(pause = bad) }
            assertRejects("fade") { StreamingTextSpec(fade = bad) }
            assertRejects("stagger") { StreamingTextSpec(stagger = bad) }
            assertRejects("stagger") { RollingNumberSpec(stagger = bad) }
        }
        assertRejects("edgeFade") { RollingNumberSpec().copy(edgeFade = 2f) }
    }

    @Test
    fun zeroIsAcceptedWhereItMeansNone() {
        TextShineSpec(angle = 0f, pause = Duration.ZERO, restingAlpha = 0f)
        StreamingTextSpec(fade = Duration.ZERO, stagger = Duration.ZERO)
        RollingNumberSpec(stagger = Duration.ZERO, edgeFade = 0f)
    }

    private fun <T : Any> assertEveryFieldCounts(
        base: T,
        same: T,
        vararg changed: Pair<String, T>,
    ) {
        assertEquals(base, same)
        assertEquals(base.hashCode(), same.hashCode())
        for ((field, other) in changed) {
            assertNotEquals(base, other, "equals ignores $field")
            assertNotEquals(base.hashCode(), other.hashCode(), "hashCode ignores $field")
            assertContains(base.toString(), "$field=")
        }
    }

    private fun assertRejects(name: String, block: () -> Unit) {
        val message = assertFailsWith<IllegalArgumentException>("$name was accepted") { block() }.message.orEmpty()
        assertTrue(message.startsWith("$name "), "the message for $name is \"$message\"")
    }
}
