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

import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.layer.GraphicsLayer
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import kotlin.concurrent.Volatile

internal actual fun platformShaderSupport(): ShaderSupport = ShaderSupport.Full

/**
 * With `scaleX`, Skia would draw the content again in the large size. A filter gets the finished
 * picture of the layer.
 */
internal actual fun GraphicsLayer.enlarge(times: Float) {
    renderEffect =
        ImageFilter
            .makeMatrixTransform(Matrix33.makeScale(times), SamplingMode.LINEAR, null)
            .asComposeRenderEffect()
}

internal actual class RuntimeShaderProgram actual constructor(
    source: ShaderSource,
) {
    private val builder = RuntimeShaderBuilder(CompiledShaders.get(source.sksl))
    private var lastShader: Shader? = null

    actual fun set(name: String, x: Float) = builder.uniform(name, x)

    actual fun set(
        name: String,
        x: Float,
        y: Float,
    ) = builder.uniform(name, x, y)

    actual fun set(
        name: String,
        x: Float,
        y: Float,
        z: Float,
    ) = builder.uniform(name, x, y, z)

    actual fun set(
        name: String,
        x: Float,
        y: Float,
        z: Float,
        w: Float,
    ) = builder.uniform(name, x, y, z, w)

    actual fun set(name: String, values: FloatArray) = builder.uniform(name, values)

    /**
     * A Skia shader cannot change after it is made, so every frame needs a new one. The previous
     * one is closed by hand: waiting for the garbage collector would let native memory pile up.
     * That is safe because Skia keeps its own reference for whatever it still has to draw.
     */
    actual fun applyTo(paint: Paint) {
        val shader = builder.makeShader()
        paint.shader = shader.asComposeShader()
        lastShader?.close()
        lastShader = shader
    }

    actual fun contentEffect(contentName: String): RenderEffect =
        ImageFilter.makeRuntimeShader(builder, contentName, null).asComposeRenderEffect()
}

/** Compiling a shader takes milliseconds, so each text is compiled once per process. */
private object CompiledShaders {
    // Replaced, never changed in place, so a second thread can at worst compile one shader twice.
    @Volatile
    private var compiled: Map<String, RuntimeEffect> = emptyMap()

    fun get(sksl: String): RuntimeEffect =
        compiled[sksl] ?: RuntimeEffect.makeForShader(sksl).also { compiled = compiled + (sksl to it) }
}
