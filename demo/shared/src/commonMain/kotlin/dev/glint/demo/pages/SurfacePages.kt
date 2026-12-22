package dev.glint.demo.pages

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.sensors.phoneTilt
import dev.glint.compose.surface.DisintegrateDefaults
import dev.glint.compose.surface.DisintegrateSpec
import dev.glint.compose.surface.FoilDefaults
import dev.glint.compose.surface.FoilPattern
import dev.glint.compose.surface.FoilSpec
import dev.glint.compose.surface.GlowDefaults
import dev.glint.compose.surface.GlowSpec
import dev.glint.compose.surface.TiltDefaults
import dev.glint.compose.surface.TiltState
import dev.glint.compose.surface.disintegrate
import dev.glint.compose.surface.foil
import dev.glint.compose.surface.glowBorder
import dev.glint.compose.surface.rememberTiltState
import dev.glint.compose.surface.tilt
import dev.glint.demo.Brand
import dev.glint.demo.ChoiceSetting
import dev.glint.demo.DemoButton
import dev.glint.demo.DemoGroup
import dev.glint.demo.DemoPage
import dev.glint.demo.SliderSetting
import dev.glint.demo.Stage
import dev.glint.demo.SwitchSetting
import dev.glint.demo.percent
import dev.glint.demo.seconds
import dev.glint.demo.twoDecimals
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalGlintApi::class)
val SurfacePages: List<DemoPage> =
    listOf(
        DemoPage(
            title = "Glow border",
            line = "Light that travels around the edge. People read it as \"AI is working here\".",
            group = DemoGroup.Ai,
            thumbnail = { AskAnything(GlowDefaults.Spec.copy(radius = 12.dp), enabled = true, corner = 24f) },
        ) {
            var on by remember { mutableStateOf(true) }
            var colors by remember { mutableStateOf(GlowSpec.DefaultColors) }
            var stroke by remember { mutableFloatStateOf(2f) }
            var radius by remember { mutableFloatStateOf(20f) }
            var intensity by remember { mutableFloatStateOf(0.85f) }
            var period by remember { mutableFloatStateOf(6f) }
            var corner by remember { mutableFloatStateOf(28f) }
            Stage {
                val spec = GlowSpec(colors, stroke.dp, radius.dp, intensity, (period * 1000).toInt().milliseconds)
                AskAnything(spec, on, corner)
            }
            SwitchSetting("Thinking", on) { on = it }
            ChoiceSetting("Colors", GlowColors, colors) { colors = it }
            SliderSetting("Line", stroke, 0f..8f, { "${it.toInt()} dp" }) { stroke = it }
            SliderSetting("Reach of the light", radius, 0f..48f, { "${it.toInt()} dp" }) { radius = it }
            SliderSetting("Brightness", intensity, 0f..1f, ::percent) { intensity = it }
            SliderSetting("Period", period, 1f..12f, ::seconds) { period = it }
            SliderSetting("Corners", corner, 0f..28f, { "${it.toInt()} dp" }) { corner = it }
        },
        DemoPage(
            title = "Tilt",
            line = "A card that leans toward the finger in 3D and springs back.",
            group = DemoGroup.Touch,
            thumbnail = {
                val tilt = rememberTiltState()
                Swaying(tilt)
                PaymentCard(112.dp, Modifier.tilt(tilt, TiltDefaults.Playful))
            },
        ) {
            val tilt = rememberTiltState()
            var on by remember { mutableStateOf(true) }
            var leans by remember { mutableStateOf(false) }
            var spec by remember { mutableStateOf(TiltDefaults.Spec) }
            Stage {
                PaymentCard(280.dp, Modifier.phoneTilt(tilt, enabled = on && leans).tilt(tilt, spec, on).keepsTheFinger(tilt, on))
            }
            SwitchSetting("Enabled", on) { on = it }
            SwitchSetting("Lean with the phone", leans) { leans = it }
            ChoiceSetting("Preset", TiltPresets, spec) { spec = it }
            SliderSetting("Angle", spec.maxAngle, -40f..40f, { "${it.toInt()}°" }) { spec = spec.copy(maxAngle = it) }
            SliderSetting("Perspective", spec.perspective, 0f..1f, ::percent) { spec = spec.copy(perspective = it) }
            SliderSetting("Size while held", spec.liftedScale, 0.9f..1.2f, ::percent) { spec = spec.copy(liftedScale = it) }
        },
        DemoPage(
            title = "Foil",
            line = "A holographic trading card. Tilt it, and the foil catches the light.",
            group = DemoGroup.Premium,
            thumbnail = {
                val tilt = rememberTiltState()
                Swaying(tilt)
                PlanetCard(68.dp, Modifier.tilt(tilt, TiltDefaults.Playful).foil(tilt, FoilSpec(scale = 0.6f)))
            },
        ) {
            val tilt = rememberTiltState()
            var on by remember { mutableStateOf(true) }
            var leans by remember { mutableStateOf(false) }
            var spec by remember { mutableStateOf(FoilDefaults.Spec) }
            Stage(height = 380.dp) {
                PlanetCard(
                    220.dp,
                    Modifier
                        .phoneTilt(tilt, enabled = leans)
                        .tilt(tilt, TiltDefaults.Playful)
                        .foil(tilt, spec, on)
                        .keepsTheFinger(tilt, enabled = true),
                )
            }
            SwitchSetting("Enabled", on) { on = it }
            SwitchSetting("Lean with the phone", leans) { leans = it }
            ChoiceSetting("Pattern", FoilPattern.entries.map { it.name to it }, spec.pattern) { spec = spec.copy(pattern = it) }
            SliderSetting("Foil", spec.intensity, 0f..1f, ::percent) { spec = spec.copy(intensity = it) }
            SliderSetting("Size of the pattern", spec.scale, 0.4f..3f, ::percent) { spec = spec.copy(scale = it) }
            SliderSetting("Glare", spec.glare, 0f..1f, ::percent) { spec = spec.copy(glare = it) }
        },
        DemoPage(
            title = "Disintegrate",
            line = "What you delete turns to dust in its own colors and drifts away. Tap a message.",
            group = DemoGroup.Moments,
            thumbnail = {
                // Played backwards every second time, so the dust gathers into the card again.
                val gone =
                    rememberInfiniteTransition().animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(DustThenRest, RepeatMode.Reverse),
                    )
                PlanetCard(62.dp, Modifier.disintegrate(DisintegrateSpec(1.2.dp, spread = 32.dp)) { gone.value })
            },
        ) {
            var spec by remember { mutableStateOf(DisintegrateDefaults.Spec) }
            var round by remember { mutableIntStateOf(0) }
            Stage(height = 360.dp) { DeletableChat(spec, round) }
            DemoButton("Bring them back") { round++ }
            ChoiceSetting("Style", DustPresets, spec) { spec = it }
            SliderSetting("Grain", spec.particleSize.value, 1f..6f, { "${twoDecimals(it)} dp" }) {
                spec = spec.copy(particleSize = it.dp)
            }
            SliderSetting("Drift", spec.spread.value, 16f..160f, { "${it.toInt()} dp" }) { spec = spec.copy(spread = it.dp) }
            SliderSetting("Wind", spec.windAngle, 0f..360f, { "${it.toInt()}°" }) { spec = spec.copy(windAngle = it) }
            SliderSetting("Seed", spec.seed.toFloat(), 0f..20f) { spec = spec.copy(seed = it.roundToInt()) }
        },
    )

