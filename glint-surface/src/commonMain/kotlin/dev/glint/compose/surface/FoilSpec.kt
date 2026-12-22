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

/** What is pressed into the foil of [Modifier.foil]. */
public enum class FoilPattern {
    /** Wide bands in the colors of the rainbow, brushed across the card. */
    Rainbow,

    /** Thousands of tiny flakes that each catch the light at their own angle. */
    Glitter,

    /** Flat facets like cut crystal, each with one color of its own. */
    Prism,
}

/**
 * The look of [Modifier.foil].
 *
 * @param pattern what is pressed into the foil.
 * @param intensity how much of the foil shows, from 0 (only the picture below) to 1.
 * @param scale size of the pattern. 2 makes flakes, bands and facets twice as large.
 * @param glare strength of the soft white spot that follows the light, from 0 (none) to 1.
 */
@Immutable
public class FoilSpec(
    public val pattern: FoilPattern = FoilPattern.Rainbow,
    public val intensity: Float = 0.8f,
    public val scale: Float = 1f,
    public val glare: Float = 0.6f,
) {
    init {
        @OptIn(InternalGlintApi::class)
        run {
            requireFraction(intensity, "intensity")
            requirePositive(scale, "scale")
            requireFraction(glare, "glare")
        }
    }

    public fun copy(
        pattern: FoilPattern = this.pattern,
        intensity: Float = this.intensity,
        scale: Float = this.scale,
        glare: Float = this.glare,
    ): FoilSpec = FoilSpec(pattern = pattern, intensity = intensity, scale = scale, glare = glare)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is FoilSpec) return false
        return pattern == other.pattern &&
            intensity == other.intensity &&
            scale == other.scale &&
            glare == other.glare
    }

    override fun hashCode(): Int {
        var result = pattern.hashCode()
        result = 31 * result + intensity.hashCode()
        result = 31 * result + scale.hashCode()
        result = 31 * result + glare.hashCode()
        return result
    }

    override fun toString(): String = "FoilSpec(pattern=$pattern, intensity=$intensity, scale=$scale, glare=$glare)"
}

/** Ready-made foils, one for each [FoilPattern]. */
public object FoilDefaults {
    /** Rainbow bands: what most people picture when they hear "holographic card". */
    public val Spec: FoilSpec = FoilSpec()

    /** Fine sparkle, for the rare one in the pack. */
    public val Glitter: FoilSpec = FoilSpec(pattern = FoilPattern.Glitter)

    /** Large facets, for a card with a calm picture. */
    public val Prism: FoilSpec = FoilSpec(pattern = FoilPattern.Prism, intensity = 0.7f)
}
