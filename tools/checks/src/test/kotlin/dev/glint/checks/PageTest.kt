package dev.glint.checks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class PageTest {
    /** A change that is drawn one frame late now and then would make every other test unreliable. */
    @Test
    fun everyFrameShowsWhatWasSetInIt() {
        Page {
            var moved by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { while (true) withFrameNanos { moved = !moved } }
            Box(Modifier.size(40.dp).graphicsLayer { translationX = if (moved) 30.dp.toPx() else 0f }.background(Color.Red))
        }.use { page ->
            val x = page.bounds.left.toInt() + 4
            val y = page.bounds.center.y.toInt()
            // One by one, because 600 pictures do not fit into memory.
            val shown = List(600) { page.frames(count = 1).single().colorAt(x, y) == Color.Red }
            val late = (1 until shown.size).count { shown[it] == shown[it - 1] }
            assertEquals(0, late, "$late of ${shown.size} frames were late")
        }
    }
}
