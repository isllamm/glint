# Backgrounds

Big light for the first screen people see: a hero, an onboarding page, a paywall. Use one per screen.

All three run a shader on iOS and Android 13 or newer, and draw a designed version of their own on older phones.
[More](../guides/old-android.md)

## Aurora

![Aurora](../media/aurora.gif)

Northern lights that sway slowly behind your content.

```kotlin
Column(Modifier.fillMaxSize().aurora()) {
    Text("Sleep better tonight")
}
```

`AuroraDefaults` has `Sunset`, `Arctic`, and `Daylight` for light themes. Change one with `copy`:

```kotlin
Modifier.aurora(AuroraDefaults.Arctic.copy(intensity = 0.6f))
```

`AuroraSpec` sets 2 to 5 colors, the sky behind them, the brightness, how soft the rays are and how long one loop
takes. Use `Color.Transparent` as the sky to lay the light over something else.

For rounded corners, put `Modifier.clip` before it.

## Mesh gradient

![Mesh gradient](../media/mesh-gradient.gif)

A few colors flowing into each other like silk.

```kotlin
Box(Modifier.clip(RoundedCornerShape(24.dp)).meshGradient()) {
    NowPlaying()
}
```

`MeshGradientDefaults` has `Peach`, `Ocean`, and `Pearl` for light themes. `MeshGradientSpec` sets 2 to 6 colors, how
strongly the cloth folds, the grain and how long one loop takes. The colors are mixed the way the eye sees them, so blue
and orange do not meet in grey.

A Material `Card` or `Surface` paints its own color on top. Use a `Box`, as above, or make its container color
transparent.

## Orb

![Orb](../media/orb.gif)

The voice of an assistant. It breathes while it waits and comes alive with the sound.

```kotlin
Box(Modifier.size(200.dp).orb(level = { microphone.level }))
```

`level` goes from 0 to 1 and is read while drawing, so passing a microphone level does not recompose anything. It is
smoothed for you, so a raw level is fine.

The halo is drawn inside the element, so nothing sticks out. It works from the size of a chat row to a full page.

`OrbDefaults` has `Ember`, `Mint` and `Silver`. `OrbSpec` sets 2 to 4 colors, the strength of the halo and how long one
turn takes.
