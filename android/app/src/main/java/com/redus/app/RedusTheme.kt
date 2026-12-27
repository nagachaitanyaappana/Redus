package com.redus.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF0F172A)
val SecondaryInk = Color(0xFF475569)
val Muted = Color(0xFF64748B)
val Accent = Color(0xFF2563EB)
val AccentDark = Color(0xFF1D4ED8)
val AccentSoft = Color(0xFFEFF6FF)
val AccentBorder = Color(0xFFBFDBFE)
val CanvasBg = Color(0xFFF4F6FA)
val CardBg = Color(0xFFFFFFFF)
val BorderColor = Color(0xFFE2E8F0)
val SubtleBg = Color(0xFFF1F5F9)
val HeroTop = Color(0xFF0F172A)
val HeroBottom = Color(0xFF1E293B)
val HeroBorder = Color(0xFF283548)
val HeroTile = Color(0xFF1B273A)
val LiveGreen = Color(0xFF059669)
val LiveDot = Color(0xFF10B981)
val LiveSoft = Color(0xFFECFDF5)
val LiveBorder = Color(0xFFA7F3D0)
val WarnText = Color(0xFFB45309)
val WarnSoft = Color(0xFFFFFBEB)
val WarnBorder = Color(0xFFFDE68A)
val DangerText = Color(0xFFDC2626)
val DangerSoft = Color(0xFFFEF2F2)
val DangerBorder = Color(0xFFFECACA)

val RedusColorScheme = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = AccentSoft,
    onPrimaryContainer = AccentDark,
    background = CanvasBg,
    surface = CardBg,
    surfaceContainer = CardBg,
    surfaceContainerLow = CanvasBg,
    surfaceContainerHigh = SubtleBg,
    onBackground = Ink,
    onSurface = Ink,
    onSurfaceVariant = Muted,
    outline = BorderColor,
    error = DangerText
)

@Composable
fun RedusTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RedusColorScheme, content = content)
}

@Composable
fun StatusBarScrim(color: Color = CanvasBg) {
    val heightDp = with(LocalDensity.current) {
        (WindowInsets.statusBars.getTop(this) * 1.15f).toDp()
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        color.copy(alpha = 0.96f),
                        color.copy(alpha = 0.78f),
                        Color.Transparent
                    )
                )
            )
    )
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    borderColor: Color,
    contentColor: Color,
    dotColor: Color? = null
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun SectionHeading(title: String, trailing: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )
        if (trailing != null) {
            Text(
                text = trailing,
                fontSize = 12.sp,
                color = Muted
            )
        }
    }
}

@Composable
fun UrlActionRow(
    label: String,
    url: String,
    isCopied: Boolean,
    onCopy: () -> Unit,
    onOpen: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onCopy),
        shape = RoundedCornerShape(12.dp),
        color = AccentSoft,
        border = BorderStroke(1.dp, AccentBorder)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = Muted,
                    maxLines = 1
                )
                Text(
                    text = url,
                    color = AccentDark,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCopy)
                    .semantics { contentDescription = "Copy $url" },
                shape = RoundedCornerShape(8.dp),
                color = if (isCopied) LiveSoft else CardBg,
                border = BorderStroke(1.dp, if (isCopied) LiveBorder else AccentBorder)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isCopied) "Copied" else "Copy",
                        color = if (isCopied) LiveGreen else AccentDark,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpen)
                    .semantics { contentDescription = "Open $url in browser" },
                shape = RoundedCornerShape(8.dp),
                color = CardBg,
                border = BorderStroke(1.dp, AccentBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    OpenIcon(color = AccentDark, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
fun MetricTile(
    value: String,
    label: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = if (highlighted) Color(0xFF0E2A26) else HeroTile,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (highlighted) Color(0xFF1A4B40) else Color(0xFF283548))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = value,
                color = if (highlighted) Color(0xFF6EE7B7) else Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = label,
                color = Color(0xFF94A3B8),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HomeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = size.minDimension * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val roof = Path().apply {
            moveTo(w * 0.14f, h * 0.48f)
            lineTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.48f)
        }
        val body = Path().apply {
            moveTo(w * 0.24f, h * 0.42f)
            lineTo(w * 0.24f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.42f)
        }
        drawPath(roof, color, style = stroke)
        drawPath(body, color, style = stroke)
    }
}

