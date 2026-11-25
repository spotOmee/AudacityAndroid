package com.audacityandroid.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.audacityandroid.audio.ImportRawParams
import com.audacityandroid.dsp.NativeDsp
import com.audacityandroid.model.*
import com.audacityandroid.state.ActiveDialog
import com.audacityandroid.state.AudacityStateStore
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun AudacityDialogsHost(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    onLaunchExportFile: (ExportAudioFormat, SampleFormatOption, Int, Boolean, Boolean) -> Unit
) {
    when (val dlg = store.activeDialog) {
        ActiveDialog.None -> Unit

        is ActiveDialog.Preferences -> WindowsPreferencesDialog(
            initialCategory = dlg.initialCategory,
            currentPrefs = store.prefs,
            palette = palette,
            onApply = { store.updatePreferences(it) },
            onDismiss = { store.activeDialog = ActiveDialog.None }
        )

        ActiveDialog.MetadataEditor -> MetadataEditorDialog(store, palette)
        ActiveDialog.HistoryWindow -> HistoryWindowDialog(store, palette)
        ActiveDialog.MixerBoard -> MixerBoardDialog(store, palette)
        ActiveDialog.ExportAudio -> ExportAudioDialog(store, palette, onLaunchExportFile)
        ActiveDialog.AboutAudacity -> AboutAudacityDialog(store, palette)
        is ActiveDialog.RenameTrack -> RenameTrackDialog(store, palette, dlg.trackId)
        is ActiveDialog.TrackRate -> TrackRateDialog(store, palette, dlg.trackId)
        is ActiveDialog.AddLabel -> LabelDialog(store, palette, null, null, dlg.startSec, dlg.endSec)
        is ActiveDialog.EditLabel -> {
            val lt = store.labelTracks.firstOrNull { it.id == dlg.trackId }
            val lb = lt?.labels?.firstOrNull { it.id == dlg.labelId }
            LabelDialog(store, palette, dlg.trackId, dlg.labelId, lb?.startSec ?: 0.0, lb?.endSec ?: 0.0, lb?.text ?: "")
        }
        is ActiveDialog.ImportRaw -> ImportRawDialog(store, palette, dlg.uri)

        ActiveDialog.GenTone -> ToneGeneratorDialog(store, palette, isChirp = false)
        ActiveDialog.GenChirp -> ToneGeneratorDialog(store, palette, isChirp = true)
        ActiveDialog.GenNoise -> NoiseGeneratorDialog(store, palette)
        ActiveDialog.GenSilence -> SilenceGeneratorDialog(store, palette)
        ActiveDialog.GenRhythm -> RhythmTrackDialog(store, palette)
        ActiveDialog.GenPluck -> PluckDialog(store, palette)

        ActiveDialog.EffAmplify -> AmplifyDialog(store, palette)
        ActiveDialog.EffNormalize -> NormalizeDialog(store, palette)
        ActiveDialog.EffCompressor -> CompressorDialog(store, palette)
        ActiveDialog.EffLimiter -> LimiterDialog(store, palette)
        ActiveDialog.EffBassTreble -> BassTrebleDialog(store, palette)
        ActiveDialog.EffGraphicEq -> GraphicEqDialog(store, palette)
        ActiveDialog.EffNoiseReduction -> NoiseReductionDialog(store, palette)
        ActiveDialog.EffEcho -> EchoDialog(store, palette)
        ActiveDialog.EffReverb -> ReverbDialog(store, palette)
        ActiveDialog.EffPhaser -> PhaserDialog(store, palette)
        ActiveDialog.EffWahwah -> WahwahDialog(store, palette)
        ActiveDialog.EffDistortion -> DistortionDialog(store, palette)
        ActiveDialog.EffChangeSpeed -> ChangeSpeedPitchTempoDialog(store, palette, mode = 0)
        ActiveDialog.EffChangePitch -> ChangeSpeedPitchTempoDialog(store, palette, mode = 1)
        ActiveDialog.EffChangeTempo -> ChangeSpeedPitchTempoDialog(store, palette, mode = 2)
        ActiveDialog.EffTruncateSilence -> TruncateSilenceDialog(store, palette)
        ActiveDialog.EffClickRemoval -> ClickRemovalDialog(store, palette)

        ActiveDialog.AnalyzePlotSpectrum -> PlotSpectrumDialog(store, palette)
        ActiveDialog.AnalyzeContrast -> ContrastAnalysisDialog(store, palette)
        ActiveDialog.AnalyzeFindClipping -> FindClippingDialog(store, palette)
        ActiveDialog.AnalyzeSilenceFinder -> SilenceFinderDialog(store, palette)

        is ActiveDialog.MessageModal -> WinModalWindow(
            palette = palette,
            title = dlg.title,
            onDismiss = { store.activeDialog = ActiveDialog.None },
            footer = { WinActionButton(palette, "OK", primary = true) { store.activeDialog = ActiveDialog.None } }
        ) {
            Text(dlg.body, color = palette.textPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun WinModalWindow(
    palette: AudacityColorPalette,
    title: String,
    widthFraction: Float = 0.56f,
    onDismiss: () -> Unit,
    footer: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .heightIn(max = 390.dp)
                .background(palette.panelBg, RoundedCornerShape(4.dp))
                .border(1.5.dp, palette.border, RoundedCornerShape(4.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(palette.menuBarBg)
                    .border(0.5.dp, palette.border)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "×",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable { onDismiss() }
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.menuBarBg)
                    .border(0.5.dp, palette.border)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                content = footer
            )
        }
    }
}

@Composable
private fun DialogSliderRow(
    palette: AudacityColorPalette,
    label: String,
    value: Float,
    min: Float,
    max: Float,
    display: String,
    onChange: (Float) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(155.dp))
        WinHorizontalSlider(palette, value, min, max, onChange, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(display, color = palette.textPrimary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(68.dp))
    }
}

@Composable
private fun EffectButtonsFooter(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    onPreview: () -> Unit,
    onApply: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        WinActionButton(palette, "Preview") { onPreview() }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WinActionButton(palette, "Cancel") {
                store.stopAllAudio()
                store.activeDialog = ActiveDialog.None
            }
            WinActionButton(palette, "Apply", primary = true) {
                store.stopAllAudio()
                onApply()
                store.activeDialog = ActiveDialog.None
            }
        }
    }
}

