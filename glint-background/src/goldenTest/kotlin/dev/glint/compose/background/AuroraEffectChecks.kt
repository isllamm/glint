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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.glint.checks.Page
import dev.glint.checks.checkLoopingEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalGlintApi::class)
class AuroraEffectChecks {
    private val small = Modifier.size(96.dp, 60.dp)
    private val everyShaderSetting = listOf(true, false)

    @Test
    fun aurora() =
        checkLoopingEffect(usesShaders = true) { enabled ->
            Box(small.aurora(enabled = enabled))
        }

    @Test
    fun loopsWithoutASeam() {
        val spec = AuroraDefaults.Spec.copy(period = 1.seconds)
        for (shaders in everyShaderSetting) assertLoopsWithoutASeam(shaders) { Box(small.aurora(spec)) }
    }

    @Test
    fun mirrorsInRightToLeftLayouts() {
        for (shaders in everyShaderSetting) assertMirrorsInRtl(shaders) { Box(small.aurora()) }
    }

    /** Text on top of the aurora would become unreadable if the sky left together with the light. */
    @Test
    fun theSkyStaysWhenTheLightIsOff() {
        val sky = AuroraDefaults.Spec.background
        for (shaders in everyShaderSetting) {
            Page(shaders = shaders) { Box(small.aurora(enabled = false)) }.use { page ->
                assertTrue(page.centerOf(page.frames(1).last()) differenceTo sky < 0.005f)
            }
        }
    }

    /** A trace of haze may reach the bottom. A sky that is drawn by mistake would turn it black. */
    @Test
    fun aTransparentSkyLeavesThePageAlone() {
        val spec = AuroraDefaults.Daylight.copy(background = Color.Transparent)
        for (shaders in everyShaderSetting) {
            Page(shaders = shaders, background = Color.White) { Box(small.aurora(spec)) }.use { page ->
                val frame = page.frames(1).last()
                val bottom = page.bounds.bottom.toInt() - 2
                for (x in page.bounds.left.toInt() until page.bounds.right.toInt() step 5) {
                    val left = frame.colorAt(x, bottom)
                    assertTrue(left differenceTo Color.White < 0.1f, "was $left at $x (shaders: $shaders)")
                }
            }
        }
    }

    /** `intensity = 0` is a still picture of the sky, not an invisible animation. */
    @Test
    fun noLightIsJustTheSky() {
        val spec = AuroraDefaults.Spec.copy(intensity = 0f)
        Page { Box(small.aurora(spec)) }.use { page ->
            assertEquals(1, page.frames(4, step = 300).distinct().size)
        }
    }
}
