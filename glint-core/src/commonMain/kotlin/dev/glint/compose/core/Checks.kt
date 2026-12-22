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

import androidx.compose.ui.unit.Dp
import kotlin.time.Duration

// Input checks shared by every effect. Each message starts with the parameter name and ends
// with the bad value, so the stack trace alone is enough to fix the call.

/** Rejects a [Duration] no animation can loop over: zero, negative or infinite. */
@InternalGlintApi
public fun requireValidPeriod(period: Duration, name: String = "period") {
    require(period.isPositive() && period.isFinite()) { "$name must be positive and finite, was $period" }
}

/** Rejects NaN and infinity, which would silently make an effect disappear. */
@InternalGlintApi
public fun requireFinite(value: Float, name: String) {
    require(value.isFinite()) { "$name must be finite, was $value" }
}

@InternalGlintApi
public fun requirePositive(value: Float, name: String) {
    require(value.isFinite() && value > 0f) { "$name must be positive and finite, was $value" }
}

@InternalGlintApi
public fun requireFraction(value: Float, name: String) {
    require(value in 0f..1f) { "$name must be in 0f..1f, was $value" }
}

/** Rejects a [Dp] that is negative, unspecified or infinite. Zero is allowed. */
@InternalGlintApi
public fun requireNotNegative(value: Dp, name: String) {
    require(value.value.isFinite() && value.value >= 0f) { "$name must be zero or more, was $value" }
}

@InternalGlintApi
public fun requireAtLeast(
    count: Int,
    min: Int,
    name: String,
) {
    require(count >= min) { "$name needs at least $min entries, had $count" }
}
