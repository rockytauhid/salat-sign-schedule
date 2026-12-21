// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates

import com.salatsign.tv.data.model.AnnouncementSlide
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.SlideType
import com.salatsign.tv.data.model.TemplateSchema
import com.salatsign.tv.data.model.TemplateSlideData
import com.salatsign.tv.data.api.SlideTemplateSchemaDto
import com.salatsign.tv.ui.templates.contract.SlideTemplate

/** All templates discovered at build time from `ui/templates/catalog/`. */
object SlideTemplateRegistry {
    val all: List<SlideTemplate> by lazy {
        val list = GeneratedSlideTemplateRegistry.all
        val ids = list.map { it.id }
        require(ids.size == ids.toSet().size) { "Duplicate slide template ids: $ids" }
        list
    }

    fun findById(id: String?): SlideTemplate? = id?.let { wanted -> all.firstOrNull { it.id == wanted } }

    fun toSchemaDto(template: SlideTemplate): SlideTemplateSchemaDto = SlideTemplateSchemaDto(
        id = template.id,
        name = template.name,
        description = template.description,
        category = template.category.name,
        defaultDurationSeconds = template.defaultDurationSeconds,
        fields = template.fields,
        defaultData = TemplateSchema.defaultDataFor(template.fields)
    )

    fun buildAnnouncementSlide(
        slideId: String,
        template: SlideTemplate,
        rawData: TemplateSlideData?,
        durationSeconds: Int,
        enabled: Boolean,
        sortOrder: Int,
        language: AppLanguage = AppLanguage.EN
    ): AnnouncementSlide {
        val data = TemplateSchema.sanitizeAndMergeDefaults(rawData, template.fields)
        val (title, lines) = TemplateSchema.buildFallbackSummary(template.name.resolve(language), template.fields, data)
        return AnnouncementSlide(
            id = slideId,
            type = SlideType.TEMPLATE,
            title = title,
            body = lines.joinToString("\n") { it.text }.take(1000),
            lines = lines,
            durationSeconds = durationSeconds.coerceIn(3, 120),
            enabled = enabled,
            sortOrder = sortOrder,
            templateId = template.id,
            templateData = data
        )
    }
}
