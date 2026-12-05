// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.PrayerTimesDay
import com.salatsign.tv.data.model.ThemeMode
import com.salatsign.tv.engine.ThemeModeResolver
import kotlinx.coroutines.delay

/**
 * Shared composable helper that resolves Dark vs Light theme and re-evaluates every minute
 * in [ThemeMode.AUTO_DAY_NIGHT] for Sunrise/Maghrib transitions.
 */
@Composable
fun rememberResolvedDarkTheme(
    themeMode: ThemeMode,
    prayerTimesDay: PrayerTimesDay?,
    zoneId: String
): Boolean {
    var themeTick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(themeMode) {
        if (themeMode == ThemeMode.AUTO_DAY_NIGHT) {
            while (true) {
                delay(60_000L)
                themeTick++
            }
        }
    }
    return remember(themeMode, prayerTimesDay, zoneId, themeTick) {
        ThemeModeResolver.isDarkTheme(
            themeMode = themeMode,
            prayerTimesDay = prayerTimesDay,
            zoneId = zoneId
        )
    }
}

/**
 * Shared composable effect that invokes [onLanguageChanged] when the persisted [AppLanguage]
 * differs from the language applied at Activity creation.
 */
@Composable
fun AppLanguageChangeEffect(
    appliedLanguage: AppLanguage,
    currentLanguage: AppLanguage,
    onLanguageChanged: () -> Unit
) {
    var activeLanguage by remember { mutableStateOf(appliedLanguage) }
    LaunchedEffect(currentLanguage) {
        if (currentLanguage != activeLanguage) {
            activeLanguage = currentLanguage
            onLanguageChanged()
        }
    }
}