// --- Generators ---

@Composable
private fun ToneGeneratorDialog(store: AudacityStateStore, palette: AudacityColorPalette, isChirp: Boolean) {
    val waveforms = listOf("Sine" to 0, "Square" to 1, "Sawtooth" to 2, "Square, no alias" to 3, "Triangle" to 4)
    var waveform by remember { mutableIntStateOf(0) }
    var startFreq by remember { mutableFloatStateOf(440f) }
    var endFreq by remember { mutableFloatStateOf(if (isChirp) 1320f else 440f) }
    var startAmp by remember { mutableFloatStateOf(0.8f) }
    var endAmp by remember { mutableFloatStateOf(if (isChirp) 0.2f else 0.8f) }
    var durationSec by remember { mutableFloatStateOf(5.0f) }
    var logInterp by remember { mutableStateOf(false) }

    WinModalWindow(
        palette = palette,
        title = if (isChirp) "Chirp" else "Tone",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "Generate", primary = true) {
                    val count = (durationSec * store.projectRate).toInt().coerceAtLeast(100)
                    val ef = if (isChirp) endFreq.toDouble() else startFreq.toDouble()
                    val ea = if (isChirp) endAmp else startAmp
                    val pcm = NativeDsp.generateToneOrChirp(count, store.projectRate, waveform, startFreq.toDouble(), ef, startAmp, ea, logInterp)
                    store.insertGeneratedAudio(if (isChirp) "Chirp" else "Tone", pcm)
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Waveform:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(155.dp))
            WinDropdownSelector(
                palette,
                waveforms.first { it.second == waveform }.first,
                waveforms,
                { waveform = it },
                modifier = Modifier.weight(1f)
            )
        }
        DialogSliderRow(palette, if (isChirp) "Start Frequency (Hz):" else "Frequency (Hz):", startFreq, 20f, 8000f, "${startFreq.toInt()} Hz") { startFreq = it }
        if (isChirp) {
            DialogSliderRow(palette, "End Frequency (Hz):", endFreq, 20f, 8000f, "${endFreq.toInt()} Hz") { endFreq = it }
            DialogSliderRow(palette, "Start Amplitude:", startAmp, 0f, 1f, String.format("%.2f", startAmp)) { startAmp = it }
            DialogSliderRow(palette, "End Amplitude:", endAmp, 0f, 1f, String.format("%.2f", endAmp)) { endAmp = it }
            Row(
                modifier = Modifier.clickable { logInterp = !logInterp },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (logInterp) "[✓] Logarithmic Interpolation" else "[ ] Logarithmic Interpolation", color = palette.textPrimary, fontSize = 11.sp)
            }
        } else {
            DialogSliderRow(palette, "Amplitude (0–1):", startAmp, 0f, 1f, String.format("%.2f", startAmp)) { startAmp = it }
        }
        DialogSliderRow(palette, "Duration (seconds):", durationSec, 0.2f, 60f, "${String.format("%.1f", durationSec)} s") { durationSec = it }
    }
}

@Composable
private fun NoiseGeneratorDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    val types = listOf("White" to 0, "Pink" to 1, "Brownian" to 2)
    var noiseType by remember { mutableIntStateOf(0) }
    var amp by remember { mutableFloatStateOf(0.5f) }
    var durationSec by remember { mutableFloatStateOf(5.0f) }

    WinModalWindow(
        palette, "Noise",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "Generate", primary = true) {
                    val pcm = NativeDsp.generateNoise((durationSec * store.projectRate).toInt(), noiseType, amp)
                    store.insertGeneratedAudio("Noise", pcm)
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Noise type:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(155.dp))
            WinDropdownSelector(palette, types.first { it.second == noiseType }.first, types, { noiseType = it }, modifier = Modifier.weight(1f))
        }
        DialogSliderRow(palette, "Amplitude (0–1):", amp, 0f, 1f, String.format("%.2f", amp)) { amp = it }
        DialogSliderRow(palette, "Duration (seconds):", durationSec, 0.2f, 60f, "${String.format("%.1f", durationSec)} s") { durationSec = it }
    }
}

@Composable
private fun SilenceGeneratorDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var durationSec by remember { mutableFloatStateOf(3.0f) }
    WinModalWindow(
        palette, "Silence",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "Generate", primary = true) {
                    val count = (durationSec * store.projectRate).toInt().coerceAtLeast(1)
                    store.insertGeneratedAudio("Silence", FloatArray(count))
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        DialogSliderRow(palette, "Duration (seconds):", durationSec, 0.1f, 60f, "${String.format("%.1f", durationSec)} s") { durationSec = it }
    }
}

@Composable
private fun RhythmTrackDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var bpm by remember { mutableFloatStateOf(120f) }
    var beatsPerBar by remember { mutableFloatStateOf(4f) }
    var numBars by remember { mutableFloatStateOf(8f) }
    WinModalWindow(
        palette, "Rhythm Track",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "Generate", primary = true) {
                    val pcm = NativeDsp.generateRhythmTrack(store.projectRate, bpm.toDouble(), beatsPerBar.toInt(), numBars.toInt(), 84, 72)
                    store.insertGeneratedAudio("Rhythm Track", pcm)
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        DialogSliderRow(palette, "Tempo (BPM):", bpm, 40f, 240f, "${bpm.toInt()} BPM") { bpm = it }
        DialogSliderRow(palette, "Beats per bar:", beatsPerBar, 1f, 12f, "${beatsPerBar.toInt()}") { beatsPerBar = it }
        DialogSliderRow(palette, "Number of bars:", numBars, 1f, 64f, "${numBars.toInt()}") { numBars = it }
    }
}

