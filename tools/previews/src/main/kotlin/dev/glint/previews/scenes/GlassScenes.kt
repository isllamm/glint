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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.surface.GlassState
import dev.glint.compose.surface.LiquidGlassDefaults
import dev.glint.compose.surface.LiquidGlassSpec
import dev.glint.compose.surface.behindGlass
import dev.glint.compose.surface.liquidGlass
import dev.glint.compose.surface.rememberGlassState
import dev.glint.previews.Scene
import dev.glint.previews.rememberSceneTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val LoopSeconds = 6f

val GlassScenes: List<Scene> =
    listOf(
        Scene("liquid-glass", 400, 260, seconds = LoopSeconds) { DropOverAPage() },
        Scene("liquid-glass-old-android", 400, 260, seconds = LoopSeconds, shaders = false) { DropOverAPage() },
        // Every ready-made look, to compare them by eye.
        Scene("liquid-glass-looks", 400, 520, seconds = 0.2f, gifWidth = 1200, still = true, kept = false) { Looks() },
        Scene("liquid-glass-looks-old", 400, 520, seconds = 0.2f, gifWidth = 1200, still = true, shaders = false) { Looks() },
    )

private val Covers =
    listOf(
        listOf(Color(0xFFFF6B6B), Color(0xFFFFC46B)),
        listOf(Color(0xFF4F7CFF), Color(0xFF7BE0FF)),
        listOf(Color(0xFF12B886), Color(0xFFC0F26B)),
        listOf(Color(0xFF8A4FFF), Color(0xFFFF7BD5)),
        listOf(Color(0xFF14171F), Color(0xFF5C6784)),
        listOf(Color(0xFFFFFFFF), Color(0xFFDDE6F5)),
    )

private val Paper = Color(0xFFF4F1EA)
private val Ink = Color(0xFF1B1D24)

/** A lens and a bar over a page that scrolls. Repeats after [seconds]. */
@OptIn(ExperimentalGlintApi::class)
@Composable
internal fun DropOverAPage(width: Dp = 400.dp, seconds: Float = LoopSeconds) =
    Box(Modifier.fillMaxSize()) {
        val glass = rememberGlassState()
        val time = rememberSceneTime()

        fun turn(times: Int = 1) = 2 * PI.toFloat() * times * time.floatValue / seconds
        Box(Modifier.fillMaxSize().behindGlass(glass).background(Paper)) {
            Page(Modifier.offset { IntOffset(0, (-64.dp.toPx() * (1f - cos(turn()))).roundToInt()) })
        }
        Box(
            Modifier
                .offset {
                    val middle = (width - 112.dp).toPx() / 2f
                    val x = middle + (middle - 28.dp.toPx()) * sin(turn() + 0.6f)
                    val y = 44.dp.toPx() + 22.dp.toPx() * cos(turn(2))
                    IntOffset(x.roundToInt(), y.roundToInt())
                }.size(112.dp)
                .pane(glass, CircleShape, LiquidGlassDefaults.Lens),
        )
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .size(width * 0.725f, 58.dp)
                .pane(glass, CircleShape),
            Arrangement.SpaceEvenly,
            Alignment.CenterVertically,
        ) { listOf("Home", "Search", "You").forEach { Text(it, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) } }
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Looks() =
    Box(Modifier.fillMaxSize()) {
        val glass = rememberGlassState()
        Page(Modifier.fillMaxSize().behindGlass(glass).background(Paper))
        Box(Modifier.offset(20.dp, 24.dp).size(120.dp).pane(glass, CircleShape, LiquidGlassDefaults.Lens))
        Label("Clear", Modifier.offset(170.dp, 110.dp).size(200.dp, 64.dp).pane(glass, CircleShape))
        val card = RoundedCornerShape(28.dp)
        Label("Frosted", Modifier.offset(30.dp, 215.dp).size(340.dp, 90.dp).pane(glass, card, LiquidGlassDefaults.Frosted))
        val tile = RoundedCornerShape(36.dp)
        Label("Smoked", Modifier.offset(30.dp, 340.dp).size(150.dp).pane(glass, tile, LiquidGlassDefaults.Smoked))
        val leaf = RoundedCornerShape(8.dp, 40.dp, 8.dp, 40.dp)
        Label("Clear", Modifier.offset(215.dp, 370.dp).size(150.dp, 90.dp).pane(glass, leaf))
    }

@OptIn(ExperimentalGlintApi::class)
private fun Modifier.pane(
    glass: GlassState,
    shape: Shape,
    spec: LiquidGlassSpec = LiquidGlassDefaults.Spec,
) = shadow(10.dp, shape).liquidGlass(glass, shape, spec)

/** Letters and hard color edges, because that is where bent light shows best. */
@Composable
private fun Page(modifier: Modifier) =
    Column(modifier.wrapContentHeight(Alignment.Top, unbounded = true).padding(14.dp), Arrangement.spacedBy(12.dp)) {
        Text(
            "Light bends at the edge of a drop, so the world inside it looks squeezed together.",
            color = Ink,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 31.sp,
        )
        Covers.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                row.forEach { colors ->
                    Box(Modifier.weight(1f).height(110.dp).background(Brush.linearGradient(colors), RoundedCornerShape(18.dp)))
                }
            }
        }
    }

@Composable
private fun Label(text: String, modifier: Modifier) =
    Box(modifier, Alignment.Center) { Text(text, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold) }
