// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.salatsign.tv.data.model.LocalizedText
import com.salatsign.tv.data.model.TemplateCategory
import com.salatsign.tv.data.model.TemplateColumnKind
import com.salatsign.tv.data.model.TemplateField
import com.salatsign.tv.data.model.TemplateRowColumn
import com.salatsign.tv.data.model.TemplateSlideData
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.ui.templates.contract.TemplateRenderContext
import com.salatsign.tv.ui.templates.kit.TemplateHeaderBlock
import com.salatsign.tv.ui.templates.kit.TemplateMosqueFooter
import com.salatsign.tv.ui.templates.kit.TemplateQrCode
import com.salatsign.tv.ui.templates.kit.TemplateScaffold
import com.salatsign.tv.ui.theme.LocalIsDarkTheme
import com.salatsign.tv.ui.theme.TvTypography

/** Imam and committee contact directory with office hours and an optional QR code. */
object ImamContactTemplate : SlideTemplate {
    override val id = "imam_contact"
    override val name = LocalizedText("Imam & Committee Contact", "Kontak Imam & Pengurus")
    override val description = LocalizedText(
        "Office hours, phone or email details, and an optional QR code for the website or WhatsApp broadcast group.",
        "Jam layanan, telepon atau email, serta kode QR opsional untuk situs web atau grup siaran WhatsApp."
    )
    override val category = TemplateCategory.COMMUNITY
    override val defaultDurationSeconds = 25

    override val fields: List<TemplateField> = listOf(
        TemplateField.Text(
            key = "heading",
            label = LocalizedText("Title", "Judul"),
            defaultValue = "Imam & Committee Contact",
            maxLength = 60,
            required = true
        ),
        TemplateField.Text(
            key = "subtitle",
            label = LocalizedText("Subtitle", "Subjudul"),
            defaultValue = "Reach out during office hours or scan the code for updates.",
            maxLength = 120,
            multiline = true
        ),
        TemplateField.RowList(
            key = "contacts",
            label = LocalizedText("Contacts & Office Hours", "Kontak & Jam Layanan"),
            minRows = 1,
            maxRows = 6,
            columns = listOf(
                TemplateRowColumn(
                    key = "role",
                    label = LocalizedText("Role", "Peran"),
                    kind = TemplateColumnKind.TEXT,
                    placeholder = LocalizedText("e.g. Imam", "mis. Imam"),
                    maxLength = 40,
                    weight = 0.9f
                ),
                TemplateRowColumn(
                    key = "name",
                    label = LocalizedText("Name", "Nama"),
                    kind = TemplateColumnKind.TEXT,
                    placeholder = LocalizedText("e.g. Ust. Tariq Sample", "mis. Ust. Tariq Contoh"),
                    maxLength = 50,
                    weight = 1.1f
                ),
                TemplateRowColumn(
                    key = "contact",
                    label = LocalizedText("Phone / Email", "Telepon / Email"),
                    kind = TemplateColumnKind.TEXT,
                    placeholder = LocalizedText("e.g. office@example.org", "mis. kantor@example.org"),
                    maxLength = 60,
                    weight = 1.2f
                ),
                TemplateRowColumn(
                    key = "officeHours",
                    label = LocalizedText("Office Hours", "Jam Layanan"),
                    kind = TemplateColumnKind.TEXT,
                    placeholder = LocalizedText("e.g. Mon–Fri, 9 AM–2 PM", "mis. Sen–Jum, 09.00–14.00"),
                    maxLength = 50,
                    weight = 1.1f
                )
            ),
            defaultRows = listOf(
                mapOf(
                    "role" to "Imam",
                    "name" to "Ust. Tariq Sample",
                    "contact" to "imam@example.org",
                    "officeHours" to "After Fajr & Maghrib"
                ),
                mapOf(
                    "role" to "Mosque Office",
                    "name" to "Administration Desk",
                    "contact" to "(00) 0000 0000",
                    "officeHours" to "Mon–Fri, 9:00 AM–2:00 PM"
                ),
                mapOf(
                    "role" to "Committee",
                    "name" to "Sr. Nadia Sample",
                    "contact" to "office@example.org",
                    "officeHours" to "By appointment"
                )
            )
        ),
        TemplateField.QrCode(
            key = "qrPayload",
            label = LocalizedText("QR code link (optional)", "Tautan kode QR (opsional)"),
            placeholder = LocalizedText("https://example.org/whatsapp", "https://example.org/whatsapp"),
            defaultValue = "https://example.org/updates"
        ),
        TemplateField.Text(
            key = "qrCaption",
            label = LocalizedText("QR code label", "Label kode QR"),
            placeholder = LocalizedText("e.g. WhatsApp Broadcast", "mis. Siaran WhatsApp"),
            defaultValue = "WhatsApp Broadcast",
            maxLength = 40
        ),
        TemplateField.Text(
            key = "qrHint",
            label = LocalizedText("QR helper text (optional)", "Keterangan kode QR (opsional)"),
            placeholder = LocalizedText("e.g. Scan for announcements", "mis. Pindai untuk pengumuman"),
            defaultValue = "Scan for announcements & updates",
            maxLength = 80
        ),
        TemplateField.Toggle(
            key = "showMosqueFooter",
            label = LocalizedText("Show mosque name at the bottom", "Tampilkan nama masjid di bawah"),
            defaultValue = true
        ),
        TemplateField.Text(
            key = "footerNote",
            label = LocalizedText("Footer note (optional)", "Catatan kaki (opsional)"),
            placeholder = LocalizedText("e.g. In urgent matters, see the Imam after prayer", "mis. Urusan mendesak: temui Imam seusai salat"),
            defaultValue = "",
            maxLength = 100
        )
    )

