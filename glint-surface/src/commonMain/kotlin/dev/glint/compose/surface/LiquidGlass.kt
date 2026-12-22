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

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.traverseAncestors
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.shader.BlurredPicture
import dev.glint.compose.shader.ContentShaderPainter
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderSupport
import kotlin.math.ceil

/**
 * Turns this element into glass that bends, blurs and tints what is behind it. Made for bars, buttons and
 * cards over photos, maps and lists.
 *
 * Compose does not let an element see what is behind it, so it takes two lines. One marks the picture, the
 * other one is the glass:
 *
 * ```
 * val glass = rememberGlassState()
 * Box {
 *     PhotoFeed(Modifier.behindGlass(glass))
 *     TabBar(Modifier.align(Alignment.BottomCenter).liquidGlass(glass, CircleShape))
 * }
 * ```
 *
 * The glass goes next to the marked element, never inside of it, which would be a picture of itself
 * without end. It follows whatever scrolls, plays or moves behind it.
 *
 * It stays inside [shape] and does not cut off the content of this element. For a soft shadow around it, put
 * `shadow` before it. Check that text on it can be read, because anything can be behind it.
 *
 * | Device | What is drawn |
 * |---|---|
 * | iOS, Android 13+ | One shader that bends the picture along the curved edge, with a hint of color |
 * | Android 12 and older | The same picture, bent in small rings instead, and without the color |
 * | Any, with a shape that is not a rounded rectangle | Blur, tint and light, but nothing is bent |
 *
 * It does not move by itself and asks for no frames, so reduced motion changes nothing.
 *
 * @param enabled false leaves only the content of this element.
 */
@ExperimentalGlintApi
public fun Modifier.liquidGlass(
    state: GlassState,
    shape: Shape = RoundedCornerShape(percent = 50),
    spec: LiquidGlassSpec = LiquidGlassDefaults.Spec,
    enabled: Boolean = true,
): Modifier = this then LiquidGlassElement(state, shape, spec, enabled)

@OptIn(ExperimentalGlintApi::class)
private class LiquidGlassElement(
    private val state: GlassState,
    private val shape: Shape,
    private val spec: LiquidGlassSpec,
    private val enabled: Boolean,
) : ModifierNodeElement<LiquidGlassNode>() {
    override fun create() = LiquidGlassNode(state, shape, spec, enabled)

    override fun update(node: LiquidGlassNode) = node.update(state, shape, spec, enabled)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LiquidGlassElement) return false
        return state === other.state && shape == other.shape && spec == other.spec && enabled == other.enabled
    }

    override fun hashCode(): Int {
        var result = state.hashCode()
        result = 31 * result + shape.hashCode()
        result = 31 * result + spec.hashCode()
        result = 31 * result + enabled.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlass"
        properties["shape"] = shape
        properties["spec"] = spec
        properties["enabled"] = enabled
    }
}

@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
private class LiquidGlassNode(
    private var state: GlassState,
    private var shape: Shape,
    private var spec: LiquidGlassSpec,
    private var enabled: Boolean,
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode,
    CompositionLocalConsumerModifierNode {
    private var place: LayoutCoordinates? = null
    private var painter: ContentShaderPainter? = null
    private var rings: RingGlass? = null
    private val blurred = BlurredPicture()

    /** The state that counts this pane, if any does. */
    private var countedBy: GlassState? = null

    override fun onAttach() = count(state)

    override fun onDetach() {
        count(null)
        painter?.release()
        painter = null
        blurred.release()
        rings?.release()
        rings = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        place = coordinates
        invalidateDraw()
    }

    fun update(
        newState: GlassState,
        newShape: Shape,
        newSpec: LiquidGlassSpec,
        newEnabled: Boolean,
    ) {
        state = newState
        shape = newShape
        spec = newSpec
        enabled = newEnabled
        // A list can change a row that it keeps for later. That one is counted when it comes back.
        if (isAttached) count(newState)
        invalidateDraw()
    }

    private fun count(by: GlassState?) {
        val next = by?.takeIf { enabled }
        if (next === countedBy) return
        if (next != null) checkPlace()
        countedBy?.let { it.panes-- }
        next?.let { it.panes++ }
        countedBy = next
    }

    /** A picture that contains its own glass would have to be drawn inside of itself, without end. */
    private fun checkPlace() =
        traverseAncestors(BehindGlassNode) { behind ->
            check((behind as BehindGlassNode).state !== state) {
                "liquidGlass is inside the element with behindGlass for the same state. Put it next to it"
            }
            true
        }

    override fun ContentDrawScope.draw() {
        if (enabled && size.width > 0f && size.height > 0f) drawGlass()
        drawContent()
    }

    private fun ContentDrawScope.drawGlass() {
        // Only read so that a move draws this again.
        state.moves
        val picture = state.picture?.takeUnless { it.isReleased }
        val behind = state.place?.takeIf { it.isAttached }
        val here = place?.takeIf { it.isAttached }
        if (picture == null || behind == null || here == null) return
        val offset = behind.localPositionOf(here, Offset.Zero)
        val outline = shape.createOutline(size, layoutDirection, this)
        if (currentValueOf(LocalShaderSupport) == ShaderSupport.Full && outline !is Outline.Generic) {
            drawWithShader(picture, offset, outline)
        } else {
            val glass = rings ?: RingGlass().also { rings = it }
            glass.draw(this, requireGraphicsContext(), outline, spec) {
                translate(-offset.x, -offset.y) { drawLayer(picture) }
            }
        }
    }

    private fun ContentDrawScope.drawWithShader(
        picture: GraphicsLayer,
        offset: Offset,
        outline: Outline,
    ) {
        val soft = spec.blur.toPx()
        val pad = ceil(2f * soft) + 1f
        val pixels = IntSize(ceil(size.width + 2f * pad).toInt(), ceil(size.height + 2f * pad).toInt())
        // Its `0, 0` is `pad` pixels up and left of the glass. The blur and the bend look that far around it.
        val source =
            blurred.record(this, requireGraphicsContext(), pixels, soft) {
                translate(pad - offset.x, pad - offset.y) { drawLayer(picture) }
            }
        val glass = painter ?: ContentShaderPainter(GlassShader).also { painter = it }
        val corners = (outline as? Outline.Rounded)?.roundRect
        with(glass.uniforms) {
            set("size", size.width, size.height)
            set("pad", pad)
            set(
                "corners",
                corners?.topLeftCornerRadius.pixels(),
                corners?.topRightCornerRadius.pixels(),
                corners?.bottomRightCornerRadius.pixels(),
                corners?.bottomLeftCornerRadius.pixels(),
            )
            set("rim", spec.rim.toPx())
            set("bend", spec.bend.toPx())
            set("fringe", spec.fringe)
            set("zoom", spec.zoom)
            set("shine", spec.shine)
            set("hair", density)
            set("tint", spec.tint.red, spec.tint.green, spec.tint.blue, spec.tint.alpha)
        }
        glass.draw(this, requireGraphicsContext(), bleed = pad) {
            translate(-pad, -pad) { drawLayer(source) }
        }
    }

    private fun CornerRadius?.pixels(): Float = this?.x ?: 0f
}
