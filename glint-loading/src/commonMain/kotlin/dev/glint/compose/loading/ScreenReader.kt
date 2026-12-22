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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.runtime.tooling.CompositionGroup
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.DrawModifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSimple
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.LayoutInfo
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectableValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.reflect.KClass

/**
 * One screen, turned into drawing instructions. Positions are pixels inside [AutoSkeleton].
 *
 * @param plates cards and backgrounds, copied with their real color, border and shadow.
 * @param stencils backgrounds that *are* the block, for example a round avatar made with
 *   `background(color, CircleShape)`. Only that modifier knows its shape, so it draws the block.
 */
internal class Skeleton(
    val bones: List<Bone>,
    val plates: List<Copy>,
    val stencils: List<Copy>,
) {
    override fun equals(other: Any?): Boolean =
        this === other ||
            (other is Skeleton && bones == other.bones && plates == other.plates && stencils == other.stencils)

    override fun hashCode(): Int = 31 * (31 * bones.hashCode() + plates.hashCode()) + stencils.hashCode()

    companion object {
        val Empty = Skeleton(emptyList(), emptyList(), emptyList())
    }
}

/**
 * One grey block.
 *
 * @param path used instead of [radius] when the shape is not a simple rounded rectangle.
 * @param window the visible part, when a scrolling parent cuts the block off.
 * @param frame a parent's rounded shape, when the block would stick out of its corners.
 */
internal class Bone(
    val rect: Rect,
    val radius: CornerRadius,
    val path: Path?,
    val window: Rect?,
    val frame: Path?,
) {
    // Paths are rebuilt on every read and cannot be compared. Their rectangles say enough.
    override fun equals(other: Any?): Boolean =
        this === other ||
            (
                other is Bone &&
                    rect == other.rect &&
                    radius == other.radius &&
                    window == other.window &&
                    (path == null) == (other.path == null) &&
                    (frame == null) == (other.frame == null)
            )

    override fun hashCode(): Int = 31 * rect.hashCode() + radius.hashCode()
}

/** The background of an element, ready to be drawn a second time. */
internal class Copy(
    val bounds: IntRect,
    private val surface: Modifier,
    private val window: Rect?,
    private val isStencil: Boolean,
) {
    fun modifier(light: BoneLight): Modifier {
        val left = bounds.left.toFloat()
        val top = bounds.top.toFloat()
        var result: Modifier = Modifier
        if (window != null) result = result.windowed(window.translate(-left, -top))
        if (isStencil) result = result.paintedAsBone(light, Offset(left, top))
        return result then surface
    }

    override fun equals(other: Any?): Boolean =
        this === other ||
            (
                other is Copy &&
                    bounds == other.bounds &&
                    surface == other.surface &&
                    window == other.window &&
                    isStencil == other.isStencil
            )

    override fun hashCode(): Int = 31 * bounds.hashCode() + surface.hashCode()
}

/**
 * Finds every element inside [AutoSkeleton] and works out what it is.
 *
 * It uses the same public window into a running screen that Layout Inspector uses: the composition
 * lists its layout nodes, and every node lists its modifiers with their positions. Nothing here
 * changes the content, and nothing runs unless something is loading.
 */
