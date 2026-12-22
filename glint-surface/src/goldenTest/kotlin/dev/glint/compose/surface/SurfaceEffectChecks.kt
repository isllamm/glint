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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.glint.checks.checkLoopingEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test

@OptIn(ExperimentalGlintApi::class)
class SurfaceEffectChecks {
    @Test
    fun glowBorder() =
        checkLoopingEffect(bleed = 20.dp, usesShaders = true) { enabled ->
            Box(Modifier.size(140.dp, 60.dp).glowBorder(RoundedCornerShape(20.dp), enabled = enabled))
        }

    @Test
    fun glowBorderOnAFreeFormShape() =
        checkLoopingEffect(bleed = 20.dp) { enabled ->
            Box(
                Modifier
                    .size(140.dp, 60.dp)
                    .glowBorder(CutCornerShape(12.dp), enabled = enabled)
                    .background(Color.DarkGray, CutCornerShape(12.dp)),
            )
        }
}
