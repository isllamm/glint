# Testing screens with effects

**UI tests keep working.** `waitForIdle()` does not hang because a shimmer never ends, and it does wait for
effects that do end, such as a shake.

**For screenshot tests, hold everything still:**

```kotlin
setContent {
    GlintProvider(MotionPreference(reduceMotion = true)) {
        ProfileScreen()
    }
}
```

Each effect then shows one fixed picture that never changes between runs.

**To test a moment in the middle,** drive the clock yourself. Stop it before `setContent`, because Compose cancels
animations without an end while its test clock runs freely:

```kotlin
mainClock.autoAdvance = false
setContent { ProfileScreen() }
mainClock.advanceTimeBy(300)
```

Effects take their time only from the frame clock, never from the system, so the same number always gives the
same picture.

**To see the look for older Android phones** without owning one:

```kotlin
CompositionLocalProvider(LocalShaderSupport provides ShaderSupport.Unsupported("preview")) {
    PaywallScreen()
}
```
