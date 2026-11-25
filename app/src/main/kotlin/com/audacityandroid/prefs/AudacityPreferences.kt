package com.audacityandroid.prefs

import android.content.Context
import com.audacityandroid.model.AudacityThemeMode
import com.audacityandroid.model.SampleFormatOption
import com.audacityandroid.model.TrackViewMode

enum class PrefsCategory(val title: String, val parent: String? = null) {
    DEVICES("Audio Settings"),
    PLAYBACK("Playback"),
    RECORDING("Recording"),
    MIDI("MIDI Devices"),
    QUALITY("Quality"),
    INTERFACE("Interface"),
    TRACKS("Tracks"),
    TRACK_BEHAVIORS("Track Behaviors", "Tracks"),
    SPECTROGRAMS("Spectrograms", "Tracks"),
    IMPORT_EXPORT("Import / Export"),
    EXTENDED_IMPORT("Extended Import", "Import / Export"),
    DIRECTORIES("Directories"),
    WARNINGS("Warnings"),
    EFFECTS("Effects"),
    KEYBOARD("Keyboard"),
    MOUSE("Mouse"),
    MODULES("Modules"),
    APPLICATION("Application")
}

data class AudacityPrefsState(
    // Devices (Audio Settings)
    val audioHost: String = "AAudio / Android AudioTrack",
    val playbackDevice: String = "Default Output (Speaker / Headphones)",
    val recordingDevice: String = "Default Input (Built-in Microphone)",
    val recordingChannels: Int = 1,
    val bufferLengthMs: Int = 100,
    val latencyCompensationMs: Float = -130.0f,

    // Playback
    val shortSeekSec: Float = 1.0f,
    val longSeekSec: Float = 15.0f,
    val effectsPreviewSec: Float = 6.0f,
    val cutPreviewBeforeSec: Float = 2.0f,
    val cutPreviewAfterSec: Float = 1.0f,
    val variSpeedPlay: Boolean = true,
    val microFades: Boolean = false,

    // Recording
    val overdubEnabled: Boolean = true,
    val softwarePlaythrough: Boolean = false,
    val soundActivatedRecording: Boolean = false,
    val soundActivationLevelDb: Float = -50.0f,
    val detectDropouts: Boolean = true,
    val recordOnNewTrack: Boolean = false,
    val punchAndRollPreRollSec: Float = 5.0f,

    // MIDI Devices
    val midiHost: String = "Android MIDI API",
    val midiPlaybackDevice: String = "None",
    val midiRecordingDevice: String = "None",
    val midiSynthLatencyMs: Int = 5,

    // Quality
    val defaultSampleRate: Int = 44100,
    val defaultSampleFormat: SampleFormatOption = SampleFormatOption.FLOAT_32,
    val realtimeSrcQuality: String = "Medium Quality",
    val realtimeDither: String = "None",
    val highQualitySrcQuality: String = "Best Quality (Slowest)",
    val highQualityDither: String = "Shaped",

    // Interface
    val language: String = "System (English)",
    val theme: AudacityThemeMode = AudacityThemeMode.DARK,
    val meterDbRange: Int = -60,
    val showSplashScreen: Boolean = false,
    val showExtraMenus: Boolean = true,
    val beepOnLongOp: Boolean = false,
    val retainsSelectionOnUndo: Boolean = true,
    val toolbarScalePct: Int = 100,
    val showClipping: Boolean = false,

    // Tracks
    val defaultTrackViewMode: TrackViewMode = TrackViewMode.WAVEFORM,
    val defaultWaveformScale: String = "Linear (dB off)",
    val autoFitTrackHeight: Boolean = false,
    val showTrackNameOverlay: Boolean = true,
    val selectAllIfNone: Boolean = true,
    val scrollWheelZoom: Boolean = true,
    val pinnedPlayHead: Boolean = false,
    val displaySamplesAs: String = "Connect dots",

    // Track Behaviors
    val autoScrollWhilePlaying: Boolean = true,
    val soloBehavior: String = "Simple",
    val editingClipMovesOthers: Boolean = false,
    val cutCopyRetainsSplitLines: Boolean = true,
    val typeToCreateLabel: Boolean = true,
    val enableCutLines: Boolean = false,
    val showStereoAsSingle: Boolean = true,
    val dragGridSnap: Boolean = false,

    // Spectrograms
    val specScale: String = "Linear",
    val specMinFreqHz: Int = 0,
    val specMaxFreqHz: Int = 8000,
    val specGainDb: Int = 20,
    val specRangeDb: Int = 80,
    val specFreqGainDbDec: Int = 0,
    val specAlgorithm: String = "Frequencies",
    val specWindowSize: Int = 1024,
    val specWindowType: Int = 3, // Hann
    val specZeroPadding: Int = 1,
    val specColorScheme: String = "Color",
    val specEnableSpectralSelection: Boolean = true,

    // Import / Export
    val importMusicCopyMode: String = "Make a copy of uncompressed audio files before editing (safer)",
    val exportMixdownMode: String = "Always mix all tracks down to Stereo or Mono channel(s)",
    val showMetadataBeforeExport: Boolean = true,
    val normalizeOnExport: Boolean = false,
    val ignoreLabelTrackOnExport: Boolean = false,

    // Extended Import
    val extImportAttemptAll: Boolean = true,
    val extImportRules: List<Pair<String, String>> = listOf(
        "*.wav" to "WAV / PCM Decoder",
        "*.aif;*.aiff" to "AIFF Decoder",
        "*.mp3" to "Android MediaCodec MP3",
        "*.m4a;*.aac" to "Android MediaCodec AAC",
        "*.ogg;*.opus" to "Android MediaCodec Vorbis/Opus",
        "*.flac" to "Android MediaCodec FLAC"
    ),

    // Directories
    val tempDirectoryPath: String = "/data/user/0/com.audacityandroid/cache/audacity_temp",
    val autoSaveIntervalMin: Int = 2,
    val audioCacheInRam: Boolean = false,

    // Warnings
    val warnSaveEmptyProject: Boolean = true,
    val warnSavingProject: Boolean = true,
    val warnImportingUncompressed: Boolean = false,
    val warnMixingDownOnExport: Boolean = true,
    val warnLowDiskSpace: Boolean = true,

    // Effects
    val enableBuiltinEffects: Boolean = true,
    val enableRealtimeEffects: Boolean = true,
    val enableLadspaVstPlaceholder: Boolean = false,
    val sortEffectsBy: String = "Name",
    val groupEffectsByType: Boolean = true,
    val showEffectPresets: Boolean = true,

    // Modules
    val modScriptPipe: String = "Ask",
    val modNyqBench: String = "Disabled",
    val modOpenVino: String = "Disabled",

    // Application
    val checkForUpdates: Boolean = false,
    val sendAnonymousCrashReports: Boolean = false,
    val showRulerBeatsAndMeasures: Boolean = false,
    val tempoBpm: Double = 120.0
)

