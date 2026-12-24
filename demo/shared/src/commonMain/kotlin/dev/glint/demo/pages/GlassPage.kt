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
package dev.glint.demo.pages

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.PopupProperties
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.surface.LiquidGlassDefaults
import dev.glint.compose.surface.LiquidGlassSpec
import dev.glint.compose.surface.behindGlass
import dev.glint.compose.surface.liquidGlass
import dev.glint.compose.surface.rememberGlassState
import dev.glint.demo.Brand
import dev.glint.demo.ChoiceSetting
import dev.glint.demo.DemoGroup
import dev.glint.demo.DemoPage
import dev.glint.demo.SliderSetting
import dev.glint.demo.Stage
import dev.glint.demo.SwitchSetting
import dev.glint.demo.percent
import dev.glint.demo.twoDecimals
import kotlin.math.roundToInt

@OptIn(ExperimentalGlintApi::class)
val GlassPage: DemoPage =
    DemoPage(
        title = "Liquid glass",
        line = "Glass that bends what is behind it. Drag the drop, scroll the page, open the menu and the dialog.",
        group = DemoGroup.Premium,
        thumbnail = { GlassThumbnail() },
    ) {
        var on by remember { mutableStateOf(true) }
        var spec by remember { mutableStateOf(LiquidGlassDefaults.Spec) }
        var corner by remember { mutableFloatStateOf(32f) }
        Stage(height = 400.dp, color = Paper) { GlassOverAPage(spec, on, corner.dp) }
        SwitchSetting("Enabled", on) { on = it }
        ChoiceSetting("Glass", GlassPresets, spec) { spec = it }
        SliderSetting("Blur", spec.blur.value, 0f..32f, ::dps) { spec = spec.copy(blur = it.dp) }
        SliderSetting("Curved edge", spec.rim.value, 0f..40f, ::dps) { spec = spec.copy(rim = it.dp) }
        SliderSetting("Bend", spec.bend.value, 0f..64f, ::dps) { spec = spec.copy(bend = it.dp) }
        SliderSetting("Color fringe", spec.fringe, 0f..1f, ::percent) { spec = spec.copy(fringe = it) }
        SliderSetting("Zoom", spec.zoom, 0.5f..2f, ::twoDecimals) { spec = spec.copy(zoom = it) }
        SliderSetting("Shine", spec.shine, 0f..1f, ::percent) { spec = spec.copy(shine = it) }
        SliderSetting("Tint", spec.tint.alpha, 0f..1f, ::percent) { spec = spec.copy(tint = spec.tint.copy(alpha = it)) }
        SliderSetting("Corners of the bar", corner, 0f..32f, ::dps) { corner = it }
    }

private val GlassPresets =
    listOf(
        "Clear" to LiquidGlassDefaults.Spec,
        "Frosted" to LiquidGlassDefaults.Frosted,
        "Smoked" to LiquidGlassDefaults.Smoked,
        "Lens" to LiquidGlassDefaults.Lens,
    )

private val Paper = Color(0xFFF4F1EA)

private val Covers =
    listOf(
        listOf(Color(0xFFFF6B6B), Color(0xFFFFC46B)),
        listOf(Color(0xFF4F7CFF), Color(0xFF7BE0FF)),
        listOf(Color(0xFF12B886), Color(0xFFC0F26B)),
        listOf(Color(0xFF8A4FFF), Color(0xFFFF7BD5)),
        listOf(Color(0xFF14171F), Color(0xFF5C6784)),
        listOf(Color(0xFFFF9F43), Color(0xFFFF5C8A)),
    )

private fun dps(value: Float) = "${value.roundToInt()} dp"

