// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.themes

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ColorScheme
import androidx.tv.material3.Text
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerTimeItem
import com.salatsign.tv.data.model.PrayerTimesDay
import com.salatsign.tv.ui.theme.SalatSignTheme
import com.salatsign.tv.ui.themes.catalog.ClassicTheme
import com.salatsign.tv.ui.themes.contract.ScheduleHost
import com.salatsign.tv.ui.themes.contract.ScheduleTheme
import com.salatsign.tv.ui.themes.contract.ScheduleThemeSlots
import com.salatsign.tv.ui.themes.contract.ScheduleThemeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.max
import kotlin.math.min

/**
 * Automated contract check run against EVERY schedule theme discovered in `ui/themes/catalog/`.
 * Verifies metadata, WCAG contrast on all provided palettes, safe fallback, dark-only resolution,
 * 1080p renders across hosts/states, and that SalatSchedule's interactive header slot is always rendered.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [34],
    application = Application::class,
    qualifiers = "w960dp-h540dp-land-television-xhdpi-notouch-dpad"
)
class ScheduleThemeContractTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        val lighter = max(la, lb)
        val darker = min(la, lb)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun assertPaletteContrast(themeId: String, variant: String, scheme: ColorScheme) {
        val bgRatio = contrastRatio(scheme.onBackground, scheme.background)
        val surfaceRatio = contrastRatio(scheme.onSurface, scheme.surface)
        val primaryRatio = contrastRatio(scheme.primary, scheme.background)
        assertTrue(
            "Theme '$themeId' ($variant) onBackground/background contrast %.2f < 4.5".format(bgRatio),
            bgRatio >= 4.5
        )
        assertTrue(
            "Theme '$themeId' ($variant) onSurface/surface contrast %.2f < 4.5".format(surfaceRatio),
            surfaceRatio >= 4.5
        )
        assertTrue(
            "Theme '$themeId' ($variant) primary/background contrast %.2f < 4.5".format(primaryRatio),
            primaryRatio >= 4.5
        )
    }

    private fun sampleDay(isFriday: Boolean = false, withIqamah: Boolean = false): PrayerTimesDay {
        val date = if (isFriday) LocalDate.of(2026, 12, 25) else LocalDate.of(2026, 12, 22)
        val maghrib = PrayerTimeItem(Prayer.MAGRIB, LocalTime.of(18, 43), isActive = true, iqamahMinutesAfter = if (withIqamah) 10 else 0)
        val isha = PrayerTimeItem(Prayer.ISYA, LocalTime.of(20, 10), isNext = true, iqamahMinutesAfter = if (withIqamah) 15 else 0)
        val zuhur = PrayerTimeItem(
            prayer = Prayer.ZUHUR,
            time = LocalTime.of(11, 47),
            isFriday = isFriday,
            iqamahMinutesAfter = if (withIqamah && !isFriday) 15 else 0,
            jumuahSittings = if (isFriday) listOf(LocalTime.of(12, 30), LocalTime.of(13, 30)) else emptyList()
        )
        return PrayerTimesDay(
            date = date,
            hijriDate = "14 Rajab 1448 H",
            gregorianDate = "Tuesday, 22 December 2026",
            prayers = listOf(
                PrayerTimeItem(Prayer.SUBUH, LocalTime.of(3, 17), iqamahMinutesAfter = if (withIqamah) 20 else 0),
                zuhur,
                PrayerTimeItem(Prayer.ASHR, LocalTime.of(15, 15), iqamahMinutesAfter = if (withIqamah) 15 else 0),
                maghrib,
                isha
            ),
            sunrise = LocalTime.of(4, 50),
            nextPrayer = isha,
            activePrayer = maghrib,
            secondsUntilNext = 1800L
        )
    }

    @Test
    fun allThemes_passMetadataContrastAndFallbackContract() {
        val themes = ScheduleThemeRegistry.all
        assertTrue("Expected at least one registered schedule theme", themes.isNotEmpty())
        assertNotNull("Classic theme ('classic') must exist", ScheduleThemeRegistry.findById(ScheduleThemeRegistry.DEFAULT_ID))

        val seenIds = mutableSetOf<String>()
        for (theme in themes) {
            assertTrue("Invalid theme id '${theme.id}'", ScheduleThemeRegistry.ID_REGEX.matches(theme.id))
            assertTrue("Duplicate theme id '${theme.id}'", seenIds.add(theme.id))
            assertTrue("Theme '${theme.id}' name.en must not be blank", theme.name.en.isNotBlank())
            assertTrue("Theme '${theme.id}' name.id must not be blank", theme.name.id.isNotBlank())
            assertTrue("Theme '${theme.id}' description.en must not be blank", theme.description.en.isNotBlank())
            assertTrue("Theme '${theme.id}' description.id must not be blank", theme.description.id.isNotBlank())
            assertTrue("Theme '${theme.id}' supportedHosts must not be empty", theme.supportedHosts.isNotEmpty())

            assertPaletteContrast(theme.id, "dark", theme.darkColors)
            theme.lightColors?.let { light ->
                assertPaletteContrast(theme.id, "light", light)
            }
        }

        // Unknown / blank / null IDs must fall back safely to ClassicTheme
        assertEquals(ClassicTheme, ScheduleThemeRegistry.resolve(null, ScheduleHost.SALATSIGN))
        assertEquals(ClassicTheme, ScheduleThemeRegistry.resolve("", ScheduleHost.SALATSCHEDULE))
        assertEquals(ClassicTheme, ScheduleThemeRegistry.resolve("removed_theme_xyz", ScheduleHost.SALATSIGN))
    }

    @Test
    fun darkOnlyTheme_forcesDarkModeWithoutLosingPreference() {
        val darkOnly = object : ScheduleTheme {
            override val id = "test_dark_only"
            override val name = com.salatsign.tv.data.model.LocalizedText("Dark Only", "Gelap Saja")
            override val description = com.salatsign.tv.data.model.LocalizedText("Test", "Tes")
            override val lightColors: ColorScheme? = null

            @androidx.compose.runtime.Composable
            override fun Render(state: ScheduleThemeState, slots: ScheduleThemeSlots, modifier: Modifier) = Unit
        }
        assertFalse(ScheduleThemeRegistry.supportsLightMode(darkOnly))
        assertTrue(ScheduleThemeRegistry.resolveEffectiveDarkTheme(darkOnly, resolvedDark = false))
        assertTrue(ScheduleThemeRegistry.resolveEffectiveDarkTheme(darkOnly, resolvedDark = true))
        assertEquals(darkOnly.darkColors, ScheduleThemeRegistry.resolveColorScheme(darkOnly, isDark = false))

        assertTrue(ScheduleThemeRegistry.supportsLightMode(ClassicTheme))
        assertFalse(ScheduleThemeRegistry.resolveEffectiveDarkTheme(ClassicTheme, resolvedDark = false))
    }

    @Test
    fun allThemes_renderAllStatesAndPreserveSalatScheduleHeader() {
        data class Frame(val theme: ScheduleTheme, val state: ScheduleThemeState)

        val dummySlots = ScheduleThemeSlots(
            header = { mod ->
                Box(
                    modifier = mod
                        .fillMaxWidth()
                        .height(64.dp)
                        .testTag("host_header")
                ) { Text("Header") }
            },
            hero = { mod ->
                Box(
                    modifier = mod
                        .fillMaxSize()
                        .testTag("host_hero")
                ) { Text("Hero") }
            },
            prayerCards = { mod ->
                Box(
                    modifier = mod
                        .fillMaxSize()
                        .testTag("host_cards")
                ) { Text("Cards") }
            }
        )

        var frame by mutableStateOf(
            Frame(
                ClassicTheme,
                ScheduleThemeState(
                    host = ScheduleHost.SALATSIGN,
                    prayerTimesDay = sampleDay(),
                    isViewingToday = true,
                    strikePrayer = null,
                    is24HourFormat = false,
                    showArabicPrayerNames = true,
                    isDarkTheme = true,
                    appLanguage = AppLanguage.EN,
                    cityName = "Brisbane",
                    zoneId = "Australia/Brisbane"
                )
            )
        )

        composeTestRule.setContent {
            val isDark = ScheduleThemeRegistry.resolveEffectiveDarkTheme(frame.theme, frame.state.isDarkTheme)
            val scheme = ScheduleThemeRegistry.resolveColorScheme(frame.theme, isDark)
            SalatSignTheme(isDark = isDark, colorScheme = scheme) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scheme.background)
                ) {
                    frame.theme.Render(
                        state = frame.state,
                        slots = dummySlots,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        for (theme in ScheduleThemeRegistry.all) {
            for (host in theme.supportedHosts) {
                val brightnessOptions = if (theme.lightColors != null) listOf(true, false) else listOf(true)
                for (isDark in brightnessOptions) {
                    val scenarios = buildList {
                        // Loading (null day)
                        add(
                            ScheduleThemeState(
                                host = host,
                                prayerTimesDay = null,
                                isViewingToday = true,
                                strikePrayer = null,
                                is24HourFormat = false,
                                showArabicPrayerNames = true,
                                isDarkTheme = isDark,
                                appLanguage = AppLanguage.EN,
                                cityName = "Brisbane",
                                zoneId = "Australia/Brisbane"
                            )
                        )
                        // Today / next prayer
                        add(
                            ScheduleThemeState(
                                host = host,
                                prayerTimesDay = sampleDay(isFriday = false, withIqamah = host == ScheduleHost.SALATSIGN),
                                isViewingToday = true,
                                strikePrayer = null,
                                is24HourFormat = false,
                                showArabicPrayerNames = true,
                                isDarkTheme = isDark,
                                appLanguage = AppLanguage.EN,
                                cityName = "Brisbane",
                                zoneId = "Australia/Brisbane"
                            )
                        )
                        // Strike state
                        add(
                            ScheduleThemeState(
                                host = host,
                                prayerTimesDay = sampleDay(),
                                isViewingToday = true,
                                strikePrayer = Prayer.MAGRIB,
                                is24HourFormat = true,
                                showArabicPrayerNames = true,
                                isDarkTheme = isDark,
                                appLanguage = AppLanguage.ID,
                                cityName = "Jakarta",
                                zoneId = "Asia/Jakarta"
                            )
                        )
                        if (host == ScheduleHost.SALATSCHEDULE) {
                            add(
                                ScheduleThemeState(
                                    host = host,
                                    prayerTimesDay = sampleDay(),
                                    isViewingToday = false,
                                    strikePrayer = null,
                                    is24HourFormat = false,
                                    showArabicPrayerNames = true,
                                    isDarkTheme = isDark,
                                    appLanguage = AppLanguage.EN,
                                    cityName = "Brisbane",
                                    zoneId = "Australia/Brisbane"
                                )
                            )
                        } else {
                            // Friday with Jumu'ah sittings + Iqamah
                            add(
                                ScheduleThemeState(
                                    host = host,
                                    prayerTimesDay = sampleDay(isFriday = true, withIqamah = true),
                                    isViewingToday = true,
                                    strikePrayer = null,
                                    is24HourFormat = false,
                                    showArabicPrayerNames = true,
                                    isDarkTheme = isDark,
                                    appLanguage = AppLanguage.EN,
                                    cityName = "Brisbane",
                                    zoneId = "Australia/Brisbane",
                                    mosqueName = "Sample Mosque"
                                )
                            )
                        }
                    }

                    for (state in scenarios) {
                        frame = Frame(theme, state)
                        composeTestRule.waitForIdle()
                        if (host == ScheduleHost.SALATSCHEDULE) {
                            composeTestRule.onNodeWithTag("host_header").assertIsDisplayed()
                        }
                    }
                }
            }
        }
    }
}
