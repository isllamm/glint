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

import androidx.compose.runtime.Composable

/**
 * The golden target exists only to run tests and render previews (DESIGN §11.3), so it
 * has no OS setting to ask. Tests and previews pass their own [MotionPreference].
 */
@Composable
internal actual fun rememberPlatformMotionPreference(): MotionPreference = MotionPreference.Default

internal actual fun systemReducesMotion(): Boolean = false
