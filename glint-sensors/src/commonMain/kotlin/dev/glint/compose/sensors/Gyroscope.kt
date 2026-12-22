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

/** Hears how fast the phone turns. Called on the main thread, about 50 times a second. */
internal fun interface TurnListener {
    /**
     * Speeds in radians per second around the axes of the screen as the person sees it: x points
     * right and y points up. Positive is counterclockwise when the axis points at you.
     */
    fun onTurn(
        speedX: Float,
        speedY: Float,
        seconds: Float,
    )
}

/** A running gyroscope. It costs battery until [stop] is called. */
internal fun interface TurnSubscription {
    fun stop()
}

/** Starts the gyroscope of this phone, or returns null when it has none. */
internal expect fun CompositionLocalConsumerModifierNode.listenToTurns(listener: TurnListener): TurnSubscription?
