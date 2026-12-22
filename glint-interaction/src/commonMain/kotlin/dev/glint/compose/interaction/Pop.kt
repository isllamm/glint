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

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.OneShotEffectNode
import kotlin.math.max
import kotlin.math.min
import kotlin.time.DurationUnit

/**
 * The pop of a like button. When [active] turns true, the element squeezes together, springs back
 * larger than before, and throws off a ring and two rows of dots.
 *
 * Put it on the icon and pass the state you already have:
 *
 * ```
 * Icon(
 *     imageVector = if (liked) Icons.Filled.Heart else Icons.Outlined.Heart,
 *     contentDescription = "Like",
 *     modifier = Modifier.clickable { liked = !liked }.pop(liked),
 * )
 * ```
 *
 * Turning [active] off answers with a small squeeze only. Nothing plays when the element first
 * appears, so a list of things that are liked already opens quietly.
 *
 * The ring and the dots are drawn up to [PopSpec.radius] outside the element and take no space in
 * the layout. A parent that clips, such as a card, cuts them off there.
 *
 * All of it is plain drawing, so it looks the same on every version of Android and on iOS. Under
 * reduced motion the ring and the dots fade in and out where they are, and nothing changes size.
 *
 * @param active whether the thing is liked, saved or done. Each change plays once.
 */
@ExperimentalGlintApi
public fun Modifier.pop(active: Boolean, spec: PopSpec = PopDefaults.Spec): Modifier =
    this then PopElement(active, spec)

/** Ready-made looks. */
public object PopDefaults {
    /** Pink, violet and a few party colors. Made for a heart. */
    public val Spec: PopSpec = PopSpec()

    /** Warm golds, for stars and ratings. */
    public val Gold: PopSpec =
        PopSpec(
            colors =
                listOf(
                    Color(0xFFFF9F2E),
                    Color(0xFFFFD45C),
                    Color(0xFFFFB938),
                    Color(0xFFFFE9AE),
                    Color(0xFFFF7E3D),
                ),
        )

    /** Fresh greens and blues, for saved, done and added. */
    public val Mint: PopSpec =
        PopSpec(
            colors =
                listOf(
                    Color(0xFF22C7A9),
                    Color(0xFF5CC8FF),
                    Color(0xFF7DF0BC),
                    Color(0xFF4DA8FF),
                    Color(0xFFC9F76F),
                ),
        )
}

private class PopElement(
    private val active: Boolean,
    private val spec: PopSpec,
) : ModifierNodeElement<PopNode>() {
    override fun create() = PopNode(active, spec)

    override fun update(node: PopNode) = node.update(active, spec)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PopElement) return false
        return active == other.active && spec == other.spec
    }

    override fun hashCode(): Int = 31 * active.hashCode() + spec.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "pop"
        properties["active"] = active
        properties["spec"] = spec
    }
}

@OptIn(InternalGlintApi::class)
private class PopNode(
    private var active: Boolean,
    private var spec: PopSpec,
) : OneShotEffectNode(),
    DrawModifierNode {
    private val burst = PopBurst()

    // Seconds since the run started. Turning it on and off quickly stays within one run.
    private var now = 0f
    private var toggledAt = 0f
    private var poppedAt = Never

    private var scaleX = 1f
    private var scaleY = 1f

    /** The size at the last toggle. The next squeeze starts from there, so nothing ever jumps. */
    private var fromX = 1f
    private var fromY = 1f

    private var isNew = true

    override fun onAttach() {
        super.onAttach()
        // A list hands the node of one row to another row, together with that row's state. Whatever
        // changes along with the attach is not something a person did.
        isNew = true
        sideEffect { isNew = false }
    }

    fun update(newActive: Boolean, newSpec: PopSpec) {
        spec = newSpec
        if (newActive == active) return
        active = newActive
        if (!isNew) toggle()
    }

    private fun toggle() {
        if (!isPlaying) {
            now = 0f
            poppedAt = Never
            play()
            // Out of sight, a run ends before it begins.
            if (!isPlaying) return
        }
        toggledAt = now
        fromX = scaleX
        fromY = scaleY
        if (active) poppedAt = now
    }

    override fun onPlay(seconds: Float): Boolean {
        now = seconds
        val length = spec.duration.toDouble(DurationUnit.SECONDS).toFloat() * if (active) 1f else ReleasePart
        val part = (now - toggledAt) / length
        if (!calm) {
            scaleX = sizeAt(part, fromX, tempo = 1f)
            scaleY = sizeAt(part, fromY, tempo = 1.1f)
        }
        invalidateDraw()
        return part < 1f
    }

    private fun sizeAt(
        part: Float,
        from: Float,
        tempo: Float,
    ): Float =
        if (active) {
            popScale(part, from, low = 0.42f, bounce = spec.bounce, tempo = tempo)
        } else {
            // Only a dip. Both squeezes take the same time, this one is just a larger part of a short run.
            popScale(part, from, low = 0.8f, bounce = 0.2f, squeeze = 0.2f, tempo = tempo)
        }

    override fun onRest() {
        scaleX = 1f
        scaleY = 1f
        poppedAt = Never
        if (isAttached) invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        if (!isPlaying) {
            drawContent()
            return
        }
        drawBurst()
        // An icon may change size a lot. A wide button doing the same would look broken.
        val much = min(1f, IconSize.toPx() / max(max(size.width, size.height), 1f))
        scale(1f + (scaleX - 1f) * much, 1f + (scaleY - 1f) * much) { this@draw.drawContent() }
    }

    private fun ContentDrawScope.drawBurst() {
        if (poppedAt == Never) return
        val length = spec.duration.toDouble(DurationUnit.SECONDS).toFloat()
        val part = (now - poppedAt) / length
        if (part >= 1f) return
        // Changed their mind: what is still flying disappears, without a hard cut.
        val kept = if (active) 1f else 1f - stretch(now - toggledAt, 0f, 0.12f)
        if (calm) {
            burst.drawStill(this, spec, kept * smooth(min(stretch(part, 0f, 0.2f), 1f - stretch(part, 0.45f, 1f))))
        } else {
            burst.draw(this, spec, part, kept)
        }
    }

    private companion object {
        const val Never = -1e6f

        /** Turning it off takes this much of the time. */
        const val ReleasePart = 0.55f

        /** Elements up to this size move fully. */
        val IconSize = 48.dp
    }
}
