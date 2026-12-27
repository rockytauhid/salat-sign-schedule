// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatschedule.tv.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.salatschedule.tv.service.AlarmScheduler
import com.salatsign.tv.data.model.AdhanAudioOption
import com.salatsign.tv.data.model.AdhanAudioType
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.CityPreset
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.ThemeMode
import com.salatsign.tv.data.repository.ISettingsRepository
import com.salatsign.tv.engine.ScreensaverRotationEngine
import com.salatsign.tv.engine.ScreensaverSlideKind
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Home Prayer Times Settings ViewModel for SalatSchedule.
 * Manages prayer calculation, Hijri, display, 15-min reminders, and per-prayer Adhan audio.
 */
class HomeSettingsViewModel(
    private val repository: ISettingsRepository,
    private val scheduler: AlarmScheduler
) : ViewModel() {

    /**
     * Null until DataStore emits its first persisted [AppSettings] snapshot.
     * Single atomic source of truth used at app launch so UI never observes a
     * "loaded" flag alongside default `AppSettings(isSetupCompleted = false)`.
     */
    val loadedSettings: StateFlow<AppSettings?> = repository.appSettingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    val settings: StateFlow<AppSettings> = loadedSettings
        .map { it ?: AppSettings() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = loadedSettings.value ?: AppSettings()
        )

    private suspend fun rescheduleFromCanonicalSettings() {
        val canonical = repository.appSettingsFlow.first()
        scheduler.scheduleNext(canonical)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setScheduleThemeId(themeId: String) {
        viewModelScope.launch { repository.setScheduleThemeId(themeId) }
    }

    fun selectCity(city: CityPreset) {
        viewModelScope.launch {
            repository.selectCity(city)
            rescheduleFromCanonicalSettings()
        }
    }

    fun setCalculationMethod(methodName: String) {
        viewModelScope.launch {
            repository.setCalculationMethod(methodName)
            rescheduleFromCanonicalSettings()
        }
    }

    fun setMadhab(madhab: String) {
        viewModelScope.launch {
            repository.setMadhab(madhab)
            rescheduleFromCanonicalSettings()
        }
    }

    fun setHighLatitudeRule(rule: String?) {
        viewModelScope.launch {
            repository.setHighLatitudeRule(rule)
            rescheduleFromCanonicalSettings()
        }
    }

    fun setPrayerOffset(prayer: Prayer, minutes: Int) {
        viewModelScope.launch {
            repository.setPrayerOffset(prayer, minutes)
            rescheduleFromCanonicalSettings()
        }
    }

    fun setSunriseOffset(minutes: Int) {
        viewModelScope.launch { repository.setSunriseOffset(minutes) }
    }

    fun setHijriOffset(offsetDays: Int) {
        viewModelScope.launch { repository.updateHijriOffset(offsetDays) }
    }

    fun setHijriChangeAtMidnight(changeAtMidnight: Boolean) {
        viewModelScope.launch { repository.setHijriChangeAtMidnight(changeAtMidnight) }
    }

    fun togglePrePrayerReminder(enabled: Boolean) {
        viewModelScope.launch {
            repository.setPrePrayerReminder(enabled)
            rescheduleFromCanonicalSettings()
        }
    }

    fun togglePrayerTimeNotification(enabled: Boolean) {
        viewModelScope.launch {
            repository.setPrayerTimeNotification(enabled)
        }
    }

    fun setAdhanAudio(prayer: Prayer, option: AdhanAudioOption) {
        viewModelScope.launch {
            repository.updateAdhanOption(prayer, option)
            rescheduleFromCanonicalSettings()
        }
    }

    fun setCustomAdhan(prayer: Prayer, relativeFileName: String, displayName: String) {
        val option = AdhanAudioOption(
            type = AdhanAudioType.CUSTOM_FILE,
            displayName = displayName,
            customUri = relativeFileName
        )
        setAdhanAudio(prayer, option)
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.setAppLanguage(language) }
    }

    fun set24HourFormat(enabled: Boolean) {
        viewModelScope.launch { repository.set24HourFormat(enabled) }
    }

    fun setShowArabicPrayerNames(enabled: Boolean) {
        viewModelScope.launch { repository.setShowArabicPrayerNames(enabled) }
    }

    fun setShowStrikeHighlight(show: Boolean) {
        viewModelScope.launch { repository.setShowStrikeHighlight(show) }
    }

    fun toggleIslamicEvent(eventId: String) {
        val current = settings.value.enabledIslamicEventIds
        val updated = if (eventId in current) current - eventId else current + eventId
        viewModelScope.launch { repository.setEnabledIslamicEventIds(updated) }
    }

    fun setShowNextEventOnHome(show: Boolean) {
        viewModelScope.launch { repository.setShowNextEventOnHome(show) }
    }

    fun setScreensaverScheduleEnabled(enabled: Boolean) {
        val s = settings.value
        if (!enabled && !ScreensaverRotationEngine.canDisableSlide(
                ScreensaverSlideKind.SCHEDULE,
                s.screensaverScheduleEnabled,
                s.screensaverCalendarEnabled,
                s.screensaverQuranEnabled
            )
        ) return
        viewModelScope.launch { repository.setScreensaverScheduleEnabled(enabled) }
    }

    fun setScreensaverCalendarEnabled(enabled: Boolean) {
        val s = settings.value
        if (!enabled && !ScreensaverRotationEngine.canDisableSlide(
                ScreensaverSlideKind.CALENDAR,
                s.screensaverScheduleEnabled,
                s.screensaverCalendarEnabled,
                s.screensaverQuranEnabled
            )
        ) return
        viewModelScope.launch { repository.setScreensaverCalendarEnabled(enabled) }
    }

    fun setScreensaverQuranEnabled(enabled: Boolean) {
        val s = settings.value
        if (!enabled && !ScreensaverRotationEngine.canDisableSlide(
                ScreensaverSlideKind.QURAN,
                s.screensaverScheduleEnabled,
                s.screensaverCalendarEnabled,
                s.screensaverQuranEnabled
            )
        ) return
        viewModelScope.launch { repository.setScreensaverQuranEnabled(enabled) }
    }

    fun setScreensaverScheduleDurationSeconds(seconds: Int) {
        viewModelScope.launch { repository.setScreensaverScheduleDurationSeconds(seconds) }
    }

    fun setScreensaverCalendarDurationSeconds(seconds: Int) {
        viewModelScope.launch { repository.setScreensaverCalendarDurationSeconds(seconds) }
    }

    fun setScreensaverCalendarFirst(calendarFirst: Boolean) {
        viewModelScope.launch { repository.setScreensaverCalendarFirst(calendarFirst) }
    }

    fun completeSetup() {
        viewModelScope.launch {
            repository.setSetupCompleted(true)
            rescheduleFromCanonicalSettings()
        }
    }

    fun restartSetupWizard() {
        viewModelScope.launch { repository.setSetupCompleted(false) }
    }
}
