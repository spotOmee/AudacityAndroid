package com.audacityandroid.model

import androidx.compose.ui.graphics.Color

enum class AudacityThemeMode(val displayName: String) {
    DARK("Dark"),
    LIGHT("Light"),
    CLASSIC("Classic"),
    HIGH_CONTRAST("High Contrast")
}

data class AudacityColorPalette(
    val windowBg: Color,
    val panelBg: Color,
    val panelAltBg: Color,
    val menuBarBg: Color,
    val menuHoverBg: Color,
    val border: Color,
    val borderLight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textDisabled: Color,
    val trackBg: Color,
    val trackBlank: Color,
    val trackSelectedBg: Color,
    val trackUnselectedBg: Color,
    val trackInfoBg: Color,
    val trackInfoSelectedBg: Color,
    val waveformSample: Color,
    val waveformRms: Color,
    val waveformSelSample: Color,
    val waveformMuteSample: Color,
    val waveformMuteRms: Color,
    val clipped: Color,
    val envelopeLine: Color,
    val cursorPen: Color,
    val playbackBrush: Color,
    val recordingBrush: Color,
    val rulerBg: Color,
    val rulerSelected: Color,
    val timeBack: Color,
    val timeFont: Color,
    val timeBackFocus: Color,
    val meterBg: Color,
    val meterOutput: Color,
    val meterOutputRms: Color,
    val meterInput: Color,
    val meterInputRms: Color,
    val meterClip: Color,
    val buttonBg: Color,
    val buttonBorder: Color,
    val buttonActiveBg: Color,
    val muteActive: Color,
    val soloActive: Color,
    val accent: Color,
    val clipHeaderUnselected: Color,
    val clipHeaderSelected: Color,
    val clipHeaderBorder: Color,
    val labelNormalBg: Color,
    val labelSelectedBg: Color,
    val snapGuide: Color
)

