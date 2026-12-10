package com.example.audio

import com.example.data.model.VoiceEffectSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tanh

object AudioEffectProcessor {

    suspend fun processWavFile(
        sourceFile: File,
        destinationFile: File,
        settings: VoiceEffectSettings
    ): Result<Long> = withContext(Dispatchers.Default) {
        try {
            if (!sourceFile.exists() || sourceFile.length() <= 44L) {
                return@withContext Result.failure(IllegalStateException("File audio sumber tidak valid."))
            }

            val rawWav = sourceFile.readBytes()
            val header = ByteBuffer.wrap(rawWav, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
            val sampleRate = header.getInt(24).takeIf { it in 8_000..96_000 } ?: 24_000
            val channels = header.getShort(22).toInt().takeIf { it in 1..2 } ?: 1
            val bitsPerSample = header.getShort(34).toInt()
            if (bitsPerSample != 16) {
                return@withContext Result.failure(IllegalStateException("Format WAV harus 16-bit PCM."))
            }

            val dataOffset = findDataChunkOffset(rawWav) ?: 44
            val pcmByteCount = (rawWav.size - dataOffset).coerceAtLeast(0)
            val totalSamples = pcmByteCount / (2 * channels)
            if (totalSamples <= 0) {
                return@withContext Result.failure(IllegalStateException("Audio PCM kosong."))
            }

            // Decode mono float array [-1f..1f]
            val pcmBuffer = ByteBuffer.wrap(rawWav, dataOffset, pcmByteCount).order(ByteOrder.LITTLE_ENDIAN)
            var signal = FloatArray(totalSamples)
            for (i in 0 until totalSamples) {
                if (channels == 1) {
                    signal[i] = pcmBuffer.getShort(i * 2) / 32768f
                } else {
                    val left = pcmBuffer.getShort(i * 4) / 32768f
                    val right = pcmBuffer.getShort(i * 4 + 2) / 32768f
                    signal[i] = (left + right) * 0.5f
                }
            }

            // 0. Noise Reducer & Voice Enhancer (optional studio clean pass)
            if (settings.noiseClean || settings.enhanceClarity) {
                signal = AudioEnhancerAndTrimProcessor.enhancePcmSignal(
                    input = signal,
                    sampleRate = sampleRate,
                    noiseCleanStrength = if (settings.noiseClean) 0.85f else 0f,
                    clarityStrength = if (settings.enhanceClarity) 0.75f else 0f
                )
            }

            // 1. Pitch Shift (tempo-preserving WSOLA + resampling)
            if (abs(settings.pitchSemitones) >= 0.1f) {
                val factor = 2.0.pow(settings.pitchSemitones.toDouble() / 12.0).toFloat()
                    .coerceIn(0.65f, 1.55f)
                signal = applyPitchShift(signal, factor)
            }

            // Pad tail when time-based FX (Echo / Reverb) are enabled so decay rings out naturally
            val tailMs = when {
                settings.reverb > 0.01f && settings.echo > 0.01f -> 1250
                settings.reverb > 0.01f -> 1100
                settings.echo > 0.01f -> 900
                else -> 0
            }
            if (tailMs > 0) {
                val tailSamples = (sampleRate * tailMs) / 1000
                signal = signal.copyOf(signal.size + tailSamples)
            }

            // 2. Echo (Feedback delay line)
            if (settings.echo > 0.01f) {
                signal = applyEcho(signal, sampleRate, settings.echo.coerceIn(0f, 1f))
            }

            // 3. Reverb (Schroeder comb + all-pass room network)
            if (settings.reverb > 0.01f) {
                signal = applyReverb(signal, sampleRate, settings.reverb.coerceIn(0f, 1f))
            }

            // 4. Soft peak limiter to keep output clean & non-clipping
            val outPcm = ByteArray(signal.size * 2)
            val outBuf = ByteBuffer.wrap(outPcm).order(ByteOrder.LITTLE_ENDIAN)
            for (i in signal.indices) {
                val limited = tanh(signal[i] * 0.96f)
                val quantized = (limited * 32760f).roundToInt().coerceIn(-32767, 32767).toShort()
                outBuf.putShort(quantized)
            }

            val wavHeader = buildWavHeader(
                dataSize = outPcm.size,
                sampleRate = sampleRate,
                channels = 1,
                bitsPerSample = 16
            )

            FileOutputStream(destinationFile).use { fos ->
                fos.write(wavHeader)
                fos.write(outPcm)
            }

            val durationMs = (signal.size.toLong() * 1000L) / sampleRate.toLong()
            Result.success(durationMs)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun findDataChunkOffset(wavBytes: ByteArray): Int? {
        var pos = 12
        while (pos + 8 <= wavBytes.size) {
            val id = String(wavBytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(wavBytes, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (id == "data") {
                return pos + 8
            }
            if (chunkSize < 0) break
            pos += 8 + chunkSize + (chunkSize and 1)
        }
        return null
    }

    private fun applyPitchShift(input: FloatArray, pitchFactor: Float): FloatArray {
        val originalLen = input.size
        if (originalLen < 2048) return input

        // Step 1: WSOLA time-stretch by pitchFactor so resampling back restores original duration
        val windowSize = 1024
        val halfWin = windowSize / 2
        val hopOut = 256
        val searchRadius = 48

        val hann = FloatArray(windowSize) { i ->
            (0.5f * (1f - cos(2.0 * PI * i / (windowSize - 1))).toFloat())
        }

        val stretchedLen = (originalLen * pitchFactor).roundToInt().coerceAtLeast(windowSize)
        val stretched = FloatArray(stretchedLen + windowSize)
        val norm = FloatArray(stretchedLen + windowSize)

        var outPos = 0
        var inPosNominal = 0f
        val hopIn = hopOut / pitchFactor

        while (outPos + windowSize < stretched.size) {
            val nominalStart = inPosNominal.roundToInt().coerceIn(0, originalLen - windowSize)
            var bestOffset = 0

            if (outPos > 0) {
                var bestCorr = Float.NEGATIVE_INFINITY
                val minOff = (-searchRadius).coerceAtLeast(-nominalStart)
                val maxOff = searchRadius.coerceAtMost(originalLen - windowSize - nominalStart)
                var off = minOff
                while (off <= maxOff) {
                    var corr = 0f
                    val candidateStart = nominalStart + off
                    var k = 0
                    while (k < halfWin) {
                        corr += stretched[outPos + k] * input[candidateStart + k]
                        k += 4
                    }
                    if (corr > bestCorr) {
                        bestCorr = corr
                        bestOffset = off
                    }
                    off += 2
                }
            }

            val srcStart = (nominalStart + bestOffset).coerceIn(0, originalLen - windowSize)
            for (i in 0 until windowSize) {
                val w = hann[i]
                stretched[outPos + i] += input[srcStart + i] * w
                norm[outPos + i] += w
            }

            outPos += hopOut
            inPosNominal += hopIn
            if (inPosNominal >= originalLen - windowSize) break
        }

        for (i in 0 until stretchedLen) {
            val n = norm[i]
            if (n > 1e-4f) {
                stretched[i] /= n
            }
        }

        // Step 2: Resample at rate pitchFactor back to original duration
        val output = FloatArray(originalLen)
        val maxIdx = stretchedLen - 2
        for (i in 0 until originalLen) {
            val pos = i * pitchFactor
            val idx = pos.toInt().coerceIn(0, maxIdx)
            val frac = (pos - idx).coerceIn(0f, 1f)
            output[i] = stretched[idx] * (1f - frac) + stretched[idx + 1] * frac
        }
        return output
    }

    private fun applyEcho(input: FloatArray, sampleRate: Int, amount: Float): FloatArray {
        val delaySamples = ((0.25f + 0.06f * amount) * sampleRate).roundToInt().coerceAtLeast(1)
        val feedback = (0.42f * amount).coerceIn(0f, 0.55f)
        val wetMix = (0.58f * amount).coerceIn(0f, 0.7f)

        val delayLine = FloatArray(delaySamples)
        var writeIdx = 0
        val output = FloatArray(input.size)

        for (i in input.indices) {
            val dry = input[i]
            val delayed = delayLine[writeIdx]
            delayLine[writeIdx] = dry + delayed * feedback
            writeIdx = (writeIdx + 1) % delaySamples
            output[i] = dry + delayed * wetMix
        }
        return output
    }

    private fun applyReverb(input: FloatArray, sampleRate: Int, amount: Float): FloatArray {
        val scale = sampleRate / 44_100f
        val combDelays = intArrayOf(
            (1116 * scale).roundToInt().coerceAtLeast(16),
            (1188 * scale).roundToInt().coerceAtLeast(16),
            (1277 * scale).roundToInt().coerceAtLeast(16),
            (1356 * scale).roundToInt().coerceAtLeast(16)
        )
        val allPassDelays = intArrayOf(
            (225 * scale).roundToInt().coerceAtLeast(8),
            (556 * scale).roundToInt().coerceAtLeast(8)
        )

        val roomFeedback = 0.70f + 0.19f * amount
        val damp1 = 0.28f
        val damp2 = 1f - damp1

        val combBuffers = Array(combDelays.size) { FloatArray(combDelays[it]) }
        val combIndices = IntArray(combDelays.size)
        val combFilterStore = FloatArray(combDelays.size)

        val apBuffers = Array(allPassDelays.size) { FloatArray(allPassDelays[it]) }
        val apIndices = IntArray(allPassDelays.size)

        val dryGain = 1f - 0.18f * amount
        val wetGain = 0.45f * amount
        val output = FloatArray(input.size)

        for (i in input.indices) {
            val dry = input[i]
            val combIn = dry * 0.25f
            var wet = 0f

            for (c in combDelays.indices) {
                val buf = combBuffers[c]
                val idx = combIndices[c]
                val delayed = buf[idx]
                combFilterStore[c] = delayed * damp2 + combFilterStore[c] * damp1
                buf[idx] = combIn + combFilterStore[c] * roomFeedback
                combIndices[c] = (idx + 1) % buf.size
                wet += delayed
            }

            for (a in allPassDelays.indices) {
                val buf = apBuffers[a]
                val idx = apIndices[a]
                val buffered = buf[idx]
                val outVal = -wet + buffered
                buf[idx] = wet + buffered * 0.5f
                apIndices[a] = (idx + 1) % buf.size
                wet = outVal
            }

            output[i] = dry * dryGain + wet * wetGain
        }

        return output
    }

    private fun buildWavHeader(
        dataSize: Int,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val chunkSize = 36 + dataSize

        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()
    }
}