@Composable
private fun PluckDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var midiPitch by remember { mutableFloatStateOf(60f) }
    var durationSec by remember { mutableFloatStateOf(1.5f) }
    WinModalWindow(
        palette, "Pluck",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "Generate", primary = true) {
                    val freq = 440.0 * 2.0.pow((midiPitch.toDouble() - 69.0) / 12.0)
                    val pcm = NativeDsp.generatePluck((durationSec * store.projectRate).toInt(), store.projectRate, freq)
                    store.insertGeneratedAudio("Pluck", pcm)
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        DialogSliderRow(palette, "Pluck MIDI pitch:", midiPitch, 24f, 96f, "MIDI ${midiPitch.toInt()}") { midiPitch = it }
        DialogSliderRow(palette, "Duration (seconds):", durationSec, 0.2f, 10f, "${String.format("%.1f", durationSec)} s") { durationSec = it }
    }
}

// --- Effects ---

@Composable
private fun AmplifyDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    val peakDb = remember {
        val s = store.getPrimarySelectionSamples()
        if (s.isNotEmpty()) NativeDsp.findPeakDb(s) else 0f
    }
    var gainDb by remember { mutableFloatStateOf((-peakDb).coerceIn(-50f, 50f)) }
    var allowClipping by remember { mutableStateOf(false) }

    WinModalWindow(
        palette, "Amplify",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, _ -> s.copyOf().also { NativeDsp.applyAmplify(it, gainDb, allowClipping) } } },
                onApply = { store.applyAudioEffect("Amplify") { s, _ -> s.copyOf().also { NativeDsp.applyAmplify(it, gainDb, allowClipping) } } }
            )
        }
    ) {
        DialogSliderRow(palette, "Amplification (dB):", gainDb, -50f, 50f, "${String.format("%.1f", gainDb)} dB") { gainDb = it }
        Text("New Peak Amplitude: ${String.format("%.1f", peakDb + gainDb)} dB", color = palette.textSecondary, fontSize = 10.sp)
        Row(modifier = Modifier.clickable { allowClipping = !allowClipping }) {
            Text(if (allowClipping) "[✓] Allow clipping" else "[ ] Allow clipping", color = palette.textPrimary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun NormalizeDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var targetDb by remember { mutableFloatStateOf(-1.0f) }
    var removeDc by remember { mutableStateOf(true) }
    WinModalWindow(
        palette, "Normalize",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, _ -> s.copyOf().also { NativeDsp.applyNormalize(it, targetDb, removeDc) } } },
                onApply = { store.applyAudioEffect("Normalize") { s, _ -> s.copyOf().also { NativeDsp.applyNormalize(it, targetDb, removeDc) } } }
            )
        }
    ) {
        Row(modifier = Modifier.clickable { removeDc = !removeDc }) {
            Text(if (removeDc) "[✓] Remove DC offset (center on 0.0 vertically)" else "[ ] Remove DC offset", color = palette.textPrimary, fontSize = 11.sp)
        }
        DialogSliderRow(palette, "Normalize peak amplitude to:", targetDb, -30f, 0f, "${String.format("%.1f", targetDb)} dB") { targetDb = it }
    }
}

@Composable
private fun CompressorDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var thresh by remember { mutableFloatStateOf(-12f) }
    var floor by remember { mutableFloatStateOf(-40f) }
    var ratio by remember { mutableFloatStateOf(2.5f) }
    var attack by remember { mutableFloatStateOf(0.2f) }
    var release by remember { mutableFloatStateOf(1.0f) }
    var makeup by remember { mutableStateOf(true) }

    WinModalWindow(
        palette, "Compressor",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, sr -> s.copyOf().also { NativeDsp.applyCompressor(it, sr, thresh, floor, ratio, attack, release, makeup) } } },
                onApply = { store.applyAudioEffect("Compressor") { s, sr -> s.copyOf().also { NativeDsp.applyCompressor(it, sr, thresh, floor, ratio, attack, release, makeup) } } }
            )
        }
    ) {
        DialogSliderRow(palette, "Threshold:", thresh, -60f, -1f, "${thresh.toInt()} dB") { thresh = it }
        DialogSliderRow(palette, "Noise Floor:", floor, -80f, -20f, "${floor.toInt()} dB") { floor = it }
        DialogSliderRow(palette, "Ratio:", ratio, 1.1f, 10f, "${String.format("%.1f", ratio)}:1") { ratio = it }
        DialogSliderRow(palette, "Attack Time:", attack, 0.01f, 2f, "${String.format("%.2f", attack)} s") { attack = it }
        DialogSliderRow(palette, "Release Time:", release, 0.1f, 5f, "${String.format("%.2f", release)} s") { release = it }
        Row(modifier = Modifier.clickable { makeup = !makeup }) {
            Text(if (makeup) "[✓] Make-up gain for 0 dB after compressing" else "[ ] Make-up gain", color = palette.textPrimary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun LimiterDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    val modes = listOf("Soft Limit" to 0, "Hard Limit" to 1)
    var mode by remember { mutableIntStateOf(0) }
    var thresh by remember { mutableFloatStateOf(-3.0f) }
    var makeup by remember { mutableFloatStateOf(0.0f) }

    WinModalWindow(
        palette, "Limiter",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, _ -> s.copyOf().also { NativeDsp.applyLimiter(it, mode, thresh, makeup) } } },
                onApply = { store.applyAudioEffect("Limiter") { s, _ -> s.copyOf().also { NativeDsp.applyLimiter(it, mode, thresh, makeup) } } }
            )
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Type:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(155.dp))
            WinDropdownSelector(palette, modes.first { it.second == mode }.first, modes, { mode = it }, modifier = Modifier.weight(1f))
        }
        DialogSliderRow(palette, "Limit to (dB):", thresh, -20f, 0f, "${String.format("%.1f", thresh)} dB") { thresh = it }
        DialogSliderRow(palette, "Make-up gain (dB):", makeup, 0f, 20f, "${String.format("%.1f", makeup)} dB") { makeup = it }
    }
}

