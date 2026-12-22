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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.background.AuroraDefaults
import dev.glint.compose.background.OrbDefaults
import dev.glint.compose.background.aurora
import dev.glint.compose.background.orb
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.interaction.pop
import dev.glint.compose.loading.AutoSkeleton
import dev.glint.compose.particles.ConfettiDefaults
import dev.glint.compose.particles.confetti
import dev.glint.compose.particles.rememberConfettiState
import dev.glint.compose.surface.FoilDefaults
import dev.glint.compose.surface.FoilSpec
import dev.glint.compose.surface.TiltDefaults
import dev.glint.compose.surface.foil
import dev.glint.compose.surface.rememberTiltState
import dev.glint.compose.surface.tilt
import dev.glint.compose.text.RollingNumber
import dev.glint.compose.text.TextShineSpec
import dev.glint.compose.text.textShine
import dev.glint.previews.At
import dev.glint.previews.Look
import dev.glint.previews.Scene
import dev.glint.previews.drag
import dev.glint.previews.rememberSceneTime
import dev.glint.previews.tap
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The picture at the top of the README. Everything in it repeats after six seconds, so it never jumps. */
val HeroScenes: List<Scene> =
    listOf(
        Scene(
            "hero",
            width = 880,
            height = 540,
            seconds = 6f,
            touches =
                tap(0.9f, 744f, 384f) +
                    drag(1.8f, 2.8f, 450f to 90f, 556f to 120f, 540f to 250f, 446f to 230f, 470f to 110f) +
                    tap(5.2f, 744f, 384f),
        ) { Bento() },
        // The picture that other sites show next to a link to the repository.
        Scene("social", width = 640, height = 320, seconds = 1.6f, gifWidth = 1280, still = true, kept = false) { LinkPicture() },
    )

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun LinkPicture() =
    Box(Modifier.fillMaxSize().aurora()) {
        Column(Modifier.align(Alignment.CenterStart).padding(start = 40.dp)) {
            Text("Glint", color = Color.White, fontSize = 78.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2.5).sp)
            Text("Beautiful effects", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Medium)
            Text("for Compose", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Medium)
            Text(
                "Android + iOS, one line each",
                Modifier.padding(top = 10.dp),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 14.sp,
            )
        }
        Box(Modifier.align(Alignment.CenterEnd).padding(end = 94.dp), Alignment.Center) {
            val tilt = rememberTiltState()
            LaunchedEffect(tilt) { tilt.tiltTo(0.55f, -0.35f) }
            Fanned(side = -1, FoilDefaults.Glitter)
            Fanned(side = 1, FoilDefaults.Prism)
            MothCard(168.dp, Modifier.tilt(tilt, TiltDefaults.Playful).foil(tilt))
        }
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Fanned(side: Int, spec: FoilSpec) =
    MothCard(
        144.dp,
        Modifier
            .offset(x = 84.dp * side, y = 12.dp)
            .rotate(12f * side)
            .foil({ Offset(0.4f * side, -0.3f) }, spec),
    )

@Composable
private fun Bento() =
    Row(Modifier.fillMaxSize().background(Look.Ink).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Column(Modifier.width(352.dp), Arrangement.spacedBy(12.dp)) {
            NorthernLights(Modifier.fillMaxWidth().height(236.dp))
            Inbox(Modifier.fillMaxWidth().weight(1f))
        }
        Column(Modifier.width(232.dp), Arrangement.spacedBy(12.dp)) {
            Collectible(Modifier.fillMaxWidth().height(336.dp))
            Balance(Modifier.fillMaxWidth().weight(1f))
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) {
            Assistant(Modifier.fillMaxWidth().height(248.dp))
            Like(Modifier.fillMaxWidth().weight(1f))
        }
    }

private val TileShape = RoundedCornerShape(24.dp)

/** One field of the picture, with the line of code that makes it. */
@Composable
private fun Tile(
    code: String,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) = Box(modifier.clip(TileShape).background(Look.Surface).border(1.dp, Look.Line, TileShape)) {
    content()
    Text(
        code,
        Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 12.dp),
        color = Look.Muted,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
    )
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun NorthernLights(modifier: Modifier) =
    Box(modifier.clip(TileShape).aurora(AuroraDefaults.Spec.copy(period = 6.seconds))) {
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text("Glint", color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp)
            Text("Beautiful effects for Compose", color = Color.White.copy(alpha = 0.88f), fontSize = 16.sp)
            Text(
                "Android + iOS, one line each",
                Modifier.padding(top = 3.dp),
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 13.sp,
            )
        }
    }

private class Mail(val from: String, val text: String, val time: String, val colors: List<Color>)

