// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.mosque

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.salatsign.core.tv.R
import com.salatsign.tv.ui.theme.LocalIsDarkTheme
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.PrayerTimeItem
import com.salatsign.tv.ui.common.LiveClockHeader
import com.salatsign.tv.ui.common.MosqueEmblemIcon
import com.salatsign.tv.ui.common.getMosqueTitleStyle
import com.salatsign.tv.ui.common.labelRes
import com.salatsign.tv.ui.common.overscanPadding
import com.salatsign.tv.ui.common.PrayerCardsRow
import com.salatsign.tv.ui.common.highlightKeyHintText
import com.salatsign.tv.ui.common.pulsingScale
import com.salatsign.tv.ui.slides.QuranVerseSlide
import com.salatsign.tv.ui.theme.AccentEmerald
import com.salatsign.tv.ui.theme.AccentGold
import com.salatsign.tv.ui.theme.EmeraldLight
import com.salatsign.tv.ui.theme.TvTypography
import com.salatsign.tv.ui.themes.ScheduleThemeRegistry
import com.salatsign.tv.ui.themes.contract.ScheduleHost
import com.salatsign.tv.ui.themes.contract.ScheduleThemeSlots
import com.salatsign.tv.ui.themes.contract.ScheduleThemeState

@Composable
fun MosqueSignageScreen(
    uiState: MosqueSignageUiState,
    adminHintTrigger: Long = 0L,
    exitHintTrigger: Long = 0L,
    okHoldSecondsRemaining: Int = 0,
    backHoldSecondsRemaining: Int = 0,
    onSkipOverflowQuranVerse: () -> Unit = {},
    onOpenSettings: () -> Unit
) {
    val screenFocusRequester = remember { FocusRequester() }
    val colorScheme = MaterialTheme.colorScheme
    var showAdminHint by remember { mutableStateOf(false) }
    var showExitHint by remember { mutableStateOf(false) }
    var noticeNowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    val rawUrgentNotice = uiState.settings.activeUrgentNotice
    LaunchedEffect(rawUrgentNotice) {
        while (rawUrgentNotice != null) {
            noticeNowMillis = System.currentTimeMillis()
            if (!rawUrgentNotice.isActive(noticeNowMillis)) break
            delay(1_000L)
        }
    }
    val activeUrgentNotice = rawUrgentNotice?.takeIf {
        uiState.currentSlideState !is SlideState.SilentScreen && it.isActive(noticeNowMillis)
    }

    LaunchedEffect(Unit) {
        screenFocusRequester.requestFocus()
    }

    LaunchedEffect(adminHintTrigger) {
        if (adminHintTrigger > 0L) {
            showExitHint = false
            showAdminHint = true
            delay(4000L)
            showAdminHint = false
        }
    }

    LaunchedEffect(exitHintTrigger) {
        if (exitHintTrigger > 0L) {
            showAdminHint = false
            showExitHint = true
            delay(4000L)
            showExitHint = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .focusRequester(screenFocusRequester)
            .focusable()
            // Hidden Admin Access: Key.Menu (DPAD_CENTER 3s hold handled at root Activity)
            .onKeyEvent { keyEvent ->
                if (keyEvent.key == Key.Menu && keyEvent.type == KeyEventType.KeyUp) {
                    onOpenSettings()
                    true
                } else {
                    false
                }
            }
    ) {
        Crossfade(
            targetState = uiState.currentSlideState,
            animationSpec = tween(durationMillis = 800),
            label = "mosque_slideshow_crossfade"
        ) { slideState ->
            when (slideState) {
                is SlideState.PrayerSchedule -> {
                    MosqueScheduleView(
                        uiState = uiState
                    )
                }

                is SlideState.AnnouncementImage -> {
                    MosqueAnnouncementView(
                        slide = slideState.slide,
                        uiState = uiState
                    )
                }

                is SlideState.IslamicCalendar -> {
                    IslamicCalendarSlide(
                        rows = slideState.rows,
                        uiState = uiState
                    )
                }

                is SlideState.QuranVerse -> {
                    QuranVerseSlide(
                        verse = slideState.verse,
                        showTranslation = slideState.showTranslation,
                        onOverflowSkip = onSkipOverflowQuranVerse
                    )
                }

                is SlideState.SilentScreen -> {
                    SilentScreen(kind = slideState.kind)
                }
            }
        }

        // Phase 3c: Full-screen Urgent Notice sits above Schedule & Slideshow, but yields to Silent Screen
        if (activeUrgentNotice != null) {
            val remainingSec = ((activeUrgentNotice.expiresAtEpochMillis - noticeNowMillis).coerceAtLeast(0L) + 999L) / 1000L
            UrgentNoticeScreen(
                notice = activeUrgentNotice,
                remainingSeconds = remainingSec
            )
        }

        // Sliding remote-control instruction / hold-countdown banner (neutral low-glare styling, no border)
        val bannerVisible = okHoldSecondsRemaining > 0 || backHoldSecondsRemaining > 0 || showAdminHint || showExitHint
        var lastBannerIsExit by remember { mutableStateOf(false) }
        var lastBannerSeconds by remember { mutableStateOf(3) }

        val activeBannerState: Pair<Boolean, Int>? = when {
            okHoldSecondsRemaining > 0 -> false to okHoldSecondsRemaining
            backHoldSecondsRemaining > 0 -> true to backHoldSecondsRemaining
            showExitHint -> true to 3
            showAdminHint -> false to 3
            else -> null
        }
        if (activeBannerState != null) {
            lastBannerIsExit = activeBannerState.first
            lastBannerSeconds = activeBannerState.second
        }

        val displayIsExit = activeBannerState?.first ?: lastBannerIsExit
        val displaySeconds = activeBannerState?.second ?: lastBannerSeconds

        AnimatedVisibility(
            visible = bannerVisible,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(250)),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(300)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp)
        ) {
            val rawHintText = if (displayIsExit) {
                pluralStringResource(R.plurals.mosque_hold_back_exit_toast, displaySeconds, displaySeconds)
            } else {
                pluralStringResource(R.plurals.mosque_hold_ok_toast, displaySeconds, displaySeconds)
            }
            val keywords = if (displayIsExit) {
                listOf("Back", "Kembali", "زر الرجوع")
            } else {
                listOf("OK", "موافق")
            }
            Row(
                modifier = Modifier
                    .background(Color(0xFF151B18).copy(alpha = 0.94f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (displayIsExit) Icons.AutoMirrored.Filled.ExitToApp else Icons.Default.Settings,
                    contentDescription = null,
                    tint = Color(0xFFD1D5DB),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = highlightKeyHintText(
                        text = rawHintText,
                        keywords = keywords,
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

@Composable
fun MosqueScheduleView(
    uiState: MosqueSignageUiState
) {
    val prayerTimes = uiState.prayerTimesDay
    val colorScheme = MaterialTheme.colorScheme
    val activeTheme = remember(uiState.settings.scheduleThemeId) {
        ScheduleThemeRegistry.resolve(uiState.settings.scheduleThemeId, ScheduleHost.SALATSIGN)
    }
    val state = ScheduleThemeState(
        host = ScheduleHost.SALATSIGN,
        prayerTimesDay = prayerTimes,
        isViewingToday = true,
        strikePrayer = uiState.interruptedActivePrayer,
        is24HourFormat = uiState.settings.is24HourFormat,
        showArabicPrayerNames = uiState.settings.showArabicPrayerNames,
        isDarkTheme = LocalIsDarkTheme.current,
        appLanguage = uiState.settings.appLanguage,
        cityName = uiState.settings.cityName,
        zoneId = uiState.settings.zoneId,
        mosqueName = uiState.settings.mosqueName,
        mosqueSubtitle = uiState.settings.mosqueSubtitle,
        mosqueLogoUri = uiState.settings.mosqueLogoUri
    )
    val slots = ScheduleThemeSlots(
        header = { modifier ->
            // White-Label Header with Custom Mosque Icon & Font Presets
            LiveClockHeader(
                isMosqueSignage = true,
                gregorianDate = prayerTimes?.gregorianDate ?: "",
                hijriDate = prayerTimes?.hijriDate ?: "",
                cityName = uiState.settings.cityName,
                zoneId = uiState.settings.zoneId,
                mosqueName = uiState.settings.mosqueName,
                mosqueSubtitle = uiState.settings.mosqueSubtitle,
                mosqueLogoUri = uiState.settings.mosqueLogoUri,
                mosqueIconPreset = uiState.settings.mosqueIconPreset,
                mosqueFontPreset = uiState.settings.mosqueFontPreset,
                isViewingToday = true,
                is24HourFormat = uiState.settings.is24HourFormat,
                modifier = modifier
            )
        },
        hero = { modifier ->
            if (prayerTimes != null) {
                val nextPrayerItem = prayerTimes.nextPrayer
                if (uiState.interruptedActivePrayer != null) {
                    // Exact-Time Strike Pulsing Banner
                    MosqueActiveStrikeBanner(
                        prayer = prayerTimes.prayers.firstOrNull { it.prayer == uiState.interruptedActivePrayer }
                            ?: prayerTimes.prayers.first(),
                        is24HourFormat = uiState.settings.is24HourFormat,
                        showArabicPrayerNames = uiState.settings.showArabicPrayerNames,
                        modifier = modifier
                    )
                } else if (nextPrayerItem != null) {
                    MosqueNextPrayerBanner(
                        activePrayer = prayerTimes.activePrayer,
                        nextPrayer = nextPrayerItem,
                        countdown = prayerTimes.countdownFormatted,
                        is24HourFormat = uiState.settings.is24HourFormat,
                        showArabicPrayerNames = uiState.settings.showArabicPrayerNames,
                        modifier = modifier
                    )
                }
            }
        },
        prayerCards = { modifier ->
            if (prayerTimes != null) {
                // 5 Daily Prayers + Sunrise Row
                PrayerCardsRow(
                    prayers = prayerTimes.prayers,
                    sunriseTime = prayerTimes.formattedSunrise(uiState.settings.is24HourFormat),
                    is24HourFormat = uiState.settings.is24HourFormat,
                    showArabicPrayerNames = uiState.settings.showArabicPrayerNames,
                    isMosqueSignage = true,
                    modifier = modifier
                )
            }
        }
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .overscanPadding()
    ) {
        activeTheme.Render(
            state = state,
            slots = slots,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun MosqueActiveStrikeBanner(
    prayer: PrayerTimeItem,
    is24HourFormat: Boolean = false,
    showArabicPrayerNames: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val prayerLabel = if (prayer.prayer == Prayer.ZUHUR && prayer.isFriday) {
        stringResource(R.string.prayer_jumuah)
    } else {
        stringResource(prayer.prayer.labelRes())
    }

    val strikeShape = RoundedCornerShape(20.dp)
    val isDark = LocalIsDarkTheme.current
    val panelBg = if (isDark) colorScheme.surfaceVariant else colorScheme.surface
    val accentPrimary = colorScheme.primary
    val accentSecondary = colorScheme.secondary
    BoxWithConstraints(
        modifier = modifier
            .pulsingScale(maxScale = 1.015f)
            .clip(strikeShape)
            .background(panelBg, strikeShape)
    ) {
        val isTallPanel = maxHeight >= 300.dp

        if (isTallPanel) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .background(accentPrimary, RoundedCornerShape(8.dp))
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.mosque_strike_title),
                            style = TvTypography.BodyLabel.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(R.string.mosque_strike_prayer_name, prayerLabel),
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = TvTypography.HeaderTitle.copy(
                            fontSize = 44.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.onSurfaceVariant
                        )
                    )

                    if (showArabicPrayerNames) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = prayer.prayer.arabicName,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            style = TvTypography.ArabicTitle.copy(fontSize = 32.sp, color = accentSecondary)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = prayer.formattedTime(is24HourFormat),
                        maxLines = 1,
                        softWrap = false,
                        style = TvTypography.ActivePrayerTime.copy(
                            fontSize = 54.sp,
                            color = accentPrimary
                        )
                    )

                    val formattedIqamah = prayer.formattedIqamahTime(is24HourFormat)
                    if (formattedIqamah != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.mosque_iqamah_prefix, formattedIqamah),
                            maxLines = 1,
                            style = TvTypography.Subtitle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = accentPrimary)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colorScheme.onSurface.copy(alpha = 0.12f))
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.mosque_strike_admonition),
                        maxLines = 3,
                        textAlign = TextAlign.Center,
                        style = TvTypography.Subtitle.copy(
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            color = accentSecondary
                        )
                    )
                    Text(
                        text = stringResource(R.string.mosque_strike_admonition_ref),
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentSecondary.copy(alpha = 0.88f)
                        )
                    )
                }
            }
        } else {
            // Clean 2-band layout: centered main row in upper space + dedicated 2-row verse at bottom
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 24.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .background(accentPrimary, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.mosque_strike_title),
                                style = TvTypography.BodyLabel.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.mosque_strike_prayer_name, prayerLabel),
                                maxLines = 1,
                                style = TvTypography.HeaderTitle.copy(
                                    fontSize = 42.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colorScheme.onSurfaceVariant
                                )
                            )
                            if (showArabicPrayerNames) {
                                Text(
                                    text = prayer.prayer.arabicName,
                                    maxLines = 1,
                                    style = TvTypography.ArabicTitle.copy(fontSize = 30.sp, color = accentSecondary)
                                )
                            }
                        }

                        val formattedIqamah = prayer.formattedIqamahTime(is24HourFormat)
                        if (formattedIqamah != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.mosque_iqamah_prefix, formattedIqamah),
                                maxLines = 1,
                                style = TvTypography.Subtitle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = accentPrimary)
                            )
                        }
                    }

                    Text(
                        text = prayer.formattedTime(is24HourFormat),
                        maxLines = 1,
                        softWrap = false,
                        style = TvTypography.ActivePrayerTime.copy(
                            fontSize = 58.sp,
                            color = accentPrimary
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colorScheme.onSurface.copy(alpha = 0.12f))
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Dedicated 2-row centered Surah 4:103 verse
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.mosque_strike_admonition),
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        style = TvTypography.Subtitle.copy(
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            color = accentSecondary
                        )
                    )
                    Text(
                        text = stringResource(R.string.mosque_strike_admonition_ref),
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentSecondary.copy(alpha = 0.88f)
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun MosqueNextPrayerBanner(
    activePrayer: PrayerTimeItem? = null,
    nextPrayer: PrayerTimeItem,
    countdown: String,
    is24HourFormat: Boolean = false,
    showArabicPrayerNames: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val accentPrimary = colorScheme.primary
    val accentSecondary = colorScheme.secondary
    val heroPrayer = activePrayer ?: nextPrayer
    val isShowingCurrent = activePrayer != null
    val heroLabel = if (heroPrayer.prayer == Prayer.ZUHUR && heroPrayer.isFriday) {
        stringResource(R.string.prayer_jumuah)
    } else {
        stringResource(heroPrayer.prayer.labelRes())
    }
    val nextLabel = if (nextPrayer.prayer == Prayer.ZUHUR && nextPrayer.isFriday) {
        stringResource(R.string.prayer_jumuah)
    } else {
        stringResource(nextPrayer.prayer.labelRes())
    }

    val bannerShape = RoundedCornerShape(20.dp)
    val isDark = LocalIsDarkTheme.current
    val panelBg = if (isDark) colorScheme.surfaceVariant else colorScheme.surface
    BoxWithConstraints(
        modifier = modifier
            .clip(bannerShape)
            .background(panelBg, bannerShape)
    ) {
        val isCompactWidth = maxWidth < 600.dp
        val secondaryNote = heroPrayer.secondaryTimeNote
        val formattedIqamah = heroPrayer.formattedIqamahTime(is24HourFormat)

        if (isCompactWidth) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            if (isShowingCurrent) accentSecondary.copy(alpha = 0.18f) else accentPrimary.copy(alpha = 0.16f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (isShowingCurrent) {
                            stringResource(R.string.home_badge_active_prayer)
                        } else {
                            stringResource(R.string.mosque_next_prayer_badge)
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isShowingCurrent) accentSecondary else accentPrimary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = heroLabel,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    style = TvTypography.HeaderTitle.copy(
                        fontSize = 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colorScheme.onSurfaceVariant
                    )
                )
                if (showArabicPrayerNames) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = heroPrayer.prayer.arabicName,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        style = TvTypography.ArabicTitle.copy(fontSize = 28.sp, color = accentSecondary)
                    )
                }

                if (secondaryNote != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = secondaryNote,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        style = TvTypography.Subtitle.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = accentSecondary
                        )
                    )
                }

                if (formattedIqamah != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .background(accentPrimary.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.mosque_iqamah_prefix, formattedIqamah),
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            style = TvTypography.BodyLabel.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentPrimary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = countdown,
                    maxLines = 1,
                    softWrap = false,
                    style = TvTypography.ActivePrayerTime.copy(
                        fontSize = 54.sp,
                        color = colorScheme.onSurfaceVariant
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.schedule_until_prayer, nextLabel),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    style = TvTypography.CountdownText.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.88f)
                    )
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 24.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                if (isShowingCurrent) accentSecondary.copy(alpha = 0.18f) else accentPrimary.copy(alpha = 0.16f),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isShowingCurrent) {
                                stringResource(R.string.home_badge_active_prayer)
                            } else {
                                stringResource(R.string.mosque_next_prayer_badge)
                            },
                            style = TvTypography.BodyLabel.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isShowingCurrent) accentSecondary else accentPrimary
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = heroLabel,
                            maxLines = 1,
                            style = TvTypography.HeaderTitle.copy(
                                fontSize = 42.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onSurfaceVariant
                            )
                        )
                        if (showArabicPrayerNames) {
                            Text(
                                text = heroPrayer.prayer.arabicName,
                                maxLines = 1,
                                style = TvTypography.ArabicTitle.copy(fontSize = 30.sp, color = accentSecondary)
                            )
                        }
                    }

                    if (secondaryNote != null) {
                        Text(
                            text = secondaryNote,
                            maxLines = 1,
                            style = TvTypography.Subtitle.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = accentSecondary
                            )
                        )
                    }

                    if (formattedIqamah != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .background(accentPrimary.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.mosque_iqamah_prefix, formattedIqamah),
                                maxLines = 1,
                                style = TvTypography.BodyLabel.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentPrimary
                                )
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = countdown,
                        maxLines = 1,
                        softWrap = false,
                        style = TvTypography.ActivePrayerTime.copy(
                            fontSize = 58.sp,
                            color = colorScheme.onSurfaceVariant
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.schedule_until_prayer, nextLabel),
                        maxLines = 1,
                        softWrap = false,
                        style = TvTypography.CountdownText.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun MosqueAnnouncementView(
    slide: com.salatsign.tv.data.model.AnnouncementSlide,
    uiState: MosqueSignageUiState
) {
    if (slide.type == com.salatsign.tv.data.model.SlideType.TEMPLATE) {
        val template = com.salatsign.tv.ui.templates.SlideTemplateRegistry.findById(slide.templateId)
        if (template != null) {
            TemplateSlideView(
                template = template,
                rawData = slide.templateData,
                uiState = uiState,
                modifier = Modifier.fillMaxSize()
            )
            return
        }
    }
    val context = LocalContext.current
    val imageFile = if (slide.type == com.salatsign.tv.data.model.SlideType.IMAGE) {
        slide.imageFile?.let { java.io.File(context.filesDir, "content/images/$it") }
    } else {
        null
    }
    val hasValidImage = imageFile != null && imageFile.exists()

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        if (hasValidImage) {
            // Image slide: full-bleed image only, with zero overlays
            AsyncImage(
                model = imageFile,
                contentDescription = slide.title.ifBlank { stringResource(R.string.desc_announcement_slide) },
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            // Text announcement slide: clean full-screen auto-fitted text with zero overlays
            MosqueTextSlideContent(
                slide = slide,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private data class TextSlideTypographyStep(
    val titleSp: Int,
    val titleLineHeightSp: Int,
    val bodySp: Int,
    val bodyLineHeightSp: Int,
    val gapDp: Int
)

private val TEXT_SLIDE_STEPS = listOf(
    TextSlideTypographyStep(48, 58, 32, 46, 24),
    TextSlideTypographyStep(44, 54, 28, 40, 20),
    TextSlideTypographyStep(40, 48, 26, 36, 18),
    TextSlideTypographyStep(36, 44, 24, 34, 16),
    TextSlideTypographyStep(32, 40, 22, 30, 14),
    TextSlideTypographyStep(28, 36, 20, 28, 12),
    TextSlideTypographyStep(24, 32, 18, 25, 10),
    TextSlideTypographyStep(22, 28, 16, 22, 8)
)

@Composable
fun MosqueTextSlideContent(
    slide: com.salatsign.tv.data.model.AnnouncementSlide,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colorScheme.surfaceVariant,
                        colorScheme.background
                    )
                )
            )
            .padding(horizontal = 64.dp, vertical = 42.dp),
        contentAlignment = Alignment.Center
    ) {
        val availableWidthPx = with(density) { (maxWidth * 0.90f).roundToPx().coerceAtLeast(1) }
        val availableHeightPx = with(density) { maxHeight.roundToPx().coerceAtLeast(1) }
        val hasTitle = slide.title.isNotBlank()
        val effectiveLines = remember(slide.lines, slide.body, slide.textAlign) { slide.effectiveLines() }
        val hasBody = effectiveLines.isNotEmpty()

        fun toComposeAlign(align: com.salatsign.tv.data.model.SlideTextAlign): TextAlign = when (align) {
            com.salatsign.tv.data.model.SlideTextAlign.LEFT -> TextAlign.Left
            com.salatsign.tv.data.model.SlideTextAlign.CENTER -> TextAlign.Center
            com.salatsign.tv.data.model.SlideTextAlign.RIGHT -> TextAlign.Right
        }

        fun sizeScale(size: com.salatsign.tv.data.model.SlideFontSize): Float = when (size) {
            com.salatsign.tv.data.model.SlideFontSize.SMALL -> 0.80f
            com.salatsign.tv.data.model.SlideFontSize.MEDIUM -> 1.00f
            com.salatsign.tv.data.model.SlideFontSize.LARGE -> 1.28f
        }

        fun extractQrPayload(raw: String): String? {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("qrc:", ignoreCase = true)) return null
            return trimmed.substring(4).trim().takeIf { it.isNotEmpty() }
        }

        fun qrBoxDpFor(size: com.salatsign.tv.data.model.SlideFontSize, step: TextSlideTypographyStep): Float {
            val base = when (size) {
                com.salatsign.tv.data.model.SlideFontSize.SMALL -> 150f
                com.salatsign.tv.data.model.SlideFontSize.MEDIUM -> 190f
                com.salatsign.tv.data.model.SlideFontSize.LARGE -> 230f
            }
            return (base * (step.bodySp / 32f)).coerceAtLeast(110f)
        }

        val chosenStep = remember(slide.title, effectiveLines, availableWidthPx, availableHeightPx) {
            val widthConstraint = Constraints(maxWidth = availableWidthPx)
            TEXT_SLIDE_STEPS.firstOrNull { step ->
                val titleHeight = if (hasTitle) {
                    textMeasurer.measure(
                        text = slide.title,
                        style = TvTypography.HeaderTitle.copy(
                            fontSize = step.titleSp.sp,
                            lineHeight = step.titleLineHeightSp.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            textDirection = TextDirection.ContentOrLtr
                        ),
                        constraints = widthConstraint
                    ).size.height
                } else 0

                val bodyHeight = if (hasBody) {
                    val rowGapPx = with(density) { (step.gapDp / 3).coerceAtLeast(2).dp.roundToPx() }
                    effectiveLines.sumOf { line ->
                        if (extractQrPayload(line.text) != null) {
                            with(density) { (qrBoxDpFor(line.fontSize, step) + 20f).dp.roundToPx() }
                        } else {
                            val mult = sizeScale(line.fontSize)
                            textMeasurer.measure(
                                text = line.text.ifEmpty { " " },
                                style = TvTypography.BodyLabel.copy(
                                    fontSize = (step.bodySp * mult).sp,
                                    lineHeight = (step.bodyLineHeightSp * mult).sp,
                                    fontWeight = if (line.fontSize == com.salatsign.tv.data.model.SlideFontSize.LARGE) FontWeight.SemiBold else FontWeight.Normal,
                                    textAlign = toComposeAlign(line.align),
                                    textDirection = TextDirection.ContentOrLtr
                                ),
                                constraints = widthConstraint
                            ).size.height
                        }
                    } + rowGapPx * (effectiveLines.size - 1).coerceAtLeast(0)
                } else 0

                val gapPx = if (hasTitle && hasBody) with(density) { step.gapDp.dp.roundToPx() } else 0
                (titleHeight + gapPx + bodyHeight) <= availableHeightPx
            } ?: TEXT_SLIDE_STEPS.last()
        }

        Column(
            modifier = Modifier.fillMaxWidth(0.90f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (hasTitle) {
                Text(
                    text = slide.title,
                    modifier = Modifier.fillMaxWidth(),
                    style = TvTypography.HeaderTitle.copy(
                        fontSize = chosenStep.titleSp.sp,
                        lineHeight = chosenStep.titleLineHeightSp.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.secondary,
                        textAlign = TextAlign.Center,
                        textDirection = TextDirection.ContentOrLtr
                    )
                )
                if (hasBody) {
                    Spacer(modifier = Modifier.height(chosenStep.gapDp.dp))
                }
            }

            if (hasBody) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy((chosenStep.gapDp / 3).coerceAtLeast(2).dp)
                ) {
                    for (line in effectiveLines) {
                        val qrPayload = extractQrPayload(line.text)
                        if (qrPayload != null) {
                            val qrSize = qrBoxDpFor(line.fontSize, chosenStep).dp
                            val boxAlign = when (line.align) {
                                com.salatsign.tv.data.model.SlideTextAlign.LEFT -> Alignment.CenterStart
                                com.salatsign.tv.data.model.SlideTextAlign.CENTER -> Alignment.Center
                                com.salatsign.tv.data.model.SlideTextAlign.RIGHT -> Alignment.CenterEnd
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                contentAlignment = boxAlign
                            ) {
                                TextSlideQrCode(
                                    payload = qrPayload,
                                    sizeDp = qrSize
                                )
                            }
                        } else {
                            val mult = sizeScale(line.fontSize)
                            Text(
                                text = line.text,
                                modifier = Modifier.fillMaxWidth(),
                                style = TvTypography.BodyLabel.copy(
                                    fontSize = (chosenStep.bodySp * mult).sp,
                                    lineHeight = (chosenStep.bodyLineHeightSp * mult).sp,
                                    fontWeight = if (line.fontSize == com.salatsign.tv.data.model.SlideFontSize.LARGE) FontWeight.SemiBold else FontWeight.Normal,
                                    color = colorScheme.onSurface,
                                    textAlign = toComposeAlign(line.align),
                                    textDirection = TextDirection.ContentOrLtr
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextSlideQrCode(
    payload: String,
    sizeDp: androidx.compose.ui.unit.Dp
) {
    val matrix: BitMatrix? = remember(payload) {
        runCatching {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
        }.getOrNull()
    }
    if (matrix == null) return
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = matrix.width
            val h = matrix.height
            if (w <= 0 || h <= 0) return@Canvas
            val cellW = size.width / w
            val cellH = size.height / h
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (matrix.get(x, y)) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(x * cellW, y * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }
        }
    }
}
