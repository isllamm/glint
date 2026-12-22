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
package dev.glint.compose.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReusableContent
import androidx.compose.runtime.ReusableContentHost
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderSupport
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The parts that hold on to layers, on a real iOS runtime: they come, change and go. A layer that is used
 * after it was given back crashes there, and only leaks on the desktop.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalGlintApi::class)
class LiquidGlassLifeTest {
    @Test
    fun comesChangesAndGoesWithShaders() = comesChangesAndGoes(ShaderSupport.Full)

    @Test
    fun comesChangesAndGoesWithoutShaders() = comesChangesAndGoes(ShaderSupport.Unsupported("turned off by the test"))

    private fun comesChangesAndGoes(support: ShaderSupport) =
        runComposeUiTest {
            var pane by mutableStateOf(true)
            var picture by mutableStateOf(true)
            var spec by mutableStateOf(LiquidGlassDefaults.Spec)
            setContent {
                CompositionLocalProvider(LocalShaderSupport provides support) {
                    val glass = rememberGlassState()
                    Box(Modifier.testTag("page").size(200.dp, 120.dp).background(Color.Black)) {
                        if (picture) {
                            Row(Modifier.behindGlass(glass)) {
                                Box(Modifier.width(100.dp).fillMaxHeight().background(Color.Red))
                                Box(Modifier.width(100.dp).fillMaxHeight().background(Color.Blue))
                            }
                        }
                        if (pane) Box(Modifier.offset(10.dp, 20.dp).size(80.dp).liquidGlass(glass, CircleShape, spec))
                    }
                }
            }
            assertTrue(page().at(50, 60).run { red > 0.8f && blue < 0.4f }, "the glass does not show the red behind it")

            for (next in listOf(LiquidGlassDefaults.Lens, LiquidGlassDefaults.Frosted, LiquidGlassDefaults.Smoked)) {
                spec = next
                assertTrue(page().at(50, 60).red > 0.3f, "lost the picture with $next")
            }
            pane = false
            assertTrue(page().at(50, 60).run { red > 0.95f && blue < 0.05f }, "something is left of the glass")
            pane = true
            spec = LiquidGlassDefaults.Spec
            assertTrue(page().at(50, 60).red > 0.8f, "the glass did not come back")
            picture = false
            assertTrue(page().at(50, 60).run { red < 0.4f && green < 0.4f }, "shows a picture that is gone")
            picture = true
            assertTrue(page().at(50, 60).red > 0.8f, "did not notice that the picture is back")
        }

    /** Lists keep rows for later and give them new content. */
    @Test
    fun canBeReusedForAnotherPicture() =
        runComposeUiTest {
            var shown by mutableStateOf(true)
            var second by mutableStateOf(false)
            setContent {
                val red = rememberGlassState()
                val blue = rememberGlassState()
                Box(Modifier.testTag("page").size(200.dp, 120.dp).background(Color.Black)) {
                    Box(Modifier.size(200.dp, 60.dp).behindGlass(red).background(Color.Red))
                    Box(
                        Modifier
                            .offset(y = 60.dp)
                            .size(200.dp, 60.dp)
                            .behindGlass(blue)
                            .background(Color.Blue),
                    )
                    ReusableContentHost(shown) {
                        ReusableContent(second) {
                            val y = if (second) 70.dp else 10.dp
                            Box(Modifier.offset(80.dp, y).size(40.dp).liquidGlass(if (second) blue else red))
                        }
                    }
                }
            }
            assertTrue(page().at(100, 30).run { red > 0.8f && green > 0.05f }, "no glass over the red picture")
            shown = false
            waitForIdle()
            second = true
            waitForIdle()
            shown = true
            assertTrue(page().at(100, 90).run { blue > 0.8f && green > 0.05f }, "no glass over the blue picture")
            assertTrue(page().at(100, 30).run { red > 0.95f && green < 0.05f }, "the old glass is still there")
        }

    private fun ComposeUiTest.page(): PixelMap {
        waitForIdle()
        return onNodeWithTag("page").captureToImage().toPixelMap()
    }

    private fun PixelMap.at(x: Int, y: Int): Color = this[width * x / 200, height * y / 120]
}
