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
package dev.glint.compose

/**
 * Not API. Exists only so this module compiles to a non-empty artifact.
 *
 * The aggregator's `api(...)` dependencies are the entire product (DESIGN §4.2) — but a
 * Kotlin/Native target with no sources produces no `.klib`, and publication then fails
 * with a missing-artifact error. Deleting this file breaks `publishToMavenLocal`.
 *
 * Deliberately `internal`: this module contributes **nothing** to the public ABI, which
 * is what makes its entry in `apiValidation.ignoredProjects` honest. It replaced a
 * `public const val VERSION`, which was removed because it was hardcoded to a value that
 * would disagree with `VERSION_NAME` from the first tagged release, and because `const`
 * is inlined into consumers at compile time — so it would keep reporting whatever they
 * compiled against even after upgrading. A version constant that can lie is worse than
 * no version constant.
 */
internal object AggregatorMarker
