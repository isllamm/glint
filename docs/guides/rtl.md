# Right-to-left and Arabic

Anything with a direction follows the layout direction of the element. In Arabic, Hebrew, Persian and Urdu
layouts, the light of a shimmer comes from the right, the last bar of a skeleton paragraph hangs from the right,
and a message turns to dust from the other side.

Things that belong to the finger or to the world do not mirror. A tilted card leans toward the finger, and
confetti falls down.

## Joined letters stay joined

Most animated text is drawn letter by letter. That breaks Arabic, where a letter changes shape depending on
its neighbours. Glint lays out the whole text once, in its final shape, and then only covers, uncovers or colors
it. So letters stay joined, marks stay on their letters, and lines never wrap again half-way.

`RollingNumber` also rolls Arabic-Indic digits. Return them from `format` and it just works.
