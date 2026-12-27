// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.salatsign.tv.R as AppR
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.TemplateSchema
import com.salatsign.tv.ui.common.tvSelectableSurfaceBorder
import com.salatsign.tv.ui.common.tvSelectableSurfaceColors
import com.salatsign.tv.ui.common.tvSurfaceScale
import com.salatsign.tv.ui.mosque.rememberTemplateRenderContext
import com.salatsign.tv.ui.templates.SlideTemplateRegistry
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.ui.templates.kit.TemplateScaledPreview
import com.salatsign.tv.ui.theme.TvTypography

/** D-pad picker listing every registered template with a live 16:9 preview of the focused one. */
@Composable
fun TemplatePickerDialog(
    settings: AppSettings,
    onPick: (SlideTemplate) -> Unit,
    onDismiss: () -> Unit,
    onUserInteraction: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val templates = SlideTemplateRegistry.all
    val language = templateLanguage(settings)
    var focusedId by remember { mutableStateOf(templates.firstOrNull()?.id) }
    val firstFocus = remember { FocusRequester() }
    val renderContext = rememberTemplateRenderContext(settings, null)
    val focused = templates.firstOrNull { it.id == focusedId } ?: templates.firstOrNull()

    LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false, usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 48.dp, vertical = 27.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 960.dp)
                    .fillMaxWidth()
                    .background(colorScheme.background, RoundedCornerShape(16.dp))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(AppR.string.settings_template_picker_title),
                    style = TvTypography.HeaderTitle.copy(fontSize = 24.sp, color = colorScheme.primary)
                )
                Text(
                    text = stringResource(AppR.string.settings_template_picker_subtitle),
                    style = TvTypography.BodyLabel.copy(fontSize = 14.sp, color = colorScheme.onSurface.copy(alpha = 0.8f))
                )
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        templates.forEachIndexed { index, template ->
                            val shape = RoundedCornerShape(10.dp)
                            Surface(
                                onClick = {
                                    onUserInteraction()
                                    onPick(template)
                                },
                                shape = ClickableSurfaceDefaults.shape(shape),
                                scale = tvSurfaceScale(1.02f),
                                colors = tvSelectableSurfaceColors(selected = template.id == focusedId),
                                border = tvSelectableSurfaceBorder(selected = template.id == focusedId, shape = shape),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                                    .onFocusChanged {
                                        if (it.isFocused) {
                                            onUserInteraction()
                                            focusedId = template.id
                                        }
                                    }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    val isItemSelected = template.id == focusedId
                                    Text(
                                        text = template.name.resolve(language),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TvTypography.CardTitle.copy(
                                            fontSize = 16.sp,
                                            fontWeight = if (isItemSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isItemSelected) colorScheme.primary else colorScheme.onSurface
                                        )
                                    )
                                    Text(
                                        text = stringResource(AppR.string.settings_template_default_duration, template.defaultDurationSeconds),
                                        style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.onSurface.copy(alpha = 0.7f))
                                    )
                                }
                            }
                        }
                    }
                    if (focused != null) {
                        Column(
                            modifier = Modifier.weight(0.55f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TemplateScaledPreview(
                                template = focused,
                                data = TemplateSchema.defaultDataFor(focused.fields),
                                context = renderContext,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Text(
                                text = focused.description.resolve(language),
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                style = TvTypography.BodyLabel.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colorScheme.onSurface
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun templateLanguage(settings: AppSettings): com.salatsign.tv.data.model.AppLanguage =
    if (settings.appLanguage == com.salatsign.tv.data.model.AppLanguage.SYSTEM) {
        com.salatsign.tv.data.model.AppLanguage.EN
    } else {
        settings.appLanguage
    }
