<p align="center">
  <img src="docs/media/hero.gif" width="880" alt="Glint effects running side by side: northern lights, a loading skeleton, a holographic card, a rolling number, a voice orb and confetti">
</p>

<h1 align="center">Glint</h1>

<p align="center">
  Beautiful effects for Compose on <b>Android</b> and <b>iOS</b>.<br>
  Most take one line of code. All of them look finished with no settings at all.
</p>

<p align="center">
  <a href="https://github.com/isllamm/glint/actions/workflows/pr.yml"><img src="https://github.com/isllamm/glint/actions/workflows/pr.yml/badge.svg?branch=main" alt="Build"></a>
  <a href="https://central.sonatype.com/artifact/io.github.isllamm/glint"><img src="https://img.shields.io/maven-central/v/io.github.isllamm/glint?label=Maven%20Central&color=blue" alt="Latest version on Maven Central"></a>
  <img src="https://img.shields.io/badge/Android-6%2B-3DDC84?logo=android&logoColor=white" alt="Android 6 and newer">
  <img src="https://img.shields.io/badge/iOS-supported-000000?logo=apple&logoColor=white" alt="iOS">
  <img src="https://img.shields.io/badge/Compose%20Multiplatform-1.11-4285F4?logo=jetpackcompose&logoColor=white" alt="Compose Multiplatform 1.11">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache%202.0-blue" alt="Apache 2.0"></a>
</p>

<p align="center">
  <a href="#install">Install</a> ·
  <a href="#ai-screens">AI screens</a> ·
  <a href="#liquid-glass">Liquid glass</a> ·
  <a href="#cards-and-paywalls">Cards and paywalls</a> ·
  <a href="#moments">Moments</a> ·
  <a href="#loading">Loading</a> ·
  <a href="docs/index.md">Docs</a>
</p>

---

## Your screen is its own skeleton

<p align="center">
  <img src="docs/media/auto-skeleton.gif" width="400" alt="A travel app screen turns into a loading skeleton of itself and back">
</p>

```kotlin
AutoSkeleton(loading = trip == null) {
    TripScreen(trip ?: Trip.Sample)
}
```

Most skeletons are a second copy of your screen that you draw by hand and forget to update. **AutoSkeleton looks
at the real screen and turns it into its own skeleton.** Text becomes lines, pictures keep their shape, cards keep
their color. You mark nothing, and when the design changes, the skeleton changes with it.

[How it works, and how to correct a guess](docs/effects/loading.md)

## AI screens

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/media/orb.gif" width="100%" alt="A glass orb of light that moves with a voice">
      <b>Orb</b>: the voice of an assistant
      <pre lang="kotlin">Modifier.orb(level = { mic.level })</pre>
    </td>
    <td width="50%" valign="top">
      <img src="docs/media/streaming-text.gif" width="100%" alt="An answer arrives word by word, each word fading in">
      <b>Streaming text</b>: answers that arrive softly
      <pre lang="kotlin">StreamingText(answer)</pre>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/media/text-shine.gif" width="100%" alt="Light passes through the letters of the word Thinking">
      <b>Text shine</b>: "Thinking…"
      <pre lang="kotlin">Modifier.textShine(enabled = isThinking)</pre>
    </td>
    <td width="50%" valign="top">
      <img src="docs/media/glow-border.gif" width="100%" alt="Colored light travels around a prompt field">
      <b>Glow border</b>: something is happening here
      <pre lang="kotlin">Modifier.glowBorder(shape, enabled = isThinking)</pre>
    </td>
  </tr>
</table>

## Liquid glass

<p align="center">
  <img src="docs/media/liquid-glass.gif" width="400" alt="A drop of glass and a glass bar bend a colorful page that scrolls behind them">
</p>

```kotlin
val glass = rememberGlassState()

Box {
    PhotoFeed(Modifier.behindGlass(glass))
    TabBar(Modifier.align(Alignment.BottomCenter).liquidGlass(glass, CircleShape))
}
```

