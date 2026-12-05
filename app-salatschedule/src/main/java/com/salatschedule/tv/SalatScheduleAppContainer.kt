// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatschedule.tv

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.salatschedule.tv.service.AlarmScheduler
import com.salatschedule.tv.service.PrayerAlarmScheduler
import com.salatschedule.tv.ui.home.HomeViewModel
import com.salatschedule.tv.ui.settings.HomeSettingsViewModel
import com.salatsign.tv.data.repository.ISettingsRepository
import com.salatsign.tv.data.repository.SettingsRepository
import com.salatsign.tv.engine.QuranVerseRepository
import com.salatsign.tv.quran.AssetQuranVerseRepository
import com.salatsign.tv.ui.common.ResourceHijriMonthNamesProvider
import com.salatsign.tv.util.AppClock
import com.salatsign.tv.util.AppDispatchers
import com.salatsign.tv.util.HijriMonthNamesProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/**
 * Manual Dependency Injection container for SalatSchedule.
 * Keeps ViewModels pure (no AndroidViewModel) with zero annotation-processing overhead.
 */
class SalatScheduleAppContainer(
    context: Context,
    val dispatchers: AppDispatchers = AppDispatchers(),
    val clock: AppClock = AppClock.Default()
) {
    private val appContext = context.applicationContext

    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.default)
    val settingsRepository: ISettingsRepository = SettingsRepository(appContext)
    val alarmScheduler: PrayerAlarmScheduler = PrayerAlarmScheduler(appContext)
    val quranVerseRepository: QuranVerseRepository = AssetQuranVerseRepository(appContext)
    val hijriMonthNamesProvider: HijriMonthNamesProvider = ResourceHijriMonthNamesProvider(appContext)

    val homeViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            HomeViewModel(
                settingsRepository = settingsRepository,
                hijriMonthNamesProvider = hijriMonthNamesProvider,
                clock = clock
            )
        }
    }

    val homeSettingsViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            HomeSettingsViewModel(
                repository = settingsRepository,
                scheduler = alarmScheduler as AlarmScheduler
            )
        }
    }
}
