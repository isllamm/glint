# Surfaces

## Glow border

![Glow border](../media/glow-border.gif)

Light that travels around the edge: the look people now read as "AI is working here".

```kotlin
PromptField(Modifier.glowBorder(RoundedCornerShape(28.dp), enabled = isThinking))
```

Switching `enabled` fades the light, so it never pops in or out.

It draws outside the element, the way a shadow does. Leave `GlowSpec.radius` of space around it, and do not put
`Modifier.clip` before it.

`GlowSpec` sets 2 to 6 colors, the width of the line, how far the light reaches, its brightness and its speed.

## Tilt

![Tilt](../media/tilt.gif)

A card that leans toward the finger in 3D and springs back.

```kotlin
val tilt = rememberTiltState()

BankCard(Modifier.tilt(tilt))
```

It only watches the finger. Clicks still arrive, and a list of tilting cards still scrolls.

`TiltDefaults` has `Subtle` for rows and large panels, and `Playful` for something people like to play with. `TiltSpec`
sets the angle, the depth and the size while held.

Other things can answer to the same movement. Read the state in a `graphicsLayer` or while drawing:

```kotlin
Badge(Modifier.graphicsLayer { translationX = tilt.x * 12f })
```

And something else than a finger can move the card, such as a pager. `restAt` says where it leans while nobody holds it:

```kotlin
LaunchedEffect(tilt) {
    snapshotFlow { pager.currentPageOffsetFraction }.collect { tilt.restAt(it * 2f, 0f) }
}
```

### Lean with the phone

The card can also answer to the phone itself, the way a real foil card shines when you turn it in your hand. This part
is a library of its own, because it reads a sensor:

```kotlin
implementation("io.github.isllamm:glint-sensors:0.1.2")
```

```kotlin
TradingCard(Modifier.phoneTilt(tilt).tilt(tilt).foil(tilt))
```

- A finger always wins. The card goes back to following the phone when it is let go.
- However the phone is held, that counts as level after a few seconds. `PhoneTiltSpec` sets how many.
- The sensor runs only while the card is on the screen and the app is in front. It needs no permission.
- A phone without a gyroscope still answers to touch.

It is tested with a pretend phone only, not with a real one yet.

## Foil

![Foil](../media/foil.gif)

Holographic foil, like on a trading card. It splits the light into its colors, and the light follows the tilt.

```kotlin
val tilt = rememberTiltState()

TradingCard(Modifier.tilt(tilt).foil(tilt))
```

Light parts of the picture shine most, dark parts stay dark, and text stays readable. At rest the card keeps a quiet
sheen and asks for no frames.

- `FoilDefaults` has `Spec` with rainbow bands, `Glitter` with thousands of flakes and `Prism` with flat facets.
- `FoilSpec` sets the pattern, its size, how much of the foil shows and how strong the glare is.
- It stays inside the element, so put `shadow` before it.

If your app already has a light, for example from a scroll position, pass that instead of a tilt. `-1, -1` is the top
left corner and `1, 1` the bottom right one:

```kotlin
TradingCard(Modifier.foil(light = { Offset(pager.currentPageOffsetFraction * 2f, -0.4f) }))
```

## Liquid glass

![Liquid glass](../media/liquid-glass.gif)

Glass that bends what is behind it. The edge is curved like the edge of a drop, so the picture is squeezed together
there, and light catches on it.

It takes two lines, because Compose does not let an element see what is behind it. One marks the picture, the other one
is the glass:

```kotlin
val glass = rememberGlassState()

Box {
    PhotoFeed(Modifier.behindGlass(glass))
    TabBar(Modifier.align(Alignment.BottomCenter).liquidGlass(glass, CircleShape))
}
```

- Put the glass **next to** the marked element, not inside of it. Inside, it tells you so with an error.
- Put `behindGlass` before `background`, so that the background is part of the picture.
- One picture can have many panes in front of it. Without any, marking it costs nothing.
- The glass follows whatever scrolls, plays or moves behind it. It asks for no frames itself.
- From 0.1.2 on it works in a menu, a popup and a dialog too. Those are windows of their own, so you can also open them
  from inside the marked element. What moves behind them may show in the glass a frame or two later. A video can stand
  still in it, because it changes no state. The dark layer that a dialog puts over the page is not part of the picture.
  A Material `DropdownMenu` has a color of its own, so give it `containerColor = Color.Transparent` and
  `shadowElevation = 0.dp`.
- It stays inside its shape. For a soft shadow, put `shadow` before it.

`LiquidGlassDefaults` has `Spec` for buttons and bars over photos, `Frosted` and `Smoked` for a card with text on it, and
`Lens` for a drop that enlarges what is under it. `LiquidGlassSpec` sets the blur, how wide the curved edge is, how far
it bends, the color fringe, the zoom, the light on the edge and the tint.

**Text on glass:** what is behind it can be any color, so check that your text can still be read. `Smoked` with white
text is the safest. More `blur` and more `tint` help too.

This is our own drawing of glass on both platforms. It is not Apple's Liquid Glass, and it does not use it on iOS.

## Disintegrate

![Disintegrate](../media/disintegrate.gif)

The element falls apart into fine dust that drifts away in its own colors. Made for deleting a message.

```kotlin
val gone by animateFloatAsState(
    targetValue = if (deleted) 1f else 0f,
    animationSpec = DisintegrateDefaults.Timing,
    finishedListener = { if (it == 1f) removeFromList() },
)

MessageBubble(Modifier.disintegrate { gone })
```

- At 0 it changes nothing and costs nothing. At 1 the element is gone, but it keeps its place until you remove it.
- It draws outside the element, up to `DisintegrateSpec.spread`. Leave room, and do not put `Modifier.clip` before it.
- The value is read while drawing, so animating it does not recompose anything.

`DisintegrateDefaults.Ash` has larger flakes, for a card or a picture. `DisintegrateSpec` sets the size of a grain, how
far the dust drifts and where to. Give rows of a list their own `seed`, so that two of them never fall apart the same way.

People who asked for less motion see the element fade out instead.
