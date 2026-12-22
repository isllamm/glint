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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** A collectible card, 220 by 308 units, drawn entirely in code so the repo needs no pictures. */
@Composable
internal fun MothCard(width: Dp, modifier: Modifier = Modifier) {
    val unit = width / 220
    Box(modifier.size(width, width * 1.4f).clip(RoundedCornerShape(unit * 14))) {
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / 220f, pivot = Offset.Zero) {
                night()
                moon()
                mothSide()
                scale(-1f, 1f, Offset(110f, 0f)) { mothSide() }
                mothBody()
                hills()
                frame()
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = unit * 18, vertical = unit * 15)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
                Text("Lunara", color = Cream, fontSize = (23 * unit.value).sp, fontWeight = FontWeight.Bold)
                Text("07 / 40", color = Cream.copy(alpha = 0.75f), fontSize = (11 * unit.value).sp)
            }
            Row(Modifier.fillMaxWidth().padding(top = unit * 3), Arrangement.SpaceBetween) {
                Stat("Glow", "94", unit)
                Stat("Wing", "128", unit)
                Stat("Hush", "71", unit)
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, unit: Dp) =
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(unit * 3)) {
        Text(label, color = Cream.copy(alpha = 0.7f), fontSize = (10.5f * unit.value).sp)
        Text(value, color = Cream, fontSize = (13 * unit.value).sp, fontWeight = FontWeight.Bold)
    }

private val Cream = Color(0xFFFFF1D8)

private fun DrawScope.night() {
    drawRect(
        Brush.verticalGradient(
            0f to Color(0xFF1A1250),
            0.28f to Color(0xFF4A2690),
            0.52f to Color(0xFFB0479B),
            0.70f to Color(0xFFFF8A7A),
            0.80f to Color(0xFFFFC27A),
            startY = 0f,
            endY = 308f,
        ),
        size = Size(220f, 308f),
    )
    val random = Random(21)
    repeat(54) {
        val x = 8f + random.nextFloat() * 204f
        // Squared, so there are more of them high up in the sky.
        val y = 8f + random.nextFloat() * random.nextFloat() * 190f
        val size = random.nextFloat()
        drawCircle(Color.White.copy(alpha = 0.35f + 0.6f * size), radius = 0.4f + 0.7f * size * size, center = Offset(x, y))
    }
}

private fun DrawScope.moon() {
    val center = Offset(110f, 112f)
    drawCircle(
        Brush.radialGradient(
            0.45f to Color(0x99FFE3B0),
            1f to Color(0x00FFE3B0),
            center = center,
            radius = 118f,
        ),
        radius = 118f,
        center = center,
    )
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFFFF9EA),
            0.7f to Color(0xFFFFE6B8),
            1f to Color(0xFFFFCB8E),
            center = Offset(94f, 92f),
            radius = 96f,
        ),
        radius = 64f,
        center = center,
    )
    for (crater in Craters) {
        drawCircle(Color(0x22B86A4A), radius = crater[2], center = Offset(crater[0], crater[1]))
    }
    val gold = Color(0xFFFFE2A6)
    drawCircle(gold.copy(alpha = 0.75f), radius = 78f, center = center, style = Stroke(0.9f))
    for (i in 0 until 60) {
        val angle = i / 60f * 2 * PI.toFloat()
        val long = i % 5 == 0
        val from = 82f
        val to = if (long) 89f else 85.5f
        drawLine(
            gold.copy(alpha = if (long) 0.9f else 0.55f),
            Offset(center.x + from * cos(angle), center.y + from * sin(angle)),
            Offset(center.x + to * cos(angle), center.y + to * sin(angle)),
            strokeWidth = if (long) 1.3f else 0.8f,
            cap = StrokeCap.Round,
        )
    }
}

private val Craters =
    listOf(
        floatArrayOf(84f, 78f, 9f),
        floatArrayOf(138f, 70f, 6f),
        floatArrayOf(74f, 132f, 7f),
        floatArrayOf(142f, 150f, 10f),
        floatArrayOf(112f, 62f, 4f),
    )

private val UpperWing =
    Path().apply {
        moveTo(112f, 100f)
        cubicTo(128f, 66f, 160f, 44f, 196f, 40f)
        cubicTo(206f, 39f, 208f, 47f, 203f, 54f)
        cubicTo(191f, 74f, 188f, 92f, 184f, 112f)
        cubicTo(180f, 126f, 160f, 132f, 138f, 131f)
        cubicTo(126f, 130f, 116f, 126f, 112f, 122f)
        close()
    }

private val LowerWing =
    Path().apply {
        moveTo(112f, 116f)
        cubicTo(130f, 116f, 158f, 120f, 170f, 134f)
        cubicTo(180f, 147f, 170f, 163f, 157f, 171f)
        cubicTo(150f, 176f, 152f, 190f, 160f, 203f)
        cubicTo(166f, 214f, 160f, 224f, 151f, 219f)
        cubicTo(138f, 211f, 135f, 192f, 131f, 178f)
        cubicTo(128f, 166f, 117f, 158f, 112f, 148f)
        close()
    }

