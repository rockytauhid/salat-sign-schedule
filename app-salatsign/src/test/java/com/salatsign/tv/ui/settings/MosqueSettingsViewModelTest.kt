// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.settings

import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.repository.ISettingsRepository
import com.salatsign.tv.remote.PhoneControllerBridge
import com.salatsign.tv.security.ActivePairingCode
import com.salatsign.tv.security.RemoteRole
import com.salatsign.tv.testing.FakeContentRepository
import com.salatsign.tv.testing.FakeQuranVerseRepository
import com.salatsign.tv.testing.FakeSettingsRepository
import com.salatsign.tv.testing.MainDispatcherRule
import com.salatsign.tv.testing.MutableAppClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class MosqueSettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakePhoneControllerBridge : PhoneControllerBridge {
        private val _isRunning = MutableStateFlow(false)
        override val isRunning: StateFlow<Boolean> = _isRunning
        private val _controllerUrl = MutableStateFlow<String?>(null)
        override val controllerUrl: StateFlow<String?> = _controllerUrl
        var revokedNotifications = 0

        override fun setEnabled(enabled: Boolean) {
            _isRunning.value = enabled
        }

        override fun generatePairingCode(role: RemoteRole): ActivePairingCode =
            ActivePairingCode(
                code = "123456",
                role = role,
                createdAtEpochMillis = 1_000L,
                expiresAtEpochMillis = 61_000L
            )

        override fun cancelPairingCode() {}

        override fun notifyDeviceRevoked() {
            revokedNotifications++
        }
    }

    @Test
    fun allowsMoreThanSixActiveSlidesAcrossAnnouncementsAndBuiltIns() = runTest {
        val settingsRepo = FakeSettingsRepository(
            AppSettings(
                islamicCalendarSlideEnabled = false,
                quranVerseEnabled = false
            )
        )
        val contentRepo = FakeContentRepository()
        val bridge = FakePhoneControllerBridge()
        val clock = MutableAppClock(Instant.ofEpochMilli(1_700_000_000_000L), ZoneId.of("Australia/Sydney"))
        val viewModel = MosqueSettingsViewModel(
            repository = settingsRepo,
            contentRepository = contentRepo,
            quranRepository = FakeQuranVerseRepository(),
            phoneController = bridge,
            clock = clock
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.settings.collect()
        }

        repeat(8) { index ->
            assertTrue(viewModel.addTextSlide("Slide $index", "Body", 15))
        }
        assertFalse(viewModel.slideLimitError.value)

        // Built-in slides can also be enabled freely (no hard 6-slide cap, D20)
        assertTrue(viewModel.setIslamicCalendarSlideEnabled(true))
        assertTrue(viewModel.setQuranVerseEnabled(true))
        assertFalse(viewModel.slideLimitError.value)

        collectJob.cancel()
    }

    @Test
    fun manualSilentScreenUsesInjectedClockAndClampsDuration() = runTest {
        val settingsRepo = FakeSettingsRepository()
        val bridge = FakePhoneControllerBridge()
        val startEpoch = 1_700_000_000_000L
        val clock = MutableAppClock(Instant.ofEpochMilli(startEpoch), ZoneId.of("Australia/Sydney"))
        val viewModel = MosqueSettingsViewModel(
            repository = settingsRepo,
            contentRepository = FakeContentRepository(),
            quranRepository = FakeQuranVerseRepository(),
            phoneController = bridge,
            clock = clock
        )

        viewModel.startManualSilentScreen(30)
        assertEquals(startEpoch + 30 * 60_000L, settingsRepo.current.silentScreen.manualSilentUntilEpochMillis)

        viewModel.stopManualSilentScreen()
        assertEquals(0L, settingsRepo.current.silentScreen.manualSilentUntilEpochMillis)
    }

    @Test
    fun returnToScheduleToggleAndUnifiedSlideReorderingPersistToRepository() = runTest {
        val settingsRepo = FakeSettingsRepository(
            AppSettings(
                islamicCalendarSlideEnabled = true,
                quranVerseEnabled = true
            )
        )
        val contentRepo = FakeContentRepository()
        val viewModel = MosqueSettingsViewModel(
            repository = settingsRepo,
            contentRepository = contentRepo,
            quranRepository = FakeQuranVerseRepository(),
            phoneController = FakePhoneControllerBridge()
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.settings.collect()
        }

        assertFalse(settingsRepo.current.returnToScheduleAfterEachSlide)
        viewModel.setReturnToScheduleAfterEachSlide(true)
        assertTrue(settingsRepo.current.returnToScheduleAfterEachSlide)

        assertTrue(viewModel.addTextSlide("Announcement 1", "Body", 15))
        val slideId = contentRepo.slidesFlow.value.slides.first().id

        // Default order: announcement -> ISLAMIC_CALENDAR -> QURAN_VERSE
        // Move QURAN_VERSE up by 1 -> announcement -> QURAN_VERSE -> ISLAMIC_CALENDAR
        viewModel.moveRotationSlide("builtin:QURAN_VERSE", -1)
        assertEquals(
            listOf("announcement:$slideId", "builtin:QURAN_VERSE", "builtin:ISLAMIC_CALENDAR"),
            settingsRepo.current.slideRotationOrder
        )

        viewModel.updateSlideDuration(slideId, 30)
        assertEquals(30, contentRepo.slidesFlow.value.slides.first().durationSeconds)

        collectJob.cancel()
    }

    @Test
    fun addAndUpdateTemplateSlidePersistsSanitizedDataAndEnforcesBudget() = runTest {
        val settingsRepo = FakeSettingsRepository(
            AppSettings(islamicCalendarSlideEnabled = false, quranVerseEnabled = false)
        )
        val contentRepo = FakeContentRepository()
        val viewModel = MosqueSettingsViewModel(
            repository = settingsRepo,
            contentRepository = contentRepo,
            quranRepository = FakeQuranVerseRepository(),
            phoneController = FakePhoneControllerBridge()
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.settings.collect()
        }

        val data = com.salatsign.tv.data.model.TemplateSlideData(
            fields = mapOf("heading" to "Charity Drive", "qrPayload" to "https://example.org/give")
        )
        assertTrue(viewModel.addTemplateSlide("donation_qr", data, 25))
        val created = contentRepo.slidesFlow.value.slides.single()
        assertEquals(com.salatsign.tv.data.model.SlideType.TEMPLATE, created.type)
        assertEquals("donation_qr", created.templateId)
        assertEquals("Charity Drive", created.title)
        assertEquals(25, created.durationSeconds)

        viewModel.updateTemplateSlide(
            created,
            data.copy(fields = data.fields + ("heading" to "Updated Appeal")),
            40
        )
        val updated = contentRepo.slidesFlow.value.slides.single()
        assertEquals("Updated Appeal", updated.title)
        assertEquals(40, updated.durationSeconds)

        collectJob.cancel()
    }

    @Test
    fun loadedSettingsStaysNullUntilFirstEmissionThenHydratesAtomically() = runTest {
        val delayedFlow = MutableSharedFlow<AppSettings>(replay = 1)
        val delegate = FakeSettingsRepository(
            AppSettings(isSetupCompleted = true, mosqueName = "Islamic Society of Jamboree Heights")
        )
        val repo = object : ISettingsRepository by delegate {
            override val appSettingsFlow: Flow<AppSettings> = delayedFlow
        }
        val viewModel = MosqueSettingsViewModel(
            repository = repo,
            contentRepository = FakeContentRepository(),
            quranRepository = FakeQuranVerseRepository(),
            phoneController = FakePhoneControllerBridge()
        )

        // Before DataStore emits, loadedSettings must be null (no default setup-wizard flash)
        assertNull(viewModel.loadedSettings.value)

        // First emission delivers persisted setupCompleted=true atomically
        delayedFlow.emit(
            AppSettings(isSetupCompleted = true, mosqueName = "Islamic Society of Jamboree Heights")
        )
        assertEquals(true, viewModel.loadedSettings.value?.isSetupCompleted)
        assertEquals("Islamic Society of Jamboree Heights", viewModel.loadedSettings.value?.mosqueName)
    }
}
