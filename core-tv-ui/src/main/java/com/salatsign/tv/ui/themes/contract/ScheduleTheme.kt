// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.themes.contract

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.tv.material3.ColorScheme
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.LocalizedText
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerTimesDay
import com.salatsign.tv.ui.theme.DarkTvColorScheme
import com.salatsign.tv.ui.theme.LightTvColorScheme

/** Apps that can host a [ScheduleTheme]. */
enum class ScheduleHost { SALATSIGN, SALATSCHEDULE }

/**
 * Pure, read-only state passed by the host screen to a [ScheduleTheme].
 * Contains no callbacks or ViewModels so themes stay decoupled and offline-safe.
 */
data class ScheduleThemeState(
    val host: ScheduleHost,
    val prayerTimesDay: PrayerTimesDay?,
    val isViewingToday: Boolean,
    val strikePrayer: Prayer?,
    val is24HourFormat: Boolean,
    val showArabicPrayerNames: Boolean,
    val isDarkTheme: Boolean,
    val appLanguage: AppLanguage,
    val cityName: String,
    val zoneId: String,
    val mosqueName: String = "",
    val mosqueSubtitle: String = "",
    val mosqueLogoUri: String? = null
)

/**
 * Host-rendered UI slots that themes arrange without re-implementing.
 * Interactive controls (D-pad focus in SalatSchedule) and app-specific banners
 * always enter through these slots so D-pad navigation and D18 separation stay safe.
 */
class ScheduleThemeSlots(
    val header: @Composable (Modifier) -> Unit,
    val hero: @Composable (Modifier) -> Unit,
    val prayerCards: @Composable (Modifier) -> Unit,
    val extras: @Composable (Modifier) -> Unit = {}
)

/**
 * A pluggable schedule screen theme combining arrangement (layout) and optional colour palettes.
 *
 * Add one `object XxxTheme : ScheduleTheme` file under `ui/themes/catalog/` and it is
 * auto-discovered at build time in both apps' TV Settings and the SalatSign Phone Controller.
 *
 * Design rules:
 * - Hosts already apply `overscanPadding()` and the root background; do not add extra overscan padding.
 * - A theme may draw its own prayer list from [ScheduleThemeState.prayerTimesDay] instead of
 *   calling [ScheduleThemeSlots.prayerCards], but it must always render [ScheduleThemeSlots.header]
 *   on [ScheduleHost.SALATSCHEDULE] so focusable D-pad controls stay reachable.
 * - Never hardcode `AccentGold` or `AccentEmerald` for text or icons; use `MaterialTheme.colorScheme`.
 * - No audio, notification, or network code (D18). Themes are pure Compose.
 * - Use `maxLines` + `TextOverflow.Ellipsis` on text so 1080p screens with 6 cards + Jumu'ah/Iqamah never clip.
 */
interface ScheduleTheme {
    /** Stable id matching `[a-z0-9_]{3,48}`. Persisted in settings, so never rename after release. */
    val id: String
    val name: LocalizedText
    val description: LocalizedText

    /** Which apps may offer this theme. Default: both. */
    val supportedHosts: Set<ScheduleHost> get() = ScheduleHost.entries.toSet()

    /** Defaults to the shared dark palette. Override only for a custom look. */
    val darkColors: ColorScheme get() = DarkTvColorScheme

    /** Defaults to the shared light palette. Return `null` to make the theme dark-only (hides Brightness). */
    val lightColors: ColorScheme? get() = LightTvColorScheme

    @Composable
    fun Render(state: ScheduleThemeState, slots: ScheduleThemeSlots, modifier: Modifier)
}
