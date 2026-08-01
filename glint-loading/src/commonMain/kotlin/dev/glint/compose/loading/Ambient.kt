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
import dev.glint.compose.core.AnimatedEffectNode
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.MotionDefaults
import dev.glint.compose.core.phaseOf
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration

private enum class AmbientKind { Breathing, Pulse, Floating }

/** Slow scale in and out, as if the element were breathing. */
@ExperimentalGlintApi
public fun Modifier.breathing(
    amplitude: Float = 0.03f,
    period: Duration = MotionDefaults.AmbientPeriod,
    enabled: Boolean = true,
): Modifier = this then AmbientElement(AmbientKind.Breathing, amplitude, period, enabled)

/** Rhythmic fade in and out. Good for "live" or "recording" indicators. */
@ExperimentalGlintApi
public fun Modifier.pulse(
    minAlpha: Float = 0.4f,
    period: Duration = MotionDefaults.LoadingPeriod,
    enabled: Boolean = true,
): Modifier = this then AmbientElement(AmbientKind.Pulse, minAlpha, period, enabled)

/** Gentle vertical drift, as if the element were floating. */
@ExperimentalGlintApi
public fun Modifier.floating(
    amplitudePx: Float = 8f,
    period: Duration = MotionDefaults.AmbientPeriod,
    enabled: Boolean = true,
): Modifier = this then AmbientElement(AmbientKind.Floating, amplitudePx, period, enabled)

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
) : AnimatedEffectNode(), LayoutModifierNode {

    private var wave: Float = 0f   // -1f..1f, plain var by design

    override val effectEnabled: Boolean get() = enabled

    override fun onFrame(frameTimeNanos: Long) {
        wave = sin(phaseOf(frameTimeNanos, period) * 2f * PI.toFloat())
        invalidatePlacement()
    }

    override fun onStaticState() {
        wave = 0f   // mid-cycle: full opacity, natural scale, no offset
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

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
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
                        translationY = magnitude * wave
                    }
                }
            }
        }
    }
}
