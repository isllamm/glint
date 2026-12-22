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

import androidx.compose.runtime.Immutable
import dev.glint.compose.core.ExperimentalGlintApi

/**
 * The text of a shader. Write it once and it runs on iOS and on Android 13 or newer.
 *
 * iOS reads SkSL and Android reads AGSL. They are close enough that one text normally works on
 * both, so [agsl] is only for the rare shader that needs a different version on Android.
 *
 * Keep one instance in a top-level `val`. Building it again on every recomposition makes the
 * effect start over.
 *
 * ```
 * val Stripes = ShaderSource(
 *     """
 *     uniform float2 size;
 *     uniform float phase;
 *     half4 main(float2 xy) {
 *         float v = 0.5 + 0.5 * sin((xy.x / size.x * 10.0 + phase) * 6.2832);
 *         return half4(v, v, v, 1.0);
 *     }
 *     """,
 * )
 * ```
 */
@Immutable
@ExperimentalGlintApi
public class ShaderSource(
    public val sksl: String,
    public val agsl: String = sksl,
) {
    init {
        require(sksl.isNotBlank()) { "sksl must contain a shader, was blank" }
        require(agsl.isNotBlank()) { "agsl must contain a shader, was blank" }
    }

    /**
     * Every `uniform` this shader declares. Android throws when an unknown one is set and iOS
     * stays silent, so Glint checks the name itself and behaves the same on both.
     */
    internal val uniformNames: Set<String> =
        UniformPattern.findAll(sksl).mapTo(HashSet()) { it.groupValues[1] }

    override fun equals(other: Any?): Boolean =
        this === other || (other is ShaderSource && sksl == other.sksl && agsl == other.agsl)

    override fun hashCode(): Int = 31 * sksl.hashCode() + agsl.hashCode()

    override fun toString(): String = "ShaderSource(${sksl.length} chars, uniforms=$uniformNames)"

    private companion object {
        val UniformPattern = Regex("""\buniform\s+\w+\s+(\w+)""")
    }
}
