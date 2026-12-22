// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.LocalizedText
import com.salatsign.tv.data.model.TemplateCategory
import com.salatsign.tv.data.model.TemplateChoiceOption
import com.salatsign.tv.data.model.TemplateField
import com.salatsign.tv.data.model.TemplateSlideData
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.ui.templates.contract.TemplateRenderContext
import com.salatsign.tv.ui.templates.kit.TemplateMosqueFooter
import com.salatsign.tv.ui.templates.kit.TemplatePillBadge
import com.salatsign.tv.ui.templates.kit.TemplateQrCode
import com.salatsign.tv.ui.templates.kit.TemplateScaffold
import com.salatsign.tv.ui.theme.LocalIsDarkTheme
import com.salatsign.tv.ui.theme.TvTypography

/** One-off special event poster with a featured date badge, details card, and optional RSVP QR code. */
object SpecialEventTemplate : SlideTemplate {
    override val id = "special_event"
    override val name = LocalizedText("Special Event Poster", "Poster Acara Khusus")
    override val description = LocalizedText(
        "One-off event spotlight with a date badge, speaker, time, location, highlights, and optional RSVP QR code.",
        "Sorotan acara khusus dengan lencana tanggal, pembicara, waktu, lokasi, ringkasan, dan kode QR RSVP opsional."
    )
    override val category = TemplateCategory.EVENT
    override val defaultDurationSeconds = 20

    private val badgeOptions = listOf(
        TemplateChoiceOption("none", LocalizedText("None", "Tidak ada")),
        TemplateChoiceOption("all_welcome", LocalizedText("All Welcome", "Terbuka untuk Umum")),
        TemplateChoiceOption("registration_required", LocalizedText("Registration Required", "Wajib Mendaftar")),
        TemplateChoiceOption("free_entry", LocalizedText("Free Entry", "Gratis")),
        TemplateChoiceOption("families_welcome", LocalizedText("Families Welcome", "Ramah Keluarga")),
        TemplateChoiceOption("sisters_only", LocalizedText("Sisters Only", "Khusus Muslimah")),
        TemplateChoiceOption("brothers_only", LocalizedText("Brothers Only", "Khusus Ikhwan"))
    )

