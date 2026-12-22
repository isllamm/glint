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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.interaction.pressScale
import dev.glint.compose.particles.confetti
import dev.glint.compose.particles.rememberConfettiState
import dev.glint.previews.Look
import dev.glint.previews.Scene
import dev.glint.previews.Stage
import dev.glint.previews.tap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val ParticleScenes: List<Scene> =
    listOf(
        Scene("confetti", 380, 260, seconds = 5.2f, touches = tap(0.5f, 190f, 215f)) { LevelUp() },
    )

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun LevelUp() {
    val confetti = rememberConfettiState()
    Box(Modifier.fillMaxSize().confetti(confetti)) {
        Stage {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Medal(Modifier.size(84.dp))
                Spacer(Modifier.height(14.dp))
                Text("Level 7 reached", color = Look.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("30 lessons in 30 days. Nice.", color = Look.Muted, fontSize = 14.sp)
                Spacer(Modifier.height(20.dp))
                val interactions = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .pressScale(interactions, pressedScale = 0.94f)
                        .background(Look.Primary, RoundedCornerShape(50))
                        .clickable(interactions, indication = null) { confetti.celebrate() }
                        .padding(horizontal = 28.dp, vertical = 12.dp),
                ) {
                    Text("Claim reward", color = Look.Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** A seal with a soft wavy edge and the number in the middle. */
@Composable
private fun Medal(modifier: Modifier) {
    val edge = remember { Path() }
    Box(modifier, Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            if (edge.isEmpty) {
                for (step in 0..180) {
                    val angle = step / 180f * 2f * PI.toFloat()
                    val radius = size.minDimension / 2f * (0.94f + 0.06f * cos(12f * angle))
                    val at = center + Offset(cos(angle), sin(angle)) * radius
                    if (step == 0) edge.moveTo(at.x, at.y) else edge.lineTo(at.x, at.y)
                }
                edge.close()
            }
            drawPath(edge, Brush.linearGradient(listOf(Color(0xFFFFE08A), Color(0xFFF5A623))))
            drawCircle(Color(0x33FFFFFF), radius = size.minDimension * 0.36f, style = Stroke(2.dp.toPx()))
        }
        Text("7", color = Color(0xFF5A3600), fontSize = 38.sp, fontWeight = FontWeight.Black)
    }
}
