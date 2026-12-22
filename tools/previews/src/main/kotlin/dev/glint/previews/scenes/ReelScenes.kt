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

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.background.AuroraDefaults
import dev.glint.compose.background.MeshGradientDefaults
import dev.glint.compose.background.aurora
import dev.glint.compose.background.meshGradient
import dev.glint.compose.background.orb
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.interaction.pop
import dev.glint.compose.particles.confetti
import dev.glint.compose.particles.rememberConfettiState
import dev.glint.compose.surface.disintegrate
import dev.glint.compose.surface.foil
import dev.glint.compose.surface.glowBorder
import dev.glint.compose.surface.rememberTiltState
import dev.glint.compose.surface.tilt
import dev.glint.compose.text.StreamingText
import dev.glint.compose.text.TypewriterText
import dev.glint.compose.text.textShine
import dev.glint.previews.At
import dev.glint.previews.LocalOrigin
import dev.glint.previews.Look
import dev.glint.previews.Scene
import dev.glint.previews.drag
import dev.glint.previews.rememberSceneTime
import dev.glint.previews.tap
import kotlin.math.min
import kotlin.time.Duration.Companion.seconds

/** One part of the video. Inside [content], time starts at zero again. */
private class Shot(val seconds: Float, val content: @Composable BoxScope.() -> Unit)

private val Shots =
    listOf(
        Shot(3.2f) { Opening() },
        Shot(3.8f) { SkeletonShot() },
        Shot(3.6f) { FoilShot() },
        Shot(3.8f) { GlassShot() },
        Shot(4.6f) { AssistantShot() },
        Shot(3.0f) { DustShot() },
        Shot(3.2f) { PartyShot() },
        Shot(3.0f) { ArabicShot() },
        Shot(3.4f) { Closing() },
    )

private val Starts = Shots.runningFold(0f) { sum, shot -> sum + shot.seconds }

private const val Fade = 0.3f

/** A video for a post, in the format that fills most of a phone. It is not part of the README. */
val ReelScenes: List<Scene> =
    listOf(
        Scene(
            "reel",
            width = 360,
            height = 450,
            seconds = Starts.last(),
            fps = 60,
            gifWidth = 360,
            scale = 3f,
            touches =
                drag(Starts[2] + 0.5f, 2.6f, 130f to 170f, 236f to 190f, 228f to 330f, 124f to 300f, 150f to 180f) +
                    tap(Starts[6] + 0.7f, 180f, 214f),
            video = true,
            kept = false,
        ) { Reel() },
    )

@Composable
private fun Reel() {
    val time = rememberSceneTime()
    val origin = LocalOrigin.current
    Box(Modifier.fillMaxSize().background(Look.Ink)) {
        for ((index, shot) in Shots.withIndex()) {
            val start = Starts[index]
            val end = Starts[index + 1]
            val visible by remember { derivedStateOf { time.floatValue >= start - Fade && time.floatValue < end + Fade } }
            if (!visible && index > 0) continue
            CompositionLocalProvider(LocalOrigin provides origin + start) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val now = time.floatValue
                        // The first shot is there from the first frame, because that frame is the cover.
                        val entering = if (index == 0) 1f else ((now - start + Fade) / Fade).coerceIn(0f, 1f)
                        val leaving = if (index == Shots.lastIndex) 1f else ((end - now) / Fade).coerceIn(0f, 1f)
                        alpha = min(entering, leaving)
                        translationY = (1f - entering) * 18.dp.toPx() - (1f - leaving) * 18.dp.toPx()
                    },
                ) { shot.content(this) }
            }
        }
    }
}

