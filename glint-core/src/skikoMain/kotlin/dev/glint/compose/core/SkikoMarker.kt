package dev.glint.compose.core

/**
 * Placeholder so the `skikoMain` source set is non-empty and therefore verified by
 * the build from day one (DESIGN §12 Milestone 0).
 *
 * This source set exists even though iOS is currently its only real child, because
 * **Skia code is not iOS code** (DESIGN §0.4). SkSL shader plumbing lands here in
 * v0.2; adding Desktop or Web later is then one `dependsOn` line in
 * `build-logic/glint.kmp.gradle.kts` rather than a file move and a re-test.
 *
 * Delete this file once `glint-shader` puts real code here.
 */
internal object SkikoMarker
