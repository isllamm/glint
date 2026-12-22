# Older Android phones

Glint works from Android 6 (API 23) on.

Some effects are drawn by a shader. Android can only run those since version 13, which is about 80% of the phones in
use ([apilevels.com](https://apilevels.com/), October 2026). On the rest, each of these effects draws a second version that
was designed for them. Nothing is missing, and there is nothing for you to do.

![The same effects with and without shaders](../media/old-android.png)

Top: iOS and Android 13 or newer. Bottom: Android 6 to 12.

| Effect | iOS, Android 13 and newer | Android 6 to 12 |
|---|---|---|
| Aurora | Folded curtains with single rays and a fine grain | The same curtains from soft gradients, without the fine rays |
| Mesh gradient | Folded cloth, lit along the folds | Large soft lights that drift, with drawn folds |
| Orb | Glass that ripples with the voice | The same ball from soft gradients. It stretches with the voice |
| Glow border | A light that swells and thins as it runs | Soft strokes in the same colors |
| Foil | Splits light into its colors, the way real foil does | Color gradients, flakes and facets that shift with the light |
| Liquid glass | Bends and blurs the picture behind it, with a hint of color at the edge | Blurs it too, and bends the edge in small rings, without the color |
| Shockwave | Bends the content, pulls its colors apart and lights the edge | The content in thin rings, each a little larger, under a soft ring of light |
| Disintegrate | Every grain flies on a path of its own | Dissolves along a soft edge, and larger grains in its colors leave from there |

All other effects use plain drawing and look the same everywhere.

You do not need an old phone to see the second version: [the testing guide](testing.md) shows how to switch it on.
