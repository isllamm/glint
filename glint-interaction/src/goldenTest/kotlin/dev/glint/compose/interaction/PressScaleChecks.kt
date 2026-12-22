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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.glint.checks.checkOneShotEffect
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test

@OptIn(ExperimentalGlintApi::class)
class PressScaleChecks {
    @Test
    fun keepsEveryPromiseOfAnEffect() =
        checkOneShotEffect(bleed = 1.dp, within = 2f, start = { tap(50f, 30f) }) {
            val interactions = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .size(100.dp, 60.dp)
                    .pressScale(interactions, pressedScale = 0.8f)
                    .clickable(interactions, indication = null) { }
                    .background(Color.Red),
            )
        }
}
