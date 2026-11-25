package com.audacityandroid.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audacityandroid.model.AudacityColorPalette
import com.audacityandroid.model.MeterLevels
import com.audacityandroid.model.TimeFormat
import kotlin.math.floor
import kotlin.math.roundToInt

enum class AudacityIconKind {
    PAUSE, PLAY, STOP, SKIP_START, SKIP_END, RECORD, LOOP,
    TOOL_SELECT, TOOL_ENVELOPE, TOOL_DRAW, TOOL_ZOOM, TOOL_MULTI,
    CUT, COPY, PASTE, TRIM, SILENCE, UNDO, REDO,
    ZOOM_IN, ZOOM_OUT, FIT_SEL, FIT_PROJ,
    MIC, SPEAKER, SYNC_LOCK
}

@Composable
fun WinToolbarIconButton(
    palette: AudacityColorPalette,
    icon: AudacityIconKind,
    tooltip: String,
    active: Boolean = false,
    enabled: Boolean = true,
    size: Dp = 26.dp,
    onClick: () -> Unit
) {
    val bg = when {
        !enabled -> palette.buttonBg.copy(alpha = 0.45f)
        active -> palette.buttonActiveBg
        else -> palette.buttonBg
    }
    val borderColor = if (active) palette.accent else palette.buttonBorder
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(3.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(3.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size - 8.dp)) {
            drawAudacityIcon(icon, palette, enabled, active)
        }
    }
}

