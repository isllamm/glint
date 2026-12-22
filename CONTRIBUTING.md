# Contributing to Glint

## Anatomy of an effect

Every effect PR needs **all eight** of these. This list exists so contributions
arrive complete rather than needing a rewrite — please don't open a PR without it.

1. **A spec class** — `@Immutable`, hand-written `equals`/`hashCode`/`copy`/`toString`.
   Not a `data class`: generated `copy()` and `componentN()` are binary-compatibility
   hazards (DESIGN §2.2).
2. **A `ModifierNodeElement`** with correct `equals`/`hashCode` and `inspectableProperties`.
3. **A node**, normally extending `AnimatedEffectNode`, that stores animated values in
   plain `var`s and calls the narrowest invalidation that works —
   `invalidateDraw()` before `invalidatePlacement()` before `invalidateMeasurement()`.
4. **A capability declaration**, including the Android API-level floor and the
   fallback behaviour above and below it.
5. **An Android fallback that looks intentional.** Roughly half our installs will not
   have AGSL. A degraded-looking apology is a bug (DESIGN §0.2).
6. **Tests** — a spec-equality case, and a recomposition-count test if the effect animates.
7. **A docs entry** in `docs/`.
8. **A demo page** in `demo/shared` with live sliders for every spec field.

## Hard rules

- No `@Composable` modifier factories, and no `Modifier.composed { }`.
- No `MutableState` for per-frame animated values.
- No allocation inside `draw()` — cache brushes, paths, and paths in a cache object.
- No `delay()` loops or `System.nanoTime()`. Use the frame clock, or the effect is
  neither pausable nor testable.
- No `compose.material3` dependency in any published module except `glint-material3`.
- Directional effects must read `LocalLayoutDirection` and mirror.
- Never draw outside the element. Compose does not clip for you, so use `clipRect`.
- Never request frames while nothing is animating.
- Check inputs with `require` where the caller passes them, not inside `draw()`. Start the
  message with the parameter name.
- Every bug fix comes with a test that fails without it.
- Everything new ships behind `@ExperimentalGlintApi`.
- `./gradlew apiDump` after any public API change; commit the result.

## Before you push

```bash
./gradlew spotlessApply          # license headers + formatting, auto-fixable
./gradlew build detekt apiCheck
```

`spotlessApply` fixes everything `spotlessCheck` reports, including the Apache header
every source file must carry. CI runs the check, so it is faster to apply first.

Commits follow [Conventional Commits](https://www.conventionalcommits.org/). PRs are
squash-merged, so the PR title becomes the commit message. Sign off your commits
(`git commit -s`) — we use DCO, not a CLA.

## Releasing

1. Set `VERSION_NAME` in `gradle.properties` to the release version, without `-SNAPSHOT`,
   and merge that to `main`.
2. Tag that commit `v<version>`, for example `v0.1.0`, and push the tag.

`publish.yml` then runs every check and stops if one fails or if the tag and
`VERSION_NAME` disagree. A version on Maven Central can never be changed or removed.
