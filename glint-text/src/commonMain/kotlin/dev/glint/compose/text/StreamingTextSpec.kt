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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * How new words appear in [StreamingText].
 *
 * @param fade how long one word takes to appear. Zero shows it at once.
 * @param stagger how long after the word before it a new word starts. When text arrives faster than
 *   that, words start closer together, so what you see is never more than 300 ms behind.
 */
@Immutable
public class StreamingTextSpec(
    public val fade: Duration = 500.milliseconds,
    public val stagger: Duration = 40.milliseconds,
) {
    init {
        require(!fade.isNegative() && fade.isFinite()) { "fade must be zero or more and finite, was $fade" }
        require(!stagger.isNegative() && stagger.isFinite()) {
            "stagger must be zero or more and finite, was $stagger"
        }
    }

    public fun copy(fade: Duration = this.fade, stagger: Duration = this.stagger): StreamingTextSpec =
        StreamingTextSpec(fade = fade, stagger = stagger)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StreamingTextSpec) return false
        return fade == other.fade && stagger == other.stagger
    }

    override fun hashCode(): Int = 31 * fade.hashCode() + stagger.hashCode()

    override fun toString(): String = "StreamingTextSpec(fade=$fade, stagger=$stagger)"
}
