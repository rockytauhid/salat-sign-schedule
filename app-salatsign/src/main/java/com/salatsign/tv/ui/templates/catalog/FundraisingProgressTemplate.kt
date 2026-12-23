// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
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
import com.salatsign.tv.ui.templates.kit.TemplateHeaderBlock
import com.salatsign.tv.ui.templates.kit.TemplateMosqueFooter
import com.salatsign.tv.ui.templates.kit.TemplatePillBadge
import com.salatsign.tv.ui.templates.kit.TemplateQrCode
import com.salatsign.tv.ui.templates.kit.TemplateScaffold
import com.salatsign.tv.ui.theme.LocalIsDarkTheme
import com.salatsign.tv.ui.theme.TvTypography
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToLong

/** Construction or fundraising campaign progress card with auto-calculated bar and optional QR. */
object FundraisingProgressTemplate : SlideTemplate {
    override val id = "fundraising_progress"
    override val name = LocalizedText("Fundraising Progress", "Progres Penggalangan Dana")
    override val description = LocalizedText(
        "Target amount, raised amount, progress bar, status pill, short project update and optional QR code.",
        "Target dana, dana terkumpul, bilah progres, label status, pembaruan proyek singkat, dan kode QR opsional."
    )
    override val category = TemplateCategory.DONATION
    override val defaultDurationSeconds = 20

    private const val STATUS_NONE = "none"
    private const val STATUS_ACTIVE = "active"
    private const val STATUS_URGENT = "urgent"
    private const val STATUS_GOAL_REACHED = "goal_reached"

    private val statusOptions = listOf(
        TemplateChoiceOption(STATUS_NONE, LocalizedText("None", "Tidak ada")),
        TemplateChoiceOption(STATUS_ACTIVE, LocalizedText("Active", "Aktif")),
        TemplateChoiceOption(STATUS_URGENT, LocalizedText("Urgent", "Mendesak")),
        TemplateChoiceOption(STATUS_GOAL_REACHED, LocalizedText("Goal Reached", "Target Tercapai"))
    )

