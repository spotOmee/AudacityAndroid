package com.audacityandroid.state

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.audacityandroid.audio.AudioEngine
import com.audacityandroid.audio.AudioFileIO
import com.audacityandroid.audio.ImportRawParams
import com.audacityandroid.dsp.NativeDsp
import com.audacityandroid.model.*
import com.audacityandroid.prefs.AudacityPrefsRepository
import com.audacityandroid.prefs.AudacityPrefsState
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

sealed class ActiveDialog {
    data object None : ActiveDialog()
    data class Preferences(val initialCategory: com.audacityandroid.prefs.PrefsCategory = com.audacityandroid.prefs.PrefsCategory.DEVICES) : ActiveDialog()
    data object MetadataEditor : ActiveDialog()
    data object HistoryWindow : ActiveDialog()
    data object MixerBoard : ActiveDialog()
    data object ExportAudio : ActiveDialog()
    data object AboutAudacity : ActiveDialog()
    data class RenameTrack(val trackId: Long) : ActiveDialog()
    data class TrackRate(val trackId: Long) : ActiveDialog()
    data class AddLabel(val startSec: Double, val endSec: Double) : ActiveDialog()
    data class EditLabel(val trackId: Long, val labelId: Long) : ActiveDialog()
    data class ImportRaw(val uri: Uri) : ActiveDialog()

    // Generators
    data object GenTone : ActiveDialog()
    data object GenChirp : ActiveDialog()
    data object GenNoise : ActiveDialog()
    data object GenSilence : ActiveDialog()
    data object GenRhythm : ActiveDialog()
    data object GenPluck : ActiveDialog()

    // Effects
    data object EffAmplify : ActiveDialog()
    data object EffNormalize : ActiveDialog()
    data object EffCompressor : ActiveDialog()
    data object EffLimiter : ActiveDialog()
    data object EffBassTreble : ActiveDialog()
    data object EffGraphicEq : ActiveDialog()
    data object EffNoiseReduction : ActiveDialog()
    data object EffEcho : ActiveDialog()
    data object EffReverb : ActiveDialog()
    data object EffPhaser : ActiveDialog()
    data object EffWahwah : ActiveDialog()
    data object EffDistortion : ActiveDialog()
    data object EffChangeSpeed : ActiveDialog()
    data object EffChangePitch : ActiveDialog()
    data object EffChangeTempo : ActiveDialog()
    data object EffTruncateSilence : ActiveDialog()
    data object EffClickRemoval : ActiveDialog()

    // Analyzers
    data object AnalyzePlotSpectrum : ActiveDialog()
    data object AnalyzeContrast : ActiveDialog()
    data object AnalyzeFindClipping : ActiveDialog()
    data object AnalyzeSilenceFinder : ActiveDialog()
    data class MessageModal(val title: String, val body: String) : ActiveDialog()
}

class AudacityStateStore(private val context: Context) {
    val audioEngine = AudioEngine()

    var prefs by mutableStateOf(AudacityPrefsRepository.load(context))
        private set

    var projectName by mutableStateOf("Untitled")
    var projectRate by mutableIntStateOf(prefs.defaultSampleRate)
    var metadata by mutableStateOf(MetadataTags())

    val tracks = mutableStateListOf<AudioTrackData>()
    val labelTracks = mutableStateListOf<LabelTrackData>()
    val history = mutableStateListOf<HistoryEntry>()
    var historyIndex by mutableIntStateOf(-1)
        private set

    var activeTool by mutableStateOf(AudacityTool.SELECTION)
    var snapMode by mutableStateOf(SnapMode.OFF)
    var timeFormat by mutableStateOf(TimeFormat.HH_MM_SS_MS)
    var toolbarVisibility by mutableStateOf(ToolbarVisibility())

    var selectionStartSec by mutableDoubleStateOf(0.0)
    var selectionEndSec by mutableDoubleStateOf(0.0)
    var audioPositionSec by mutableDoubleStateOf(0.0)
    var loopEnabled by mutableStateOf(false)
    var loopStartSec by mutableDoubleStateOf(0.0)
    var loopEndSec by mutableDoubleStateOf(0.0)
    var syncLockEnabled by mutableStateOf(false)

    var zoomPxPerSec by mutableDoubleStateOf(110.0)
    var scrollSec by mutableDoubleStateOf(0.0)
    var spectralCenterHz by mutableDoubleStateOf(2000.0)
    var spectralBandwidthHz by mutableDoubleStateOf(1000.0)

    var isPlaying by mutableStateOf(false)
    var isPaused by mutableStateOf(false)
    var isRecording by mutableStateOf(false)
    var isMonitoring by mutableStateOf(false)
    var playbackSpeed by mutableFloatStateOf(1.0f)
    var playbackVolume by mutableFloatStateOf(1.0f)
    var recordingGain by mutableFloatStateOf(1.0f)

    var outputMeter by mutableStateOf(MeterLevels())
    var inputMeter by mutableStateOf(MeterLevels())
    var statusMessage by mutableStateOf("Stopped.")
    var activeDialog by mutableStateOf<ActiveDialog>(ActiveDialog.None)

    var clipboard by mutableStateOf<ClipboardData?>(null)
    var noiseProfile by mutableStateOf<FloatArray?>(null)
    var lastEffectAction: (() -> Unit)? = null
    var lastEffectName by mutableStateOf<String?>(null)

    private var nextId = 1L
    private var recordingTrackId: Long? = null
    private val recBufferL = ArrayList<Float>()
    private val recBufferR = ArrayList<Float>()

    init {
        pushHistory("Created new project")
    }

    private fun allocateId(): Long = nextId++

    fun updatePreferences(newPrefs: AudacityPrefsState) {
        prefs = newPrefs
        AudacityPrefsRepository.save(context, newPrefs)
        statusMessage = "Preferences saved."
    }

