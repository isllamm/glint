package dev.glint.previews.scenes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.background.AuroraDefaults
import dev.glint.compose.background.MeshGradientDefaults
import dev.glint.compose.background.OrbDefaults
import dev.glint.compose.background.aurora
import dev.glint.compose.background.meshGradient
import dev.glint.compose.background.orb
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.previews.Look
import dev.glint.previews.Scene
import dev.glint.previews.Stage
import dev.glint.previews.rememberSceneTime
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.seconds

// Soft light that fills the picture makes large GIFs. These move slowly enough for 15 frames per second,
// and the aurora is also a little smaller.
val BackgroundScenes: List<Scene> =
    listOf(
        Scene("aurora", 360, 220, seconds = 6f, fps = 15, gifWidth = 320) { Hero() },
        Scene("aurora-old-android", 360, 220, seconds = 6f, fps = 15, gifWidth = 320, shaders = false) { Hero() },
        Scene("mesh-gradient", 360, 220, seconds = 6f, fps = 15) { WalletCard() },
        Scene("mesh-gradient-old-android", 360, 220, seconds = 6f, fps = 15, shaders = false) { WalletCard() },
        Scene("orb", 360, 250, seconds = 6f) { Listening() },
        Scene("orb-old-android", 360, 250, seconds = 6f, shaders = false) { Listening() },
    )

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Hero() =
    Column(
        Modifier
            .fillMaxSize()
            .aurora(AuroraDefaults.Spec.copy(period = 6.seconds))
            .padding(24.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(
            "Wake up rested",
            color = Color.White,
            fontSize = 30.sp,
            lineHeight = 34.sp,
            letterSpacing = (-0.6).sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "Ten quiet minutes before bed. That is all it takes.",
            Modifier.padding(top = 6.dp),
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 13.sp,
        )
        Box(
            Modifier
                .padding(top = 16.dp)
                .background(Color.White, CircleShape)
                .padding(horizontal = 18.dp, vertical = 9.dp),
        ) {
            Text("Start tonight", color = Look.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun WalletCard() =
    Stage {
        val shape = RoundedCornerShape(22.dp)
        Column(
            Modifier
                .size(308.dp, 184.dp)
                .clip(shape)
                .meshGradient(MeshGradientDefaults.Spec.copy(period = 6.seconds))
                .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Holiday fund", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                ContactlessSign()
            }
            Column {
                Text("Balance", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                Text(
                    "$4,280.50",
                    color = Color.White,
                    fontSize = 32.sp,
                    lineHeight = 38.sp,
                    letterSpacing = (-0.8).sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.SpaceBetween) {
                    Text(
                        "\u2022\u2022\u2022\u2022  2047",
                        color = Color.White,
                        fontSize = 13.sp,
                        letterSpacing = 0.8.sp,
                    )
                    Text("08/29", color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }

/** Three waves, as printed on cards you hold to a reader. */
@Composable
private fun ContactlessSign() =
    Canvas(Modifier.size(20.dp)) {
        for (wave in 1..3) {
            val radius = size.width * 0.27f * wave
            drawArc(
                color = Color.White,
                startAngle = -42f,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(-radius + size.width * 0.12f, size.height / 2f - radius),
                size = Size(2f * radius, 2f * radius),
                style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }

/** One spoken word: when it starts, how long it takes and how loud it is. */
private class Word(
    val text: String,
    val at: Float,
    val seconds: Float,
    val loudness: Float,
) {
    fun shownAt(time: Float) = FastOutSlowInEasing.transform(((time - at) / 0.3f).coerceIn(0f, 1f))
}

private val Sentence =
    listOf(
        Word("Wake", at = 0.8f, seconds = 0.42f, loudness = 0.85f),
        Word("me", at = 1.16f, seconds = 0.30f, loudness = 0.55f),
        Word("at", at = 1.42f, seconds = 0.28f, loudness = 0.50f),
        Word("seven", at = 1.72f, seconds = 0.62f, loudness = 1.0f),
        Word("and", at = 2.55f, seconds = 0.30f, loudness = 0.45f),
        Word("play", at = 2.82f, seconds = 0.40f, loudness = 0.75f),
        Word("some", at = 3.16f, seconds = 0.32f, loudness = 0.60f),
        Word("jazz", at = 3.48f, seconds = 0.70f, loudness = 0.95f),
    )

/** A voice with one swell for each word. It is silent when the scene starts and when it ends. */
private fun voiceAt(time: Float): Float {
    var level = 0f
    for (word in Sentence) {
        val part = (time - word.at) / word.seconds
        if (part in 0f..1f) level = max(level, word.loudness * sin(part * PI.toFloat()))
    }
    return level * (0.88f + 0.12f * sin(time * 40f))
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Listening() {
    val time = rememberSceneTime()
    Stage {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(184.dp)
                    .orb(level = { voiceAt(time.floatValue) }, spec = OrbDefaults.Spec.copy(period = 6.seconds)),
            )
            Transcript(time)
        }
    }
}

/** What has been understood so far. It stays centered while it grows. */
@Composable
private fun Transcript(time: FloatState) =
    Layout(
        content = {
            for (word in Sentence) {
                Text(
                    word.text,
                    Modifier.graphicsLayer {
                        val shown = word.shownAt(time.floatValue)
                        // All words leave together, before the scene starts over.
                        alpha = shown * ((5.5f - time.floatValue) / 0.5f).coerceIn(0f, 1f)
                        translationY = (1f - shown) * 6.dp.toPx()
                    },
                    color = Look.Text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        },
    ) { measurables, constraints ->
        val words = measurables.map { it.measure(Constraints()) }
        layout(constraints.maxWidth, words.maxOf { it.height }) {
            val gap = 5.dp.toPx()
            val widths = words.mapIndexed { i, word -> (word.width + gap) * Sentence[i].shownAt(time.floatValue) }
            var x = (constraints.maxWidth + gap - widths.sum()) / 2f
            words.forEachIndexed { i, word ->
                word.place(x.roundToInt(), 0)
                x += widths[i]
            }
        }
    }
