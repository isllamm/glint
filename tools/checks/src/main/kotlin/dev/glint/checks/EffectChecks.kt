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
package dev.glint.checks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ExperimentalComposeRuntimeApi
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.RecomposeScope
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.tooling.CompositionObserver
import androidx.compose.runtime.tooling.ObservableComposition
import androidx.compose.runtime.tooling.setObserver
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.GlintProvider
import dev.glint.compose.core.MotionPreference
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderSupport
import org.jetbrains.skia.ColorType
import java.awt.EventQueue

/**
 * Checks the promises of an effect that runs by itself, in real pixels on a black page:
 *
 *  1. it moves, and it can be seen
 *  2. it never recomposes to do so
 *  3. it draws nothing further than [bleed] outside the element
 *  4. under reduced motion it holds still, can still be seen, and asks for no frames
 *  5. when disabled it asks for no frames
 *  6. it asks for none while a list keeps it for later, and moves again when it comes back
 *  7. all of that is also true on Android 12 and older, where shaders do not exist
 *
 * @param usesShaders also run everything with shaders turned off.
 * @param visibleWhenStill false for effects whose still state is simply the untouched element,
 *   such as a slow floating motion.
 * @param effect the element with the effect on it, at most 160 x 100 dp.
 */
fun checkLoopingEffect(
    bleed: Dp = 0.dp,
    usesShaders: Boolean = false,
    visibleWhenStill: Boolean = true,
    effect: @Composable (enabled: Boolean) -> Unit,
) {
    val problems = mutableListOf<String>()
    for (shaders in if (usesShaders) listOf(true, false) else listOf(true)) {
        val where = if (shaders) "" else " (with shaders off)"

        fun expect(condition: Boolean, message: () -> String) {
            if (!condition) problems += message() + where
        }

        val off = Page(shaders = shaders) { effect(false) }
        val offFrames = off.frames(count = 4)
        expect(!off.wantsFrames) { "asks for frames while disabled" }
        expect(offFrames.distinct().size == 1) { "moves while disabled" }
        off.close()

        val on = Page(shaders = shaders) { effect(true) }
        val composed = on.compositions
        val moving = on.frames(count = 24, step = 90)
        expect(moving.distinct().size > 1) { "does not move" }
        expect(moving.any { it != offFrames.last() }) { "cannot be seen" }
        expect(on.compositions == composed) { "recomposed ${on.compositions - composed} times while animating" }
        val leaked = moving.maxOf { on.pixelsOutside(it, bleed) }
        expect(leaked == 0) { "painted $leaked pixels further than $bleed outside the element" }
        on.close()

        val calm = Page(shaders = shaders, reduceMotion = true) { effect(true) }
        val still = calm.frames(count = 6, step = 200)
        expect(still.distinct().size == 1) { "moves under reduced motion" }
        expect(!calm.wantsFrames) { "asks for frames under reduced motion" }
        if (visibleWhenStill) expect(still.last() != offFrames.last()) { "disappears under reduced motion" }
        calm.close()

        var shown by mutableStateOf(true)
        val row = Page(shaders = shaders) { KeptForLater(shown) { effect(true) } }
        shown = false
        row.frames(count = 4)
        expect(!row.wantsFrames) { "asks for frames while a list keeps it for later" }
        shown = true
        expect(row.frames(count = 24, step = 90).distinct().size > 1) { "does not move when it comes back" }
        row.close()
    }
    check(problems.isEmpty()) { problems.joinToString(prefix = "The effect ", separator = "\nThe effect ") }
}

/**
 * Checks the promises of an effect that plays once, for example after a tap:
 *
 *  1. it asks for no frames before it starts
 *  2. it can be seen while it plays, and never recomposes for it
 *  3. it draws nothing further than [bleed] outside the element
 *  4. it ends by itself within [within] seconds, looks exactly like before, and stops asking for frames
 *  5. under reduced motion it still reaches that same end
 *  6. it also comes to rest when a list takes it away half-way
 *
 * @param endsAsItStarted false for effects that leave the element changed, such as a dissolve.
 * @param start begins the effect. Use [Page.tap] or change the state your [effect] reads.
 */
