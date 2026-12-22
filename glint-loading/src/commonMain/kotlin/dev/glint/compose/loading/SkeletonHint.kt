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
package dev.glint.compose.loading

import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import dev.glint.compose.core.ExperimentalGlintApi

/** What [AutoSkeleton] should do with an element, when its own guess is not what you want. */
public enum class SkeletonHint {
    /** Leave it, and everything inside it, out of the skeleton. For badges, ads and decoration. */
    Hide,

    /** Draw it as one block in its own shape, whatever is inside. For charts, maps and custom controls. */
    OneBlock,
}

/**
 * Tells [AutoSkeleton] how to treat this element while loading. Does nothing outside of it.
 *
 * ```
 * UnreadBadge(Modifier.skeletonHint(SkeletonHint.Hide))
 * ```
 */
@ExperimentalGlintApi
public fun Modifier.skeletonHint(hint: SkeletonHint): Modifier = this then SkeletonHintElement(hint)

internal class SkeletonHintElement(
    val hint: SkeletonHint,
) : ModifierNodeElement<SkeletonHintNode>() {
    override fun create() = SkeletonHintNode()

    override fun update(node: SkeletonHintNode) = Unit

    override fun equals(other: Any?): Boolean = other is SkeletonHintElement && hint == other.hint

    override fun hashCode(): Int = hint.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "skeletonHint"
        value = hint
    }
}

/** Empty: [ScreenReader] reads the element itself. */
internal class SkeletonHintNode : Modifier.Node()