    fun pushHistory(actionName: String) {
        while (history.size > historyIndex + 1) {
            history.removeAt(history.lastIndex)
        }
        if (history.size >= 25) {
            history.removeAt(0)
            historyIndex--
        }
        val clonedTracks = tracks.map { t ->
            t.copyTrack(
                left = t.left.copyOf(),
                right = t.right?.copyOf(),
                envelopePoints = t.envelopePoints.toList()
            )
        }
        val clonedLabels = labelTracks.map { lt ->
            lt.copy(labels = lt.labels.toList())
        }
        val memKb = clonedTracks.sumOf { (it.left.size + (it.right?.size ?: 0)) * 4 / 1024 }
        history.add(
            HistoryEntry(
                id = history.size + 1,
                actionName = actionName,
                memoryKb = memKb,
                snapshot = ProjectSnapshot(
                    tracks = clonedTracks,
                    labelTracks = clonedLabels,
                    projectRate = projectRate,
                    selectionStartSec = selectionStartSec,
                    selectionEndSec = selectionEndSec,
                    metadata = metadata
                )
            )
        )
        historyIndex = history.lastIndex
    }

    fun jumpToHistory(index: Int) {
        if (index !in history.indices) return
        stopAllAudio()
        val snap = history[index].snapshot
        tracks.clear()
        tracks.addAll(snap.tracks.map {
            it.copyTrack(left = it.left.copyOf(), right = it.right?.copyOf())
        })
        labelTracks.clear()
        labelTracks.addAll(snap.labelTracks.map { it.copy(labels = it.labels.toList()) })
        projectRate = snap.projectRate
        if (prefs.retainsSelectionOnUndo) {
            selectionStartSec = snap.selectionStartSec
            selectionEndSec = snap.selectionEndSec
        }
        metadata = snap.metadata
        historyIndex = index
        statusMessage = "History: ${history[index].actionName}"
    }

    fun canUndo(): Boolean = historyIndex > 0
    fun canRedo(): Boolean = historyIndex < history.lastIndex

    fun undo() {
        if (canUndo()) jumpToHistory(historyIndex - 1)
    }

    fun redo() {
        if (canRedo()) jumpToHistory(historyIndex + 1)
    }

    fun newProject() {
        stopAllAudio()
        tracks.clear()
        labelTracks.clear()
        history.clear()
        historyIndex = -1
        projectName = "Untitled"
        projectRate = prefs.defaultSampleRate
        selectionStartSec = 0.0
        selectionEndSec = 0.0
        audioPositionSec = 0.0
        scrollSec = 0.0
        metadata = MetadataTags()
        pushHistory("Created new project")
        statusMessage = "New project created."
    }

    fun totalDurationSec(): Double {
        val tDur = tracks.maxOfOrNull { it.durationSec } ?: 0.0
        val lDur = labelTracks.flatMap { it.labels }.maxOfOrNull { it.endSec } ?: 0.0
        return max(tDur, lDur)
    }

    fun selectedTracks(): List<AudioTrackData> {
        val sel = tracks.filter { it.isSelected }
        return if (sel.isNotEmpty()) sel else tracks.toList()
    }

    fun resolveSampleRange(track: AudioTrackData): IntRange {
        val len = track.left.size
        if (len == 0) return 0 until 0
        val hasSel = selectionEndSec > selectionStartSec + 1e-5
        if (!hasSel) {
            return if (prefs.selectAllIfNone) 0 until len else 0 until 0
        }
        val trackOffsetSec = track.offsetSamples.toDouble() / track.sampleRate
        val s = (((selectionStartSec - trackOffsetSec) * track.sampleRate).toInt()).coerceIn(0, len)
        val e = (((selectionEndSec - trackOffsetSec) * track.sampleRate).toInt()).coerceIn(s, len)
        return s until e
    }

    fun getPrimarySelectionSamples(): FloatArray {
        val t = selectedTracks().firstOrNull() ?: return FloatArray(0)
        val r = resolveSampleRange(t)
        if (r.isEmpty()) return FloatArray(0)
        return t.left.copyOfRange(r.first, r.last + 1)
    }

    // --- Transport ---

    fun playOrStop() {
        if (isPlaying || isRecording) {
            stopAllAudio()
        } else {
            startPlayback()
        }
    }

    fun startPlayback(cutPreview: Boolean = false) {
        if (tracks.isEmpty()) {
            statusMessage = "No audio tracks to play."
            return
        }
        stopAllAudio()
        val hasRange = selectionEndSec > selectionStartSec + 0.005
        val start = if (cutPreview) {
            (selectionStartSec - prefs.cutPreviewBeforeSec).coerceAtLeast(0.0)
        } else {
            selectionStartSec.coerceAtLeast(0.0)
        }
        val end = when {
            cutPreview -> (selectionEndSec + prefs.cutPreviewAfterSec)
            hasRange -> selectionEndSec
            else -> totalDurationSec()
        }
        audioEngine.loopEnabled = loopEnabled
        audioEngine.playbackSpeed = playbackSpeed
        audioEngine.masterOutputGain = playbackVolume
        isPlaying = true
        isPaused = false
        statusMessage = "Playing..."

        audioEngine.startPlayback(
            tracks = tracks.toList(),
            projectRate = projectRate,
            startSec = start,
            endSec = end,
            loopStartSec = if (loopEndSec > loopStartSec) loopStartSec else start,
            loopEndSec = if (loopEndSec > loopStartSec) loopEndSec else end,
            onPositionUpdate = { pos ->
                audioPositionSec = pos
            },
            onMeterUpdate = { m ->
                outputMeter = m
            },
            onFinished = {
                isPlaying = false
                isPaused = false
                outputMeter = MeterLevels()
                statusMessage = "Stopped."
            }
        )
    }

    fun togglePause() {
        if (!isPlaying && !isRecording) return
        audioEngine.togglePause()
        isPaused = audioEngine.isPaused
        statusMessage = if (isPaused) "Paused." else if (isRecording) "Recording..." else "Playing..."
    }

    fun stopAllAudio() {
        audioEngine.stopPlayback()
        audioEngine.stopRecording()
        audioEngine.stopMonitoring()
        isPlaying = false
        isPaused = false
        isRecording = false
        isMonitoring = false
        outputMeter = MeterLevels()
        inputMeter = MeterLevels()
        statusMessage = "Stopped."
    }

    fun skipToStart() {
        selectionStartSec = 0.0
        selectionEndSec = 0.0
        audioPositionSec = 0.0
        scrollSec = 0.0
    }