fun checkOneShotEffect(
    bleed: Dp = 0.dp,
    within: Float = 6f,
    usesShaders: Boolean = false,
    endsAsItStarted: Boolean = true,
    start: Page.() -> Unit,
    effect: @Composable () -> Unit,
) {
    val problems = mutableListOf<String>()
    for (shaders in if (usesShaders) listOf(true, false) else listOf(true)) {
        for (reduced in listOf(false, true)) {
            val where = (if (shaders) "" else " (with shaders off)") + if (reduced) " (under reduced motion)" else ""

            fun expect(condition: Boolean, message: () -> String) {
                if (!condition) problems += message() + where
            }

            val page = Page(shaders = shaders, reduceMotion = reduced, content = effect)
            val before = page.frames(count = 5).last()
            expect(!page.wantsFrames) { "asks for frames before it starts" }

            page.start()
            page.frames(count = 1)
            val composed = page.compositions
            val playing = page.frames(count = 12)
            if (!reduced) expect(playing.any { it != before }) { "cannot be seen while it plays" }
            expect(page.compositions == composed) { "recomposed ${page.compositions - composed} times while playing" }
            val leaked = playing.maxOf { page.pixelsOutside(it, bleed) }
            expect(leaked == 0) { "painted $leaked pixels further than $bleed outside the element" }

            val rest = (within * 1000 / 40).toInt()
            val end = page.frames(count = rest, step = 40).last()
            expect(!page.wantsFrames) { "still asks for frames after $within seconds" }
            if (endsAsItStarted) expect(end == before) { "does not return to how it looked before" }
            page.close()

            var shown by mutableStateOf(true)
            val row = Page(shaders = shaders, reduceMotion = reduced) { KeptForLater(shown, content = effect) }
            row.start()
            row.frames(count = 3)
            shown = false
            row.frames(count = rest, step = 40)
            expect(!row.wantsFrames) { "still asks for frames after a list took it away half-way" }
            shown = true
            val back = row.frames(count = rest, step = 40).last()
            expect(!row.wantsFrames) { "still asks for frames after its row came back" }
            if (endsAsItStarted) expect(back == before) { "does not look like before when its row comes back" }
            row.close()
        }
    }
    check(problems.isEmpty()) { problems.joinToString(prefix = "The effect ", separator = "\nThe effect ") }
}

/**
 * Does what a list does with a row that left the screen, or that it prepares ahead: while [shown] is false,
 * [content] stays composed but has no place on the page.
 *
 * When a row comes back, Compose places the row itself again but not everything inside of it. That is why
 * there is one more element between the two.
 */
@Composable
fun KeptForLater(
    shown: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
): Unit =
    Layout({ Box { content() } }, modifier) { measurables, constraints ->
        val row = measurables.single().measure(constraints)
        layout(row.width, row.height) { if (shown) row.place(0, 0) }
    }

/** One drawn frame. Two frames are equal when every pixel is. */
class Frame(
    val width: Int,
    val height: Int,
    private val pixels: ByteArray,
    private val redFirst: Boolean,
) {
    private val hash = pixels.contentHashCode()

    fun colorAt(x: Int, y: Int): Color {
        val i = (y * width + x) * 4

        fun channel(offset: Int) = pixels[i + offset].toInt() and 0xFF
        val first = channel(0)
        val third = channel(2)
        return Color(
            red = if (redFirst) first else third,
            green = channel(1),
            blue = if (redFirst) third else first,
            alpha = channel(3),
        )
    }

    override fun equals(other: Any?): Boolean =
        other is Frame && hash == other.hash && pixels.contentEquals(other.pixels)

    override fun hashCode(): Int = hash
}

