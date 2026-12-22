# Text

These work the same on every Android version and on iOS. No shaders are involved.

Arabic letters stay joined in all of them, and mixed languages and emoji keep their order.
[Why that is special](../guides/rtl.md)

## Text shine

![Text shine](../media/text-shine.gif)

"Thinking…" with light passing through the letters.

```kotlin
Text("Thinking…", Modifier.textShine(enabled = isThinking))
```

Give the text its normal color. The effect dims it a little and the light brings the full color back, so the
same line works in light and dark themes. Put it on an element that is as wide as its text.

`TextShineSpec` sets the color, width and angle of the light, how long one pass takes, the pause between two
passes, and how visible the text is while it waits. `TextShineDefaults.Gold` is a warm light that comes by now and
then, for a title or a price.

## Streaming text

![Streaming text](../media/streaming-text.gif)

For answers that arrive in pieces. Keep passing the whole text so far:

```kotlin
val answer by viewModel.answer.collectAsState("")

StreamingText(answer, style = MaterialTheme.typography.bodyLarge)
```

New words fade in one after the other, and what was already there never moves or blinks. Text that is complete when
it first appears is shown at once, so scrolling back through a chat replays nothing. Put it on the screen with an empty
text before the answer arrives, and the first words fade in too.

It also takes an `AnnotatedString`, for answers with bold text and links.

Each answer finds its own direction from its first letter. An answer can start without one, like "1. ", and then change
sides when Arabic follows. If you know the language, set `textDirection` in the style.

`StreamingTextSpec` sets how long a word fades and how long the next one waits.

## Typewriter

![Typewriter](../media/typewriter.gif)

```kotlin
TypewriterText("What can I help you with?", onFinished = { showSuggestions = true })
```

The element has its final size from the start, so nothing around it moves and no word jumps to the next line. It
rests a little after a comma and a full stop, as a person would.

- `playing = false` holds it before it starts. Later it pauses the typing.
- `TypewriterDefaults.WithoutCursor` hides the cursor.
- `TypewriterSpec` sets the speed, the color of the cursor, and whether the cursor stays at the end.

## Rolling number

![Rolling number](../media/rolling-number.gif)

```kotlin
RollingNumber(balance, format = { "$" + it })
```

Only the digits that change roll. They roll up when the number grows and down when it shrinks. A new value in the middle
of a roll starts from where the digits are.

`format` turns the number into text, so currency, separators and decimals are yours. Return Arabic-Indic digits
(٠١٢٣) and those roll too. For a `Double` it is required, because only you know how many decimals to show.

For numbers that change often, such as a score or the count next to a like, use `RollingNumberDefaults.Quick`.
`RollingNumberSpec` sets how long a digit takes, how much later the next one starts, and how softly digits come and go
at the top and bottom of the line.