private fun DrawScope.wing(
    path: Path,
    root: Offset,
    outer: Brush,
    inner: Brush,
) {
    drawPath(path, outer)
    scale(0.84f, root) { drawPath(path, inner) }
    drawPath(path, Color(0xFFFFF4D2).copy(alpha = 0.85f), style = Stroke(1.1f))
}

private fun DrawScope.mothSide() {
    wing(
        LowerWing,
        Offset(116f, 128f),
        Brush.linearGradient(
            listOf(Color(0xFF3FBFB4), Color(0xFF2B6FC4), Color(0xFF5B3BB5)),
            Offset(112f, 120f),
            Offset(160f, 215f),
        ),
        Brush.linearGradient(
            listOf(Color(0xFFD8FFE9), Color(0xFF6FE3CF), Color(0xFF4AA3E8)),
            Offset(112f, 120f),
            Offset(158f, 200f),
        ),
    )
    wing(
        UpperWing,
        Offset(116f, 110f),
        Brush.linearGradient(
            listOf(Color(0xFF36B6B0), Color(0xFF2563C9), Color(0xFF6A35B8)),
            Offset(112f, 116f),
            Offset(204f, 44f),
        ),
        Brush.linearGradient(
            listOf(Color(0xFFE9FFF0), Color(0xFF7CEBD2), Color(0xFF45A8F0)),
            Offset(112f, 116f),
            Offset(196f, 52f),
        ),
    )
    for (end in Veins) {
        drawLine(
            Color.White.copy(alpha = 0.5f),
            Offset(116f, 110f),
            Offset(end[0], end[1]),
            strokeWidth = 0.7f,
            cap = StrokeCap.Round,
        )
    }
    eye(Offset(163f, 88f), 8f)
    eye(Offset(147f, 146f), 6.4f)
    val antenna =
        Path().apply {
            moveTo(111.5f, 97f)
            cubicTo(116f, 84f, 126f, 76f, 140f, 74f)
        }
    drawPath(antenna, Color(0xFF8A4A5E), style = Stroke(1.5f, cap = StrokeCap.Round))
}

private val Veins =
    listOf(floatArrayOf(188f, 53f), floatArrayOf(182f, 74f), floatArrayOf(175f, 98f), floatArrayOf(164f, 118f))

private fun DrawScope.eye(center: Offset, radius: Float) {
    drawCircle(Color(0xFF2A1A6E), radius, center)
    drawCircle(Color(0xFFFFB35C), radius * 0.74f, center)
    drawCircle(Color(0xFFFF5D8F), radius * 0.5f, center)
    drawCircle(Color.White, radius * 0.24f, center + Offset(-radius * 0.22f, -radius * 0.22f))
}

private fun DrawScope.mothBody() {
    drawOval(
        Brush.verticalGradient(listOf(Color(0xFFFFFBEF), Color(0xFFF3C98C), Color(0xFFB9705A)), 94f, 166f),
        topLeft = Offset(103.5f, 98f),
        size = Size(13f, 66f),
    )
    drawCircle(Color(0xFFFFF7E4), 7.2f, Offset(110f, 101f))
    for (i in 0..4) {
        val y = 122f + i * 8f
        drawLine(Color(0x668A4A3E), Offset(105f, y), Offset(115f, y), strokeWidth = 1.4f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.hills() {
    drawPath(
        Path().apply {
            moveTo(0f, 226f)
            cubicTo(40f, 206f, 70f, 222f, 104f, 228f)
            cubicTo(140f, 234f, 176f, 208f, 220f, 220f)
            lineTo(220f, 308f)
            lineTo(0f, 308f)
            close()
        },
        Brush.verticalGradient(listOf(Color(0xFF8A3F9A), Color(0xFF4A2580)), 208f, 260f),
    )
    drawPath(
        Path().apply {
            moveTo(0f, 246f)
            cubicTo(50f, 228f, 92f, 250f, 130f, 244f)
            cubicTo(166f, 238f, 190f, 232f, 220f, 240f)
            lineTo(220f, 308f)
            lineTo(0f, 308f)
            close()
        },
        Brush.verticalGradient(listOf(Color(0xFF3B1E72), Color(0xFF1B1046)), 232f, 290f),
    )
}

private fun DrawScope.frame() {
    val metal =
        Brush.linearGradient(
            0f to Color(0xFFFBE7B2),
            0.25f to Color(0xFFC08A3E),
            0.5f to Color(0xFFFFF3CF),
            0.75f to Color(0xFFB67B34),
            1f to Color(0xFFF7DC9C),
            start = Offset.Zero,
            end = Offset(220f, 308f),
        )
    drawRoundRect(
        metal,
        topLeft = Offset(3f, 3f),
        size = Size(214f, 302f),
        cornerRadius = CornerRadius(11f),
        style = Stroke(6f),
    )
    drawRoundRect(
        Color(0xAA1A1046),
        topLeft = Offset(6.6f, 6.6f),
        size = Size(206.8f, 294.8f),
        cornerRadius = CornerRadius(8f),
        style = Stroke(1f),
    )
}
