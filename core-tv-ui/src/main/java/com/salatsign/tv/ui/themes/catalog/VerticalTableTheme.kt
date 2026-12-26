// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.themes.catalog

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.salatsign.core.tv.R
import com.salatsign.tv.data.model.LocalizedText
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerTimeItem
import com.salatsign.tv.ui.common.PrayerTimeIcon
import com.salatsign.tv.ui.common.SunriseTimeIcon
import com.salatsign.tv.ui.common.labelRes
import com.salatsign.tv.ui.common.pulsingScale
import com.salatsign.tv.ui.theme.LocalIsDarkTheme
import com.salatsign.tv.ui.theme.TvTypography
import com.salatsign.tv.ui.themes.contract.ScheduleHost
import com.salatsign.tv.ui.themes.contract.ScheduleTheme
import com.salatsign.tv.ui.themes.contract.ScheduleThemeSlots
import com.salatsign.tv.ui.themes.contract.ScheduleThemeState

/**
 * Traditional mosque timetable board theme.
 * Displays a vertical prayer table on the left (with optional Iqamah column on SalatSign)
 * and the host's hero countdown/strike card on the right.
 */
object VerticalTableTheme : ScheduleTheme {
    override val id: String = "vertical_table"
    override val name: LocalizedText = LocalizedText(
        en = "Timetable Board",
        id = "Papan Jadwal"
    )
    override val description: LocalizedText = LocalizedText(
        en = "Traditional vertical prayer timetable beside the next prayer countdown.",
        id = "Tabel jadwal sholat vertikal tradisional di samping hitung mundur."
    )

