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
package dev.glint.compose.sensors

import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.uikit.LocalUIView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreMotion.CMDeviceMotion
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIInterfaceOrientationLandscapeLeft
import platform.UIKit.UIInterfaceOrientationLandscapeRight
import platform.UIKit.UIInterfaceOrientationPortraitUpsideDown
import platform.UIKit.UIView

internal actual fun CompositionLocalConsumerModifierNode.listenToTurns(listener: TurnListener): TurnSubscription? {
    val turned = TurnedListener(currentValueOf(LocalUIView), listener)
    return if (PhoneMotion.add(turned)) TurnSubscription { PhoneMotion.remove(turned) } else null
}

/** The sensor is fixed to the phone, but the screen turns with the app. */
private class TurnedListener(
    private val view: UIView,
    private val listener: TurnListener,
) {
    fun onTurn(
        x: Float,
        y: Float,
        seconds: Float,
    ) = when (view.window?.windowScene?.interfaceOrientation) {
        UIInterfaceOrientationLandscapeRight -> listener.onTurn(-y, x, seconds)
        UIInterfaceOrientationPortraitUpsideDown -> listener.onTurn(-x, -y, seconds)
        UIInterfaceOrientationLandscapeLeft -> listener.onTurn(y, -x, seconds)
        else -> listener.onTurn(x, y, seconds)
    }
}

/** Apple asks for one motion manager per app, so every card on the screen shares this one. */
private object PhoneMotion {
    private val manager = CMMotionManager()
    private val listeners = mutableListOf<TurnedListener>()
    private var last = 0.0

    fun add(listener: TurnedListener): Boolean {
        if (!manager.deviceMotionAvailable) return false
        listeners += listener
        if (listeners.size == 1) start()
        return true
    }

    fun remove(listener: TurnedListener) {
        listeners -= listener
        if (listeners.isEmpty()) manager.stopDeviceMotionUpdates()
    }

    private fun start() {
        last = 0.0
        // 50 times a second. Faster drains the battery and nobody can see the difference.
        manager.deviceMotionUpdateInterval = 0.02
        manager.startDeviceMotionUpdatesToQueue(NSOperationQueue.mainQueue) { motion, _ -> motion?.let(::report) }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun report(motion: CMDeviceMotion) {
        val seconds = if (last == 0.0) 0f else (motion.timestamp - last).toFloat()
        last = motion.timestamp
        motion.rotationRate.useContents {
            // By index: a card that goes away while it hears this takes itself off the list.
            for (index in listeners.indices.reversed()) {
                listeners.getOrNull(index)?.onTurn(x.toFloat(), y.toFloat(), seconds)
            }
        }
    }
}
