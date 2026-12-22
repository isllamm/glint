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

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** How the dust of one element moves. Shared by the shader and by the dots of older Android. */
internal class DustPlan {
    private var size = Size.Zero
    private var spec: DisintegrateSpec? = null
    private var density = 0f
    private var mirrored = false

    /** Counts up with every change, for things that are built from this plan. */
    var version = 0
        private set

    /** Size of a grain and distance of the drift, in pixels. */
    var grain = 1f
        private set
    var spread = 1f
        private set

    /** How far a slow swirl may push a grain off its path, in pixels. */
    var turn = 0f
        private set

    /** The direction of the wind, one long. Down is positive. */
    var windX = 0f
        private set
    var windY = 0f
        private set

    /** How far the element stretches along the wind, in pixels. */
    var reach = 1f
        private set

    /** Which part of the time one grain flies, and which part the front needs to cross the element. */
    var life = 1f
        private set
    var stagger = 0f
        private set

    /** Moves the random pattern. Small, because shaders are bad at large numbers. */
    var offset = 0f
        private set

    /** Four numbers for each layer: its drift in x and y, how much later its grains started, its delay. */
    val layers = FloatArray(LayerCount * 4)

    fun update(
        newSize: Size,
        newSpec: DisintegrateSpec,
        scope: Density,
        mirrored: Boolean,
    ) {
        val same = newSize == size && newSpec == spec && scope.density == density && mirrored == this.mirrored
        if (same) return
        size = newSize
        spec = newSpec
        density = scope.density
        this.mirrored = mirrored
        version++
        // Below this a grain is smaller than its soft edge and would only flicker.
        grain = max(newSpec.particleSize.value * density, 1.5f)
        spread = newSpec.spread.value * density
        turn = 0.15f * spread

        val angle = newSpec.windAngle / 180f * PI.toFloat()
        windX = cos(angle) * if (mirrored) -1f else 1f
        windY = -sin(angle)
        reach = max(abs(windX) * size.width + abs(windY) * size.height, 1f)
        // The front takes its time on a large element. On a small one everything leaves almost together.
        val ratio = min(1.15f, 0.45f * reach / spread)
        life = (1f - Lateness) / (1f + ratio)
        stagger = life * ratio

        val random = Random(newSpec.seed)
        offset = random.nextFloat() * 40f
        for (i in 0 until LayerCount) {
            // Spread evenly from near to far, or two layers could move like one. Together with the swirl
            // the farthest grain has faded out before it reaches the end of the spread.
            val far = spread * (0.34f + 0.46f * (i + random.nextFloat()) / LayerCount)
            val aside = (random.nextFloat() - 0.5f) * 1.35f
            val ahead = sqrt(1f - aside * aside)
            layers[i * 4] = far * (windX * ahead - windY * aside)
            layers[i * 4 + 1] = far * (windY * ahead + windX * aside)
            layers[i * 4 + 2] = 0.82f * ratio * far * ahead / reach
            layers[i * 4 + 3] = Lateness / life * random.nextFloat()
        }
    }

    companion object {
        const val LayerCount = 14

        /** The last grains to start wait this long, so that a spot never leaves all at once. */
        const val Lateness = 0.12f
    }
}

/** How much of its way a grain has gone at this age. It lifts off slowly and is then carried along. */
internal fun driftAt(age: Float): Float = age * (0.3f + 0.7f * age)