object AudacityPrefsRepository {
    private const val PREF_NAME = "audacity_windows_prefs"

    fun load(context: Context): AudacityPrefsState {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val def = AudacityPrefsState(tempDirectoryPath = "${context.cacheDir.absolutePath}/audacity_temp")
        return def.copy(
            audioHost = sp.getString("audioHost", def.audioHost) ?: def.audioHost,
            recordingChannels = sp.getInt("recordingChannels", def.recordingChannels),
            bufferLengthMs = sp.getInt("bufferLengthMs", def.bufferLengthMs),
            latencyCompensationMs = sp.getFloat("latencyCompensationMs", def.latencyCompensationMs),
            shortSeekSec = sp.getFloat("shortSeekSec", def.shortSeekSec),
            longSeekSec = sp.getFloat("longSeekSec", def.longSeekSec),
            effectsPreviewSec = sp.getFloat("effectsPreviewSec", def.effectsPreviewSec),
            cutPreviewBeforeSec = sp.getFloat("cutPreviewBeforeSec", def.cutPreviewBeforeSec),
            cutPreviewAfterSec = sp.getFloat("cutPreviewAfterSec", def.cutPreviewAfterSec),
            variSpeedPlay = sp.getBoolean("variSpeedPlay", def.variSpeedPlay),
            microFades = sp.getBoolean("microFades", def.microFades),
            overdubEnabled = sp.getBoolean("overdubEnabled", def.overdubEnabled),
            softwarePlaythrough = sp.getBoolean("softwarePlaythrough", def.softwarePlaythrough),
            soundActivatedRecording = sp.getBoolean("soundActivatedRecording", def.soundActivatedRecording),
            soundActivationLevelDb = sp.getFloat("soundActivationLevelDb", def.soundActivationLevelDb),
            detectDropouts = sp.getBoolean("detectDropouts", def.detectDropouts),
            recordOnNewTrack = sp.getBoolean("recordOnNewTrack", def.recordOnNewTrack),
            defaultSampleRate = sp.getInt("defaultSampleRate", def.defaultSampleRate),
            defaultSampleFormat = SampleFormatOption.entries.getOrElse(
                sp.getInt("defaultSampleFormat", 0)
            ) { SampleFormatOption.FLOAT_32 },
            realtimeSrcQuality = sp.getString("realtimeSrcQuality", def.realtimeSrcQuality) ?: def.realtimeSrcQuality,
            highQualitySrcQuality = sp.getString("highQualitySrcQuality", def.highQualitySrcQuality) ?: def.highQualitySrcQuality,
            highQualityDither = sp.getString("highQualityDither", def.highQualityDither) ?: def.highQualityDither,
            theme = AudacityThemeMode.entries.getOrElse(
                sp.getInt("theme", AudacityThemeMode.DARK.ordinal)
            ) { AudacityThemeMode.DARK },
            meterDbRange = sp.getInt("meterDbRange", def.meterDbRange),
            showExtraMenus = sp.getBoolean("showExtraMenus", def.showExtraMenus),
            retainsSelectionOnUndo = sp.getBoolean("retainsSelectionOnUndo", def.retainsSelectionOnUndo),
            showClipping = sp.getBoolean("showClipping", def.showClipping),
            defaultTrackViewMode = TrackViewMode.entries.getOrElse(
                sp.getInt("defaultTrackViewMode", 0)
            ) { TrackViewMode.WAVEFORM },
            autoFitTrackHeight = sp.getBoolean("autoFitTrackHeight", def.autoFitTrackHeight),
            showTrackNameOverlay = sp.getBoolean("showTrackNameOverlay", def.showTrackNameOverlay),
            selectAllIfNone = sp.getBoolean("selectAllIfNone", def.selectAllIfNone),
            pinnedPlayHead = sp.getBoolean("pinnedPlayHead", def.pinnedPlayHead),
            autoScrollWhilePlaying = sp.getBoolean("autoScrollWhilePlaying", def.autoScrollWhilePlaying),
            soloBehavior = sp.getString("soloBehavior", def.soloBehavior) ?: def.soloBehavior,
            editingClipMovesOthers = sp.getBoolean("editingClipMovesOthers", def.editingClipMovesOthers),
            typeToCreateLabel = sp.getBoolean("typeToCreateLabel", def.typeToCreateLabel),
            specScale = sp.getString("specScale", def.specScale) ?: def.specScale,
            specMinFreqHz = sp.getInt("specMinFreqHz", def.specMinFreqHz),
            specMaxFreqHz = sp.getInt("specMaxFreqHz", def.specMaxFreqHz),
            specGainDb = sp.getInt("specGainDb", def.specGainDb),
            specRangeDb = sp.getInt("specRangeDb", def.specRangeDb),
            specWindowSize = sp.getInt("specWindowSize", def.specWindowSize),
            specWindowType = sp.getInt("specWindowType", def.specWindowType),
            specColorScheme = sp.getString("specColorScheme", def.specColorScheme) ?: def.specColorScheme,
            showMetadataBeforeExport = sp.getBoolean("showMetadataBeforeExport", def.showMetadataBeforeExport),
            normalizeOnExport = sp.getBoolean("normalizeOnExport", def.normalizeOnExport),
            autoSaveIntervalMin = sp.getInt("autoSaveIntervalMin", def.autoSaveIntervalMin),
            warnSavingProject = sp.getBoolean("warnSavingProject", def.warnSavingProject),
            warnMixingDownOnExport = sp.getBoolean("warnMixingDownOnExport", def.warnMixingDownOnExport),
            groupEffectsByType = sp.getBoolean("groupEffectsByType", def.groupEffectsByType),
            tempoBpm = sp.getFloat("tempoBpm", def.tempoBpm.toFloat()).toDouble()
        )
    }

