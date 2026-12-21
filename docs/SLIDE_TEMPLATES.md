# Contributing Slide Templates (SalatSign)

SalatSign supports **single-file, auto-discovered slide templates**. You can add a new customizable slide layout by dropping **one Kotlin file** into:

```text
app-salatsign/src/main/java/com/salatsign/tv/ui/templates/catalog/<PascalName>Template.kt
```

You do **not** need to edit any other file:

- Gradle scans `catalog/*.kt` at build time and registers every `object <Name>Template : SlideTemplate`.
- The **TV Settings** picker and D-pad editor are generated automatically from your template's `fields` list.
- The **Phone Controller** web form (`GET /api/v1/slide-templates`) is generated automatically from the same schema.
- **Multi-TV sync** and fallback text rendering on older TVs work automatically.
- **No `strings.xml` edits** are required — labels live inline via `LocalizedText(en = "...", id = "...")`.

---

## Quick Verification

Run these commands from the repo root after adding your template file:

```powershell
# Format and run all unit & template contract tests (1080p Dark & Light Robolectric checks)
./gradlew spotlessApply :app-salatsign:testDebugUnitTest

# Generate 1080p PNG previews (Dark & Light) into app-salatsign/build/outputs/template-previews/
./gradlew :app-salatsign:recordRoborazziDebug --tests "*SlideTemplatePreviewTest*" -PgenerateTemplatePreviews=true
```

Inspect `<your_template_id>_dark.png` and `<your_template_id>_light.png` to verify spacing, contrast, and text truncation in both themes.

---

## Copy-Paste AI / LLM Prompt (Optional Image or Description → Single Kotlin Template)

Copy everything inside the box below and paste it into ChatGPT, Claude, Gemini, or any coding agent. **Attaching a reference image/photo is optional** — you can attach a photo, describe your layout in words, or both. The prompt instructs the AI to **grill you with focused clarifying questions** before generating the file.

````text
You are contributing ONE self-contained Android TV Jetpack Compose slide template to the SalatSign repository.

TASK:
Help the developer design and generate ONE Kotlin file named:
  app-salatsign/src/main/java/com/salatsign/tv/ui/templates/catalog/<PascalName>Template.kt

It must define exactly one object implementing SlideTemplate:
  object <PascalName>Template : SlideTemplate

STEP 1 — GRILL THE DEVELOPER FIRST (DO NOT WRITE CODE YET):
The developer may attach a reference image/photo (OPTIONAL), provide a short description, or both.
Before writing any Kotlin code, interview the developer with concise, focused questions to clarify anything ambiguous or unstated, and keep asking follow-up questions in rounds until the design is unambiguous and the developer confirms they are ready to generate. Cover:
- Purpose & category: What is this slide for (announcement, weekly programs, donation/QR, event, Ramadan, community)? What should its English & Bahasa Indonesia name and short description be?
- Layout & visual hierarchy: Title/subtitle? Single card, two-column split, table/rows, badges/pills, icon accents, or footer? (Default to a clean solid background with no top accent bar, no pattern, no eyebrow, and no divider under the subtitle unless requested. If an image was attached, confirm which elements to keep, adapt, or drop.)
- Editable fields & schema: Which pieces should a mosque admin be able to edit from TV Settings or Phone Controller? Map each to Text (single vs multiline, required, max length), Toggle, Choice (options), QrCode, or RowList (columns, minRows/maxRows).
- Dynamic/conditional behavior: Should any badge, note, highlight state, or row accent toggle conditionally (e.g. "Ladies Only" pill, "On Break" alert style, optional mosque branding footer via `TemplateMosqueFooter(context)`)?
- Overflow & readability: How should it adapt with maximum rows or long text (compact mode at >= 5 rows, maxLines/ellipsis)?
- Defaults & duration: Suggested display duration (10–60s) and generic de-identified sample content for the default preview.
Only generate the Kotlin file once all key decisions are confirmed (or the developer explicitly says "go ahead with your best defaults").

STEP 2 — GENERATE THE SINGLE FILE (STRICT RULES):
1. ONE FILE ONLY. Do not modify any other file (no strings.xml, no registry lists, no ViewModels, no server code, no HTML/JS).
2. Begin the file with this exact header:
   // SPDX-License-Identifier: GPL-3.0-or-later
   // Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors
   package com.salatsign.tv.ui.templates.catalog