fun paletteForTheme(mode: AudacityThemeMode): AudacityColorPalette = when (mode) {
    AudacityThemeMode.DARK -> AudacityColorPalette(
        windowBg = Color(0xFF23272B),
        panelBg = Color(0xFF292E33),
        panelAltBg = Color(0xFF2F353B),
        menuBarBg = Color(0xFF24292E),
        menuHoverBg = Color(0xFF3A424D),
        border = Color(0xFF44494F),
        borderLight = Color(0xFF555C63),
        textPrimary = Color(0xFFF0F5FA),
        textSecondary = Color(0xFFB4BDC7),
        textDisabled = Color(0xFF6B727A),
        trackBg = Color(0xFF23272B),
        trackBlank = Color(0xFF2E3236),
        trackSelectedBg = Color(0xFF525D7D),
        trackUnselectedBg = Color(0xFF343B4E),
        trackInfoBg = Color(0xFF292E33),
        trackInfoSelectedBg = Color(0xFF434857),
        waveformSample = Color(0xFF7373E5),
        waveformRms = Color(0xFF9898ED),
        waveformSelSample = Color(0xFFF8FCDD),
        waveformMuteSample = Color(0xFF7E7E80),
        waveformMuteRms = Color(0xFF9B9B9D),
        clipped = Color(0xFFEF476F),
        envelopeLine = Color(0xFF677CE4),
        cursorPen = Color(0xFFFFFFFF),
        playbackBrush = Color(0xFF18A999),
        recordingBrush = Color(0xFFEF476F),
        rulerBg = Color(0xFF292E33),
        rulerSelected = Color(0xFF9295A6),
        timeBack = Color(0xFF191F24),
        timeFont = Color(0xFFF0F5FA),
        timeBackFocus = Color(0xFF484F57),
        meterBg = Color(0xFF404040),
        meterOutput = Color(0xFF18A999),
        meterOutputRms = Color(0xFF1AB8A6),
        meterInput = Color(0xFFEF476F),
        meterInputRms = Color(0xFFFF4C76),
        meterClip = Color(0xFFFF3535),
        buttonBg = Color(0xFF353B42),
        buttonBorder = Color(0xFF4C535C),
        buttonActiveBg = Color(0xFF525D7D),
        muteActive = Color(0xFFA0AAD2),
        soloActive = Color(0xFF677CE4),
        accent = Color(0xFF677CE4),
        clipHeaderUnselected = Color(0xFF404966),
        clipHeaderSelected = Color(0xFF505B80),
        clipHeaderBorder = Color(0xFF636A79),
        labelNormalBg = Color(0xFF2F353B),
        labelSelectedBg = Color(0xFF8B8571),
        snapGuide = Color(0xFFBB8B48)
    )

    AudacityThemeMode.LIGHT -> AudacityColorPalette(
        windowBg = Color(0xFFF0F1F5),
        panelBg = Color(0xFFF8F8F9),
        panelAltBg = Color(0xFFE9E9EB),
        menuBarBg = Color(0xFFF0F1F5),
        menuHoverBg = Color(0xFFDBE7FF),
        border = Color(0xFFDFDFE4),
        borderLight = Color(0xFFC8D0DF),
        textPrimary = Color(0xFF14151A),
        textSecondary = Color(0xFF45485A),
        textDisabled = Color(0xFF9295A6),
        trackBg = Color(0xFF323545),
        trackBlank = Color(0xFF45485A),
        trackSelectedBg = Color(0xFFAAC3F2),
        trackUnselectedBg = Color(0xFFF0F3FF),
        trackInfoBg = Color(0xFFF8F8F9),
        trackInfoSelectedBg = Color(0xFFDBE7FF),
        waveformSample = Color(0xFF6464D3),
        waveformRms = Color(0xFF9797FD),
        waveformSelSample = Color(0xFF3232C8),
        waveformMuteSample = Color(0xFF888890),
        waveformMuteRms = Color(0xFFA6A6AE),
        clipped = Color(0xFFEF476F),
        envelopeLine = Color(0xFF677CE4),
        cursorPen = Color(0xFF14151A),
        playbackBrush = Color(0xFF18A999),
        recordingBrush = Color(0xFFEF476F),
        rulerBg = Color(0xFFE9E9EB),
        rulerSelected = Color(0xFF75A0FF),
        timeBack = Color(0xFF323545),
        timeFont = Color(0xFFF8F8F9),
        timeBackFocus = Color(0xFF677CE4),
        meterBg = Color(0xFFE3E6EC),
        meterOutput = Color(0xFF18A999),
        meterOutputRms = Color(0xFF1AB8A6),
        meterInput = Color(0xFFEF476F),
        meterInputRms = Color(0xFFFF4C76),
        meterClip = Color(0xFFEF476F),
        buttonBg = Color(0xFFE8EBF0),
        buttonBorder = Color(0xFFC3D2E0),
        buttonActiveBg = Color(0xFFAAC3F2),
        muteActive = Color(0xFFA0AAD2),
        soloActive = Color(0xFF677CE4),
        accent = Color(0xFF677CE4),
        clipHeaderUnselected = Color(0xFFCFD6F4),
        clipHeaderSelected = Color(0xFFAEB6DB),
        clipHeaderBorder = Color(0xFF848DA5),
        labelNormalBg = Color(0xFFC2CBF4),
        labelSelectedBg = Color(0xFFEBF2FF),
        snapGuide = Color(0xFFFFFF00)
    )

    AudacityThemeMode.CLASSIC -> AudacityColorPalette(
        windowBg = Color(0xFFD6D6D6),
        panelBg = Color(0xFFE4E4E4),
        panelAltBg = Color(0xFFD0D0D0),
        menuBarBg = Color(0xFFEAEAEA),
        menuHoverBg = Color(0xFFC8D0DF),
        border = Color(0xFF9C9C9C),
        borderLight = Color(0xFFEEEEEE),
        textPrimary = Color(0xFF000000),
        textSecondary = Color(0xFF333333),
        textDisabled = Color(0xFF7A7A7A),
        trackBg = Color(0xFFD6D6D6),
        trackBlank = Color(0xFFD6D6D6),
        trackSelectedBg = Color(0xFFEBF2FF),
        trackUnselectedBg = Color(0xFFC0C0C0),
        trackInfoBg = Color(0xFFE4E4E4),
        trackInfoSelectedBg = Color(0xFFD5E3FF),
        waveformSample = Color(0xFF3232C8),
        waveformRms = Color(0xFF6464DC),
        waveformSelSample = Color(0xFF2020A8),
        waveformMuteSample = Color(0xFF888890),
        waveformMuteRms = Color(0xFFA0A0A8),
        clipped = Color(0xFFFF0000),
        envelopeLine = Color(0xFF6E6EDC),
        cursorPen = Color(0xFF000000),
        playbackBrush = Color(0xFF1CAB33),
        recordingBrush = Color(0xFFB0001C),
        rulerBg = Color(0xFFDCDCDC),
        rulerSelected = Color(0xFF9FBFFF),
        timeBack = Color(0xFFD0D0D0),
        timeFont = Color(0xFF0000B4),
        timeBackFocus = Color(0xFF9FBFFF),
        meterBg = Color(0xFFF7F9FF),
        meterOutput = Color(0xFF46CC46),
        meterOutputRms = Color(0xFF66FF66),
        meterInput = Color(0xFFCC4646),
        meterInputRms = Color(0xFFFF6666),
        meterClip = Color(0xFFFF3535),
        buttonBg = Color(0xFFE0E0E0),
        buttonBorder = Color(0xFF8C8C8C),
        buttonActiveBg = Color(0xFFB2C8F0),
        muteActive = Color(0xFFA0AAD2),
        soloActive = Color(0xFF6666FF),
        accent = Color(0xFF3232C8),
        clipHeaderUnselected = Color(0xFFC6CEDE),
        clipHeaderSelected = Color(0xFF9FBFFF),
        clipHeaderBorder = Color(0xFF6F7A8A),
        labelNormalBg = Color(0xFFE2E2F0),
        labelSelectedBg = Color(0xFFBFD4FF),
        snapGuide = Color(0xFFFFFF00)
    )

    AudacityThemeMode.HIGH_CONTRAST -> AudacityColorPalette(
        windowBg = Color(0xFF000000),
        panelBg = Color(0xFF0C0C0C),
        panelAltBg = Color(0xFF1A1A1A),
        menuBarBg = Color(0xFF000000),
        menuHoverBg = Color(0xFF004080),
        border = Color(0xFFFFFFFF),
        borderLight = Color(0xFFFFFF00),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFFFFF00),
        textDisabled = Color(0xFF808080),
        trackBg = Color(0xFF000000),
        trackBlank = Color(0xFF000000),
        trackSelectedBg = Color(0xFF003870),
        trackUnselectedBg = Color(0xFF101010),
        trackInfoBg = Color(0xFF000000),
        trackInfoSelectedBg = Color(0xFF002B55),
        waveformSample = Color(0xFF00FF00),
        waveformRms = Color(0xFF80FF80),
        waveformSelSample = Color(0xFFFFFF00),
        waveformMuteSample = Color(0xFF666666),
        waveformMuteRms = Color(0xFF888888),
        clipped = Color(0xFFFF0000),
        envelopeLine = Color(0xFF00FFFF),
        cursorPen = Color(0xFFFFFFFF),
        playbackBrush = Color(0xFF00FF00),
        recordingBrush = Color(0xFFFF0000),
        rulerBg = Color(0xFF101010),
        rulerSelected = Color(0xFFFFFF00),
        timeBack = Color(0xFF000000),
        timeFont = Color(0xFF00FF00),
        timeBackFocus = Color(0xFF004080),
        meterBg = Color(0xFF000000),
        meterOutput = Color(0xFF00FF00),
        meterOutputRms = Color(0xFF80FF80),
        meterInput = Color(0xFFFF0040),
        meterInputRms = Color(0xFFFF8090),
        meterClip = Color(0xFFFF0000),
        buttonBg = Color(0xFF1A1A1A),
        buttonBorder = Color(0xFFFFFFFF),
        buttonActiveBg = Color(0xFF0055AA),
        muteActive = Color(0xFFFFFF00),
        soloActive = Color(0xFF00FFFF),
        accent = Color(0xFFFFFF00),
        clipHeaderUnselected = Color(0xFF1F1F1F),
        clipHeaderSelected = Color(0xFF004080),
        clipHeaderBorder = Color(0xFFFFFFFF),
        labelNormalBg = Color(0xFF181818),
        labelSelectedBg = Color(0xFF004080),
        snapGuide = Color(0xFFFFFF00)
    )
}

