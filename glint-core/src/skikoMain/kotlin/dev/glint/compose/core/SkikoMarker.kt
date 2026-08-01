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
