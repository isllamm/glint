# Glint — Library Design Document (v2: Android + iOS)

**Status:** Design proposal, pre-implementation
**Scope:** Android + iOS only. Desktop and Web deliberately out of scope for v1.
**Target stack:** Kotlin 2.x, Compose Multiplatform, `minSdk 21`, iOS 13+

> Supersedes v1 (4-platform). Verify all plugin/library versions against current releases before pinning.

---

## 0. What narrowing to mobile actually changes

This is a good scope cut, but it is not "the same library with two targets deleted." It changes the *product identity*, and three consequences are worth internalizing before you plan around them.

### 0.1 An entire effect category dies — and two get promoted

Cutting Desktop and Web removes every pointer-dependent effect: `hoverScale`, `hoverGlow`, `cursorFollower`, `cursorGlow`, `cursorTrail`, pointer `magnetic`. That's ~8 effects and the whole "Pointer Effects" category from the original brief. Good — those were the ones that could never be honest on mobile anyway.

But two categories that were second-class in the 4-platform design become **first-class**, because Android and iOS are the only platforms that have them:

- **Gyroscope-driven motion** (`tilt`, `depthParallax`) — previously 2-of-4 platforms, so it lived in an optional v2 module. Now it's universally supported across your entire target surface. Gyro parallax is also the single most recognizably "premium mobile" effect there is (Apple has shipped it on the lock screen for a decade).
- **Haptics** — same reasoning. Haptic-coupled press feedback is a real differentiator and impossible on desktop/web.

So the library's identity shifts from *"cross-platform effects"* to **"premium mobile feel for Compose"**. That's a sharper, more defensible position, and it should drive your naming, README, and demo choices. Lead with gyro + haptics, not with a platform count.

### 0.2 Android is now 50% of your surface and ~90% of your installs — and it's the *worse* platform

In the 4-platform design, Android was one of four targets and the only one with capability cliffs. Now it's one of two. iOS gets full Skia: every shader, every blur, everywhere. Android has two hard cliffs:

- **API 31** — `RenderEffect`, and therefore real blur. Below it, `Modifier.blur` silently does nothing.
- **API 33** — `RuntimeShader`/AGSL, and therefore every shader effect.

A meaningful share of your Android install base will be below 33 (check current distribution figures before you promise anything). So **fallback quality is not a footnote, it is a primary design surface.** Every shader effect needs a gradient or static approximation that a designer would accept as intentional — not a degraded-looking apology. In practice: budget as much design time on the fallback as on the shader.

This also reframes your "capability matrix" USP. It's no longer a platform grid; it's a **graceful-degradation contract across Android API levels**, which is arguably more useful to the average reader than a 4-platform table ever was.

### 0.3 You lose the wasm playground and the desktop golden-test harness

These were the two best things about the 4-platform plan, and they're the real cost of this cut.

**The playground.** My v1 recommendation was to compile the demo to wasmJs and host it on GitHub Pages — try before you install. That was worth it largely *because it was nearly free* once you already supported wasm. As a standalone marketing asset it now costs a target, a CI job, and a class of browser bugs. **Recommendation: drop it.** Replace with a real demo app on TestFlight + Play internal testing, plus short screen recordings in the README. Revisit at v0.5 if adoption justifies it.

**Golden screenshot tests.** This one you should *not* simply give up. In v1, desktop JVM was my primary visual regression gate, because `ImageComposeScene` renders offscreen to an `ImageBitmap` on cheap Linux CI. iOS golden testing is genuinely hard and needs a macOS runner. See §11.3 — there's a way to keep the cheap gate without shipping desktop.

### 0.4 Don't architect yourself out of adding them back

The whole point of a CMP library is that Desktop/Web later should be a day of work, not a rewrite. Four rules make that true, and they cost nothing now:

1. **Everything in `commonMain`** unless it physically cannot be.
2. **Keep an intermediate `skikoMain` source set** even though iOS is currently its only real child. Skia code is not iOS code. If you write SkSL shader plumbing into `iosMain`, adding desktop means moving files and re-testing; if it's in `skikoMain`, it means one `dependsOn` line.
3. **`expect` budget under six declarations, all `internal`.** That number is your true porting cost.
4. **No JVM-only APIs in common** — no `java.*`, no reflection, no `System.nanoTime()`. Kotlin/Native already forces most of this on you; don't fight it.

---

# Phase 1 — Vision, Problem, Competition, USPs

## 1.1 Vision

> The motion and effects layer for Compose on mobile. One dependency, Android and iOS, sixty frames, honest about what each device can do.

Three-year success condition: when a KMP mobile team wants a shimmer, a glass panel, or gyro depth, adding this library is the obvious first move. Measured by appearing in Android Weekly / Kotlin Weekly, >2k stars, and at least three external contributors with merge rights.

## 1.2 Problem statement

Compose gives excellent *primitives* — `Animatable`, `Transition`, `graphicsLayer`, `drawWithCache`, `Modifier.Node` — and almost no finished effects. So every team rebuilds the same shimmer, and almost always incorrectly:

- Animation state driven from **composition**, so every frame recomposes a subtree.
- `Modifier.composed { }` factories that break modifier reuse and skippability.
- `Brush` and `Path` objects allocated inside `draw` — 60 allocations/second, per effect.
- No respect for OS reduced-motion settings — a real accessibility failure.
- Broken in RTL, because direction is hardcoded LTR.
- Broken on Android 11, because blur silently no-ops.

The gap isn't that Compose can't do effects. It's that **doing them correctly requires knowledge most teams don't have time to acquire**, and the incorrectness is invisible until you profile.

Narrowing to mobile sharpens this: the KMP mobile audience specifically wants *one* implementation of shimmer that looks identical on both stores, and there isn't one.

## 1.3 Why developers need it

| Need | Today | With Glint |
|---|---|---|
| Loading shimmer, Android + iOS | Two implementations, or Accompanist Placeholder (deprecated, Android-only) | `Modifier.shimmer()` — one codebase, zero recomposition |
| Glassmorphism | Haze (excellent, blur-scoped) | `Modifier.glass()` on the shared shader core |
| Gyro depth / parallax | Hand-rolled `SensorManager` + `CoreMotion`, per platform | `Modifier.tilt(source = Gyroscope)` |
| Haptic press feedback | Platform-specific plumbing | `Modifier.pressScale(haptic = Light)` |
| Android < 33 fallbacks | Discovered in production | Declared, designed, tested |
| Reduced motion | Nobody does it | Automatic on both platforms, opt-out |
| RTL correctness | Nobody does it | Direction-aware by default |

## 1.4 Competitor analysis

Mobile-only scoping *strengthens* your position here: you're no longer a generalist competing on breadth, you're the mobile-native option against a field that is overwhelmingly Android-only.

| Project | Scope | Platforms | Gaps you exploit |
|---|---|---|---|
| **Accompanist** | Compose utilities grab-bag | Android | Wound down; Placeholder/shimmer deprecated. No iOS. Not an effects library. |
| **compose-shimmer** (valentinilk) | Shimmer only | KMP | Correct and excellent at one job. Single effect, no shader layer, no interaction/gyro/haptics. |
| **Haze** (Chris Banes) | Blur / translucency | KMP | Deliberately narrow, and the reference implementation for CMP shader work. **Interop, don't compete.** |
| **skydoves' cloudy / Orbital** | Blur, shared transitions | Mostly Android | Fragmented across many small libs; no iOS. |
| **konfetti** | Confetti | Android | One effect, no iOS. |
| **lottie-compose / Compottie** | JSON animation playback | Android / KMP | Needs a designer and an asset pipeline. Not code-driven effects. |
| **compose-unstyled** (Composables) | Headless components | KMP | Complementary. Study their docs site and API taste. |
| **androidx.compose.animation / M3** | Motion primitives, spring specs, shared transitions | Android + KMP core | Primitives, not effects. Google will never ship `Modifier.aurora()`. |

**Honest read:** there is no incumbent effects library for Compose *mobile* multiplatform. The field is single-purpose, mostly Android-only, mostly abandoned within 18 months. That's the opportunity and the warning.

## 1.5 What's missing everywhere (your wedge)

1. **A portable AGSL/SkSL abstraction** with capability detection and *designed* fallbacks. Haze proves it's possible on a narrow scope; nobody has generalized it.
2. **Reduced motion as a first-class concept.** And now — because both your platforms expose it via a real API — your implementation is **complete and correct on 100% of supported targets**, which was not true in the 4-platform plan where desktop was a fudge. Strengthened, not weakened, by the cut.
3. **A generated, test-enforced degradation matrix** across Android API levels. Not a wiki page that rots.
4. **Synchronized effect groups.** Ten skeleton rows sharing one clock and one continuous sweep across the group, via `TraversableNode`. Nobody does this.
5. **RTL-correct directional effects.** Shimmer sweep, slide, parallax, fade-edges all mirror with `LocalLayoutDirection`.
6. **Zero-recomposition, asserted in CI** — not claimed in a README.
7. **Gyro + haptics as design material**, not as an afterthought module. This is the mobile-only dividend.
8. **Frame-budget honesty** — published per-effect µs/frame, and a documented rule for stacking. Note iOS ProMotion gives you 8.3 ms, not 16.7 ms.

## 1.6 USPs (the five README lines)

1. **Android and iOS from one codebase.** `commonMain`-first, ~95% shared.
2. **Zero recomposition.** Every effect animates in the draw/layer phase. Proven in CI.
3. **Mobile-native.** Gyroscope depth and haptic feedback, not desktop effects retrofitted to touch.
4. **Accessible by default.** OS reduced-motion honoured on both platforms. RTL-correct.
5. **Honest degradation.** A generated matrix documenting every Android API-level fallback.

