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

import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import dev.glint.compose.core.AnimatedEffectNode
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.LocalSharedEffectClock
import dev.glint.compose.core.SharedEffectClock
import dev.glint.compose.core.phaseOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/** Draws the blocks, with one light passing over all of them. */
internal class BonesElement(
    private val reader: ScreenReader,
    private val state: AutoSkeletonState,
    private val spec: AutoSkeletonSpec,
    private val loading: Boolean,
) : ModifierNodeElement<BonesNode>() {
    override fun create() = BonesNode(reader, state, spec, loading)

    override fun update(node: BonesNode) = node.update(reader, state, spec, loading)

    override fun equals(other: Any?): Boolean =
        other is BonesElement &&
            reader === other.reader &&
            state === other.state &&
            spec == other.spec &&
            loading == other.loading

    override fun hashCode(): Int = 31 * (31 * state.hashCode() + spec.hashCode()) + loading.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "autoSkeleton"
        properties["spec"] = spec
        properties["loading"] = loading
    }
}

@OptIn(ExperimentalGlintApi::class)
internal class BonesNode(
    private var reader: ScreenReader,
    private var state: AutoSkeletonState,
    private var spec: AutoSkeletonSpec,
    private var loading: Boolean,
) : AnimatedEffectNode(),
    DrawModifierNode,
    PointerInputModifierNode {
    private var phase = ShimmerDefaults.StaticPhase

    /** The screen may have changed since the last look at it. */
    private var stale = false
    private var moving = false
    private var now = 0L
    private var lastLook = 0L

    override val effectEnabled: Boolean get() = spec.shimmer != null

    override val clock: SharedEffectClock? get() = currentValueOf(LocalSharedEffectClock)

    override fun onFrame(frameTimeNanos: Long) {
        moving = true
        now = frameTimeNanos
        spec.shimmer?.let { phase = phaseOf(frameTimeNanos, it.period, it.phaseOffset) }
        invalidateDraw()
    }

    override fun onStaticState() {
        moving = false
        phase = ShimmerDefaults.StaticPhase
        invalidateDraw()
    }

    override fun onAttach() {
        super.onAttach()
        coroutineScope.launch { watchTheScreen() }
    }

    fun update(
        newReader: ScreenReader,
        newState: AutoSkeletonState,
        newSpec: AutoSkeletonSpec,
        newLoading: Boolean,
    ) {
        val needsRestart = (newSpec.shimmer == null) != (spec.shimmer == null)
        reader = newReader
        state = newState
        spec = newSpec
        loading = newLoading
        markStale()
        if (needsRestart) restart()
    }

    /** Marks the skeleton stale when the content has recomposed. Sleeps while nothing changes. */
    private suspend fun watchTheScreen() {
        val changes = Channel<Unit>(Channel.CONFLATED)
        val observer = Snapshot.registerApplyObserver { _, _ -> changes.trySend(Unit) }
        try {
            var seen = recompositions()
            changes.consumeEach {
                // The state changed just now. What it does to the screen shows within two frames.
                repeat(2) { withFrameNanos { } }
                val latest = recompositions()
                if (latest != seen) markStale()
                seen = latest
            }
        } finally {
            observer.dispose()
        }
    }

    private fun markStale() {
        // Once loading is over the content is the real one, and its skeleton should not change
        // shape while it fades out.
        if (!loading) return
        stale = true
        invalidateDraw()
    }

    override fun onMeasureResultChanged() = markStale()

    override fun ContentDrawScope.draw() {
        if (stale && (!moving || now - lastLook >= LookInterval)) lookAgain()
        val light = state.light
        light.alpha = state.bonesAlpha
        light.move(spec, size, phase, layoutDirection == LayoutDirection.Rtl)
        drawContent()
        val bones = state.skeleton?.bones ?: return
        if (light.alpha > 0f) for (i in bones.indices) draw(bones[i], light)
    }

    /** Runs while drawing, because that is the only moment when every position on the page is final. */
    private fun lookAgain() {
        stale = false
        lastLook = now
        val fresh = reader.read(spec.cornerRadius)
        if (fresh != state.skeleton) state.skeleton = fresh
    }

    // Being here, above the content, is what keeps touches away from it: a finger reaches the
    // topmost element only. Parents still see it, so pull-to-refresh and scrolling work.
    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) = Unit

    override fun onCancelPointerInput() = Unit

    override fun sharePointerInputWithSiblings(): Boolean = !loading

    private companion object {
        /** Ten looks a second are plenty, even when something on the page recomposes every frame. */
        const val LookInterval = 100_000_000L
    }
}