internal class ScreenReader(
    outer: MutableSet<CompositionData>?,
) {
    val tables = CompositionTables(outer)
    var composition: CompositionData? = null

    /** Whether modifiers of a type draw anything. Finding out creates one, so it is done once per type. */
    private val drawingTypes = HashMap<KClass<*>, Boolean>()

    fun read(cornerRadius: Dp): Skeleton {
        val children = HashMap<LayoutInfo, MutableList<LayoutInfo>>()
        val root = findContent(children) ?: return Skeleton.Empty
        return SkeletonBuilder(root, children, cornerRadius, ::draws).build()
    }

    private fun draws(modifier: Modifier.Element): Boolean =
        when (modifier) {
            is DrawModifier -> {
                true
            }

            is ModifierNodeElement<*> -> {
                drawingTypes.getOrPut(
                    modifier::class,
                ) { modifier.create() is DrawModifierNode }
            }

            else -> {
                false
            }
        }

    /** Collects who is inside whom, and returns the node that holds the content. */
    private fun findContent(children: MutableMap<LayoutInfo, MutableList<LayoutInfo>>): LayoutInfo? {
        val start = composition?.compositionGroups?.firstNotNullOfOrNull { findContentGroup(it) } ?: return null
        val root = start.node as LayoutInfo
        val seen = HashSet<LayoutInfo>()

        fun collect(groups: Iterable<CompositionGroup>) {
            for (group in groups) {
                val node = group.node as? LayoutInfo
                if (node != null && seen.add(node)) {
                    node.parentInfo?.let { children.getOrPut(it) { mutableListOf() } += node }
                }
                collect(group.compositionGroups)
            }
        }
        collect(start.compositionGroups)
        // Lazy lists, Scaffold and BoxWithConstraints compose their children separately. Nodes
        // from other places on the page end up in the map too, but nothing leads to them.
        for (table in tables) if (table !== composition) collect(table.compositionGroups)
        return root
    }

    private fun findContentGroup(group: CompositionGroup): CompositionGroup? {
        val node = group.node as? LayoutInfo
        if (node != null) {
            val marker = node.getModifierInfo().firstNotNullOfOrNull { it.modifier as? ContentElement }
            if (marker != null && marker.reader === this) return group
        }
        return group.compositionGroups.firstNotNullOfOrNull { findContentGroup(it) }
    }
}

/** Every composition inside the content. Compose adds each new one by itself. */
internal class CompositionTables(
    private val outer: MutableSet<CompositionData>?,
) : AbstractMutableSet<CompositionData>() {
    private val all = LinkedHashSet<CompositionData>()
    private var pruneAt = FirstPrune

    override val size: Int get() = all.size

    override fun iterator(): MutableIterator<CompositionData> = all.iterator()

    override fun add(element: CompositionData): Boolean {
        // Tools such as Layout Inspector read the same local. Keep them working.
        outer?.add(element)
        // Compose never takes one out, so a long list that scrolls for an hour would keep every
        // row it ever showed. Rows that are gone are empty.
        if (all.size >= pruneAt) {
            all.removeAll { it.isEmpty }
            pruneAt = max(FirstPrune, all.size * 2)
        }
        return all.add(element)
    }

    // Sets normally compare by what is in them. Compose keeps this one inside a HashSet while it
    // grows, and there a changing hash code leaks memory on Android and crashes on iOS.
    private val identity = Any()

    override fun equals(other: Any?): Boolean = this === other

    override fun hashCode(): Int = identity.hashCode()

    private companion object {
        const val FirstPrune = 64
    }
}

