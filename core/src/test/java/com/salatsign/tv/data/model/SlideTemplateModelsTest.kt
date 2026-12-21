// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.data.model

import com.salatsign.tv.data.api.PhoneControllerJson
import com.salatsign.tv.data.repository.ContentRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SlideTemplateModelsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val schema: List<TemplateField> = listOf(
        TemplateField.Text(key = "heading", label = LocalizedText("Heading"), defaultValue = "Default Heading", maxLength = 20),
        TemplateField.Toggle(key = "showFooter", label = LocalizedText("Footer"), defaultValue = true),
        TemplateField.Choice(
            key = "align",
            label = LocalizedText("Align"),
            options = listOf(
                TemplateChoiceOption("LEFT", LocalizedText("Left")),
                TemplateChoiceOption("CENTER", LocalizedText("Center"))
            ),
            defaultValue = "LEFT"
        ),
        TemplateField.QrCode(key = "qr", label = LocalizedText("QR"), defaultValue = "https://example.org", maxLength = 40),
        TemplateField.RowList(
            key = "items",
            label = LocalizedText("Items"),
            minRows = 2,
            maxRows = 3,
            columns = listOf(
                TemplateRowColumn(key = "title", label = LocalizedText("Title"), defaultValue = "Item", maxLength = 15),
                TemplateRowColumn(key = "active", label = LocalizedText("Active"), kind = TemplateColumnKind.TOGGLE, defaultValue = "true")
            ),
            defaultRows = listOf(
                mapOf("title" to "Row A", "active" to "true"),
                mapOf("title" to "Row B", "active" to "false")
            )
        )
    )

    @Test
    fun sanitizeAndMergeDefaults_clampsAndStripsUnknown() {
        val raw = TemplateSlideData(
            fields = mapOf(
                "heading" to "This heading is definitely longer than twenty chars\nline2",
                "showFooter" to "FALSE",
                "align" to "INVALID",
                "unknown" to "drop-me"
            ),
            rows = mapOf(
                "items" to listOf(
                    mapOf("title" to "Only one row that is far too long", "active" to "notbool", "extra" to "x")
                ),
                "unknownRows" to listOf(mapOf("a" to "b"))
            )
        )

        val clean = TemplateSchema.sanitizeAndMergeDefaults(raw, schema)

        assertEquals(20, clean.text("heading").length)
        assertFalse(clean.text("heading").contains("\n"))
        assertFalse(clean.boolean("showFooter"))
        assertEquals("LEFT", clean.text("align"))
        assertEquals("https://example.org", clean.text("qr"))
        assertFalse(clean.fields.containsKey("unknown"))

        val rows = clean.rows("items")
        assertEquals(2, rows.size) // padded up to minRows
        assertEquals(15, rows[0]["title"]!!.length)
        assertEquals("true", rows[0]["active"]) // invalid bool falls back to col default
        assertFalse(rows[0].containsKey("extra"))
        assertEquals("Row B", rows[1]["title"])
        assertFalse(clean.rows.containsKey("unknownRows"))
    }

    @Test
    fun buildFallbackSummary_prefixesQrWithQrc() {
        val data = TemplateSchema.defaultDataFor(schema)
        val (title, lines) = TemplateSchema.buildFallbackSummary("Fallback", schema, data)
        assertEquals("Default Heading", title)
        assertTrue(lines.any { it.text == "qrc:https://example.org" })
        assertTrue(lines.any { it.text == "Row A" })
    }

    @Test
    fun phoneControllerJson_encodesTemplateFieldTypeDiscriminator() {
        val encoded = PhoneControllerJson.encode<List<TemplateField>>(schema)
        assertTrue(encoded.contains("\"type\":\"text\""))
        assertTrue(encoded.contains("\"type\":\"toggle\""))
        assertTrue(encoded.contains("\"type\":\"choice\""))
        assertTrue(encoded.contains("\"type\":\"qr\""))
        assertTrue(encoded.contains("\"type\":\"row_list\""))
        val decoded = PhoneControllerJson.decode<List<TemplateField>>(encoded)
        assertEquals(schema.size, decoded.size)
    }

    @Test
    fun contentRepository_persistsAndValidatesTemplateSlide() = runTest {
        val repo = ContentRepository(tmp.newFolder("salat"))
        val data = TemplateSchema.defaultDataFor(schema)
        val valid = AnnouncementSlide(
            id = "tpl_1",
            type = SlideType.TEMPLATE,
            title = "Default Heading",
            durationSeconds = 20,
            templateId = "sample_template",
            templateData = data
        )
        assertTrue(repo.addSlide(valid).isSuccess)
        val loaded = repo.slidesFlow.value.slides.single()
        assertEquals(SlideType.TEMPLATE, loaded.type)
        assertEquals("sample_template", loaded.templateId)
        assertEquals("Row A", loaded.templateData?.rows("items")?.first()?.get("title"))

        val badId = valid.copy(id = "tpl_bad", templateId = "Bad-ID!")
        assertTrue(repo.addSlide(badId).isFailure)
    }
}
