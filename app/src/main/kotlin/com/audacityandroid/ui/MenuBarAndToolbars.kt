package com.audacityandroid.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audacityandroid.dsp.NativeDsp
import com.audacityandroid.model.*
import com.audacityandroid.prefs.PrefsCategory
import com.audacityandroid.state.ActiveDialog
import com.audacityandroid.state.AudacityStateStore
import kotlin.math.roundToInt

private data class WinMenuEntry(
    val label: String,
    val shortcut: String = "",
    val enabled: Boolean = true,
    val checked: Boolean? = null,
    val isSeparator: Boolean = false,
    val onClick: () -> Unit = {}
)

@Composable
fun AudacityMenuBar(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    viewportWidthPx: Float,
    availableTrackHeightDp: Float,
    onOpenAudioPicker: () -> Unit,
    onOpenRawPicker: () -> Unit,
    onOpenProjectPicker: () -> Unit,
    onSaveProjectPicker: () -> Unit
) {
    var openMenu by remember { mutableStateOf<String?>(null) }

    val hasTracks = store.tracks.isNotEmpty()
    val hasSel = store.selectionEndSec > store.selectionStartSec + 1e-4

    // Windows Title Bar + Menu Bar Strip
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .background(palette.menuBarBg)
            .border(0.5.dp, palette.border)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Classic Audacity mini waveform+headphones emblem
        Canvas(modifier = Modifier.size(16.dp)) {
            drawCircle(Color(0xFF0000CC), radius = size.minDimension * 0.45f)
            val p = Path().apply {
                moveTo(size.width * 0.2f, size.height * 0.55f)
                lineTo(size.width * 0.35f, size.height * 0.25f)
                lineTo(size.width * 0.5f, size.height * 0.75f)
                lineTo(size.width * 0.65f, size.height * 0.3f)
                lineTo(size.width * 0.8f, size.height * 0.55f)
            }
            drawPath(p, Color(0xFFFFA500))
        }
        Spacer(Modifier.width(6.dp))

        val menus = mutableListOf(
            "File" to listOf(
                WinMenuEntry("New", "Ctrl+N") { store.newProject() },
                WinMenuEntry("Open Project...", "Ctrl+O") { onOpenProjectPicker() },
                WinMenuEntry("Save Project", "Ctrl+S", enabled = hasTracks) { onSaveProjectPicker() },
                WinMenuEntry("Save Project As...", "Ctrl+Shift+S", enabled = hasTracks) { onSaveProjectPicker() },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Import -> Audio...", "Ctrl+Shift+I") { onOpenAudioPicker() },
                WinMenuEntry("Import -> Raw Data...") { onOpenRawPicker() },
                WinMenuEntry("Export Audio...", "Ctrl+Shift+E", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.ExportAudio
                },
                WinMenuEntry("Export Selected Audio...", enabled = hasTracks && hasSel) {
                    store.activeDialog = ActiveDialog.ExportAudio
                },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Close Project", "Ctrl+W") { store.newProject() }
            ),
            "Edit" to listOf(
                WinMenuEntry("Undo", "Ctrl+Z", enabled = store.canUndo()) { store.undo() },
                WinMenuEntry("Redo", "Ctrl+Y", enabled = store.canRedo()) { store.redo() },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Cut", "Ctrl+X", enabled = hasTracks) { store.cutSelection() },
                WinMenuEntry("Delete", "Ctrl+K", enabled = hasTracks) { store.deleteSelection() },
                WinMenuEntry("Copy", "Ctrl+C", enabled = hasTracks) { store.copySelection() },
                WinMenuEntry("Paste", "Ctrl+V", enabled = store.clipboard != null) { store.pasteAtCursor() },
                WinMenuEntry("Duplicate", "Ctrl+D", enabled = hasTracks) { store.duplicateSelection() },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Remove Special -> Split New", "Ctrl+Alt+I", enabled = hasTracks && hasSel) {
                    store.splitSelectionToNewTrack()
                },
                WinMenuEntry("Remove Special -> Trim Audio", "Ctrl+T", enabled = hasTracks && hasSel) {
                    store.trimOutsideSelection()
                },
                WinMenuEntry("Remove Special -> Silence Audio", "Ctrl+L", enabled = hasTracks) {
                    store.silenceSelection()
                },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Labels -> Add Label at Selection", "Ctrl+B") {
                    store.activeDialog = ActiveDialog.AddLabel(store.selectionStartSec, store.selectionEndSec)
                },
                WinMenuEntry("Metadata...", "Ctrl+Shift+M") {
                    store.activeDialog = ActiveDialog.MetadataEditor
                },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Preferences...", "Ctrl+P") {
                    store.activeDialog = ActiveDialog.Preferences(PrefsCategory.DEVICES)
                }
            ),
            "Select" to listOf(
                WinMenuEntry("All", "Ctrl+A", enabled = hasTracks) { store.selectAll() },
                WinMenuEntry("None", "Ctrl+Shift+A") { store.selectNone() },
                WinMenuEntry("Tracks -> In All Tracks", enabled = hasTracks) {
                    store.tracks.forEachIndexed { i, t -> store.tracks[i] = t.copyTrack(isSelected = true) }
                },
                WinMenuEntry("Region -> Store Selection as Loop", enabled = hasSel) {
                    store.loopStartSec = store.selectionStartSec
                    store.loopEndSec = store.selectionEndSec
                    store.loopEnabled = true
                },
                WinMenuEntry("Cursor to Track Start", "J", enabled = hasTracks) { store.skipToStart() },
                WinMenuEntry("Cursor to Track End", "K", enabled = hasTracks) { store.skipToEnd() }
            ),
            "View" to listOf(
                WinMenuEntry("Zoom -> Zoom In", "Ctrl+1") { store.zoomIn() },
                WinMenuEntry("Zoom -> Zoom Normal", "Ctrl+2") { store.zoomNormal() },
                WinMenuEntry("Zoom -> Zoom Out", "Ctrl+3") { store.zoomOut() },
                WinMenuEntry("Zoom -> Zoom to Selection", "Ctrl+E", enabled = hasSel) {
                    store.zoomToSelection(viewportWidthPx)
                },
                WinMenuEntry("Track Size -> Fit to Width", "Ctrl+F", enabled = hasTracks) {
                    store.fitToWidth(viewportWidthPx)
                },
                WinMenuEntry("Track Size -> Fit to Height", "Ctrl+Shift+F", enabled = hasTracks) {
                    store.fitVertically(availableTrackHeightDp)
                },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Show Clipping (in Waveform)", "Alt+V", checked = store.prefs.showClipping) {
                    store.updatePreferences(store.prefs.copy(showClipping = !store.prefs.showClipping))
                },
                WinMenuEntry("Show Extra Menus", checked = store.prefs.showExtraMenus) {
                    store.updatePreferences(store.prefs.copy(showExtraMenus = !store.prefs.showExtraMenus))
                },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Toolbars -> Transport Toolbar", checked = store.toolbarVisibility.transport) {
                    store.toolbarVisibility = store.toolbarVisibility.copy(transport = !store.toolbarVisibility.transport)
                },
                WinMenuEntry("Toolbars -> Tools Toolbar", checked = store.toolbarVisibility.tools) {
                    store.toolbarVisibility = store.toolbarVisibility.copy(tools = !store.toolbarVisibility.tools)
                },
                WinMenuEntry("Toolbars -> Recording Meter", checked = store.toolbarVisibility.recordingMeter) {
                    store.toolbarVisibility = store.toolbarVisibility.copy(recordingMeter = !store.toolbarVisibility.recordingMeter)
                },
                WinMenuEntry("Toolbars -> Playback Meter", checked = store.toolbarVisibility.playbackMeter) {
                    store.toolbarVisibility = store.toolbarVisibility.copy(playbackMeter = !store.toolbarVisibility.playbackMeter)
                },
                WinMenuEntry("Toolbars -> Edit Toolbar", checked = store.toolbarVisibility.edit) {
                    store.toolbarVisibility = store.toolbarVisibility.copy(edit = !store.toolbarVisibility.edit)
                },
                WinMenuEntry("Toolbars -> Audio Setup Toolbar", checked = store.toolbarVisibility.audioSetup) {
                    store.toolbarVisibility = store.toolbarVisibility.copy(audioSetup = !store.toolbarVisibility.audioSetup)
                },
                WinMenuEntry("Toolbars -> Play-at-Speed Toolbar", checked = store.toolbarVisibility.playAtSpeed) {
                    store.toolbarVisibility = store.toolbarVisibility.copy(playAtSpeed = !store.toolbarVisibility.playAtSpeed)
                },
                WinMenuEntry("Toolbars -> Spectral Selection", checked = store.toolbarVisibility.spectralSelection) {
                    store.toolbarVisibility = store.toolbarVisibility.copy(spectralSelection = !store.toolbarVisibility.spectralSelection)
                },
                WinMenuEntry("Toolbars -> Selection Toolbar", checked = store.toolbarVisibility.selection) {
                    store.toolbarVisibility = store.toolbarVisibility.copy(selection = !store.toolbarVisibility.selection)
                },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("History...", "Ctrl+Shift+H") { store.activeDialog = ActiveDialog.HistoryWindow },
                WinMenuEntry("Mixer Board...", "Ctrl+Shift+B") { store.activeDialog = ActiveDialog.MixerBoard }
            ),
            "Transport" to listOf(
                WinMenuEntry("Playing -> Play / Stop", "Space", enabled = hasTracks) { store.playOrStop() },
                WinMenuEntry("Playing -> Pause", "P", enabled = store.isPlaying || store.isRecording) { store.togglePause() },
                WinMenuEntry("Playing -> Play Cut Preview", "C", enabled = hasTracks && hasSel) {
                    store.startPlayback(cutPreview = true)
                },
                WinMenuEntry("Recording -> Record", "R") { store.startRecording() },
                WinMenuEntry("Recording -> Record New Track", "Shift+R") { store.startRecording(forceNewTrack = true) },
                WinMenuEntry("Looping -> Loop On/Off", "L", checked = store.loopEnabled) { store.toggleLoop() },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Audio Setup -> Rescan Audio Devices") { store.statusMessage = "Audio devices rescanned." },
                WinMenuEntry("Audio Setup -> Audio Settings...") {
                    store.activeDialog = ActiveDialog.Preferences(PrefsCategory.DEVICES)
                }
            ),
            "Tracks" to listOf(
                WinMenuEntry("Add New -> Mono Track", "Ctrl+Shift+N") { store.addEmptyTrack(false) },
                WinMenuEntry("Add New -> Stereo Track", "Ctrl+Shift+T") { store.addEmptyTrack(true) },
                WinMenuEntry("Add New -> Label Track") { store.addLabelTrack() },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Mix -> Mix and Render", enabled = hasTracks) { store.mixAndRender(false) },
                WinMenuEntry("Mix -> Mix and Render to New Track", enabled = hasTracks) { store.mixAndRender(true) },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Mute / Unmute -> Mute All Tracks", "Ctrl+U", enabled = hasTracks) {
                    store.tracks.forEachIndexed { i, t -> store.tracks[i] = t.copyTrack(isMuted = true) }
                },
                WinMenuEntry("Mute / Unmute -> Unmute All Tracks", "Ctrl+Shift+U", enabled = hasTracks) {
                    store.tracks.forEachIndexed { i, t -> store.tracks[i] = t.copyTrack(isMuted = false) }
                },
                WinMenuEntry("Sort Tracks -> By Name", enabled = hasTracks) {
                    val sorted = store.tracks.sortedBy { it.name.lowercase() }
                    store.tracks.clear(); store.tracks.addAll(sorted)
                },
                WinMenuEntry("Sync-Lock Tracks", checked = store.syncLockEnabled) {
                    store.syncLockEnabled = !store.syncLockEnabled
                }
            ),
            "Generate" to listOf(
                WinMenuEntry("Chirp...") { store.activeDialog = ActiveDialog.GenChirp },
                WinMenuEntry("Noise...") { store.activeDialog = ActiveDialog.GenNoise },
                WinMenuEntry("Silence...") { store.activeDialog = ActiveDialog.GenSilence },
                WinMenuEntry("Tone...") { store.activeDialog = ActiveDialog.GenTone },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Pluck...") { store.activeDialog = ActiveDialog.GenPluck },
                WinMenuEntry("Rhythm Track...") { store.activeDialog = ActiveDialog.GenRhythm }
            ),
            "Effect" to listOf(
                WinMenuEntry(
                    "Repeat ${store.lastEffectName ?: "Last Effect"}",
                    "Ctrl+R",
                    enabled = store.lastEffectAction != null && hasTracks
                ) { store.lastEffectAction?.invoke() },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Volume and Compression -> Amplify...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffAmplify
                },
                WinMenuEntry("Volume and Compression -> Compressor...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffCompressor
                },
                WinMenuEntry("Volume and Compression -> Limiter...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffLimiter
                },
                WinMenuEntry("Volume and Compression -> Normalize...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffNormalize
                },
                WinMenuEntry("Fading -> Fade In", enabled = hasTracks) {
                    store.applyAudioEffect("Fade In") { s, _ ->
                        s.copyOf().also { NativeDsp.applyFade(it, true) }
                    }
                },
                WinMenuEntry("Fading -> Fade Out", enabled = hasTracks) {
                    store.applyAudioEffect("Fade Out") { s, _ ->
                        s.copyOf().also { NativeDsp.applyFade(it, false) }
                    }
                },
                WinMenuEntry("EQ and Filters -> Bass and Treble...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffBassTreble
                },
                WinMenuEntry("EQ and Filters -> Graphic EQ (10-Band)...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffGraphicEq
                },
                WinMenuEntry("Noise Removal and Repair -> Noise Reduction...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffNoiseReduction
                },
                WinMenuEntry("Noise Removal and Repair -> Click Removal...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffClickRemoval
                },
                WinMenuEntry("Noise Removal and Repair -> Truncate Silence...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffTruncateSilence
                },
                WinMenuEntry("Delay and Reverb -> Echo...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffEcho
                },
                WinMenuEntry("Delay and Reverb -> Reverb...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffReverb
                },
                WinMenuEntry("Pitch and Tempo -> Change Pitch...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffChangePitch
                },
                WinMenuEntry("Pitch and Tempo -> Change Speed...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffChangeSpeed
                },
                WinMenuEntry("Pitch and Tempo -> Change Tempo...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffChangeTempo
                },
                WinMenuEntry("Distortion and Modulation -> Distortion...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffDistortion
                },
                WinMenuEntry("Distortion and Modulation -> Phaser...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffPhaser
                },
                WinMenuEntry("Distortion and Modulation -> Wahwah...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.EffWahwah
                },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Special -> Invert", enabled = hasTracks) {
                    store.applyAudioEffect("Invert") { s, _ ->
                        s.copyOf().also { NativeDsp.applyInvert(it) }
                    }
                },
                WinMenuEntry("Special -> Reverse", enabled = hasTracks) {
                    store.applyAudioEffect("Reverse") { s, _ ->
                        s.copyOf().also { NativeDsp.applyReverse(it) }
                    }
                }
            ),
            "Analyze" to listOf(
                WinMenuEntry("Plot Spectrum...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.AnalyzePlotSpectrum
                },
                WinMenuEntry("Contrast...", "Ctrl+Shift+T", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.AnalyzeContrast
                },
                WinMenuEntry("Find Clipping...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.AnalyzeFindClipping
                },
                WinMenuEntry("Silence Finder...", enabled = hasTracks) {
                    store.activeDialog = ActiveDialog.AnalyzeSilenceFinder
                }
            ),
            "Tools" to listOf(
                WinMenuEntry("Selection Tool", "F1", checked = store.activeTool == AudacityTool.SELECTION) {
                    store.activeTool = AudacityTool.SELECTION
                },
                WinMenuEntry("Envelope Tool", "F2", checked = store.activeTool == AudacityTool.ENVELOPE) {
                    store.activeTool = AudacityTool.ENVELOPE
                },
                WinMenuEntry("Draw Tool", "F3", checked = store.activeTool == AudacityTool.DRAW) {
                    store.activeTool = AudacityTool.DRAW
                },
                WinMenuEntry("Zoom Tool", "F4", checked = store.activeTool == AudacityTool.ZOOM) {
                    store.activeTool = AudacityTool.ZOOM
                },
                WinMenuEntry("Multi-Tool", "F6", checked = store.activeTool == AudacityTool.MULTI_TOOL) {
                    store.activeTool = AudacityTool.MULTI_TOOL
                },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("Reset Configuration (Defaults)") {
                    store.updatePreferences(com.audacityandroid.prefs.AudacityPrefsState())
                }
            )
        )

        if (store.prefs.showExtraMenus) {
            menus.add(
                "Extra" to listOf(
                    WinMenuEntry("Theme -> Dark", checked = store.prefs.theme == AudacityThemeMode.DARK) {
                        store.updatePreferences(store.prefs.copy(theme = AudacityThemeMode.DARK))
                    },
                    WinMenuEntry("Theme -> Light", checked = store.prefs.theme == AudacityThemeMode.LIGHT) {
                        store.updatePreferences(store.prefs.copy(theme = AudacityThemeMode.LIGHT))
                    },
                    WinMenuEntry("Theme -> Classic", checked = store.prefs.theme == AudacityThemeMode.CLASSIC) {
                        store.updatePreferences(store.prefs.copy(theme = AudacityThemeMode.CLASSIC))
                    },
                    WinMenuEntry("Theme -> High Contrast", checked = store.prefs.theme == AudacityThemeMode.HIGH_CONTRAST) {
                        store.updatePreferences(store.prefs.copy(theme = AudacityThemeMode.HIGH_CONTRAST))
                    },
                    WinMenuEntry("", isSeparator = true),
                    WinMenuEntry("Monitor Input", checked = store.isMonitoring) { store.toggleMonitorInput() },
                    WinMenuEntry("Ruler -> Beats and Measures", checked = store.prefs.showRulerBeatsAndMeasures) {
                        store.updatePreferences(store.prefs.copy(showRulerBeatsAndMeasures = !store.prefs.showRulerBeatsAndMeasures))
                    }
                )
            )
        }

        menus.add(
            "Help" to listOf(
                WinMenuEntry("Quick Help / Shortcuts") {
                    store.activeDialog = ActiveDialog.Preferences(PrefsCategory.KEYBOARD)
                },
                WinMenuEntry("Audio Device Info") {
                    store.activeDialog = ActiveDialog.MessageModal(
                        "Audio Device Info",
                        "Host: ${store.prefs.audioHost}\n" +
                            "Playback: ${store.prefs.playbackDevice}\n" +
                            "Recording: ${store.prefs.recordingDevice} (${store.prefs.recordingChannels} ch)\n" +
                            "Project Sample Rate: ${store.projectRate} Hz\n" +
                            "Sample Format: ${store.prefs.defaultSampleFormat.label}\n" +
                            "Native DSP Library: libaudacity_dsp.so (NDK C++17)"
                    )
                },
                WinMenuEntry("", isSeparator = true),
                WinMenuEntry("About Audacity Android...") {
                    store.activeDialog = ActiveDialog.AboutAudacity
                }
            )
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            menus.forEach { (title, items) ->
                val isOpen = openMenu == title
                Box {
                    Text(
                        text = title,
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .background(if (isOpen) palette.menuHoverBg else Color.Transparent)
                            .clickable { openMenu = if (isOpen) null else title }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    DropdownMenu(
                        expanded = isOpen,
                        onDismissRequest = { openMenu = null },
                        modifier = Modifier
                            .widthIn(min = 240.dp, max = 320.dp)
                            .background(palette.panelBg)
                    ) {
                        items.forEach { item ->
                            if (item.isSeparator) {
                                HorizontalDivider(color = palette.border, thickness = 0.5.dp)
                            } else {
                                DropdownMenuItem(
                                    enabled = item.enabled,
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val prefix = when (item.checked) {
                                                true -> "✓ "
                                                false -> "   "
                                                null -> ""
                                            }
                                            Text(
                                                text = "$prefix${item.label}",
                                                color = if (item.enabled) palette.textPrimary else palette.textDisabled,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (item.shortcut.isNotEmpty()) {
                                                Spacer(Modifier.width(12.dp))
                                                Text(
                                                    text = item.shortcut,
                                                    color = palette.textSecondary,
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        openMenu = null
                                        item.onClick()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right-aligned Windows project title badge
        Text(
            text = "${store.projectName} — Audacity Android",
            color = palette.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(end = 6.dp)
        )
    }
}

@Composable
fun AudacityToolbarsDock(
    store: AudacityStateStore,
    palette: AudacityColorPalette,
    viewportWidthPx: Float,
    onRequestRecordPermission: () -> Unit
) {
    val vis = store.toolbarVisibility
    val hasTracks = store.tracks.isNotEmpty()
    val hasSel = store.selectionEndSec > store.selectionStartSec + 1e-4

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelBg)
            .border(0.5.dp, palette.border)
    ) {
        // Row 1: Transport + Tools + Meters + Edit
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (vis.transport) {
                ToolbarGroupBox(palette) {
                    WinToolbarIconButton(palette, AudacityIconKind.PAUSE, "Pause", active = store.isPaused, enabled = store.isPlaying || store.isRecording) {
                        store.togglePause()
                    }
                    WinToolbarIconButton(palette, AudacityIconKind.PLAY, "Play", active = store.isPlaying && !store.isPaused, enabled = hasTracks) {
                        if (store.isPlaying) store.stopAllAudio() else store.startPlayback()
                    }
                    WinToolbarIconButton(palette, AudacityIconKind.STOP, "Stop", enabled = store.isPlaying || store.isRecording) {
                        store.stopAllAudio()
                    }
                    WinToolbarIconButton(palette, AudacityIconKind.SKIP_START, "Skip to Start", enabled = hasTracks) {
                        store.skipToStart()
                    }
                    WinToolbarIconButton(palette, AudacityIconKind.SKIP_END, "Skip to End", enabled = hasTracks) {
                        store.skipToEnd()
                    }
                    WinToolbarIconButton(palette, AudacityIconKind.RECORD, "Record", active = store.isRecording) {
                        onRequestRecordPermission()
                    }
                    WinToolbarIconButton(palette, AudacityIconKind.LOOP, "Loop", active = store.loopEnabled) {
                        store.toggleLoop()
                    }
                }
            }

            if (vis.tools) {
                ToolbarGroupBox(palette) {
                    WinToolbarIconButton(palette, AudacityIconKind.TOOL_SELECT, "Selection Tool", active = store.activeTool == AudacityTool.SELECTION) {
                        store.activeTool = AudacityTool.SELECTION
                    }
                    WinToolbarIconButton(palette, AudacityIconKind.TOOL_ENVELOPE, "Envelope Tool", active = store.activeTool == AudacityTool.ENVELOPE) {
                        store.activeTool = AudacityTool.ENVELOPE
                    }
                    WinToolbarIconButton(palette, AudacityIconKind.TOOL_DRAW, "Draw Tool", active = store.activeTool == AudacityTool.DRAW) {
                        store.activeTool = AudacityTool.DRAW
                    }
                    WinToolbarIconButton(palette, AudacityIconKind.TOOL_ZOOM, "Zoom Tool", active = store.activeTool == AudacityTool.ZOOM) {
                        store.activeTool = AudacityTool.ZOOM
                    }
                    WinToolbarIconButton(palette, AudacityIconKind.TOOL_MULTI, "Multi-Tool", active = store.activeTool == AudacityTool.MULTI_TOOL) {
                        store.activeTool = AudacityTool.MULTI_TOOL
                    }
                }
            }

            if (vis.recordingMeter) {
                ToolbarGroupBox(palette) {
                    AudacityLevelMeter(
                        palette = palette,
                        levels = store.inputMeter,
                        isInput = true,
                        dbRange = store.prefs.meterDbRange,
                        label = "IN",
                        active = store.isRecording || store.isMonitoring,
                        onClick = { store.toggleMonitorInput() },
                        modifier = Modifier.width(122.dp)
                    )
                    WinHorizontalSlider(
                        palette = palette,
                        value = store.recordingGain,
                        min = 0.0f,
                        max = 2.0f,
                        onValueChange = { store.recordingGain = it },
                        trackColor = palette.meterInput,
                        modifier = Modifier.width(46.dp)
                    )
                }
            }

            if (vis.playbackMeter) {
                ToolbarGroupBox(palette) {
                    AudacityLevelMeter(
                        palette = palette,
                        levels = store.outputMeter,
                        isInput = false,
                        dbRange = store.prefs.meterDbRange,
                        label = "OUT",
                        active = store.isPlaying,
                        onClick = {},
                        modifier = Modifier.width(122.dp)
                    )
                    WinHorizontalSlider(
                        palette = palette,
                        value = store.playbackVolume,
                        min = 0.0f,
                        max = 1.5f,
                        onValueChange = {
                            store.playbackVolume = it
                            store.audioEngine.masterOutputGain = it
                        },
                        trackColor = palette.meterOutput,
                        modifier = Modifier.width(46.dp)
                    )
                }
            }

            if (vis.edit) {
                ToolbarGroupBox(palette) {
                    WinToolbarIconButton(palette, AudacityIconKind.CUT, "Cut", enabled = hasTracks) { store.cutSelection() }
                    WinToolbarIconButton(palette, AudacityIconKind.COPY, "Copy", enabled = hasTracks) { store.copySelection() }
                    WinToolbarIconButton(palette, AudacityIconKind.PASTE, "Paste", enabled = store.clipboard != null) { store.pasteAtCursor() }
                    WinToolbarIconButton(palette, AudacityIconKind.TRIM, "Trim", enabled = hasTracks && hasSel) { store.trimOutsideSelection() }
                    WinToolbarIconButton(palette, AudacityIconKind.SILENCE, "Silence", enabled = hasTracks) { store.silenceSelection() }
                    WinToolbarIconButton(palette, AudacityIconKind.UNDO, "Undo", enabled = store.canUndo()) { store.undo() }
                    WinToolbarIconButton(palette, AudacityIconKind.REDO, "Redo", enabled = store.canRedo()) { store.redo() }
                    WinToolbarIconButton(palette, AudacityIconKind.ZOOM_IN, "Zoom In") { store.zoomIn() }
                    WinToolbarIconButton(palette, AudacityIconKind.ZOOM_OUT, "Zoom Out") { store.zoomOut() }
                    WinToolbarIconButton(palette, AudacityIconKind.FIT_SEL, "Fit Selection", enabled = hasSel) { store.zoomToSelection(viewportWidthPx) }
                    WinToolbarIconButton(palette, AudacityIconKind.FIT_PROJ, "Fit Project", enabled = hasTracks) { store.fitToWidth(viewportWidthPx) }
                }
            }
        }

        // Row 2: Audio Setup (Device Toolbar) + Play-at-Speed + Snapping + Spectral Selection
        if (vis.audioSetup || vis.playAtSpeed || vis.snapping || vis.spectralSelection) {
            HorizontalDivider(color = palette.border, thickness = 0.5.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (vis.audioSetup) {
                    ToolbarGroupBox(palette) {
                        Text("Host:", color = palette.textSecondary, fontSize = 9.sp)
                        WinDropdownSelector(
                            palette = palette,
                            selectedText = store.prefs.audioHost,
                            items = listOf(
                                "AAudio / Android AudioTrack" to "AAudio / Android AudioTrack",
                                "OpenSL ES Compatibility" to "OpenSL ES Compatibility"
                            ),
                            onSelect = { store.updatePreferences(store.prefs.copy(audioHost = it)) },
                            modifier = Modifier.width(136.dp)
                        )
                        Text("Mic:", color = palette.textSecondary, fontSize = 9.sp)
                        WinDropdownSelector(
                            palette = palette,
                            selectedText = "${store.prefs.recordingChannels} (${if (store.prefs.recordingChannels == 1) "Mono" else "Stereo"})",
                            items = listOf("1 (Mono) Recording Channel" to 1, "2 (Stereo) Recording Channels" to 2),
                            onSelect = { store.updatePreferences(store.prefs.copy(recordingChannels = it)) },
                            modifier = Modifier.width(96.dp)
                        )
                        Text("Out:", color = palette.textSecondary, fontSize = 9.sp)
                        WinDropdownSelector(
                            palette = palette,
                            selectedText = store.prefs.playbackDevice,
                            items = listOf(
                                "Default Output (Speaker / Headphones)" to "Default Output (Speaker / Headphones)",
                                "Bluetooth / External Audio" to "Bluetooth / External Audio"
                            ),
                            onSelect = { store.updatePreferences(store.prefs.copy(playbackDevice = it)) },
                            modifier = Modifier.width(150.dp)
                        )
                    }
                }

                if (vis.playAtSpeed) {
                    ToolbarGroupBox(palette) {
                        Text(
                            text = "Speed ${String.format("%.2fx", store.playbackSpeed)}",
                            color = palette.textSecondary,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        WinHorizontalSlider(
                            palette = palette,
                            value = store.playbackSpeed,
                            min = 0.25f,
                            max = 2.5f,
                            onValueChange = {
                                store.playbackSpeed = (it * 20f).roundToInt() / 20f
                                store.audioEngine.playbackSpeed = store.playbackSpeed
                            },
                            modifier = Modifier.width(74.dp)
                        )
                        Text(
                            text = "1x",
                            color = palette.accent,
                            fontSize = 9.sp,
                            modifier = Modifier
                                .clickable {
                                    store.playbackSpeed = 1.0f
                                    store.audioEngine.playbackSpeed = 1.0f
                                }
                                .padding(horizontal = 3.dp)
                        )
                    }
                }

                if (vis.snapping) {
                    ToolbarGroupBox(palette) {
                        WinToolbarIconButton(
                            palette,
                            AudacityIconKind.SYNC_LOCK,
                            "Sync-Lock",
                            active = store.syncLockEnabled,
                            size = 22.dp
                        ) { store.syncLockEnabled = !store.syncLockEnabled }
                        Text("Snap:", color = palette.textSecondary, fontSize = 9.sp)
                        WinDropdownSelector(
                            palette = palette,
                            selectedText = store.snapMode.label,
                            items = SnapMode.entries.map { it.label to it },
                            onSelect = { store.snapMode = it },
                            modifier = Modifier.width(74.dp)
                        )
                    }
                }

                if (vis.spectralSelection) {
                    ToolbarGroupBox(palette) {
                        Text(
                            text = "Spectral: ${store.spectralCenterHz.toInt()} Hz ± ${store.spectralBandwidthHz.toInt()} Hz",
                            color = palette.textSecondary,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarGroupBox(
    palette: AudacityColorPalette,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier
            .background(palette.panelAltBg, RoundedCornerShape(3.dp))
            .border(0.5.dp, palette.border, RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        content = content
    )
}
