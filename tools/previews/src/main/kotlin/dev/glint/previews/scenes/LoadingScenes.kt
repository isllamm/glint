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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.loading.AutoSkeleton
import dev.glint.compose.loading.ShimmerGroup
import dev.glint.compose.loading.breathing
import dev.glint.compose.loading.floating
import dev.glint.compose.loading.pulse
import dev.glint.compose.loading.shimmer
import dev.glint.compose.loading.skeleton
import dev.glint.previews.At
import dev.glint.previews.Look
import dev.glint.previews.Scene
import dev.glint.previews.Stage
import kotlin.time.Duration.Companion.seconds

val LoadingScenes: List<Scene> =
    listOf(
        Scene("auto-skeleton", 360, 440, seconds = 6f) {
            var loading by remember { mutableStateOf(true) }
            At(2.7f) { loading = false }
            At(5.6f) { loading = true }
            Stage { TravelScreen(loading) }
        },
        Scene("shimmer", 360, 190, seconds = 2.4f) { ShimmerShelf() },
        Scene("ambient", 360, 170, seconds = 3f) { AmbientRow() },
    )

/** Placeholders written by hand. The group keeps the light in step on all of them. */
@OptIn(ExperimentalGlintApi::class)
@Composable
private fun ShimmerShelf() =
    Stage {
        ShimmerGroup {
            Column(Modifier.fillMaxWidth().padding(24.dp), Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                    repeat(3) {
                        Box(Modifier.weight(1f).height(84.dp).skeleton(RoundedCornerShape(18.dp), Look.Line).shimmer())
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).skeleton(CircleShape, Look.Line).shimmer())
                    Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                        val line = RoundedCornerShape(6.dp)
                        Box(Modifier.fillMaxWidth(0.9f).height(12.dp).skeleton(line, Look.Line).shimmer())
                        Box(Modifier.fillMaxWidth(0.55f).height(12.dp).skeleton(line, Look.Line).shimmer())
                    }
                }
            }
        }
    }

/** All three repeat within three seconds, so the recording loops without a jump. */
@OptIn(ExperimentalGlintApi::class)
@Composable
private fun AmbientRow() =
    Stage {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            Labelled("breathing()") {
                val glow = Brush.radialGradient(listOf(Color(0xFFB9C2FF), Look.Primary, Color(0xFF3B46B8)))
                Box(Modifier.size(58.dp).breathing(amplitude = 0.16f, period = 3.seconds).background(glow, CircleShape))
            }
            Labelled("pulse()") {
                Row(
                    Modifier.background(Look.Surface, CircleShape).padding(horizontal = 14.dp, vertical = 9.dp),
                    Arrangement.spacedBy(8.dp),
                    Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(9.dp).pulse(minAlpha = 0.15f, period = 1.5.seconds).background(Color(0xFFFF5A5F), CircleShape))
                    Text("LIVE", color = Look.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Labelled("floating()") {
                val card = Brush.linearGradient(listOf(Color(0xFF9BE15D), Color(0xFF1B9C85)))
                Box(
                    Modifier
                        .size(width = 78.dp, height = 50.dp)
                        .floating(amplitude = 7.dp, period = 3.seconds)
                        .background(card, RoundedCornerShape(12.dp)),
                )
            }
        }
    }

@Composable
private fun Labelled(
    name: String,
    content: @Composable () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(92.dp, 84.dp), Alignment.Center) { content() }
        Text(name, color = Look.Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

private class Trip(val place: String, val note: String, val price: String, val colors: List<Color>)

private val Trips =
    listOf(
        Trip("Lisbon", "4 nights near the river, breakfast included", "$420", listOf(Color(0xFFFFB35C), Color(0xFFFF6F61))),
        Trip("Aswan", "Sail to the islands and stay in a painted house", "$310", listOf(Color(0xFF3DB8FF), Color(0xFF2350C9))),
        Trip("Kyoto", "Old streets, tea gardens and a quiet inn", "$680", listOf(Color(0xFF9BE15D), Color(0xFF1B9C85))),
    )

@OptIn(ExperimentalGlintApi::class)
@Composable
internal fun TravelScreen(loading: Boolean) {
    AutoSkeleton(loading, Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(start = 20.dp, top = 20.dp, end = 20.dp), Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column {
                    Text("Good morning", color = Look.Muted, fontSize = 13.sp)
                    Text("Where to next?", color = Look.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.size(42.dp).background(Look.Primary, CircleShape), Alignment.Center) {
                    Text("NA", color = Look.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(Look.Surface)) {
                Sunset(Modifier.fillMaxWidth().height(96.dp))
                Row(Modifier.fillMaxWidth().padding(14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column {
                        Text("Weekend by the sea", color = Look.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("Leaves on Friday", color = Look.Muted, fontSize = 12.sp)
                    }
                    Button(onClick = {}, colors = ButtonDefaults.buttonColors(Look.Primary, Look.Ink)) { Text("Book") }
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(Trips) { trip ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(trip.colors)))
                        Column(Modifier.weight(1f)) {
                            Text(trip.place, color = Look.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(trip.note, color = Look.Muted, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                        Text(trip.price, color = Look.Gold, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun Sunset(modifier: Modifier) {
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF3B2B7E), Color(0xFFE0588C), Color(0xFFFFB35C))))
        drawCircle(Color(0xFFFFE3A8), radius = size.height * 0.26f, center = Offset(size.width * 0.68f, size.height * 0.66f))
        drawRect(Color(0xFF1C2A5C), topLeft = Offset(0f, size.height * 0.72f))
    }
}
