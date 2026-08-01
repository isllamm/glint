# Glint

Beautiful, 60fps effects for Compose on Android and iOS.

This site is a stub. `mkdocs.yml` defines the intended structure; the two pages
worth writing first are, per DESIGN §7.2:

- **How Glint achieves zero-recomposition animation** — teaches the technique and
  doubles as contributor recruitment.
- **Testing animations in Compose Multiplatform** — the frozen-clock pattern is
  not widely known and is the reason our animation code is testable at all.

The degradation matrix must be **generated** from the `EffectCapability` registry
with a test asserting the docs match, never hand-maintained.
