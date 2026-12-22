package dev.glint.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.text.RollingNumber
import dev.glint.compose.text.RollingNumberDefaults
import dev.glint.compose.text.StreamingText
import dev.glint.compose.text.StreamingTextDefaults
import dev.glint.compose.text.TextShineDefaults
import dev.glint.compose.text.TypewriterDefaults
import dev.glint.compose.text.TypewriterText
import dev.glint.compose.text.textShine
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
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

val TextPages: List<DemoPage> = listOf(textShinePage(), streamingTextPage(), typewriterPage(), rollingNumberPage())

@OptIn(ExperimentalGlintApi::class)
private fun textShinePage() =
    DemoPage(
        title = "Text shine",
        line = "Light that runs through the letters. For \"thinking\", or for a title that should feel precious.",
        group = DemoGroup.Ai,
        thumbnail = {
            Text("Thinking…", Modifier.textShine(), Brand.Text, style = MaterialTheme.typography.titleLarge)
        },
    ) {
        var on by remember { mutableStateOf(true) }
        var text by remember { mutableStateOf(ShiningTexts.first().second) }
        var spec by remember { mutableStateOf(TextShineDefaults.Spec) }
        Stage {
            Text(
                text = text,
                modifier = Modifier.padding(24.dp).textShine(spec, on),
                color = Brand.Text,
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        SwitchSetting("Shining", on) { on = it }
        ChoiceSetting("Preset", ShinePresets, spec) { spec = it }
        ChoiceSetting("Text", ShiningTexts, text) { text = it }
        ChoiceSetting("Color of the light", LightColors, spec.color) { spec = spec.copy(color = it) }
        SliderSetting("Width of the light", spec.width, 0.1f..1.5f, ::percent) { spec = spec.copy(width = it) }
        SliderSetting("Lean", spec.angle, -60f..60f, { "${it.roundToInt()}°" }) { spec = spec.copy(angle = it) }
        SliderSetting("Time to cross", spec.period.asSeconds, 0.4f..4f, ::seconds) {
            spec = spec.copy(period = durationOf(it))
        }
        SliderSetting("Pause", spec.pause.asSeconds, 0f..3f, ::seconds) { spec = spec.copy(pause = durationOf(it)) }
        SliderSetting("Letters outside the light", spec.restingAlpha, 0f..1f, ::percent) {
            spec = spec.copy(restingAlpha = it)
        }
    }

private val ShinePresets = listOf("Calm" to TextShineDefaults.Spec, "Gold" to TextShineDefaults.Gold)

private val ShiningTexts =
    listOf("English" to "Thinking…", "Arabic" to "جارٍ التفكير…", "Title" to "Glint Premium")

private val LightColors =
    listOf(
        "Like the text" to Color.Unspecified,
        "Gold" to Color(0xFFFFD27A),
        "Blue" to Brand.Primary,
        "Pink" to Brand.Pink,
    )

@OptIn(ExperimentalGlintApi::class)
private fun streamingTextPage() =
    DemoPage(
        title = "Streaming text",
        line = "An answer that arrives piece by piece fades in, instead of jumping onto the screen.",
        group = DemoGroup.Ai,
        thumbnail = {
            StreamingText(
                text = arriving("Start with a screen that does one job well.", lettersPerSecond = 25f, repeats = true),
                modifier = Modifier.fillMaxWidth().padding(16.dp).align(Alignment.TopStart),
                style = MaterialTheme.typography.bodyMedium.copy(color = Brand.Text),
            )
        },
    ) {
        var answer by remember { mutableStateOf(Answers.first().second) }
        var speed by remember { mutableFloatStateOf(50f) }
        var spec by remember { mutableStateOf(StreamingTextDefaults.Spec) }
        var round by remember { mutableIntStateOf(0) }
        Stage {
            StreamingText(
                text = arriving(answer, speed, round),
                modifier = Modifier.fillMaxWidth().padding(24.dp).align(Alignment.TopStart),
                style = MaterialTheme.typography.bodyLarge.copy(color = Brand.Text),
                spec = spec,
            )
        }
        DemoButton("Ask again") { round++ }
        ChoiceSetting("Answer", Answers, answer) { answer = it }
        SliderSetting("Speed of the model", speed, 10f..200f, { "${it.roundToInt()} letters a second" }) { speed = it }
        SliderSetting("Fade", spec.fade.asSeconds, 0f..2f, ::seconds) { spec = spec.copy(fade = durationOf(it)) }
        SliderSetting("Between two words", spec.stagger.asSeconds, 0f..0.2f, ::milliseconds) {
            spec = spec.copy(stagger = durationOf(it))
        }
    }

private val Answers =
    listOf(
        "English" to
            "Start with one screen that does one job well. Then let every detail earn its place. " +
            "If a button needs an explanation, it needs a better name.",
        "Arabic" to
            "ابدأ بشاشة واحدة تؤدي مهمة واحدة جيدًا. ثم اسأل نفسك: هل يستحق كل تفصيل مكانه؟ " +
            "وإذا احتاج الزر إلى شرح، فهو يحتاج إلى اسم أفضل.",
        "Both" to
            "يعمل Glint على Android وiOS بالكود نفسه، ويكتب العربية وEnglish في سطر واحد، " +
            "حتى مع أرقام مثل 2026 ورموز مثل 👨‍👩‍👧.",
    )

/** Sends [answer] in uneven pieces, the way a model does. A new [round] starts over. */
@Composable
private fun arriving(
    answer: String,
    lettersPerSecond: Float,
    round: Int = 0,
    repeats: Boolean = false,
): String {
    val speed by rememberUpdatedState(lettersPerSecond)
    var arrived by remember(answer, round) { mutableIntStateOf(0) }
    LaunchedEffect(answer, round) {
        do {
            arrived = 0
            while (arrived < answer.length) {
                delay(80)
                val uneven = 0.4f + arrived * 7 % 5 * 0.3f
                arrived = (arrived + (speed * 0.08f * uneven).roundToInt().coerceAtLeast(1)).coerceAtMost(answer.length)
            }
            delay(2500)
        } while (repeats)
    }
    return answer.take(arrived)
}

@OptIn(ExperimentalGlintApi::class)
private fun typewriterPage() =
    DemoPage(
        title = "Typewriter",
        line = "Types a sentence with the small rests a person would make. For a greeting or an empty screen.",
        group = DemoGroup.Text,
        thumbnail = {
            var round by remember { mutableIntStateOf(0) }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(4500)
                    round++
                }
            }
            val style = MaterialTheme.typography.titleLarge.copy(color = Brand.Text)
            key(round) { TypewriterText("Hello, أهلًا", style = style) }
        },
    ) {
        var text by remember { mutableStateOf(Sentences.first().second) }
        var spec by remember { mutableStateOf(TypewriterDefaults.Spec) }
        var playing by remember { mutableStateOf(true) }
        var round by remember { mutableIntStateOf(0) }
        var done by remember(text, round) { mutableStateOf(false) }
        Stage {
            key(round) {
                TypewriterText(
                    text = text,
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    style = MaterialTheme.typography.headlineSmall.copy(color = Brand.Text),
                    spec = spec,
                    playing = playing,
                    onFinished = { done = true },
                )
            }
        }
        DemoButton(if (done) "Type it again" else "Start over") { round++ }
        SwitchSetting("Playing", playing) { playing = it }
        ChoiceSetting("Preset", TypewriterPresets, spec) { spec = it }
        ChoiceSetting("Text", Sentences, text) { text = it }
        SliderSetting("Time per letter", spec.perCharacter.asSeconds, 0.01f..0.2f, ::milliseconds) {
            spec = spec.copy(perCharacter = durationOf(it))
        }
        SwitchSetting("Cursor", spec.cursor) { spec = spec.copy(cursor = it) }
        SwitchSetting("Cursor stays at the end", spec.keepCursor) { spec = spec.copy(keepCursor = it) }
        ChoiceSetting("Color of the cursor", CursorColors, spec.cursorColor) { spec = spec.copy(cursorColor = it) }
    }