@Composable
private fun BassTrebleDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var bass by remember { mutableFloatStateOf(0f) }
    var treble by remember { mutableFloatStateOf(0f) }
    var level by remember { mutableFloatStateOf(0f) }

    WinModalWindow(
        palette, "Bass and Treble",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, sr -> s.copyOf().also { NativeDsp.applyBassTreble(it, sr, bass, treble, level) } } },
                onApply = { store.applyAudioEffect("Bass and Treble") { s, sr -> s.copyOf().also { NativeDsp.applyBassTreble(it, sr, bass, treble, level) } } }
            )
        }
    ) {
        DialogSliderRow(palette, "Bass (dB):", bass, -30f, 30f, "${String.format("%.1f", bass)} dB") { bass = it }
        DialogSliderRow(palette, "Treble (dB):", treble, -30f, 30f, "${String.format("%.1f", treble)} dB") { treble = it }
        DialogSliderRow(palette, "Volume (dB):", level, -30f, 30f, "${String.format("%.1f", level)} dB") { level = it }
    }
}

@Composable
private fun GraphicEqDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    val bands = listOf("31Hz", "63Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz")
    val gains = remember { mutableStateListOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f) }

    WinModalWindow(
        palette, "Graphic EQ (10-Band)", widthFraction = 0.68f,
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = {
                    val arr = gains.toFloatArray()
                    store.previewAudioEffect { s, sr -> s.copyOf().also { NativeDsp.applyGraphicEq(it, sr, arr) } }
                },
                onApply = {
                    val arr = gains.toFloatArray()
                    store.applyAudioEffect("Graphic EQ") { s, sr -> s.copyOf().also { NativeDsp.applyGraphicEq(it, sr, arr) } }
                }
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Presets:", color = palette.textSecondary, fontSize = 10.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Flatten", color = palette.accent, fontSize = 10.sp, modifier = Modifier.clickable {
                    for (i in gains.indices) gains[i] = 0f
                })
                Text("Bass Boost", color = palette.accent, fontSize = 10.sp, modifier = Modifier.clickable {
                    val p = floatArrayOf(8f, 7f, 5f, 2f, 0f, 0f, 0f, 0f, 0f, 0f)
                    for (i in gains.indices) gains[i] = p[i]
                })
                Text("Vocal Presence", color = palette.accent, fontSize = 10.sp, modifier = Modifier.clickable {
                    val p = floatArrayOf(-4f, -2f, 0f, 1f, 3f, 4f, 5f, 4f, 2f, 0f)
                    for (i in gains.indices) gains[i] = p[i]
                })
            }
        }
        bands.forEachIndexed { idx, label ->
            DialogSliderRow(palette, "$label:", gains[idx], -20f, 20f, "${String.format("%.1f", gains[idx])} dB") {
                gains[idx] = it
            }
        }
    }
}

@Composable
private fun NoiseReductionDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var reductionDb by remember { mutableFloatStateOf(12f) }
    var sensitivity by remember { mutableFloatStateOf(6f) }
    var smoothing by remember { mutableFloatStateOf(3f) }

    WinModalWindow(
        palette, "Noise Reduction",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = {
                    val prof = store.noiseProfile
                    if (prof != null) {
                        store.previewAudioEffect { s, _ ->
                            s.copyOf().also { NativeDsp.applyNoiseReduction(it, prof, reductionDb, sensitivity, smoothing.toInt()) }
                        }
                    } else store.statusMessage = "Capture Noise Profile first (Step 1)."
                },
                onApply = {
                    val prof = store.noiseProfile
                    if (prof != null) {
                        store.applyAudioEffect("Noise Reduction") { s, _ ->
                            s.copyOf().also { NativeDsp.applyNoiseReduction(it, prof, reductionDb, sensitivity, smoothing.toInt()) }
                        }
                    } else store.statusMessage = "Capture Noise Profile first (Step 1)."
                }
            )
        }
    ) {
        Text("Step 1: Select a section of noise-only audio, then click Get Noise Profile.", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WinActionButton(palette, "Get Noise Profile") { store.captureNoiseProfile() }
            Text(
                text = if (store.noiseProfile != null) "Profile ready (${store.noiseProfile!!.size} bins)" else "No noise profile captured",
                color = if (store.noiseProfile != null) palette.meterOutput else palette.textSecondary,
                fontSize = 10.sp
            )
        }
        HorizontalDivider(color = palette.border)
        Text("Step 2: Select audio to clean and adjust reduction settings.", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        DialogSliderRow(palette, "Noise reduction (dB):", reductionDb, 0f, 48f, "${reductionDb.toInt()} dB") { reductionDb = it }
        DialogSliderRow(palette, "Sensitivity:", sensitivity, 0f, 24f, String.format("%.1f", sensitivity)) { sensitivity = it }
        DialogSliderRow(palette, "Frequency smoothing (bands):", smoothing, 0f, 12f, "${smoothing.toInt()}") { smoothing = it }
    }
}

@Composable
private fun EchoDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var delay by remember { mutableFloatStateOf(0.5f) }
    var decay by remember { mutableFloatStateOf(0.5f) }
    WinModalWindow(
        palette, "Echo",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, sr -> s.copyOf().also { NativeDsp.applyEcho(it, sr, delay, decay) } } },
                onApply = { store.applyAudioEffect("Echo") { s, sr -> s.copyOf().also { NativeDsp.applyEcho(it, sr, delay, decay) } } }
            )
        }
    ) {
        DialogSliderRow(palette, "Delay time (seconds):", delay, 0.05f, 2.0f, "${String.format("%.2f", delay)} s") { delay = it }
        DialogSliderRow(palette, "Decay factor:", decay, 0.05f, 0.95f, String.format("%.2f", decay)) { decay = it }
    }
}

