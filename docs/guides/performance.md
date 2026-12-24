# Performance

## No recomposition

The usual way to animate in Compose is to keep a value in state and read it in a composable. Then the
composable runs again on every frame, up to 120 times a second, only to move a gradient.

Glint never does that. An effect is a `Modifier.Node` that listens to the frame clock and keeps its numbers in
plain variables. On each frame it says "draw me again" and nothing else:

```kotlin
override fun onFrame(frameTimeNanos: Long) {
    phase = phaseOf(frameTimeNanos, period)  // a plain var, not state
    invalidateDraw()                         // not a recomposition
}
```

This is a promise with a test. Every effect goes through `checkLoopingEffect` or `checkOneShotEffect` in
`tools/checks`, which fail if anything recomposes while the effect runs.

The same works for your values. Wherever an effect takes a lambda, such as `level: () -> Float`, it is read while
drawing. Pass `{ state.value }` and your screen does not recompose either.

## Nothing runs for nothing

A screen where nothing moves can stop drawing, and that is where most battery is saved. An effect asks for
no frames when it is

- turned off with `enabled = false`,
- finished,
- scrolled out of view, or in a row that a list prepares or keeps for later,
- in a window that is in the background,
- held still by Reduce Motion.

The same tests check this too.

## Advice

- **Use one strong effect per screen.** It looks better and it is cheaper.
- **Full-screen shaders cost the most.** Aurora and mesh gradient run for every pixel they cover. On a list, put
  them in the header and not behind every row. Aurora is the heaviest, so a large one is computed with fewer pixels
  and scaled up. Its light is too soft to show the difference.
- **Glass in a menu or a dialog** has the whole page drawn again whenever a state changes, as long as it is open. While
  nothing changes it costs nothing.
- **Keep specs outside of composition.** Use the ready-made ones, or a `val` at the top level, or `remember`.
- **Measure on a slow phone, in a release build.** Debug builds of Compose are much slower.

There are no frame times here yet, because nobody has measured them on a real phone. Numbers will be added when
somebody has.