    @Composable
    override fun Render(
        data: TemplateSlideData,
        context: TemplateRenderContext,
        modifier: Modifier
    ) {
        val colorScheme = MaterialTheme.colorScheme
        val isDark = LocalIsDarkTheme.current
        val rows = data.rows("contacts").take(6)
        val compact = rows.size >= 5
        val qrPayload = data.text("qrPayload").trim()
        val hasQr = qrPayload.isNotBlank()
        val qrCaption = data.text("qrCaption").trim()
        val qrHint = data.text("qrHint").trim()
        val footerNote = data.text("footerNote").trim()
        val showFooter = data.boolean("showMosqueFooter", true)

        val cardSurface = colorScheme.surface.copy(alpha = if (isDark) 0.72f else 0.94f)
        val cardBorder = colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.16f)
        val qrCardBorder = colorScheme.secondary.copy(alpha = if (isDark) 0.45f else 0.35f)
        val mutedText = colorScheme.onSurface.copy(alpha = 0.78f)

        TemplateScaffold(
            modifier = modifier,
            showGeometricPattern = false,
            topAccentBar = false
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TemplateHeaderBlock(
                    heading = data.text("heading"),
                    subtitle = data.text("subtitle"),
                    showDivider = false,
                    compact = compact || rows.size >= 4
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = if (compact) 8.dp else 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(if (hasQr) 1.55f else 1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(
                            if (compact) 6.dp else 10.dp,
                            Alignment.CenterVertically
                        )
                    ) {
                        rows.forEach { row ->
                            ContactRowCard(
                                role = row["role"].orEmpty().trim(),
                                name = row["name"].orEmpty().trim(),
                                contact = row["contact"].orEmpty().trim(),
                                officeHours = row["officeHours"].orEmpty().trim(),
                                compact = compact,
                                cardSurface = cardSurface,
                                cardBorder = cardBorder,
                                mutedText = mutedText
                            )
                        }
                    }

                    if (hasQr) {
                        val qrCardShape = RoundedCornerShape(16.dp)
                        Column(
                            modifier = Modifier
                                .weight(0.68f)
                                .clip(qrCardShape)
                                .background(cardSurface, qrCardShape)
                                .border(1.dp, qrCardBorder, qrCardShape)
                                .padding(
                                    horizontal = if (compact) 14.dp else 18.dp,
                                    vertical = if (compact) 14.dp else 20.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(
                                if (compact) 8.dp else 10.dp,
                                Alignment.CenterVertically
                            )
                        ) {
                            TemplateQrCode(
                                payload = qrPayload,
                                size = if (compact) 156.dp else 180.dp
                            )
                            if (qrCaption.isNotBlank()) {
                                Text(
                                    text = qrCaption,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    style = TvTypography.BodyLabel.copy(
                                        fontSize = if (compact) 17.sp else 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colorScheme.secondary
                                    )
                                )
                            }
                            if (qrHint.isNotBlank()) {
                                Text(
                                    text = qrHint,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    style = TvTypography.BodyLabel.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = mutedText
                                    )
                                )
                            }
                        }
                    }
                }

                if (showFooter) {
                    TemplateMosqueFooter(
                        context = context,
                        extraNote = footerNote,
                        modifier = Modifier.padding(top = if (compact) 10.dp else 18.dp)
                    )
                } else if (footerNote.isNotBlank()) {
                    Text(
                        text = footerNote,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (compact) 8.dp else 14.dp),
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 16.sp,
                            color = colorScheme.onBackground.copy(alpha = 0.78f)
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactRowCard(
    role: String,
    name: String,
    contact: String,
    officeHours: String,
    compact: Boolean,
    cardSurface: androidx.compose.ui.graphics.Color,
    cardBorder: androidx.compose.ui.graphics.Color,
    mutedText: androidx.compose.ui.graphics.Color
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (compact) 10.dp else 14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardSurface, shape)
            .border(1.dp, cardBorder, shape)
            .padding(
                horizontal = if (compact) 14.dp else 18.dp,
                vertical = if (compact) 6.dp else 12.dp
            ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1.1f),
            verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp)
        ) {
            if (role.isNotBlank()) {
                Text(
                    text = role,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TvTypography.BodyLabel.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.primary
                    )
                )
            }
            if (name.isNotBlank()) {
                Text(
                    text = name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TvTypography.BodyLabel.copy(
                        fontSize = if (compact) 19.sp else 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 3.dp)
        ) {
            if (contact.isNotBlank()) {
                Text(
                    text = contact,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    style = TvTypography.BodyLabel.copy(
                        fontSize = if (compact) 16.sp else 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface
                    )
                )
            }
            if (officeHours.isNotBlank()) {
                Text(
                    text = officeHours,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    style = TvTypography.BodyLabel.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Normal,
                        color = mutedText
                    )
                )
            }
        }
    }
}