private class SkeletonBuilder(
    private val root: LayoutInfo,
    private val children: Map<LayoutInfo, List<LayoutInfo>>,
    cornerRadius: Dp,
    private val draws: (Modifier.Element) -> Boolean,
) {
    private val base = root.coordinates
    private val bones = mutableListOf<Bone>()
    private val plates = mutableListOf<Copy>()
    private val stencils = mutableListOf<Copy>()
    private val elements = HashMap<LayoutInfo, Element>()
    private val page = Rect(0f, 0f, base.size.width.toFloat(), base.size.height.toFloat())
    private val cornerRadius = with(root.density) { cornerRadius.toPx() }
    private val compactHeight = with(root.density) { CompactHeight.toPx() }
    private val centerSlack = with(root.density) { CenterSlack.toPx() }
    private val hairline = with(root.density) { Hairline.toPx() }

    /** Turns whatever fills the whole page into a block. Only used when there is nothing on top of it. */
    private var addBackdrop: (() -> Unit)? = null

    fun build(): Skeleton {
        childrenOf(root).forEach { visit(it, frame = null, parent = page) }
        if (bones.isEmpty() && stencils.isEmpty()) addBackdrop?.invoke()
        return Skeleton(bones, plates, stencils)
    }

    private fun childrenOf(node: LayoutInfo): List<LayoutInfo> =
        children[node].orEmpty().filter { it.isPlaced && it.isAttached && !it.isDeactivated }

    private fun elementOf(node: LayoutInfo): Element = elements.getOrPut(node) { readElement(node, draws) }

    /** @param parent the card or page that holds this node, used to see what runs from edge to edge. */
    private fun visit(
        node: LayoutInfo,
        frame: Frame?,
        parent: Rect,
    ) {
        val element = elementOf(node)
        if (element.hint == SkeletonHint.Hide) return
        val inside = childrenOf(node)
        when {
            element.hint == SkeletonHint.OneBlock -> {
                addBlock(element, element.drawnAt ?: node.coordinates, frame, parent)
            }

            inside.isEmpty() && element.text == null -> {
                addLeaf(element, frame, parent)
            }

            isCompactControl(element, inside) -> {
                addBlock(element, element.surfaces.first().at, frame, parent)
            }

            else -> {
                element.surfaces.forEach(::addPlate)
                if (element.text != null) addText(element, element.text, frame)
                val ownFrame = element.shape?.let { frameOf(it, element) }
                val ownRect = element.surfaces.firstOrNull()?.let { boundsOf(it.at) }
                inside.forEach { visit(it, ownFrame ?: frame, ownRect ?: parent) }
            }
        }
    }

    /**
     * True for buttons, chips, badges, switches and avatars with initials: something small with its
     * own background and a little content in the middle. One block says that better than a grey bar
     * on a colored button.
     */
    private fun isCompactControl(element: Element, inside: List<LayoutInfo>): Boolean {
        val outside = element.surfaces.firstOrNull()?.let { boundsOf(it.at) }
        if (outside == null || outside.height > compactHeight) return false
        val content = ControlContent()
        content.add(element, inside)
        return content.isLittleAndCentered(outside)
    }

    /** What a possible button holds: how many pieces, how many lines of text, and where. */
    private inner class ControlContent {
        private var area: Rect? = null
        private var lines = 0
        private var pieces = 0

        fun add(element: Element, inside: List<LayoutInfo>) {
            when {
                element.text != null -> {
                    lines += linesOf(element.text).count
                    add(element.text)
                }

                inside.isEmpty() -> {
                    element.drawnAt?.let(::add)
                }

                else -> {
                    inside.forEach { add(elementOf(it), childrenOf(it)) }
                }
            }
        }

        private fun add(at: LayoutCoordinates) {
            val bounds = boundsOf(at)
            area = area?.expandedBy(bounds) ?: bounds
            pieces++
        }

        fun isLittleAndCentered(outside: Rect): Boolean {
            val middle = area?.center ?: return true
            return lines <= 1 &&
                pieces <= 3 &&
                (lines == 0 || abs(middle.x - outside.center.x) <= centerSlack) &&
                abs(middle.y - outside.center.y) <= centerSlack
        }
    }

    private fun addText(
        element: Element,
        at: LayoutCoordinates,
        frame: Frame?,
    ) {
        val rect = boundsOf(at)
        if (rect.width < 1f || rect.height < 1f) return
        val (count, lineHeight) = linesOf(at)
        val height = lineHeight * BarHeight
        repeat(count) { line ->
            // A paragraph rarely ends at the edge, and a shorter last line is what makes a
            // group of bars read as text.
            val width = if (count > 1 && line == count - 1) rect.width * LastLineWidth else rect.width
            val left = if (element.node.layoutDirection == LayoutDirection.Rtl) rect.right - width else rect.left
            val top = rect.top + line * lineHeight + (lineHeight - height) / 2f
            addBone(Rect(Offset(left, top), Size(width, height)), CornerRadius(height / 2f), null, at, frame)
        }
    }

    private fun linesOf(at: LayoutCoordinates): Lines = linesOf(at.size.height, at[FirstBaseline], at[LastBaseline])

    /** An image, an icon, a canvas, a colored box or a divider. Spacers draw nothing and are skipped. */
    private fun addLeaf(
        element: Element,
        frame: Frame?,
        parent: Rect,
    ) {
        val at = element.drawnAt ?: return
        val rect = boundsOf(at)
        val covered = rect.intersect(page).let { max(0f, it.width) * max(0f, it.height) }
        val isBackdrop = covered > page.width * page.height * BackdropShare
        val isDivider = min(rect.width, rect.height) <= hairline
        when {
            // Scenery: a color or gradient is copied. A picture cannot be copied and is left out.
            isBackdrop -> {
                element.surfaces.forEach(::addPlate)
                addBackdrop = { addBlock(element, at, frame, parent) }
            }

            // Already quiet, and a block would make it louder.
            isDivider && !element.isPicture -> {
                element.surfaces.forEach(::addPlate)
            }

            else -> {
                addBlock(element, at, frame, parent)
            }
        }
    }

    private fun addBlock(
        element: Element,
        drawnAt: LayoutCoordinates,
        frame: Frame?,
        parent: Rect,
    ) {
        val shape = element.shape
        val at = element.shapeAt ?: drawnAt
        val rect = boundsOf(at)
        if (rect.width < 1f || rect.height < 1f) return
        val surface = element.surfaces.firstOrNull()
        if (shape == null && surface != null && surface.at === at) {
            // The shape is locked inside the background modifier, so let the modifier draw it.
            copy(surface, isStencil = true)?.let(stencils::add)
            return
        }
        when (val outline = shape?.let { element.outlineOf(it, rect.size) }) {
            null, is Outline.Rectangle -> {
                addBone(rect, defaultRadius(rect, parent), null, at, frame)
            }

            is Outline.Rounded -> {
                val round = outline.roundRect
                val path = if (round.isSimple) null else Path().apply { addRoundRect(round.translate(rect.topLeft)) }
                addBone(rect, round.topLeftCornerRadius, path, at, frame)
            }

            is Outline.Generic -> {
                val path = Path().apply { addPath(outline.path, rect.topLeft) }
                addBone(rect, CornerRadius.Zero, path, at, frame)
            }
        }
    }

    /** Never rounds a picture that runs from edge to edge. */
    private fun defaultRadius(rect: Rect, parent: Rect): CornerRadius {
        val edgeToEdge = rect.left <= parent.left + 1f && rect.right >= parent.right - 1f
        return if (edgeToEdge) CornerRadius.Zero else CornerRadius(min(cornerRadius, min(rect.width, rect.height) / 2f))
    }

    private fun addBone(
        rect: Rect,
        radius: CornerRadius,
        path: Path?,
        at: LayoutCoordinates,
        frame: Frame?,
    ) {
        val window = windowOf(at)
        if (window?.isEmpty == true) return
        bones += Bone(rect, radius, path, window, frame?.takeIf { it.cuts(rect) }?.path)
    }

    private fun addPlate(surface: Surface) {
        copy(surface, isStencil = false)?.let(plates::add)
    }

    private fun copy(surface: Surface, isStencil: Boolean): Copy? {
        val rect = boundsOf(surface.at)
        val window = windowOf(surface.at)
        if (rect.width < 1f || rect.height < 1f || window?.isEmpty == true) return null
        return Copy(rect.roundToIntRect(), surface.modifier, window, isStencil)
    }

    private fun boundsOf(at: LayoutCoordinates): Rect = base.localBoundingBoxOf(at, clipBounds = false)

    /** The part that scrolling and clipping parents let through, or null when that is all of it. */
    private fun windowOf(at: LayoutCoordinates): Rect? {
        val whole = boundsOf(at)
        val visible = base.localBoundingBoxOf(at, clipBounds = true)
        val same =
            abs(visible.left - whole.left) < 1f &&
                abs(visible.top - whole.top) < 1f &&
                abs(visible.right - whole.right) < 1f &&
                abs(visible.bottom - whole.bottom) < 1f
        return if (same) null else visible
    }

    private fun frameOf(shape: Shape, element: Element): Frame? {
        val rect = boundsOf(element.shapeAt!!)
        return when (val outline = element.outlineOf(shape, rect.size)) {
            is Outline.Rectangle -> {
                null
            }

            is Outline.Rounded -> {
                val round = outline.roundRect.translate(rect.topLeft)
                Frame(Path().apply { addRoundRect(round) }) { it in round }
            }

            // No cheap way to test a free-form shape, so always cut.
            is Outline.Generic -> {
                Frame(Path().apply { addPath(outline.path, rect.topLeft) }) { false }
            }
        }
    }

    private companion object {
        val CompactHeight = 64.dp
        val CenterSlack = 14.dp
        val Hairline = 3.dp
        const val BarHeight = 0.52f
        const val LastLineWidth = 0.6f
        const val BackdropShare = 0.6f
    }
}

