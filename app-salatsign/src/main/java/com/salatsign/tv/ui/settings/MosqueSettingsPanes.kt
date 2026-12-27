// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.salatsign.core.tv.R
import com.salatsign.tv.BuildConfig
import com.salatsign.tv.R as AppR
import com.salatsign.tv.data.model.AnnouncementSlide
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.JumuahMode
import com.salatsign.tv.data.model.MAX_MOSQUE_NAME_LENGTH
import com.salatsign.tv.data.model.MAX_MOSQUE_TAGLINE_LENGTH
import com.salatsign.tv.data.model.MosqueFontPreset
import com.salatsign.tv.data.model.MosqueIconPreset
import com.salatsign.tv.data.model.Prayer
import com.salatsign.tv.data.model.QuranVerseItem
import com.salatsign.tv.data.model.SlideType
import com.salatsign.tv.engine.BuiltInSlideId
import com.salatsign.tv.engine.JumuahCalculator
import com.salatsign.tv.engine.JumuahWarningReason
import com.salatsign.tv.engine.RotationSlideItem
import com.salatsign.tv.engine.SlideBudget
import com.salatsign.tv.engine.SlideshowRotationBuilder
import com.salatsign.tv.ui.common.IslamicEventTogglesSection
import com.salatsign.tv.ui.common.MosqueEmblemIcon
import com.salatsign.tv.ui.common.TvEditableTextField
import com.salatsign.tv.ui.common.getMosqueFontFamily
import com.salatsign.tv.ui.common.labelRes
import com.salatsign.tv.ui.common.tvCardScale
import com.salatsign.tv.ui.common.tvPrimaryActionSurfaceColors
import com.salatsign.tv.ui.common.tvSelectableCardBorder
import com.salatsign.tv.ui.common.tvSelectableCardColors
import com.salatsign.tv.ui.common.tvSelectableSurfaceBorder
import com.salatsign.tv.ui.common.tvSelectableSurfaceColors
import com.salatsign.tv.ui.common.tvSurfaceScale
import com.salatsign.tv.ui.mosque.BuiltInSlideRegistry
import com.salatsign.tv.ui.theme.TvTypography
import java.time.LocalDate

@Composable
fun MosqueDefaultPinWarningBanner(onOpenChangePin: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    val warnShape = RoundedCornerShape(12.dp)
    val warnRed = Color(0xFFDC2626)
    val warnBg = Color(0xFFEF4444).copy(alpha = 0.14f)

    Card(
        onClick = onOpenChangePin,
        colors = CardDefaults.colors(
            containerColor = warnBg,
            focusedContainerColor = warnBg
        ),
        shape = CardDefaults.shape(warnShape),
        scale = tvCardScale(1.0f),
        border = tvSelectableCardBorder(selected = false, shape = warnShape),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = warnRed,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.settings_pin_warning_title),
                        style = TvTypography.CardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface)
                    )
                    Text(
                        text = stringResource(R.string.settings_pin_warning_desc),
                        style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.onSurface.copy(alpha = 0.82f))
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .background(warnRed, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.btn_change_pin),
                    style = TvTypography.ButtonText.copy(fontSize = 12.sp, color = Color.White)
                )
            }
        }
    }
}

