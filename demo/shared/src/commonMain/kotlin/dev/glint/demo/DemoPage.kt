package dev.glint.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Sorted by what an app is doing, not by module, because that is how people look for an effect. */
enum class DemoGroup(val title: String) {
    Loading("Loading"),
    Ai("Talking to an AI"),
    Touch("Being touched"),
    Premium("Looking premium"),
    Text("Text and numbers"),
    Moments("Big moments"),
}

/**
 * One effect in the demo.
 *
 * @param line one short sentence that says when to use it.
 * @param thumbnail the effect running small, on the home screen. About 160 x 110 dp.
 * @param content a [Stage] with the effect, then a control for every setting it has.
 */
class DemoPage(
    val title: String,
    val line: String,
    val group: DemoGroup,
    val thumbnail: @Composable BoxScope.() -> Unit,
    val content: @Composable ColumnScope.() -> Unit,
)

/** Where the effect plays. Clips, because an effect in the demo should never cover the controls. */
@Composable
fun Stage(
    height: Dp = 300.dp,
    color: Color = Brand.Surface,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .background(color),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun SliderSetting(
    name: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    show: (Float) -> String = { it.roundToInt().toString() },
    onChange: (Float) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(name, style = MaterialTheme.typography.labelLarge)
            Text(show(value), style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
        }
        Slider(value, onChange, valueRange = range)
    }
}

@Composable
fun SwitchSetting(
    name: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

/** Pick one of a few ready-made values, for example color presets. */
@Composable
fun <T> ChoiceSetting(
    name: String,
    options: List<Pair<String, T>>,
    selected: T,
    onChange: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            options.forEach { (label, value) ->
                val on = value == selected
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) Brand.Ink else Brand.Text,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (on) Brand.Primary else Brand.Line)
                        .clickable { onChange(value) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
fun DemoButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        color = Brand.Ink,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Brand.Primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 13.dp),
    )
}

/** Two decimals without `String.format`, which common code does not have. */
fun twoDecimals(value: Float): String {
    val hundredths = (value * 100).roundToInt()
    val sign = if (hundredths < 0) "-" else ""
    val digits = kotlin.math.abs(hundredths)
    return "$sign${digits / 100}.${(digits % 100).toString().padStart(2, '0')}"
}

fun percent(value: Float): String = "${(value * 100).roundToInt()}%"

fun seconds(value: Float): String = "${twoDecimals(value)} s"

object Brand {
    val Ink = Color(0xFF0A0B0F)
    val Surface = Color(0xFF141821)
    val Line = Color(0xFF232A38)
    val Text = Color(0xFFE6E9F2)
    val Muted = Color(0xFF8A93A6)
    val Primary = Color(0xFF7C8CFF)
    val Gold = Color(0xFFFFCB6B)
    val Green = Color(0xFF5EE6A8)
    val Pink = Color(0xFFFF6FB1)
}