enum class AudacityTool(val label: String, val shortcut: String) {
    SELECTION("Selection Tool", "F1"),
    ENVELOPE("Envelope Tool", "F2"),
    DRAW("Draw Tool", "F3"),
    ZOOM("Zoom Tool", "F4"),
    MULTI_TOOL("Multi-Tool", "F6")
}

enum class TrackViewMode(val label: String) {
    WAVEFORM("Waveform"),
    WAVEFORM_DB("Waveform (dB)"),
    SPECTROGRAM("Spectrogram"),
    MULTI_VIEW("Multi-view")
}

enum class SampleFormatOption(val label: String, val bits: Int) {
    FLOAT_32("32-bit float", 32),
    PCM_24("24-bit PCM", 24),
    PCM_16("16-bit PCM", 16)
}

enum class TimeFormat(val label: String) {
    HH_MM_SS_MS("hh:mm:ss + milliseconds"),
    SECONDS("seconds"),
    SAMPLES("samples"),
    HH_MM_SS_FRAMES("hh:mm:ss + film frames (24 fps)"),
    BEATS_AND_MEASURES("beats and measures")
}

enum class SnapMode(val label: String) {
    OFF("Off"),
    NEAREST("Nearest"),
    PRIOR("Prior")
}

data class EnvelopePoint(
    val timeSec: Double,
    val gain: Float
)

