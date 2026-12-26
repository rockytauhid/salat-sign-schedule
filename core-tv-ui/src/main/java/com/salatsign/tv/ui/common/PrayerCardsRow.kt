// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.salatsign.core.tv.R
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerTimeItem
import com.salatsign.tv.ui.theme.AccentEmerald
import com.salatsign.tv.ui.theme.AccentGold
import com.salatsign.tv.ui.theme.LocalIsDarkTheme
import com.salatsign.tv.ui.theme.TvTypography

@Composable
fun PrayerCardsRow(
    prayers: List<PrayerTimeItem>,
    sunriseTime: String? = null,
    is24HourFormat: Boolean = false,
    showArabicPrayerNames: Boolean = true,
    isMosqueSignage: Boolean = false,
    modifier: Modifier = Modifier
) {
    val hasSunriseCard = !sunriseTime.isNullOrBlank()
    val hasAnyActivePrayer = prayers.any { it.isActive }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (hasSunriseCard) 10.dp else 14.dp)
    ) {
        for (item in prayers) {
            PrayerCard(
                item = item,
                is24HourFormat = is24HourFormat,
                showArabicPrayerNames = showArabicPrayerNames,
                isMosqueSignage = isMosqueSignage,
                isCompactSixColumn = hasSunriseCard,
                isArabicHighlighted = item.isActive || (!hasAnyActivePrayer && item.isNext),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )
            if (hasSunriseCard && item.prayer == Prayer.SUBUH) {
                SunriseCard(
                    sunriseTime = sunriseTime!!,
                    is24HourFormat = is24HourFormat,
                    showArabicPrayerNames = showArabicPrayerNames,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun SunriseCard(
    sunriseTime: String,
    is24HourFormat: Boolean = false,
    showArabicPrayerNames: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val accentPrimary = colorScheme.primary
    val accentSecondary = colorScheme.secondary
    val shape = RoundedCornerShape(16.dp)
    val sunriseBg = if (isDark) colorScheme.surface.copy(alpha = 0.82f) else colorScheme.surfaceVariant

    Box(
        modifier = modifier
            .clip(shape)
            .background(sunriseBg, shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showArabicPrayerNames) {
                Text(
                    text = "الشروق",
                    maxLines = 1,
                    style = TvTypography.ArabicTitle.copy(
                        fontSize = 17.sp,
                        color = colorScheme.onSurface.copy(alpha = 0.72f)
                    )
                )
            } else {
                Spacer(modifier = Modifier.height(4.dp))
            }

            Text(
                text = stringResource(R.string.prayer_sunrise),
                maxLines = 1,
                style = TvTypography.CardTitle.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface
                )
            )

            Text(
                text = sunriseTime,
                maxLines = 1,
                softWrap = false,
                style = TvTypography.InactivePrayerTime.copy(
                    fontSize = if (is24HourFormat) 26.sp else 21.sp,
                    color = colorScheme.onSurface
                )
            )

            SunriseTimeIcon(
                contentDescription = stringResource(R.string.prayer_sunrise),
                tint = colorScheme.onSurface.copy(alpha = if (isDark) 0.52f else 0.55f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun PrayerCard(
    item: PrayerTimeItem,
    is24HourFormat: Boolean = false,
    showArabicPrayerNames: Boolean = true,
    isMosqueSignage: Boolean = false,
    isCompactSixColumn: Boolean = false,
    isArabicHighlighted: Boolean = item.isActive,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val accentPrimary = colorScheme.primary
    val accentSecondary = colorScheme.secondary
    val prayerLabel = if (isMosqueSignage && item.prayer == Prayer.ZUHUR && item.isFriday) {
        stringResource(R.string.prayer_jumuah)
    } else {
        stringResource(item.prayer.labelRes())
    }

    val shape = RoundedCornerShape(16.dp)
    val isDark = LocalIsDarkTheme.current
    val containerColor = when {
        item.isActive -> accentSecondary.copy(alpha = 0.14f)
        isDark -> colorScheme.surface
        else -> colorScheme.surfaceVariant
    }
    val pulseModifier = if (item.isActive) {
        Modifier
            .zIndex(1f)
            .pulsingScale(maxScale = 1.035f)
    } else {
        Modifier
    }

    // Non-focusable display panel: prayer cards are informational only
    Box(
        modifier = modifier
            .then(pulseModifier)
            .clip(shape)
            .background(containerColor, shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompactSixColumn) 8.dp else 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Arabic Name
            if (showArabicPrayerNames) {
                Text(
                    text = item.prayer.arabicName,
                    maxLines = 1,
                    style = TvTypography.ArabicTitle.copy(
                        fontSize = if (isCompactSixColumn) 17.sp else 18.sp,
                        color = if (isArabicHighlighted) {
                            accentSecondary
                        } else {
                            colorScheme.onSurface.copy(alpha = 0.65f)
                        }
                    )
                )
            } else {
                Spacer(modifier = Modifier.height(4.dp))
            }

            // Localized Name
            Text(
                text = prayerLabel,
                maxLines = 1,
                style = TvTypography.CardTitle.copy(
                    fontSize = if (isCompactSixColumn) 18.sp else 20.sp,
                    fontWeight = if (item.isNext || item.isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (item.isActive) accentSecondary else colorScheme.onSurface
                )
            )

            // Prayer Time (Sized cleanly so 12h "12:30 pm" never wraps or clips in 5- or 6-column TV grid)
            Text(
                text = item.formattedTime(is24HourFormat),
                maxLines = 1,
                softWrap = false,
                style = if (item.isNext || item.isActive) {
                    TvTypography.InactivePrayerTime.copy(
                        fontSize = when {
                            is24HourFormat && isCompactSixColumn -> 28.sp
                            is24HourFormat -> 32.sp
                            isCompactSixColumn -> 23.sp
                            else -> 26.sp
                        },
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                } else {
                    TvTypography.InactivePrayerTime.copy(
                        fontSize = when {
                            is24HourFormat && isCompactSixColumn -> 26.sp
                            is24HourFormat -> 28.sp
                            isCompactSixColumn -> 21.sp
                            else -> 24.sp
                        },
                        color = colorScheme.onSurface
                    )
                }
            )

            // Jumu'ah secondary note (e.g. "Zuhr begins 12:00 pm") and extra sittings for SalatSign
            if (isMosqueSignage && item.prayer == Prayer.ZUHUR && item.isFriday) {
                val note = item.secondaryTimeNote
                if (note != null) {
                    Text(
                        text = note,
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 11.sp,
                            color = colorScheme.onSurface.copy(alpha = 0.78f)
                        )
                    )
                }
                if (item.jumuahSittings.size > 1) {
                    val s2 = PrayerTimeItem.formatLocalTime(item.jumuahSittings[1], is24HourFormat)
                    Text(
                        text = stringResource(R.string.settings_jumuah_sitting_n, 2) + ": " + s2,
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 10.sp,
                            color = colorScheme.onSurface.copy(alpha = 0.8f)
                        )
                    )
                }
            }

            // Iqamah indicator if configured
            val formattedIqamah = item.formattedIqamahTime(is24HourFormat)
            if (formattedIqamah != null) {
                Text(
                    text = stringResource(R.string.home_iqamah_time, formattedIqamah),
                    style = TvTypography.BodyLabel.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.isActive || item.isNext) accentSecondary else colorScheme.onSurface.copy(alpha = 0.8f)
                    )
                )
            }

            // Status label
            if (item.isActive) {
                Box(
                    modifier = Modifier
                        .background(accentSecondary.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_badge_active_prayer),
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentSecondary
                        )
                    )
                }
            } else if (item.isNext) {
                Box(
                    modifier = Modifier
                        .background(
                            if (isDark) accentPrimary.copy(alpha = 0.18f) else colorScheme.surface,
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_badge_next),
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentPrimary
                        )
                    )
                }
            } else {
                PrayerTimeIcon(
                    prayer = item.prayer,
                    contentDescription = prayerLabel,
                    tint = colorScheme.onSurface.copy(alpha = if (isDark) 0.52f else 0.55f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun SunriseTimeIcon(
    contentDescription: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Icon(
        painter = painterResource(R.drawable.ic_prayer_sunrise),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
    )
}

@Composable
fun PrayerTimeIcon(
    prayer: Prayer,
    contentDescription: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    when (prayer) {
        Prayer.SUBUH -> Icon(
            painter = painterResource(R.drawable.ic_prayer_subuh),
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier
        )

        Prayer.ZUHUR -> Icon(
            imageVector = Icons.Default.LightMode,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier
        )

        Prayer.ASHR -> Icon(
            imageVector = Icons.Default.BrightnessMedium,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier
        )

        Prayer.MAGRIB -> Icon(
            painter = painterResource(R.drawable.ic_prayer_maghrib),
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier
        )

        Prayer.ISYA -> Icon(
            painter = painterResource(R.drawable.ic_prayer_isha),
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier
        )
    }
}