/**
 * A black 260 x 200 dp page with [content] in the middle, on a clock that only moves when asked,
 * so every run draws exactly the same thing.
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalGlintApi::class)
class Page(
    private val shaders: Boolean = true,
    private val reduceMotion: Boolean = false,
    private val rtl: Boolean = false,
    private val background: Color = Color.Black,
    private val content: @Composable () -> Unit,
) : AutoCloseable {
    /**
     * How many times anything on the page has been composed. Watches the whole composition,
     * because an effect that recomposes only itself is invisible from the outside.
     */
    val compositions: Int get() = counter.passes

    private val counter = CompositionCounter()

    /** Where [content] is, in pixels. */
    var bounds: Rect = Rect.Zero
        private set

    /** Set to false to take [content] off the page, and to true to put it back. */
    var present: Boolean by mutableStateOf(true)

    private var now = 1_000L
    private val scene =
        onUiThread {
            ImageComposeScene(
                width = 260 * Scale,
                height = 200 * Scale,
                density = Density(Scale.toFloat()),
                layoutDirection = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                val support = if (shaders) ShaderSupport.Full else ShaderSupport.Unsupported("turned off by the test")
                CompositionLocalProvider(LocalShaderSupport provides support) {
                    GlintProvider(MotionPreference(reduceMotion)) {
                        Box(Modifier.fillMaxSize().background(background), Alignment.Center) {
                            Box(Modifier.onGloballyPositioned { bounds = it.boundsInRoot() }) {
                                if (present) Counted()
                            }
                        }
                    }
                }
            }
        }

    /** What the page looked like while it was opening, from its very first frame. */
    val firstFrames: List<Frame> = frames(count = 6)

    @OptIn(InternalComposeApi::class, ExperimentalComposeRuntimeApi::class)
    @Composable
    private fun Counted() {
        val composition = currentComposer.composition
        DisposableEffect(composition) {
            val watching = composition.setObserver(counter)
            onDispose { watching?.dispose() }
        }
        content()
    }

    /** True when something on the page still needs the next frame. */
    val wantsFrames: Boolean get() = onUiThread { scene.hasInvalidations() }

    /** Draws [count] frames, [step] milliseconds apart. */
    fun frames(count: Int, step: Long = 16): List<Frame> =
        List(count) {
            now += step
            onUiThread {
                Snapshot.sendApplyNotifications()
                val image = scene.render(now * 1_000_000)
                val pixels = checkNotNull(image.peekPixels()) { "no pixels" }
                val redFirst = image.imageInfo.colorType == ColorType.RGBA_8888
                Frame(image.width, image.height, pixels.buffer.bytes.copyOf(), redFirst).also { image.close() }
            }
        }

    /** Presses at a position in dp, measured from the top left of [content]. */
    fun press(x: Float, y: Float): Unit = send(PointerEventType.Press, x, y)

    fun move(x: Float, y: Float): Unit = send(PointerEventType.Move, x, y)

    fun release(x: Float, y: Float): Unit = send(PointerEventType.Release, x, y)

    fun tap(x: Float, y: Float) {
        press(x, y)
        frames(count = 2)
        release(x, y)
    }

    private fun send(
        type: PointerEventType,
        x: Float,
        y: Float,
    ) {
        val at = Offset(bounds.left + x * Scale, bounds.top + y * Scale)
        onUiThread { scene.sendPointerEvent(type, at, timeMillis = now, type = PointerType.Touch) }
    }

    /** How many pixels are not background, further than [bleed] from [content]. */
    fun pixelsOutside(frame: Frame, bleed: Dp): Int {
        val allowed = bounds.inflate(bleed.value * Scale + 1f)
        var count = 0
        for (y in 0 until frame.height) {
            for (x in 0 until frame.width) {
                val inside = x >= allowed.left && x < allowed.right && y >= allowed.top && y < allowed.bottom
                if (!inside && frame.colorAt(x, y) != background) count++
            }
        }
        return count
    }

    override fun close(): Unit = onUiThread { scene.close() }

    companion object {
        /** Pixels per dp. */
        const val Scale = 2
    }
}

/**
 * Runs [block] on the UI thread, where an app does everything too. That thread also passes on what
 * changed. Drawing on another one would let a change arrive in the middle of a frame, one frame late.
 */
private fun <T> onUiThread(block: () -> T): T {
    if (EventQueue.isDispatchThread()) return block()
    var result: Result<T>? = null
    EventQueue.invokeAndWait { result = runCatching(block) }
    return checkNotNull(result).getOrThrow()
}

@OptIn(ExperimentalComposeRuntimeApi::class)
private class CompositionCounter : CompositionObserver {
    var passes = 0
        private set

    override fun onBeginComposition(composition: ObservableComposition) {
        passes++
    }

    override fun onScopeEnter(scope: RecomposeScope) = Unit

    override fun onReadInScope(
        scope: RecomposeScope,
        value: Any,
    ) = Unit

    override fun onScopeExit(scope: RecomposeScope) = Unit

    override fun onEndComposition(composition: ObservableComposition) = Unit

    override fun onScopeInvalidated(
        scope: RecomposeScope,
        value: Any?,
    ) = Unit

    override fun onScopeDisposed(scope: RecomposeScope) = Unit
}