    @Composable
    override fun Render(
        state: ScheduleThemeState,
        slots: ScheduleThemeSlots,
        modifier: Modifier
    ) {
        val day = state.prayerTimesDay
        val colorScheme = MaterialTheme.colorScheme
        val isDark = LocalIsDarkTheme.current

        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Host header ALWAYS rendered (preserves SalatSchedule D-pad controls)
            slots.header(Modifier.fillMaxWidth())
            slots.extras(Modifier.fillMaxWidth())

            if (day != null) {
                val showIqamahColumn = state.host == ScheduleHost.SALATSIGN &&
                    day.prayers.any { it.iqamahMinutesAfter > 0 && !(it.prayer == Prayer.ZUHUR && it.isFriday) }
                val tableShape = RoundedCornerShape(18.dp)
                val panelBg = if (isDark) colorScheme.surfaceVariant.copy(alpha = 0.72f) else colorScheme.surface
                val borderColor = colorScheme.onSurface.copy(alpha = if (isDark) 0.14f else 0.12f)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Left: Vertical prayer timetable
                    Column(
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxHeight()
                            .clip(tableShape)
                            .background(panelBg, tableShape)
                            .border(1.dp, borderColor, tableShape)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Column headers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Spacer(modifier = Modifier.width(34.dp))
                            Text(
                                text = "",
                                maxLines = 1,
                                modifier = Modifier.weight(1.5f)
                            )
                            Text(
                                text = if (state.appLanguage == com.salatsign.tv.data.model.AppLanguage.ID) {
                                    "AZAN"
                                } else {
                                    "ADHAN"
                                },
                                maxLines = 1,
                                textAlign = TextAlign.End,
                                style = TvTypography.BodyLabel.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.secondary
                                ),
                                modifier = Modifier.weight(0.9f)
                            )
                            if (showIqamahColumn) {
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "IQAMAH",
                                    maxLines = 1,
                                    textAlign = TextAlign.End,
                                    style = TvTypography.BodyLabel.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.secondary
                                    ),
                                    modifier = Modifier.weight(0.9f)
                                )
                            }
                        }

                        // Rows: Subuh, Sunrise, Zuhr/Jumu'ah, Ashr, Magrib, Isya
                        val sunriseFormatted = day.formattedSunrise(state.is24HourFormat)
                        for (item in day.prayers) {
                            TimetablePrayerRow(
                                item = item,
                                is24HourFormat = state.is24HourFormat,
                                showArabicPrayerNames = state.showArabicPrayerNames,
                                showIqamahColumn = showIqamahColumn,
                                isMosqueSignage = state.host == ScheduleHost.SALATSIGN,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                            if (item.prayer == Prayer.SUBUH && !sunriseFormatted.isNullOrBlank()) {
                                TimetableSunriseRow(
                                    sunriseTime = sunriseFormatted,
                                    showArabicPrayerNames = state.showArabicPrayerNames,
                                    showIqamahColumn = showIqamahColumn,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.85f)
                                )
                            }
                        }
                    }

                    // Right: Host hero slot (next prayer countdown / strike banner / non-today card)
                    Box(
                        modifier = Modifier
                            .weight(1.0f)
                            .fillMaxHeight()
                    ) {
                        slots.hero(Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetablePrayerRow(
    item: PrayerTimeItem,
    is24HourFormat: Boolean,
    showArabicPrayerNames: Boolean,
    showIqamahColumn: Boolean,
    isMosqueSignage: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val rowShape = RoundedCornerShape(12.dp)
    val isActive = item.isActive
    val isNext = item.isNext
    val isHighlighted = isActive || isNext
    val highlightAccent = when {
        isActive -> colorScheme.secondary
        isNext -> colorScheme.primary
        else -> colorScheme.onSurface
    }
    val rowBg = if (isActive) highlightAccent.copy(alpha = 0.14f) else colorScheme.surface.copy(alpha = 0.35f)
    val rowPulseModifier = if (isActive) {
        Modifier
            .zIndex(1f)
            .pulsingScale(maxScale = 1.025f)
    } else {
        Modifier
    }
    val rowBorderModifier = if (isActive) {
        Modifier
    } else {
        Modifier.border(0.5.dp, colorScheme.onSurface.copy(alpha = 0.06f), rowShape)
    }
    val isJumuah = isMosqueSignage && item.prayer == Prayer.ZUHUR && item.isFriday
    val label = stringResource(item.prayer.labelRes(isFriday = isJumuah))
    val timeText = if (isJumuah && item.jumuahSittings.isNotEmpty()) {
        PrayerTimeItem.formatLocalTime(item.jumuahSittings.first(), is24HourFormat)
    } else {
        item.formattedTime(is24HourFormat)
    }
    val iqamahText = if (isJumuah) {
        "—"
    } else {
        item.formattedIqamahTime(is24HourFormat) ?: "—"
    }

    Row(
        modifier = modifier
            .then(rowPulseModifier)
            .clip(rowShape)
            .background(rowBg, rowShape)
            .then(rowBorderModifier)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PrayerTimeIcon(
            prayer = item.prayer,
            contentDescription = label,
            tint = if (isHighlighted) highlightAccent else colorScheme.onSurface.copy(alpha = 0.65f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1.5f),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TvTypography.CardTitle.copy(
                        fontSize = 20.sp,
                        fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isHighlighted) highlightAccent else colorScheme.onSurface
                    )
                )
                if (showArabicPrayerNames) {
                    Text(
                        text = item.prayer.arabicName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TvTypography.ArabicTitle.copy(
                            fontSize = 18.sp,
                            color = if (isHighlighted) {
                                highlightAccent.copy(alpha = 0.9f)
                            } else {
                                colorScheme.onSurface.copy(alpha = 0.72f)
                            }
                        )
                    )
                }
                if (isActive || isNext) {
                    val badgeText = if (isActive) {
                        stringResource(R.string.home_badge_active_prayer)
                    } else {
                        stringResource(R.string.home_badge_next)
                    }
                    Box(
                        modifier = Modifier
                            .background(highlightAccent.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badgeText,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = TvTypography.BodyLabel.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = highlightAccent
                            )
                        )
                    }
                }
            }
            if (isJumuah) {
                val note = item.secondaryTimeNote
                if (!note.isNullOrBlank()) {
                    Text(
                        text = note,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 11.sp,
                            color = colorScheme.onSurface.copy(alpha = 0.78f)
                        )
                    )
                }
                if (item.jumuahSittings.size > 1) {
                    val allSittings = item.jumuahSittings.joinToString(" • ") {
                        PrayerTimeItem.formatLocalTime(it, is24HourFormat)
                    }
                    Text(
                        text = allSittings,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 12.sp,
                            color = colorScheme.onSurface.copy(alpha = 0.75f)
                        )
                    )
                }
            }
        }

        Text(
            text = timeText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            style = TvTypography.CardTitle.copy(
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = if (isHighlighted) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.92f)
            ),
            modifier = Modifier.weight(0.9f)
        )

        if (showIqamahColumn) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = iqamahText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                style = TvTypography.CardTitle.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isHighlighted) colorScheme.secondary else colorScheme.onSurface.copy(alpha = 0.78f)
                ),
                modifier = Modifier.weight(0.9f)
            )
        }
    }
}

@Composable
private fun TimetableSunriseRow(
    sunriseTime: String,
    showArabicPrayerNames: Boolean,
    showIqamahColumn: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val rowShape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .clip(rowShape)
            .background(colorScheme.surface.copy(alpha = 0.22f), rowShape)
            .border(0.5.dp, colorScheme.onSurface.copy(alpha = 0.05f), rowShape)
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SunriseTimeIcon(
            contentDescription = stringResource(R.string.prayer_sunrise),
            tint = colorScheme.onSurface.copy(alpha = 0.55f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Row(
            modifier = Modifier.weight(1.5f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.prayer_sunrise),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TvTypography.CardTitle.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface.copy(alpha = 0.78f)
                )
            )
            if (showArabicPrayerNames) {
                Text(
                    text = "الشروق",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TvTypography.ArabicTitle.copy(
                        fontSize = 16.sp,
                        color = colorScheme.onSurface.copy(alpha = 0.58f)
                    )
                )
            }
        }

        Text(
            text = sunriseTime,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            style = TvTypography.CardTitle.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface.copy(alpha = 0.78f)
            ),
            modifier = Modifier.weight(0.9f)
        )

        if (showIqamahColumn) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "—",
                maxLines = 1,
                textAlign = TextAlign.End,
                style = TvTypography.BodyLabel.copy(
                    fontSize = 16.sp,
                    color = colorScheme.onSurface.copy(alpha = 0.45f)
                ),
                modifier = Modifier.weight(0.9f)
            )
        }
    }
}