    fun skipToEnd() {
        val end = totalDurationSec()
        selectionStartSec = end
        selectionEndSec = end
        audioPositionSec = end
    }

    fun toggleLoop() {
        loopEnabled = !loopEnabled
        audioEngine.loopEnabled = loopEnabled
        if (loopEnabled && selectionEndSec > selectionStartSec) {
            loopStartSec = selectionStartSec
            loopEndSec = selectionEndSec
        }
    }

    fun toggleMonitorInput() {
        if (isRecording) return
        if (isMonitoring) {
            audioEngine.stopMonitoring()
            isMonitoring = false
            inputMeter = MeterLevels()
        } else {
            isMonitoring = true
            audioEngine.startInputMonitoring(projectRate) { m ->
                inputMeter = m
            }
        }
    }

    fun startRecording(forceNewTrack: Boolean = false) {
        if (isRecording) {
            stopAllAudio()
            return
        }
        stopAllAudio()
        val channels = prefs.recordingChannels.coerceIn(1, 2)
        val newTrackId = allocateId()
        recordingTrackId = newTrackId
        recBufferL.clear()
        recBufferR.clear()

        val initialTrack = AudioTrackData(
            id = newTrackId,
            name = "Audio Track ${tracks.size + 1}",
            isStereo = channels >= 2,
            sampleRate = projectRate,
            left = FloatArray(0),
            right = if (channels >= 2) FloatArray(0) else null,
            viewMode = prefs.defaultTrackViewMode
        )
        tracks.forEachIndexed { idx, t -> tracks[idx] = t.copyTrack(isSelected = false) }
        tracks.add(initialTrack)

        isRecording = true
        isPaused = false
        statusMessage = "Recording (${channels}ch @ $projectRate Hz)..."

        if (prefs.overdubEnabled && tracks.size > 1) {
            val existingTracks = tracks.filter { it.id != newTrackId }
            audioEngine.startPlayback(
                tracks = existingTracks,
                projectRate = projectRate,
                startSec = 0.0,
                endSec = null,
                loopStartSec = 0.0,
                loopEndSec = 0.0,
                onPositionUpdate = {},
                onMeterUpdate = { m -> outputMeter = m },
                onFinished = {}
            )
        }

        audioEngine.startRecording(
            sampleRate = projectRate,
            channels = channels,
            soundActivated = prefs.soundActivatedRecording,
            activationLevelDb = prefs.soundActivationLevelDb,
            onSamplesCaptured = { chunkL, chunkR ->
                synchronized(recBufferL) {
                    for (v in chunkL) recBufferL.add((v * recordingGain).coerceIn(-1f, 1f))
                    if (chunkR != null) {
                        for (v in chunkR) recBufferR.add((v * recordingGain).coerceIn(-1f, 1f))
                    }
                    val idx = tracks.indexOfFirst { it.id == newTrackId }
                    if (idx >= 0) {
                        val snapL = recBufferL.toFloatArray()
                        val snapR = if (channels >= 2) recBufferR.toFloatArray() else null
                        tracks[idx] = tracks[idx].copyTrack(left = snapL, right = snapR)
                        audioPositionSec = snapL.size.toDouble() / projectRate
                    }
                }
            },
            onMeterUpdate = { m -> inputMeter = m },
            onFinished = { finalL, finalR ->
                audioEngine.stopPlayback()
                isRecording = false
                isPlaying = false
                val idx = tracks.indexOfFirst { it.id == newTrackId }
                if (idx >= 0 && finalL.isNotEmpty()) {
                    val gL = FloatArray(finalL.size) { (finalL[it] * recordingGain).coerceIn(-1f, 1f) }
                    val gR = finalR?.let { r -> FloatArray(r.size) { (r[it] * recordingGain).coerceIn(-1f, 1f) } }
                    tracks[idx] = tracks[idx].copyTrack(left = gL, right = gR)
                    pushHistory("Recorded ${gL.size / projectRate}s audio")
                } else if (idx >= 0) {
                    tracks.removeAt(idx)
                }
                statusMessage = "Recording finished."
            }
        )
    }

    // --- Track Operations ---

    fun addEmptyTrack(stereo: Boolean) {
        val track = AudioTrackData(
            id = allocateId(),
            name = if (stereo) "Stereo Track ${tracks.size + 1}" else "Audio Track ${tracks.size + 1}",
            isStereo = stereo,
            sampleRate = projectRate,
            left = FloatArray(0),
            right = if (stereo) FloatArray(0) else null,
            viewMode = prefs.defaultTrackViewMode
        )
        tracks.add(track)
        pushHistory("Added ${if (stereo) "Stereo" else "Mono"} Track")
    }

    fun addLabelTrack() {
        labelTracks.add(LabelTrackData(id = allocateId(), name = "Label Track ${labelTracks.size + 1}"))
        pushHistory("Added Label Track")
    }

    fun addLabel(startSec: Double, endSec: Double, text: String) {
        if (labelTracks.isEmpty()) {
            labelTracks.add(LabelTrackData(id = allocateId(), name = "Label Track"))
        }
        val lt = labelTracks[0]
        val newLabel = TrackLabel(
            id = allocateId(),
            startSec = min(startSec, endSec),
            endSec = max(startSec, endSec),
            text = text.ifBlank { "Label" }
        )
        labelTracks[0] = lt.copy(labels = (lt.labels + newLabel).sortedBy { it.startSec })
        pushHistory("Added Label '${newLabel.text}'")
    }

    fun updateLabel(trackId: Long, labelId: Long, newText: String) {
        val idx = labelTracks.indexOfFirst { it.id == trackId }
        if (idx < 0) return
        val lt = labelTracks[idx]
        labelTracks[idx] = lt.copy(
            labels = lt.labels.map { if (it.id == labelId) it.copy(text = newText) else it }
        )
        pushHistory("Edited Label")
    }

    fun deleteLabel(trackId: Long, labelId: Long) {
        val idx = labelTracks.indexOfFirst { it.id == trackId }
        if (idx < 0) return
        val lt = labelTracks[idx]
        labelTracks[idx] = lt.copy(labels = lt.labels.filterNot { it.id == labelId })
        pushHistory("Deleted Label")
    }

