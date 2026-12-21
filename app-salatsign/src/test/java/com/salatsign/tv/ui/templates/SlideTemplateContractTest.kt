// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.TemplateSchema
import com.salatsign.tv.data.model.TemplateSlideData
import com.salatsign.tv.data.repository.ContentRepository
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.ui.templates.contract.TemplateRenderContext
import com.salatsign.tv.ui.theme.SalatSignTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Automated contract check that runs against EVERY template discovered in `ui/templates/catalog/`.
 * Ensures IDs, schemas, and 1080p Dark/Light Compose renders are valid without needing a TV.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [34],
    application = Application::class,
    qualifiers = "w960dp-h540dp-land-television-xhdpi-notouch-dpad"
)
class SlideTemplateContractTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun allTemplates_passMetadataAndSchemaContract() {
        val templates = SlideTemplateRegistry.all
        assertTrue("Expected at least one registered slide template", templates.isNotEmpty())
        val seenIds = mutableSetOf<String>()
        for (t in templates) {
            assertTrue("Invalid template id '${t.id}'", ContentRepository.TEMPLATE_ID_REGEX.matches(t.id))
            assertTrue("Duplicate template id '${t.id}'", seenIds.add(t.id))
            assertTrue("Template '${t.id}' name.en must not be blank", t.name.en.isNotBlank())
            assertTrue("Template '${t.id}' description.en must not be blank", t.description.en.isNotBlank())
            assertTrue("Template '${t.id}' defaultDurationSeconds must be 10..60", t.defaultDurationSeconds in 10..60)
            assertTrue("Template '${t.id}' must declare at least one field", t.fields.isNotEmpty())
            val keys = t.fields.map { it.key }
            assertTrue("Template '${t.id}' has duplicate field keys: $keys", keys.size == keys.toSet().size)
            for (f in t.fields) {
                if (f is com.salatsign.tv.data.model.TemplateField.RowList) {
                    val colKeys = f.columns.map { it.key }
                    assertTrue("RowList '${f.key}' in '${t.id}' has duplicate column keys", colKeys.size == colKeys.toSet().size)
                    assertTrue(
                        "RowList '${f.key}' in '${t.id}' must satisfy 1 <= minRows <= maxRows <= 12",
                        f.minRows in 1..f.maxRows && f.maxRows <= 12
                    )
                }
            }
        }
    }

    @Test
    fun allTemplates_renderWithoutCrashing_darkAndLight() {
        val templates = SlideTemplateRegistry.all
        val contextDark = TemplateRenderContext(
            mosqueName = "Sample Community Mosque",
            mosqueSubtitle = "123 Example Street",
            isDarkTheme = true,
            appLanguage = AppLanguage.EN
        )
        val contextLight = contextDark.copy(isDarkTheme = false)

        data class RenderFrame(val template: SlideTemplate, val data: TemplateSlideData, val isDark: Boolean)

        var current by mutableStateOf(
            RenderFrame(templates.first(), TemplateSchema.defaultDataFor(templates.first().fields), true)
        )

        composeTestRule.setContent {
            val frame = current
            SalatSignTheme(isDark = frame.isDark) {
                frame.template.Render(
                    data = frame.data,
                    context = if (frame.isDark) contextDark else contextLight,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        for (t in templates) {
            current = RenderFrame(t, TemplateSchema.defaultDataFor(t.fields), true)
            composeTestRule.waitForIdle()

            current = RenderFrame(t, TemplateSchema.sanitizeAndMergeDefaults(TemplateSlideData(), t.fields), false)
            composeTestRule.waitForIdle()
        }
    }
}
