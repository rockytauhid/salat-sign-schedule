// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.data.repository

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.salatsign.tv.data.model.AdhanAudioOption
import com.salatsign.tv.data.model.AdhanAudioType
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.CityPreset
import com.salatsign.tv.data.model.IslamicEventDefinitions
import com.salatsign.tv.data.model.JumuahMode
import com.salatsign.tv.data.model.MosqueFontPreset
import com.salatsign.tv.data.model.MosqueIconPreset
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerSilentConfig
import com.salatsign.tv.data.model.QuranSlideDefaults
import com.salatsign.tv.data.model.SilentAnchor
import com.salatsign.tv.data.model.SilentScreenConfig
import com.salatsign.tv.data.model.ThemeMode
import com.salatsign.tv.security.PinHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "salatsign_preferences")

class SettingsRepository(
    private val context: Context,
    private val secretCipher: com.salatsign.tv.security.SecretStorageCipher = com.salatsign.tv.security.AndroidKeystoreSecretCipher()
) : ISettingsRepository {

    private val _secretStorageKeyLost = kotlinx.coroutines.flow.MutableStateFlow(false)

    private object PreferencesKeys {
        val IS_SETUP_COMPLETED = booleanPreferencesKey("is_setup_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SCHEDULE_THEME_ID = stringPreferencesKey("schedule_theme_id")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val CITY_NAME = stringPreferencesKey("city_name")
        val ZONE_ID = stringPreferencesKey("zone_id")
        val CALCULATION_METHOD = stringPreferencesKey("calculation_method")
        val MADHAB = stringPreferencesKey("madhab")
        val HIGH_LATITUDE_RULE = stringPreferencesKey("high_latitude_rule")
        val HIJRI_OFFSET_DAYS = intPreferencesKey("hijri_offset_days")
        val HIJRI_CHANGE_AT_MIDNIGHT = booleanPreferencesKey("hijri_change_at_midnight")
        val PRE_PRAYER_REMINDER = booleanPreferencesKey("pre_prayer_reminder")
        val PRAYER_TIME_NOTIFICATION = booleanPreferencesKey("prayer_time_notification")

        // Per-prayer offsets (-30..+30 mins)
        val OFFSET_SUBUH = intPreferencesKey("offset_subuh")
        val OFFSET_SUNRISE = intPreferencesKey("offset_sunrise")
        val OFFSET_ZUHUR = intPreferencesKey("offset_zuhur")
        val OFFSET_ASHR = intPreferencesKey("offset_ashr")
        val OFFSET_MAGRIB = intPreferencesKey("offset_magrib")
        val OFFSET_ISYA = intPreferencesKey("offset_isya")

        // Per-prayer Iqamah (minutes after adhan)
        val IQAMAH_SUBUH = intPreferencesKey("iqamah_subuh")
        val IQAMAH_ZUHUR = intPreferencesKey("iqamah_zuhur")
        val IQAMAH_ASHR = intPreferencesKey("iqamah_ashr")
        val IQAMAH_MAGRIB = intPreferencesKey("iqamah_magrib")
        val IQAMAH_ISYA = intPreferencesKey("iqamah_isya")

        // Visual strike highlight at prayer time
        val SHOW_STRIKE_HIGHLIGHT = booleanPreferencesKey("show_strike_highlight")

        // Per-prayer adhan keys
        fun adhanTypeKey(prayer: Prayer) = stringPreferencesKey("adhan_type_${prayer.id}")
        fun adhanNameKey(prayer: Prayer) = stringPreferencesKey("adhan_name_${prayer.id}")
        fun adhanUriKey(prayer: Prayer) = stringPreferencesKey("adhan_uri_${prayer.id}")

        // SalatSign branding & slideshow settings
        val MOSQUE_NAME = stringPreferencesKey("mosque_name")
        val MOSQUE_SUBTITLE = stringPreferencesKey("mosque_subtitle")
        val MOSQUE_LOGO_URI = stringPreferencesKey("mosque_logo_uri")
        val MOSQUE_ICON_PRESET = stringPreferencesKey("mosque_icon_preset")
        val MOSQUE_FONT_PRESET = stringPreferencesKey("mosque_font_preset")
        val SCHEDULE_DURATION_SECONDS = intPreferencesKey("schedule_duration_seconds")
        val RETURN_TO_SCHEDULE_AFTER_EACH_SLIDE = booleanPreferencesKey("return_to_schedule_after_each_slide")
        val SLIDE_ROTATION_ORDER = stringPreferencesKey("slide_rotation_order")

        // Jumu'ah (Friday) settings - SalatSign only (D16)
        val JUMUAH_MODE = stringPreferencesKey("jumuah_mode")
        val JUMUAH_TIMES = stringPreferencesKey("jumuah_times")

        // Security / Admin PIN keys
        val HOME_MODE_PIN_REQUIRED = booleanPreferencesKey("home_mode_pin_required")
        val HAS_CUSTOM_PIN = booleanPreferencesKey("has_custom_pin")
        val PIN_SALT_HEX = stringPreferencesKey("pin_salt_hex")
        val PIN_HASH_HEX = stringPreferencesKey("pin_hash_hex")
        val PIN_FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
        val PIN_LOCKED_UNTIL_EPOCH_MILLIS = longPreferencesKey("pin_locked_until_epoch_millis")
        val DEFAULT_PIN_PROMPT_DISMISSED = booleanPreferencesKey("default_pin_prompt_dismissed")
        val ADHAN_HINT_DISMISSED = booleanPreferencesKey("adhan_hint_dismissed")

        // Localization & Display Option keys
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val IS_24_HOUR_FORMAT = booleanPreferencesKey("is_24_hour_format")
        val SHOW_ARABIC_PRAYER_NAMES = booleanPreferencesKey("show_arabic_prayer_names")

        // Silent Screen keys (SalatSign only)
        val SILENT_JUMUAH_ENABLED = booleanPreferencesKey("silent_jumuah_enabled")
        val SILENT_JUMUAH_LEAD_MINUTES = intPreferencesKey("silent_jumuah_lead_minutes")
        val SILENT_JUMUAH_DURATION_MINUTES = intPreferencesKey("silent_jumuah_duration_minutes")
        val MANUAL_SILENT_UNTIL_EPOCH_MILLIS = longPreferencesKey("manual_silent_until_epoch_millis")
        fun silentPrayerEnabledKey(prayer: Prayer) = booleanPreferencesKey("silent_enabled_${prayer.id}")
        fun silentPrayerAnchorKey(prayer: Prayer) = stringPreferencesKey("silent_anchor_${prayer.id}")
        fun silentPrayerLeadKey(prayer: Prayer) = intPreferencesKey("silent_lead_${prayer.id}")
        fun silentPrayerDurationKey(prayer: Prayer) = intPreferencesKey("silent_duration_${prayer.id}")

        // Islamic Calendar Events keys
        val ENABLED_ISLAMIC_EVENT_IDS = stringPreferencesKey("enabled_islamic_event_ids")
        val SHOW_NEXT_EVENT_ON_HOME = booleanPreferencesKey("show_next_event_on_home")
        val ISLAMIC_CALENDAR_SLIDE_ENABLED = booleanPreferencesKey("islamic_calendar_slide_enabled")
        val ISLAMIC_CALENDAR_SLIDE_DURATION_SECONDS = intPreferencesKey("islamic_calendar_slide_duration_seconds")

        // Offline Quran Verse Slide keys (SalatSign only)
        val QURAN_VERSE_ENABLED = booleanPreferencesKey("quran_verse_enabled")
        val QURAN_SHOW_TRANSLATION = booleanPreferencesKey("quran_show_translation")
        val QURAN_VERSE_DURATION_SECONDS = intPreferencesKey("quran_verse_duration_seconds")
        val QURAN_SHUFFLE_BAG_STATE = stringPreferencesKey("quran_shuffle_bag_state")

        // Android TV Screensaver keys (SalatSchedule only)
        val SCREENSAVER_SCHEDULE_ENABLED = booleanPreferencesKey("screensaver_schedule_enabled")
        val SCREENSAVER_CALENDAR_ENABLED = booleanPreferencesKey("screensaver_calendar_enabled")
        val SCREENSAVER_QURAN_ENABLED = booleanPreferencesKey("screensaver_quran_enabled")
        val SCREENSAVER_SCHEDULE_DURATION_SECONDS = intPreferencesKey("screensaver_schedule_duration_seconds")
        val SCREENSAVER_CALENDAR_DURATION_SECONDS = intPreferencesKey("screensaver_calendar_duration_seconds")
        val SCREENSAVER_CALENDAR_FIRST = booleanPreferencesKey("screensaver_calendar_first")

        // TV Identity & Multi-TV Sync Metadata (SalatSign Phase 0)
        val DEVICE_ID = stringPreferencesKey("device_id")
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val ROOM_GROUP = stringPreferencesKey("room_group")
        val CONFIG_VERSION = longPreferencesKey("config_version")

        // Paired Phone Controller Devices & Auth Policy (SalatSign Phase 1 & 2)
        val PAIRED_DEVICES_JSON = stringPreferencesKey("paired_devices_json")
        val LAN_PIN_LOGIN_ENABLED = booleanPreferencesKey("lan_pin_login_enabled")
        val PAIRED_TOKEN_EXPIRY_DAYS = intPreferencesKey("paired_token_expiry_days")
        val PHONE_CONTROLLER_ALWAYS_ON = booleanPreferencesKey("phone_controller_always_on")
        val AUTO_BOOT_ENABLED = booleanPreferencesKey("auto_boot_enabled")

        // Multi-TV Group Sync & Urgent Notice (SalatSign Phase 3 & Review 5 R5-1)
        val GROUP_SECRET_HEX = stringPreferencesKey("group_secret_hex")
        val PEER_TVS_JSON = stringPreferencesKey("peer_tvs_json")
        val ACTIVE_URGENT_NOTICE_JSON = stringPreferencesKey("active_urgent_notice_json")
        val DEVICE_EC_PUBLIC_KEY = stringPreferencesKey("device_ec_public_key")
        val DEVICE_EC_PRIVATE_KEY = stringPreferencesKey("device_ec_private_key")
        val PERSISTED_TLS_CERT_B64 = stringPreferencesKey("persisted_tls_cert_b64")
    }

    override val appSettingsFlow: Flow<AppSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val isSetupCompleted = preferences[PreferencesKeys.IS_SETUP_COMPLETED] ?: false
            val themeModeStr = preferences[PreferencesKeys.THEME_MODE] ?: ThemeMode.ALWAYS_DARK.name
            val themeMode = runCatching { ThemeMode.valueOf(themeModeStr) }.getOrDefault(ThemeMode.ALWAYS_DARK)
            val rawScheduleThemeId = preferences[PreferencesKeys.SCHEDULE_THEME_ID]?.trim()
            val scheduleThemeId = if (
                rawScheduleThemeId != null &&
                com.salatsign.tv.data.model.SCHEDULE_THEME_ID_REGEX.matches(rawScheduleThemeId)
            ) {
                rawScheduleThemeId
            } else {
                com.salatsign.tv.data.model.DEFAULT_SCHEDULE_THEME_ID
            }

            val latitude = preferences[PreferencesKeys.LATITUDE] ?: -35.2809
            val longitude = preferences[PreferencesKeys.LONGITUDE] ?: 149.1300
            val cityName = preferences[PreferencesKeys.CITY_NAME] ?: "Canberra, ACT, Australia"
            val zoneId = preferences[PreferencesKeys.ZONE_ID] ?: "Australia/Sydney"
            val calculationMethod = preferences[PreferencesKeys.CALCULATION_METHOD] ?: "MUSLIM_WORLD_LEAGUE"
            val madhab = preferences[PreferencesKeys.MADHAB] ?: "SHAFI"
            val highLatitudeRule = preferences[PreferencesKeys.HIGH_LATITUDE_RULE]
            val hijriOffset = preferences[PreferencesKeys.HIJRI_OFFSET_DAYS] ?: 0
            val hijriChangeAtMidnight = preferences[PreferencesKeys.HIJRI_CHANGE_AT_MIDNIGHT] ?: false
            val preReminder = preferences[PreferencesKeys.PRE_PRAYER_REMINDER] ?: false
            val prayerTimeNotification = preferences[PreferencesKeys.PRAYER_TIME_NOTIFICATION] ?: false

            val offsetSubuh = preferences[PreferencesKeys.OFFSET_SUBUH] ?: 0
            val offsetSunrise = preferences[PreferencesKeys.OFFSET_SUNRISE] ?: 0
            val offsetZuhur = preferences[PreferencesKeys.OFFSET_ZUHUR] ?: 0
            val offsetAshr = preferences[PreferencesKeys.OFFSET_ASHR] ?: 0
            val offsetMagrib = preferences[PreferencesKeys.OFFSET_MAGRIB] ?: 0
            val offsetIsya = preferences[PreferencesKeys.OFFSET_ISYA] ?: 0

            val iqamahSubuh = preferences[PreferencesKeys.IQAMAH_SUBUH] ?: 0
            val iqamahZuhur = preferences[PreferencesKeys.IQAMAH_ZUHUR] ?: 0
            val iqamahAshr = preferences[PreferencesKeys.IQAMAH_ASHR] ?: 0
            val iqamahMagrib = preferences[PreferencesKeys.IQAMAH_MAGRIB] ?: 0
            val iqamahIsya = preferences[PreferencesKeys.IQAMAH_ISYA] ?: 0

            val showStrikeHighlight = preferences[PreferencesKeys.SHOW_STRIKE_HIGHLIGHT] ?: true

            val appLanguageStr = preferences[PreferencesKeys.APP_LANGUAGE] ?: AppLanguage.SYSTEM.name
            val appLanguage = LanguageSyncCache.parseLanguage(appLanguageStr)
            if (LanguageSyncCache.getLanguage(context) != appLanguage) {
                LanguageSyncCache.setLanguage(context, appLanguage)
            }
            val is24HourFormat = preferences[PreferencesKeys.IS_24_HOUR_FORMAT] ?: false
            val showArabicPrayerNames = preferences[PreferencesKeys.SHOW_ARABIC_PRAYER_NAMES] ?: true

            val adhanSubuh = readAdhanOption(preferences, Prayer.SUBUH, AdhanAudioOption.Silent)
            val adhanZuhur = readAdhanOption(preferences, Prayer.ZUHUR, AdhanAudioOption.Silent)
            val adhanAshr = readAdhanOption(preferences, Prayer.ASHR, AdhanAudioOption.Silent)
            val adhanMagrib = readAdhanOption(preferences, Prayer.MAGRIB, AdhanAudioOption.Silent)
            val adhanIsya = readAdhanOption(preferences, Prayer.ISYA, AdhanAudioOption.Silent)
            val adhanHintDismissed = preferences[PreferencesKeys.ADHAN_HINT_DISMISSED] ?: false

            val mosqueName = preferences[PreferencesKeys.MOSQUE_NAME] ?: ""
            val mosqueSubtitle = preferences[PreferencesKeys.MOSQUE_SUBTITLE] ?: ""
            val mosqueLogoUri = preferences[PreferencesKeys.MOSQUE_LOGO_URI]
            val iconPresetStr = preferences[PreferencesKeys.MOSQUE_ICON_PRESET] ?: MosqueIconPreset.DOME_CRESCENT.name
            val mosqueIconPreset = runCatching { MosqueIconPreset.valueOf(iconPresetStr) }.getOrDefault(MosqueIconPreset.DOME_CRESCENT)

            val fontPresetStr = preferences[PreferencesKeys.MOSQUE_FONT_PRESET] ?: MosqueFontPreset.MODERN_SANS.name
            val mosqueFontPreset = runCatching { MosqueFontPreset.valueOf(fontPresetStr) }.getOrDefault(MosqueFontPreset.MODERN_SANS)

            val scheduleDuration = preferences[PreferencesKeys.SCHEDULE_DURATION_SECONDS] ?: 60
            val returnToScheduleAfterEachSlide =
                preferences[PreferencesKeys.RETURN_TO_SCHEDULE_AFTER_EACH_SLIDE] ?: false
            val slideRotationOrderRaw = preferences[PreferencesKeys.SLIDE_ROTATION_ORDER] ?: ""
            val slideRotationOrder = if (slideRotationOrderRaw.isBlank()) {
                emptyList()
            } else {
                slideRotationOrderRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            }

            val jumuahModeStr = preferences[PreferencesKeys.JUMUAH_MODE] ?: JumuahMode.FIXED.name
            val jumuahMode = runCatching { JumuahMode.valueOf(jumuahModeStr) }.getOrDefault(JumuahMode.FIXED)
            val jumuahTimesRaw = preferences[PreferencesKeys.JUMUAH_TIMES] ?: ""
            val jumuahTimes = if (jumuahTimesRaw.isBlank()) emptyList() else jumuahTimesRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }

            val homeModePinRequired = preferences[PreferencesKeys.HOME_MODE_PIN_REQUIRED] ?: false
            val hasCustomPin = preferences[PreferencesKeys.HAS_CUSTOM_PIN] ?: false
            val pinSaltHex = preferences[PreferencesKeys.PIN_SALT_HEX] ?: ""
            val pinHashHex = preferences[PreferencesKeys.PIN_HASH_HEX] ?: ""
            val pinFailedAttempts = preferences[PreferencesKeys.PIN_FAILED_ATTEMPTS] ?: 0
            val pinLockedUntil = preferences[PreferencesKeys.PIN_LOCKED_UNTIL_EPOCH_MILLIS] ?: 0L
            val defaultPinPromptDismissed = preferences[PreferencesKeys.DEFAULT_PIN_PROMPT_DISMISSED] ?: false

            val silentJumuahEnabled = preferences[PreferencesKeys.SILENT_JUMUAH_ENABLED] ?: true
            val silentJumuahLead = (preferences[PreferencesKeys.SILENT_JUMUAH_LEAD_MINUTES] ?: 0)
                .coerceIn(SilentScreenConfig.MIN_LEAD_MINUTES, SilentScreenConfig.MAX_LEAD_MINUTES)
            val silentJumuahDuration = (preferences[PreferencesKeys.SILENT_JUMUAH_DURATION_MINUTES]
                ?: SilentScreenConfig.DEFAULT_JUMUAH_DURATION_MINUTES)
                .coerceIn(SilentScreenConfig.MIN_JUMUAH_DURATION_MINUTES, SilentScreenConfig.MAX_JUMUAH_DURATION_MINUTES)
            val manualSilentUntil = (preferences[PreferencesKeys.MANUAL_SILENT_UNTIL_EPOCH_MILLIS] ?: 0L)
                .coerceAtLeast(0L)
            val silentDailyMap = Prayer.entries.associateWith { prayer ->
                val enabled = preferences[PreferencesKeys.silentPrayerEnabledKey(prayer)] ?: false
                val anchorStr = preferences[PreferencesKeys.silentPrayerAnchorKey(prayer)] ?: SilentAnchor.IQAMAH.name
                val anchor = runCatching { SilentAnchor.valueOf(anchorStr) }.getOrDefault(SilentAnchor.IQAMAH)
                val lead = (preferences[PreferencesKeys.silentPrayerLeadKey(prayer)] ?: 0)
                    .coerceIn(PrayerSilentConfig.MIN_LEAD_MINUTES, PrayerSilentConfig.MAX_LEAD_MINUTES)
                val duration = (preferences[PreferencesKeys.silentPrayerDurationKey(prayer)]
                    ?: PrayerSilentConfig.DEFAULT_DURATION_MINUTES)
                    .coerceIn(PrayerSilentConfig.MIN_DURATION_MINUTES, PrayerSilentConfig.MAX_DURATION_MINUTES)
                PrayerSilentConfig(
                    enabled = enabled,
                    anchor = anchor,
                    leadMinutes = lead,
                    durationMinutes = duration
                )
            }
            val silentScreenConfig = SilentScreenConfig(
                jumuahEnabled = silentJumuahEnabled,
                jumuahLeadMinutes = silentJumuahLead,
                jumuahDurationMinutes = silentJumuahDuration,
                dailyPrayers = silentDailyMap,
                manualSilentUntilEpochMillis = manualSilentUntil
            )

            val enabledEventsRaw = preferences[PreferencesKeys.ENABLED_ISLAMIC_EVENT_IDS]
            val enabledIslamicEventIds = if (enabledEventsRaw == null) {
                IslamicEventDefinitions.defaultEnabledIds
            } else if (enabledEventsRaw.isBlank()) {
                emptySet()
            } else {
                enabledEventsRaw.split(",").map { it.trim() }.filter { it in IslamicEventDefinitions.byId }.toSet()
            }
            val showNextEventOnHome = preferences[PreferencesKeys.SHOW_NEXT_EVENT_ON_HOME] ?: true
            val islamicCalendarSlideEnabled = preferences[PreferencesKeys.ISLAMIC_CALENDAR_SLIDE_ENABLED] ?: false
            val islamicCalendarSlideDurationSeconds = (preferences[PreferencesKeys.ISLAMIC_CALENDAR_SLIDE_DURATION_SECONDS]
                ?: IslamicEventDefinitions.DEFAULT_SLIDE_DURATION_SECONDS)
                .coerceIn(IslamicEventDefinitions.MIN_SLIDE_DURATION_SECONDS, IslamicEventDefinitions.MAX_SLIDE_DURATION_SECONDS)

            val quranVerseEnabled = preferences[PreferencesKeys.QURAN_VERSE_ENABLED] ?: false
            val quranShowTranslation = preferences[PreferencesKeys.QURAN_SHOW_TRANSLATION] ?: true
            val rawQuranDuration = preferences[PreferencesKeys.QURAN_VERSE_DURATION_SECONDS] ?: QuranSlideDefaults.DURATION_AUTO
            val quranVerseDurationSeconds = if (rawQuranDuration == QuranSlideDefaults.DURATION_AUTO) {
                QuranSlideDefaults.DURATION_AUTO
            } else {
                rawQuranDuration.coerceIn(
                    QuranSlideDefaults.MIN_FIXED_DURATION_SECONDS,
                    QuranSlideDefaults.MAX_FIXED_DURATION_SECONDS
                )
            }
            val quranShuffleBagState = preferences[PreferencesKeys.QURAN_SHUFFLE_BAG_STATE] ?: ""

            AppSettings(
                isSetupCompleted = isSetupCompleted,
                themeMode = themeMode,
                scheduleThemeId = scheduleThemeId,
                latitude = latitude,
                longitude = longitude,
                cityName = cityName,
                zoneId = zoneId,
                calculationMethodName = calculationMethod,
                madhab = madhab,
                highLatitudeRule = highLatitudeRule,
                hijriOffsetDays = hijriOffset,
                hijriChangeAtMidnight = hijriChangeAtMidnight,
                prePrayerReminderEnabled = preReminder,
                prayerTimeNotificationEnabled = prayerTimeNotification,
                adhanSubuh = adhanSubuh,
                adhanZuhur = adhanZuhur,
                adhanAshr = adhanAshr,
                adhanMagrib = adhanMagrib,
                adhanIsya = adhanIsya,
                offsetSubuh = offsetSubuh,
                offsetSunrise = offsetSunrise,
                offsetZuhur = offsetZuhur,
                offsetAshr = offsetAshr,
                offsetMagrib = offsetMagrib,
                offsetIsya = offsetIsya,
                iqamahSubuh = iqamahSubuh,
                iqamahZuhur = iqamahZuhur,
                iqamahAshr = iqamahAshr,
                iqamahMagrib = iqamahMagrib,
                iqamahIsya = iqamahIsya,
                showStrikeHighlight = showStrikeHighlight,
                jumuahMode = jumuahMode,
                jumuahTimes = jumuahTimes,
                appLanguage = appLanguage,
                is24HourFormat = is24HourFormat,
                showArabicPrayerNames = showArabicPrayerNames,
                mosqueName = mosqueName,
                mosqueSubtitle = mosqueSubtitle,
                mosqueLogoUri = mosqueLogoUri,
                mosqueIconPreset = mosqueIconPreset,
                mosqueFontPreset = mosqueFontPreset,
                scheduleDurationSeconds = scheduleDuration,
                returnToScheduleAfterEachSlide = returnToScheduleAfterEachSlide,
                slideRotationOrder = slideRotationOrder,
                homeModePinRequired = homeModePinRequired,
                hasCustomPin = hasCustomPin,
                pinSaltHex = pinSaltHex,
                pinHashHex = pinHashHex,
                pinFailedAttempts = pinFailedAttempts,
                pinLockedUntilEpochMillis = pinLockedUntil,
                defaultPinPromptDismissed = defaultPinPromptDismissed,
                adhanHintDismissed = adhanHintDismissed,
                silentScreen = silentScreenConfig,
                enabledIslamicEventIds = enabledIslamicEventIds,
                showNextEventOnHome = showNextEventOnHome,
                islamicCalendarSlideEnabled = islamicCalendarSlideEnabled,
                islamicCalendarSlideDurationSeconds = islamicCalendarSlideDurationSeconds,
                quranVerseEnabled = quranVerseEnabled,
                quranShowTranslation = quranShowTranslation,
                quranVerseDurationSeconds = quranVerseDurationSeconds,
                quranShuffleBagState = quranShuffleBagState,
                screensaverScheduleEnabled = preferences[PreferencesKeys.SCREENSAVER_SCHEDULE_ENABLED] ?: true,
                screensaverCalendarEnabled = preferences[PreferencesKeys.SCREENSAVER_CALENDAR_ENABLED] ?: true,
                screensaverQuranEnabled = preferences[PreferencesKeys.SCREENSAVER_QURAN_ENABLED] ?: true,
                screensaverScheduleDurationSeconds = com.salatsign.tv.engine.ScreensaverDefaults.clampDuration(
                    preferences[PreferencesKeys.SCREENSAVER_SCHEDULE_DURATION_SECONDS]
                        ?: com.salatsign.tv.engine.ScreensaverDefaults.DEFAULT_SCHEDULE_DURATION_SECONDS
                ),
                screensaverCalendarDurationSeconds = com.salatsign.tv.engine.ScreensaverDefaults.clampDuration(
                    preferences[PreferencesKeys.SCREENSAVER_CALENDAR_DURATION_SECONDS]
                        ?: com.salatsign.tv.engine.ScreensaverDefaults.DEFAULT_CALENDAR_DURATION_SECONDS
                ),
                screensaverCalendarFirst = preferences[PreferencesKeys.SCREENSAVER_CALENDAR_FIRST] ?: true,
                deviceId = preferences[PreferencesKeys.DEVICE_ID] ?: "",
                deviceName = preferences[PreferencesKeys.DEVICE_NAME] ?: "",
                roomGroup = preferences[PreferencesKeys.ROOM_GROUP] ?: "",
                configVersion = (preferences[PreferencesKeys.CONFIG_VERSION] ?: 1L).coerceAtLeast(1L),
                pairedDevices = preferences[PreferencesKeys.PAIRED_DEVICES_JSON]?.let { raw ->
                    runCatching {
                        com.salatsign.tv.data.api.PhoneControllerJson.decode<List<com.salatsign.tv.security.PairedDeviceRecord>>(raw)
                    }.getOrDefault(emptyList())
                } ?: emptyList(),
                lanPinLoginEnabled = false,
                pairedTokenExpiryDays = com.salatsign.tv.security.PairingManager.normalizeExpiryDays(
                    preferences[PreferencesKeys.PAIRED_TOKEN_EXPIRY_DAYS] ?: 0
                ),
                phoneControllerAlwaysOn = preferences[PreferencesKeys.PHONE_CONTROLLER_ALWAYS_ON] ?: false,
                autoBootEnabled = preferences[PreferencesKeys.AUTO_BOOT_ENABLED] ?: false,
                groupSecretHex = run {
                    val raw = preferences[PreferencesKeys.GROUP_SECRET_HEX] ?: ""
                    if (raw.isBlank()) "" else when (val res = secretCipher.decrypt(raw)) {
                        is com.salatsign.tv.security.SecretStorageCipher.DecryptResult.Success -> {
                            res.plaintext
                        }

                        is com.salatsign.tv.security.SecretStorageCipher.DecryptResult.KeyLost -> {
                            _secretStorageKeyLost.value = true
                            ""
                        }
                    }
                },
                peerTvs = preferences[PreferencesKeys.PEER_TVS_JSON]?.let { raw ->
                    runCatching {
                        com.salatsign.tv.data.api.PhoneControllerJson.decode<List<com.salatsign.tv.security.PeerTvRecord>>(raw)
                    }.getOrDefault(emptyList())
                } ?: emptyList(),
                activeUrgentNotice = preferences[PreferencesKeys.ACTIVE_URGENT_NOTICE_JSON]?.let { raw ->
                    if (raw.isBlank()) null else runCatching {
                        com.salatsign.tv.data.api.PhoneControllerJson.decode<com.salatsign.tv.security.UrgentNoticeRecord>(raw)
                    }.getOrNull()
                },
                deviceEcPublicKeyBase64 = preferences[PreferencesKeys.DEVICE_EC_PUBLIC_KEY] ?: "",
                deviceEcPrivateKeyBase64 = run {
                    val raw = preferences[PreferencesKeys.DEVICE_EC_PRIVATE_KEY] ?: ""
                    if (raw.isBlank()) "" else when (val res = secretCipher.decrypt(raw)) {
                        is com.salatsign.tv.security.SecretStorageCipher.DecryptResult.Success -> {
                            res.plaintext
                        }

                        is com.salatsign.tv.security.SecretStorageCipher.DecryptResult.KeyLost -> {
                            _secretStorageKeyLost.value = true
                            ""
                        }
                    }
                },
                secretStorageKeyLost = _secretStorageKeyLost.value
            )
        }

    private fun readAdhanOption(
        preferences: Preferences,
        prayer: Prayer,
        defaultOption: AdhanAudioOption
    ): AdhanAudioOption {
        val typeStr = preferences[PreferencesKeys.adhanTypeKey(prayer)] ?: defaultOption.type.name
        val name = preferences[PreferencesKeys.adhanNameKey(prayer)] ?: defaultOption.displayName
        val uri = preferences[PreferencesKeys.adhanUriKey(prayer)] ?: defaultOption.customUri
        val type = runCatching { AdhanAudioType.valueOf(typeStr) }.getOrDefault(defaultOption.type)
        return AdhanAudioOption(type = type, displayName = name, customUri = uri)
    }

    override suspend fun setSetupCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.IS_SETUP_COMPLETED] = completed
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.THEME_MODE] = mode.name
        }
    }

    override suspend fun selectCity(city: CityPreset) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.LATITUDE] = city.latitude
            prefs[PreferencesKeys.LONGITUDE] = city.longitude
            prefs[PreferencesKeys.CITY_NAME] = city.name
            prefs[PreferencesKeys.CALCULATION_METHOD] = city.calculationMethod
            prefs[PreferencesKeys.ZONE_ID] = city.zoneId
        }
    }

    override suspend fun updateLocation(
        latitude: Double,
        longitude: Double,
        cityName: String,
        method: String?,
        zoneId: String?
    ) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.LATITUDE] = latitude
            prefs[PreferencesKeys.LONGITUDE] = longitude
            prefs[PreferencesKeys.CITY_NAME] = cityName
            if (method != null) {
                prefs[PreferencesKeys.CALCULATION_METHOD] = method
            }
            if (zoneId != null) {
                prefs[PreferencesKeys.ZONE_ID] = zoneId
            }
        }
    }

    override suspend fun setCalculationMethod(method: String) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.CALCULATION_METHOD] = method
        }
    }

    override suspend fun setMadhab(madhab: String) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.MADHAB] = madhab
        }
    }

    override suspend fun setHighLatitudeRule(rule: String?) {
        context.dataStore.edit { prefs ->
            if (rule != null) {
                prefs[PreferencesKeys.HIGH_LATITUDE_RULE] = rule
            } else {
                prefs.remove(PreferencesKeys.HIGH_LATITUDE_RULE)
            }
        }
    }

    override suspend fun updateHijriOffset(offsetDays: Int) {
        val clamped = offsetDays.coerceIn(-2, 2)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.HIJRI_OFFSET_DAYS] = clamped
        }
    }

    override suspend fun setHijriChangeAtMidnight(atMidnight: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.HIJRI_CHANGE_AT_MIDNIGHT] = atMidnight
        }
    }

    override suspend fun setPrePrayerReminder(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PRE_PRAYER_REMINDER] = enabled
        }
    }

    override suspend fun setPrayerTimeNotification(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PRAYER_TIME_NOTIFICATION] = enabled
        }
    }

    override suspend fun updatePrayerOffset(prayer: Prayer, offsetMinutes: Int) {
        val clamped = offsetMinutes.coerceIn(-30, 30)
        context.dataStore.edit { prefs ->
            when (prayer) {
                Prayer.SUBUH -> prefs[PreferencesKeys.OFFSET_SUBUH] = clamped
                Prayer.ZUHUR -> prefs[PreferencesKeys.OFFSET_ZUHUR] = clamped
                Prayer.ASHR -> prefs[PreferencesKeys.OFFSET_ASHR] = clamped
                Prayer.MAGRIB -> prefs[PreferencesKeys.OFFSET_MAGRIB] = clamped
                Prayer.ISYA -> prefs[PreferencesKeys.OFFSET_ISYA] = clamped
            }
        }
    }

    override suspend fun updateSunriseOffset(offsetMinutes: Int) {
        val clamped = offsetMinutes.coerceIn(-30, 30)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.OFFSET_SUNRISE] = clamped
        }
    }

    override suspend fun updateIqamahOffset(prayer: Prayer, minutesAfter: Int) {
        val clamped = minutesAfter.coerceIn(0, 60)
        context.dataStore.edit { prefs ->
            when (prayer) {
                Prayer.SUBUH -> prefs[PreferencesKeys.IQAMAH_SUBUH] = clamped
                Prayer.ZUHUR -> prefs[PreferencesKeys.IQAMAH_ZUHUR] = clamped
                Prayer.ASHR -> prefs[PreferencesKeys.IQAMAH_ASHR] = clamped
                Prayer.MAGRIB -> prefs[PreferencesKeys.IQAMAH_MAGRIB] = clamped
                Prayer.ISYA -> prefs[PreferencesKeys.IQAMAH_ISYA] = clamped
            }
            if (clamped == 0) {
                val anchorStr = prefs[PreferencesKeys.silentPrayerAnchorKey(prayer)] ?: SilentAnchor.IQAMAH.name
                val anchor = runCatching { SilentAnchor.valueOf(anchorStr) }.getOrDefault(SilentAnchor.IQAMAH)
                if (anchor == SilentAnchor.IQAMAH) {
                    prefs[PreferencesKeys.silentPrayerEnabledKey(prayer)] = false
                }
            }
        }
    }

    override suspend fun setZoneId(zoneId: String) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.ZONE_ID] = zoneId
        }
    }

    override suspend fun setPrayerOffset(prayer: Prayer, offsetMinutes: Int) = updatePrayerOffset(prayer, offsetMinutes)
    override suspend fun setSunriseOffset(offsetMinutes: Int) = updateSunriseOffset(offsetMinutes)
    override suspend fun setIqamahOffset(prayer: Prayer, minutesAfter: Int) = updateIqamahOffset(prayer, minutesAfter)

    override suspend fun setShowStrikeHighlight(show: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SHOW_STRIKE_HIGHLIGHT] = show
        }
    }

    override suspend fun updateAdhanOption(prayer: Prayer, option: AdhanAudioOption) {
        var referencedAudio: Set<String> = emptySet()
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.adhanTypeKey(prayer)] = option.type.name
            if (option.customUri != null) {
                prefs[PreferencesKeys.adhanUriKey(prayer)] = option.customUri
                if (option.displayName.isNotBlank()) {
                    prefs[PreferencesKeys.adhanNameKey(prayer)] = option.displayName
                }
            } else {
                prefs.remove(PreferencesKeys.adhanUriKey(prayer))
                prefs.remove(PreferencesKeys.adhanNameKey(prayer))
            }

            referencedAudio = Prayer.entries.mapNotNull { p ->
                prefs[PreferencesKeys.adhanUriKey(p)]
            }.toSet()
        }
        cleanupOrphanAudio(referencedAudio)
    }

    private fun cleanupOrphanAudio(referencedAudio: Set<String>) {
        val audioDir = File(File(context.filesDir, "content"), "audio")
        if (!audioDir.exists() || !audioDir.isDirectory) return
        audioDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in referencedAudio) {
                val deleted = file.delete()
                if (!deleted) {
                    Log.w("SettingsRepository", "Failed to delete orphaned adhan audio: ${file.name}")
                }
            }
        }
    }

    override suspend fun updateMosqueBranding(name: String, subtitle: String, logoUri: String?) {
        val clampedName = name.trim().take(com.salatsign.tv.data.model.MAX_MOSQUE_NAME_LENGTH)
        val clampedSubtitle = subtitle.trim().take(com.salatsign.tv.data.model.MAX_MOSQUE_TAGLINE_LENGTH)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.MOSQUE_NAME] = clampedName
            prefs[PreferencesKeys.MOSQUE_SUBTITLE] = clampedSubtitle
            if (logoUri != null) {
                prefs[PreferencesKeys.MOSQUE_LOGO_URI] = logoUri
            } else {
                prefs.remove(PreferencesKeys.MOSQUE_LOGO_URI)
            }
        }
        cleanupOrphanLogos(logoUri)
    }

    private fun cleanupOrphanLogos(activeLogoUri: String?) {
        val logoDir = File(File(context.filesDir, "content"), "logo")
        if (!logoDir.exists() || !logoDir.isDirectory) return
        logoDir.listFiles()?.forEach { file ->
            if (file.isFile && (activeLogoUri == null || file.name != activeLogoUri)) {
                val deleted = file.delete()
                if (!deleted) {
                    Log.w("SettingsRepository", "Failed to delete orphaned logo: ${file.name}")
                }
            }
        }
    }

    override suspend fun setMosqueIconPreset(preset: MosqueIconPreset) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.MOSQUE_ICON_PRESET] = preset.name
        }
    }

    override suspend fun setMosqueFontPreset(preset: MosqueFontPreset) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.MOSQUE_FONT_PRESET] = preset.name
        }
    }

    override suspend fun setScheduleThemeId(themeId: String) {
        val trimmed = themeId.trim()
        require(com.salatsign.tv.data.model.SCHEDULE_THEME_ID_REGEX.matches(trimmed)) {
            "Invalid schedule theme id: '$themeId'"
        }
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SCHEDULE_THEME_ID] = trimmed
        }
    }

    override suspend fun updateScheduleDuration(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SCHEDULE_DURATION_SECONDS] = seconds.coerceAtLeast(10)
        }
    }

    override suspend fun setReturnToScheduleAfterEachSlide(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.RETURN_TO_SCHEDULE_AFTER_EACH_SLIDE] = enabled
        }
    }

    override suspend fun setSlideRotationOrder(order: List<String>) {
        val cleaned = order.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SLIDE_ROTATION_ORDER] = cleaned.joinToString(",")
        }
    }

    override suspend fun setCustomPin(pin: String) {
        val hashed = PinHasher.createHashedPin(pin)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.HAS_CUSTOM_PIN] = true
            prefs[PreferencesKeys.PIN_SALT_HEX] = hashed.saltHex
            prefs[PreferencesKeys.PIN_HASH_HEX] = hashed.hashHex
            prefs[PreferencesKeys.DEFAULT_PIN_PROMPT_DISMISSED] = true
            prefs[PreferencesKeys.PIN_FAILED_ATTEMPTS] = 0
            prefs[PreferencesKeys.PIN_LOCKED_UNTIL_EPOCH_MILLIS] = 0L
        }
    }

    override suspend fun resetToDefaultPin() {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.HAS_CUSTOM_PIN] = false
            prefs.remove(PreferencesKeys.PIN_SALT_HEX)
            prefs.remove(PreferencesKeys.PIN_HASH_HEX)
            prefs[PreferencesKeys.DEFAULT_PIN_PROMPT_DISMISSED] = false
            prefs[PreferencesKeys.PIN_FAILED_ATTEMPTS] = 0
            prefs[PreferencesKeys.PIN_LOCKED_UNTIL_EPOCH_MILLIS] = 0L
        }
    }

    override suspend fun setHomeModePinRequired(required: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.HOME_MODE_PIN_REQUIRED] = required
        }
    }

    override suspend fun recordPinSuccess() {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PIN_FAILED_ATTEMPTS] = 0
            prefs[PreferencesKeys.PIN_LOCKED_UNTIL_EPOCH_MILLIS] = 0L
        }
    }

    override suspend fun recordPinFailure(newFailedAttempts: Int, lockedUntilEpochMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PIN_FAILED_ATTEMPTS] = newFailedAttempts
            prefs[PreferencesKeys.PIN_LOCKED_UNTIL_EPOCH_MILLIS] = lockedUntilEpochMillis
        }
    }

    override suspend fun dismissDefaultPinPrompt() {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.DEFAULT_PIN_PROMPT_DISMISSED] = true
        }
    }

    override suspend fun dismissAdhanHint() {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.ADHAN_HINT_DISMISSED] = true
        }
    }

    override suspend fun setAppLanguage(language: AppLanguage) {
        LanguageSyncCache.setLanguage(context, language)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.APP_LANGUAGE] = language.name
        }
    }

    override suspend fun set24HourFormat(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.IS_24_HOUR_FORMAT] = enabled
        }
    }

    override suspend fun setShowArabicPrayerNames(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SHOW_ARABIC_PRAYER_NAMES] = enabled
        }
    }

    override suspend fun setJumuahMode(mode: JumuahMode) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.JUMUAH_MODE] = mode.name
        }
    }

    override suspend fun setJumuahTimes(times: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.JUMUAH_TIMES] = times.take(3).joinToString(",")
        }
    }

    override suspend fun setSilentJumuahEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SILENT_JUMUAH_ENABLED] = enabled
        }
    }

    override suspend fun setSilentJumuahLeadMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(SilentScreenConfig.MIN_LEAD_MINUTES, SilentScreenConfig.MAX_LEAD_MINUTES)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SILENT_JUMUAH_LEAD_MINUTES] = clamped
        }
    }

    override suspend fun setSilentJumuahDurationMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(SilentScreenConfig.MIN_JUMUAH_DURATION_MINUTES, SilentScreenConfig.MAX_JUMUAH_DURATION_MINUTES)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SILENT_JUMUAH_DURATION_MINUTES] = clamped
        }
    }

    override suspend fun setSilentDailyPrayerConfig(prayer: Prayer, config: PrayerSilentConfig) {
        val clean = config.sanitized()
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.silentPrayerEnabledKey(prayer)] = clean.enabled
            prefs[PreferencesKeys.silentPrayerAnchorKey(prayer)] = clean.anchor.name
            prefs[PreferencesKeys.silentPrayerLeadKey(prayer)] = clean.leadMinutes
            prefs[PreferencesKeys.silentPrayerDurationKey(prayer)] = clean.durationMinutes
        }
    }

    override suspend fun setSilentDailyPrayerConfigs(configs: Map<Prayer, PrayerSilentConfig>) {
        context.dataStore.edit { prefs ->
            for ((prayer, cfg) in configs) {
                val clean = cfg.sanitized()
                prefs[PreferencesKeys.silentPrayerEnabledKey(prayer)] = clean.enabled
                prefs[PreferencesKeys.silentPrayerAnchorKey(prayer)] = clean.anchor.name
                prefs[PreferencesKeys.silentPrayerLeadKey(prayer)] = clean.leadMinutes
                prefs[PreferencesKeys.silentPrayerDurationKey(prayer)] = clean.durationMinutes
            }
        }
    }

    override suspend fun setManualSilentUntil(epochMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.MANUAL_SILENT_UNTIL_EPOCH_MILLIS] = epochMillis.coerceAtLeast(0L)
        }
    }

    override suspend fun setEnabledIslamicEventIds(ids: Set<String>) {
        val valid = ids.filter { it in IslamicEventDefinitions.byId }
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.ENABLED_ISLAMIC_EVENT_IDS] = valid.joinToString(",")
        }
    }

    override suspend fun setShowNextEventOnHome(show: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SHOW_NEXT_EVENT_ON_HOME] = show
        }
    }

    override suspend fun setIslamicCalendarSlideEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.ISLAMIC_CALENDAR_SLIDE_ENABLED] = enabled
        }
    }

    override suspend fun setIslamicCalendarSlideDurationSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(
            IslamicEventDefinitions.MIN_SLIDE_DURATION_SECONDS,
            IslamicEventDefinitions.MAX_SLIDE_DURATION_SECONDS
        )
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.ISLAMIC_CALENDAR_SLIDE_DURATION_SECONDS] = clamped
        }
    }

    override suspend fun setQuranVerseEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.QURAN_VERSE_ENABLED] = enabled
        }
    }

    override suspend fun setQuranShowTranslation(show: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.QURAN_SHOW_TRANSLATION] = show
        }
    }

    override suspend fun setQuranVerseDurationSeconds(seconds: Int) {
        val normalized = if (seconds == QuranSlideDefaults.DURATION_AUTO) {
            QuranSlideDefaults.DURATION_AUTO
        } else {
            seconds.coerceIn(
                QuranSlideDefaults.MIN_FIXED_DURATION_SECONDS,
                QuranSlideDefaults.MAX_FIXED_DURATION_SECONDS
            )
        }
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.QURAN_VERSE_DURATION_SECONDS] = normalized
        }
    }

    override suspend fun setQuranShuffleBagState(serializedState: String) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.QURAN_SHUFFLE_BAG_STATE] = serializedState
        }
    }

    override suspend fun setScreensaverScheduleEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SCREENSAVER_SCHEDULE_ENABLED] = enabled
        }
    }

    override suspend fun setScreensaverCalendarEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SCREENSAVER_CALENDAR_ENABLED] = enabled
        }
    }

    override suspend fun setScreensaverQuranEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SCREENSAVER_QURAN_ENABLED] = enabled
        }
    }

    override suspend fun setScreensaverScheduleDurationSeconds(seconds: Int) {
        val clamped = com.salatsign.tv.engine.ScreensaverDefaults.clampDuration(seconds)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SCREENSAVER_SCHEDULE_DURATION_SECONDS] = clamped
        }
    }

    override suspend fun setScreensaverCalendarDurationSeconds(seconds: Int) {
        val clamped = com.salatsign.tv.engine.ScreensaverDefaults.clampDuration(seconds)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SCREENSAVER_CALENDAR_DURATION_SECONDS] = clamped
        }
    }

    override suspend fun setScreensaverCalendarFirst(calendarFirst: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SCREENSAVER_CALENDAR_FIRST] = calendarFirst
        }
    }

    override suspend fun ensureDeviceId(): String {
        var resolved = ""
        context.dataStore.edit { prefs ->
            val existing = prefs[PreferencesKeys.DEVICE_ID]?.trim().orEmpty()
            if (existing.isNotEmpty()) {
                resolved = existing
            } else {
                val created = java.util.UUID.randomUUID().toString()
                prefs[PreferencesKeys.DEVICE_ID] = created
                resolved = created
            }
        }
        return resolved
    }

    override suspend fun ensureDeviceEcKeyPair(): Pair<String, String> {
        var pub = ""
        var priv = ""
        context.dataStore.edit { prefs ->
            val existingPub = prefs[PreferencesKeys.DEVICE_EC_PUBLIC_KEY]?.trim().orEmpty()
            val existingPrivRaw = prefs[PreferencesKeys.DEVICE_EC_PRIVATE_KEY]?.trim().orEmpty()
            if (existingPub.isNotEmpty() && existingPrivRaw.isNotEmpty()) {
                when (val dec = secretCipher.decrypt(existingPrivRaw)) {
                    is com.salatsign.tv.security.SecretStorageCipher.DecryptResult.Success -> {
                        if (dec.needsReencryption) {
                            prefs[PreferencesKeys.DEVICE_EC_PRIVATE_KEY] = secretCipher.encrypt(dec.plaintext)
                        }
                        pub = existingPub
                        priv = dec.plaintext
                    }

                    is com.salatsign.tv.security.SecretStorageCipher.DecryptResult.KeyLost -> {
                        _secretStorageKeyLost.value = true
                    }
                }
            }
            if (pub.isEmpty() || priv.isEmpty()) {
                if (!_secretStorageKeyLost.value) {
                    val kp = com.salatsign.tv.security.PeerJoinCrypto.generateEphemeralKeyPair()
                    pub = com.salatsign.tv.security.PeerJoinCrypto.encodePublicKey(kp)
                    priv = com.salatsign.tv.security.PeerJoinCrypto.encodePrivateKey(kp)
                    prefs[PreferencesKeys.DEVICE_EC_PUBLIC_KEY] = pub
                    prefs[PreferencesKeys.DEVICE_EC_PRIVATE_KEY] = secretCipher.encrypt(priv)
                }
            }
        }
        return pub to priv
    }

    override suspend fun getPersistedTlsCertBase64(): String {
        return context.dataStore.data.first()[PreferencesKeys.PERSISTED_TLS_CERT_B64]?.trim().orEmpty()
    }

    override suspend fun savePersistedTlsCertBase64(certDerBase64: String) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PERSISTED_TLS_CERT_B64] = certDerBase64.trim()
        }
    }

    override suspend fun resetCorruptedSecrets(): Pair<String, String> {
        val kp = com.salatsign.tv.security.PeerJoinCrypto.generateEphemeralKeyPair()
        val pub = com.salatsign.tv.security.PeerJoinCrypto.encodePublicKey(kp)
        val priv = com.salatsign.tv.security.PeerJoinCrypto.encodePrivateKey(kp)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.DEVICE_EC_PUBLIC_KEY] = pub
            prefs[PreferencesKeys.DEVICE_EC_PRIVATE_KEY] = secretCipher.encrypt(priv)
            prefs[PreferencesKeys.GROUP_SECRET_HEX] = ""
            prefs[PreferencesKeys.PEER_TVS_JSON] = "[]"
            prefs[PreferencesKeys.PERSISTED_TLS_CERT_B64] = ""
        }
        _secretStorageKeyLost.value = false
        return pub to priv
    }

    override suspend fun setDeviceIdentity(name: String, roomGroup: String) {
        val cleanName = name.trim().take(48)
        val cleanGroup = roomGroup.trim().take(48)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.DEVICE_NAME] = cleanName
            prefs[PreferencesKeys.ROOM_GROUP] = cleanGroup
        }
    }

    override suspend fun bumpConfigVersion(): Long {
        var nextVersion = 1L
        context.dataStore.edit { prefs ->
            val current = (prefs[PreferencesKeys.CONFIG_VERSION] ?: 1L).coerceAtLeast(1L)
            nextVersion = current + 1L
            prefs[PreferencesKeys.CONFIG_VERSION] = nextVersion
        }
        return nextVersion
    }

    override suspend fun setConfigVersion(version: Long) {
        val clamped = version.coerceAtLeast(1L)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.CONFIG_VERSION] = clamped
        }
    }

    override suspend fun addPairedDevice(record: com.salatsign.tv.security.PairedDeviceRecord) {
        context.dataStore.edit { prefs ->
            val current = prefs[PreferencesKeys.PAIRED_DEVICES_JSON]?.let { raw ->
                runCatching {
                    com.salatsign.tv.data.api.PhoneControllerJson.decode<List<com.salatsign.tv.security.PairedDeviceRecord>>(raw)
                }.getOrDefault(emptyList())
            } ?: emptyList()
            val hadActive = current.any { !it.isRevoked }
            val updated = current.filterNot { it.deviceId == record.deviceId } + record
            prefs[PreferencesKeys.PAIRED_DEVICES_JSON] = com.salatsign.tv.data.api.PhoneControllerJson.encode(updated)
            // Phase 1: once at least one device is paired, PIN login over LAN defaults to OFF
            if (!hadActive && prefs[PreferencesKeys.LAN_PIN_LOGIN_ENABLED] == null) {
                prefs[PreferencesKeys.LAN_PIN_LOGIN_ENABLED] = false
            } else if (!hadActive) {
                prefs[PreferencesKeys.LAN_PIN_LOGIN_ENABLED] = false
            }
            val currentVer = (prefs[PreferencesKeys.CONFIG_VERSION] ?: 1L).coerceAtLeast(1L)
            prefs[PreferencesKeys.CONFIG_VERSION] = currentVer + 1L
        }
    }

    override suspend fun revokePairedDevice(deviceId: String, revokedAtEpochMillis: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[PreferencesKeys.PAIRED_DEVICES_JSON]?.let { raw ->
                runCatching {
                    com.salatsign.tv.data.api.PhoneControllerJson.decode<List<com.salatsign.tv.security.PairedDeviceRecord>>(raw)
                }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.map { dev ->
                if (dev.deviceId == deviceId && !dev.isRevoked) {
                    dev.copy(
                        revokedAtEpochMillis = revokedAtEpochMillis,
                        passwordSaltHex = "",
                        passwordHashHex = "",
                        passwordUpdatedAtEpochMillis = 0L
                    )
                } else {
                    dev
                }
            }
            prefs[PreferencesKeys.PAIRED_DEVICES_JSON] = com.salatsign.tv.data.api.PhoneControllerJson.encode(updated)
            val currentVer = (prefs[PreferencesKeys.CONFIG_VERSION] ?: 1L).coerceAtLeast(1L)
            prefs[PreferencesKeys.CONFIG_VERSION] = currentVer + 1L
        }
    }

    override suspend fun renamePairedDevice(deviceId: String, newName: String) {
        val cleanName = newName.trim().take(48)
        if (deviceId.isBlank() || cleanName.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[PreferencesKeys.PAIRED_DEVICES_JSON]?.let { raw ->
                runCatching {
                    com.salatsign.tv.data.api.PhoneControllerJson.decode<List<com.salatsign.tv.security.PairedDeviceRecord>>(raw)
                }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.map { dev ->
                if (dev.deviceId == deviceId) dev.copy(deviceName = cleanName) else dev
            }
            prefs[PreferencesKeys.PAIRED_DEVICES_JSON] = com.salatsign.tv.data.api.PhoneControllerJson.encode(updated)
            val currentVer = (prefs[PreferencesKeys.CONFIG_VERSION] ?: 1L).coerceAtLeast(1L)
            prefs[PreferencesKeys.CONFIG_VERSION] = currentVer + 1L
        }
    }

    override suspend fun setPairedDevicePassword(deviceId: String, password: String, updatedAtEpochMillis: Long) {
        val hashed = PinHasher.createHashedWebPassword(password)
        context.dataStore.edit { prefs ->
            val current = prefs[PreferencesKeys.PAIRED_DEVICES_JSON]?.let { raw ->
                runCatching {
                    com.salatsign.tv.data.api.PhoneControllerJson.decode<List<com.salatsign.tv.security.PairedDeviceRecord>>(raw)
                }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.map { dev ->
                if (dev.deviceId == deviceId && !dev.isRevoked) {
                    dev.copy(
                        passwordSaltHex = hashed.saltHex,
                        passwordHashHex = hashed.hashHex,
                        passwordUpdatedAtEpochMillis = updatedAtEpochMillis
                    )
                } else {
                    dev
                }
            }
            prefs[PreferencesKeys.PAIRED_DEVICES_JSON] = com.salatsign.tv.data.api.PhoneControllerJson.encode(updated)
        }
    }

    override suspend fun touchPairedDeviceLastSeen(deviceId: String, lastSeenAtEpochMillis: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[PreferencesKeys.PAIRED_DEVICES_JSON]?.let { raw ->
                runCatching {
                    com.salatsign.tv.data.api.PhoneControllerJson.decode<List<com.salatsign.tv.security.PairedDeviceRecord>>(raw)
                }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.map { dev ->
                if (dev.deviceId == deviceId) dev.copy(lastSeenAtEpochMillis = lastSeenAtEpochMillis) else dev
            }
            prefs[PreferencesKeys.PAIRED_DEVICES_JSON] = com.salatsign.tv.data.api.PhoneControllerJson.encode(updated)
        }
    }

    override suspend fun setLanPinLoginEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.LAN_PIN_LOGIN_ENABLED] = enabled
        }
    }

    override suspend fun setPairedTokenExpiryDays(days: Int) {
        val normalized = com.salatsign.tv.security.PairingManager.normalizeExpiryDays(days)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PAIRED_TOKEN_EXPIRY_DAYS] = normalized
        }
    }

    override suspend fun setPhoneControllerAlwaysOn(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PHONE_CONTROLLER_ALWAYS_ON] = enabled
        }
    }

    override suspend fun setAutoBootEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.AUTO_BOOT_ENABLED] = enabled
        }
    }

    override suspend fun clearAllSettings() {
        context.dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    override suspend fun setGroupSecretHex(secretHex: String) {
        val clean = secretHex.trim()
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.GROUP_SECRET_HEX] = if (clean.isEmpty()) "" else secretCipher.encrypt(clean)
        }
    }

    override suspend fun upsertPeerTv(peer: com.salatsign.tv.security.PeerTvRecord) {
        context.dataStore.edit { prefs ->
            val current = prefs[PreferencesKeys.PEER_TVS_JSON]?.let { raw ->
                runCatching {
                    com.salatsign.tv.data.api.PhoneControllerJson.decode<List<com.salatsign.tv.security.PeerTvRecord>>(raw)
                }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.filterNot { it.deviceId == peer.deviceId } + peer
            prefs[PreferencesKeys.PEER_TVS_JSON] = com.salatsign.tv.data.api.PhoneControllerJson.encode(updated)
        }
    }

    override suspend fun setPeerTvs(peers: List<com.salatsign.tv.security.PeerTvRecord>) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PEER_TVS_JSON] = com.salatsign.tv.data.api.PhoneControllerJson.encode(peers)
        }
    }

    override suspend fun setPairedDevices(devices: List<com.salatsign.tv.security.PairedDeviceRecord>) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PAIRED_DEVICES_JSON] = com.salatsign.tv.data.api.PhoneControllerJson.encode(devices)
        }
    }

    override suspend fun setActiveUrgentNotice(notice: com.salatsign.tv.security.UrgentNoticeRecord?) {
        context.dataStore.edit { prefs ->
            if (notice == null) {
                prefs.remove(PreferencesKeys.ACTIVE_URGENT_NOTICE_JSON)
            } else {
                prefs[PreferencesKeys.ACTIVE_URGENT_NOTICE_JSON] = com.salatsign.tv.data.api.PhoneControllerJson.encode(notice)
            }
        }
    }
}
