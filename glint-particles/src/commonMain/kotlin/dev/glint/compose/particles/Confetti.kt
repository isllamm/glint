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
package dev.glint.compose.particles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.OneShotEffectNode
import dev.glint.compose.core.requireFinite
import dev.glint.compose.core.requirePositive
import kotlin.math.max
import kotlin.time.DurationUnit

/**
 * Paper confetti over this element, thrown whenever your code says so.
 *
 * Put it on the whole screen and call the state from a click handler:
 *
 * ```
 * val confetti = rememberConfettiState()
 * Box(Modifier.fillMaxSize().confetti(confetti)) {
 *     Button(onClick = { confetti.burst() }) { Text("Place order") }
 * }
 * ```
 *
 * The pieces are drawn on top of the content and cut off at its edges. They never take a touch.
 * All of it is plain drawing, so it looks the same on every version of Android and on iOS.
 *
 * Under reduced motion the pieces appear already spread out, stand still and fade away.
 */
@ExperimentalGlintApi
public fun Modifier.confetti(state: ConfettiState, spec: ConfettiSpec = ConfettiDefaults.Spec): Modifier =
    this
        .then(ConfettiElement(state, spec))
        // The page below keeps a layer of its own. Without it, every frame of confetti would draw
        // the whole page again.
        .graphicsLayer(PlainLayer)

private val PlainLayer: GraphicsLayerScope.() -> Unit = {}

/** Ready-made looks. */
public object ConfettiDefaults {
    /** Bright party paper. */
    public val Spec: ConfettiSpec = ConfettiSpec()

    /** Metal foil in five golds, for a win, a badge or a level. */
    public val Gold: ConfettiSpec =
        ConfettiSpec(
            colors =
                listOf(
                    Color(0xFFFFC83D),
                    Color(0xFFF7AE27),
                    Color(0xFFFFDC7A),
                    Color(0xFFF0982B),
                    Color(0xFFFFE9AE),
                ),
            shapes =
                listOf(
                    ConfettiShape.Rectangle,
                    ConfettiShape.Star,
                    ConfettiShape.Rectangle,
                    ConfettiShape.Square,
                    ConfettiShape.Circle,
                    ConfettiShape.Rectangle,
                    ConfettiShape.Ribbon,
                ),
            shine = 1f,
        )

    /** Soft colors and round shapes, for calm and friendly apps. */
    public val Pastel: ConfettiSpec =
        ConfettiSpec(
            colors =
                listOf(
                    Color(0xFFFFA8C0),
                    Color(0xFFFFDB9B),
                    Color(0xFF9FE3CB),
                    Color(0xFF9CCBFF),
                    Color(0xFFC6B0FF),
                ),
            shapes = listOf(ConfettiShape.Circle, ConfettiShape.Square, ConfettiShape.Circle, ConfettiShape.Rectangle),
            size = 13.dp,
            shine = 0.2f,
        )
}

/** Remembers the state that throws confetti. Pass it to [Modifier.confetti]. */
@ExperimentalGlintApi
@Composable
public fun rememberConfettiState(): ConfettiState = remember { ConfettiState() }

/**
 * Throws confetti in every element that has [Modifier.confetti] with this state.
 *
 * Throws may overlap. When very many pieces are in the air already, a new throw gets fewer, so
 * hammering on a button never makes the screen stutter. Before the element is on the screen, a
 * throw does nothing.
 */
@ExperimentalGlintApi
@Stable
public class ConfettiState {
    private val nodes = ArrayList<ConfettiNode>(1)
    private var thrown = 0

    /**
     * One throw from a single point, like a party popper.
     *
     * [origin] and [angle] count from the start side, so they are mirrored in right-to-left layouts.
     *
     * @param origin where the pieces come from, as a fraction of the element: `Offset(0f, 0f)` is the
     *   top start corner and `Offset(1f, 1f)` the bottom end corner.
     * @param angle where they fly, in degrees: 90 is straight up, 0 is towards the end side.
     * @param spread width of the throw in degrees. 360 flies in every direction.
     * @param count pieces in this throw. Leave it out to use [ConfettiSpec.count].
     * @param power multiplies [ConfettiSpec.power] for this throw.
     */
    public fun burst(
        origin: Offset = Offset(0.5f, 0.5f),
        angle: Float = 90f,
        spread: Float = 130f,
        count: Int? = null,
        power: Float = 1f,
    ) {
        require(origin.isFinite) { "origin must be finite, was $origin" }
        @OptIn(InternalGlintApi::class)
        run {
            requireFinite(angle, "angle")
            requirePositive(power, "power")
        }
        require(spread in 0f..360f) { "spread must be in 0f..360f, was $spread" }
        count?.let(::requireCount)
        send(ConfettiThrow(origin, angle, spread, count, power, seed = thrown++))
    }

