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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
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
import dev.glint.compose.core.GlintProvider
import dev.glint.compose.core.MotionPreference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Checks where the highlight lands, in real pixels.
 *
 * The page is black on purpose. The highlight is translucent white, so on a white page a
 * highlight painted in the wrong place is invisible, which is how the original leak went
 * unnoticed. Reduced motion holds the band mid-sweep, so every capture is repeatable.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalGlintApi::class)
class ShimmerDrawingTest {
    @Test
    fun highlightStaysInsideTheElement() =
        runComposeUiTest {
            setPage {
                Box(
                    Modifier
                        .padding(top = 90.dp)
                        .size(200.dp, 20.dp)
                        .background(Color.Red)
                        .shimmer(),
                )
            }

            val page = capturePage()
            val rowsAbove = page.height * 85 / 200
            val rowsBelow = page.height * 115 / 200 until page.height
            val leaked =
                ((0 until rowsAbove) + rowsBelow).sumOf { y ->
                    (0 until page.width).count { x -> page[x, y] != Color.Black }
                }

            assertEquals(0, leaked, "shimmer painted $leaked pixels outside its own bounds")
            assertTrue(
                page[page.width / 2, page.height / 2].green > 0f,
                "no highlight inside the element, so the check above proves nothing",
            )
        }

    @Test
    fun highlightFollowsTheSkeletonShape() =
        runComposeUiTest {
            setPage {
                Box(
                    Modifier
                        .size(200.dp)
                        .skeleton(CircleShape, Color.Red)
                        .shimmer(ShimmerSpec(angle = 0f, bandWidthFraction = 3f)),
                )
            }

            val page = capturePage()
            assertEquals(Color.Black, page[2, 2], "shimmer painted over the skeleton's cut-off corner")
            assertTrue(page[page.width / 2, page.height / 2].green > 0f, "no highlight inside the skeleton")
        }

    @Test
    fun highlightIsCentredHalfWayThroughTheSweep() =
        runComposeUiTest {
            setPage {
                Box(Modifier.size(200.dp).shimmer(ShimmerSpec(angle = 0f, bandWidthFraction = 0.4f)))
            }

            val page = capturePage()
            val brightest = (0 until page.width).maxBy { x -> page[x, page.height / 2].red }
            assertEquals(0.5f, brightest / page.width.toFloat(), absoluteTolerance = 0.03f)
        }

    private fun ComposeUiTest.setPage(content: @Composable () -> Unit) =
        setContent {
            GlintProvider(MotionPreference(reduceMotion = true)) {
                Box(Modifier.testTag("page").size(200.dp).background(Color.Black)) { content() }
            }
        }

    private fun ComposeUiTest.capturePage(): PixelMap = onNodeWithTag("page").captureToImage().toPixelMap()
}
