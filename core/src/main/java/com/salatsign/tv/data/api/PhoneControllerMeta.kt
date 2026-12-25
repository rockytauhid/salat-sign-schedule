// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.data.api

import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.DEFAULT_SCHEDULE_THEME_ID
import com.salatsign.tv.data.model.JumuahMode
import com.salatsign.tv.data.model.LocalizedText
import com.salatsign.tv.data.model.MAX_MOSQUE_NAME_LENGTH
import com.salatsign.tv.data.model.MAX_MOSQUE_TAGLINE_LENGTH
import com.salatsign.tv.data.model.MosqueFontPreset
import com.salatsign.tv.data.model.MosqueIconPreset
import com.salatsign.tv.data.model.ThemeMode
import kotlinx.serialization.Serializable

/**
 * A single selectable option returned by `GET /api/v1/meta`.
 */
@Serializable
data class MetaOptionDto(
    val value: String,
    val label: LocalizedText
)

/**
 * Validation and length bounds shared between the server and the Phone Controller.
 */
@Serializable
data class MetaBoundsDto(
    val mosqueNameMaxLength: Int = MAX_MOSQUE_NAME_LENGTH,
    val mosqueSubtitleMaxLength: Int = MAX_MOSQUE_TAGLINE_LENGTH,
    val cityNameMaxLength: Int = 80,
    val zoneIdMaxLength: Int = 64,
    val slideTitleMaxLength: Int = 80,
    val noticeTitleMaxLength: Int = 60,
    val noticeMessageMaxLength: Int = 240,
    val noticeDurationMinMinutes: Int = 1,
    val noticeDurationMaxMinutes: Int = 60,
    val latitudeMin: Double = -90.0,
    val latitudeMax: Double = 90.0,
    val longitudeMin: Double = -180.0,
    val longitudeMax: Double = 180.0,
    val prayerOffsetMinMinutes: Int = -30,
    val prayerOffsetMaxMinutes: Int = 30,
    val hijriOffsetMinDays: Int = -2,
    val hijriOffsetMaxDays: Int = 2,
    val maxJumuahSittings: Int = 3,
    val scheduleDurationMinSeconds: Int = 10,
    val scheduleDurationMaxSeconds: Int = 600,
    val recommendedMaxCycleSeconds: Int = 180
)

/**
 * Default values for Phone Controller controls derived from [AppSettings].
 */
@Serializable
data class MetaDefaultsDto(
    val calculationMethodName: String,
    val madhab: String,
    val highLatitudeRule: String,
    val jumuahMode: String,
    val hijriOffsetDays: Int,
    val silentJumuahLeadMinutes: Int,
    val silentJumuahDurationMinutes: Int,
    val noticeDurationMinutes: Int,
    val mosqueIconPreset: String,
    val mosqueFontPreset: String,
    val scheduleThemeId: String = DEFAULT_SCHEDULE_THEME_ID,
    val appLanguage: String,
    val themeMode: String,
    val is24HourFormat: Boolean,
    val slideDurationSeconds: Int,
    val scheduleDurationSeconds: Int
)

/**
 * Server-driven metadata/schema payload for `GET /api/v1/meta`.
 * Keeps Phone Controller `<select>` options, defaults, and bounds in sync with `:core`.
 */
@Serializable
data class PhoneControllerMetaResponse(
    val apiVersion: Int,
    val calculationMethods: List<MetaOptionDto>,
    val madhabs: List<MetaOptionDto>,
    val highLatitudeRules: List<MetaOptionDto>,
    val jumuahModes: List<MetaOptionDto>,
    val hijriOffsets: List<MetaOptionDto>,
    val silentJumuahLeads: List<MetaOptionDto>,
    val silentJumuahDurations: List<MetaOptionDto>,
    val noticeDurations: List<MetaOptionDto>,
    val mosqueIconPresets: List<MetaOptionDto>,
    val mosqueFontPresets: List<MetaOptionDto>,
    val scheduleThemes: List<MetaOptionDto> = emptyList(),
    val appLanguages: List<MetaOptionDto>,
    val themeModes: List<MetaOptionDto>,
    val timeFormats: List<MetaOptionDto>,
    val slideDurations: List<MetaOptionDto>,
    val scheduleDurationChips: List<Int>,
    val dailySilentDurationOptions: List<Int>,
    val bounds: MetaBoundsDto,
    val defaults: MetaDefaultsDto
)

