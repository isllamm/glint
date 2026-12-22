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
package dev.glint.previews

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderSupport
import org.jetbrains.skia.ColorType
import java.awt.EventQueue
import java.io.File
import kotlin.math.roundToInt

/** One finger event, [at] seconds after the recording starts, at a position in dp. */
class Touch(
    val at: Float,
    val type: PointerEventType,
    val x: Float,
    val y: Float,
)

fun tap(at: Float, x: Float, y: Float, hold: Float = 0.12f): List<Touch> =
    listOf(Touch(at, PointerEventType.Press, x, y), Touch(at + hold, PointerEventType.Release, x, y))

/** A finger that moves through [points], reaching the last one after [seconds]. */
fun drag(at: Float, seconds: Float, vararg points: Pair<Float, Float>): List<Touch> {
    val steps = (seconds * 50).roundToInt().coerceAtLeast(2)
    val moves =
        (0..steps).map { step ->
            val along = step / steps.toFloat() * (points.size - 1)
            val index = along.toInt().coerceAtMost(points.size - 2)
            val part = along - index
            val eased = part * part * (3 - 2 * part)
            val (x0, y0) = points[index]
            val (x1, y1) = points[index + 1]
            val type = if (step == 0) PointerEventType.Press else PointerEventType.Move
            Touch(at + seconds * step / steps, type, x0 + (x1 - x0) * eased, y0 + (y1 - y0) * eased)
        }
    return moves + Touch(at + seconds + 0.02f, PointerEventType.Release, points.last().first, points.last().second)
}

/**
 * @param seconds length of the recording. For a seamless loop, use the period of the effect.
 * @param gifWidth final width in pixels.
 * @param still keep only the last frame, as a sharp PNG.
 * @param video also keep an MP4, for places that take a video instead of a GIF.
 * @param kept true for a picture that belongs to the docs. Anything else only goes to the build folder.
 */
class Scene(
    val name: String,
    val width: Int,
    val height: Int,
    val seconds: Float,
    val fps: Int = 25,
    val gifWidth: Int = width,
    val scale: Float = 2f,
    val touches: List<Touch> = emptyList(),
    val shaders: Boolean = true,
    val rtl: Boolean = false,
    val still: Boolean = false,
    val video: Boolean = false,
    val kept: Boolean = shaders,
    val content: @Composable () -> Unit,
)

