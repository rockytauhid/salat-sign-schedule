// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.salatsign.tv.data.model.TemplateColumnKind
import com.salatsign.tv.data.model.TemplateField
import com.salatsign.tv.data.model.TemplateRowColumn
import com.salatsign.tv.data.model.TemplateSlideData
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.ui.templates.contract.TemplateRenderContext
import com.salatsign.tv.ui.templates.kit.TemplateHeaderBlock
import com.salatsign.tv.ui.templates.kit.TemplateMosqueFooter
import com.salatsign.tv.ui.templates.kit.TemplateScaffold
import com.salatsign.tv.ui.theme.LocalIsDarkTheme
import com.salatsign.tv.ui.theme.TvTypography

/** Recurring weekly programs table with day badges, audience tags, times, and break notices. */
object WeeklyGatheringsTemplate : SlideTemplate {
    override val id = "weekly_gatherings"
    override val name = LocalizedText("Weekly Gatherings", "Kajian & Program Mingguan")
    override val description = LocalizedText(
        "Recurring weekly programs with day badges, audience tags, prayer-linked times, and break notices.",
        "Jadwal program rutin mingguan dengan lencana hari, tag peserta, waktu terkait salat, dan info libur."
    )
    override val category = TemplateCategory.PROGRAMS
    override val defaultDurationSeconds = 25

    private const val BADGE_NONE = "none"
    private const val BADGE_LADIES = "ladies"
    private const val BADGE_YOUTH = "youth"
    private const val BADGE_MEN = "men"
    private const val BADGE_FAMILY = "family"

    private const val DAY_WEIGHT = 1.25f
    private const val PROGRAM_WEIGHT = 2.55f
    private const val TIME_WEIGHT = 1.75f

    private val badgeOptions = listOf(
        TemplateChoiceOption(BADGE_NONE, LocalizedText("None", "Tidak ada")),
        TemplateChoiceOption(BADGE_LADIES, LocalizedText("Ladies Only", "Khusus Muslimah")),
        TemplateChoiceOption(BADGE_YOUTH, LocalizedText("Youth", "Remaja")),
        TemplateChoiceOption(BADGE_MEN, LocalizedText("Men Only", "Khusus Ikhwan")),
        TemplateChoiceOption(BADGE_FAMILY, LocalizedText("Family", "Keluarga"))
    )

