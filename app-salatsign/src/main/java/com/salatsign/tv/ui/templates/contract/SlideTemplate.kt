// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates.contract

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.LocalizedText
import com.salatsign.tv.data.model.PrayerTimesDay
import com.salatsign.tv.data.model.TemplateCategory
import com.salatsign.tv.data.model.TemplateField
import com.salatsign.tv.data.model.TemplateSlideData
import java.io.File

/** Read-only facts about the running TV that a template may show. Everything is available offline. */
data class TemplateRenderContext(
    val mosqueName: String = "",
    val mosqueSubtitle: String = "",
    val mosqueLogoFile: File? = null,
    val isDarkTheme: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.EN,
    val is24HourFormat: Boolean = false,
    val prayerTimesDay: PrayerTimesDay? = null
)

/**
 * A customizable slide layout. Add one `object XxxTemplate : SlideTemplate` file under
 * `ui/templates/catalog/` and it is registered automatically (TV, Phone Controller, sync).
 */
interface SlideTemplate {
    /** Stable id, `[a-z0-9_]{3,48}`. Saved with every slide, so never change it after release. */
    val id: String
    val name: LocalizedText
    val description: LocalizedText
    val category: TemplateCategory
    val defaultDurationSeconds: Int get() = 20

    /** Editable fields. Both editors are generated from this list. */
    val fields: List<TemplateField>

    @Composable
    fun Render(data: TemplateSlideData, context: TemplateRenderContext, modifier: Modifier)
}
