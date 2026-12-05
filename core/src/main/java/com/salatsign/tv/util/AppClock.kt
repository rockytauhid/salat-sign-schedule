// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

interface AppClock {
    val zoneId: ZoneId
    fun nowInstant(): Instant = Instant.now()
    fun nowEpochMillis(): Long = nowInstant().toEpochMilli()
    fun nowZoned(): ZonedDateTime = ZonedDateTime.ofInstant(nowInstant(), zoneId)
    fun nowZoned(zone: ZoneId): ZonedDateTime = ZonedDateTime.ofInstant(nowInstant(), zone)
    fun nowLocalDate(): LocalDate = nowZoned().toLocalDate()
    fun nowLocalTime(): LocalTime = nowZoned().toLocalTime()

    class Default(override val zoneId: ZoneId = ZoneId.systemDefault()) : AppClock

    class Fixed(
        private val fixedInstant: Instant,
        override val zoneId: ZoneId
    ) : AppClock {
        override fun nowInstant(): Instant = fixedInstant
    }
}
