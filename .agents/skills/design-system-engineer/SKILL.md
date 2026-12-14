---
name: design-system-engineer
description: Change or extend Lull's design tokens and foundations - colour palette, typography, shapes, spacing, motion specs, shared component styles - and keep docs/DESIGN_SYSTEM.md and ContrastTest in step. Use when a request touches Palette.kt, Theme.kt, ContinuousShape.kt, Motion.kt or the look of shared components. Not for building individual screens (compose-ui-engineer).
metadata:
  owner: lull
---

# Design system engineer (Lull)

## Where the tokens live

| Token group | File |
|---|---|
| Colour roles (light "Paper" and dark "Ink"), category tints | `app/src/main/kotlin/app/stillwater/ui/theme/Palette.kt` |
| Material scheme mapping, typography scale, shapes | `ui/theme/Theme.kt` |
| Continuous-corner shape | `ui/theme/ContinuousShape.kt` |
| Increase-contrast handling | `ui/theme/Accessibility.kt` |
| Springs and reduced motion | `ui/components/Motion.kt` |
| Fonts | `res/font/bricolage.ttf`, `res/font/inter.ttf` (licences in `docs/licenses/`) |

## Steps for any token change

1. Read `docs/DESIGN_SYSTEM.md`, including "Open decisions". Don't change a direction that is marked undecided without the owner's answer.
2. Change the token in code, not in screens.
3. Run `./gradlew :app:testDebugUnitTest --tests '*ContrastTest*'`. Text pairs need 4.5:1 and control boundaries 3:1, in both palettes. Fix the colour; never weaken the test.
4. Check the main screens on the emulator in light and dark.
5. Update `docs/DESIGN_SYSTEM.md` in the same change, so the document never describes a different app.

## Principles

- One chromatic action colour. Status colours mean status only, always with an icon or a word.
- Category tints are for decoration, chips and tiles, never for actions or status.
- Flat surfaces. No gradients, glass, glow, 3D or drop shadows.
- New fonts need an OFL or similar licence file in `docs/licenses/` and a `dependency-security`-style licence check.
