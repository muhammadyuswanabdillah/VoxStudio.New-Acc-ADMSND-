package com.example.audio

import com.example.data.model.AmbientMixSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Procedural DSP synthesizer & independent voice/background mixer for Voice Over projects.
 * Generates seamless ambient beds (rain, office chatter, night forest, cinematic drone, etc.)
 * and sound effects without relying on external network URLs or missing assets.
 */
object AmbientSoundEngine {

    private const val TWO_PI = 2.0 * PI

    fun synthesizeAmbientBed(
        trackId: String,
        totalSamples: Int,
        sampleRate: Int = 24_000,
        previewMode: Boolean = false
    ): FloatArray {
        if (totalSamples <= 0 || trackId == "none") return FloatArray(totalSamples.coerceAtLeast(0))

        val raw = when (trackId) {
            "rain_window" -> synthRainWindow(totalSamples, sampleRate)
            "office_chatter" -> synthOfficeChatter(totalSamples, sampleRate)
            "night_forest" -> synthNightForest(totalSamples, sampleRate)
            "ocean_waves" -> synthOceanWaves(totalSamples, sampleRate)
            "cozy_fireplace" -> synthCozyFireplace(totalSamples, sampleRate)
            "cinematic_drone" -> synthCinematicDrone(totalSamples, sampleRate)
            "suspense_pulse" -> synthSuspensePulse(totalSamples, sampleRate)
            "uplifting_pad" -> synthUpliftingPad(totalSamples, sampleRate)
            "sfx_whoosh" -> synthSfxWhoosh(totalSamples, sampleRate, previewMode)
            "sfx_chime" -> synthSfxChime(totalSamples, sampleRate, previewMode)
            "sfx_lofi_crackle" -> synthLofiCrackle(totalSamples, sampleRate)
            "sfx_clock_tick" -> synthClockTick(totalSamples, sampleRate)
            else -> synthRainWindow(totalSamples, sampleRate)
        }

        // Normalize gently so every preset starts from a consistent reference loudness (~0.35 peak / ~0.18 RMS)
        var maxPeak = 0f
        for (i in raw.indices) {
            val a = abs(raw[i])
            if (a > maxPeak) maxPeak = a
        }
        if (maxPeak > 1e-4f) {
            val normScale = 0.55f / maxPeak
            for (i in raw.indices) {
                raw[i] *= normScale
            }
        }
        return raw
    }

    /**
     * Mixes dry/FX-processed vocal samples with the chosen ambient track using independent gains
     * for Voice (`0f..1.5f`) and Ambient (`0f..1.0f`), plus optional voice-triggered Auto-Ducking.
     */
    fun mixVoiceAndAmbient(
        vocalSamples: FloatArray,
        sampleRate: Int,
        mixSettings: AmbientMixSettings
    ): FloatArray {
        if (vocalSamples.isEmpty()) return FloatArray(0)

        val voiceGain = mixSettings.voiceVolume.coerceIn(0f, 1.5f)
        if (mixSettings.trackId == "none") {
            return FloatArray(vocalSamples.size) { i -> vocalSamples[i] * voiceGain }
        }

        val ambientGain = mixSettings.ambientVolume.coerceIn(0f, 1.0f)
        val introSamples = (sampleRate * 0.45f).roundToInt().coerceAtLeast(0)
        val outroSamples = (sampleRate * 0.85f).roundToInt().coerceAtLeast(0)
        val totalSamples = introSamples + vocalSamples.size + outroSamples

        val ambient = synthesizeAmbientBed(
            trackId = mixSettings.trackId,
            totalSamples = totalSamples,
            sampleRate = sampleRate,
            previewMode = false
        )

        val fadeInSamples = (sampleRate * 0.35f).roundToInt().coerceAtLeast(1)
        val fadeOutSamples = (sampleRate * 0.75f).roundToInt().coerceAtLeast(1)

        // Envelope follower for Smart Auto-Ducking
        val attackCoeff = exp(-1.0 / (0.018 * sampleRate)).toFloat()
        val releaseCoeff = exp(-1.0 / (0.280 * sampleRate)).toFloat()
        var voiceEnv = 0f

        val mixed = FloatArray(totalSamples)
        for (i in 0 until totalSamples) {
            val vocalIdx = i - introSamples
            val vocalSample = if (vocalIdx in vocalSamples.indices) {
                vocalSamples[vocalIdx] * voiceGain
            } else {
                0f
            }

            val absVoice = abs(vocalSample)
            voiceEnv = if (absVoice > voiceEnv) {
                attackCoeff * voiceEnv + (1f - attackCoeff) * absVoice
            } else {
                releaseCoeff * voiceEnv + (1f - releaseCoeff) * absVoice
            }

            val duckFactor = if (mixSettings.autoDucking && ambientGain > 0f) {
                val speechStrength = ((voiceEnv - 0.02f) / 0.14f).coerceIn(0f, 1f)
                1f - (0.54f * speechStrength)
            } else {
                1f
            }

            val edgeEnv = when {
                i < fadeInSamples -> i.toFloat() / fadeInSamples.toFloat()
                i >= totalSamples - fadeOutSamples -> ((totalSamples - 1 - i).coerceAtLeast(0)).toFloat() / fadeOutSamples.toFloat()
                else -> 1f
            }

            val bgSample = ambient[i] * ambientGain * duckFactor * edgeEnv
            mixed[i] = vocalSample + bgSample
        }

        return mixed
    }