data class TrackLabel(
    val id: Long,
    val startSec: Double,
    val endSec: Double,
    val text: String
)

data class AudioTrackData(
    val id: Long,
    val name: String,
    val isStereo: Boolean,
    val sampleRate: Int,
    val left: FloatArray,
    val right: FloatArray? = null,
    val offsetSamples: Long = 0L,
    val gainDb: Float = 0.0f,
    val pan: Float = 0.0f,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val viewMode: TrackViewMode = TrackViewMode.WAVEFORM,
    val heightDp: Float = 136f,
    val isSelected: Boolean = true,
    val isMinimized: Boolean = false,
    val envelopePoints: List<EnvelopePoint> = emptyList(),
    val sampleFormat: SampleFormatOption = SampleFormatOption.FLOAT_32
) {
    val durationSec: Double
        get() = (offsetSamples + left.size).toDouble() / sampleRate.coerceAtLeast(1)

    fun copyTrack(
        name: String = this.name,
        isStereo: Boolean = this.isStereo,
        sampleRate: Int = this.sampleRate,
        left: FloatArray = this.left,
        right: FloatArray? = this.right,
        offsetSamples: Long = this.offsetSamples,
        gainDb: Float = this.gainDb,
        pan: Float = this.pan,
        isMuted: Boolean = this.isMuted,
        isSolo: Boolean = this.isSolo,
        viewMode: TrackViewMode = this.viewMode,
        heightDp: Float = this.heightDp,
        isSelected: Boolean = this.isSelected,
        isMinimized: Boolean = this.isMinimized,
        envelopePoints: List<EnvelopePoint> = this.envelopePoints,
        sampleFormat: SampleFormatOption = this.sampleFormat
    ) = AudioTrackData(
        id = id,
        name = name,
        isStereo = isStereo,
        sampleRate = sampleRate,
        left = left,
        right = right,
        offsetSamples = offsetSamples,
        gainDb = gainDb,
        pan = pan,
        isMuted = isMuted,
        isSolo = isSolo,
        viewMode = viewMode,
        heightDp = heightDp,
        isSelected = isSelected,
        isMinimized = isMinimized,
        envelopePoints = envelopePoints,
        sampleFormat = sampleFormat
    )
}

data class LabelTrackData(
    val id: Long,
    val name: String = "Label Track",
    val labels: List<TrackLabel> = emptyList(),
    val heightDp: Float = 54f,
    val isSelected: Boolean = false
)

data class MetadataTags(
    val artistName: String = "",
    val trackTitle: String = "",
    val albumTitle: String = "",
    val trackNumber: String = "",
    val year: String = "",
    val genre: String = "",
    val comments: String = "",
    val extra: Map<String, String> = emptyMap()
)

data class ProjectSnapshot(
    val tracks: List<AudioTrackData>,
    val labelTracks: List<LabelTrackData>,
    val projectRate: Int,
    val selectionStartSec: Double,
    val selectionEndSec: Double,
    val metadata: MetadataTags
)

data class HistoryEntry(
    val id: Int,
    val actionName: String,
    val memoryKb: Int,
    val snapshot: ProjectSnapshot
)

data class ClipboardData(
    val left: FloatArray,
    val right: FloatArray?,
    val isStereo: Boolean,
    val sampleRate: Int
)

data class MeterLevels(
    val leftPeakDb: Float = -60f,
    val rightPeakDb: Float = -60f,
    val leftRmsDb: Float = -60f,
    val rightRmsDb: Float = -60f,
    val clipped: Boolean = false
)

data class ToolbarVisibility(
    val transport: Boolean = true,
    val tools: Boolean = true,
    val recordingMeter: Boolean = true,
    val playbackMeter: Boolean = true,
    val edit: Boolean = true,
    val audioSetup: Boolean = true,
    val playAtSpeed: Boolean = true,
    val spectralSelection: Boolean = false,
    val selection: Boolean = true,
    val snapping: Boolean = true
)

