// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.CardBorder
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.CardScale
import androidx.tv.material3.ClickableSurfaceBorder
import androidx.tv.material3.ClickableSurfaceColors
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ClickableSurfaceScale
import androidx.tv.material3.MaterialTheme
import com.salatsign.tv.ui.theme.AccentEmerald
import com.salatsign.tv.ui.theme.AccentGold
import com.salatsign.tv.ui.theme.CardFocusedBorder
import com.salatsign.tv.ui.theme.DarkSelectedSurface
import com.salatsign.tv.ui.theme.LightSelectedSurface
import com.salatsign.tv.ui.theme.LocalIsDarkTheme

/**
 * Android TV 10-foot UI Overscan Padding:
 * Horizontal: 48.dp
 * Vertical: 27.dp
 */
fun Modifier.overscanPadding(): Modifier =
    this.padding(
        horizontal = 48.dp,
        vertical = 27.dp
    )

/**
 * Standard TV focusable modifier hook.
 * Note: androidx.tv.material3 Surface, Card, and Button already apply native TV focus
 * scaling and a single shape-matched focus border; adding a second border/scale here
 * causes double borders on focused panels.
 */
fun Modifier.tvFocusable(
    shape: Shape = RoundedCornerShape(12.dp),
    focusedScale: Float = 1.05f,
    focusedBorderColor: Color = CardFocusedBorder,
    focusedBorderWidth: Dp = 2.5.dp
): Modifier = this

/**
 * Single-border focus styling for androidx.tv.material3.Card.
 * Reserves borders strictly for D-pad focus; selected/enabled state is communicated via
 * content (e.g. colored ON/OFF text, checkmarks, or tinted surface fill) to avoid visual clutter.
 */
@Composable
fun tvSelectableCardBorder(
    selected: Boolean,
    shape: Shape = RoundedCornerShape(12.dp)
): CardBorder {
    val isDark = LocalIsDarkTheme.current
    val focusWidth = if (isDark) 2.5.dp else 3.dp
    val focusColor = if (isDark) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurface
    return CardDefaults.border(
        border = Border.None,
        focusedBorder = Border(
            border = BorderStroke(focusWidth, focusColor),
            shape = shape
        )
    )
}

/**
 * Unified single-border focus styling for androidx.tv.material3.Surface.
 * Reserves borders strictly for D-pad focus; selected/enabled state is communicated via content.
 */
@Composable
fun tvSelectableSurfaceBorder(
    selected: Boolean = false,
    shape: Shape = RoundedCornerShape(10.dp)
): ClickableSurfaceBorder {
    val isDark = LocalIsDarkTheme.current
    val focusWidth = if (isDark) 2.5.dp else 3.dp
    val focusColor = if (isDark) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurface
    return ClickableSurfaceDefaults.border(
        border = Border.None,
        focusedBorder = Border(
            border = BorderStroke(focusWidth, focusColor),
            shape = shape
        )
    )
}

/**
 * Expands a horizontally scrollable row's clip bounds outward by [bleed] on both left and right
 * edges while keeping its reported layout width unchanged. Pair with matching inner
 * `.padding(horizontal = bleed)` inside `.horizontalScroll(...)` so the first and last chips align
 * flush with sibling controls without clipping androidx.tv.material3's outward focus/selection border.
 */
fun Modifier.horizontalScrollBleed(bleed: Dp = 6.dp): Modifier = this.layout { measurable, constraints ->
    val bleedPx = bleed.roundToPx()
    val expandedMax = if (constraints.hasBoundedWidth) {
        constraints.maxWidth + bleedPx * 2
    } else {
        Constraints.Infinity
    }
    val expandedMin = (constraints.minWidth + bleedPx * 2).coerceAtMost(expandedMax)
    val placeable = measurable.measure(
        constraints.copy(minWidth = expandedMin, maxWidth = expandedMax)
    )
    layout(
        width = (placeable.width - bleedPx * 2).coerceAtLeast(0),
        height = placeable.height
    ) {
        placeable.place(x = -bleedPx, y = 0)
    }
}

private const val FOCUS_SCALE_BOOST = 0.02f
private const val MIN_BANNER_FOCUS_SCALE = 1.01f
private const val MAX_FOCUS_SCALE = 1.06f

/**
 * Controlled focus scale for TV Cards (overrides androidx.tv.material3's aggressive 1.1x default
 * so cards never enlarge outside the viewport or clip into neighbors).
 * Applies a subtle boost over each caller's base scale while keeping full-width banners safe.
 */
