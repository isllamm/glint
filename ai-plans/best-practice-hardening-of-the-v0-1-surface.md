# Fix Plan — Best-Practice Hardening of the v0.1 Surface

## Source

Ad-hoc request ("best practice impl for this lib"), 2026-08-02, following the build-repair
pass that took the Milestone 0–3 skeleton from never-compiled to green on Android, iOS,
unit tests, detekt and `apiCheck`.

Scope: the code that exists today (`glint-core`, `glint-loading`, `glint-interaction`,
`glint`). Not the v0.2+ roadmap.

## Problem

The library now compiles and its three tests pass, which means the *build* is trustworthy.
The *code* is not yet, in three specific ways:

1. One of the five README USPs — "Accessible by default. OS reduced-motion honoured on both
   platforms" — **does not work at runtime**. Both platform `actual`s are correct, the
   provider is correct, and the effect still ignores the setting.
2. Two public API signatures will need breaking changes later if they ship as-is, and
   everything is `@ExperimentalGlintApi` right now, which is the cheapest moment to fix them.
3. Three tests that `DESIGN.md` §11.1 names explicitly do not exist — and the missing
   motion-preference test is exactly the one that would have caught (1).

These are worth fixing before 0.1.0 because a library's first release sets its ABI and its
credibility, and the accessibility claim is one users cannot verify without a device.

## Root Cause

### R1 — Reduced motion is read once and never re-read (the headline bug)

The full chain, all of it individually correct:

- `MotionPreference.ios.kt:27-37` observes `UIAccessibilityReduceMotionStatusDidChangeNotification`
  and updates a `mutableStateOf`. Correct.
- `MotionPreference.android.kt:29-44` registers a `ContentObserver` on
  `ANIMATOR_DURATION_SCALE`. Correct.
- `GlintProvider` (`MotionPreference.kt:66-74`) republishes the new value. Correct.

And then it stops working:

- `LocalMotionPreference` is a **`staticCompositionLocalOf`** (`MotionPreference.kt:40-41`).
  Providing a new value recomposes the provider's whole subtree — static locals cannot track
  individual readers.
- The subtree recomposing re-runs `Modifier.shimmer()`, which builds a fresh
  `ShimmerElement(spec, enabled)`.
- Compose diffs it against the existing element with `equals` (`Shimmer.kt:71-75`). The spec
  and `enabled` did not change, so **`equals` returns true and `update()` is never called**.
- `AnimatedEffectNode` only reads the preference inside `restart()`
  (`AnimatedEffectNode.kt:82-83`), and nothing called `restart()`.

Net effect: toggling Reduce Motion mid-session does nothing. The setting is only honoured if
it was already on when the effect first attached. The `TODO(v0.2)` at
`AnimatedEffectNode.kt:79-81` names this, but understates it as a future refinement rather
than a live defect in a headline feature.

Ruled out: the platform `actual`s (verified correct by reading both), and `GlintProvider`
(verified correct). The defect is entirely in how the node consumes the local.

### R2 — `SharedEffectClock` mutates its listener list during iteration

`EffectClock.kt:55-59`:

```kotlin
internal fun onFrame(nanos: Long) {
    frameTimeNanos = nanos
    for (i in listeners.indices) listeners[i](nanos)   // indices snapshotted once
}
```

`listeners.indices` is an `IntRange` evaluated once. Any listener that removes itself — or
any other listener — during the callback shrinks the list and the next `listeners[i]` throws
`IndexOutOfBoundsException`.

Honest severity: **latent, not currently reachable from Glint's own code.** Internal
listeners only call `invalidateDraw()`, which marks a flag rather than detaching. But
`SharedEffectClock` is `public` with `public fun addListener` / `removeListener`
(`EffectClock.kt:46-53`), so a consumer removing a listener from inside one is legal API use
and crashes. A public API's re-entrancy contract has to hold regardless of what the internal
callers happen to do today.

### R3 — `Modifier.floating` takes raw pixels

`Ambient.kt:40-44` — `floating(amplitudePx: Float = 8f)`. This is the only Glint API that
takes device pixels: 8px is a visibly different distance on an hdpi phone and a 3x phone.
`DESIGN.md` §2.7 shows the intended `floating(amplitude = 6.dp, period = 4.seconds)`.
Compose convention throughout is `Dp` for anything spatial, and `MeasureScope` already *is* a
`Density`, so the conversion is free and lands at exactly the right place.

### R4 — `pressScale` is the one effect with no reduced-motion behaviour

`PressScaleNode` (`PressScale.kt:79-83`) extends `Modifier.Node` directly, not
`AnimatedEffectNode`, and never reads `LocalMotionPreference`. `DESIGN.md` §2.5 says every
effect declares one; `CONTRIBUTING.md` item 3 assumes it. It also has no `enabled` parameter,
which every other effect has and which §2.1 requires ("booleans last and defaulted").

