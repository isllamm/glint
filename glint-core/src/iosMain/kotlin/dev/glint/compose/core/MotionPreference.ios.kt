package dev.glint.compose.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIAccessibilityReduceMotionStatusDidChangeNotification

/**
 * iOS exposes Settings > Accessibility > Motion > Reduce Motion directly.
 *
 * DESIGN §6.3: this **must** be observed, not read once — reading at first
 * composition and caching is a real bug, because users toggle it mid-session
 * precisely when an animation bothers them.
 */
@Composable
internal actual fun rememberPlatformMotionPreference(): MotionPreference {
    var preference by remember {
        mutableStateOf(MotionPreference(UIAccessibilityIsReduceMotionEnabled()))
    }

    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        val observer = center.addObserverForName(
            name = UIAccessibilityReduceMotionStatusDidChangeNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
        ) { _ ->
            preference = MotionPreference(UIAccessibilityIsReduceMotionEnabled())
        }
        onDispose { center.removeObserver(observer) }
    }

    return preference
}
