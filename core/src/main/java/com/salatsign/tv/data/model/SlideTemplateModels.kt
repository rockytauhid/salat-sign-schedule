// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** English text with an optional Indonesian translation (defaults to the English text). */
@Serializable
data class LocalizedText(
    val en: String = "",
    val id: String = en
) {
    fun resolve(language: AppLanguage): String =
        if (language == AppLanguage.ID && id.isNotBlank()) id else en
}

@Serializable
enum class TemplateCategory {
    ANNOUNCEMENT,
    PROGRAMS,
    DONATION,
    EVENT,
    RAMADAN,
    COMMUNITY
}

@Serializable
data class TemplateChoiceOption(
    val value: String,
    val label: LocalizedText
)

@Serializable
enum class TemplateColumnKind {
    TEXT,
    TOGGLE,
    CHOICE
}

@Serializable
data class TemplateRowColumn(
    val key: String,
    val label: LocalizedText,
    val kind: TemplateColumnKind = TemplateColumnKind.TEXT,
    val placeholder: LocalizedText = LocalizedText(""),
    val defaultValue: String = "",
    val maxLength: Int = 80,
    val options: List<TemplateChoiceOption> = emptyList(),
    val weight: Float = 1f
)

/**
 * Declarative description of one editable field of a slide template. The TV editor and the
 * Phone Controller render forms from this schema, so a template never needs its own editor.
 * Note: no subtype may declare a property named `type` (reserved as the JSON class discriminator).
 */
@Serializable
sealed interface TemplateField {
    val key: String

    @Serializable
    @SerialName("text")
    data class Text(
        override val key: String,
        val label: LocalizedText,
        val placeholder: LocalizedText = LocalizedText(""),
        val defaultValue: String = "",
        val maxLength: Int = 120,
        val multiline: Boolean = false,
        val required: Boolean = false
    ) : TemplateField

    @Serializable
    @SerialName("toggle")
    data class Toggle(
        override val key: String,
        val label: LocalizedText,
        val description: LocalizedText = LocalizedText(""),
        val defaultValue: Boolean = false
    ) : TemplateField

    @Serializable
    @SerialName("choice")
    data class Choice(
        override val key: String,
        val label: LocalizedText,
        val options: List<TemplateChoiceOption>,
        val defaultValue: String
    ) : TemplateField

    @Serializable
    @SerialName("qr")
    data class QrCode(
        override val key: String,
        val label: LocalizedText,
        val placeholder: LocalizedText = LocalizedText("https://example.org"),
        val defaultValue: String = "",
        val maxLength: Int = 240
    ) : TemplateField

    @Serializable
    @SerialName("row_list")
    data class RowList(
        override val key: String,
        val label: LocalizedText,
        val minRows: Int = 1,
        val maxRows: Int = 8,
        val columns: List<TemplateRowColumn>,
        val defaultRows: List<Map<String, String>> = emptyList()
    ) : TemplateField
}

/** Values entered for a template. Everything is a string so the payload stays flat and bounded. */
@Serializable
data class TemplateSlideData(
    val fields: Map<String, String> = emptyMap(),
    val rows: Map<String, List<Map<String, String>>> = emptyMap()
) {
    fun text(key: String, fallback: String = ""): String = fields[key] ?: fallback

    fun boolean(key: String, fallback: Boolean = false): Boolean =
        fields[key]?.lowercase()?.toBooleanStrictOrNull() ?: fallback

    fun rows(key: String): List<Map<String, String>> = rows[key].orEmpty()
}

object TemplateSchema {
    const val MAX_UNTRUSTED_FIELDS = 24
    const val MAX_UNTRUSTED_VALUE = 240
    const val MAX_UNTRUSTED_ROW_LISTS = 4
    const val MAX_UNTRUSTED_ROWS = 12
    const val MAX_UNTRUSTED_COLUMNS = 8
    const val MAX_UNTRUSTED_CELL = 160

    private fun cleanLine(raw: String, max: Int, multiline: Boolean): String {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val s = if (multiline) normalized else normalized.replace('\n', ' ')
        return s.filter { it == '\n' || !it.isISOControl() }.take(max.coerceAtLeast(0))
    }

    private fun defaultRowFor(columns: List<TemplateRowColumn>): Map<String, String> =
        columns.associate { it.key to it.defaultValue }

    fun defaultDataFor(schema: List<TemplateField>): TemplateSlideData {
        val fields = LinkedHashMap<String, String>()
        val rows = LinkedHashMap<String, List<Map<String, String>>>()
        for (f in schema) {
            when (f) {
                is TemplateField.Text -> {
                    fields[f.key] = f.defaultValue
                }

                is TemplateField.QrCode -> {
                    fields[f.key] = f.defaultValue
                }

                is TemplateField.Toggle -> {
                    fields[f.key] = f.defaultValue.toString()
                }

                is TemplateField.Choice -> {
                    fields[f.key] = f.defaultValue
                }

                is TemplateField.RowList -> {
                    val base = f.defaultRows.ifEmpty { listOf(defaultRowFor(f.columns)) }
                    rows[f.key] = base.take(f.maxRows)
                }
            }
        }
        return TemplateSlideData(fields, rows)
    }

