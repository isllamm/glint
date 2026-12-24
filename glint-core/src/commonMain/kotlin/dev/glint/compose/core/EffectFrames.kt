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

import androidx.compose.runtime.mutableIntStateOf

/**
 * Tells others that an effect went on by one frame.
 *
 * Effects keep their values in plain fields, so Compose tells nobody when one of them is drawn again. Glass in
 * a menu or a dialog has to know, because it shows the page behind it from another window.
 */
@InternalGlintApi
public object EffectFrames {
    private val count = mutableIntStateOf(0)
    private var last = 0

    /** How many want to know. Each of them hears of it as a change of a state, and nobody pays while there are none. */
    public var watchers: Int = 0

    /** [AnimatedEffectNode] calls this after each of its frames. Only a loop of your own needs it. */
    public fun tell() {
        if (watchers > 0) count.intValue = ++last
    }
}
