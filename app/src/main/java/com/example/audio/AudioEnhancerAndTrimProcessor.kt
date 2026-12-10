package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tanh

data class AudioEnhanceStats(
    val wavBytes: ByteArray,
    val durationMs: Long,
    val estimatedNoiseReductionDb: Int
)

object AudioEnhancerAndTrimProcessor {

    private const val DEFAULT_SAMPLE_RATE = 24_000

    /**
     * Pure-Kotlin DSP chain:
     * 1. 90Hz DC/rumble high-pass filter
     * 2. Adaptive frame-based noise floor estimation + smooth noise gate
     * 3. Warm presence vocal shelf + soft dynamic leveling + peak normalization
     */
    fun enhancePcmSignal(
        input: FloatArray,
        sampleRate: Int,
        noiseCleanStrength: Float = 0.85f,
        clarityStrength: Float = 0.75f
    ): FloatArray {
        if (input.isEmpty()) return input
        val out = input.copyOf()

        // 1. High-pass filter (~90 Hz) removing mic rumble & DC bias
        val rc = 1.0f / (2f * PI.toFloat() * 90f)
        val dt = 1.0f / sampleRate.coerceAtLeast(8_000)
        val alphaHp = rc / (rc + dt)
        var prevX = 0f
        var prevY = 0f
        for (i in out.indices) {
            val x = out[i]
            val y = alphaHp * (prevY + x - prevX)
            prevX = x
            prevY = y
            out[i] = y
        }

        // 2. Adaptive noise floor & smooth gate
        if (noiseCleanStrength > 0.02f) {
            val frameSize = (sampleRate * 0.020f).roundToInt().coerceIn(128, 1024)
            val frameCount = (out.size + frameSize - 1) / frameSize
            val frameRms = FloatArray(frameCount)
            for (f in 0 until frameCount) {
                val start = f * frameSize
                val end = min(start + frameSize, out.size)
                var sumSq = 0.0
                for (i in start until end) {
                    val s = out[i]
                    sumSq += s * s
                }
                frameRms[f] = sqrt((sumSq / (end - start).coerceAtLeast(1))).toFloat()
            }

            val sortedRms = frameRms.sorted()
            val noiseFloor = if (sortedRms.isNotEmpty()) {
                sortedRms[(sortedRms.size * 0.15f).toInt().coerceIn(0, sortedRms.lastIndex)]
            } else {
                0f
            }
            val speechPeak = sortedRms.lastOrNull()?.coerceAtLeast(0.01f) ?: 0.01f
            // Gate threshold sits just above estimated noise floor, capped safely below speech peak
            val gateThreshold = min(
                noiseFloor * (1.6f + 1.8f * noiseCleanStrength),
                speechPeak * 0.28f
            )
            val floorGain = (1f - 0.88f * noiseCleanStrength).coerceIn(0.08f, 1f)

            var smoothGain = 1f
            val attackCoef = 0.25f
            val releaseCoef = 0.018f
            for (i in out.indices) {
                val fIdx = (i / frameSize).coerceAtMost(frameCount - 1)
                val targetGain = if (frameRms[fIdx] < gateThreshold) floorGain else 1f
                val coef = if (targetGain > smoothGain) attackCoef else releaseCoef
                smoothGain += (targetGain - smoothGain) * coef
                out[i] *= smoothGain
            }
        }

        // 3. Vocal clarity (subtle high-shelf crispness + soft leveling)
        if (clarityStrength > 0.02f) {
            var prevLow = 0f
            val boost = 0.32f * clarityStrength
            for (i in out.indices) {
                val x = out[i]
                val lp = prevLow + 0.35f * (x - prevLow)
                prevLow = lp
                val hf = x - lp
                out[i] = x + hf * boost
            }
        }

        // 4. Gentle normalization to ~0.86 peak so audio sounds punchy and studio-balanced
        var maxPeak = 0f
        for (s in out) {
            val a = abs(s)
            if (a > maxPeak) maxPeak = a
        }
        if (maxPeak > 0.005f) {
            val targetGain = (0.86f / maxPeak).coerceIn(0.75f, 3.2f)
            for (i in out.indices) {
                out[i] = tanh(out[i] * targetGain * 0.96f)
            }
        }

        return out
    }

    fun enhanceWavBytes(
        wavBytes: ByteArray,
        noiseCleanStrength: Float = 0.85f,
        clarityStrength: Float = 0.75f
    ): AudioEnhanceStats {
        val (samples, sampleRate) = decodeWavBytesToMonoFloat(wavBytes)
        if (samples.isEmpty()) {
            return AudioEnhanceStats(wavBytes, 0L, 0)
        }
        val enhanced = enhancePcmSignal(samples, sampleRate, noiseCleanStrength, clarityStrength)
        val outWav = encodeMonoFloatAsWavBytes(enhanced, sampleRate)
        val durationMs = (enhanced.size.toLong() * 1000L) / sampleRate.toLong()
        val reductionDb = (6 + (noiseCleanStrength * 10f).roundToInt()).coerceIn(6, 18)
        return AudioEnhanceStats(outWav, durationMs, reductionDb)
    }

