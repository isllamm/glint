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

import androidx.compose.runtime.Immutable
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * How a card answers when the phone turns.
 *
 * @property range how far the phone has to turn for a full tilt, in degrees from 5 to 90. Smaller
 *   feels livelier.
 * @property recenter how long the phone has to be held still until that way of holding it counts as
 *   level. Everybody holds a phone differently, so this must not be endless.
 */
@Immutable
public class PhoneTiltSpec(
    public val range: Float = 25f,
    public val recenter: Duration = 6.seconds,
) {
    init {
        require(range in 5f..90f) { "range must be in 5f..90f, was $range" }
        @OptIn(InternalGlintApi::class)
        requireValidPeriod(recenter, "recenter")
    }

    public fun copy(range: Float = this.range, recenter: Duration = this.recenter): PhoneTiltSpec =
        PhoneTiltSpec(range, recenter)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PhoneTiltSpec) return false
        return range == other.range && recenter == other.recenter
    }

    override fun hashCode(): Int = 31 * range.hashCode() + recenter.hashCode()

    override fun toString(): String = "PhoneTiltSpec(range=$range, recenter=$recenter)"
}

/** Shared instances, so a call that passes nothing never builds a new spec. */
public object PhoneTiltDefaults {
    public val Spec: PhoneTiltSpec = PhoneTiltSpec()
}
