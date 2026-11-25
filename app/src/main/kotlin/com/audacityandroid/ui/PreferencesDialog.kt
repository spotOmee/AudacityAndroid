package com.audacityandroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.audacityandroid.model.*
import com.audacityandroid.prefs.AudacityPrefsState
import com.audacityandroid.prefs.PrefsCategory

@Composable
fun WindowsPreferencesDialog(
    initialCategory: PrefsCategory,
    currentPrefs: AudacityPrefsState,
    palette: AudacityColorPalette,
    onApply: (AudacityPrefsState) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf(initialCategory) }
    var draft by remember { mutableStateOf(currentPrefs) }
    var shortcutSearch by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .fillMaxHeight(0.90f)
                .background(palette.panelBg, RoundedCornerShape(4.dp))
                .border(1.5.dp, palette.border, RoundedCornerShape(4.dp))
        ) {
            // Classic Windows Title Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(palette.menuBarBg)
                    .border(0.5.dp, palette.border)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Preferences: ${selectedCategory.title}",
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(palette.buttonBg, RoundedCornerShape(2.dp))
                        .border(0.5.dp, palette.border, RoundedCornerShape(2.dp))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("×", color = palette.textPrimary, fontSize = 13.sp)
                }
            }

            // Left Treebook + Right Settings Panel
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Left Category Tree
                Column(
                    modifier = Modifier
                        .width(190.dp)
                        .fillMaxHeight()
                        .background(palette.windowBg, RoundedCornerShape(2.dp))
                        .border(1.dp, palette.border, RoundedCornerShape(2.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(4.dp)
                ) {
                    PrefsCategory.entries.forEach { cat ->
                        val isChild = cat.parent != null
                        val isSelected = selectedCategory == cat
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) palette.accent else Color.Transparent, RoundedCornerShape(2.dp))
                                .clickable { selectedCategory = cat }
                                .padding(
                                    start = if (isChild) 18.dp else 6.dp,
                                    end = 6.dp,
                                    top = 4.dp,
                                    bottom = 4.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isChild) "└ ${cat.title}" else cat.title,
                                color = if (isSelected) Color.White else palette.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected || !isChild) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                    }
                }

                // Right Panel
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(palette.panelAltBg, RoundedCornerShape(2.dp))
                        .border(1.dp, palette.border, RoundedCornerShape(2.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (selectedCategory) {
                        PrefsCategory.DEVICES -> {
                            PrefSectionBox(palette, "Interface") {
                                PrefDropdownRow(
                                    palette, "Host:", draft.audioHost,
                                    listOf("AAudio / Android AudioTrack", "OpenSL ES Compatibility")
                                ) { draft = draft.copy(audioHost = it) }
                            }
                            PrefSectionBox(palette, "Playback") {
                                PrefDropdownRow(
                                    palette, "Device:", draft.playbackDevice,
                                    listOf("Default Output (Speaker / Headphones)", "Bluetooth / External Audio")
                                ) { draft = draft.copy(playbackDevice = it) }
                            }
                            PrefSectionBox(palette, "Recording") {
                                PrefDropdownRow(
                                    palette, "Device:", draft.recordingDevice,
                                    listOf("Default Input (Built-in Microphone)", "External USB / Headset Mic")
                                ) { draft = draft.copy(recordingDevice = it) }
                                PrefDropdownRow(
                                    palette, "Channels:",
                                    if (draft.recordingChannels == 1) "1 (Mono)" else "2 (Stereo)",
                                    listOf("1 (Mono)", "2 (Stereo)")
                                ) { draft = draft.copy(recordingChannels = if (it.startsWith("2")) 2 else 1) }
                            }
                            PrefSectionBox(palette, "Latency") {
                                PrefSliderRow(palette, "Buffer length (ms):", draft.bufferLengthMs.toFloat(), 10f, 500f, "${draft.bufferLengthMs} ms") {
                                    draft = draft.copy(bufferLengthMs = it.toInt())
                                }
                                PrefSliderRow(palette, "Latency compensation (ms):", draft.latencyCompensationMs, -400f, 100f, "${draft.latencyCompensationMs.toInt()} ms") {
                                    draft = draft.copy(latencyCompensationMs = it)
                                }
                            }
                        }

                        PrefsCategory.PLAYBACK -> {
                            PrefSectionBox(palette, "Length of preview") {
                                PrefSliderRow(palette, "Effects preview (sec):", draft.effectsPreviewSec, 1f, 30f, "${draft.effectsPreviewSec.toInt()} s") {
                                    draft = draft.copy(effectsPreviewSec = it)
                                }
                                PrefSliderRow(palette, "Cut preview before selection (sec):", draft.cutPreviewBeforeSec, 0.5f, 10f, "${String.format("%.1f", draft.cutPreviewBeforeSec)} s") {
                                    draft = draft.copy(cutPreviewBeforeSec = it)
                                }
                                PrefSliderRow(palette, "Cut preview after selection (sec):", draft.cutPreviewAfterSec, 0.5f, 10f, "${String.format("%.1f", draft.cutPreviewAfterSec)} s") {
                                    draft = draft.copy(cutPreviewAfterSec = it)
                                }
                            }
                            PrefSectionBox(palette, "Seek Time when playing") {
                                PrefSliderRow(palette, "Short period (sec):", draft.shortSeekSec, 0.5f, 10f, "${String.format("%.1f", draft.shortSeekSec)} s") {
                                    draft = draft.copy(shortSeekSec = it)
                                }
                                PrefSliderRow(palette, "Long period (sec):", draft.longSeekSec, 5f, 60f, "${draft.longSeekSec.toInt()} s") {
                                    draft = draft.copy(longSeekSec = it)
                                }
                            }
                            PrefSectionBox(palette, "Options") {
                                PrefCheckboxRow(palette, "Vari-speed play (Play-at-Speed)", draft.variSpeedPlay) {
                                    draft = draft.copy(variSpeedPlay = it)
                                }
                                PrefCheckboxRow(palette, "Micro-fades on play/stop", draft.microFades) {
                                    draft = draft.copy(microFades = it)
                                }
                            }
                        }

                        PrefsCategory.RECORDING -> {
                            PrefSectionBox(palette, "Options") {
                                PrefCheckboxRow(palette, "Play other tracks while recording (overdub)", draft.overdubEnabled) {
                                    draft = draft.copy(overdubEnabled = it)
                                }
                                PrefCheckboxRow(palette, "Software playthrough of input", draft.softwarePlaythrough) {
                                    draft = draft.copy(softwarePlaythrough = it)
                                }
                                PrefCheckboxRow(palette, "Record on a new track", draft.recordOnNewTrack) {
                                    draft = draft.copy(recordOnNewTrack = it)
                                }
                                PrefCheckboxRow(palette, "Detect dropouts", draft.detectDropouts) {
                                    draft = draft.copy(detectDropouts = it)
                                }
                            }
                            PrefSectionBox(palette, "Sound Activated Recording") {
                                PrefCheckboxRow(palette, "Enable Sound Activated Recording", draft.soundActivatedRecording) {
                                    draft = draft.copy(soundActivatedRecording = it)
                                }
                                PrefSliderRow(palette, "Sound Activation Level (dB):", draft.soundActivationLevelDb, -60f, -5f, "${draft.soundActivationLevelDb.toInt()} dB") {
                                    draft = draft.copy(soundActivationLevelDb = it)
                                }
                            }
                            PrefSectionBox(palette, "Punch and Roll Recording") {
                                PrefSliderRow(palette, "Pre-roll (sec):", draft.punchAndRollPreRollSec, 1f, 15f, "${draft.punchAndRollPreRollSec.toInt()} s") {
                                    draft = draft.copy(punchAndRollPreRollSec = it)
                                }
                            }
                        }

                        PrefsCategory.MIDI -> {
                            PrefSectionBox(palette, "MIDI Host & Devices") {
                                PrefDropdownRow(palette, "Interface Host:", draft.midiHost, listOf("Android MIDI API")) {
                                    draft = draft.copy(midiHost = it)
                                }
                                PrefDropdownRow(palette, "Playback Device:", draft.midiPlaybackDevice, listOf("None", "Android MIDI Synth")) {
                                    draft = draft.copy(midiPlaybackDevice = it)
                                }
                                PrefDropdownRow(palette, "Recording Device:", draft.midiRecordingDevice, listOf("None", "USB MIDI Controller")) {
                                    draft = draft.copy(midiRecordingDevice = it)
                                }
                                PrefSliderRow(palette, "MIDI Synth Latency (ms):", draft.midiSynthLatencyMs.toFloat(), 0f, 50f, "${draft.midiSynthLatencyMs} ms") {
                                    draft = draft.copy(midiSynthLatencyMs = it.toInt())
                                }
                            }
                        }

                        PrefsCategory.QUALITY -> {
                            PrefSectionBox(palette, "Sampling") {
                                PrefDropdownRow(
                                    palette, "Default Sample Rate:", "${draft.defaultSampleRate} Hz",
                                    listOf("8000 Hz", "16000 Hz", "22050 Hz", "44100 Hz", "48000 Hz", "96000 Hz", "192000 Hz")
                                ) { draft = draft.copy(defaultSampleRate = it.substringBefore(" ").toInt()) }
                                PrefDropdownRow(
                                    palette, "Default Sample Format:", draft.defaultSampleFormat.label,
                                    SampleFormatOption.entries.map { it.label }
                                ) { lbl ->
                                    draft = draft.copy(defaultSampleFormat = SampleFormatOption.entries.first { it.label == lbl })
                                }
                            }
                            PrefSectionBox(palette, "Real-time Conversion") {
                                PrefDropdownRow(
                                    palette, "Sample Rate Converter:", draft.realtimeSrcQuality,
                                    listOf("Low Quality (Fastest)", "Medium Quality", "High Quality", "Best Quality (Slowest)")
                                ) { draft = draft.copy(realtimeSrcQuality = it) }
                                PrefDropdownRow(
                                    palette, "Dither:", draft.realtimeDither,
                                    listOf("None", "Rectangle", "Triangle", "Shaped")
                                ) { draft = draft.copy(realtimeDither = it) }
                            }
                            PrefSectionBox(palette, "High-quality Conversion") {
                                PrefDropdownRow(
                                    palette, "Sample Rate Converter:", draft.highQualitySrcQuality,
                                    listOf("Low Quality (Fastest)", "Medium Quality", "High Quality", "Best Quality (Slowest)")
                                ) { draft = draft.copy(highQualitySrcQuality = it) }
                                PrefDropdownRow(
                                    palette, "Dither:", draft.highQualityDither,
                                    listOf("None", "Rectangle", "Triangle", "Shaped")
                                ) { draft = draft.copy(highQualityDither = it) }
                            }
                        }

                        PrefsCategory.INTERFACE -> {
                            PrefSectionBox(palette, "Display") {
                                PrefDropdownRow(
                                    palette, "Language:", draft.language,
                                    listOf("System (English)", "English (US)", "English (UK)")
                                ) { draft = draft.copy(language = it) }
                                PrefDropdownRow(
                                    palette, "Theme:", draft.theme.displayName,
                                    AudacityThemeMode.entries.map { it.displayName }
                                ) { lbl ->
                                    draft = draft.copy(theme = AudacityThemeMode.entries.first { it.displayName == lbl })
                                }
                                PrefDropdownRow(
                                    palette, "Meter dB range:", "${draft.meterDbRange} dB",
                                    listOf("-36 dB", "-48 dB", "-60 dB", "-72 dB", "-96 dB", "-145 dB")
                                ) { draft = draft.copy(meterDbRange = it.substringBefore(" ").toInt()) }
                            }
                            PrefSectionBox(palette, "Options") {
                                PrefCheckboxRow(palette, "Show 'How to Get Help' splash screen at startup", draft.showSplashScreen) {
                                    draft = draft.copy(showSplashScreen = it)
                                }
                                PrefCheckboxRow(palette, "Show extra menus", draft.showExtraMenus) {
                                    draft = draft.copy(showExtraMenus = it)
                                }
                                PrefCheckboxRow(palette, "Show clipping in waveform", draft.showClipping) {
                                    draft = draft.copy(showClipping = it)
                                }
                                PrefCheckboxRow(palette, "Retain selection on Undo / Redo", draft.retainsSelectionOnUndo) {
                                    draft = draft.copy(retainsSelectionOnUndo = it)
                                }
                                PrefCheckboxRow(palette, "Beep on completion of longer activities", draft.beepOnLongOp) {
                                    draft = draft.copy(beepOnLongOp = it)
                                }
                            }
                        }

                        PrefsCategory.TRACKS -> {
                            PrefSectionBox(palette, "Display") {
                                PrefDropdownRow(
                                    palette, "Default view mode:", draft.defaultTrackViewMode.label,
                                    TrackViewMode.entries.map { it.label }
                                ) { lbl ->
                                    draft = draft.copy(defaultTrackViewMode = TrackViewMode.entries.first { it.label == lbl })
                                }
                                PrefDropdownRow(
                                    palette, "Default waveform scale:", draft.defaultWaveformScale,
                                    listOf("Linear (dB off)", "Logarithmic (dB)")
                                ) { draft = draft.copy(defaultWaveformScale = it) }
                                PrefDropdownRow(
                                    palette, "Display samples:", draft.displaySamplesAs,
                                    listOf("Connect dots", "Stem plot")
                                ) { draft = draft.copy(displaySamplesAs = it) }
                                PrefCheckboxRow(palette, "Auto-fit track height", draft.autoFitTrackHeight) {
                                    draft = draft.copy(autoFitTrackHeight = it)
                                }
                                PrefCheckboxRow(palette, "Show audio track name as overlay", draft.showTrackNameOverlay) {
                                    draft = draft.copy(showTrackNameOverlay = it)
                                }
                                PrefCheckboxRow(palette, "Select all audio in project, if none selected", draft.selectAllIfNone) {
                                    draft = draft.copy(selectAllIfNone = it)
                                }
                                PrefCheckboxRow(palette, "Pinned Play/Record Head", draft.pinnedPlayHead) {
                                    draft = draft.copy(pinnedPlayHead = it)
                                }
                            }
                        }

                        PrefsCategory.TRACK_BEHAVIORS -> {
                            PrefSectionBox(palette, "Behaviors") {
                                PrefCheckboxRow(palette, "Auto-scroll if head unpinned", draft.autoScrollWhilePlaying) {
                                    draft = draft.copy(autoScrollWhilePlaying = it)
                                }
                                PrefCheckboxRow(palette, "Editing a clip can move other clips", draft.editingClipMovesOthers) {
                                    draft = draft.copy(editingClipMovesOthers = it)
                                }
                                PrefCheckboxRow(palette, "\"Cut/Copy/Paste\" retains split lines", draft.cutCopyRetainsSplitLines) {
                                    draft = draft.copy(cutCopyRetainsSplitLines = it)
                                }
                                PrefCheckboxRow(palette, "Enable cut lines", draft.enableCutLines) {
                                    draft = draft.copy(enableCutLines = it)
                                }
                                PrefCheckboxRow(palette, "Use dialog for the name of a new label", draft.typeToCreateLabel) {
                                    draft = draft.copy(typeToCreateLabel = it)
                                }
                                PrefDropdownRow(
                                    palette, "Solo button:", draft.soloBehavior,
                                    listOf("Simple", "Multi-track", "None")
                                ) { draft = draft.copy(soloBehavior = it) }
                            }
                        }

                        PrefsCategory.SPECTROGRAMS -> {
                            PrefSectionBox(palette, "Scale & Display") {
                                PrefDropdownRow(
                                    palette, "Scale:", draft.specScale,
                                    listOf("Linear", "Logarithmic", "Mel", "Bark", "ERB", "Period")
                                ) { draft = draft.copy(specScale = it) }
                                PrefSliderRow(palette, "Min Frequency (Hz):", draft.specMinFreqHz.toFloat(), 0f, 4000f, "${draft.specMinFreqHz} Hz") {
                                    draft = draft.copy(specMinFreqHz = it.toInt())
                                }
                                PrefSliderRow(palette, "Max Frequency (Hz):", draft.specMaxFreqHz.toFloat(), 1000f, 22050f, "${draft.specMaxFreqHz} Hz") {
                                    draft = draft.copy(specMaxFreqHz = it.toInt())
                                }
                            }
                            PrefSectionBox(palette, "Colors") {
                                PrefSliderRow(palette, "Gain (dB):", draft.specGainDb.toFloat(), -40f, 60f, "${draft.specGainDb} dB") {
                                    draft = draft.copy(specGainDb = it.toInt())
                                }
                                PrefSliderRow(palette, "Range (dB):", draft.specRangeDb.toFloat(), 20f, 140f, "${draft.specRangeDb} dB") {
                                    draft = draft.copy(specRangeDb = it.toInt())
                                }
                                PrefDropdownRow(
                                    palette, "Scheme:", draft.specColorScheme,
                                    listOf("Color", "Grayscale", "Inverse Grayscale", "Roseus")
                                ) { draft = draft.copy(specColorScheme = it) }
                            }
                            PrefSectionBox(palette, "Algorithm") {
                                PrefDropdownRow(
                                    palette, "Window size:", "${draft.specWindowSize}",
                                    listOf("128", "256", "512", "1024", "2048", "4096")
                                ) { draft = draft.copy(specWindowSize = it.toInt()) }
                                val winNames = listOf("Rectangular", "Bartlett", "Hamming", "Hann", "Blackman", "Blackman-Harris", "Welch", "Gaussian")
                                PrefDropdownRow(
                                    palette, "Window type:", winNames.getOrElse(draft.specWindowType) { "Hann" },
                                    winNames
                                ) { name -> draft = draft.copy(specWindowType = winNames.indexOf(name).coerceAtLeast(0)) }
                                PrefCheckboxRow(palette, "Enable Spectral Selection", draft.specEnableSpectralSelection) {
                                    draft = draft.copy(specEnableSpectralSelection = it)
                                }
                            }
                        }

                        PrefsCategory.IMPORT_EXPORT -> {
                            PrefSectionBox(palette, "When importing audio files") {
                                PrefDropdownRow(
                                    palette, "Uncompressed mode:", draft.importMusicCopyMode,
                                    listOf(
                                        "Make a copy of uncompressed audio files before editing (safer)",
                                        "Read uncompressed audio files directly from the original (faster)"
                                    )
                                ) { draft = draft.copy(importMusicCopyMode = it) }
                            }
                            PrefSectionBox(palette, "When exporting tracks to an audio file") {
                                PrefDropdownRow(
                                    palette, "Mixing mode:", draft.exportMixdownMode,
                                    listOf(
                                        "Always mix all tracks down to Stereo or Mono channel(s)",
                                        "Use Advanced Mixing Options"
                                    )
                                ) { draft = draft.copy(exportMixdownMode = it) }
                                PrefCheckboxRow(palette, "Show Metadata Tags editor before export", draft.showMetadataBeforeExport) {
                                    draft = draft.copy(showMetadataBeforeExport = it)
                                }
                                PrefCheckboxRow(palette, "Normalize all tracks on export (-1.0 dB)", draft.normalizeOnExport) {
                                    draft = draft.copy(normalizeOnExport = it)
                                }
                            }
                        }

                        PrefsCategory.EXTENDED_IMPORT -> {
                            PrefSectionBox(palette, "Rules for choosing import filters") {
                                PrefCheckboxRow(palette, "Attempt to use filter in OpenFile dialog first", draft.extImportAttemptAll) {
                                    draft = draft.copy(extImportAttemptAll = it)
                                }
                                Spacer(Modifier.height(4.dp))
                                draft.extImportRules.forEach { (ext, decoder) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(0.5.dp, palette.border)
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(ext, color = palette.textPrimary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        Text(decoder, color = palette.textSecondary, fontSize = 10.sp)
                                    }
                                }
                            }
                        }

                        PrefsCategory.DIRECTORIES -> {
                            PrefSectionBox(palette, "Temporary files directory") {
                                Text("Location:", color = palette.textSecondary, fontSize = 10.sp)
                                Text(
                                    text = draft.tempDirectoryPath,
                                    color = palette.textPrimary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(palette.windowBg)
                                        .border(0.5.dp, palette.border)
                                        .padding(6.dp)
                                )
                            }
                            PrefSectionBox(palette, "Auto-save & Audio Cache") {
                                PrefSliderRow(palette, "Auto-save interval (minutes):", draft.autoSaveIntervalMin.toFloat(), 1f, 30f, "${draft.autoSaveIntervalMin} min") {
                                    draft = draft.copy(autoSaveIntervalMin = it.toInt())
                                }
                                PrefCheckboxRow(palette, "Hold recorded data in RAM until project is saved", draft.audioCacheInRam) {
                                    draft = draft.copy(audioCacheInRam = it)
                                }
                            }
                        }

                        PrefsCategory.WARNINGS -> {
                            PrefSectionBox(palette, "Show Warnings/Prompts for") {
                                PrefCheckboxRow(palette, "Saving empty project", draft.warnSaveEmptyProject) {
                                    draft = draft.copy(warnSaveEmptyProject = it)
                                }
                                PrefCheckboxRow(palette, "Saving projects (reminder about uncompressed size)", draft.warnSavingProject) {
                                    draft = draft.copy(warnSavingProject = it)
                                }
                                PrefCheckboxRow(palette, "Importing uncompressed audio files", draft.warnImportingUncompressed) {
                                    draft = draft.copy(warnImportingUncompressed = it)
                                }
                                PrefCheckboxRow(palette, "Mixing down tracks on export", draft.warnMixingDownOnExport) {
                                    draft = draft.copy(warnMixingDownOnExport = it)
                                }
                                PrefCheckboxRow(palette, "Low disk space alert", draft.warnLowDiskSpace) {
                                    draft = draft.copy(warnLowDiskSpace = it)
                                }
                            }
                        }

                        PrefsCategory.EFFECTS -> {
                            PrefSectionBox(palette, "Enable Effects") {
                                PrefCheckboxRow(palette, "Built-in C++ NDK DSP Effects", draft.enableBuiltinEffects) {
                                    draft = draft.copy(enableBuiltinEffects = it)
                                }
                                PrefCheckboxRow(palette, "Realtime Effects (Gain / Pan / Envelope)", draft.enableRealtimeEffects) {
                                    draft = draft.copy(enableRealtimeEffects = it)
                                }
                                PrefCheckboxRow(palette, "Desktop VST3 / LV2 / Nyquist (Unavailable on Android)", draft.enableLadspaVstPlaceholder) {
                                    draft = draft.copy(enableLadspaVstPlaceholder = it)
                                }
                            }
                            PrefSectionBox(palette, "Effect Menu Organization") {
                                PrefDropdownRow(palette, "Sort or Group:", draft.sortEffectsBy, listOf("Name", "Category", "Publisher")) {
                                    draft = draft.copy(sortEffectsBy = it)
                                }
                                PrefCheckboxRow(palette, "Group effects by category", draft.groupEffectsByType) {
                                    draft = draft.copy(groupEffectsByType = it)
                                }
                                PrefCheckboxRow(palette, "Show presets in effect dialogs", draft.showEffectPresets) {
                                    draft = draft.copy(showEffectPresets = it)
                                }
                            }
                        }

                        PrefsCategory.KEYBOARD -> {
                            PrefSectionBox(palette, "Key Bindings (Windows Audacity Standard)") {
                                androidx.compose.material3.OutlinedTextField(
                                    value = shortcutSearch,
                                    onValueChange = { shortcutSearch = it },
                                    placeholder = { Text("Search shortcuts...", fontSize = 10.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                defaultWindowsShortcuts()
                                    .filter {
                                        shortcutSearch.isBlank() ||
                                            it.command.contains(shortcutSearch, true) ||
                                            it.keyCombination.contains(shortcutSearch, true)
                                    }
                                    .forEach { sc ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(0.5.dp, palette.border.copy(alpha = 0.5f))
                                                .padding(horizontal = 6.dp, vertical = 3.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("${sc.category} : ${sc.command}", color = palette.textPrimary, fontSize = 10.sp)
                                            Text(sc.keyCombination, color = palette.accent, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        }
                                    }
                            }
                        }

                        PrefsCategory.MOUSE -> {
                            PrefSectionBox(palette, "Mouse & Touch Bindings") {
                                val bindings = listOf(
                                    "Selection Tool — Tap" to "Move playback/edit cursor",
                                    "Selection Tool — Drag" to "Select audio time range",
                                    "Clip Header — Drag" to "Time-shift clip horizontally",
                                    "Envelope Tool — Tap" to "Insert / adjust envelope control point",
                                    "Draw Tool — Drag" to "Edit individual waveform samples",
                                    "Zoom Tool — Tap" to "Zoom in centered at tap",
                                    "Canvas — Pinch" to "Horizontal zoom in / out",
                                    "Track Divider — Drag" to "Resize track height"
                                )
                                bindings.forEach { (action, desc) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(0.5.dp, palette.border.copy(alpha = 0.5f))
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(action, color = palette.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                        Text(desc, color = palette.textSecondary, fontSize = 10.sp)
                                    }
                                }
                            }
                        }

                        PrefsCategory.MODULES -> {
                            PrefSectionBox(palette, "Enable Modules") {
                                PrefDropdownRow(palette, "mod-script-pipe:", draft.modScriptPipe, listOf("Ask", "Enabled", "Disabled")) {
                                    draft = draft.copy(modScriptPipe = it)
                                }
                                PrefDropdownRow(palette, "mod-nyq-bench:", draft.modNyqBench, listOf("Disabled", "Ask")) {
                                    draft = draft.copy(modNyqBench = it)
                                }
                                PrefDropdownRow(palette, "mod-openvino:", draft.modOpenVino, listOf("Disabled", "Ask")) {
                                    draft = draft.copy(modOpenVino = it)
                                }
                            }
                        }

                        PrefsCategory.APPLICATION -> {
                            PrefSectionBox(palette, "Application & Updates") {
                                PrefCheckboxRow(palette, "Automatically check for updates", draft.checkForUpdates) {
                                    draft = draft.copy(checkForUpdates = it)
                                }
                                PrefCheckboxRow(palette, "Send anonymous crash reports", draft.sendAnonymousCrashReports) {
                                    draft = draft.copy(sendAnonymousCrashReports = it)
                                }
                                PrefCheckboxRow(palette, "Show timeline ruler in Beats and Measures", draft.showRulerBeatsAndMeasures) {
                                    draft = draft.copy(showRulerBeatsAndMeasures = it)
                                }
                                PrefSliderRow(palette, "Default Project Tempo (BPM):", draft.tempoBpm.toFloat(), 40f, 240f, "${draft.tempoBpm.toInt()} BPM") {
                                    draft = draft.copy(tempoBpm = it.toDouble())
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Windows OK / Cancel / Apply / Defaults bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.menuBarBg)
                    .border(0.5.dp, palette.border)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WinActionButton(palette, "Defaults") {
                    draft = AudacityPrefsState(tempDirectoryPath = currentPrefs.tempDirectoryPath)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WinActionButton(palette, "Cancel") { onDismiss() }
                    WinActionButton(palette, "Apply") { onApply(draft) }
                    WinActionButton(palette, "OK", primary = true) {
                        onApply(draft)
                        onDismiss()
                    }
                }
            }
        }
    }
}

@Composable
fun WinActionButton(
    palette: AudacityColorPalette,
    label: String,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .background(
                color = when {
                    !enabled -> palette.buttonBg.copy(alpha = 0.4f)
                    primary -> palette.accent
                    else -> palette.buttonBg
                },
                shape = RoundedCornerShape(3.dp)
            )
            .border(1.dp, if (primary) palette.accent else palette.buttonBorder, RoundedCornerShape(3.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> palette.textDisabled
                primary -> Color.White
                else -> palette.textPrimary
            },
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PrefSectionBox(
    palette: AudacityColorPalette,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelBg, RoundedCornerShape(2.dp))
            .border(1.dp, palette.border, RoundedCornerShape(2.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        HorizontalDivider(color = palette.border, thickness = 0.5.dp)
        content()
    }
}

@Composable
private fun PrefCheckboxRow(
    palette: AudacityColorPalette,
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .background(if (checked) palette.accent else palette.windowBg, RoundedCornerShape(2.dp))
                .border(1.dp, if (checked) palette.accent else palette.borderLight, RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Text("✓", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(label, color = palette.textPrimary, fontSize = 11.sp)
    }
}

@Composable
private fun PrefDropdownRow(
    palette: AudacityColorPalette,
    label: String,
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(175.dp))
        WinDropdownSelector(
            palette = palette,
            selectedText = selected,
            items = options.map { it to it },
            onSelect = onSelect,
            modifier = Modifier.weight(1f),
            fontSizeSp = 11
        )
    }
}

@Composable
private fun PrefSliderRow(
    palette: AudacityColorPalette,
    label: String,
    value: Float,
    min: Float,
    max: Float,
    valueText: String,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(190.dp))
        WinHorizontalSlider(
            palette = palette,
            value = value,
            min = min,
            max = max,
            onValueChange = onChange,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = valueText,
            color = palette.textPrimary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(64.dp)
        )
    }
}
