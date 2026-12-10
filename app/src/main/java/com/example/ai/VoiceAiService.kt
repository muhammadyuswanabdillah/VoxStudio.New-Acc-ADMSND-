package com.example.ai

import android.util.Log
import com.example.data.model.StudioCatalog
import com.example.data.model.VoiceCloneAnalysis
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream

private const val TAG = "VoiceAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val TTS_TIMEOUT_MS = 45_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeneratedSpeechAudio(
    val audioBytes: ByteArray,
    val mimeType: String
)

@OptIn(PublicPreviewAPI::class)
class VoiceAiService {

    private val voiceAnalysisSchema = Schema.obj(
        properties = mapOf(
            "suggestedName" to Schema.string(description = "Short studio voice profile name, e.g. 'Clone: Hangat Studio'"),
            "baseVoiceId" to Schema.enumeration(
                values = listOf("Kore", "Puck", "Charon", "Fenrir", "Aoede", "Zephyr", "Leda", "Orus"),
                description = "Closest matching Gemini TTS base voice matching gender, pitch register, and warmth"
            ),
            "vocalCharacter" to Schema.string(description = "Concise Indonesian description of timbre, register, and vocal texture (max 180 chars)"),
            "accentStyle" to Schema.string(description = "Detected language, accent, and speaking rhythm (max 80 chars)"),
            "directionPrompt" to Schema.string(description = "Detailed English TTS performance style direction capturing cadence, breathing, warmth, pitch contour, and articulation (max 450 chars)"),
            "recommendedPitch" to Schema.double(description = "Fine pitch adjustment multiplier between 0.80 and 1.25 (1.0 is neutral)"),
            "recommendedSpeed" to Schema.double(description = "Fine speaking rate multiplier between 0.85 and 1.20 (1.0 is neutral)")
        )
    )

