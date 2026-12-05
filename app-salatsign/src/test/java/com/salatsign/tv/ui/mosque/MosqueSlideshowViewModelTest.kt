// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.mosque

import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.SilentScreenConfig
import com.salatsign.tv.data.model.SilentWindowKind
import com.salatsign.tv.testing.FakeContentRepository
import com.salatsign.tv.testing.FakeQuranVerseRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class MosqueSlideshowViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val sydneyZone = ZoneId.of("Australia/Sydney")

    @Test
    fun manualSilentScreenTakesHighestPriorityOverSchedule() = runTest {
        val nowZoned = ZonedDateTime.of(2026, 6, 15, 10, 0, 0, 0, sydneyZone)
        val clock = MutableAppClock(nowZoned.toInstant(), sydneyZone)
        val settingsRepo = FakeSettingsRepository(
            AppSettings(
                zoneId = "Australia/Sydney",
                silentScreen = SilentScreenConfig(
                    manualSilentUntilEpochMillis = nowZoned.plusMinutes(15).toInstant().toEpochMilli()
                )
            )
        )

        val viewModel = MosqueSlideshowViewModel(
            settingsRepository = settingsRepo,
            contentRepository = FakeContentRepository(),
            quranRepository = FakeQuranVerseRepository(),
            hijriMonthNamesProvider = HijriMonthNamesProvider { emptyList() },
            clock = clock,
            tickIntervalMs = 0L
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        val state = viewModel.uiState.value
        assertTrue(state.currentSlideState is SlideState.SilentScreen)
        assertEquals(SilentWindowKind.MANUAL, (state.currentSlideState as SlideState.SilentScreen).kind)
        assertNotNull(state.activeSilentState)
        assertNull(state.interruptedActivePrayer)

        collectJob.cancel()
    }
}
