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
package dev.glint.compose.interaction

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutDirection
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.OneShotEffectNode
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit

/**
 * Shakes this element from side to side, the way people say no. For a wrong password or a card that
 * cannot be swiped any further.
 *
 * ```
 * var mistakes by remember { mutableIntStateOf(0) }
 *
 * PasswordField(Modifier.shake(trigger = mistakes))
 * Button(onClick = { if (!unlock()) mistakes++ }) { Text("Unlock") }
 * ```
 *
 * It plays every time [trigger] changes, but not when the element first appears, so a screen that
 * opens with an error on it stays quiet. A change to null does not play either. That makes an error
 * text a good trigger, as long as the same one does not come twice in a row.
 *
 * Put it in front of the background and the border, so they move along. Only the drawing moves and
 * nothing around it is laid out again. A parent that clips needs [ShakeSpec.distance] of room on
 * both sides.
 *
 * Looks the same on every device, no shader is needed. Under reduced motion the element stays where
 * it is and dims for a moment. Screen readers do not notice a shake, so also say what went wrong.
 */
@ExperimentalGlintApi
public fun Modifier.shake(trigger: Any?, spec: ShakeSpec = ShakeDefaults.Spec): Modifier =
    this then ShakeElement(trigger, spec)

/** Ready-made looks. */
public object ShakeDefaults {
    /** A clear no. Made for text fields. */
    public val Spec: ShakeSpec = ShakeSpec()

    /** A small reminder, for something that is only missing. */
    public val Gentle: ShakeSpec = ShakeSpec(distance = 5.dp, cycles = 2.5f, duration = 420.milliseconds)

    /** For large cards, and for the last try. */
    public val Strong: ShakeSpec = ShakeSpec(distance = 20.dp, cycles = 5f, duration = 750.milliseconds)
}

private class ShakeElement(
    private val trigger: Any?,
    private val spec: ShakeSpec,
) : ModifierNodeElement<ShakeNode>() {
    override fun create() = ShakeNode(trigger, spec)

    override fun update(node: ShakeNode) = node.update(trigger, spec)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShakeElement) return false
        return trigger == other.trigger && spec == other.spec
    }

    override fun hashCode(): Int = 31 * trigger.hashCode() + spec.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "shake"
        properties["trigger"] = trigger
        properties["spec"] = spec
    }
}

/**
 * Where the element is during a shake, from -1 to 1. It starts and ends at exactly 0.
 *
 * @param part 0 at the start of the run, 1 at the end.
 */
internal fun shakeAt(part: Float, cycles: Float): Float {
    if (part <= 0f || part >= 1f) return 0f
    // Nothing is lost before the first swing is complete, so that one goes all the way.
    val firstPeak = min(0.25f / cycles, 0.5f)
    val left = min(1f, (1f - part) / (1f - firstPeak))
    return sin(2f * PI.toFloat() * cycles * part) * left.pow(1.8f)
}

@OptIn(InternalGlintApi::class)
private class ShakeNode(
    private var trigger: Any?,
    private var spec: ShakeSpec,
) : OneShotEffectNode(),
    LayoutModifierNode {
    // Only the layer reads these. So a new value moves the finished picture, and nothing is composed,
    // laid out or drawn again.
    private var shift by mutableFloatStateOf(0f)
    private var dim by mutableFloatStateOf(0f)

    // What was left of the last shake when this one began. It fades out instead of jumping away.
    private var shiftBefore = 0f
    private var dimBefore = 0f

    /** 1 when the first swing goes to the right, -1 when it goes to the left. */
    private var side = 1f

    private var isNew = true

    private val layer: GraphicsLayerScope.() -> Unit = {
        translationX = shift
        alpha = 1f - dim
    }

    override fun onAttach() {
        super.onAttach()
        // A list hands the node of one row to another row, together with that row's state. Whatever
        // changes along with the attach is not something a person did.
        isNew = true
        sideEffect { isNew = false }
    }

    fun update(newTrigger: Any?, newSpec: ShakeSpec) {
        spec = newSpec
        if (newTrigger == trigger) return
        trigger = newTrigger
        if (newTrigger != null && !isNew) shake()
    }

    private fun shake() {
        shiftBefore = shift
        dimBefore = dim
        side =
            when {
                // Swinging back first makes two shakes look like one longer one.
                shift > 0f -> -1f

                shift < 0f -> 1f

                requireLayoutDirection() == LayoutDirection.Rtl -> -1f

                else -> 1f
            }
        play()
        invalidatePlacement()
    }

    override fun onPlay(seconds: Float): Boolean {
        val part = seconds / if (calm) CalmSeconds else spec.duration.toDouble(DurationUnit.SECONDS).toFloat()
        if (calm) {
            shift = 0f
            dim = max(Dimmed * glimpse(min(part, 1f)), dimBefore * (1f - stretch(part, 0f, 0.25f)))
        } else {
            val reach = with(requireDensity()) { spec.distance.toPx() }
            val rest = shiftBefore * (1f - smooth(stretch(part, 0f, 0.12f)))
            shift = (side * reach * shakeAt(part, spec.cycles) + rest).coerceIn(-reach, reach)
        }
        return part < 1f
    }

    override fun onRest() {
        shift = 0f
        dim = 0f
        if (isAttached) invalidatePlacement()
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            // No layer at rest, so a long list of fields does not pay for shakes that never come.
            if (isPlaying) placeable.placeWithLayer(0, 0, layerBlock = layer) else placeable.place(0, 0)
        }
    }

    private companion object {
        /** How much darker the element gets at most when it may not move. */
        const val Dimmed = 0.6f
        const val CalmSeconds = 0.6f
    }
}