@Composable
fun tvCardScale(focusedScale: Float = 1.02f): CardScale =
    CardDefaults.scale(
        focusedScale = if (focusedScale <= 1.0f) {
            MIN_BANNER_FOCUS_SCALE
        } else {
            (focusedScale + FOCUS_SCALE_BOOST).coerceAtMost(MAX_FOCUS_SCALE)
        }
    )

/**
 * Controlled focus scale for TV Surfaces so buttons/chips stand out clearly without clipping.
 */
@Composable
fun tvSurfaceScale(focusedScale: Float = 1.03f): ClickableSurfaceScale =
    ClickableSurfaceDefaults.scale(
        focusedScale = if (focusedScale <= 1.0f) {
            MIN_BANNER_FOCUS_SCALE
        } else {
            (focusedScale + FOCUS_SCALE_BOOST).coerceAtMost(MAX_FOCUS_SCALE)
        }
    )

/**
 * Unified high-contrast colors for androidx.tv.material3.Card in Settings/Wizards.
 * Keeps background color unchanged on focus so D-pad focus is communicated strictly
 * by scale and focus border (never flipping an active green fill back to dark/light).
 */
@Composable
fun tvSelectableCardColors(
    selected: Boolean,
    unselectedContainerColor: Color? = null
): androidx.tv.material3.CardColors {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val base = if (selected) {
        if (isDark) DarkSelectedSurface else LightSelectedSurface
    } else {
        unselectedContainerColor ?: scheme.surface
    }
    return CardDefaults.colors(
        containerColor = base,
        focusedContainerColor = base
    )
}

/**
 * Unified high-contrast colors for androidx.tv.material3.Surface in Settings/Wizards.
 * Uses a distinct emerald tint for selected items and keeps background color unchanged
 * on focus so D-pad focus is communicated strictly by scale and focus border.
 */
@Composable
fun tvSelectableSurfaceColors(
    selected: Boolean = false,
    containerColor: Color? = null
): ClickableSurfaceColors {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val base = containerColor ?: when {
        selected -> if (isDark) DarkSelectedSurface else LightSelectedSurface
        else -> scheme.surface
    }
    return ClickableSurfaceDefaults.colors(
        containerColor = base,
        focusedContainerColor = base,
        contentColor = scheme.onSurface,
        focusedContentColor = scheme.onSurface
    )
}

/**
 * Single-border styling for Prayer Cards:
 * - Active prayer: pulsing emerald border when unfocused, single gold border when focused.
 * - Next prayer: crisp gold border when unfocused, single brighter gold border when focused.
 * Never stacks a second border on top of Card's native focus border.
 */
@Composable
fun tvPrayerCardBorder(
    isActive: Boolean,
    isNext: Boolean,
    shape: Shape = RoundedCornerShape(16.dp)
): CardBorder {
    val pulseAlpha = if (isActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "prayer_card_pulse")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "prayer_card_pulse_alpha"
        )
        animated
    } else {
        1.0f
    }

    val unfocusedBorder = when {
        isActive -> Border(border = BorderStroke(3.dp, AccentEmerald.copy(alpha = pulseAlpha)), shape = shape)
        isNext -> Border(border = BorderStroke(2.dp, AccentGold.copy(alpha = 0.85f)), shape = shape)
        else -> Border.None
    }

    return CardDefaults.border(
        border = unfocusedBorder,
        focusedBorder = Border(
            border = BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)),
            shape = shape
        )
    )
}

/**
 * Pulsing scale modifier for active prayer highlight (gently scales slightly larger
 * without adding a border, matching TV button focus emphasis).
 */
@Composable
fun Modifier.pulsingScale(
    maxScale: Float = 1.03f,
    durationMillis: Int = 1000
): Modifier {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_scale_transition")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = maxScale,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Highlights key name tokens (such as "OK", "Back", or localized equivalents) inside a
 * hint banner string with bold gold styling.
 */
fun highlightKeyHintText(
    text: String,
    keywords: List<String>,
    highlightColor: Color = AccentGold
): AnnotatedString = buildAnnotatedString {
    append(text)
    for (keyword in keywords) {
        val start = text.indexOf(keyword)
        if (start >= 0) {
            addStyle(
                style = SpanStyle(
                    fontWeight = FontWeight.Bold,
                    color = highlightColor
                ),
                start = start,
                end = start + keyword.length
            )
            break
        }
    }
}

/**
 * Pulsing glow border modifier for active prayer highlight.
 */
@Composable
fun Modifier.pulsingGlow(
    shape: Shape = RoundedCornerShape(16.dp),
    glowColor: Color = AccentEmerald
): Modifier {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_transition")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    return this.border(
        width = 3.dp,
        color = glowColor.copy(alpha = alpha),
        shape = shape
    )
}
