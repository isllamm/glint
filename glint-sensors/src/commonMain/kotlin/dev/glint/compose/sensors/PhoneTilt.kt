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
package dev.glint.compose.sensors

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalWindowInfo
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.prefersReducedMotion
import dev.glint.compose.surface.TiltState
import kotlin.time.DurationUnit

/**
 * Leans a card as the person moves the phone, the way a holographic card shines when you turn it
 * in your hand.
 *
 * ```
 * val tilt = rememberTiltState()
 * Card(Modifier.phoneTilt(tilt).tilt(tilt).foil(tilt))
 * ```
 *
 * The finger always wins. While somebody holds the card it follows the finger, and after that it
 * goes back to following the phone. On a phone without a gyroscope the card still answers to touch.
 *
 * It needs no permission. The sensor is read 50 times a second, and only while this element is on
 * the screen of an app that is in front. A phone that lies still asks for no frames. Under reduced
 * motion the sensor never starts.
 *
 * Left stays left in right-to-left layouts, because the hand that turns the phone does not mirror.
 *
 * @param state where the card leans. Give the same one to `Modifier.tilt` and `Modifier.foil`.
 * @param enabled when false, the sensor is off and the card goes back to the middle.
 */
@ExperimentalGlintApi
public fun Modifier.phoneTilt(
    state: TiltState,
    spec: PhoneTiltSpec = PhoneTiltDefaults.Spec,
    enabled: Boolean = true,
): Modifier = this then PhoneTiltElement(state, spec, enabled)

private class PhoneTiltElement(
    private val state: TiltState,
    private val spec: PhoneTiltSpec,
    private val enabled: Boolean,
) : ModifierNodeElement<PhoneTiltNode>() {
    override fun create() = PhoneTiltNode(state, spec, enabled)

    override fun update(node: PhoneTiltNode) = node.update(state, spec, enabled)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PhoneTiltElement) return false
        return state == other.state && spec == other.spec && enabled == other.enabled
    }

    override fun hashCode(): Int {
        var result = state.hashCode()
        result = 31 * result + spec.hashCode()
        result = 31 * result + enabled.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "phoneTilt"
        properties["state"] = state
        properties["spec"] = spec
        properties["enabled"] = enabled
    }
}

@OptIn(InternalGlintApi::class)
private class PhoneTiltNode(
    private var state: TiltState,
    private var spec: PhoneTiltSpec,
    private var enabled: Boolean,
) : Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    GlobalPositionAwareModifierNode,
    UnplacedAwareModifierNode,
    ObserverModifierNode,
    TurnListener {
    private var filter = filterFor(spec)
    private var sensor: TurnSubscription? = null

    // Nothing is on the screen until it has a place there.
    private var onScreen = false

    override fun onAttach() = refresh()

    override fun onDetach() = stop()

    override fun onObservedReadsChanged() = refresh()

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        // Clipped bounds, so they are empty once the element is scrolled out of view.
        val visible = !coordinates.boundsInWindow().isEmpty
        if (visible == onScreen) return
        onScreen = visible
        refresh()
    }

    // A list may keep a row that left the screen, with a position that never changes again.
    override fun onUnplaced() {
        onScreen = false
        refresh()
    }

    fun update(
        newState: TiltState,
        newSpec: PhoneTiltSpec,
        newEnabled: Boolean,
    ) {
        if (newState != state) stop()
        if (newSpec != spec) filter = filterFor(newSpec)
        state = newState
        spec = newSpec
        enabled = newEnabled
        refresh()
    }

    override fun onTurn(
        speedX: Float,
        speedY: Float,
        seconds: Float,
    ) {
        if (filter.turn(speedX, speedY, seconds)) state.restAt(filter.x, filter.y)
    }

    private fun refresh() {
        if (!isAttached) return
        var wanted = false
        // The window loses its focus when the app goes to the background or opens a dialog.
        observeReads {
            wanted = enabled && !prefersReducedMotion() && currentValueOf(LocalWindowInfo).isWindowFocused
        }
        if (wanted && onScreen) start() else stop()
    }

    private fun start() {
        if (sensor == null) sensor = listenToTurns(this)
    }

    private fun stop() {
        val running = sensor ?: return
        running.stop()
        sensor = null
        filter.reset()
        state.restAt(0f, 0f)
    }

    private fun filterFor(spec: PhoneTiltSpec) =
        LeanFilter(spec.range, spec.recenter.toDouble(DurationUnit.SECONDS).toFloat())
}