    suspend fun generatePreviewWavFile(
        trackId: String,
        outputFile: File,
        durationSec: Float = 4.5f,
        sampleRate: Int = 24_000
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val totalSamples = (durationSec * sampleRate).roundToInt().coerceAtLeast(sampleRate)
            val samples = synthesizeAmbientBed(
                trackId = trackId,
                totalSamples = totalSamples,
                sampleRate = sampleRate,
                previewMode = true
            )
            val fadeSamples = (0.18f * sampleRate).roundToInt().coerceAtLeast(1)
            val pcmBytes = ByteArray(totalSamples * 2)
            val pcmBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)

            for (i in 0 until totalSamples) {
                val env = when {
                    i < fadeSamples -> i.toFloat() / fadeSamples
                    i >= totalSamples - fadeSamples -> ((totalSamples - 1 - i).coerceAtLeast(0)).toFloat() / fadeSamples
                    else -> 1f
                }
                val limited = tanh(samples[i] * env * 1.15f)
                val s = (limited * 32760f).roundToInt().coerceIn(-32767, 32767).toShort()
                pcmBuf.putShort(s)
            }

            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { fos ->
                fos.write(buildWavHeader(pcmBytes.size, sampleRate))
                fos.write(pcmBytes)
            }
            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- Individual Procedural Sound Generators ----

    private fun synthRainWindow(totalSamples: Int, sampleRate: Int): FloatArray {
        val rng = Random(1042)
        val out = FloatArray(totalSamples)
        var b0 = 0f
        var b1 = 0f
        var b2 = 0f
        var lpWindow = 0f
        var dropEnv = 0f
        var dropPhase = 0.0
        var dropFreq = 1100.0

        for (i in 0 until totalSamples) {
            val white = rng.nextFloat() * 2f - 1f
            // Paul Kellet pink noise filter
            b0 = 0.99765f * b0 + white * 0.0990460f
            b1 = 0.96300f * b1 + white * 0.2965164f
            b2 = 0.57000f * b2 + white * 1.0526913f
            val pink = (b0 + b1 + b2 + white * 0.1848f) * 0.14f

            // Subtle rain density swell
            val swell = 0.85f + 0.15f * sin(TWO_PI * 0.22 * i / sampleRate).toFloat()
            lpWindow = 0.82f * lpWindow + 0.18f * (pink * swell)

            // Occasional raindrop patters on window glass
            if (rng.nextFloat() < 0.00055f) {
                dropEnv = 0.14f + rng.nextFloat() * 0.12f
                dropFreq = 750.0 + rng.nextDouble() * 1450.0
            }
            val drop = if (dropEnv > 0.001f) {
                dropPhase += TWO_PI * dropFreq / sampleRate
                val s = sin(dropPhase).toFloat() * dropEnv
                dropEnv *= 0.994f
                s
            } else {
                0f
            }

            out[i] = lpWindow + drop * 0.45f
        }
        return out
    }

