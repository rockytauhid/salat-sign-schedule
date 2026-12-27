// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv

import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.salatsign.tv.data.repository.LanguageSyncCache
import com.salatsign.tv.ui.common.LocaleHelper
import com.salatsign.tv.ui.common.PinDialog
import com.salatsign.tv.ui.common.PinDialogMode
import com.salatsign.tv.ui.mosque.MosqueSignageScreen
import com.salatsign.tv.ui.mosque.MosqueSlideshowViewModel
import com.salatsign.tv.ui.settings.MosqueSettingsScreen
import com.salatsign.tv.ui.settings.MosqueSettingsViewModel
import com.salatsign.tv.ui.setup.MosqueSetupWizardScreen
import com.salatsign.tv.ui.theme.AppLanguageChangeEffect
import com.salatsign.tv.ui.theme.SalatSignTheme
import com.salatsign.tv.ui.theme.rememberResolvedDarkTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * SalatSign MainActivity — Strictly silent Mosque Digital Signage TV experience.
 * Always keeps screen on (FLAG_KEEP_SCREEN_ON) and protects Settings with Admin PIN.
 */
class MainActivity : ComponentActivity() {

    private val mosqueViewModel: MosqueSlideshowViewModel by viewModels {
        (application as SalatSignApp).container.mosqueSlideshowViewModelFactory
    }
    private val settingsViewModel: MosqueSettingsViewModel by viewModels {
        (application as SalatSignApp).container.mosqueSettingsViewModelFactory
    }

    private var dpadCenterHoldJob: Job? = null
    private var backHoldJob: Job? = null
    private var ignoreNextConfirmKeyUp = false
    private val isSettingsOpen = mutableStateOf(false)
    private val isPinDialogOpen = mutableStateOf(false)
    private val adminHintTrigger = mutableLongStateOf(0L)
    private val exitHintTrigger = mutableLongStateOf(0L)
    private val okHoldSecondsRemaining = mutableIntStateOf(0)
    private val backHoldSecondsRemaining = mutableIntStateOf(0)

    override fun attachBaseContext(newBase: Context) {
        val language = LanguageSyncCache.getLanguage(newBase)
        super.attachBaseContext(LocaleHelper.wrap(newBase, language))
    }

    private fun clearHoldAndHintState() {
        dpadCenterHoldJob?.cancel()
        dpadCenterHoldJob = null
        backHoldJob?.cancel()
        backHoldJob = null
        okHoldSecondsRemaining.intValue = 0
        backHoldSecondsRemaining.intValue = 0
        adminHintTrigger.longValue = 0L
        exitHintTrigger.longValue = 0L
    }

    private fun requestOpenSettings() {
        clearHoldAndHintState()
        isPinDialogOpen.value = true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("is_settings_open", isSettingsOpen.value)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            isSettingsOpen.value = savedInstanceState.getBoolean("is_settings_open", false)
        }

        val appliedLanguage = LanguageSyncCache.getLanguage(this)