---

# Phase 2 — API Design

*(Unchanged from v1 — the API design was platform-agnostic. Summarized here; the reasoning is the part that matters.)*

## 2.1 Principles (put these in CONTRIBUTING.md)

1. **Feel like androidx.** Parameter order: content-affecting → styling → behaviour → `enabled`. Booleans last and defaulted.
2. **No `@Composable` modifier factories.** They can't be hoisted, cached, or reused, and they drag composition into every effect.
3. **No `Modifier.composed { }`.** Soft-deprecated for exactly that reason; defeats `equals`-based skipping.
4. **Two overloads per effect, never three:** a short convenience form and a spec-object form.
5. **`@Immutable` specs with correct `equals`.** Modifier elements are diffed by `equals`; get it wrong and the node recreates every recomposition.
6. **Lambdas in modifier params are a smell.** Where genuinely needed, store in a mutable node field updated in `update()`; never capture in the animation loop.
7. **Explicit API mode, strict.**
8. **Nothing is stable at birth** — `@ExperimentalGlintApi` for at least one minor release.

## 2.2 The spec-object pattern

Kotlin default arguments are source-compatible to add but **binary-incompatible**. A library exposing effects as long defaulted parameter lists can never add a parameter without a major bump. Spec objects move evolution into a class you control.

```kotlin
@Immutable
public class ShimmerSpec(
    public val duration: Duration = 1200.milliseconds,
    public val angle: Float = 20f,
    public val colors: List<Color> = ShimmerDefaults.colors,
    public val delay: Duration = Duration.ZERO,
    public val direction: SweepDirection = SweepDirection.Forward,
    public val blendMode: BlendMode = BlendMode.SrcAtop,
    public val easing: Easing = LinearEasing,
) { /* hand-written equals/hashCode/copy */ }

public fun Modifier.shimmer(enabled: Boolean = true): Modifier =
    shimmer(ShimmerDefaults.Spec, enabled)

public fun Modifier.shimmer(spec: ShimmerSpec, enabled: Boolean = true): Modifier =
    this then ShimmerElement(spec, enabled)
```

**Not a `data class`:** generated `copy()` changes signature when you add a parameter, and `componentN()` functions can never be removed. Hand-write them. Painful, correct.

**`enabled: Boolean`, not conditional chaining:** `if (loading) Modifier.shimmer() else Modifier` changes the chain *structure*, forcing node teardown and remeasure. `enabled = loading` keeps one stable node that stops drawing. Measurable difference; document it prominently.

## 2.3 Units

Don't ship `1200.ms`. `kotlin.time.Duration` is stdlib and multiplatform; `Int.ms` pollutes every importing file and will collide. Where an effect is fundamentally spring-driven, expose `AnimationSpec`, not duration:

```kotlin
public fun Modifier.pressScale(
    scale: Float = 0.96f,
    spec: AnimationSpec<Float> = MotionDefaults.pressSpring,
    haptic: HapticFeedback? = null,               // ← mobile-only addition
    interactionSource: MutableInteractionSource? = null,
): Modifier
```

Nullable `interactionSource` created internally when absent matches `Modifier.clickable`'s convention.

## 2.4 Shader layer

```kotlin
@Immutable
public class ShaderSource(
    public val sksl: String,
    public val androidAgsl: String = sksl,     // usually identical
)

public sealed interface ShaderSupport {
    public data object Full : ShaderSupport
    public data class Unsupported(val reason: String) : ShaderSupport
}

public enum class ShaderFallback { Gradient, Static, None }

public fun Modifier.shaderEffect(
    source: ShaderSource,
    uniforms: ShaderUniforms,
    fallback: ShaderFallback = ShaderFallback.Gradient,
): Modifier
```

Two `actual`s: `RuntimeShader` on Android (SDK 33 guard), `org.jetbrains.skia.RuntimeEffect` in `skikoMain`. Every effect built on this inherits fallback behaviour for free — which is how the degradation policy stays out of per-effect code.

## 2.5 Motion preference — now complete on both platforms

```kotlin
@Immutable
public class MotionPreference(
    public val reduceMotion: Boolean,
    public val scale: Float = if (reduceMotion) 0f else 1f,
)

public val LocalMotionPreference: ProvidableCompositionLocal<MotionPreference>
```

- **Android:** `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`, observed for changes.
- **iOS:** `UIAccessibility.isReduceMotionEnabled`, plus the change notification — read once and you'll be wrong.

Every effect reads this in its node via `CompositionLocalConsumerModifierNode`, and every effect declares a reduced-motion behaviour — usually "hold the mid-state statically," never "vanish." Two escape hatches: apps can provide `MotionPreference(reduceMotion = false)` to force motion, and each effect takes `respectMotionPreference: Boolean = true`.

## 2.6 Composable wrappers — sparingly

Only when the effect must own layout or draw children:

```kotlin
@Composable public fun MeshGradient(modifier: Modifier, spec: MeshGradientSpec)
@Composable public fun ShimmerGroup(content: @Composable () -> Unit)   // shared clock
@Composable public fun ParticleField(modifier: Modifier, spec: ParticleSpec)
```

Dropped from the original brief: `AnimatedVisibilityEffect`, `InfiniteFloating`, `HoverScale`. `AnimatedVisibility` already takes `EnterTransition` — so **ship transitions, not a competing composable**:

```kotlin
public fun blurFadeIn(spec: BlurFadeSpec = BlurFadeSpec()): EnterTransition
public fun scaleBlurOut(spec: BlurFadeSpec = BlurFadeSpec()): ExitTransition
```

Zero new API to learn, composes with everything users already know. `InfiniteFloating` → `Modifier.floating()`. `HoverScale` → deleted with the rest of the hover category.

## 2.7 Worked examples

```kotlin
// Loading — one stable node, no structural change
ShimmerGroup {                                   // shared sweep across all rows
    Column {
        repeat(6) {
            Box(Modifier.fillMaxWidth().height(72.dp)
                .skeleton(RoundedCornerShape(12.dp))
                .shimmer(enabled = isLoading))
        }
    }
}

// Premium mobile card — the mobile-only dividend
Card(
    Modifier
        .floating(amplitude = 6.dp, period = 4.seconds)
        .tilt(TiltSpec(maxDegrees = 8f, source = TiltSource.Gyroscope))
        .borderGlow(GlowSpec(accent, radius = 24.dp, intensity = 0.7f))
        .pressScale(haptic = HapticFeedback.Light)
)

// Scroll
LazyColumn(state = state) {
    item { Image(..., Modifier.parallax(state, factor = 0.4f).stretchOverscroll(state)) }
}

// Background, with a designed fallback below Android 13
Box(Modifier.fillMaxSize()
    .aurora(AuroraSpec(palette, speed = 0.3f, fallback = ShaderFallback.Gradient)))
```

---

# Phase 3 — Effect Catalogue & Degradation Matrix

Columns are now **Android API levels** and **iOS**, which is the matrix that actually matters.
Legend: **Y** full · **G** graceful fallback · **—** cut from scope.

## 3.1 Loading

| Effect | Android 21+ | Android 31+ | Android 33+ | iOS | Notes |
|---|---|---|---|---|---|
| `shimmer` | Y | Y | Y | Y | Reduced motion → flat tint |
| `skeleton` | Y | Y | Y | Y | Shape-aware; composes with `shimmer` |
| `pulse` | Y | Y | Y | Y | `graphicsLayer` only |
| `breathing` | Y | Y | Y | Y | `graphicsLayer` only |
| `waveBar` | Y | Y | Y | Y | Cached `Path` |
| `progressGlow` | G gradient | G gradient | Y | Y | Shader |

## 3.2 Interaction (touch-first)

| Effect | Android | iOS | Notes |
|---|---|---|---|
| `pressScale` | Y | Y | `Animatable`, spring, interruptible |
| `pressDepth` | Y | Y | Shadow + scale together |
| `bounce` | Y | Y | |
| `elastic` | Y | Y | Overshoot spring |
| `shake` / `wiggle` | Y | Y | Error feedback; **must** respect reduced motion |
| `dragTilt` | Y | Y | Touch-driven 3D tilt |
| `magneticDrag` | Y | Y | Reworked from pointer `magnetic` → snap-to-target on drag release. Genuinely useful on touch |
| `touchSpotlight` | Y | Y | Reworked from desktop `spotlight` → finger-following highlight, for onboarding/coach-marks |
| `hapticPress` | Y | Y | `glint-haptics` |
| ~~`hoverScale`, `hoverGlow`, `cursorGlow`, `cursorFollower`, `cursorTrail`~~ | — | — | **Cut.** No pointer on mobile. Revisit only if stylus-hover (API 34+) / iPadOS trackpad demand appears |

## 3.3 Motion sensors — promoted to first-class

| Effect | Android | iOS | Notes |
|---|---|---|---|
| `tilt(Gyroscope)` | Y | Y | `SensorManager` / `CoreMotion` |
| `depthParallax` | Y | Y | Multi-layer gyro depth — the Apple lock-screen effect |
| `gyroGlow` | G | Y | Light source follows device orientation |

This category is the clearest reason a mobile-only library is a *better* product than a 4-platform one. Ship it at v0.5, not v2. Constraints to design in from the start: sensor sampling must be rate-limited (50 Hz is plenty; 200 Hz is a battery bug), low-pass filtered (raw gyro is jittery and will look cheap), suspended when off-screen, and gracefully absent — a surprising number of low-end Android devices lack a gyroscope, so `TiltSource.Gyroscope` must fall back to `TiltSource.Touch` automatically.

## 3.4 Scroll

