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
package dev.glint.compose.loading

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.tooling.LocalInspectionTables
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.Constraints
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.time.DurationUnit

/**
 * Turns your real screen into its own loading skeleton. Nothing to mark, no second layout to keep
 * in step with the first.
 *
 * ```
 * AutoSkeleton(loading = profile == null) {
 *     ProfileScreen(profile ?: Profile.Sample)
 * }
 * ```
 *
 * **Give it sample data while loading.** The blocks come from what is on screen, so three sample
 * messages make three rows, and a longer sample text makes a longer block. The sample itself is never
 * shown, read aloud or touchable.
 *
 * Text becomes one bar per line. Images, icons and buttons become blocks in their own shape. Cards
 * and backgrounds keep their real look. It reads lazy lists, `Scaffold` and everything else that is
 * laid out inside. When a guess is wrong, correct it with [skeletonHint].
 *
 * While loading, screen readers hear one "in progress" element instead of the sample. When loading
 * ends, the skeleton turns into the real screen, which was already laid out, so nothing jumps.
 *
 * Works the same on every Android version. Under reduced motion the light stands still.
 */
@ExperimentalGlintApi
@Composable
public fun AutoSkeleton(
    loading: Boolean,
    modifier: Modifier = Modifier,
    spec: AutoSkeletonSpec = AutoSkeletonDefaults.Spec,
    content: @Composable () -> Unit,
) {
    val outerTables = LocalInspectionTables.current
    val reader = remember(outerTables) { ScreenReader(outerTables) }
    reader.composition = currentComposer.compositionData
    val state = remember { AutoSkeletonState(loading) }

    LaunchedEffect(loading) { state.fadeTo(loading, spec.fade.toInt(DurationUnit.MILLISECONDS)) }

    // Always provided, also when not loading: the local is static, so changing it later would
    // recompose the whole screen at the very moment it should appear.
    CompositionLocalProvider(LocalInspectionTables provides reader.tables) {
        Layout(
            content = {
                Box(ContentElement(reader, state, loading), propagateMinConstraints = true) { content() }
                if (loading || state.showing) {
                    // Hidden from an AutoSkeleton around this one, which reads the content by itself.
                    val hidden = Modifier.skeletonHint(SkeletonHint.Hide)
                    Copies(reader, state, spec, hidden.graphicsLayer { alpha = state.platesAlpha }) { it.plates }
                    Copies(reader, state, spec, hidden then BonesElement(reader, state, spec, loading)) { it.stencils }
                }
            },
            modifier = modifier,
            measurePolicy = SkeletonOverContent,
        )
    }
}

@Stable
internal class AutoSkeletonState(
    loading: Boolean,
) {
    /** One while the skeleton covers everything, zero when it is gone. */
    val cover = Animatable(if (loading) 1f else 0f)

    /** Keeps the skeleton on the page until it has faded out. */
    var showing by mutableStateOf(loading)
        private set

    /** The one light that passes over every block. */
    val light = BoneLight()

    /** What the skeleton is made of. Null until the first look at the screen. */
    var skeleton by mutableStateOf<Skeleton?>(null)

    fun skeletonFrom(reader: ScreenReader, spec: AutoSkeletonSpec): Skeleton =
        skeleton ?: reader.read(spec.cornerRadius).also { skeleton = it }

    suspend fun fadeTo(loading: Boolean, millis: Int) {
        if (loading) showing = true
        val target = if (loading) 1f else 0f
        // An animation from a value to itself still runs, and asks for frames, until its time is up.
        if (cover.value != target) cover.animateTo(target, tween(millis, easing = LinearEasing))
        if (!loading) {
            showing = false
            skeleton = null
        }
    }

    // The blocks go first, so they barely show through the letters. The copied cards stay until the
    // real ones cover them completely, because a plain cross-fade lets the page shine through.
    val bonesAlpha: Float get() = during(from = 0.5f, to = 1f)
    val contentAlpha: Float get() = 1f - during(from = 0.1f, to = 0.75f)
    val platesAlpha: Float get() = during(from = 0f, to = 0.1f)

    private fun during(from: Float, to: Float): Float = ((cover.value - from) / (to - from)).coerceIn(0f, 1f)
}

/** Puts copies of the screen's own backgrounds exactly where the originals are. */
@Composable
private fun Copies(
    reader: ScreenReader,
    state: AutoSkeletonState,
    spec: AutoSkeletonSpec,
    modifier: Modifier,
    which: (Skeleton) -> List<Copy>,
) {
    SubcomposeLayout(modifier) { constraints ->
        layout(constraints.maxWidth, constraints.maxHeight) {
            // Shared element transitions first lay everything out once without placing it.
            if (isLookingAhead) return@layout
            // The content was placed just before this layer, so it can be read right here and the
            // skeleton is complete in the very first frame. Later changes come from BonesNode.
            val copies = which(state.skeletonFrom(reader, spec))
            val boxes =
                subcompose(Unit) {
                    copies.forEachIndexed {
                        i,
                        copy,
                        ->
                        key(i) { Box(copy.modifier(state.light)) }
                    }
                }
            boxes.forEachIndexed { i, box ->
                val bounds = copies[i].bounds
                box.measure(Constraints.fixed(bounds.width, bounds.height)).place(bounds.left, bounds.top)
            }
        }
    }
}

/** The content decides the size. The skeleton gets the same size and never takes part in the decision. */
private object SkeletonOverContent : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val content = measurables[0].measure(constraints)
        val sameSize = Constraints.fixed(content.width, content.height)
        val plates = measurables.getOrNull(1)?.measure(sameSize)
        val bones = measurables.getOrNull(2)?.measure(sameSize)
        return layout(content.width, content.height) {
            // First the content, because the other two read it. On screen it sits between them, so
            // a real card fades in over its own copy.
            content.place(0, 0)
            plates?.place(0, 0, zIndex = -1f)
            bones?.place(0, 0, zIndex = 1f)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        measurables[0].minIntrinsicWidth(height)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        measurables[0].minIntrinsicHeight(width)

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        measurables[0].maxIntrinsicWidth(height)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        measurables[0].maxIntrinsicHeight(width)
}

/** Marks where the content starts, and hides it from eyes and screen readers while loading. */
internal class ContentElement(
    val reader: ScreenReader,
    private val state: AutoSkeletonState,
    private val loading: Boolean,
) : ModifierNodeElement<ContentNode>() {
    override fun create() = ContentNode(state, loading)

    override fun update(node: ContentNode) = node.update(state, loading)

    override fun equals(other: Any?): Boolean =
        other is ContentElement && reader === other.reader && state === other.state && loading == other.loading

    override fun hashCode(): Int = 31 * state.hashCode() + loading.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "autoSkeletonContent"
        properties["loading"] = loading
    }
}

internal class ContentNode(
    private var state: AutoSkeletonState,
    private var loading: Boolean,
) : Modifier.Node(),
    LayoutModifierNode,
    SemanticsModifierNode {
    fun update(newState: AutoSkeletonState, newLoading: Boolean) {
        state = newState
        if (newLoading != loading) {
            loading = newLoading
            invalidateSemantics()
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val content = measurable.measure(constraints)
        return layout(content.width, content.height) {
            content.placeWithLayer(0, 0) { alpha = state.contentAlpha }
        }
    }

    override val shouldClearDescendantSemantics: Boolean get() = loading

    override fun SemanticsPropertyReceiver.applySemantics() {
        // Phones announce this as "in progress", in the language of the phone.
        if (loading) progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    }
}