private fun DrawScope.drawAudacityIcon(
    kind: AudacityIconKind,
    palette: AudacityColorPalette,
    enabled: Boolean,
    active: Boolean
) {
    val w = size.width
    val h = size.height
    val fg = if (!enabled) palette.textDisabled else palette.textPrimary

    when (kind) {
        AudacityIconKind.PAUSE -> {
            val c = if (enabled) Color(0xFF4C8DF6) else palette.textDisabled
            drawRect(c, Offset(w * 0.18f, h * 0.14f), Size(w * 0.24f, h * 0.72f))
            drawRect(c, Offset(w * 0.58f, h * 0.14f), Size(w * 0.24f, h * 0.72f))
        }
        AudacityIconKind.PLAY -> {
            val c = if (enabled) Color(0xFF1DB954) else palette.textDisabled
            val p = Path().apply {
                moveTo(w * 0.2f, h * 0.12f)
                lineTo(w * 0.86f, h * 0.5f)
                lineTo(w * 0.2f, h * 0.88f)
                close()
            }
            drawPath(p, c)
        }
        AudacityIconKind.STOP -> {
            val c = if (enabled) Color(0xFFE5A93C) else palette.textDisabled
            drawRect(c, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f))
        }
        AudacityIconKind.SKIP_START -> {
            val c = if (enabled) Color(0xFF7B8DF2) else palette.textDisabled
            drawRect(c, Offset(w * 0.1f, h * 0.18f), Size(w * 0.12f, h * 0.64f))
            val p1 = Path().apply {
                moveTo(w * 0.55f, h * 0.18f)
                lineTo(w * 0.24f, h * 0.5f)
                lineTo(w * 0.55f, h * 0.82f)
                close()
            }
            val p2 = Path().apply {
                moveTo(w * 0.9f, h * 0.18f)
                lineTo(w * 0.58f, h * 0.5f)
                lineTo(w * 0.9f, h * 0.82f)
                close()
            }
            drawPath(p1, c); drawPath(p2, c)
        }
        AudacityIconKind.SKIP_END -> {
            val c = if (enabled) Color(0xFF7B8DF2) else palette.textDisabled
            drawRect(c, Offset(w * 0.78f, h * 0.18f), Size(w * 0.12f, h * 0.64f))
            val p1 = Path().apply {
                moveTo(w * 0.1f, h * 0.18f)
                lineTo(w * 0.42f, h * 0.5f)
                lineTo(w * 0.1f, h * 0.82f)
                close()
            }
            val p2 = Path().apply {
                moveTo(w * 0.45f, h * 0.18f)
                lineTo(w * 0.76f, h * 0.5f)
                lineTo(w * 0.45f, h * 0.82f)
                close()
            }
            drawPath(p1, c); drawPath(p2, c)
        }
        AudacityIconKind.RECORD -> {
            val c = if (enabled) Color(0xFFEF476F) else palette.textDisabled
            drawCircle(c, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f))
        }
        AudacityIconKind.LOOP -> {
            val c = if (active) Color(0xFF677CE4) else fg
            drawArc(
                color = c,
                startAngle = 35f,
                sweepAngle = 290f,
                useCenter = false,
                topLeft = Offset(w * 0.16f, h * 0.16f),
                size = Size(w * 0.68f, h * 0.68f),
                style = Stroke(width = 2.2f, cap = StrokeCap.Round)
            )
            val arrow = Path().apply {
                moveTo(w * 0.84f, h * 0.25f)
                lineTo(w * 0.86f, h * 0.52f)
                lineTo(w * 0.62f, h * 0.44f)
                close()
            }
            drawPath(arrow, c)
        }
        AudacityIconKind.TOOL_SELECT -> {
            drawLine(fg, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.86f), strokeWidth = 2f)
            drawLine(fg, Offset(w * 0.3f, h * 0.14f), Offset(w * 0.7f, h * 0.14f), strokeWidth = 2f)
            drawLine(fg, Offset(w * 0.3f, h * 0.86f), Offset(w * 0.7f, h * 0.86f), strokeWidth = 2f)
        }
        AudacityIconKind.TOOL_ENVELOPE -> {
            val p = Path().apply {
                moveTo(w * 0.15f, h * 0.2f)
                lineTo(w * 0.5f, h * 0.42f)
                lineTo(w * 0.85f, h * 0.2f)
                moveTo(w * 0.15f, h * 0.8f)
                lineTo(w * 0.5f, h * 0.58f)
                lineTo(w * 0.85f, h * 0.8f)
            }
            drawPath(p, fg, style = Stroke(width = 1.8f))
            drawCircle(palette.accent, w * 0.1f, Offset(w * 0.5f, h * 0.42f))
            drawCircle(palette.accent, w * 0.1f, Offset(w * 0.5f, h * 0.58f))
        }
        AudacityIconKind.TOOL_DRAW -> {
            drawLine(fg, Offset(w * 0.2f, h * 0.8f), Offset(w * 0.78f, h * 0.22f), strokeWidth = 3f)
            drawLine(palette.accent, Offset(w * 0.14f, h * 0.86f), Offset(w * 0.24f, h * 0.76f), strokeWidth = 2f)
        }
        AudacityIconKind.TOOL_ZOOM -> {
            drawCircle(fg, w * 0.27f, Offset(w * 0.42f, h * 0.42f), style = Stroke(2f))
            drawLine(fg, Offset(w * 0.62f, h * 0.62f), Offset(w * 0.86f, h * 0.86f), strokeWidth = 2.6f)
        }
        AudacityIconKind.TOOL_MULTI -> {
            drawLine(fg, Offset(w * 0.5f, h * 0.12f), Offset(w * 0.5f, h * 0.88f), strokeWidth = 1.8f)
            drawLine(fg, Offset(w * 0.15f, h * 0.32f), Offset(w * 0.85f, h * 0.68f), strokeWidth = 1.8f)
            drawLine(fg, Offset(w * 0.85f, h * 0.32f), Offset(w * 0.15f, h * 0.68f), strokeWidth = 1.8f)
        }
        AudacityIconKind.CUT -> {
            drawCircle(fg, w * 0.14f, Offset(w * 0.28f, h * 0.74f), style = Stroke(1.6f))
            drawCircle(fg, w * 0.14f, Offset(w * 0.72f, h * 0.74f), style = Stroke(1.6f))
            drawLine(fg, Offset(w * 0.34f, h * 0.62f), Offset(w * 0.7f, h * 0.16f), strokeWidth = 1.8f)
            drawLine(fg, Offset(w * 0.66f, h * 0.62f), Offset(w * 0.3f, h * 0.16f), strokeWidth = 1.8f)
        }
        AudacityIconKind.COPY -> {
            drawRect(fg, Offset(w * 0.2f, h * 0.16f), Size(w * 0.44f, h * 0.52f), style = Stroke(1.6f))
            drawRect(fg, Offset(w * 0.38f, h * 0.34f), Size(w * 0.44f, h * 0.52f), style = Stroke(1.6f))
        }
        AudacityIconKind.PASTE -> {
            drawRect(fg, Offset(w * 0.22f, h * 0.24f), Size(w * 0.56f, h * 0.64f), style = Stroke(1.6f))
            drawRect(fg, Offset(w * 0.36f, h * 0.12f), Size(w * 0.28f, h * 0.16f))
        }
        AudacityIconKind.TRIM -> {
            drawRect(palette.accent.copy(alpha = 0.35f), Offset(w * 0.3f, h * 0.2f), Size(w * 0.4f, h * 0.6f))
            drawLine(fg, Offset(w * 0.3f, h * 0.15f), Offset(w * 0.3f, h * 0.85f), strokeWidth = 2f)
            drawLine(fg, Offset(w * 0.7f, h * 0.15f), Offset(w * 0.7f, h * 0.85f), strokeWidth = 2f)
        }
        AudacityIconKind.SILENCE -> {
            drawLine(fg, Offset(w * 0.1f, h * 0.5f), Offset(w * 0.9f, h * 0.5f), strokeWidth = 2f)
            drawLine(palette.waveformSample, Offset(w * 0.15f, h * 0.25f), Offset(w * 0.15f, h * 0.75f), strokeWidth = 2f)
            drawLine(palette.waveformSample, Offset(w * 0.85f, h * 0.25f), Offset(w * 0.85f, h * 0.75f), strokeWidth = 2f)
        }
        AudacityIconKind.UNDO -> {
            val p = Path().apply {
                moveTo(w * 0.2f, h * 0.45f)
                lineTo(w * 0.45f, h * 0.2f)
                lineTo(w * 0.45f, h * 0.36f)
                lineTo(w * 0.82f, h * 0.36f)
                lineTo(w * 0.82f, h * 0.75f)
                lineTo(w * 0.66f, h * 0.75f)
                lineTo(w * 0.66f, h * 0.52f)
                lineTo(w * 0.45f, h * 0.52f)
                lineTo(w * 0.45f, h * 0.68f)
                close()
            }
            drawPath(p, if (enabled) Color(0xFF4CA6FF) else palette.textDisabled)
        }
        AudacityIconKind.REDO -> {
            val p = Path().apply {
                moveTo(w * 0.8f, h * 0.45f)
                lineTo(w * 0.55f, h * 0.2f)
                lineTo(w * 0.55f, h * 0.36f)
                lineTo(w * 0.18f, h * 0.36f)
                lineTo(w * 0.18f, h * 0.75f)
                lineTo(w * 0.34f, h * 0.75f)
                lineTo(w * 0.34f, h * 0.52f)
                lineTo(w * 0.55f, h * 0.52f)
                lineTo(w * 0.55f, h * 0.68f)
                close()
            }
            drawPath(p, if (enabled) Color(0xFF4CA6FF) else palette.textDisabled)
        }
        AudacityIconKind.ZOOM_IN -> {
            drawCircle(fg, w * 0.26f, Offset(w * 0.42f, h * 0.42f), style = Stroke(1.8f))
            drawLine(fg, Offset(w * 0.42f, h * 0.28f), Offset(w * 0.42f, h * 0.56f), strokeWidth = 1.6f)
            drawLine(fg, Offset(w * 0.28f, h * 0.42f), Offset(w * 0.56f, h * 0.42f), strokeWidth = 1.6f)
            drawLine(fg, Offset(w * 0.62f, h * 0.62f), Offset(w * 0.86f, h * 0.86f), strokeWidth = 2.4f)
        }
        AudacityIconKind.ZOOM_OUT -> {
            drawCircle(fg, w * 0.26f, Offset(w * 0.42f, h * 0.42f), style = Stroke(1.8f))
            drawLine(fg, Offset(w * 0.28f, h * 0.42f), Offset(w * 0.56f, h * 0.42f), strokeWidth = 1.6f)
            drawLine(fg, Offset(w * 0.62f, h * 0.62f), Offset(w * 0.86f, h * 0.86f), strokeWidth = 2.4f)
        }
        AudacityIconKind.FIT_SEL -> {
            drawLine(fg, Offset(w * 0.14f, h * 0.5f), Offset(w * 0.86f, h * 0.5f), strokeWidth = 1.8f)
            drawLine(palette.accent, Offset(w * 0.14f, h * 0.2f), Offset(w * 0.14f, h * 0.8f), strokeWidth = 2f)
            drawLine(palette.accent, Offset(w * 0.86f, h * 0.2f), Offset(w * 0.86f, h * 0.8f), strokeWidth = 2f)
        }
        AudacityIconKind.FIT_PROJ -> {
            drawLine(fg, Offset(w * 0.12f, h * 0.5f), Offset(w * 0.88f, h * 0.5f), strokeWidth = 1.8f)
            drawLine(fg, Offset(w * 0.32f, h * 0.28f), Offset(w * 0.12f, h * 0.5f), strokeWidth = 1.8f)
            drawLine(fg, Offset(w * 0.32f, h * 0.72f), Offset(w * 0.12f, h * 0.5f), strokeWidth = 1.8f)
            drawLine(fg, Offset(w * 0.68f, h * 0.28f), Offset(w * 0.88f, h * 0.5f), strokeWidth = 1.8f)
            drawLine(fg, Offset(w * 0.68f, h * 0.72f), Offset(w * 0.88f, h * 0.5f), strokeWidth = 1.8f)
        }
        AudacityIconKind.MIC -> {
            val c = Color(0xFFEF476F)
            drawRoundRect(c, Offset(w * 0.35f, h * 0.12f), Size(w * 0.3f, h * 0.48f), CornerRadius(6f, 6f))
            drawArc(fg, 0f, 180f, false, Offset(w * 0.24f, h * 0.28f), Size(w * 0.52f, h * 0.44f), style = Stroke(1.8f))
            drawLine(fg, Offset(w * 0.5f, h * 0.72f), Offset(w * 0.5f, h * 0.88f), strokeWidth = 1.8f)
            drawLine(fg, Offset(w * 0.32f, h * 0.88f), Offset(w * 0.68f, h * 0.88f), strokeWidth = 1.8f)
        }
        AudacityIconKind.SPEAKER -> {
            val c = Color(0xFF18A999)
            val p = Path().apply {
                moveTo(w * 0.16f, h * 0.38f)
                lineTo(w * 0.36f, h * 0.38f)
                lineTo(w * 0.6f, h * 0.18f)
                lineTo(w * 0.6f, h * 0.82f)
                lineTo(w * 0.36f, h * 0.62f)
                lineTo(w * 0.16f, h * 0.62f)
                close()
            }
            drawPath(p, c)
            drawArc(fg, -45f, 90f, false, Offset(w * 0.55f, h * 0.26f), Size(w * 0.3f, h * 0.48f), style = Stroke(1.6f))
        }
        AudacityIconKind.SYNC_LOCK -> {
            drawCircle(fg, w * 0.28f, Offset(w * 0.5f, h * 0.5f), style = Stroke(1.8f))
            drawLine(fg, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.3f), strokeWidth = 1.6f)
            drawLine(fg, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.66f, h * 0.5f), strokeWidth = 1.6f)
        }
    }
}