@Composable
fun FolderIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = size.minDimension * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(w * 0.12f, h * 0.28f)
            lineTo(w * 0.40f, h * 0.28f)
            lineTo(w * 0.48f, h * 0.38f)
            lineTo(w * 0.88f, h * 0.38f)
            lineTo(w * 0.88f, h * 0.80f)
            lineTo(w * 0.12f, h * 0.80f)
            close()
        }
        drawPath(path, color, style = stroke)
    }
}

@Composable
fun CpuIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = size.minDimension * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.24f, h * 0.24f),
            size = Size(w * 0.52f, h * 0.52f),
            cornerRadius = CornerRadius(w * 0.09f),
            style = stroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.39f, h * 0.39f),
            size = Size(w * 0.22f, h * 0.22f),
            cornerRadius = CornerRadius(w * 0.04f),
            style = stroke
        )
        listOf(0.38f, 0.62f).forEach { pos ->
            drawLine(color, Offset(w * pos, h * 0.10f), Offset(w * pos, h * 0.24f), stroke.width, StrokeCap.Round)
            drawLine(color, Offset(w * pos, h * 0.76f), Offset(w * pos, h * 0.90f), stroke.width, StrokeCap.Round)
            drawLine(color, Offset(w * 0.10f, h * pos), Offset(w * 0.24f, h * pos), stroke.width, StrokeCap.Round)
            drawLine(color, Offset(w * 0.76f, h * pos), Offset(w * 0.90f, h * pos), stroke.width, StrokeCap.Round)
        }
    }
}

@Composable
fun DatabaseIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = size.minDimension * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawOval(
            color = color,
            topLeft = Offset(w * 0.16f, h * 0.14f),
            size = Size(w * 0.68f, h * 0.24f),
            style = stroke
        )
        drawLine(color, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.16f, h * 0.74f), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.84f, h * 0.26f), Offset(w * 0.84f, h * 0.74f), stroke.width, StrokeCap.Round)
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.16f, h * 0.38f),
            size = Size(w * 0.68f, h * 0.24f),
            style = stroke
        )
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.16f, h * 0.62f),
            size = Size(w * 0.68f, h * 0.24f),
            style = stroke
        )
    }
}

@Composable
fun CodeIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        val left = Path().apply {
            moveTo(w * 0.34f, h * 0.28f)
            lineTo(w * 0.12f, h * 0.50f)
            lineTo(w * 0.34f, h * 0.72f)
        }
        val right = Path().apply {
            moveTo(w * 0.66f, h * 0.28f)
            lineTo(w * 0.88f, h * 0.50f)
            lineTo(w * 0.66f, h * 0.72f)
        }
        drawPath(left, color = color, style = stroke)
        drawPath(right, color = color, style = stroke)
        drawLine(color, Offset(w * 0.55f, h * 0.20f), Offset(w * 0.45f, h * 0.80f), stroke.width, StrokeCap.Round)
    }
}

@Composable
fun PlayIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.20f, size.height * 0.14f)
            lineTo(size.width * 0.86f, size.height * 0.50f)
            lineTo(size.width * 0.20f, size.height * 0.86f)
            close()
        }
        drawPath(path, color = color)
    }
}

@Composable
fun StopIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.08f, size.height * 0.08f),
            size = Size(size.width * 0.84f, size.height * 0.84f),
            cornerRadius = CornerRadius(size.minDimension * 0.18f)
        )
    }
}

@Composable
fun OpenIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = size.minDimension * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val box = Path().apply {
            moveTo(w * 0.46f, h * 0.22f)
            lineTo(w * 0.20f, h * 0.22f)
            lineTo(w * 0.20f, h * 0.82f)
            lineTo(w * 0.80f, h * 0.82f)
            lineTo(w * 0.80f, h * 0.54f)
        }
        drawPath(box, color = color, style = stroke)
        drawLine(color, Offset(w * 0.48f, h * 0.52f), Offset(w * 0.84f, h * 0.16f), stroke.width, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(w * 0.58f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.42f)
        }
        drawPath(arrow, color = color, style = stroke)
    }
}

@Composable
fun PlusIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.13f
        drawLine(color, Offset(size.width * 0.5f, size.height * 0.18f), Offset(size.width * 0.5f, size.height * 0.82f), strokeWidth, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.18f, size.height * 0.5f), Offset(size.width * 0.82f, size.height * 0.5f), strokeWidth, StrokeCap.Round)
    }
}