private val TypewriterPresets =
    listOf("With a cursor" to TypewriterDefaults.Spec, "Without" to TypewriterDefaults.WithoutCursor)

private val Sentences =
    listOf(
        "English" to "Good morning. What can I help you with today?",
        "Arabic" to "صباح الخير. كيف يمكنني مساعدتك اليوم؟",
        "With marks" to "السَّلامُ عَلَيْكُمْ، أهلًا وسهلًا بك.",
        "Both" to "مرحبًا بك في Compose، والعائلة كلها هنا: 👨‍👩‍👧",
    )

private val CursorColors =
    listOf("Like the text" to Color.Unspecified, "Blue" to Brand.Primary, "Gold" to Brand.Gold, "Pink" to Brand.Pink)

@OptIn(ExperimentalGlintApi::class)
private fun rollingNumberPage() =
    DemoPage(
        title = "Rolling number",
        line = "Digits roll to their new value, so people see that a balance changed and which way it went.",
        group = DemoGroup.Text,
        thumbnail = {
            var cents by remember { mutableLongStateOf(12_480_50) }
            LaunchedEffect(Unit) {
                while (true) {
                    // Adds up to nothing, so the number stays small however long the demo runs.
                    for (change in listOf(250_50L, -2_732_25L, 1_251_00L, 1_230_75L)) {
                        delay(1800)
                        cents += change
                    }
                }
            }
            val style = MaterialTheme.typography.titleLarge.copy(color = Brand.Text)
            RollingNumber(cents, style = style, format = ::dollars)
        },
    ) {
        var cents by remember { mutableLongStateOf(12_480_50) }
        var format by remember { mutableStateOf(NumberFormats.first().second) }
        var spec by remember { mutableStateOf(RollingNumberDefaults.Spec) }
        Stage {
            RollingNumber(
                value = cents,
                style = MaterialTheme.typography.displaySmall.copy(color = Brand.Text),
                format = format,
                spec = spec,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoButton("+ 250") { cents += 250_00 }
            DemoButton("− 3,130") { cents -= 3_130_00 }
            DemoButton("Surprise") { cents = Random.nextLong(1_00, 100_000_00) }
        }
        ChoiceSetting("Preset", RollingPresets, spec) { spec = it }
        ChoiceSetting("Format", NumberFormats, format) { format = it }
        SliderSetting("Time to settle", spec.duration.asSeconds, 0.1f..3f, ::seconds) {
            spec = spec.copy(duration = durationOf(it))
        }
        SliderSetting("Between two digits", spec.stagger.asSeconds, 0f..0.3f, ::milliseconds) {
            spec = spec.copy(stagger = durationOf(it))
        }
        SliderSetting("Soft edges", spec.edgeFade, 0f..1f, ::percent) { spec = spec.copy(edgeFade = it) }
    }

private val RollingPresets = listOf("Calm" to RollingNumberDefaults.Spec, "Quick" to RollingNumberDefaults.Quick)

private val NumberFormats: List<Pair<String, (Long) -> String>> =
    listOf("Dollars" to ::dollars, "Egyptian pounds" to ::egyptianPounds, "Whole number" to ::wholeNumber)

private fun dollars(cents: Long): String = signOf(cents) + "$" + thousands(cents / 100) + "." + twoDigits(cents)

private fun wholeNumber(cents: Long): String = signOf(cents) + thousands(cents / 100)

private fun egyptianPounds(cents: Long): String {
    val amount = thousands(cents / 100, separator = '٬') + "٫" + twoDigits(cents)
    val arabic = amount.map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")
    return signOf(cents) + arabic + " ج.م."
}

private fun signOf(cents: Long) = if (cents < 0) "−" else ""

private fun twoDigits(cents: Long) = (abs(cents) % 100).toString().padStart(2, '0')

private fun thousands(value: Long, separator: Char = ','): String =
    abs(value).toString().reversed().chunked(3).joinToString(separator.toString()).reversed()

private val Duration.asSeconds: Float get() = inWholeMilliseconds / 1000f

private fun durationOf(seconds: Float): Duration = (seconds * 1000).roundToInt().milliseconds

/** For times that are too short to show in seconds. */
private fun milliseconds(seconds: Float): String = "${(seconds * 1000).roundToInt()} ms"