@Composable
fun AudacityLevelMeter(
    palette: AudacityColorPalette,
    levels: MeterLevels,
    isInput: Boolean,
    dbRange: Int,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val peakColor = if (isInput) palette.meterInput else palette.meterOutput
    val rmsColor = if (isInput) palette.meterInputRms else palette.meterOutputRms
    val minDb = dbRange.coerceAtMost(-36).toFloat()

    Row(
        modifier = modifier
            .height(26.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(palette.meterBg)
            .border(1.dp, if (active) peakColor else palette.border, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(14.dp)) {
            drawAudacityIcon(
                if (isInput) AudacityIconKind.MIC else AudacityIconKind.SPEAKER,
                palette,
                true,
                active
            )
        }
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barH = (size.height - 5f) / 2f
                val w = size.width - 5f
                fun norm(db: Float): Float = ((db - minDb) / -minDb).coerceIn(0f, 1f)

                val normL = norm(levels.leftPeakDb)
                val normRmsL = norm(levels.leftRmsDb)
                val normR = norm(levels.rightPeakDb)
                val normRmsR = norm(levels.rightRmsDb)

                drawRect(palette.windowBg, Offset.Zero, Size(w, barH))
                drawRect(peakColor, Offset.Zero, Size(w * normL, barH))
                drawRect(rmsColor, Offset.Zero, Size(w * normRmsL, barH * 0.5f))

                drawRect(palette.windowBg, Offset(0f, barH + 2f), Size(w, barH))
                drawRect(peakColor, Offset(0f, barH + 2f), Size(w * normR, barH))
                drawRect(rmsColor, Offset(0f, barH + 2f), Size(w * normRmsR, barH * 0.5f))

                // Clip indicator box
                drawRect(
                    if (levels.clipped) palette.meterClip else palette.border,
                    Offset(w + 1f, 0f),
                    Size(4f, size.height - 2f)
                )

                // dB ticks
                val ticks = 6
                for (t in 1 until ticks) {
                    val x = w * t / ticks.toFloat()
                    drawLine(palette.border, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.7f)
                }
            }
        }
        Spacer(Modifier.width(3.dp))
        Text(
            text = label,
            color = palette.textSecondary,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun WinHorizontalSlider(
    palette: AudacityColorPalette,
    value: Float,
    min: Float,
    max: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    trackColor: Color = palette.accent,
    thumbWidthDp: Dp = 8.dp
) {
    val norm = ((value - min) / (max - min)).coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(14.dp)
            .pointerInput(min, max) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onValueChange(min + frac * (max - min))
                }
            }
            .pointerInput(min, max) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onValueChange(min + frac * (max - min))
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            drawRoundRect(
                color = palette.windowBg,
                topLeft = Offset(0f, cy - 2f),
                size = Size(size.width, 4f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, cy - 2f),
                size = Size(size.width * norm, 4f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            val tw = thumbWidthDp.toPx()
            val tx = (size.width - tw) * norm
            drawRoundRect(
                color = palette.textPrimary,
                topLeft = Offset(tx, 1f),
                size = Size(tw, size.height - 2f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = palette.border,
                topLeft = Offset(tx, 1f),
                size = Size(tw, size.height - 2f),
                cornerRadius = CornerRadius(2f, 2f),
                style = Stroke(1f)
            )
        }
    }
}

@Composable
fun <T> WinDropdownSelector(
    palette: AudacityColorPalette,
    selectedText: String,
    items: List<Pair<String, T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 10
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .background(palette.buttonBg, RoundedCornerShape(2.dp))
                .border(1.dp, palette.buttonBorder, RoundedCornerShape(2.dp))
                .clickable { expanded = true }
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = selectedText,
                color = palette.textPrimary,
                fontSize = fontSizeSp.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "▼",
                color = palette.textSecondary,
                fontSize = 8.sp
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(palette.panelBg)
        ) {
            items.forEach { (label, value) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            color = palette.textPrimary,
                            fontSize = 11.sp
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                )
            }
        }
    }
}

