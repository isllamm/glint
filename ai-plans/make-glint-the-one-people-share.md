# Plan: make Glint the effects library people share

Written 22 December 2026. It builds on `DESIGN.md` and changes three things in it, listed in
[section 6](#6-what-this-changes-in-designmd).

**The goal in one line:** a developer opens the README, sees it move, copies one line, and their
app looks better on Android and iOS the same day.

## 0. Where the work stands

*Night of 22 to 23 December 2026.*

| Phase | State |
|---|---|
| 0. Foundation | Done |
| 1. The effects | All 16 are built and tested. Every page of the demo works on an Android 15 emulator, also in the shrunk release app, with both looks and with animations turned off in the phone settings |
| 2. The README that sells it | Done. The video for the post is ready too |
| 3. Open the doors | **Waits for the maintainer.** Making the repo public and publishing need decisions and keys, see [section 7](#7-decisions-only-the-maintainer-can-make) |
| 4. Launch | After phase 3 |
| 5. Mobile feel | Started: cards already lean with the phone (`glint-sensors`). Vibration and the check on real phones are open |
| 6. Try it in the browser | Waits for a yes |
| 7 and 8 | Later |

## 1. Where Glint was before this plan

| | Before |
|---|---|
| Effects | 7 (shimmer, skeleton, shared shimmer, breathing, pulse, floating, press scale) |
| Pictures in the README | 0 |
| Who can open the repo | Nobody else, it is private |
| Who can install it | Nobody, nothing is on Maven Central |
| Tests | 46, all passing |

The engine is good. Nobody can see it, and nobody can install it.

## 2. The market

Stars read from GitHub on 22 December 2026.

| Library | Stars | What it does |
|---|---|---|
| React Bits (web) | 54,796 | Many effects in one place, every one shown moving |
| Magic UI (web) | 24,410 | Same idea |
| AndroidLiquidGlass (Compose) | 5,247 | Liquid glass only |
| Pow (iOS) | 4,445 | Many SwiftUI effects in one place |
| Konfetti (Compose) | 3,393 | Confetti only |
| Haze (Compose) | 2,764 | Blur only |
| Cloudy (Compose) | 1,306 | Blur, glass, foil |
| compose-shimmer (Compose) | 1,087 | Shimmer only |
| compose-placeholder (Compose) | 331 | Placeholder only |

Two things stand out:

1. **The big winners put many effects in one place and show each one moving.** The web has that and
   iOS has that. In Compose, nearly every popular library does one thing.
2. **One good effect is enough to earn 1,000 stars.** So quality per effect matters more than count.

### What is missing or rare in Compose

We read the READMEs of ShaderX, Cloudy, ConfettiKit, compose-skeleton, animate-compose, Texty,
HypnoticCanvas, AndroidLiquidGlass and part of compose-lab. A README can leave things out, so check
again before putting any of this in a headline.

- **A skeleton made from the real screen, with nothing marked.** Flutter has this
  (skeletonizer, 570 stars). In Compose every option asks you to mark each element or write a second
  layout. Our prototype already reads a real Material screen correctly.
- **One library for loading, AI, text, touch, backgrounds and celebration.** None of the ones above.
- **Every effect obeys the phone's Reduce Motion setting by itself.** Most skip it or ask the app to
  pass it in. compose-lab, a set of ready-made components, is the exception.
- **Text effects built for Arabic.** Letters stay joined while they animate.

### Good news about Android

Shader effects need Android 13. That is now **80.3%** of devices, and Android 12 or newer is 87.4%
([apilevels.com](https://apilevels.com/), October 2026 data). `DESIGN.md` planned for half. The other
20% still get a designed fallback, never a broken one.

## 3. What we build

| When the app... | Effects (new ones in bold) |
|---|---|
| is loading | **AutoSkeleton**, shimmer, skeleton, ShimmerGroup, pulse, breathing |
| talks to an AI | **glowBorder**, **textShine**, **StreamingText**, **orb** |
| celebrates | **confetti**, **pop** |
| is touched | **tilt**, **shockwave**, **shake**, pressScale |
| wants to look premium | **aurora**, **meshGradient**, **foil**, floating |
| removes something | **disintegrate** |
| shows a number or a sentence | **RollingNumber**, **TypewriterText** |

16 new effects, 23 in total. The AI group is there because most apps are adding an AI screen now and
Compose has no ready-made look for it.

## 4. The phases

### Phase 0: Foundation
- Fix the desktop test target, so visual tests take seconds and run on cheap Linux CI.
- `glint-shader`: write a shader once, run it on Android 13+ and iOS.
- A preview studio: one command renders every README GIF **from the library's own code**. A GIF can
  then never show something the library does not do.

**Done when** one command makes all the GIFs and every existing test passes on desktop.

### Phase 1: The effects
- The 16 effects above, each with its own settings, input checks, tests and Android fallback.
- One shared quality test that every effect must pass: it moves, it holds still under Reduce Motion,
  it stays inside the area it promises, and it asks for no frames when it is idle.

**Done when** every effect passes on desktop and iOS, and has been seen running on Android.

### Phase 2: The README that sells it
- A hero animation at the top, then a GIF and one line of code for each effect.
- The same hero as a video file, ready for LinkedIn.
- A demo app with sliders for every setting and a switch that shows the old-Android look.
- `llms.txt`, so AI coding tools write correct Glint code. Many developers now add a library by
  asking an AI tool, and few Compose libraries help it.

**Done when** the README has a GIF for every visual effect and stays light enough to load on a phone.

### Phase 3: Open the doors (needs the maintainer)
- Make the repo public.
- Choose the Maven name, create the Central account and signing key, and add the four secrets.
- Publish an alpha, then install it in an empty app to prove it works.

**Done when** a stranger can add one line and run it.

### Phase 4: Launch
- The LinkedIn post, with the video uploaded directly and the repo link.
- Submit to klibs.io, Android Weekly, Kotlin Weekly, r/androiddev and Kotlin Slack.
- Ten small "good first issue" tasks and issue templates, so visitors can join in.

**Done when** at least three apps that are not ours have tried it.

### Phase 5: Mobile feel
- Tilt from the gyroscope, falling back to touch where there is no sensor.
- Vibration matched to each effect: press, shake, confetti, disintegrate.
- Ready-made looks in one line, such as a floating, tilting, glowing card.

**Done when** it has been checked on a real iPhone and a real Android phone, including battery use.

### Phase 6: Try it in the browser
- Web and desktop support, and a live page where sliders change an effect and write the code for you.
- This is the strongest link a post can carry: people play with it before installing anything.

**Done when** the page is live and linked from the top of the README.

### Phase 7: Trust, then 1.0
- A table of measured frame cost per effect, on a mid-range Android phone and a 120 Hz iPhone.
- Two or three real apps using it in production on both stores.
- Freeze the API and release 1.0.

**Done when** those apps have shipped with it and their problems are fixed.

### Phase 8: Grow
- Material 3 colors, a community gallery, a starter template, and presets shared from Figma.

## 5. Rules that do not bend

1. No recomposition per frame, and a test that proves it.
2. Reduce Motion always works, on its own.
3. Every shader effect has a fallback a designer would accept.
4. A GIF is always rendered from the real code.
5. We say what we have not tested.
6. An effect that is not good enough is left out. Twelve great ones beat forty average ones.

**What we leave to others:** liquid glass and blur (AndroidLiquidGlass, Haze, Cloudy), Lottie files
(Compottie), and full component kits.

## 6. What this changes in DESIGN.md

| DESIGN.md says | This plan says | Why |
|---|---|---|
| About half of Android phones lack shaders | About 1 in 5 | October 2026 data |
| 7 effects first, then breadth over 5 releases | 23 effects before the first public release | The README has to impress on day one, and nothing is published yet, so nothing can break |
| Web and desktop wait for v2 | Phase 6, **if the maintainer agrees** | A live page is the best thing to link from a post |

## 7. Decisions only the maintainer can make

1. **Make the repo public?** Until then a post leads to a page nobody can open.
2. **Which Maven name?** `io.github.isllamm` is free, and signing in to the Central Portal with that
   GitHub account normally verifies it automatically. `dev.glint` needs proof of owning `glint.dev`.
   It cannot be changed after people start using it.
3. **Add web and desktop?** (Phase 6)
4. **Which real phones can we test on?** Everything so far runs on simulators and emulators.
5. **Add liquid glass?** Many people want it, and the shader engine covers part of the work. Other libraries
   already do it well, so it would complete the set and not make Glint special. If yes, it comes after the
   effects above.

## 8. How we will know it is working

- Installs and issues from people we do not know. Stars are nice; issues mean real use.
- Which GIF people mention. Build more of that kind.
- Every bug report gets an answer. An abandoned library is the most common ending in this field.
