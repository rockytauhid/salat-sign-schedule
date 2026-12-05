// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatschedule.tv.ui.home

import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.testing.FakeSettingsRepository
import com.salatsign.tv.testing.MainDispatcherRule
import com.salatsign.tv.testing.MutableAppClock
import com.salatsign.tv.util.HijriMonthNamesProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val sydneyZone = ZoneId.of("Australia/Sydney")
    private val fixedInstant = ZonedDateTime.of(2026, 6, 15, 10, 0, 0, 0, sydneyZone).toInstant()

    @Test
    fun dateNavigationUpdatesSelectedDateAndResetReturnsToToday() = runTest {
        val repo = FakeSettingsRepository(AppSettings(zoneId = "Australia/Sydney"))
        val clock = MutableAppClock(fixedInstant, sydneyZone)
        val viewModel = HomeViewModel(
            settingsRepository = repo,
            hijriMonthNamesProvider = HijriMonthNamesProvider { emptyList() },
            clock = clock,
            tickIntervalMs = 0L
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertEquals(LocalDate.of(2026, 6, 15), viewModel.uiState.value.selectedDate)
        assertTrue(viewModel.uiState.value.isViewingToday)
        assertNotNull(viewModel.uiState.value.prayerTimesDay)

        viewModel.nextDay()
        assertEquals(LocalDate.of(2026, 6, 16), viewModel.uiState.value.selectedDate)
        assertFalse(viewModel.uiState.value.isViewingToday)

        viewModel.previousDay()
        assertEquals(LocalDate.of(2026, 6, 15), viewModel.uiState.value.selectedDate)
        assertTrue(viewModel.uiState.value.isViewingToday)

        viewModel.previousDay()
        assertEquals(LocalDate.of(2026, 6, 14), viewModel.uiState.value.selectedDate)
        assertFalse(viewModel.uiState.value.isViewingToday)

        viewModel.resetToToday()
        assertEquals(LocalDate.of(2026, 6, 15), viewModel.uiState.value.selectedDate)
        assertTrue(viewModel.uiState.value.isViewingToday)

        collectJob.cancel()
    }
}
