---
name: stitch-design-to-compose
description: Use when implementing a screen from a Stitch design export (DESIGN.md plus image) in Jetpack Compose.
---

# Stitch design to Compose

1. Read DESIGN.md and the screen image in docs/design/.
2. Map design tokens to our theme (colours, type, shapes). Never hard-code hex values or sizes that exist in the theme.
3. Build the screen from our existing components first; create new ones only if nothing fits.
4. Do not copy Stitch's exported HTML or web code.
5. Add @Preview for light, dark, empty and loading states.
6. Report any part of the design that does not fit our components, instead of guessing.