    /**
     * The big one: two cannons in the bottom corners, crossing over the whole element.
     *
     * @param count pieces from both cannons together. Leave it out for almost half as many again as
     *   [ConfettiSpec.count], because this one has a whole screen to fill.
     */
    public fun celebrate(count: Int? = null) {
        count?.let(::requireCount)
        send(cannon(from = -0.02f, towards = 0.82f, count))
        send(cannon(from = 1.02f, towards = 0.18f, count))
    }

    private fun cannon(
        from: Float,
        towards: Float,
        count: Int?,
    ) = ConfettiThrow(
        origin = Offset(from, 1.02f),
        angle = 90f,
        spread = 58f,
        count = count,
        power = 1f,
        seed = thrown++,
        target = Offset(towards, -0.12f),
        stretch = 0.3f,
        share = if (count == null) 0.7f else 0.5f,
        bias = 0.85f,
    )

    private fun send(request: ConfettiThrow) {
        for (node in nodes) node.launch(request)
    }

    internal fun add(node: ConfettiNode) {
        nodes += node
    }

    internal fun remove(node: ConfettiNode) {
        nodes -= node
    }
}

private class ConfettiElement(
    private val state: ConfettiState,
    private val spec: ConfettiSpec,
) : ModifierNodeElement<ConfettiNode>() {
    override fun create() = ConfettiNode(state, spec)

    override fun update(node: ConfettiNode) = node.update(state, spec)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ConfettiElement) return false
        return state === other.state && spec == other.spec
    }

    override fun hashCode(): Int = 31 * state.hashCode() + spec.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "confetti"
        properties["state"] = state
        properties["spec"] = spec
    }
}

@OptIn(InternalGlintApi::class)
internal class ConfettiNode(
    private var state: ConfettiState,
    private var spec: ConfettiSpec,
) : OneShotEffectNode(),
    DrawModifierNode {
    private var now = 0f
    private val painter = ConfettiPainter()

    /** Finished bursts stay here to be filled again. */
    private val bursts = ArrayList<ConfettiBurst>(2)

    override fun onAttach() {
        super.onAttach()
        state.add(this)
    }

    override fun onDetach() {
        state.remove(this)
        super.onDetach()
    }

    fun update(newState: ConfettiState, newSpec: ConfettiSpec) {
        if (newState !== state) {
            state.remove(this)
            newState.add(this)
        }
        state = newState
        spec = newSpec
        if (isPlaying) invalidateDraw()
    }

    fun launch(request: ConfettiThrow) {
        if (!isPlaying) {
            now = 0f
            play()
            // Out of sight, a run ends before it begins.
            if (!isPlaying) return
        }
        var flying = 0
        var free: ConfettiBurst? = null
        for (burst in bursts) if (burst.isOver(now)) free = burst else flying += burst.count
        val room = 1f - flying / MaxFlying.toFloat()
        val wanted = (request.count ?: spec.count) * request.share
        val burst = free ?: ConfettiBurst().also { bursts += it }
        burst.fill(
            request = request,
            pieces = max(1, (wanted * room).toInt()),
            spec = spec,
            startedAt = now,
            life = spec.lifetime.toDouble(DurationUnit.SECONDS).toFloat(),
            calm = calm,
        )
    }

    override fun onPlay(seconds: Float): Boolean {
        now = seconds
        invalidateDraw()
        for (i in bursts.indices) if (!bursts[i].isOver(now)) return true
        return false
    }

    override fun onRest() {
        for (i in bursts.indices) bursts[i].gone = true
        if (isAttached) invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!isPlaying || size.width <= 0f || size.height <= 0f) return
        val canvas = drawContext.canvas
        canvas.save()
        canvas.clipRect(0f, 0f, size.width, size.height)
        for (i in bursts.indices) {
            val burst = bursts[i]
            if (burst.isOver(now)) continue
            burst.aim(size, density, rtl = layoutDirection == LayoutDirection.Rtl)
            painter.draw(this, burst, spec, now)
        }
        canvas.restore()
    }

    private companion object {
        /** A new throw gets a share of what is left of this, so it is never quite reached. */
        const val MaxFlying = 700
    }
}