object PhoneControllerMetaRegistry {
    val ALLOWED_MADHABS: List<String> = listOf("SHAFI", "HANAFI")
    val ALLOWED_HIGH_LATITUDE_RULES: List<String> = listOf(
        "NONE",
        "MIDDLE_OF_THE_NIGHT",
        "SEVENTH_OF_THE_NIGHT",
        "TWILIGHT_ANGLE"
    )
    val ALLOWED_CALCULATION_METHODS: List<String> = listOf(
        "SINGAPORE",
        "MUSLIM_WORLD_LEAGUE",
        "UMM_AL_QURA",
        "EGYPTIAN",
        "KARACHI",
        "NORTH_AMERICA",
        "DUBAI",
        "QATAR",
        "KUWAIT",
        "TURKEY"
    )
    val HIJRI_OFFSETS: List<Int> = listOf(-2, -1, 0, 1, 2)
    val SILENT_JUMUAH_LEADS_MINUTES: List<Int> = listOf(0, 5, 10, 15)
    val SILENT_JUMUAH_DURATIONS_MINUTES: List<Int> = listOf(30, 45, 60, 75, 90)
    val NOTICE_DURATIONS_MINUTES: List<Int> = listOf(5, 10, 15)
    val SLIDE_DURATIONS_SECONDS: List<Int> = listOf(10, 15, 20, 25, 30, 45, 60)
    val SCHEDULE_DURATION_CHIPS_SECONDS: List<Int> = listOf(30, 60, 90, 120)
    val DAILY_SILENT_DURATIONS_MINUTES: List<Int> = listOf(10, 15, 20, 30)

