# Contributing to Glint

## Anatomy of an effect

Every effect PR needs **all nine** of these. This list exists so contributions
arrive complete rather than needing a rewrite — please don't open a PR without it.

1. **A spec class** — `@Immutable`, hand-written `equals`/`hashCode`/`copy`/`toString`.
   Not a `data class`: generated `copy()` and `componentN()` are binary-compatibility
   hazards (DESIGN §2.2).
2. **A `ModifierNodeElement`** with correct `equals`/`hashCode` and `inspectableProperties`.
3. **A node**, extending `AnimatedEffectNode` for a loop or `OneShotEffectNode` for something that
   plays once. It stores animated values in plain `var`s and calls the narrowest invalidation that
   works — `invalidateDraw()` before `invalidatePlacement()` before `invalidateMeasurement()`.
4. **KDoc that answers four questions**: what is it for, how do I use it, what do Android 12
   and older draw, and what happens under reduced motion.
5. **An Android fallback that looks intentional.** About 1 in 5 Android phones cannot run
   shaders. A degraded-looking apology is a bug (DESIGN §0.2).
6. **Tests** — a spec-equality case, bad values rejected by name, and `checkLoopingEffect` or
   `checkOneShotEffect` from `tools/checks`. Those two draw the effect and check that it moves,
   never recomposes, stays inside its bounds, obeys reduced motion and asks for no frames at rest,
   also in a row that a list only keeps for later.
7. **A docs entry** in `docs/effects`, and a line in `llms.txt`, which AI coding tools read. CI runs
   `.github/scripts/check-docs.sh`, which finds a name you forgot and a picture that is missing.
8. **A demo page** in `demo/shared` with a control for every spec field.
9. **A scene** in `tools/previews`, which draws the GIF for the README from the real code.

## Hard rules

- No `@Composable` modifier factories, and no `Modifier.composed { }`.
- No `MutableState` for per-frame animated values.
- No allocation inside `draw()` — cache brushes, paths, and paths in a cache object.
- No `delay()` loops or `System.nanoTime()`. Use the frame clock, or the effect is
  neither pausable nor testable.
- No `compose.material3` dependency in any published module except `glint-material3`.
- Directional effects must read `LocalLayoutDirection` and mirror.
- Never draw outside the element. Compose does not clip for you, so use `clipRect`. Only light and
  particles may, up to a distance that the KDoc names and the test checks (`bleed`).
- Never request frames while nothing is animating.
- Check inputs with `require` where the caller passes them, not inside `draw()`. Start the
  message with the parameter name.
- Every bug fix comes with a test that fails without it.
- Everything new ships behind `@ExperimentalGlintApi`.
- `./gradlew apiDump` after any public API change; commit the result.

## Before you push

```bash
./gradlew spotlessApply                       # license headers + formatting, auto-fixable
./gradlew -Pglint.golden goldenTest           # draws every effect and checks the pixels, about a minute
./gradlew -Pglint.golden :tools:previews:run --args="shimmer"   # draws a GIF, needs ffmpeg
./gradlew build detekt apiCheck
```

`-Pglint.golden` adds a desktop target that exists only for tests and pictures. It is never published.
Do not use it together with `apiDump` or `apiCheck`.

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
`VERSION_NAME` disagree. If all is well, it uploads the release but does not publish it.

3. Open <https://central.sonatype.com/publishing>, look at the upload and press **Publish**, or **Drop** if
   something is wrong. This is the last moment to stop: a version on Maven Central can never be changed or
   removed.
4. Set `VERSION_NAME` to the next version with `-SNAPSHOT`.
