package dev.glint.compose.loading

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import dev.glint.compose.core.AnimatedEffectNode
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.LocalSharedEffectClock
import dev.glint.compose.core.SharedEffectClock
import dev.glint.compose.core.phaseOf
import kotlin.math.sqrt

/**
 * Sweeps an animated highlight across this element — the canonical loading effect.
 *
 * Usually paired with [skeleton]:
 * ```
 * Box(
 *     Modifier
 *         .size(200.dp, 24.dp)
 *         .skeleton()
 *         .shimmer(enabled = isLoading)
 * )
 * ```
 *
 * **Prefer `enabled` over conditional chaining.** `if (loading) Modifier.shimmer()
 * else Modifier` changes the modifier chain *structure*, which forces node teardown
 * and a remeasure of the subtree. `enabled = loading` keeps one stable node that
 * simply stops drawing — a measurable difference in a `LazyColumn` (DESIGN §2.2).
 *
 * Costs zero recompositions per frame, is RTL-correct, and holds a flat mid-sweep
 * tint when the OS reduced-motion setting is on.
 */
@ExperimentalGlintApi
public fun Modifier.shimmer(enabled: Boolean = true): Modifier =
    shimmer(ShimmerDefaults.Spec, enabled)

@ExperimentalGlintApi
public fun Modifier.shimmer(
    spec: ShimmerSpec,
    enabled: Boolean = true,
): Modifier = this then ShimmerElement(spec, enabled)

/**
 * The immutable descriptor. Compose diffs modifier chains by element equality, so
 * this `equals` decides whether the node is *reused* (cheap, animation continues)
 * or *recreated* (animation restarts, visible stutter).
 */
private class ShimmerElement(
    private val spec: ShimmerSpec,
    private val enabled: Boolean,
) : ModifierNodeElement<ShimmerNode>() {

    override fun create(): ShimmerNode = ShimmerNode(spec, enabled)

    override fun update(node: ShimmerNode) {
        node.update(spec, enabled)   // mutate in place; never recreate
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShimmerElement) return false
        return spec == other.spec && enabled == other.enabled
    }

    override fun hashCode(): Int = 31 * spec.hashCode() + enabled.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "shimmer"
        properties["spec"] = spec
        properties["enabled"] = enabled
    }
}

private class ShimmerNode(
    private var spec: ShimmerSpec,
    private var enabled: Boolean,
) : AnimatedEffectNode(), DrawModifierNode {

    /**
     * Plain `var`, deliberately not a `MutableState`. A state read would be
     * observed by whichever scope read it and would recompose on every frame,
     * which is precisely the failure mode this library exists to avoid
     * (DESIGN §5.2 point 1).
     */
    private var phase: Float = ShimmerDefaults.StaticPhase

    private val cache = ShimmerBrushCache()

    override val effectEnabled: Boolean get() = enabled

    override val clock: SharedEffectClock?
        get() = currentValueOf(LocalSharedEffectClock)

    override fun onFrame(frameTimeNanos: Long) {
        phase = phaseOf(frameTimeNanos, spec.period, spec.phaseOffset)
        invalidateDraw()   // draw phase only — never invalidateMeasurement()
    }

    override fun onStaticState() {
        phase = ShimmerDefaults.StaticPhase
        invalidateDraw()
    }

    fun update(newSpec: ShimmerSpec, newEnabled: Boolean) {
        val needsRestart = newEnabled != enabled ||
            newSpec.period != spec.period ||
            newSpec.phaseOffset != spec.phaseOffset
        spec = newSpec
        enabled = newEnabled
        cache.invalidate()
        if (needsRestart) restart() else invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!enabled) return

        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return

        val rtl = currentValueOf(LocalLayoutDirection) == LayoutDirection.Rtl
        val diagonal = sqrt(width * width + height * height)
        val band = (diagonal * spec.bandWidthFraction).coerceAtLeast(1f)
        val brush = cache.brush(spec, band)

        // Mirror both the sweep angle and its travel under RTL, so an Arabic or
        // Hebrew layout reads as intended rather than as a mirrored afterthought
        // (DESIGN §1.5 item 5).
        val forward = (spec.direction == SweepDirection.Forward) != rtl
        val progress = if (forward) phase else 1f - phase
        val travel = diagonal + band
        val x = -band + progress * travel
        val angle = if (rtl) -spec.angle else spec.angle

        // Zero-allocation sweep: the brush is cached and never rebuilt, so instead
        // of moving the gradient we move the *coordinate system* and compensate the
        // rect's origin. Visually the rect is pinned and the highlight travels.
        val inset = (diagonal - width) / 2f
        val insetY = (diagonal - height) / 2f
        rotate(degrees = angle, pivot = Offset(width / 2f, height / 2f)) {
            translate(left = x) {
                drawRect(
                    brush = brush,
                    topLeft = Offset(-x - inset, -insetY),
                    size = Size(diagonal, diagonal),
                    blendMode = spec.blendMode,
                )
            }
        }
    }
}

/**
 * Caches the highlight [Brush] so nothing is allocated inside `draw()`.
 *
 * Allocating a `Brush.linearGradient` per frame is 60–120 allocations per second
 * *per effect*; twenty shimmering rows is >1000/second and a GC pause you will see
 * in the frame graph. This matters more on iOS than the Android numbers suggest,
 * because Kotlin/Native's allocator is less forgiving than the JVM's
 * (DESIGN §5.2 point 4).
 */
private class ShimmerBrushCache {
    private var cachedBand: Float = Float.NaN
    private var cachedColors: List<androidx.compose.ui.graphics.Color>? = null
    private var cached: Brush? = null

    fun invalidate() {
        cached = null
        cachedColors = null
        cachedBand = Float.NaN
    }

    fun brush(spec: ShimmerSpec, band: Float): Brush {
        val hit = cached
        if (hit != null && band == cachedBand && spec.colors == cachedColors) return hit
        val created = Brush.linearGradient(
            colors = spec.colors,
            start = Offset.Zero,
            end = Offset(band, 0f),
            tileMode = TileMode.Clamp,
        )
        cached = created
        cachedBand = band
        cachedColors = spec.colors
        return created
    }
}