    suspend fun enhanceSampleToWav(
        context: Context,
        rawBytes: ByteArray,
        mimeType: String,
        noiseCleanStrength: Float = 0.88f,
        clarityStrength: Float = 0.75f
    ): Result<AudioEnhanceStats> = withContext(Dispatchers.Default) {
        try {
            val isWav = mimeType.contains("wav", ignoreCase = true) ||
                (rawBytes.size >= 44 &&
                    rawBytes[0] == 'R'.code.toByte() &&
                    rawBytes[1] == 'I'.code.toByte() &&
                    rawBytes[2] == 'F'.code.toByte() &&
                    rawBytes[3] == 'F'.code.toByte())

            val (monoSamples, sampleRate) = if (isWav) {
                decodeWavBytesToMonoFloat(rawBytes)
            } else {
                decodeCompressedAudioWithMediaCodec(context, rawBytes, mimeType)
            }

            if (monoSamples.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Audio tidak dapat didekode untuk pembersihan noise."))
            }

            val enhanced = enhancePcmSignal(monoSamples, sampleRate, noiseCleanStrength, clarityStrength)
            val wavBytes = encodeMonoFloatAsWavBytes(enhanced, sampleRate)
            val durationMs = (enhanced.size.toLong() * 1000L) / sampleRate.toLong()
            val reductionDb = (6 + (noiseCleanStrength * 10f).roundToInt()).coerceIn(6, 18)
            Result.success(AudioEnhanceStats(wavBytes, durationMs, reductionDb))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun trimWavBytes(
        wavBytes: ByteArray,
        startMs: Long,
        endMs: Long
    ): ByteArray {
        val (samples, sampleRate) = decodeWavBytesToMonoFloat(wavBytes)
        if (samples.isEmpty()) return wavBytes

        val totalMs = (samples.size.toLong() * 1000L) / sampleRate.toLong()
        val safeStartMs = startMs.coerceIn(0L, (totalMs - 200L).coerceAtLeast(0L))
        val safeEndMs = endMs.coerceIn(safeStartMs + 200L, totalMs.coerceAtLeast(200L))

        val startIdx = ((safeStartMs * sampleRate) / 1000L).toInt().coerceIn(0, samples.lastIndex)
        val endIdx = ((safeEndMs * sampleRate) / 1000L).toInt().coerceIn(startIdx + 1, samples.size)

        val sliced = samples.copyOfRange(startIdx, endIdx)
        val fadeSamples = min((sampleRate * 0.015f).roundToInt(), sliced.size / 4)
        for (i in 0 until fadeSamples) {
            val g = i.toFloat() / fadeSamples.coerceAtLeast(1)
            sliced[i] *= g
            sliced[sliced.size - 1 - i] *= g
        }
        return encodeMonoFloatAsWavBytes(sliced, sampleRate)
    }

    suspend fun trimWavFile(
        sourceFile: File,
        destinationFile: File,
        startMs: Long,
        endMs: Long
    ): Result<Long> = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists() || sourceFile.length() <= 44L) {
                return@withContext Result.failure(IllegalStateException("File audio tidak ditemukan."))
            }
            val raw = sourceFile.readBytes()
            val trimmed = trimWavBytes(raw, startMs, endMs)
            FileOutputStream(destinationFile).use { it.write(trimmed) }
            val sampleRate = ByteBuffer.wrap(trimmed, 0, 44).order(ByteOrder.LITTLE_ENDIAN).getInt(24)
                .takeIf { it > 0 } ?: DEFAULT_SAMPLE_RATE
            val samples = (trimmed.size - 44).coerceAtLeast(0) / 2
            val durationMs = (samples.toLong() * 1000L) / sampleRate.toLong()
            Result.success(durationMs)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun concatenateSegmentsToWavBytes(
        segments: List<Pair<ByteArray, String>>,
        pauseMs: Int = 260,
        targetSampleRate: Int = DEFAULT_SAMPLE_RATE
    ): ByteArray {
        val decodedSegments = mutableListOf<FloatArray>()
        segments.forEach { (bytes, mime) ->
            val (samples, sr) = decodeAnyRawOrWav(bytes, mime)
            if (samples.isNotEmpty()) {
                val resampled = if (sr != targetSampleRate) {
                    resampleLinear(samples, sr, targetSampleRate)
                } else {
                    samples
                }
                decodedSegments.add(resampled)
            }
        }
        if (decodedSegments.isEmpty()) {
            return encodeMonoFloatAsWavBytes(FloatArray(targetSampleRate / 2), targetSampleRate)
        }

        val pauseSamples = ((pauseMs.coerceIn(0, 2000) * targetSampleRate) / 1000)
        val totalLen = decodedSegments.sumOf { it.size } +
            (decodedSegments.size - 1).coerceAtLeast(0) * pauseSamples
        val combined = FloatArray(totalLen)
        var cursor = 0
        decodedSegments.forEachIndexed { idx, seg ->
            // Gentle 8ms anti-click fade on segment edges
            val edgeFade = min((targetSampleRate * 0.008f).roundToInt(), seg.size / 4)
            for (i in seg.indices) {
                var s = seg[i]
                if (i < edgeFade) s *= i.toFloat() / edgeFade.coerceAtLeast(1)
                val distEnd = seg.size - 1 - i
                if (distEnd < edgeFade) s *= distEnd.toFloat() / edgeFade.coerceAtLeast(1)
                combined[cursor + i] = s
            }
            cursor += seg.size
            if (idx < decodedSegments.lastIndex) {
                cursor += pauseSamples
            }
        }
        return encodeMonoFloatAsWavBytes(combined, targetSampleRate)
    }

    suspend fun encodeWavFileToM4a(
        sourceWavFile: File,
        outputM4aFile: File
    ): Result<Long> = withContext(Dispatchers.Default) {
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        try {
            if (!sourceWavFile.exists() || sourceWavFile.length() <= 44L) {
                return@withContext Result.failure(IllegalStateException("File audio WAV sumber tidak ditemukan."))
            }
            val rawWav = sourceWavFile.readBytes()
            val (samples, sampleRate) = decodeWavBytesToMonoFloat(rawWav)
            if (samples.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Audio PCM kosong."))
            }

            val pcmBytes = ByteArray(samples.size * 2)
            val pcmBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (s in samples) {
                val q = (s.coerceIn(-1f, 1f) * 32760f).roundToInt().coerceIn(-32767, 32767).toShort()
                pcmBuf.putShort(q)
            }

            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }

            if (outputM4aFile.exists()) outputM4aFile.delete()
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(outputM4aFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            var muxerStarted = false

            val bufferInfo = MediaCodec.BufferInfo()
            var inputOffset = 0
            var totalSamplesFed = 0L
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        inBuf?.clear()
                        if (inputOffset >= pcmBytes.size) {
                            codec.queueInputBuffer(
                                inIdx,
                                0,
                                0,
                                (totalSamplesFed * 1_000_000L) / sampleRate,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val capacity = inBuf?.remaining() ?: 0
                            val chunkLen = min(capacity, pcmBytes.size - inputOffset)
                            inBuf?.put(pcmBytes, inputOffset, chunkLen)
                            val ptsUs = (totalSamplesFed * 1_000_000L) / sampleRate
                            codec.queueInputBuffer(inIdx, 0, chunkLen, ptsUs, 0)
                            inputOffset += chunkLen
                            totalSamplesFed += (chunkLen / 2)
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            if (muxerStarted) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (muxerStarted) {
                muxer.stop()
            }
            Result.success(outputM4aFile.length())
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                codec?.stop()
            } catch (_: Exception) {
            }
            try {
                codec?.release()
            } catch (_: Exception) {
            }
            try {
                muxer?.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun decodeCompressedAudioWithMediaCodec(
        context: Context,
        rawBytes: ByteArray,
        mimeType: String
    ): Pair<FloatArray, Int> {
        val ext = when {
            mimeType.contains("mp4", true) || mimeType.contains("m4a", true) -> ".m4a"
            mimeType.contains("ogg", true) -> ".ogg"
            else -> ".mp3"
        }
        val tempFile = File.createTempFile("decode_sample_", ext, context.cacheDir)
        var extractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        try {
            FileOutputStream(tempFile).use { it.write(rawBytes) }
            extractor = MediaExtractor().apply { setDataSource(tempFile.absolutePath) }
            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val trackMime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (trackMime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || trackFormat == null) return FloatArray(0) to DEFAULT_SAMPLE_RATE

            extractor.selectTrack(audioTrackIndex)
            val trackMime = trackFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            var sampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                DEFAULT_SAMPLE_RATE
            }
            var channels = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                1
            }

            decoder = MediaCodec.createDecoderByType(trackMime)
            decoder.configure(trackFormat, null, null, 0)
            decoder.start()

            val pcmOut = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val newFmt = decoder.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = decoder.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val chunk = ByteArray(info.size)
                            outBuf.get(chunk)
                            pcmOut.write(chunk)
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            val allPcm = pcmOut.toByteArray()
            val safeCh = channels.coerceIn(1, 2)
            val totalSamples = allPcm.size / (2 * safeCh)
            val bb = ByteBuffer.wrap(allPcm, 0, totalSamples * 2 * safeCh).order(ByteOrder.LITTLE_ENDIAN)
            val floats = FloatArray(totalSamples)
            for (i in 0 until totalSamples) {
                floats[i] = if (safeCh == 1) {
                    bb.getShort(i * 2) / 32768f
                } else {
                    (bb.getShort(i * 4) + bb.getShort(i * 4 + 2)) / 65536f
                }
            }
            return floats to sampleRate
        } finally {
            try {
                decoder?.stop()
            } catch (_: Exception) {
            }
            try {
                decoder?.release()
            } catch (_: Exception) {
            }
            try {
                extractor?.release()
            } catch (_: Exception) {
            }
            try {
                if (tempFile.exists()) tempFile.delete()
            } catch (_: Exception) {
            }
        }
    }

    private fun decodeAnyRawOrWav(rawBytes: ByteArray, mimeType: String): Pair<FloatArray, Int> {
        if (rawBytes.isEmpty()) return FloatArray(0) to DEFAULT_SAMPLE_RATE
        val isWav = mimeType.contains("wav", ignoreCase = true) ||
            (rawBytes.size >= 44 &&
                rawBytes[0] == 'R'.code.toByte() &&
                rawBytes[1] == 'I'.code.toByte() &&
                rawBytes[2] == 'F'.code.toByte() &&
                rawBytes[3] == 'F'.code.toByte())
        return if (isWav) {
            decodeWavBytesToMonoFloat(rawBytes)
        } else {
            val sr = Regex("rate=(\\d+)").find(mimeType)?.groupValues?.get(1)?.toIntOrNull()
                ?: DEFAULT_SAMPLE_RATE
            val n = rawBytes.size / 2
            val bb = ByteBuffer.wrap(rawBytes, 0, n * 2).order(ByteOrder.LITTLE_ENDIAN)
            FloatArray(n) { i -> bb.getShort(i * 2) / 32768f } to sr
        }
    }

    fun decodeWavBytesToMonoFloat(wavBytes: ByteArray): Pair<FloatArray, Int> {
        if (wavBytes.size <= 44) return FloatArray(0) to DEFAULT_SAMPLE_RATE
        val header = ByteBuffer.wrap(wavBytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
        val sampleRate = header.getInt(24).takeIf { it in 8_000..96_000 } ?: DEFAULT_SAMPLE_RATE
        val channels = header.getShort(22).toInt().takeIf { it in 1..2 } ?: 1
        val dataOffset = findDataChunkOffset(wavBytes) ?: 44
        val pcmLen = (wavBytes.size - dataOffset).coerceAtLeast(0)
        val totalSamples = pcmLen / (2 * channels)
        if (totalSamples <= 0) return FloatArray(0) to sampleRate
        val buf = ByteBuffer.wrap(wavBytes, dataOffset, totalSamples * 2 * channels).order(ByteOrder.LITTLE_ENDIAN)
        val samples = FloatArray(totalSamples)
        for (i in 0 until totalSamples) {
            samples[i] = if (channels == 1) {
                buf.getShort(i * 2) / 32768f
            } else {
                (buf.getShort(i * 4) + buf.getShort(i * 4 + 2)) / 65536f
            }
        }
        return samples to sampleRate
    }

    fun encodeMonoFloatAsWavBytes(samples: FloatArray, sampleRate: Int): ByteArray {
        val pcm = ByteArray(samples.size * 2)
        val buf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            val clamped = max(-1f, min(1f, s))
            buf.putShort((clamped * 32760f).roundToInt().coerceIn(-32767, 32767).toShort())
        }
        val byteRate = sampleRate * 2
        val dataSize = pcm.size
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(1.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2.toShort())
            putShort(16.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()
        return ByteArray(44 + dataSize).apply {
            System.arraycopy(header, 0, this, 0, 44)
            System.arraycopy(pcm, 0, this, 44, dataSize)
        }
    }

    private fun resampleLinear(input: FloatArray, fromRate: Int, toRate: Int): FloatArray {
        if (fromRate == toRate || input.isEmpty()) return input
        val ratio = fromRate.toDouble() / toRate.toDouble()
        val outLen = ((input.size.toDouble() / ratio).roundToInt()).coerceAtLeast(1)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx0 = pos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = min(idx0 + 1, input.lastIndex)
            val frac = (pos - idx0).toFloat()
            out[i] = input[idx0] * (1f - frac) + input[idx1] * frac
        }
        return out
    }

    private fun findDataChunkOffset(wavBytes: ByteArray): Int? {
        var pos = 12
        while (pos + 8 <= wavBytes.size) {
            val id = String(wavBytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(wavBytes, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (id == "data") return pos + 8
            val step = (chunkSize.coerceAtLeast(0) + (chunkSize and 1)) + 8
            if (step <= 8) break
            pos += step
        }
        return null
    }
}
