package dev.glint.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.glint.compose.background.AuroraDefaults
import dev.glint.compose.background.AuroraSpec
import dev.glint.compose.background.MeshGradientDefaults
import dev.glint.compose.background.MeshGradientSpec
import dev.glint.compose.background.OrbDefaults
import dev.glint.compose.background.OrbSpec
import dev.glint.compose.background.aurora
import dev.glint.compose.background.meshGradient
import dev.glint.compose.background.orb
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.demo.Brand
import dev.glint.demo.ChoiceSetting
import dev.glint.demo.DemoGroup
import dev.glint.demo.DemoPage
import dev.glint.demo.SliderSetting
import dev.glint.demo.Stage
import dev.glint.demo.SwitchSetting
import dev.glint.demo.percent
import dev.glint.demo.seconds
import kotlin.math.abs
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalGlintApi::class)
val BackgroundPages: List<DemoPage> =
    listOf(
        DemoPage(
            title = "Aurora",
            line = "Northern lights behind a hero, an onboarding page or a paywall.",
            group = DemoGroup.Premium,
            thumbnail = { Box(Modifier.fillMaxSize().aurora()) },
        ) {
            var on by remember { mutableStateOf(true) }
            var look by remember { mutableStateOf(AuroraDefaults.Spec) }
            // Nothing chosen means the sky that belongs to the look.
            var sky by remember { mutableStateOf<Color?>(null) }
            var intensity by remember { mutableFloatStateOf(0.9f) }
            var softness by remember { mutableFloatStateOf(0.25f) }
            var period by remember { mutableFloatStateOf(16f) }
            Stage(height = 440.dp) {
                val spec =
                    AuroraSpec(look.colors, sky ?: look.background, intensity, softness, period.toPeriod())
                Hero(spec, on)
            }
            SwitchSetting("Light on", on) { on = it }
            ChoiceSetting("Colors", AuroraLooks, look) { look = it }
            ChoiceSetting("Background", Skies, sky) { sky = it }
            SliderSetting("Brightness", intensity, 0f..1f, ::percent) { intensity = it }
            SliderSetting("Softness", softness, 0f..1f, ::percent) { softness = it }
            SliderSetting("Period", period, 4f..40f, ::seconds) { period = it }
        },
        DemoPage(
            title = "Mesh gradient",
            line = "A few colors that flow like silk. For cards, players and headers.",
            group = DemoGroup.Premium,
            thumbnail = { Box(Modifier.fillMaxSize().meshGradient()) },
        ) {
            var on by remember { mutableStateOf(true) }
            var colors by remember { mutableStateOf(MeshGradientSpec.DefaultColors) }
            var warp by remember { mutableFloatStateOf(0.75f) }
            var grain by remember { mutableFloatStateOf(0.12f) }
            var period by remember { mutableFloatStateOf(16f) }
            Stage {
                val spec = MeshGradientSpec(colors, warp, grain, period.toPeriod())
                Box(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(24.dp))
                        .meshGradient(spec, on),
                )
            }
            SwitchSetting("Gradient on", on) { on = it }
            ChoiceSetting("Colors", MeshColors, colors) { colors = it }
            SliderSetting("Folds", warp, 0f..1f, ::percent) { warp = it }
            SliderSetting("Grain", grain, 0f..1f, ::percent) { grain = it }
            SliderSetting("Period", period, 4f..40f, ::seconds) { period = it }
        },
        DemoPage(
            title = "Orb",
            line = "The voice of an assistant. It breathes while it waits and moves with the sound.",
            group = DemoGroup.Ai,
            thumbnail = { Box(Modifier.fillMaxSize().orb()) },
        ) {
            var on by remember { mutableStateOf(true) }
            var speaking by remember { mutableStateOf(true) }
            var loudness by remember { mutableFloatStateOf(0f) }
            var colors by remember { mutableStateOf(OrbSpec.DefaultColors) }
            var glow by remember { mutableFloatStateOf(0.8f) }
            var period by remember { mutableFloatStateOf(8f) }
            var size by remember { mutableFloatStateOf(240f) }
            var light by remember { mutableStateOf(false) }
            val voice = rememberPretendVoice(speaking)
            Stage(color = if (light) Color.White else Brand.Ink) {
                Box(
                    Modifier
                        .size(size.dp)
                        .orb(
                            level = { if (speaking) voice.floatValue else loudness },
                            spec = OrbSpec(colors, glow, period.toPeriod()),
                            enabled = on,
                        ),
                )
            }
            SwitchSetting("Visible", on) { on = it }
            SwitchSetting("Someone is speaking", speaking) { speaking = it }
            SliderSetting("Loudness", loudness, 0f..1f, ::percent) {
                loudness = it
                speaking = false
            }
            ChoiceSetting("Colors", OrbColors, colors) { colors = it }
            SliderSetting("Glow", glow, 0f..1f, ::percent) { glow = it }
            SliderSetting("Period", period, 2f..20f, ::seconds) { period = it }
            SliderSetting("Size", size, 48f..280f, { "${it.toInt()} dp" }) { size = it }
            SwitchSetting("Light page", light) { light = it }
        },
    )

