// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatschedule.tv

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.salatsign.core.tv.R as CoreR
import com.salatschedule.tv.service.AdhanPlaybackService
import com.salatschedule.tv.service.PrayerAlarmScheduler
import com.salatschedule.tv.ui.calendar.IslamicCalendarScreen
import com.salatschedule.tv.ui.home.HomeScreen
import com.salatschedule.tv.ui.home.HomeViewModel
import com.salatschedule.tv.ui.settings.HomeSettingsScreen
import com.salatschedule.tv.ui.settings.HomeSettingsViewModel
import com.salatschedule.tv.ui.setup.HomeSetupWizardScreen
import com.salatsign.tv.data.repository.LanguageSyncCache
import com.salatsign.tv.ui.common.LocaleHelper
import com.salatsign.tv.ui.common.highlightKeyHintText
import com.salatsign.tv.ui.common.tvSelectableSurfaceBorder
import com.salatsign.tv.ui.common.tvSurfaceScale
import kotlinx.coroutines.delay
import com.salatsign.tv.ui.theme.AccentGold
import com.salatsign.tv.ui.theme.AppLanguageChangeEffect
import com.salatsign.tv.ui.theme.SalatSignTheme
import com.salatsign.tv.ui.theme.TvTypography
import com.salatsign.tv.ui.theme.rememberResolvedDarkTheme

/**
 * SalatSchedule MainActivity — Interactive Home Prayer Times TV experience.
 * Supports D-pad date navigation, 15-minute pre-prayer reminders, and exact-time Adhan audio.
 */
class MainActivity : ComponentActivity() {

    private val homeViewModel: HomeViewModel by viewModels {
        (application as SalatScheduleApp).container.homeViewModelFactory
    }
    private val settingsViewModel: HomeSettingsViewModel by viewModels {
        (application as SalatScheduleApp).container.homeSettingsViewModelFactory
    }