/** A sentence above, the line of code below, and the effect between them. */
@Composable
private fun BoxScope.Titled(title: String, code: String, content: @Composable BoxScope.() -> Unit) {
    Text(
        title,
        Modifier.align(Alignment.TopCenter).padding(top = 30.dp, start = 24.dp, end = 24.dp),
        color = Look.Text,
        fontSize = 25.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        // A second line would end up behind the effect.
        maxLines = 1,
    )
    Box(Modifier.fillMaxSize().padding(top = 76.dp, bottom = 66.dp), Alignment.Center, content = content)
    Text(
        code,
        Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 24.dp)
            .background(Look.Surface, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = Look.Primary,
        fontSize = 13.sp,
        fontFamily = FontFamily.Monospace,
    )
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Opening() =
    Box(Modifier.fillMaxSize().aurora(AuroraDefaults.Spec.copy(period = 8.seconds))) {
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 30.dp, vertical = 40.dp)) {
            Text("Glint", color = Color.White, fontSize = 76.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2.5).sp)
            Text("Beautiful effects for Compose", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Medium)
            Text("Android + iOS. Open source.", Modifier.padding(top = 6.dp), color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)
        }
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun BoxScope.SkeletonShot() =
    Titled("Skeletons, made for you", "AutoSkeleton(loading) { Screen() }") {
        var loading by remember { mutableStateOf(true) }
        At(1.9f) { loading = false }
        Box(Modifier.size(300.dp, 296.dp).clip(RoundedCornerShape(26.dp)).background(Look.Ink)) { TravelScreen(loading) }
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun BoxScope.FoilShot() =
    Titled("Cards you want to touch", "Modifier.tilt(t).foil(t)") {
        val tilt = rememberTiltState()
        MothCard(204.dp, Modifier.tilt(tilt).foil(tilt))
    }

@Composable
private fun BoxScope.GlassShot() =
    Titled("Glass that bends light", "Modifier.liquidGlass(glass)") {
        Box(Modifier.size(312.dp, 296.dp).clip(RoundedCornerShape(26.dp))) { DropOverAPage(312.dp, seconds = 5f) }
    }

private const val Answer = "Sure! Start at the Citadel before the crowds, then walk down to the old market for lunch."

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun BoxScope.AssistantShot() =
    Titled("AI screens, ready-made", "Modifier.orb(level = { mic })") {
        val time = rememberSceneTime()
        val arrived by remember { derivedStateOf { ((time.floatValue - 1.9f) * 58f).toInt().coerceIn(0, Answer.length) / 7 * 7 } }
        val thinking by remember { derivedStateOf { time.floatValue < 1.9f } }
        Column(Modifier.fillMaxSize().padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(150.dp).orb({ voice(time.floatValue, 3.4f) }))
            Box(Modifier.fillMaxWidth().height(84.dp), Alignment.TopCenter) {
                if (thinking) {
                    Text("Thinking…", Modifier.textShine(), color = Look.Text, fontSize = 18.sp)
                } else {
                    StreamingText(
                        if (arrived + 7 > Answer.length) Answer else Answer.take(arrived),
                        Modifier.fillMaxWidth(),
                        TextStyle(color = Look.Text, fontSize = 16.sp, lineHeight = 23.sp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .glowBorder(CircleShape)
                    .background(Look.Surface, CircleShape)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) { Text("Plan a day in Cairo", color = Look.Muted, fontSize = 15.sp) }
        }
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun BoxScope.DustShot() =
    Titled("Delete, beautifully", "Modifier.disintegrate { gone }") {
        var deleted by remember { mutableStateOf(false) }
        At(0.8f) { deleted = true }
        val gone by animateFloatAsState(if (deleted) 1f else 0f, tween(1500, easing = LinearEasing))
        Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp), Arrangement.spacedBy(12.dp)) {
            Bubble("Are you coming on Friday?", mine = false)
            Bubble("Sorry, I forgot to tell you. I have to cancel, something came up at work.", mine = true, Modifier.disintegrate { gone })
            Bubble("See you at eight!", mine = false)
        }
    }

@Composable
private fun Bubble(text: String, mine: Boolean, modifier: Modifier = Modifier) =
    Box(Modifier.fillMaxWidth(), if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Text(
            text,
            modifier
                .widthIn(max = 250.dp)
                .background(
                    if (mine) Brush.linearGradient(listOf(Color(0xFF7C8CFF), Color(0xFFB06BFF))) else Brush.linearGradient(listOf(Look.Line, Look.Line)),
                    RoundedCornerShape(20.dp),
                ).padding(horizontal = 16.dp, vertical = 11.dp),
            color = Color.White,
            fontSize = 16.sp,
            lineHeight = 22.sp,
        )
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun BoxScope.PartyShot() {
    val confetti = rememberConfettiState()
    var liked by remember { mutableStateOf(false) }
    At(0.75f) {
        liked = true
        confetti.celebrate()
    }
    Box(Modifier.fillMaxSize().confetti(confetti)) {
        Titled("Celebrate the small wins", "confetti.celebrate()") {
            Box(Modifier.size(128.dp).background(Look.Surface, CircleShape), Alignment.Center) {
                Heart(liked, 60.dp, Modifier.pop(liked))
            }
        }
    }
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun BoxScope.ArabicShot() =
    Titled("Arabic letters stay joined", "TypewriterText(\"أهلًا وسهلًا\")") {
        TypewriterText(
            "كل حرف في مكانه، والحروف متصلة",
            Modifier.fillMaxWidth().padding(horizontal = 30.dp),
            TextStyle(color = Look.Gold, fontSize = 38.sp, lineHeight = 56.sp, fontWeight = FontWeight.Bold),
        )
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Closing() =
    Box(Modifier.fillMaxSize().meshGradient(MeshGradientDefaults.Spec), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("20+ effects.", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp)
            Text("For Compose on Android and iOS", Modifier.padding(top = 8.dp), color = Color.White.copy(alpha = 0.92f), fontSize = 18.sp)
            Text(
                "github.com/isllamm/glint",
                Modifier
                    .padding(top = 26.dp)
                    .background(Color.White, CircleShape)
                    .padding(horizontal = 20.dp, vertical = 11.dp),
                color = Look.Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
