// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import com.salatsign.tv.ui.templates.kit.TemplateMosqueFooter
import com.salatsign.tv.ui.templates.kit.TemplateQrCode
import com.salatsign.tv.ui.templates.kit.TemplateScaffold
import com.salatsign.tv.ui.theme.TvTypography

/** Donation appeal with bank transfer details on the left and an optional large QR code on the right. */
object DonationQrTemplate : SlideTemplate {
    override val id = "donation_qr"
    override val name = LocalizedText("Donation / QR Appeal", "Ajakan Donasi / QR")
    override val description = LocalizedText(
        "Title, subtitle and bank details on the left with an optional large scannable QR code on the right.",
        "Judul, subjudul, dan detail bank di kiri dengan kode QR besar opsional di kanan."
    )
    override val category = TemplateCategory.DONATION
    override val defaultDurationSeconds = 20

    override val fields: List<TemplateField> = listOf(
        TemplateField.Text(
            key = "heading",
            label = LocalizedText("Title", "Judul"),
            defaultValue = "Support Your Mosque",
            maxLength = 60,
            required = true
        ),
        TemplateField.Text(
            key = "subtitle",
            label = LocalizedText("Subtitle", "Subjudul"),
            defaultValue = "Your generous contribution helps maintain our mosque",
            maxLength = 160,
            multiline = true
        ),
        TemplateField.Text(
            key = "subtitle2",
            label = LocalizedText("Subtitle 2 (optional)", "Subjudul 2 (opsional)"),
            placeholder = LocalizedText("Optional second line of subtitle", "Baris kedua subjudul (opsional)"),
            defaultValue = "and support our ongoing community programs.",
            maxLength = 160,
            multiline = true
        ),
        TemplateField.Text(
            key = "bankName",
            label = LocalizedText("Bank name (optional)", "Nama bank (opsional)"),
            placeholder = LocalizedText("e.g. Community Bank", "cth. Bank Komunitas"),
            defaultValue = "Community Bank",
            maxLength = 60
        ),
        TemplateField.Text(
            key = "accountName",
            label = LocalizedText("Account name", "Nama rekening"),
            placeholder = LocalizedText("e.g. Sample Mosque Foundation", "cth. Yayasan Masjid Contoh"),
            defaultValue = "Sample Mosque Foundation",
            maxLength = 80
        ),
        TemplateField.Text(
            key = "accountBsb",
            label = LocalizedText("Account BSB (optional)", "BSB rekening (opsional)"),
            placeholder = LocalizedText("e.g. 000-000", "cth. 000-000"),
            defaultValue = "000-000",
            maxLength = 20
        ),
        TemplateField.Text(
            key = "accountNumber",
            label = LocalizedText("Account number", "Nomor rekening"),
            placeholder = LocalizedText("e.g. 1234 5678", "cth. 1234 5678"),
            defaultValue = "1234 5678",
            maxLength = 40
        ),
        TemplateField.Text(
            key = "payId",
            label = LocalizedText("PayID (optional)", "PayID (opsional)"),
            placeholder = LocalizedText("e.g. donate@example.org", "cth. donate@example.org"),
            defaultValue = "donate@example.org",
            maxLength = 80
        ),
        TemplateField.Text(
            key = "reference",
            label = LocalizedText("Reference (optional)", "Referensi (opsional)"),
            placeholder = LocalizedText("e.g. Mosque Donation", "cth. Donasi Masjid"),
            defaultValue = "Mosque Donation",
            maxLength = 60
        ),
        TemplateField.Text(
            key = "closingNote",
            label = LocalizedText("Closing note (optional)", "Catatan penutup (opsional)"),
            placeholder = LocalizedText("e.g. JazakAllahu Khayran for your generosity.", "cth. JazakAllahu Khayran atas kemurahan hati Anda."),
            defaultValue = "JazakAllahu Khayran for your generosity.",
            maxLength = 90
        ),
        TemplateField.QrCode(
            key = "qrPayload",
            label = LocalizedText("QR code link or text (optional)", "Tautan atau teks kode QR (opsional)"),
            defaultValue = "https://example.org/donate"
        ),
        TemplateField.Text(
            key = "qrCaption",
            label = LocalizedText("QR code label (optional)", "Label kode QR (opsional)"),
            placeholder = LocalizedText("e.g. Scan here", "cth. Pindai di sini"),
            defaultValue = "Scan here",
            maxLength = 40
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
        val language = context.appLanguage
        val heading = data.text("heading")
        val subtitle = data.text("subtitle").trim()
        val subtitle2 = data.text("subtitle2").trim()
        val closingNote = data.text("closingNote").trim()
        val qrPayload = data.text("qrPayload").trim()
        val hasQr = qrPayload.isNotBlank()
        val qrCaption = data.text("qrCaption").trim()
        val showFooter = data.boolean("showMosqueFooter", true)

        val bankDetails = listOf(
            LocalizedText("Bank Name", "Nama Bank").resolve(language) to data.text("bankName").trim(),
            LocalizedText("Account Name", "Nama Rekening").resolve(language) to data.text("accountName").trim(),
            LocalizedText("BSB", "BSB").resolve(language) to data.text("accountBsb").trim(),
            LocalizedText("Account No.", "No. Rekening").resolve(language) to data.text("accountNumber").trim(),
            LocalizedText("PayID", "PayID").resolve(language) to data.text("payId").trim(),
            LocalizedText("Reference", "Referensi").resolve(language) to data.text("reference").trim()
        ).filter { it.second.isNotBlank() }

        val compact = bankDetails.size >= 5
        val dense = bankDetails.size >= 6

        TemplateScaffold(modifier = modifier) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(40.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(
                                top = if (dense) 8.dp else 12.dp,
                                bottom = if (dense) 4.dp else 12.dp
                            ),
                        horizontalAlignment = if (hasQr) Alignment.Start else Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top
                    ) {
                        Text(
                            text = heading,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = if (hasQr) TextAlign.Start else TextAlign.Center,
                            style = TvTypography.HeaderTitle.copy(
                                fontSize = 42.sp,
                                lineHeight = 48.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.primary
                            )
                        )
                        if (subtitle.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = subtitle,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = if (hasQr) TextAlign.Start else TextAlign.Center,
                                style = TvTypography.BodyLabel.copy(
                                    fontSize = 20.sp,
                                    lineHeight = 27.sp,
                                    color = colorScheme.onBackground.copy(alpha = 0.85f)
                                )
                            )
                        }
                        if (subtitle2.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = subtitle2,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = if (hasQr) TextAlign.Start else TextAlign.Center,
                                style = TvTypography.BodyLabel.copy(
                                    fontSize = 20.sp,
                                    lineHeight = 27.sp,
                                    color = colorScheme.onBackground.copy(alpha = 0.85f)
                                )
                            )
                        }
                        if (bankDetails.isNotEmpty()) {
                            Spacer(
                                modifier = Modifier.height(
                                    when {
                                        dense -> 34.dp
                                        compact -> 40.dp
                                        else -> 48.dp
                                    }
                                )
                            )
                            Column(
                                modifier = if (hasQr) Modifier.fillMaxWidth() else Modifier.width(IntrinsicSize.Max),
                                verticalArrangement = Arrangement.spacedBy(
                                    when {
                                        dense -> 10.dp
                                        compact -> 12.dp
                                        else -> 14.dp
                                    }
                                )
                            ) {
                                bankDetails.forEach { (label, value) ->
                                    Row(
                                        modifier = if (hasQr) Modifier.fillMaxWidth() else Modifier,
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(160.dp),
                                            style = TvTypography.BodyLabel.copy(
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colorScheme.primary
                                            )
                                        )
                                        Text(
                                            text = value,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = if (hasQr) Modifier.weight(1f) else Modifier.widthIn(max = 560.dp),
                                            style = TvTypography.BodyLabel.copy(
                                                fontSize = 21.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colorScheme.onBackground
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        if (closingNote.isNotBlank()) {
                            Spacer(modifier = Modifier.height(if (dense) 36.dp else 38.dp))
                            Text(
                                text = closingNote,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = if (hasQr) TextAlign.Start else TextAlign.Center,
                                style = TvTypography.BodyLabel.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onBackground.copy(alpha = 0.85f)
                                )
                            )
                        }
                    }

                    if (hasQr) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                        ) {
                            TemplateQrCode(payload = qrPayload, size = 284.dp)
                            if (qrCaption.isNotBlank()) {
                                Text(
                                    text = qrCaption,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    style = TvTypography.BodyLabel.copy(
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.secondary
                                    )
                                )
                            }
                        }
                    }
                }

                if (showFooter) {
                    TemplateMosqueFooter(
                        context = context,
                        modifier = Modifier.padding(top = 18.dp)
                    )
                }
            }
        }
    }
}
