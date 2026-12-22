# Touch and moments

Small answers to something a person did. Each one plays once, then rests and costs nothing.

## Confetti

![Confetti](../media/confetti.gif)

```kotlin
val confetti = rememberConfettiState()

Box(Modifier.fillMaxSize().confetti(confetti)) {
    Button(onClick = { confetti.celebrate() }) { Text("Place order") }
}
```

- `celebrate()` fires from both bottom corners, across the screen.
- `burst()` fires from one place. Say where as a part of the element: `Offset(0.5f, 1f)` is the middle of the bottom edge.

Several can fly at the same time. The paper falls in front of the content and is cut off at the edge of the element,
so put it on the whole screen.

`ConfettiSpec` sets the colors, shapes, number and size of the pieces, how hard they are thrown, how fast they fall,
how long they live and how much they shine. `ConfettiDefaults` has `Gold` and `Pastel`.

## Pop

![Pop](../media/pop.gif)

The like button.

```kotlin
Icon(
    imageVector = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
    contentDescription = "Like",
    modifier = Modifier.clickable { liked = !liked }.pop(liked),
)
```

It plays when `active` changes. A list of things that are liked already opens quietly. The dots fly up to
`PopSpec.radius` outside the icon, so a parent that clips cuts them off.

`PopDefaults` has `Gold` for stars and `Mint` for saved and done.

## Shockwave

![Shockwave](../media/shockwave.gif)

A tap sends a ring through the element that bends what is under it, like a pebble dropped into water.

```kotlin
AlbumCover(Modifier.clip(RoundedCornerShape(24.dp)).shockwave().clickable { open() })
```

- It only watches the touches, so buttons inside keep working and lists keep scrolling.
- The wave starts when the finger lifts, together with the click. Scrolling, dragging and long presses start none.
- To start one from code, pass a state:

```kotlin
val waves = rememberShockwaveState()

Scoreboard(Modifier.shockwave(ShockwaveDefaults.Blast, state = waves))
Button(onClick = { waves.trigger() }) { Text("Level up") }
```

`ShockwaveSpec` sets how far a wave travels, how hard it pushes, how wide it is, how long it takes and how far it pulls
the colors apart. `ShockwaveDefaults` has `Drop` for buttons and `Blast` for the whole screen.

People who asked for less motion see a soft ring of light where they tapped, and nothing bends.

## Shake

![Shake](../media/shake.gif)

For a wrong password. The element shakes from side to side, the way people say no.

```kotlin
PasswordField(Modifier.shake(trigger = failedAttempts))
```

- It plays each time `trigger` changes, and never when the element first appears.
- A change to `null` does not play, so an error text is a good trigger too.
- Put it before the background and the border, so they move along.

`ShakeSpec` sets how far, how often and how long it swings. `ShakeDefaults` has `Gentle` for something that is only
missing, and `Strong` for large cards.

People who asked for less motion see it dim for a moment instead. A screen reader does not notice a shake, so also say
what went wrong.

## Press scale

![Press scale](../media/press-scale.gif)

A button that gives way under the finger.

```kotlin
val interaction = remember { MutableInteractionSource() }

Button(
    onClick = ::save,
    interactionSource = interaction,
    modifier = Modifier.pressScale(interaction),
) { Text("Save") }
```

Give both the same `interactionSource`. `pressedScale` sets how far it goes down, and `animationSpec` how it comes back.
