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

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Android reads `ANIMATOR_DURATION_SCALE`, which is what the "Remove animations"
 * accessibility toggle and Developer Options both drive. A value of 0 means the
 * user wants no animation.
 *
 * Observed rather than read once, because the user can change it while the app is
 * in the foreground.
 */
@Composable
internal actual fun rememberPlatformMotionPreference(): MotionPreference {
    val context = LocalContext.current
    var preference by remember(context) { mutableStateOf(readMotionPreference(context)) }

    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    preference = readMotionPreference(context)
                }
            }
        runCatching {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                // notifyForDescendants =
                false,
                observer,
            )
        }
        onDispose { runCatching { resolver.unregisterContentObserver(observer) } }
    }

    return preference
}

/** Nothing to add: on Android, Compose follows the setting all the time. */
internal actual fun systemReducesMotion(): Boolean = false

private fun readMotionPreference(context: Context): MotionPreference {
    // getFloat can throw on some OEM builds; a missing setting means "animate".
    val scale =
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
    return MotionPreference(reduceMotion = scale == 0f)
}
