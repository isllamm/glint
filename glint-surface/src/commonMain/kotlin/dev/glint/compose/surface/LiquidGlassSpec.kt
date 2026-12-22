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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireFraction
import dev.glint.compose.core.requireNotNegative
import dev.glint.compose.core.requirePositive

/**
 * The look of [Modifier.liquidGlass].
 *
 * @param blur how soft the picture behind the glass gets. 0 is a clear lens. Text on the glass is
 *   easier to read with more.
 * @param rim how wide the curved edge is. Inside of it the glass is flat and bends nothing.
 * @param bend how far the edge pulls the picture inwards. 0 is a flat pane.
 * @param fringe how much the edge splits light into its colors, from 0 to 1.
 * @param zoom how much larger the picture behind the glass looks. 1 is its real size.
 * @param shine brightness of the light on the edge, from 0 to 1.
 * @param tint a color over the picture. Its opacity says how much. Pick one that the text on the glass
 *   can be read on.
 */
@Immutable
public class LiquidGlassSpec(
    public val blur: Dp = 3.dp,
    public val rim: Dp = 18.dp,
    public val bend: Dp = 26.dp,
    public val fringe: Float = 0.2f,
    public val zoom: Float = 1f,
    public val shine: Float = 0.8f,
    public val tint: Color = Color.White.copy(alpha = 0.10f),
) {
    init {
        @OptIn(InternalGlintApi::class)
        run {
            requireNotNegative(blur, "blur")
            requireNotNegative(rim, "rim")
            requireNotNegative(bend, "bend")
            requireFraction(fringe, "fringe")
            requirePositive(zoom, "zoom")
            requireFraction(shine, "shine")
        }
        require(tint.isSpecified) { "tint must be a color, was Unspecified. Color.Transparent means no tint" }
    }

    public fun copy(
        blur: Dp = this.blur,
        rim: Dp = this.rim,
        bend: Dp = this.bend,
        fringe: Float = this.fringe,
        zoom: Float = this.zoom,
        shine: Float = this.shine,
        tint: Color = this.tint,
    ): LiquidGlassSpec =
        LiquidGlassSpec(
            blur = blur,
            rim = rim,
            bend = bend,
            fringe = fringe,
            zoom = zoom,
            shine = shine,
            tint = tint,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LiquidGlassSpec) return false
        return blur == other.blur &&
            rim == other.rim &&
            bend == other.bend &&
            fringe == other.fringe &&
            zoom == other.zoom &&
            shine == other.shine &&
            tint == other.tint
    }

    override fun hashCode(): Int {
        var result = blur.hashCode()
        result = 31 * result + rim.hashCode()
        result = 31 * result + bend.hashCode()
        result = 31 * result + fringe.hashCode()
        result = 31 * result + zoom.hashCode()
        result = 31 * result + shine.hashCode()
        result = 31 * result + tint.hashCode()
        return result
    }

    override fun toString(): String =
        "LiquidGlassSpec(blur=$blur, rim=$rim, bend=$bend, fringe=$fringe, zoom=$zoom, shine=$shine, tint=$tint)"
}

/** Ready-made glass. */
public object LiquidGlassDefaults {
    /** Clear, for buttons and bars over photos. */
    public val Spec: LiquidGlassSpec = LiquidGlassSpec()

    /** Milky, for a card with text on it. */
    public val Frosted: LiquidGlassSpec =
        LiquidGlassSpec(blur = 16.dp, bend = 20.dp, fringe = 0.08f, tint = Color.White.copy(alpha = 0.28f))

    /** Dark, for white text over anything. */
    public val Smoked: LiquidGlassSpec =
        LiquidGlassSpec(blur = 12.dp, bend = 20.dp, fringe = 0.08f, tint = Color(0xFF0B0D14).copy(alpha = 0.42f))

    /** A drop that enlarges what is under it. */
    public val Lens: LiquidGlassSpec =
        LiquidGlassSpec(
            blur = 0.dp,
            rim = 26.dp,
            bend = 44.dp,
            fringe = 0.22f,
            zoom = 1.35f,
            tint = Color.White.copy(alpha = 0.02f),
        )
}