3. THEME-FOLLOWING COLOURS ONLY. Never hardcode a fixed light-only or dark-only background or text colour. Read colours from `MaterialTheme.colorScheme` (`primary`, `secondary`, `background`, `surface`, `surfaceVariant`, `onBackground`, `onSurface`, `onPrimary`, `onSecondary`, `error`) and optionally `LocalIsDarkTheme.current` for subtle alpha differences. Both Dark and Light themes must have crisp readability.
4. 10-FOOT ANDROID TV LAYOUT (960x540dp, 1080p xhdpi):
   - Wrap your root composable in `TemplateScaffold(modifier = modifier)`.
   - Switch to compact spacing/fonts when a row list has >= 5 rows so nothing clips off-screen.
   - Always set `maxLines` and `overflow = TextOverflow.Ellipsis` on `Text` composables.
   - Keep text legible from 3-5 metres (>= 16.sp metadata/badges, 20-26.sp body/table rows, 36-48.sp headings).
5. DE-IDENTIFIED GENERIC DEFAULTS:
   - Replace any real mosque name, street address, phone number, bank account, email, or website visible in the photo with generic sample placeholders (e.g. "Sample Community Mosque", "https://example.org").
   - When the photo shows mosque identity at the bottom, add a `showMosqueFooter` Toggle field and render `TemplateMosqueFooter(context = context, extraNote = ...)`.
6. BILINGUAL LABELS:
   - Provide `LocalizedText(en = "...", id = "...")` in English and Bahasa Indonesia for `name`, `description`, every field `label`, `placeholder`, and choice option label.
7. CONSISTENT FIELD KEYS & LABELS:
   - Reuse these exact keys and bilingual labels whenever the element is present:
     - Main title: key `"heading"`, label `LocalizedText("Title", "Judul")`
     - Text directly under the title: key `"subtitle"`, label `LocalizedText("Subtitle", "Subjudul")`
     - Mosque footer toggle: key `"showMosqueFooter"`, label `LocalizedText("Show mosque name at the bottom", "Tampilkan nama masjid di bawah")`, rendered with `Modifier.padding(top = if (compact) 10.dp else 18.dp)`
     - Optional footer note: key `"footerNote"`, label `LocalizedText("Footer note (optional)", "Catatan kaki (opsional)")`
   - Do not add a small label (eyebrow) above the title, and rely on `TemplateScaffold` / `TemplateHeaderBlock` defaults (clean solid background, no top accent bar, no geometric pattern, no diamond divider) unless explicitly requested.
8. API 26 & SPOTLESS:
   - Use `androidx.tv.material3.{Icon, MaterialTheme, Text}` and standard `androidx.compose.*` APIs compatible with Android API 26.
   - Use 4-space indentation and end the file with a newline.
   - Stable `id` must match `^[a-z0-9_]{3,48}$` (e.g. "weekly_gatherings").
   - `defaultDurationSeconds` must be in `10..60`.
   - Every `TemplateField` key and every `TemplateRowColumn` key inside a `RowList` must be unique.
   - For `RowList`: `1 <= minRows <= maxRows <= 12`.

EXACT AVAILABLE APIs (do NOT invent properties or classes that are not listed here):

// Package: com.salatsign.tv.data.model
@Serializable data class LocalizedText(val en: String = "", val id: String = en) {
    fun resolve(language: AppLanguage): String
}
@Serializable enum class TemplateCategory { ANNOUNCEMENT, PROGRAMS, DONATION, EVENT, RAMADAN, COMMUNITY }
@Serializable data class TemplateChoiceOption(val value: String, val label: LocalizedText)
@Serializable enum class TemplateColumnKind { TEXT, TOGGLE, CHOICE }
@Serializable data class TemplateRowColumn(
    val key: String,
    val label: LocalizedText,
    val kind: TemplateColumnKind = TemplateColumnKind.TEXT,
    val placeholder: LocalizedText = LocalizedText(""),
    val defaultValue: String = "",
    val maxLength: Int = 80,
    val options: List<TemplateChoiceOption> = emptyList(),
    val weight: Float = 1f
)
sealed interface TemplateField {
    data class Text(
        val key: String,
        val label: LocalizedText,
        val placeholder: LocalizedText = LocalizedText(""),
        val defaultValue: String = "",
        val maxLength: Int = 120,
        val multiline: Boolean = false,
        val required: Boolean = false
    ) : TemplateField

