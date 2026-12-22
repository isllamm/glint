package dev.glint.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.loading.AutoSkeleton
import dev.glint.compose.loading.AutoSkeletonSpec
import dev.glint.compose.loading.ShimmerDefaults
import dev.glint.compose.loading.ShimmerGroup
import dev.glint.compose.loading.ShimmerSpec
import dev.glint.compose.loading.SweepDirection
import dev.glint.compose.loading.breathing
import dev.glint.compose.loading.floating
import dev.glint.compose.loading.pulse
import dev.glint.compose.loading.shimmer
import dev.glint.compose.loading.skeleton
import dev.glint.demo.Brand
import dev.glint.demo.ChoiceSetting
import dev.glint.demo.DemoGroup
import dev.glint.demo.DemoPage
import dev.glint.demo.SliderSetting
import dev.glint.demo.Stage
import dev.glint.demo.SwitchSetting
import dev.glint.demo.percent
import dev.glint.demo.seconds
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalGlintApi::class)
val LoadingPages: List<DemoPage> =
    listOf(
        DemoPage(
            title = "Auto skeleton",
            line = "Wraps a real screen and turns it into its own skeleton. Nothing in the screen is marked.",
            group = DemoGroup.Loading,
            thumbnail = {
                AutoSkeleton(loading = true, Modifier.padding(16.dp)) { Contact("Mona Adel", "On my way, see you there") }
            },
        ) {
            var loading by remember { mutableStateOf(true) }
            var light by remember { mutableStateOf(true) }
            var radius by remember { mutableFloatStateOf(6f) }
            var fade by remember { mutableFloatStateOf(0.35f) }
            val spec =
                remember(light, radius, fade) {
                    AutoSkeletonSpec(
                        cornerRadius = radius.dp,
                        shimmer = if (light) ShimmerDefaults.Spec else null,
                        fade = (fade * 1000).toInt().milliseconds,
                    )
                }
            Stage(height = 420.dp) { AutoSkeleton(loading, Modifier.fillMaxSize(), spec) { Inbox() } }
            SwitchSetting("Loading", loading) { loading = it }
            SwitchSetting("Light", light) { light = it }
            SliderSetting("Corners of square things", radius, 0f..24f, { "${it.toInt()} dp" }) { radius = it }
            SliderSetting("Fade", fade, 0f..2f, ::seconds) { fade = it }
        },
        DemoPage(
            title = "Shimmer",
            line = "Light passing over placeholders while content loads. A group shares one clock, so it reads as one light.",
            group = DemoGroup.Loading,
            thumbnail = { Lines(ShimmerDefaults.Spec, enabled = true, count = 3, tall = 34.dp) },
        ) {
            var on by remember { mutableStateOf(true) }
            var angle by remember { mutableFloatStateOf(ShimmerSpec.DefaultAngle) }
            var period by remember { mutableFloatStateOf(1.2f) }
            var width by remember { mutableFloatStateOf(0.6f) }
            var direction by remember { mutableStateOf(SweepDirection.Forward) }
            val spec =
                remember(angle, period, width, direction) {
                    ShimmerSpec((period * 1000).toInt().milliseconds, angle, bandWidthFraction = width, direction = direction)
                }
            Stage { Lines(spec, on, count = 4, tall = 96.dp) }
            SwitchSetting("Loading", on) { on = it }
            SliderSetting("Angle", angle, -60f..60f, { "${it.toInt()}°" }) { angle = it }
            SliderSetting("Period", period, 0.4f..3f, ::seconds) { period = it }
            SliderSetting("Width of the light", width, 0.1f..1.5f, ::percent) { width = it }
            ChoiceSetting("Direction", SweepDirection.entries.map { it.name to it }, direction) { direction = it }
        },
        DemoPage(
            title = "Breathing",
            line = "A slow swell for something that is alive or waiting for you.",
            group = DemoGroup.Loading,
            thumbnail = { Box(Modifier.size(56.dp).breathing().skeleton(RoundedCornerShape(16.dp), Brand.Primary)) },
        ) {
            var amplitude by remember { mutableFloatStateOf(0.06f) }
            var period by remember { mutableFloatStateOf(3f) }
            Stage {
                Box(
                    Modifier
                        .size(120.dp)
                        .breathing(amplitude, (period * 1000).toInt().milliseconds)
                        .skeleton(RoundedCornerShape(32.dp), Brand.Primary),
                )
            }
            SliderSetting("Amplitude", amplitude, 0f..0.3f, ::percent) { amplitude = it }
            SliderSetting("Period", period, 0.6f..8f, ::seconds) { period = it }
        },
        DemoPage(
            title = "Pulse",
            line = "The simplest way to say that something is still loading.",
            group = DemoGroup.Loading,
            thumbnail = { Box(Modifier.size(56.dp).pulse().skeleton(RoundedCornerShape(16.dp), Brand.Green)) },
        ) {
            var minAlpha by remember { mutableFloatStateOf(0.4f) }
            var period by remember { mutableFloatStateOf(1.2f) }
            Stage {
                Box(
                    Modifier
                        .size(120.dp)
                        .pulse(minAlpha, (period * 1000).toInt().milliseconds)
                        .skeleton(RoundedCornerShape(32.dp), Brand.Green),
                )
            }
            SliderSetting("Lowest opacity", minAlpha, 0f..1f, ::percent) { minAlpha = it }
            SliderSetting("Period", period, 0.4f..4f, ::seconds) { period = it }
        },
        DemoPage(
            title = "Floating",
            line = "A gentle drift that lifts a card or an illustration off the page.",
            group = DemoGroup.Premium,
            thumbnail = { Box(Modifier.size(56.dp).floating().skeleton(RoundedCornerShape(16.dp), Brand.Gold)) },
        ) {
            var amplitude by remember { mutableFloatStateOf(8f) }
            var period by remember { mutableFloatStateOf(3f) }
            Stage {
                Box(
                    Modifier
                        .size(120.dp)
                        .floating(amplitude.dp, (period * 1000).toInt().milliseconds)
                        .skeleton(RoundedCornerShape(32.dp), Brand.Gold),
                )
            }
            SliderSetting("Distance", amplitude, 0f..40f, { "${it.toInt()} dp" }) { amplitude = it }
            SliderSetting("Period", period, 0.6f..8f, ::seconds) { period = it }
        },
    )

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Lines(
    spec: ShimmerSpec,
    enabled: Boolean,
    count: Int,
    tall: Dp,
) {
    ShimmerGroup {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(10.dp)) {
            val box = Modifier.fillMaxWidth()
            Box(box.height(tall).skeleton(RoundedCornerShape(12.dp), Brand.Line).shimmer(spec, enabled))
            repeat(count - 1) {
                Box(box.height(12.dp).skeleton(RoundedCornerShape(6.dp), Brand.Line).shimmer(spec, enabled))
            }
        }
    }
}