Note this is *not* simply "extend `AnimatedEffectNode`" — press feedback is discrete and
`Animatable`-driven, not a frame loop, and `AnimatedEffectNode` is built for frame loops. The
correct reduced-motion behaviour is **snap instead of spring**, never "no feedback": a press
must still respond.

### R5 — Named tests that do not exist

`DESIGN.md` §11.1 lists these by name; `find` shows only `PhaseOfTest`,
`ShimmerSpecEqualityTest` and `ShimmerRecompositionTest`:

| §11.1 requirement | Status |
|---|---|
| RTL mirroring — LTR sweep equals mirrored RTL sweep | missing |
| `reduceMotion = true` ⇒ every effect reports a static state | missing — **would have caught R1** |
| Off-screen suspension actually cancels the job | missing |

## Proposed Fix

Ordered so each step is independently reviewable and independently revertable.

### P0 — Correctness

#### [MODIFY] `glint-core/src/commonMain/kotlin/dev/glint/compose/core/MotionPreference.kt`

Change the local from static to observable:

```kotlin
// Deliberately NOT staticCompositionLocalOf: effect nodes observe this value via
// ObserverModifierNode.observeReads, which requires a real snapshot read. A static
// local cannot be observed, so a mid-session Reduce Motion toggle would be ignored
// by every already-attached effect.
public val LocalMotionPreference: ProvidableCompositionLocal<MotionPreference> =
    compositionLocalOf { MotionPreference.Default }
```

This is also strictly better for recomposition: a static local recomposes the entire subtree
on change, a normal one invalidates only actual readers — and after this change the only
readers are nodes, which do not recompose at all.

#### [MODIFY] `glint-core/src/commonMain/kotlin/dev/glint/compose/core/AnimatedEffectNode.kt`

Make the base class observe the preference, so every effect inherits the fix — which is the
class's stated reason to exist ("correct behaviour is the *default* rather than a matter of
per-effect discipline"). Add `ObserverModifierNode` to the supertypes, wrap the read, and
resolve `restart()` on change:

```kotlin
public abstract class AnimatedEffectNode :
    Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    LayoutAwareModifierNode,
    ObserverModifierNode {

    protected fun restart() {
        stop()

        var reduced = false
        observeReads {
            reduced = respectMotionPreference &&
                currentValueOf(LocalMotionPreference).reduceMotion
        }
        // ... unchanged from here
    }

    override fun onObservedReadsChanged() {
        restart()   // the OS setting flipped: re-resolve without recomposing
    }
}
```

Delete the now-resolved `TODO(v0.2)` at lines 79-81.

Note `restart()` re-registers the observation each time it runs, which is what
`observeReads` expects — the previous registration is replaced, not accumulated.

#### [MODIFY] `glint-core/src/commonMain/kotlin/dev/glint/compose/core/EffectClock.kt`

Make listener dispatch re-entrancy safe. Keep the allocation-free steady state that the
class's KDoc (rightly) makes a point of — only pay for a copy when the list actually changed
during dispatch:

```kotlin
public class SharedEffectClock {
    private val listeners = mutableListOf<(Long) -> Unit>()
    private var dispatching = false
    private var pendingChanges = false

    public fun addListener(listener: (Long) -> Unit) {
        if (dispatching) pendingChanges = true
        listeners += listener
        if (frameTimeNanos != 0L) listener(frameTimeNanos)
    }

    public fun removeListener(listener: (Long) -> Unit) {
        if (dispatching) pendingChanges = true
        listeners -= listener
    }

    internal fun onFrame(nanos: Long) {
        frameTimeNanos = nanos
        dispatching = true
        try {
            var i = 0
            // Re-read size each step and bail if the list was mutated underneath us:
            // a listener may legally detach itself or a sibling mid-dispatch.
            while (i < listeners.size) {
                listeners[i](nanos)
                if (pendingChanges) { pendingChanges = false; return }
                i++
            }
        } finally {
            dispatching = false
            pendingChanges = false
        }
    }
}
```

Trade-off worth stating in review: bailing out drops the remaining listeners for *one* frame
rather than copying the list every frame. For a 1200 ms sweep at 120 Hz that is one skipped
frame on a structural change the user is already causing — invisible, and it keeps the
zero-allocation promise that motivated the indexed loop in the first place. If a reviewer
prefers strict delivery, swap the body for iteration over `listeners.toList()` and accept one
allocation per frame; do not leave the current version either way.

#### [MODIFY] `glint-interaction/src/commonMain/kotlin/dev/glint/compose/interaction/PressScale.kt`

Add `enabled`, and snap instead of springing under reduced motion:

```kotlin
public fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
    animationSpec: AnimationSpec<Float> = MotionDefaults.PressSpring,
    enabled: Boolean = true,
): Modifier = this then PressScaleElement(interactionSource, pressedScale, animationSpec, enabled)
```