    override val fields: List<TemplateField> = listOf(
        TemplateField.Text(
            key = "heading",
            label = LocalizedText("Title", "Judul"),
            placeholder = LocalizedText("Mosque Expansion & Renovation", "Renovasi & Perluasan Masjid"),
            defaultValue = "Mosque Expansion & Renovation",
            maxLength = 60,
            required = true
        ),
        TemplateField.Text(
            key = "subtitle",
            label = LocalizedText("Subtitle", "Subjudul"),
            placeholder = LocalizedText(
                "Help us complete the next phase of our community prayer hall.",
                "Bantu kami menyelesaikan tahap berikutnya pembangunan ruang salat."
            ),
            defaultValue = "Help us complete the next phase of our community prayer hall.",
            maxLength = 120
        ),
        TemplateField.Choice(
            key = "status",
            label = LocalizedText("Status badge", "Label status"),
            options = statusOptions,
            defaultValue = STATUS_ACTIVE
        ),
        TemplateField.Text(
            key = "currencySymbol",
            label = LocalizedText("Currency symbol", "Simbol mata uang"),
            placeholder = LocalizedText("$", "Rp"),
            defaultValue = "$",
            maxLength = 6
        ),
        TemplateField.Text(
            key = "raisedAmount",
            label = LocalizedText("Amount raised", "Dana terkumpul"),
            placeholder = LocalizedText("165000", "165000"),
            defaultValue = "165000",
            maxLength = 20,
            required = true
        ),
        TemplateField.Text(
            key = "targetAmount",
            label = LocalizedText("Target amount", "Target dana"),
            placeholder = LocalizedText("250000", "250000"),
            defaultValue = "250000",
            maxLength = 20,
            required = true
        ),
        TemplateField.Toggle(
            key = "showRemaining",
            label = LocalizedText("Show remaining amount", "Tampilkan sisa target"),
            defaultValue = true
        ),
        TemplateField.Text(
            key = "projectUpdate",
            label = LocalizedText("Project update", "Pembaruan proyek"),
            placeholder = LocalizedText(
                "Short milestone or construction update...",
                "Pembaruan singkat progres pembangunan..."
            ),
            defaultValue = "Phase 2 roofing and electrical works are underway.",
            maxLength = 220,
            multiline = true
        ),
        TemplateField.Text(
            key = "projectUpdate2",
            label = LocalizedText("Project update 2 (optional)", "Pembaruan proyek 2 (opsional)"),
            placeholder = LocalizedText(
                "Optional second line of update...",
                "Baris kedua pembaruan (opsional)..."
            ),
            defaultValue = "Thank you for helping us keep the project on schedule.",
            maxLength = 220,
            multiline = true
        ),
        TemplateField.QrCode(
            key = "qrPayload",
            label = LocalizedText("QR code link or text (optional)", "Tautan atau teks kode QR (opsional)"),
            placeholder = LocalizedText("https://example.org/donate", "https://example.org/donate"),
            defaultValue = ""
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
        val isDark = LocalIsDarkTheme.current
        val lang = context.appLanguage

        val currency = data.text("currencySymbol", "$").trim()
        val raised = parseAmount(data.text("raisedAmount"))
        val target = parseAmount(data.text("targetAmount"))
        val fraction = if (target > 0.0) (raised / target).coerceIn(0.0, 1.0).toFloat() else 0f
        val percent = if (target > 0.0) ((raised / target) * 100.0).coerceIn(0.0, 100.0).toInt() else 0
        val goalReached = target > 0.0 && raised >= target
        val remaining = (target - raised).coerceAtLeast(0.0)

        val statusKey = data.text("status", STATUS_ACTIVE)
        val statusLabel = when (statusKey) {
            STATUS_ACTIVE -> LocalizedText("Active", "Aktif").resolve(lang)
            STATUS_URGENT -> LocalizedText("Urgent", "Mendesak").resolve(lang)
            STATUS_GOAL_REACHED -> LocalizedText("Goal Reached", "Target Tercapai").resolve(lang)
            else -> ""
        }
        val statusContainer = when (statusKey) {
            STATUS_URGENT -> colorScheme.error
            STATUS_GOAL_REACHED -> colorScheme.primary
            else -> colorScheme.secondary
        }
        val statusContent = when (statusKey) {
            STATUS_URGENT -> colorScheme.onError
            STATUS_GOAL_REACHED -> colorScheme.onPrimary
            else -> colorScheme.onSecondary
        }

        val showRemaining = data.boolean("showRemaining", true) && target > 0.0
        val projectUpdate = data.text("projectUpdate").trim()
        val projectUpdate2 = data.text("projectUpdate2").trim()
        val hasProjectUpdate = projectUpdate.isNotBlank() || projectUpdate2.isNotBlank()
        val qrPayload = data.text("qrPayload").trim()
        val hasQr = qrPayload.isNotBlank()
        val showBottomSection = hasProjectUpdate || hasQr

        val raisedLabel = LocalizedText("Raised", "Terkumpul").resolve(lang)
        val targetLabel = LocalizedText("Target", "Target").resolve(lang)
        val remainingText = if (goalReached) {
            LocalizedText("Goal reached! JazakAllahu Khayran.", "Target tercapai! JazakAllahu Khayran.").resolve(lang)
        } else {
            val formattedRemaining = formatAmount(currency, remaining)
            if (lang == AppLanguage.ID) "Sisa $formattedRemaining lagi" else "$formattedRemaining to go"
        }

        val cardShape = RoundedCornerShape(20.dp)
        val borderColor = colorScheme.primary.copy(alpha = if (isDark) 0.28f else 0.20f)
        val trackColor = colorScheme.onSurface.copy(alpha = if (isDark) 0.14f else 0.12f)
        val fillColor = colorScheme.primary
        val percentColor = if (goalReached) colorScheme.primary else colorScheme.secondary
        val dividerColor = colorScheme.onSurface.copy(alpha = if (isDark) 0.12f else 0.10f)

        TemplateScaffold(modifier = modifier) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TemplateHeaderBlock(
                    heading = data.text("heading"),
                    subtitle = data.text("subtitle"),
                    compact = hasQr
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .clip(cardShape)
                            .background(colorScheme.surface)
                            .border(BorderStroke(1.5.dp, borderColor), cardShape)
                            .padding(
                                horizontal = if (hasQr) 26.dp else 32.dp,
                                vertical = if (hasQr) 20.dp else 26.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(if (hasQr) 14.dp else 18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = raisedLabel.uppercase(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TvTypography.BodyLabel.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.5.sp,
                                        color = colorScheme.onSurface.copy(alpha = 0.72f)
                                    )
                                )
                                Text(
                                    text = formatAmount(currency, raised),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TvTypography.HeaderTitle.copy(
                                        fontSize = if (hasQr) 36.sp else 44.sp,
                                        lineHeight = if (hasQr) 40.sp else 48.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colorScheme.primary
                                    )
                                )
                                if (target > 0.0) {
                                    Text(
                                        text = "$targetLabel: ${formatAmount(currency, target)}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TvTypography.BodyLabel.copy(
                                            fontSize = if (hasQr) 18.sp else 20.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = colorScheme.onSurface.copy(alpha = 0.78f)
                                        )
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (statusLabel.isNotBlank()) {
                                    TemplatePillBadge(
                                        text = statusLabel,
                                        containerColor = statusContainer,
                                        contentColor = statusContent
                                    )
                                }
                                Text(
                                    text = "$percent%",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TvTypography.HeaderTitle.copy(
                                        fontSize = if (hasQr) 36.sp else 44.sp,
                                        lineHeight = if (hasQr) 40.sp else 48.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = percentColor
                                    )
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (hasQr) 20.dp else 26.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(trackColor)
                            ) {
                                if (fraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(fillColor)
                                    )
                                }
                            }

                            if (showRemaining) {
                                Text(
                                    text = remainingText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TvTypography.BodyLabel.copy(
                                        fontSize = if (hasQr) 18.sp else 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (goalReached) colorScheme.primary else colorScheme.onSurface.copy(alpha = 0.85f)
                                    )
                                )
                            }
                        }

                        if (showBottomSection) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(dividerColor)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (hasProjectUpdate) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(if (hasQr) 6.dp else 8.dp)
                                    ) {
                                        if (projectUpdate.isNotBlank()) {
                                            Text(
                                                text = projectUpdate,
                                                maxLines = if (hasQr) 2 else 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = TvTypography.BodyLabel.copy(
                                                    fontSize = if (hasQr) 18.sp else 21.sp,
                                                    lineHeight = if (hasQr) 25.sp else 28.sp,
                                                    color = colorScheme.onSurface.copy(alpha = 0.9f)
                                                )
                                            )
                                        }
                                        if (projectUpdate2.isNotBlank()) {
                                            Text(
                                                text = projectUpdate2,
                                                maxLines = if (hasQr) 2 else 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = TvTypography.BodyLabel.copy(
                                                    fontSize = if (hasQr) 18.sp else 21.sp,
                                                    lineHeight = if (hasQr) 25.sp else 28.sp,
                                                    color = colorScheme.onSurface.copy(alpha = 0.9f)
                                                )
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }

                                if (hasQr) {
                                    TemplateQrCode(payload = qrPayload, size = 104.dp)
                                }
                            }
                        }
                    }
                }

                if (data.boolean("showMosqueFooter", true)) {
                    TemplateMosqueFooter(
                        context = context,
                        modifier = Modifier.padding(top = if (hasQr) 10.dp else 18.dp)
                    )
                }
            }
        }
    }

    private fun parseAmount(raw: String): Double {
        val cleaned = raw.replace(Regex("[^0-9.]"), "")
        if (cleaned.isBlank()) return 0.0
        val parts = cleaned.split('.')
        val normalized = if (parts.size <= 2) cleaned else "${parts[0]}.${parts.drop(1).joinToString("")}"
        return normalized.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    }

    private fun formatAmount(currency: String, amount: Double): String {
        val isWhole = floor(amount) == amount
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = if (isWhole) 0 else 2
            maximumFractionDigits = if (isWhole) 0 else 2
        }
        val formatted = if (isWhole) formatter.format(amount.roundToLong()) else formatter.format(amount)
        return if (currency.isBlank()) formatted else "$currency$formatted"
    }
}
