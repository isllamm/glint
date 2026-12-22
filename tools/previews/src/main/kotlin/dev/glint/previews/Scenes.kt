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

import dev.glint.previews.scenes.BackgroundScenes
import dev.glint.previews.scenes.GlassScenes
import dev.glint.previews.scenes.HeroScenes
import dev.glint.previews.scenes.InteractionScenes
import dev.glint.previews.scenes.LoadingScenes
import dev.glint.previews.scenes.OldAndroidScenes
import dev.glint.previews.scenes.ParticleScenes
import dev.glint.previews.scenes.PressScenes
import dev.glint.previews.scenes.ReelScenes
import dev.glint.previews.scenes.SurfaceScenes
import dev.glint.previews.scenes.TextScenes

/** Every picture in the README. Scenes whose name ends in `-old-android` are only for checking the fallback. */
val Scenes: List<Scene> =
    LoadingScenes + PressScenes + InteractionScenes + SurfaceScenes + GlassScenes + BackgroundScenes + TextScenes +
        ParticleScenes + OldAndroidScenes + HeroScenes + ReelScenes
