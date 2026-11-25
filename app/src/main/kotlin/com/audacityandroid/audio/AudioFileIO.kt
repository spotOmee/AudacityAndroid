package com.audacityandroid.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.provider.OpenableColumns
import com.audacityandroid.model.AudioTrackData
import com.audacityandroid.model.ExportAudioFormat
import com.audacityandroid.model.SampleFormatOption
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min

data class DecodedAudio(
    val name: String,
    val sampleRate: Int,
    val isStereo: Boolean,
    val left: FloatArray,
    val right: FloatArray?
)

data class ImportRawParams(
    val bitsPerSample: Int = 16,
    val isFloat: Boolean = false,
    val isBigEndian: Boolean = false,
    val channels: Int = 1,
    val startOffsetBytes: Int = 0,
    val sampleRate: Int = 44100
)

object AudioFileIO {

    fun queryDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: "Imported Audio"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Audio"
    }

    fun importUri(context: Context, uri: Uri): DecodedAudio {
        val displayName = queryDisplayName(context, uri)
        val ext = displayName.substringAfterLast('.', "").lowercase()
        if (ext == "wav" || ext == "wave") {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val wav = tryReadWav(input, displayName)
                if (wav != null) return wav
            }
        }
        return decodeViaMediaCodec(context, uri, displayName)
    }

    fun importRawUri(context: Context, uri: Uri, params: ImportRawParams): DecodedAudio {
        val displayName = queryDisplayName(context, uri)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: ByteArray(0)
        val start = params.startOffsetBytes.coerceIn(0, bytes.size)
        val raw = bytes.copyOfRange(start, bytes.size)
        val bytesPerSample = (params.bitsPerSample / 8).coerceIn(1, 4)
        val frameBytes = bytesPerSample * params.channels.coerceIn(1, 2)
        val frames = raw.size / frameBytes
        val left = FloatArray(frames)
        val right = if (params.channels >= 2) FloatArray(frames) else null

        val bb = ByteBuffer.wrap(raw).order(
            if (params.isBigEndian) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN
        )

        for (i in 0 until frames) {
            left[i] = readSampleFromBuffer(bb, params.bitsPerSample, params.isFloat)
            if (right != null) {
                right[i] = readSampleFromBuffer(bb, params.bitsPerSample, params.isFloat)
            }
        }
        return DecodedAudio(
            name = displayName.substringBeforeLast('.'),
            sampleRate = params.sampleRate,
            isStereo = params.channels >= 2,
            left = left,
            right = right
        )
    }

    private fun readSampleFromBuffer(bb: ByteBuffer, bits: Int, isFloat: Boolean): Float {
        if (bb.remaining() < bits / 8) return 0f
        return when {
            isFloat && bits == 32 -> bb.float.coerceIn(-1f, 1f)
            bits == 8 -> ((bb.get().toInt() and 0xFF) - 128) / 128f
            bits == 16 -> bb.short / 32768f
            bits == 24 -> {
                val b0 = bb.get().toInt() and 0xFF
                val b1 = bb.get().toInt() and 0xFF
                val b2 = bb.get().toInt() and 0xFF
                val raw = if (bb.order() == ByteOrder.LITTLE_ENDIAN) {
                    (b0 or (b1 shl 8) or (b2 shl 16))
                } else {
                    ((b0 shl 16) or (b1 shl 8) or b2)
                }
                val signed = if (raw and 0x800000 != 0) raw or -0x1000000 else raw
                signed / 8388608f
            }
            bits == 32 -> bb.int / 2147483648f
            else -> 0f
        }
    }

    private fun tryReadWav(input: InputStream, name: String): DecodedAudio? {
        val bytes = input.readBytes()
        if (bytes.size < 44) return null
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes[0].toInt().toChar() != 'R' || bytes[1].toInt().toChar() != 'I' ||
            bytes[2].toInt().toChar() != 'F' || bytes[3].toInt().toChar() != 'F'
        ) return null

        var pos = 12
        var audioFormat = 1
        var channels = 1
        var sampleRate = 44100
        var bitsPerSample = 16
        var dataStart = -1
        var dataSize = 0

        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4)
            val chunkSize = bb.getInt(pos + 4)
            pos += 8
            if (id == "fmt " && chunkSize >= 16 && pos + chunkSize <= bytes.size) {
                audioFormat = bb.getShort(pos).toInt() and 0xFFFF
                channels = (bb.getShort(pos + 2).toInt() and 0xFFFF).coerceIn(1, 2)
                sampleRate = bb.getInt(pos + 4).coerceIn(8000, 192000)
                bitsPerSample = bb.getShort(pos + 14).toInt() and 0xFFFF
            } else if (id == "data") {
                dataStart = pos
                dataSize = min(chunkSize, bytes.size - pos)
                break
            }
            pos += chunkSize + (chunkSize and 1)
        }
        if (dataStart < 0 || (audioFormat != 1 && audioFormat != 3)) return null

        val isFloat = audioFormat == 3
        val bytesPerSample = (bitsPerSample / 8).coerceIn(1, 4)
        val frameCount = dataSize / (bytesPerSample * channels)
        val left = FloatArray(frameCount)
        val right = if (channels >= 2) FloatArray(frameCount) else null
        val dataBuf = ByteBuffer.wrap(bytes, dataStart, dataSize).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until frameCount) {
            left[i] = readSampleFromBuffer(dataBuf, bitsPerSample, isFloat)
            if (right != null) {
                right[i] = readSampleFromBuffer(dataBuf, bitsPerSample, isFloat)
            }
        }
        return DecodedAudio(
            name = name.substringBeforeLast('.'),
            sampleRate = sampleRate,
            isStereo = channels >= 2,
            left = left,
            right = right
        )
    }

    private fun decodeViaMediaCodec(context: Context, uri: Uri, displayName: String): DecodedAudio {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = f
                break
            }
        }
        if (trackIndex < 0 || format == null) {
            extractor.release()
            throw IllegalArgumentException("No audio track found in $displayName")
        }

        extractor.selectTrack(trackIndex)
        val mime = format.getString(MediaFormat.KEY_MIME)!!
        var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val pcmOut = ByteArrayOutputStream()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        try {
            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(buf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)!!
                    if (info.size > 0) {
                        val chunk = ByteArray(info.size)
                        outBuf.position(info.offset)
                        outBuf.get(chunk)
                        pcmOut.write(chunk)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val newFmt = codec.outputFormat
                    if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
                    }
                }
            }
        } finally {
            codec.stop()
            codec.release()
            extractor.release()
        }

        val rawBytes = pcmOut.toByteArray()
        val frames = rawBytes.size / (2 * channels)
        val bb = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN)
        val left = FloatArray(frames)
        val right = if (channels >= 2) FloatArray(frames) else null
        for (i in 0 until frames) {
            left[i] = bb.short / 32768f
            if (right != null) {
                right[i] = bb.short / 32768f
            }
        }
        return DecodedAudio(
            name = displayName.substringBeforeLast('.'),
            sampleRate = sampleRate,
            isStereo = channels >= 2,
            left = left,
            right = right
        )
    }

    fun mixDownTracks(
        tracks: List<AudioTrackData>,
        projectRate: Int,
        stereo: Boolean,
        startSec: Double = 0.0,
        endSec: Double? = null
    ): Pair<FloatArray, FloatArray?> {
        if (tracks.isEmpty()) return FloatArray(0) to null
        val anySolo = tracks.any { it.isSolo }
        val active = tracks.filter { if (anySolo) it.isSolo else !it.isMuted }
        val maxEnd = endSec ?: tracks.maxOf { it.durationSec }
        val startFrame = (startSec * projectRate).toInt().coerceAtLeast(0)
        val endFrame = (maxEnd * projectRate).toInt().coerceAtLeast(startFrame)
        val totalFrames = (endFrame - startFrame).coerceAtLeast(0)
        val outL = FloatArray(totalFrames)
        val outR = if (stereo) FloatArray(totalFrames) else null

        for (t in active) {
            val gain = Math.pow(10.0, (t.gainDb / 20.0)).toFloat()
            val panL = 1f - max(0f, t.pan)
            val panR = 1f + min(0f, t.pan)
            for (f in 0 until totalFrames) {
                val sec = (startFrame + f).toDouble() / projectRate
                val srcPos = (sec * t.sampleRate) - t.offsetSamples
                val i0 = srcPos.toInt()
                if (i0 in t.left.indices) {
                    val sL = t.left[i0]
                    val sR = if (t.isStereo && t.right != null && i0 in t.right.indices) t.right[i0] else sL
                    if (outR != null) {
                        outL[f] += sL * gain * panL
                        outR[f] += sR * gain * panR
                    } else {
                        outL[f] += 0.5f * (sL + sR) * gain
                    }
                }
            }
        }

        for (i in 0 until totalFrames) {
            outL[i] = outL[i].coerceIn(-1f, 1f)
            if (outR != null) outR[i] = outR[i].coerceIn(-1f, 1f)
        }
        return outL to outR
    }

    fun exportToUri(
        context: Context,
        uri: Uri,
        format: ExportAudioFormat,
        sampleFormat: SampleFormatOption,
        sampleRate: Int,
        left: FloatArray,
        right: FloatArray?
    ) {
        when (format) {
            ExportAudioFormat.WAV -> {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    writeWav(out, sampleRate, sampleFormat, left, right)
                }
            }
            ExportAudioFormat.RAW_PCM -> {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    writeRawPcm(out, sampleFormat, left, right, bigEndian = false)
                }
            }
            ExportAudioFormat.AIFF -> {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    writeAiff(out, sampleRate, left, right)
                }
            }
            ExportAudioFormat.M4A_AAC -> {
                val tempFile = File(context.cacheDir, "export_temp_${System.currentTimeMillis()}.m4a")
                try {
                    encodeAacToFile(tempFile, sampleRate, left, right)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        tempFile.inputStream().use { it.copyTo(out) }
                    }
                } finally {
                    tempFile.delete()
                }
            }
        }
    }

    private fun writeWav(
        out: OutputStream,
        sampleRate: Int,
        sampleFormat: SampleFormatOption,
        left: FloatArray,
        right: FloatArray?
    ) {
        val channels = if (right != null) 2 else 1
        val bits = sampleFormat.bits
        val bytesPerSample = bits / 8
        val dataSize = left.size * channels * bytesPerSample
        val isFloat = sampleFormat == SampleFormatOption.FLOAT_32
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(if (isFloat) 3 else 1)
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(sampleRate * channels * bytesPerSample)
        header.putShort((channels * bytesPerSample).toShort())
        header.putShort(bits.toShort())
        header.put("data".toByteArray())
        header.putInt(dataSize)
        out.write(header.array())

        writeRawPcm(out, sampleFormat, left, right, bigEndian = false)
    }

    private fun writeRawPcm(
        out: OutputStream,
        sampleFormat: SampleFormatOption,
        left: FloatArray,
        right: FloatArray?,
        bigEndian: Boolean
    ) {
        val channels = if (right != null) 2 else 1
        val bytesPerSample = sampleFormat.bits / 8
        val chunkFrames = 4096
        val bb = ByteBuffer.allocate(chunkFrames * channels * bytesPerSample)
            .order(if (bigEndian) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN)

        var pos = 0
        while (pos < left.size) {
            bb.clear()
            val end = min(pos + chunkFrames, left.size)
            for (i in pos until end) {
                putSample(bb, left[i], sampleFormat)
                if (right != null) {
                    putSample(bb, right[i], sampleFormat)
                }
            }
            out.write(bb.array(), 0, bb.position())
            pos = end
        }
    }

    private fun putSample(bb: ByteBuffer, s: Float, fmt: SampleFormatOption) {
        val clamped = s.coerceIn(-1f, 1f)
        when (fmt) {
            SampleFormatOption.FLOAT_32 -> bb.putFloat(clamped)
            SampleFormatOption.PCM_16 -> bb.putShort((clamped * 32767f).toInt().toShort())
            SampleFormatOption.PCM_24 -> {
                val v = (clamped * 8388607f).toInt()
                if (bb.order() == ByteOrder.LITTLE_ENDIAN) {
                    bb.put((v and 0xFF).toByte())
                    bb.put(((v shr 8) and 0xFF).toByte())
                    bb.put(((v shr 16) and 0xFF).toByte())
                } else {
                    bb.put(((v shr 16) and 0xFF).toByte())
                    bb.put(((v shr 8) and 0xFF).toByte())
                    bb.put((v and 0xFF).toByte())
                }
            }
        }
    }

    private fun writeAiff(out: OutputStream, sampleRate: Int, left: FloatArray, right: FloatArray?) {
        val channels = if (right != null) 2 else 1
        val frames = left.size
        val ssndDataSize = frames * channels * 2
        val dos = DataOutputStream(out)
        dos.writeBytes("FORM")
        dos.writeInt(4 + 26 + 16 + ssndDataSize)
        dos.writeBytes("AIFF")
        dos.writeBytes("COMM")
        dos.writeInt(18)
        dos.writeShort(channels)
        dos.writeInt(frames)
        dos.writeShort(16)
        // 80-bit IEEE 754 extended sampleRate
        writeExtended80(dos, sampleRate.toDouble())
        dos.writeBytes("SSND")
        dos.writeInt(ssndDataSize + 8)
        dos.writeInt(0)
        dos.writeInt(0)
        writeRawPcm(out, SampleFormatOption.PCM_16, left, right, bigEndian = true)
    }

    private fun writeExtended80(dos: DataOutputStream, value: Double) {
        val bits = java.lang.Double.doubleToRawLongBits(value)
        val sign = ((bits ushr 63) and 1L).toInt()
        val exp = (((bits ushr 52) and 0x7FFL) - 1023 + 16383).toInt()
        val mantissa = ((bits and 0xFFFFFFFFFFFFFL) shl 11) or (1L shl 63)
        dos.writeShort((sign shl 15) or exp)
        dos.writeLong(mantissa)
    }

    private fun encodeAacToFile(outFile: File, sampleRate: Int, left: FloatArray, right: FloatArray?) {
        val channels = if (right != null) 2 else 1
        val mime = MediaFormat.MIMETYPE_AUDIO_AAC
        val format = MediaFormat.createAudioFormat(mime, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val codec = MediaCodec.createEncoderByType(mime)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false

        val totalFrames = left.size
        var framePos = 0
        var inputDone = false
        var outputDone = false
        val info = MediaCodec.BufferInfo()

        try {
            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        buf.clear()
                        if (framePos >= totalFrames) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val maxFrames = buf.remaining() / (2 * channels)
                            val count = min(maxFrames, totalFrames - framePos)
                            buf.order(ByteOrder.LITTLE_ENDIAN)
                            for (i in 0 until count) {
                                val idx = framePos + i
                                buf.putShort((left[idx].coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                                if (right != null) {
                                    buf.putShort((right[idx].coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                                }
                            }
                            val ptsUs = (framePos.toLong() * 1_000_000L) / sampleRate
                            codec.queueInputBuffer(inIdx, 0, count * 2 * channels, ptsUs, 0)
                            framePos += count
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    trackIndex = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxerStarted = true
                } else if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)!!
                    if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && muxerStarted) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        muxer.writeSampleData(trackIndex, outBuf, info)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                }
            }
        } finally {
            codec.stop()
            codec.release()
            if (muxerStarted) {
                muxer.stop()
            }
            muxer.release()
        }
    }
}