@Composable
fun MosqueIqamahAndJumuahPane(
    settings: AppSettings,
    onSetIqamahOffset: (Prayer, Int) -> Unit,
    onSetJumuahMode: (JumuahMode) -> Unit,
    onSetJumuahTimes: (List<String>) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    // Per-Prayer Iqamah Offsets
    Text(
        text = stringResource(R.string.settings_section_iqamah),
        style = TvTypography.CardTitle.copy(color = colorScheme.secondary)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val iqamahList = listOf(
            Prayer.SUBUH to settings.iqamahSubuh,
            Prayer.ZUHUR to settings.iqamahZuhur,
            Prayer.ASHR to settings.iqamahAshr,
            Prayer.MAGRIB to settings.iqamahMagrib,
            Prayer.ISYA to settings.iqamahIsya
        )
        for ((prayer, currentIqamah) in iqamahList) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(colorScheme.surface, RoundedCornerShape(10.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(prayer.labelRes()),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                        style = TvTypography.CardTitle.copy(fontSize = 14.sp, color = colorScheme.onSurface)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (currentIqamah == 0) stringResource(R.string.settings_iqamah_disabled) else stringResource(R.string.settings_iqamah_minutes, currentIqamah),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth(),
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (currentIqamah > 0) colorScheme.primary else colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val iqShape = RoundedCornerShape(6.dp)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            onClick = { onSetIqamahOffset(prayer, (currentIqamah - 5).coerceAtLeast(0)) },
                            shape = ClickableSurfaceDefaults.shape(iqShape),
                            scale = tvSurfaceScale(1.04f),
                            colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.surfaceVariant),
                            border = tvSelectableSurfaceBorder(selected = false, shape = iqShape)
                        ) {
                            Text(
                                text = "-5",
                                style = TvTypography.ButtonText.copy(fontSize = 12.sp, color = colorScheme.onSurface),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Surface(
                            onClick = { onSetIqamahOffset(prayer, (currentIqamah + 5).coerceAtMost(30)) },
                            shape = ClickableSurfaceDefaults.shape(iqShape),
                            scale = tvSurfaceScale(1.04f),
                            colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.surfaceVariant),
                            border = tvSelectableSurfaceBorder(selected = false, shape = iqShape)
                        ) {
                            Text(
                                text = "+5",
                                style = TvTypography.ButtonText.copy(fontSize = 12.sp, color = colorScheme.onSurface),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Friday Jumu'ah Schedule
    Text(
        text = stringResource(R.string.settings_section_jumuah),
        style = TvTypography.CardTitle.copy(color = colorScheme.secondary)
    )
    Text(
        text = stringResource(R.string.settings_jumuah_desc),
        style = TvTypography.BodyLabel.copy(fontSize = 13.sp, color = colorScheme.onSurface.copy(alpha = 0.75f))
    )

    Text(
        text = stringResource(R.string.settings_jumuah_mode_title),
        style = TvTypography.Subtitle.copy(fontSize = 15.sp, color = colorScheme.onSurface)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        for (mode in listOf(JumuahMode.FIXED, JumuahMode.AFTER_ZUHR)) {
            val isSelected = (settings.jumuahMode == mode)
            val modeShape = RoundedCornerShape(10.dp)
            Card(
                onClick = {
                    onSetJumuahMode(mode)
                    if (settings.jumuahTimes.isEmpty()) {
                        onSetJumuahTimes(if (mode == JumuahMode.FIXED) listOf("13:00") else listOf("45"))
                    }
                },
                colors = tvSelectableCardColors(selected = isSelected),
                shape = CardDefaults.shape(modeShape),
                scale = tvCardScale(1.01f),
                border = tvSelectableCardBorder(selected = isSelected, shape = modeShape),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = stringResource(mode.labelRes()),
                        style = TvTypography.CardTitle.copy(
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) colorScheme.primary else colorScheme.onSurface
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (mode == JumuahMode.FIXED) stringResource(R.string.settings_jumuah_mode_fixed_desc) else stringResource(R.string.settings_jumuah_mode_after_zuhr_desc),
                        style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.onSurface.copy(alpha = 0.72f))
                    )
                }
            }
        }
    }

    Text(
        text = stringResource(R.string.settings_jumuah_sittings_count_title),
        style = TvTypography.Subtitle.copy(fontSize = 15.sp, color = colorScheme.onSurface)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val currentCount = settings.jumuahTimes.size.coerceIn(1, 3)
        for (c in listOf(1, 2, 3)) {
            val isCountSelected = (currentCount == c)
            val countLabel = when (c) {
                1 -> stringResource(R.string.settings_jumuah_sittings_1)
                2 -> stringResource(R.string.settings_jumuah_sittings_2)
                else -> stringResource(R.string.settings_jumuah_sittings_3)
            }
            val countShape = RoundedCornerShape(8.dp)
            Card(
                onClick = {
                    val newTimes = when (settings.jumuahMode) {
                        JumuahMode.FIXED -> when (c) {
                            1 -> listOf("13:00")
                            2 -> listOf("12:30", "13:30")
                            else -> listOf("12:15", "13:00", "13:45")
                        }

                        JumuahMode.AFTER_ZUHR -> when (c) {
                            1 -> listOf("45")
                            2 -> listOf("45", "90")
                            else -> listOf("30", "60", "90")
                        }
                    }
                    onSetJumuahTimes(newTimes)
                },
                colors = tvSelectableCardColors(selected = isCountSelected),
                shape = CardDefaults.shape(countShape),
                scale = tvCardScale(1.02f),
                border = tvSelectableCardBorder(selected = isCountSelected, shape = countShape),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = countLabel,
                        style = TvTypography.ButtonText.copy(
                            fontSize = 14.sp,
                            fontWeight = if (isCountSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isCountSelected) colorScheme.primary else colorScheme.onSurface
                        )
                    )
                }
            }
        }
    }

    val currentTimes = if (settings.jumuahTimes.isEmpty()) {
        if (settings.jumuahMode == JumuahMode.FIXED) listOf("13:00") else listOf("45")
    } else settings.jumuahTimes

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        currentTimes.forEachIndexed { index, timeValue ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(colorScheme.surface, RoundedCornerShape(10.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.settings_jumuah_sitting_n, index + 1),
                        style = TvTypography.CardTitle.copy(fontSize = 14.sp, color = colorScheme.secondary)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (settings.jumuahMode == JumuahMode.FIXED) timeValue else "+$timeValue min",
                        style = TvTypography.ActivePrayerTime.copy(fontSize = 22.sp, color = colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val presetOptions = if (settings.jumuahMode == JumuahMode.FIXED) {
                        listOf("12:15", "12:30", "12:45", "13:00", "13:15", "13:30", "13:45", "14:00")
                    } else {
                        listOf("0", "15", "30", "45", "60", "75", "90", "120")
                    }
                    val currentIndex = presetOptions.indexOf(timeValue).coerceAtLeast(0)
                    val stepShape = RoundedCornerShape(6.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = {
                                if (currentIndex > 0) {
                                    val mutable = currentTimes.toMutableList()
                                    mutable[index] = presetOptions[currentIndex - 1]
                                    onSetJumuahTimes(mutable)
                                }
                            },
                            shape = ClickableSurfaceDefaults.shape(stepShape),
                            scale = tvSurfaceScale(1.04f),
                            colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.surfaceVariant),
                            border = tvSelectableSurfaceBorder(selected = false, shape = stepShape)
                        ) {
                            Text("-15m", style = TvTypography.ButtonText.copy(fontSize = 12.sp, color = colorScheme.onSurface), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }

                        Surface(
                            onClick = {
                                if (currentIndex < presetOptions.lastIndex) {
                                    val mutable = currentTimes.toMutableList()
                                    mutable[index] = presetOptions[currentIndex + 1]
                                    onSetJumuahTimes(mutable)
                                }
                            },
                            shape = ClickableSurfaceDefaults.shape(stepShape),
                            scale = tvSurfaceScale(1.04f),
                            colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.surfaceVariant),
                            border = tvSelectableSurfaceBorder(selected = false, shape = stepShape)
                        ) {
                            Text("+15m", style = TvTypography.ButtonText.copy(fontSize = 12.sp, color = colorScheme.onSurface), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                }
            }
        }
    }

    val validation = remember(settings.jumuahMode, settings.jumuahTimes, settings.latitude, settings.longitude, settings.zoneId, settings.calculationMethodName) {
        JumuahCalculator.validateSittings(
            startDate = LocalDate.now(),
            config = settings.prayerConfig(),
            jumuahMode = settings.jumuahMode,
            jumuahTimes = settings.jumuahTimes
        )
    }

    val firstWarn = validation.firstWarning
    if (firstWarn != null) {
        val isInvalid = (firstWarn.reason == JumuahWarningReason.SITTING_AFTER_ASR)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isInvalid) colorScheme.error.copy(alpha = 0.2f) else colorScheme.secondary.copy(alpha = 0.15f),
                    RoundedCornerShape(8.dp)
                )
        ) {
            Text(
                text = if (isInvalid) {
                    stringResource(R.string.settings_jumuah_warning_after_asr, firstWarn.sittingTime, firstWarn.ashrTime, firstWarn.date)
                } else {
                    stringResource(R.string.settings_jumuah_warning_before_zuhr, firstWarn.sittingTime, firstWarn.zuhurTime, firstWarn.date)
                },
                style = TvTypography.BodyLabel.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isInvalid) colorScheme.error else colorScheme.secondary
                ),
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
fun MosqueBrandingPane(
    settings: AppSettings,
    onSetMosqueIconPreset: (MosqueIconPreset) -> Unit,
    onOpenLogoPicker: () -> Unit,
    onSetMosqueName: (String) -> Unit,
    onSetMosqueFontPreset: (MosqueFontPreset) -> Unit,
    onSetMosqueSubtitle: (String) -> Unit,
    onUserInteraction: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    Text(
        text = stringResource(R.string.settings_section_mosque_symbol),
        style = TvTypography.CardTitle.copy(color = colorScheme.secondary)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        for (preset in MosqueIconPreset.entries) {
            val isSelected = (settings.mosqueIconPreset == preset)
            val iconShape = RoundedCornerShape(14.dp)
            Card(
                onClick = {
                    onSetMosqueIconPreset(preset)
                    if (preset == MosqueIconPreset.CUSTOM) {
                        onOpenLogoPicker()
                    }
                },
                colors = tvSelectableCardColors(selected = isSelected),
                shape = CardDefaults.shape(iconShape),
                scale = tvCardScale(1.03f),
                border = tvSelectableCardBorder(selected = isSelected, shape = iconShape),
                modifier = Modifier
                    .weight(1f)
                    .height(126.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    MosqueEmblemIcon(preset = preset, customLogoUri = settings.mosqueLogoUri, size = 50.dp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(preset.labelRes()),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) colorScheme.primary else colorScheme.onSurface
                        )
                    )
                }
            }
        }
    }

    Text(
        text = stringResource(R.string.mosque_label_name),
        style = TvTypography.CardTitle.copy(color = colorScheme.secondary)
    )

    val fallbackSampleName = stringResource(R.string.mosque_default_name)
    var mosqueNameInput by remember(settings.mosqueName) {
        mutableStateOf(settings.mosqueName)
    }
    var mosqueNameError by remember { mutableStateOf(false) }

    TvEditableTextField(
        value = mosqueNameInput,
        onValueChange = {
            onUserInteraction()
            mosqueNameInput = it
            val trimmed = it.trim()
            if (trimmed.isEmpty()) {
                mosqueNameError = true
            } else {
                mosqueNameError = false
                onSetMosqueName(trimmed)
            }
        },
        placeholder = stringResource(R.string.mosque_name_placeholder),
        accentUnfocusedBorder = true,
        maxLength = MAX_MOSQUE_NAME_LENGTH,
        textStyle = TvTypography.CardTitle.copy(fontSize = 17.sp)
    )
    if (mosqueNameError) {
        Text(
            text = stringResource(R.string.mosque_name_required_error),
            style = TvTypography.BodyLabel.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.error
            )
        )
    }

    Text(
        text = stringResource(R.string.settings_section_mosque_font),
        style = TvTypography.CardTitle.copy(fontSize = 16.sp, color = colorScheme.onSurface)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for (font in MosqueFontPreset.entries) {
            val isSelected = (settings.mosqueFontPreset == font)
            val fontShape = RoundedCornerShape(10.dp)
            Card(
                onClick = { onSetMosqueFontPreset(font) },
                colors = tvSelectableCardColors(selected = isSelected),
                shape = CardDefaults.shape(fontShape),
                scale = tvCardScale(1.02f),
                border = tvSelectableCardBorder(selected = isSelected, shape = fontShape),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = settings.mosqueName.ifBlank { fallbackSampleName },
                        fontFamily = getMosqueFontFamily(font),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(font.labelRes()),
                        textAlign = TextAlign.Center,
                        style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.onSurface.copy(alpha = 0.7f))
                    )
                }
            }
        }
    }

    var subtitleInput by remember(settings.mosqueSubtitle) { mutableStateOf(settings.mosqueSubtitle) }

    Text(
        text = stringResource(R.string.mosque_label_tagline),
        style = TvTypography.CardTitle.copy(fontSize = 16.sp, color = colorScheme.onSurface)
    )

    TvEditableTextField(
        value = subtitleInput,
        onValueChange = {
            onUserInteraction()
            subtitleInput = it
            onSetMosqueSubtitle(it)
        },
        placeholder = stringResource(R.string.mosque_tagline_hint),
        accentUnfocusedBorder = false,
        maxLength = MAX_MOSQUE_TAGLINE_LENGTH,
        textStyle = TvTypography.BodyLabel.copy(fontSize = 15.sp)
    )
}