internal data class Lines(
    val count: Int,
    val height: Float,
)

/**
 * Works out the lines of a text from the only three numbers its layout shares: how tall it is, and
 * where its first and last lines stand.
 *
 * With a line height that does not match the font, the same three numbers can belong to different texts.
 * Then the count is a guess that can be off by a line or two, but the lines never leave the text.
 */
internal fun linesOf(
    height: Int,
    firstBaseline: Int,
    lastBaseline: Int,
): Lines {
    // From the first to the last baseline is one line less than the whole text.
    val between = (lastBaseline - firstBaseline).toFloat()
    val exact = (height - between).coerceAtLeast(1f)
    val typical = (firstBaseline / BASELINE_IN_LINE).coerceAtLeast(1f)
    if (exact <= typical * 1.6f) {
        // Letters can be taller than their line. Then `exact` is too much for one line, so share the height.
        val count = (height / exact).roundToInt().coerceAtLeast(1)
        return Lines(count, height / count.toFloat())
    }

    // The box is taller than its text, for example with a fixed height. Go by the letters.
    val count = (between / typical).roundToInt() + 1
    return Lines(count, if (count > 1) between / (count - 1) else typical)
}

/** How far down its line a baseline usually sits. */
private const val BASELINE_IN_LINE = 0.8f

