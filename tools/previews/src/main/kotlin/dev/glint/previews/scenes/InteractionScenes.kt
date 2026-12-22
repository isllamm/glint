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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.interaction.PopDefaults
import dev.glint.compose.interaction.PopSpec
import dev.glint.compose.interaction.pop
import dev.glint.compose.interaction.shake
import dev.glint.compose.interaction.shockwave
import dev.glint.previews.At
import dev.glint.previews.Look
import dev.glint.previews.Scene
import dev.glint.previews.Stage
import dev.glint.previews.tap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val InteractionScenes: List<Scene> =
    listOf(
        Scene(
            name = "pop",
            width = 380,
            height = 230,
            seconds = 5.2f,
            touches =
                tap(0.5f, 73f, 174f) + tap(1.5f, 190f, 174f) + tap(2.5f, 307f, 174f) +
                    tap(3.7f, 73f, 174f) + tap(4.05f, 190f, 174f) + tap(4.4f, 307f, 174f),
        ) { Post() },
        shockwave("shockwave", shaders = true),
        shockwave("shockwave-old-android", shaders = false),
        Scene(
            name = "shake",
            width = 380,
            height = 260,
            seconds = 3.6f,
            // One swing is over in 70 milliseconds, too fast for 25 pictures a second.
            fps = 50,
            touches = tap(0.45f, 190f, 200f) + tap(1.65f, 190f, 200f),
        ) { Login() },
    )

@OptIn(ExperimentalGlintApi::class)
private fun shockwave(name: String, shaders: Boolean) =
    Scene(
        name = name,
        width = 380,
        height = 250,
        seconds = 2.8f,
        touches = tap(0.35f, 112f, 186f) + tap(1.1f, 292f, 92f),
        shaders = shaders,
    ) { Stage { Postcard(Modifier.size(348.dp, 218.dp).clip(RoundedCornerShape(26.dp)).shockwave()) } }

