// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.engine

import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerTimesDay
import com.salatsign.tv.data.model.ThemeMode
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Shared pure resolver for Dark vs Light theme across SalatSign and SalatSchedule.
 * In AUTO_DAY_NIGHT mode, Light Theme is active strictly between Sunrise and Maghrib.
 */
object ThemeModeResolver {

    private val FALLBACK_MAGRIB_TIME: LocalTime = LocalTime.of(18, 0)

    fun isDarkTheme(
        themeMode: ThemeMode,
        prayerTimesDay: PrayerTimesDay?,
        zoneId: String,
        nowInstant: Instant = Instant.now()
    ): Boolean {
        return when (themeMode) {
            ThemeMode.ALWAYS_DARK -> {
                true
            }

            ThemeMode.ALWAYS_LIGHT -> {
                false
            }

            ThemeMode.AUTO_DAY_NIGHT -> {
                val zone = runCatching { ZoneId.of(zoneId) }.getOrDefault(ZoneId.systemDefault())
                val now = ZonedDateTime.ofInstant(nowInstant, zone).toLocalTime()
                if (prayerTimesDay != null) {
                    val sunrise = prayerTimesDay.sunrise
                    val magrib = prayerTimesDay.prayers
                        .firstOrNull { it.prayer == Prayer.MAGRIB }
                        ?.time ?: FALLBACK_MAGRIB_TIME
                    if (sunrise != null) {
                        !(now.isAfter(sunrise) && now.isBefore(magrib))
                    } else {
                        now.hour < 6 || now.hour >= 18
                    }
                } else {
                    now.hour < 6 || now.hour >= 18
                }
            }
        }
    }
}
