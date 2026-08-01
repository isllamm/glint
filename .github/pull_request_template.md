## What

<!-- One sentence. -->

## Effect checklist (delete if not adding an effect)

- [ ] `@Immutable` spec with hand-written `equals`/`hashCode`/`copy`
- [ ] `ModifierNodeElement` with correct `equals` + `inspectableProperties`
- [ ] Node stores animated values in plain `var`s; narrowest invalidation used
- [ ] Capability + Android API-level floor declared
- [ ] Android fallback designed, and it looks intentional
- [ ] Spec-equality test case added
- [ ] Recomposition-count test (if the effect animates)
- [ ] Docs page + demo page with live sliders
- [ ] RTL verified
- [ ] Reduced motion verified on a real device

## Verification

- [ ] `./gradlew build detekt apiCheck` passes
- [ ] `./gradlew apiDump` run and committed, if public API changed
- [ ] Tested on a physical iPhone (ProMotion if available)
