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

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.View
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalView

internal actual fun CompositionLocalConsumerModifierNode.listenToTurns(listener: TurnListener): TurnSubscription? {
    val view = currentValueOf(LocalView)
    val sensors = view.context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val gyroscope = sensors?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) ?: return null
    val events = GyroscopeEvents(view, listener)
    // GAME is 50 times a second. Faster drains the battery and nobody can see the difference.
    val runs = sensors.registerListener(events, gyroscope, SensorManager.SENSOR_DELAY_GAME)
    return if (runs) TurnSubscription { sensors.unregisterListener(events) } else null
}

private class GyroscopeEvents(
    private val view: View,
    private val listener: TurnListener,
) : SensorEventListener {
    private var last = 0L

    override fun onSensorChanged(event: SensorEvent) {
        val seconds = if (last == 0L) 0f else (event.timestamp - last) / NanosPerSecond
        last = event.timestamp
        val x = event.values[0]
        val y = event.values[1]
        // The sensor is fixed to the phone, but the screen turns with the app.
        when (view.display?.rotation) {
            Surface.ROTATION_90 -> listener.onTurn(-y, x, seconds)
            Surface.ROTATION_180 -> listener.onTurn(-x, -y, seconds)
            Surface.ROTATION_270 -> listener.onTurn(y, -x, seconds)
            else -> listener.onTurn(x, y, seconds)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        const val NanosPerSecond = 1e9f
    }
}