enum class ExportAudioFormat(val label: String, val extension: String) {
    WAV("WAV (Microsoft)", "wav"),
    M4A_AAC("M4A (AAC)", "m4a"),
    AIFF("AIFF (Apple/SGI)", "aiff"),
    RAW_PCM("Other uncompressed (RAW PCM)", "raw")
}

data class ShortcutEntry(
    val command: String,
    val category: String,
    val keyCombination: String
)

fun defaultWindowsShortcuts(): List<ShortcutEntry> = listOf(
    ShortcutEntry("New", "File", "Ctrl+N"),
    ShortcutEntry("Open...", "File", "Ctrl+O"),
    ShortcutEntry("Close", "File", "Ctrl+W"),
    ShortcutEntry("Save Project", "File", "Ctrl+S"),
    ShortcutEntry("Save Project As...", "File", "Ctrl+Shift+S"),
    ShortcutEntry("Export Audio...", "File", "Ctrl+Shift+E"),
    ShortcutEntry("Import Audio...", "File", "Ctrl+Shift+I"),
    ShortcutEntry("Undo", "Edit", "Ctrl+Z"),
    ShortcutEntry("Redo", "Edit", "Ctrl+Y"),
    ShortcutEntry("Cut", "Edit", "Ctrl+X"),
    ShortcutEntry("Delete", "Edit", "Ctrl+K"),
    ShortcutEntry("Copy", "Edit", "Ctrl+C"),
    ShortcutEntry("Paste", "Edit", "Ctrl+V"),
    ShortcutEntry("Duplicate", "Edit", "Ctrl+D"),
    ShortcutEntry("Split", "Edit", "Ctrl+I"),
    ShortcutEntry("Split New", "Edit", "Ctrl+Alt+I"),
    ShortcutEntry("Join", "Edit", "Ctrl+J"),
    ShortcutEntry("Silence Audio", "Edit", "Ctrl+L"),
    ShortcutEntry("Trim Audio", "Edit", "Ctrl+T"),
    ShortcutEntry("Edit Metadata...", "Edit", "Ctrl+Shift+M"),
    ShortcutEntry("Preferences...", "Edit", "Ctrl+P"),
    ShortcutEntry("Select All", "Select", "Ctrl+A"),
    ShortcutEntry("Select None", "Select", "Ctrl+Shift+A"),
    ShortcutEntry("Zoom In", "View", "Ctrl+1"),
    ShortcutEntry("Zoom Normal", "View", "Ctrl+2"),
    ShortcutEntry("Zoom Out", "View", "Ctrl+3"),
    ShortcutEntry("Zoom to Selection", "View", "Ctrl+E"),
    ShortcutEntry("Fit to Width", "View", "Ctrl+F"),
    ShortcutEntry("Fit Vertically", "View", "Ctrl+Shift+F"),
    ShortcutEntry("Show Clipping", "View", "Alt+V"),
    ShortcutEntry("History...", "View", "Ctrl+Shift+H"),
    ShortcutEntry("Mixer Board...", "View", "Ctrl+Shift+B"),
    ShortcutEntry("Play / Stop", "Transport", "Space"),
    ShortcutEntry("Pause", "Transport", "P"),
    ShortcutEntry("Record", "Transport", "R"),
    ShortcutEntry("Record New Track", "Transport", "Shift+R"),
    ShortcutEntry("Loop On/Off", "Transport", "L"),
    ShortcutEntry("Skip to Start", "Transport", "Home"),
    ShortcutEntry("Skip to End", "Transport", "End"),
    ShortcutEntry("Add New Mono Track", "Tracks", "Ctrl+Shift+N"),
    ShortcutEntry("Add New Stereo Track", "Tracks", "Ctrl+Shift+T"),
    ShortcutEntry("Mix and Render", "Tracks", "Ctrl+Shift+M"),
    ShortcutEntry("Add Label at Selection", "Tracks", "Ctrl+B"),
    ShortcutEntry("Selection Tool", "Tools", "F1"),
    ShortcutEntry("Envelope Tool", "Tools", "F2"),
    ShortcutEntry("Draw Tool", "Tools", "F3"),
    ShortcutEntry("Zoom Tool", "Tools", "F4"),
    ShortcutEntry("Multi-Tool", "Tools", "F6"),
    ShortcutEntry("Repeat Last Effect", "Effect", "Ctrl+R")
)