    override val fields: List<TemplateField> = listOf(
        TemplateField.Text(
            key = "heading",
            label = LocalizedText("Title", "Judul"),
            placeholder = LocalizedText("Weekly Gatherings", "Kajian & Program Mingguan"),
            defaultValue = "Weekly Gatherings",
            maxLength = 60,
            required = true
        ),
        TemplateField.Text(
            key = "subtitle",
            label = LocalizedText("Subtitle", "Subjudul"),
            placeholder = LocalizedText(
                "Regular opportunities to learn, worship and connect.",
                "Kesempatan rutin untuk belajar, beribadah, dan bersilaturahmi."
            ),
            defaultValue = "Regular opportunities to learn, worship and connect with your community.",
            maxLength = 120
        ),
        TemplateField.RowList(
            key = "programs",
            label = LocalizedText("Weekly programs", "Daftar program mingguan"),
            minRows = 1,
            maxRows = 8,
            columns = listOf(
                TemplateRowColumn(
                    key = "day",
                    label = LocalizedText("Day", "Hari"),
                    placeholder = LocalizedText("e.g. Wednesday", "cth. Rabu"),
                    maxLength = 24,
                    weight = 1.2f
                ),
                TemplateRowColumn(
                    key = "daySub",
                    label = LocalizedText("Day note", "Catatan hari"),
                    placeholder = LocalizedText("e.g. Of each month", "cth. Setiap bulan"),
                    maxLength = 28,
                    weight = 1.0f
                ),
                TemplateRowColumn(
                    key = "program",
                    label = LocalizedText("Program", "Program"),
                    placeholder = LocalizedText("Program title", "Nama program"),
                    maxLength = 64,
                    weight = 2.2f
                ),
                TemplateRowColumn(
                    key = "badge",
                    label = LocalizedText("Audience badge", "Tag peserta"),
                    kind = TemplateColumnKind.CHOICE,
                    defaultValue = BADGE_NONE,
                    options = badgeOptions,
                    weight = 1.0f
                ),
                TemplateRowColumn(
                    key = "time",
                    label = LocalizedText("Time / status", "Waktu / status"),
                    placeholder = LocalizedText("e.g. After Isha Salah", "cth. Ba'da Isya"),
                    maxLength = 48,
                    weight = 1.8f
                ),
                TemplateRowColumn(
                    key = "usualTime",
                    label = LocalizedText("Usual time (optional)", "Waktu biasanya (opsional)"),
                    placeholder = LocalizedText("e.g. Usually 11:00 AM - 1:00 PM", "cth. Biasanya 11.00 - 13.00"),
                    maxLength = 40,
                    weight = 1.2f
                ),
                TemplateRowColumn(
                    key = "onBreak",
                    label = LocalizedText("On break", "Libur"),
                    kind = TemplateColumnKind.TOGGLE,
                    defaultValue = "false",
                    weight = 0.6f
                )
            ),
            defaultRows = listOf(
                mapOf(
                    "day" to "Wednesday",
                    "daySub" to "",
                    "program" to "Entry Level Arabic Classes",
                    "badge" to BADGE_NONE,
                    "time" to "30 mins before Isha Salah",
                    "usualTime" to "",
                    "onBreak" to "false"
                ),
                mapOf(
                    "day" to "Wednesday",
                    "daySub" to "",
                    "program" to "Weekly Seerah Program",
                    "badge" to BADGE_NONE,
                    "time" to "After Isha Salah",
                    "usualTime" to "",
                    "onBreak" to "false"
                ),
                mapOf(
                    "day" to "Thursday",
                    "daySub" to "",
                    "program" to "Weekly Adult Qur'an Classes",
                    "badge" to BADGE_NONE,
                    "time" to "After Isha Salah",
                    "usualTime" to "",
                    "onBreak" to "false"
                ),
                mapOf(
                    "day" to "Every Friday",
                    "daySub" to "",
                    "program" to "Friday Youth Night",
                    "badge" to BADGE_YOUTH,
                    "time" to "After Isha Salah",
                    "usualTime" to "",
                    "onBreak" to "false"
                ),
                mapOf(
                    "day" to "First Saturday",
                    "daySub" to "Of each month",
                    "program" to "Community Youth Program",
                    "badge" to BADGE_NONE,
                    "time" to "After Maghrib Salah",
                    "usualTime" to "",
                    "onBreak" to "false"
                ),
                mapOf(
                    "day" to "Sunday",
                    "daySub" to "",
                    "program" to "Ladies Tafseer Circle",
                    "badge" to BADGE_LADIES,
                    "time" to "On Break • Resumes Soon",
                    "usualTime" to "Usually 11:00 AM - 1:00 PM",
                    "onBreak" to "true"
                )
            )
        ),
        TemplateField.Toggle(
            key = "showMosqueFooter",
            label = LocalizedText("Show mosque name at the bottom", "Tampilkan nama masjid di bawah"),
            defaultValue = true
        ),
        TemplateField.Text(
            key = "footerNote",
            label = LocalizedText("Footer note (optional)", "Catatan kaki (opsional)"),
            placeholder = LocalizedText("Prayer times: https://example.org", "Jadwal salat: https://example.org"),
            defaultValue = "",
            maxLength = 80
        )
    )

