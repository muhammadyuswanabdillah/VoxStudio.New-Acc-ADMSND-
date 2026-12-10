package com.example

import com.example.audio.AudioEnhancerAndTrimProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class AudioEnhancerAndTrimTest {

    @Test
    fun enhancePcmSignal_reducesQuietHissAndPreservesSpeechEnergy() {
        val sampleRate = 24_000
        val totalSamples = sampleRate // 1 second
        val signal = FloatArray(totalSamples) { idx ->
            // First 0.4s: quiet 3kHz hiss around 0.015 amplitude
            // Last 0.6s: 300Hz vocal tone at 0.35 amplitude
            if (idx < (sampleRate * 0.4).toInt()) {
                0.015f * sin(2.0 * PI * 3200.0 * idx / sampleRate).toFloat()
            } else {
                0.35f * sin(2.0 * PI * 300.0 * idx / sampleRate).toFloat()
            }
        }

        val enhanced = AudioEnhancerAndTrimProcessor.enhancePcmSignal(
            input = signal,
            sampleRate = sampleRate,
            noiseCleanStrength = 0.9f,
            clarityStrength = 0.7f
        )

        assertEquals(signal.size, enhanced.size)

        val rawQuietRms = rms(signal, 1000, 8000)
        val enhQuietRms = rms(enhanced, 1000, 8000)
        val rawSpeechRms = rms(signal, 12000, 22000)
        val enhSpeechRms = rms(enhanced, 12000, 22000)

        val rawSnrRatio = rawSpeechRms / rawQuietRms
        val enhSnrRatio = enhSpeechRms / enhQuietRms.coerceAtLeast(1e-6f)

        assertTrue("Expected speech-to-noise ratio to improve, raw=$rawSnrRatio enh=$enhSnrRatio", enhSnrRatio > rawSnrRatio * 2f)
        assertTrue("Expected audible speech level preserved, enhSpeechRms=$enhSpeechRms", enhSpeechRms > 0.25f)
    }

    @Test
    fun trimWavBytes_slicesRequestedWindowAndWritesValidWavHeader() {
        val sampleRate = 24_000
        val twoSeconds = FloatArray(sampleRate * 2) { idx ->
            0.4f * sin(2.0 * PI * 440.0 * idx / sampleRate).toFloat()
        }
        val wav = AudioEnhancerAndTrimProcessor.encodeMonoFloatAsWavBytes(twoSeconds, sampleRate)

        val trimmed = AudioEnhancerAndTrimProcessor.trimWavBytes(
            wavBytes = wav,
            startMs = 500L,
            endMs = 1500L
        )

        assertTrue(trimmed.size > 44)
        assertEquals('R'.code.toByte(), trimmed[0])
        assertEquals('I'.code.toByte(), trimmed[1])
        assertEquals('F'.code.toByte(), trimmed[2])
        assertEquals('F'.code.toByte(), trimmed[3])

        val (decoded, decodedRate) = AudioEnhancerAndTrimProcessor.decodeWavBytesToMonoFloat(trimmed)
        assertEquals(sampleRate, decodedRate)
        val durationMs = (decoded.size * 1000L) / decodedRate
        assertTrue("Expected ~1000ms trimmed duration, got $durationMs", durationMs in 950L..1050L)
    }

    @Test
    fun concatenateSegmentsToWavBytes_combinesMultipleSegmentsWithPause() {
        val sampleRate = 24_000
        val seg1 = AudioEnhancerAndTrimProcessor.encodeMonoFloatAsWavBytes(
            FloatArray(sampleRate / 2) { idx -> 0.5f * sin(2.0 * PI * 330.0 * idx / sampleRate).toFloat() },
            sampleRate
        )
        val seg2 = AudioEnhancerAndTrimProcessor.encodeMonoFloatAsWavBytes(
            FloatArray(sampleRate / 2) { idx -> 0.5f * sin(2.0 * PI * 520.0 * idx / sampleRate).toFloat() },
            sampleRate
        )

        val combined = AudioEnhancerAndTrimProcessor.concatenateSegmentsToWavBytes(
            segments = listOf(seg1 to "audio/wav", seg2 to "audio/wav"),
            pauseMs = 200,
            targetSampleRate = sampleRate
        )

        val (samples, sr) = AudioEnhancerAndTrimProcessor.decodeWavBytesToMonoFloat(combined)
        assertEquals(sampleRate, sr)
        // 500ms + 200ms + 500ms = 1200ms (~28,800 samples)
        val durationMs = (samples.size * 1000L) / sr
        assertTrue("Expected ~1200ms combined duration, got $durationMs", durationMs in 1150L..1250L)
        assertTrue("First half should be audible", rms(samples, 1000, 9000) > 0.2f)
        assertTrue("Second half should be audible", rms(samples, 19000, 27000) > 0.2f)
    }

    private fun rms(data: FloatArray, start: Int, end: Int): Float {
        var sum = 0.0
        for (i in start until end) {
            val s = data[i]
            sum += s * s
        }
        return sqrt(sum / (end - start)).toFloat()
    }
}
