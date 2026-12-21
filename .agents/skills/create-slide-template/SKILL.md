---
name: create-slide-template
description: Interactively grills the developer to design a single-file auto-discovered SalatSign slide template (from a description and/or optional reference image), creates the file in ui/templates/catalog/, runs contract tests, and inspects 1080p Dark/Light PNG previews.
---

# Skill: Create Single-File SalatSign Slide Template

## Workflow
1. Read [`docs/SLIDE_TEMPLATES.md`](../../../docs/SLIDE_TEMPLATES.md) for the exact `SlideTemplate`, `TemplateField`, and `TemplateComponents` API contract and design rules.
2. **Grill the developer first (reference image is optional):**
   - Before writing any code, interview the developer with concise clarifying questions (using interactive multi-choice prompts when supported) and keep asking follow-ups until the template spec is clear — or the developer explicitly asks to proceed with your best defaults.
   - Clarify:
     - **Purpose & category** (`ANNOUNCEMENT`, `PROGRAMS`, `DONATION`, `EVENT`, `RAMADAN`, `COMMUNITY`), English/Indonesian name & description, and suggested duration (`10–60s`).
     - **Layout & visual elements** (title/subtitle, cards/table/columns/QR, pills/badges, footer). Default to the clean solid `TemplateScaffold` background (no top accent bar, no geometric pattern, no eyebrow above the title, and no divider under the subtitle unless requested). If an image is attached, confirm which elements to keep, adapt, or drop.
     - **Consistent field keys & labels** (reuse when present so every template feels cohesive in TV Settings and the Phone Controller):
       - Main title: key `"heading"`, label `LocalizedText("Title", "Judul")`
       - Text under the title: key `"subtitle"`, label `LocalizedText("Subtitle", "Subjudul")`
       - Mosque footer toggle: key `"showMosqueFooter"`, label `LocalizedText("Show mosque name at the bottom", "Tampilkan nama masjid di bawah")`, with `Modifier.padding(top = if (compact) 10.dp else 18.dp)`
       - Optional footer note: key `"footerNote"`, label `LocalizedText("Footer note (optional)", "Catatan kaki (opsional)")`
     - **Editable fields** (`Text`, `Toggle`, `Choice`, `QrCode`, `RowList` columns and `minRows`/`maxRows`).
     - **Conditional states & accents** (optional inline badges, highlight/alert text, optional `TemplateMosqueFooter`).
     - **Overflow behavior** (compact spacing for `>= 5` rows, `maxLines` + ellipsis) and **de-identified sample defaults**.
3. Create **only one** Kotlin file:
   `app-salatsign/src/main/java/com/salatsign/tv/ui/templates/catalog/<PascalName>Template.kt`
   - Do **not** edit `strings.xml`, registries, ViewModels, `SalatSignLocalServer.kt`, or Phone Controller web assets.
   - Start with the repository GPL-3.0 SPDX header.
   - Follow `MaterialTheme.colorScheme` (plus `LocalIsDarkTheme.current` if needed) so both Dark and Light themes stay legible.
   - Wrap the layout in `TemplateScaffold`, enforce `maxLines` + `TextOverflow.Ellipsis`, and use compact spacing when row counts grow (`>= 5` rows).
   - Replace real addresses, phone numbers, names, or URLs from reference photos with generic mosque sample placeholders; use `TemplateMosqueFooter(context)` for mosque identity.
4. Run formatting and contract verification:
   ```powershell
   ./gradlew spotlessApply :app-salatsign:testDebugUnitTest
   ```
5. Generate 1080p PNG previews in both themes:
   ```powershell
   ./gradlew :app-salatsign:recordRoborazziDebug --tests "*SlideTemplatePreviewTest*" -PgenerateTemplatePreviews=true
   ```
6. Inspect `app-salatsign/build/outputs/template-previews/<id>_dark.png` and `<id>_light.png` against the agreed design (and optional reference image), adjust spacing or typography if anything clips or feels cramped, and re-run steps 4–5 until clean.