@Composable
private fun Post() {
    Stage {
        Column(
            Modifier
                .size(332.dp, 182.dp)
                .background(Look.Surface, RoundedCornerShape(28.dp))
                .padding(top = 20.dp),
        ) {
            Row(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .background(Brush.linearGradient(listOf(Color(0xFF9FB4FF), Color(0xFF5E6BF0))), RoundedCornerShape(50)),
                    Alignment.Center,
                ) { Text("M", color = Look.Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
                Column {
                    Text("Mira", color = Look.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("5 min ago", color = Look.Muted, fontSize = 12.sp)
                }
            }
            Text(
                "First snow this year. Tea, blanket, done.",
                color = Look.Text,
                fontSize = 14.5.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
            Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 4.dp)) {
                PostAction(HeartShape, 128, Color(0xFFFF4D7A), PopDefaults.Spec)
                PostAction(StarShape, 41, Look.Gold, PopDefaults.Gold)
                PostAction(BookmarkShape, 7, Look.Green, PopDefaults.Mint)
            }
        }
    }
}

@Composable
private fun RowScope.PostAction(
    shape: Path,
    count: Int,
    color: Color,
    spec: PopSpec,
) {
    var on by remember { mutableStateOf(false) }
    Row(
        Modifier.weight(1f).fillMaxHeight().clickable(null, null) { on = !on },
        Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        ActionIcon(shape, on, color, spec, Modifier.size(32.dp))
        Text("${if (on) count + 1 else count}", color = if (on) color else Look.Muted, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/** An outline while [on] is false, filled with [color] after that. */
@OptIn(ExperimentalGlintApi::class)
@Composable
private fun ActionIcon(
    shape: Path,
    on: Boolean,
    color: Color,
    spec: PopSpec,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.pop(on, spec)) {
        scale(size.width, size.height, pivot = Offset.Zero) {
            // The stroke also rounds the corners of the filled shape.
            val line = Stroke(0.085f, join = StrokeJoin.Round, cap = StrokeCap.Round)
            if (on) drawPath(shape, color)
            drawPath(shape, if (on) color else Look.Muted, style = line)
        }
    }
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Login() {
    var mistakes by remember { mutableIntStateOf(0) }
    var isWrong by remember { mutableStateOf(false) }
    // Typing again would clear the error. Here time does.
    At(2.95f) { isWrong = false }
    val border by animateColorAsState(if (isWrong) Alarm else Look.Line, tween(160))
    Stage {
        Column(
            Modifier
                .size(332.dp, 212.dp)
                .background(Look.Surface, RoundedCornerShape(28.dp))
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            Text("Password", color = Look.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(
                Modifier
                    .padding(top = 10.dp)
                    .shake(trigger = mistakes)
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(Look.Ink, RoundedCornerShape(16.dp))
                    .border(1.5.dp, border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 18.dp),
                Arrangement.spacedBy(9.dp),
                Alignment.CenterVertically,
            ) { repeat(8) { Box(Modifier.size(9.dp).background(Look.Text, CircleShape)) } }
            Text(
                if (isWrong) "Wrong password. ${if (mistakes == 1) "2 tries" else "1 try"} left" else "At least 8 characters",
                color = if (isWrong) Alarm else Look.Muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 2.dp, top = 9.dp).weight(1f),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Look.Primary, RoundedCornerShape(16.dp))
                    .clickable(null, null) {
                        mistakes++
                        isWrong = true
                    },
                Alignment.Center,
            ) { Text("Unlock", color = Look.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

private val Alarm = Color(0xFFFF5C72)

/** A picture with straight lines and text, because those show best how the wave bends them. */
@Composable
private fun Postcard(modifier: Modifier = Modifier) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val sea = size.height * 0.64f
            val sun = Offset(size.width * 0.66f, sea - 16.dp.toPx())
            drawRect(Brush.verticalGradient(SkyColors, endY = sea))
            drawCircle(Brush.radialGradient(listOf(Color(0x99FFE9B8), Color(0x00FFE9B8)), sun, 96.dp.toPx()), 96.dp.toPx(), sun)
            drawCircle(Color(0xFFFFF3D2), 27.dp.toPx(), sun)
            drawPath(ridge(sea, 0.5f, 0.32f, 0.44f, 0.3f, 0.47f, 0.58f, 0.63f, 0.6f, 0.52f, 0.43f, 0.5f), Color(0xFF9A3B78))
            drawPath(ridge(sea, 0.42f, 0.5f, 0.4f, 0.56f, 0.6f, 0.64f, 0.64f, 0.64f, 0.63f, 0.56f, 0.48f), Color(0xFF4B1D5C))
            drawRect(Brush.verticalGradient(SeaColors, startY = sea), Offset(0f, sea))
            for (row in 0 until 9) {
                val y = sea + (5f + row * 8.5f).dp.toPx()
                val wide = (30f - row * 1.6f + (row * 37 % 11)).dp.toPx()
                val shift = ((row * 53 % 9) - 4).dp.toPx()
                val color = Color(0xFFFFE2A8).copy(alpha = 0.85f - row * 0.075f)
                drawLine(color, Offset(sun.x + shift - wide, y), Offset(sun.x + shift + wide, y), 2.2.dp.toPx(), StrokeCap.Round)
            }
            drawBoat(Offset(size.width * 0.27f, sea + 17.dp.toPx()), 1.dp.toPx())
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text("Lofoten", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Midnight sun, 68° north", color = Color(0xCCFFFFFF), fontSize = 13.sp)
        }
    }
}

private val SkyColors = listOf(Color(0xFF2A1A5E), Color(0xFF8E3587), Color(0xFFF2696B), Color(0xFFFFB56B))
private val SeaColors = listOf(Color(0xFFE8776F), Color(0xFF7B2F74), Color(0xFF2B1550))

/** Mountains from left to right. Each number is the height of a corner, as a share of the picture. */
private fun DrawScope.ridge(foot: Float, vararg corners: Float) =
    Path().apply {
        moveTo(0f, foot)
        corners.forEachIndexed { i, y -> lineTo(size.width * i / (corners.size - 1), size.height * y) }
        lineTo(size.width, foot)
        close()
    }

private fun DrawScope.drawBoat(at: Offset, dp: Float) {
    fun shape(vararg points: Float) =
        Path().apply {
            moveTo(at.x + points[0] * dp, at.y + points[1] * dp)
            for (i in 2 until points.size step 2) lineTo(at.x + points[i] * dp, at.y + points[i + 1] * dp)
            close()
        }
    drawPath(shape(2f, -46f, 2f, -6f, 26f, -6f), Color.White)
    drawPath(shape(-2f, -40f, -2f, -6f, -19f, -6f), Color(0xFFFFD9C2))
    drawPath(shape(-25f, -3f, 29f, -3f, 20f, 7f, -17f, 7f), Color(0xFF2B1550))
}

// Icons in a square of 1 x 1, drawn here so the previews need no icon library.
private val HeartShape =
    Path().apply {
        moveTo(0.5f, 0.9f)
        cubicTo(0.2f, 0.68f, 0.07f, 0.51f, 0.07f, 0.34f)
        cubicTo(0.07f, 0.2f, 0.17f, 0.11f, 0.29f, 0.11f)
        cubicTo(0.38f, 0.11f, 0.46f, 0.16f, 0.5f, 0.25f)
        cubicTo(0.54f, 0.16f, 0.62f, 0.11f, 0.71f, 0.11f)
        cubicTo(0.83f, 0.11f, 0.93f, 0.2f, 0.93f, 0.34f)
        cubicTo(0.93f, 0.51f, 0.8f, 0.68f, 0.5f, 0.9f)
        close()
    }

private val StarShape =
    Path().apply {
        for (corner in 0 until 10) {
            val radius = if (corner % 2 == 0) 0.44f else 0.21f
            val angle = (corner * 36f - 90f) * PI.toFloat() / 180f
            val x = 0.5f + radius * cos(angle)
            val y = 0.53f + radius * sin(angle)
            if (corner == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

private val BookmarkShape =
    Path().apply {
        moveTo(0.22f, 0.12f)
        lineTo(0.78f, 0.12f)
        lineTo(0.78f, 0.88f)
        lineTo(0.5f, 0.66f)
        lineTo(0.22f, 0.88f)
        close()
    }
