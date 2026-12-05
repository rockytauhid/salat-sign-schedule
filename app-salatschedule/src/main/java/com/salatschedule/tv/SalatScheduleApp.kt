// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatschedule.tv

import android.app.Application
import com.salatschedule.tv.service.DailyScheduleWorker
import com.salatschedule.tv.service.PrayerAlarmScheduler
import com.salatsign.tv.data.repository.ISettingsRepository
import com.salatsign.tv.engine.QuranVerseRepository
import com.salatsign.tv.util.AppDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * SalatSchedule (Home Prayer Times) Application.
 * Schedules offline prayer alarms, 15-minute reminders, and WorkManager daily refresh.
 */
class SalatScheduleApp : Application() {

    lateinit var container: SalatScheduleAppContainer
        private set

    val settingsRepository: ISettingsRepository get() = container.settingsRepository
    val alarmScheduler: PrayerAlarmScheduler get() = container.alarmScheduler
    val quranVerseRepository: QuranVerseRepository get() = container.quranVerseRepository
    val dispatchers: AppDispatchers get() = container.dispatchers
    val applicationScope: CoroutineScope get() = container.applicationScope

    override fun onCreate() {
        super.onCreate()
        container = SalatScheduleAppContainer(this)

        applicationScope.launch(dispatchers.io) {
            val settings = settingsRepository.appSettingsFlow.first()
            DailyScheduleWorker.enqueueDailyWork(this@SalatScheduleApp, settings.zoneId)
            alarmScheduler.scheduleNext(settings)
        }
    }
}
