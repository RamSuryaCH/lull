# Design system: Lull (Daylight)

This document describes the design system as it is implemented. The code is the source of truth:
`ui/theme/Palette.kt`, `ui/theme/Theme.kt`, `ui/theme/ContinuousShape.kt`, `ui/components/`. Change both
together (skill: `design-system-engineer`).

Lull is flat and light: paper, ink and one green.

## Out of bounds
Dark glass, glows, blur, 3D buttons, tilting cards, decorative gradients, drop shadows, excessive cards and
motion without a purpose.

## Principles
- One screen, one job, one obvious action. The primary action is large and reachable by thumb.
- Flat. No gradients, glows, glass, blur, 3D or drop shadows. Depth comes from white cards on warm paper.
- One chromatic colour. Green-teal means "the thing to press" and nothing else.
- Calm, adult tone. No guilt copy, ranks, XP or streak pressure.

## Colour (`ui/theme/Palette.kt`, checked by `ContrastTest`)
| Role | Light (Paper) | Dark (Ink, only when "Dark mode with the system" is on) |
|---|---|---|
| Canvas | `#F5F2EA` | `#111310` |
| Card | `#FFFFFF` | `#1B1E1A` |
| Ink | `#15130E` | `#F4F1E8` |
| Accent | `#0E5E4F` | `#7FD9BE` |
Status colours (success, warning, danger) are used only for status, always with an icon or word.
Four soft category tints (sky, peach, lilac, sun) colour chips, shortcut tiles and decoration only. They are
never used for an action or a status.

## Type (`ui/theme/Theme.kt`)
Bricolage Grotesque for titles and figures; Inter for running text and controls. Body 16 sp, smallest text 12 sp.
Figures use tabular numerals. Largest figure 64 sp ExtraBold.

## Shape and components
- Cards 22-28 dp radius, white, no border. Buttons are full pills, 58 dp tall; pressed state is a 3% shrink.
- Bottom bar is flat on the paper colour; the selected tab gets a filled pill.
- Home: a solid accent focus card (length, apps, Start), then today's screen time, then intentions.
- Block screen: a full-bleed field of the accent colour with large type left-aligned at the bottom.
- Progress: the focus garden (`ui/components/Garden.kt`). Last 5 weeks, one soil row per week, one plant per day. Quiet day: a seed. Rest day: a sprout. Focused day: a stem and five-petal bloom; height, bloom size and colour all step up at 15m, 30m and 1h, with a legend. Tap a plant for the day in words.

## Components (`ui/components/Elements.kt`)
- `StatChip`: tinted pill with an icon and a count (still-day streak, focused time this week).
- `WeekStrip`: Monday to Sunday. Today is a white pill, a kept day a filled check, a rest day a dot. A quiet day is an empty ring, never a cross.
- `AppStack`: overlapping app icons with "+n", used on the focus card and the empty limits card.
- `ShortcutTile`: tinted tile with a circle icon, title and hint (Schedules, Focus groups).
- `FocusArt`: flat sun and hills drawn at low alpha behind the focus card. Decorative and hidden from TalkBack.
- `TopApps`: the three most-used apps today, each an icon over a bar with the time.

## Shared patterns
- `PillSegments` replaces every outlined segmented control: a soft track with the chosen option as a white pill.
- Settings rows each carry a small tinted icon tile; dividers inset past the icon.
- Schedules: starter templates are a two-column grid of tinted tiles; your own schedules show an "On until" pill when active.
- Screen time: the top 8 apps (1 minute or more) with icon, time and bar on one row, "Show all" for the rest.
- Running session: a full green card with the app stack, a white ring countdown and +5/+15/+30 pills.
- App icon: a warm sun over green and cream hills on Lull green; a separate monochrome layer for themed icons.

## Motion
Every animation shows a change of state; none loops or decorates. With system animations off
(`rememberReduceMotion()`), each one becomes an instant change.

| Component | Motion | Why |
|---|---|---|
| Screens | Tabs cross-fade; pushed screens slide on one axis | Where you are |
| Buttons | 3% shrink while pressed (spring) | The press registered |
| `BarMeter`, `RingMeter` | Grow from zero on first show, glide to new values (critically damped spring) | Read the amount as an amount |
| `AnimatedDuration` | Screen-time totals count up (800 ms) and glide when the day changes | The number is new |
| Focus card length | The figure rolls up or down when 15/25/45/60 changes | Shows the direction of change |
| `PillSegments` | The white selection slides to the chosen option (spring, slight settle) | Continuity between choices |
| `WeekStrip` | Kept-day checks pop in one after another (overshoot spring) | Small reward for kept days |
| `FocusGarden` | Plants grow oldest first, stems then blooms with a small pop (1.3 s) | The garden "grows" with your history |
| `BloomBadge` | A flower blooms open on the "Focused for …" card | Peak moment after a finished session |
| `FocusArt(rise = true)` | The sun rises behind the hills on welcome and the lock screen | Echoes the app icon |
| Block screen | Still | One quick decision, nothing to distract |

## Accessibility
Contrast is unit-tested (`ContrastTest`) and measured on screen (`scripts/contrast-audit.py`). Rules that keep
text from blending into its background:
- Text that sets no colour inherits it from the nearest `Surface`. Keep the app's root `Surface` on
  `background`/`onBackground`; draw a coloured cover inside the screen instead of tinting the root, or every
  uncoloured title on the next screen turns `onPrimary` white on paper.
- Disabled text and buttons use `label3`, not a faded `onSurface` (Material's default is 38% alpha, about 2.5:1).
- Do not fade text with alpha below 0.85. Tint content sits on its container at full strength.
- `outline` is for boundaries and decoration, never text. Secondary text uses `onSurfaceVariant`. Text scales with the system; the tab bar stops scaling labels at 115%. Colour is
never the only signal. Rows are at least 56 dp and buttons 58 dp. The selectable pills (focus length, app
groups, `+5 min` chips) are 40 dp tall, below the 48 dp target: an open item for `accessibility-review`.

## Open decisions

**Palette direction (undecided).** A later brief specified an "Obsidian / Amber / Cream / Warm Gray" direction
(`#0D0D0D`, `#F5A623`, `#F2EBD9`, `#2A2A2A`). That is a dark-first look with an amber accent. The app as
built and approved uses the Daylight palette above (paper `#F5F2EA`, green `#0E5E4F`). The two can't both be
the default. Until the owner chooses, keep the Daylight tokens; if Obsidian is chosen, it replaces the
palette in `Palette.kt` as one reviewed change (contrast test, screenshots, this document), not screen by screen.

