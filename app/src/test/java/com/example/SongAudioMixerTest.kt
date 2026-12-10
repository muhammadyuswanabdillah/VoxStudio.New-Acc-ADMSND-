package com.example

import com.example.audio.SongAudioMixer
import com.example.data.model.StudioCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class SongAudioMixerTest {

    @Test
    fun parseChordNotes_returnsValidBassAndTriadFrequencies() {
        val cMaj = SongAudioMixer.parseChordNotes("C")
        val aMin = SongAudioMixer.parseChordNotes("Am")
        val cSharpMin = SongAudioMixer.parseChordNotes("C#m7")

        // C2 bass ~65.4Hz, A2 bass ~110Hz
        assertTrue(cMaj.bassHz in 60f..70f)
        assertEquals(3, cMaj.triadHz.size)
        assertTrue(aMin.bassHz in 105f..115f)
        assertEquals(3, aMin.triadHz.size)
        assertEquals(4, cSharpMin.triadHz.size)
    }

    @Test
    fun synthesizeBackingTrack_andMixVocal_producesValidWavWithAudioEnergy() {
        val sampleRate = 24_000
        val vocalSamples = FloatArray(sampleRate * 2) { idx ->
            (0.45 * sin(2.0 * PI * 330.0 * idx / sampleRate)).toFloat()
        }

        StudioCatalog.songGenrePresets.forEach { genre ->
            val wavBytes = SongAudioMixer.mixVocalAndBackingToWavBytes(
                vocalSamples = vocalSamples,
                sampleRate = sampleRate,
                genre = genre,
                bpm = genre.defaultBpm,
                chords = genre.defaultChords,
                instrumentalMixLevel = 0.7f
            )

            assertTrue("WAV output must be longer than header", wavBytes.size > 44 + sampleRate)
            assertEquals("RIFF", String(wavBytes, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(wavBytes, 8, 4, Charsets.US_ASCII))

            val pcmBuf = ByteBuffer.wrap(wavBytes, 44, wavBytes.size - 44).order(ByteOrder.LITTLE_ENDIAN)
            var peak = 0
            val count = (wavBytes.size - 44) / 2
            for (i in 0 until count) {
                val sample = abs(pcmBuf.getShort(i * 2).toInt())
                if (sample > peak) peak = sample
            }
            assertTrue("Mixed song should have audible energy for ${genre.id}", peak > 4_000)
        }
    }

    @Test
    fun formatChordNotes_returnsAccurateTriadAndSeventhNotes() {
        assertEquals("C • E • G", SongAudioMixer.formatChordNotes("C"))
        assertEquals("A • C • E", SongAudioMixer.formatChordNotes("Am"))
        assertEquals("G • B • D • F", SongAudioMixer.formatChordNotes("G7"))
    }

    @Test
    fun generateChordPreviewWavBytes_producesAudibleWavFiles() {
        val singleWav = SongAudioMixer.generateSingleChordWavBytes("F")
        assertTrue(singleWav.size > 44 + 24_000)
        assertEquals("RIFF", String(singleWav, 0, 4, Charsets.US_ASCII))

        val genre = StudioCatalog.songGenrePresets.first()
        val progWav = SongAudioMixer.generateChordProgressionWavBytes(
            chords = listOf("C", "G", "Am", "F"),
            bpm = 108,
            genre = genre
        )
        assertTrue(progWav.size > 44 + 48_000)
        assertEquals("WAVE", String(progWav, 8, 4, Charsets.US_ASCII))
    }
}
