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
package dev.glint.compose.loading

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.AnimatedEffectNode
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.MotionDefaults
import dev.glint.compose.core.phaseOf
import dev.glint.compose.core.requireValidPeriod
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration

private enum class AmbientKind { Breathing, Pulse, Floating }

/**
 * Slow scale in and out, as if the element were breathing.
 *
 * @param amplitude how far the scale moves from its natural size, in `0f..1f`.
 */
@ExperimentalGlintApi
public fun Modifier.breathing(
    amplitude: Float = 0.03f,
    period: Duration = MotionDefaults.AmbientPeriod,
    enabled: Boolean = true,
): Modifier {
    require(amplitude in 0f..1f) { "amplitude must be in 0f..1f, was $amplitude" }
    @OptIn(InternalGlintApi::class)
    requireValidPeriod(period)
    return this then AmbientElement(AmbientKind.Breathing, amplitude, period, enabled)
}

/**
 * Rhythmic fade in and out. Good for "live" or "recording" indicators. The element is fully visible while
 * [enabled] is false, and under reduced motion.
 *
 * @param minAlpha the faintest point of the fade, in `0f..1f`.
 */
@ExperimentalGlintApi
public fun Modifier.pulse(
    minAlpha: Float = 0.4f,
    period: Duration = MotionDefaults.LoadingPeriod,
    enabled: Boolean = true,
): Modifier {
    require(minAlpha in 0f..1f) { "minAlpha must be in 0f..1f, was $minAlpha" }
    @OptIn(InternalGlintApi::class)
    requireValidPeriod(period)
    return this then AmbientElement(AmbientKind.Pulse, minAlpha, period, enabled)
}

/**
 * Gentle vertical drift, as if the element were floating.
 *
 * [amplitude] is a [Dp], not raw pixels: a fixed pixel drift is a different visible
 * distance on every screen density, and every other spatial value in Compose is `Dp`.
 * The conversion happens in `measure`, where a [androidx.compose.ui.unit.Density] is
 * already in scope.
 */
@ExperimentalGlintApi
public fun Modifier.floating(
    amplitude: Dp = 8.dp,
    period: Duration = MotionDefaults.AmbientPeriod,
    enabled: Boolean = true,
): Modifier {
    require(amplitude.value.isFinite()) { "amplitude must be a finite Dp, was $amplitude" }
    @OptIn(InternalGlintApi::class)
    requireValidPeriod(period)
    return this then AmbientElement(AmbientKind.Floating, amplitude.value, period, enabled)
}

private class AmbientElement(
    private val kind: AmbientKind,
    private val magnitude: Float,
    private val period: Duration,
    private val enabled: Boolean,
) : ModifierNodeElement<AmbientNode>() {
    override fun create() = AmbientNode(kind, magnitude, period, enabled)

    override fun update(node: AmbientNode) = node.update(kind, magnitude, period, enabled)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AmbientElement) return false
        return kind == other.kind &&
            magnitude == other.magnitude &&
            period == other.period &&
            enabled == other.enabled
    }

    override fun hashCode(): Int {
        var result = kind.hashCode()
        result = 31 * result + magnitude.hashCode()
        result = 31 * result + period.hashCode()
        result = 31 * result + enabled.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = kind.name.lowercase()
        properties["magnitude"] = magnitude
        properties["period"] = period.toString()
        properties["enabled"] = enabled
    }
}

/**
 * All three of these are pure `graphicsLayer` effects — alpha, scale, translation.
 *
 * That makes them close to free: on Android those are RenderNode properties, so
 * mutating them replays a cached render node instead of redrawing content, and no
 * custom draw code runs at all (DESIGN §5.4). Reach for this shape before writing
 * a `DrawModifierNode`.
 */
private class AmbientNode(
    private var kind: AmbientKind,
    private var magnitude: Float,
    private var period: Duration,
    private var enabled: Boolean,
) : AnimatedEffectNode(),
    LayoutModifierNode {
    private var wave: Float = 0f // -1f..1f, plain var by design. The highest point of a pulse is fully visible.

    override val effectEnabled: Boolean get() = enabled

    override fun onFrame(frameTimeNanos: Long) {
        wave = sin(phaseOf(frameTimeNanos, period) * 2f * PI.toFloat())
        invalidatePlacement()
    }

    override fun onStaticState() {
        // At rest the element looks as if this were not there. For a pulse that is the top of the wave, not its middle.
        wave = if (kind == AmbientKind.Pulse) 1f else 0f
        invalidatePlacement()
    }

    fun update(
        newKind: AmbientKind,
        newMagnitude: Float,
        newPeriod: Duration,
        newEnabled: Boolean,
    ) {
        val needsRestart = newPeriod != period || newEnabled != enabled || newKind != kind
        kind = newKind
        magnitude = newMagnitude
        period = newPeriod
        enabled = newEnabled
        if (needsRestart) restart() else invalidatePlacement()
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                when (kind) {
                    AmbientKind.Breathing -> {
                        val s = 1f + magnitude * wave
                        scaleX = s
                        scaleY = s
                    }

                    AmbientKind.Pulse -> {
                        val mid = (1f + magnitude) / 2f
                        val half = (1f - magnitude) / 2f
                        alpha = mid + half * wave
                    }

                    AmbientKind.Floating -> {
                        // `magnitude` carries Dp for this kind; MeasureScope is a
                        // Density, so the conversion is free and correct per-device.
                        translationY = magnitude.dp.toPx() * wave
                    }
                }
            }
        }
    }
}
