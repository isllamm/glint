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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.surface.TiltState
import dev.glint.compose.surface.rememberTiltState
import dev.glint.compose.surface.tilt
import dev.glint.previews.Stage

/** A payment card that turns with the finger. Its shine and its shadow read the same state. */
@OptIn(ExperimentalGlintApi::class)
@Composable
internal fun TiltingPaymentCard() =
    Stage {
        val tilt = rememberTiltState()
        val shape = RoundedCornerShape(20.dp)
        Box(
            Modifier
                .graphicsLayer {
                    translationX = -tilt.x * 16.dp.toPx()
                    translationY = (12.dp - 10.dp * tilt.y + 4.dp * tilt.lift).toPx()
                }.blur(20.dp, BlurredEdgeTreatment.Unbounded)
                .size(250.dp, 150.dp)
                .background(Color(0xFF5140E6).copy(alpha = 0.62f), shape),
        )
        Box(
            Modifier
                .tilt(tilt)
                .size(280.dp, 176.dp)
                .clip(shape)
                .shine(tilt)
                .border(1.dp, Brush.linearGradient(listOf(Color(0x80FFFFFF), Color(0x1AFFFFFF), Color(0x40FFFFFF))), shape),
        ) {
            Canvas(Modifier.fillMaxSize()) { waves() }
            Column(Modifier.fillMaxSize().padding(20.dp), Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Top) {
                    Text("Harbor", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Contactless()
                }
                Chip()
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
                    Column {
                        Text("Lena Hart", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text("•••• 4417", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp)
                    }
                    Text("09/29", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp)
                }
            }
        }
    }

@OptIn(ExperimentalGlintApi::class)
private fun Modifier.shine(tilt: TiltState) =
    drawWithContent {
        drawContent()
        val at = Offset(size.width * (0.5f + 0.5f * tilt.x), size.height * (0.5f + 0.5f * tilt.y))
        drawRect(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.34f * tilt.lift), Color.Transparent),
                center = at,
                radius = size.width * 0.62f,
            ),
            blendMode = BlendMode.Plus,
        )
    }

@Composable
private fun Chip() =
    Canvas(Modifier.size(42.dp, 31.dp)) {
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFFFFE9B0), Color(0xFFD9A347), Color(0xFFF7D78C))),
            cornerRadius = CornerRadius(7.dp.toPx()),
        )
        val line = Color(0x99805A1E)
        val stroke = 1.dp.toPx()
        val third = size.width / 3f
        drawLine(line, Offset(third, 0f), Offset(third, size.height), stroke)
        drawLine(line, Offset(2 * third, 0f), Offset(2 * third, size.height), stroke)
        drawLine(line, Offset(0f, size.height / 2f), Offset(third, size.height / 2f), stroke)
        drawLine(line, Offset(2 * third, size.height / 2f), Offset(size.width, size.height / 2f), stroke)
    }

@Composable
private fun Contactless() =
    Canvas(Modifier.size(20.dp, 24.dp)) {
        for (i in 0..2) {
            val radius = (6 + i * 6).dp.toPx()
            drawArc(
                Color.White.copy(alpha = 0.9f),
                startAngle = -42f,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(-radius + 1.dp.toPx(), size.height / 2f - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }

private fun DrawScope.waves() {
    drawRect(Brush.linearGradient(listOf(Color(0xFF2B2A7A), Color(0xFF5B46E0), Color(0xFFB45CF0))))
    // Thin lines that never cross. Where they come close together they read as a fold in silk.
    for (i in 0..17) {
        val t = i / 17f
        val path =
            Path().apply {
                moveTo(-10f, size.height * (0.50f + 0.62f * t))
                cubicTo(
                    size.width * 0.34f,
                    size.height * (1.02f + 0.22f * t),
                    size.width * 0.50f,
                    size.height * (-0.38f + 0.92f * t),
                    size.width + 10f,
                    size.height * (0.02f + 0.74f * t * t),
                )
            }
        drawPath(path, Color.White.copy(alpha = 0.20f - 0.15f * t), style = Stroke(1.dp.toPx()))
    }
}
