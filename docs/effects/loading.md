# Loading

## AutoSkeleton

![AutoSkeleton](../media/auto-skeleton.gif)

Turns your real screen into its own loading skeleton. You mark nothing, and there is no second layout to
keep in step with the first.

```kotlin
AutoSkeleton(loading = profile == null) {
    ProfileScreen(profile ?: Profile.Sample)
}
```

**Give it sample data while loading.** The blocks come from what is on screen. Three sample messages make
three rows, and a longer sample text makes a longer block. The sample is never shown, read aloud or
touchable.

What becomes what:

| On your screen | In the skeleton |
|---|---|
| Text | One bar per line, the last one shorter. The lines are counted from the size of the text, so with a special line height a long text can get a bar more or less |
| Images and icons | A block in the same shape |
| Buttons, chips, badges, avatars with initials | One block in the same shape |
| Cards and backgrounds | Stay as they are, with their real color, border and shadow |
| Lazy lists, `Scaffold`, `BoxWithConstraints` | Read like everything else |
| Spacers and empty boxes | Nothing |

When a guess is wrong, correct it:

```kotlin
SalesChart(Modifier.skeletonHint(SkeletonHint.OneBlock))
UnreadBadge(Modifier.skeletonHint(SkeletonHint.Hide))
```

Settings live in `AutoSkeletonSpec`: the color, the corners of square things, the light (or none), and how
long the change to the real screen takes.

Good to know:

- Screen readers hear one "in progress" element instead of the sample.
- Touches do not reach the sample. Parents still get them, so pull-to-refresh works.
- Dialogs and popups are windows of their own and are not covered.
- A photo behind the whole page is left out, because its colors cannot be copied.
- The skeleton follows the content when it recomposes. Something that only moves, such as an animated
  offset, is not followed.
- It works the same on every Android version. No shaders are involved.

## Shimmer and skeleton

![Shimmer](../media/shimmer.gif)

For placeholders you draw yourself.

```kotlin
Box(Modifier.size(200.dp, 20.dp).skeleton(RoundedCornerShape(10.dp)).shimmer())
```

Wrap several in a `ShimmerGroup` and the light stays in step on all of them, also when some appear later:

```kotlin
ShimmerGroup {
    repeat(5) { PlaceholderRow() }
}
```

`ShimmerSpec` sets the period, angle, width, colors and direction. The light mirrors in right-to-left
layouts.

## Breathing, pulse and floating

![Breathing, pulse and floating](../media/ambient.gif)

| Modifier | Use it for |
|---|---|
| `Modifier.breathing()` | Something alive or waiting for you, such as a microphone |
| `Modifier.pulse()` | The simplest way to say "still working" |
| `Modifier.floating()` | Lifting a card or an illustration off the page |

They change only the layer of the element, so the content inside is not even redrawn. Switched off, and with Reduce
Motion, the element looks as if they were not there.
