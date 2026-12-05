// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.common

import android.content.Context
import com.salatsign.core.tv.R
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.util.HijriMonthNamesProvider

class ResourceHijriMonthNamesProvider(
    private val context: Context
) : HijriMonthNamesProvider {
    override fun monthNamesFor(language: AppLanguage): List<String> = runCatching {
        LocaleHelper.wrap(context, language).resources.getStringArray(R.array.hijri_months).toList()
    }.getOrDefault(emptyList())
}
