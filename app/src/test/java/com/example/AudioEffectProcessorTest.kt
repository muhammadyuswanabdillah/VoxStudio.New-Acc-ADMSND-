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
}
