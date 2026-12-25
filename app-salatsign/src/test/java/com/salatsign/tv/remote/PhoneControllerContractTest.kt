// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.remote

import com.salatsign.tv.data.api.ApiConstants
import com.salatsign.tv.data.api.MetaOptionDto
import com.salatsign.tv.data.api.PhoneControllerMetaRegistry
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.DefaultUrgentNoticePresets
import com.salatsign.tv.data.model.JumuahMode
import com.salatsign.tv.data.model.MAX_MOSQUE_NAME_LENGTH
import com.salatsign.tv.data.model.MAX_MOSQUE_TAGLINE_LENGTH
import com.salatsign.tv.data.model.MosqueFontPreset
import com.salatsign.tv.data.model.MosqueIconPreset
import com.salatsign.tv.data.model.PopularCityPresets
import com.salatsign.tv.data.model.PrayerSilentConfig
import com.salatsign.tv.data.model.SilentScreenConfig
import com.salatsign.tv.data.model.ThemeMode
import com.salatsign.tv.ui.templates.SlideTemplateRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Drift-detection contract tests ensuring the Phone Controller API metadata,
 * presets, slide templates, and static HTML stay in sync with `:core` enums,
 * defaults, and validation bounds.
 */
class PhoneControllerContractTest {

    private fun assertValidOptions(name: String, options: List<MetaOptionDto>) {
        assertTrue("$name must not be empty", options.isNotEmpty())
        val values = options.map { it.value }
        assertEquals("$name must not contain duplicate values: $values", values.distinct(), values)
        options.forEach { opt ->
            assertTrue("$name option '${opt.value}' must have non-blank en label", opt.label.en.isNotBlank())
            assertTrue("$name option '${opt.value}' must have non-blank id label", opt.label.id.isNotBlank())
        }
    }

