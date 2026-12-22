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
package dev.glint.compose.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.currentValueOf
import kotlinx.coroutines.CoroutineScope

/**
 * Whether effects should hold still.
 *
 * You rarely need this: every effect follows the phone's own setting by itself. Pass one to
 * [GlintProvider] when your app has its own switch, or to freeze effects in screenshot tests.
 */
@Immutable
public class MotionPreference private constructor(
    public val reduceMotion: Boolean,
    // Two of these can allow motion, but only one of them still listens to the phone.
    internal val followsPhone: Boolean,
) {
    public constructor(reduceMotion: Boolean) : this(reduceMotion, followsPhone = false)

    /** Multiplier for animation durations. `0f` means "hold a static state". */
    public val scale: Float get() = if (reduceMotion) 0f else 1f

    override fun equals(other: Any?): Boolean =
        other is MotionPreference && other.reduceMotion == reduceMotion && other.followsPhone == followsPhone

    override fun hashCode(): Int = 31 * reduceMotion.hashCode() + followsPhone.hashCode()

    override fun toString(): String =
        if (followsPhone) "MotionPreference.Default" else "MotionPreference(reduceMotion=$reduceMotion)"

    public companion object {
        /** Nobody has decided. Effects then ask the phone. */
        public val Default: MotionPreference = MotionPreference(reduceMotion = false, followsPhone = true)
    }
}

/**
 * What the app decided about motion. [MotionPreference.Default] means that it did not, and effects
 * ask the phone.
 *
 * Deliberately **not** `staticCompositionLocalOf`. Effect nodes observe this value
 * through `ObserverModifierNode.observeReads`, which needs a real snapshot read; a
 * static local cannot be observed, so every already-attached effect would ignore a
 * mid-session Reduce Motion toggle. See [AnimatedEffectNode].
 *
 * It is also the cheaper choice here: a static local invalidates its whole subtree on
 * change, whereas this invalidates only actual readers — and the only readers are
 * nodes, which do not recompose at all.
 */
public val LocalMotionPreference: ProvidableCompositionLocal<MotionPreference> =
    compositionLocalOf { MotionPreference.Default }

/** Resolves and *observes* the platform accessibility setting. */
@Composable
internal expect fun rememberPlatformMotionPreference(): MotionPreference

/** The phone's own answer, for a platform where Compose hears about a change too late. */
internal expect fun systemReducesMotion(): Boolean

/**
 * Whether this element should hold still. The nearest [GlintProvider] decides, and without one the
 * phone's own setting does, so an effect obeys it even in an app that never heard of [GlintProvider].
 *
 * Read it inside `observeReads` to hear about changes.
 */
@InternalGlintApi
public fun <T> T.prefersReducedMotion(): Boolean
    where T : Modifier.Node, T : CompositionLocalConsumerModifierNode {
    val preference = currentValueOf(LocalMotionPreference)
    return if (preference.followsPhone) coroutineScope.phoneReducesMotion() else preference.reduceMotion
}

/** The same for a composable, which recomposes when the answer changes. */
@InternalGlintApi
@Composable
public fun isMotionReduced(): Boolean {
    val preference = LocalMotionPreference.current
    val scope = rememberCoroutineScope()
    return if (preference.followsPhone) scope.phoneReducesMotion() else preference.reduceMotion
}

// Compose runs animations at speed zero under "Remove animations" on Android and Reduce Motion on
// iOS. On iOS it looks only when the app comes to the front, so ask the system as well.
// Both are snapshot state.
private fun CoroutineScope.phoneReducesMotion(): Boolean =
    coroutineContext[MotionDurationScale]?.scaleFactor == 0f || systemReducesMotion()

/**
 * Decides about motion for every Glint effect inside it.
 *
 * Optional: without it, effects follow the phone's Reduce Motion or "Remove animations" setting by
 * themselves. Use it when your app has a switch of its own:
 *
 * ```
 * GlintProvider(MotionPreference(reduceMotion = settings.calm)) {
 *     App()
 * }
 * ```
 */
@Composable
public fun GlintProvider(
    motionPreference: MotionPreference = rememberPlatformMotionPreference(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalMotionPreference provides motionPreference,
        content = content,
    )
}