@Composable
private fun ReverbDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var roomSize by remember { mutableFloatStateOf(75f) }
    var preDelay by remember { mutableFloatStateOf(10f) }
    var damping by remember { mutableFloatStateOf(50f) }
    var wetDb by remember { mutableFloatStateOf(-1f) }
    var dryDb by remember { mutableFloatStateOf(-1f) }

    WinModalWindow(
        palette, "Reverb",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, sr -> s.copyOf().also { NativeDsp.applyReverb(it, sr, roomSize, preDelay, damping, wetDb, dryDb) } } },
                onApply = { store.applyAudioEffect("Reverb") { s, sr -> s.copyOf().also { NativeDsp.applyReverb(it, sr, roomSize, preDelay, damping, wetDb, dryDb) } } }
            )
        }
    ) {
        DialogSliderRow(palette, "Room Size (%):", roomSize, 0f, 100f, "${roomSize.toInt()}%") { roomSize = it }
        DialogSliderRow(palette, "Pre-delay (ms):", preDelay, 0f, 200f, "${preDelay.toInt()} ms") { preDelay = it }
        DialogSliderRow(palette, "Damping (%):", damping, 0f, 100f, "${damping.toInt()}%") { damping = it }
        DialogSliderRow(palette, "Wet Gain (dB):", wetDb, -20f, 10f, "${wetDb.toInt()} dB") { wetDb = it }
        DialogSliderRow(palette, "Dry Gain (dB):", dryDb, -20f, 10f, "${dryDb.toInt()} dB") { dryDb = it }
    }
}

@Composable
private fun PhaserDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var stages by remember { mutableFloatStateOf(4f) }
    var dryWet by remember { mutableFloatStateOf(0.5f) }
    var lfoFreq by remember { mutableFloatStateOf(0.4f) }
    var depth by remember { mutableFloatStateOf(0.7f) }
    var feedback by remember { mutableFloatStateOf(0f) }

    WinModalWindow(
        palette, "Phaser",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, sr -> s.copyOf().also { NativeDsp.applyPhaser(it, sr, stages.toInt(), dryWet, lfoFreq, depth, feedback) } } },
                onApply = { store.applyAudioEffect("Phaser") { s, sr -> s.copyOf().also { NativeDsp.applyPhaser(it, sr, stages.toInt(), dryWet, lfoFreq, depth, feedback) } } }
            )
        }
    ) {
        DialogSliderRow(palette, "Stages:", stages, 2f, 12f, "${stages.toInt()}") { stages = it }
        DialogSliderRow(palette, "Dry/Wet:", dryWet, 0f, 1f, String.format("%.2f", dryWet)) { dryWet = it }
        DialogSliderRow(palette, "LFO Frequency (Hz):", lfoFreq, 0.05f, 4f, "${String.format("%.2f", lfoFreq)} Hz") { lfoFreq = it }
        DialogSliderRow(palette, "Depth:", depth, 0f, 1f, String.format("%.2f", depth)) { depth = it }
        DialogSliderRow(palette, "Feedback (%):", feedback, -90f, 90f, "${feedback.toInt()}%") { feedback = it }
    }
}

@Composable
private fun WahwahDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var lfoFreq by remember { mutableFloatStateOf(1.5f) }
    var depthPct by remember { mutableFloatStateOf(70f) }
    var resonance by remember { mutableFloatStateOf(2.5f) }
    var freqOffset by remember { mutableFloatStateOf(30f) }

    WinModalWindow(
        palette, "Wahwah",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, sr -> s.copyOf().also { NativeDsp.applyWahwah(it, sr, lfoFreq, depthPct, resonance, freqOffset) } } },
                onApply = { store.applyAudioEffect("Wahwah") { s, sr -> s.copyOf().also { NativeDsp.applyWahwah(it, sr, lfoFreq, depthPct, resonance, freqOffset) } } }
            )
        }
    ) {
        DialogSliderRow(palette, "LFO Frequency (Hz):", lfoFreq, 0.1f, 5f, "${String.format("%.1f", lfoFreq)} Hz") { lfoFreq = it }
        DialogSliderRow(palette, "Depth (%):", depthPct, 0f, 100f, "${depthPct.toInt()}%") { depthPct = it }
        DialogSliderRow(palette, "Resonance:", resonance, 0.5f, 10f, String.format("%.1f", resonance)) { resonance = it }
        DialogSliderRow(palette, "Wah Freq Offset (%):", freqOffset, 0f, 100f, "${freqOffset.toInt()}%") { freqOffset = it }
    }
}

@Composable
private fun DistortionDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    val types = listOf("Hard Clipping" to 0, "Soft Clipping" to 1, "Soft Overdrive" to 2)
    var type by remember { mutableIntStateOf(1) }
    var drive by remember { mutableFloatStateOf(0.5f) }
    var makeup by remember { mutableFloatStateOf(0f) }

    WinModalWindow(
        palette, "Distortion",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, _ -> s.copyOf().also { NativeDsp.applyDistortion(it, type, drive, makeup) } } },
                onApply = { store.applyAudioEffect("Distortion") { s, _ -> s.copyOf().also { NativeDsp.applyDistortion(it, type, drive, makeup) } } }
            )
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Distortion type:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(155.dp))
            WinDropdownSelector(palette, types.first { it.second == type }.first, types, { type = it }, modifier = Modifier.weight(1f))
        }
        DialogSliderRow(palette, "Drive:", drive, 0f, 1f, String.format("%.2f", drive)) { drive = it }
        DialogSliderRow(palette, "Make-up Gain (dB):", makeup, -20f, 12f, "${makeup.toInt()} dB") { makeup = it }
    }
}

