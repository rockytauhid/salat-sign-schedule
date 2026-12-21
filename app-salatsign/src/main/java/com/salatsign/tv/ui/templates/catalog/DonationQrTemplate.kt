// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import com.salatsign.tv.data.model.TemplateField
import com.salatsign.tv.data.model.TemplateSlideData
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.ui.templates.contract.TemplateRenderContext
import com.salatsign.tv.ui.templates.kit.TemplateHeaderBlock
import com.salatsign.tv.ui.templates.kit.TemplateMosqueFooter
import com.salatsign.tv.ui.templates.kit.TemplateQrCode
import com.salatsign.tv.ui.templates.kit.TemplateScaffold
import com.salatsign.tv.ui.theme.TvTypography

/** Donation or sign-up appeal with an offline QR code. */
object DonationQrTemplate : SlideTemplate {
    override val id = "donation_qr"
    override val name = LocalizedText("Donation / QR Appeal", "Ajakan Donasi / QR")
    override val description = LocalizedText(
        "Heading, short message and a scannable QR code for donations, registration or Wi-Fi.",
        "Judul, pesan singkat, dan kode QR untuk donasi, pendaftaran, atau Wi-Fi."
    )
    override val category = TemplateCategory.DONATION
    override val defaultDurationSeconds = 20

    override val fields: List<TemplateField> = listOf(
        TemplateField.Text(
            key = "eyebrow",
            label = LocalizedText("Small label above heading", "Label kecil di atas judul"),
            defaultValue = "Support Your Mosque",
            maxLength = 40
        ),
        TemplateField.Text(
            key = "heading",
            label = LocalizedText("Heading", "Judul"),
            defaultValue = "Mosque Upkeep & Community Appeal",
            maxLength = 60,
            required = true
        ),
        TemplateField.Text(
            key = "message",
            label = LocalizedText("Message", "Pesan"),
            defaultValue = "Scan the QR code below to contribute towards mosque maintenance and educational programs.",
            maxLength = 160,
            multiline = true
        ),
        TemplateField.QrCode(
            key = "qrPayload",
            label = LocalizedText("QR code link or text", "Tautan atau teks kode QR"),
            defaultValue = "https://example.org/donate"
        ),
        TemplateField.Text(
            key = "referenceNote",
            label = LocalizedText("Reference note (optional)", "Catatan referensi (opsional)"),
            placeholder = LocalizedText("Optional bank / PayID / reference note", "Catatan bank / referensi (opsional)"),
            maxLength = 90
        ),
        TemplateField.Text(
            key = "closingNote",
            label = LocalizedText("Closing note", "Catatan penutup"),
            defaultValue = "JazakAllahu Khayran for your generosity.",
            maxLength = 90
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
        val reference = data.text("referenceNote")
        val closing = data.text("closingNote")
        TemplateScaffold(modifier = modifier) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TemplateHeaderBlock(
                    heading = data.text("heading"),
                    eyebrow = data.text("eyebrow"),
                    subtitle = data.text("message"),
                    compact = true
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                ) {
                    TemplateQrCode(payload = data.text("qrPayload"), size = 190.dp)
                    if (reference.isNotBlank()) {
                        Text(
                            text = reference,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .background(colorScheme.surface.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            style = TvTypography.BodyLabel.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface)
                        )
                    }
                    if (closing.isNotBlank()) {
                        Text(
                            text = closing,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            style = TvTypography.BodyLabel.copy(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = colorScheme.onBackground)
                        )
                    }
                }
                if (data.boolean("showMosqueFooter", true)) {
                    TemplateMosqueFooter(context = context, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}
