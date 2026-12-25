---
name: create-schedule-theme
description: Designs and creates a single-file auto-discovered SalatSign/SalatSchedule ScheduleTheme in core-tv-ui/src/main/java/com/salatsign/tv/ui/themes/catalog/, runs contract tests, and generates 1080p Dark/Light PNG previews.
---

# Create Schedule Theme Skill

Use this skill when the developer asks to add a new visual layout or theme for the main prayer schedule screen in **SalatSign** and/or **SalatSchedule**.

## Workflow

1. **Clarify before writing code** — ask concise questions to confirm:
   - Theme `id` (`[a-z0-9_]{3,48}`), English & Bahasa Indonesia `name` and `description`.
   - Target hosts (`SALATSIGN`, `SALATSCHEDULE`, or both).
   - Arrangement: reusing `slots.prayerCards` vs. custom prayer list from `state.prayerTimesDay`, and placement of `slots.header`, `slots.extras`, and `slots.hero`.
   - Palette: shared defaults, dark-only (`lightColors = null`), or custom `darkColors`/`lightColors` (must pass ≥ 4.5:1 contrast).
2. **Create exactly ONE file**:
   `core-tv-ui/src/main/java/com/salatsign/tv/ui/themes/catalog/<PascalName>Theme.kt`
   - Include the GPL-3.0 SPDX header.
   - Define `object <PascalName>Theme : ScheduleTheme`.
   - **Always** render `slots.header` (preserves D-pad focus controls in SalatSchedule).
   - Do **not** add `overscanPadding()` (the host applies it).
   - Use `MaterialTheme.colorScheme` only (no hardcoded `AccentGold`/`AccentEmerald` text/icons).
   - Use `maxLines` + `TextOverflow.Ellipsis` everywhere.
   - Do **not** modify any other file (auto-discovery wires both TV Settings and the Phone Controller).
3. **Verify**:
   ```powershell
   .\gradlew.bat spotlessApply :core-tv-ui:testDebugUnitTest
   .\gradlew.bat :core-tv-ui:recordRoborazziDebug --tests "*ScheduleThemePreviewTest*" -PgenerateThemePreviews=true
   ```
4. **Inspect previews** in `core-tv-ui/build/outputs/theme-previews/<id>_<host>_<dark|light>.png` for clipping, spacing, overscan balance, and contrast.