@Composable
private fun ChangeSpeedPitchTempoDialog(store: AudacityStateStore, palette: AudacityColorPalette, mode: Int) {
    val title = when (mode) {
        0 -> "Change Speed and Pitch"
        1 -> "Change Pitch"
        else -> "Change Tempo"
    }
    var percent by remember { mutableFloatStateOf(0f) }

    fun transform(samples: FloatArray, sr: Int): FloatArray {
        val factor = (1.0f + percent / 100f).coerceIn(0.25f, 3.0f)
        return when (mode) {
            0 -> NativeDsp.resampleLinear(samples, factor)
            1 -> {
                val stretched = NativeDsp.timeStretchWsola(samples, sr, 1f / factor)
                NativeDsp.resampleLinear(stretched, factor)
            }
            else -> NativeDsp.timeStretchWsola(samples, sr, factor)
        }
    }

    WinModalWindow(
        palette, title,
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, sr -> transform(s, sr) } },
                onApply = { store.applyAudioEffect(title) { s, sr -> transform(s, sr) } }
            )
        }
    ) {
        DialogSliderRow(palette, "Percent Change (%):", percent, -50f, 100f, "${if (percent >= 0) "+" else ""}${percent.toInt()}%") {
            percent = it
        }
        Text("Multiplier: ${String.format("%.2fx", 1f + percent / 100f)}", color = palette.textSecondary, fontSize = 10.sp)
    }
}

@Composable
private fun TruncateSilenceDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var thresh by remember { mutableFloatStateOf(-20f) }
    var minDur by remember { mutableFloatStateOf(0.5f) }
    var truncTo by remember { mutableFloatStateOf(0.1f) }

    WinModalWindow(
        palette, "Truncate Silence",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, sr -> NativeDsp.truncateSilence(s, sr, thresh, minDur, truncTo) } },
                onApply = { store.applyAudioEffect("Truncate Silence") { s, sr -> NativeDsp.truncateSilence(s, sr, thresh, minDur, truncTo) } }
            )
        }
    ) {
        DialogSliderRow(palette, "Threshold (dB):", thresh, -80f, -5f, "${thresh.toInt()} dB") { thresh = it }
        DialogSliderRow(palette, "Min Silence Duration:", minDur, 0.05f, 5f, "${String.format("%.2f", minDur)} s") { minDur = it }
        DialogSliderRow(palette, "Truncate to:", truncTo, 0f, 2f, "${String.format("%.2f", truncTo)} s") { truncTo = it }
    }
}

@Composable
private fun ClickRemovalDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var thresh by remember { mutableFloatStateOf(200f) }
    var spikeWidth by remember { mutableFloatStateOf(20f) }
    WinModalWindow(
        palette, "Click Removal",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            EffectButtonsFooter(
                store, palette,
                onPreview = { store.previewAudioEffect { s, _ -> s.copyOf().also { NativeDsp.applyClickRemoval(it, thresh, spikeWidth.toInt()) } } },
                onApply = { store.applyAudioEffect("Click Removal") { s, _ -> s.copyOf().also { NativeDsp.applyClickRemoval(it, thresh, spikeWidth.toInt()) } } }
            )
        }
    ) {
        DialogSliderRow(palette, "Threshold (sensitivity):", thresh, 50f, 900f, "${thresh.toInt()}") { thresh = it }
        DialogSliderRow(palette, "Max Spike Width (samples):", spikeWidth, 2f, 40f, "${spikeWidth.toInt()}") { spikeWidth = it }
    }
}

// --- Analyzers ---