`parallax`, `scrollFade`, `fadeEdges` (RTL-aware), `stretchOverscroll`, `revealOnScroll`, `stickyScale` — all **Y** on both. `scrollBlur`: **G** scrim below Android 31, **Y** at 31+ and iOS.

## 3.5 Visibility (as `EnterTransition`/`ExitTransition`)

`fadeSlide`, `scaleFade`, `flipIn`, `revealCircular`, `staggeredChildren` — **Y** both.
`blurFade` — **G** (plain fade) below Android 31.

## 3.6 Text

| Effect | Android | iOS | Notes |
|---|---|---|---|
| `gradientText` | Y | Y | `TextStyle(brush = ...)` — no custom draw |
| `animatedGradientText` | Y | Y | Animate the shader matrix, don't rebuild the brush |
| `typewriter` | Y | Y | **Grapheme-cluster** aware |
| `scramble` | Y | Y | Charset configurable per script |
| `waveText` | Y | Y | Per-glyph offset from `TextLayoutResult` |
| `shinyText` | G 33+ | Y | Shader sweep |
| `neonText` | G 31+ | Y | Blur bloom; hard-shadow fallback |

**RTL / script warning:** per-glyph text effects are where i18n breaks. `typewriter` must advance by grapheme cluster, not `Char`, or it shreds Arabic ligatures, Devanagari conjuncts, and emoji ZWJ sequences. `waveText` must derive offsets from `TextLayoutResult` glyph positions, not index arithmetic. Ship an Arabic sample in the demo app from day one so regressions are visible rather than theoretical.

## 3.7 Image & surface

`tilt`, `kenBurns`, `reflection`, `colorShift` — **Y** both.
`glass`, `imageBlur` — **G** scrim below Android 31.
`duotone`, `grain`/`noise` — **G** static texture below Android 33.

## 3.8 Card / elevation

`floating`, `softShadow`, `glow`, `borderGlow`, `animatedBorder`, `flip`, `rotate3D`, `elevationPress`, `spotlightBorder` (Linear.app traveling border light) — **Y** both, except `glow`/`borderGlow` which are **G** (layered gradient) below Android 31.

## 3.9 Background

| Effect | Android | iOS | Notes |
|---|---|---|---|
| `animatedGradient` | Y | Y | **Cheapest premium win — no shader needed.** Build this first |
| `meshGradient` | G 33+ | Y | Multi-stop gradient fallback |
| `aurora` | G 33+ | Y | |
| `noise` | G 33+ | Y | Static texture fallback |
| `liquid` | G 33+ | Y | |
| `particles` | Y | Y | `glint-particles`, opt-in |

Backgrounds are the most expensive category and the most misused (a full-screen shader under a scrolling list). Their docs carry an explicit frame-cost figure and a "don't stack these" warning.

## 3.10 Premium presets

The Apple/M3/Linear feel is mostly *taste*, not new primitives. Ship it as a preset layer so people get the look without tuning twelve parameters:

```kotlin
Modifier.effectPreset(EffectPreset.SpatialCard)   // floating + gyro tilt + softShadow + haptic press
Modifier.effectPreset(EffectPreset.GlassPanel)
Modifier.effectPreset(EffectPreset.LinearCard)
```

Presets are your best onboarding tool — one line, looks designed — and then the docs teach the underlying modifiers.

**Count:** ~48 effects at v1 (down from ~55), of which **12 exist at v0.1**.

---

# Phase 4 — Architecture

## 4.1 A warning about module count

Before committing to eleven published modules, understand what one costs: it's a **permanent API commitment** (you can move a class between packages; you can never un-publish a Maven coordinate), it **multiplies CI**, and it **does not reduce artifact size** — R8 strips unused Android code and the Native linker DCEs unused klib code.

Split for **dependency hygiene and platform isolation**, not tidiness. A module is justified when it needs `expect`/`actual`, pulls a dependency core shouldn't have, or is genuinely heavy and optional.

## 4.2 Structure

```
glint/
├── settings.gradle.kts
├── gradle/libs.versions.toml
├── build-logic/                       # included build — convention plugins
│   └── src/main/kotlin/
│       ├── glint.kmp.gradle.kts       # targets, skikoMain, explicitApi
│       ├── glint.compose.gradle.kts
│       ├── glint.android.gradle.kts
│       ├── glint.publish.gradle.kts
│       ├── glint.lint.gradle.kts
│       └── glint.golden.gradle.kts    # gated test-harness target (§11.3)
│
├── glint-bom/
├── glint/                             # AGGREGATOR — the "one dependency" promise
├── glint-core/                        # ★ node bases, EffectClock, MotionPreference,
│                                      #   capability registry, caches. No Material dep.
├── glint-shader/                      # ★ AGSL (androidMain) / SkSL (skikoMain)
├── glint-loading/                     # shimmer, skeleton, pulse, breathing
├── glint-interaction/                 # press, bounce, elastic, shake, dragTilt, magneticDrag
├── glint-scroll/                      # parallax, fadeEdges, reveal, stretch, sticky
├── glint-text/
├── glint-surface/                     # glow, flip, rotate3D, glass, softShadow
├── glint-background/                  # gradients, aurora, noise  (→ glint-shader)
├── glint-sensors/                     # OPT-IN: gyro tilt, depthParallax
├── glint-haptics/                     # OPT-IN
├── glint-particles/                   # OPT-IN, not in aggregator; heavy
├── glint-material3/                   # OPT-IN: M3-themed defaults + presets
├── glint-testing/                     # consumer utils: FakeClock, recomposition counter
│
├── demo/
│   ├── shared/                        # gallery, 100% commonMain
│   ├── android/                       # → Play internal testing
│   └── ios/                           # → TestFlight
│
├── benchmark/
│   ├── macrobenchmark/                # FrameTimingMetric, Android
│   └── microbenchmark/                # androidx.benchmark
│
└── docs/                              # MkDocs Material + generated Dokka
```

**At v0.1 you publish four modules:** `glint-core`, `glint-loading`, `glint-interaction`, `glint`. The rest arrive as they earn their place.

## 4.3 Two rules worth carving in stone

**No Material dependency in `glint-core`.** The moment core depends on `compose.material3`, every consumer inherits it — including teams on Material 2, a custom design system, or plain `foundation`. Core reads `LocalContentColor` (foundation-level) and takes colors as parameters. M3-flavoured defaults live in `glint-material3`. This one decision separates "usable by anyone" from "usable by M3 apps."

**Core's entire dependency list:** `api(compose.runtime)`, `api(compose.ui)`, `implementation(compose.foundation)`, `kotlinx-coroutines-core`. Nothing else. No `kotlinx-collections-immutable` (a public-API-visible dependency for a marginal stability gain — `@Immutable` contracts are sufficient). No serialization. No DI.

## 4.4 Targets and source sets

Two published platforms, but **keep `skikoMain`** — see §0.4. Its children today are iOS and the gated golden harness; tomorrow, desktop.

```kotlin
kotlin {
    applyDefaultHierarchyTemplate()
    explicitApi()

    androidTarget()
    iosX64(); iosArm64(); iosSimulatorArm64()

    // Test-only, gated. Never published. See §11.3.
    if (providers.gradleProperty("glint.golden").isPresent) jvm("golden")

    sourceSets {
        val commonMain by getting
        val skikoMain by creating { dependsOn(commonMain) }   // SkSL, skiko APIs
        val iosMain by getting { dependsOn(skikoMain) }
        findByName("goldenMain")?.dependsOn(skikoMain)
        // androidMain is deliberately NOT in skikoMain — it uses AGSL
    }
}
```

The entire platform surface of the hardest feature in the library then lives in exactly two directories: `skikoMain` (SkSL) and `androidMain` (AGSL, SDK-guarded).

**`expect` budget — the complete list:**

| Declaration | Where | Why |
|---|---|---|
| `internal expect class RuntimeShaderProgram` | `glint-shader` | AGSL vs SkSL |
| `internal expect fun resolveMotionPreference()` | `glint-core` | `Settings.Global` vs `UIAccessibility` |
| `internal expect fun platformShaderSupport()` | `glint-shader` | SDK check vs always-true |
| `internal expect class TiltSensor` | `glint-sensors` | `SensorManager` vs `CoreMotion` |
| `internal expect class HapticEngine` | `glint-haptics` | `VibratorManager` vs `UIFeedbackGenerator` |

Five declarations, all `internal`. That number *is* your porting cost — guard it in code review.

**Never let `expect` types into public signatures.** `public expect class Foo` fragments your KDoc, your `.api` dumps, and your consumers' shared code.

---

# Phase 5 — Performance

## 5.1 The one idea everything follows from

Compose has three phases: **composition → layout → draw**. An effect that touches composition every frame is 10–100× more expensive than one touching only draw. Cost per frame, cheapest first:

1. **Layer property mutation** — `graphicsLayer` alpha/scale/rotation/translation. Cheapest; on Android it's a RenderNode property and the content isn't even redrawn.
2. **Draw invalidation** — re-run a `DrawModifierNode`.
3. **Placement invalidation** — re-place at a new offset.
4. **Measure invalidation** — expensive.
5. **Recomposition** — most expensive: re-run composables, allocate, diff, *then* all of the above.

**Rule: every effect operates at level 1–3, with zero recompositions.** That's the engineering claim the library is sold on, and §11.2 asserts it in CI.

## 5.2 Modifier.Node mechanics

```kotlin
private class ShimmerElement(
    private val spec: ShimmerSpec,
    private val enabled: Boolean,
) : ModifierNodeElement<ShimmerNode>() {
    override fun create() = ShimmerNode(spec, enabled)
    override fun update(node: ShimmerNode) = node.update(spec, enabled)  // mutate, never recreate
    override fun equals(other: Any?) =
        other is ShimmerElement && spec == other.spec && enabled == other.enabled
    override fun hashCode() = 31 * spec.hashCode() + enabled.hashCode()
    override fun InspectorInfo.inspectableProperties() {
        name = "shimmer"; properties["spec"] = spec
    }
}
```

