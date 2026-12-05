// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.salatsign.tv.data.repository.IContentRepository
import com.salatsign.tv.data.repository.ISettingsRepository
import com.salatsign.tv.engine.QuranVerseRepository
import com.salatsign.tv.remote.PhoneControllerBridge
import com.salatsign.tv.ui.mosque.MosqueSlideshowViewModel
import com.salatsign.tv.ui.settings.MosqueSettingsViewModel
import com.salatsign.tv.util.AppClock
import com.salatsign.tv.util.AppDispatchers
import com.salatsign.tv.util.HijriMonthNamesProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/**
 * Manual Dependency Injection container for SalatSign.
 * Keeps ViewModels pure (no AndroidViewModel) with zero annotation-processing overhead.
 */
class SalatSignAppContainer(
    val settingsRepository: ISettingsRepository,
    val contentRepository: IContentRepository,
    val quranVerseRepository: QuranVerseRepository,
    val hijriMonthNamesProvider: HijriMonthNamesProvider,
    val phoneControllerBridge: PhoneControllerBridge,
    val dispatchers: AppDispatchers = AppDispatchers(),
    val clock: AppClock = AppClock.Default()
) {
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.default)

    val mosqueSlideshowViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            MosqueSlideshowViewModel(
                settingsRepository = settingsRepository,
                contentRepository = contentRepository,
                quranRepository = quranVerseRepository,
                hijriMonthNamesProvider = hijriMonthNamesProvider,
                clock = clock
            )
        }
    }

    val mosqueSettingsViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            MosqueSettingsViewModel(
                repository = settingsRepository,
                contentRepository = contentRepository,
                quranRepository = quranVerseRepository,
                phoneController = phoneControllerBridge,
                clock = clock
            )
        }
    }
}
