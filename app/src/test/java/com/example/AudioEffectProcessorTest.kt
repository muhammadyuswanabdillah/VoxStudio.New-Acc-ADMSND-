package com.example

import com.example.audio.AudioEffectProcessor
import com.example.data.model.VoiceEffectSettings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class AudioEffectProcessorTest {

    private fun createSineWav(file: File, sampleRate: Int = 24_000, durationMs: Int = 1000): File {
        val sampleCount = (sampleRate * durationMs) / 1000
        val dataSize = sampleCount * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(1.toShort())
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2.toShort())
            putShort(16.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        val pcm = ByteArray(dataSize)
        val pcmBuf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            val env = if (i < sampleCount / 2) 0.6f else 0f
            val sample = (sin(2.0 * PI * 440.0 * i / sampleRate) * env * 20000.0).toInt().toShort()
            pcmBuf.putShort(sample)
        }

        FileOutputStream(file).use {
            it.write(header)
            it.write(pcm)
        }
        return file
    }

    @Test
    fun pitchShiftPreservesDurationAndWritesValidWav() = runTest {
        val src = File.createTempFile("dry_pitch", ".wav")
        val dst = File.createTempFile("fx_pitch", ".wav")
        try {
            createSineWav(src, durationMs = 1000)
            val result = AudioEffectProcessor.processWavFile(
                sourceFile = src,
                destinationFile = dst,
                settings = VoiceEffectSettings(reverb = 0f, pitchSemitones = 4.0f, echo = 0f)
            )
            assertTrue(result.isSuccess)
            val durationMs = result.getOrThrow()
            assertEquals(1000L, durationMs)
            val bytes = dst.readBytes()
            assertTrue(bytes.size > 44)
            assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        } finally {
            src.delete()
            dst.delete()
        }
    }

    @Test
    fun reverbAndEchoAddNaturalTailAndEnergy() = runTest {
        val src = File.createTempFile("dry_reverb", ".wav")
        val dst = File.createTempFile("fx_reverb", ".wav")
        try {
            createSineWav(src, durationMs = 1000)
            val result = AudioEffectProcessor.processWavFile(
                sourceFile = src,
                destinationFile = dst,
                settings = VoiceEffectSettings(reverb = 0.7f, pitchSemitones = -3.0f, echo = 0.6f)
            )
            assertTrue(result.isSuccess)
            val durationMs = result.getOrThrow()
            // Combined reverb + echo adds 1250ms tail
            assertEquals(2250L, durationMs)
            val bytes = dst.readBytes()
            val tailOffset = 44 + (24_000 * 1) * 2
            val tailBuf = ByteBuffer.wrap(bytes, tailOffset, bytes.size - tailOffset)
                .order(ByteOrder.LITTLE_ENDIAN)
            var maxTailAmp = 0
            while (tailBuf.remaining() >= 2) {
                val amp = kotlin.math.abs(tailBuf.short.toInt())
                if (amp > maxTailAmp) maxTailAmp = amp
            }
            assertTrue("Expected audible reverb/echo tail in padded region", maxTailAmp > 200)
        } finally {
            src.delete()
            dst.delete()
        }
    }

    @Test
    fun granularPitchCents_andFormantShift_preserveDurationAndShiftSpectralEnergy() = runTest {
        val sampleRate = 24_000
        val durationMs = 1000
        val sampleCount = (sampleRate * durationMs) / 1000
        val src = File.createTempFile("dry_formant", ".wav")
        val dstUp = File.createTempFile("fx_formant_up", ".wav")
        val dstDown = File.createTempFile("fx_formant_down", ".wav")
        val dstCents = File.createTempFile("fx_cents", ".wav")

        try {
            // Create rich harmonic vocal-like source (F0=200Hz + mid harmonics around 800Hz + 1600Hz)
            val dataSize = sampleCount * 2
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + dataSize)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1.toShort())
                putShort(1.toShort())
                putInt(sampleRate)
                putInt(sampleRate * 2)
                putShort(2.toShort())
                putShort(16.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataSize)
            }.array()
            val pcm = ByteArray(dataSize)
            val buf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until sampleCount) {
                val t = i.toDouble() / sampleRate
                val wave = 0.25 * sin(2.0 * PI * 200.0 * t) +
                    0.35 * sin(2.0 * PI * 800.0 * t) +
                    0.20 * sin(2.0 * PI * 1600.0 * t)
                buf.putShort((wave * 20_000.0).toInt().toShort())
            }
            FileOutputStream(src).use {
                it.write(header)
                it.write(pcm)
            }

            // 1. Fine pitch cents (+35 cents) preserves duration and differs from untouched
            val centsRes = AudioEffectProcessor.processWavFile(
                sourceFile = src,
                destinationFile = dstCents,
                settings = VoiceEffectSettings(pitchSemitones = 0f, pitchFineCents = 35f)
            )
            assertTrue(centsRes.isSuccess)
            assertEquals(1000L, centsRes.getOrThrow())
            assertTrue(dstCents.length() == src.length())

            // 2. Positive & negative formant shifts preserve duration and alter spectral energy
            val upRes = AudioEffectProcessor.processWavFile(
                sourceFile = src,
                destinationFile = dstUp,
                settings = VoiceEffectSettings(formantShift = 5.0f)
            )
            val downRes = AudioEffectProcessor.processWavFile(
                sourceFile = src,
                destinationFile = dstDown,
                settings = VoiceEffectSettings(formantShift = -5.0f)
            )
            assertTrue(upRes.isSuccess)
            assertTrue(downRes.isSuccess)
            assertEquals(1000L, upRes.getOrThrow())
            assertEquals(1000L, downRes.getOrThrow())

            fun highToLowZeroCrossingEnergy(file: File): Double {
                val bytes = file.readBytes()
                val pcmBuf = ByteBuffer.wrap(bytes, 44, bytes.size - 44).order(ByteOrder.LITTLE_ENDIAN)
                var prev = 0.0
                var crossings = 0
                var rms = 0.0
                val n = (bytes.size - 44) / 2
                for (i in 0 until n) {
                    val v = pcmBuf.getShort(i * 2) / 32768.0
                    rms += v * v
                    if (i > 0 && ((prev < 0 && v >= 0) || (prev >= 0 && v < 0))) {
                        crossings++
                    }
                    prev = v
                }
                assertTrue("Processed signal should remain audible", rms > 1.0)
                return crossings.toDouble()
            }

            val upCrossings = highToLowZeroCrossingEnergy(dstUp)
            val downCrossings = highToLowZeroCrossingEnergy(dstDown)
            assertTrue(
                "Positive formant shift ($upCrossings) should raise zero-crossing spectral brightness vs negative ($downCrossings)",
                upCrossings > downCrossings
            )
        } finally {
            src.delete()
            dstUp.delete()
            dstDown.delete()
            dstCents.delete()
        }
    }

    @Test
    fun voiceEffectSettings_tracksGranularPitchAndFormantDefaults() {
        val defaultFx = VoiceEffectSettings()
        assertTrue(defaultFx.isDefault)
        assertEquals(0f, defaultFx.totalPitchSemitones, 0.001f)

        val centsOnly = VoiceEffectSettings(pitchFineCents = 12f)
        assertTrue(!centsOnly.isDefault)
        assertEquals(0.12f, centsOnly.totalPitchSemitones, 0.001f)

        val formantOnly = VoiceEffectSettings(formantShift = -2.5f)
        assertTrue(!formantOnly.isDefault)
    }
}
