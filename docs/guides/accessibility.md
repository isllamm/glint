# Accessibility and Reduce Motion

Some people get dizzy or sick from movement on a screen. Both systems let them say so: **Reduce Motion** on
iOS and **Remove animations** on Android.

Every Glint effect follows that setting by itself. There is nothing to set up, and a change while your app
is open works at once.

- **Effects that run all the time** hold one still state. They do not disappear, so your design stays
  complete.
- **Effects that play once**, such as confetti, still answer the event, with a fade instead of movement.
- **Feedback stays.** A button still reacts to a press, only without the spring.

If your app has a switch of its own, it wins over the phone's setting:

```kotlin
GlintProvider(MotionPreference(reduceMotion = settings.calmMode)) {
    App()
}
```

## Screen readers

- `AutoSkeleton` replaces the sample data with one "in progress" element.
- Text effects give screen readers the whole text at once, not letter by letter.
- Purely visual effects add nothing to the reading order.