@OptIn(ExperimentalGlintApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun GlassOverAPage(
    spec: LiquidGlassSpec,
    enabled: Boolean,
    corner: Dp,
) = Box(Modifier.fillMaxSize()) {
    val glass = rememberGlassState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .behindGlass(glass)
            .background(Paper)
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "The edge of a drop bends light, so the world inside it looks squeezed together.",
            color = Brand.Ink,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        (Covers + Covers).chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
                row.forEach { colors ->
                    Box(Modifier.weight(1f).height(110.dp).background(Brush.linearGradient(colors), RoundedCornerShape(18.dp)))
                }
            }
        }
    }

    // Read while placing, so dragging the drop recomposes nothing.
    var drop by remember { mutableStateOf(Offset(150f, 60f)) }
    Box(
        Modifier
            .offset { IntOffset((drop.x * density).roundToInt(), (drop.y * density).roundToInt()) }
            .size(124.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, moved ->
                    change.consume()
                    drop += Offset(moved.x / density, moved.y / density)
                }
            }
            .liquidGlass(glass, CircleShape, spec, enabled),
    )
    var menuOpen by remember { mutableStateOf(false) }
    var dialogOpen by remember { mutableStateOf(false) }
    val isDark = enabled && spec.tint.alpha > 0.3f && spec.tint.luminance() < 0.3f
    val ink = if (isDark) Color.White else Brand.Ink
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(18.dp)
            .fillMaxWidth()
            .height(64.dp)
            .liquidGlass(glass, RoundedCornerShape(corner), spec, enabled),
        Arrangement.SpaceEvenly,
        Alignment.CenterVertically,
    ) {
        GlassWord("Home", ink) { menuOpen = false }
        Box {
            GlassWord("Menu", ink) { menuOpen = !menuOpen }
            BackHandler(enabled = menuOpen) { menuOpen = false }
            // The menu and the dialog are windows of their own. This menu stays open while the page is scrolled.
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                modifier = Modifier.liquidGlass(glass, RoundedCornerShape(28.dp), spec, enabled),
                offset = DpOffset(0.dp, (-240).dp),
                properties = PopupProperties(dismissOnClickOutside = false),
                shape = RoundedCornerShape(28.dp),
                containerColor = Color.Transparent,
                shadowElevation = 0.dp,
            ) {
                listOf("Share", "Save", "Report").forEach {
                    DropdownMenuItem({ Text(it, color = ink) }, onClick = { menuOpen = false })
                }
            }
        }
        GlassWord("Dialog", ink) {
            menuOpen = false
            dialogOpen = true
        }
    }
    if (dialogOpen) {
        Dialog(onDismissRequest = { dialogOpen = false }) {
            Column(
                Modifier.size(280.dp, 180.dp).liquidGlass(glass, RoundedCornerShape(36.dp), spec, enabled),
                Arrangement.Center,
                Alignment.CenterHorizontally,
            ) {
                Text("Leave this page?", color = ink, style = MaterialTheme.typography.titleLarge)
                GlassWord("Close", ink) { dialogOpen = false }
            }
        }
    }
}

@Composable
private fun GlassWord(
    word: String,
    color: Color,
    onClick: () -> Unit,
) = Text(
    text = word,
    color = color,
    style = MaterialTheme.typography.titleSmall,
    modifier = Modifier.clip(CircleShape).clickable(onClick = onClick).padding(16.dp, 12.dp),
)

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun GlassThumbnail() =
    Box(Modifier.fillMaxSize()) {
        val glass = rememberGlassState()
        val way by rememberInfiniteTransition().animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
        )
        Canvas(Modifier.fillMaxSize().behindGlass(glass)) {
            drawRect(Paper)
            val step = size.width / 6f
            for (i in 0..8) {
                val at = i * step - size.height * 0.3f
                drawLine(
                    brush = Brush.verticalGradient(Covers[i % Covers.size]),
                    start = Offset(at, size.height),
                    end = Offset(at + size.height * 0.6f, 0f),
                    strokeWidth = step * 0.55f,
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.Center)
                .offset { IntOffset((way * 34.dp.toPx()).roundToInt(), 0) }
                .size(72.dp)
                .liquidGlass(glass, CircleShape, LiquidGlassDefaults.Lens.copy(rim = 18.dp, bend = 26.dp)),
        )
    }
