// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatschedule.tv.ui.home

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerTimeItem
import com.salatsign.tv.data.model.PrayerTimesDay
import com.salatsign.tv.ui.common.LocalLiveClockOverride
import com.salatsign.tv.ui.theme.SalatSignTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/**
 * JVM 1080p Android TV screenshot regression tests using Roborazzi (Now in Android pattern).
 * Record baselines: ./gradlew :app-salatschedule:recordRoborazziDebug
 * Verify baselines: ./gradlew :app-salatschedule:verifyRoborazziDebug
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [34],
    application = Application::class,
    qualifiers = "w960dp-h540dp-land-television-xhdpi-notouch-dpad"
)
class SalatScheduleScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleUiState(): HomeUiState {
        val date = LocalDate.of(2026, 6, 15)
        val zuhur = PrayerTimeItem(Prayer.ZUHUR, LocalTime.of(12, 0), isNext = true)
        val subuh = PrayerTimeItem(Prayer.SUBUH, LocalTime.of(5, 25))
        val day = PrayerTimesDay(
            date = date,
            hijriDate = "29 Dhu al-Hijjah 1447 AH",
            gregorianDate = "Monday, 15 June 2026",
            prayers = listOf(
                subuh,
                zuhur,
                PrayerTimeItem(Prayer.ASHR, LocalTime.of(14, 45)),
                PrayerTimeItem(Prayer.MAGRIB, LocalTime.of(17, 10)),
                PrayerTimeItem(Prayer.ISYA, LocalTime.of(18, 35))
            ),
            sunrise = LocalTime.of(6, 55),
            nextPrayer = zuhur,
            activePrayer = subuh,
            secondsUntilNext = 3600L
        )
        return HomeUiState(
            selectedDate = date,
            isViewingToday = false,
            prayerTimesDay = day,
            settings = AppSettings(
                cityName = "Sydney",
                zoneId = "Australia/Sydney",
                showNextEventOnHome = false
            )
        )
    }

    private val crossPlatformOptions = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.03f)
    )

    @Test
    fun homeScreenDark1080pTv() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLiveClockOverride provides LocalTime.of(10, 30)) {
                SalatSignTheme(isDark = true) {
                    HomeScreen(
                        uiState = sampleUiState(),
                        onPreviousDay = {},
                        onNextDay = {},
                        onTodayClick = {},
                        onOpenCalendar = {},
                        onOpenSettings = {}
                    )
                }
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onRoot().captureRoboImage(roborazziOptions = crossPlatformOptions)
    }

    @Test
    fun homeScreenLight1080pTv() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLiveClockOverride provides LocalTime.of(10, 30)) {
                SalatSignTheme(isDark = false) {
                    HomeScreen(
                        uiState = sampleUiState(),
                        onPreviousDay = {},
                        onNextDay = {},
                        onTodayClick = {},
                        onOpenCalendar = {},
                        onOpenSettings = {}
                    )
                }
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onRoot().captureRoboImage(roborazziOptions = crossPlatformOptions)
    }
}
