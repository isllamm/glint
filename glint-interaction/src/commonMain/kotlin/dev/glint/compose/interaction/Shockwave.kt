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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutDirection
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.OneShotEffectNode
import dev.glint.compose.shader.ContentShaderPainter
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderSupport
import kotlin.math.min
import kotlin.math.pow
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit

/**
 * Tap this element and a ring runs out from the finger, bending everything under it like a pebble
 * dropped into water.
 *
 * ```
 * Image(
 *     ...,
 *     modifier = Modifier.clip(RoundedCornerShape(24.dp)).shockwave().clickable { open() },
 * )
 * ```
 *
 * It only watches the touches, so buttons inside keep working and lists keep scrolling. A wave starts
 * when the finger lifts, together with the click, and not under a finger that still covers it.
 * Scrolling, dragging and long presses start none. Four waves can run at once, after that a new one
 * replaces the oldest.
 *
 * To start one from code, pass a [state] and call [ShockwaveState.trigger].
 *
 * | Device | What is drawn |
 * |---|---|
 * | iOS, Android 13+ | One shader that bends the content, pulls its colors apart and lights the edge |
 * | Android 12 and older | The content in thin rings, each scaled a little, under a soft ring of light |
 *
 * Between waves the content is drawn as if this modifier was not there. While one runs, whatever
 * the content draws outside its own bounds is cut off.
 *
 * Under reduced motion nothing bends or travels. A soft ring of light answers where the finger was.
 *
 * @param enabled false ignores touches and [state].
 * @param state only needed to start waves from code.
 */
@ExperimentalGlintApi
public fun Modifier.shockwave(
    spec: ShockwaveSpec = ShockwaveDefaults.Spec,
    enabled: Boolean = true,
    state: ShockwaveState? = null,
): Modifier = this then ShockwaveElement(spec, enabled, state)

/** Ready-made looks. */
public object ShockwaveDefaults {
    /** Clear water. Made for cards and pictures. */
    public val Spec: ShockwaveSpec = ShockwaveSpec()

    /** A single drop, for buttons and other small things. */
    public val Drop: ShockwaveSpec =
        ShockwaveSpec(radius = 150.dp, strength = 5.dp, width = 34.dp, duration = 700.milliseconds)

    /** Heavy glass over the whole screen, for the big moment. */
    public val Blast: ShockwaveSpec =
        ShockwaveSpec(radius = 760.dp, strength = 22.dp, width = 110.dp, duration = 1500.milliseconds, chromatic = 1f)
}

/** Remembers the state that starts waves from code. Pass it to [Modifier.shockwave]. */
@ExperimentalGlintApi
@Composable
public fun rememberShockwaveState(): ShockwaveState = remember { ShockwaveState() }

/** Starts waves in every element that has [Modifier.shockwave] with this state. */
@ExperimentalGlintApi
@Stable
public class ShockwaveState {
    private val nodes = ArrayList<ShockwaveNode>(1)

    /**
     * Starts one wave. Does nothing while the element is not on the screen.
     *
     * @param origin where it starts, as a fraction of the element. `Offset(0f, 0f)` is the top start
     *   corner, so it is mirrored in right-to-left layouts.
     */
    public fun trigger(origin: Offset = Offset(0.5f, 0.5f)) {
        require(origin.isFinite) { "origin must be finite, was $origin" }
        for (node in nodes) node.trigger(origin)
    }

    internal fun add(node: ShockwaveNode) {
        nodes += node
    }

    internal fun remove(node: ShockwaveNode) {
        nodes -= node
    }
}

private class ShockwaveElement(
    private val spec: ShockwaveSpec,
    private val enabled: Boolean,
    private val state: ShockwaveState?,
) : ModifierNodeElement<ShockwaveNode>() {
    override fun create() = ShockwaveNode(spec, enabled, state)

    override fun update(node: ShockwaveNode) = node.update(spec, enabled, state)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShockwaveElement) return false
        return spec == other.spec && enabled == other.enabled && state === other.state
    }

    override fun hashCode(): Int {
        var result = spec.hashCode()
        result = 31 * result + enabled.hashCode()
        result = 31 * result + state.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "shockwave"
        properties["spec"] = spec
        properties["enabled"] = enabled
        properties["state"] = state
    }
}

/** How far a wave has come, as a share of its radius. Water slows it down a little on the way. */
internal fun travelled(part: Float): Float = 1f - (1f - part).pow(1.5f)

/** How strong a wave still is. It rises for a moment first, because water takes time to answer. */
internal fun remaining(part: Float): Float = smooth(min(1f, part / 0.09f)) * (1f - part).pow(1.4f)

/** The same for a ring that stands still: quickly there, and slowly gone. */
internal fun glimpse(part: Float): Float = smooth(min(stretch(part, 0f, 0.2f), 1f - stretch(part, 0.3f, 1f)))