If `equals` is wrong, `create()` runs on every recomposition, the animation restarts, and the effect visibly stutters. **This is the most common Modifier.Node bug**, it's invisible in code review, and it's why specs get hand-written `equals` plus a property-based test (§11.1).

```kotlin
private class ShimmerNode(
    private var spec: ShimmerSpec,
    private var enabled: Boolean,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode,
    LayoutAwareModifierNode {

    private var progress = 0f            // PLAIN var — not MutableState
    private var job: Job? = null
    private val cache = ShimmerBrushCache()

    override fun onAttach() { restart() }
    override fun onDetach() { job?.cancel() }

    private fun restart() {
        job?.cancel()
        if (!enabled || currentValueOf(LocalMotionPreference).reduceMotion) {
            progress = 0.5f; invalidateDraw(); return
        }
        job = coroutineScope.launch {
            while (isActive) {
                withInfiniteAnimationFrameNanos { nanos ->
                    progress = phaseOf(nanos, spec)   // derived, not accumulated
                    invalidateDraw()                  // ← draw only. No recomposition.
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        drawRect(
            brush = cache.brushFor(size, spec, progress, currentValueOf(LocalLayoutDirection)),
            blendMode = spec.blendMode,
        )
    }
}
```

Five things make this fast:

1. **`progress` is a plain `var`.** A `MutableState` would be read somewhere and recompose. Plain var + `invalidateDraw()` bypasses composition entirely.
2. **`withInfiniteAnimationFrameNanos`** is driven by the host `MonotonicFrameClock`: it stops when the window is backgrounded (free battery win), and becomes deterministic under `mainClock.autoAdvance = false`. Never use `delay()` loops or `System.nanoTime()` — untestable *and* not portable to Native.
3. **Phase derived from absolute time.** A dropped frame causes a skip, not permanent drift, and effects sharing a clock stay in sync.
4. **The brush is cached**, rebuilt only on size/density/direction/spec change. Allocating a `Brush.linearGradient` in `draw()` is 60 allocations/second per effect; at 20 rows that's 1200/second and a GC pause you will see in the frame graph — and Kotlin/Native's allocator is less forgiving here than the JVM's, so this matters *more* on iOS than the Android numbers suggest.
5. **`invalidateDraw()`, not `invalidateMeasurement()`.** Always reach for the narrowest invalidation that works.

## 5.3 `drawWithCache`

For anything involving a `Brush`, `Path`, `Paint`, or `ImageBitmap`: build in the cache block, mutate cheaply per frame.

```kotlin
Modifier.drawWithCache {
    val brush = Brush.linearGradient(colors, start, end)   // once per size change
    onDrawWithContent { drawContent(); drawRect(brush, alpha = animatedAlpha) }
}
```

Inside a node, delegate to a `CacheDrawModifierNode` rather than reimplementing caching. For an *animated* gradient the real trick is not rebuilding the brush at all — build a `ShaderBrush` once and animate its local matrix, which is pointer-cheap on both AGSL and Skia.

## 5.4 `graphicsLayer` — the free lunch

Anything expressible as alpha, scale, rotation, translation, `transformOrigin`, `shadowElevation`, `renderEffect`, or clip goes through `graphicsLayer`, because mutating those replays a cached render node instead of redrawing content.

```kotlin
Modifier.graphicsLayer {          // state read is DEFERRED into the block → no recomposition
    scaleX = scale.value; scaleY = scale.value; alpha = fade.value
}
```

Inside a node: `LayoutModifierNode` + `placeWithLayer(0, 0) { ... }`. `floating`, `pressScale`, `breathing`, `bounce`, `pulse`, `rotate3D`, `flip`, and gyro `tilt` are **all** implemented this way — no custom draw, essentially free.

`compositingStrategy` matters: `Offscreen` forces a real offscreen buffer (needed for `BlendMode.DstOut` tricks like `fadeEdges`, expensive); `ModulateAlpha` avoids it. Default `Auto`, opt into `Offscreen` only where blend modes require it, and document the cost.

For layer effects portably, use `androidx.compose.ui.graphics.layer.GraphicsLayer` (`rememberGraphicsLayer()`, `record { }`, `drawLayer()`) — the multiplatform-safe route to `renderEffect`, unlike `android.graphics.RenderEffect`.

## 5.5 Choosing an animation driver

| Driver | Use for | Avoid because |
|---|---|---|
| `withInfiniteAnimationFrameNanos` (in node) | **Default for continuous effects** — shimmer, floating, aurora, breathing | — |
| `Animatable<Float>` (in node) | Discrete, interruptible, spring — press, bounce, elastic, magneticDrag | — |
| `Transition` / `updateTransition` | Coordinated multi-property state change in a *composable* | Lives in composition; wrong layer for a modifier |
| `rememberInfiniteTransition` | App-level convenience | Produces `State` read in composition → recomposes. Fine for app code, wrong for this library |
| `snapshotFlow` | Bridging Compose state → coroutine at a boundary | Inside a node, `ObserverModifierNode.observeReads { }` invalidates without recomposing — strictly better for scroll |
| `delay` loops, `System.nanoTime()` | never | Not clock-driven, untestable, doesn't pause off-screen |

```kotlin
private val scale = Animatable(1f)
// onAttach:
coroutineScope.launch {
    interactionSource.interactions.collectLatest { i ->
        scale.animateTo(if (i is PressInteraction.Press) spec.scale else 1f, spec.animationSpec)
    }
}
// scale.value read inside the graphicsLayer block → deferred, no recomposition
```

`Animatable.animateTo` carries velocity across interruptions — exactly why hand-rolled press effects feel worse than system ones.

## 5.6 Scroll without recomposition

Naive parallax reads `state.firstVisibleItemScrollOffset` in a composable, recomposing the item every scroll frame. Correct version, in the node:

```kotlin
override fun onObservedReadsChanged() { invalidatePlacement() }

override fun MeasureScope.measure(m: Measurable, c: Constraints): MeasureResult {
    val p = m.measure(c)
    return layout(p.width, p.height) {
        var offset = 0
        observeReads { offset = (scrollProvider() * factor).roundToInt() }
        p.placeRelativeWithLayer(0, offset)   // placeRelative* = RTL-aware
    }
}
```

`observeReads` registers the read against this node, so a scroll change invalidates *placement of one node* rather than recomposing an item. `placeRelativeWithLayer` (not `placeWithLayer`) mirrors under RTL automatically.

## 5.7 Frame budget — and the iOS trap

- Android 60 Hz: **16.67 ms**. Android 120 Hz: **8.33 ms**.
- **iOS ProMotion: 8.33 ms.** `withInfiniteAnimationFrameNanos` fires at up to 120 fps on modern iPhones and iPads, so per-frame work has *half* the budget you'd assume from Android testing. Never hardcode 16 ms anywhere, and always profile on a ProMotion device — a shimmer that's comfortable on a 60 Hz Pixel can jank on an iPhone Pro.
- Target under 1 ms per effect. Publish measured numbers per effect at 360×64 dp and full-screen.

## 5.8 Particles

- **One node draws all particles.** Never one composable per particle.
- **Pool objects; store state in parallel `FloatArray`s**, not a `List<Particle>` of boxed objects. This matters considerably more on Kotlin/Native than on the JVM.
- Batch with `drawPoints(points, PointMode.Points, ...)` over N `drawCircle` calls.
- **Cap by measured frame budget, not by count** — measure `withFrameNanos` deltas and shed particles when over budget. Expose `ParticleSpec.maxFrameCostMillis`.
- Seed the RNG from the spec so screenshot tests are deterministic.

## 5.9 Skia notes (iOS)

- `drawIntoCanvas { it.nativeCanvas }` for `RuntimeEffect`, `Picture`, or blend modes Compose doesn't surface. Confine to `skikoMain`.
- Avoid `saveLayer` — allocates an offscreen surface. Prefer a shader that computes the composite, or `GraphicsLayer`.
- Shader compilation costs single-digit to tens of ms. Cache `RuntimeEffect` per `ShaderSource` at process level, and expose `Glint.warmUp()` for app startup — the difference between a visible hitch on first paint and none.
- Animate uniforms; never recreate the effect.
- `Picture` snapshot for expensive static content (a noise texture): render once, blit thereafter.

## 5.10 Stability & compiler discipline

- `@Immutable` on every spec, correct `equals`/`hashCode`.
- `List<Color>` in a spec is technically unstable to the compiler, but the `@Immutable` class contract is what matters. Document "do not mutate the list you pass in."
- Compose compiler metrics in CI; **fail the build if any public spec class becomes unstable**:
  ```kotlin
  composeCompiler { reportsDestination = layout.buildDirectory.dir("compose-reports") }
  ```
- Kotlin 2.x strong skipping remembers lambdas automatically — helpful for consumers, irrelevant to modifier `equals`. Don't rely on it.
- **Ship a baseline profile in the Android artifact** so consumers get AOT-compiled effect code on first run. There is no iOS equivalent needed — Native is already AOT.

## 5.11 Off-screen suspension

`AnimatedEffectNode` looks at the bounds of the node in the window. When they are empty it cancels the animation job, and it resumes on re-entry. A screen with 30 shimmering placeholders, 6 visible, should run 6 animations. `EffectSpec.pauseWhenOffscreen: Boolean = true`. Nobody does this and it's a real battery win — on mobile, where battery is the whole game, it's arguably a headline feature rather than an optimization.