    fun build(
        scheduleThemes: List<MetaOptionDto> = listOf(
            MetaOptionDto(DEFAULT_SCHEDULE_THEME_ID, LocalizedText("Classic Emerald", "Klasik Zamrud"))
        )
    ): PhoneControllerMetaResponse {
        val defaults = AppSettings()
        val bounds = MetaBoundsDto()
        return PhoneControllerMetaResponse(
            apiVersion = ApiConstants.API_VERSION,
            calculationMethods = listOf(
                MetaOptionDto("SINGAPORE", LocalizedText("Singapura / MABIMS", "Singapura / MABIMS")),
                MetaOptionDto("MUSLIM_WORLD_LEAGUE", LocalizedText("Muslim World League (MWL)", "Liga Muslim Dunia (MWL)")),
                MetaOptionDto("UMM_AL_QURA", LocalizedText("Umm al-Qura (Makkah)", "Umm al-Qura (Makkah)")),
                MetaOptionDto("EGYPTIAN", LocalizedText("Egyptian Authority", "Otoritas Mesir")),
                MetaOptionDto("KARACHI", LocalizedText("Univ. of Karachi", "Univ. Karachi")),
                MetaOptionDto("NORTH_AMERICA", LocalizedText("ISNA", "ISNA")),
                MetaOptionDto("DUBAI", LocalizedText("Dubai (UAE)", "Dubai (UEA)")),
                MetaOptionDto("QATAR", LocalizedText("Qatar", "Qatar")),
                MetaOptionDto("KUWAIT", LocalizedText("Kuwait", "Kuwait")),
                MetaOptionDto("TURKEY", LocalizedText("Turkey (Diyanet)", "Turki (Diyanet)"))
            ),
            madhabs = listOf(
                MetaOptionDto("SHAFI", LocalizedText("Shafi'i / Standard", "Syafi'i / Standar")),
                MetaOptionDto("HANAFI", LocalizedText("Hanafi", "Hanafi"))
            ),
            highLatitudeRules = listOf(
                MetaOptionDto("NONE", LocalizedText("None", "Tidak ada")),
                MetaOptionDto("MIDDLE_OF_THE_NIGHT", LocalizedText("Middle of the night", "Tengah malam")),
                MetaOptionDto("SEVENTH_OF_THE_NIGHT", LocalizedText("Seventh of the night", "Sepertujuh malam")),
                MetaOptionDto("TWILIGHT_ANGLE", LocalizedText("Twilight angle", "Sudut fajar/senja"))
            ),
            jumuahModes = JumuahMode.entries.map { mode ->
                when (mode) {
                    JumuahMode.FIXED -> MetaOptionDto(
                        mode.name,
                        LocalizedText("Fixed clock time (e.g. 13:00)", "Waktu tetap (mis. 13:00)")
                    )

                    JumuahMode.AFTER_ZUHR -> MetaOptionDto(
                        mode.name,
                        LocalizedText("Minutes after Dhuhr (e.g. +45 min)", "Menit setelah Zuhur (mis. +45 mnt)")
                    )
                }
            },
            hijriOffsets = HIJRI_OFFSETS.map { days ->
                val label = when {
                    days == 0 -> LocalizedText("0 (Umm al-Qura)", "0 (Umm al-Qura)")
                    days == -1 -> LocalizedText("-1 day", "-1 hari")
                    days == 1 -> LocalizedText("+1 day", "+1 hari")
                    days > 1 -> LocalizedText("+$days days", "+$days hari")
                    else -> LocalizedText("$days days", "$days hari")
                }
                MetaOptionDto(days.toString(), label)
            },
            silentJumuahLeads = SILENT_JUMUAH_LEADS_MINUTES.map { mins ->
                MetaOptionDto(mins.toString(), LocalizedText("$mins min", "$mins mnt"))
            },
            silentJumuahDurations = SILENT_JUMUAH_DURATIONS_MINUTES.map { mins ->
                MetaOptionDto(mins.toString(), LocalizedText("$mins min", "$mins mnt"))
            },
            noticeDurations = NOTICE_DURATIONS_MINUTES.map { mins ->
                MetaOptionDto(mins.toString(), LocalizedText("$mins minutes", "$mins menit"))
            },
            mosqueIconPresets = MosqueIconPreset.entries.map { preset ->
                when (preset) {
                    MosqueIconPreset.DOME_CRESCENT -> MetaOptionDto(preset.name, LocalizedText("Dome & Crescent", "Kubah & Bulan Sabit"))
                    MosqueIconPreset.MINARET -> MetaOptionDto(preset.name, LocalizedText("Minaret", "Menara"))
                    MosqueIconPreset.MIHRAB -> MetaOptionDto(preset.name, LocalizedText("Mihrab Arch", "Lengkungan Mihrab"))
                    MosqueIconPreset.CUSTOM -> MetaOptionDto(preset.name, LocalizedText("Custom Logo", "Logo Kustom"))
                }
            },
            mosqueFontPresets = MosqueFontPreset.entries.map { preset ->
                when (preset) {
                    MosqueFontPreset.MODERN_SANS -> MetaOptionDto(preset.name, LocalizedText("Modern Sans", "Modern Sans"))
                    MosqueFontPreset.TRADITIONAL_SERIF -> MetaOptionDto(preset.name, LocalizedText("Traditional Serif", "Serif Tradisional"))
                    MosqueFontPreset.ELEGANT_DISPLAY -> MetaOptionDto(preset.name, LocalizedText("Elegant Display", "Display Elegan"))
                    MosqueFontPreset.CLEAN_TECH -> MetaOptionDto(preset.name, LocalizedText("Clean Tech", "Clean Tech"))
                }
            },
            scheduleThemes = scheduleThemes,
            appLanguages = AppLanguage.ShippedLanguages.map { lang ->
                when (lang) {
                    AppLanguage.EN -> MetaOptionDto(lang.name, LocalizedText("English", "English"))
                    AppLanguage.ID -> MetaOptionDto(lang.name, LocalizedText("Bahasa Indonesia", "Bahasa Indonesia"))
                    AppLanguage.AR -> MetaOptionDto(lang.name, LocalizedText("Arabic", "Arab"))
                    AppLanguage.SYSTEM -> MetaOptionDto(lang.name, LocalizedText("System", "Sistem"))
                }
            },
            themeModes = ThemeMode.entries.map { mode ->
                when (mode) {
                    ThemeMode.ALWAYS_DARK -> MetaOptionDto(mode.name, LocalizedText("Always Dark", "Selalu Gelap"))
                    ThemeMode.ALWAYS_LIGHT -> MetaOptionDto(mode.name, LocalizedText("Always Light", "Selalu Terang"))
                    ThemeMode.AUTO_DAY_NIGHT -> MetaOptionDto(mode.name, LocalizedText("Automatic (Day / Night)", "Otomatis (Siang / Malam)"))
                }
            },
            timeFormats = listOf(
                MetaOptionDto("false", LocalizedText("12-hour (AM/PM)", "12 jam (AM/PM)")),
                MetaOptionDto("true", LocalizedText("24-hour (00:00)", "24 jam (00:00)"))
            ),
            slideDurations = SLIDE_DURATIONS_SECONDS.map { secs ->
                MetaOptionDto(secs.toString(), LocalizedText("${secs}s", "${secs}d"))
            },
            scheduleDurationChips = SCHEDULE_DURATION_CHIPS_SECONDS,
            dailySilentDurationOptions = DAILY_SILENT_DURATIONS_MINUTES,
            bounds = bounds,
            defaults = MetaDefaultsDto(
                calculationMethodName = defaults.calculationMethodName,
                madhab = defaults.madhab,
                highLatitudeRule = defaults.highLatitudeRule ?: "NONE",
                jumuahMode = defaults.jumuahMode.name,
                hijriOffsetDays = defaults.hijriOffsetDays,
                silentJumuahLeadMinutes = defaults.silentScreen.jumuahLeadMinutes,
                silentJumuahDurationMinutes = defaults.silentScreen.jumuahDurationMinutes,
                noticeDurationMinutes = 10,
                mosqueIconPreset = defaults.mosqueIconPreset.name,
                mosqueFontPreset = defaults.mosqueFontPreset.name,
                scheduleThemeId = defaults.scheduleThemeId,
                appLanguage = if (defaults.appLanguage in AppLanguage.ShippedLanguages) defaults.appLanguage.name else AppLanguage.EN.name,
                themeMode = defaults.themeMode.name,
                is24HourFormat = defaults.is24HourFormat,
                slideDurationSeconds = 15,
                scheduleDurationSeconds = defaults.scheduleDurationSeconds
            )
        )
    }
}