@OptIn(InternalGlintApi::class, ExperimentalGlintApi::class)
internal class ShockwaveNode(
    private var spec: ShockwaveSpec,
    private var enabled: Boolean,
    private var state: ShockwaveState?,
) : OneShotEffectNode(),
    DrawModifierNode,
    PointerInputModifierNode {
    private val taps = TapTracker()
    private val painter = ContentShaderPainter(ShockwaveShader)
    private var rings: ShockwaveRings? = null

    // Seconds since the run started. A run goes on until the last wave has died out.
    private var now = 0f

    // Fractions of the element, so a wave stays in its place when the size changes.
    private val originX = FloatArray(MaxWaves)
    private val originY = FloatArray(MaxWaves)
    private val startedAt = FloatArray(MaxWaves) { Never }

    /** What the shader and the fallback draw: center, front and strength of every wave, in pixels. */
    private val waves = FloatArray(MaxWaves * 4)

    override fun onAttach() {
        super.onAttach()
        state?.add(this)
    }

    override fun onDetach() {
        state?.remove(this)
        taps.forgetAll()
        super.onDetach()
    }

    fun update(
        newSpec: ShockwaveSpec,
        newEnabled: Boolean,
        newState: ShockwaveState?,
    ) {
        if (newState !== state) {
            state?.remove(this)
            newState?.add(this)
        }
        spec = newSpec
        enabled = newEnabled
        state = newState
        // A finger that went down before the change may never report back.
        if (!enabled) taps.forgetAll()
    }

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        // In the last pass everybody else has decided what the touch means to them.
        if (pass != PointerEventPass.Final || !enabled || min(bounds.width, bounds.height) == 0) return
        val touch = currentValueOf(LocalViewConfiguration)
        for (change in pointerEvent.changes) {
            val id = change.id.value
            val at = change.position
            if (change.changedToDownIgnoreConsumed()) {
                taps.down(id, at.x, at.y, change.uptimeMillis)
            } else if (change.changedToUpIgnoreConsumed()) {
                if (taps.up(id, change.uptimeMillis, touch.longPressTimeoutMillis)) {
                    launch(at.x / bounds.width, at.y / bounds.height)
                }
            } else {
                taps.move(id, at.x, at.y, change.isConsumed, touch.touchSlop)
            }
        }
    }

    override fun onCancelPointerInput() {
        taps.forgetAll()
    }

    // Watching must not take a touch away from whatever lies behind this element.
    override fun sharePointerInputWithSiblings(): Boolean = true

    fun trigger(origin: Offset) {
        if (!enabled) return
        val isRtl = requireLayoutDirection() == LayoutDirection.Rtl
        launch(if (isRtl) 1f - origin.x else origin.x, origin.y)
    }

    private fun launch(x: Float, y: Float) {
        if (!isPlaying) {
            now = 0f
            play()
            // Out of sight, a run ends before it begins.
            if (!isPlaying) return
        }
        var oldest = 0
        for (i in 1 until MaxWaves) if (startedAt[i] < startedAt[oldest]) oldest = i
        originX[oldest] = x
        originY[oldest] = y
        startedAt[oldest] = now
    }

    override fun onPlay(seconds: Float): Boolean {
        now = seconds
        invalidateDraw()
        val newest = startedAt.max()
        return now - newest < life()
    }

    override fun onRest() {
        startedAt.fill(Never)
        // The recorded picture of the content is not needed until the next tap.
        painter.release()
        rings?.release()
        if (isAttached) invalidateDraw()
    }

    private fun life(): Float = if (calm) CalmSeconds else spec.duration.toDouble(DurationUnit.SECONDS).toFloat()

    override fun ContentDrawScope.draw() {
        if (!isPlaying || size.width <= 0f || size.height <= 0f) {
            drawContent()
            return
        }
        layWaves()
        if (!calm && currentValueOf(LocalShaderSupport) == ShaderSupport.Full) {
            drawWithShader()
            return
        }
        val rings = rings ?: ShockwaveRings().also { rings = it }
        if (calm) rings.drawCalm(this, waves, spec) else rings.draw(this, requireGraphicsContext(), waves, spec)
    }

    private fun ContentDrawScope.layWaves() {
        val life = life()
        for (i in 0 until MaxWaves) {
            val part = ((now - startedAt[i]) / life).coerceIn(0f, 1f)
            waves[i * 4] = originX[i] * size.width
            waves[i * 4 + 1] = originY[i] * size.height
            waves[i * 4 + 2] = if (calm) spec.width.toPx() * 0.6f else travelled(part) * spec.radius.toPx()
            waves[i * 4 + 3] = if (calm) glimpse(part) else remaining(part)
        }
    }

    private fun ContentDrawScope.drawWithShader() {
        with(painter.uniforms) {
            set("size", size)
            set("waves", waves)
            set("strength", spec.strength.toPx())
            set("width", spec.width.toPx())
            set("chromatic", spec.chromatic)
        }
        painter.draw(this, requireGraphicsContext())
    }

    companion object {
        const val MaxWaves = 4
        private const val Never = -1e6f

        /** How long the still ring is there, whatever the spec says about a moving one. */
        private const val CalmSeconds = 0.6f
    }
}
