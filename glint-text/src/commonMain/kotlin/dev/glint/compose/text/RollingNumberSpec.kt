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
package dev.glint.compose.text

import androidx.compose.runtime.Immutable
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireFraction
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * How [RollingNumber] moves.
 *
 * @param duration how long a digit takes to come to rest. It starts quickly and settles gently.
 * @param stagger how much later each higher digit starts than the changed digit after it.
 * @param edgeFade how softly digits come and go at the top and the bottom of the line. 0 is a hard
 *   cut, 1 uses all the space that a resting digit leaves free.
 */
@Immutable
public class RollingNumberSpec(
    public val duration: Duration = 800.milliseconds,
    public val stagger: Duration = 50.milliseconds,
    public val edgeFade: Float = 1f,
) {
    init {
        @OptIn(InternalGlintApi::class)
        run {
            requireValidPeriod(duration, "duration")
            requireFraction(edgeFade, "edgeFade")
        }
        require(!stagger.isNegative() && stagger.isFinite()) {
            "stagger must be zero or more and finite, was $stagger"
        }
    }

    public fun copy(
        duration: Duration = this.duration,
        stagger: Duration = this.stagger,
        edgeFade: Float = this.edgeFade,
    ): RollingNumberSpec = RollingNumberSpec(duration = duration, stagger = stagger, edgeFade = edgeFade)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RollingNumberSpec) return false
        return duration == other.duration && stagger == other.stagger && edgeFade == other.edgeFade
    }

    override fun hashCode(): Int = 31 * (31 * duration.hashCode() + stagger.hashCode()) + edgeFade.hashCode()

    override fun toString(): String = "RollingNumberSpec(duration=$duration, stagger=$stagger, edgeFade=$edgeFade)"
}