@OptIn(ExperimentalGlintApi::class, ExperimentalComposeUiApi::class)
class Studio(
    private val outDir: File,
    private val workDir: File,
) {
    fun record(scene: Scene): String {
        val started = System.nanoTime()
        val width = (scene.width * scene.scale).roundToInt() / 2 * 2
        val height = (scene.height * scene.scale).roundToInt() / 2 * 2
        var finger by mutableStateOf<Offset?>(null)
        val support = if (scene.shaders) ShaderSupport.Full else ShaderSupport.Unsupported("preview")
        val ui =
            onUiThread {
                ImageComposeScene(
                    width = width,
                    height = height,
                    density = Density(scene.scale),
                    layoutDirection = if (scene.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    CompositionLocalProvider(LocalShaderSupport provides support, LocalOrigin provides scene.seconds) {
                        Box(Modifier.fillMaxSize()) {
                            scene.content()
                            Finger { finger }
                        }
                    }
                }
            }

        // Everything runs on a clock we move by hand, so two recordings are always identical.
        // Start one full length in, so a looping effect is already running in the first frame.
        val touches = ArrayDeque(scene.touches.sortedBy { it.at })
        val origin = scene.seconds
        var redFirst = false
        for (warmUp in 5 downTo 1) {
            val image = onUiThread { ui.render(((origin - warmUp / scene.fps.toFloat()) * 1e9).toLong()) }
            // Ask the picture itself. `ColorType.N32` claims blue first, also where that is wrong.
            redFirst = image.imageInfo.colorType == ColorType.RGBA_8888
            image.close()
        }

        workDir.mkdirs()
        val master = File(workDir, "${scene.name}.mkv")
        val encoder =
            ffmpeg(
                "-f", "rawvideo", "-pix_fmt", if (redFirst) "rgba" else "bgra",
                "-s", "${width}x$height", "-r", "${scene.fps}", "-i", "-",
                "-c:v", "ffv1", "-pix_fmt", "bgr0", master.path,
            )
        val frames = (scene.seconds * scene.fps).roundToInt()
        encoder.outputStream.buffered(1 shl 20).use { pipe ->
            for (frame in 0 until frames) {
                val now = frame / scene.fps.toFloat()
                while (touches.isNotEmpty() && touches.first().at <= now) {
                    val touch = touches.removeFirst()
                    val at = Offset(touch.x * scene.scale, touch.y * scene.scale)
                    onUiThread {
                        finger = if (touch.type == PointerEventType.Release) null else at
                        ui.sendPointerEvent(
                            eventType = touch.type,
                            position = at,
                            timeMillis = ((origin + touch.at) * 1000).toLong(),
                            type = PointerType.Touch,
                        )
                    }
                }
                val image =
                    onUiThread {
                        Snapshot.sendApplyNotifications()
                        ui.render(((origin + now) * 1e9).toLong())
                    }
                pipe.write(checkNotNull(image.peekPixels()) { "no pixels" }.buffer.bytes)
                image.close()
            }
        }
        check(encoder.waitFor() == 0) { "ffmpeg failed on ${scene.name}" }
        onUiThread { ui.close() }

        val target = if (scene.kept) outDir else workDir
        target.mkdirs()
        val picture = File(target, "${scene.name}.${if (scene.still) "png" else "gif"}")
        if (scene.still) {
            run("-sseof", "-${1.5f / scene.fps}", "-i", master.path, "-vf", "scale=${scene.gifWidth}:-1:flags=lanczos", "-update", "1", picture.path)
        } else {
            // A GIF has 256 colors, the others are mixed from dots. Two ways to place those dots look
            // the same, but one of them can be a third smaller. Which one depends on the picture.
            val other = File(workDir, "${scene.name}-other.gif")
            encode(master, scene.gifWidth, dots = "sierra2_4a", picture)
            encode(master, scene.gifWidth, dots = "bayer:bayer_scale=3", other)
            if (other.length() < picture.length()) other.copyTo(picture, overwrite = true)
            other.delete()
        }
        if (scene.video) {
            val video = File(target, "${scene.name}.mp4")
            run("-i", master.path, "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "17", "-movflags", "+faststart", video.path)
        }
        val seconds = (System.nanoTime() - started) / 1e9
        return "%-18s %4d frames  %5d KB  %5.1f s".format(scene.name, frames, picture.length() / 1024, seconds)
    }

    private fun encode(master: File, width: Int, dots: String, gif: File) {
        val palette = "palettegen=max_colors=256:stats_mode=full"
        val filter = "scale=$width:-1:flags=lanczos,split[a][b];[a]$palette[p];[b][p]paletteuse=dither=$dots:diff_mode=rectangle"
        run("-i", master.path, "-vf", filter, gif.path)
    }

    private fun run(vararg args: String) = check(ffmpeg(*args).waitFor() == 0) { "ffmpeg failed: ${args.joinToString(" ")}" }

    private fun ffmpeg(vararg args: String): Process =
        ProcessBuilder(listOf("ffmpeg", "-v", "error", "-y") + args)
            .redirectError(ProcessBuilder.Redirect.INHERIT)
            .start()
}

/**
 * The UI thread also passes on what changed. Drawing on another one would let a change arrive in the
 * middle of a frame, and two recordings could differ.
 */
private fun <T> onUiThread(block: () -> T): T {
    var result: Result<T>? = null
    EventQueue.invokeAndWait { result = runCatching(block) }
    return checkNotNull(result).getOrThrow()
}

/** Shows where the finger is, the way a phone does with "show touches" turned on. */
@Composable
private fun Finger(position: () -> Offset?) {
    Canvas(Modifier.fillMaxSize()) {
        val at = position() ?: return@Canvas
        drawCircle(Color.White.copy(alpha = 0.28f), radius = 15.dp.toPx(), center = at)
        drawCircle(Color.White.copy(alpha = 0.55f), radius = 9.dp.toPx(), center = at)
    }
}