    @Composable
    override fun Render(data: TemplateSlideData, context: TemplateRenderContext, modifier: Modifier) {
        val colorScheme = MaterialTheme.colorScheme
        val isDark = LocalIsDarkTheme.current
        val rows = data.rows("programs").filter {
            it["day"].orEmpty().isNotBlank() || it["program"].orEmpty().isNotBlank()
        }
        val compact = rows.size >= 5
        val dense = rows.size >= 7
        val showFooter = data.boolean("showMosqueFooter", true)
        val dayHeader = if (context.appLanguage == AppLanguage.ID) "HARI" else "DAY"
        val programHeader = "PROGRAM"
        val timeHeader = if (context.appLanguage == AppLanguage.ID) "WAKTU" else "TIME"

        TemplateScaffold(modifier = modifier) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TemplateHeaderBlock(
                    heading = data.text("heading"),
                    subtitle = data.text("subtitle"),
                    compact = compact
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = if (dense) 4.dp else 8.dp),
                    verticalArrangement = Arrangement.spacedBy(
                        space = when {
                            dense -> 4.dp
                            compact -> 6.dp
                            else -> 12.dp
                        },
                        alignment = Alignment.CenterVertically
                    )
                ) {
                    // Always-visible column header labels, snug above the rows
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dayHeader,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(DAY_WEIGHT),
                            style = TvTypography.BodyLabel.copy(
                                fontSize = if (dense) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp,
                                color = colorScheme.secondary
                            )
                        )
                        Text(
                            text = programHeader,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(PROGRAM_WEIGHT)
                                .padding(start = 16.dp),
                            style = TvTypography.BodyLabel.copy(
                                fontSize = if (dense) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp,
                                color = colorScheme.secondary
                            )
                        )
                        Text(
                            text = timeHeader,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(TIME_WEIGHT)
                                .padding(start = 12.dp),
                            style = TvTypography.BodyLabel.copy(
                                fontSize = if (dense) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp,
                                color = colorScheme.secondary
                            )
                        )
                    }

                    for (row in rows) {
                        ProgramRow(
                            day = row["day"].orEmpty(),
                            daySub = row["daySub"].orEmpty(),
                            program = row["program"].orEmpty(),
                            badgeKey = row["badge"].orEmpty(),
                            time = row["time"].orEmpty(),
                            usualTime = row["usualTime"].orEmpty(),
                            onBreak = row["onBreak"].equals("true", ignoreCase = true) || row["onBreak"] == "1",
                            appLanguage = context.appLanguage,
                            compact = compact,
                            dense = dense,
                            isDark = isDark
                        )
                    }
                }

                if (showFooter) {
                    TemplateMosqueFooter(
                        context = context,
                        extraNote = data.text("footerNote"),
                        modifier = Modifier.padding(top = if (dense) 10.dp else 18.dp)
                    )
                }
            }
        }
    }

    @Composable
    private fun ProgramRow(
        day: String,
        daySub: String,
        program: String,
        badgeKey: String,
        time: String,
        usualTime: String,
        onBreak: Boolean,
        appLanguage: AppLanguage,
        compact: Boolean,
        dense: Boolean,
        isDark: Boolean
    ) {
        val colorScheme = MaterialTheme.colorScheme
        val rowShape = RoundedCornerShape(10.dp)
        val rowBg = colorScheme.surface.copy(alpha = if (isDark) 0.78f else 0.9f)
        val borderColor = when {
            onBreak -> colorScheme.error.copy(alpha = if (isDark) 0.65f else 0.55f)
            else -> colorScheme.secondary.copy(alpha = if (isDark) 0.4f else 0.5f)
        }
        val minRowHeight = when {
            dense -> 34.dp
            compact -> 44.dp
            else -> 62.dp
        }
        val verticalPad = when {
            dense -> 3.dp
            compact -> 5.dp
            else -> 10.dp
        }
        val badgeOption = badgeOptions.firstOrNull { it.value == badgeKey && it.value != BADGE_NONE }
        val badgeColors = badgeColorsFor(badgeKey)
        val timeColor = if (onBreak) colorScheme.error else colorScheme.onSurface

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .heightIn(min = minRowHeight)
                .clip(rowShape)
                .background(rowBg, rowShape)
                .border(BorderStroke(1.dp, borderColor), rowShape),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left day badge
            Box(
                modifier = Modifier
                    .weight(DAY_WEIGHT)
                    .fillMaxHeight()
                    .background(colorScheme.primary)
                    .padding(horizontal = 10.dp, vertical = verticalPad),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = day.uppercase(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        style = TvTypography.ButtonText.copy(
                            fontSize = when {
                                dense -> 16.sp
                                compact -> 18.sp
                                else -> 21.sp
                            },
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = colorScheme.onPrimary
                        )
                    )
                    if (daySub.isNotBlank()) {
                        Text(
                            text = daySub.uppercase(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            style = TvTypography.BodyLabel.copy(
                                fontSize = if (dense) 11.sp else 12.sp,
                                lineHeight = if (dense) 13.sp else 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                        )
                    }
                }
            }

            // Middle program title + optional audience badge
            Column(
                modifier = Modifier
                    .weight(PROGRAM_WEIGHT)
                    .padding(horizontal = 16.dp, vertical = verticalPad),
                verticalArrangement = Arrangement.spacedBy(if (dense) 1.dp else 3.dp)
            ) {
                Text(
                    text = program,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TvTypography.CardTitle.copy(
                        fontSize = when {
                            dense -> 18.sp
                            compact -> 20.sp
                            else -> 24.sp
                        },
                        lineHeight = when {
                            dense -> 21.sp
                            compact -> 24.sp
                            else -> 28.sp
                        },
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface
                    )
                )
                if (badgeOption != null) {
                    Box(
                        modifier = Modifier
                            .background(badgeColors.first, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = if (dense) 1.dp else 2.dp)
                    ) {
                        Text(
                            text = badgeOption.label.resolve(appLanguage).uppercase(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TvTypography.BodyLabel.copy(
                                fontSize = if (dense) 11.sp else 12.sp,
                                lineHeight = if (dense) 13.sp else 14.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = badgeColors.second
                            )
                        )
                    }
                }
            }

            // Subtle vertical separator between program and time
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(if (dense) 20.dp else 26.dp)
                    .background(colorScheme.onSurface.copy(alpha = 0.14f))
            )

            // Right time / status column with clock icon
            Row(
                modifier = Modifier
                    .weight(TIME_WEIGHT)
                    .padding(horizontal = 12.dp, vertical = verticalPad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClockGlyph(
                    color = timeColor.copy(alpha = 0.88f),
                    modifier = Modifier.size(if (dense) 16.dp else 19.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = time,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TvTypography.BodyLabel.copy(
                            fontSize = when {
                                dense -> 16.sp
                                compact -> 18.sp
                                else -> 21.sp
                            },
                            lineHeight = when {
                                dense -> 19.sp
                                compact -> 21.sp
                                else -> 25.sp
                            },
                            fontWeight = if (onBreak) FontWeight.Bold else FontWeight.SemiBold,
                            color = timeColor
                        )
                    )
                    if (usualTime.isNotBlank()) {
                        Text(
                            text = usualTime,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TvTypography.BodyLabel.copy(
                                fontSize = if (dense) 12.sp else 13.sp,
                                lineHeight = if (dense) 14.sp else 16.sp,
                                color = colorScheme.onSurface.copy(alpha = 0.72f)
                            )
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun badgeColorsFor(badgeKey: String): Pair<Color, Color> {
        val colorScheme = MaterialTheme.colorScheme
        return when (badgeKey) {
            BADGE_LADIES -> colorScheme.error.copy(alpha = 0.92f) to colorScheme.onError
            BADGE_YOUTH -> colorScheme.secondary.copy(alpha = 0.92f) to colorScheme.onSecondary
            BADGE_MEN -> colorScheme.primary.copy(alpha = 0.88f) to colorScheme.onPrimary
            BADGE_FAMILY -> colorScheme.secondary.copy(alpha = 0.24f) to colorScheme.onSurface
            else -> colorScheme.secondary.copy(alpha = 0.24f) to colorScheme.onSurface
        }
    }

    @Composable
    private fun ClockGlyph(color: Color, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier) {
            val stroke = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round)
            val radius = size.minDimension * 0.43f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = color, radius = radius, center = center, style = stroke)
            drawLine(
                color = color,
                start = center,
                end = Offset(center.x, center.y - radius * 0.55f),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = center,
                end = Offset(center.x + radius * 0.42f, center.y + radius * 0.15f),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round
            )
        }
    }
}
