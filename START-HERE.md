# Start here

This is the Milestone 0–3 walking skeleton from `DESIGN.md`, generated for you.
It has **never been compiled** — I had no JDK, Android SDK, or Maven access in the
environment where it was written. Treat it as a well-informed first draft, not a
verified build.

## Fix these first, in this order

### 1. AGP version — the one version I could not verify

`gradle/libs.versions.toml` pins `agp = "8.13.0"`. Every other version was read
from upstream GitHub releases on 2026-08-02 and is real:

| Tool | Version | Verified |
|---|---|---|
| Kotlin | 2.4.10 | ✅ |
| Compose Multiplatform | 1.11.1 | ✅ |
| Detekt | 1.23.8 | ✅ |
| binary-compatibility-validator | 0.18.1 | ✅ |
| vanniktech maven-publish | 0.37.0 | ✅ |
| Dokka | 2.2.0 | ✅ |
| **AGP** | **8.13.0** | ❌ **guessed** |

AGP is not published on GitHub, so let Android Studio's AGP Upgrade Assistant
correct it, or check `maven.google.com`.

### 2. Kotlin ↔ CMP compatibility

Kotlin 2.4.10 and CMP 1.11.1 were both the current stable releases on the same day,
so they are very likely a compatible pair — but JetBrains publishes an explicit
compatibility table and it is worth two minutes to confirm before debugging
anything else.

### 3. Gradle wrapper

Not included — `gradle-wrapper.jar` is a binary I shouldn't fabricate. Run once:

```bash
cd glint && gradle wrapper
```

Or just open the project in Android Studio and let it generate one.

### 4. Then build

```bash
./gradlew :glint-core:compileKotlinMetadata     # smallest useful first step
./gradlew build
```

## Things I'd expect to need small fixes

I wrote these from knowledge rather than from a compiler, so these are the spots
I'd check first:

- **`UIAccessibilityReduceMotionStatusDidChangeNotification`** in
  `MotionPreference.ios.kt` — the Kotlin/Native UIKit binding name for this
  constant. If it doesn't resolve, look for a similarly named symbol in the
  `platform.UIKit` package.
- **`compose.animation` accessor** in `glint-core/build.gradle.kts` — needed for
  `Animatable` and `withInfiniteAnimationFrameNanos`. If the accessor name differs
  in CMP 1.11, swap it for the correct one.
- **The shimmer sweep geometry** in `Shimmer.kt` — the rotate/translate trick is the
  right *technique* (it keeps the brush cached so nothing allocates per frame), but
  the exact inset arithmetic is untested. If the highlight looks clipped or
  off-centre, that arithmetic is where to look, not the caching strategy.
- **`invalidatePlacement()` import** in `Ambient.kt` —
  `androidx.compose.ui.node.invalidatePlacement`.
- **`runComposeUiTest` on Android unit tests** — needs Robolectric wiring, which
  lands with the screenshot harness in v0.2. The tests should pass on the iOS
  simulator today.
- **`enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")`** — required for the
  `projects.glintCore` syntax. If Gradle objects, replace with `project(":glint-core")`.

## What is actually here

```
glint-core/          AnimatedEffectNode, phaseOf, SharedEffectClock,
                     MotionPreference (Android + iOS actuals), GlintProvider,
                     MotionDefaults
glint-loading/       shimmer, skeleton, ShimmerGroup, breathing, pulse, floating
glint-interaction/   pressScale
glint/               aggregator (the "one dependency" promise)
demo/shared          gallery with live sliders
demo/android         runnable app
demo/ios             instructions (Xcode project intentionally not committed)
build-logic/         5 convention plugins incl. the gated golden-test target
.github/workflows    pr.yml (ubuntu + macos split), publish.yml
```

The three tests that matter are already written:
`PhaseOfTest` (drift), `ShimmerSpecEqualityTest` (the highest-value test in the
project), and `ShimmerRecompositionTest` (the flagship zero-recomposition
assertion).

## Naming

Everything uses `Glint` / `dev.glint`. If you pick a different name, rename before
your first commit — `dev.glint` also assumes you own `glint.dev`, which Maven
Central requires proof of. Otherwise switch the `GROUP` in `gradle.properties` to
`io.github.<your-username>`, which the Central Portal approves instantly.
