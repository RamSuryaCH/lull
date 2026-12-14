---
name: accessibility-review
description: Review and test accessibility of Lull screens - TalkBack labels and merged semantics, touch target size, contrast, font scaling to 200 percent, reduced motion, colour-independent meaning, focus order and live regions. Use after any UI change, for an accessibility audit, or when writing Compose tests for semantics. Covers accessibility testing as well as review.
metadata:
  owner: lull
---

# Accessibility review (Lull)

## Checks

| Area | Requirement | How to check |
|---|---|---|
| Screen reader | Every control has a label; decorative drawings are hidden (`clearAndSetSemantics {}`, as `FocusArt` does); charts and the garden have a text summary (`contentDescription` on the canvas) | TalkBack on the emulator; Compose test `onNodeWithContentDescription` |
| Grouping | Cards that read as one item use `semantics(mergeDescendants = true)` (Summary card, `StatChip`) | TalkBack swipe order |
| Roles and state | Selectable pills expose role and selection (`PillSegments` uses `selectable(role = Role.Tab)`) | `assertIsSelected()` in tests |
| Touch targets | At least 48 dp for anything tappable (`ListRow` is 56 dp, buttons 58 dp, pills 40 dp tall plus padding; check new ones) | Layout inspector or Compose test `assertHeightIsAtLeast(48.dp)` |
| Contrast | Text 4.5:1, large text and boundaries 3:1, both palettes | `ContrastTest`; new colour pairs get added to it |
| Text size | Usable at font scale 1.3 and 2.0; nothing clipped; stacked layouts where needed | `adb shell settings put system font_scale 2.0`, check every changed screen, restore `1.0` |
| Motion | No essential information only in motion; respects `rememberReduceMotion()` | `adb shell settings put global animator_duration_scale 0`, restore `1` |
| Colour | Status never by colour alone: icon plus word (permission rows, warning cards) | Visual review |
| Announcements | Results of actions (session started, limit saved) are visible text or snackbars TalkBack reads | TalkBack |

## Tests

Add Compose UI tests in `app/src/androidTest/kotlin/app/stillwater/` for new interactive components (`PressableTest.kt` and `HoldToEndButtonTest.kt` show the setup). Assert semantics, not pixels.

## Report

List each issue with screen, element, impact (who is blocked), fix, and whether it was verified with TalkBack, a test, or by inspection. Say clearly when TalkBack was not used.
