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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.surface.FoilDefaults
import dev.glint.compose.surface.FoilSpec
import dev.glint.compose.surface.TiltDefaults
import dev.glint.compose.surface.foil
import dev.glint.compose.surface.glowBorder
import dev.glint.compose.surface.rememberTiltState
import dev.glint.compose.surface.tilt
import dev.glint.previews.Look
import dev.glint.previews.Scene
import dev.glint.previews.Stage
import dev.glint.previews.drag
import dev.glint.previews.tap

private val AroundTheCard =
    drag(0.3f, 2.2f, 96f to 80f, 300f to 74f, 310f to 170f, 100f to 176f, 120f to 96f)

private val OverTheMoth =
    drag(0.3f, 2.4f, 156f to 66f, 252f to 82f, 244f to 196f, 150f to 180f, 170f to 76f)

private val OnThePhoto = tap(0.5f, 300f, 118f, hold = 0.25f)

val SurfaceScenes: List<Scene> =
    listOf(
        Scene("glow-border", 360, 150, seconds = 6f) { AskAnything() },
        Scene("glow-border-old-android", 360, 150, seconds = 6f, shaders = false) { AskAnything() },
        Scene("tilt", 400, 250, seconds = 3.8f, touches = AroundTheCard) { TiltingPaymentCard() },
        Scene("foil", 400, 260, seconds = 3.6f, touches = OverTheMoth) { ThreeFoils() },
        Scene("foil-old-android", 400, 260, seconds = 3.6f, touches = OverTheMoth, shaders = false) { ThreeFoils() },
        Scene("disintegrate", 400, 260, seconds = 4.2f, touches = OnThePhoto) { ChatWithAPhoto() },
        Scene("disintegrate-old-android", 400, 260, seconds = 4.2f, touches = OnThePhoto, shaders = false) {
            ChatWithAPhoto()
        },
    )

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun AskAnything() =
    Stage {
        val shape = RoundedCornerShape(28.dp)
        Box(
            Modifier
                .padding(horizontal = 32.dp)
                .fillMaxWidth()
                .height(56.dp)
                .glowBorder(shape)
                .background(Look.Surface, shape)
                .padding(horizontal = 22.dp),
            Alignment.CenterStart,
        ) {
            Text("Ask anything", color = Look.Muted, fontSize = 16.sp)
        }
    }

/** The card in front follows the finger. The two behind it show the other patterns in a fixed light. */
@OptIn(ExperimentalGlintApi::class)
@Composable
private fun ThreeFoils() =
    Stage {
        val tilt = rememberTiltState()
        Behind(side = -1, Offset(-0.5f, -0.3f), FoilDefaults.Glitter)
        Behind(side = 1, Offset(0.5f, 0f), FoilDefaults.Prism)
        MothCard(158.dp, Modifier.tilt(tilt, TiltDefaults.Playful).foil(tilt))
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Behind(side: Int, light: Offset, spec: FoilSpec) =
    MothCard(
        136.dp,
        Modifier
            .offset(x = 116.dp * side, y = 10.dp)
            .rotate(11f * side)
            .graphicsLayer { alpha = 0.62f }
            .foil({ light }, spec),
    )
