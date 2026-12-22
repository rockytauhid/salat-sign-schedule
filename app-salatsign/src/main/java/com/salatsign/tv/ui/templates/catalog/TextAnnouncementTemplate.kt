// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.salatsign.tv.data.model.LocalizedText
import com.salatsign.tv.data.model.TemplateCategory
import com.salatsign.tv.data.model.TemplateChoiceOption
import com.salatsign.tv.data.model.TemplateColumnKind
import com.salatsign.tv.data.model.TemplateField
import com.salatsign.tv.data.model.TemplateRowColumn
import com.salatsign.tv.data.model.TemplateSlideData
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.ui.templates.contract.TemplateRenderContext
import com.salatsign.tv.ui.templates.kit.TemplateHeaderBlock
import com.salatsign.tv.ui.templates.kit.TemplateMosqueFooter
import com.salatsign.tv.ui.templates.kit.TemplateScaffold
import com.salatsign.tv.ui.theme.TvTypography

/** Heading plus up to 8 styled message rows (per-row alignment and size). */
object TextAnnouncementTemplate : SlideTemplate {
    override val id = "text_announcement"
    override val name = LocalizedText("General Announcement", "Pengumuman Umum")
    override val description = LocalizedText(
        "A heading with up to 8 message rows. Each row has its own alignment and size.",
        "Judul dengan hingga 8 baris pesan. Setiap baris punya perataan dan ukuran sendiri."
    )
    override val category = TemplateCategory.ANNOUNCEMENT
    override val defaultDurationSeconds = 15

    override val fields: List<TemplateField> = listOf(
        TemplateField.Text(
            key = "heading",
            label = LocalizedText("Title", "Judul"),
            defaultValue = "Mosque Etiquette",
            maxLength = 60,
            required = true
        ),
        TemplateField.RowList(
            key = "items",
            label = LocalizedText("Message rows", "Baris pesan"),
            minRows = 1,
            maxRows = 8,
            columns = listOf(
                TemplateRowColumn(
                    key = "text",
                    label = LocalizedText("Text", "Teks"),
                    maxLength = 100,
                    weight = 3f
                ),
                TemplateRowColumn(
                    key = "align",
                    label = LocalizedText("Alignment", "Perataan"),
                    kind = TemplateColumnKind.CHOICE,
                    defaultValue = "LEFT",
                    options = listOf(
                        TemplateChoiceOption("LEFT", LocalizedText("Left", "Kiri")),
                        TemplateChoiceOption("CENTER", LocalizedText("Center", "Tengah")),
                        TemplateChoiceOption("RIGHT", LocalizedText("Right", "Kanan"))
                    )
                ),
                TemplateRowColumn(
                    key = "size",
                    label = LocalizedText("Size", "Ukuran"),
                    kind = TemplateColumnKind.CHOICE,
                    defaultValue = "MEDIUM",
                    options = listOf(
                        TemplateChoiceOption("SMALL", LocalizedText("Small", "Kecil")),
                        TemplateChoiceOption("MEDIUM", LocalizedText("Medium", "Sedang")),
                        TemplateChoiceOption("LARGE", LocalizedText("Large", "Besar"))
                    )
                )
            ),
            defaultRows = listOf(
                mapOf("text" to "Please keep mobile phones on silent inside the prayer hall.", "align" to "LEFT", "size" to "MEDIUM"),
                mapOf("text" to "Please place shoes neatly on the racks provided.", "align" to "LEFT", "size" to "MEDIUM"),
                mapOf("text" to "Please park respectfully and avoid blocking neighbors.", "align" to "LEFT", "size" to "MEDIUM"),
                mapOf("text" to "Please supervise young children during congregational prayers.", "align" to "LEFT", "size" to "MEDIUM"),
                mapOf("text" to "Please keep the wudu and prayer areas clean and dry.", "align" to "LEFT", "size" to "SMALL")
            )
        ),
        TemplateField.Toggle(
            key = "showMosqueFooter",
            label = LocalizedText("Show mosque name at the bottom", "Tampilkan nama masjid di bawah"),
            defaultValue = true
        )
    )

    @Composable
    override fun Render(data: TemplateSlideData, context: TemplateRenderContext, modifier: Modifier) {
        val colorScheme = MaterialTheme.colorScheme
        val rows = data.rows("items").filter { it["text"].orEmpty().isNotBlank() }
        val compact = rows.size >= 5
        TemplateScaffold(modifier = modifier) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TemplateHeaderBlock(
                    heading = data.text("heading"),
                    compact = compact
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp, Alignment.CenterVertically)
                ) {
                    for (row in rows) {
                        val scale = when (row["size"]) {
                            "SMALL" -> 0.8f
                            "LARGE" -> 1.25f
                            else -> 1f
                        }
                        val base = if (compact) 22f else 28f
                        val align = when (row["align"]) {
                            "CENTER" -> TextAlign.Center
                            "RIGHT" -> TextAlign.Right
                            else -> TextAlign.Left
                        }
                        Text(
                            text = row["text"].orEmpty(),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = align,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colorScheme.surface.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 20.dp, vertical = if (compact) 8.dp else 12.dp),
                            style = TvTypography.BodyLabel.copy(
                                fontSize = (base * scale).sp,
                                lineHeight = (base * scale * 1.25f).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface
                            )
                        )
                    }
                }
                if (data.boolean("showMosqueFooter", true)) {
                    TemplateMosqueFooter(context = context, modifier = Modifier.padding(top = if (compact) 10.dp else 18.dp))
                }
            }
        }
    }
}
