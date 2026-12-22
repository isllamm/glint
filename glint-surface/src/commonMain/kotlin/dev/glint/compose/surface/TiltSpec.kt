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
package dev.glint.compose.surface

import androidx.compose.runtime.Immutable
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireFraction
import dev.glint.compose.core.requirePositive

/**
 * How far and how deep [Modifier.tilt] turns an element.
 *
 * @param maxAngle how many degrees the element turns when the finger is on its edge, up to 60. The
 *   touched side sinks away, like a card you push with a finger. With a negative angle it rises
 *   toward the viewer instead.
 * @param perspective how much larger the near side looks than the far side, from 0 (not at all, like
 *   a technical drawing) to 1 (strong, as if held close to the eye).
 * @param liftedScale the size while held. `1f` keeps the element as it is.
 */
@Immutable
public class TiltSpec(
    public val maxAngle: Float = 14f,
    public val perspective: Float = 0.6f,
    public val liftedScale: Float = 1.04f,
) {
    init {
        // Past 60 degrees almost nothing of the element is left to see.
        require(maxAngle in -60f..60f) { "maxAngle must be in -60f..60f, was $maxAngle" }
        @OptIn(InternalGlintApi::class)
        run {
            requireFraction(perspective, "perspective")
            requirePositive(liftedScale, "liftedScale")
        }
    }

    public fun copy(
        maxAngle: Float = this.maxAngle,
        perspective: Float = this.perspective,
        liftedScale: Float = this.liftedScale,
    ): TiltSpec = TiltSpec(maxAngle = maxAngle, perspective = perspective, liftedScale = liftedScale)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TiltSpec) return false
        return maxAngle == other.maxAngle &&
            perspective == other.perspective &&
            liftedScale == other.liftedScale
    }

    override fun hashCode(): Int {
        var result = maxAngle.hashCode()
        result = 31 * result + perspective.hashCode()
        result = 31 * result + liftedScale.hashCode()
        return result
    }

    override fun toString(): String = "TiltSpec(maxAngle=$maxAngle, perspective=$perspective, liftedScale=$liftedScale)"
}

/** Ready-made ways to tilt. */
public object TiltDefaults {
    /** Clearly 3D, and still calm enough for a payment card. */
    public val Spec: TiltSpec = TiltSpec()

    /** A hint of depth, for rows in a list and for large panels. */
    public val Subtle: TiltSpec = TiltSpec(maxAngle = 7f, perspective = 0.4f, liftedScale = 1.02f)

    /** Deep and lively, for something people like to play with, such as a collectible card. */
    public val Playful: TiltSpec = TiltSpec(maxAngle = 22f, perspective = 0.75f, liftedScale = 1.07f)
}
