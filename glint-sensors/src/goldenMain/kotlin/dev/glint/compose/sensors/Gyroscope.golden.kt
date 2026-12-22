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

/** A computer has no gyroscope, so tests turn this one by hand. */
internal object HandHeldPhone {
    var hasGyroscope = true
    val listeners = mutableListOf<TurnListener>()

    fun turn(
        speedX: Float,
        speedY: Float,
        seconds: Float = 0.02f,
    ) = listeners.toList().forEach { it.onTurn(speedX, speedY, seconds) }
}

internal actual fun CompositionLocalConsumerModifierNode.listenToTurns(listener: TurnListener): TurnSubscription? {
    if (!HandHeldPhone.hasGyroscope) return null
    HandHeldPhone.listeners += listener
    return TurnSubscription { HandHeldPhone.listeners -= listener }
}
