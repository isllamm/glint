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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReusableContent
import androidx.compose.runtime.ReusableContentHost
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderSupport
import kotlin.test.Test
import kotlin.test.assertEquals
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
            val glass = GlassState()
            var pane by mutableStateOf(true)
            var picture by mutableStateOf(true)
            var spec by mutableStateOf(LiquidGlassDefaults.Spec)
            setContent {
                CompositionLocalProvider(LocalShaderSupport provides support) {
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
            assertEquals(1, glass.shownBy.size, "holds on to glass that is gone")
            pane = true
            spec = LiquidGlassDefaults.Spec
            assertTrue(page().at(50, 60).red > 0.8f, "the glass did not come back")
            picture = false
            assertTrue(page().at(50, 60).run { red < 0.4f && green < 0.4f }, "shows a picture that is gone")
            assertEquals(1, glass.shownBy.size, "holds on to a picture that is gone")
            picture = true
            assertTrue(page().at(50, 60).red > 0.8f, "did not notice that the picture is back")
        }

    /** Flat and clear, so the colors of the page can still be told apart behind it. */
    private val addsGreen =
        LiquidGlassSpec(blur = 0.dp, bend = 0.dp, fringe = 0f, shine = 0f, tint = Color.Green.copy(alpha = 0.5f))

    /** Menus, popups and dialogs are windows of their own. Each platform has its own way from one to the other. */
    @Test
    fun showsThePageBehindAPopupAndADialog() =
        runComposeUiTest {
            var window by mutableStateOf("")
            var leftHalf by mutableStateOf(Color.Red)
            setContent {
                val glass = rememberGlassState()
                Row(Modifier.fillMaxSize().behindGlass(glass)) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(leftHalf))
                    Box(Modifier.weight(1f).fillMaxHeight().background(Color.Blue))
                }
                val shape = RoundedCornerShape(4.dp)
                val content = @Composable {
                    Box(Modifier.testTag("pane").size(100.dp, 60.dp).liquidGlass(glass, shape, addsGreen))
                }
                if (window == "popup") Popup(Alignment.Center) { content() }
                if (window == "dialog") Dialog(onDismissRequest = {}) { content() }
            }
            for (next in listOf("popup", "dialog", "popup")) {
                window = next
                leftHalf = Color.Red
                assertTrue(
                    pane().at(50, 60).run { red > 0.3f && green > 0.3f && blue < 0.05f },
                    "$next: no red on the left",
                )
                assertTrue(
                    pane().at(150, 60).run { blue > 0.3f && green > 0.3f && red < 0.05f },
                    "$next: no blue on the right",
                )
                leftHalf = Color.Black
                assertTrue(pane().at(50, 60).run { red < 0.05f && green > 0.3f }, "$next: still shows the old picture")
                window = ""
                waitForIdle()
            }
        }

    private fun ComposeUiTest.pane(): PixelMap {
        waitForIdle()
        return onNodeWithTag("pane").captureToImage().toPixelMap()
    }

    /** Lists keep rows for later and give them new content. */
    @Test
    fun canBeReusedForAnotherPicture() =
        runComposeUiTest {
            val above = GlassState()
            val below = GlassState()
            var shown by mutableStateOf(true)
            var second by mutableStateOf(false)
            setContent {
                Box(Modifier.testTag("page").size(200.dp, 120.dp).background(Color.Black)) {
                    Box(Modifier.size(200.dp, 60.dp).behindGlass(above).background(Color.Red))
                    Box(
                        Modifier
                            .offset(y = 60.dp)
                            .size(200.dp, 60.dp)
                            .behindGlass(below)
                            .background(Color.Blue),
                    )
                    ReusableContentHost(shown) {
                        ReusableContent(second) {
                            val y = if (second) 70.dp else 10.dp
                            Box(Modifier.offset(80.dp, y).size(40.dp).liquidGlass(if (second) below else above))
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
            assertEquals(
                listOf(1, 2),
                listOf(above, below).map { it.shownBy.size },
                "the glass is not where it belongs",
            )
        }

    /** The other way around: the picture gets another state, once on the page and once while it is kept for later. */
    @Test
    fun thePictureCanChangeItsState() =
        runComposeUiTest {
            val first = GlassState()
            val second = GlassState()
            var used by mutableStateOf(first)
            var shown by mutableStateOf(true)
            setContent {
                Box(Modifier.testTag("page").size(200.dp, 120.dp).background(Color.Black)) {
                    ReusableContentHost(shown) {
                        ReusableContent(Unit) {
                            Box(Modifier.fillMaxSize().behindGlass(used).background(Color.Red))
                        }
                    }
                    Box(Modifier.offset(80.dp, 40.dp).size(40.dp).liquidGlass(used, CircleShape, addsGreen))
                }
            }

            fun check(
                what: String,
                inFirst: Int,
                inSecond: Int,
            ) {
                assertTrue(
                    page().at(100, 60).run { green > 0.3f && (red > 0.3f) == shown },
                    "$what: ${page().at(100, 60)}",
                )
                assertEquals(listOf(inFirst, inSecond), listOf(first, second).map { it.shownBy.size }, what)
            }
            check("at first", 2, 0)
            used = second
            check("with another state", 0, 2)
            shown = false
            waitForIdle()
            used = first
            waitForIdle()
            shown = true
            check("with another state after it came back", 2, 0)
        }

    private fun ComposeUiTest.page(): PixelMap {
        waitForIdle()
        return onNodeWithTag("page").captureToImage().toPixelMap()
    }

    private fun PixelMap.at(x: Int, y: Int): Color = this[width * x / 200, height * y / 120]
}
