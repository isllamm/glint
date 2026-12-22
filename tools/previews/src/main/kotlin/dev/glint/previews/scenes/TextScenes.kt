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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.text.RollingNumber
import dev.glint.compose.text.StreamingText
import dev.glint.compose.text.TypewriterSpec
import dev.glint.compose.text.TypewriterText
import dev.glint.compose.text.textShine
import dev.glint.previews.At
import dev.glint.previews.Look
import dev.glint.previews.Scene
import dev.glint.previews.Stage
import dev.glint.previews.rememberSceneTime

val TextScenes: List<Scene> =
    listOf(
        Scene("text-shine", 380, 200, seconds = 2f) { Thinking() },
        Scene("streaming-text", 400, 256, seconds = 6f) { TwoAnswers() },
        Scene("typewriter", 400, 200, seconds = 6f) { TwoLines() },
        Scene("rolling-number", 380, 250, seconds = 6f) { Wallet() },
    )

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Thinking() =
    Stage {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 32.dp),
            Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
        ) {
            Question("What should I cook tonight?", Modifier.align(Alignment.End))
            // On the whole row, so the light passes through the icon as well.
            Row(Modifier.textShine(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Spark(Modifier.size(24.dp))
                Text("Thinking…", color = Look.Text, fontSize = 24.sp, fontWeight = FontWeight.Medium)
            }
        }
    }

/** The same answer in two languages, one written from the left and one from the right. */
@OptIn(ExperimentalGlintApi::class)
@Composable
private fun TwoAnswers() =
    Stage {
        val time = rememberSceneTime()
        Row(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
            Chat("Two days in Cairo?", English, LayoutDirection.Ltr, { time.floatValue }, Modifier.weight(1f))
            Chat("يومان في القاهرة؟", Arabic, LayoutDirection.Rtl, { time.floatValue }, Modifier.weight(1f))
        }
    }

private val English =
    answer(
        "Start at the *Citadel* before the crowds, then walk to *Khan el-Khalili* for lunch. " +
            "Keep the *pyramids* for the second morning.",
    )

private val Arabic =
    answer(
        "ابدأ من *القلعة* قبل الزحام، ثم انزل إلى *خان الخليلي* للغداء. " +
            "واترك *الأهرامات* لصباح اليوم الثاني، فالضوء أجمل.",
    )

/** Words between stars are important. */
private fun answer(text: String): AnnotatedString =
    buildAnnotatedString {
        text.split('*').forEachIndexed { i, part ->
            if (i % 2 == 0) {
                append(part)
            } else {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Look.Gold)) { append(part) }
            }
        }
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Chat(
    question: String,
    answer: AnnotatedString,
    direction: LayoutDirection,
    time: () -> Float,
    modifier: Modifier,
) = CompositionLocalProvider(LocalLayoutDirection provides direction) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .fillMaxHeight()
            .background(Look.Surface, shape)
            .border(1.dp, Look.Line, shape)
            .padding(14.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Question(question, Modifier.align(Alignment.End), fontSize = 13)
        val arrived by remember { derivedStateOf { arrivedAt(time() - 0.5f, answer.length, seconds = 2.9f) } }
        StreamingText(
            text = answer.subSequence(0, arrived),
            modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = 1f - ((time() - 5.2f) / 0.5f).coerceIn(0f, 1f) },
            style = TextStyle(color = Look.Text, fontSize = 14.5.sp, lineHeight = 22.sp),
        )
    }
}

