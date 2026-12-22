# Getting started

Glint is a set of ready-made effects for Compose on Android and iOS. Most take a single line, and
each one looks finished with no settings at all.

## Install

Glint is not on Maven Central yet. Until the first release, build it yourself:

```bash
git clone https://github.com/isllamm/glint.git
cd glint
./gradlew publishToMavenLocal
```

```kotlin
// settings.gradle.kts of your app
dependencyResolutionManagement {
    repositories {
        mavenLocal()
        google()
        mavenCentral()
    }
}

// build.gradle.kts of your module
commonMain.dependencies {
    implementation("dev.glint:glint:0.1.0-SNAPSHOT")
}
```

You need Kotlin 2.4 or newer, Android 6 (API 23) or newer, and an Apple silicon Mac for the iOS
simulator.

## Your first effect

```kotlin
AutoSkeleton(loading = profile == null) {
    ProfileScreen(profile ?: Profile.Sample)
}
```

That is all. The real screen turns into its own loading skeleton, and back when the data arrives.

Every effect in Glint is marked `@ExperimentalGlintApi` until 1.0, because names may still change. Accept
that once for your whole module:

```kotlin
kotlin {
    compilerOptions {
        optIn.add("dev.glint.compose.core.ExperimentalGlintApi")
    }
}
```

## What you never have to think about

- **Reduce Motion.** When a person turns animations off on their phone, effects hold a still state by
  themselves. [More](guides/accessibility.md)
- **Older Android phones.** Shaders need Android 13. Below that, each effect draws a look made for it.
  [More](guides/old-android.md)
- **Right-to-left.** Anything with a direction mirrors, and Arabic letters stay joined.
  [More](guides/rtl.md)
- **Battery.** Nothing recomposes to animate, and an effect that is off, finished or scrolled away asks
  for no frames. [More](guides/performance.md)

## Only want one part?

`dev.glint:glint` brings everything. Each group is also a library of its own:

| Library | What is inside |
|---|---|
| `glint-loading` | AutoSkeleton, shimmer, skeleton, breathing, pulse, floating |
| `glint-surface` | Glow border, tilt, foil, liquid glass, disintegrate |
| `glint-background` | Aurora, mesh gradient, orb |
| `glint-text` | Shine, streaming text, typewriter, rolling number |
| `glint-interaction` | Press scale, pop, shockwave, shake |
| `glint-particles` | Confetti |
| `glint-shader` | Run your own shader on both platforms |
| `glint-sensors` | Cards that lean as the phone moves. Not part of `glint`, so add it yourself |