/** A parent with rounded corners. */
private class Frame(
    val path: Path,
    private val contains: (Offset) -> Boolean,
) {
    fun cuts(rect: Rect): Boolean =
        !(contains(rect.topLeft) && contains(rect.topRight) && contains(rect.bottomLeft) && contains(rect.bottomRight))
}

/** What the modifiers of one layout node say about it. */
private class Element(
    val node: LayoutInfo,
    val hint: SkeletonHint?,
    /** The text itself, without padding. */
    val text: LayoutCoordinates?,
    /** The outermost shape that is not a plain rectangle, and where it applies. */
    val shape: Shape?,
    val shapeAt: LayoutCoordinates?,
    val surfaces: List<Surface>,
    /** The outermost modifier that draws anything. */
    val drawnAt: LayoutCoordinates?,
    /** Something other than a background, border or shadow draws here. */
    val isPicture: Boolean,
) {
    fun outlineOf(shape: Shape, size: Size): Outline = shape.createOutline(size, node.layoutDirection, node.density)
}

/** Backgrounds, borders, clips and shadows on the same rectangle, ready to be used on another element. */
private class Surface(
    val at: LayoutCoordinates,
    var modifier: Modifier,
    /** False when there is only a clip, which shows nothing by itself. */
    var paints: Boolean,
)

