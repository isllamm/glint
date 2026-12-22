package dev.glint.demo.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.interaction.PopDefaults
import dev.glint.compose.interaction.PopSpec
import dev.glint.compose.interaction.ShakeDefaults
import dev.glint.compose.interaction.ShockwaveDefaults
import dev.glint.compose.interaction.pop
import dev.glint.compose.interaction.pressScale
import dev.glint.compose.interaction.rememberShockwaveState
import dev.glint.compose.interaction.shake
import dev.glint.compose.interaction.shockwave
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
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

val InteractionPages: List<DemoPage> =
    listOf(
        DemoPage(
            title = "Press scale",
            line = "Buttons that give way under the finger and spring back.",
            group = DemoGroup.Touch,
            thumbnail = { PressMe(0.92f, enabled = true) },
        ) {
            var scale by remember { mutableFloatStateOf(0.96f) }
            var on by remember { mutableStateOf(true) }
            Stage { PressMe(scale, on) }
            SliderSetting("Size while pressed", scale, 0.8f..1.1f, ::percent) { scale = it }
            SwitchSetting("Enabled", on) { on = it }
        },
        DemoPage(
            title = "Pop",
            line = "A like that feels good: a squeeze, a ring and a burst of dots.",
            group = DemoGroup.Touch,
            thumbnail = { PopThumbnail() },
        ) {
            var spec by remember { mutableStateOf(PopDefaults.Spec) }
            PopStage(spec)
            ChoiceSetting("Look", PopLooks, spec) { spec = it }
            ChoiceSetting("Colors", PopColors, spec.colors) { spec = spec.copy(colors = it) }
            SliderSetting("Radius", spec.radius.value, 0f..60f, ::dps) { spec = spec.copy(radius = it.dp) }
            SliderSetting("Pairs of dots", spec.count.toFloat(), 0f..PopSpec.MaxCount.toFloat()) {
                spec = spec.copy(count = it.roundToInt())
            }
            SliderSetting("Bounce", spec.bounce, 0f..1f, ::percent) { spec = spec.copy(bounce = it) }
            DurationSetting(spec.duration, 0.2f..2f) { spec = spec.copy(duration = it) }
        },
        DemoPage(
            title = "Shockwave",
            line = "A tap sends a ring across the picture and bends it on the way, like a pebble in water.",
            group = DemoGroup.Touch,
            thumbnail = { ShockwaveThumbnail() },
        ) { ShockwavePage() },
        DemoPage(
            title = "Shake",
            line = "Shakes its head at a wrong password.",
            group = DemoGroup.Touch,
            thumbnail = { ShakeThumbnail() },
        ) { ShakePage() },
    )

private fun dps(value: Float) = "${value.roundToInt()} dp"