private fun DrawScope.draw(bone: Bone, light: BoneLight) {
    val window = bone.window
    val frame = bone.frame
    when {
        window != null -> {
            clipRect(window.left, window.top, window.right, window.bottom) { drawInFrame(bone, frame, light) }
        }

        else -> {
            drawInFrame(bone, frame, light)
        }
    }
}

private fun DrawScope.drawInFrame(
    bone: Bone,
    frame: Path?,
    light: BoneLight,
) {
    if (frame != null) clipPath(frame) { drawBlock(bone, light) } else drawBlock(bone, light)
}

private fun DrawScope.drawBlock(bone: Bone, light: BoneLight) {
    val path = bone.path
    if (path != null) {
        drawPath(path, light.brush, light.alpha)
    } else {
        drawRoundRect(light.brush, bone.rect.topLeft, bone.rect.size, bone.radius, light.alpha)
    }
}

/** Grows each time anything in the app is recomposed. Reading it costs nothing. */
private fun recompositions(): Long {
    var sum = 0L
    for (recomposer in Recomposer.runningRecomposers.value) sum += recomposer.changeCount
    return sum
}

/**
 * The paint of every block: its color, with a band of light that crosses the whole screen.
 *
 * The light is mixed into the color instead of being drawn on top. All blocks share one gradient
 * in screen coordinates, so it needs no extra layer however many blocks there are.
 */
internal class BoneLight {
    var brush: Brush = SolidColor(Color.Transparent)
        private set

    /** Zero once the blocks have made room for the content. */
    var alpha = 1f

    private var color = Color.Unspecified
    private var highlight: List<Color>? = null
    private var band = Float.NaN
    private var gradient: ShaderBrush? = null
    private val position = Matrix()

    fun move(
        spec: AutoSkeletonSpec,
        size: Size,
        phase: Float,
        rtl: Boolean,
    ) {
        val shimmer = spec.shimmer
        if (shimmer == null) {
            if (gradient != null || color != spec.color) brush = SolidColor(spec.color)
            gradient = null
            color = spec.color
            return
        }
        val diagonal = sqrt(size.width * size.width + size.height * size.height)
        val width = (diagonal * shimmer.bandWidthFraction).coerceAtLeast(1f)
        val moving =
            gradient?.takeIf { width == band && color == spec.color && highlight == shimmer.colors }
                ?: gradientOf(shimmer.colors.map { it.compositeOver(spec.color) }, width).also {
                    gradient = it
                    brush = it
                    band = width
                    color = spec.color
                    highlight = shimmer.colors
                }
        position.reset()
        position.translate(size.width / 2f, size.height / 2f)
        position.rotateZ(sweepAngle(shimmer.angle, rtl))
        position.translate(-size.width / 2f, -size.height / 2f)
        position.translate(sweepOffset(sweepProgress(phase, shimmer.direction, rtl), size.width, diagonal, width))
        moving.transform = position
    }

    private fun gradientOf(colors: List<Color>, width: Float) =
        ShaderBrush(LinearGradientShader(Offset.Zero, Offset(width, 0f), colors))
}

/** Shows only [rect] of this element: the rest is hidden behind the edge of a scrolling parent. */
internal fun Modifier.windowed(rect: Rect): Modifier =
    drawWithContent { clipRect(rect.left, rect.top, rect.right, rect.bottom) { this@drawWithContent.drawContent() } }

/** Uses the element's own pixels as a stencil and fills them with [light]. */
internal fun Modifier.paintedAsBone(light: BoneLight, at: Offset): Modifier =
    drawWithContent {
        val canvas = drawContext.canvas
        canvas.saveLayer(size.toRect(), LayerPaint)
        drawContent()
        // The light lives in the coordinates of the whole skeleton.
        translate(-at.x, -at.y) { drawRect(light.brush, at, size, light.alpha, blendMode = BlendMode.SrcIn) }
        canvas.restore()
    }

private val LayerPaint = Paint()