    fun save(context: Context, prefs: AudacityPrefsState) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().apply {
            putString("audioHost", prefs.audioHost)
            putInt("recordingChannels", prefs.recordingChannels)
            putInt("bufferLengthMs", prefs.bufferLengthMs)
            putFloat("latencyCompensationMs", prefs.latencyCompensationMs)
            putFloat("shortSeekSec", prefs.shortSeekSec)
            putFloat("longSeekSec", prefs.longSeekSec)
            putFloat("effectsPreviewSec", prefs.effectsPreviewSec)
            putFloat("cutPreviewBeforeSec", prefs.cutPreviewBeforeSec)
            putFloat("cutPreviewAfterSec", prefs.cutPreviewAfterSec)
            putBoolean("variSpeedPlay", prefs.variSpeedPlay)
            putBoolean("microFades", prefs.microFades)
            putBoolean("overdubEnabled", prefs.overdubEnabled)
            putBoolean("softwarePlaythrough", prefs.softwarePlaythrough)
            putBoolean("soundActivatedRecording", prefs.soundActivatedRecording)
            putFloat("soundActivationLevelDb", prefs.soundActivationLevelDb)
            putBoolean("detectDropouts", prefs.detectDropouts)
            putBoolean("recordOnNewTrack", prefs.recordOnNewTrack)
            putInt("defaultSampleRate", prefs.defaultSampleRate)
            putInt("defaultSampleFormat", prefs.defaultSampleFormat.ordinal)
            putString("realtimeSrcQuality", prefs.realtimeSrcQuality)
            putString("highQualitySrcQuality", prefs.highQualitySrcQuality)
            putString("highQualityDither", prefs.highQualityDither)
            putInt("theme", prefs.theme.ordinal)
            putInt("meterDbRange", prefs.meterDbRange)
            putBoolean("showExtraMenus", prefs.showExtraMenus)
            putBoolean("retainsSelectionOnUndo", prefs.retainsSelectionOnUndo)
            putBoolean("showClipping", prefs.showClipping)
            putInt("defaultTrackViewMode", prefs.defaultTrackViewMode.ordinal)
            putBoolean("autoFitTrackHeight", prefs.autoFitTrackHeight)
            putBoolean("showTrackNameOverlay", prefs.showTrackNameOverlay)
            putBoolean("selectAllIfNone", prefs.selectAllIfNone)
            putBoolean("pinnedPlayHead", prefs.pinnedPlayHead)
            putBoolean("autoScrollWhilePlaying", prefs.autoScrollWhilePlaying)
            putString("soloBehavior", prefs.soloBehavior)
            putBoolean("editingClipMovesOthers", prefs.editingClipMovesOthers)
            putBoolean("typeToCreateLabel", prefs.typeToCreateLabel)
            putString("specScale", prefs.specScale)
            putInt("specMinFreqHz", prefs.specMinFreqHz)
            putInt("specMaxFreqHz", prefs.specMaxFreqHz)
            putInt("specGainDb", prefs.specGainDb)
            putInt("specRangeDb", prefs.specRangeDb)
            putInt("specWindowSize", prefs.specWindowSize)
            putInt("specWindowType", prefs.specWindowType)
            putString("specColorScheme", prefs.specColorScheme)
            putBoolean("showMetadataBeforeExport", prefs.showMetadataBeforeExport)
            putBoolean("normalizeOnExport", prefs.normalizeOnExport)
            putInt("autoSaveIntervalMin", prefs.autoSaveIntervalMin)
            putBoolean("warnSavingProject", prefs.warnSavingProject)
            putBoolean("warnMixingDownOnExport", prefs.warnMixingDownOnExport)
            putBoolean("groupEffectsByType", prefs.groupEffectsByType)
            putFloat("tempoBpm", prefs.tempoBpm.toFloat())
            apply()
        }
    }
}
