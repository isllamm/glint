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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.background.AuroraDefaults
import dev.glint.compose.background.MeshGradientDefaults
import dev.glint.compose.background.OrbDefaults
import dev.glint.compose.background.aurora
import dev.glint.compose.background.meshGradient
import dev.glint.compose.background.orb
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderSupport
import dev.glint.compose.surface.GlowDefaults
import dev.glint.compose.surface.foil
import dev.glint.compose.surface.glowBorder
import dev.glint.compose.surface.rememberTiltState
import dev.glint.compose.surface.tilt
import dev.glint.previews.Look
import dev.glint.previews.Scene
import dev.glint.previews.rememberSceneTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Duration.Companion.seconds

/** The same effects twice, for the page about older Android phones. The two rows run in step. */
val OldAndroidScenes: List<Scene> =
    listOf(Scene("old-android", 760, 432, seconds = 0.8f, gifWidth = 1520, still = true) { BothVersions() })

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun BothVersions() =
    Column(Modifier.fillMaxSize().background(Look.Ink).padding(16.dp), Arrangement.spacedBy(16.dp)) {
        CompositionLocalProvider(LocalShaderSupport provides ShaderSupport.Full) {
            Phones("iOS and Android 13 or newer", Modifier.weight(1f))
        }
        CompositionLocalProvider(LocalShaderSupport provides ShaderSupport.Unsupported("preview")) {
            Phones("Android 6 to 12", Modifier.weight(1f))
        }
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Phones(title: String, modifier: Modifier) =
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        Text(title, color = Look.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp)) {
            val tile = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp))
            Box(tile.aurora(AuroraDefaults.Spec.copy(period = 6.seconds)))
            Box(tile.meshGradient(MeshGradientDefaults.Spec.copy(period = 6.seconds)))
            Tile(tile) { Box(Modifier.size(150.dp).orb({ 0.35f }, OrbDefaults.Spec.copy(period = 6.seconds))) }
            Tile(tile) { LeaningCard() }
            Tile(tile) {
                Box(
                    Modifier
                        .padding(horizontal = 24.dp)
                        .fillMaxWidth()
                        .glowBorder(CircleShape, GlowDefaults.Spec.copy(period = 6.seconds))
                        .background(Look.Ink, CircleShape)
                        .padding(vertical = 14.dp),
                    Alignment.Center,
                ) { Text("Thinking…", color = Look.Text, fontSize = 13.sp) }
            }
        }
    }

@Composable
private fun Tile(modifier: Modifier, content: @Composable BoxScope.() -> Unit) =
    Box(modifier.background(Look.Surface), Alignment.Center, content = content)

/** Walks the light once around the card, without a finger. */
@OptIn(ExperimentalGlintApi::class)
@Composable
private fun LeaningCard() {
    val tilt = rememberTiltState()
    val time = rememberSceneTime()
    LaunchedEffect(tilt) {
        snapshotFlow { time.floatValue }.collect {
            val turn = it / 6f * 2f * PI.toFloat()
            tilt.tiltTo(0.75f * cos(turn), 0.75f * sin(turn))
        }
    }
    MothCard(96.dp, Modifier.tilt(tilt).foil(tilt))
}