fun formatAudacityTime(
    seconds: Double,
    format: TimeFormat,
    sampleRate: Int,
    bpm: Double = 120.0
): String {
    val s = seconds.coerceAtLeast(0.0)
    return when (format) {
        TimeFormat.HH_MM_SS_MS -> {
            val hrs = (s / 3600.0).toInt()
            val mins = ((s % 3600.0) / 60.0).toInt()
            val secs = (s % 60.0).toInt()
            val ms = ((s - floor(s)) * 1000.0).roundToInt().coerceIn(0, 999)
            String.format("%02dh %02dm %02d.%03ds", hrs, mins, secs, ms)
        }
        TimeFormat.SECONDS -> String.format("%.3f s", s)
        TimeFormat.SAMPLES -> String.format("%d samples", (s * sampleRate).roundToInt())
        TimeFormat.HH_MM_SS_FRAMES -> {
            val hrs = (s / 3600.0).toInt()
            val mins = ((s % 3600.0) / 60.0).toInt()
            val secs = (s % 60.0).toInt()
            val frames = ((s - floor(s)) * 24.0).toInt().coerceIn(0, 23)
            String.format("%02d:%02d:%02d+%02df", hrs, mins, secs, frames)
        }
        TimeFormat.BEATS_AND_MEASURES -> {
            val totalBeats = s * (bpm / 60.0)
            val bar = (totalBeats / 4.0).toInt() + 1
            val beat = (totalBeats % 4.0).toInt() + 1
            val tick = ((totalBeats - floor(totalBeats)) * 100).toInt()
            String.format("%03d:%d.%02d", bar, beat, tick)
        }
    }
}

@Composable
fun DigitalTimecodeReadout(
    palette: AudacityColorPalette,
    title: String,
    seconds: Double,
    format: TimeFormat,
    sampleRate: Int,
    bpm: Double,
    onFormatSelected: (TimeFormat) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(
            text = title,
            color = palette.textSecondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium
        )
        Box {
            Row(
                modifier = Modifier
                    .background(palette.timeBack, RoundedCornerShape(2.dp))
                    .border(1.dp, palette.border, RoundedCornerShape(2.dp))
                    .clickable { menuOpen = true }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatAudacityTime(seconds, format, sampleRate, bpm),
                    color = palette.timeFont,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(4.dp))
                Text("▾", color = palette.timeFont, fontSize = 9.sp)
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                modifier = Modifier.background(palette.panelBg)
            ) {
                TimeFormat.entries.forEach { tf ->
                    DropdownMenuItem(
                        text = { Text(tf.label, color = palette.textPrimary, fontSize = 11.sp) },
                        onClick = {
                            menuOpen = false
                            onFormatSelected(tf)
                        }
                    )
                }
            }
        }
    }
}
