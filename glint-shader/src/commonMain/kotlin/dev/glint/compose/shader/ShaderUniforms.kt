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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import dev.glint.compose.core.ExperimentalGlintApi

/**
 * Sets the inputs of a shader. Runs in the draw phase, so reading state here redraws the effect
 * without recomposing anything.
 *
 * Setting a name the shader does not declare throws, on both platforms.
 */
@ExperimentalGlintApi
public class ShaderUniforms internal constructor(
    private val program: RuntimeShaderProgram,
    private val names: Set<String>,
) {
    /** For `uniform float`. */
    public operator fun set(name: String, value: Float): Unit = program.set(check(name), value)

    /** For `uniform float2`. */
    public operator fun set(name: String, value: Offset): Unit = program.set(check(name), value.x, value.y)

    /** For `uniform float2`. */
    public operator fun set(name: String, value: Size): Unit = program.set(check(name), value.width, value.height)

    /** For `uniform float4`: red, green, blue and alpha in `0..1`, not premultiplied. */
    public operator fun set(name: String, value: Color): Unit =
        program.set(check(name), value.red, value.green, value.blue, value.alpha)

    /** For arrays such as `uniform float2 points[4]`, all numbers in one row. */
    public operator fun set(name: String, values: FloatArray): Unit = program.set(check(name), values)

    /** For `uniform float2`. */
    public fun set(
        name: String,
        x: Float,
        y: Float,
    ): Unit = program.set(check(name), x, y)

    /** For `uniform float3`. */
    public fun set(
        name: String,
        x: Float,
        y: Float,
        z: Float,
    ): Unit = program.set(check(name), x, y, z)

    /** For `uniform float4`. */
    public fun set(
        name: String,
        x: Float,
        y: Float,
        z: Float,
        w: Float,
    ): Unit = program.set(check(name), x, y, z, w)

    internal fun declares(name: String): Boolean = name in names

    private fun check(name: String): String {
        require(name in names) { "name must be a uniform the shader declares, was \"$name\". Declared: $names" }
        return name
    }
}
