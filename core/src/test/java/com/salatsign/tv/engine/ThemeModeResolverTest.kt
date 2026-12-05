// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.engine

import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerTimeItem
import com.salatsign.tv.data.model.PrayerTimesDay
import com.salatsign.tv.data.model.ThemeMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ThemeModeResolverTest {

    private val zoneId = "Australia/Sydney"
    private val zone = ZoneId.of(zoneId)
    private val sampleDay = PrayerTimesDay(
        date = LocalDate.of(2026, 6, 15),
        hijriDate = "29 Dhu al-Hijjah 1447 AH",
        gregorianDate = "Monday, 15 June 2026",
        prayers = listOf(
            PrayerTimeItem(Prayer.SUBUH, LocalTime.of(5, 25)),
            PrayerTimeItem(Prayer.ZUHUR, LocalTime.of(12, 0)),
            PrayerTimeItem(Prayer.ASHR, LocalTime.of(14, 45)),
            PrayerTimeItem(Prayer.MAGRIB, LocalTime.of(17, 10)),
            PrayerTimeItem(Prayer.ISYA, LocalTime.of(18, 35))
        ),
        sunrise = LocalTime.of(6, 55),
        nextPrayer = PrayerTimeItem(Prayer.ZUHUR, LocalTime.of(12, 0), isNext = true),
        activePrayer = PrayerTimeItem(Prayer.SUBUH, LocalTime.of(5, 25)),
        secondsUntilNext = 3600L
    )

    private fun instantAt(hour: Int, minute: Int) =
        ZonedDateTime.of(2026, 6, 15, hour, minute, 0, 0, zone).toInstant()

    @Test
    fun alwaysDarkReturnsTrueRegardlessOfTime() {
        assertTrue(ThemeModeResolver.isDarkTheme(ThemeMode.ALWAYS_DARK, sampleDay, zoneId, instantAt(12, 0)))
    }

    @Test
    fun alwaysLightReturnsFalseRegardlessOfTime() {
        assertFalse(ThemeModeResolver.isDarkTheme(ThemeMode.ALWAYS_LIGHT, sampleDay, zoneId, instantAt(23, 0)))
    }

    @Test
    fun autoDayNightIsLightBetweenSunriseAndMaghrib() {
        assertFalse(ThemeModeResolver.isDarkTheme(ThemeMode.AUTO_DAY_NIGHT, sampleDay, zoneId, instantAt(7, 0)))
        assertFalse(ThemeModeResolver.isDarkTheme(ThemeMode.AUTO_DAY_NIGHT, sampleDay, zoneId, instantAt(17, 9)))
    }

    @Test
    fun autoDayNightIsDarkAtOrBeforeSunriseAndAtOrAfterMaghrib() {
        assertTrue(ThemeModeResolver.isDarkTheme(ThemeMode.AUTO_DAY_NIGHT, sampleDay, zoneId, instantAt(6, 55)))
        assertTrue(ThemeModeResolver.isDarkTheme(ThemeMode.AUTO_DAY_NIGHT, sampleDay, zoneId, instantAt(17, 10)))
        assertTrue(ThemeModeResolver.isDarkTheme(ThemeMode.AUTO_DAY_NIGHT, sampleDay, zoneId, instantAt(2, 0)))
    }

    @Test
    fun autoDayNightFallsBackTo6To18WhenPrayerTimesNull() {
        assertTrue(ThemeModeResolver.isDarkTheme(ThemeMode.AUTO_DAY_NIGHT, null, zoneId, instantAt(5, 59)))
        assertFalse(ThemeModeResolver.isDarkTheme(ThemeMode.AUTO_DAY_NIGHT, null, zoneId, instantAt(6, 0)))
        assertFalse(ThemeModeResolver.isDarkTheme(ThemeMode.AUTO_DAY_NIGHT, null, zoneId, instantAt(17, 59)))
        assertTrue(ThemeModeResolver.isDarkTheme(ThemeMode.AUTO_DAY_NIGHT, null, zoneId, instantAt(18, 0)))
    }
}
