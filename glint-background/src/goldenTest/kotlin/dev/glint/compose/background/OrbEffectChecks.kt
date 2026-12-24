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
package dev.glint.compose.background

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.checks.checkLoopingEffect
import dev.glint.compose.core.EffectFrames
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
class OrbEffectChecks {
    private val ball = Modifier.size(96.dp)
    private val everyShaderSetting = listOf(true, false)

    /** Average brightness of the whole page. */
    private fun Frame.brightness(): Float {
        var sum = 0f
        var count = 0
        for (y in 0 until height step 3) {
            for (x in 0 until width step 3) {
                val color = colorAt(x, y)
                sum += (color.red + color.green + color.blue) / 3f
                count++
            }
        }
        return sum / count
    }

    @Test
    fun orb() =
        checkLoopingEffect(usesShaders = true) { enabled ->
            Box(ball.orb(enabled = enabled))
        }

    /** The halo is brightest when someone shouts. Nothing of it may be cut off by the element. */
    @Test
    fun theHaloEndsInsideTheElement() {
        val spec = OrbDefaults.Spec.copy(glow = 1f)
        for (shaders in everyShaderSetting) {
            for (background in listOf(Color.Black, Color.White)) {
                Page(shaders = shaders, background = background) { Box(ball.orb({ 1f }, spec)) }.use { page ->
                    val frame = page.frames(count = 40, step = 40).last()
                    val row =
                        page.bounds.center.y
                            .toInt()
                    val column =
                        page.bounds.center.x
                            .toInt()
                    val edges =
                        listOf(
                            frame.colorAt(page.bounds.left.toInt(), row),
                            frame.colorAt(page.bounds.right.toInt() - 1, row),
                            frame.colorAt(column, page.bounds.top.toInt()),
                            frame.colorAt(column, page.bounds.bottom.toInt() - 1),
                        )
                    for (edge in edges) {
                        assertTrue(edge differenceTo background < 0.006f, "the halo ends at $edge (shaders: $shaders)")
                    }
                }
            }
        }
    }

    @Test
    fun loopsWithoutASeam() {
        val spec = OrbDefaults.Spec.copy(period = 1.seconds)
        for (shaders in everyShaderSetting) assertLoopsWithoutASeam(shaders) { Box(ball.orb(spec = spec)) }
    }

    @Test
    fun aVoiceMakesItBrighterWithoutRecomposing() {
        for (shaders in everyShaderSetting) {
            var level by mutableFloatStateOf(0f)
            Page(shaders = shaders) { Box(ball.orb({ level })) }.use { page ->
                val quiet = page.frames(1).last().brightness()
                val composed = page.compositions
                level = 1f
                val loud = page.frames(count = 30).last().brightness()
                assertTrue(loud > 1.25f * quiet, "went from $quiet to $loud (shaders: $shaders)")
                assertEquals(composed, page.compositions)
            }
        }
    }

    /** A leftover of the voice would change every later loop, and nobody would know why. */
    @Test
    fun afterTheVoiceTheIdleLoopIsExactlyTheOldOne() {
        for (shaders in everyShaderSetting) {
            var level by mutableFloatStateOf(0f)
            val silent = Page(shaders = shaders) { Box(ball.orb()) }
            val spokenTo = Page(shaders = shaders) { Box(ball.orb({ level })) }
            assertEquals(silent.frames(3), spokenTo.frames(3))
            level = 0.9f
            assertFalse(silent.frames(10).last() == spokenTo.frames(10).last())
            level = 0f
            silent.frames(count = 60, step = 50)
            spokenTo.frames(count = 60, step = 50)
            assertEquals(silent.frames(3), spokenTo.frames(3), "shaders: $shaders")
            silent.close()
            spokenTo.close()
        }
    }

    @Test
    fun aBrokenMicrophoneLooksLikeSilence() {
        for (shaders in everyShaderSetting) {
            val silent = Page(shaders = shaders) { Box(ball.orb()) }.use { it.frames(4) }
            for (level in listOf(Float.NaN, Float.NEGATIVE_INFINITY, -5f)) {
                val broken = Page(shaders = shaders) { Box(ball.orb({ level })) }.use { it.frames(4) }
                assertEquals(silent, broken, "level $level, shaders: $shaders")
            }
        }
    }

    /** People who switched motion off still need to see that they are being heard. */
    @Test
    fun underReducedMotionOnlyTheLightFollowsTheVoice() {
        for (shaders in everyShaderSetting) {
            var level by mutableFloatStateOf(0f)
            Page(shaders = shaders, reduceMotion = true) { Box(ball.orb({ level })) }.use { page ->
                val quiet = page.frames(3).last()
                assertFalse(page.wantsFrames, "asks for frames while nobody speaks")

                level = 1f
                val loud = page.frames(count = 80).last()
                assertTrue(loud.brightness() > 1.1f * quiet.brightness(), "does not react (shaders: $shaders)")
                assertFalse(page.wantsFrames, "asks for frames while the voice stays the same")

                level = 0f
                assertEquals(quiet, page.frames(count = 200).last(), "does not return (shaders: $shaders)")
                assertFalse(page.wantsFrames, "asks for frames after the voice")
            }
        }
    }

    /** Glass in a menu or a dialog cannot see by itself that the light is still changing. */
    @Test
    fun underReducedMotionGlassInAnotherWindowHearsOfTheLight() {
        var level by mutableFloatStateOf(0f)
        Page(reduceMotion = true) { Box(ball.orb({ level })) }.use { page ->
            page.frames(3)
            EffectFrames.watchers++
            try {
                level = 1f
                page.frames(3)
                var news = 0
                val watching = Snapshot.registerApplyObserver { _, _ -> news++ }
                page.frames(4)
                watching.dispose()
                assertTrue(news > 0, "nobody hears that the light goes on changing")
            } finally {
                EffectFrames.watchers--
            }
        }
    }

    @Test
    fun itIsRoundInAnElementOfAnyShape() {
        for (shaders in everyShaderSetting) {
            Page(shaders = shaders) { Box(Modifier.size(150.dp, 60.dp).orb({ 1f })) }.use { page ->
                val frame = page.frames(count = 30).last()
                val row =
                    page.bounds.center.y
                        .toInt()
                // The ball fits into the 60 dp of height, so everything further than 30 dp is free.
                val outside =
                    page.bounds.center.x
                        .toInt() - 31 * Page.Scale
                for (x in page.bounds.left.toInt()..outside step 4) assertEquals(Color.Black, frame.colorAt(x, row))
                assertTrue(page.centerOf(frame) differenceTo Color.Black > 0.3f)
            }
        }
    }
}
