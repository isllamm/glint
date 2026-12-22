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
package dev.glint.previews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** One set of colors, so all the pictures in the README look like one product. */
object Look {
    val Ink = Color(0xFF0A0B0F)
    val Surface = Color(0xFF141821)
    val Line = Color(0xFF232A38)
    val Text = Color(0xFFE6E9F2)
    val Muted = Color(0xFF8A93A6)
    val Primary = Color(0xFF7C8CFF)
    val Gold = Color(0xFFFFCB6B)
    val Green = Color(0xFF5EE6A8)
    val Pink = Color(0xFFFF6FB1)
}

@Composable
fun Stage(
    color: Color = Look.Ink,
    alignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) = Box(Modifier.fillMaxSize().background(color), alignment, content = content)

/** When the recording starts, on the clock of the scene. */
internal val LocalOrigin = staticCompositionLocalOf { 0f }

/** Seconds since the recording started. Slightly negative while the scene warms up. */
@Composable
fun rememberSceneTime(): FloatState {
    val origin = LocalOrigin.current
    val time = remember { mutableFloatStateOf(-1f) }
    LaunchedEffect(origin) { while (true) withFrameNanos { time.floatValue = (it / 1e9 - origin).toFloat() } }
    return time
}

/** Runs [action] once, [seconds] after the recording started. Never use `delay` in a scene: it follows the wall clock. */
@Composable
fun At(
    seconds: Float,
    action: () -> Unit,
) {
    val origin = LocalOrigin.current
    LaunchedEffect(origin, seconds) {
        while (withFrameNanos { it / 1e9 - origin } < seconds) Unit
        action()
    }
}
