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
package dev.glint.compose.sensors

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.dp
import dev.glint.checks.KeptForLater
import dev.glint.checks.Page
import dev.glint.compose.surface.TiltState
import dev.glint.compose.surface.rememberTiltState
import dev.glint.compose.surface.tilt
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhoneTiltTest {
    private lateinit var tilt: TiltState

    @AfterTest
    fun putThePhoneDown() {
        HandHeldPhone.hasGyroscope = true
        HandHeldPhone.listeners.clear()
    }

    @Composable
    private fun Card(modifier: Modifier = Modifier, enabled: Boolean = true) {
        tilt = rememberTiltState()
        Box(modifier.size(120.dp, 80.dp).phoneTilt(tilt, enabled = enabled).tilt(tilt))
    }

    /** Turns the phone to the left or right for about a third of a second. */
    private fun Page.turnThePhone(speed: Float) =
        repeat(16) {
            HandHeldPhone.turn(speedX = 0f, speedY = speed)
            frames(count = 1, step = 20)
        }

    private val sensorRuns: Boolean get() = HandHeldPhone.listeners.isNotEmpty()

    @Test
    fun leansWithThePhoneAndComesBack() =
        Page { Card() }.use { page ->
            assertEquals(0f, tilt.x)
            page.turnThePhone(speed = 1f)
            assertTrue(tilt.x < -0.4f, "x was ${tilt.x}")
            assertEquals(0f, tilt.lift, "nobody touches it, so it should not be lifted")

            repeat(700) {
                HandHeldPhone.turn(0f, 0f)
                page.frames(count = 1, step = 20)
            }
            assertEquals(0f, tilt.x)
            assertFalse(page.wantsFrames, "a phone that lies still should cost no frames")
        }

    @Test
    fun theFingerWinsOverThePhone() =
        Page { Card() }.use { page ->
            page.press(118f, 40f)
            page.turnThePhone(speed = 1f)
            assertTrue(tilt.x > 0.8f, "should follow the finger, x was ${tilt.x}")
            page.release(118f, 40f)
            page.frames(count = 90)
            assertTrue(tilt.x < -0.4f, "should lean with the phone again, x was ${tilt.x}")
        }

    @Test
    fun theSensorRunsOnlyWhileItIsNeeded() {
        var enabled by mutableStateOf(true)
        var inFront by mutableStateOf(true)
        val scroll = ScrollState(0)
        val window =
            object : WindowInfo {
                override val isWindowFocused: Boolean get() = inFront
            }
        Page {
            CompositionLocalProvider(LocalWindowInfo provides window) {
                Column(Modifier.height(100.dp).verticalScroll(scroll)) {
                    Card(enabled = enabled)
                    Box(Modifier.height(900.dp))
                }
            }
        }.use { page ->
            fun after(change: () -> Unit): Boolean {
                change()
                page.frames(count = 3)
                return sensorRuns
            }
            assertTrue(sensorRuns, "should run on the screen")
            assertFalse(after { enabled = false }, "runs although it is switched off")
            assertTrue(after { enabled = true })
            assertFalse(after { inFront = false }, "runs although the app is in the background")
            assertTrue(after { inFront = true })
            assertFalse(after { runBlocking { scroll.scrollTo(400) } }, "runs although it is scrolled away")
            assertTrue(after { runBlocking { scroll.scrollTo(0) } })
            assertFalse(after { page.present = false }, "runs although the card is gone")
        }
    }

    @Test
    fun theSensorStopsWhileAListKeepsTheRowForLater() {
        var shown by mutableStateOf(false)
        Page { KeptForLater(shown) { Card() } }.use { page ->
            assertFalse(sensorRuns, "runs before anybody can see it")
            for (turn in 1..2) {
                shown = true
                page.frames(count = 3)
                assertTrue(sensorRuns, "should run on the screen, time $turn")
                shown = false
                page.frames(count = 3)
                assertFalse(sensorRuns, "runs although the row left, time $turn")
            }
        }
    }

    @Test
    fun switchingItOffPutsTheCardBack() {
        var enabled by mutableStateOf(true)
        Page { Card(enabled = enabled) }.use { page ->
            page.turnThePhone(speed = 1f)
            enabled = false
            page.frames(count = 90)
            assertEquals(0f, tilt.x)
        }
    }

    @Test
    fun reducedMotionNeverStartsTheSensor() = Page(reduceMotion = true) { Card() }.use { assertFalse(sensorRuns) }

    @Test
    fun aPhoneWithoutTheSensorStillAnswersToTouch() {
        HandHeldPhone.hasGyroscope = false
        Page { Card() }.use { page ->
            page.press(118f, 40f)
            page.frames(count = 30)
            assertTrue(tilt.x > 0.8f, "x was ${tilt.x}")
        }
    }

    @Test
    fun leftStaysLeftInRightToLeft() =
        Page(rtl = true) { Card() }.use { page ->
            page.turnThePhone(speed = 1f)
            assertTrue(tilt.x < -0.4f, "x was ${tilt.x}")
        }
}
