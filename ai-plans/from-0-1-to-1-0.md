# Plan: from 0.1 to 1.0

Written 24 December 2026. It goes on where [the first plan](make-glint-the-one-people-share.md) stops, and takes
the place of its phases 4 to 8.

**The goal in one line:** a developer can put Glint into a real app without worry. It looks great, it is light on
the battery, and it does not break.

| Phase | What people get | Work | Version |
|---|---|---|---|
| [1. Be found](#phase-1-be-found-and-listen) | They hear about Glint and find it | Small | none |
| [2. Solid ground](#phase-2-solid-ground) | No crash and no surprise | Medium | 0.1.2, 0.1.3, then 0.2 |
| [3. The browser](#phase-3-try-it-in-the-browser) | They play with every effect before they install it | Medium | 0.2 |
| [4. Light](#phase-4-light-on-the-battery) | The same look for less battery, with numbers | Big | 0.3 |
| [5. Stronger](#phase-5-make-the-24-effects-stronger) | One look for the whole app, vibration, more control | Big | 0.4 |
| [6. New effects](#phase-6-a-few-new-effects) | A few effects that people really ask for | Big | 0.5 |
| [7. Trust](#phase-7-trust-then-10) | Names that stay, full docs, real apps | Medium | 1.0 |
| [8. Grow](#phase-8-grow) | A place to share effects of their own | Never ends | after 1.0 |

**Start here:** post it, see [phase 1](#phase-1-be-found-and-listen). 0.1.2 is on Maven Central since 24 December 2026,
so glass inside a menu or a dialog does not crash any more.

## 1. Where Glint stands

**Good, and it stays**

- 24 effects on Maven Central. One line installs them on Android and iOS.
- An effect never recomposes the screen, and asks for no frames when it is off or finished. Every effect has a test
  for that.
- The phone's Reduce Motion setting is followed without any setup.
- Android 12 and older get a designed look, not an apology.
- Arabic letters stay joined in every text effect.
- `AutoSkeleton` makes the loading picture from the real screen, with nothing marked. We found no other Compose
  library that does this.

**Weak**

- We know of nobody who uses it yet: 0 stars and 0 issues.
- We have never seen it on a real phone.
- There are no numbers for speed or battery.
- It runs on two platforms. The new libraries run on three or four.

## 2. What we tried for this plan

All of this was done on 24 December 2026, on a Mac, in copies outside of the repo.

| Question | What we saw |
|---|---|
| Does 0.1.1 work with the newest Compose, 1.13.0? | Yes, on the iPhone simulator, with all 24 effects on one page. (Pop, shake, shockwave, press scale and disintegrate were on it but not played.) To know that this test can fail, we added compose-shimmer 1.5.0-beta02, and the app crashed at once. Android was not tried |
| Can Glint run in a browser? | Yes. The effects needed no change, only a few build lines and two tiny files. The whole demo ran, with aurora, glass, foil and dust. The page is 4.2 MB to download. Arabic shows as boxes, because the page has no Arabic font yet |
| Does glass work inside a menu or a dialog? | **Not in 0.1.1. The app crashes** with "layouts are not part of the same hierarchy". This was the desktop test, with a popup and with a dialog. The check that fails is in the shared part of Compose, so a phone should crash as well. Fixed since, see [phase 2](#phase-2-solid-ground) |
| Do effects stop when nobody sees them? | In a normal column, yes. In a `LazyColumn`, **not always** in 0.1.1. After scrolling with a finger, up to two rows that had left the screen kept running, and after a jump three. This was the desktop test, and the Android 15 emulator showed the same. The iPhone uses the same part of Compose. Fixed since, see [phase 2](#phase-2-solid-ground) |
| Do running effects fill the memory? | No. On the computer each one makes less than 1.5 KB of new objects per frame, and confetti about 8 KB. There is nothing to win here |
| What does one small effect cost on an iPhone? | A drawing of the **whole page** on every frame, up to 120 times a second. Compose works like that there: while anything waits for the next frame, it draws everything again. We read this in its code and did not measure it |

## 3. What happens around us

Two days ago the first plan said that nearly every popular Compose library does one thing. New ones are changing that:

| Library | Has, and we do not | What it leaves open |
|---|---|---|
| [Kapow](https://github.com/jantursky/kapow), since October | Android, iOS, desktop and browser. More than 40 effects, also for things that appear and go. Vibration. A live gallery that shows the code | Shaders, so no glass, aurora or foil |
| [Kraft](https://github.com/burkido/Kraft), since October | Thinking orbs with nine states, liquid metal, a loader that turns into the finished picture | It has seven effects, and no skeletons, glass or confetti |
| [Cloudy](https://github.com/skydoves/Cloudy), 1,306 stars | Blur, and more foil looks, on four platforms | Loading, text and touch effects |

Kapow and Kraft are as new as we are, with 11 and 4 stars. So the place is still free, but "many effects in one
library" is no longer enough to stand out. What is only ours, as far as we found: `AutoSkeleton`, text made for
Arabic, shader effects that also look designed on old phones, and one library that goes from loading to glass.

**What people ask other libraries for the most**, by votes on their issues:

| They ask for | Glint |
|---|---|
| Glass inside menus and popups | Works from 0.1.2 on. [Phase 2](#phase-2-solid-ground) |
| It must keep working with a new Compose version | [Phase 2](#phase-2-solid-ground) |
| A cheaper look on slow phones, chosen by itself | [Phase 4](#phase-4-light-on-the-battery) |
| Skeletons that turn softly into the content | `AutoSkeleton` does. By hand: [phase 5](#phase-5-make-the-24-effects-stronger) |
| A way to stop confetti | [Phase 5](#phase-5-make-the-24-effects-stronger) |
| Something good on older Android | Done |

## 4. The phases

### Phase 1: Be found, and listen

*Small. No new version.*

1. **Post it.** The text and the film are ready. One post is not a launch, so follow it with one short clip per week:
   one effect, one line of code. The tool that draws the GIFs can make them.
2. **Be easy to find.** The GitHub repo has no topics yet. Add `compose-multiplatform`, `kotlin-multiplatform`,
   `jetpack-compose`, `animation`, `shimmer`, `skeleton`, `liquid-glass` and `shaders`. klibs.io, the search page for
   Kotlin libraries, does not list Glint yet. Everything it asks for is in place, so look again in a week, and send
   their form if it is still missing.
3. **Tell the right places:** Kotlin Slack, Android Weekly, Kotlin Weekly and r/androiddev.
4. **Try the demo on real phones.** One iPhone with 120 Hz, one Android phone from the middle of the shelf, and one
   with Android 12 or older. Write down everything that looks wrong or stutters.
5. **Make it easy to help.** Five small tasks marked `good first issue`, and a form for questions.

**Done when** every page of the demo has been seen on a real iPhone and a real Android phone, and three people we do
not know have written to us.

### Phase 2: Solid ground

*Medium. Bug fixes in 0.1.2 and 0.1.3, the rest in 0.2.*

**Fix first.** The three bugs are fixed in 0.1.2. The small flaws and the docs come in 0.1.3. None of this changes a
name, so nobody has to change their code.

1. **Glass in a menu, popup or dialog** must not crash. *Done.* It shows the right part of the page behind it, and
   follows when that scrolls or moves.
2. **Rows that left a list must stop.** *Done.* Some kept running and used battery until the list needed them again.
   Rows that a list prepares ahead ran before they appeared. The checks that every effect has to pass look at both now.
3. **`pulse(enabled = false)` left the element at 70%.** *Done.* Something that is switched off has to look untouched.
4. **Small flaws in text.** A new word can cover one pixel column of its neighbor. An Arabic line that ends with a new
   line can show its full stop too early on an iPhone. A `StreamingText` that starts empty and has no width does not
   fade in its first words.
5. **Docs that promise too much.** Not every setting has a slider in the demo. Six effects stop at once when they are
   switched off, but `llms.txt` promises a fade. The README does not say that Kotlin 2.4 is needed. The changelog stops
   at the first seven effects.

**Then keep it solid, in 0.2.**

6. **Switch off softly everywhere.** Shimmer, breathing, pulse, floating, foil and glass stop in one frame today. The
   code for a fade exists three times. Make it one, and give it to all of them.
7. **Change the speed without a jump.** Only the backgrounds can do that today.
8. **A weekly check against the newest Compose and Kotlin**, on Android and iPhone, in the way we did it for this plan.
   A Compose update once broke compose-shimmer on iPhones, and users had to report it.
9. **Draw on Android in the automatic checks.** Today no test looks at a single pixel there. An emulator opens every
   page of the demo on an old and a new Android version, and takes a picture. Once with OpenGL and once with Vulkan:
   while we fixed glass in a menu, the page beside it stood still, and OpenGL hid most of that.
10. **Draw every effect on the iPhone simulator.** 16 of the 24 never are, in no test.
11. **Test a release like everything else.** `publish.yml` skips the pixel tests and the docs check. The small release
    build of the demo is never built automatically either.

**Done when** 0.1.3 is out, no crash is known, and a new Compose version turns a check red before a user notices.

**Compose 1.13 can wait.** It needs Android 7 and a newer Android toolkit, and a library that asks for it forces
every app to follow. Glint works with it already, so we keep building with 1.11 and only test with the newest.

### Phase 3: Try it in the browser

*Medium. Version 0.2. Needs a yes from the maintainer.*

The best link a post can carry is one where people play. We know now that it works, so the work left is the page
around it.

1. **Publish Glint for desktop and the browser**, not only for phones. Reduce Motion has to work there too: a browser
   can be asked, and on a desktop the app decides.
2. **A live page** on GitHub Pages: pick an effect, move the settings, copy the finished code.
3. **A switch** for light and dark, for right-to-left, and for the look on old Android.
4. **A link next to every GIF** in the README, straight to that effect.
5. **An Arabic font** for the page, and a picture to look at while it loads.

**Done when** the page is linked at the top of the README and works in the browser of a phone.

### Phase 4: Light on the battery

*Big. Version 0.3. Needs one real iPhone and one real Android phone.*

The same look for less work. We found most of this by reading the code and counting, so step 1 decides in which order
the rest is done.

**Measure first**

1. **Numbers from real phones.** Time per frame and battery use of all 24 effects, in a table in the docs. Google's own
   tool does not accept an emulator for this, so it cannot be done without the phones.
2. **A small speed check on every change.** It runs on the computer and only compares with the day before. It turns red
   when an effect gets slower.

**The same picture with less work**

3. Nobody can see these changes. Each one removes work that never reaches the eye:

| Effect | What it does for nothing today |
|---|---|
| Orb | Works out the ball for every pixel. In a square, 72% of the pixels are outside of the ball |
| Glass | Reads the page behind it 7 times for every pixel. In the flat middle, about 70% of a card, once is enough |
| Glass on Android 12 and older | Paints its middle 25 times |
| Glow border | Works out the inside of a card, where its light never arrives |
| Text shine | Draws the same picture again while the light is away. That is a quarter of the time |
| Disintegrate | Works out a wide edge on all four sides, but the dust flies to one. For a chat bubble that is 5 times its size |
| Breathing, pulse, floating | Place the element again on every frame. Changing its layer is enough |
| Backgrounds, shimmer, glow border, text shine | Make Compose draw their neighbors on the page again too. Confetti already avoids that |
| Everything under a skeleton or under another page | Keeps running although nobody sees it. We tested this. Apps need a pause switch, and `AutoSkeleton` should use it by itself |

**Fewer pixels, fewer frames.** Somebody has to look at these on a real phone:

4. **Mesh gradient and large orbs with fewer pixels**, as aurora does already. On a full screen that is 0.7 million
   pixels instead of 2.6 million.
5. **Slow effects do not need 120 frames a second.** Aurora takes 16 seconds for one round. On a 120 Hz screen, 60
   frames leave half of the work and 30 a quarter. Android can simply skip frames. On an iPhone we have to ask Compose
   for a calmer screen, and that can slow down other things on the page, so it needs care.
6. **Three levels: High, Balanced and Light.** Glint picks one by itself, and goes lighter with battery saver, Low Power
   Mode, a hot phone or a slow one. The app can choose its own.

**No stutter at the first look**

7. **Prepare each shader once.** Android does it again for every element, so ten foil cards pay ten times. The iPhone
   keeps them already. Add `Glint.warmUp()` for apps that want everything ready before the first screen, and a baseline
   profile, which makes the first start after an install faster.
8. **`AutoSkeleton` looks for its content on the whole page** each time something changes while it loads. It can
   remember the place. The limit of ten looks per second has to work under Reduce Motion too, where it does nothing
   today.

**Done when** the docs show the cost of all 24 effects on two real phones, aurora, mesh gradient, orb and glass need at
most half of the work they need today, and the demo drops no frame on the slower phone.

### Phase 5: Make the 24 effects stronger

*Big. Version 0.4.*

Better before more. Everything here comes from looking at what an app developer has to write by hand today.

**For the whole app**

1. **One look, set once.** Today your brand colors have to be passed to every single effect. `GlintProvider` should take
   them once, and a small extra library, `glint-material3`, should read them from the app's theme.
2. **Vibration** that fits each effect: press, pop, shake, shockwave, confetti. An extra library, because not everybody
   wants it.
3. **"I am finished."** Only the typewriter tells the app when it is done. Every effect that plays once should.
4. **Control over time.** Pause, slow down, play three times, or move an effect by hand, for example with the scroll
   position.
5. **Ready combinations.** A card that leans, shines and glows is three modifiers in the right order today, and the
   order is easy to get wrong.
6. **Never flash too fast.** `pulse` can be set to blink 20 times a second, which is dangerous for some people. The
   rule for websites is three.

**For each effect**

| Effect | What it learns |
|---|---|
| Glass | Soft in and out. Bends on every shape, not only on round corners |
| Skeleton by hand | A switch that turns it into the content. One light over a whole group |
| Orb | Listening, thinking and speaking |
| StreamingText | A cursor while the answer is still coming |
| TypewriterText | Bold and colored text. Delete, and type the next line |
| RollingNumber | Counts up when it first appears. Ready formats for money, percent and 12.5K |
| Confetti | Your own pictures and emoji. Steady rain. Stop. Start where the finger is |
| Pop | Plays on every tap, not only when something turns on. Your own shapes |
| Press scale | One line. Today the app has to make an `interactionSource` and pass it twice |
| Foil and shockwave | Your own colors: gold, silver, your brand |
| Glow border | Shows progress. Turns the other way |
| Aurora and mesh gradient | Answer to touch, scroll and the lean of the phone |
| Breathing, pulse, floating | Start one after the other, for the three dots of "typing…" |

**Done when** an app sets its colors once and every effect follows, and no page of our own demo needs a workaround.

### Phase 6: A few new effects

*Big. Version 0.5.*

Pick by what people ask for in phase 1. This is the list to choose from, best first:

1. **Appear and leave.** Content that forms out of dust, burns away, or opens like a drop. For lists, dialogs and whole
   screens. Kapow has many of these without shaders. Ours can bend light.
2. **A glass menu and a glass tab bar**, with a drop that slides to the tab you choose.
3. **Pictures made by an AI**: a soft moving look while the picture is being made, which turns into the picture. Kraft
   has one made of small squares.
4. **Scrolling**: soft edges on a list, a header that shrinks, rows that rise as they come in.
5. **Words that arrive** one by one, for titles, with Arabic letters joined.
6. **Progress** as a ring or a bar of light.

Each one has to pass the nine points in `CONTRIBUTING.md`. One that is only "fine" stays out.

**Done when** at least three of them are in, and each was asked for by somebody who is not us.

### Phase 7: Trust, then 1.0

*Medium. Version 1.0.*

1. **Tidy the names, once.** There are five ways to play something once, and "off" does not look the same in every
   effect. All changes go into one version, with a table from old to new.
2. **Docs like a big library:** a website, a page for every class and setting (the ones we publish today are empty),
   and recipes to copy: AI chat, paywall, loading screen, welcome screen, order placed.
3. **Effects of your own.** Open the base class for effects that play once, and publish our test tool as
   `glint-testing`.
4. **Real apps.** Two or three that have shipped with Glint on both stores.
5. **Freeze the names** and publish 1.0.

**Done when** those apps have been in the stores for a month and nothing serious is open.

### Phase 8: Grow

A page where people share shaders they made with Glint, a starter app, presets for Figma, and a talk or an article
about how `AutoSkeleton` reads a screen.

## 5. What we leave out

- Blur on its own (Haze, Cloudy), Lottie files (Compottie) and full sets of buttons and fields.
- Forty small effects. Kapow has that. We stay with fewer that look finished.
- Apple's own Liquid Glass. Ours is a drawing that looks the same on both platforms.
- Saving memory. We measured, and there is nothing to win.

The [rules that do not bend](make-glint-the-one-people-share.md#5-rules-that-do-not-bend) stay as they are.

## 6. Decisions only the maintainer can make

1. **Which real phones can we use?** Phases 1 and 4 cannot be finished without at least one iPhone and one Android
   phone. Our advice: borrow, do not buy.
2. **Desktop and browser: yes or no?** Our advice: yes. It is proven to work, and the others have it.
3. **Android 6?** Nothing to decide now. When we do move to Compose 1.13, Android 6 goes. That is 0.2% of phones.

## 7. How we will know that it works

| | Today | At 1.0 |
|---|---|---|
| Apps that are not ours and use Glint | 0 known | 3 in the stores |
| Known crashes | 0 | 0 |
| Real phones we tried it on | 0 | 4 |
| Effects with measured cost | 0 | 24 |
| Days until somebody gets an answer | nobody asked yet | 2 |

Stars are nice. An issue from somebody we do not know is better.

## 8. Sources

Read on 24 December 2026:
[Kapow](https://github.com/jantursky/kapow),
[Kraft](https://github.com/burkido/Kraft),
[Cloudy](https://github.com/skydoves/Cloudy),
[the crash in compose-shimmer](https://github.com/valentinilk/compose-shimmer/issues/63),
[what is new in Compose 1.13](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html),
[how to measure frames on Android](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics),
[how to ask Compose for fewer frames](https://developer.android.com/reference/kotlin/androidx/compose/ui/preferredFrameRate.modifier),
[quality levels in Haze](https://chrisbanes.github.io/haze/latest/performance/),
[klibs.io](https://klibs.io/faq),
[Android versions in use](https://apilevels.com/),
[the rule about flashes](https://www.w3.org/WAI/WCAG22/Understanding/three-flashes-or-below-threshold.html).
