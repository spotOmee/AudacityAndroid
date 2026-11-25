package com.audacityandroid.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import com.audacityandroid.model.AudioTrackData
import com.audacityandroid.model.EnvelopePoint
import com.audacityandroid.model.MeterLevels
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

class AudioEngine {
    @Volatile
    var isPlaying: Boolean = false
        private set

    @Volatile
    var isPaused: Boolean = false
        private set

    @Volatile
    var isRecording: Boolean = false
        private set

    @Volatile
    var isMonitoring: Boolean = false
        private set

    @Volatile
    var masterOutputGain: Float = 1.0f

    @Volatile
    var playbackSpeed: Float = 1.0f

    @Volatile
    var loopEnabled: Boolean = false

    private var playThread: Thread? = null
    private var recordThread: Thread? = null
    private var monitorThread: Thread? = null

    private fun dbToLinear(db: Float): Float = 10.0f.pow(db / 20.0f)
    private fun linearToDb(lin: Float): Float = (20.0f * log10(max(lin, 1e-6f))).coerceIn(-60f, 0f)

    private fun interpolateEnvelope(points: List<EnvelopePoint>, timeSec: Double): Float {
        if (points.isEmpty()) return 1.0f
        if (points.size == 1) return points[0].gain
        if (timeSec <= points.first().timeSec) return points.first().gain
        if (timeSec >= points.last().timeSec) return points.last().gain
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            if (timeSec in a.timeSec..b.timeSec) {
                val span = (b.timeSec - a.timeSec).coerceAtLeast(1e-6)
                val t = ((timeSec - a.timeSec) / span).toFloat()
                return a.gain + (b.gain - a.gain) * t
            }
        }
        return 1.0f
    }

    fun startPlayback(
        tracks: List<AudioTrackData>,
        projectRate: Int,
        startSec: Double,
        endSec: Double?,
        loopStartSec: Double,
        loopEndSec: Double,
        onPositionUpdate: (Double) -> Unit,
        onMeterUpdate: (MeterLevels) -> Unit,
        onFinished: () -> Unit
    ) {
        stopPlayback()
        if (tracks.isEmpty()) {
            onFinished()
            return
        }

        val anySolo = tracks.any { it.isSolo }
        val activeTracks = tracks.filter { t ->
            if (anySolo) t.isSolo else !t.isMuted
        }

        val maxEndSec = endSec ?: tracks.maxOfOrNull { it.durationSec } ?: 0.0
        if (maxEndSec <= startSec && !loopEnabled) {
            onFinished()
            return
        }

        isPlaying = true
        isPaused = false

        playThread = thread(name = "AudacityPlayback", priority = Thread.MAX_PRIORITY) {
            val minBufBytes = AudioTrack.getMinBufferSize(
                projectRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_FLOAT
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .setSampleRate(projectRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val framesPerChunk = 1024
            val outBuffer = FloatArray(framesPerChunk * 2)
            var currentPosSec = startSec

            try {
                track.play()
                while (isPlaying) {
                    if (isPaused) {
                        onMeterUpdate(MeterLevels())
                        Thread.sleep(25)
                        continue
                    }

                    val speed = playbackSpeed.coerceIn(0.1f, 3.0f)
                    val effectiveLoopStart = if (loopEndSec > loopStartSec) loopStartSec else 0.0
                    val effectiveLoopEnd = if (loopEndSec > loopStartSec) loopEndSec else maxEndSec

                    var peakL = 0f
                    var peakR = 0f
                    var sumSqL = 0.0
                    var sumSqR = 0.0
                    var clipped = false
                    var framesWritten = 0

                    for (f in 0 until framesPerChunk) {
                        if (loopEnabled && effectiveLoopEnd > effectiveLoopStart && currentPosSec >= effectiveLoopEnd) {
                            currentPosSec = effectiveLoopStart
                        } else if (!loopEnabled && currentPosSec >= maxEndSec) {
                            break
                        }

                        var mixL = 0f
                        var mixR = 0f

                        for (t in activeTracks) {
                            val relSec = currentPosSec - (t.offsetSamples.toDouble() / t.sampleRate)
                            if (relSec >= 0.0) {
                                val srcPos = relSec * t.sampleRate
                                val idx0 = srcPos.toInt()
                                if (idx0 in t.left.indices) {
                                    val idx1 = min(idx0 + 1, t.left.lastIndex)
                                    val frac = (srcPos - idx0).toFloat()
                                    val sL = t.left[idx0] * (1f - frac) + t.left[idx1] * frac
                                    val sR = if (t.isStereo && t.right != null && idx0 in t.right.indices) {
                                        val r1 = min(idx0 + 1, t.right.lastIndex)
                                        t.right[idx0] * (1f - frac) + t.right[r1] * frac
                                    } else sL

                                    val env = if (t.envelopePoints.isNotEmpty()) {
                                        interpolateEnvelope(t.envelopePoints, currentPosSec)
                                    } else 1f
                                    val trackGain = dbToLinear(t.gainDb) * env
                                    val panL = (1f - max(0f, t.pan))
                                    val panR = (1f + min(0f, t.pan))

                                    mixL += sL * trackGain * panL
                                    mixR += sR * trackGain * panR
                                }
                            }
                        }

                        mixL *= masterOutputGain
                        mixR *= masterOutputGain
                        if (abs(mixL) > 1.0f || abs(mixR) > 1.0f) clipped = true
                        val clampedL = mixL.coerceIn(-1f, 1f)
                        val clampedR = mixR.coerceIn(-1f, 1f)

                        outBuffer[f * 2] = clampedL
                        outBuffer[f * 2 + 1] = clampedR

                        peakL = max(peakL, abs(clampedL))
                        peakR = max(peakR, abs(clampedR))
                        sumSqL += (clampedL * clampedL).toDouble()
                        sumSqR += (clampedR * clampedR).toDouble()

                        currentPosSec += speed.toDouble() / projectRate.toDouble()
                        framesWritten++
                    }

                    if (framesWritten > 0) {
                        track.write(outBuffer, 0, framesWritten * 2, AudioTrack.WRITE_BLOCKING)
                        val rmsL = sqrt(sumSqL / framesWritten).toFloat()
                        val rmsR = sqrt(sumSqR / framesWritten).toFloat()
                        onPositionUpdate(currentPosSec)
                        onMeterUpdate(
                            MeterLevels(
                                leftPeakDb = linearToDb(peakL),
                                rightPeakDb = linearToDb(peakR),
                                leftRmsDb = linearToDb(rmsL),
                                rightRmsDb = linearToDb(rmsR),
                                clipped = clipped
                            )
                        )
                    } else {
                        break
                    }
                }
            } catch (_: Throwable) {
            } finally {
                isPlaying = false
                isPaused = false
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
                onMeterUpdate(MeterLevels())
                onFinished()
            }
        }
    }

    fun playPreviewSamples(
        samples: FloatArray,
        sampleRate: Int,
        onFinished: () -> Unit
    ) {
        stopPlayback()
        if (samples.isEmpty()) {
            onFinished()
            return
        }
        val previewTrack = AudioTrackData(
            id = -999L,
            name = "Preview",
            isStereo = false,
            sampleRate = sampleRate,
            left = samples
        )
        startPlayback(
            tracks = listOf(previewTrack),
            projectRate = sampleRate,
            startSec = 0.0,
            endSec = samples.size.toDouble() / sampleRate,
            loopStartSec = 0.0,
            loopEndSec = 0.0,
            onPositionUpdate = {},
            onMeterUpdate = {},
            onFinished = onFinished
        )
    }

    fun togglePause() {
        if (isPlaying || isRecording) {
            isPaused = !isPaused
        }
    }

    fun stopPlayback() {
        isPlaying = false
        isPaused = false
        try {
            playThread?.join(250)
        } catch (_: Throwable) {
        }
        playThread = null
    }

    @SuppressLint("MissingPermission")
    fun startRecording(
        sampleRate: Int,
        channels: Int,
        soundActivated: Boolean,
        activationLevelDb: Float,
        onSamplesCaptured: (FloatArray, FloatArray?) -> Unit,
        onMeterUpdate: (MeterLevels) -> Unit,
        onFinished: (FloatArray, FloatArray?) -> Unit
    ) {
        stopRecording()
        stopMonitoring()
        isRecording = true
        isPaused = false

        recordThread = thread(name = "AudacityRecording", priority = Thread.MAX_PRIORITY) {
            val chMask = if (channels >= 2) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
            val minBytes = AudioRecord.getMinBufferSize(
                sampleRate,
                chMask,
                AudioFormat.ENCODING_PCM_FLOAT
            ).coerceAtLeast(4096)

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                chMask,
                AudioFormat.ENCODING_PCM_FLOAT,
                minBytes * 2
            )

            val chunkSize = 1024 * (if (channels >= 2) 2 else 1)
            val buf = FloatArray(chunkSize)
            val leftOut = ArrayList<Float>(sampleRate * 4)
            val rightOut = if (channels >= 2) ArrayList<Float>(sampleRate * 4) else null

            try {
                recorder.startRecording()
                while (isRecording) {
                    if (isPaused) {
                        onMeterUpdate(MeterLevels())
                        Thread.sleep(25)
                        continue
                    }

                    val read = recorder.read(buf, 0, chunkSize, AudioRecord.READ_BLOCKING)
                    if (read > 0) {
                        var peakL = 0f
                        var peakR = 0f
                        var sumL = 0.0
                        var sumR = 0.0
                        var clipped = false

                        val frames = if (channels >= 2) read / 2 else read
                        val chunkL = FloatArray(frames)
                        val chunkR = if (channels >= 2) FloatArray(frames) else null

                        for (i in 0 until frames) {
                            val sL = if (channels >= 2) buf[i * 2] else buf[i]
                            val sR = if (channels >= 2) buf[i * 2 + 1] else sL
                            chunkL[i] = sL
                            chunkR?.set(i, sR)
                            if (abs(sL) >= 0.995f || abs(sR) >= 0.995f) clipped = true
                            peakL = max(peakL, abs(sL))
                            peakR = max(peakR, abs(sR))
                            sumL += (sL * sL).toDouble()
                            sumR += (sR * sR).toDouble()
                        }

                        val peakDbL = linearToDb(peakL)
                        val peakDbR = linearToDb(peakR)
                        onMeterUpdate(
                            MeterLevels(
                                leftPeakDb = peakDbL,
                                rightPeakDb = peakDbR,
                                leftRmsDb = linearToDb(sqrt(sumL / max(1, frames)).toFloat()),
                                rightRmsDb = linearToDb(sqrt(sumR / max(1, frames)).toFloat()),
                                clipped = clipped
                            )
                        )

                        val passGate = !soundActivated || max(peakDbL, peakDbR) >= activationLevelDb
                        if (passGate) {
                            for (v in chunkL) leftOut.add(v)
                            if (rightOut != null && chunkR != null) {
                                for (v in chunkR) rightOut.add(v)
                            }
                            onSamplesCaptured(chunkL, chunkR)
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                isRecording = false
                isPaused = false
                try {
                    recorder.stop()
                    recorder.release()
                } catch (_: Throwable) {
                }
                onMeterUpdate(MeterLevels())
                val finalL = leftOut.toFloatArray()
                val finalR = rightOut?.toFloatArray()
                onFinished(finalL, finalR)
            }
        }
    }

    fun stopRecording() {
        isRecording = false
        isPaused = false
        try {
            recordThread?.join(300)
        } catch (_: Throwable) {
        }
        recordThread = null
    }

    @SuppressLint("MissingPermission")
    fun startInputMonitoring(
        sampleRate: Int,
        onMeterUpdate: (MeterLevels) -> Unit
    ) {
        if (isRecording || isMonitoring) return
        isMonitoring = true
        monitorThread = thread(name = "AudacityInputMonitor") {
            val minBytes = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_FLOAT
            ).coerceAtLeast(2048)
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_FLOAT,
                minBytes
            )
            val buf = FloatArray(512)
            try {
                recorder.startRecording()
                while (isMonitoring && !isRecording) {
                    val read = recorder.read(buf, 0, buf.size, AudioRecord.READ_BLOCKING)
                    if (read > 0) {
                        var peak = 0f
                        var sum = 0.0
                        for (i in 0 until read) {
                            val a = abs(buf[i])
                            if (a > peak) peak = a
                            sum += (a * a).toDouble()
                        }
                        val peakDb = linearToDb(peak)
                        val rmsDb = linearToDb(sqrt(sum / read).toFloat())
                        onMeterUpdate(
                            MeterLevels(
                                leftPeakDb = peakDb,
                                rightPeakDb = peakDb,
                                leftRmsDb = rmsDb,
                                rightRmsDb = rmsDb,
                                clipped = peak >= 0.995f
                            )
                        )
                    }
                }
            } catch (_: Throwable) {
            } finally {
                isMonitoring = false
                try {
                    recorder.stop()
                    recorder.release()
                } catch (_: Throwable) {
                }
                onMeterUpdate(MeterLevels())
            }
        }
    }

    fun stopMonitoring() {
        isMonitoring = false
        try {
            monitorThread?.join(200)
        } catch (_: Throwable) {
        }
        monitorThread = null
    }
}
