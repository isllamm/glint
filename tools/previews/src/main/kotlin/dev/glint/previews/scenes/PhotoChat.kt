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

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.surface.disintegrate
import dev.glint.previews.Look
import dev.glint.previews.Stage
import dev.glint.previews.rememberSceneTime
import kotlin.math.roundToInt

/** A photo is deleted, the chat closes the gap, and the photo is sent again so the loop starts over. */
@OptIn(ExperimentalGlintApi::class)
@Composable
internal fun ChatWithAPhoto() =
    Stage {
        val time = rememberSceneTime()

        fun part(from: Float, seconds: Float) = ((time.floatValue - from) / seconds).coerceIn(0f, 1f)

        fun eased(from: Float, seconds: Float) = FastOutSlowInEasing.transform(part(from, seconds))
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 10.dp), Arrangement.spacedBy(7.dp)) {
            Bubble("How was the hike?")
            Photo(
                Modifier
                    .align(Alignment.End)
                    .takesUp { 1f - eased(2.1f, 0.35f) + eased(3.0f, 0.35f) }
                    .graphicsLayer {
                        val back = eased(3.1f, 0.4f)
                        val shown = if (time.floatValue < 3f) 1f else back
                        alpha = shown
                        scaleX = 0.9f + 0.1f * shown
                        scaleY = scaleX
                        transformOrigin = TransformOrigin(1f, 1f)
                    }.disintegrate { if (time.floatValue < 3f) part(0.7f, 1.35f) else 0f },
            )
            Bubble("Wow, is that the lake?", mine = false)
            Bubble("Yes! Four hours up", mine = true)
        }
    }

/** Gives this element only a part of its height, so what is below it moves up. */
private fun Modifier.takesUp(part: () -> Float) =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, (placeable.height * part()).roundToInt()) { placeable.place(0, 0) }
    }

@Composable
private fun ColumnScope.Bubble(text: String, mine: Boolean = false) =
    Box(
        Modifier
            .align(if (mine) Alignment.End else Alignment.Start)
            .background(if (mine) Color(0xFF3D4BC8) else Look.Surface, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(text, color = Look.Text, fontSize = 14.sp)
    }

@Composable
private fun Photo(modifier: Modifier) =
    Box(modifier.size(196.dp, 118.dp).clip(RoundedCornerShape(16.dp))) {
        Canvas(Modifier.fillMaxSize()) { scale(size.width / 196f, pivot = Offset.Zero) { mountains() } }
        Text(
            "18:42",
            Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 1.dp),
            Color.White,
            fontSize = 10.sp,
        )
    }

/** Sunset over a mountain lake, 196 by 118 units. */
private fun DrawScope.mountains() {
    val sky = listOf(Color(0xFF2B2A6B), Color(0xFF8A3F9E), Color(0xFFF0687F), Color(0xFFFFC27A))
    drawRect(Brush.verticalGradient(sky, 0f, 78f), size = Size(196f, 118f))
    drawCircle(Brush.radialGradient(listOf(Color(0xCCFFE9B0), Color.Transparent), Offset(128f, 56f), 44f), 44f, Offset(128f, 56f))
    drawCircle(Color(0xFFFFF0C9), 11f, Offset(128f, 56f))
    ridge(Color(0xFF7C4A9C), 78f, 0f to 58f, 26f to 40f, 48f to 54f, 78f to 26f, 104f to 56f, 146f to 48f, 172f to 34f, 196f to 50f)
    ridge(Color(0xFF45307C), 78f, 0f to 66f, 30f to 54f, 54f to 66f, 92f to 52f, 122f to 70f, 160f to 56f, 196f to 68f)
    // The lake mirrors the sky, with one bright path under the sun.
    drawRect(Brush.verticalGradient(listOf(Color(0xFFF58A86), Color(0xFF6A3F9C), Color(0xFF241E5C)), 77f, 118f), Offset(0f, 77f), Size(196f, 41f))
    for (i in 0 until 9) {
        val width = 22f - i * 1.1f + if (i % 2 == 0) 8f else 0f
        drawRect(Color(0xFFFFE3AE).copy(alpha = 0.75f - i * 0.07f), Offset(128f - width / 2f, 80f + i * 4f), Size(width, 1.6f))
    }
    ridge(Color(0xFF17123F), 118f, 0f to 88f, 18f to 84f, 40f to 98f, 70f to 108f, 104f to 116f, 110f to 118f)
    for ((x, height) in listOf(8f to 34f, 20f to 26f, 31f to 30f, 44f to 18f)) {
        val foot = 92f + x * 0.22f
        ridge(Color(0xFF17123F), foot + 4f, x - 6f to foot, x to foot - height, x + 6f to foot)
    }
}

private fun DrawScope.ridge(color: Color, bottom: Float, vararg points: Pair<Float, Float>) {
    val path = Path()
    path.moveTo(points.first().first, bottom)
    for ((x, y) in points) path.lineTo(x, y)
    path.lineTo(points.last().first, bottom)
    path.close()
    drawPath(path, color)
}
