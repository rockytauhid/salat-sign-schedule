// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatschedule.tv.ui.settings

import com.salatschedule.tv.service.AlarmScheduler
import com.salatsign.tv.data.model.AdhanAudioOption
import com.salatsign.tv.data.model.AdhanAudioType
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.CityPreset
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.testing.FakeSettingsRepository
import com.salatsign.tv.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeSettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun settingsChangesRescheduleAlarmsFromCanonicalRepositoryState() = runTest {
        val repo = FakeSettingsRepository(AppSettings())
        val scheduledSettings = mutableListOf<AppSettings>()
        val scheduler = AlarmScheduler { scheduledSettings.add(it) }
        val viewModel = HomeSettingsViewModel(repo, scheduler)

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.settings.collect()
        }

        val melbourne = CityPreset(
            name = "Melbourne",
            latitude = -37.8136,
            longitude = 144.9631,
            calculationMethod = "MUSLIM_WORLD_LEAGUE",
            zoneId = "Australia/Melbourne"
        )
        viewModel.selectCity(melbourne)
        assertEquals("Melbourne", scheduledSettings.last().cityName)
        assertEquals("Australia/Melbourne", scheduledSettings.last().zoneId)

        viewModel.setPrayerOffset(Prayer.MAGRIB, 3)
        assertEquals(3, scheduledSettings.last().offsetMagrib)

        viewModel.togglePrePrayerReminder(true)
        assertTrue(scheduledSettings.last().prePrayerReminderEnabled)

        viewModel.togglePrayerTimeNotification(true)
        assertTrue(repo.current.prayerTimeNotificationEnabled)

        val beep = AdhanAudioOption(type = AdhanAudioType.DEFAULT_STANDARD, displayName = "Beep")
        viewModel.setAdhanAudio(Prayer.ZUHUR, beep)
        assertEquals(AdhanAudioType.DEFAULT_STANDARD, scheduledSettings.last().adhanZuhur.type)

        collectJob.cancel()
    }

    @Test
    fun screensaverPreventsDisablingLastRemainingSlide() = runTest {
        val repo = FakeSettingsRepository(
            AppSettings(
                screensaverScheduleEnabled = true,
                screensaverCalendarEnabled = false,
                screensaverQuranEnabled = false
            )
        )
        val viewModel = HomeSettingsViewModel(repo, AlarmScheduler {})

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.settings.collect()
        }

        viewModel.setScreensaverScheduleEnabled(false)
        assertTrue(repo.current.screensaverScheduleEnabled)

        collectJob.cancel()
    }
}