In the node — it already implements `CompositionLocalConsumerModifierNode`? It does not; add
it — resolve the target and choose the animation:

```kotlin
// Reduced motion removes the *animation*, not the feedback. A press that gives no
// response at all is a worse experience than one that snaps (DESIGN §2.5).
private suspend fun animateOrSnap(target: Float) {
    if (currentValueOf(LocalMotionPreference).reduceMotion) scale.snapTo(target)
    else scale.animateTo(target, animationSpec)
}
```

Also add `enabled` to `equals`/`hashCode`/`inspectableProperties`, and short-circuit
`observe()` when `enabled` is false (snapping `scale` back to 1f).

#### [MODIFY] `glint-loading/src/commonMain/kotlin/dev/glint/compose/loading/Ambient.kt`

`floating` takes `Dp`:

```kotlin
public fun Modifier.floating(
    amplitude: Dp = 8.dp,
    period: Duration = MotionDefaults.AmbientPeriod,
    enabled: Boolean = true,
): Modifier = this then AmbientElement(AmbientKind.Floating, amplitude.value, period, enabled)
```

`AmbientNode` keeps a `Float` magnitude internally (it is a scale factor for `Breathing` and
an alpha floor for `Pulse`), and `measure` converts only for the `Floating` branch, where
`MeasureScope` is already a `Density`:

```kotlin
AmbientKind.Floating -> { translationY = magnitude.dp.toPx() * wave }
```

Cleaner alternative worth considering in review: split `AmbientKind` into three elements so
`magnitude` stops meaning three different things with three different units. That is a larger
refactor; the `Dp` fix does not depend on it.

### P1 — Close the gaps the project's own docs assert

#### [NEW] `glint-loading/src/commonTest/kotlin/dev/glint/compose/loading/MotionPreferenceTest.kt`

The regression test for R1 — the one that should have existed. Assert both the initial state
and, critically, the **mid-session toggle**:

```kotlin
@Test
fun togglingReduceMotionMidSessionStopsTheSweep() = runComposeUiTest {
    mainClock.autoAdvance = false
    var reduce by mutableStateOf(false)
    setContent {
        GlintProvider(MotionPreference(reduce)) {
            Box(Modifier.size(120.dp, 24.dp).skeleton().shimmer())
        }
    }
    repeat(10) { mainClock.advanceTimeByFrame() }
    reduce = true                              // the case that silently failed
    mainClock.advanceTimeByFrame()
    // assert the node holds ShimmerDefaults.StaticPhase
}
```

Asserting the held phase needs the phase to be observable from a test. Prefer an
`internal` test hook on `ShimmerNode` over widening public API — do **not** promote `phase`
to public just to test it.

#### [NEW] `glint-loading/src/commonTest/kotlin/dev/glint/compose/loading/ShimmerRtlTest.kt`

DESIGN §11.1's RTL case. `Shimmer.kt:142-146` computes `forward` and `angle` from
`LocalLayoutDirection`; assert that an LTR sweep at phase *p* equals the RTL sweep at
`1 - p`, and that `angle` inverts. Pure arithmetic — extract those four lines into an
`internal` function so the test needs no UI host and runs on every target.

#### [NEW] `glint-core/src/commonTest/kotlin/dev/glint/compose/core/OffscreenSuspensionTest.kt`

DESIGN §5.11 calls off-screen suspension "arguably a headline feature". `onPlaced`
(`AnimatedEffectNode.kt:114-124`) implements it and nothing tests it. Assert that a node
placed with zero-area `boundsInWindow` stops receiving `onFrame`, and resumes on re-entry.

#### [MODIFY] `.github/workflows/pr.yml`

Add a publication smoke test. The missing POM `<name>`/`<description>` was invisible to
every existing gate and would have failed only at the Central upload:

```yaml
- name: Publication smoke test
  run: ./gradlew publishToMavenLocal
```

Also pin the JDK. `pr.yml` uses Java 17 while local builds ran on 21, and no module declares
a toolchain — so `jvmTarget = 11` is compiled against whichever JDK happens to be present.
Add `kotlin { jvmToolchain(17) }` to `glint.kmp.gradle.kts` and `demo/android` to make the
output reproducible across machines and CI.

#### [MODIFY] `glint/src/commonMain/kotlin/dev/glint/compose/Glint.kt`

`public const val VERSION: String = "0.1.0-SNAPSHOT"` is hardcoded and will disagree with
`VERSION_NAME` in `gradle.properties` the moment you tag 0.1.0. Worse, `const` is **inlined
into consumers at compile time**, so it reports the version they compiled against forever.
Either generate it from the Gradle property via `buildConfigField`/a generated source, or —
simpler, and my recommendation — delete it. Nothing reads it, and a version constant that
can lie is worse than no version constant. That also resolves the `:glint` ABI question below
by leaving the aggregator with no public API at all.

