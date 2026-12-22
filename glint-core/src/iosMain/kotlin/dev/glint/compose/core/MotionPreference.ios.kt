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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIAccessibilityReduceMotionStatusDidChangeNotification

@Composable
internal actual fun rememberPlatformMotionPreference(): MotionPreference =
    MotionPreference(reduceMotion = systemReducesMotion())

internal actual fun systemReducesMotion(): Boolean = ReduceMotionSetting.enabled

/**
 * Settings > Accessibility > Motion > Reduce Motion.
 *
 * It must be observed, not read once: people switch it on in the middle of a session, precisely
 * when an animation bothers them. There is one for the whole app and it lives as long as the app,
 * so there is nothing to unregister.
 */
private object ReduceMotionSetting {
    var enabled by mutableStateOf(UIAccessibilityIsReduceMotionEnabled())
        private set

    init {
        NSNotificationCenter.defaultCenter.addObserverForName(
            name = UIAccessibilityReduceMotionStatusDidChangeNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
        ) { _ -> enabled = UIAccessibilityIsReduceMotionEnabled() }
    }
}