private val AuroraLooks =
    listOf(
        "Night" to AuroraDefaults.Spec,
        "Sunset" to AuroraDefaults.Sunset,
        "Arctic" to AuroraDefaults.Arctic,
        "Daylight" to AuroraDefaults.Daylight,
    )

private val Skies =
    listOf(
        "From the colors" to null,
        "Black" to Color.Black,
        "White" to Color.White,
        "None" to Color.Transparent,
    )

private val MeshColors =
    listOf(
        "Silk" to MeshGradientSpec.DefaultColors,
        "Peach" to MeshGradientDefaults.Peach.colors,
        "Ocean" to MeshGradientDefaults.Ocean.colors,
        "Pearl" to MeshGradientDefaults.Pearl.colors,
        "Two colors" to listOf(Color(0xFF101225), Color(0xFF4B3FE0)),
    )

private val OrbColors =
    listOf(
        "Assistant" to OrbSpec.DefaultColors,
        "Ember" to OrbDefaults.Ember.colors,
        "Mint" to OrbDefaults.Mint.colors,
        "Silver" to OrbDefaults.Silver.colors,
        "Two colors" to listOf(Color(0xFF4338CA), Color(0xFF22D3EE)),
    )

private fun Float.toPeriod() = (this * 1000).toInt().milliseconds

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Hero(
    spec: AuroraSpec,
    enabled: Boolean,
) {
    // The text has to be readable on every sky, also on one that lets the page through.
    val dark = spec.background.compositeOver(Brand.Surface).luminance() < 0.5f
    val text = if (dark) Color.White else Brand.Ink
    Column(
        modifier = Modifier.fillMaxSize().aurora(spec, enabled).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
    ) {
        Text(
            text = "Wake up rested",
            style = MaterialTheme.typography.headlineMedium,
            color = text,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Ten quiet minutes before bed.",
            style = MaterialTheme.typography.bodyLarge,
            color = text.copy(alpha = 0.8f),
        )
        Text(
            text = "Start tonight",
            color = if (dark) Brand.Ink else Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(50))
                .background(text)
                .padding(horizontal = 22.dp, vertical = 13.dp),
        )
    }
}

/** Sounds like someone talking in short sentences, so the orb can be judged without a microphone. */
@Composable
private fun rememberPretendVoice(speaking: Boolean): FloatState {
    val level = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(speaking) {
        while (speaking) {
            withFrameNanos { nanos ->
                val time = (nanos % 60_000_000_000L) / 1e9f
                val sentence = ((sin(time * 0.9f) + 0.5f) * 1.6f).coerceIn(0f, 1f)
                val word = 0.35f + 0.65f * abs(sin(time * 4.3f) * sin(time * 2.7f + 1f))
                level.floatValue = sentence * word
            }
        }
    }
    return level
}
