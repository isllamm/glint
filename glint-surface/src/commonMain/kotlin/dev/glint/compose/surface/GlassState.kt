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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import dev.glint.compose.core.ExperimentalGlintApi

/**
 * Connects glass with the picture behind it. Give the same one to one [Modifier.behindGlass] and to every
 * [Modifier.liquidGlass] in front of that. Make it with [rememberGlassState].
 */
@ExperimentalGlintApi
@Stable
public class GlassState {
    /** What [Modifier.behindGlass] drew last. Null while nothing carries that modifier. */
    internal var picture: GraphicsLayer? by mutableStateOf(null)

    internal var place: LayoutCoordinates? = null

    /** Goes up whenever the picture moved. Glass reads it, so it draws itself again. */
    internal var moves by mutableIntStateOf(0)

    /** Without any glass nobody needs the picture, so none is kept. */
    internal var panes by mutableIntStateOf(0)

    /** The marked element and all glass in front of it: everything that draws the picture. */
    internal val shownBy = mutableSetOf<DrawModifierNode>()
}

/** A [GlassState] that lives as long as this place in the composition. */
@ExperimentalGlintApi
@Composable
public fun rememberGlassState(): GlassState = remember { GlassState() }

/**
 * Marks the picture that [Modifier.liquidGlass] with the same [state] bends and blurs: this element with
 * everything inside of it.
 *
 * Put it before `background`, or the background will be missing behind the glass. It changes nothing about
 * this element, and costs nothing while there is no glass.
 */
@ExperimentalGlintApi
public fun Modifier.behindGlass(state: GlassState): Modifier = this then BehindGlassElement(state)

@OptIn(ExperimentalGlintApi::class)
private class BehindGlassElement(
    private val state: GlassState,
) : ModifierNodeElement<BehindGlassNode>() {
    override fun create() = BehindGlassNode(state)

    override fun update(node: BehindGlassNode) = node.update(state)

    override fun equals(other: Any?): Boolean = this === other || (other is BehindGlassElement && state === other.state)

    override fun hashCode(): Int = state.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "behindGlass"
        properties["state"] = state
    }
}

@OptIn(ExperimentalGlintApi::class)
internal class BehindGlassNode(
    var state: GlassState,
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode,
    TraversableNode {
    override val traverseKey: Any get() = Key

    private var layer: GraphicsLayer? = null

    override fun onAttach() {
        state.shownBy += this
    }

    override fun onDetach() {
        state.shownBy -= this
        drop()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        state.place = coordinates
        state.moves++
    }

    fun update(newState: GlassState) {
        if (newState === state) return
        drop()
        newState.place = state.place
        state.shownBy -= this
        newState.shownBy += this
        state = newState
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        if (state.panes == 0) {
            drawContent()
            return
        }
        val target = layer ?: requireGraphicsContext().createGraphicsLayer().also { layer = it }
        target.record { this@draw.drawContent() }
        drawLayer(target)
        // Only a new layer is news. The glass draws the layer itself, not a copy, so it always shows what
        // is in there now. Telling it about every frame would never end: glass on the same page draws
        // this again, which would tell the glass again.
        state.picture = target
    }

    private fun drop() {
        val old = layer ?: return
        if (state.picture === old) state.picture = null
        requireGraphicsContext().releaseGraphicsLayer(old)
        layer = null
    }

    companion object Key
}