    /** Validates [raw] against [schema], filling gaps from defaults and clamping every value. */
    fun sanitizeAndMergeDefaults(raw: TemplateSlideData?, schema: List<TemplateField>): TemplateSlideData {
        val defaults = defaultDataFor(schema)
        val fields = LinkedHashMap<String, String>()
        val rows = LinkedHashMap<String, List<Map<String, String>>>()
        for (f in schema) {
            when (f) {
                is TemplateField.Text -> {
                    val v = raw?.fields?.get(f.key) ?: defaults.fields[f.key].orEmpty()
                    fields[f.key] = cleanLine(v, f.maxLength, f.multiline)
                }

                is TemplateField.QrCode -> {
                    val v = raw?.fields?.get(f.key) ?: defaults.fields[f.key].orEmpty()
                    fields[f.key] = cleanLine(v, f.maxLength, false)
                }

                is TemplateField.Toggle -> {
                    val v = raw?.fields?.get(f.key)?.lowercase()?.toBooleanStrictOrNull() ?: f.defaultValue
                    fields[f.key] = v.toString()
                }

                is TemplateField.Choice -> {
                    val v = raw?.fields?.get(f.key)
                    fields[f.key] = if (v != null && f.options.any { it.value == v }) v else f.defaultValue
                }

                is TemplateField.RowList -> {
                    val incoming = raw?.rows?.get(f.key)
                    var list = (incoming ?: defaults.rows[f.key].orEmpty()).take(f.maxRows).map { row ->
                        f.columns.associate { col -> col.key to sanitizeCell(row[col.key], col) }
                    }
                    while (list.size < f.minRows) {
                        list = list + (
                            f.defaultRows.getOrNull(list.size)?.let { d ->
                                f.columns.associate { c -> c.key to sanitizeCell(d[c.key], c) }
                            } ?: defaultRowFor(f.columns)
                            )
                    }
                    rows[f.key] = list
                }
            }
        }
        return TemplateSlideData(fields, rows)
    }

    private fun sanitizeCell(raw: String?, col: TemplateRowColumn): String = when (col.kind) {
        TemplateColumnKind.TEXT -> {
            cleanLine(raw ?: col.defaultValue, col.maxLength, false)
        }

        TemplateColumnKind.TOGGLE -> {
            (raw?.lowercase()?.toBooleanStrictOrNull() ?: (col.defaultValue.lowercase() == "true")).toString()
        }

        TemplateColumnKind.CHOICE -> {
            if (raw != null && col.options.any { it.value == raw }) raw else col.defaultValue
        }
    }

    /** Bounded copy for data whose template is unknown on this TV build (e.g. synced from a newer TV). */
    fun sanitizeUntrustedBounded(raw: TemplateSlideData?): TemplateSlideData {
        if (raw == null) return TemplateSlideData()
        val fields = raw.fields.entries.take(MAX_UNTRUSTED_FIELDS).associate { (k, v) ->
            k.take(48) to cleanLine(v, MAX_UNTRUSTED_VALUE, true)
        }
        val rows = raw.rows.entries.take(MAX_UNTRUSTED_ROW_LISTS).associate { (k, list) ->
            k.take(48) to list.take(MAX_UNTRUSTED_ROWS).map { row ->
                row.entries.take(MAX_UNTRUSTED_COLUMNS).associate { (ck, cv) ->
                    ck.take(48) to cleanLine(cv, MAX_UNTRUSTED_CELL, false)
                }
            }
        }
        return TemplateSlideData(fields, rows)
    }

    /**
     * Plain-text rendition of a template slide: title plus up to 10 lines. Used for list labels and
     * as a readable fallback on TVs that do not know the template. QR payloads become `qrc:` rows.
     */
    fun buildFallbackSummary(
        templateName: String,
        schema: List<TemplateField>,
        data: TemplateSlideData
    ): Pair<String, List<SlideTextLine>> {
        val preferredTitleField = schema.filterIsInstance<TemplateField.Text>()
            .firstOrNull { (it.required || it.key == "heading" || it.key == "title") && data.text(it.key).isNotBlank() }
        var title: String? = preferredTitleField?.let { data.text(it.key).trim().replace('\n', ' ') }
        val lines = mutableListOf<SlideTextLine>()
        for (f in schema) {
            when (f) {
                is TemplateField.Text -> {
                    val v = data.text(f.key).trim().replace('\n', ' ')
                    if (v.isNotBlank()) {
                        if (title == null) {
                            title = v
                        } else if (f.key != preferredTitleField?.key) {
                            lines += SlideTextLine(text = v.take(100))
                        }
                    }
                }

                is TemplateField.QrCode -> {
                    val v = data.text(f.key).trim()
                    if (v.isNotBlank()) lines += SlideTextLine(text = "qrc:$v".take(240), fontSize = SlideFontSize.SMALL)
                }

                is TemplateField.RowList -> {
                    for (row in data.rows(f.key)) {
                        val summary = f.columns
                            .filter { it.kind == TemplateColumnKind.TEXT }
                            .mapNotNull { row[it.key]?.trim()?.takeIf(String::isNotBlank) }
                            .joinToString(" — ")
                        if (summary.isNotBlank()) lines += SlideTextLine(text = summary.take(100), align = SlideTextAlign.LEFT)
                    }
                }

                else -> {
                    Unit
                }
            }
        }
        val capped = lines.take(10)
        return (title ?: templateName).take(80) to capped
    }
}
