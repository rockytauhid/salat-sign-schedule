// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.util

import com.salatsign.tv.data.model.AppLanguage

/**
 * Provides localized Hijri month names without coupling ViewModels to Android Context/Resources.
 */
fun interface HijriMonthNamesProvider {
    fun monthNamesFor(language: AppLanguage): List<String>
}
