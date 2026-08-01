package dev.glint.compose.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Whether the user has asked the operating system to reduce motion.
 *
 * DESIGN §1.5 item 2 — a headline feature, not a nicety. Because Android and iOS
 * both expose a real API for this, Glint's implementation is complete and correct
 * on 100% of supported platforms.
 */
@Immutable
public class MotionPreference(public val reduceMotion: Boolean) {

    /** Multiplier for animation durations. `0f` means "hold a static state". */
    public val scale: Float get() = if (reduceMotion) 0f else 1f

    override fun equals(other: Any?): Boolean =
        other is MotionPreference && other.reduceMotion == reduceMotion

    override fun hashCode(): Int = reduceMotion.hashCode()

    override fun toString(): String = "MotionPreference(reduceMotion=$reduceMotion)"

    public companion object {
        /** Motion allowed. Used when no platform value has been resolved. */
        public val Default: MotionPreference = MotionPreference(reduceMotion = false)
    }
}

/**
 * The active motion preference. Defaults to [MotionPreference.Default] (motion
 * allowed); wrap content in [GlintProvider] to resolve and observe the real OS
 * setting.
 */
public val LocalMotionPreference: ProvidableCompositionLocal<MotionPreference> =
    staticCompositionLocalOf { MotionPreference.Default }

/** Resolves and *observes* the platform accessibility setting. */
@Composable
internal expect fun rememberPlatformMotionPreference(): MotionPreference

/**
 * Resolves the OS reduced-motion setting and provides it to every Glint effect
 * beneath it. Wrap your app content once:
 *
 * ```
 * GlintProvider {
 *     App()
 * }
 * ```
 *
 * Effects work without this — they simply cannot know about the setting, so they
 * will animate. Pass [motionPreference] explicitly to override, for apps that
 * ship their own in-app motion toggle.
 *
 * TODO(v0.2): auto-initialise on Android via an androidx.startup Initializer so
 *   wrapping becomes optional. Deliberately explicit for now: no hidden manifest
 *   entries in a library this young.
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