No single callback is enough:

- `LayoutAwareModifierNode.onPlaced` reports every move, but only for a node that has a place.
- `UnplacedAwareModifierNode.onUnplaced` is the only news about a row that a lazy list takes away. The list keeps it attached for later, and its bounds never change again. A row that is prepared ahead was never placed, so an effect waits for its first place.
- `GlobalPositionAwareModifierNode.onGloballyPositioned` tells when such a row is back. The row is placed again then, but `onPlaced` does not reach an effect that stands before a layout modifier inside of it.

## 5.12 The performance contract (README)

- Zero recompositions per animation frame — asserted in CI.
- Zero allocations in steady-state `draw()` — asserted by microbenchmark.
- Published per-effect µs/frame at two reference sizes, on both a 60 Hz Android device and a ProMotion iPhone.
- Every effect degrades to a static state, never a crash or a blank.
- All animation clock-driven, therefore pausable, therefore testable.

## 5.13 Glass in another window

A menu, a popup and a dialog are windows of their own. Glass in there draws a layer that belongs to the page, and nothing tells that window when the layer changes.

- The glass looks again after every change of any state (`Snapshot.registerApplyObserver`), and after every frame of a Glint effect (`EffectFrames`), because effects change no state.
- When something only moves, Android redraws the first window that shows it and no other. So the glass has the page drawn again too, with all other glass on it. Without that, the page stands still next to an open menu on phones that draw with Vulkan. On phones that draw with OpenGL only the glass on the page does. To see it, open the menu some seconds after the page.
- It looks for two frames, because the page may be drawn after the window.

---

# Phase 6 — Compose Multiplatform (Android + iOS)

## 6.1 Safe in `commonMain`

Nearly everything you need:

| Area | Safe |
|---|---|
| Runtime | all of `androidx.compose.runtime` |
| Node API | `ModifierNodeElement`, `DrawModifierNode`, `LayoutModifierNode`, `PointerInputModifierNode`, `ObserverModifierNode`, `CompositionLocalConsumerModifierNode`, `LayoutAwareModifierNode`, `TraversableNode`, `SemanticsModifierNode` |
| Graphics | `Color`, `Brush`, `ShaderBrush`, `Path`, `Paint`, `BlendMode`, `ColorFilter`, `Matrix`, `TileMode`, `ImageBitmap`, `Outline`, `Shape` |
| Layer | `graphicsLayer`, `GraphicsLayer` + `rememberGraphicsLayer()`, `CompositingStrategy`, `TransformOrigin` |
| Draw | `drawBehind`, `drawWithContent`, `drawWithCache`, `Canvas`, `DrawScope`/`ContentDrawScope` |
| Layout | `layout`, `onSizeChanged`, `onPlaced`, `LayoutCoordinates` |
| Animation | all of `androidx.compose.animation.core` — `Animatable`, `AnimationSpec`, `spring`, `tween`, `keyframes`, `Easing`, `withFrameNanos`, `withInfiniteAnimationFrameNanos`, `AnimatedVisibility`, `Enter`/`ExitTransition` |
| Pointer | `pointerInput`, `awaitPointerEventScope`, `MutableInteractionSource` |
| Text | `TextStyle(brush = ...)`, `AnnotatedString`, `TextLayoutResult`, `rememberTextMeasurer`, `drawText` |
| Foundation | `Canvas`, `scrollable`, `LazyListState`, `ScrollState`, `OverscrollEffect` |
| Kotlin | `kotlin.time.Duration`, `kotlin.math`, `kotlinx.coroutines`, `Random(seed)` |

## 6.2 Not portable

| Not portable | Why | Instead |
|---|---|---|
| `android.graphics.RenderEffect` | Android 31+, platform type | `GraphicsLayer.renderEffect` (common), with fallback |
| `android.graphics.RuntimeShader` | Android 33+, AGSL | `expect`/`actual` in `glint-shader` |
| `org.jetbrains.skia.*` | Skiko only | confine to `skikoMain` |
| `Paint.asFrameworkPaint()` | different type per platform | stay in Compose `Paint`; drop to native only inside platform source sets |
| `LocalContext`, `LocalView`, `LocalConfiguration` | Android-only | `LocalDensity`, `LocalWindowInfo`, `LocalLayoutDirection` |
| `SensorManager`, `CoreMotion` | platform | `glint-sensors` |
| `Settings.Global`, `UIAccessibility` | platform | `resolveMotionPreference()` |
| `View`, `Bitmap`, `painterResource(Int)` | Android | `compose.components.resources`, or take `ImageBitmap`/`Painter` as a parameter |
| `java.*`, threads, reflection, `System.nanoTime()` | JVM-only; Kotlin/Native lacks them | stdlib + coroutines only |

`Modifier.blur` deserves special mention: callable from `commonMain`, works on iOS, and **silently does nothing on Android below 31**. That is exactly the class of trap the degradation matrix exists to catch. Never call it without a declared fallback.

## 6.3 Platform notes

**Android** — Two cliffs drive everything: 31 (`RenderEffect`/blur) and 33 (`RuntimeShader`/AGSL). `minSdk 21`. Because Android is now half your surface and the large majority of your installs, **design the fallbacks first and the shader second** for any effect where they differ. Ship a baseline profile in the AAR.

**iOS** — Full skiko: shaders and blur work on every supported device, so iOS is your fidelity showcase and the platform your demo videos should be shot on. Three specific hazards:
- **ProMotion halves your frame budget** (§5.7).
- **Reduced motion must be observed, not read once** — `UIAccessibility.isReduceMotionEnabled` plus the change notification.
- **Kotlin/Native memory behaviour** punishes per-frame allocation harder than the JVM does. The brush-caching discipline in §5.2 is not optional on iOS.
- Sensor and haptic APIs (`CoreMotion`, `UIFeedbackGenerator`) need main-thread awareness and correct lifecycle teardown; leaked `CMMotionManager` updates are a battery bug that won't show up in any test.

**Deferred (Desktop, Web)** — Not supported, and say so plainly in the README rather than leaving people to discover it from a Gradle error. State the intent: "Desktop and Web are architecturally supported but not published; the library is ~95% `commonMain` with five `internal expect` declarations. Contributions welcome." That's a credible claim precisely because §4.4 makes it true.

---

# Phase 7 — Documentation

## 7.1 README (order matters — most readers stop after the hero)

```markdown
<h1 align="center">Glint</h1>
<p align="center">Beautiful, 60fps effects for Compose on Android and iOS.</p>
<p align="center">
  [Maven Central] [License] [Kotlin] [CMP] [Platforms: Android | iOS] [API docs]
</p>

<!-- HERO: one 8-second recording, ≤ 3 MB. Shot on iOS (best fidelity),
     showing a screen that looks like a product — not a grid of demos. -->

## Install
    implementation("io.github.isllamm:glint:0.1.0")

## 30 seconds
    Box(Modifier.size(200.dp, 24.dp).skeleton().shimmer(enabled = isLoading))

## Why
- **Android and iOS from one codebase** — ~95% commonMain.
- **Zero recompositions** — effects animate in the draw/layer phase. [Proven in CI →]
- **Mobile-native** — gyroscope depth and haptic feedback, not desktop effects on touch.
- **Accessible** — honours OS reduced-motion on both platforms. RTL-correct.
- **Honest** — a [degradation matrix →] for every Android API-level fallback.

## Effects            <!-- category tables: name | preview | one line | Android/iOS -->
## Performance        <!-- benchmark table, 60Hz Android + ProMotion iPhone -->
## Degradation matrix
## Recipes            <!-- loading list · glass nav bar · gyro hero card · premium card -->
## FAQ
## Compatibility
## Contributing · License
```

Specifics that matter more than they sound:

- **Previews:** generate WebP/APNG from the screenshot-test harness in CI, so previews can never drift from behaviour. Host them in a separate assets repo or a `docs` branch so the main repo stays fast to clone. Hero recording under 3 MB or GitHub mobile drops it.
- **Shoot demos on iOS, ship fallback screenshots for Android.** Do not show a shader effect in the hero and then let an Android 12 user discover the gradient fallback. Show both, side by side, labelled. Turning your weakest point into a visible feature is far better than having it reported as a bug.
- **Compatibility table is mandatory** — CMP version skew is the #1 support burden for any CMP library:

  | Glint | Kotlin | Compose Multiplatform | Android minSdk | iOS |
  |---|---|---|---|---|
  | 0.1.x | 2.x | 1.8.x | 21 | 13+ |

- **FAQ that answers what you'll actually be asked:** Why is blur missing on Android 11? Why does the aurora look flat on my Android 12 test device? Does it work with Material 2 / no design system? Is desktop coming? Does it increase app size? Does the gyro effect drain battery? How do I disable all effects globally (tests, low-end devices)? Is `Modifier.shimmer()` safe inside `LazyColumn`? Why not just use Lottie?

## 7.2 Docs site

MkDocs Material + Dokka HTML, published to GitHub Pages by CI on release.

```
Getting started · Effects (by category) · Guides (performance, accessibility,
RTL, degradation & fallbacks, gyro & battery, haptics, theming, testing your effects)
· API reference (Dokka) · Migrating from Accompanist Placeholder · Contributing
```

Two pages nobody writes, both of which earn goodwill and double as contributor recruitment: **"How Glint achieves zero-recomposition animation"** and **"Testing animations in Compose Multiplatform."**

**The degradation matrix must be generated** from the same `EffectCapability` registry the runtime uses, with a test asserting docs match the registry. A hand-maintained matrix is a lie waiting to happen.

## 7.3 Demo distribution (replacing the wasm playground)

Since §0.3 drops the browser playground, the demo app carries the whole "try it" burden:

