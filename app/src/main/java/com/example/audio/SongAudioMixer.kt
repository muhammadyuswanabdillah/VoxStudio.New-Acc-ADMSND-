package com.example.audio

import com.example.data.model.SongGenrePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

data class ChordVoicing(
    val bassHz: Float,
    val triadHz: List<Float>
)

object SongAudioMixer {

    private const val DEFAULT_SAMPLE_RATE = 24_000
    private const val INTRO_MS = 1_300
    private const val OUTRO_MS = 1_600

    private val NOTE_SEMITONES = mapOf(
        "C" to 0,
        "C#" to 1, "DB" to 1,
        "D" to 2,
        "D#" to 3, "EB" to 3,
        "E" to 4,
        "F" to 5,
        "F#" to 6, "GB" to 6,
        "G" to 7,
        "G#" to 8, "AB" to 8,
        "A" to 9,
        "A#" to 10, "BB" to 10,
        "B" to 11
    )

    fun parseChordNotes(symbol: String): ChordVoicing {
        val clean = symbol.trim().uppercase()
            .replace("MAJ7", "")
            .replace("MAJ", "")
        val match = Regex("^([A-G][#B]?)(.*)$").find(clean)
        val rootName = match?.groupValues?.get(1) ?: "C"
        val quality = match?.groupValues?.get(2).orEmpty()

        val rootSemitone = NOTE_SEMITONES[rootName] ?: 0
        val isMinor = quality.startsWith("M") && !quality.startsWith("MAJ")
        val hasSeventh = "7" in quality

        // Bass in octave 2 (C2 = MIDI 36), Triad in octave 4 (C4 = MIDI 60)
        val bassMidi = 36 + rootSemitone
        val rootMidi = 60 + rootSemitone
        val thirdMidi = rootMidi + if (isMinor) 3 else 4
        val fifthMidi = rootMidi + 7
        val seventhMidi = rootMidi + 10

        val bassHz = midiToHz(bassMidi)
        val triad = buildList {
            add(midiToHz(rootMidi))
            add(midiToHz(thirdMidi))
            add(midiToHz(fifthMidi))
            if (hasSeventh) add(midiToHz(seventhMidi))
        }
        return ChordVoicing(bassHz = bassHz, triadHz = triad)
    }

    fun formatChordNotes(symbol: String): String {
        val clean = symbol.trim().uppercase()
            .replace("MAJ7", "")
            .replace("MAJ", "")
        val match = Regex("^([A-G][#B]?)(.*)$").find(clean)
        val rootName = match?.groupValues?.get(1) ?: "C"
        val quality = match?.groupValues?.get(2).orEmpty()
        val rootSemitone = NOTE_SEMITONES[rootName] ?: 0
        val isMinor = quality.startsWith("M") && !quality.startsWith("MAJ")
        val hasSeventh = "7" in quality
        val noteNames = listOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
        val intervals = buildList {
            add(0)
            add(if (isMinor) 3 else 4)
            add(7)
            if (hasSeventh) add(10)
        }
        return intervals.joinToString(" • ") { step -> noteNames[(rootSemitone + step) % 12] }
    }

