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
import androidx.compose.ui.graphics.layer.GraphicsLayer

/**
 * Shows this layer [times] as large, by scaling up the finished picture of it. Whatever is in the layer
 * is still drawn in the small size. That is the point: a shader in there has fewer pixels to compute.
 */
internal expect fun GraphicsLayer.enlarge(times: Float)

/**
 * One compiled shader and its current uniform values. The whole platform difference of the
 * shader layer lives behind this class (DESIGN §4.4).
 *
 * Create it only when [ShaderSupport.Full] is reported: on older Android the class it wraps does
 * not exist.
 */
internal expect class RuntimeShaderProgram(
    source: ShaderSource,
) {
    fun set(name: String, x: Float)

    fun set(
        name: String,
        x: Float,
        y: Float,
    )

    fun set(
        name: String,
        x: Float,
        y: Float,
        z: Float,
    )

    fun set(
        name: String,
        x: Float,
        y: Float,
        z: Float,
        w: Float,
    )

    fun set(name: String, values: FloatArray)

    /** Makes [paint] draw with this shader and the uniforms set so far. */
    fun applyTo(paint: Paint)

    /** An effect that feeds the pixels of a layer into the shader input called [contentName]. */
    fun contentEffect(contentName: String): RenderEffect
}
