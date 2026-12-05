// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatschedule.tv.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerTimesDay
import com.salatsign.tv.data.repository.ISettingsRepository
import com.salatsign.tv.engine.DailyPrayerCacheKey
import com.salatsign.tv.engine.PrayerCalculationEngine
import com.salatsign.tv.engine.PrayerDayCache
import com.salatsign.tv.util.AppClock
import com.salatsign.tv.util.HijriMonthNamesProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Immutable
data class HomeUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val isViewingToday: Boolean = true,
    val prayerTimesDay: PrayerTimesDay? = null,
    val settings: AppSettings = AppSettings(),
    val activeStrikePrayer: Prayer? = null
)

class HomeViewModel(
    private val settingsRepository: ISettingsRepository,
    private val hijriMonthNamesProvider: HijriMonthNamesProvider,
    private val clock: AppClock = AppClock.Default(),
    private val tickIntervalMs: Long = 1_000L
) : ViewModel() {

    private val _selectedDate = MutableStateFlow<LocalDate?>(null)
    private val _ticker = MutableStateFlow(clock.nowEpochMillis())
    private val prayerDayCache = PrayerDayCache()

    init {
        // 1-second ticker for live countdown & accurate prayer transitions
        if (tickIntervalMs > 0L) {
            viewModelScope.launch {
                while (isActive) {
                    _ticker.value = clock.nowEpochMillis()
                    delay(tickIntervalMs)
                }
            }
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        _selectedDate,
        settingsRepository.appSettingsFlow,
        _ticker
    ) { customDate, settings, _ ->
        val zone = runCatching { ZoneId.of(settings.zoneId) }.getOrDefault(ZoneId.systemDefault())
        val nowZoned = clock.nowZoned(zone)
        val today = nowZoned.toLocalDate()
        val date = customDate ?: today
        val isToday = (date == today)

        val hijriMonthNames = hijriMonthNamesProvider.monthNamesFor(settings.appLanguage)

        val key = DailyPrayerCacheKey(
            date = date,
            config = settings.prayerConfig(),
            hijriOffsetDays = settings.hijriOffsetDays,
            hijriChangeAtMidnight = settings.hijriChangeAtMidnight,
            iqamahOffsets = settings.iqamahOffsets(),
            hijriMonthNames = hijriMonthNames,
            appLanguage = settings.appLanguage
        )
        val prayerTimes = prayerDayCache.getOrCompute(key, nowZoned)
        val strikePrayer = resolveActiveStrikePrayer(
            prayerTimes = prayerTimes,
            nowTime = nowZoned.toLocalTime(),
            isToday = isToday,
            showStrikeHighlight = settings.showStrikeHighlight
        )

        HomeUiState(
            selectedDate = date,
            isViewingToday = isToday,
            prayerTimesDay = prayerTimes,
            settings = settings,
            activeStrikePrayer = strikePrayer
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(selectedDate = clock.nowLocalDate())
    )

    fun previousDay() {
        val current = uiState.value.selectedDate
        _selectedDate.value = current.minusDays(1)
    }

    fun nextDay() {
        val current = uiState.value.selectedDate
        _selectedDate.value = current.plusDays(1)
    }

    fun resetToToday() {
        _selectedDate.value = null
    }

    companion object {
        internal fun resolveActiveStrikePrayer(
            prayerTimes: PrayerTimesDay,
            nowTime: LocalTime,
            isToday: Boolean,
            showStrikeHighlight: Boolean
        ): Prayer? {
            if (!isToday || !showStrikeHighlight) return null
            return PrayerCalculationEngine.getPrayerAtExactTimeStrike(
                prayerTimes,
                nowTime,
                5L,
                isMosqueSignage = false
            )
        }
    }
}
