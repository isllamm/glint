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
package dev.glint.compose.surface

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.prefersReducedMotion

/**
 * Leans this element toward the finger in 3D, and lets it spring back.
 *
 * ```
 * val tilt = rememberTiltState()
 * Card(Modifier.tilt(tilt))
 * ```
 *
 * It only watches the finger. Clicks still arrive, and a list of tilting cards still scrolls: as
 * soon as the list takes over, the card lets go. A mouse or a pen tilts it by hovering.
 *
 * The turned element may reach a little outside its place, so do not put `Modifier.clip` before it.
 * It follows the finger, so it is the same in right-to-left layouts. It looks the same on every
 * Android version and on iOS.
 *
 * Under reduced motion it does not turn. It only takes [TiltSpec.liftedScale] while held, without an
 * animation, so a touch still gets an answer.
 *
 * @param state where the card leans. Give the same one to [Modifier.foil] to move its light.
 * @param enabled when false, touches are ignored and a card that is being held springs back.
 */
@ExperimentalGlintApi
public fun Modifier.tilt(
    state: TiltState,
    spec: TiltSpec = TiltDefaults.Spec,
    enabled: Boolean = true,
): Modifier = this then TiltElement(state, spec, enabled)

@OptIn(ExperimentalGlintApi::class)
private class TiltElement(
    private val state: TiltState,
    private val spec: TiltSpec,
    private val enabled: Boolean,
) : ModifierNodeElement<TiltNode>() {
    override fun create() = TiltNode(state, spec, enabled)

    override fun update(node: TiltNode) = node.update(state, spec, enabled)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TiltElement) return false
        return state == other.state && spec == other.spec && enabled == other.enabled
    }

    override fun hashCode(): Int {
        var result = state.hashCode()
        result = 31 * result + spec.hashCode()
        result = 31 * result + enabled.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "tilt"
        properties["state"] = state
        properties["spec"] = spec
        properties["enabled"] = enabled
    }
}

@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
private class TiltNode(
    private var state: TiltState,
    private var spec: TiltSpec,
    private var enabled: Boolean,
) : Modifier.Node(),
    LayoutModifierNode,
    PointerInputModifierNode,
    CompositionLocalConsumerModifierNode {
    /** The one pointer this card follows. A second finger changes nothing. */
    private var followed: PointerId? = null

    /** True for a finger that stopped a moving list. It never meant this card. */
    private var caughtByParent = false

    /** Compose also calls this when the element is removed while a finger or a mouse is on it. */
    override fun onCancelPointerInput() = letGo()

    fun update(
        newState: TiltState,
        newSpec: TiltSpec,
        newEnabled: Boolean,
    ) {
        // The end of this touch will not be seen any more, so end it here.
        if (newState != state || !newEnabled) letGo()
        val looksDifferent = newState != state || newSpec != spec
        state = newState
        spec = newSpec
        enabled = newEnabled
        if (looksDifferent) invalidatePlacement()
    }

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (!enabled) return
        if (pass == PointerEventPass.Initial) {
            // Parents come first here, so this is where a list that was still moving catches a finger.
            val change = pointerEvent.changes.first()
            if (change.changedToDownIgnoreConsumed()) caughtByParent = change.isConsumed
        }
        // Everyone else has decided by now, so a move that is still free is ours to follow.
        if (pass == PointerEventPass.Final) follow(pointerEvent, bounds)
    }

    private fun follow(event: PointerEvent, bounds: IntSize) {
        val held = event.changes.firstOrNull { it.id == followed }
        val change = held ?: event.changes.first()
        when {
            !change.pressed -> if (hoversInside(event, change, bounds)) lean(change, bounds) else letGo()

            change.changedToDownIgnoreConsumed() -> if (followed == null && !caughtByParent) lean(change, bounds)

            held == null -> Unit

            // A scroll or a drag took this move, and will take the rest of them too.
            held.isConsumed && held.positionChangedIgnoreConsumed() -> letGo()

            else -> lean(held, bounds)
        }
    }

    /**
     * A mouse or a pen above the element, not touching it. A pen that was just lifted does not count:
     * not every pen can hover, so there may never be another event from it.
     */
    private fun hoversInside(
        event: PointerEvent,
        change: PointerInputChange,
        bounds: IntSize,
    ): Boolean {
        val canHover =
            when (change.type) {
                PointerType.Mouse -> true
                PointerType.Stylus, PointerType.Eraser -> !change.previousPressed
                else -> false
            }
        return canHover && event.type != PointerEventType.Exit && !change.isOutOfBounds(bounds, Size.Zero)
    }

    private fun lean(change: PointerInputChange, bounds: IntSize) {
        if (bounds.width == 0 || bounds.height == 0) return
        followed = change.id
        state.tiltTo(
            x = change.position.x / bounds.width * 2f - 1f,
            y = change.position.y / bounds.height * 2f - 1f,
        )
    }

    private fun letGo() {
        // Only what this node started. An app may be moving the same state from a sensor.
        if (followed == null) return
        followed = null
        state.release()
    }

    // State is read in here, so a movement only updates the layer. Nothing is laid out or redrawn.
    private val turn: GraphicsLayerScope.() -> Unit = {
        val lifted = 1f + (spec.liftedScale - 1f) * state.lift
        scaleX = lifted
        scaleY = lifted
        if (!prefersReducedMotion()) {
            rotationX = -state.y * spec.maxAngle
            rotationY = state.x * spec.maxAngle
            cameraDistance = cameraDistanceFor(spec.perspective, maxOf(size.width, size.height))
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.placeWithLayer(0, 0, layerBlock = turn) }
    }
}

/**
 * The layer property that gives the wanted [perspective] on an element with this longer side.
 *
 * Counted from the size of the element, so a small card looks just as deep as a large one. One unit
 * of camera distance is 72 pixels, on Android and on iOS.
 */
internal fun cameraDistanceFor(perspective: Float, longerSide: Float): Float {
    val eyeToElement = longerSide.coerceAtLeast(1f) / perspective.coerceAtLeast(0.001f)
    return eyeToElement / 72f
}
