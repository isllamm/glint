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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.MotionDefaults
import dev.glint.compose.core.prefersReducedMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Scales this element down while pressed, with spring physics.
 *
 * Takes the same [InteractionSource] you gave `clickable`, rather than detecting
 * gestures itself — that way it never competes for or consumes pointer events:
 *
 * ```
 * val interactions = remember { MutableInteractionSource() }
 * Card(
 *     Modifier
 *         .pressScale(interactions)
 *         .clickable(interactionSource = interactions, indication = null) { open() }
 * )
 * ```
 *
 * Uses [Animatable] rather than a frame loop because press feedback is discrete
 * and interruptible: `animateTo` carries velocity across interruption, which is
 * exactly why hand-rolled press effects feel worse than system ones
 * (DESIGN §5.5).
 *
 * Under OS reduced motion the scale **snaps** instead of springing. It does not stop
 * responding: removing the animation is the accessibility request, removing the
 * feedback would just be a broken-feeling button (DESIGN §2.5).
 *
 * @param pressedScale the scale while pressed. Must be positive and finite; values above
 *   `1f` grow the element instead.
 */
@ExperimentalGlintApi
public fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
    animationSpec: AnimationSpec<Float> = MotionDefaults.PressSpring,
    enabled: Boolean = true,
): Modifier {
    require(pressedScale.isFinite() && pressedScale > 0f) {
        "pressedScale must be positive and finite, was $pressedScale"
    }
    return this then PressScaleElement(interactionSource, pressedScale, animationSpec, enabled)
}

private class PressScaleElement(
    private val interactionSource: InteractionSource,
    private val pressedScale: Float,
    private val animationSpec: AnimationSpec<Float>,
    private val enabled: Boolean,
) : ModifierNodeElement<PressScaleNode>() {
    override fun create() = PressScaleNode(interactionSource, pressedScale, animationSpec, enabled)

    override fun update(node: PressScaleNode) = node.update(interactionSource, pressedScale, animationSpec, enabled)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PressScaleElement) return false
        return interactionSource == other.interactionSource &&
            pressedScale == other.pressedScale &&
            animationSpec == other.animationSpec &&
            enabled == other.enabled
    }

    override fun hashCode(): Int {
        var result = interactionSource.hashCode()
        result = 31 * result + pressedScale.hashCode()
        result = 31 * result + animationSpec.hashCode()
        result = 31 * result + enabled.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "pressScale"
        properties["pressedScale"] = pressedScale
        properties["enabled"] = enabled
    }
}

private class PressScaleNode(
    private var interactionSource: InteractionSource,
    private var pressedScale: Float,
    private var animationSpec: AnimationSpec<Float>,
    private var enabled: Boolean,
) : Modifier.Node(),
    LayoutModifierNode,
    CompositionLocalConsumerModifierNode {
    private val scale = Animatable(1f)
    private var collectJob: Job? = null

    override fun onAttach() {
        observe()
        // A node can be detached mid-press and attached again (lazy list reuse, movable
        // content). The release went unseen, so start from rest.
        if (scale.value != 1f) coroutineScope.launch { scale.snapTo(1f) }
    }

    override fun onDetach() {
        collectJob?.cancel()
        collectJob = null
    }

    private fun observe() {
        collectJob?.cancel()
        collectJob = null
        if (!enabled) return
        collectJob =
            coroutineScope.launch {
                // Two fingers can hold the same element, so track every open press and let
                // go only when the last one ends.
                val held = mutableListOf<PressInteraction.Press>()
                interactionSource.interactions.collect { interaction ->
                    val wasPressed = held.isNotEmpty()
                    when (interaction) {
                        is PressInteraction.Press -> held += interaction
                        is PressInteraction.Release -> held -= interaction.press
                        is PressInteraction.Cancel -> held -= interaction.press
                        else -> return@collect
                    }
                    val isPressed = held.isNotEmpty()
                    if (isPressed == wasPressed) return@collect
                    // Nested launch so a new press interrupts the previous animation
                    // instead of queueing behind it.
                    launch { animateOrSnapTo(if (isPressed) pressedScale else 1f) }
                }
            }
    }

    /**
     * Reduced motion removes the *animation*, not the response. Unlike a continuous
     * effect there is no mid-cycle state to hold here: the press still has to move the
     * element, it just gets there instantly.
     *
     * Read per interaction rather than cached, so a mid-session toggle is picked up on
     * the very next press without any node bookkeeping.
     */
    @OptIn(InternalGlintApi::class)
    private suspend fun animateOrSnapTo(target: Float) {
        if (prefersReducedMotion()) {
            scale.snapTo(target)
        } else {
            scale.animateTo(target, animationSpec)
        }
    }

    fun update(
        newSource: InteractionSource,
        newPressedScale: Float,
        newSpec: AnimationSpec<Float>,
        newEnabled: Boolean,
    ) {
        pressedScale = newPressedScale
        animationSpec = newSpec
        val sourceChanged = newSource != interactionSource
        val enabledChanged = newEnabled != enabled
        interactionSource = newSource
        enabled = newEnabled
        if (sourceChanged || enabledChanged) {
            observe()
            // The matching release will never arrive once we stop listening mid-press, so
            // both cases would otherwise strand the element scaled down.
            coroutineScope.launch { if (enabled) animateOrSnapTo(1f) else scale.snapTo(1f) }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            // scale.value is read inside the layer block, so the read is deferred
            // to the placement/layer phase and never triggers recomposition.
            placeable.placeWithLayer(0, 0) {
                scaleX = scale.value
                scaleY = scale.value
            }
        }
    }
}