    private val isSettingsOpen = mutableStateOf(false)
    private val isCalendarOpen = mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Permission granted or denied; graceful fallback */ }

    override fun attachBaseContext(newBase: Context) {
        val language = LanguageSyncCache.getLanguage(newBase)
        super.attachBaseContext(LocaleHelper.wrap(newBase, language))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("is_settings_open", isSettingsOpen.value)
        outState.putBoolean("is_calendar_open", isCalendarOpen.value)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            isSettingsOpen.value = savedInstanceState.getBoolean("is_settings_open", false)
            isCalendarOpen.value = savedInstanceState.getBoolean("is_calendar_open", false)
        }

        // Request POST_NOTIFICATIONS on Android 13+ for 15-min reminders & Adhan playback notifications
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val appliedLanguage = LanguageSyncCache.getLanguage(this)

        setContent {
            val loadedSettings by settingsViewModel.loadedSettings.collectAsStateWithLifecycle()
            val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
            val hydratedSettings = loadedSettings

            if (hydratedSettings == null || (hydratedSettings.isSetupCompleted && homeUiState.prayerTimesDay == null)) {
                SalatSignTheme(isDark = true) {
                    com.salatsign.tv.ui.common.AppLaunchLoadingScreen(
                        appIconRes = com.salatschedule.tv.R.drawable.ic_launcher_foreground
                    )
                }
            } else {
                AppLanguageChangeEffect(
                    appliedLanguage = appliedLanguage,
                    currentLanguage = hydratedSettings.appLanguage,
                    onLanguageChanged = { recreate() }
                )

                val resolvedDark = rememberResolvedDarkTheme(
                    themeMode = hydratedSettings.themeMode,
                    prayerTimesDay = homeUiState.prayerTimesDay,
                    zoneId = hydratedSettings.zoneId
                )
                val activeTheme = com.salatsign.tv.ui.themes.ScheduleThemeRegistry.resolve(
                    hydratedSettings.scheduleThemeId,
                    com.salatsign.tv.ui.themes.contract.ScheduleHost.SALATSCHEDULE
                )
                val isDark = com.salatsign.tv.ui.themes.ScheduleThemeRegistry.resolveEffectiveDarkTheme(activeTheme, resolvedDark)
                val colorScheme = com.salatsign.tv.ui.themes.ScheduleThemeRegistry.resolveColorScheme(activeTheme, isDark)

                SalatSignTheme(isDark = isDark, colorScheme = colorScheme) {
                    SalatScheduleMainContent(
                        settings = hydratedSettings,
                        homeUiState = homeUiState,
                        homeViewModel = homeViewModel,
                        settingsViewModel = settingsViewModel,
                        isSettingsOpen = isSettingsOpen.value,
                        isCalendarOpen = isCalendarOpen.value,
                        onOpenSettings = {
                            isCalendarOpen.value = false
                            isSettingsOpen.value = true
                        },
                        onCloseSettings = { isSettingsOpen.value = false },
                        onOpenCalendar = {
                            isSettingsOpen.value = false
                            isCalendarOpen.value = true
                        },
                        onCloseCalendar = { isCalendarOpen.value = false },
                        onStopAdhan = { stopAdhan() },
                        onExitApp = { finish() }
                    )
                }
            }
        }
    }

    private fun stopAdhan() {
        val stopIntent = Intent(this, AdhanPlaybackService::class.java).apply {
            action = PrayerAlarmScheduler.ACTION_STOP_ADHAN
        }
        startService(stopIntent)
    }

    @android.annotation.SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Immediate remote stop control while Adhan is playing (MT-1.4 Procedure B)
        // Back button is handled via OnBackPressedDispatcher (BackHandler) for Android 16+ predictive back.
        if (AdhanPlaybackService.isPlaying.value && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_MEDIA_STOP -> {
                    stopAdhan()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun SalatScheduleMainContent(
    settings: com.salatsign.tv.data.model.AppSettings,
    homeUiState: com.salatschedule.tv.ui.home.HomeUiState,
    homeViewModel: HomeViewModel,
    settingsViewModel: HomeSettingsViewModel,
    isSettingsOpen: Boolean,
    isCalendarOpen: Boolean,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onOpenCalendar: () -> Unit,
    onCloseCalendar: () -> Unit,
    onStopAdhan: () -> Unit,
    onExitApp: () -> Unit
) {
    val isAdhanPlaying by AdhanPlaybackService.isPlaying.collectAsStateWithLifecycle()
    var showExitHint by remember { mutableStateOf(false) }

    LaunchedEffect(showExitHint) {
        if (showExitHint) {
            delay(2500L)
            showExitHint = false
        }
    }

    when {
        isAdhanPlaying -> BackHandler { onStopAdhan() }

        isSettingsOpen -> BackHandler { onCloseSettings() }

        isCalendarOpen -> BackHandler { onCloseCalendar() }

        settings.isSetupCompleted -> BackHandler {
            if (showExitHint) {
                onExitApp()
            } else {
                showExitHint = true
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            !settings.isSetupCompleted -> {
                HomeSetupWizardScreen(
                    settings = settings,
                    onSetAppLanguage = { settingsViewModel.setAppLanguage(it) },
                    onSelectCity = { settingsViewModel.selectCity(it) },
                    onSetCalculationMethod = { settingsViewModel.setCalculationMethod(it) },
                    onSetMadhab = { settingsViewModel.setMadhab(it) },
                    onTogglePrePrayerReminder = { settingsViewModel.togglePrePrayerReminder(it) },
                    onTogglePrayerTimeNotification = { settingsViewModel.togglePrayerTimeNotification(it) },
                    onCompleteSetup = { settingsViewModel.completeSetup() }
                )
            }

            isSettingsOpen -> {
                HomeSettingsScreen(
                    settings = settings,
                    onSetThemeMode = { settingsViewModel.setThemeMode(it) },
                    onSetScheduleThemeId = { settingsViewModel.setScheduleThemeId(it) },
                    onSelectCity = { settingsViewModel.selectCity(it) },
                    onSetCalculationMethod = { settingsViewModel.setCalculationMethod(it) },
                    onSetMadhab = { settingsViewModel.setMadhab(it) },
                    onSetHighLatitudeRule = { settingsViewModel.setHighLatitudeRule(it) },
                    onSetPrayerOffset = { prayer, mins -> settingsViewModel.setPrayerOffset(prayer, mins) },
                    onSetSunriseOffset = { mins -> settingsViewModel.setSunriseOffset(mins) },
                    onSetHijriOffset = { settingsViewModel.setHijriOffset(it) },
                    onSetHijriChangeAtMidnight = { settingsViewModel.setHijriChangeAtMidnight(it) },
                    onTogglePrePrayerReminder = { settingsViewModel.togglePrePrayerReminder(it) },
                    onTogglePrayerTimeNotification = { settingsViewModel.togglePrayerTimeNotification(it) },
                    onSetAdhanAudio = { prayer, option -> settingsViewModel.setAdhanAudio(prayer, option) },
                    onSetCustomAdhan = { prayer, file, name -> settingsViewModel.setCustomAdhan(prayer, file, name) },
                    onSetAppLanguage = { settingsViewModel.setAppLanguage(it) },
                    onSet24HourFormat = { settingsViewModel.set24HourFormat(it) },
                    onSetShowArabicPrayerNames = { settingsViewModel.setShowArabicPrayerNames(it) },
                    onSetShowStrikeHighlight = { settingsViewModel.setShowStrikeHighlight(it) },
                    onToggleIslamicEvent = { settingsViewModel.toggleIslamicEvent(it) },
                    onSetShowNextEventOnHome = { settingsViewModel.setShowNextEventOnHome(it) },
                    onSetScreensaverScheduleEnabled = { settingsViewModel.setScreensaverScheduleEnabled(it) },
                    onSetScreensaverCalendarEnabled = { settingsViewModel.setScreensaverCalendarEnabled(it) },
                    onSetScreensaverQuranEnabled = { settingsViewModel.setScreensaverQuranEnabled(it) },
                    onSetScreensaverScheduleDuration = { settingsViewModel.setScreensaverScheduleDurationSeconds(it) },
                    onSetScreensaverCalendarDuration = { settingsViewModel.setScreensaverCalendarDurationSeconds(it) },
                    onSetScreensaverCalendarFirst = { settingsViewModel.setScreensaverCalendarFirst(it) },
                    onRestartSetupWizard = {
                        onCloseSettings()
                        settingsViewModel.restartSetupWizard()
                    },
                    onBack = onCloseSettings
                )
            }

            isCalendarOpen -> {
                IslamicCalendarScreen(
                    settings = settings,
                    onBack = onCloseCalendar
                )
            }

            else -> {
                HomeScreen(
                    uiState = homeUiState,
                    onPreviousDay = { homeViewModel.previousDay() },
                    onNextDay = { homeViewModel.nextDay() },
                    onTodayClick = { homeViewModel.resetToToday() },
                    onOpenCalendar = onOpenCalendar,
                    onOpenSettings = onOpenSettings,
                    isAdhanPlaying = isAdhanPlaying,
                    onStopAdhan = onStopAdhan
                )
            }
        }

        val showInlineStopAdhan = !isSettingsOpen &&
            !isCalendarOpen &&
            homeUiState.isViewingToday &&
            homeUiState.activeStrikePrayer != null

        if (isAdhanPlaying && !showInlineStopAdhan) {
            val colorScheme = MaterialTheme.colorScheme
            val stopBtnShape = RoundedCornerShape(10.dp)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
                    .background(colorScheme.surfaceVariant.copy(alpha = 0.96f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = colorScheme.secondary,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = stringResource(CoreR.string.notif_channel_adhan_name),
                    style = TvTypography.CardTitle.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                )
                Surface(
                    onClick = onStopAdhan,
                    shape = ClickableSurfaceDefaults.shape(stopBtnShape),
                    scale = tvSurfaceScale(1.03f),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color(0xFFDC2626),
                        focusedContainerColor = Color(0xFFDC2626),
                        contentColor = Color.White,
                        focusedContentColor = Color.White
                    ),
                    border = tvSelectableSurfaceBorder(selected = false, shape = stopBtnShape)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(CoreR.string.notif_adhan_stop_action),
                            style = TvTypography.ButtonText.copy(fontSize = 16.sp, color = Color.White)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showExitHint && !isAdhanPlaying && !isSettingsOpen && !isCalendarOpen,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(250)),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(300)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp)
        ) {
            val rawExitText = stringResource(R.string.salatschedule_press_back_exit_toast)
            Row(
                modifier = Modifier
                    .background(Color(0xFF151B18).copy(alpha = 0.94f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = null,
                    tint = Color(0xFFD1D5DB),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = highlightKeyHintText(
                        text = rawExitText,
                        keywords = listOf("Back", "Kembali"),
                        highlightColor = AccentGold
                    ),
                    style = TvTypography.BodyLabel.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF3F4F6)
                    )
                )
            }
        }
    }
}
