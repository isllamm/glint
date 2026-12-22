# Start here

A short page for whoever looks after Glint. If you want to *use* Glint, read [`README.md`](README.md). If
you want to add an effect, read [`CONTRIBUTING.md`](CONTRIBUTING.md).

## Where things are

| Path | What it is |
|---|---|
| `glint-core` | Animation base classes, the shared clock, Reduce Motion |
| `glint-shader` | Runs one shader text on Android 13+ and iOS |
| `glint-loading`, `-surface`, `-background`, `-text`, `-interaction`, `-particles` | The effects |
| `glint` | One dependency that brings all of them |
| `glint-sensors` | Cards that lean with the phone. Reads a sensor, so it is not part of `glint` |
| `demo/shared`, `demo/android`, `demo/ios` | The demo app, with a control for every setting |
| `tools/checks` | Draws an effect without a phone and checks what every effect must do |
| `tools/previews` | Draws the GIFs in `docs/media` from the real code |
| `docs` | The documentation site |
| `llms.txt` | The whole API on one page, for AI coding tools. Keep it in step with the code |
| `ai-plans` | Plans of finished and running work |
| `DESIGN.md` | Why things are the way they are. Written before the code, so the code wins when they disagree |

## Everyday commands

```bash
./gradlew spotlessApply                                  # formatting and license headers
./gradlew -Pglint.golden goldenTest                      # draws every effect and checks the pixels
./gradlew iosSimulatorArm64Test                          # the same UI tests on a real iOS runtime
./gradlew build                                          # everything else, both platforms
./gradlew apiDump                                        # after a public API change
./gradlew :demo:android:installDebug                     # the demo on an Android phone
./gradlew -Pglint.golden :tools:previews:run             # draw all GIFs again, needs ffmpeg
```

A Mac is needed for anything with iOS in it.

## Before the first release

These need a decision or an account, so no script can do them:

1. **Make the repository public.** Nobody can use or star it before that.
2. **Choose the Maven group.** `dev.glint` needs proof that you own `glint.dev`. `io.github.isllamm` is
   verified through your GitHub account. Change `GROUP` in `gradle.properties` and the install lines in the
   docs. The group can never change after the first release without breaking everyone.
3. **Add the signing and Maven Central secrets** that `.github/workflows/publish.yml` names.
4. **Try the demo on real phones**, at least one iPhone with a 120 Hz screen and one slow Android phone. So far
   everything was only tested on a simulator and an emulator.
5. Then follow "Releasing" in `CONTRIBUTING.md`.

## Decisions worth knowing before you change them

**`minSdk` is 23**, not the 21 in `DESIGN.md`. `androidx.compose.animation:animation-core` declares 23 and the
manifest merger refuses to go lower.

**There is no `iosX64`.** Compose Multiplatform stopped publishing Intel simulator artifacts after
1.11.0-alpha01. Nothing is lost unless you use an Intel Mac.

**The root project is `glint-root`.** Type-safe project accessors generate one getter per project plus one for
the root, so a root named `glint` collides with the `:glint` module. The published name is still `glint`.

**`libs` does not exist inside `build-logic`.** Precompiled script plugins get no generated catalog accessor, so
`glint.kmp.gradle.kts` reads the catalog through `VersionCatalogsExtension`.

**The configuration cache is off.** binary-compatibility-validator 0.18.1 cannot be stored in it, which breaks
`apiDump` and `apiCheck`. Try again when it supports that.

**The desktop target is hidden behind `-Pglint.golden`.** It exists for tests and pictures only. Without the
flag it does not exist at all, so it can never be published or end up in the API files by accident.

## Known gaps

- **UI tests do not run on Android.** `runComposeUiTest` needs a UI host and the Android unit-test variant has
  none, so the build keeps those tests away from it. They run on the iOS simulator and on the desktop target.
- **Android Lint prints Kotlin metadata errors** (`binary version 2.4.0, expected 2.2.0`), because AGP 8.13 brings
  an older Kotlin. Noise, not a failure. It goes away with AGP 9.
- **`compose.material3` in `demo/shared` uses a deprecated accessor.** Its direct coordinate is not on Maven
  Central at 1.11.1. Demo only.
- **`ShimmerGroup` finds its clock through a CompositionLocal**, so grouping does not reach through every kind of
  layout boundary. There is a `TODO` in the code.