    private fun synthOfficeChatter(totalSamples: Int, sampleRate: Int): FloatArray {
        val rng = Random(2077)
        val out = FloatArray(totalSamples)
        var roomAir = 0f
        var chatterA = 0f
        var chatterB = 0f
        var lpA = 0f
        var lpB = 0f
        var keyClickEnv = 0f
        var keyTonePhase = 0.0

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val noise1 = rng.nextFloat() * 2f - 1f
            val noise2 = rng.nextFloat() * 2f - 1f
            roomAir = 0.985f * roomAir + 0.015f * noise1

            // Simulate distant multi-talker syllable cadences (3.5 Hz and 5.2 Hz envelopes)
            val envA = max(0f, sin(TWO_PI * 1.9 * t + 0.4 * sin(TWO_PI * 0.37 * t)).toFloat())
            val envB = max(0f, sin(TWO_PI * 2.7 * t + 1.1 * sin(TWO_PI * 0.29 * t)).toFloat())

            val voiceBandA = sin(TWO_PI * (165.0 + 35.0 * sin(TWO_PI * 0.9 * t)) * t).toFloat() * 0.4f + noise1 * 0.6f
            val voiceBandB = sin(TWO_PI * (240.0 + 42.0 * cos(TWO_PI * 0.65 * t)) * t).toFloat() * 0.4f + noise2 * 0.6f

            lpA = 0.88f * lpA + 0.12f * (voiceBandA * envA)
            lpB = 0.86f * lpB + 0.14f * (voiceBandB * envB)
            chatterA = 0.92f * chatterA + 0.08f * lpA
            chatterB = 0.92f * chatterB + 0.08f * lpB

            // Soft distant keyboard clicks
            if (rng.nextFloat() < 0.00045f) {
                keyClickEnv = 0.22f + rng.nextFloat() * 0.14f
            }
            val click = if (keyClickEnv > 0.001f) {
                keyTonePhase += TWO_PI * 1850.0 / sampleRate
                val s = (sin(keyTonePhase).toFloat() * 0.6f + noise1 * 0.4f) * keyClickEnv
                keyClickEnv *= 0.92f
                s
            } else {
                0f
            }

            out[i] = roomAir * 0.38f + chatterA * 0.55f + chatterB * 0.48f + click
        }
        return out
    }

    private fun synthNightForest(totalSamples: Int, sampleRate: Int): FloatArray {
        val rng = Random(3091)
        val out = FloatArray(totalSamples)
        var windLp = 0f
        var windPrev = 0f

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val white = rng.nextFloat() * 2f - 1f
            val windMod = 0.55f + 0.45f * sin(TWO_PI * 0.18 * t).toFloat()
            windLp = 0.94f * windLp + 0.06f * white
            val wind = (windLp - windPrev * 0.82f) * windMod
            windPrev = windLp

            // Cricket chirp pulse: 1.4s cycle with 3 rapid chirps in the active burst
            val cycle = t % 1.45
            val cricketGate = if (cycle < 0.42) {
                val sub = (cycle * 14.0) % 1.0
                if (sub < 0.45) sin(PI * sub / 0.45).toFloat() else 0f
            } else {
                0f
            }
            val cricket = (sin(TWO_PI * 4120.0 * t) + 0.4 * sin(TWO_PI * 4280.0 * t)).toFloat() * 0.09f * cricketGate

            out[i] = wind * 0.65f + cricket
        }
        return out
    }

    private fun synthOceanWaves(totalSamples: Int, sampleRate: Int): FloatArray {
        val rng = Random(4410)
        val out = FloatArray(totalSamples)
        var brown = 0f
        var lp = 0f

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val white = rng.nextFloat() * 2f - 1f
            brown = (brown + white * 0.04f).coerceIn(-1f, 1f) * 0.996f

            // Slow ocean wave surge (~6.5s cycle)
            val wavePhase = (0.5 - 0.5 * cos(TWO_PI * 0.16 * t)).toFloat()
            val crest = wavePhase * wavePhase
            val foam = white * (0.04f + 0.18f * crest)
            val body = brown * (0.35f + 0.65f * wavePhase)
            val target = body + foam
            val alpha = 0.04f + 0.22f * crest
            lp = lp + alpha * (target - lp)
            out[i] = lp
        }
        return out
    }

    private fun synthCozyFireplace(totalSamples: Int, sampleRate: Int): FloatArray {
        val rng = Random(5150)
        val out = FloatArray(totalSamples)
        var hearth = 0f
        var crackleEnv = 0f
        var popPhase = 0.0
        var popFreq = 2600.0

        for (i in 0 until totalSamples) {
            val white = rng.nextFloat() * 2f - 1f
            hearth = 0.988f * hearth + 0.012f * white
            val flutter = 0.78f + 0.22f * sin(TWO_PI * 3.1 * i / sampleRate).toFloat()

            if (rng.nextFloat() < 0.00095f) {
                crackleEnv = 0.28f + rng.nextFloat() * 0.35f
                popFreq = 1900.0 + rng.nextDouble() * 2800.0
            }
            val crackle = if (crackleEnv > 0.002f) {
                popPhase += TWO_PI * popFreq / sampleRate
                val c = (white * 0.65f + sin(popPhase).toFloat() * 0.35f) * crackleEnv
                crackleEnv *= 0.87f
                c
            } else {
                0f
            }

            out[i] = hearth * 1.4f * flutter + crackle * 0.42f
        }
        return out
    }

    private fun synthCinematicDrone(totalSamples: Int, sampleRate: Int): FloatArray {
        val out = FloatArray(totalSamples)
        var lp = 0f
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val breathe = 0.72f + 0.28f * sin(TWO_PI * 0.14 * t).toFloat()
            val sub = sin(TWO_PI * 55.0 * t)
            val body = sin(TWO_PI * 110.0 * t) * 0.65 + sin(TWO_PI * 110.45 * t) * 0.55
            val fifth = sin(TWO_PI * 164.81 * t) * 0.35 * breathe
            val air = sin(TWO_PI * 220.0 * t) * 0.15 * (0.5 + 0.5 * cos(TWO_PI * 0.22 * t))
            val raw = ((sub + body + fifth + air) * 0.24).toFloat()
            lp = 0.90f * lp + 0.10f * raw
            out[i] = lp
        }
        return out
    }

    private fun synthSuspensePulse(totalSamples: Int, sampleRate: Int): FloatArray {
        val rng = Random(6661)
        val out = FloatArray(totalSamples)
        var lpNoise = 0f

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            // Dark pulse at 75 BPM (0.8s per beat)
            val beatPos = (t % 0.8) / 0.8
            val pulseEnv = exp(-beatPos * 6.5).toFloat()
            val bassThump = sin(TWO_PI * (52.0 + 18.0 * exp(-beatPos * 14.0)) * t).toFloat() * pulseEnv * 0.6f

            // Minor-second tension bed
            val tension = (sin(TWO_PI * 73.42 * t) * 0.35 + sin(TWO_PI * 77.78 * t) * 0.28).toFloat()
            val white = rng.nextFloat() * 2f - 1f
            lpNoise = 0.95f * lpNoise + 0.05f * white

            out[i] = bassThump + tension * 0.45f + lpNoise * 0.22f
        }
        return out
    }

    private fun synthUpliftingPad(totalSamples: Int, sampleRate: Int): FloatArray {
        val out = FloatArray(totalSamples)
        val freqs = doubleArrayOf(130.81, 196.00, 246.94, 293.66, 329.63) // Cmaj9
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            var acc = 0.0
            for (idx in freqs.indices) {
                val f = freqs[idx]
                val swell = 0.65 + 0.35 * sin(TWO_PI * (0.13 + idx * 0.04) * t)
                acc += (sin(TWO_PI * f * t) + 0.25 * sin(TWO_PI * (f * 1.002) * t)) * swell * 0.16
            }
            out[i] = acc.toFloat()
        }
        return out
    }

    private fun synthSfxWhoosh(totalSamples: Int, sampleRate: Int, previewMode: Boolean): FloatArray {
        val rng = Random(7701)
        val out = FloatArray(totalSamples)
        var lp = 0f
        var hpPrev = 0f
        var prevIn = 0f

        val cycleSec = if (previewMode) 2.2 else 4.2
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val inCycle = t % cycleSec
            val whooshDur = 1.15
            val white = rng.nextFloat() * 2f - 1f

            if (inCycle <= whooshDur && (previewMode || t <= 2.0)) {
                val p = (inCycle / whooshDur).toFloat()
                val env = sin(PI * p).toFloat()
                val cutoff = 0.04f + 0.48f * env
                lp += cutoff * (white - lp)
                val hp = lp - hpPrev * 0.85f
                hpPrev = lp
                val tailTone = sin(TWO_PI * (140.0 + 380.0 * env) * t).toFloat() * 0.12f * env
                out[i] = (hp * 0.85f + tailTone) * env
            } else {
                // Keep subtle room floor between whooshes
                lp = 0.97f * lp + 0.03f * (white * 0.05f)
                prevIn = lp
                out[i] = prevIn * 0.2f
            }
        }
        return out
    }

    private fun synthSfxChime(totalSamples: Int, sampleRate: Int, previewMode: Boolean): FloatArray {
        val out = FloatArray(totalSamples)
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50) // C5 E5 G5 C6
        val cycleSec = if (previewMode) 2.2 else 6.0

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            if (!previewMode && t > 2.6) {
                out[i] = 0f
                continue
            }
            val localT = t % cycleSec
            var acc = 0.0
            for (nIdx in notes.indices) {
                val startOffset = nIdx * 0.11
                if (localT >= startOffset) {
                    val dt = localT - startOffset
                    val env = exp(-dt * 3.4)
                    val f = notes[nIdx]
                    acc += (sin(TWO_PI * f * dt) + 0.22 * sin(TWO_PI * f * 2.0 * dt)) * env * 0.28
                }
            }
            out[i] = acc.toFloat()
        }
        return out
    }

    private fun synthLofiCrackle(totalSamples: Int, sampleRate: Int): FloatArray {
        val rng = Random(8808)
        val out = FloatArray(totalSamples)
        var lp = 0f
        var crackle = 0f

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val white = rng.nextFloat() * 2f - 1f
            lp = 0.95f * lp + 0.05f * white

            if (rng.nextFloat() < 0.0014f) {
                crackle = (rng.nextFloat() * 2f - 1f) * (0.28f + rng.nextFloat() * 0.35f)
            } else {
                crackle *= 0.80f
            }

            // Warm subtle turntable motor & tape hum
            val hum = (sin(TWO_PI * 60.0 * t) * 0.05 + sin(TWO_PI * 120.0 * t) * 0.03).toFloat()
            out[i] = lp * 0.38f + crackle * 0.45f + hum
        }
        return out
    }

    private fun synthClockTick(totalSamples: Int, sampleRate: Int): FloatArray {
        val rng = Random(9090)
        val out = FloatArray(totalSamples)
        val tickIntervalSamples = (sampleRate * 0.5).roundToInt().coerceAtLeast(1) // 120 ticks/min (0.5s)
        var tickPhase = 0.0

        for (i in 0 until totalSamples) {
            val beatIdx = i / tickIntervalSamples
            val posInBeat = i % tickIntervalSamples
            val isAccent = (beatIdx % 2) == 0
            val dt = posInBeat.toDouble() / sampleRate
            val env = exp(-dt * 95.0).toFloat()
            val freq = if (isAccent) 1950.0 else 1480.0
            tickPhase += TWO_PI * freq / sampleRate
            val noiseBurst = (rng.nextFloat() * 2f - 1f) * 0.35f
            val click = (sin(tickPhase).toFloat() * 0.65f + noiseBurst) * env
            val room = (rng.nextFloat() * 2f - 1f) * 0.015f
            out[i] = click * 0.7f + room
        }
        return out
    }

    private fun buildWavHeader(dataSize: Int, sampleRate: Int): ByteArray {
        val byteRate = sampleRate * 2
        val chunkSize = 36 + dataSize
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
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
    }
}
