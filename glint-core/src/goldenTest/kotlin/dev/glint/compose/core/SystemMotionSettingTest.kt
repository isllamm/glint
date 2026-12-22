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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Most apps will never use [GlintProvider]. The phone's setting has to work for them too. */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalGlintApi::class)
class SystemMotionSettingTest {
    /** Android puts one of these into every composition and sets it to zero under "Remove animations". */
    private class AnimationSpeed(
        speed: Float,
    ) : MotionDurationScale {
        override var scaleFactor by mutableFloatStateOf(speed)
    }

    private fun framesOf(
        node: RecordingEffectNode,
        speed: AnimationSpeed,
        around: @Composable (@Composable () -> Unit) -> Unit = { it() },
        check: (render: () -> Int) -> Unit,
    ) {
        val scene =
            ImageComposeScene(100, 100, coroutineContext = speed) {
                around { Box(Modifier.size(50.dp).then(RecordingEffectElement(node))) }
            }
        var now = 0L
        try {
            check {
                val before = node.frames
                repeat(10) {
                    now += 16_000_000
                    Snapshot.sendApplyNotifications()
                    scene.render(now).close()
                }
                node.frames - before
            }
        } finally {
            scene.close()
        }
    }

    @Test
    fun effectsFollowThePhoneWithoutAnySetup() {
        val speed = AnimationSpeed(1f)
        framesOf(RecordingEffectNode(), speed) { render ->
            assertTrue(render() > 0, "should move while the phone allows it")
            speed.scaleFactor = 0f
            render()
            assertEquals(0, render(), "should have stopped when the person turned animations off")
            speed.scaleFactor = 1f
            render()
            assertTrue(render() > 0, "should move again")
        }
    }

    @Test
    @OptIn(InternalGlintApi::class)
    fun composablesGetTheSameAnswer() {
        val speed = AnimationSpeed(1f)
        var preference by mutableStateOf(MotionPreference.Default)
        val answers = mutableListOf<Boolean>()
        framesOf(
            RecordingEffectNode(),
            speed,
            around = { GlintProvider(preference) { answers += isMotionReduced() } },
        ) { render ->
            render()
            speed.scaleFactor = 0f
            render()
            preference = MotionPreference(reduceMotion = false)
            render()
        }
        assertEquals(listOf(false, true, false), answers)
    }

    /** "Nobody decided" and "motion is fine" look alike, but only the first still listens to the phone. */
    @Test
    fun anAppCanSwitchFromThePhonesSettingToAlwaysOn() {
        var preference by mutableStateOf(MotionPreference.Default)
        framesOf(
            RecordingEffectNode(),
            AnimationSpeed(0f),
            around = { GlintProvider(preference, it) },
        ) { render ->
            assertEquals(0, render())
            preference = MotionPreference(reduceMotion = false)
            render()
            assertTrue(render() > 0, "the running effect missed the change")
        }
    }

    @Test
    fun theAppHasTheLastWord() {
        framesOf(
            RecordingEffectNode(),
            AnimationSpeed(0f),
            around = { GlintProvider(MotionPreference(reduceMotion = false), it) },
        ) { render -> assertTrue(render() > 0) }
        framesOf(
            RecordingEffectNode(),
            AnimationSpeed(1f),
            around = { GlintProvider(MotionPreference(reduceMotion = true), it) },
        ) { render -> assertEquals(0, render()) }
    }
}
