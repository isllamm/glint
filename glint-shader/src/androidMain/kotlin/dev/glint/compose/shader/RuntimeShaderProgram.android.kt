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

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer

internal actual fun platformShaderSupport(): ShaderSupport =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ShaderSupport.Full
    } else {
        ShaderSupport.Unsupported("shaders need Android 13 (API 33), this is API ${Build.VERSION.SDK_INT}")
    }

/** Android keeps an offscreen layer as a picture in its own size, and that is what it scales. */
internal actual fun GraphicsLayer.enlarge(times: Float) {
    compositingStrategy = CompositingStrategy.Offscreen
    pivotOffset = Offset.Zero
    scaleX = times
    scaleY = times
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal actual class RuntimeShaderProgram actual constructor(
    source: ShaderSource,
) {
    // Mutable and reused: changing a uniform allocates nothing, unlike on Skia.
    private val shader = RuntimeShader(source.agsl)

    actual fun set(name: String, x: Float) = shader.setFloatUniform(name, x)

    actual fun set(
        name: String,
        x: Float,
        y: Float,
    ) = shader.setFloatUniform(name, x, y)

    actual fun set(
        name: String,
        x: Float,
        y: Float,
        z: Float,
    ) = shader.setFloatUniform(name, x, y, z)

    actual fun set(
        name: String,
        x: Float,
        y: Float,
        z: Float,
        w: Float,
    ) = shader.setFloatUniform(name, x, y, z, w)

    actual fun set(name: String, values: FloatArray) = shader.setFloatUniform(name, values)

    actual fun applyTo(paint: Paint) {
        paint.shader = shader
    }

    actual fun contentEffect(contentName: String): RenderEffect =
        android.graphics.RenderEffect
            .createRuntimeShaderEffect(shader, contentName)
            .asComposeRenderEffect()
}
