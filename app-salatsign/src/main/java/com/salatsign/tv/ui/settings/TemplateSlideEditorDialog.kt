// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.salatsign.core.tv.R
import com.salatsign.tv.R as AppR
import com.salatsign.tv.data.model.AnnouncementSlide
import com.salatsign.tv.data.model.AppSettings
import com.salatsign.tv.data.model.TemplateColumnKind
import com.salatsign.tv.data.model.TemplateField
import com.salatsign.tv.data.model.TemplateRowColumn
import com.salatsign.tv.data.model.TemplateSchema
import com.salatsign.tv.data.model.TemplateSlideData
import com.salatsign.tv.ui.common.TvEditableTextField
import com.salatsign.tv.ui.common.tvSelectableSurfaceBorder
import com.salatsign.tv.ui.common.tvSelectableSurfaceColors
import com.salatsign.tv.ui.common.tvSurfaceScale
import com.salatsign.tv.ui.mosque.rememberTemplateRenderContext
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.ui.templates.kit.TemplateScaledPreview
import com.salatsign.tv.ui.theme.TvTypography

private val TEMPLATE_DURATION_PRESETS = listOf(10, 15, 20, 30, 45, 60)

/** Generic D-pad editor generated directly from [template]'s declarative [TemplateField] schema. */
@Composable
fun TemplateSlideEditorDialog(
    template: SlideTemplate,
    settings: AppSettings,
    canAddEnabledSlide: Boolean,
    existingSlide: AnnouncementSlide? = null,
    onSave: (data: TemplateSlideData, durationSeconds: Int, enabled: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onUserInteraction: () -> Unit = {}
) {
    val isEditing = existingSlide != null
    val colorScheme = MaterialTheme.colorScheme
    val language = templateLanguage(settings)
    val renderContext = rememberTemplateRenderContext(settings, null)

    var data by remember(template.id, existingSlide?.id) {
        mutableStateOf(TemplateSchema.sanitizeAndMergeDefaults(existingSlide?.templateData, template.fields))
    }
    var durationSeconds by remember(template.id, existingSlide?.id) {
        mutableIntStateOf(existingSlide?.durationSeconds ?: template.defaultDurationSeconds)
    }

    val firstFocusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()

    LaunchedEffect(Unit) {
        runCatching { firstFocusRequester.requestFocus() }
    }

    fun updateField(key: String, value: String) {
        onUserInteraction()
        data = data.copy(fields = data.fields + (key to value))
    }

    fun updateRows(key: String, newRows: List<Map<String, String>>) {
        onUserInteraction()
        data = data.copy(rows = data.rows + (key to newRows))
    }

    val chipShape = RoundedCornerShape(8.dp)
    val btnShape = RoundedCornerShape(10.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 48.dp, vertical = 27.dp)
                .onPreviewKeyEvent {
                    onUserInteraction()
                    false
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 880.dp)
                    .fillMaxWidth()
                    .background(colorScheme.background, RoundedCornerShape(16.dp))
                    .border(2.dp, colorScheme.primary, RoundedCornerShape(16.dp))
                    .verticalScroll(scrollState)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (isEditing) AppR.string.settings_template_editor_edit_title
                                else AppR.string.settings_template_editor_add_title
                            ),
                            style = TvTypography.HeaderTitle.copy(fontSize = 22.sp, color = colorScheme.primary)
                        )
                        Text(
                            text = template.name.resolve(language),
                            style = TvTypography.CardTitle.copy(fontSize = 15.sp, color = colorScheme.secondary)
                        )
                        if (!isEditing && !canAddEnabledSlide) {
                            Text(
                                text = stringResource(AppR.string.settings_text_slide_limit_note),
                                style = TvTypography.BodyLabel.copy(fontSize = 12.sp, color = colorScheme.secondary)
                            )
                        }
                    }
                    TemplateScaledPreview(
                        template = template,
                        data = TemplateSchema.sanitizeAndMergeDefaults(data, template.fields),
                        context = renderContext,
                        modifier = Modifier
                            .width(220.dp)
                            .border(1.dp, colorScheme.onSurface.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                    )
                }

                template.fields.forEachIndexed { idx, field ->
                    val attachFocus = idx == 0
                    when (field) {
                        is TemplateField.Text -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = field.label.resolve(language),
                                    style = TvTypography.BodyLabel.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.secondary
                                    )
                                )
                                TvEditableTextField(
                                    value = data.text(field.key),
                                    onValueChange = { updateField(field.key, it) },
                                    placeholder = field.placeholder.resolve(language),
                                    leadingIcon = Icons.Default.Edit,
                                    accentUnfocusedBorder = true,
                                    maxLength = field.maxLength,
                                    maxLines = if (field.multiline) 4 else 1,
                                    minLines = if (field.multiline) 2 else 1,
                                    modifier = if (attachFocus) Modifier.focusRequester(firstFocusRequester) else Modifier
                                )
                            }
                        }

                        is TemplateField.QrCode -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = field.label.resolve(language),
                                    style = TvTypography.BodyLabel.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.secondary
                                    )
                                )
                                TvEditableTextField(
                                    value = data.text(field.key),
                                    onValueChange = { updateField(field.key, it) },
                                    placeholder = field.placeholder.resolve(language),
                                    leadingIcon = Icons.Default.QrCode2,
                                    accentUnfocusedBorder = true,
                                    maxLength = field.maxLength,
                                    maxLines = 1,
                                    modifier = if (attachFocus) Modifier.focusRequester(firstFocusRequester) else Modifier
                                )
                            }
                        }

                        is TemplateField.Toggle -> {
                            val checked = data.boolean(field.key, field.defaultValue)
                            Surface(
                                onClick = { updateField(field.key, (!checked).toString()) },
                                shape = ClickableSurfaceDefaults.shape(btnShape),
                                scale = tvSurfaceScale(1.01f),
                                colors = tvSelectableSurfaceColors(selected = checked),
                                border = tvSelectableSurfaceBorder(selected = checked, shape = btnShape),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (attachFocus) Modifier.focusRequester(firstFocusRequester) else Modifier)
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
                                            text = field.label.resolve(language),
                                            style = TvTypography.BodyLabel.copy(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colorScheme.onSurface
                                            )
                                        )
                                        val desc = field.description.resolve(language)
                                        if (desc.isNotBlank()) {
                                            Text(
                                                text = desc,
                                                style = TvTypography.BodyLabel.copy(
                                                    fontSize = 12.sp,
                                                    color = colorScheme.onSurface.copy(alpha = 0.72f)
                                                )
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = stringResource(
                                            if (checked) AppR.string.settings_silent_enabled
                                            else AppR.string.settings_silent_disabled
                                        ),
                                        style = TvTypography.ButtonText.copy(
                                            fontSize = 12.sp,
                                            color = if (checked) colorScheme.primary else colorScheme.onSurface.copy(alpha = 0.7f)
                                        )
                                    )
                                }
                            }
                        }

                        is TemplateField.Choice -> {
                            val currentVal = data.text(field.key, field.defaultValue)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = field.label.resolve(language),
                                    style = TvTypography.BodyLabel.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.secondary
                                    )
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    field.options.forEachIndexed { optIdx, option ->
                                        val selected = option.value == currentVal
                                        Surface(
                                            onClick = { updateField(field.key, option.value) },
                                            shape = ClickableSurfaceDefaults.shape(chipShape),
                                            scale = tvSurfaceScale(1.02f),
                                            colors = tvSelectableSurfaceColors(selected = selected, containerColor = colorScheme.surface),
                                            border = tvSelectableSurfaceBorder(selected = selected, shape = chipShape),
                                            modifier = if (attachFocus && optIdx == 0) {
                                                Modifier.focusRequester(firstFocusRequester)
                                            } else {
                                                Modifier
                                            }
                                        ) {
                                            Text(
                                                text = option.label.resolve(language),
                                                style = TvTypography.ButtonText.copy(
                                                    fontSize = 13.sp,
                                                    color = if (selected) colorScheme.primary else colorScheme.onSurface
                                                ),
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        is TemplateField.RowList -> {
                            val rows = data.rows(field.key)
                            val canAdd = rows.size < field.maxRows
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${field.label.resolve(language)} (${rows.size}/${field.maxRows})",
                                        style = TvTypography.BodyLabel.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.secondary
                                        )
                                    )
                                    Surface(
                                        onClick = {
                                            if (canAdd) {
                                                val newRow = field.columns.associate { it.key to it.defaultValue }
                                                updateRows(field.key, rows + newRow)
                                            }
                                        },
                                        enabled = canAdd,
                                        shape = ClickableSurfaceDefaults.shape(chipShape),
                                        scale = tvSurfaceScale(1.02f),
                                        colors = tvSelectableSurfaceColors(selected = false),
                                        border = tvSelectableSurfaceBorder(selected = false, shape = chipShape),
                                        modifier = if (attachFocus) Modifier.focusRequester(firstFocusRequester) else Modifier
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = null,
                                                tint = if (canAdd) colorScheme.primary else colorScheme.onSurface.copy(alpha = 0.4f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = stringResource(AppR.string.settings_template_add_row),
                                                style = TvTypography.ButtonText.copy(
                                                    fontSize = 12.sp,
                                                    color = if (canAdd) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.4f)
                                                )
                                            )
                                        }
                                    }
                                }

                                rows.forEachIndexed { rowIdx, rowMap ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(colorScheme.surface.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                            .border(1.dp, colorScheme.onSurface.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = stringResource(AppR.string.settings_template_row_item, rowIdx + 1),
                                                style = TvTypography.BodyLabel.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colorScheme.onSurface.copy(alpha = 0.75f)
                                                )
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                if (rows.size > 1) {
                                                    Surface(
                                                        onClick = {
                                                            if (rowIdx > 0) {
                                                                val mutable = rows.toMutableList()
                                                                val item = mutable.removeAt(rowIdx)
                                                                mutable.add(rowIdx - 1, item)
                                                                updateRows(field.key, mutable)
                                                            }
                                                        },
                                                        enabled = rowIdx > 0,
                                                        shape = ClickableSurfaceDefaults.shape(chipShape),
                                                        scale = tvSurfaceScale(1.03f),
                                                        colors = tvSelectableSurfaceColors(selected = false),
                                                        border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.KeyboardArrowUp,
                                                            contentDescription = stringResource(AppR.string.settings_slides_move_up),
                                                            tint = if (rowIdx > 0) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.3f),
                                                            modifier = Modifier
                                                                .padding(4.dp)
                                                                .size(16.dp)
                                                        )
                                                    }
                                                    Surface(
                                                        onClick = {
                                                            if (rowIdx < rows.lastIndex) {
                                                                val mutable = rows.toMutableList()
                                                                val item = mutable.removeAt(rowIdx)
                                                                mutable.add(rowIdx + 1, item)
                                                                updateRows(field.key, mutable)
                                                            }
                                                        },
                                                        enabled = rowIdx < rows.lastIndex,
                                                        shape = ClickableSurfaceDefaults.shape(chipShape),
                                                        scale = tvSurfaceScale(1.03f),
                                                        colors = tvSelectableSurfaceColors(selected = false),
                                                        border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.KeyboardArrowDown,
                                                            contentDescription = stringResource(AppR.string.settings_slides_move_down),
                                                            tint = if (rowIdx < rows.lastIndex) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.3f),
                                                            modifier = Modifier
                                                                .padding(4.dp)
                                                                .size(16.dp)
                                                        )
                                                    }
                                                }
                                                val canDelete = rows.size > field.minRows
                                                Surface(
                                                    onClick = {
                                                        if (canDelete) {
                                                            updateRows(field.key, rows.filterIndexed { i, _ -> i != rowIdx })
                                                        }
                                                    },
                                                    enabled = canDelete,
                                                    shape = ClickableSurfaceDefaults.shape(chipShape),
                                                    scale = tvSurfaceScale(1.03f),
                                                    colors = tvSelectableSurfaceColors(selected = false),
                                                    border = tvSelectableSurfaceBorder(selected = false, shape = chipShape)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = stringResource(R.string.btn_delete),
                                                        tint = if (canDelete) Color(0xFFEF4444) else colorScheme.onSurface.copy(alpha = 0.3f),
                                                        modifier = Modifier
                                                            .padding(4.dp)
                                                            .size(16.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            field.columns.forEach { col ->
                                                TemplateRowColumnControl(
                                                    col = col,
                                                    value = rowMap[col.key] ?: col.defaultValue,
                                                    language = language,
                                                    onValueChange = { nextVal ->
                                                        val updated = rows.mapIndexed { i, m ->
                                                            if (i == rowIdx) m + (col.key to nextVal) else m
                                                        }
                                                        updateRows(field.key, updated)
                                                    },
                                                    modifier = Modifier.weight(col.weight.coerceAtLeast(0.5f))
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Display duration chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(AppR.string.settings_text_slide_duration_label),
                        style = TvTypography.BodyLabel.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.secondary
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (secs in TEMPLATE_DURATION_PRESETS) {
                            val selected = durationSeconds == secs
                            Surface(
                                onClick = {
                                    onUserInteraction()
                                    durationSeconds = secs
                                },
                                shape = ClickableSurfaceDefaults.shape(chipShape),
                                scale = tvSurfaceScale(1.02f),
                                colors = tvSelectableSurfaceColors(selected = selected, containerColor = colorScheme.surface),
                                border = tvSelectableSurfaceBorder(selected = selected, shape = chipShape),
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

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                ) {
                    Surface(
                        onClick = onDismiss,
                        shape = ClickableSurfaceDefaults.shape(btnShape),
                        scale = tvSurfaceScale(1.02f),
                        colors = tvSelectableSurfaceColors(selected = false),
                        border = tvSelectableSurfaceBorder(selected = false, shape = btnShape)
                    ) {
                        Text(
                            text = stringResource(AppR.string.settings_template_cancel),
                            style = TvTypography.ButtonText.copy(fontSize = 14.sp, color = colorScheme.onSurface),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                    Surface(
                        onClick = {
                            onUserInteraction()
                            val sanitized = TemplateSchema.sanitizeAndMergeDefaults(data, template.fields)
                            onSave(sanitized, durationSeconds, existingSlide?.enabled ?: canAddEnabledSlide)
                        },
                        shape = ClickableSurfaceDefaults.shape(btnShape),
                        scale = tvSurfaceScale(1.02f),
                        colors = tvSelectableSurfaceColors(selected = true),
                        border = tvSelectableSurfaceBorder(selected = true, shape = btnShape)
                    ) {
                        Text(
                            text = stringResource(
                                if (isEditing) AppR.string.settings_slide_save_changes
                                else AppR.string.settings_text_slide_save
                            ),
                            style = TvTypography.ButtonText.copy(fontSize = 14.sp, color = colorScheme.primary),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateRowColumnControl(
    col: TemplateRowColumn,
    value: String,
    language: com.salatsign.tv.data.model.AppLanguage,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val chipShape = RoundedCornerShape(8.dp)
    when (col.kind) {
        TemplateColumnKind.TEXT -> {
            TvEditableTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = col.placeholder.resolve(language).ifBlank { col.label.resolve(language) },
                maxLength = col.maxLength,
                maxLines = 1,
                textStyle = TvTypography.BodyLabel.copy(fontSize = 14.sp),
                modifier = modifier
            )
        }

        TemplateColumnKind.TOGGLE -> {
            val checked = value.lowercase().toBooleanStrictOrNull() ?: (col.defaultValue.lowercase() == "true")
            Surface(
                onClick = { onValueChange((!checked).toString()) },
                shape = ClickableSurfaceDefaults.shape(chipShape),
                scale = tvSurfaceScale(1.02f),
                colors = tvSelectableSurfaceColors(selected = checked, containerColor = colorScheme.background),
                border = tvSelectableSurfaceBorder(selected = checked, shape = chipShape),
                modifier = modifier
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${col.label.resolve(language)}: ${if (checked) "ON" else "OFF"}",
                        maxLines = 1,
                        style = TvTypography.ButtonText.copy(
                            fontSize = 12.sp,
                            color = if (checked) colorScheme.primary else colorScheme.onSurface.copy(alpha = 0.72f)
                        )
                    )
                }
            }
        }

        TemplateColumnKind.CHOICE -> {
            val options = col.options
            val currentIdx = options.indexOfFirst { it.value == value }.coerceAtLeast(0)
            val currentLabel = options.getOrNull(currentIdx)?.label?.resolve(language) ?: value
            Surface(
                onClick = {
                    if (options.isNotEmpty()) {
                        val next = options[(currentIdx + 1) % options.size]
                        onValueChange(next.value)
                    }
                },
                shape = ClickableSurfaceDefaults.shape(chipShape),
                scale = tvSurfaceScale(1.02f),
                colors = tvSelectableSurfaceColors(selected = false, containerColor = colorScheme.background),
                border = tvSelectableSurfaceBorder(selected = false, shape = chipShape),
                modifier = modifier
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = currentLabel,
                        maxLines = 1,
                        style = TvTypography.ButtonText.copy(fontSize = 12.sp, color = colorScheme.onSurface)
                    )
                }
            }
        }
    }
}
