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
package dev.glint.compose.core

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.dp
import dev.glint.checks.KeptForLater
import dev.glint.checks.Page
import dev.glint.checks.checkOneShotEffect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A red flash that lasts half a second: the smallest effect that can break every promise. */
@OptIn(ExperimentalGlintApi::class, InternalGlintApi::class)
class OneShotEffectNodeTest {
    private val flash = Flash()

    @Test
    fun keepsEveryPromiseOfAOneShotEffect() =
        checkOneShotEffect(within = 1f, start = { flash.start() }) { Box(Modifier.size(80.dp).then(flash)) }

    @Test
    fun reducedMotionIsReportedAsCalm() {
        Page(reduceMotion = true) { Box(Modifier.size(80.dp).then(flash)) }.use { page ->
            flash.start()
            page.frames(count = 3)
            assertTrue(flash.node.wasCalm)
        }
    }

    @Test
    fun removingItHalfWayLeavesItAtRest() {
        Page { Box(Modifier.size(80.dp).then(flash)) }.use { page ->
            flash.start()
            page.frames(count = 3)
            assertTrue(flash.node.strength > 0f)
            page.present = false
            page.frames(count = 3)
            assertEquals(0f, flash.node.strength)
            assertFalse(page.wantsFrames)
        }
    }

    @Test
    fun playingAgainStartsFromTheBeginning() {
        Page { Box(Modifier.size(80.dp).then(flash)) }.use { page ->
            flash.start()
            page.frames(count = 20)
            val late = flash.node.strength
            flash.start()
            page.frames(count = 2)
            assertTrue(flash.node.strength > late)
        }
    }

    /** `LaunchedEffect(Unit) { state.fire() }` runs before anything has a place on the page. */
    @Test
    fun startedTooEarlyItWaitsForItsPlace() {
        var shown by mutableStateOf(false)
        Page {
            KeptForLater(shown) { Box(Modifier.size(80.dp).then(flash)) }
            LaunchedEffect(Unit) { flash.start() }
        }.use { page ->
            page.frames(count = 60)
            assertEquals(0f, flash.node.strength, "played although nobody could see it")
            assertFalse(page.wantsFrames, "asks for frames while it waits")
            shown = true
            page.frames(count = 3)
            assertTrue(flash.node.strength > 0.8f, "should play from its beginning, but was at ${flash.node.strength}")
            page.frames(count = 60)
            assertEquals(0f, flash.node.strength)
        }
    }

    @Test
    fun aRunEndsWhenItsRowLeavesTheScreen() {
        var shown by mutableStateOf(true)
        Page { KeptForLater(shown) { Box(Modifier.size(80.dp).then(flash)) } }.use { page ->
            flash.start()
            page.frames(count = 3)
            assertTrue(flash.node.strength > 0f)
            shown = false
            page.frames(count = 2)
            assertEquals(0f, flash.node.strength, "still in the middle of its run")
            assertFalse(page.wantsFrames)
            shown = true
            page.frames(count = 3)
            assertEquals(0f, flash.node.strength, "should not play again by itself")
        }
    }

    private class Flash : ModifierNodeElement<FlashNode>() {
        lateinit var node: FlashNode

        fun start() = node.start()

        override fun create() = FlashNode().also { node = it }

        override fun update(node: FlashNode) = Unit

        override fun equals(other: Any?) = this === other

        override fun hashCode() = 0

        override fun InspectorInfo.inspectableProperties() = Unit
    }

    private class FlashNode :
        OneShotEffectNode(),
        DrawModifierNode {
        var strength = 0f
        var wasCalm = false

        fun start() = play()

        override fun onPlay(seconds: Float): Boolean {
            wasCalm = calm
            strength = 1f - seconds / 0.5f
            invalidateDraw()
            return strength > 0f
        }

        override fun onRest() {
            strength = 0f
            if (isAttached) invalidateDraw()
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (strength > 0f) drawRect(Color.Red, alpha = strength)
        }
    }
}