/** How much of the answer is there. It comes in uneven pieces, the way a model sends it. */
private fun arrivedAt(
    time: Float,
    length: Int,
    seconds: Float,
): Int {
    if (time <= 0f) return 0
    val pieces = 40
    val piece = (time / seconds * pieces).toInt()
    if (piece >= pieces) return length
    val uneven = (piece * 7919) % 3
    return (length * piece / pieces + uneven).coerceIn(0, length)
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun TwoLines() =
    Stage {
        val time = rememberSceneTime()
        var started by remember { mutableStateOf(false) }
        var second by remember { mutableStateOf(false) }
        At(0.3f) { started = true }
        val style = TextStyle(color = Look.Text, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        val spec = remember { TypewriterSpec(cursorColor = Look.Primary) }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 30.dp)
                .graphicsLayer { alpha = 1f - ((time.floatValue - 5.3f) / 0.5f).coerceIn(0f, 1f) },
            Arrangement.spacedBy(16.dp),
        ) {
            val line = Modifier.fillMaxWidth()
            TypewriterText("Every letter in its place.", line, style, spec, started) { second = true }
            TypewriterText("كل حرف في مكانه، والحروف متصلة", line, style, spec, second)
        }
    }

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun Wallet() =
    Stage {
        var cents by remember { mutableLongStateOf(12_480_50) }
        var change by remember { mutableLongStateOf(1_230_75) }
        for ((at, by) in listOf(0.5f to 250_50L, 1.9f to -2_732_25L, 3.3f to 1_251_00L, 4.7f to 1_230_75L)) {
            At(at) {
                change = by
                cents += by
            }
        }
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier
                .fillMaxSize()
                .padding(16.dp)
                .background(Look.Surface, shape)
                .border(1.dp, Look.Line, shape)
                .padding(horizontal = 24.dp),
            Arrangement.Center,
        ) {
            Text("Total balance", color = Look.Muted, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RollingNumber(
                    value = cents,
                    modifier = Modifier.alignByBaseline(),
                    style = TextStyle(color = Look.Text, fontSize = 37.sp, fontWeight = FontWeight.SemiBold),
                    format = { "$" + money(it) },
                )
                val color = if (change >= 0) Look.Green else Look.Pink
                RollingNumber(
                    value = change,
                    modifier = Modifier.alignByBaseline(),
                    style = TextStyle(color = color, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    format = { (if (it < 0) "−" else "+") + money(it) },
                )
            }
            Box(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(1.dp).background(Look.Line))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(Modifier.fillMaxWidth()) {
                    Text("الرصيد", color = Look.Muted, fontSize = 14.sp)
                    RollingNumber(
                        value = cents,
                        style = TextStyle(color = Look.Gold, fontSize = 34.sp, fontWeight = FontWeight.SemiBold),
                        format = { arabicDigits(money(it)) + " ج.م." },
                    )
                }
            }
        }
    }

private fun money(cents: Long): String {
    val amount = if (cents < 0) -cents else cents
    val whole = (amount / 100).toString().reversed().chunked(3).joinToString(",").reversed()
    return whole + "." + (amount % 100).toString().padStart(2, '0')
}

private fun arabicDigits(text: String): String =
    text
        .map {
            when (it) {
                ',' -> '٬'
                '.' -> '٫'
                else -> '٠' + (it - '0')
            }
        }.joinToString("")

@Composable
private fun Question(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 16,
) = Box(
    modifier
        .background(Look.Line, RoundedCornerShape((fontSize + 2).dp))
        .padding(horizontal = (fontSize - 1).dp, vertical = (fontSize / 2).dp),
) {
    Text(text, color = Look.Text, fontSize = fontSize.sp)
}

/** A star with four points, the sign for "made by AI". */
@Composable
private fun Spark(modifier: Modifier) =
    Spacer(
        modifier.drawBehind {
            val star =
                Path().apply {
                    moveTo(center.x, 0f)
                    quadraticTo(center.x, center.y, size.width, center.y)
                    quadraticTo(center.x, center.y, center.x, size.height)
                    quadraticTo(center.x, center.y, 0f, center.y)
                    quadraticTo(center.x, center.y, center.x, 0f)
                }
            drawPath(star, Brush.linearGradient(listOf(Look.Primary, Look.Pink)))
        },
    )