Glass that bends, blurs and lights up what is behind it, also while that scrolls. Clear, frosted, smoked, or a lens that
enlarges. Android 12 and older get a very similar look without shaders.
[How to use it](docs/effects/surface.md#liquid-glass)

## Cards and paywalls

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/media/foil.gif" width="100%" alt="A trading card with holographic foil leans toward a finger">
      <b>Foil</b>: holographic, and it follows the tilt
      <pre lang="kotlin">Modifier.tilt(tilt).foil(tilt)</pre>
    </td>
    <td width="50%" valign="top">
      <img src="docs/media/tilt.gif" width="100%" alt="A payment card leans toward a finger in 3D">
      <b>Tilt</b>: a card you want to touch
      <pre lang="kotlin">Modifier.tilt(rememberTiltState())</pre>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/media/aurora.gif" width="100%" alt="Northern lights sway behind a headline">
      <b>Aurora</b>: northern lights
      <pre lang="kotlin">Modifier.aurora()</pre>
    </td>
    <td width="50%" valign="top">
      <img src="docs/media/mesh-gradient.gif" width="100%" alt="Colors flow into each other like silk">
      <b>Mesh gradient</b>: color like silk
      <pre lang="kotlin">Modifier.meshGradient()</pre>
    </td>
  </tr>
</table>

With [`glint-sensors`](docs/effects/surface.md#lean-with-the-phone), cards also lean as the phone moves in the hand.

## Moments

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/media/confetti.gif" width="100%" alt="Paper confetti flies over a finished order">
      <b>Confetti</b>: paper that flutters
      <pre lang="kotlin">confetti.celebrate()</pre>
    </td>
    <td width="50%" valign="top">
      <img src="docs/media/disintegrate.gif" width="100%" alt="A deleted message turns to dust">
      <b>Disintegrate</b>: deleted, to dust
      <pre lang="kotlin">Modifier.disintegrate { gone }</pre>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/media/pop.gif" width="100%" alt="Like, star and save buttons burst when tapped">
      <b>Pop</b>: the like button
      <pre lang="kotlin">Modifier.pop(liked)</pre>
    </td>
    <td width="50%" valign="top">
      <img src="docs/media/shockwave.gif" width="100%" alt="A tap sends a ring through a picture and bends it">
      <b>Shockwave</b>: a tap that bends the picture
      <pre lang="kotlin">Modifier.shockwave()</pre>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/media/rolling-number.gif" width="100%" alt="The digits of a balance roll to a new value">
      <b>Rolling number</b>: also ٠١٢٣
      <pre lang="kotlin">RollingNumber(balance)</pre>
    </td>
    <td width="50%" valign="top">
      <img src="docs/media/typewriter.gif" width="100%" alt="A sentence is typed in English and then in Arabic">
      <b>Typewriter</b>: also in Arabic
      <pre lang="kotlin">TypewriterText("Good morning")</pre>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/media/shake.gif" width="100%" alt="A password field shakes after a wrong code">
      <b>Shake</b>: wrong password
      <pre lang="kotlin">Modifier.shake(trigger = attempts)</pre>
    </td>
    <td width="50%" valign="top">
      <img src="docs/media/press-scale.gif" width="100%" alt="A button gives way under a finger">
      <b>Press scale</b>: a button that gives way
      <pre lang="kotlin">Modifier.pressScale(interactions)</pre>
    </td>
  </tr>
</table>

## Loading

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/media/shimmer.gif" width="100%" alt="Light passes over placeholder rows, all in step">
      <b>Shimmer and skeleton</b>: for placeholders you draw yourself
      <pre lang="kotlin">Modifier.skeleton(shape).shimmer()</pre>
    </td>
    <td width="50%" valign="top">
      <img src="docs/media/ambient.gif" width="100%" alt="Three icons that breathe, pulse and float">
      <b>Breathing, pulse, floating</b>: still working
      <pre lang="kotlin">Modifier.breathing()</pre>
    </td>
  </tr>
</table>

Every picture on this page is drawn by the library itself. [`tools/previews`](tools/previews) makes them with one command, so
they cannot show something the code does not do. Only the speed of the slow backgrounds is turned up, to keep the files small.

## What you get for free

| | |
|---|---|
| **Reduce Motion** | People who turned animations off on their phone get a calm version of every effect. No setup. |
| **Older Android** | Shaders need Android 13. Below that, each effect draws a look made for it, down to Android 6. |
| **Battery** | Nothing recomposes to animate. Off, finished or scrolled away means no frames at all. |
| **Right-to-left** | Light and dust change direction, and Arabic letters stay joined while they animate. |
| **Screen readers** | The whole text at once, never letter by letter, and "in progress" instead of sample data. |

These are tests, not promises. Every effect goes through the same checks: it moves, it rests, it stays inside its area, it
holds still when asked, and it never recomposes on its own.

## Install

```kotlin
// build.gradle.kts of your shared module
commonMain.dependencies {
    implementation("io.github.isllamm:glint:0.1.2")
}
```

Only on Android? Put the same line into the `dependencies` of your app.

That is the whole setup. [Getting started](docs/index.md) has the details, and the smaller libraries if you only want one part.

Glint is new. Names may still change before 1.0, so every effect is marked `@ExperimentalGlintApi`. So far it has been tested on simulators
and emulators, not on real phones. If something looks wrong on yours, please [tell us](https://github.com/isllamm/glint/issues).

## Try them all

The demo app has a page for every effect, with a slider for every setting and a switch that shows what older Android phones draw.

```bash
./gradlew :demo:android:installRelease
```

## Bring your own shader

The engine under these effects is public. Write a shader once, and it runs on iOS and Android 13+:

```kotlin
Box(Modifier.shaderBackground(Stripes, fallback = SolidColor(Color.Black)))
```

[Guide](docs/guides/custom-shaders.md)

## Using an AI coding tool?

Point it at [`llms.txt`](llms.txt). It is the whole API with the rules that are easy to get wrong, on one page.

## Contributing

New effects are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) has the checklist every effect has to pass, and
[DESIGN.md](DESIGN.md) explains why things are the way they are.

## License

[Apache 2.0](LICENSE)