    private fun analysisConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = voiceAnalysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = analysisConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = analysisConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun scriptConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryScriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = scriptConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackScriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = scriptConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun createTtsModel(voiceId: String): GenerativeModel {
        val safeVoiceId = if (voiceId in StudioCatalog.allowedBaseVoiceIds) voiceId else "Kore"
        return Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-tts-preview",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice(safeVoiceId))
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeVoiceSample(
        audioBytes: ByteArray,
        mimeType: String,
        sampleFileName: String
    ): Result<VoiceCloneAnalysis> {
        if (audioBytes.size > 18 * 1024 * 1024) {
            return Result.failure(IllegalArgumentException("Ukuran audio sampel melebihi batas 18 MB."))
        }

        val prompt = content {
            inlineData(audioBytes, mimeType)
            text(
                """
                Listen carefully to the voice recording above. Analyze the speaker's vocal DNA for voice cloning:
                - Gender and vocal pitch register (bass, baritone, tenor, alto, soprano)
                - Timbre and texture (warm, raspy, bright, velvety, crisp, resonant)
                - Speaking tempo, rhythm, micro-pauses, and emotional energy
                - Language/accent nuance (e.g. Indonesian conversational, broadcast, English)

                Select the single closest baseVoiceId from:
                - Kore (warm clear female)
                - Aoede (bright energetic female)
                - Zephyr (poised professional female)
                - Leda (soft calm female)
                - Charon (deep calm baritone male)
                - Fenrir (powerful dramatic low male)
                - Puck (lively youthful male)
                - Orus (crisp broadcast male)

                Return strict JSON matching the schema.
                """.trimIndent()
            )
        }

        return try {
            val jsonString = runWithFallback(primaryAnalysisModel, fallbackAnalysisModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Model AI tidak mengembalikan hasil analisis suara."))
            }

            val json = JSONObject(jsonString)
            val baseVoice = json.optString("baseVoiceId", "Kore")
                .takeIf { it in StudioCatalog.allowedBaseVoiceIds } ?: "Kore"

            val analysis = VoiceCloneAnalysis(
                suggestedName = json.optString("suggestedName", "Clone Suara Saya")
                    .ifBlank { "Clone Suara Saya" }
                    .take(60),
                baseVoiceId = baseVoice,
                vocalCharacter = json.optString("vocalCharacter", "Karakter vokal natural dan ekspresif.")
                    .take(240),
                accentStyle = json.optString("accentStyle", "Natural Studio")
                    .take(120),
                directionPrompt = json.optString(
                    "directionPrompt",
                    "Speak naturally with balanced warmth, clear articulation, and steady studio cadence."
                ).take(600),
                recommendedPitch = json.optDouble("recommendedPitch", 1.0).coerceIn(0.80, 1.25),
                recommendedSpeed = json.optDouble("recommendedSpeed", 1.0).coerceIn(0.85, 1.20),
                sampleFileName = sampleFileName.take(120)
            )
            Result.success(analysis)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Voice analysis timed out", e)
            Result.failure(IllegalStateException("Analisis suara melebihi batas waktu. Coba klip audio lebih singkat."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun polishVoiceoverScript(
        topicOrDraft: String,
        emotionStyle: String,
        onPartialText: (String) -> Unit
    ): Result<String> {
        val cleanInput = topicOrDraft.trim()
        if (cleanInput.isBlank()) {
            return Result.failure(IllegalArgumentException("Masukkan topik atau draf naskah terlebih dahulu."))
        }
        val prompt = """
            Kamu adalah penulis naskah Voice Over profesional.
            Ubah atau sempurnakan teks/topik berikut menjadi naskah voice over yang siap dibacakan (natural diucapkan, ritme enak didengar, tanda baca jelas, tanpa label panggung/emoji/tanda kurung instruksi).
            Gaya emosi target: $emotionStyle.
            Pertahankan bahasa yang sama dengan input pengguna (jika input bahasa Indonesia, tulis dalam bahasa Indonesia yang natural).
            Maksimal 3 paragraf singkat agar pas dibacakan sebagai voice over.

            Input pengguna:
            $cleanInput
        """.trimIndent()

        return try {
            val fullText = runWithFallback(primaryScriptModel, fallbackScriptModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartialText(buffer.toString())
                    }
                }
                buffer.toString().trim()
            }
            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("Model AI tidak menghasilkan naskah."))
            } else {
                Result.success(fullText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Script polish timed out", e)
            Result.failure(IllegalStateException("Pembuatan naskah timeout. Silakan coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Script polish failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateVoiceoverAudio(
        scriptText: String,
        baseVoiceId: String,
        directionPrompt: String,
        emotionInstruction: String
    ): Result<GeneratedSpeechAudio> {
        val cleanScript = scriptText.trim()
        if (cleanScript.isBlank()) {
            return Result.failure(IllegalArgumentException("Naskah voice over tidak boleh kosong."))
        }

        val combinedStyle = buildString {
            if (directionPrompt.isNotBlank()) append(directionPrompt.trim())
            if (emotionInstruction.isNotBlank()) {
                if (isNotEmpty()) append(" Delivery mood: ")
                append(emotionInstruction.trim())
            }
        }.ifBlank { "Natural clear studio voice over delivery." }

        val ttsPrompt = if (combinedStyle.isNotBlank()) {
            "Read aloud in the following vocal style ($combinedStyle):\n\n$cleanScript"
        } else {
            cleanScript
        }

        val ttsContent = content {
            text(ttsPrompt)
        }

        return try {
            val model = createTtsModel(baseVoiceId)
            val audioStream = ByteArrayOutputStream()
            var detectedMimeType = "audio/pcm"

            withTimeout(TTS_TIMEOUT_MS) {
                model.generateContentStream(ttsContent).collect { chunk ->
                    chunk.candidates.forEach { candidate ->
                        candidate.content.parts.forEach { part ->
                            if (part is InlineDataPart) {
                                audioStream.write(part.inlineData)
                                if (part.mimeType.isNotBlank()) {
                                    detectedMimeType = part.mimeType
                                }
                            }
                        }
                    }
                }
            }

            val bytes = audioStream.toByteArray()
            if (bytes.isEmpty()) {
                Result.failure(IllegalStateException("Model TTS tidak menghasilkan data audio. Coba persingkat naskah atau coba lagi."))
            } else {
                Result.success(GeneratedSpeechAudio(bytes, detectedMimeType))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "TTS generation timed out", e)
            Result.failure(IllegalStateException("Proses generate suara melebihi batas waktu. Coba naskah yang lebih singkat."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "TTS generation failed", e)
            Result.failure(e)
        }
    }
}