- **iOS: TestFlight public link.** Put it in the README badge row.
- **Android: Play internal testing track + a direct APK on GitHub Releases.**
- Per-effect **live parameter panels** in the gallery — sliders for every spec field. This is what made the playground valuable, and it works just as well in a native demo.
- A **"fallback mode" toggle** that forces `ShaderSupport.Unsupported`, so anyone can see the Android 12 experience on any device. Also your fastest way to review fallback quality.

---

# Phase 8 — Branding

## 8.1 Name

Drop "Compose Effects" — it collides semantically with `LaunchedEffect`/`SideEffect`, so people searching for help with those land on your docs, and `compose-effects` will be one of forty near-identical repos.

| Name | For | Against |
|---|---|---|
| **Glint** | Short, evokes shimmer, memorable, verbs well, pronounceable across languages | check GitHub/Maven/npm/domain |
| **Sheen** | Same virtues, softer | less energetic |
| **Facet** | Many surfaces of one gem — good for a multi-effect library | less motion-connoting |
| **Verve** | Energy, motion, taste | abstract |
| **Lustre** | Premium, tactile | Luster/Lustre spelling split |

Avoid: Prism, Aura, Halo, Flux, Lumen, Gleam — all heavily taken in software. **Recommendation: Glint**, after an availability sweep across GitHub org, Maven coordinate, domain, npm, and a plain search for "Glint Kotlin".

## 8.2 Coordinates

- **GitHub org:** `glint-compose` (or `glintkt`). An org, not a personal account — signals longevity, and lets you add maintainers without transferring ownership.
- **Package / groupId:** `dev.glint.compose.*` **only if you own `glint.dev`** — Maven Central requires proving domain ownership for a custom groupId. Otherwise use `io.github.<username>` (instant approval via the Central Portal) and migrate later. Never anything under `androidx.*` or `com.google.*`.
- **Artifacts:** `io.github.isllamm:glint`, `:glint-core`, `:glint-loading`, …, `:glint-bom`.
- **Site:** `glint.dev` — landing page, `/docs`, TestFlight and APK links.

## 8.3 Visual identity

A mark and a logotype. **Skip the mascot:** a character costs illustration time better spent on the shader layer, ages badly, and reads as clutter next to Compose's own visual language. Put the personality in the demo app's copy, not in a cartoon.

**Mark:** a rounded square (the Compose surface) crossed by a single diagonal light sweep at **20°** — the default `ShimmerSpec.angle`. The sweep's negative space resolves into a "G". Legible at 16 px, works in one colour, and literally depicts the flagship effect.

**Palette** — dark-first, two hues, nothing decorative:

| Token | Hex | Use |
|---|---|---|
| `ink` | `#0A0B0F` | background |
| `surface` | `#141821` | cards, code blocks |
| `line` | `#232A38` | borders |
| `text` | `#E6E9F2` | primary text |
| `muted` | `#8A93A6` | secondary text |
| `primary` | `#7C8CFF` | links, accents |
| `glint` | `#FFCB6B` | the sweep — logo and highlights only |
| `ok` | `#5EE6A8` | ✅ in matrices |

**Type:** geometric sans for headings, JetBrains Mono for code — Kotlin ecosystem convention.

**Taglines:**
- *Beautiful, 60fps effects for Compose on Android and iOS.* (primary — descriptive, SEO-usable)
- *Effects that hold sixty frames.* (site hero)
- *One dependency. Both stores. No dropped frames.*

Note the deliberate absence of "multiplatform" as a headline. Your audience is mobile teams; "Android and iOS" is more concrete and more searchable than the abstraction.

---

# Phase 9 — Roadmap

Cutting two platforms and ~10 effects compresses this substantially — roughly 5–6 months to 1.0 at steady part-time pace, against 8–10 for the 4-platform plan. Halve if full-time.

### v0.1 — Walking skeleton (~4–5 weeks)
**One effect, all the way through the pipe, before any breadth.**
Core node infrastructure, `EffectClock`, `MotionPreference` on Android + iOS, `EffectSpec` base, capability registry. Effects: `shimmer`, `skeleton`, `pulse`, `breathing`, `pressScale`, `floating`, `animatedGradient`. Both targets building. CI green. Published to Maven Central. Docs site live. Recomposition-count test passing. Everything `@ExperimentalGlintApi`.

*Ship criterion: a stranger adds one dependency, writes one line, and sees a shimmer on a real iPhone.*

### v0.2 — Shader layer (~4 weeks)
`glint-shader`: AGSL/SkSL abstraction, `RuntimeEffect` caching, `Glint.warmUp()`, `ShaderSupport` detection, and **designed fallbacks with equal care to the shaders**. Effects: `meshGradient`, `aurora`, `noise`. Generated degradation matrix. Golden-test harness (§11.3). Demo app fallback-mode toggle.

### v0.3 — Interaction & scroll (~3 weeks)
`glint-interaction`: `pressDepth`, `bounce`, `elastic`, `shake`, `dragTilt`, `magneticDrag`, `touchSpotlight`. `glint-scroll`: `parallax`, `fadeEdges`, `revealOnScroll`, `stretchOverscroll`, `stickyScale`. Off-screen suspension. First macrobenchmark numbers, plus ProMotion frame timing.

### v0.4 — The mobile dividend (~3 weeks)
`glint-sensors`: gyro `tilt`, `depthParallax`, with rate limiting, low-pass filtering, off-screen suspension, and automatic touch fallback on gyro-less devices. `glint-haptics`: `hapticPress` and haptic-coupled interaction specs. **This is the release that differentiates the library** — give it its own blog post and demo video.

### v0.5 — Surface, text, presets · API freeze candidate (~4 weeks)
`glint-surface`: `glow`, `borderGlow`, `spotlightBorder`, `softShadow`, `flip`, `rotate3D`, `glass`, `kenBurns`. `glint-text` with grapheme-correct `typewriter`, `waveText`, `gradientText`. Transition factories. `EffectPreset` layer. `glint-material3`, `glint-testing`, `glint-bom`. Binary-compatibility validator enabled. Full RTL + reduced-motion + battery audit. **Public API review — last chance to rename anything.**

### v1.0 — Stable (~3 weeks after 0.5 settles)
`@ExperimentalGlintApi` removed from core, loading, interaction, scroll, sensors, haptics, surface, text. Semver commitment begins, BCV enforced. Baseline profiles shipped. Published benchmarks with methodology. Docs complete. Launch: blog post, Android Weekly, Kotlin Weekly, r/androiddev, Kotlin Slack `#compose` and `#multiplatform`. ~40 effects.

*Do not ship 1.0 until at least one non-trivial external app runs 0.5 in production on both stores.* One real user finds more API problems than a month of self-review.

### v2.0 — Reach and tooling
`glint-particles` (pooled, budgeted). Effect composition/sequencing DSL. Public custom-shader authoring API. **Desktop + Web targets** — cheap by then if §0.4 was respected, and worth doing once the mobile library has traction, because that's when the wasm playground pays for itself. Possible breaking cleanup informed by a year of real use.

### Future ideas (park; don't scope)
Shader-graph editor exporting Kotlin · IDE plugin with live effect preview · Figma plugin → `EffectPreset` export · adaptive quality tiers auto-degrading from measured frame cost on low-end devices · community effects gallery with a contribution path.

---

# Phase 10 — Open Source Operations

## 10.1 License

**Apache 2.0**, not MIT. The explicit patent grant is why every androidx and Google-adjacent library uses it, and it's what lets corporate legal approve adoption without a review cycle. Add `NOTICE`; enforce per-file headers with Spotless.

## 10.2 Contribution strategy

- **DCO, not a CLA.** A CLA adds a signing step that kills drive-by contributions and buys nothing unless you plan to relicense. Enforce `Signed-off-by` in CI.
- `CONTRIBUTING.md` must contain the **"Anatomy of an effect"** guide: element + node + spec + capability declaration + Android fallback + tests + docs entry + demo page. Eight required pieces. Without this, every external effect PR arrives half-finished and you become a rewriting service.
- **Seed 10+ real `good first issue`s before launch.** This is the difference between stars and contributors.
- Issue templates: Bug (platform, Android API level, CMP version, minimal repro required), Effect request (reference video + a platform-feasibility question), Questions → Discussions.
- `CODEOWNERS`, `SECURITY.md`, `CODE_OF_CONDUCT.md` (Contributor Covenant).
- **Publish a non-goals list in the README:** "Not a design system. Not a component library. Not an image loader. Not a Lottie replacement. Not desktop/web — yet." Saves dozens of declined PRs and the ill will they generate.

## 10.3 CI/CD (GitHub Actions)

```
pr.yml         ubuntu:  android + apiCheck + detekt + spotless + unit tests + DCO
               macos:   iOS compile + simulator tests (COMPILE-ONLY on drafts)
               concurrency: cancel-in-progress
golden.yml     ubuntu:  Roborazzi (Android) + gated JVM harness (§11.3); posts diff images
benchmark.yml  nightly macrobenchmark, trend-tracked
publish.yml    tag → Central Portal (signed) + GitHub Release + TestFlight/Play upload
snapshot.yml   main push → snapshot repo
docs.yml       release → Dokka + MkDocs → GitHub Pages
renovate.json  grouped weekly dependency PRs
```

**The macOS runner is now your CI cost centre.** iOS is 50% of your matrix instead of 25%, and macOS minutes bill at roughly 10× Linux. Mitigations that matter: compile-only on draft PRs, full simulator tests on ready-for-review and on `main`, aggressive Gradle caching via `gradle/actions/setup-gradle`, and never put lint or docs work on the macOS job. Keep PR CI under 10 minutes or contributor velocity dies.

## 10.4 Quality gates

