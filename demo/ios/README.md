# iOS demo app

The Xcode project is not checked in — it is generated once, locally, because a
committed `.xcodeproj` is a permanent merge-conflict source and contains
machine-specific paths.

## One-time setup

1. In Android Studio, install the **Kotlin Multiplatform** plugin, then use
   *File → New → Project → Kotlin Multiplatform App* to generate an `iosApp`
   wrapper here. Alternatively create a plain SwiftUI app in Xcode.
2. Point the app at the shared framework produced by `:demo:shared`.
3. In `ContentView.swift`, bridge to Compose:

```swift
import SwiftUI
import shared

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        IosEntryPointKt.GlintViewController()
    }
    func updateUIViewController(_ vc: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View { ComposeView().ignoresSafeArea(.all) }
}
```

## Why this matters more than it looks

DESIGN §12 Milestone 2 makes running on a **real device** a ship criterion, not a
nice-to-have. Three classes of bug only appear here:

- **ProMotion.** The frame clock fires at up to 120 fps, so every effect has
  ~8.3 ms per frame rather than 16.7 ms. An effect that is comfortable on a 60 Hz
  Pixel can jank on an iPhone Pro (DESIGN §5.7).
- **Kotlin/Native allocation.** Per-frame allocations hurt more than on the JVM,
  which is why the brush cache exists (DESIGN §5.2).
- **Reduce Motion.** Toggle it in Settings → Accessibility → Motion *while the app
  is running*. Effects must freeze mid-cycle immediately. If they only change on
  relaunch, the notification observer is broken.