@Composable
private fun PlotSpectrumDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var fftSize by remember { mutableIntStateOf(2048) }
    var winType by remember { mutableIntStateOf(3) }
    val spectrum = remember(fftSize, winType) {
        val s = store.getPrimarySelectionSamples()
        if (s.isNotEmpty()) NativeDsp.plotSpectrum(s, fftSize, winType) else FloatArray(0)
    }

    WinModalWindow(
        palette, "Frequency Analysis (Plot Spectrum)", widthFraction = 0.72f,
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = { WinActionButton(palette, "Close", primary = true) { store.activeDialog = ActiveDialog.None } }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .background(palette.windowBg)
                .border(1.dp, palette.border)
        ) {
            if (spectrum.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            for (g in 1..4) {
                val y = h * g / 5f
                drawLine(palette.border.copy(alpha = 0.5f), Offset(0f, y), Offset(w, y))
            }
            val p = Path()
            for (b in spectrum.indices) {
                val x = (b.toFloat() / spectrum.size.coerceAtLeast(1)) * w
                val norm = ((spectrum[b] + 100f) / 100f).coerceIn(0f, 1f)
                val y = h * (1f - norm)
                if (b == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            drawPath(p, Color(0xFF9C4DF4), style = Stroke(2f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("FFT Size:", color = palette.textSecondary, fontSize = 10.sp)
            WinDropdownSelector(
                palette, "$fftSize",
                listOf(256, 512, 1024, 2048, 4096, 8192).map { "$it" to it },
                { fftSize = it },
                modifier = Modifier.width(90.dp)
            )
            val winNames = listOf("Rectangular", "Bartlett", "Hamming", "Hann", "Blackman", "Blackman-Harris")
            Text("Window:", color = palette.textSecondary, fontSize = 10.sp)
            WinDropdownSelector(
                palette, winNames[winType.coerceIn(0, winNames.lastIndex)],
                winNames.mapIndexed { i, n -> n to i },
                { winType = it },
                modifier = Modifier.width(130.dp)
            )
        }
    }
}

@Composable
private fun ContrastAnalysisDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    val (fg, bg) = remember { store.computeContrastStats() }
    val diff = abs(fg - bg)
    WinModalWindow(
        palette, "Contrast Analysis (WCAG 2.0)",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = { WinActionButton(palette, "Close", primary = true) { store.activeDialog = ActiveDialog.None } }
    ) {
        Text("Foreground Selection RMS: ${String.format("%.2f", fg)} dB", color = palette.textPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        Text("Background (Rest of Track) RMS: ${String.format("%.2f", bg)} dB", color = palette.textPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        Text("Difference: ${String.format("%.2f", diff)} dB", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(
            text = if (diff >= 20f) "WCAG 2.0 Result: PASS (>= 20 dB difference)" else "WCAG 2.0 Result: FAIL (< 20 dB difference)",
            color = if (diff >= 20f) palette.meterOutput else palette.meterInput,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun FindClippingDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var startThresh by remember { mutableFloatStateOf(3f) }
    var stopThresh by remember { mutableFloatStateOf(3f) }
    WinModalWindow(
        palette, "Find Clipping",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "OK", primary = true) {
                    store.analyzeFindClipping(startThresh.toInt(), stopThresh.toInt())
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        DialogSliderRow(palette, "Start threshold (samples):", startThresh, 1f, 20f, "${startThresh.toInt()}") { startThresh = it }
        DialogSliderRow(palette, "Stop threshold (samples):", stopThresh, 1f, 20f, "${stopThresh.toInt()}") { stopThresh = it }
    }
}

@Composable
private fun SilenceFinderDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var thresh by remember { mutableFloatStateOf(-26f) }
    var minDur by remember { mutableFloatStateOf(1.0f) }
    WinModalWindow(
        palette, "Silence Finder",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "OK", primary = true) {
                    store.analyzeSilenceFinder(thresh, minDur)
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        DialogSliderRow(palette, "Treat audio below (dB):", thresh, -60f, -5f, "${thresh.toInt()} dB") { thresh = it }
        DialogSliderRow(palette, "Minimum silence duration:", minDur, 0.1f, 10f, "${String.format("%.1f", minDur)} s") { minDur = it }
    }
}

// --- Utility Dialogs ---

@Composable
private fun HistoryWindowDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    WinModalWindow(
        palette, "Undo History",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = { WinActionButton(palette, "OK", primary = true) { store.activeDialog = ActiveDialog.None } }
    ) {
        store.history.forEachIndexed { idx, entry ->
            val current = idx == store.historyIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (current) palette.accent else Color.Transparent)
                    .clickable { store.jumpToHistory(idx) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${idx + 1}. ${entry.actionName}",
                    color = if (current) Color.White else if (idx > store.historyIndex) palette.textDisabled else palette.textPrimary,
                    fontSize = 11.sp
                )
                Text(
                    text = "${entry.memoryKb} KB",
                    color = if (current) Color.White else palette.textSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun MixerBoardDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    WinModalWindow(
        palette, "Mixer Board", widthFraction = 0.78f,
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = { WinActionButton(palette, "Close", primary = true) { store.activeDialog = ActiveDialog.None } }
    ) {
        if (store.tracks.isEmpty()) {
            Text("No audio tracks in project.", color = palette.textSecondary, fontSize = 11.sp)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                store.tracks.forEach { t ->
                    Column(
                        modifier = Modifier
                            .width(128.dp)
                            .background(palette.panelAltBg)
                            .border(1.dp, palette.border)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(t.name, color = palette.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            WinActionButton(palette, "Mute", primary = t.isMuted) { store.toggleMute(t.id) }
                            WinActionButton(palette, "Solo", primary = t.isSolo) { store.toggleSolo(t.id) }
                        }
                        Text("Gain: ${t.gainDb.roundToInt()} dB", color = palette.textSecondary, fontSize = 9.sp)
                        WinHorizontalSlider(palette, t.gainDb, -36f, 36f, { store.setTrackGain(t.id, it) })
                        Text("Pan: ${(t.pan * 100).roundToInt()}%", color = palette.textSecondary, fontSize = 9.sp)
                        WinHorizontalSlider(palette, t.pan, -1f, 1f, { store.setTrackPan(t.id, it) })
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataEditorDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    var artist by remember { mutableStateOf(store.metadata.artistName) }
    var title by remember { mutableStateOf(store.metadata.trackTitle) }
    var album by remember { mutableStateOf(store.metadata.albumTitle) }
    var trackNum by remember { mutableStateOf(store.metadata.trackNumber) }
    var year by remember { mutableStateOf(store.metadata.year) }
    var genre by remember { mutableStateOf(store.metadata.genre) }
    var comments by remember { mutableStateOf(store.metadata.comments) }

    WinModalWindow(
        palette, "Edit Metadata Tags",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Clear") {
                    artist = ""; title = ""; album = ""; trackNum = ""; year = ""; genre = ""; comments = ""
                }
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "OK", primary = true) {
                    store.metadata = MetadataTags(artist, title, album, trackNum, year, genre, comments)
                    store.pushHistory("Edited Metadata")
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        val fields = listOf(
            "Artist Name" to (artist to { v: String -> artist = v }),
            "Track Title" to (title to { v: String -> title = v }),
            "Album Title" to (album to { v: String -> album = v }),
            "Track Number" to (trackNum to { v: String -> trackNum = v }),
            "Year" to (year to { v: String -> year = v }),
            "Genre" to (genre to { v: String -> genre = v }),
            "Comments" to (comments to { v: String -> comments = v })
        )
        fields.forEach { (label, pair) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(110.dp))
                OutlinedTextField(
                    value = pair.first,
                    onValueChange = pair.second,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ExportAudioDialog(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    onLaunchExportFile: (ExportAudioFormat, SampleFormatOption, Int, Boolean, Boolean) -> Unit
) {
    var format by remember { mutableStateOf(ExportAudioFormat.WAV) }
    var sampleFormat by remember { mutableStateOf(store.prefs.defaultSampleFormat) }
    var sampleRate by remember { mutableIntStateOf(store.projectRate) }
    var stereo by remember { mutableStateOf(store.tracks.any { it.isStereo }) }
    var selectionOnly by remember { mutableStateOf(false) }

    WinModalWindow(
        palette, "Export Audio",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "Export...", primary = true) {
                    store.activeDialog = ActiveDialog.None
                    onLaunchExportFile(format, sampleFormat, sampleRate, stereo, selectionOnly)
                }
            }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Format:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(135.dp))
            WinDropdownSelector(
                palette, format.label,
                ExportAudioFormat.entries.map { it.label to it },
                { format = it },
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sample Rate:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(135.dp))
            WinDropdownSelector(
                palette, "$sampleRate Hz",
                listOf(16000, 22050, 44100, 48000, 96000).map { "$it Hz" to it },
                { sampleRate = it },
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Encoding:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(135.dp))
            WinDropdownSelector(
                palette, sampleFormat.label,
                SampleFormatOption.entries.map { it.label to it },
                { sampleFormat = it },
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Channels:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(135.dp))
            WinDropdownSelector(
                palette, if (stereo) "Stereo" else "Mono",
                listOf("Mono" to false, "Stereo" to true),
                { stereo = it },
                modifier = Modifier.weight(1f)
            )
        }
        if (store.selectionEndSec > store.selectionStartSec + 0.01) {
            Row(modifier = Modifier.clickable { selectionOnly = !selectionOnly }) {
                Text(if (selectionOnly) "[✓] Export Current Selection Only" else "[ ] Export Current Selection Only", color = palette.textPrimary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ImportRawDialog(store: AudacityStateStore, palette: AudacityColorPalette, uri: android.net.Uri) {
    var bits by remember { mutableIntStateOf(16) }
    var isFloat by remember { mutableStateOf(false) }
    var bigEndian by remember { mutableStateOf(false) }
    var channels by remember { mutableIntStateOf(1) }
    var rate by remember { mutableIntStateOf(44100) }
    var offsetBytes by remember { mutableFloatStateOf(0f) }

    WinModalWindow(
        palette, "Import Raw Data",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "Import", primary = true) {
                    store.importRawFile(
                        uri,
                        ImportRawParams(bits, isFloat, bigEndian, channels, offsetBytes.toInt(), rate)
                    )
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Encoding:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(135.dp))
            WinDropdownSelector(
                palette,
                if (isFloat) "32-bit float" else "Signed $bits-bit PCM",
                listOf(
                    "Signed 16-bit PCM" to (16 to false),
                    "Signed 24-bit PCM" to (24 to false),
                    "Signed 32-bit PCM" to (32 to false),
                    "32-bit float" to (32 to true)
                ),
                { bits = it.first; isFloat = it.second },
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Byte Order:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(135.dp))
            WinDropdownSelector(
                palette, if (bigEndian) "Big-endian" else "Little-endian",
                listOf("Little-endian" to false, "Big-endian" to true),
                { bigEndian = it },
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Channels:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(135.dp))
            WinDropdownSelector(
                palette, if (channels == 1) "1 Channel (Mono)" else "2 Channels (Stereo)",
                listOf("1 Channel (Mono)" to 1, "2 Channels (Stereo)" to 2),
                { channels = it },
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sample Rate:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(135.dp))
            WinDropdownSelector(
                palette, "$rate Hz",
                listOf(8000, 16000, 22050, 44100, 48000, 96000).map { "$it Hz" to it },
                { rate = it },
                modifier = Modifier.weight(1f)
            )
        }
        DialogSliderRow(palette, "Start offset (bytes):", offsetBytes, 0f, 4096f, "${offsetBytes.toInt()} B") { offsetBytes = it }
    }
}

@Composable
private fun RenameTrackDialog(store: AudacityStateStore, palette: AudacityColorPalette, trackId: Long) {
    val current = store.tracks.firstOrNull { it.id == trackId }?.name ?: ""
    var name by remember { mutableStateOf(current) }
    WinModalWindow(
        palette, "Track Name", widthFraction = 0.42f,
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "OK", primary = true) {
                    store.renameTrack(trackId, name)
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun TrackRateDialog(store: AudacityStateStore, palette: AudacityColorPalette, trackId: Long) {
    val current = store.tracks.firstOrNull { it.id == trackId }?.sampleRate ?: 44100
    var rate by remember { mutableIntStateOf(current) }
    WinModalWindow(
        palette, "Set Track Sample Rate", widthFraction = 0.42f,
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "Resample", primary = true) {
                    store.resampleTrack(trackId, rate)
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        WinDropdownSelector(
            palette, "$rate Hz",
            listOf(8000, 16000, 22050, 32000, 44100, 48000, 88200, 96000).map { "$it Hz" to it },
            { rate = it }
        )
    }
}

@Composable
private fun LabelDialog(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    trackId: Long?,
    labelId: Long?,
    startSec: Double,
    endSec: Double,
    initialText: String = ""
) {
    var text by remember { mutableStateOf(initialText) }
    WinModalWindow(
        palette, if (labelId == null) "Add Label at Selection" else "Edit Label", widthFraction = 0.44f,
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (trackId != null && labelId != null) {
                    WinActionButton(palette, "Delete") {
                        store.deleteLabel(trackId, labelId)
                        store.activeDialog = ActiveDialog.None
                    }
                }
                WinActionButton(palette, "Cancel") { store.activeDialog = ActiveDialog.None }
                WinActionButton(palette, "OK", primary = true) {
                    if (trackId != null && labelId != null) {
                        store.updateLabel(trackId, labelId, text)
                    } else {
                        store.addLabel(startSec, endSec, text)
                    }
                    store.activeDialog = ActiveDialog.None
                }
            }
        }
    ) {
        Text(
            "Range: ${String.format("%.3f", startSec)}s – ${String.format("%.3f", endSec)}s",
            color = palette.textSecondary,
            fontSize = 10.sp
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("Label text...", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AboutAudacityDialog(store: AudacityStateStore, palette: AudacityColorPalette) {
    WinModalWindow(
        palette, "About Audacity Android",
        onDismiss = { store.activeDialog = ActiveDialog.None },
        footer = { WinActionButton(palette, "OK", primary = true) { store.activeDialog = ActiveDialog.None } }
    ) {
        Text("Audacity Android (4.0.0-android)", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text("Windows-Style Landscape Multi-Track Audio Editor & Recorder", color = palette.accent, fontSize = 11.sp)
        HorizontalDivider(color = palette.border)
        Text(
            "• Native C++17 NDK DSP & FFT Spectrogram engine (libaudacity_dsp.so)\n" +
                "• Real-time Android AudioTrack multi-track playback mixer & AudioRecord capture\n" +
                "• Full Windows-style menus, toolbars, track control panels, selection bar, and all 18 Preferences categories\n" +
                "• Built-in WAV / AIFF / M4A-AAC / Raw PCM & Android MediaCodec import/export\n" +
                "• Note: Desktop-only third-party binary plugin hosts (VST3 / LV2 / AU / Nyquist) are not supported on Android.",
            color = palette.textPrimary,
            fontSize = 11.sp
        )
    }
}
