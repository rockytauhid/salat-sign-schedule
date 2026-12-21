// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.mosque

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.MosqueIconPreset
import com.salatsign.tv.data.model.PrayerTimesDay
import com.salatsign.tv.data.model.TemplateSchema
import com.salatsign.tv.data.model.TemplateSlideData
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.ui.templates.contract.TemplateRenderContext
import com.salatsign.tv.ui.theme.LocalIsDarkTheme
import java.io.File

/** Builds the offline render context a template receives from the live settings. */
@Composable
fun rememberTemplateRenderContext(settings: AppSettings, prayerTimesDay: PrayerTimesDay?): TemplateRenderContext {
    val appContext = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val logo = remember(settings.mosqueLogoUri, settings.mosqueIconPreset) {
        settings.mosqueLogoUri
            ?.takeIf { it.isNotBlank() && settings.mosqueIconPreset == MosqueIconPreset.CUSTOM }
            ?.let { File(File(appContext.filesDir, "content/logo"), it) }
            ?.takeIf { it.exists() }
    }
    return TemplateRenderContext(
        mosqueName = settings.mosqueName,
        mosqueSubtitle = settings.mosqueSubtitle,
        mosqueLogoFile = logo,
        isDarkTheme = isDark,
        appLanguage = if (settings.appLanguage == AppLanguage.SYSTEM) AppLanguage.EN else settings.appLanguage,
        is24HourFormat = settings.is24HourFormat,
        prayerTimesDay = prayerTimesDay
    )
}

/** Live display of a template slide using sanitized, default-merged data. */
@Composable
fun TemplateSlideView(
    template: SlideTemplate,
    rawData: TemplateSlideData?,
    uiState: MosqueSignageUiState,
    modifier: Modifier = Modifier
) {
    val context = rememberTemplateRenderContext(uiState.settings, uiState.prayerTimesDay)
    val data = remember(rawData, template.id) { TemplateSchema.sanitizeAndMergeDefaults(rawData, template.fields) }
    template.Render(data = data, context = context, modifier = modifier)
}
