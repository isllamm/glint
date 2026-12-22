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

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireNotNegative
import dev.glint.compose.core.requirePositive
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * The look of [Modifier.shake].
 *
 * @param distance how far the first swing goes to the side. Every swing after it is smaller.
 * @param cycles how often it swings to one side and back again.
 * @param duration time until it stands still.
 */
@Immutable
public class ShakeSpec(
    public val distance: Dp = 10.dp,
    public val cycles: Float = 4f,
    public val duration: Duration = 550.milliseconds,
) {
    init {
        @OptIn(InternalGlintApi::class)
        run {
            requireNotNegative(distance, "distance")
            requirePositive(cycles, "cycles")
            requireValidPeriod(duration, "duration")
        }
    }

    public fun copy(
        distance: Dp = this.distance,
        cycles: Float = this.cycles,
        duration: Duration = this.duration,
    ): ShakeSpec = ShakeSpec(distance, cycles, duration)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShakeSpec) return false
        return distance == other.distance && cycles == other.cycles && duration == other.duration
    }

    override fun hashCode(): Int {
        var result = distance.hashCode()
        result = 31 * result + cycles.hashCode()
        result = 31 * result + duration.hashCode()
        return result
    }

    override fun toString(): String = "ShakeSpec(distance=$distance, cycles=$cycles, duration=$duration)"
}
