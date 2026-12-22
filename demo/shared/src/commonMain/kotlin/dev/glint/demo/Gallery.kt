package dev.glint.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.GlintProvider
import dev.glint.compose.interaction.pressScale
import dev.glint.compose.loading.ShimmerGroup
import dev.glint.compose.loading.ShimmerSpec
import dev.glint.compose.loading.breathing
import dev.glint.compose.loading.floating
import dev.glint.compose.loading.pulse
import dev.glint.compose.loading.shimmer
import dev.glint.compose.loading.skeleton
import kotlin.time.Duration.Companion.milliseconds

/**
 * The gallery. Doubles as QA surface and as the source of README recordings.
 *
 * Live parameter sliders are the point: DESIGN §7.3 makes this app carry the "try
 * it" burden a browser playground would otherwise have, so every effect needs its
 * knobs exposed rather than a static preview.
 *
 * To sanity-check accessibility: turn on Reduce Motion (iOS) or Remove Animations
 * (Android) while this is running. Effects should freeze mid-cycle — visible but
 * still — not disappear.
 */
@OptIn(ExperimentalGlintApi::class)
@Composable
fun GlintGallery() {
    // One GlintProvider at the root resolves and observes the OS setting for
    // every effect beneath it.
    GlintProvider {
        MaterialTheme {
            Surface(Modifier.fillMaxSize()) {
                var loading by remember { mutableStateOf(true) }
                var angle by remember { mutableFloatStateOf(ShimmerSpec.DefaultAngle) }
                var periodMs by remember { mutableFloatStateOf(1200f) }

                val spec = remember(angle, periodMs) {
                    ShimmerSpec(period = periodMs.toLong().milliseconds, angle = angle)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .safeDrawingPadding()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("Glint", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Effects that hold sixty frames.",
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    Label("Shimmer + skeleton — one shared clock across the group")
                    ShimmerGroup {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(96.dp)
                                    .skeleton(RoundedCornerShape(12.dp))
                                    .shimmer(spec, enabled = loading),
                            )
                            repeat(4) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(18.dp)
                                        .skeleton(RoundedCornerShape(9.dp))
                                        .shimmer(spec, enabled = loading),
                                )
                            }
                        }
                    }

                    Label("Loading")
                    Switch(checked = loading, onCheckedChange = { loading = it })

                    Label("Angle  ${angle.toInt()}°")
                    Slider(
                        value = angle,
                        onValueChange = { angle = it },
                        valueRange = -60f..60f,
                    )

                    Label("Period  ${periodMs.toInt()} ms")
                    Slider(
                        value = periodMs,
                        onValueChange = { periodMs = it },
                        valueRange = 400f..3000f,
                    )

                    Label("Ambient — pure graphicsLayer, near-free")
                    Box(
                        Modifier
                            .size(72.dp)
                            .skeleton(RoundedCornerShape(16.dp))
                            .breathing(),
                    )
                    Box(
                        Modifier
                            .size(72.dp)
                            .skeleton(RoundedCornerShape(16.dp))
                            .pulse(),
                    )
                    Box(
                        Modifier
                            .size(72.dp)
                            .skeleton(RoundedCornerShape(16.dp))
                            .floating(),
                    )

                    PressScaleSection()

                    Spacer(Modifier.height(48.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun PressScaleSection() {
    var pressedScale by remember { mutableFloatStateOf(0.96f) }
    var enabled by remember { mutableStateOf(true) }
    val interactions = remember { MutableInteractionSource() }

    Label("Press scale — press and hold")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .pressScale(interactions, pressedScale = pressedScale, enabled = enabled)
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
            .clickable(interactionSource = interactions, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Text("Press me", color = MaterialTheme.colorScheme.onPrimary)
    }

    Label("Pressed scale  ${(pressedScale * 100).toInt()}%")
    Slider(
        value = pressedScale,
        onValueChange = { pressedScale = it },
        valueRange = 0.8f..1.1f,
    )

    Label("Press scale enabled")
    Switch(checked = enabled, onCheckedChange = { enabled = it })
}

@Composable
private fun Label(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp),
    )
}