    override val fields: List<TemplateField> = listOf(
        TemplateField.Text(
            key = "heading",
            label = LocalizedText("Title", "Judul"),
            defaultValue = "Annual Community Seminar",
            maxLength = 60,
            required = true
        ),
        TemplateField.Text(
            key = "subtitle",
            label = LocalizedText("Subtitle", "Subjudul"),
            defaultValue = "Building Stronger Families & Resilient Neighbourhoods",
            maxLength = 120,
            multiline = true
        ),
        TemplateField.Text(
            key = "dateDay",
            label = LocalizedText("Date number", "Angka tanggal"),
            placeholder = LocalizedText("e.g. 15", "mis. 15"),
            defaultValue = "15",
            maxLength = 10,
            required = true
        ),
        TemplateField.Text(
            key = "dateMonth",
            label = LocalizedText("Month & year", "Bulan & tahun"),
            placeholder = LocalizedText("e.g. NOV 2026", "mis. NOV 2026"),
            defaultValue = "NOV 2026",
            maxLength = 16,
            required = true
        ),
        TemplateField.Text(
            key = "dayOfWeek",
            label = LocalizedText("Day of week (optional)", "Hari (opsional)"),
            placeholder = LocalizedText("e.g. Saturday", "mis. Sabtu"),
            defaultValue = "Saturday",
            maxLength = 20
        ),
        TemplateField.Choice(
            key = "badge",
            label = LocalizedText("Audience / status badge", "Lencana peserta / status"),
            options = badgeOptions,
            defaultValue = "all_welcome"
        ),
        TemplateField.Text(
            key = "speaker",
            label = LocalizedText("Speaker / host", "Pembicara / pemandu"),
            placeholder = LocalizedText("e.g. Ust. Tariq Sample", "mis. Ust. Tariq Contoh"),
            defaultValue = "Ust. Tariq Sample",
            maxLength = 80
        ),
        TemplateField.Text(
            key = "time",
            label = LocalizedText("Time", "Waktu"),
            placeholder = LocalizedText("e.g. After Maghrib – 8:30 PM", "mis. Ba'da Maghrib – 20.30"),
            defaultValue = "After Maghrib – 8:30 PM",
            maxLength = 60
        ),
        TemplateField.Text(
            key = "location",
            label = LocalizedText("Location / room", "Lokasi / ruangan"),
            placeholder = LocalizedText("e.g. Main Prayer Hall", "mis. Ruang Salat Utama"),
            defaultValue = "Main Prayer Hall",
            maxLength = 80
        ),
        TemplateField.Text(
            key = "rsvpNote",
            label = LocalizedText("RSVP / contact line (optional)", "Info RSVP / kontak (opsional)"),
            placeholder = LocalizedText("e.g. RSVP at https://example.org/event", "mis. RSVP di https://example.org/event"),
            defaultValue = "RSVP at https://example.org/event",
            maxLength = 80
        ),
        TemplateField.Text(
            key = "description",
            label = LocalizedText("Event highlights (optional)", "Ringkasan acara (opsional)"),
            placeholder = LocalizedText("Short overview, Q&A, refreshments, etc.", "Ringkasan singkat, tanya jawab, jamuan, dll."),
            defaultValue = "Join us for an inspiring evening talk, open Q&A session, and light refreshments with the local community.",
            maxLength = 220,
            multiline = true
        ),
        TemplateField.QrCode(
            key = "qrPayload",
            label = LocalizedText("RSVP / info QR code (optional)", "Kode QR RSVP / info (opsional)"),
            placeholder = LocalizedText("https://example.org/event", "https://example.org/event"),
            defaultValue = "https://example.org/event"
        ),
        TemplateField.Text(
            key = "qrCaption",
            label = LocalizedText("QR code label", "Label kode QR"),
            placeholder = LocalizedText("e.g. Scan to RSVP", "mis. Pindai untuk RSVP"),
            defaultValue = "Scan to RSVP",
            maxLength = 32
        ),
        TemplateField.Toggle(
            key = "showMosqueFooter",
            label = LocalizedText("Show mosque name at the bottom", "Tampilkan nama masjid di bawah"),
            defaultValue = true
        ),
        TemplateField.Text(
            key = "footerNote",
            label = LocalizedText("Footer note (optional)", "Catatan kaki (opsional)"),
            placeholder = LocalizedText("e.g. Parking available behind the hall", "mis. Parkir tersedia di belakang aula"),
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
        val lang = context.appLanguage

        val heading = data.text("heading").trim()
        val subtitle = data.text("subtitle").trim()
        val dateDay = data.text("dateDay").trim()
        val dateMonth = data.text("dateMonth").trim()
        val dayOfWeek = data.text("dayOfWeek").trim()
        val badgeValue = data.text("badge", "none").trim()
        val badgeLabel = badgeOptions
            .firstOrNull { it.value == badgeValue && it.value != "none" }
            ?.label
            ?.resolve(lang)
            .orEmpty()
        val speaker = data.text("speaker").trim()
        val time = data.text("time").trim()
        val location = data.text("location").trim()
        val rsvpNote = data.text("rsvpNote").trim()
        val description = data.text("description").trim()
        val qrPayload = data.text("qrPayload").trim()
        val hasQr = qrPayload.isNotBlank()
        val qrCaption = data.text("qrCaption").trim()
        val showFooter = data.boolean("showMosqueFooter", true)
        val footerNote = data.text("footerNote").trim()

        val cardSurface = colorScheme.surface.copy(alpha = if (isDark) 0.72f else 0.94f)
        val cardBorder = colorScheme.primary.copy(alpha = if (isDark) 0.28f else 0.18f)
        val dateCardBorder = colorScheme.secondary.copy(alpha = if (isDark) 0.40f else 0.28f)
        val mutedText = colorScheme.onSurface.copy(alpha = 0.76f)

        val details = buildList {
            if (speaker.isNotBlank()) add(LocalizedText("Speaker", "Pembicara").resolve(lang) to speaker)
            if (time.isNotBlank()) add(LocalizedText("Time", "Waktu").resolve(lang) to time)
            if (location.isNotBlank()) add(LocalizedText("Location", "Lokasi").resolve(lang) to location)
            if (rsvpNote.isNotBlank()) add(LocalizedText("RSVP", "RSVP").resolve(lang) to rsvpNote)
        }

        TemplateScaffold(
            modifier = modifier,
            showGeometricPattern = false,
            topAccentBar = false
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.width(228.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
                    ) {
                        EventDateBadge(
                            monthLabel = dateMonth,
                            dayNumber = dateDay,
                            dayOfWeek = dayOfWeek,
                            cardSurface = cardSurface,
                            cardBorder = dateCardBorder,
                            mutedText = mutedText
                        )

                        if (hasQr) {
                            val qrShape = RoundedCornerShape(16.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(qrShape)
                                    .background(cardSurface, qrShape)
                                    .border(1.dp, cardBorder, qrShape)
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TemplateQrCode(
                                    payload = qrPayload,
                                    size = 136.dp
                                )
                                if (qrCaption.isNotBlank()) {
                                    Text(
                                        text = qrCaption,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        style = TvTypography.BodyLabel.copy(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurface
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                    ) {
                        if (badgeLabel.isNotBlank()) {
                            val isRestricted = badgeValue == "registration_required"
                            TemplatePillBadge(
                                text = badgeLabel.uppercase(),
                                containerColor = if (isRestricted) {
                                    colorScheme.secondary
                                } else {
                                    colorScheme.primary
                                },
                                contentColor = if (isRestricted) {
                                    colorScheme.onSecondary
                                } else {
                                    colorScheme.onPrimary
                                }
                            )
                        }

                        if (heading.isNotBlank()) {
                            Text(
                                text = heading,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = TvTypography.HeaderTitle.copy(
                                    fontSize = 38.sp,
                                    lineHeight = 44.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onBackground
                                )
                            )
                        }

                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = TvTypography.Subtitle.copy(
                                    fontSize = 20.sp,
                                    lineHeight = 26.sp,
                                    color = colorScheme.onBackground.copy(alpha = 0.82f)
                                )
                            )
                        }

                        if (details.isNotEmpty()) {
                            val detailsShape = RoundedCornerShape(16.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .clip(detailsShape)
                                    .background(cardSurface, detailsShape)
                                    .border(1.dp, cardBorder, detailsShape)
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                details.forEach { (label, value) ->
                                    EventDetailRow(
                                        label = label,
                                        value = value,
                                        labelColor = colorScheme.primary,
                                        valueColor = colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        if (description.isNotBlank()) {
                            Text(
                                text = description,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                                style = TvTypography.BodyLabel.copy(
                                    fontSize = 18.sp,
                                    lineHeight = 25.sp,
                                    color = colorScheme.onBackground.copy(alpha = 0.84f)
                                )
                            )
                        }
                    }
                }

                if (showFooter) {
                    TemplateMosqueFooter(
                        context = context,
                        extraNote = footerNote,
                        modifier = Modifier.padding(top = 18.dp)
                    )
                } else if (footerNote.isNotBlank()) {
                    Text(
                        text = footerNote,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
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
private fun EventDateBadge(
    monthLabel: String,
    dayNumber: String,
    dayOfWeek: String,
    cardSurface: Color,
    cardBorder: Color,
    mutedText: Color
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardSurface, shape)
            .border(1.dp, cardBorder, shape),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (monthLabel.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colorScheme.secondary)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = monthLabel.uppercase(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = TvTypography.BodyLabel.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = colorScheme.onSecondary
                    )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (dayNumber.isNotBlank()) {
                Text(
                    text = dayNumber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = TvTypography.HeaderTitle.copy(
                        fontSize = 54.sp,
                        lineHeight = 58.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                )
            }
            if (dayOfWeek.isNotBlank()) {
                Text(
                    text = dayOfWeek,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = TvTypography.BodyLabel.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = mutedText
                    )
                )
            }
        }
    }
}

@Composable
private fun EventDetailRow(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label.uppercase(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(116.dp),
            style = TvTypography.BodyLabel.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = labelColor
            )
        )
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            style = TvTypography.BodyLabel.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = valueColor
            )
        )
    }
}
