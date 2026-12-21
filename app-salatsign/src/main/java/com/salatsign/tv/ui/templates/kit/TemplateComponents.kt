// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors

package com.salatsign.tv.ui.templates.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.salatsign.tv.data.model.TemplateSlideData
import com.salatsign.tv.ui.common.overscanPadding
import com.salatsign.tv.ui.templates.contract.SlideTemplate
import com.salatsign.tv.ui.templates.contract.TemplateRenderContext
import com.salatsign.tv.ui.theme.TvTypography

/**
 * Root of every template. Fills the screen with the theme background, an optional subtle Islamic
 * geometric pattern and accent bars, and applies the TV overscan-safe padding (48dp / 27dp).
 */
@Composable
fun TemplateScaffold(
    modifier: Modifier = Modifier,
    showGeometricPattern: Boolean = true,
    topAccentBar: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(colorScheme.surfaceVariant, colorScheme.background)))
    ) {
        if (showGeometricPattern) IslamicGeometricPatternBackground()
        if (topAccentBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(colorScheme.primary)
            )
        }
        Box(modifier = Modifier.fillMaxSize().overscanPadding()) { content() }
    }
}

/** Faint repeating ring-and-diamond lattice drawn with the theme's secondary colour. */
@Composable
fun IslamicGeometricPatternBackground(modifier: Modifier = Modifier, alpha: Float = 0.06f) {
    val color = MaterialTheme.colorScheme.secondary.copy(alpha = alpha)
    Canvas(modifier = modifier.fillMaxSize()) {
        val step = 72.dp.toPx()
        val r = 22.dp.toPx()
        val stroke = Stroke(width = 1.5.dp.toPx())
        var y = step / 2
        while (y < size.height + step) {
            var x = step / 2
            while (x < size.width + step) {
                drawCircle(color = color, radius = r, center = Offset(x, y), style = stroke)
                drawRect(color = color, topLeft = Offset(x - r * 0.55f, y - r * 0.55f), size = Size(r * 1.1f, r * 1.1f), style = stroke)
                x += step
            }
            y += step
        }
    }
}

/** Thin rule with a centred diamond, used under headings. */
@Composable
fun OrnamentalDiamondDivider(modifier: Modifier = Modifier, width: Dp = 220.dp) {
    val color = MaterialTheme.colorScheme.secondary
    Canvas(modifier = modifier.width(width).height(14.dp)) {
        val cy = size.height / 2
        val gap = 14.dp.toPx()
        val cx = size.width / 2
        drawLine(color, Offset(0f, cy), Offset(cx - gap, cy), strokeWidth = 2.dp.toPx())
        drawLine(color, Offset(cx + gap, cy), Offset(size.width, cy), strokeWidth = 2.dp.toPx())
        val d = 6.dp.toPx()
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(cx, cy - d)
            lineTo(cx + d, cy)
            lineTo(cx, cy + d)
            lineTo(cx - d, cy)
            close()
        }
        drawPath(path, color)
    }
}

/** Centred heading block: eyebrow, large heading, optional subtitle and divider. */
@Composable
fun TemplateHeaderBlock(
    heading: String,
    modifier: Modifier = Modifier,
    eyebrow: String = "",
    subtitle: String = "",
    showDivider: Boolean = true,
    compact: Boolean = false
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)
    ) {
        if (eyebrow.isNotBlank()) {
            Text(
                text = eyebrow.uppercase(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TvTypography.BodyLabel.copy(
                    fontSize = if (compact) 16.sp else 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp,
                    color = colorScheme.secondary
                )
            )
        }
        Text(
            text = heading,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TvTypography.HeaderTitle.copy(
                fontSize = if (compact) 36.sp else 46.sp,
                lineHeight = if (compact) 42.sp else 52.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colorScheme.primary
            )
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = TvTypography.BodyLabel.copy(fontSize = if (compact) 18.sp else 22.sp, color = colorScheme.onBackground.copy(alpha = 0.85f))
            )
        }
        if (showDivider) OrnamentalDiamondDivider()
    }
}

/** Rounded badge for day pills and inline tags. */
@Composable
fun TemplatePillBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    subText: String = ""
) {
    Column(
        modifier = modifier
            .background(containerColor, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TvTypography.ButtonText.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = contentColor)
        )
        if (subText.isNotBlank()) {
            Text(
                text = subText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TvTypography.BodyLabel.copy(fontSize = 14.sp, color = contentColor.copy(alpha = 0.9f))
            )
        }
    }
}

/** Offline QR code on a white quiet-zone pad so it scans in every theme. Draws nothing if encoding fails. */
@Composable
fun TemplateQrCode(payload: String, modifier: Modifier = Modifier, size: Dp = 180.dp) {
    val matrix: BitMatrix? = remember(payload) {
        if (payload.isBlank()) {
            null
        } else {
            runCatching {
                QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 1))
            }.getOrNull()
        }
    }
    if (matrix == null) return
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = matrix.width
            val h = matrix.height
            if (w <= 0 || h <= 0) return@Canvas
            val cellW = this.size.width / w
            val cellH = this.size.height / h
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (matrix.get(x, y)) {
                        drawRect(
                            color = Color(0xFF0A1D15),
                            topLeft = Offset(x * cellW, y * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

/** Mosque identity strip (logo, name, subtitle, optional note). Renders nothing when everything is blank. */
@Composable
fun TemplateMosqueFooter(
    context: TemplateRenderContext,
    modifier: Modifier = Modifier,
    extraNote: String = ""
) {
    val colorScheme = MaterialTheme.colorScheme
    val text = listOf(context.mosqueName, context.mosqueSubtitle, extraNote).filter { it.isNotBlank() }.joinToString("  •  ")
    val logo = context.mosqueLogoFile?.takeIf { it.exists() }
    if (text.isBlank() && logo == null) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (logo != null) {
            AsyncImage(
                model = logo,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                contentScale = ContentScale.Fit
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        if (text.isNotBlank()) {
            Text(
                text = text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TvTypography.BodyLabel.copy(fontSize = 18.sp, color = colorScheme.onBackground.copy(alpha = 0.8f))
            )
        }
    }
}

/**
 * 16:9 miniature of a template. Lays the template out on a fixed 960x540dp canvas and scales it to
 * the available width, so previews in the pickers match what the TV shows.
 */
@Composable
fun TemplateScaledPreview(
    template: SlideTemplate,
    data: TemplateSlideData,
    context: TemplateRenderContext,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(10.dp))
    ) {
        val scale = (maxWidth.value / 960f).coerceAtLeast(0.01f)
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * scale, base.fontScale)) {
            Box(modifier = Modifier.requiredSize(960.dp, 540.dp)) {
                template.Render(data = data, context = context, modifier = Modifier.fillMaxSize())
            }
        }
    }
}
