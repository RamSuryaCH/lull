---
name: visual-regression-testing
description: Catch unintended visual changes in Lull screens with reference screenshots - today by capturing emulator screenshots of each key screen and comparing them, and, once the owner approves a tool, with automated Compose screenshot tests (Roborazzi or Paparazzi). Use after UI or design-token changes and before releases. Covers snapshot-tests.
metadata:
  owner: lull
---

# Visual regression testing (Lull)

**Current state:** Lull has no automated screenshot-test tool. The reference screenshots in `docs/screens/` are manual captures, and the README uses them. Adding a tool is a dependency decision (`dependency-security`) the owner hasn't made yet; until then, use the manual procedure.

## Manual procedure (works now)

1. Install the debug or release build on the emulator (1080x2400) with a known state (fresh install plus the same sample data each time).
2. Capture each key screen in light theme, and in dark theme when colours changed:

```bash
adb exec-out screencap -p > /tmp/home.png
```

   Screens: welcome, Home, Progress (garden), Schedules, block screen, Screen time, Settings, a running session.
3. Compare with the previous captures side by side (or with an image diff such as ImageMagick `compare` or Pillow `ImageChops.difference`). Explain every difference: intended or a regression.
4. When the change is intended and approved, replace the files in `docs/screens/` (keep file names; images about 540 px wide).

## Automated option (needs approval first)

| Tool | Licence | How it runs | Note |
|---|---|---|---|
| Roborazzi | Apache-2.0 | JVM with Robolectric, Gradle tasks record and verify | Works with Compose previews; adds Robolectric to the test classpath |
| Paparazzi | Apache-2.0 | JVM with layoutlib, no emulator | Check compatibility with the AGP version in use before adopting |

If approved: add it as test-only dependencies, record goldens for the shared components and the main screens with fixed data, run verification in CI, and commit the golden images. Update `docs/TESTING_STRATEGY.md` and this skill to make the tool the default.