| Tool | Role | Notes |
|---|---|---|
| **Spotless + ktlint** | formatting, license headers | one tool for format; auto-fixable |
| **Detekt** | smells, complexity | KMP needs `detektMetadataMain` for common code; use a `detektAll` aggregate |
| **binary-compatibility-validator** | ABI freeze | `apiDump` committed, `apiCheck` in CI. Use a version with **klib ABI validation** so the iOS ABI is covered, not just the JVM |
| **Explicit API mode** | no accidental public API | `explicitApi()`, strict |
| **Compose compiler reports** | stability regressions | fail the build if a public spec becomes unstable |
| **Kover** | coverage | informational; do not gate on a percentage |

## 10.5 Versioning & releases

- **Semantic versioning**, with BCV as the enforcement mechanism rather than your memory.
- **Pre-1.0 rule, stated publicly:** minors may break, patches never do.
- **`@ExperimentalGlintApi`** opt-in annotation; nothing graduates in under one minor release. Use it liberally — *stable* is a promise you keep for years.
- **Conventional Commits**, enforced on PR titles (squash merges make the PR title the commit).
- **`release-please`** or `git-cliff` generates changelog and version bump from history. Manual changelogs rot.
- GPG signing from an in-memory key in repository secrets; never a keyring in the repo.
- Publish via **`vanniktech/gradle-maven-publish-plugin`** — it handles KMP's multi-artifact layout and the Central Portal correctly, which hand-rolled `maven-publish` config famously does not. Legacy OSSRH endpoints are retired; check your plugin version targets the Portal.
- **Verify the gated golden target is excluded from publication** before your first release — an accidentally published `glint-core-golden` artifact is permanent.
- Version catalog as single source of truth; `glint-bom` so consumers align modules with one entry.
- CMP compatibility policy in writing: current minor and one behind, no more. Say so in the README so the expectation is set before the issue is filed.

---

# Phase 11 — Testing

The testing strategy *is* the credibility. "Zero recomposition, 60fps" is marketing until CI asserts it.

## 11.1 Unit tests (`commonTest`)

- **Spec equality — the highest-value test in the project.** Property-based: for every spec class, any two instances differing in exactly one field must be unequal, and equal instances must share a `hashCode`. A missed field in a hand-written `equals` causes silent node recreation and visible stutter, and it is invisible in code review.
- Phase math: `phaseOf(nanos, spec)` monotonic within a cycle, wraps correctly, drift-free across 10⁶ frames.
- RTL mirroring: a 20° sweep in LTR equals its mirrored equivalent in RTL.
- `MotionPreference`: `reduceMotion = true` ⇒ every effect reports a static target state.
- **Capability completeness:** iterate every registered effect and fail if any Android API tier or iOS entry is undeclared. This is what keeps the generated matrix honest.
- Grapheme segmentation for `typewriter` against Arabic, Devanagari, and emoji ZWJ sequences.
- Gyro filter math: low-pass output bounded, no NaN on a zero-magnitude sample.

## 11.2 Compose UI tests (`commonTest` via `runComposeUiTest`)

Determinism is the whole game:

```kotlin
@Test fun shimmerAnimatesWithoutRecomposing() = runComposeUiTest {
    var compositions = 0
    mainClock.autoAdvance = false
    setContent { compositions++; Box(Modifier.size(100.dp).shimmer()) }
    val baseline = compositions
    repeat(60) { mainClock.advanceTimeByFrame() }
    assertEquals(baseline, compositions)        // ← the flagship assertion
}
```

`autoAdvance = false` plus `advanceTimeByFrame()` makes clock-driven animation exactly reproducible — which is precisely why §5.5 forbids `delay` loops and `System.nanoTime()`. Untestable animation and badly-behaved animation share a root cause.