    @Test
    fun meta_matchesCoreEnumsDefaultsAndBounds() {
        val meta = PhoneControllerMetaRegistry.build()
        val settings = AppSettings()

        assertEquals(ApiConstants.API_VERSION, meta.apiVersion)
        assertEquals(MAX_MOSQUE_NAME_LENGTH, meta.bounds.mosqueNameMaxLength)
        assertEquals(MAX_MOSQUE_TAGLINE_LENGTH, meta.bounds.mosqueSubtitleMaxLength)

        assertTrue(meta.bounds.latitudeMin < meta.bounds.latitudeMax)
        assertTrue(meta.bounds.longitudeMin < meta.bounds.longitudeMax)
        assertTrue(meta.bounds.prayerOffsetMinMinutes < meta.bounds.prayerOffsetMaxMinutes)
        assertTrue(meta.bounds.hijriOffsetMinDays < meta.bounds.hijriOffsetMaxDays)
        assertTrue(meta.bounds.noticeDurationMinMinutes <= meta.bounds.noticeDurationMaxMinutes)
        assertTrue(meta.bounds.scheduleDurationMinSeconds <= meta.bounds.scheduleDurationMaxSeconds)

        // Enum parity
        assertEquals(ThemeMode.entries.map { it.name }, meta.themeModes.map { it.value })
        assertEquals(JumuahMode.entries.map { it.name }, meta.jumuahModes.map { it.value })
        assertEquals(MosqueIconPreset.entries.map { it.name }, meta.mosqueIconPresets.map { it.value })
        assertEquals(MosqueFontPreset.entries.map { it.name }, meta.mosqueFontPresets.map { it.value })
        assertEquals(AppLanguage.ShippedLanguages.map { it.name }, meta.appLanguages.map { it.value })

        // Option list integrity (unique values + bilingual labels)
        assertValidOptions("calculationMethods", meta.calculationMethods)
        assertValidOptions("madhabs", meta.madhabs)
        assertValidOptions("highLatitudeRules", meta.highLatitudeRules)
        assertValidOptions("jumuahModes", meta.jumuahModes)
        assertValidOptions("hijriOffsets", meta.hijriOffsets)
        assertValidOptions("silentJumuahLeads", meta.silentJumuahLeads)
        assertValidOptions("silentJumuahDurations", meta.silentJumuahDurations)
        assertValidOptions("noticeDurations", meta.noticeDurations)
        assertValidOptions("mosqueIconPresets", meta.mosqueIconPresets)
        assertValidOptions("mosqueFontPresets", meta.mosqueFontPresets)
        assertValidOptions("appLanguages", meta.appLanguages)
        assertValidOptions("themeModes", meta.themeModes)
        assertValidOptions("timeFormats", meta.timeFormats)
        assertValidOptions("slideDurations", meta.slideDurations)

        // Defaults must match AppSettings and exist in allowed option lists
        assertEquals(settings.calculationMethodName, meta.defaults.calculationMethodName)
        assertEquals(settings.madhab, meta.defaults.madhab)
        assertEquals(settings.highLatitudeRule ?: "NONE", meta.defaults.highLatitudeRule)
        assertEquals(settings.jumuahMode.name, meta.defaults.jumuahMode)
        assertEquals(settings.hijriOffsetDays, meta.defaults.hijriOffsetDays)
        assertEquals(settings.silentScreen.jumuahLeadMinutes, meta.defaults.silentJumuahLeadMinutes)
        assertEquals(settings.silentScreen.jumuahDurationMinutes, meta.defaults.silentJumuahDurationMinutes)
        assertEquals(settings.mosqueIconPreset.name, meta.defaults.mosqueIconPreset)
        assertEquals(settings.mosqueFontPreset.name, meta.defaults.mosqueFontPreset)
        assertEquals(settings.scheduleThemeId, meta.defaults.scheduleThemeId)
        assertEquals(settings.themeMode.name, meta.defaults.themeMode)
        assertEquals(settings.is24HourFormat, meta.defaults.is24HourFormat)
        assertEquals(settings.scheduleDurationSeconds, meta.defaults.scheduleDurationSeconds)

        assertTrue(meta.calculationMethods.any { it.value == meta.defaults.calculationMethodName })
        assertTrue(meta.madhabs.any { it.value == meta.defaults.madhab })
        assertTrue(meta.highLatitudeRules.any { it.value == meta.defaults.highLatitudeRule })
        assertTrue(meta.jumuahModes.any { it.value == meta.defaults.jumuahMode })
        assertTrue(meta.hijriOffsets.any { it.value == meta.defaults.hijriOffsetDays.toString() })
        assertTrue(meta.silentJumuahLeads.any { it.value == meta.defaults.silentJumuahLeadMinutes.toString() })
        assertTrue(meta.silentJumuahDurations.any { it.value == meta.defaults.silentJumuahDurationMinutes.toString() })
        assertTrue(meta.noticeDurations.any { it.value == meta.defaults.noticeDurationMinutes.toString() })
        assertTrue(meta.slideDurations.any { it.value == meta.defaults.slideDurationSeconds.toString() })

        // Silent screen bounds check
        meta.silentJumuahLeads.map { it.value.toInt() }.forEach { mins ->
            assertTrue(
                "silentJumuahLead $mins out of SilentScreenConfig bounds",
                mins in SilentScreenConfig.MIN_LEAD_MINUTES..SilentScreenConfig.MAX_LEAD_MINUTES
            )
        }
        meta.silentJumuahDurations.map { it.value.toInt() }.forEach { mins ->
            assertTrue(
                "silentJumuahDuration $mins out of SilentScreenConfig bounds",
                mins in SilentScreenConfig.MIN_JUMUAH_DURATION_MINUTES..SilentScreenConfig.MAX_JUMUAH_DURATION_MINUTES
            )
        }
        assertTrue(meta.dailySilentDurationOptions.isNotEmpty())
        meta.dailySilentDurationOptions.forEach { mins ->
            assertTrue(
                "dailySilentDurationOption $mins out of PrayerSilentConfig bounds",
                mins in PrayerSilentConfig.MIN_DURATION_MINUTES..PrayerSilentConfig.MAX_DURATION_MINUTES
            )
        }
        assertTrue(meta.scheduleDurationChips.isNotEmpty())
        meta.scheduleDurationChips.forEach { secs ->
            assertTrue(
                "scheduleDurationChip $secs out of bounds",
                secs in meta.bounds.scheduleDurationMinSeconds..meta.bounds.scheduleDurationMaxSeconds
            )
        }
    }

    @Test
    fun noticePresets_areUniqueLocalizedAndWithinBounds() {
        val meta = PhoneControllerMetaRegistry.build()
        assertTrue(DefaultUrgentNoticePresets.isNotEmpty())
        val ids = DefaultUrgentNoticePresets.map { it.id }
        assertEquals("Preset IDs must be unique", ids.distinct(), ids)

        DefaultUrgentNoticePresets.forEach { p ->
            assertTrue("Preset '${p.id}' chipLabel.en blank", p.chipLabel.en.isNotBlank())
            assertTrue("Preset '${p.id}' chipLabel.id blank", p.chipLabel.id.isNotBlank())
            assertTrue("Preset '${p.id}' title.en blank", p.title.en.isNotBlank())
            assertTrue("Preset '${p.id}' title.id blank", p.title.id.isNotBlank())
            assertTrue("Preset '${p.id}' message.en blank", p.message.en.isNotBlank())
            assertTrue("Preset '${p.id}' message.id blank", p.message.id.isNotBlank())
            assertTrue(
                "Preset '${p.id}' title.en exceeds max length",
                p.title.en.length <= meta.bounds.noticeTitleMaxLength
            )
            assertTrue(
                "Preset '${p.id}' title.id exceeds max length",
                p.title.id.length <= meta.bounds.noticeTitleMaxLength
            )
            assertTrue(
                "Preset '${p.id}' message.en exceeds max length",
                p.message.en.length <= meta.bounds.noticeMessageMaxLength
            )
            assertTrue(
                "Preset '${p.id}' message.id exceeds max length",
                p.message.id.length <= meta.bounds.noticeMessageMaxLength
            )
        }
    }