private val SCHEDULE_DURATION_PRESETS = listOf(30, 60, 90, 120)
private val SLIDE_DURATION_PRESETS = listOf(10, 15, 20, 30, 45, 60)

private fun nextDurationPreset(current: Int, presets: List<Int>): Int {
    val idx = presets.indexOf(current)
    return if (idx < 0) presets.first() else presets[(idx + 1) % presets.size]
}

@Composable
fun MosqueSlideshowPane(
    settings: AppSettings,
    slides: List<AnnouncementSlide>,
    slideLimitError: Boolean,
    allQuranVerses: List<QuranVerseItem>,
    onUpdateScheduleDuration: (Int) -> Unit,
    onSetReturnToScheduleAfterEachSlide: (Boolean) -> Unit = {},
    onMoveRotationSlide: (String, Int) -> Unit = { _, _ -> },
    onUpdateSlideDuration: (String, Int) -> Unit = { _, _ -> },
    onAddImageSlideClick: (canAddEnabled: Boolean) -> Unit,
    onAddTextSlideClick: (canAddEnabled: Boolean) -> Unit,
    onAddTemplateSlideClick: (canAddEnabled: Boolean) -> Unit = {},
    onEditSlide: (AnnouncementSlide) -> Unit,
    onToggleSlideEnabled: (String) -> Unit,
    onDeleteSlide: (String) -> Unit,
    onClearSlides: () -> Unit,
    onSetIslamicCalendarSlideEnabled: (Boolean) -> Unit,
    onSetIslamicCalendarSlideDurationSeconds: (Int) -> Unit,
    onToggleIslamicEvent: (String) -> Unit,
    onSetQuranVerseEnabled: (Boolean) -> Unit,
    onSetQuranShowTranslation: (Boolean) -> Unit,
    onSetQuranVerseDurationSeconds: (Int) -> Unit,
    onRequestPreviewQuranVerse: () -> QuranVerseItem?
) {
    val colorScheme = MaterialTheme.colorScheme
    var showCalendarConfigDialog by remember { mutableStateOf(false) }
    var showQuranConfigDialog by remember { mutableStateOf(false) }

    val builtIns = BuiltInSlideRegistry.registrationsFor(settings)
    val rotationPlan = SlideshowRotationBuilder.build(slides, builtIns, settings.slideRotationOrder)
    val canAddEnabledSlide = true
    val totalCycleSeconds = SlideBudget.calculateTotalCycleSeconds(
        scheduleDurationSeconds = settings.scheduleDurationSeconds,
        returnToScheduleAfterEachSlide = settings.returnToScheduleAfterEachSlide,
        runtimeItems = rotationPlan.runtimeItems,
        islamicCalendarDurationSeconds = settings.islamicCalendarSlideDurationSeconds,
        quranVerseDurationSeconds = settings.quranVerseDurationSeconds
    )
    val totalCycleLabel = SlideBudget.formatCycleDuration(totalCycleSeconds)
    val isLongCycle = totalCycleSeconds > SlideBudget.RECOMMENDED_MAX_CYCLE_SECONDS

    val addImageFocusRequester = remember { FocusRequester() }
    val slideActionShape = RoundedCornerShape(8.dp)
    val chipShape = RoundedCornerShape(6.dp)

    // Header: Rotation count + Clear button
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(
                    AppR.string.settings_slides_in_rotation,
                    rotationPlan.allocatedCount,
                    totalCycleLabel
                ),
                style = TvTypography.CardTitle.copy(color = colorScheme.secondary)
            )
            val breakdownParts = buildList {
                if (rotationPlan.enabledAnnouncementCount == 1) {
                    add(stringResource(AppR.string.settings_slides_breakdown_announcement_one))
                } else if (rotationPlan.enabledAnnouncementCount > 1) {
                    add(stringResource(AppR.string.settings_slides_breakdown_announcements, rotationPlan.enabledAnnouncementCount))
                }
                for (bi in builtIns.filter { it.enabled }) {
                    add(
                        when (bi.id) {
                            BuiltInSlideId.ISLAMIC_CALENDAR -> stringResource(AppR.string.settings_slides_builtin_islamic_calendar)
                            BuiltInSlideId.QURAN_VERSE -> stringResource(AppR.string.settings_slides_builtin_quran_verse)
                        }
                    )
                }
            }
            val breakdownText = if (breakdownParts.isEmpty()) {
                stringResource(AppR.string.settings_slides_breakdown_none)
            } else {
                breakdownParts.joinToString(", ")
            }
            Text(
                text = "$breakdownText  •  ${stringResource(AppR.string.settings_slides_stored_library, slides.size, SlideBudget.MAX_STORED_ANNOUNCEMENTS)}",
                style = TvTypography.BodyLabel.copy(fontSize = 13.sp, color = colorScheme.onSurface.copy(alpha = 0.78f))
            )
        }

        if (slides.isNotEmpty()) {
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                onClick = {
                    runCatching { addImageFocusRequester.requestFocus() }
                    onClearSlides()
                },
                shape = ClickableSurfaceDefaults.shape(slideActionShape),
                scale = tvSurfaceScale(1.03f),
                colors = tvSelectableSurfaceColors(selected = false),
                border = tvSelectableSurfaceBorder(selected = false, shape = slideActionShape)
            ) {
                Text(
                    text = "${stringResource(R.string.settings_btn_clear_slides)} (${slides.size})",
                    maxLines = 1,
                    softWrap = false,
                    style = TvTypography.ButtonText.copy(fontSize = 13.sp, color = Color(0xFFEF4444)),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }

    if (slideLimitError) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFEF4444).copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = stringResource(AppR.string.settings_slides_limit_refused),
                style = TvTypography.BodyLabel.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface)
            )
        }
    }

    if (isLongCycle) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorScheme.secondary.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = stringResource(AppR.string.settings_slides_long_cycle_warning, totalCycleLabel),
                style = TvTypography.BodyLabel.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface)
            )
        }
    }

    // Add Image / Add Text buttons
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = { onAddImageSlideClick(canAddEnabledSlide) },
            shape = ClickableSurfaceDefaults.shape(slideActionShape),
            scale = tvSurfaceScale(1.02f),
            colors = tvSelectableSurfaceColors(selected = false),
            border = tvSelectableSurfaceBorder(selected = false, shape = slideActionShape),
            modifier = Modifier
                .weight(1f)
                .focusRequester(addImageFocusRequester)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.settings_btn_add_image_slide),
                    maxLines = 1,
                    softWrap = false,
                    style = TvTypography.ButtonText.copy(fontSize = 14.sp, color = colorScheme.onSurface)
                )
            }
        }

        Surface(
            onClick = { onAddTemplateSlideClick(canAddEnabledSlide) },
            shape = ClickableSurfaceDefaults.shape(slideActionShape),
            scale = tvSurfaceScale(1.02f),
            colors = tvSelectableSurfaceColors(selected = false),
            border = tvSelectableSurfaceBorder(selected = false, shape = slideActionShape),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(AppR.string.settings_btn_add_template_slide),
                    maxLines = 1,
                    softWrap = false,
                    style = TvTypography.ButtonText.copy(fontSize = 14.sp, color = colorScheme.onSurface)
                )
            }
        }
    }

    // Return to Prayer Schedule After Each Slide toggle
    val returnToggleShape = RoundedCornerShape(10.dp)
    Card(
        onClick = { onSetReturnToScheduleAfterEachSlide(!settings.returnToScheduleAfterEachSlide) },
        colors = tvSelectableCardColors(selected = settings.returnToScheduleAfterEachSlide),
        shape = CardDefaults.shape(returnToggleShape),
        scale = tvCardScale(1.0f),
        border = tvSelectableCardBorder(selected = settings.returnToScheduleAfterEachSlide, shape = returnToggleShape),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(AppR.string.settings_slides_return_to_schedule_title),
                    style = TvTypography.CardTitle.copy(fontSize = 14.sp, color = colorScheme.onSurface)
                )
                Text(
                    text = stringResource(AppR.string.settings_slides_return_to_schedule_desc),
                    style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.onSurface.copy(alpha = 0.75f))
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            SettingsToggleStateText(enabled = settings.returnToScheduleAfterEachSlide)
        }
    }

    // Live cycle preview line
    val scheduleShort = stringResource(AppR.string.settings_slides_main_schedule_name)
    val calLabel = stringResource(AppR.string.settings_slides_builtin_islamic_calendar)
    val quranLabel = stringResource(AppR.string.settings_slides_builtin_quran_verse)
    val effectiveQuranSeconds = com.salatsign.tv.engine.WallClockSlideshowScheduler.resolveQuranSlotDurationSeconds(
        settings.quranVerseDurationSeconds
    )
    val cycleTokens = buildList {
        val schedToken = "$scheduleShort (${settings.scheduleDurationSeconds}s)"
        if (rotationPlan.runtimeItems.isEmpty()) {
            add(schedToken)
        } else if (settings.returnToScheduleAfterEachSlide && rotationPlan.runtimeItems.size >= 2) {
            for (item in rotationPlan.runtimeItems) {
                add(schedToken)
                add(
                    when (item) {
                        is RotationSlideItem.Announcement -> "${item.slide.title.ifBlank { "(Untitled)" }} (${item.slide.durationSeconds}s)"

                        is RotationSlideItem.BuiltIn -> when (item.id) {
                            BuiltInSlideId.ISLAMIC_CALENDAR -> "$calLabel (${settings.islamicCalendarSlideDurationSeconds}s)"
                            BuiltInSlideId.QURAN_VERSE -> "$quranLabel (${effectiveQuranSeconds}s)"
                        }
                    }
                )
            }
        } else {
            add(schedToken)
            for (item in rotationPlan.runtimeItems) {
                add(
                    when (item) {
                        is RotationSlideItem.Announcement -> "${item.slide.title.ifBlank { "(Untitled)" }} (${item.slide.durationSeconds}s)"

                        is RotationSlideItem.BuiltIn -> when (item.id) {
                            BuiltInSlideId.ISLAMIC_CALENDAR -> "$calLabel (${settings.islamicCalendarSlideDurationSeconds}s)"
                            BuiltInSlideId.QURAN_VERSE -> "$quranLabel (${effectiveQuranSeconds}s)"
                        }
                    }
                )
            }
        }
    }
    Text(
        text = stringResource(AppR.string.settings_slides_cycle_preview, cycleTokens.joinToString(" → ")),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.onSurface.copy(alpha = 0.72f))
    )

    // Unified Active Rotation Table
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.surface, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Table column header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#",
                style = TvTypography.BodyLabel.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface.copy(alpha = 0.6f)),
                modifier = Modifier.width(28.dp)
            )
            Text(
                text = stringResource(AppR.string.settings_slides_col_slide),
                style = TvTypography.BodyLabel.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface.copy(alpha = 0.6f)),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(AppR.string.settings_slides_col_duration),
                style = TvTypography.BodyLabel.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface.copy(alpha = 0.6f)),
                modifier = Modifier.width(60.dp),
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(AppR.string.settings_slides_col_status),
                style = TvTypography.BodyLabel.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface.copy(alpha = 0.6f)),
                modifier = Modifier.width(68.dp),
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(AppR.string.settings_slides_col_actions),
                style = TvTypography.BodyLabel.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface.copy(alpha = 0.6f)),
                modifier = Modifier.width(136.dp),
                textAlign = TextAlign.End
            )
        }

        // Row #1: Pinned Prayer Schedule (always first, unmovable)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorScheme.surfaceVariant.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "1",
                style = TvTypography.BodyLabel.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colorScheme.primary),
                modifier = Modifier.width(28.dp)
            )
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = scheduleShort,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TvTypography.BodyLabel.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface)
                )
            }
            Box(modifier = Modifier.width(60.dp), contentAlignment = Alignment.Center) {
                Surface(
                    onClick = {
                        onUpdateScheduleDuration(
                            nextDurationPreset(settings.scheduleDurationSeconds, SCHEDULE_DURATION_PRESETS)
                        )
                    },
                    shape = ClickableSurfaceDefaults.shape(chipShape),
                    scale = tvSurfaceScale(1.03f),
                    colors = tvSelectableSurfaceColors(selected = true, containerColor = colorScheme.background),
                    border = tvSelectableSurfaceBorder(selected = true, shape = chipShape)
                ) {
                    Text(
                        text = "${settings.scheduleDurationSeconds}s",
                        style = TvTypography.BodyLabel.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colorScheme.primary),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
            Box(modifier = Modifier.width(68.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(AppR.string.settings_slides_always_active),
                    style = TvTypography.BodyLabel.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colorScheme.primary)
                )
            }
            Box(modifier = Modifier.width(136.dp), contentAlignment = Alignment.CenterEnd) {
                Text(
                    text = stringResource(AppR.string.settings_slides_pinned_first),
                    style = TvTypography.BodyLabel.copy(fontSize = 11.sp, color = colorScheme.onSurface.copy(alpha = 0.6f)),
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }

        // Rows #2..#N: Active rotation slides (Announcements + Built-ins in unified order)
        val activeItems = rotationPlan.runtimeItems
        val showOrderButtons = activeItems.size >= 2
        activeItems.forEachIndexed { idx, item ->
            val positionNumber = idx + 2
            val canMoveUp = idx > 0
            val canMoveDown = idx < activeItems.lastIndex
            val tag = when (item) {
                is RotationSlideItem.Announcement -> when (item.slide.type) {
                    SlideType.IMAGE -> "IMG"
                    SlideType.TEMPLATE -> "TPL"
                    SlideType.TEXT -> "TXT"
                }

                is RotationSlideItem.BuiltIn -> when (item.id) {
                    BuiltInSlideId.ISLAMIC_CALENDAR -> "CAL"
                    BuiltInSlideId.QURAN_VERSE -> "QUR"
                }
            }
            val title = when (item) {
                is RotationSlideItem.Announcement -> item.slide.title.ifBlank { "(Untitled)" }

                is RotationSlideItem.BuiltIn -> when (item.id) {
                    BuiltInSlideId.ISLAMIC_CALENDAR -> calLabel
                    BuiltInSlideId.QURAN_VERSE -> quranLabel
                }
            }
            val durationText = when (item) {
                is RotationSlideItem.Announcement -> "${item.slide.durationSeconds}s"

                is RotationSlideItem.BuiltIn -> when (item.id) {
                    BuiltInSlideId.ISLAMIC_CALENDAR -> "${settings.islamicCalendarSlideDurationSeconds}s"
                    BuiltInSlideId.QURAN_VERSE -> "${effectiveQuranSeconds}s"
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$positionNumber",
                    style = TvTypography.BodyLabel.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface.copy(alpha = 0.8f)),
                    modifier = Modifier.width(28.dp)
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(colorScheme.background, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = tag,
                            style = TvTypography.BodyLabel.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (item is RotationSlideItem.BuiltIn) colorScheme.secondary else colorScheme.primary
                            )
                        )
                    }
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TvTypography.BodyLabel.copy(fontSize = 13.sp, color = colorScheme.onSurface)
                    )
                }

                // Inline duration cycler
                Box(modifier = Modifier.width(60.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        onClick = {
                            when (item) {
                                is RotationSlideItem.Announcement -> onUpdateSlideDuration(
                                    item.slide.id,
                                    nextDurationPreset(item.slide.durationSeconds, SLIDE_DURATION_PRESETS)
                                )

                                is RotationSlideItem.BuiltIn -> when (item.id) {
                                    BuiltInSlideId.ISLAMIC_CALENDAR -> onSetIslamicCalendarSlideDurationSeconds(
                                        nextDurationPreset(settings.islamicCalendarSlideDurationSeconds, SLIDE_DURATION_PRESETS)
                                    )

                                    BuiltInSlideId.QURAN_VERSE -> onSetQuranVerseDurationSeconds(
                                        nextDurationPreset(effectiveQuranSeconds, SLIDE_DURATION_PRESETS)
                                    )
                                }
                            }
                        },
                        shape = ClickableSurfaceDefaults.shape(chipShape),
                        scale = tvSurfaceScale(1.03f),
                        colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                        border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                    ) {
                        Text(
                            text = durationText,
                            style = TvTypography.BodyLabel.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                // Active toggle
                Box(modifier = Modifier.width(68.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        onClick = {
                            when (item) {
                                is RotationSlideItem.Announcement -> onToggleSlideEnabled(item.slide.id)

                                is RotationSlideItem.BuiltIn -> when (item.id) {
                                    BuiltInSlideId.ISLAMIC_CALENDAR -> onSetIslamicCalendarSlideEnabled(false)
                                    BuiltInSlideId.QURAN_VERSE -> onSetQuranVerseEnabled(false)
                                }
                            }
                        },
                        shape = ClickableSurfaceDefaults.shape(chipShape),
                        scale = tvSurfaceScale(1.03f),
                        colors = tvSelectableSurfaceColors(selected = true),
                        border = tvSelectableSurfaceBorder(selected = true, shape = chipShape)
                    ) {
                        Text(
                            text = stringResource(AppR.string.settings_slides_status_enabled),
                            style = TvTypography.BodyLabel.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colorScheme.primary),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                // Order & Action buttons (fixed sub-columns so ▲/▼ align across all slide types)
                Row(
                    modifier = Modifier.width(136.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.width(56.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showOrderButtons) {
                            Surface(
                                onClick = { onMoveRotationSlide(item.slotKey, -1) },
                                enabled = canMoveUp,
                                shape = ClickableSurfaceDefaults.shape(chipShape),
                                scale = tvSurfaceScale(1.03f),
                                colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                                border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = stringResource(AppR.string.settings_slides_move_up),
                                    tint = if (canMoveUp) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.28f),
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(16.dp)
                                )
                            }
                            Surface(
                                onClick = { onMoveRotationSlide(item.slotKey, +1) },
                                enabled = canMoveDown,
                                shape = ClickableSurfaceDefaults.shape(chipShape),
                                scale = tvSurfaceScale(1.03f),
                                colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                                border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = stringResource(AppR.string.settings_slides_move_down),
                                    tint = if (canMoveDown) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.28f),
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(16.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.width(80.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when (item) {
                            is RotationSlideItem.Announcement -> {
                                Surface(
                                    onClick = { onEditSlide(item.slide) },
                                    shape = ClickableSurfaceDefaults.shape(chipShape),
                                    scale = tvSurfaceScale(1.03f),
                                    colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                                    border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = stringResource(AppR.string.settings_slide_edit_btn),
                                        tint = colorScheme.secondary,
                                        modifier = Modifier
                                            .padding(5.dp)
                                            .size(15.dp)
                                    )
                                }
                                Surface(
                                    onClick = { onDeleteSlide(item.slide.id) },
                                    shape = ClickableSurfaceDefaults.shape(chipShape),
                                    scale = tvSurfaceScale(1.03f),
                                    colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                                    border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.btn_delete),
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier
                                            .padding(5.dp)
                                            .size(15.dp)
                                    )
                                }
                            }

                            is RotationSlideItem.BuiltIn -> {
                                Surface(
                                    onClick = {
                                        when (item.id) {
                                            BuiltInSlideId.ISLAMIC_CALENDAR -> showCalendarConfigDialog = true
                                            BuiltInSlideId.QURAN_VERSE -> showQuranConfigDialog = true
                                        }
                                    },
                                    shape = ClickableSurfaceDefaults.shape(chipShape),
                                    scale = tvSurfaceScale(1.03f),
                                    colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                                    border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Tune,
                                            contentDescription = null,
                                            tint = colorScheme.secondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = stringResource(AppR.string.settings_slides_config_btn),
                                            style = TvTypography.BodyLabel.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // Disabled slides (inactive built-in slides + disabled announcements), separated by a divider
        val disabledBuiltIns = builtIns.filter { !it.enabled }
        val disabledAnnouncements = slides.filter { !it.enabled }
        if (disabledBuiltIns.isNotEmpty() || disabledAnnouncements.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .height(1.dp)
                    .background(colorScheme.onSurface.copy(alpha = 0.12f))
            )
            for (bi in disabledBuiltIns) {
                val tag = if (bi.id == BuiltInSlideId.ISLAMIC_CALENDAR) "CAL" else "QUR"
                val title = if (bi.id == BuiltInSlideId.ISLAMIC_CALENDAR) calLabel else quranLabel
                val durText = if (bi.id == BuiltInSlideId.ISLAMIC_CALENDAR) {
                    "${settings.islamicCalendarSlideDurationSeconds}s"
                } else {
                    "${effectiveQuranSeconds}s"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colorScheme.background.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "—",
                        style = TvTypography.BodyLabel.copy(fontSize = 13.sp, color = colorScheme.onSurface.copy(alpha = 0.45f)),
                        modifier = Modifier.width(28.dp)
                    )
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .background(colorScheme.background, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = tag,
                                style = TvTypography.BodyLabel.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface.copy(alpha = 0.55f))
                            )
                        }
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TvTypography.BodyLabel.copy(fontSize = 13.sp, color = colorScheme.onSurface.copy(alpha = 0.68f))
                        )
                    }
                    Box(modifier = Modifier.width(60.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = durText,
                            style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.onSurface.copy(alpha = 0.55f))
                        )
                    }
                    Box(modifier = Modifier.width(68.dp), contentAlignment = Alignment.Center) {
                        Surface(
                            onClick = {
                                when (bi.id) {
                                    BuiltInSlideId.ISLAMIC_CALENDAR -> onSetIslamicCalendarSlideEnabled(true)
                                    BuiltInSlideId.QURAN_VERSE -> onSetQuranVerseEnabled(true)
                                }
                            },
                            shape = ClickableSurfaceDefaults.shape(chipShape),
                            scale = tvSurfaceScale(1.03f),
                            colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                            border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                        ) {
                            Text(
                                text = stringResource(AppR.string.settings_slides_status_disabled),
                                style = TvTypography.BodyLabel.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface.copy(alpha = 0.75f)),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.width(136.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                when (bi.id) {
                                    BuiltInSlideId.ISLAMIC_CALENDAR -> showCalendarConfigDialog = true
                                    BuiltInSlideId.QURAN_VERSE -> showQuranConfigDialog = true
                                }
                            },
                            shape = ClickableSurfaceDefaults.shape(chipShape),
                            scale = tvSurfaceScale(1.03f),
                            colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                            border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(AppR.string.settings_slides_config_btn),
                                    style = TvTypography.BodyLabel.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface)
                                )
                            }
                        }
                    }
                }
            }

            for (slide in disabledAnnouncements) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colorScheme.background.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "—",
                        style = TvTypography.BodyLabel.copy(fontSize = 13.sp, color = colorScheme.onSurface.copy(alpha = 0.45f)),
                        modifier = Modifier.width(28.dp)
                    )
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .background(colorScheme.background, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = when (slide.type) {
                                    SlideType.IMAGE -> "IMG"
                                    SlideType.TEMPLATE -> "TPL"
                                    SlideType.TEXT -> "TXT"
                                },
                                style = TvTypography.BodyLabel.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface.copy(alpha = 0.55f))
                            )
                        }
                        Text(
                            text = slide.title.ifBlank { "(Untitled)" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TvTypography.BodyLabel.copy(fontSize = 13.sp, color = colorScheme.onSurface.copy(alpha = 0.68f))
                        )
                    }
                    Box(modifier = Modifier.width(60.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "${slide.durationSeconds}s",
                            style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.onSurface.copy(alpha = 0.55f))
                        )
                    }
                    Box(modifier = Modifier.width(68.dp), contentAlignment = Alignment.Center) {
                        Surface(
                            onClick = { onToggleSlideEnabled(slide.id) },
                            shape = ClickableSurfaceDefaults.shape(chipShape),
                            scale = tvSurfaceScale(1.03f),
                            colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                            border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                        ) {
                            Text(
                                text = stringResource(AppR.string.settings_slides_status_disabled),
                                style = TvTypography.BodyLabel.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface.copy(alpha = 0.75f)),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.width(136.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { onEditSlide(slide) },
                            shape = ClickableSurfaceDefaults.shape(chipShape),
                            scale = tvSurfaceScale(1.03f),
                            colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                            border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(AppR.string.settings_slide_edit_btn),
                                tint = colorScheme.secondary,
                                modifier = Modifier
                                    .padding(5.dp)
                                    .size(15.dp)
                            )
                        }
                        Surface(
                            onClick = { onDeleteSlide(slide.id) },
                            shape = ClickableSurfaceDefaults.shape(chipShape),
                            scale = tvSurfaceScale(1.03f),
                            colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                            border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.btn_delete),
                                tint = Color(0xFFEF4444),
                                modifier = Modifier
                                    .padding(5.dp)
                                    .size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal Config Dialog: Islamic Calendar Events & Duration
    if (showCalendarConfigDialog) {
        Dialog(
            onDismissRequest = { showCalendarConfigDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 520.dp, max = 760.dp)
                    .background(colorScheme.background, RoundedCornerShape(16.dp))
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.islamic_cal_slide_section),
                        style = TvTypography.CardTitle.copy(fontSize = 20.sp, color = colorScheme.primary)
                    )
                    Surface(
                        onClick = { showCalendarConfigDialog = false },
                        shape = ClickableSurfaceDefaults.shape(slideActionShape),
                        scale = tvSurfaceScale(1.03f),
                        colors = tvPrimaryActionSurfaceColors(),
                        border = tvSelectableSurfaceBorder(selected = false, shape = slideActionShape)
                    ) {
                        Text(
                            text = stringResource(AppR.string.settings_silent_done),
                            style = TvTypography.ButtonText.copy(fontSize = 14.sp, color = Color.White),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.islamic_cal_slide_duration_label),
                        style = TvTypography.BodyLabel.copy(fontSize = 13.sp, color = colorScheme.onSurface.copy(alpha = 0.8f))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (secs in SLIDE_DURATION_PRESETS) {
                            val selected = settings.islamicCalendarSlideDurationSeconds == secs
                            Surface(
                                onClick = { onSetIslamicCalendarSlideDurationSeconds(secs) },
                                shape = ClickableSurfaceDefaults.shape(slideActionShape),
                                scale = tvSurfaceScale(1.02f),
                                colors = tvSelectableSurfaceColors(selected = selected, containerColor = colorScheme.surface),
                                border = tvSelectableSurfaceBorder(selected = selected, shape = slideActionShape),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${secs}s",
                                        style = TvTypography.ButtonText.copy(
                                            fontSize = 13.sp,
                                            color = if (selected) colorScheme.primary else colorScheme.onSurface
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.islamic_cal_settings_section),
                    style = TvTypography.CardTitle.copy(fontSize = 15.sp, color = colorScheme.secondary)
                )
                IslamicEventTogglesSection(
                    enabledIds = settings.enabledIslamicEventIds,
                    hijriOffsetDays = settings.hijriOffsetDays,
                    onToggleEvent = onToggleIslamicEvent
                )
            }
        }
    }

    // Modal Config Dialog: Offline Quran Verse Slide
    if (showQuranConfigDialog) {
        Dialog(
            onDismissRequest = { showQuranConfigDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 520.dp, max = 760.dp)
                    .background(colorScheme.background, RoundedCornerShape(16.dp))
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(AppR.string.settings_section_quran_slide),
                        style = TvTypography.CardTitle.copy(fontSize = 20.sp, color = colorScheme.primary)
                    )
                    Surface(
                        onClick = { showQuranConfigDialog = false },
                        shape = ClickableSurfaceDefaults.shape(slideActionShape),
                        scale = tvSurfaceScale(1.03f),
                        colors = tvPrimaryActionSurfaceColors(),
                        border = tvSelectableSurfaceBorder(selected = false, shape = slideActionShape)
                    ) {
                        Text(
                            text = stringResource(AppR.string.settings_silent_done),
                            style = TvTypography.ButtonText.copy(fontSize = 14.sp, color = Color.White),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                QuranVerseSettingsSection(
                    settings = settings,
                    allVerses = allQuranVerses,
                    onSetQuranVerseEnabled = onSetQuranVerseEnabled,
                    onSetQuranShowTranslation = onSetQuranShowTranslation,
                    onSetQuranVerseDurationSeconds = onSetQuranVerseDurationSeconds,
                    onRequestPreviewVerse = onRequestPreviewQuranVerse,
                    showEnableToggle = false
                )
            }
        }
    }
}

