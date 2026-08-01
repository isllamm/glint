<h1 align="center">Glint</h1>
<p align="center">Beautiful, 60fps effects for Compose on Android and iOS.</p>

> **Status: pre-alpha scaffold.** This is the Milestone 0–3 walking skeleton from
> `DESIGN.md`, not a released library. Nothing is published yet and every API is
> behind `@ExperimentalGlintApi`.

## Install

Not yet published. Once `0.1.0` ships:

```kotlin
implementation("dev.glint:glint:0.1.0")
```

## 30 seconds

```kotlin
Box(
    Modifier
        .size(200.dp, 24.dp)
        .skeleton(RoundedCornerShape(12.dp))
        .shimmer(enabled = isLoading)
)
```

Wrap your app once so effects can see the OS reduced-motion setting:

```kotlin
GlintProvider {
    App()
}
```

## Why

- **Android and iOS from one codebase** — ~95% `commonMain`, five `internal expect`
  declarations in total.
- **Zero recompositions.** Effects animate in the draw/layer phase via
  `Modifier.Node`. Asserted in CI by `ShimmerRecompositionTest`, not claimed here.
- **Mobile-native.** Gyroscope depth and haptics are first-class (v0.4), not
  desktop effects retrofitted onto touch.
- **Accessible by default.** OS reduced-motion honoured on both platforms;
  directional effects mirror correctly under RTL.
- **Honest degradation.** Every Android API-level fallback is declared and tested,
  not discovered in production.

## What's implemented so far

| Effect | Module | Notes |
|---|---|---|
| `Modifier.shimmer()` | `glint-loading` | RTL-correct, cached brush, zero allocation in `draw()` |
| `Modifier.skeleton()` | `glint-loading` | Shape-aware placeholder |
| `ShimmerGroup { }` | `glint-loading` | One shared clock across many children |
| `Modifier.breathing()` | `glint-loading` | Pure `graphicsLayer` |
| `Modifier.pulse()` | `glint-loading` | Pure `graphicsLayer` |
| `Modifier.floating()` | `glint-loading` | Pure `graphicsLayer` |
| `Modifier.pressScale()` | `glint-interaction` | `Animatable`, spring, interruptible |
| `GlintProvider` | `glint-core` | Resolves + observes OS reduced-motion |

Roadmap, effect catalogue, and the reasoning behind every decision above live in
[`DESIGN.md`](DESIGN.md).

## Build

```bash
gradle wrapper                     # once, if gradlew is missing
./gradlew build                    # Android + iOS compile, unit tests
./gradlew apiDump                  # refresh public ABI snapshots
./gradlew detekt
./gradlew :demo:android:installDebug
```

macOS is required to compile the iOS targets.

## Non-goals

Not a design system. Not a component library. Not an image loader. Not a Lottie
replacement. Desktop and Web are architecturally supported but deliberately
unpublished until the mobile library has traction — see `DESIGN.md` §0.3–0.4.

## License

Apache 2.0. See [LICENSE](LICENSE).
