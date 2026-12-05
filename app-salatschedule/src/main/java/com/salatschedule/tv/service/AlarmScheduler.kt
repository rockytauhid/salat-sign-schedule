// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatschedule.tv.service

import com.salatsign.tv.data.model.AppSettings

/**
 * Abstraction for scheduling the next prayer/reminder alarm, enabling JVM ViewModel tests.
 */
fun interface AlarmScheduler {
    fun scheduleNext(settings: AppSettings)
}