private fun readElement(node: LayoutInfo, draws: (Modifier.Element) -> Boolean): Element {
    var hint: SkeletonHint? = null
    var text: LayoutCoordinates? = null
    var shape: Shape? = null
    var shapeAt: LayoutCoordinates? = null
    var drawnAt: LayoutCoordinates? = null
    var isPicture = false
    val surfaces = mutableListOf<Surface>()

    for (info in node.getModifierInfo()) {
        val modifier = info.modifier as? Modifier.Element ?: continue
        val at = info.coordinates
        if (modifier is SkeletonHintElement) hint = modifier.hint
        // Padding passes the baseline of the text on, so the last one found is the text itself.
        if (FirstBaseline in at.providedAlignmentLines) text = at

        val known = KnownModifier.of(modifier)
        if (shape == null) {
            shape = known?.clipOf(modifier)?.takeIf { it != RectangleShape }
            if (shape != null) shapeAt = at
        }
        val copy = known?.copyOf(modifier)
        if (copy != null) surfaces.addOrJoin(at, copy, known.paints)
        if (known?.paints ?: draws(modifier)) {
            drawnAt = drawnAt ?: at
            if (known == null) isPicture = true
        }
    }
    return Element(node, hint, text, shape, shapeAt, surfaces.filter { it.paints }, drawnAt, isPicture)
}

/** A clip or shadow is a layer of its own, but it does not change the size, so it belongs to the surface before it. */
private fun MutableList<Surface>.addOrJoin(
    at: LayoutCoordinates,
    copy: Modifier,
    paints: Boolean,
) {
    val last = lastOrNull()
    if (last != null && last.at.size == at.size) {
        last.modifier = last.modifier then copy
        last.paints = last.paints || paints
    } else {
        add(Surface(at, copy, paints))
    }
}

/**
 * The few modifiers that make up the look of a card. They are private classes in Compose, so they are
 * recognised by comparing with one made here. That is safe in shrunken release builds as well:
 * Compose itself compares these classes, and ships a rule that keeps them apart.
 */
private enum class KnownModifier(
    example: Modifier,
    val paints: Boolean,
) {
    Background(Modifier.background(Color.Red), paints = true),
    Border(Modifier.border(1.dp, Color.Red), paints = true),
    Shadow(Modifier.shadow(1.dp), paints = false),
    Layer(Modifier.clip(RectangleShape), paints = false),
    ;

    private val type: KClass<*> = example::class

    /** The same look for another element, without anything that moves or resizes it. */
    fun copyOf(modifier: Modifier.Element): Modifier? =
        when (this) {
            Background, Border, Shadow -> {
                modifier
            }

            Layer -> {
                val shape = property(modifier, "shape") as? Shape ?: RectangleShape
                val elevation = property(modifier, "shadowElevation") as? Float ?: 0f
                val clip = property(modifier, "clip") == true
                if (!clip && elevation == 0f) {
                    null
                } else {
                    Modifier.graphicsLayer(shadowElevation = elevation, shape = shape, clip = clip)
                }
            }
        }

    fun clipOf(modifier: Modifier.Element): Shape? =
        when (this) {
            Background -> null
            Border -> property(modifier, "shape") as? Shape
            Shadow, Layer -> if (property(modifier, "clip") == true) property(modifier, "shape") as? Shape else null
        }

    companion object {
        fun of(modifier: Modifier.Element): KnownModifier? = entries.firstOrNull { it.type == modifier::class }

        private fun property(modifier: Modifier.Element, name: String): Any? =
            (modifier as? InspectableValue)?.inspectableElements?.firstOrNull { it.name == name }?.value
    }
}

private fun RoundRect.translate(by: Offset) =
    RoundRect(
        left = left + by.x,
        top = top + by.y,
        right = right + by.x,
        bottom = bottom + by.y,
        topLeftCornerRadius = topLeftCornerRadius,
        topRightCornerRadius = topRightCornerRadius,
        bottomRightCornerRadius = bottomRightCornerRadius,
        bottomLeftCornerRadius = bottomLeftCornerRadius,
    )

private fun Rect.expandedBy(other: Rect) =
    Rect(min(left, other.left), min(top, other.top), max(right, other.right), max(bottom, other.bottom))
