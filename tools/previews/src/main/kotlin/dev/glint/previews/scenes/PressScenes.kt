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
package dev.glint.previews.scenes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.interaction.pressScale
import dev.glint.previews.Look
import dev.glint.previews.Scene
import dev.glint.previews.Stage
import dev.glint.previews.tap

val PressScenes: List<Scene> =
    listOf(
        Scene(
            name = "press-scale",
            width = 360,
            height = 170,
            seconds = 3f,
            touches = tap(0.4f, 78f, 85f, hold = 0.25f) + tap(1.3f, 180f, 85f, hold = 0.25f) + tap(2.2f, 282f, 85f, hold = 0.25f),
        ) {
            Stage {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Tile("Pay", listOf(Color(0xFF7C8CFF), Color(0xFF4B57D8)))
                    Tile("Send", listOf(Color(0xFFFF8FC4), Color(0xFFD9468B)))
                    Tile("Save", listOf(Color(0xFF7DF0BC), Color(0xFF1FA874)))
                }
            }
        },
    )

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Tile(
    name: String,
    colors: List<Color>,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(86.dp)
            .pressScale(source, pressedScale = 0.86f)
            .background(Brush.verticalGradient(colors), RoundedCornerShape(24.dp))
            .clickable(source, indication = null) { }
            .padding(12.dp),
        Alignment.Center,
    ) {
        Text(name, color = Look.Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}
