// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.themes

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.github.takahirom.roborazzi.captureRoboImage
import com.salatsign.tv.data.model.AppLanguage
import com.salatsign.tv.data.model.MosqueFontPreset
import com.salatsign.tv.data.model.MosqueIconPreset
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerTimeItem
import com.salatsign.tv.data.model.PrayerTimesDay
import com.salatsign.tv.ui.common.LiveClockHeader
import com.salatsign.tv.ui.common.LocalLiveClockOverride
import com.salatsign.tv.ui.common.PrayerCardsRow
import com.salatsign.tv.ui.common.overscanPadding
import com.salatsign.tv.ui.theme.SalatSignTheme
import com.salatsign.tv.ui.theme.TvTypography
import com.salatsign.tv.ui.themes.catalog.ClassicTheme
import com.salatsign.tv.ui.themes.contract.ScheduleHost
import com.salatsign.tv.ui.themes.contract.ScheduleTheme
import com.salatsign.tv.ui.themes.contract.ScheduleThemeSlots
import com.salatsign.tv.ui.themes.contract.ScheduleThemeState
import org.junit.Assume
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/**
 * Opt-in 1080p PNG preview generator for every registered schedule theme.
 * Skipped during normal CI tests; run with:
 * `./gradlew :core-tv-ui:testDebugUnitTest --tests "*ScheduleThemePreviewTest*" -PgenerateThemePreviews=true`
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [34],
    application = Application::class,
    qualifiers = "w960dp-h540dp-land-television-xhdpi-notouch-dpad"
)
class ScheduleThemePreviewTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleDay(): PrayerTimesDay {
        val date = LocalDate.of(2026, 12, 22)
        val maghrib = PrayerTimeItem(Prayer.MAGRIB, LocalTime.of(18, 43), isActive = true, iqamahMinutesAfter = 10)
        val isha = PrayerTimeItem(Prayer.ISYA, LocalTime.of(20, 10), isNext = true, iqamahMinutesAfter = 15)
        return PrayerTimesDay(
            date = date,
            hijriDate = "14 Rajab 1448 H",
            gregorianDate = "Tuesday, 22 December 2026",
            prayers = listOf(
                PrayerTimeItem(Prayer.SUBUH, LocalTime.of(3, 17), iqamahMinutesAfter = 20),
                PrayerTimeItem(Prayer.ZUHUR, LocalTime.of(11, 47), iqamahMinutesAfter = 15),
                PrayerTimeItem(Prayer.ASHR, LocalTime.of(15, 15), iqamahMinutesAfter = 15),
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
    fun generateThemePreviews() {
        Assume.assumeTrue(System.getProperty("generateThemePreviews") == "true")
        val outDir = File("build/outputs/theme-previews").apply { mkdirs() }
        val day = sampleDay()

        data class PreviewFrame(val theme: ScheduleTheme, val host: ScheduleHost, val isDark: Boolean)

        var frame by mutableStateOf(PreviewFrame(ClassicTheme, ScheduleHost.SALATSIGN, true))

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            val isDark = ScheduleThemeRegistry.resolveEffectiveDarkTheme(frame.theme, frame.isDark)
            val scheme = ScheduleThemeRegistry.resolveColorScheme(frame.theme, isDark)
            val isMosque = frame.host == ScheduleHost.SALATSIGN
            CompositionLocalProvider(LocalLiveClockOverride provides LocalTime.of(19, 40)) {
                SalatSignTheme(isDark = isDark, colorScheme = scheme) {
                    val state = ScheduleThemeState(
                        host = frame.host,
                        prayerTimesDay = day,
                        isViewingToday = true,
                        strikePrayer = null,
                        is24HourFormat = false,
                        showArabicPrayerNames = true,
                        isDarkTheme = isDark,
                        appLanguage = AppLanguage.EN,
                        cityName = "Brisbane",
                        zoneId = "Australia/Brisbane",
                        mosqueName = if (isMosque) "Masjid Al-Noor" else "",
                        mosqueSubtitle = if (isMosque) "Community Mosque" else ""
                    )
                    val slots = ScheduleThemeSlots(
                        header = { mod ->
                            LiveClockHeader(
                                isMosqueSignage = isMosque,
                                gregorianDate = day.gregorianDate,
                                hijriDate = day.hijriDate,
                                cityName = "Brisbane",
                                zoneId = "Australia/Brisbane",
                                mosqueName = if (isMosque) "Masjid Al-Noor" else "",
                                mosqueSubtitle = if (isMosque) "Community Mosque" else "",
                                mosqueIconPreset = MosqueIconPreset.DOME_CRESCENT,
                                mosqueFontPreset = MosqueFontPreset.MODERN_SANS,
                                isViewingToday = true,
                                is24HourFormat = false,
                                modifier = mod
                            )
                        },
                        hero = { mod ->
                            val shape = RoundedCornerShape(20.dp)
                            Box(
                                modifier = mod
                                    .clip(shape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, shape)
                                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), shape)
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "NEXT PRAYER",
                                        style = TvTypography.BodyLabel.copy(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    )
                                    Text(
                                        text = "Isha • 8:10 pm",
                                        style = TvTypography.HeaderTitle.copy(
                                            fontSize = 36.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    )
                                    Text(
                                        text = "00:30:00",
                                        style = TvTypography.CountdownText.copy(
                                            fontSize = 44.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
                            }
                        },
                        prayerCards = { mod ->
                            PrayerCardsRow(
                                prayers = day.prayers,
                                sunriseTime = day.formattedSunrise(false),
                                is24HourFormat = false,
                                showArabicPrayerNames = true,
                                isMosqueSignage = isMosque,
                                modifier = mod
                            )
                        }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .overscanPadding()
                    ) {
                        frame.theme.Render(state = state, slots = slots, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }

        for (theme in ScheduleThemeRegistry.all) {
            for (host in theme.supportedHosts) {
                val brightnessOptions = if (theme.lightColors != null) listOf(true, false) else listOf(true)
                for (isDark in brightnessOptions) {
                    val hostSlug = host.name.lowercase()
                    val modeSlug = if (isDark) "dark" else "light"
                    frame = PreviewFrame(theme, host, isDark)
                    composeTestRule.runOnIdle {}
                    composeTestRule.mainClock.advanceTimeByFrame()
                    composeTestRule.waitForIdle()
                    composeTestRule.onRoot().captureRoboImage(File(outDir, "${theme.id}_${hostSlug}_$modeSlug.png"))
                }
            }
        }
    }
}
