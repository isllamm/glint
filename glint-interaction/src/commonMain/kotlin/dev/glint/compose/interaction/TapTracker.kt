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
package dev.glint.compose.interaction

import kotlin.math.hypot

/**
 * Decides which touches were taps, by watching only.
 *
 * A finger that moves, is used by something else (a scroll, a drag) or stays down for long is out.
 * Fingers are independent, so two thumbs can drum on the same element.
 */
internal class TapTracker {
    private val ids = LongArray(MaxFingers)
    private val x = FloatArray(MaxFingers)
    private val y = FloatArray(MaxFingers)
    private val since = LongArray(MaxFingers)
    private var count = 0

    fun down(
        id: Long,
        x: Float,
        y: Float,
        time: Long,
    ) {
        forget(id)
        if (count == MaxFingers) return
        ids[count] = id
        this.x[count] = x
        this.y[count] = y
        since[count] = time
        count++
    }

    /** @param isUsed something else reacted to the movement, so the finger is scrolling or dragging. */
    fun move(
        id: Long,
        x: Float,
        y: Float,
        isUsed: Boolean,
        slop: Float,
    ) {
        val i = ids.indexOf(id).takeIf { it in 0 until count } ?: return
        if (isUsed || hypot(x - this.x[i], y - this.y[i]) > slop) forget(id)
    }

    /** True when the finger that just left had only tapped. */
    fun up(
        id: Long,
        time: Long,
        longPress: Long,
    ): Boolean {
        val i = ids.indexOf(id).takeIf { it in 0 until count } ?: return false
        val isTap = time - since[i] < longPress
        forget(id)
        return isTap
    }

    fun forgetAll() {
        count = 0
    }

    private fun forget(id: Long) {
        val i = ids.indexOf(id)
        if (i < 0 || i >= count) return
        count--
        ids[i] = ids[count]
        x[i] = x[count]
        y[i] = y[count]
        since[i] = since[count]
    }

    private companion object {
        const val MaxFingers = 10
    }
}
