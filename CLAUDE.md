# Glint: rules for AI tools and contributors

Compose Multiplatform effects library for Android and iOS. `CONTRIBUTING.md` holds the full
effect checklist and hard rules, and `DESIGN.md` holds the reasons. Read `CONTRIBUTING.md`
before adding or changing an effect. This file covers what is easy to get wrong.

## Commands

```bash
./gradlew spotlessApply                  # format + license headers, run first
./gradlew build                          # everything: both platforms, tests, detekt, apiCheck
./gradlew :glint-loading:iosSimulatorArm64Test   # one module's UI tests (macOS only)
./gradlew apiDump                        # after a public API change; commit the result
```

Android needs `ANDROID_HOME` or a `local.properties`. The build prints long Kotlin metadata
errors ("binary version 2.4.0, expected 2.2.0") from Android Lint and R8. They are noise:
trust the final `BUILD SUCCESSFUL` line.

## Modules

- `glint-core`: animation base class, shared clock, reduced motion. No Material, ever.
- `glint-loading`, `glint-interaction`: the effects.
- `glint`: aggregator with no code of its own.
- `demo/*`: never published.

## Rules

**Drawing**
- Compose does not clip drawing to an element's bounds. Clip anything bigger than the element.
- Test drawing on a **black** page. A white highlight in the wrong place is invisible on white.

**Animation**
- Extend `AnimatedEffectNode` for anything that loops. Keep per-frame values in plain `var`s.
- Request no frames when nothing is animating. Never write an unconditional frame loop.
- Reduced motion holds a still state. It never hides the effect or removes press feedback.

**Presses and other events**
- Assume the matching "end" event may never arrive: the source can change, or the node can be
  disabled or detached half-way. The element must always return to rest.

**Input checks**
- Check every public number, `Duration`, `Dp` and list with `require` where the caller passes
  it, never inside `draw()`. Start the message with the parameter name and include the value.

**Tests**
- Every bug fix comes with a test that fails without the fix.
- Tests using `runComposeUiTest` run only on the iOS simulator. Add their class name to the
  `exclude(...)` list in that module's `build.gradle.kts`, or Android unit tests will crash.
- Put pure maths in an `internal` function and test it directly, so it runs on Android too.

**Releases**
- A published version can never be changed or removed. Do not tag, publish or change
  `VERSION_NAME` unless the maintainer asks.
- `publish.yml` runs every check and refuses a tag that does not match `VERSION_NAME`.
- Do not hand-edit `CHANGELOG.md`.
