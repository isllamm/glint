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

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import dev.glint.compose.core.ExperimentalGlintApi
import kotlin.test.Test
import kotlin.test.assertFailsWith

@OptIn(ExperimentalGlintApi::class)
class PressScaleInputChecksTest {
    private val source = MutableInteractionSource()

    @Test
    fun rejectsScalesThatCannotBeDrawn() {
        for (scale in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertFailsWith<IllegalArgumentException>("accepted $scale") { Modifier.pressScale(source, scale) }
        }
    }

    @Test
    fun acceptsGrowingAsWellAsShrinking() {
        Modifier.pressScale(source, 0.9f).pressScale(source, 1.1f)
    }
}
