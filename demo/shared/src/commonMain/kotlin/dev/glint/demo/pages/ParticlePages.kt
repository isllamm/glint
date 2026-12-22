package dev.glint.demo.pages

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.particles.ConfettiDefaults
import dev.glint.compose.particles.ConfettiShape
import dev.glint.compose.particles.ConfettiSpec
import dev.glint.compose.particles.confetti
import dev.glint.compose.particles.rememberConfettiState
import dev.glint.demo.Brand
import dev.glint.demo.ChoiceSetting
import dev.glint.demo.DemoButton
import dev.glint.demo.DemoGroup
import dev.glint.demo.DemoPage
import dev.glint.demo.SliderSetting
import dev.glint.demo.Stage
import dev.glint.demo.percent
import dev.glint.demo.seconds
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

val ParticlePages: List<DemoPage> =
    listOf(
        DemoPage(
            title = "Confetti",
            line = "Paper confetti for when something good happens: an order, a win, a new level.",
            group = DemoGroup.Moments,
            thumbnail = { ConfettiThumbnail() },
        ) {
            var spec by remember { mutableStateOf(ConfettiDefaults.Spec) }
            var angle by remember { mutableFloatStateOf(90f) }
            var spread by remember { mutableFloatStateOf(130f) }
            ConfettiStage(spec, angle, spread)
            ChoiceSetting("Look", ConfettiLooks, spec) { spec = it }
            ChoiceSetting("Colors", ConfettiColors, spec.colors) { spec = spec.copy(colors = it) }
            ChoiceSetting("Shapes", ConfettiShapes, spec.shapes) { spec = spec.copy(shapes = it) }
            SliderSetting("Pieces", spec.count.toFloat(), 1f..ConfettiSpec.MaxCount.toFloat()) {
                spec = spec.copy(count = it.roundToInt())
            }
            SliderSetting("Size", spec.size.value, 4f..32f, { "${it.roundToInt()} dp" }) { spec = spec.copy(size = it.dp) }
            SliderSetting("Power", spec.power, 0.2f..2f, ::percent) { spec = spec.copy(power = it) }
            SliderSetting("Gravity", spec.gravity, 0f..3f, ::percent) { spec = spec.copy(gravity = it) }
            SliderSetting("Shine", spec.shine, 0f..1f, ::percent) { spec = spec.copy(shine = it) }
            SliderSetting("Lifetime", spec.lifetime.inWholeMilliseconds / 1000f, 1f..8f, ::seconds) {
                spec = spec.copy(lifetime = (it * 1000).roundToInt().milliseconds)
            }
            SliderSetting("Direction of a throw", angle, 0f..180f, { "${it.roundToInt()}°" }) { angle = it }
            SliderSetting("Spread of a throw", spread, 0f..360f, { "${it.roundToInt()}°" }) { spread = it }
        },
    )

private val ConfettiLooks =
    listOf("Party" to ConfettiDefaults.Spec, "Gold" to ConfettiDefaults.Gold, "Pastel" to ConfettiDefaults.Pastel)

private val ConfettiColors =
    listOf(
        "Party" to ConfettiSpec.DefaultColors,
        "Gold" to ConfettiDefaults.Gold.colors,
        "Pastel" to ConfettiDefaults.Pastel.colors,
        "Glint" to listOf(Brand.Primary, Brand.Pink, Brand.Green, Color.White),
    )

private val ConfettiShapes =
    listOf(
        "Mixed" to ConfettiSpec.DefaultShapes,
        "Strips" to listOf(ConfettiShape.Rectangle),
        "Dots" to listOf(ConfettiShape.Circle),
        "Stars" to listOf(ConfettiShape.Star),
        "Ribbons" to listOf(ConfettiShape.Ribbon),
    )

/** The button throws the big one. A tap anywhere else throws from the finger. */
@OptIn(ExperimentalGlintApi::class)
@Composable
private fun ConfettiStage(
    spec: ConfettiSpec,
    angle: Float,
    spread: Float,
) {
    val confetti = rememberConfettiState()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Stage(height = 460.dp) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .confetti(confetti, spec)
                .pointerInput(isRtl, angle, spread) {
                    detectTapGestures { finger ->
                        val fromLeft = finger.x / size.width
                        // The origin counts from the start side, a finger always from the left.
                        val origin = Offset(if (isRtl) 1f - fromLeft else fromLeft, finger.y / size.height)
                        confetti.burst(origin, angle, spread)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(Modifier, Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                DemoButton("Celebrate") { confetti.celebrate() }
                Text("or tap anywhere", color = Brand.Muted)
            }
        }
    }
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun ConfettiThumbnail() {
    val confetti = rememberConfettiState()
    LaunchedEffect(confetti) {
        while (true) {
            confetti.burst(origin = Offset(0.5f, 0.6f), count = 90)
            delay(4.seconds)
        }
    }
    Box(Modifier.fillMaxSize().confetti(confetti), Alignment.Center) {
        Text("Order placed", color = Brand.Text, fontWeight = FontWeight.SemiBold)
    }
}
