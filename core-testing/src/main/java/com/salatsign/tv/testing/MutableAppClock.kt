// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.testing

import com.salatsign.tv.util.AppClock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Controllable [AppClock] for deterministic time-based ViewModel and engine tests.
 */
class MutableAppClock(
    private var currentInstant: Instant,
    override val zoneId: ZoneId = ZoneId.of("Australia/Sydney")
) : AppClock {
    override fun nowInstant(): Instant = currentInstant

    fun setInstant(instant: Instant) {
        currentInstant = instant
    }

    fun advanceBy(duration: Duration) {
        currentInstant = currentInstant.plus(duration)
    }
}
