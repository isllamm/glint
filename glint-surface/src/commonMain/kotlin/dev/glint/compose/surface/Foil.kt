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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.prefersReducedMotion
import dev.glint.compose.shader.ContentShaderPainter
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderSupport

/**
 * Turns this element into a holographic trading card: whatever it shows looks printed on foil, and
 * the foil answers to the light.
 *
 * ```
 * val tilt = rememberTiltState()
 * Box(Modifier.tilt(tilt).foil(tilt).clip(RoundedCornerShape(16.dp))) { Artwork() }
 * ```
 *
 * The foil follows the brightness of the picture: light parts shine most, dark parts stay dark and
 * text stays readable. At rest it shows a quiet sheen. It only moves when the light does, so it asks
 * for no frames itself.
 *
 * It stays inside the element and cuts off what is drawn outside of it, so put `shadow` before it.
 *
 * | Device | What is drawn |
 * |---|---|
 * | iOS, Android 13+ | One shader that splits light into its colors, the way real foil does |
 * | Android 12 and older | Color gradients, flakes and facets that shift with the light |
 *
 * Under reduced motion the foil keeps its quiet sheen and does not follow the light. It is not
 * mirrored in right-to-left layouts, because the light comes from where it is.
 *
 * @param tilt the state that [Modifier.tilt] moves. The light is where the finger is.
 */
@ExperimentalGlintApi
public fun Modifier.foil(
    tilt: TiltState,
    spec: FoilSpec = FoilDefaults.Spec,
    enabled: Boolean = true,
): Modifier = this then FoilElement(tilt.asLight, tilt.asLift, spec, enabled)

/**
 * The same foil, for an app that has its own light, for example from the gravity sensor.
 *
 * ```
 * Modifier.foil(light = { Offset(roll, pitch) })
 * ```
 *
 * @param light where the light is: `-1, -1` is the top left corner, `1, 1` the bottom right one. Read
 *   while drawing, so state that changes in here redraws the foil without recomposing anything.
 *   [Offset.Unspecified] means that there is no light to follow, which shows the quiet sheen.
 */
@ExperimentalGlintApi
public fun Modifier.foil(
    light: () -> Offset,
    spec: FoilSpec = FoilDefaults.Spec,
    enabled: Boolean = true,
): Modifier = this then FoilElement(light, null, spec, enabled)

private class FoilElement(
    private val light: () -> Offset,
    private val lift: (() -> Float)?,
    private val spec: FoilSpec,
    private val enabled: Boolean,
) : ModifierNodeElement<FoilNode>() {
    override fun create() = FoilNode(light, lift, spec, enabled)

    override fun update(node: FoilNode) = node.update(light, lift, spec, enabled)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is FoilElement) return false
        return light == other.light && lift == other.lift && spec == other.spec && enabled == other.enabled
    }

    override fun hashCode(): Int {
        var result = light.hashCode()
        result = 31 * result + lift.hashCode()
        result = 31 * result + spec.hashCode()
        result = 31 * result + enabled.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "foil"
        properties["spec"] = spec
        properties["enabled"] = enabled
    }
}

@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
private class FoilNode(
    private var light: () -> Offset,
    private var lift: (() -> Float)?,
    private var spec: FoilSpec,
    private var enabled: Boolean,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private var painter: ContentShaderPainter? = null
    private val gradients by lazy(LazyThreadSafetyMode.NONE) { GradientFoil() }

    override fun onDetach() = dropPainter()

    fun update(
        newLight: () -> Offset,
        newLift: (() -> Float)?,
        newSpec: FoilSpec,
        newEnabled: Boolean,
    ) {
        if (newSpec.pattern != spec.pattern || !newEnabled) dropPainter()
        light = newLight
        lift = newLift
        spec = newSpec
        enabled = newEnabled
    }

    private fun dropPainter() {
        painter?.release()
        painter = null
    }

    override fun ContentDrawScope.draw() {
        if (!enabled || size.isEmpty()) {
            drawContent()
            return
        }
        val still = prefersReducedMotion()
        val asked = if (still) Offset.Zero else insideTheCard(light())
        val awake = if (still) 0f else lift?.invoke() ?: awakeAt(asked)
        val at = lightPosition(asked, awake)
        if (currentValueOf(LocalShaderSupport) == ShaderSupport.Full) {
            drawWithShader(at, awake)
        } else {
            with(gradients) { draw(spec, at, awake) }
        }
    }

    private fun ContentDrawScope.drawWithShader(at: Offset, awake: Float) {
        val foil = painter ?: ContentShaderPainter(foilShader(spec.pattern)).also { painter = it }
        with(foil.uniforms) {
            set("size", size)
            set("light", at)
            set("awake", awake)
            set("unit", spec.scale * 1.dp.toPx())
            set("intensity", spec.intensity)
            set("glare", spec.glare)
        }
        foil.draw(this, requireGraphicsContext())
    }
}

/** A sensor may send anything, also nothing. */
internal fun insideTheCard(light: Offset): Offset =
    if (light.isFinite) {
        Offset(light.x.coerceIn(-1f, 1f), light.y.coerceIn(-1f, 1f))
    } else {
        Offset.Zero
    }

/** 0 in the middle of the card, 1 from the edge on. Stands in for a finger when there is only a light. */
internal fun awakeAt(light: Offset): Float {
    val distance = light.getDistance().coerceIn(0f, 1f)
    return distance * distance * (3f - 2f * distance)
}

/**
 * Where the light really goes. At rest it hangs near the top left corner, because light from the
 * exact middle gives rings like a target. It leaves that place gradually, never in a jump.
 */
internal fun lightPosition(asked: Offset, awake: Float): Offset =
    Offset(asked.x - 0.55f * (1f - awake), asked.y - 0.70f * (1f - awake))
