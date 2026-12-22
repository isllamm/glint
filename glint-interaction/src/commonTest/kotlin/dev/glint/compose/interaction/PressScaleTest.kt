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
package dev.glint.compose.interaction

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.GlintProvider
import dev.glint.compose.core.MotionPreference
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Measures the drawn width of a red box on a black page, because the scale lives in a layer
 * and never shows up in layout bounds.
 *
 * Every case ends on the same question: once nothing is pressing the element, is it back to
 * full size? An element stuck small is the way this effect fails.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalGlintApi::class)
class PressScaleTest {
    private var source by mutableStateOf(MutableInteractionSource())
    private var enabled by mutableStateOf(true)

    @Test
    fun shrinksWhilePressedAndRecovers() =
        runComposeUiTest {
            setPage { Target() }

            val press = press()
            assertScale(PRESSED, "while pressed")

            source.tryEmit(PressInteraction.Release(press))
            assertScale(1f, "after release")
        }

    @Test
    fun cancelledPressRecovers() =
        runComposeUiTest {
            setPage { Target() }

            val press = press()
            source.tryEmit(PressInteraction.Cancel(press))
            assertScale(1f, "after cancel")
        }

    @Test
    fun staysPressedUntilTheLastFingerLifts() =
        runComposeUiTest {
            setPage { Target() }

            val first = press()
            val second = press()
            source.tryEmit(PressInteraction.Release(first))
            assertScale(PRESSED, "with one finger still down")

            source.tryEmit(PressInteraction.Release(second))
            assertScale(1f, "after both fingers lifted")
        }

    @Test
    fun recoversWhenTheSourceChangesMidPress() =
        runComposeUiTest {
            setPage { Target() }

            press()
            assertScale(PRESSED, "while pressed")
            source = MutableInteractionSource()
            assertScale(1f, "after the interaction source changed")

            press()
            assertScale(PRESSED, "when pressed through the new source")
        }

    @Test
    fun recoversWhenDisabledMidPress() =
        runComposeUiTest {
            setPage { Target() }

            press()
            assertScale(PRESSED, "while pressed")
            enabled = false
            assertScale(1f, "after being disabled")
        }

    @Test
    fun recoversWhenMovedMidPress() =
        runComposeUiTest {
            var moved by mutableStateOf(false)
            setPage {
                val target = remember { movableContentOf { Target() } }
                if (moved) Box { target() } else target()
            }

            press()
            assertScale(PRESSED, "while pressed")
            moved = true
            assertScale(1f, "after moving to another parent")
        }

    @Test
    fun stillRespondsUnderReducedMotion() =
        runComposeUiTest {
            setPage(MotionPreference(reduceMotion = true)) { Target() }

            val press = press()
            assertScale(PRESSED, "while pressed")
            source.tryEmit(PressInteraction.Release(press))
            assertScale(1f, "after release")
        }

    @Composable
    private fun Target() {
        Box(
            Modifier
                .size(100.dp)
                .pressScale(source, pressedScale = PRESSED, enabled = enabled)
                .background(Color.Red),
        )
    }

    private fun ComposeUiTest.setPage(
        motion: MotionPreference = MotionPreference.Default,
        content: @Composable () -> Unit,
    ) {
        setContent {
            GlintProvider(motion) {
                Box(Modifier.testTag("page").size(100.dp).background(Color.Black)) { content() }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.press(): PressInteraction.Press {
        val press = PressInteraction.Press(Offset.Zero)
        source.tryEmit(press)
        waitForIdle()
        return press
    }

    private fun ComposeUiTest.assertScale(expected: Float, moment: String) {
        waitForIdle()
        val page = onNodeWithTag("page").captureToImage().toPixelMap()
        val red = (0 until page.width).count { x -> page[x, page.height / 2].red > 0.5f }
        assertEquals(expected, red / page.width.toFloat(), absoluteTolerance = 0.03f, message = "wrong scale $moment")
    }

    private companion object {
        const val PRESSED = 0.5f
    }
}