private val DustPresets = listOf("Dust" to DisintegrateDefaults.Spec, "Ash" to DisintegrateDefaults.Ash)

private val DustThenRest =
    keyframes {
        durationMillis = 3000
        0f at 900 using LinearEasing
        1f at 2400
    }

private val TiltPresets =
    listOf("Default" to TiltDefaults.Spec, "Subtle" to TiltDefaults.Subtle, "Playful" to TiltDefaults.Playful)

/** Leans the card around in a slow circle, so the home screen shows the effect before anyone touches it. */
@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Swaying(tilt: TiltState) {
    LaunchedEffect(tilt) {
        while (true) {
            withFrameNanos { now ->
                val turn = now / 5e9 % 1.0 * 2 * PI
                tilt.tiltTo((0.9 * cos(turn)).toFloat(), (0.8 * sin(turn)).toFloat())
            }
        }
    }
}

/**
 * Without this, moving up or down would scroll the settings page and the card would let go, which is
 * right for a list but a pity for a demo.
 */
@OptIn(ExperimentalGlintApi::class)
private fun Modifier.keepsTheFinger(tilt: TiltState, enabled: Boolean): Modifier =
    if (!enabled) {
        this
    } else {
        pointerInput(tilt) {
            detectDragGestures(onDragEnd = tilt::release, onDragCancel = tilt::release) { change, _ ->
                change.consume()
                tilt.tiltTo(change.position.x / size.width * 2f - 1f, change.position.y / size.height * 2f - 1f)
            }
        }
    }

private val GlowColors =
    listOf(
        "Assistant" to GlowSpec.DefaultColors,
        "Ocean" to listOf(Color(0xFF3DE0FF), Color(0xFF3B82F6), Color(0xFF5EE6A8)),
        "Ember" to listOf(Color(0xFFFFCB6B), Color(0xFFFF7A45), Color(0xFFFF3D6E)),
        "White" to listOf(Color(0xFFFFFFFF), Color(0x33FFFFFF)),
    )

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun AskAnything(
    spec: GlowSpec,
    enabled: Boolean,
    corner: Float,
) {
    val shape = RoundedCornerShape(corner.dp)
    Box(
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .height(56.dp)
            .glowBorder(shape, spec, enabled)
            .background(Brand.Ink, shape)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text("Ask anything", color = Brand.Muted, maxLines = 1)
    }
}