@Composable
private fun DurationSetting(
    value: Duration,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Duration) -> Unit,
) = SliderSetting("Duration", value.inWholeMilliseconds / 1000f, range, ::seconds) {
    onChange((it * 1000).roundToInt().milliseconds)
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun PressMe(
    scale: Float,
    enabled: Boolean,
) {
    val interactions = remember { MutableInteractionSource() }
    Box(
        Modifier
            .pressScale(interactions, pressedScale = scale, enabled = enabled)
            .background(Brand.Primary, RoundedCornerShape(50))
            .clickable(interactions, indication = null) {}
            .padding(horizontal = 26.dp, vertical = 14.dp),
    ) {
        Text("Press me", color = Brand.Ink, fontWeight = FontWeight.SemiBold)
    }
}

// Pop

private val PopLooks = listOf("Party" to PopDefaults.Spec, "Gold" to PopDefaults.Gold, "Mint" to PopDefaults.Mint)

private val PopColors =
    listOf(
        "Party" to PopSpec.DefaultColors,
        "Gold" to PopDefaults.Gold.colors,
        "Mint" to PopDefaults.Mint.colors,
        "Glint" to listOf(Brand.Primary, Brand.Pink, Brand.Green),
        "One color" to listOf(Brand.Pink),
    )

/** Two icons and a wide button, because the ring follows the shape of what it is on. */
@OptIn(ExperimentalGlintApi::class)
@Composable
private fun PopStage(spec: PopSpec) {
    var liked by remember { mutableStateOf(false) }
    var starred by remember { mutableStateOf(false) }
    var follows by remember { mutableStateOf(false) }
    Stage {
        Column(Modifier, Arrangement.spacedBy(44.dp), Alignment.CenterHorizontally) {
            Row(Modifier, Arrangement.spacedBy(56.dp)) {
                val heart = Modifier.size(52.dp).clickable(null, null) { liked = !liked }
                LikeIcon(HeartShape, liked, Heart, heart.pop(liked, spec))
                val star = Modifier.size(52.dp).clickable(null, null) { starred = !starred }
                LikeIcon(StarShape, starred, Brand.Gold, star.pop(starred, spec))
            }
            Box(
                Modifier
                    .size(150.dp, 48.dp)
                    .clickable(null, null) { follows = !follows }
                    .pop(follows, spec)
                    .background(if (follows) Brand.Line else Brand.Primary, RoundedCornerShape(50)),
                Alignment.Center,
            ) {
                Text(
                    text = if (follows) "Following" else "Follow",
                    color = if (follows) Brand.Text else Brand.Ink,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun PopThumbnail() {
    var liked by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1.seconds)
            liked = true
            delay(3.seconds)
            liked = false
        }
    }
    LikeIcon(HeartShape, liked, Heart, Modifier.size(44.dp).pop(liked))
}

/** An outline that is filled once it is [on]. */
@Composable
private fun LikeIcon(
    shape: Path,
    on: Boolean,
    color: Color,
    modifier: Modifier,
) = Canvas(modifier) {
    scale(size.width, size.height, pivot = Offset.Zero) {
        if (on) drawPath(shape, color)
        // The line also rounds the corners of the filled shape.
        drawPath(shape, if (on) color else Brand.Muted, style = Stroke(0.085f, join = StrokeJoin.Round))
    }
}

private val Heart = Color(0xFFFF4D7A)

private val HeartShape =
    Path().apply {
        moveTo(0.5f, 0.9f)
        cubicTo(0.2f, 0.68f, 0.07f, 0.51f, 0.07f, 0.34f)
        cubicTo(0.07f, 0.2f, 0.17f, 0.11f, 0.29f, 0.11f)
        cubicTo(0.38f, 0.11f, 0.46f, 0.16f, 0.5f, 0.25f)
        cubicTo(0.54f, 0.16f, 0.62f, 0.11f, 0.71f, 0.11f)
        cubicTo(0.83f, 0.11f, 0.93f, 0.2f, 0.93f, 0.34f)
        cubicTo(0.93f, 0.51f, 0.8f, 0.68f, 0.5f, 0.9f)
        close()
    }

private val StarShape =
    Path().apply {
        for (corner in 0 until 10) {
            val radius = if (corner % 2 == 0) 0.44f else 0.21f
            val angle = (corner * 36f - 90f) * PI.toFloat() / 180f
            val x = 0.5f + radius * cos(angle)
            val y = 0.53f + radius * sin(angle)
            if (corner == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

// Shockwave

private val ShockwaveLooks =
    listOf("Water" to ShockwaveDefaults.Spec, "Drop" to ShockwaveDefaults.Drop, "Blast" to ShockwaveDefaults.Blast)

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun ShockwavePage() {
    var spec by remember { mutableStateOf(ShockwaveDefaults.Spec) }
    var on by remember { mutableStateOf(true) }
    val waves = rememberShockwaveState()
    Stage(height = 360.dp) {
        Sunset(Modifier.fillMaxSize().shockwave(spec, on, waves))
        Text(
            text = "Tap anywhere",
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopStart).padding(22.dp),
        )
    }
    DemoButton("Start one from code") { waves.trigger(Offset(0.68f, 0.5f)) }
    ChoiceSetting("Look", ShockwaveLooks, spec) { spec = it }
    SliderSetting("Radius", spec.radius.value, 40f..900f, ::dps) { spec = spec.copy(radius = it.dp) }
    SliderSetting("Strength", spec.strength.value, 0f..30f, ::dps) { spec = spec.copy(strength = it.dp) }
    SliderSetting("Width", spec.width.value, 10f..160f, ::dps) { spec = spec.copy(width = it.dp) }
    SliderSetting("Color split", spec.chromatic, 0f..1f, ::percent) { spec = spec.copy(chromatic = it) }
    DurationSetting(spec.duration, 0.2f..3f) { spec = spec.copy(duration = it) }
    SwitchSetting("Enabled", on) { on = it }
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun ShockwaveThumbnail() {
    val waves = rememberShockwaveState()
    LaunchedEffect(waves) {
        while (true) {
            delay(1.seconds)
            waves.trigger(Offset(0.3f, 0.6f))
            delay(3.seconds)
        }
    }
    val spec = remember { ShockwaveDefaults.Drop.copy(radius = 200.dp, strength = 7.dp) }
    Sunset(Modifier.fillMaxSize().shockwave(spec, state = waves))
}

/** The horizon and the stripes are straight, so you see what the wave does to them. */
@Composable
private fun Sunset(modifier: Modifier) = Canvas(modifier) {
    val sea = size.height * 0.62f
    val sun = Offset(size.width * 0.68f, sea - size.height * 0.06f)
    val radius = size.minDimension * 0.13f
    drawRect(Brush.verticalGradient(SkyColors, endY = sea))
    val glow = radius * 3.4f
    drawCircle(Brush.radialGradient(listOf(Color(0x99FFE9B8), Color(0x00FFE9B8)), sun, glow), glow, sun)
    drawCircle(Color(0xFFFFF3D2), radius, sun)
    val hills =
        Path().apply {
            moveTo(0f, sea)
            HillCorners.forEachIndexed { i, y -> lineTo(size.width * i / (HillCorners.size - 1), size.height * y) }
            lineTo(size.width, sea)
            close()
        }
    drawPath(hills, Color(0xFF5A2468))
    drawRect(Brush.verticalGradient(SeaColors, startY = sea), Offset(0f, sea))
    val gap = (size.height - sea) / 10f
    for (row in 0 until 9) {
        val y = sea + gap * (row + 0.7f)
        val half = radius * (1.15f - row * 0.05f + (row * 37 % 11) * 0.03f)
        val color = Color(0xFFFFE2A8).copy(alpha = 0.85f - row * 0.075f)
        drawLine(color, Offset(sun.x - half, y), Offset(sun.x + half, y), gap * 0.24f, StrokeCap.Round)
    }
}

private val SkyColors = listOf(Color(0xFF2A1A5E), Color(0xFF8E3587), Color(0xFFF2696B), Color(0xFFFFB56B))
private val SeaColors = listOf(Color(0xFFE8776F), Color(0xFF7B2F74), Color(0xFF2B1550))
private val HillCorners = listOf(0.46f, 0.38f, 0.47f, 0.35f, 0.5f, 0.57f, 0.61f, 0.6f, 0.52f, 0.43f, 0.5f)

// Shake

private val ShakeLooks =
    listOf("Clear" to ShakeDefaults.Spec, "Gentle" to ShakeDefaults.Gentle, "Strong" to ShakeDefaults.Strong)

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun ShakePage() {
    var spec by remember { mutableStateOf(ShakeDefaults.Spec) }
    var mistakes by remember { mutableIntStateOf(0) }
    Stage {
        Column(Modifier.width(260.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            Password(isWrong = mistakes > 0, modifier = Modifier.shake(mistakes, spec).fillMaxWidth())
            Text(
                text = if (mistakes > 0) "Wrong password" else "Any password is wrong here",
                color = if (mistakes > 0) Alarm else Brand.Muted,
            )
            DemoButton("Unlock") { mistakes++ }
        }
    }
    ChoiceSetting("Look", ShakeLooks, spec) { spec = it }
    SliderSetting("Distance", spec.distance.value, 0f..40f, ::dps) { spec = spec.copy(distance = it.dp) }
    SliderSetting("Back and forth", spec.cycles, 0.5f..10f, ::twoDecimals) { spec = spec.copy(cycles = it) }
    DurationSetting(spec.duration, 0.2f..2f) { spec = spec.copy(duration = it) }
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun ShakeThumbnail() {
    var mistakes by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2.seconds)
            mistakes++
        }
    }
    Password(isWrong = true, modifier = Modifier.shake(mistakes, ShakeDefaults.Gentle).width(120.dp), dots = 6)
}

@Composable
private fun Password(
    isWrong: Boolean,
    modifier: Modifier,
    dots: Int = 8,
) = Row(
    modifier
        .height(50.dp)
        .background(Brand.Ink, RoundedCornerShape(16.dp))
        .border(1.5.dp, if (isWrong) Alarm else Brand.Line, RoundedCornerShape(16.dp))
        .padding(horizontal = 16.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) { repeat(dots) { Box(Modifier.size(8.dp).background(Brand.Text, CircleShape)) } }

private val Alarm = Color(0xFFFF5C72)
