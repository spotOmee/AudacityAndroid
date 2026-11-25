package com.audacityandroid.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audacityandroid.dsp.NativeDsp
import com.audacityandroid.model.*
import com.audacityandroid.state.ActiveDialog
import com.audacityandroid.state.AudacityStateStore
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val TCP_WIDTH = 166.dp
private val VRULER_WIDTH = 34.dp

@Composable
fun AudacityTrackWorkspace(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    onCanvasWidthChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    var canvasWidthPx by remember { mutableFloatStateOf(800f) }
    val verticalScroll = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.trackBg)
    ) {
        // Timeline Ruler Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .background(palette.rulerBg)
                .border(0.5.dp, palette.border)
        ) {
            Box(
                modifier = Modifier
                    .width(TCP_WIDTH + VRULER_WIDTH)
                    .fillMaxHeight()
                    .background(palette.panelBg)
                    .border(0.5.dp, palette.border),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (store.prefs.showRulerBeatsAndMeasures) "Beats" else "Time",
                    color = palette.textSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            TimelineRulerCanvas(
                store = store,
                palette = palette,
                textMeasurer = textMeasurer,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onSizeChanged { sz ->
                        if (sz.width > 0) {
                            canvasWidthPx = sz.width.toFloat()
                            onCanvasWidthChanged(canvasWidthPx)
                        }
                    }
            )
        }

        // Tracks Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(verticalScroll)
        ) {
            if (store.tracks.isEmpty() && store.labelTracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Audacity Android — No Tracks Open",
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Press Record (●), File → Import → Audio..., or Generate → Tone / Chirp / Noise to begin.",
                            color = palette.textDisabled,
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    store.tracks.forEachIndexed { index, track ->
                        AudacityTrackRow(
                            store = store,
                            palette = palette,
                            track = track,
                            trackIndex = index,
                            canvasWidthPx = canvasWidthPx,
                            textMeasurer = textMeasurer
                        )
                        HorizontalDivider(color = palette.border, thickness = 1.dp)
                    }

                    store.labelTracks.forEach { lt ->
                        AudacityLabelTrackRow(
                            store = store,
                            palette = palette,
                            labelTrack = lt,
                            canvasWidthPx = canvasWidthPx
                        )
                        HorizontalDivider(color = palette.border, thickness = 1.dp)
                    }
                }
            }
        }

        // Horizontal Timeline Scrollbar
        HorizontalTimelineBar(
            store = store,
            palette = palette,
            canvasWidthPx = canvasWidthPx
        )
    }
}