#### [MODIFY] `build.gradle.kts`

If `Glint.VERSION` is kept instead, remove `"glint"` from `apiValidation.ignoredProjects`
(line 16) and commit `glint/api/`. `:glint` is a *published* artifact sitting in a list whose
comment reads "Non-published modules must never contribute to the public ABI dump" — one of
those two facts has to change.

### P2 — Consistency and hygiene, cheap now, breaking later

- **[MODIFY] `Skeleton.kt:25`** — `SkeletonDefaults.color` → `SkeletonDefaults.Color`… which
  collides with the `Color` type. Rename to `PlaceholderColor` to match `ShimmerDefaults.Spec`'s
  PascalCase and androidx's `*Defaults` convention. ABI-breaking, so now or never.
- **[MODIFY] `Shimmer.kt:122`** — `update()` calls `cache.invalidate()` unconditionally, so
  any update discards a brush that `brush()` would have correctly reused (it already keys on
  band and colors, `Shimmer.kt:188`). Drop the call; the cache's own guard is sufficient.
- **[MODIFY] all four `build.gradle.kts`** — migrate off the deprecated `compose.foundation` /
  `compose.animation` / `compose.uiTest` accessors to version-catalog entries. Deprecation
  warnings are noise that trains people to ignore warnings.
- **[NEW] Spotless + license headers** — `DESIGN.md` §10.1 says "enforce per-file headers with
  Spotless" and §10.4 lists it as a gate. It is absent from the build and no source file has a
  header, on an Apache-2.0 library with a `NOTICE` file. Add the plugin, add headers, add
  `spotlessCheck` to `pr.yml`, and add it to CONTRIBUTING's "Before you push" block, which
  currently says `./gradlew build detekt apiCheck`.

## Best-Practice Notes — deliberately NOT in scope

- **`ShimmerGroup` via `TraversableNode`.** Already a `TODO(v0.5)` at `ShimmerGroup.kt:29-31`.
  The CompositionLocal approach works; changing it now is churn.
- **`EffectCapability` registry.** A `DESIGN.md` Milestone 1 checkbox and the source of truth
  for USP #3, but it has nothing to describe until shader effects land in v0.2. Building it
  now means guessing its shape. Flagging so it is not forgotten.
- **Robolectric for `ShimmerRecompositionTest` on Android.** Currently excluded
  (`glint-loading/build.gradle.kts`). DESIGN §11.2 wants it on both platforms and Android is
  ~90% of installs, so this genuinely matters — but it arrives with the screenshot harness in
  v0.2 and pulling it forward means building half that harness early. Track it, do not do it
  here.
- **AGP 9 upgrade.** Would clear the noisy Kotlin-metadata errors from Android Lint, but it is
  a migration with its own risk surface and it fixes log noise, not behaviour.
- **`ShimmerSpec.easing`.** `DESIGN.md` §2.2 lists it; the shipped spec omits it. Adding a
  constructor parameter to a spec class is source-compatible and the spec-object pattern exists
  precisely to absorb that, so it can wait for a real use case.
- **Shimmer sweep geometry.** `Shimmer.kt:148-162` compiles and is untested visually. It needs
  a device or the v0.2 golden harness, not a code change made blind.

## Verification Plan

Commands verified real against this project's build (all currently green):

```bash
./gradlew build                                    # compile + unit tests + detekt + apiCheck
./gradlew :glint-core:iosSimulatorArm64Test \
          :glint-loading:iosSimulatorArm64Test \
          :glint-interaction:iosSimulatorArm64Test  # 15/15 today; new tests land here first
./gradlew apiDump                                   # REQUIRED: P0 and P2 change public ABI
./gradlew publishToMavenLocal                       # POM/publication smoke test
./gradlew :demo:android:assembleDebug
```

`apiDump` is not optional for this plan — the `Dp` change to `floating`, the `enabled`
parameter on `pressScale`, and the `SkeletonDefaults` rename all move the ABI, and `apiCheck`
will fail the build until the baselines are refreshed and committed.

Manual verification, which is the only way to confirm the headline fix:

1. Run `:demo:android:installDebug` on a device.
2. With the gallery shimmering, open Settings → Accessibility → **turn Remove animations on**.
3. **Expected after this plan:** every effect freezes mid-cycle — still visible, not gone.
   **Today:** they keep animating. This is the regression to watch.
4. Turn it back off; effects resume without a restart stutter.
5. Repeat on iOS via Settings → Accessibility → Motion → Reduce Motion.

Suggested sequencing: land P0 as one reviewable change (it is the behavioural fix and carries
the ABI break), P1 as a second (tests and CI, no ABI impact except the `Glint.VERSION`
decision), P2 as a third.
