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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.checks.checkOneShotEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalGlintApi::class)
class FoilTest {
    private var light by mutableStateOf(Offset.Zero)

    /** Every pattern, with and without shaders. */
    private fun everyFoil(check: (name: String, shaders: Boolean, spec: FoilSpec) -> Unit) {
        for (shaders in listOf(true, false)) {
            for (pattern in FoilPattern.entries) {
                light = Offset.Zero
                check("$pattern, shaders $shaders", shaders, FoilSpec(pattern))
            }
        }
    }

    /** Orange above, black below, 120 x 120 dp. */
    @Composable
    private fun Picture(modifier: Modifier) {
        Column(modifier) {
            Box(Modifier.size(120.dp, 60.dp).background(Color(0xFFE07A3C)))
            Box(Modifier.size(120.dp, 60.dp).background(Color.Black))
        }
    }

    private val plain: Frame by lazy { Page { Picture(Modifier) }.use { it.frames(count = 1).last() } }

    private fun Color.saturation(): Float = max(red, max(green, blue)) - min(red, min(green, blue))

    @Test
    fun keepsEveryPromiseOfAnEffect() {
        for (pattern in FoilPattern.entries) {
            checkOneShotEffect(
                within = 2f,
                usesShaders = true,
                start = {
                    press(110f, 60f)
                    frames(count = 4)
                    move(20f, 100f)
                    frames(count = 4)
                    release(20f, 100f)
                },
            ) {
                // Turned by a neighbour, so everything outside of the picture would be the foil's fault.
                val tilt = rememberTiltState()
                Box(Modifier.tilt(tilt, TiltSpec(maxAngle = 0f, liftedScale = 1f))) {
                    Picture(Modifier.foil(tilt, FoilSpec(pattern)))
                }
            }
        }
    }

    @Test
    fun showsAQuietSheenAtRestAndAsksForNothing() =
        everyFoil { name, shaders, spec ->
            Page(shaders) { Picture(Modifier.foil({ light }, spec)) }.use { page ->
                val rest = page.frames(count = 4)
                assertNotEquals(plain, rest.last(), "$name: cannot be seen at rest")
                assertEquals(1, rest.distinct().size, "$name: moves without a light that moves")
                assertFalse(page.wantsFrames, "$name: asks for frames at rest")
            }
        }

    @Test
    fun followsTheLightWithoutRecomposing() =
        everyFoil { name, shaders, spec ->
            Page(shaders) { Picture(Modifier.foil({ light }, spec)) }.use { page ->
                val rest = page.frames(count = 2).last()
                val composed = page.compositions
                light = Offset(0.8f, 0.6f)
                assertNotEquals(rest, page.frames(count = 1).last(), "$name: ignores the light")
                assertEquals(composed, page.compositions, "$name: recomposed")
                light = Offset.Unspecified
                assertEquals(rest, page.frames(count = 1).last(), "$name: no light should look like rest")
            }
        }

    @Test
    fun reducedMotionKeepsTheSheenAndHoldsStill() =
        everyFoil { name, shaders, spec ->
            Page(shaders, reduceMotion = true) { Picture(Modifier.foil({ light }, spec)) }.use { page ->
                val rest = page.frames(count = 1).last()
                assertNotEquals(plain, rest, "$name: disappeared")
                light = Offset(0.8f, 0.6f)
                assertEquals(rest, page.frames(count = 1).last(), "$name: moved")
            }
        }

    @Test
    fun turnedOffItLeavesThePictureAlone() =
        everyFoil { name, shaders, spec ->
            Page(shaders) { Picture(Modifier.foil({ light }, spec, enabled = false)) }.use { page ->
                assertEquals(plain, page.frames(count = 1).last(), name)
            }
        }

    /** The colors are painted over the whole rectangle, so this is where they would leak out. */
    @Test
    fun emptyPartsStayEmpty() =
        everyFoil { name, shaders, spec ->
            light = Offset(-0.9f, -0.9f)
            Page(shaders) {
                Box(Modifier.foil({ light }, spec).size(120.dp).background(Color.Gray, CircleShape))
            }.use { page ->
                val frame = page.frames(count = 1).last()
                val corner = frame.colorAt(page.bounds.left.toInt() + 6, page.bounds.top.toInt() + 6)
                assertEquals(Color.Black, corner, "$name: painted next to the picture")
            }
        }

    @Test
    fun darkPartsStayDarkAndLightPartsTakeColor() =
        everyFoil { name, shaders, spec ->
            light = Offset(0.2f, -0.2f)
            Page(shaders) {
                Column(Modifier.foil({ light }, spec)) {
                    Box(Modifier.size(120.dp, 60.dp).background(Color.White))
                    Box(Modifier.size(120.dp, 60.dp).background(Color.Black))
                }
            }.use { page ->
                val frame = page.frames(count = 1).last()
                var mostColor = 0f
                var brightness = 0f
                for (x in 10 until 230 step 4) {
                    val left = page.bounds.left.toInt() + x
                    for (y in 10 until 110 step 10) {
                        mostColor = max(mostColor, frame.colorAt(left, page.bounds.top.toInt() + y).saturation())
                        val dark = frame.colorAt(left, page.bounds.top.toInt() + 120 + y)
                        brightness += (dark.red + dark.green + dark.blue) / 3f / (55 * 10)
                    }
                }
                assertTrue(mostColor > 0.1f, "$name: a white card shows no foil, only $mostColor")
                assertTrue(brightness < 0.25f, "$name: black became $brightness, text would be hard to read")
            }
        }

    @Test
    fun isTheSameInRightToLeft() =
        everyFoil { name, shaders, spec ->
            light = Offset(0.7f, 0.1f)
            val (ltr, rtl) =
                listOf(false, true).map { rtl ->
                    Page(shaders, rtl = rtl) { Picture(Modifier.foil({ light }, spec)) }
                        .use { it.frames(count = 1).last() }
                }
            assertEquals(ltr, rtl, name)
        }

    @Test
    fun survivesANewPatternAndComingBack() =
        everyFoil { name, shaders, spec ->
            var used by mutableStateOf(spec.copy(pattern = FoilPattern.entries.first { it != spec.pattern }))
            Page(shaders) { Picture(Modifier.foil({ light }, used)) }.use { page ->
                val other = page.frames(count = 1).last()
                used = spec
                val wanted = page.frames(count = 2).last()
                assertNotEquals(other, wanted, "$name: still shows the old pattern")
                page.present = false
                page.frames(count = 2)
                page.present = true
                assertEquals(wanted, page.frames(count = 2).last(), "$name: looks different after coming back")
            }
        }
}