@Composable
private fun TimelineRulerCanvas(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    textMeasurer: TextMeasurer,
    modifier: Modifier = Modifier
) {
    val pxPerSec = store.zoomPxPerSec
    val scrollSec = store.scrollSec

    Canvas(
        modifier = modifier
            .pointerInput(pxPerSec, scrollSec) {
                detectTapGestures { offset ->
                    val t = (scrollSec + offset.x / pxPerSec).coerceAtLeast(0.0)
                    store.selectionStartSec = t
                    store.selectionEndSec = t
                    store.audioPositionSec = t
                }
            }
            .pointerInput(pxPerSec, scrollSec) {
                var dragStartSec = 0.0
                detectDragGestures(
                    onDragStart = { offset ->
                        dragStartSec = (scrollSec + offset.x / pxPerSec).coerceAtLeast(0.0)
                        store.selectionStartSec = dragStartSec
                        store.selectionEndSec = dragStartSec
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val cur = (scrollSec + change.position.x / pxPerSec).coerceAtLeast(0.0)
                        store.selectionStartSec = min(dragStartSec, cur)
                        store.selectionEndSec = max(dragStartSec, cur)
                    }
                )
            }
    ) {
        drawRect(palette.rulerBg)
        val w = size.width
        val h = size.height
        val visDur = w / pxPerSec

        // Selection highlight in ruler
        if (store.selectionEndSec > store.selectionStartSec) {
            val sx = ((store.selectionStartSec - scrollSec) * pxPerSec).toFloat().coerceIn(0f, w)
            val ex = ((store.selectionEndSec - scrollSec) * pxPerSec).toFloat().coerceIn(0f, w)
            if (ex > sx) {
                drawRect(palette.rulerSelected.copy(alpha = 0.45f), Offset(sx, 0f), Size(ex - sx, h))
            }
        }

        // Loop range indicator
        if (store.loopEnabled && store.loopEndSec > store.loopStartSec) {
            val lx = ((store.loopStartSec - scrollSec) * pxPerSec).toFloat().coerceIn(0f, w)
            val rx = ((store.loopEndSec - scrollSec) * pxPerSec).toFloat().coerceIn(0f, w)
            drawRect(palette.accent.copy(alpha = 0.35f), Offset(lx, 0f), Size((rx - lx).coerceAtLeast(2f), 5f))
        }

        // Major & minor ticks
        val majorStep = chooseRulerStepSec(visDur)
        val minorStep = majorStep / 5.0
        val startTick = floor(scrollSec / minorStep) * minorStep
        val endSec = scrollSec + visDur

        var t = startTick
        var guard = 0
        while (t <= endSec && guard < 400) {
            val x = ((t - scrollSec) * pxPerSec).toFloat()
            if (x in 0f..w) {
                val isMajor = abs((t / majorStep) - (t / majorStep).roundToInt()) < 1e-4
                val tickH = if (isMajor) h * 0.48f else h * 0.25f
                drawLine(palette.textSecondary, Offset(x, h - tickH), Offset(x, h), strokeWidth = if (isMajor) 1.2f else 0.7f)
                if (isMajor) {
                    val label = if (store.prefs.showRulerBeatsAndMeasures) {
                        val beat = t * (store.prefs.tempoBpm / 60.0)
                        val bar = (beat / 4.0).toInt() + 1
                        "${bar}:1"
                    } else if (majorStep >= 60.0) {
                        val m = (t / 60).toInt()
                        val s = (t % 60).toInt()
                        String.format("%d:%02d", m, s)
                    } else if (majorStep >= 1.0) {
                        String.format("%.0fs", t)
                    } else {
                        String.format("%.2fs", t)
                    }
                    drawText(
                        textMeasurer = textMeasurer,
                        text = label,
                        topLeft = Offset(x + 2f, 2f),
                        style = TextStyle(
                            color = palette.textPrimary,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                }
            }
            t += minorStep
            guard++
        }

        // Playhead triangle
        val playX = ((store.audioPositionSec - scrollSec) * pxPerSec).toFloat()
        if (playX in 0f..w) {
            val tri = Path().apply {
                moveTo(playX - 6f, 0f)
                lineTo(playX + 6f, 0f)
                lineTo(playX, 11f)
                close()
            }
            drawPath(tri, if (store.isRecording) palette.recordingBrush else palette.playbackBrush)
        }
    }
}

private fun chooseRulerStepSec(visibleSec: Double): Double {
    val candidates = doubleArrayOf(0.01, 0.05, 0.1, 0.25, 0.5, 1.0, 2.0, 5.0, 10.0, 15.0, 30.0, 60.0, 120.0, 300.0)
    for (c in candidates) {
        if (visibleSec / c <= 10.0) return c
    }
    return 600.0
}

@Composable
private fun AudacityTrackRow(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    track: AudioTrackData,
    trackIndex: Int,
    canvasWidthPx: Float,
    textMeasurer: TextMeasurer
) {
    var menuOpen by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(track.heightDp.dp)
        ) {
            // Left Track Control Panel (TCP)
            Column(
                modifier = Modifier
                    .width(TCP_WIDTH)
                    .fillMaxHeight()
                    .background(if (track.isSelected) palette.trackInfoSelectedBg else palette.trackInfoBg)
                    .border(
                        width = if (track.isSelected) 1.dp else 0.5.dp,
                        color = if (track.isSelected) palette.accent else palette.border
                    )
                    .clickable { store.selectTrack(track.id) }
                    .padding(4.dp)
            ) {
                // Header: X close + Track Name + Dropdown Arrow
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .background(palette.buttonBg, RoundedCornerShape(2.dp))
                            .border(0.5.dp, palette.border, RoundedCornerShape(2.dp))
                            .clickable { store.removeTrack(track.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("×", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.panelAltBg, RoundedCornerShape(2.dp))
                                .clickable { menuOpen = true }
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = track.name,
                                color = palette.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text("▾", color = palette.textSecondary, fontSize = 9.sp)
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            modifier = Modifier.background(palette.panelBg)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Rename Track...", color = palette.textPrimary, fontSize = 11.sp) },
                                onClick = { menuOpen = false; store.activeDialog = ActiveDialog.RenameTrack(track.id) }
                            )
                            HorizontalDivider(color = palette.border)
                            DropdownMenuItem(
                                text = { Text("Move Track Up", color = palette.textPrimary, fontSize = 11.sp) },
                                enabled = trackIndex > 0,
                                onClick = { menuOpen = false; store.moveTrack(track.id, -1) }
                            )
                            DropdownMenuItem(
                                text = { Text("Move Track Down", color = palette.textPrimary, fontSize = 11.sp) },
                                enabled = trackIndex < store.tracks.lastIndex,
                                onClick = { menuOpen = false; store.moveTrack(track.id, 1) }
                            )
                            DropdownMenuItem(
                                text = { Text("Move Track to Top", color = palette.textPrimary, fontSize = 11.sp) },
                                enabled = trackIndex > 0,
                                onClick = { menuOpen = false; store.moveTrack(track.id, Int.MIN_VALUE) }
                            )
                            DropdownMenuItem(
                                text = { Text("Move Track to Bottom", color = palette.textPrimary, fontSize = 11.sp) },
                                enabled = trackIndex < store.tracks.lastIndex,
                                onClick = { menuOpen = false; store.moveTrack(track.id, Int.MAX_VALUE) }
                            )
                            HorizontalDivider(color = palette.border)
                            TrackViewMode.entries.forEach { vm ->
                                DropdownMenuItem(
                                    text = {
                                        val check = if (track.viewMode == vm) "✓ " else "   "
                                        Text("$check${vm.label}", color = palette.textPrimary, fontSize = 11.sp)
                                    },
                                    onClick = { menuOpen = false; store.setTrackViewMode(track.id, vm) }
                                )
                            }
                            HorizontalDivider(color = palette.border)
                            if (track.isStereo) {
                                DropdownMenuItem(
                                    text = { Text("Split Stereo Track", color = palette.textPrimary, fontSize = 11.sp) },
                                    onClick = { menuOpen = false; store.splitStereoTrack(track.id, toMono = false) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Split Stereo to Mono", color = palette.textPrimary, fontSize = 11.sp) },
                                    onClick = { menuOpen = false; store.splitStereoTrack(track.id, toMono = true) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Swap Stereo Channels", color = palette.textPrimary, fontSize = 11.sp) },
                                    onClick = { menuOpen = false; store.swapStereoChannels(track.id) }
                                )
                            } else if (trackIndex < store.tracks.lastIndex && !store.tracks[trackIndex + 1].isStereo) {
                                DropdownMenuItem(
                                    text = { Text("Make Stereo Track", color = palette.textPrimary, fontSize = 11.sp) },
                                    onClick = { menuOpen = false; store.makeStereoTrack(track.id) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Rate (${track.sampleRate} Hz)...", color = palette.textPrimary, fontSize = 11.sp) },
                                onClick = { menuOpen = false; store.activeDialog = ActiveDialog.TrackRate(track.id) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Track info subtitle
                Text(
                    text = "${if (track.isStereo) "Stereo" else "Mono"}, ${track.sampleRate}Hz, ${track.sampleFormat.bits}-bit",
                    color = palette.textSecondary,
                    fontSize = 8.sp,
                    maxLines = 1
                )

                Spacer(Modifier.height(4.dp))

                // Mute & Solo buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(20.dp)
                            .background(if (track.isMuted) palette.muteActive else palette.buttonBg, RoundedCornerShape(2.dp))
                            .border(1.dp, palette.buttonBorder, RoundedCornerShape(2.dp))
                            .clickable { store.toggleMute(track.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Mute",
                            color = if (track.isMuted) Color.Black else palette.textPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(20.dp)
                            .background(if (track.isSolo) palette.soloActive else palette.buttonBg, RoundedCornerShape(2.dp))
                            .border(1.dp, palette.buttonBorder, RoundedCornerShape(2.dp))
                            .clickable { store.toggleSolo(track.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Solo",
                            color = if (track.isSolo) Color.White else palette.textPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(5.dp))

                // Gain Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Gain",
                        color = palette.textSecondary,
                        fontSize = 8.sp,
                        modifier = Modifier.width(24.dp)
                    )
                    WinHorizontalSlider(
                        palette = palette,
                        value = track.gainDb,
                        min = -36f,
                        max = 36f,
                        onValueChange = { store.setTrackGain(track.id, it) },
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${if (track.gainDb >= 0) "+" else ""}${track.gainDb.roundToInt()}dB",
                        color = palette.textSecondary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(34.dp)
                    )
                }

                // Pan Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pan",
                        color = palette.textSecondary,
                        fontSize = 8.sp,
                        modifier = Modifier.width(24.dp)
                    )
                    WinHorizontalSlider(
                        palette = palette,
                        value = track.pan,
                        min = -1f,
                        max = 1f,
                        onValueChange = { store.setTrackPan(track.id, it) },
                        modifier = Modifier.weight(1f)
                    )
                    val panText = when {
                        abs(track.pan) < 0.04f -> "Ctr"
                        track.pan < 0 -> "${(-track.pan * 100).roundToInt()}%L"
                        else -> "${(track.pan * 100).roundToInt()}%R"
                    }
                    Text(
                        text = panText,
                        color = palette.textSecondary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(34.dp)
                    )
                }
            }

            // Vertical Amplitude / Frequency Ruler
            VerticalTrackRuler(
                palette = palette,
                viewMode = track.viewMode,
                isStereo = track.isStereo,
                maxFreqHz = store.prefs.specMaxFreqHz,
                modifier = Modifier
                    .width(VRULER_WIDTH)
                    .fillMaxHeight()
                    .background(palette.panelBg)
                    .border(0.5.dp, palette.border)
            )

            // Main Waveform / Spectrogram Canvas
            TrackContentCanvas(
                store = store,
                palette = palette,
                track = track,
                canvasWidthPx = canvasWidthPx,
                textMeasurer = textMeasurer,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // Bottom track height resize handle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(palette.border.copy(alpha = 0.6f))
                .pointerInput(track.id) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        store.resizeTrackHeight(track.id, dragAmount.y / density)
                    }
                }
        )
    }
}

@Composable
private fun VerticalTrackRuler(
    palette: AudacityColorPalette,
    viewMode: TrackViewMode,
    isStereo: Boolean,
    maxFreqHz: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(vertical = 2.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End
    ) {
        when (viewMode) {
            TrackViewMode.WAVEFORM -> {
                Text("1.0", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                Text("0.0", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                Text(if (isStereo) "0.0" else "-1.0", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                if (isStereo) {
                    Text("-1.0", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                }
            }
            TrackViewMode.WAVEFORM_DB -> {
                Text("0dB", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                Text("-30", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                Text("-60", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
            }
            TrackViewMode.SPECTROGRAM -> {
                Text("${maxFreqHz / 1000}k", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                Text("${maxFreqHz / 2000}k", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                Text("0Hz", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
            }
            TrackViewMode.MULTI_VIEW -> {
                Text("${maxFreqHz / 1000}k", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                Text("0Hz", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                Text("1.0", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                Text("-1.0", color = palette.textSecondary, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun TrackContentCanvas(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    track: AudioTrackData,
    canvasWidthPx: Float,
    textMeasurer: TextMeasurer,
    modifier: Modifier = Modifier
) {
    val pxPerSec = store.zoomPxPerSec
    val scrollSec = store.scrollSec
    val showClipping = store.prefs.showClipping

    // Compute visible sample bounds
    val visStartSec = scrollSec
    val visEndSec = scrollSec + (canvasWidthPx / pxPerSec)
    val trackStartSec = track.offsetSamples.toDouble() / track.sampleRate
    val trackEndSec = trackStartSec + (track.left.size.toDouble() / track.sampleRate)

    val drawStartSec = max(visStartSec, trackStartSec)
    val drawEndSec = min(visEndSec, trackEndSec)

    val bucketCount = ((drawEndSec - drawStartSec) * pxPerSec).toInt().coerceIn(0, 1200)
    val sIdx = ((drawStartSec - trackStartSec) * track.sampleRate).toInt().coerceIn(0, track.left.size)
    val eIdx = ((drawEndSec - trackStartSec) * track.sampleRate).toInt().coerceIn(sIdx, track.left.size)

    val peaksL = remember(track.id, track.left.size, sIdx, eIdx, bucketCount, track.viewMode) {
        if (bucketCount > 0 && eIdx > sIdx && track.viewMode != TrackViewMode.SPECTROGRAM) {
            NativeDsp.computePeaks(track.left, sIdx, eIdx, bucketCount)
        } else FloatArray(0)
    }
    val peaksR = remember(track.id, track.right?.size, sIdx, eIdx, bucketCount, track.viewMode) {
        if (track.isStereo && track.right != null && bucketCount > 0 && eIdx > sIdx && track.viewMode != TrackViewMode.SPECTROGRAM) {
            NativeDsp.computePeaks(track.right, sIdx, eIdx, bucketCount)
        } else FloatArray(0)
    }

    val specCols = ((drawEndSec - drawStartSec) * pxPerSec / 3.0).toInt().coerceIn(0, 260)
    val specData = remember(
        track.id, track.left.size, sIdx, eIdx, specCols, track.viewMode,
        store.prefs.specWindowSize, store.prefs.specWindowType
    ) {
        if ((track.viewMode == TrackViewMode.SPECTROGRAM || track.viewMode == TrackViewMode.MULTI_VIEW) &&
            specCols > 0 && eIdx > sIdx
        ) {
            NativeDsp.computeSpectrogram(
                track.left, sIdx, eIdx, specCols,
                store.prefs.specWindowSize, store.prefs.specWindowType
            )
        } else FloatArray(0)
    }

    Canvas(
        modifier = modifier
            .pointerInput(track.id, pxPerSec, scrollSec, store.activeTool) {
                detectTapGestures { offset ->
                    store.selectTrack(track.id)
                    val tapSec = (scrollSec + offset.x / pxPerSec).coerceAtLeast(0.0)
                    when (store.activeTool) {
                        AudacityTool.ZOOM -> {
                            store.zoomPxPerSec = (store.zoomPxPerSec * 1.8).coerceAtMost(40000.0)
                            store.scrollSec = (tapSec - (size.width / 2.0) / store.zoomPxPerSec).coerceAtLeast(0.0)
                        }
                        AudacityTool.ENVELOPE -> {
                            val relY = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val gain = (1.5f - relY * 1.5f).coerceIn(0.05f, 1.5f)
                            val idx = store.tracks.indexOfFirst { it.id == track.id }
                            if (idx >= 0) {
                                val updated = (track.envelopePoints + EnvelopePoint(tapSec, gain)).sortedBy { it.timeSec }
                                store.tracks[idx] = track.copyTrack(envelopePoints = updated)
                                store.pushHistory("Envelope Point")
                            }
                        }
                        else -> {
                            store.selectionStartSec = tapSec
                            store.selectionEndSec = tapSec
                            store.audioPositionSec = tapSec
                        }
                    }
                }
            }
            .pointerInput(track.id, pxPerSec, scrollSec, store.activeTool) {
                var dragAnchorSec = 0.0
                var draggingClip = false
                detectDragGestures(
                    onDragStart = { offset ->
                        store.selectTrack(track.id)
                        dragAnchorSec = (scrollSec + offset.x / pxPerSec).coerceAtLeast(0.0)
                        draggingClip = offset.y < 18.dp.toPx() || store.activeTool == AudacityTool.MULTI_TOOL && offset.y < 24.dp.toPx()
                        if (!draggingClip && store.activeTool == AudacityTool.SELECTION) {
                            store.selectionStartSec = dragAnchorSec
                            store.selectionEndSec = dragAnchorSec
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (draggingClip) {
                            val deltaSamples = (dragAmount.x / pxPerSec * track.sampleRate).toLong()
                            val idx = store.tracks.indexOfFirst { it.id == track.id }
                            if (idx >= 0) {
                                val t = store.tracks[idx]
                                store.tracks[idx] = t.copyTrack(
                                    offsetSamples = (t.offsetSamples + deltaSamples).coerceAtLeast(0L)
                                )
                            }
                        } else if (store.activeTool == AudacityTool.DRAW) {
                            val curSec = (scrollSec + change.position.x / pxPerSec).coerceAtLeast(0.0)
                            val sampleIdx = ((curSec - track.offsetSamples.toDouble() / track.sampleRate) * track.sampleRate).toInt()
                            val idx = store.tracks.indexOfFirst { it.id == track.id }
                            if (idx >= 0 && sampleIdx in store.tracks[idx].left.indices) {
                                val normY = (1f - 2f * (change.position.y / size.height.coerceAtLeast(1))).coerceIn(-1f, 1f)
                                store.tracks[idx].left[sampleIdx] = normY
                                store.tracks[idx] = store.tracks[idx].copyTrack()
                            }
                        } else {
                            val curSec = (scrollSec + change.position.x / pxPerSec).coerceAtLeast(0.0)
                            store.selectionStartSec = min(dragAnchorSec, curSec)
                            store.selectionEndSec = max(dragAnchorSec, curSec)
                        }
                    }
                )
            }
            .pointerInput(track.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (abs(zoom - 1f) > 0.01f) {
                        store.zoomPxPerSec = (store.zoomPxPerSec * zoom).coerceIn(4.0, 40000.0)
                    }
                    if (abs(pan.x) > 1f) {
                        store.scrollSec = (store.scrollSec - pan.x / store.zoomPxPerSec).coerceAtLeast(0.0)
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val clipHeaderH = 16.dp.toPx()

        // Track background
        drawRect(palette.trackBlank)

        val clipXStart = ((trackStartSec - scrollSec) * pxPerSec).toFloat().coerceIn(0f, w)
        val clipXEnd = ((trackEndSec - scrollSec) * pxPerSec).toFloat().coerceIn(clipXStart, w)

        if (clipXEnd > clipXStart) {
            drawRect(palette.trackUnselectedBg, Offset(clipXStart, 0f), Size(clipXEnd - clipXStart, h))

            // Selection overlay
            if (track.isSelected && store.selectionEndSec > store.selectionStartSec) {
                val sx = ((store.selectionStartSec - scrollSec) * pxPerSec).toFloat().coerceIn(clipXStart, clipXEnd)
                val ex = ((store.selectionEndSec - scrollSec) * pxPerSec).toFloat().coerceIn(clipXStart, clipXEnd)
                if (ex > sx) {
                    drawRect(palette.trackSelectedBg, Offset(sx, 0f), Size(ex - sx, h))
                }
            }

            // Clip Affordance Header Bar
            drawRect(
                color = if (track.isSelected) palette.clipHeaderSelected else palette.clipHeaderUnselected,
                topLeft = Offset(clipXStart, 0f),
                size = Size(clipXEnd - clipXStart, clipHeaderH)
            )
            drawLine(palette.clipHeaderBorder, Offset(clipXStart, clipHeaderH), Offset(clipXEnd, clipHeaderH), strokeWidth = 1f)
            if (store.prefs.showTrackNameOverlay && (clipXEnd - clipXStart) > 40f) {
                drawText(
                    textMeasurer = textMeasurer,
                    text = track.name,
                    topLeft = Offset(clipXStart + 4f, 1f),
                    style = TextStyle(color = palette.textPrimary, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                )
            }
        }

        val bodyTop = clipHeaderH
        val bodyH = (h - bodyTop).coerceAtLeast(10f)
        val drawX0 = ((drawStartSec - scrollSec) * pxPerSec).toFloat()

        // Render Spectrogram / Multi-View / Waveform
        when (track.viewMode) {
            TrackViewMode.SPECTROGRAM -> {
                drawSpectrogramGrid(
                    specData = specData,
                    cols = specCols,
                    x0 = drawX0,
                    totalWidth = ((drawEndSec - drawStartSec) * pxPerSec).toFloat(),
                    top = bodyTop,
                    height = bodyH,
                    sampleRate = track.sampleRate,
                    maxFreqHz = store.prefs.specMaxFreqHz,
                    minDb = -(store.prefs.specRangeDb + store.prefs.specGainDb).toFloat(),
                    maxDb = (-store.prefs.specGainDb).toFloat(),
                    colorScheme = store.prefs.specColorScheme
                )
            }
            TrackViewMode.MULTI_VIEW -> {
                val halfH = bodyH * 0.5f
                drawSpectrogramGrid(
                    specData = specData,
                    cols = specCols,
                    x0 = drawX0,
                    totalWidth = ((drawEndSec - drawStartSec) * pxPerSec).toFloat(),
                    top = bodyTop,
                    height = halfH,
                    sampleRate = track.sampleRate,
                    maxFreqHz = store.prefs.specMaxFreqHz,
                    minDb = -(store.prefs.specRangeDb + store.prefs.specGainDb).toFloat(),
                    maxDb = (-store.prefs.specGainDb).toFloat(),
                    colorScheme = store.prefs.specColorScheme
                )
                drawWaveformChannel(
                    peaks = peaksL,
                    x0 = drawX0,
                    top = bodyTop + halfH,
                    height = halfH,
                    isDb = false,
                    isMuted = track.isMuted,
                    showClipping = showClipping,
                    palette = palette,
                    selStartPx = ((store.selectionStartSec - scrollSec) * pxPerSec).toFloat(),
                    selEndPx = ((store.selectionEndSec - scrollSec) * pxPerSec).toFloat(),
                    isSelected = track.isSelected
                )
            }
            TrackViewMode.WAVEFORM, TrackViewMode.WAVEFORM_DB -> {
                val isDb = track.viewMode == TrackViewMode.WAVEFORM_DB
                val selStartPx = ((store.selectionStartSec - scrollSec) * pxPerSec).toFloat()
                val selEndPx = ((store.selectionEndSec - scrollSec) * pxPerSec).toFloat()
                if (track.isStereo && peaksR.isNotEmpty()) {
                    val chH = bodyH * 0.5f
                    drawWaveformChannel(peaksL, drawX0, bodyTop, chH, isDb, track.isMuted, showClipping, palette, selStartPx, selEndPx, track.isSelected)
                    drawLine(palette.border, Offset(0f, bodyTop + chH), Offset(w, bodyTop + chH), strokeWidth = 1f)
                    drawWaveformChannel(peaksR, drawX0, bodyTop + chH, chH, isDb, track.isMuted, showClipping, palette, selStartPx, selEndPx, track.isSelected)
                } else {
                    drawWaveformChannel(peaksL, drawX0, bodyTop, bodyH, isDb, track.isMuted, showClipping, palette, selStartPx, selEndPx, track.isSelected)
                }
            }
        }

        // Envelope points overlay
        if (track.envelopePoints.isNotEmpty() || store.activeTool == AudacityTool.ENVELOPE) {
            val pts = track.envelopePoints.sortedBy { it.timeSec }
            if (pts.size >= 2) {
                val path = Path()
                pts.forEachIndexed { idx, p ->
                    val px = ((p.timeSec - scrollSec) * pxPerSec).toFloat()
                    val py = bodyTop + (1f - (p.gain / 1.5f).coerceIn(0f, 1f)) * bodyH
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(path, palette.envelopeLine, style = Stroke(2f))
            }
            pts.forEach { p ->
                val px = ((p.timeSec - scrollSec) * pxPerSec).toFloat()
                val py = bodyTop + (1f - (p.gain / 1.5f).coerceIn(0f, 1f)) * bodyH
                if (px in 0f..w) {
                    drawCircle(palette.envelopeLine, 5f, Offset(px, py))
                    drawCircle(Color.White, 2.5f, Offset(px, py))
                }
            }
        }

        // Selection cursor / Playhead line
        val cursorX = ((store.selectionStartSec - scrollSec) * pxPerSec).toFloat()
        if (cursorX in 0f..w) {
            drawLine(palette.cursorPen, Offset(cursorX, 0f), Offset(cursorX, h), strokeWidth = 1.2f)
        }
        val playX = ((store.audioPositionSec - scrollSec) * pxPerSec).toFloat()
        if ((store.isPlaying || store.isRecording) && playX in 0f..w) {
            drawLine(
                if (store.isRecording) palette.recordingBrush else palette.playbackBrush,
                Offset(playX, 0f),
                Offset(playX, h),
                strokeWidth = 1.8f
            )
        }
    }
}

private fun DrawScope.drawWaveformChannel(
    peaks: FloatArray,
    x0: Float,
    top: Float,
    height: Float,
    isDb: Boolean,
    isMuted: Boolean,
    showClipping: Boolean,
    palette: AudacityColorPalette,
    selStartPx: Float,
    selEndPx: Float,
    isSelected: Boolean
) {
    val midY = top + height * 0.5f
    val halfH = height * 0.48f
    drawLine(palette.borderLight.copy(alpha = 0.45f), Offset(0f, midY), Offset(size.width, midY), strokeWidth = 0.8f)

    val buckets = peaks.size / 3
    if (buckets <= 0) return

    for (b in 0 until buckets) {
        val x = x0 + b.toFloat()
        if (x < 0f || x > size.width) continue
        val minV = peaks[b * 3]
        val maxV = peaks[b * 3 + 1]
        val rmsV = peaks[b * 3 + 2]

        val inSel = isSelected && selEndPx > selStartPx && x in selStartPx..selEndPx
        val sampleColor = when {
            isMuted -> palette.waveformMuteSample
            inSel -> palette.waveformSelSample
            else -> palette.waveformSample
        }
        val rmsColor = if (isMuted) palette.waveformMuteRms else palette.waveformRms

        val yTop: Float
        val yBot: Float
        val rTop: Float
        val rBot: Float
        if (isDb) {
            fun toDbNorm(v: Float): Float {
                val db = 20f * log10(max(abs(v), 1e-3f))
                return ((db + 60f) / 60f).coerceIn(0f, 1f)
            }
            val mag = max(toDbNorm(minV), toDbNorm(maxV))
            val rMag = toDbNorm(rmsV)
            yTop = midY - mag * halfH
            yBot = midY + mag * halfH
            rTop = midY - rMag * halfH
            rBot = midY + rMag * halfH
        } else {
            yTop = midY - maxV.coerceIn(-1f, 1f) * halfH
            yBot = midY - minV.coerceIn(-1f, 1f) * halfH
            rTop = midY - rmsV.coerceIn(0f, 1f) * halfH
            rBot = midY + rmsV.coerceIn(0f, 1f) * halfH
        }

        drawLine(sampleColor, Offset(x, yTop), Offset(x, max(yTop + 1f, yBot)), strokeWidth = 1.1f)
        drawLine(rmsColor, Offset(x, rTop), Offset(x, max(rTop + 1f, rBot)), strokeWidth = 1.1f)
        if (showClipping && (abs(minV) >= 0.998f || abs(maxV) >= 0.998f)) {
            drawLine(palette.clipped, Offset(x, top), Offset(x, top + height), strokeWidth = 1.5f)
        }
    }
}

private fun DrawScope.drawSpectrogramGrid(
    specData: FloatArray,
    cols: Int,
    x0: Float,
    totalWidth: Float,
    top: Float,
    height: Float,
    sampleRate: Int,
    maxFreqHz: Int,
    minDb: Float,
    maxDb: Float,
    colorScheme: String
) {
    if (cols <= 0 || specData.isEmpty()) return
    val bins = specData.size / cols
    if (bins <= 0) return
    val nyquist = sampleRate / 2f
    val maxBin = ((maxFreqHz / nyquist) * bins).toInt().coerceIn(4, bins)
    val rows = min(maxBin, 64)
    val colW = (totalWidth / cols).coerceAtLeast(1f)
    val rowH = height / rows
    val dbSpan = (maxDb - minDb).coerceAtLeast(10f)

    for (c in 0 until cols) {
        val px = x0 + c * colW
        if (px > size.width || px + colW < 0f) continue
        for (r in 0 until rows) {
            val binIdx = (r * maxBin) / rows
            val db = specData[c * bins + binIdx]
            val t = ((db - minDb) / dbSpan).coerceIn(0f, 1f)
            val color = spectrogramColor(t, colorScheme)
            val py = top + height - (r + 1) * rowH
            drawRect(color, Offset(px, py), Size(colW + 0.6f, rowH + 0.6f))
        }
    }
}

private fun spectrogramColor(t: Float, scheme: String): Color {
    return when (scheme) {
        "Grayscale" -> Color(t, t, t)
        "Inverse Grayscale" -> Color(1f - t, 1f - t, 1f - t)
        "Roseus" -> Color(t.coerceIn(0f, 1f), (t * t * 0.6f), (0.3f + t * 0.7f).coerceAtMost(1f))
        else -> when {
            t < 0.25f -> Color(0.25f * (1f - t * 4f) + 0.2f * (t * 4f), 0.25f * (1f - t * 4f), 0.25f + 0.75f * (t * 4f))
            t < 0.55f -> {
                val u = (t - 0.25f) / 0.30f
                Color(0.2f + 0.7f * u, 0.1f, 0.9f)
            }
            t < 0.85f -> {
                val u = (t - 0.55f) / 0.30f
                Color(0.95f, 0.1f + 0.2f * u, 0.9f * (1f - u))
            }
            else -> {
                val u = (t - 0.85f) / 0.15f
                Color(1f, 0.3f + 0.7f * u, u)
            }
        }
    }
}

@Composable
private fun AudacityLabelTrackRow(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    labelTrack: LabelTrackData,
    canvasWidthPx: Float
) {
    val pxPerSec = store.zoomPxPerSec
    val scrollSec = store.scrollSec

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(labelTrack.heightDp.dp)
            .background(palette.labelNormalBg.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .width(TCP_WIDTH + VRULER_WIDTH)
                .fillMaxHeight()
                .background(palette.trackInfoBg)
                .border(0.5.dp, palette.border)
                .padding(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(palette.buttonBg, RoundedCornerShape(2.dp))
                        .border(0.5.dp, palette.border, RoundedCornerShape(2.dp))
                        .clickable { store.removeLabelTrack(labelTrack.id) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("×", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(4.dp))
                Text(labelTrack.name, color = palette.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = "+ Add Label",
                color = palette.accent,
                fontSize = 9.sp,
                modifier = Modifier.clickable {
                    store.activeDialog = ActiveDialog.AddLabel(store.selectionStartSec, store.selectionEndSec)
                }
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(palette.trackBlank)
        ) {
            labelTrack.labels.forEach { lb ->
                val xPx = ((lb.startSec - scrollSec) * pxPerSec).toFloat()
                val wPx = (((lb.endSec - lb.startSec) * pxPerSec).toFloat()).coerceAtLeast(48f)
                if (xPx + wPx >= 0f && xPx <= canvasWidthPx) {
                    val density = androidx.compose.ui.platform.LocalDensity.current.density
                    Box(
                        modifier = Modifier
                            .offset(x = (xPx / density).dp, y = 8.dp)
                            .widthIn(min = 48.dp, max = (wPx / density).dp.coerceAtLeast(80.dp))
                            .background(palette.labelSelectedBg, RoundedCornerShape(2.dp))
                            .border(1.dp, palette.accent, RoundedCornerShape(2.dp))
                            .clickable {
                                store.selectionStartSec = lb.startSec
                                store.selectionEndSec = lb.endSec
                                store.activeDialog = ActiveDialog.EditLabel(labelTrack.id, lb.id)
                            }
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = lb.text,
                            color = palette.textPrimary,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalTimelineBar(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    canvasWidthPx: Float
) {
    val totalDur = max(store.totalDurationSec(), 10.0)
    val visDur = (canvasWidthPx / store.zoomPxPerSec).coerceAtLeast(0.5)
    val maxScroll = (totalDur - visDur * 0.2).coerceAtLeast(0.0)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .background(palette.panelAltBg)
            .border(0.5.dp, palette.border),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(TCP_WIDTH + VRULER_WIDTH)
                .fillMaxHeight()
                .background(palette.panelBg)
                .border(0.5.dp, palette.border),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = " Zoom: ${store.zoomPxPerSec.roundToInt()} px/s",
                color = palette.textSecondary,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        WinHorizontalSlider(
            palette = palette,
            value = store.scrollSec.toFloat(),
            min = 0f,
            max = maxScroll.toFloat().coerceAtLeast(1f),
            onValueChange = { store.scrollSec = it.toDouble() },
            trackColor = palette.rulerSelected,
            thumbWidthDp = 28.dp,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        )
    }
}

@Composable
fun AudacityBottomDock(
    store: AudacityStateStore,
    palette: AudacityColorPalette
) {
    var showLengthInsteadOfEnd by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelBg)
            .border(0.5.dp, palette.border)
    ) {
        if (store.toolbarVisibility.selection) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.width(96.dp)) {
                    Text("Project Rate (Hz)", color = palette.textSecondary, fontSize = 9.sp)
                    WinDropdownSelector(
                        palette = palette,
                        selectedText = "${store.projectRate}",
                        items = listOf(8000, 11025, 16000, 22050, 32000, 44100, 48000, 88200, 96000, 192000)
                            .map { "$it Hz" to it },
                        onSelect = { store.projectRate = it }
                    )
                }

                DigitalTimecodeReadout(
                    palette = palette,
                    title = "Selection Start",
                    seconds = store.selectionStartSec,
                    format = store.timeFormat,
                    sampleRate = store.projectRate,
                    bpm = store.prefs.tempoBpm,
                    onFormatSelected = { store.timeFormat = it }
                )

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (showLengthInsteadOfEnd) "Length" else "End of Selection",
                            color = palette.textSecondary,
                            fontSize = 9.sp
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (showLengthInsteadOfEnd) "[End]" else "[Len]",
                            color = palette.accent,
                            fontSize = 8.sp,
                            modifier = Modifier.clickable { showLengthInsteadOfEnd = !showLengthInsteadOfEnd }
                        )
                    }
                    val valSec = if (showLengthInsteadOfEnd) {
                        (store.selectionEndSec - store.selectionStartSec).coerceAtLeast(0.0)
                    } else {
                        store.selectionEndSec
                    }
                    Box(
                        modifier = Modifier
                            .background(palette.timeBack, RoundedCornerShape(2.dp))
                            .border(1.dp, palette.border, RoundedCornerShape(2.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = formatAudacityTime(valSec, store.timeFormat, store.projectRate, store.prefs.tempoBpm),
                            color = palette.timeFont,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                DigitalTimecodeReadout(
                    palette = palette,
                    title = "Audio Position",
                    seconds = store.audioPositionSec,
                    format = store.timeFormat,
                    sampleRate = store.projectRate,
                    bpm = store.prefs.tempoBpm,
                    onFormatSelected = { store.timeFormat = it }
                )
            }
        }

        // Bottom Windows Status Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .background(palette.panelAltBg)
                .border(0.5.dp, palette.border)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = store.statusMessage,
                color = palette.textPrimary,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Actual Rate: ${store.projectRate} Hz | ${store.prefs.defaultSampleFormat.label} | Tracks: ${store.tracks.size} | Tool: ${store.activeTool.label}",
                color = palette.textSecondary,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
