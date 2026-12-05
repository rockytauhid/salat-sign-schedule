// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.mosque

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.salatsign.tv.data.model.SilentWindowKind
import com.salatsign.tv.ui.theme.SalatSignTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * JVM 1080p Android TV screenshot regression tests using Roborazzi (Now in Android pattern).
 * Record baselines: ./gradlew :app-salatsign:recordRoborazziDebug
 * Verify baselines: ./gradlew :app-salatsign:verifyRoborazziDebug
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [34],
    application = Application::class,
    qualifiers = "w960dp-h540dp-land-television-xhdpi-notouch-dpad"
)
class SalatSignScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val crossPlatformOptions = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.03f)
    )

    @Test
    fun silentScreenJumuah1080pTv() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            SalatSignTheme(isDark = true) {
                SilentScreen(kind = SilentWindowKind.JUMUAH)
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onRoot().captureRoboImage(roborazziOptions = crossPlatformOptions)
    }

    @Test
    fun silentScreenDailyPrayer1080pTv() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            SalatSignTheme(isDark = false) {
                SilentScreen(kind = SilentWindowKind.PRAYER)
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onRoot().captureRoboImage(roborazziOptions = crossPlatformOptions)
    }
}
