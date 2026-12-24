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

import androidx.compose.ui.node.ModifierNodeElement

/**
 * A minimal [AnimatedEffectNode] that counts what the base class did to it.
 *
 * Lets the lifecycle contract be asserted directly — frames driven, static state
 * entered — instead of inferring it from a downstream effect's pixels. That keeps
 * these tests in `glint-core`, where the behaviour actually lives, and means no
 * production type has to widen its API just to be observable.
 */
@OptIn(ExperimentalGlintApi::class)
internal class RecordingEffectNode : AnimatedEffectNode() {
    var frames: Int = 0
        private set

    var staticStates: Int = 0
        private set

    override val effectEnabled: Boolean get() = true

    override fun onFrame(frameTimeNanos: Long) {
        frames++
    }

    override fun onStaticState() {
        staticStates++
    }
}

/**
 * Hands the *same* node back from every `create()` so a test can hold a reference and
 * read its counters. Sound only because each test uses one element per node — do not
 * copy this into production code, where `create()` must mint a fresh node.
 */
internal data class RecordingEffectElement(
    private val node: RecordingEffectNode,
) : ModifierNodeElement<RecordingEffectNode>() {
    override fun create(): RecordingEffectNode = node

    override fun update(node: RecordingEffectNode) = Unit
}

/** One row of a list. The row counts and not the node, because a list hands one node from row to row. */
internal class CountedRow(
    val index: Int,
) {
    var frames: Int = 0
}

/**
 * An effect that never stops by itself and counts its frames for [row].
 *
 * @param alone true when it takes care of its own updates. Compose reports its place less often then.
 * @param clock the clock of the group that it is in, if it is in one.
 */
@OptIn(ExperimentalGlintApi::class)
internal data class CountFramesElement(
    private val row: CountedRow,
    private val alone: Boolean = false,
    private val clock: SharedEffectClock? = null,
) : ModifierNodeElement<CountFramesNode>() {
    override fun create() = CountFramesNode(row, shouldAutoInvalidate = !alone, clock)

    override fun update(node: CountFramesNode) {
        node.row = row
    }
}

@OptIn(ExperimentalGlintApi::class)
internal class CountFramesNode(
    var row: CountedRow,
    override val shouldAutoInvalidate: Boolean,
    override val clock: SharedEffectClock?,
) : AnimatedEffectNode() {
    override val effectEnabled: Boolean get() = true

    override fun onFrame(frameTimeNanos: Long) {
        row.frames++
    }

    override fun onStaticState() = Unit
}