        setContent {
            val loadedSettings by settingsViewModel.loadedSettings.collectAsStateWithLifecycle()
            val mosqueUiState by mosqueViewModel.uiState.collectAsStateWithLifecycle()
            val view = LocalView.current

            // Always keep screen awake for Mosque Digital Signage (even during initial hydration)
            DisposableEffect(Unit) {
                val window = (view.context as? ComponentActivity)?.window
                window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                onDispose {
                    window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            val hydratedSettings = loadedSettings
            if (hydratedSettings == null || (hydratedSettings.isSetupCompleted && mosqueUiState.prayerTimesDay == null)) {
                SalatSignTheme(isDark = true) {
                    com.salatsign.tv.ui.common.AppLaunchLoadingScreen(
                        appIconRes = com.salatsign.tv.R.drawable.ic_launcher_foreground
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
                    prayerTimesDay = mosqueUiState.prayerTimesDay,
                    zoneId = hydratedSettings.zoneId
                )
                val activeTheme = com.salatsign.tv.ui.themes.ScheduleThemeRegistry.resolve(
                    hydratedSettings.scheduleThemeId,
                    com.salatsign.tv.ui.themes.contract.ScheduleHost.SALATSIGN
                )
                val isDark = com.salatsign.tv.ui.themes.ScheduleThemeRegistry.resolveEffectiveDarkTheme(activeTheme, resolvedDark)
                val colorScheme = com.salatsign.tv.ui.themes.ScheduleThemeRegistry.resolveColorScheme(activeTheme, isDark)

                SalatSignTheme(isDark = isDark, colorScheme = colorScheme) {
                    SalatSignMainContent(
                        settings = hydratedSettings,
                        mosqueUiState = mosqueUiState,
                        mosqueViewModel = mosqueViewModel,
                        settingsViewModel = settingsViewModel,
                        isSettingsOpen = isSettingsOpen.value,
                        isPinDialogOpen = isPinDialogOpen.value,
                        adminHintTrigger = adminHintTrigger.longValue,
                        exitHintTrigger = exitHintTrigger.longValue,
                        okHoldSecondsRemaining = okHoldSecondsRemaining.intValue,
                        backHoldSecondsRemaining = backHoldSecondsRemaining.intValue,
                        onRequestOpenSettings = { requestOpenSettings() },
                        onOpenSettingsDirect = {
                            clearHoldAndHintState()
                            isSettingsOpen.value = true
                        },
                        onCloseSettings = {
                            clearHoldAndHintState()
                            isSettingsOpen.value = false
                        },
                        onClosePinDialog = {
                            clearHoldAndHintState()
                            isPinDialogOpen.value = false
                        },
                        onTriggerExitHint = { exitHintTrigger.longValue = System.currentTimeMillis() }
                    )
                }
            }
        }
    }

    @android.annotation.SuppressLint("RestrictedApi", "GestureBackNavigation")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (ignoreNextConfirmKeyUp &&
            (event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                event.keyCode == KeyEvent.KEYCODE_ENTER ||
                event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)
        ) {
            if (event.action == KeyEvent.ACTION_UP) {
                ignoreNextConfirmKeyUp = false
                return true
            }
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount > 0) {
                return true
            }
            ignoreNextConfirmKeyUp = false
        }

        val settings = settingsViewModel.loadedSettings.value ?: return super.dispatchKeyEvent(event)

        // When signage screen is live (not in wizard, settings, or PIN dialog)
        if (settings.isSetupCompleted && !isSettingsOpen.value && !isPinDialogOpen.value) {
            if (event.keyCode == KeyEvent.KEYCODE_MENU && event.action == KeyEvent.ACTION_DOWN) {
                requestOpenSettings()
                return true
            }

            if (event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    dpadCenterHoldJob?.cancel()
                    backHoldJob?.cancel()
                    backHoldSecondsRemaining.intValue = 0
                    dpadCenterHoldJob = lifecycleScope.launch {
                        for (sec in 3 downTo 1) {
                            okHoldSecondsRemaining.intValue = sec
                            delay(1000)
                        }
                        okHoldSecondsRemaining.intValue = 0
                        dpadCenterHoldJob = null
                        ignoreNextConfirmKeyUp = true
                        requestOpenSettings()
                    }
                    return true
                } else if (event.action == KeyEvent.ACTION_UP) {
                    val wasStillPending = dpadCenterHoldJob?.isActive == true
                    dpadCenterHoldJob?.cancel()
                    dpadCenterHoldJob = null
                    okHoldSecondsRemaining.intValue = 0
                    if (wasStillPending) {
                        adminHintTrigger.longValue = System.currentTimeMillis()
                    }
                    return true
                }
            }

            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    backHoldJob?.cancel()
                    dpadCenterHoldJob?.cancel()
                    okHoldSecondsRemaining.intValue = 0
                    backHoldJob = lifecycleScope.launch {
                        for (sec in 3 downTo 1) {
                            backHoldSecondsRemaining.intValue = sec
                            delay(1000)
                        }
                        backHoldSecondsRemaining.intValue = 0
                        backHoldJob = null
                        finish()
                    }
                    return true
                } else if (event.action == KeyEvent.ACTION_DOWN) {
                    return true
                } else if (event.action == KeyEvent.ACTION_UP) {
                    val wasStillPending = backHoldJob?.isActive == true
                    backHoldJob?.cancel()
                    backHoldJob = null
                    backHoldSecondsRemaining.intValue = 0
                    if (wasStillPending) {
                        exitHintTrigger.longValue = System.currentTimeMillis()
                    }
                    return true
                }
            }

            if (event.action == KeyEvent.ACTION_DOWN && (
                    event.keyCode == KeyEvent.KEYCODE_DPAD_UP ||
                    event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
                    event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
                    event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                )
            ) {
                adminHintTrigger.longValue = System.currentTimeMillis()
                return true
            }
        }

        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        super.onDestroy()
        dpadCenterHoldJob?.cancel()
        backHoldJob?.cancel()
    }
}

