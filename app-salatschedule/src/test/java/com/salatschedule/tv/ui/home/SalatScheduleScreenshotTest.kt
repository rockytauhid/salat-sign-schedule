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
        val date = LocalDate.of(2026, 12, 22)
        val maghrib = PrayerTimeItem(Prayer.MAGRIB, LocalTime.of(18, 43))
        val isha = PrayerTimeItem(Prayer.ISYA, LocalTime.of(20, 10), isNext = true)
        val day = PrayerTimesDay(
            date = date,
            hijriDate = "14 Rajab 1448 H",
            gregorianDate = "Tuesday, 22 December 2026",
            prayers = listOf(
                PrayerTimeItem(Prayer.SUBUH, LocalTime.of(3, 17)),
                PrayerTimeItem(Prayer.ZUHUR, LocalTime.of(11, 47)),
                PrayerTimeItem(Prayer.ASHR, LocalTime.of(15, 15)),
                maghrib,
                isha
            ),
            sunrise = LocalTime.of(4, 50),
            nextPrayer = isha,
            activePrayer = maghrib,
            secondsUntilNext = 1800L
        )
        return HomeUiState(
            selectedDate = date,
            isViewingToday = true,
            prayerTimesDay = day,
            settings = AppSettings(
                cityName = "Brisbane",
                zoneId = "Australia/Brisbane",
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
            CompositionLocalProvider(LocalLiveClockOverride provides LocalTime.of(19, 40)) {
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
            CompositionLocalProvider(LocalLiveClockOverride provides LocalTime.of(19, 40)) {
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