/** An ordinary Material screen. It does not know that it can be turned into a skeleton. */
@Composable
private fun Inbox() {
    Column(Modifier.fillMaxSize().padding(start = 18.dp, top = 18.dp, end = 18.dp), Arrangement.spacedBy(14.dp)) {
        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(Brand.Line)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Your order is on its way", color = Brand.Text, style = MaterialTheme.typography.titleMedium)
                    Text("Arrives today before six", color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = {}, colors = ButtonDefaults.buttonColors(Brand.Primary, Brand.Ink)) { Text("Track") }
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(Messages) { (name, text) -> Contact(name, text) }
        }
    }
}

private val Messages =
    listOf(
        "Mona Adel" to "On my way, see you there",
        "Karim Fathy" to "Can you send me the photos from yesterday when you have a minute?",
        "Design team" to "The new icons are ready",
        "Sara Nabil" to "Thank you so much, that was exactly what I needed for the talk",
        "Omar Hany" to "Dinner on Thursday?",
    )

@Composable
private fun Contact(
    name: String,
    text: String,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).background(Brand.Primary, CircleShape), Alignment.Center) {
            Text(name.take(1), color = Brand.Ink, fontWeight = FontWeight.Bold)
        }
        Column {
            Text(name, color = Brand.Text, style = MaterialTheme.typography.titleSmall)
            Text(text, color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}