private val Mails =
    listOf(
        Mail("Mona", "The photos from Friday are here", "9:41", listOf(Color(0xFFFFB35C), Color(0xFFFF6F61))),
        Mail("Studio North", "Your table is ready to pick up", "9:12", listOf(Color(0xFF3DB8FF), Color(0xFF2350C9))),
        Mail("Omar", "Coffee tomorrow?", "8:30", listOf(Color(0xFF9BE15D), Color(0xFF1B9C85))),
    )

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Inbox(modifier: Modifier) =
    Tile("AutoSkeleton(loading) { Inbox(mails) }", modifier) {
        var loading by remember { mutableStateOf(true) }
        At(2.6f) { loading = false }
        At(5.6f) { loading = true }
        AutoSkeleton(loading, Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp), Arrangement.spacedBy(14.dp)) {
                Text("Inbox", color = Look.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                for (mail in Mails) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).background(Brush.linearGradient(mail.colors), CircleShape))
                        Column(Modifier.weight(1f)) {
                            Text(mail.from, color = Look.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(mail.text, color = Look.Muted, fontSize = 12.sp)
                        }
                        Text(mail.time, color = Look.Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Collectible(modifier: Modifier) =
    Tile("Modifier.tilt(t).foil(t)", modifier) {
        val tilt = rememberTiltState()
        MothCard(184.dp, Modifier.align(Alignment.TopCenter).padding(top = 26.dp).tilt(tilt).foil(tilt))
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Balance(modifier: Modifier) =
    Tile("RollingNumber(balance)", modifier) {
        var cents by remember { mutableLongStateOf(248_050L) }
        At(0.7f) { cents = 251_975L }
        At(2.3f) { cents = 319_420L }
        At(3.9f) { cents = 1_204_300L }
        At(4.9f) { cents = 248_050L }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
            Text("Savings", color = Look.Muted, fontSize = 13.sp)
            RollingNumber(
                cents,
                Modifier.padding(top = 2.dp),
                TextStyle(color = Look.Text, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
                { "$" + (it / 100).grouped() + "." + (it % 100).toString().padStart(2, '0') },
            )
        }
    }

private fun Long.grouped(): String = toString().reversed().chunked(3).joinToString(",").reversed()

/** Words with short breaks between them. Zero at both ends of the recording. */
internal fun voice(seconds: Float, length: Float): Float {
    val turn = seconds / length * 2f * PI.toFloat()
    val words = max(0f, sin(turn * 3f - 0.4f)) * 0.6f + max(0f, sin(turn * 7f)) * 0.4f
    val whole = sin(turn / 2f).coerceIn(0f, 1f)
    return (words * whole).coerceIn(0f, 1f)
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Assistant(modifier: Modifier) =
    Tile("Modifier.orb(level = { mic })", modifier) {
        val time = rememberSceneTime()
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(168.dp).orb({ voice(time.floatValue, 6f) }, OrbDefaults.Spec.copy(period = 6.seconds)))
            Text(
                "Listening…",
                Modifier.textShine(TextShineSpec(period = 1500.milliseconds, pause = 500.milliseconds)),
                color = Look.Text,
                fontSize = 15.sp,
            )
        }
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Like(modifier: Modifier) {
    val confetti = rememberConfettiState()
    var liked by remember { mutableStateOf(false) }
    val spec = remember { ConfettiDefaults.Spec.copy(count = 70, size = 11.dp, power = 0.8f, lifetime = 3800.milliseconds) }
    Tile("Modifier.pop(liked)", modifier.confetti(confetti, spec)) {
        Column(
            Modifier.fillMaxWidth().padding(top = 62.dp),
            Arrangement.spacedBy(14.dp),
            Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(92.dp)
                    .background(Look.Line, CircleShape)
                    .clickable(interactionSource = null, indication = null) {
                        liked = !liked
                        if (liked) confetti.burst(Offset(0.5f, 0.45f))
                    },
                Alignment.Center,
            ) { Heart(liked, 44.dp, Modifier.pop(liked)) }
            RollingNumber(if (liked) 1_284L else 1_283L, style = TextStyle(color = Look.Muted, fontSize = 14.sp), format = { it.grouped() })
        }
    }
}

@Composable
internal fun Heart(filled: Boolean, size: Dp, modifier: Modifier = Modifier) =
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val path =
            Path().apply {
                moveTo(w * 0.5f, w * 0.90f)
                cubicTo(w * 0.10f, w * 0.62f, w * 0.02f, w * 0.42f, w * 0.04f, w * 0.32f)
                cubicTo(w * 0.07f, w * 0.10f, w * 0.36f, w * 0.04f, w * 0.5f, w * 0.27f)
                cubicTo(w * 0.64f, w * 0.04f, w * 0.93f, w * 0.10f, w * 0.96f, w * 0.32f)
                cubicTo(w * 0.98f, w * 0.42f, w * 0.90f, w * 0.62f, w * 0.5f, w * 0.90f)
                close()
            }
        if (filled) {
            drawPath(path, Brush.verticalGradient(listOf(Color(0xFFFF7BA5), Color(0xFFFF3D7F))))
        } else {
            drawPath(path, Look.Muted, style = Stroke(w * 0.07f))
        }
    }
