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
package dev.glint.compose.shader

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import dev.glint.compose.core.ExperimentalGlintApi

/**
 * Whether this device can run shaders.
 *
 * iOS always can. Android can from version 13 (API 33). Below that, every Glint effect draws a
 * fallback that was designed for it, so nothing is ever missing or half-drawn.
 */
@ExperimentalGlintApi
public sealed interface ShaderSupport {
    /** Shaders run. */
    public data object Full : ShaderSupport

    /** Shaders do not run here, so effects draw their fallback. */
    public class Unsupported(
        public val reason: String,
    ) : ShaderSupport {
        override fun equals(other: Any?): Boolean = other is Unsupported && other.reason == reason

        override fun hashCode(): Int = reason.hashCode()

        override fun toString(): String = "Unsupported(reason=$reason)"
    }
}

/**
 * What every shader effect below this point believes about the device.
 *
 * Provide [ShaderSupport.Unsupported] to see how your screen looks on Android 12 without owning
 * such a phone.
 */
@ExperimentalGlintApi
public val LocalShaderSupport: ProvidableCompositionLocal<ShaderSupport> =
    compositionLocalOf { platformShaderSupport() }

internal expect fun platformShaderSupport(): ShaderSupport