@Composable
private fun SalatSignMainContent(
    settings: com.salatsign.tv.data.model.AppSettings,
    mosqueUiState: com.salatsign.tv.ui.mosque.MosqueSignageUiState,
    mosqueViewModel: MosqueSlideshowViewModel,
    settingsViewModel: MosqueSettingsViewModel,
    isSettingsOpen: Boolean,
    isPinDialogOpen: Boolean,
    adminHintTrigger: Long,
    exitHintTrigger: Long,
    okHoldSecondsRemaining: Int,
    backHoldSecondsRemaining: Int,
    onRequestOpenSettings: () -> Unit,
    onOpenSettingsDirect: () -> Unit,
    onCloseSettings: () -> Unit,
    onClosePinDialog: () -> Unit,
    onTriggerExitHint: () -> Unit = {}
) {
    val slideContainer by settingsViewModel.slides.collectAsStateWithLifecycle()
    val slideLimitError by settingsViewModel.slideLimitError.collectAsStateWithLifecycle()
    val isPhoneControllerRunning by settingsViewModel.isPhoneControllerRunning.collectAsStateWithLifecycle()
    val phoneControllerUrl by settingsViewModel.phoneControllerUrl.collectAsStateWithLifecycle()
    val view = LocalView.current
    val app = view.context.applicationContext as? SalatSignApp
    val pairedDeviceNotice by (app?.lastPairedDeviceNotice?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) })

    LaunchedEffect(pairedDeviceNotice) {
        if (pairedDeviceNotice != null) {
            delay(6_000L)
            app?.clearPairedDeviceNotice()
        }
    }

    when {
        isSettingsOpen -> BackHandler { onCloseSettings() }
        isPinDialogOpen -> BackHandler { onClosePinDialog() }
        settings.isSetupCompleted -> BackHandler { onTriggerExitHint() }
    }

    when {
        !settings.isSetupCompleted -> {
            MosqueSetupWizardScreen(
                settings = settings,
                onSetAppLanguage = { settingsViewModel.setAppLanguage(it) },
                onSelectCity = { settingsViewModel.selectCity(it) },
                onSetCalculationMethod = { settingsViewModel.setCalculationMethod(it) },
                onSetMadhab = { settingsViewModel.setMadhab(it) },
                onSetMosqueName = { settingsViewModel.setMosqueName(it) },
                onSetMosqueSubtitle = { settingsViewModel.setMosqueSubtitle(it) },
                onSelectMosqueIcon = { settingsViewModel.setMosqueIconPreset(it) },
                onSetJumuahMode = { settingsViewModel.setJumuahMode(it) },
                onSetJumuahTimes = { settingsViewModel.setJumuahTimes(it) },
                onCompleteSetup = { settingsViewModel.completeSetup() }
            )
        }

        isSettingsOpen -> {
            MosqueSettingsScreen(
                settings = settings,
                slides = slideContainer.slides,
                onSetThemeMode = { settingsViewModel.setThemeMode(it) },
                onSetScheduleThemeId = { settingsViewModel.setScheduleThemeId(it) },
                onSelectCity = { settingsViewModel.selectCity(it) },
                onSetCalculationMethod = { settingsViewModel.setCalculationMethod(it) },
                onSetMadhab = { settingsViewModel.setMadhab(it) },
                onSetHighLatitudeRule = { settingsViewModel.setHighLatitudeRule(it) },
                onSetPrayerOffset = { prayer, mins -> settingsViewModel.setPrayerOffset(prayer, mins) },
                onSetSunriseOffset = { mins -> settingsViewModel.setSunriseOffset(mins) },
                onSetIqamahOffset = { prayer, mins -> settingsViewModel.setIqamahOffset(prayer, mins) },
                onSetHijriOffset = { settingsViewModel.setHijriOffset(it) },
                onSetHijriChangeAtMidnight = { settingsViewModel.setHijriChangeAtMidnight(it) },
                onSetShowStrikeHighlight = { settingsViewModel.setShowStrikeHighlight(it) },
                onSetMosqueName = { settingsViewModel.setMosqueName(it) },
                onSetMosqueSubtitle = { settingsViewModel.setMosqueSubtitle(it) },
                onSetMosqueIconPreset = { settingsViewModel.setMosqueIconPreset(it) },
                onSetMosqueFontPreset = { settingsViewModel.setMosqueFontPreset(it) },
                onSetScheduleDuration = { settingsViewModel.setScheduleDuration(it) },
                onSetReturnToScheduleAfterEachSlide = { settingsViewModel.setReturnToScheduleAfterEachSlide(it) },
                onMoveRotationSlide = { key, delta -> settingsViewModel.moveRotationSlide(key, delta) },
                onUpdateSlideDuration = { id, secs -> settingsViewModel.updateSlideDuration(id, secs) },
                onAddTextSlide = { title, body, dur, enabled, align, lines -> settingsViewModel.addTextSlide(title, body, dur, enabled, align, lines) },
                onAddImageSlide = { title, imgFile, dur -> settingsViewModel.addImageSlide(title, imgFile, dur) },
                onAddTemplateSlide = { tplId, tplData, dur, enabled -> settingsViewModel.addTemplateSlide(tplId, tplData, dur, enabled) },
                onUpdateTemplateSlide = { existing, tplData, dur -> settingsViewModel.updateTemplateSlide(existing, tplData, dur) },
                onUpdateSlide = { settingsViewModel.updateSlide(it) },
                onToggleSlideEnabled = { settingsViewModel.toggleSlideEnabled(it) },
                onDeleteSlide = { settingsViewModel.deleteSlide(it) },
                onClearSlides = { settingsViewModel.clearSlides() },
                slideLimitError = slideLimitError,
                onClearSlideLimitError = { settingsViewModel.clearSlideLimitError() },
                onSetCustomLogo = { settingsViewModel.setCustomLogo(it) },
                onChangeAdminPin = { settingsViewModel.setAdminPin(it) },
                onDismissDefaultPinPrompt = { settingsViewModel.dismissDefaultPinPrompt() },
                onSetAppLanguage = { settingsViewModel.setAppLanguage(it) },
                onSet24HourFormat = { settingsViewModel.set24HourFormat(it) },
                onSetShowArabicPrayerNames = { settingsViewModel.setShowArabicPrayerNames(it) },
                onSetJumuahMode = { settingsViewModel.setJumuahMode(it) },
                onSetJumuahTimes = { settingsViewModel.setJumuahTimes(it) },
                onSetSilentJumuahEnabled = { settingsViewModel.setSilentJumuahEnabled(it) },
                onSetSilentJumuahLeadMinutes = { settingsViewModel.setSilentJumuahLeadMinutes(it) },
                onSetSilentJumuahDurationMinutes = { settingsViewModel.setSilentJumuahDurationMinutes(it) },
                onSetSilentDailyPrayerConfig = { prayer, cfg -> settingsViewModel.setSilentDailyPrayerConfig(prayer, cfg) },
                onCopySilentSettingsToAllPrayers = { settingsViewModel.copySilentSettingsToAllPrayers(it) },
                onStartManualSilentScreen = { mins ->
                    settingsViewModel.startManualSilentScreen(mins)
                    onCloseSettings()
                },
                onStopManualSilentScreen = { settingsViewModel.stopManualSilentScreen() },
                onSetIslamicCalendarSlideEnabled = { settingsViewModel.setIslamicCalendarSlideEnabled(it) },
                onSetIslamicCalendarSlideDurationSeconds = { settingsViewModel.setIslamicCalendarSlideDurationSeconds(it) },
                onToggleIslamicEvent = { settingsViewModel.toggleIslamicEvent(it) },
                allQuranVerses = remember(settings.appLanguage) { settingsViewModel.getAllQuranVerses() },
                onSetQuranVerseEnabled = { settingsViewModel.setQuranVerseEnabled(it) },
                onSetQuranShowTranslation = { settingsViewModel.setQuranShowTranslation(it) },
                onSetQuranVerseDurationSeconds = { settingsViewModel.setQuranVerseDurationSeconds(it) },
                onRequestPreviewQuranVerse = { settingsViewModel.drawPreviewQuranVerse() },
                isPhoneControllerRunning = isPhoneControllerRunning,
                phoneControllerUrl = phoneControllerUrl,
                onTogglePhoneController = { settingsViewModel.setPhoneControllerEnabled(it) },
                onSetPhoneControllerAlwaysOn = { settingsViewModel.setPhoneControllerAlwaysOn(it) },
                onSetAutoBootEnabled = { settingsViewModel.setAutoBootEnabled(it) },
                onResetAppData = {
                    onCloseSettings()
                    settingsViewModel.resetAppData()
                },
                onGeneratePairingCode = { role -> settingsViewModel.generatePairingCode(role) },
                onCancelPairingCode = { settingsViewModel.cancelPairingCode() },
                onRevokePairedDevice = { settingsViewModel.revokePairedDevice(it) },
                onSetPairedTokenExpiryDays = { settingsViewModel.setPairedTokenExpiryDays(it) },
                onRestartSetupWizard = {
                    onCloseSettings()
                    settingsViewModel.restartSetupWizard()
                },
                onBack = onCloseSettings
            )
        }

        else -> {
            MosqueSignageScreen(
                uiState = mosqueUiState,
                adminHintTrigger = adminHintTrigger,
                exitHintTrigger = exitHintTrigger,
                okHoldSecondsRemaining = okHoldSecondsRemaining,
                backHoldSecondsRemaining = backHoldSecondsRemaining,
                onSkipOverflowQuranVerse = { mosqueViewModel.skipCurrentQuranVerse() },
                onOpenSettings = onRequestOpenSettings
            )
        }
    }

    if (isPinDialogOpen) {
        PinDialog(
            mode = PinDialogMode.VERIFY,
            settings = settings,
            onPinVerified = {
                onClosePinDialog()
                onOpenSettingsDirect()
            },
            onPinFailure = { newAttempts, lockedUntil ->
                settingsViewModel.recordPinFailure(newAttempts, lockedUntil)
            },
            onPinSuccess = {
                settingsViewModel.recordPinSuccess()
            },
            onUpgradePinHash = { verifiedPin ->
                settingsViewModel.setAdminPin(verifiedPin)
            },
            onDismiss = onClosePinDialog
        )
    }

    // Brief on-TV confirmation banner whenever a new phone/browser pairs
    pairedDeviceNotice?.let { device ->
        androidx.compose.foundation.layout.Box(
            modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .padding(top = 32.dp),
            contentAlignment = androidx.compose.ui.Alignment.TopCenter
        ) {
            androidx.tv.material3.Text(
                text = androidx.compose.ui.res.stringResource(R.string.pair_tv_notice, device.deviceName),
                style = com.salatsign.tv.ui.theme.TvTypography.CardTitle.copy(
                    color = androidx.compose.ui.graphics.Color.White
                ),
                modifier = Modifier
                    .background(
                        androidx.compose.ui.graphics.Color(0xE6065F46),
                        androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            )
        }
    }
}
