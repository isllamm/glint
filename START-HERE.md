# Start here

This is the Milestone 0–3 walking skeleton from `DESIGN.md`.

**It compiles.** As of 2026-08-02 the whole build is green on macOS with JDK 21 and
Android SDK 36:

```bash
./gradlew build          # Android + iOS compile, unit tests, detekt, apiCheck
```

| Check | Status |
|---|---|
| `:glint-core` / `:glint-loading` / `:glint-interaction` / `:glint` common + Android | ✅ |
| iOS (`iosArm64`, `iosSimulatorArm64`) | ✅ |
| `demo:android:assembleDebug` | ✅ |
| iOS simulator tests — 26/26, incl. `ShimmerRecompositionTest` | ✅ |
| Android unit tests | ✅ (see "Known gaps") |
| `detekt`, `spotlessCheck` | ✅ |
| `apiDump` / `apiCheck`, incl. klib ABI | ✅ |
| `publishToMavenLocal` | ✅ |

A second pass then hardened the v0.1 surface — see
[`ai-plans/best-practice-hardening-of-the-v0-1-surface.md`](ai-plans/best-practice-hardening-of-the-v0-1-surface.md)
for the reasoning. The headline fix: **OS reduced motion was ignored mid-session**.
Both platform `actual`s and `GlintProvider` were correct, but `LocalMotionPreference`
was a `staticCompositionLocalOf` sampled once in `restart()`, and modifier `equals`
returns true when only the preference changed — so `update()` never fired and a running
effect ignored the setting for the rest of the session. It is now an observable local
read inside `ObserverModifierNode.observeReads`, with
`MotionPreferenceTest` as the regression gate.

## What had to change to get here

The versions in `gradle/libs.versions.toml` were mostly right. These are the things
that were not, and why — each is worth understanding before you touch that area.

**AGP 8.13.0 was the one guessed version, and the guess was correct.** It exists
(8.13.2 is the current patch).

**`iosX64` had to go.** Compose Multiplatform stopped publishing Intel-simulator
artifacts after 1.11.0-alpha01, so the target could not resolve `compose.runtime` at
all. Apple-silicon simulators use `iosSimulatorArm64`; devices use `iosArm64`. Nothing
is lost unless you need an Intel Mac.

**`minSdk` is 23, not the 21 in DESIGN.** `androidx.compose.animation:animation-core`
declares `minSdk 23` and the manifest merger refuses to go lower. 21 is no longer
reachable on this stack; update DESIGN §0/§6.3 rather than trying to force it.

**The root project is `glint-root`, not `glint`.** Type-safe project accessors
generate one getter per project plus one for the root, so a root named `glint`
collided with the `:glint` aggregator module and the generated accessor class failed
to compile. The published artifact id is unaffected — it is still `dev.glint:glint`.

**`libs` does not exist inside `build-logic`.** Precompiled script plugins get no
generated catalog accessor; `glint.kmp.gradle.kts` now resolves the catalog through
`VersionCatalogsExtension`.

**`build-logic` was missing the maven-publish plugin dependency**, so
`glint.publish.gradle.kts` could not resolve the plugin it applies.

**Configuration cache is off.** binary-compatibility-validator 0.18.1 cannot be
serialised into it, which broke `apiDump`/`apiCheck` and therefore `./gradlew build`.
Re-enable when BCV supports it, or when this moves to the Kotlin Gradle plugin's own
ABI validation.

Two source fixes: a missing `androidx.compose.ui.node.invalidateDraw` import in
`Shimmer.kt`, and `Annotations.kt` renamed to `ExperimentalGlintApi.kt` for detekt's
`MatchingDeclarationName`.

Things START-HERE previously flagged as risky that turned out **fine**:
`UIAccessibilityReduceMotionStatusDidChangeNotification`, the `compose.animation`
accessor, `invalidatePlacement()` in `Ambient.kt`, and
`enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")`.

## Known gaps

- **The UI-host tests do not run on Android.** `runComposeUiTest` needs a UI host; the
  Android unit-test variant has none and throws NPE rather than skipping.
  `ShimmerRecompositionTest`, `MotionPreferenceTest` and `OffscreenSuspensionTest` are
  excluded there (see each module's `build.gradle.kts`) and run on the iOS simulator,
  where they pass. Android is ~90% of installs per DESIGN §0.2, so this genuinely
  matters — Robolectric wiring lands with the screenshot harness in v0.2 (DESIGN §11.2).
  `PhaseOfTest`, `ShimmerSpecEqualityTest` and `ShimmerRtlTest` are pure and run
  everywhere.
- **Android Lint prints Kotlin metadata errors** (`binary version 2.4.0, expected
  2.2.0`). AGP 8.13's bundled lint embeds an older Kotlin than 2.4.10. Noisy, not
  fatal — it clears on the AGP 9 upgrade.
- **`compose.material3` in `demo/shared` still uses the deprecated DSL accessor.** Its
  direct coordinate is not on Maven Central at 1.11.1, so only the Compose plugin can
  resolve it. The published modules are all migrated to catalog entries.
- **The shimmer sweep geometry in `Shimmer.kt` is compiled but not visually
  verified.** The rotate/translate inset arithmetic is where to look if the highlight
  is clipped or off-centre — not the brush-caching strategy, which is sound. The RTL
  *mirroring* is now tested (`ShimmerRtlTest`); the inset arithmetic is not.
- **`EffectCapability` registry does not exist.** A DESIGN Milestone 1 checkbox and the
  source of truth for USP #3 (the generated degradation matrix). Nothing to describe
  until shader effects land in v0.2, so building it now means guessing its shape.
- **`ShimmerGroup` discovers its clock via CompositionLocal, not `TraversableNode`** —
  a documented `TODO(v0.5)`. Works; grouping through arbitrary layout boundaries does
  not.
- **`gradle.properties` POM/SCM URLs point at `glint-compose/glint`**, but the repo is
  `isllamm/glint`. Reconcile before any release.

## Naming

Everything uses `Glint` / `dev.glint`. `dev.glint` assumes you own `glint.dev`, which
Maven Central requires proof of. Otherwise switch `GROUP` in `gradle.properties` to
`io.github.<your-username>`, which the Central Portal approves instantly.