    fun generateSingleChordWavBytes(
        chordSymbol: String,
        sampleRate: Int = DEFAULT_SAMPLE_RATE
    ): ByteArray {
        val voicing = parseChordNotes(chordSymbol)
        val totalSamples = (sampleRate * 1.15f).roundToInt()
        val buf = FloatArray(totalSamples)
        // Warm strummed guitar / electric-piano voicing
        voicing.triadHz.forEachIndexed { idx, freq ->
            val strumDelay = (idx * sampleRate * 0.022f).roundToInt()
            for (n in strumDelay until totalSamples) {
                val t = (n - strumDelay).toFloat() / sampleRate
                val env = (1f - exp(-t * 60f)) * exp(-t * 2.8f)
                val tone = sin(2.0 * PI * freq * t).toFloat() +
                    0.26f * sin(4.0 * PI * freq * t).toFloat() +
                    0.10f * sin(6.0 * PI * freq * t).toFloat()
                buf[n] += tone * env * 0.24f
            }
        }
        for (n in 0 until totalSamples) {
            val t = n.toFloat() / sampleRate
            val env = (1f - exp(-t * 70f)) * exp(-t * 2.4f)
            buf[n] += sin(2.0 * PI * voicing.bassHz * 2.0 * t).toFloat() * env * 0.22f
        }
        val outPcm = ByteArray(totalSamples * 2)
        val outBuf = ByteBuffer.wrap(outPcm).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalSamples) {
            val v = tanh(buf[i] * 0.92f)
            outBuf.putShort((v * 32760f).roundToInt().coerceIn(-32767, 32767).toShort())
        }
        return wrapPcm16MonoAsWav(outPcm, sampleRate)
    }

    fun generateChordProgressionWavBytes(
        chords: List<String>,
        bpm: Int,
        genre: SongGenrePreset,
        sampleRate: Int = DEFAULT_SAMPLE_RATE
    ): ByteArray {
        val safeChords = chords.ifEmpty { genre.defaultChords }.take(8)
        val safeBpm = bpm.coerceIn(65, 155)
        val secondsPerBar = (60.0 / safeBpm) * 4.0
        val totalDurationSec = (safeChords.size * secondsPerBar).coerceIn(4.0, 18.0)
        val totalSamples = (totalDurationSec * sampleRate).roundToInt()
        val track = synthesizeBackingTrack(
            totalSamples = totalSamples,
            sampleRate = sampleRate,
            genre = genre,
            bpm = safeBpm,
            chordSymbols = safeChords
        )
        val fadeSamples = (sampleRate * 0.30f).roundToInt().coerceAtLeast(1)
        val outPcm = ByteArray(totalSamples * 2)
        val outBuf = ByteBuffer.wrap(outPcm).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalSamples) {
            val envOut = if (i > totalSamples - fadeSamples) {
                ((totalSamples - i).toFloat() / fadeSamples).coerceIn(0f, 1f)
            } else {
                1f
            }
            val limited = tanh(track[i] * 1.15f * envOut)
            outBuf.putShort((limited * 32760f).roundToInt().coerceIn(-32767, 32767).toShort())
        }
        return wrapPcm16MonoAsWav(outPcm, sampleRate)
    }

    private fun midiToHz(midi: Int): Float {
        return (440.0 * 2.0.pow((midi - 69) / 12.0)).toFloat()
    }

    suspend fun mixVocalWithInstrumentalToFile(
        vocalRawBytes: ByteArray,
        vocalMimeType: String,
        genre: SongGenrePreset,
        bpm: Int,
        chords: List<String>,
        instrumentalMixLevel: Float,
        outputFile: File
    ): Result<Long> = withContext(Dispatchers.Default) {
        try {
            val (vocalPcm, sampleRate) = decodeRawToMonoFloat(vocalRawBytes, vocalMimeType)
            if (vocalPcm.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Audio vokal kosong."))
            }
            val wavBytes = mixVocalAndBackingToWavBytes(
                vocalSamples = vocalPcm,
                sampleRate = sampleRate,
                genre = genre,
                bpm = bpm,
                chords = chords,
                instrumentalMixLevel = instrumentalMixLevel
            )
            FileOutputStream(outputFile).use { it.write(wavBytes) }
            val totalSamples = (wavBytes.size - 44).coerceAtLeast(0) / 2
            val durationMs = (totalSamples.toLong() * 1000L) / sampleRate.toLong()
            Result.success(durationMs)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun mixVocalAndBackingToWavBytes(
        vocalSamples: FloatArray,
        sampleRate: Int,
        genre: SongGenrePreset,
        bpm: Int,
        chords: List<String>,
        instrumentalMixLevel: Float
    ): ByteArray {
        val safeBpm = bpm.coerceIn(65, 155)
        val safeMix = instrumentalMixLevel.coerceIn(0f, 1f)
        val introSamples = (sampleRate * INTRO_MS) / 1000
        val outroSamples = (sampleRate * OUTRO_MS) / 1000
        val totalSamples = introSamples + vocalSamples.size + outroSamples

        // Normalize vocal lightly so backing & vocal balance stays consistent across voices
        var peakVocal = 0.01f
        for (s in vocalSamples) {
            val a = kotlin.math.abs(s)
            if (a > peakVocal) peakVocal = a
        }
        val vocalGain = (0.85f / peakVocal).coerceIn(0.6f, 2.2f)

        // Subtle studio vocal presence reverb (short early reflections)
        val wetVocal = FloatArray(totalSamples)
        for (i in vocalSamples.indices) {
            val targetIdx = introSamples + i
            val dry = vocalSamples[i] * vocalGain
            wetVocal[targetIdx] += dry
            val tap1 = targetIdx + (sampleRate * 0.028f).roundToInt()
            val tap2 = targetIdx + (sampleRate * 0.062f).roundToInt()
            if (tap1 < totalSamples) wetVocal[tap1] += dry * 0.14f
            if (tap2 < totalSamples) wetVocal[tap2] += dry * 0.08f
        }

        val backing = synthesizeBackingTrack(
            totalSamples = totalSamples,
            sampleRate = sampleRate,
            genre = genre,
            bpm = safeBpm,
            chordSymbols = chords.ifEmpty { genre.defaultChords }
        )

        // Mix vocal over backing (slight vocal ducking on backing for clarity + smooth outro fade)
        val outPcm = ByteArray(totalSamples * 2)
        val outBuf = ByteBuffer.wrap(outPcm).order(ByteOrder.LITTLE_ENDIAN)
        val fadeInLen = (sampleRate * 0.25f).roundToInt().coerceAtLeast(1)
        val fadeOutLen = (outroSamples * 0.85f).roundToInt().coerceAtLeast(1)
        val fadeOutStart = totalSamples - fadeOutLen
        val backingVolume = 0.62f * safeMix

        for (i in 0 until totalSamples) {
            val envIn = if (i < fadeInLen) i.toFloat() / fadeInLen else 1f
            val envOut = if (i > fadeOutStart) {
                ((totalSamples - i).toFloat() / fadeOutLen).coerceIn(0f, 1f)
            } else {
                1f
            }
            val mixed = wetVocal[i] * 0.92f + backing[i] * backingVolume * envIn * envOut
            val limited = tanh(mixed * 0.95f)
            val quantized = (limited * 32760f).roundToInt().coerceIn(-32767, 32767).toShort()
            outBuf.putShort(quantized)
        }

        return wrapPcm16MonoAsWav(outPcm, sampleRate)
    }

    fun synthesizeBackingTrack(
        totalSamples: Int,
        sampleRate: Int,
        genre: SongGenrePreset,
        bpm: Int,
        chordSymbols: List<String>
    ): FloatArray {
        val output = FloatArray(totalSamples)
        if (totalSamples <= 0) return output

        val chords = (chordSymbols.ifEmpty { genre.defaultChords }).map { parseChordNotes(it) }
        val secondsPerBeat = 60.0 / bpm.coerceIn(65, 155)
        val stepSeconds = secondsPerBeat / 4.0 // 16th-note grid
        val samplesPerStep = (stepSeconds * sampleRate).roundToInt().coerceAtLeast(64)
        val stepsPerBar = 16

        var phase = 0
        var lfsr = 0x5A3C19

        val totalSteps = (totalSamples / samplesPerStep) + 1
        for (stepIdx in 0 until totalSteps) {
            val stepStart = stepIdx * samplesPerStep
            if (stepStart >= totalSamples) break
            val stepInBar = stepIdx % stepsPerBar
            val barIdx = stepIdx / stepsPerBar
            val chord = chords[barIdx % chords.size]

            // 1. Chord pad / warm synth keys on bar beats + genre arpeggio
            val isChordHit = when (genre.id) {
                "edm_synth" -> stepInBar % 2 == 0
                "dangdut_koplo" -> stepInBar in listOf(0, 3, 6, 8, 11, 14)
                "hiphop_rap" -> stepInBar in listOf(0, 6, 12)
                else -> stepInBar in listOf(0, 4, 8, 12)
            }
            if (isChordHit) {
                val arpNote = if (genre.id == "edm_synth" || genre.id == "pop_akustik") {
                    chord.triadHz[(stepInBar / 2) % chord.triadHz.size]
                } else {
                    null
                }
                val noteLen = min(
                    (samplesPerStep * if (genre.id == "ballad_rnb" || genre.id == "lofi_chill") 7 else 3),
                    totalSamples - stepStart
                )
                for (n in 0 until noteLen) {
                    val t = n.toFloat() / sampleRate
                    val env = (1f - exp(-t * 45f)) * exp(-t * if (genre.id == "ballad_rnb") 2.2f else 5.2f)
                    var sum = 0f
                    chord.triadHz.forEach { freq ->
                        val s = sin(2.0 * PI * freq * t).toFloat()
                        val overtone = 0.22f * sin(4.0 * PI * freq * t).toFloat()
                        sum += (s + overtone)
                    }
                    sum /= chord.triadHz.size
                    if (arpNote != null) {
                        sum += 0.25f * sin(2.0 * PI * arpNote * 2.0 * t).toFloat()
                    }
                    output[stepStart + n] += sum * env * 0.26f
                }
            }

            // 2. Bassline groove
            val isBassHit = when (genre.id) {
                "edm_synth" -> stepInBar % 4 == 2 || stepInBar % 4 == 0
                "dangdut_koplo" -> stepInBar in listOf(0, 3, 4, 7, 8, 11, 12, 14)
                "hiphop_rap" -> stepInBar in listOf(0, 3, 8, 10)
                "rock_anthem" -> stepInBar % 2 == 0
                else -> stepInBar in listOf(0, 6, 8, 12)
            }
            if (isBassHit) {
                val bassLen = min(samplesPerStep * 3, totalSamples - stepStart)
                val bassFreq = if (stepInBar == 14) chord.bassHz * 1.5f else chord.bassHz
                for (n in 0 until bassLen) {
                    val t = n.toFloat() / sampleRate
                    val env = (1f - exp(-t * 80f)) * exp(-t * 5.8f)
                    val fundamental = sin(2.0 * PI * bassFreq * t).toFloat()
                    val harmonic = 0.30f * sin(4.0 * PI * bassFreq * t).toFloat()
                    output[stepStart + n] += (fundamental + harmonic) * env * 0.34f
                }
            }

            // 3. Kick Drum
            val isKick = when (genre.id) {
                "edm_synth" -> stepInBar % 4 == 0
                "hiphop_rap" -> stepInBar in listOf(0, 3, 7, 10, 14)
                "dangdut_koplo" -> stepInBar in listOf(0, 6, 8, 11, 14)
                "ballad_rnb" -> stepInBar in listOf(0, 8)
                "lofi_chill" -> stepInBar in listOf(0, 6, 10)
                else -> stepInBar in listOf(0, 8, 10)
            }
            if (isKick) {
                val kickLen = min((sampleRate * 0.19f).roundToInt(), totalSamples - stepStart)
                var kickPhase = 0.0
                for (n in 0 until kickLen) {
                    val t = n.toFloat() / sampleRate
                    val freq = 46f + 98f * exp(-t * 28f)
                    kickPhase += (2.0 * PI * freq) / sampleRate
                    val env = exp(-t * 14f)
                    output[stepStart + n] += sin(kickPhase).toFloat() * env * 0.52f
                }
            }

            // 4. Snare / Rim / Kendang accent
            val isSnare = when (genre.id) {
                "dangdut_koplo" -> stepInBar in listOf(3, 4, 7, 12, 15)
                "ballad_rnb" -> stepInBar == 8
                else -> stepInBar == 4 || stepInBar == 12
            }
            if (isSnare) {
                val snareLen = min((sampleRate * 0.14f).roundToInt(), totalSamples - stepStart)
                for (n in 0 until snareLen) {
                    val t = n.toFloat() / sampleRate
                    lfsr = (lfsr * 1664525 + 1013904223)
                    val noise = ((lfsr shr 16) and 0x7FFF) / 16384f - 1f
                    val toneFreq = if (genre.id == "dangdut_koplo") 260f - 70f * exp(-t * 20f) else 185f
                    val body = sin(2.0 * PI * toneFreq * t).toFloat()
                    val env = exp(-t * if (genre.id == "dangdut_koplo") 22f else 18f)
                    val snareMix = if (genre.id == "dangdut_koplo") body * 0.7f + noise * 0.3f else body * 0.35f + noise * 0.65f
                    output[stepStart + n] += snareMix * env * 0.32f
                }
            }

            // 5. Hi-Hat groove
            val isHat = when (genre.id) {
                "hiphop_rap", "edm_synth", "dangdut_koplo" -> stepInBar % 2 == 1 || stepInBar % 4 == 0
                "ballad_rnb" -> stepInBar % 4 == 2
                else -> stepInBar % 2 == 0
            }
            if (isHat) {
                val hatLen = min((sampleRate * 0.045f).roundToInt(), totalSamples - stepStart)
                var prevNoise = 0f
                for (n in 0 until hatLen) {
                    val t = n.toFloat() / sampleRate
                    lfsr = (lfsr * 1664525 + 1013904223)
                    val rawNoise = ((lfsr shr 16) and 0x7FFF) / 16384f - 1f
                    val hpNoise = rawNoise - prevNoise * 0.85f
                    prevNoise = rawNoise
                    val env = exp(-t * 68f)
                    output[stepStart + n] += hpNoise * env * 0.14f
                }
            }

            phase++
        }

        return output
    }

    private fun decodeRawToMonoFloat(rawBytes: ByteArray, mimeType: String): Pair<FloatArray, Int> {
        if (rawBytes.isEmpty()) return FloatArray(0) to DEFAULT_SAMPLE_RATE

        val isWav = mimeType.contains("wav", ignoreCase = true) ||
            (rawBytes.size >= 44 &&
                rawBytes[0] == 'R'.code.toByte() &&
                rawBytes[1] == 'I'.code.toByte() &&
                rawBytes[2] == 'F'.code.toByte() &&
                rawBytes[3] == 'F'.code.toByte())

        return if (isWav && rawBytes.size > 44) {
            val header = ByteBuffer.wrap(rawBytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
            val sampleRate = header.getInt(24).takeIf { it in 8_000..96_000 } ?: DEFAULT_SAMPLE_RATE
            val channels = header.getShort(22).toInt().takeIf { it in 1..2 } ?: 1
            val dataOffset = findDataChunkOffset(rawBytes) ?: 44
            val pcmLen = (rawBytes.size - dataOffset).coerceAtLeast(0)
            val totalSamples = pcmLen / (2 * channels)
            val buf = ByteBuffer.wrap(rawBytes, dataOffset, pcmLen).order(ByteOrder.LITTLE_ENDIAN)
            val samples = FloatArray(totalSamples)
            for (i in 0 until totalSamples) {
                samples[i] = if (channels == 1) {
                    buf.getShort(i * 2) / 32768f
                } else {
                    (buf.getShort(i * 4) + buf.getShort(i * 4 + 2)) / 65536f
                }
            }
            samples to sampleRate
        } else {
            val sampleRate = Regex("rate=(\\d+)").find(mimeType)?.groupValues?.get(1)?.toIntOrNull()
                ?: DEFAULT_SAMPLE_RATE
            val totalSamples = rawBytes.size / 2
            val buf = ByteBuffer.wrap(rawBytes, 0, totalSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
            val samples = FloatArray(totalSamples) { i -> buf.getShort(i * 2) / 32768f }
            samples to sampleRate
        }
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

    private fun wrapPcm16MonoAsWav(pcmData: ByteArray, sampleRate: Int): ByteArray {
        val byteRate = sampleRate * 2
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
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
            System.arraycopy(pcmData, 0, this, 44, dataSize)
        }
    }
}
