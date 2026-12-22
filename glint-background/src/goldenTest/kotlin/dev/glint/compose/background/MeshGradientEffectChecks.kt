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
import dev.glint.checks.Frame
import dev.glint.checks.Page
import dev.glint.checks.checkLoopingEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalGlintApi::class)
class MeshGradientEffectChecks {
    private val card = Modifier.size(140.dp, 90.dp)
    private val everyShaderSetting = listOf(true, false)

    private fun frameOf(
        spec: MeshGradientSpec,
        shaders: Boolean,
        enabled: Boolean = true,
        look: (Page, Frame) -> Unit,
    ) = Page(shaders = shaders) { Box(card.meshGradient(spec, enabled)) }.use { look(it, it.frames(1).last()) }

    @Test
    fun meshGradient() =
        checkLoopingEffect(usesShaders = true) { enabled ->
            Box(card.meshGradient(enabled = enabled))
        }

    @Test
    fun loopsWithoutASeam() {
        val spec = MeshGradientDefaults.Spec.copy(period = 1.seconds)
        for (shaders in everyShaderSetting) assertLoopsWithoutASeam(shaders) { Box(card.meshGradient(spec)) }
    }

    @Test
    fun mirrorsInRightToLeftLayouts() {
        for (shaders in everyShaderSetting) assertMirrorsInRtl(shaders) { Box(card.meshGradient()) }
    }

    /**
     * The colors take a long way: to OKLab in Kotlin, mixed in the shader, and back to the screen.
     * With one single color, exactly that color has to arrive, whatever its lightness.
     */
    @Test
    fun theColorsYouPassAreTheColorsYouSee() {
        for (color in listOf(Color(0xFF101225), Color(0xFF7A2BD9), Color(0xFFFFD9B8), Color.White, Color.Black)) {
            val spec = MeshGradientSpec(colors = listOf(color, color), warp = 0f, grain = 0f)
            for (shaders in everyShaderSetting) {
                frameOf(spec, shaders) { page, frame ->
                    val seen = page.centerOf(frame)
                    assertTrue(seen differenceTo color < 0.015f, "$color became $seen (shaders: $shaders)")
                }
            }
        }
    }

    @Test
    fun switchedOffOnlyTheFirstColorIsLeft() {
        for (shaders in everyShaderSetting) {
            frameOf(MeshGradientDefaults.Ocean, shaders, enabled = false) { page, frame ->
                val first = MeshGradientDefaults.Ocean.colors.first()
                for (x in listOf(page.bounds.left + 2, page.bounds.center.x, page.bounds.right - 3)) {
                    val seen =
                        frame.colorAt(
                            x.toInt(),
                            page.bounds.center.y
                                .toInt(),
                        )
                    assertTrue(seen differenceTo first < 0.005f, "was $seen")
                }
            }
        }
    }

    /** Older Android must not silently ignore a setting. */
    @Test
    fun everySettingCanBeSeen() {
        val base = MeshGradientDefaults.Spec.copy(warp = 0f, grain = 0f)
        for (shaders in everyShaderSetting) {
            frameOf(base, shaders) { _, plain ->
                frameOf(base.copy(warp = 1f), shaders) { _, folded ->
                    assertTrue(plain.differenceTo(folded) > 0.005f, "warp does nothing (shaders: $shaders)")
                }
                frameOf(base.copy(grain = 1f), shaders) { _, grainy ->
                    assertTrue(plain.differenceTo(grainy) > 0.005f, "grain does nothing (shaders: $shaders)")
                }
            }
        }
    }
}
