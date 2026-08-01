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
        val observer =
            center.addObserverForName(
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