    data class Toggle(
        val key: String,
        val label: LocalizedText,
        val description: LocalizedText = LocalizedText(""),
        val defaultValue: Boolean = false
    ) : TemplateField

    data class Choice(
        val key: String,
        val label: LocalizedText,
        val options: List<TemplateChoiceOption>,
        val defaultValue: String
    ) : TemplateField

    data class QrCode(
        val key: String,
        val label: LocalizedText,
        val placeholder: LocalizedText = LocalizedText("https://example.org"),
        val defaultValue: String = "",
        val maxLength: Int = 240
    ) : TemplateField

    data class RowList(
        val key: String,
        val label: LocalizedText,
        val minRows: Int = 1,
        val maxRows: Int = 8,
        val columns: List<TemplateRowColumn>,
        val defaultRows: List<Map<String, String>> = emptyList()
    ) : TemplateField
}
data class TemplateSlideData(
    val fields: Map<String, String> = emptyMap(),
    val rows: Map<String, List<Map<String, String>>> = emptyMap()
) {
    fun text(key: String, fallback: String = ""): String
    fun boolean(key: String, fallback: Boolean = false): Boolean
    fun rows(key: String): List<Map<String, String>>
}

// Package: com.salatsign.tv.ui.templates.contract
data class TemplateRenderContext(
    val mosqueName: String = "",
    val mosqueSubtitle: String = "",
    val mosqueLogoFile: File? = null,
    val isDarkTheme: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.EN,
    val is24HourFormat: Boolean = false,
    val prayerTimesDay: PrayerTimesDay? = null
)
interface SlideTemplate {
    val id: String
    val name: LocalizedText
    val description: LocalizedText
    val category: TemplateCategory
    val defaultDurationSeconds: Int get() = 20
    val fields: List<TemplateField>

    @Composable
    fun Render(data: TemplateSlideData, context: TemplateRenderContext, modifier: Modifier)
}

// Package: com.salatsign.tv.ui.templates.kit
@Composable fun TemplateScaffold(
    modifier: Modifier = Modifier,
    showGeometricPattern: Boolean = false,
    topAccentBar: Boolean = false,
    content: @Composable BoxScope.() -> Unit
)
@Composable fun IslamicGeometricPatternBackground(modifier: Modifier = Modifier, alpha: Float = 0.06f)
@Composable fun OrnamentalDiamondDivider(modifier: Modifier = Modifier, width: Dp = 220.dp)
@Composable fun TemplateHeaderBlock(
    heading: String,
    modifier: Modifier = Modifier,
    eyebrow: String = "",
    subtitle: String = "",
    showDivider: Boolean = false,
    compact: Boolean = false
)
@Composable fun TemplatePillBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    subText: String = ""
)
@Composable fun TemplateQrCode(payload: String, modifier: Modifier = Modifier, size: Dp = 180.dp)
@Composable fun TemplateMosqueFooter(
    context: TemplateRenderContext,
    modifier: Modifier = Modifier,
    extraNote: String = ""
)

// Theme helpers:
// com.salatsign.tv.ui.theme.TvTypography (HeaderTitle, CardTitle, BodyLabel, ButtonText, Subtitle)
// com.salatsign.tv.ui.theme.LocalIsDarkTheme (compositionLocalOf { true })

OUTPUT:
Return only the complete Kotlin source file (no extra prose needed unless you are asked to write the file directly into the repo).
````

---

## Reference Examples in This Repo

- [`TextAnnouncementTemplate.kt`](../app-salatsign/src/main/java/com/salatsign/tv/ui/templates/catalog/TextAnnouncementTemplate.kt) — multi-row text list with per-row alignment & size choices.
- [`DonationQrTemplate.kt`](../app-salatsign/src/main/java/com/salatsign/tv/ui/templates/catalog/DonationQrTemplate.kt) — appeal layout with offline scannable QR code.
- [`WeeklyGatheringsTemplate.kt`](../app-salatsign/src/main/java/com/salatsign/tv/ui/templates/catalog/WeeklyGatheringsTemplate.kt) — recurring programs table with day badges, audience pills, clock icons, and break alerts.