    fun removeTrack(trackId: Long) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx >= 0) {
            val name = tracks[idx].name
            tracks.removeAt(idx)
            pushHistory("Removed Track '$name'")
        }
    }

    fun removeLabelTrack(trackId: Long) {
        val idx = labelTracks.indexOfFirst { it.id == trackId }
        if (idx >= 0) {
            labelTracks.removeAt(idx)
            pushHistory("Removed Label Track")
        }
    }

    fun selectTrack(trackId: Long, additive: Boolean = false) {
        for (i in tracks.indices) {
            val t = tracks[i]
            val sel = if (additive) (if (t.id == trackId) !t.isSelected else t.isSelected) else (t.id == trackId)
            tracks[i] = t.copyTrack(isSelected = sel)
        }
    }

    fun toggleMute(trackId: Long) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx >= 0) {
            tracks[idx] = tracks[idx].copyTrack(isMuted = !tracks[idx].isMuted)
        }
    }

    fun toggleSolo(trackId: Long) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx >= 0) {
            val newSolo = !tracks[idx].isSolo
            if (prefs.soloBehavior == "Simple") {
                for (i in tracks.indices) {
                    tracks[i] = tracks[i].copyTrack(isSolo = if (i == idx) newSolo else false)
                }
            } else {
                tracks[idx] = tracks[idx].copyTrack(isSolo = newSolo)
            }
        }
    }

    fun setTrackGain(trackId: Long, gainDb: Float) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx >= 0) {
            tracks[idx] = tracks[idx].copyTrack(gainDb = gainDb.coerceIn(-36f, 36f))
        }
    }

    fun setTrackPan(trackId: Long, pan: Float) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx >= 0) {
            tracks[idx] = tracks[idx].copyTrack(pan = pan.coerceIn(-1f, 1f))
        }
    }

    fun setTrackViewMode(trackId: Long, mode: TrackViewMode) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx >= 0) {
            tracks[idx] = tracks[idx].copyTrack(viewMode = mode)
        }
    }

    fun resizeTrackHeight(trackId: Long, deltaDp: Float) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx >= 0) {
            val newH = (tracks[idx].heightDp + deltaDp).coerceIn(72f, 380f)
            tracks[idx] = tracks[idx].copyTrack(heightDp = newH)
        }
    }

    fun renameTrack(trackId: Long, newName: String) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx >= 0 && newName.isNotBlank()) {
            tracks[idx] = tracks[idx].copyTrack(name = newName.trim())
            pushHistory("Renamed Track")
        }
    }

    fun moveTrack(trackId: Long, direction: Int) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx < 0) return
        val target = when {
            direction == Int.MIN_VALUE -> 0
            direction == Int.MAX_VALUE -> tracks.lastIndex
            else -> (idx + direction).coerceIn(0, tracks.lastIndex)
        }
        if (target != idx) {
            val item = tracks.removeAt(idx)
            tracks.add(target, item)
            pushHistory("Moved Track '${item.name}'")
        }
    }

    fun splitStereoTrack(trackId: Long, toMono: Boolean) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx < 0) return
        val t = tracks[idx]
        if (!t.isStereo || t.right == null) return
        val leftTrack = t.copyTrack(
            name = "${t.name} (L)",
            isStereo = false,
            right = null,
            pan = if (toMono) 0f else -1f
        )
        val rightTrack = AudioTrackData(
            id = allocateId(),
            name = "${t.name} (R)",
            isStereo = false,
            sampleRate = t.sampleRate,
            left = t.right.copyOf(),
            right = null,
            offsetSamples = t.offsetSamples,
            gainDb = t.gainDb,
            pan = if (toMono) 0f else 1f,
            viewMode = t.viewMode
        )
        tracks[idx] = leftTrack
        tracks.add(idx + 1, rightTrack)
        pushHistory(if (toMono) "Split Stereo to Mono" else "Split Stereo Track")
    }

    fun swapStereoChannels(trackId: Long) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx < 0) return
        val t = tracks[idx]
        if (!t.isStereo || t.right == null) return
        tracks[idx] = t.copyTrack(left = t.right, right = t.left)
        pushHistory("Swapped Stereo Channels")
    }

    fun makeStereoTrack(firstTrackId: Long) {
        val idx = tracks.indexOfFirst { it.id == firstTrackId }
        if (idx < 0 || idx + 1 >= tracks.size) return
        val a = tracks[idx]
        val b = tracks[idx + 1]
        if (a.isStereo || b.isStereo) return
        val maxLen = max(a.left.size, b.left.size)
        val l = FloatArray(maxLen).also { a.left.copyInto(it) }
        val r = FloatArray(maxLen).also { b.left.copyInto(it) }
        tracks[idx] = a.copyTrack(isStereo = true, left = l, right = r, pan = 0f)
        tracks.removeAt(idx + 1)
        pushHistory("Make Stereo Track")
    }

    fun mixAndRender(toNewTrack: Boolean) {
        if (tracks.isEmpty()) return
        val sel = selectedTracks()
        val isStereo = sel.any { it.isStereo || abs(it.pan) > 0.01f }
        val (outL, outR) = AudioFileIO.mixDownTracks(sel, projectRate, isStereo)
        val newTrack = AudioTrackData(
            id = allocateId(),
            name = "Mix",
            isStereo = isStereo,
            sampleRate = projectRate,
            left = outL,
            right = outR,
            viewMode = prefs.defaultTrackViewMode
        )
        if (!toNewTrack) {
            val selectedIds = sel.map { it.id }.toSet()
            tracks.removeAll { it.id in selectedIds }
        }
        tracks.add(newTrack)
        pushHistory(if (toNewTrack) "Mix and Render to New Track" else "Mix and Render")
        statusMessage = "Mixed ${sel.size} track(s)."
    }

    fun resampleTrack(trackId: Long, newRate: Int) {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx < 0 || newRate <= 0) return
        val t = tracks[idx]
        if (t.sampleRate == newRate) return
        val factor = t.sampleRate.toFloat() / newRate.toFloat()
        val newL = NativeDsp.resampleLinear(t.left, factor)
        val newR = t.right?.let { NativeDsp.resampleLinear(it, factor) }
        tracks[idx] = t.copyTrack(sampleRate = newRate, left = newL, right = newR)
        pushHistory("Resampled '${t.name}' to $newRate Hz")
    }

    // --- Edit Operations ---

    fun selectAll() {
        tracks.forEachIndexed { idx, t -> tracks[idx] = t.copyTrack(isSelected = true) }
        selectionStartSec = 0.0
        selectionEndSec = totalDurationSec()
    }

    fun selectNone() {
        selectionEndSec = selectionStartSec
    }

    fun copySelection() {
        val t = selectedTracks().firstOrNull() ?: return
        val r = resolveSampleRange(t)
        if (r.isEmpty()) return
        val l = t.left.copyOfRange(r.first, r.last + 1)
        val rt = t.right?.let { arr ->
            val end = min(r.last + 1, arr.size)
            val start = min(r.first, end)
            arr.copyOfRange(start, end)
        }
        clipboard = ClipboardData(l, rt, t.isStereo, t.sampleRate)
        statusMessage = "Copied ${String.format("%.2f", l.size.toDouble() / t.sampleRate)}s to clipboard."
    }

    fun cutSelection() {
        copySelection()
        deleteSelection(labelAction = "Cut")
    }

    fun deleteSelection(labelAction: String = "Delete") {
        val sel = selectedTracks()
        if (sel.isEmpty()) return
        var changed = false
        for (track in sel) {
            val idx = tracks.indexOfFirst { it.id == track.id }
            if (idx < 0) continue
            val r = resolveSampleRange(track)
            if (r.isEmpty()) continue
            val newL = removeRange(track.left, r)
            val newR = track.right?.let { removeRange(it, r) }
            tracks[idx] = track.copyTrack(left = newL, right = newR)
            changed = true
        }
        if (changed) {
            selectionEndSec = selectionStartSec
            pushHistory(labelAction)
        }
    }

    private fun removeRange(arr: FloatArray, r: IntRange): FloatArray {
        val start = r.first.coerceIn(0, arr.size)
        val end = (r.last + 1).coerceIn(start, arr.size)
        val out = FloatArray(arr.size - (end - start))
        arr.copyInto(out, 0, 0, start)
        arr.copyInto(out, start, end, arr.size)
        return out
    }

    fun pasteAtCursor() {
        val cb = clipboard ?: return
        if (tracks.isEmpty()) {
            addEmptyTrack(cb.isStereo)
        }
        val sel = selectedTracks()
        for (track in sel) {
            val idx = tracks.indexOfFirst { it.id == track.id }
            if (idx < 0) continue
            val r = resolveSampleRange(track)
            val insertPos = if (selectionEndSec > selectionStartSec + 1e-5) {
                r.first
            } else {
                ((selectionStartSec - track.offsetSamples.toDouble() / track.sampleRate) * track.sampleRate)
                    .toInt().coerceIn(0, track.left.size)
            }
            val delEnd = if (selectionEndSec > selectionStartSec + 1e-5) (r.last + 1).coerceIn(insertPos, track.left.size) else insertPos
            val newL = spliceReplace(track.left, insertPos, delEnd, cb.left)
            val newR = if (track.isStereo && track.right != null) {
                spliceReplace(track.right, insertPos, delEnd, cb.right ?: cb.left)
            } else null
            tracks[idx] = track.copyTrack(left = newL, right = newR)
        }
        val pastedSec = cb.left.size.toDouble() / cb.sampleRate
        selectionEndSec = selectionStartSec + pastedSec
        pushHistory("Paste")
    }

    private fun spliceReplace(arr: FloatArray, start: Int, end: Int, insert: FloatArray): FloatArray {
        val s = start.coerceIn(0, arr.size)
        val e = end.coerceIn(s, arr.size)
        val out = FloatArray(s + insert.size + (arr.size - e))
        arr.copyInto(out, 0, 0, s)
        insert.copyInto(out, s)
        arr.copyInto(out, s + insert.size, e, arr.size)
        return out
    }

    fun duplicateSelection() {
        val sel = selectedTracks()
        if (sel.isEmpty()) return
        for (track in sel) {
            val r = resolveSampleRange(track)
            if (r.isEmpty()) continue
            val dupL = track.left.copyOfRange(r.first, r.last + 1)
            val dupR = track.right?.copyOfRange(r.first, min(r.last + 1, track.right.size))
            tracks.add(
                AudioTrackData(
                    id = allocateId(),
                    name = "${track.name} (Duplicate)",
                    isStereo = track.isStereo,
                    sampleRate = track.sampleRate,
                    left = dupL,
                    right = dupR,
                    offsetSamples = track.offsetSamples + r.first,
                    viewMode = track.viewMode
                )
            )
        }
        pushHistory("Duplicate")
    }

    fun trimOutsideSelection() {
        val sel = selectedTracks()
        if (sel.isEmpty() || selectionEndSec <= selectionStartSec) return
        for (track in sel) {
            val idx = tracks.indexOfFirst { it.id == track.id }
            if (idx < 0) continue
            val r = resolveSampleRange(track)
            if (r.isEmpty()) continue
            val newL = track.left.copyOfRange(r.first, r.last + 1)
            val newR = track.right?.copyOfRange(r.first, min(r.last + 1, track.right.size))
            tracks[idx] = track.copyTrack(
                left = newL,
                right = newR,
                offsetSamples = track.offsetSamples + r.first
            )
        }
        pushHistory("Trim Audio")
    }

    fun silenceSelection() {
        val sel = selectedTracks()
        if (sel.isEmpty()) return
        for (track in sel) {
            val idx = tracks.indexOfFirst { it.id == track.id }
            if (idx < 0) continue
            val r = resolveSampleRange(track)
            if (r.isEmpty()) continue
            val newL = track.left.copyOf()
            for (i in r) newL[i] = 0f
            val newR = track.right?.copyOf()?.also { arr ->
                for (i in r.first..min(r.last, arr.lastIndex)) arr[i] = 0f
            }
            tracks[idx] = track.copyTrack(left = newL, right = newR)
        }
        pushHistory("Silence Audio")
    }

    fun splitSelectionToNewTrack() {
        val sel = selectedTracks()
        if (sel.isEmpty() || selectionEndSec <= selectionStartSec) return
        for (track in sel) {
            val idx = tracks.indexOfFirst { it.id == track.id }
            if (idx < 0) continue
            val r = resolveSampleRange(track)
            if (r.isEmpty()) continue
            val cutL = track.left.copyOfRange(r.first, r.last + 1)
            val cutR = track.right?.copyOfRange(r.first, min(r.last + 1, track.right.size))
            val origL = track.left.copyOf()
            for (i in r) origL[i] = 0f
            val origR = track.right?.copyOf()?.also { arr ->
                for (i in r.first..min(r.last, arr.lastIndex)) arr[i] = 0f
            }
            tracks[idx] = track.copyTrack(left = origL, right = origR)
            tracks.add(
                AudioTrackData(
                    id = allocateId(),
                    name = "${track.name} (Split)",
                    isStereo = track.isStereo,
                    sampleRate = track.sampleRate,
                    left = cutL,
                    right = cutR,
                    offsetSamples = track.offsetSamples + r.first,
                    viewMode = track.viewMode
                )
            )
        }
        pushHistory("Split New")
    }

    // --- Zoom ---

    fun zoomIn() {
        zoomPxPerSec = (zoomPxPerSec * 1.6).coerceAtMost(40000.0)
    }

    fun zoomOut() {
        zoomPxPerSec = (zoomPxPerSec / 1.6).coerceAtLeast(4.0)
    }

    fun zoomNormal() {
        zoomPxPerSec = 110.0
    }

    fun fitToWidth(viewportWidthPx: Float) {
        val dur = totalDurationSec().coerceAtLeast(1.0)
        zoomPxPerSec = (viewportWidthPx / dur).coerceIn(4.0, 40000.0)
        scrollSec = 0.0
    }

    fun zoomToSelection(viewportWidthPx: Float) {
        val span = (selectionEndSec - selectionStartSec)
        if (span <= 0.005) return
        zoomPxPerSec = (viewportWidthPx * 0.9 / span).coerceIn(4.0, 40000.0)
        scrollSec = (selectionStartSec - span * 0.05).coerceAtLeast(0.0)
    }

    fun fitVertically(availableHeightDp: Float) {
        if (tracks.isEmpty()) return
        val target = ((availableHeightDp - 24f) / tracks.size).coerceIn(72f, 260f)
        tracks.forEachIndexed { idx, t -> tracks[idx] = t.copyTrack(heightDp = target) }
    }

    // --- Generators ---

    fun insertGeneratedAudio(name: String, generated: FloatArray) {
        if (generated.isEmpty()) return
        val target = selectedTracks().firstOrNull()
        if (target != null) {
            val idx = tracks.indexOfFirst { it.id == target.id }
            val r = resolveSampleRange(target)
            val start = if (selectionEndSec > selectionStartSec + 1e-5) r.first else target.left.size
            val end = if (selectionEndSec > selectionStartSec + 1e-5) (r.last + 1).coerceIn(start, target.left.size) else start
            val newL = spliceReplace(target.left, start, end, generated)
            val newR = if (target.isStereo && target.right != null) {
                spliceReplace(target.right, start, end, generated)
            } else null
            tracks[idx] = target.copyTrack(left = newL, right = newR)
        } else {
            tracks.add(
                AudioTrackData(
                    id = allocateId(),
                    name = name,
                    isStereo = false,
                    sampleRate = projectRate,
                    left = generated,
                    viewMode = prefs.defaultTrackViewMode
                )
            )
        }
        pushHistory("Generate $name")
        statusMessage = "Generated $name (${String.format("%.2f", generated.size.toDouble() / projectRate)}s)."
    }

    // --- Effects Processing Helper ---

    fun applyAudioEffect(
        effectName: String,
        rememberAsLast: Boolean = true,
        transform: (samples: FloatArray, sampleRate: Int) -> FloatArray
    ) {
        val sel = selectedTracks()
        if (sel.isEmpty()) {
            statusMessage = "Select a track first."
            return
        }
        var applied = false
        for (track in sel) {
            val idx = tracks.indexOfFirst { it.id == track.id }
            if (idx < 0) continue
            val r = resolveSampleRange(track)
            if (r.isEmpty()) continue
            val sliceL = track.left.copyOfRange(r.first, r.last + 1)
            val procL = transform(sliceL, track.sampleRate)
            val newL = spliceReplace(track.left, r.first, r.last + 1, procL)
            val newR = track.right?.let { rt ->
                val end = min(r.last + 1, rt.size)
                val start = min(r.first, end)
                val sliceR = rt.copyOfRange(start, end)
                val procR = transform(sliceR, track.sampleRate)
                spliceReplace(rt, start, end, procR)
            }
            tracks[idx] = track.copyTrack(left = newL, right = newR)
            applied = true
        }
        if (applied) {
            if (rememberAsLast) {
                lastEffectName = effectName
                lastEffectAction = { applyAudioEffect(effectName, false, transform) }
            }
            pushHistory("Effect: $effectName")
            statusMessage = "Applied $effectName."
        }
    }

    fun previewAudioEffect(transform: (samples: FloatArray, sampleRate: Int) -> FloatArray) {
        val t = selectedTracks().firstOrNull() ?: return
        val r = resolveSampleRange(t)
        if (r.isEmpty()) return
        val maxPreview = (prefs.effectsPreviewSec * t.sampleRate).toInt().coerceAtLeast(t.sampleRate)
        val end = min(r.last + 1, r.first + maxPreview)
        val slice = t.left.copyOfRange(r.first, end)
        val processed = transform(slice, t.sampleRate)
        audioEngine.playPreviewSamples(processed, t.sampleRate) {
            statusMessage = "Preview finished."
        }
        statusMessage = "Previewing (${prefs.effectsPreviewSec}s)..."
    }

    fun captureNoiseProfile() {
        val selSamples = getPrimarySelectionSamples()
        if (selSamples.size < 256) {
            statusMessage = "Select at least a short region of noise first."
            return
        }
        noiseProfile = NativeDsp.extractNoiseProfile(selSamples, 2048)
        statusMessage = "Noise profile captured (${selSamples.size} samples)."
    }

    fun analyzeFindClipping(startThresh: Int, stopThresh: Int) {
        val t = selectedTracks().firstOrNull() ?: return
        val regions = NativeDsp.findClippingRegions(t.left, startThresh, stopThresh)
        var count = 0
        for (i in 0 until regions.size - 1 step 2) {
            val s = (t.offsetSamples + regions[i]).toDouble() / t.sampleRate
            val e = (t.offsetSamples + regions[i + 1]).toDouble() / t.sampleRate
            addLabel(s, e, "Clip")
            count++
        }
        statusMessage = "Found $count clipped region(s)."
    }

    fun analyzeSilenceFinder(threshDb: Float, minSilenceSec: Float) {
        val t = selectedTracks().firstOrNull() ?: return
        val lin = 10.0f.pow(threshDb / 20f)
        val minSamples = (minSilenceSec * t.sampleRate).toInt().coerceAtLeast(1)
        var runStart = -1
        var count = 0
        for (i in t.left.indices) {
            if (abs(t.left[i]) < lin) {
                if (runStart < 0) runStart = i
            } else if (runStart >= 0) {
                if (i - runStart >= minSamples) {
                    val s = (t.offsetSamples + runStart).toDouble() / t.sampleRate
                    val e = (t.offsetSamples + i).toDouble() / t.sampleRate
                    addLabel(s, e, "Silence ${++count}")
                }
                runStart = -1
            }
        }
        statusMessage = "Silence Finder marked $count region(s)."
    }

    fun computeContrastStats(): Pair<Float, Float> {
        val t = selectedTracks().firstOrNull() ?: return -120f to -120f
        val r = resolveSampleRange(t)
        if (r.isEmpty()) return -120f to -120f
        var sumFg = 0.0
        for (i in r) sumFg += t.left[i] * t.left[i]
        val rmsFg = sqrt(sumFg / (r.last - r.first + 1)).toFloat()
        val fgDb = 20f * kotlin.math.log10(max(rmsFg, 1e-6f))

        var sumBg = 0.0
        var cntBg = 0
        for (i in t.left.indices) {
            if (i !in r) {
                sumBg += t.left[i] * t.left[i]
                cntBg++
            }
        }
        val bgDb = if (cntBg > 0) {
            20f * kotlin.math.log10(max(sqrt(sumBg / cntBg).toFloat(), 1e-6f))
        } else -60f
        return fgDb to bgDb
    }

    // --- File Import / Export / Project Save & Open ---

    fun importAudioFile(uri: Uri) {
        statusMessage = "Importing audio..."
        thread {
            try {
                val decoded = AudioFileIO.importUri(context, uri)
                val track = AudioTrackData(
                    id = allocateId(),
                    name = decoded.name,
                    isStereo = decoded.isStereo,
                    sampleRate = decoded.sampleRate,
                    left = decoded.left,
                    right = decoded.right,
                    viewMode = prefs.defaultTrackViewMode
                )
                if (tracks.isEmpty()) {
                    projectRate = decoded.sampleRate
                    projectName = decoded.name
                }
                tracks.add(track)
                pushHistory("Imported '${decoded.name}'")
                statusMessage = "Imported '${decoded.name}' (${decoded.sampleRate} Hz)."
            } catch (t: Throwable) {
                statusMessage = "Import failed: ${t.message}"
            }
        }
    }

    fun importRawFile(uri: Uri, params: ImportRawParams) {
        statusMessage = "Importing raw data..."
        thread {
            try {
                val decoded = AudioFileIO.importRawUri(context, uri, params)
                tracks.add(
                    AudioTrackData(
                        id = allocateId(),
                        name = decoded.name,
                        isStereo = decoded.isStereo,
                        sampleRate = decoded.sampleRate,
                        left = decoded.left,
                        right = decoded.right,
                        viewMode = prefs.defaultTrackViewMode
                    )
                )
                pushHistory("Imported Raw '${decoded.name}'")
                statusMessage = "Imported raw '${decoded.name}'."
            } catch (t: Throwable) {
                statusMessage = "Raw import failed: ${t.message}"
            }
        }
    }

    fun exportAudioFile(
        uri: Uri,
        format: ExportAudioFormat,
        sampleFormat: SampleFormatOption,
        sampleRate: Int,
        stereo: Boolean,
        selectionOnly: Boolean
    ) {
        statusMessage = "Exporting ${format.label}..."
        thread {
            try {
                val start = if (selectionOnly && selectionEndSec > selectionStartSec) selectionStartSec else 0.0
                val end = if (selectionOnly && selectionEndSec > selectionStartSec) selectionEndSec else null
                val (mixL, mixR) = AudioFileIO.mixDownTracks(tracks.toList(), sampleRate, stereo, start, end)
                if (prefs.normalizeOnExport) {
                    NativeDsp.applyNormalize(mixL, -1.0f, true)
                    if (mixR != null) NativeDsp.applyNormalize(mixR, -1.0f, true)
                }
                AudioFileIO.exportToUri(context, uri, format, sampleFormat, sampleRate, mixL, mixR)
                statusMessage = "Exported ${format.label} (${mixL.size / sampleRate}s)."
            } catch (t: Throwable) {
                statusMessage = "Export failed: ${t.message}"
            }
        }
    }

    fun saveProjectToUri(uri: Uri, nameHint: String? = null) {
        statusMessage = "Saving project..."
        thread {
            try {
                if (!nameHint.isNullOrBlank()) projectName = nameHint.substringBeforeLast('.')
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    ZipOutputStream(out).use { zos ->
                        val manifest = JSONObject().apply {
                            put("projectName", projectName)
                            put("projectRate", projectRate)
                            put("selectionStartSec", selectionStartSec)
                            put("selectionEndSec", selectionEndSec)
                            put("metadata", JSONObject().apply {
                                put("artistName", metadata.artistName)
                                put("trackTitle", metadata.trackTitle)
                                put("albumTitle", metadata.albumTitle)
                                put("trackNumber", metadata.trackNumber)
                                put("year", metadata.year)
                                put("genre", metadata.genre)
                                put("comments", metadata.comments)
                            })
                            val tracksArr = JSONArray()
                            tracks.forEachIndexed { idx, t ->
                                tracksArr.put(JSONObject().apply {
                                    put("name", t.name)
                                    put("isStereo", t.isStereo)
                                    put("sampleRate", t.sampleRate)
                                    put("offsetSamples", t.offsetSamples)
                                    put("gainDb", t.gainDb)
                                    put("pan", t.pan)
                                    put("isMuted", t.isMuted)
                                    put("isSolo", t.isSolo)
                                    put("viewMode", t.viewMode.name)
                                    put("heightDp", t.heightDp)
                                    put("length", t.left.size)
                                    put("dataFile", "track_$idx.f32")
                                })
                            }
                            put("tracks", tracksArr)
                            val labelsArr = JSONArray()
                            labelTracks.forEach { lt ->
                                val lItems = JSONArray()
                                lt.labels.forEach { lb ->
                                    lItems.put(JSONObject().apply {
                                        put("startSec", lb.startSec)
                                        put("endSec", lb.endSec)
                                        put("text", lb.text)
                                    })
                                }
                                labelsArr.put(JSONObject().apply {
                                    put("name", lt.name)
                                    put("labels", lItems)
                                })
                            }
                            put("labelTracks", labelsArr)
                        }
                        zos.putNextEntry(ZipEntry("project.json"))
                        zos.write(manifest.toString(2).toByteArray())
                        zos.closeEntry()

                        tracks.forEachIndexed { idx, t ->
                            zos.putNextEntry(ZipEntry("track_$idx.f32"))
                            val ch = if (t.isStereo && t.right != null) 2 else 1
                            val bb = ByteBuffer.allocate(t.left.size * ch * 4).order(ByteOrder.LITTLE_ENDIAN)
                            for (s in t.left) bb.putFloat(s)
                            if (t.isStereo && t.right != null) {
                                for (s in t.right) bb.putFloat(s)
                            }
                            zos.write(bb.array())
                            zos.closeEntry()
                        }
                    }
                }
                statusMessage = "Saved project '$projectName'."
            } catch (t: Throwable) {
                statusMessage = "Save failed: ${t.message}"
            }
        }
    }

    fun openProjectFromUri(uri: Uri) {
        statusMessage = "Opening project..."
        thread {
            try {
                val entries = HashMap<String, ByteArray>()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    ZipInputStream(input).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            val baos = ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var r = zis.read(buf)
                            while (r > 0) {
                                baos.write(buf, 0, r)
                                r = zis.read(buf)
                            }
                            entries[entry.name] = baos.toByteArray()
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
                val jsonBytes = entries["project.json"] ?: error("Invalid Audacity Android project")
                val root = JSONObject(String(jsonBytes))
                stopAllAudio()
                tracks.clear()
                labelTracks.clear()
                projectName = root.optString("projectName", "Untitled")
                projectRate = root.optInt("projectRate", 44100)
                selectionStartSec = root.optDouble("selectionStartSec", 0.0)
                selectionEndSec = root.optDouble("selectionEndSec", 0.0)
                root.optJSONObject("metadata")?.let { m ->
                    metadata = MetadataTags(
                        artistName = m.optString("artistName"),
                        trackTitle = m.optString("trackTitle"),
                        albumTitle = m.optString("albumTitle"),
                        trackNumber = m.optString("trackNumber"),
                        year = m.optString("year"),
                        genre = m.optString("genre"),
                        comments = m.optString("comments")
                    )
                }
                val tracksArr = root.optJSONArray("tracks") ?: JSONArray()
                for (i in 0 until tracksArr.length()) {
                    val tj = tracksArr.getJSONObject(i)
                    val len = tj.getInt("length")
                    val stereo = tj.getBoolean("isStereo")
                    val raw = entries[tj.getString("dataFile")] ?: ByteArray(0)
                    val bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
                    val left = FloatArray(len) { if (bb.remaining() >= 4) bb.float else 0f }
                    val right = if (stereo) FloatArray(len) { if (bb.remaining() >= 4) bb.float else 0f } else null
                    tracks.add(
                        AudioTrackData(
                            id = allocateId(),
                            name = tj.optString("name", "Audio Track"),
                            isStereo = stereo,
                            sampleRate = tj.optInt("sampleRate", projectRate),
                            left = left,
                            right = right,
                            offsetSamples = tj.optLong("offsetSamples", 0L),
                            gainDb = tj.optDouble("gainDb", 0.0).toFloat(),
                            pan = tj.optDouble("pan", 0.0).toFloat(),
                            isMuted = tj.optBoolean("isMuted", false),
                            isSolo = tj.optBoolean("isSolo", false),
                            viewMode = TrackViewMode.entries.firstOrNull { it.name == tj.optString("viewMode") }
                                ?: TrackViewMode.WAVEFORM,
                            heightDp = tj.optDouble("heightDp", 136.0).toFloat()
                        )
                    )
                }
                val labelsArr = root.optJSONArray("labelTracks") ?: JSONArray()
                for (i in 0 until labelsArr.length()) {
                    val lj = labelsArr.getJSONObject(i)
                    val items = lj.optJSONArray("labels") ?: JSONArray()
                    val list = ArrayList<TrackLabel>()
                    for (j in 0 until items.length()) {
                        val item = items.getJSONObject(j)
                        list.add(
                            TrackLabel(
                                id = allocateId(),
                                startSec = item.getDouble("startSec"),
                                endSec = item.getDouble("endSec"),
                                text = item.getString("text")
                            )
                        )
                    }
                    labelTracks.add(LabelTrackData(id = allocateId(), name = lj.optString("name", "Label Track"), labels = list))
                }
                history.clear()
                historyIndex = -1
                pushHistory("Opened '$projectName'")
                statusMessage = "Opened '$projectName'."
            } catch (t: Throwable) {
                statusMessage = "Open failed: ${t.message}"
            }
        }
    }
}