    @Test
    fun locationPresets_referenceValidMetaCalculationMethodsAndBounds() {
        val meta = PhoneControllerMetaRegistry.build()
        val validMethods = meta.calculationMethods.map { it.value }.toSet()
        PopularCityPresets.forEach { city ->
            assertTrue(
                "City '${city.name}' uses unknown calculationMethod '${city.calculationMethod}'",
                city.calculationMethod in validMethods
            )
            assertTrue(
                "City '${city.name}' latitude out of bounds",
                city.latitude in meta.bounds.latitudeMin..meta.bounds.latitudeMax
            )
            assertTrue(
                "City '${city.name}' longitude out of bounds",
                city.longitude in meta.bounds.longitudeMin..meta.bounds.longitudeMax
            )
        }
    }

    @Test
    fun slideTemplates_areValidAndUseAllowedDurations() {
        val meta = PhoneControllerMetaRegistry.build()
        val validDurations = meta.slideDurations.map { it.value.toInt() }.toSet()
        val templates = SlideTemplateRegistry.all.map(SlideTemplateRegistry::toSchemaDto)
        assertTrue(templates.isNotEmpty())
        val ids = templates.map { it.id }
        assertEquals("Slide template IDs must be unique", ids.distinct(), ids)

        templates.forEach { tpl ->
            assertTrue("Template '${tpl.id}' name.en blank", tpl.name.en.isNotBlank())
            assertTrue("Template '${tpl.id}' name.id blank", tpl.name.id.isNotBlank())
            assertTrue("Template '${tpl.id}' description.en blank", tpl.description.en.isNotBlank())
            assertTrue("Template '${tpl.id}' description.id blank", tpl.description.id.isNotBlank())
            assertTrue(
                "Template '${tpl.id}' defaultDurationSeconds=${tpl.defaultDurationSeconds} not in meta.slideDurations=$validDurations",
                tpl.defaultDurationSeconds in validDurations
            )
            val fieldKeys = tpl.fields.map { it.key }
            assertEquals("Template '${tpl.id}' field keys must be unique", fieldKeys.distinct(), fieldKeys)
        }
    }

    @Test
    fun phoneControllerHtml_containsNoHardcodedServerDrivenOptionsOrNoticePresets() {
        val candidates = listOf(
            File("src/main/assets/phone_controller/index.html"),
            File("app-salatsign/src/main/assets/phone_controller/index.html")
        )
        val htmlFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate phone_controller/index.html from ${File(".").absolutePath}")
        val html = htmlFile.readText()

        assertFalse("index.html must not hardcode presetDriveway", html.contains("presetDriveway"))
        assertFalse("index.html must not hardcode presetWudu", html.contains("presetWudu"))
        assertFalse("index.html must not hardcode presetSafety", html.contains("presetSafety"))

        val dynamicSelectIds = listOf(
            "slideDuration",
            "imgSlideDuration",
            "tplSlideDuration",
            "calSlideDuration",
            "quranDur",
            "locCalcMethod",
            "locMadhab",
            "locHighLatRule",
            "jumuahMode",
            "hijriOffset",
            "silentJumuahLead",
            "silentJumuahDur",
            "noticeDuration",
            "mosqueIconPreset",
            "mosqueFontPreset",
            "scheduleThemeId",
            "appLanguage",
            "themeMode",
            "is24Hour"
        )
        dynamicSelectIds.forEach { id ->
            val regex = Regex("""<select\s+[^>]*id="$id"[^>]*>(.*?)</select>""", RegexOption.DOT_MATCHES_ALL)
            val match = regex.find(html) ?: error("Missing <select id=\"$id\"> in index.html")
            assertFalse(
                "<select id=\"$id\"> must not contain hardcoded <option> tags",
                match.groupValues[1].contains("<option")
            )
        }
    }
}
