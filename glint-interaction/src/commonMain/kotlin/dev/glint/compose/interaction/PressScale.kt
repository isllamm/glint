package dev.glint.compose.interaction

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.MotionDefaults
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
 */
@ExperimentalGlintApi
public fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
    animationSpec: AnimationSpec<Float> = MotionDefaults.PressSpring,
): Modifier = this then PressScaleElement(interactionSource, pressedScale, animationSpec)

private class PressScaleElement(
    private val interactionSource: InteractionSource,
    private val pressedScale: Float,
    private val animationSpec: AnimationSpec<Float>,
) : ModifierNodeElement<PressScaleNode>() {

    override fun create() = PressScaleNode(interactionSource, pressedScale, animationSpec)

    override fun update(node: PressScaleNode) =
        node.update(interactionSource, pressedScale, animationSpec)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PressScaleElement) return false
        return interactionSource == other.interactionSource &&
            pressedScale == other.pressedScale &&
            animationSpec == other.animationSpec
    }

    override fun hashCode(): Int {
        var result = interactionSource.hashCode()
        result = 31 * result + pressedScale.hashCode()
        result = 31 * result + animationSpec.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "pressScale"
        properties["pressedScale"] = pressedScale
    }
}

private class PressScaleNode(
    private var interactionSource: InteractionSource,
    private var pressedScale: Float,
    private var animationSpec: AnimationSpec<Float>,
) : Modifier.Node(), LayoutModifierNode {

    private val scale = Animatable(1f)
    private var collectJob: Job? = null

    override fun onAttach() {
        observe()
    }

    override fun onDetach() {
        collectJob?.cancel()
        collectJob = null
    }

    private fun observe() {
        collectJob?.cancel()
        collectJob = coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                val target = when (interaction) {
                    is PressInteraction.Press -> pressedScale
                    is PressInteraction.Release, is PressInteraction.Cancel -> 1f
                    else -> return@collect
                }
                // Nested launch so a new press interrupts the previous animation
                // instead of queueing behind it.
                launch { scale.animateTo(target, animationSpec) }
            }
        }
    }

    fun update(
        newSource: InteractionSource,
        newPressedScale: Float,
        newSpec: AnimationSpec<Float>,
    ) {
        pressedScale = newPressedScale
        animationSpec = newSpec
        if (newSource != interactionSource) {
            interactionSource = newSource
            observe()
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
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
