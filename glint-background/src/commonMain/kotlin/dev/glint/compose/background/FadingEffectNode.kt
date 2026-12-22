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
package dev.glint.compose.background

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.LayoutDirection
import dev.glint.compose.core.AnimatedEffectNode
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.phaseOf
import dev.glint.compose.core.prefersReducedMotion
import kotlinx.coroutines.launch
import kotlin.time.Duration

/**
 * What the three backgrounds share: a loop, and a fade when the effect is switched on or off.
 *
 * @param stillPhase the moment of the loop that is shown first, and held when nothing may move.
 */
@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
internal abstract class FadingEffectNode(
    private var enabled: Boolean,
    private val stillPhase: Float,
) : AnimatedEffectNode(),
    DrawModifierNode {
    /** Where the loop is, from 0 to 1. */
    protected var phase: Float = stillPhase
        private set

    /** Zero when off, one when on, and in between while fading. */
    protected val light: Float get() = fade.value

    /** False while the picture is held: reduced motion, switched off, or not on the screen. */
    protected var looping: Boolean = false
        private set

    protected abstract val period: Duration

    private val fade = Animatable(if (enabled) 1f else 0f)
    private var fading = false
    private var loopStart = 0L
    private var lastFrame = 0L

    // Keeps running while the light fades out, then stops asking for frames.
    final override val effectEnabled: Boolean get() = enabled || fading

    /** Called once per frame, [seconds] after the one before it. */
    protected open fun onStep(seconds: Float): Unit = Unit

    final override fun onFrame(frameTimeNanos: Long) {
        if (!looping) {
            // Go on from the picture that is on the screen. Taking the phase straight from the clock
            // would show one frame of `stillPhase` and then jump somewhere else.
            loopStart = frameTimeNanos - (phase * period.inWholeNanoseconds).toLong()
            lastFrame = frameTimeNanos
            looping = true
        }
        phase = phaseOf(frameTimeNanos - loopStart, period)
        onStep((frameTimeNanos - lastFrame) / NanosPerSecond)
        lastFrame = frameTimeNanos
        invalidateDraw()
    }

    final override fun onStaticState() {
        looping = false
        phase = stillPhase
        invalidateDraw()
    }

    override fun onAttach() {
        super.onAttach()
        // A fade that was cut short by leaving the screen would otherwise stay half-way.
        fading = false
        coroutineScope.launch { fade.snapTo(if (enabled) 1f else 0f) }
    }

    /** Call at the end of every update, after the new values are in place. */
    protected fun onUpdated(newEnabled: Boolean, periodChanged: Boolean) {
        val toggled = newEnabled != enabled
        enabled = newEnabled
        // Keeps the phase, so another speed does not make the picture jump.
        if (periodChanged) looping = false
        if (toggled) {
            fading = true
            coroutineScope.launch {
                val target = if (newEnabled) 1f else 0f
                if (prefersReducedMotion()) {
                    fade.snapTo(target)
                } else {
                    // Starting a new fade cancels this one here, so only the last one goes on.
                    fade.animateTo(target, tween(durationMillis = 600))
                }
                fading = false
                restart()
            }
        }
        if (toggled || periodChanged) restart() else invalidateDraw()
    }

    private companion object {
        const val NanosPerSecond = 1e9f
    }
}

/** Runs [block] on a canvas that is flipped in right-to-left layouts. */
internal inline fun DrawScope.mirroredInRtl(block: DrawScope.() -> Unit) {
    if (layoutDirection == LayoutDirection.Rtl) scale(-1f, 1f, block = block) else block()
}
