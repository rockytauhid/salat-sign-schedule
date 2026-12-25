# Contributing Schedule Themes (SalatSign & SalatSchedule)

Both **SalatSign** and **SalatSchedule** support **single-file, auto-discovered schedule themes** (`ScheduleTheme`). A theme combines a screen **arrangement (layout)** with optional **colour palettes** (`darkColors` and `lightColors`).

You can add a new theme by dropping **one Kotlin file** into:

```text
core-tv-ui/src/main/java/com/salatsign/tv/ui/themes/catalog/<PascalName>Theme.kt
```

You do **not** need to edit any other file:

- Gradle scans `catalog/*.kt` at build time using `GenerateCatalogRegistryTask` and generates `GeneratedScheduleThemeRegistry`.
- The **TV Settings** theme picker in **both apps** automatically lists every theme compatible with that host.
- The **SalatSign Phone Controller** (`GET /api/v1/meta`) automatically exposes every SalatSign-compatible theme.
- **Multi-TV sync** syncs `scheduleThemeId` across the mosque TV group while keeping per-TV Brightness (`themeMode`) local.
- If a saved theme id is removed or unknown, `ScheduleThemeRegistry.resolve(...)` falls back safely to `ClassicTheme` (`"classic"`).
- **No `strings.xml` edits** are required — names and descriptions live inline via `LocalizedText(en = "...", id = "...")`.

---

## Contract Summary

```kotlin
interface ScheduleTheme {
    val id: String // [a-z0-9_]{3,48}, persisted in settings
    val name: LocalizedText
    val description: LocalizedText
    val supportedHosts: Set<ScheduleHost> get() = ScheduleHost.entries.toSet()
    val darkColors: ColorScheme get() = DarkTvColorScheme
    val lightColors: ColorScheme? get() = LightTvColorScheme // null = dark-only (hides Brightness)

    @Composable
    fun Render(state: ScheduleThemeState, slots: ScheduleThemeSlots, modifier: Modifier)
}
```

### Three ways to author a theme (all in one file)

| Goal | What to override |
|---|---|
| New layout, shared colours | Nothing extra — inherits `DarkTvColorScheme` and `LightTvColorScheme` |
| New layout, dark-only | `override val lightColors: ColorScheme? = null` (hides Brightness setting) |
| Custom layout & palette | Override `darkColors` (and `lightColors` or `null`) |

### Slots vs. State

- **`ScheduleThemeState`** is pure read-only data (`prayerTimesDay`, `isViewingToday`, `strikePrayer`, `is24HourFormat`, `showArabicPrayerNames`, `isDarkTheme`, `appLanguage`, `cityName`, `zoneId`, and mosque branding).
- **`ScheduleThemeSlots`** provides host-rendered composables:
  - `header`: `LiveClockHeader` (includes **focusable D-pad controls** in SalatSchedule — **always render `slots.header`**).
  - `hero`: strike banner / next-prayer card / non-today summary card.
  - `prayerCards`: `PrayerCardsRow` (optional — a theme may draw its own prayer list from `state.prayerTimesDay`, as `VerticalTableTheme` does).
  - `extras`: optional subtle extra line (e.g. next Islamic event in SalatSchedule).

### Design Rules

- Hosts already apply `overscanPadding()` and the root background. Do **not** add extra overscan padding.
- Always use `MaterialTheme.colorScheme` (never hardcode `AccentGold` or `AccentEmerald` for text/icons).
- Every palette must pass **>= 4.5:1 WCAG contrast** for `onBackground`/`background`, `onSurface`/`surface`, and `primary`/`background` (verified by `ScheduleThemeContractTest`).
- Keep themes pure Compose with zero audio, notification, or network code (Decision D18).
- Always set `maxLines` + `TextOverflow.Ellipsis` so 6 cards + Jumu'ah/Iqamah never clip at 1080p.

---

## Quick Verification & Previews

```powershell
# Format and run all contract & unit tests
.\gradlew.bat spotlessApply :core-tv-ui:testDebugUnitTest

# Generate 1080p PNG previews into core-tv-ui/build/outputs/theme-previews/
.\gradlew.bat :core-tv-ui:recordRoborazziDebug --tests "*ScheduleThemePreviewTest*" -PgenerateThemePreviews=true
```
