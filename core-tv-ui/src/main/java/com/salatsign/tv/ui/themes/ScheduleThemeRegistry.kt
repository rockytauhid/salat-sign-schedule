// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.themes

import androidx.tv.material3.ColorScheme
import com.salatsign.tv.ui.themes.catalog.ClassicTheme
import com.salatsign.tv.ui.themes.contract.ScheduleHost
import com.salatsign.tv.ui.themes.contract.ScheduleTheme

/** All schedule themes discovered at build time from `ui/themes/catalog/`. */
object ScheduleThemeRegistry {
    const val DEFAULT_ID: String = "classic"
    val ID_REGEX: Regex = Regex("^[a-z0-9_]{3,48}$")

    val all: List<ScheduleTheme> by lazy {
        val list = GeneratedScheduleThemeRegistry.all
        val ids = list.map { it.id }
        require(ids.size == ids.toSet().size) { "Duplicate schedule theme ids: $ids" }
        list
    }

    fun findById(id: String?): ScheduleTheme? = id?.let { wanted -> all.firstOrNull { it.id == wanted } }

    fun forHost(host: ScheduleHost): List<ScheduleTheme> = all.filter { host in it.supportedHosts }

    /** Resolves [id] for [host], falling back safely to [ClassicTheme] if unknown or unsupported. Never throws. */
    fun resolve(id: String?, host: ScheduleHost): ScheduleTheme =
        findById(id)?.takeIf { host in it.supportedHosts } ?: ClassicTheme

    /** Returns whether [theme] supports both dark and light brightness modes. */
    fun supportsLightMode(theme: ScheduleTheme): Boolean = theme.lightColors != null

    /** Forces dark mode when the active theme is dark-only (`lightColors == null`). */
    fun resolveEffectiveDarkTheme(theme: ScheduleTheme, resolvedDark: Boolean): Boolean =
        if (theme.lightColors == null) true else resolvedDark

    /** Returns the [ColorScheme] to apply for [theme] at the resolved brightness. */
    fun resolveColorScheme(theme: ScheduleTheme, isDark: Boolean): ColorScheme =
        if (isDark) theme.darkColors else (theme.lightColors ?: theme.darkColors)
}