@Composable
fun MosqueRemoteSecurityPane(
    settings: AppSettings,
    isPhoneControllerRunning: Boolean,
    phoneControllerUrl: String?,
    onTogglePhoneController: (Boolean) -> Unit,
    onSetPhoneControllerAlwaysOn: (Boolean) -> Unit = {},
    onSetAutoBootEnabled: (Boolean) -> Unit = {},
    onResetAppData: () -> Unit = {},
    onOpenPairPhone: () -> Unit = {},
    onRevokePairedDevice: (String) -> Unit = {},
    onSetPairedTokenExpiryDays: (Int) -> Unit = {},
    onOpenChangePin: () -> Unit,
    onResetPin: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    Text(
        text = stringResource(R.string.settings_section_security),
        style = TvTypography.CardTitle.copy(color = colorScheme.secondary)
    )

    val pinCardShape = RoundedCornerShape(12.dp)
    Card(
        onClick = onOpenChangePin,
        colors = tvSelectableCardColors(selected = false),
        shape = CardDefaults.shape(pinCardShape),
        scale = tvCardScale(1.0f),
        border = tvSelectableCardBorder(selected = false, shape = pinCardShape),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (settings.hasCustomPin) colorScheme.primary else colorScheme.secondary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (settings.hasCustomPin) stringResource(R.string.settings_custom_pin_active) else stringResource(R.string.settings_using_default_pin),
                        style = TvTypography.CardTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface)
                    )
                    Text(
                        text = if (settings.hasCustomPin) stringResource(R.string.settings_custom_pin_desc) else stringResource(R.string.settings_pin_warning_desc),
                        style = TvTypography.BodyLabel.copy(fontSize = 13.sp, color = colorScheme.onSurface.copy(alpha = 0.8f))
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .background(colorScheme.primary, RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_btn_change_admin_pin),
                    style = TvTypography.ButtonText.copy(fontSize = 13.sp, color = Color.White)
                )
            }
        }
    }

    if (settings.hasCustomPin) {
        val resetBtnShape = RoundedCornerShape(8.dp)
        Surface(
            onClick = onResetPin,
            shape = ClickableSurfaceDefaults.shape(resetBtnShape),
            scale = tvSurfaceScale(1.02f),
            colors = tvSelectableSurfaceColors(selected = false),
            border = tvSelectableSurfaceBorder(selected = false, shape = resetBtnShape)
        ) {
            Text(
                text = stringResource(R.string.btn_reset_pin),
                style = TvTypography.ButtonText.copy(fontSize = 14.sp, color = colorScheme.onSurface),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }

    Text(
        text = stringResource(R.string.settings_section_phone_controller),
        style = TvTypography.CardTitle.copy(color = colorScheme.secondary)
    )

    val phoneShape = RoundedCornerShape(12.dp)
    val canUsePhoneController = settings.hasCustomPin
    Surface(
        onClick = {
            if (canUsePhoneController) {
                onTogglePhoneController(!isPhoneControllerRunning)
            } else {
                onOpenChangePin()
            }
        },
        shape = ClickableSurfaceDefaults.shape(phoneShape),
        scale = tvSurfaceScale(1.0f),
        colors = tvSelectableSurfaceColors(
            selected = isPhoneControllerRunning && canUsePhoneController,
            containerColor = if (isPhoneControllerRunning && canUsePhoneController) colorScheme.primary.copy(alpha = 0.16f) else colorScheme.surface
        ),
        border = tvSelectableSurfaceBorder(selected = isPhoneControllerRunning && canUsePhoneController, shape = phoneShape),
        modifier = Modifier.fillMaxWidth()
    ) {
        val activeDevicesCount = settings.pairedDevices.count { !it.isRevoked }
        val tvDisplayName = settings.deviceName.ifBlank { stringResource(AppR.string.tv_identity_unnamed) }
            .let { n -> if (settings.roomGroup.isNotBlank()) "$n (${settings.roomGroup})" else n }
        val shortId = settings.deviceId.take(8).ifBlank { "pending" }
        val keyFingerprint = remember(settings.deviceEcPublicKeyBase64) {
            com.salatsign.tv.security.PeerJoinCrypto.keyFingerprint(settings.deviceEcPublicKeyBase64)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (isPhoneControllerRunning && canUsePhoneController) {
                    stringResource(R.string.settings_phone_controller_on)
                } else {
                    stringResource(R.string.settings_phone_controller_off)
                },
                style = TvTypography.CardTitle.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isPhoneControllerRunning && canUsePhoneController) colorScheme.primary else colorScheme.onSurface
                )
            )
            Text(
                text = stringResource(AppR.string.tv_identity_summary, tvDisplayName, shortId, activeDevicesCount),
                style = TvTypography.BodyLabel.copy(fontSize = 13.sp, color = colorScheme.onSurface.copy(alpha = 0.85f))
            )
            val isMultiTvLinked = settings.groupSecretHex.isNotBlank() || settings.peerTvs.isNotEmpty()
            if (isMultiTvLinked && keyFingerprint.isNotBlank()) {
                Text(
                    text = stringResource(AppR.string.tv_key_fingerprint, keyFingerprint),
                    style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.secondary)
                )
            }
            Text(
                text = if (canUsePhoneController) {
                    stringResource(AppR.string.always_on_desc)
                } else {
                    stringResource(AppR.string.phone_controller_requires_custom_pin)
                },
                style = TvTypography.BodyLabel.copy(
                    fontSize = 13.sp,
                    color = if (canUsePhoneController) colorScheme.onSurface.copy(alpha = 0.78f) else colorScheme.secondary
                )
            )
            if (isPhoneControllerRunning && canUsePhoneController) {
                Text(
                    text = if (!phoneControllerUrl.isNullOrBlank()) {
                        stringResource(R.string.settings_phone_controller_url, phoneControllerUrl)
                    } else {
                        stringResource(R.string.settings_phone_controller_no_wifi)
                    },
                    style = TvTypography.CardTitle.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.secondary
                    )
                )
            }
        }
    }

    val controllerActive = isPhoneControllerRunning && canUsePhoneController

    // Pair Phone (QR & one-time code) — enabled only while Phone Controller is running
    val pairBtnShape = RoundedCornerShape(12.dp)
    Surface(
        onClick = { onOpenPairPhone() },
        enabled = controllerActive,
        shape = ClickableSurfaceDefaults.shape(pairBtnShape),
        scale = tvSurfaceScale(1.0f),
        colors = tvSelectableSurfaceColors(
            selected = false,
            containerColor = if (controllerActive) colorScheme.primary.copy(alpha = 0.14f) else colorScheme.surface.copy(alpha = 0.5f)
        ),
        border = tvSelectableSurfaceBorder(selected = false, shape = pairBtnShape),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(AppR.string.pair_btn_open),
                style = TvTypography.CardTitle.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.primary.copy(alpha = if (controllerActive) 1f else 0.45f)
                )
            )
            Text(
                text = stringResource(AppR.string.pair_btn_open_desc),
                style = TvTypography.BodyLabel.copy(
                    fontSize = 13.sp,
                    color = colorScheme.onSurface.copy(alpha = if (controllerActive) 0.8f else 0.42f)
                )
            )
        }
    }

    // Inactivity auto-expiry chips (enabled only while Phone Controller is running)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(AppR.string.pair_expiry_label),
            style = TvTypography.BodyLabel.copy(
                fontSize = 14.sp,
                color = colorScheme.onSurface.copy(alpha = if (controllerActive) 0.85f else 0.42f)
            )
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                0 to stringResource(AppR.string.pair_expiry_never),
                30 to stringResource(AppR.string.pair_expiry_30d),
                90 to stringResource(AppR.string.pair_expiry_90d)
            ).forEach { (days, label) ->
                val isSelected = settings.pairedTokenExpiryDays == days
                val chipShape = RoundedCornerShape(10.dp)
                Surface(
                    onClick = { onSetPairedTokenExpiryDays(days) },
                    enabled = controllerActive,
                    shape = ClickableSurfaceDefaults.shape(chipShape),
                    scale = tvSurfaceScale(1.02f),
                    colors = tvSelectableSurfaceColors(selected = isSelected && controllerActive),
                    border = tvSelectableSurfaceBorder(selected = isSelected && controllerActive, shape = chipShape)
                ) {
                    Text(
                        text = label,
                        style = TvTypography.ButtonText.copy(
                            fontSize = 14.sp,
                            color = colorScheme.onSurface.copy(alpha = if (controllerActive) 1f else 0.42f)
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }

    // Active Paired Devices list with instant Revoke
    val activeDevices = settings.pairedDevices.filterNot { it.isRevoked }
    Text(
        text = stringResource(AppR.string.pair_devices_title, activeDevices.size),
        style = TvTypography.CardTitle.copy(color = colorScheme.secondary)
    )
    if (activeDevices.isEmpty()) {
        Text(
            text = stringResource(AppR.string.pair_devices_empty),
            style = TvTypography.BodyLabel.copy(fontSize = 14.sp, color = colorScheme.onSurface.copy(alpha = 0.72f))
        )
    } else {
        activeDevices.forEach { device ->
            val rowShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colorScheme.surface, rowShape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.deviceName,
                        style = TvTypography.CardTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colorScheme.onSurface)
                    )
                }
                val revokeShape = RoundedCornerShape(8.dp)
                Surface(
                    onClick = { onRevokePairedDevice(device.deviceId) },
                    shape = ClickableSurfaceDefaults.shape(revokeShape),
                    scale = tvSurfaceScale(1.02f),
                    colors = tvSelectableSurfaceColors(selected = false),
                    border = tvSelectableSurfaceBorder(selected = false, shape = revokeShape)
                ) {
                    Text(
                        text = stringResource(AppR.string.pair_btn_revoke),
                        style = TvTypography.ButtonText.copy(fontSize = 13.sp, color = Color(0xFFFCA5A5)),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    Text(
        text = stringResource(AppR.string.auto_boot_section_title),
        style = TvTypography.CardTitle.copy(color = colorScheme.secondary)
    )

    val autoBootShape = RoundedCornerShape(12.dp)
    Surface(
        onClick = { onSetAutoBootEnabled(!settings.autoBootEnabled) },
        shape = ClickableSurfaceDefaults.shape(autoBootShape),
        scale = tvSurfaceScale(1.0f),
        colors = tvSelectableSurfaceColors(
            selected = settings.autoBootEnabled,
            containerColor = if (settings.autoBootEnabled) colorScheme.primary.copy(alpha = 0.16f) else colorScheme.surface
        ),
        border = tvSelectableSurfaceBorder(selected = settings.autoBootEnabled, shape = autoBootShape),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (settings.autoBootEnabled) {
                    stringResource(AppR.string.auto_boot_title_on)
                } else {
                    stringResource(AppR.string.auto_boot_title_off)
                },
                style = TvTypography.CardTitle.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (settings.autoBootEnabled) colorScheme.primary else colorScheme.onSurface
                )
            )
            Text(
                text = stringResource(AppR.string.auto_boot_desc),
                style = TvTypography.BodyLabel.copy(
                    fontSize = 13.sp,
                    color = colorScheme.onSurface.copy(alpha = 0.78f)
                )
            )
        }
    }

    val resetCardShape = RoundedCornerShape(12.dp)
    Surface(
        onClick = { showResetConfirmDialog = true },
        shape = ClickableSurfaceDefaults.shape(resetCardShape),
        scale = tvSurfaceScale(1.0f),
        colors = tvSelectableSurfaceColors(
            selected = false,
            containerColor = colorScheme.surface
        ),
        border = tvSelectableSurfaceBorder(selected = false, shape = resetCardShape),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(AppR.string.reset_btn_title),
                style = TvTypography.CardTitle.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFCA5A5)
                )
            )
            Text(
                text = stringResource(AppR.string.reset_btn_desc),
                style = TvTypography.BodyLabel.copy(
                    fontSize = 13.sp,
                    color = colorScheme.onSurface.copy(alpha = 0.78f)
                )
            )
        }
    }

    if (showResetConfirmDialog) {
        Dialog(
            onDismissRequest = { showResetConfirmDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .width(560.dp)
                    .background(colorScheme.surface, RoundedCornerShape(16.dp))
                    .padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = stringResource(AppR.string.reset_confirm_title),
                    style = TvTypography.CardTitle.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                )
                Text(
                    text = stringResource(AppR.string.reset_confirm_body),
                    style = TvTypography.BodyLabel.copy(
                        fontSize = 15.sp,
                        color = colorScheme.onSurface.copy(alpha = 0.85f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                ) {
                    val btnShape = RoundedCornerShape(10.dp)
                    Surface(
                        onClick = { showResetConfirmDialog = false },
                        shape = ClickableSurfaceDefaults.shape(btnShape),
                        scale = tvSurfaceScale(1.02f),
                        colors = tvSelectableSurfaceColors(selected = false),
                        border = tvSelectableSurfaceBorder(selected = false, shape = btnShape)
                    ) {
                        Text(
                            text = stringResource(AppR.string.reset_cancel_btn),
                            style = TvTypography.ButtonText.copy(fontSize = 15.sp, color = colorScheme.onSurface),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                    Surface(
                        onClick = {
                            showResetConfirmDialog = false
                            onResetAppData()
                        },
                        shape = ClickableSurfaceDefaults.shape(btnShape),
                        scale = tvSurfaceScale(1.02f),
                        colors = tvSelectableSurfaceColors(
                            selected = false,
                            containerColor = Color(0xFF991B1B)
                        ),
                        border = tvSelectableSurfaceBorder(selected = false, shape = btnShape)
                    ) {
                        Text(
                            text = stringResource(AppR.string.reset_confirm_btn),
                            style = TvTypography.ButtonText.copy(fontSize = 15.sp, color = Color.White),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MosqueAboutPane() {
    val colorScheme = MaterialTheme.colorScheme
    SettingsAboutCard(
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE,
        extraCredits = {
            Text(
                text = stringResource(R.string.about_quran_tanzil),
                style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.onSurface.copy(alpha = 0.72f))
            )
            Text(
                text = stringResource(R.string.about_quran_en),
                style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.onSurface.copy(alpha = 0.72f))
            )
            Text(
                text = stringResource(R.string.about_quran_id),
                style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.onSurface.copy(alpha = 0.72f))
            )
        }
    )
}