Also cover: node reuse across recomposition with an equal spec (assert the animation didn't restart); `enabled` toggling without teardown; touch-driven effects via `performTouchInput`; off-screen suspension actually cancelling the job; semantics unaffected (a shimmer must not alter the accessibility tree).

Run these on **both** Android (JVM/Robolectric) and the iOS simulator. The iOS run is slower and needs the macOS runner, so gate it to ready-for-review PRs and `main`.

## 11.3 Golden screenshot tests — keeping the cheap gate without shipping desktop

In the 4-platform plan, desktop JVM was the primary visual gate: `ImageComposeScene` renders offscreen to an `ImageBitmap` on cheap Linux CI. Dropping desktop appears to cost you that — Android goldens plus manual iOS review is a real regression, and it's exactly the wrong gate to lose in the release where you add a shader layer.

**The fix: a gated, unpublished JVM target used only for golden tests.** Desktop JVM Compose and iOS are both skiko-backed, so a JVM harness exercises the same `skikoMain` Skia rendering path your iOS users get — on a Linux runner, in seconds, with no simulator.

```kotlin
// build-logic/glint.golden.gradle.kts
if (providers.gradleProperty("glint.golden").isPresent) jvm("golden")
// goldenMain dependsOn skikoMain — same SkSL code path as iOS
```

- **Gated by a Gradle property** so normal builds and — critically — *publication* never see it. The golden CI job always runs it, so it can't rot silently.
- **Not pixel-identical to iOS** — anti-aliasing, gamma, and text rasterization differ. Don't chase that; it will burn weeks. It reliably catches the class of bug that matters: shader fails to compile, brush geometry wrong, phase math wrong, RTL mirroring wrong.
- **Verify publication exclusion before the first release** (§10.5).

The full picture:

| Path | Tool | Runner | Role |
|---|---|---|---|
| Android + fallbacks | Roborazzi (Robolectric, JVM) | ubuntu | Primary Android gate; test every API tier via `@Config(sdk = [...])` |
| Skia (proxy for iOS) | gated `jvm("golden")` + `ImageComposeScene` | ubuntu | Primary shader/Skia gate |
| iOS actual | demo app + manual review | — | Fidelity review, release checklist |

Don't build iOS-simulator golden infrastructure until someone volunteers to own it. An unmaintained flaky screenshot job is worse than none, because contributors learn to ignore red CI.

Determinism prerequisites, all mandatory: fixed density, fixed size, seeded RNG, frozen clock, and a **bundled test font** — never a system font. Capture at t = 0%, 25%, 50%, 75% of the cycle. CI posts diff images as a PR comment; golden changes require explicit review. **Reuse these captures to generate README and docs previews** so documentation can't drift from behaviour.

## 11.4 Benchmarks

- **Macrobenchmark (Android, real device):** `FrameTimingMetric` on a `LazyColumn` of 100 rows, with the effect vs. without. Report P50/P90/P99 frame duration and jank percentage. This is the number in the README.
- **Microbenchmark (`androidx.benchmark`):** node create/update cost, and **zero allocations in steady-state `draw()`** — assert it, don't hope.
- **iOS timing:** there's no macrobenchmark equivalent, so instrument the demo app with a `withFrameNanos` frame-time HUD and record on a ProMotion device as part of the release checklist. Manual, but it's the only way you'll catch the 8.3 ms budget problem (§5.7), and it must be a checklist item rather than good intentions.
- **Trend tracking:** nightly, results committed to a `benchmarks` branch, regression >10% auto-opens an issue. A one-off number is a press release; a trend is engineering.
- Publish the methodology — device, API level, size, CMP version — or the numbers mean nothing.

## 11.5 Cross-platform verification in CI

- Every module compiles for Android + iOS on every PR. Compilation is the cheapest cross-platform test and catches the large majority of KMP mistakes.
- **Every bundled shader compiles on every platform in CI** (§12, Milestone 4). A shader that fails to compile at runtime is a blank screen for your user, and it will not show up in a unit test.
- `demo/shared` builds for both platforms — the integration test that matters most, since it's the path every user takes.
- `apiCheck` including klib ABI.

---

# Phase 12 — Implementation TODO, in order

Ordering principle: **walking skeleton before breadth.** One effect, both platforms, published to Maven Central, documented, tested — *before* the second effect. Libraries die by writing 40 effects and then discovering that iOS publishing or the recomposition story is broken.

## Milestone 0 — Foundations

- [ ] Name availability sweep; register GitHub org + domain
- [ ] Repo init: Apache 2.0 `LICENSE`, `NOTICE`, README stub, `.gitignore`, `.editorconfig`
- [ ] `gradle/libs.versions.toml` — Kotlin, CMP, AGP, coroutines, test libs
- [ ] `build-logic` included build: `glint.kmp`, `glint.compose`, `glint.android`, `glint.lint`, `glint.publish`
- [ ] Targets wired: `androidTarget`, `iosX64/iosArm64/iosSimulatorArm64`
- [ ] **`skikoMain` intermediate source set**, verified with a trivial `internal expect`/`actual` — do this now even though iOS is its only child (§0.4)
- [ ] `explicitApi()` strict; Compose compiler reports wired
- [ ] Spotless + ktlint + license headers; Detekt with KMP metadata
- [ ] `pr.yml`: ubuntu + macos matrix, green on an empty project
- [ ] `docs/` MkDocs skeleton + Dokka, building locally
- [ ] `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, issue/PR templates, `CODEOWNERS`, DCO check

## Milestone 1 — `glint-core`

- [ ] `EffectSpec` marker + the hand-written-`equals` convention documented in CONTRIBUTING
- [ ] `internal AnimatedEffectNode` base handling clock subscription, lifecycle, `pauseWhenOffscreen`, and reduced-motion resolution — so every effect gets correct behaviour by default rather than by discipline
- [ ] `EffectClock`: `withInfiniteAnimationFrameNanos` wrapper + drift-free `phaseOf()`
- [ ] `MotionPreference` + `LocalMotionPreference` + `internal expect resolveMotionPreference()`
  - [ ] Android: `Settings.Global.ANIMATOR_DURATION_SCALE`, observed for changes
  - [ ] iOS: `UIAccessibility.isReduceMotionEnabled` + change notification (**not** a one-time read)
- [ ] `EffectCapability` registry — single source of truth for the generated matrix
- [ ] `BrushCache` / `PathCache`, invalidating on size, density, layout direction, and spec
- [ ] `MotionDefaults`: springs and easings, tuned once, reused everywhere
- [ ] Unit tests: property-based spec equality, phase math, RTL mirroring, motion resolution
- [ ] `apiDump` committed; `apiCheck` enforced

## Milestone 2 — The vertical slice (`shimmer`, end to end)

- [ ] `ShimmerSpec` + `ShimmerDefaults`, hand-written `equals`/`hashCode`/`copy`
- [ ] `ShimmerElement` + `ShimmerNode` (`DrawModifierNode`, `CompositionLocalConsumer`, `LayoutAware`)
- [ ] RTL-correct sweep; reduced-motion static state; `enabled` toggle without teardown
- [ ] `Modifier.skeleton(shape)` companion
- [ ] `ShimmerGroup` with a shared clock via `TraversableNode` — get this in early; it constrains the node design
- [ ] **Recomposition-count test** — 60 frames, 0 recompositions
- [ ] Roborazzi goldens (Android) at 4 phase points
- [ ] Microbenchmark: zero allocations in steady-state `draw()`
- [ ] `demo/shared` gallery scaffold + shimmer page with live parameter sliders; running on Android and iOS
- [ ] GPG in-memory signing; POM metadata; publish config
- [ ] **Publish `0.1.0-alpha01` to Maven Central and consume it from a scratch app on Android *and* iOS.** Now, not later — publishing is where KMP projects discover structural problems.
- [ ] Shimmer docs page, generated previews, `docs.yml` deploying to Pages

*If you get here, the project is real. Most don't.*

## Milestone 3 — Fill out v0.1

- [ ] `pulse`, `breathing`, `floating` (`graphicsLayer` only — no custom draw)
- [ ] `pressScale` with `Animatable` + nullable `interactionSource`
- [ ] `animatedGradient` (no shader — the cheapest premium win)
- [ ] Off-screen suspension via `onPlaced`, with a test proving job cancellation
- [ ] `glint` aggregator module
- [ ] README v1: hero recording (shot on iOS), install, why, effect table
- [ ] TestFlight + Play internal testing pipelines for the demo app
- [ ] Seed 10+ `good first issue`s
- [ ] **Release 0.1.0**

## Milestone 4 — Shader layer (`glint-shader`)

- [ ] `ShaderSource` (SkSL + optional AGSL variant), `ShaderUniforms`, `ShaderSupport`, `ShaderFallback`
- [ ] `internal expect class RuntimeShaderProgram`
  - [ ] `androidMain`: `RuntimeShader`, SDK 33 guard, `ShaderBrush`
  - [ ] `skikoMain`: `org.jetbrains.skia.RuntimeEffect.makeForShader` → `ShaderBrush`
- [ ] Dialect shim for AGSL/SkSL deltas
- [ ] **CI test compiling every bundled shader on every platform** — a runtime compile failure is a blank screen for the user
- [ ] Process-level `RuntimeEffect` cache + `Glint.warmUp()`
- [ ] `Modifier.shaderEffect(...)` with fallback wiring
- [ ] **Design the Android <33 fallbacks with equal care to the shaders** — budget real design time here, this is half your install base
- [ ] `glint-background`: `meshGradient`, `aurora`, `noise` + fallbacks
- [ ] Gated `jvm("golden")` harness + `ImageComposeScene` goldens (§11.3); verify publication exclusion
- [ ] Demo app **fallback-mode toggle** forcing `ShaderSupport.Unsupported`
- [ ] Generated degradation matrix page + test asserting docs match the registry
- [ ] **Release 0.2.0**

## Milestone 5 — Interaction & scroll

- [ ] `glint-interaction`: `pressDepth`, `bounce`, `elastic`, `shake`/`wiggle`, `dragTilt`, `magneticDrag`, `touchSpotlight`
- [ ] `glint-scroll`: `parallax` (`ObserverModifierNode` + `placeRelativeWithLayer`), `fadeEdges`, `revealOnScroll`, `stretchOverscroll`, `stickyScale`
- [ ] Touch UI tests; RTL tests for every directional effect
- [ ] First macrobenchmark numbers in the README + a ProMotion frame-time pass on a real iPhone
- [ ] **Release 0.3.0**

## Milestone 6 — The mobile dividend

- [ ] `glint-sensors`: `internal expect class TiltSensor` (`SensorManager` / `CoreMotion`)
  - [ ] Rate limit to ~50 Hz; low-pass filter (raw gyro looks cheap)
  - [ ] Suspend on off-screen and on app background; verify no leaked `CMMotionManager` updates
  - [ ] **Automatic fallback to `TiltSource.Touch` on gyro-less devices**
- [ ] `Modifier.tilt(source)`, `depthParallax` (multi-layer)
- [ ] `glint-haptics`: `internal expect class HapticEngine`; `hapticPress`; haptic-coupled interaction specs
- [ ] Battery audit: measure sensor cost with and without suspension
- [ ] Blog post + demo video — **this is your differentiation release**
- [ ] **Release 0.4.0**

## Milestone 7 — Surface, text, presets, freeze candidate

- [ ] `glint-surface`: `glow`, `borderGlow`, `spotlightBorder`, `softShadow`, `flip`, `rotate3D`, `glass`, `kenBurns`
- [ ] `glint-text`: `gradientText`, `animatedGradientText`, `typewriter` (grapheme-safe), `scramble`, `waveText`, `shinyText`, `neonText`
- [ ] Transition factories: `blurFadeIn`, `scaleBlurOut`, `revealCircular`, `staggeredChildren`
- [ ] `EffectPreset` layer (`SpatialCard`, `GlassPanel`, `LinearCard`, …)
- [ ] `glint-material3`, `glint-bom`, `glint-testing`
- [ ] BCV **with klib ABI** enabled and enforced
- [ ] Full audit: RTL (with an Arabic demo screen), reduced motion, semantics, battery, every capability declaration
- [ ] **Public API review** — read every public symbol aloud; last chance to rename
- [ ] **Release 0.5.0**, and recruit 2–3 real apps to run it in production on both stores

## Milestone 8 — v1.0

- [ ] Fix everything the production users found (there will be more than you expect)
- [ ] Remove `@ExperimentalGlintApi` from all shipped modules
- [ ] Baseline profiles in the Android artifact
- [ ] Published benchmarks + methodology; nightly trend tracking with auto-issue on regression
- [ ] Docs complete: performance, accessibility, RTL, degradation, gyro/battery, testing, Accompanist migration
- [ ] Launch: blog post ("How Glint achieves zero-recomposition animation in Compose"), Android Weekly, Kotlin Weekly, r/androiddev, Kotlin Slack
- [ ] **Release 1.0.0**

## Milestone 9 — v2.0

- [ ] `glint-particles` (pooled `FloatArray` state, frame-budget capping, seeded RNG)
- [ ] Effect composition/sequencing DSL
- [ ] Public custom-shader authoring API
- [ ] **Desktop + Web targets** — should be days, not weeks, if §0.4 held. Then the wasm playground finally pays for itself
- [ ] Community effects gallery with a contribution path

---

## Risks, named

| Risk | Why it kills projects | Mitigation |
|---|---|---|
| **Android fallbacks treated as an afterthought** | Now half your surface and most of your installs; a flat-looking aurora on Android 12 reads as a broken library | Design fallbacks alongside shaders (M4); demo-app fallback toggle; goldens per API tier |
| **macOS CI cost and slowness** | iOS is 50% of the matrix at ~10× the price; slow PR CI drives contributors away | Compile-only on drafts, full iOS tests on ready-for-review; aggressive caching; keep PR CI under 10 min |
| **Losing the cheap visual gate** | Shader regressions land silently and ship | Gated `jvm("golden")` harness (§11.3), in place *before* the shader layer |
| **ProMotion frame budget** | Effects tuned on a 60 Hz Pixel jank on an iPhone Pro; discovered by users | 8.3 ms as the design target; manual ProMotion pass on every release checklist |
| **Gyro battery drain** | One bad review about battery undoes a lot of goodwill | Rate limit, low-pass, suspend off-screen and on background; measured battery audit at M6 |
| **Scope collapse** — 40 half-finished effects | No single effect is trustworthy, so nobody adopts | Vertical slice first; 7 effects at 0.1 |
| **CMP version churn** | Breaks on every CMP release; support burden compounds | Narrow stated support window; compile-both-targets on every PR |
| **Accidentally publishing the golden target** | Permanent junk artifact on Maven Central | Property-gated target; verify before first release |
| **Maintainer burnout** | The overwhelmingly common ending | Automate releases; seed `good first issue`s; write "anatomy of an effect" so contributions arrive complete; publish non-goals to decline PRs cleanly |
| **Performance claims unproven** | The one thing you're selling; one jank report destroys it | Recomposition test + allocation benchmark in CI from Milestone 2 |

## The first two weeks, concretely

1. Name sweep, GitHub org, domain.
2. Empty repo. Two targets. `skikoMain`. Green CI on both runners. Nothing else.
3. `glint-core`: `AnimatedEffectNode`, `EffectClock`, `MotionPreference` (both platforms).
4. `shimmer`.
5. The recomposition test.
6. Publish `0.1.0-alpha01`; consume it from a throwaway iOS app on a real device.

If step 6 works by the end of week two, everything after it is a matter of volume.
