package com.example.ai

import android.util.Log
import com.example.data.model.ChordVoicingGuide
import com.example.data.model.DubbingAudioTranslation
import com.example.data.model.DubbingLanguage
import com.example.data.model.DuetMode
import com.example.data.model.DuetTurnLine
import com.example.data.model.GeneratedChordSheet
import com.example.data.model.GeneratedDuetPlan
import com.example.data.model.GeneratedSongPlan
import com.example.data.model.SongChordSection
import com.example.data.model.SongGenrePreset
import com.example.data.model.SpeakerSlot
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

    private val songPlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy song title matching the theme (max 70 chars)"),
            "bpm" to Schema.integer(description = "Tempo in beats per minute matching genre (between 65 and 155)"),
            "musicalKey" to Schema.string(description = "Musical key signature like 'C Major' or 'A Minor'"),
            "chordProgression" to Schema.array(
                items = Schema.string(description = "Standard chord symbol such as C, G, Am, F, Dm, Em, A, D, E, B, C#m"),
                description = "4-chord progression matching the genre and mood"
            ),
            "lyrics" to Schema.string(description = "Singable song lyrics with short rhythmic lines grouped into Verse and Chorus, clear punctuation, no sound effect tags or brackets (max 1200 chars)"),
            "vocalDeliveryCue" to Schema.string(description = "English singing vocal direction describing rhythm, melody flow, phrasing, and emotion (max 300 chars)")
        )
    )

    private fun songConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = songPlanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySongModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = songConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackSongModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = songConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val dubbingAudioSchema = Schema.obj(
        properties = mapOf(
            "detectedOriginalText" to Schema.string(description = "Accurate verbatim transcription of what was spoken in the audio sample"),
            "translatedDubScript" to Schema.string(description = "Natural, timing-matched dubbing script in the target language preserving emotion and tone (no stage brackets)"),
            "baseVoiceId" to Schema.enumeration(
                values = listOf("Kore", "Puck", "Charon", "Fenrir", "Aoede", "Zephyr", "Leda", "Orus"),
                description = "Closest matching voice persona matching original speaker"
            ),
            "vocalCharacter" to Schema.string(description = "Short Indonesian vocal summary (max 140 chars)"),
            "directionPrompt" to Schema.string(description = "English TTS direction preserving speaker cadence and vocal texture for dubbing")
        )
    )

    private fun dubbingAudioConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dubbingAudioSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDubAudioModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = dubbingAudioConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackDubAudioModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = dubbingAudioConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val duetPlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy title for this duet or dialogue (max 70 chars)"),
            "bpm" to Schema.integer(description = "Suggested musical BPM if song duet (75-145)"),
            "chordProgression" to Schema.array(
                items = Schema.string(),
                description = "4 chords like C, G, Am, F"
            ),
            "turns" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "speaker" to Schema.enumeration(values = listOf("A", "B")),
                        "text" to Schema.string(description = "Spoken dialogue line or singable verse/chorus line without speaker labels or brackets")
                    )
                ),
                description = "Alternating turns between Speaker A and Speaker B (4 to 8 turns)"
            )
        )
    )

    private fun duetConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = duetPlanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDuetModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = duetConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackDuetModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = duetConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val chordSheetSchema = Schema.obj(
        properties = mapOf(
            "musicalKey" to Schema.string(description = "Detected musical key like 'C Major', 'G Major', or 'A Minor'"),
            "bpm" to Schema.integer(description = "Song tempo in BPM (65-155)"),
            "capoFret" to Schema.integer(description = "Recommended guitar capo fret from 0 to 5"),
            "strummingPattern" to Schema.string(description = "Rhythm strumming pattern e.g. 'D - D U - U D U'"),
            "progression" to Schema.array(
                items = Schema.string(description = "Standard chord symbol e.g. C, G, Am, F, Em, Dm, D, A"),
                description = "Main 4 to 8 chord loop representing the song"
            ),
            "sections" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sectionName" to Schema.string(description = "e.g. Intro, Verse 1, Chorus, Verse 2, Bridge"),
                        "chords" to Schema.array(
                            items = Schema.string(),
                            description = "Chords used in this section"
                        ),
                        "lyricWithChords" to Schema.string(description = "Lyrics formatted with inline [Chord] tags placed right before syllables, e.g. '[C]Langit pagi me-[G]nyapa kota'")
                    )
                ),
                description = "Structured song sections with synchronized inline chord annotations"
            ),
            "voicings" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "chord" to Schema.string(description = "Chord symbol"),
                        "guitarFrets" to Schema.string(description = "6-string guitar fret notation like x32010 or 320003"),
                        "pianoNotes" to Schema.string(description = "Notes on piano like 'C - E - G'")
                    )
                ),
                description = "Playable voicing guide for every unique chord in the progression"
            )
        )
    )

    private fun chordSheetConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = chordSheetSchema
        maxOutputTokens = 6144
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryChordModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = chordSheetConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackChordModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = chordSheetConfig(ThinkingLevel.MINIMAL)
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

    suspend fun composeSongPlan(
        topicOrDraft: String,
        genre: SongGenrePreset,
        preferredTitle: String = ""
    ): Result<GeneratedSongPlan> {
        val cleanInput = topicOrDraft.trim()
        if (cleanInput.isBlank()) {
            return Result.failure(IllegalArgumentException("Masukkan topik, cerita, atau draf lirik lagu terlebih dahulu."))
        }

        val prompt = """
            Kamu adalah produser musik dan penulis lagu profesional.
            Berdasarkan input pengguna dan genre musik target, buat rancangan lagu lengkap yang siap dinyanyikan.
            Genre: ${genre.label} (tempo referensi sekitar ${genre.defaultBpm} BPM, progresi referensi ${genre.defaultChords.joinToString("-")}).
            ${if (preferredTitle.isNotBlank()) "Gunakan atau sempurnakan judul: ${preferredTitle.trim()}" else ""}

            Aturan lirik:
            - Pertahankan bahasa yang sama dengan input pengguna (jika input bahasa Indonesia, tulis lirik dalam bahasa Indonesia yang puitis, berima, dan enak dinyanyikan).
            - Jika pengguna sudah menulis lirik utuh, poles ritme & rimanya tanpa mengubah makna inti.
            - Tulis 2 bait singkat (Verse 1 + Chorus + Verse 2 singkat + Chorus penutup) agar durasi vokal pas dan bertenaga (maksimal ~16 baris pendek).
            - Jangan gunakan kurung siku seperti [Verse] atau [Chorus] atau emoji di dalam teks lirik, cukup pisahkan bait dengan baris kosong agar langsung enak dinyanyikan.

            Input pengguna:
            $cleanInput
        """.trimIndent()

        return try {
            val jsonString = runWithFallback(primarySongModel, fallbackSongModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Model AI tidak mengembalikan komposisi lagu."))
            }

            val json = JSONObject(jsonString)
            val chordsJson = json.optJSONArray("chordProgression")
            val parsedChords = buildList {
                if (chordsJson != null) {
                    for (i in 0 until chordsJson.length()) {
                        val c = chordsJson.optString(i).trim()
                        if (c.isNotEmpty()) add(c)
                    }
                }
            }.ifEmpty { genre.defaultChords }

            val cleanTitle = preferredTitle.trim().ifBlank {
                json.optString("title", "Lagu ${genre.label}").trim()
            }.ifBlank { "Lagu ${genre.label}" }.take(80)

            val bpm = json.optInt("bpm", genre.defaultBpm).coerceIn(65, 155)
            val keySig = json.optString("musicalKey", "C Major").ifBlank { "C Major" }.take(30)
            val rawLyrics = json.optString("lyrics", cleanInput)
                .replace(Regex("\\[[^\\]]+\\]"), "")
                .trim()
                .ifBlank { cleanInput }
                .take(1500)
            val cue = json.optString("vocalDeliveryCue", genre.musicalDirection)
                .ifBlank { genre.musicalDirection }
                .take(350)

            Result.success(
                GeneratedSongPlan(
                    title = cleanTitle,
                    genreId = genre.id,
                    bpm = bpm,
                    musicalKey = keySig,
                    chordProgression = parsedChords.take(8),
                    lyrics = rawLyrics,
                    vocalDeliveryCue = cue
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Song composition timed out", e)
            Result.failure(IllegalStateException("Pembuatan komposisi lagu timeout. Coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Song composition failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateSingingVocalAudio(
        lyrics: String,
        baseVoiceId: String,
        directionPrompt: String,
        genre: SongGenrePreset,
        bpm: Int,
        vocalCue: String
    ): Result<GeneratedSpeechAudio> {
        val cleanLyrics = lyrics
            .replace(Regex("\\[[^\\]]+\\]"), "")
            .trim()
        if (cleanLyrics.isBlank()) {
            return Result.failure(IllegalArgumentException("Lirik lagu tidak boleh kosong."))
        }

        val singingStyle = buildString {
            append("Perform these song lyrics vocally in a rhythmic, melodic, musical singing/vocal cadence ")
            append("for ${genre.label} music at $bpm BPM. ")
            if (directionPrompt.isNotBlank()) {
                append("Voice persona: ").append(directionPrompt.trim()).append(". ")
            }
            if (vocalCue.isNotBlank()) {
                append("Musical feel: ").append(vocalCue.trim()).append(". ")
            } else {
                append("Musical feel: ").append(genre.musicalDirection).append(". ")
            }
            append("Keep steady musical meter between lines.")
        }

        val ttsPrompt = "Sing and perform rhythmically with the following vocal direction ($singingStyle):\n\n$cleanLyrics"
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
                Result.failure(IllegalStateException("Model vokal AI tidak menghasilkan audio. Coba persingkat lirik atau ulangi."))
            } else {
                Result.success(GeneratedSpeechAudio(bytes, detectedMimeType))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Singing vocal TTS timed out", e)
            Result.failure(IllegalStateException("Proses generate vokal lagu melebihi batas waktu. Coba lirik lebih singkat."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Singing vocal TTS failed", e)
            Result.failure(e)
        }
    }

    suspend fun translateScriptForDubbing(
        sourceText: String,
        targetLanguage: DubbingLanguage,
        emotionStyle: String,
        onPartialText: (String) -> Unit
    ): Result<String> {
        val clean = sourceText.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tulis naskah yang ingin diterjemahkan untuk dubbing."))
        }
        val prompt = """
            Kamu adalah sutradara dubbing dan penerjemah audio profesional.
            Terjemahkan dan adaptasikan naskah voice over berikut ke bahasa target: ${targetLanguage.label} (${targetLanguage.nativeLabel}).
            Aturan penting:
            - Sesuaikan ritme kalimat dan panjang suku kata agar pas diucapkan dengan intonasi dubbing alami (${targetLanguage.dubbingInstruction}).
            - Pertahankan nuansa emosi: $emotionStyle.
            - Keluarkan HANYA naskah siap baca dalam bahasa ${targetLanguage.nativeLabel}, tanpa catatan, tanpa tanda kutip pembungkus, tanpa label panggung.

            Naskah sumber:
            $clean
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
                Result.failure(IllegalStateException("AI tidak mengembalikan hasil terjemahan dubbing."))
            } else {
                Result.success(fullText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Dubbing translation timed out", e)
            Result.failure(IllegalStateException("Terjemahan dubbing timeout. Coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Dubbing translation failed", e)
            Result.failure(e)
        }
    }

    suspend fun transcribeAndTranslateAudioForDubbing(
        audioBytes: ByteArray,
        mimeType: String,
        targetLanguage: DubbingLanguage,
        emotionStyle: String
    ): Result<DubbingAudioTranslation> {
        if (audioBytes.size > 18 * 1024 * 1024) {
            return Result.failure(IllegalArgumentException("Ukuran audio melebihi batas 18 MB."))
        }
        val prompt = content {
            inlineData(audioBytes, mimeType)
            text(
                """
                Listen carefully to the voice recording above.
                1. Transcribe the spoken words verbatim into detectedOriginalText.
                2. Translate and naturally adapt those spoken words into ${targetLanguage.label} (${targetLanguage.nativeLabel}) for timing-matched voice dubbing (${targetLanguage.dubbingInstruction}) with $emotionStyle mood.
                3. Detect the original speaker's vocal DNA and pick the closest baseVoiceId (Kore, Puck, Charon, Fenrir, Aoede, Zephyr, Leda, Orus) and English directionPrompt.
                Return strict JSON matching the schema.
                """.trimIndent()
            )
        }
        return try {
            val jsonStr = runWithFallback(primaryDubAudioModel, fallbackDubAudioModel) { model ->
                val buf = StringBuilder()
                model.generateContentStream(prompt).collect { chunk -> buf.append(chunk.text.orEmpty()) }
                buf.toString()
            }
            if (jsonStr.isBlank()) {
                return Result.failure(IllegalStateException("AI gagal memproses dubbing audio."))
            }
            val json = JSONObject(jsonStr)
            val baseVoice = json.optString("baseVoiceId", "Kore")
                .takeIf { it in StudioCatalog.allowedBaseVoiceIds } ?: "Kore"
            Result.success(
                DubbingAudioTranslation(
                    detectedOriginalText = json.optString("detectedOriginalText", "").trim(),
                    translatedDubScript = json.optString("translatedDubScript", "").trim(),
                    baseVoiceId = baseVoice,
                    vocalCharacter = json.optString("vocalCharacter", "Karakter vokal dubbing natural").take(160),
                    directionPrompt = json.optString("directionPrompt", "Deliver with natural timing-matched dubbing expression.").take(450)
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Audio dubbing translation timed out", e)
            Result.failure(IllegalStateException("Proses dubbing audio melebihi batas waktu."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Audio dubbing failed", e)
            Result.failure(e)
        }
    }

    suspend fun composeDuetPlan(
        topic: String,
        mode: DuetMode,
        speakerAName: String,
        speakerBName: String,
        genre: SongGenrePreset
    ): Result<GeneratedDuetPlan> {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) {
            return Result.failure(IllegalArgumentException("Masukkan topik dialog atau tema duet terlebih dahulu."))
        }
        val modeDesc = if (mode == DuetMode.SONG_DUET) {
            "LAGU DUET musikal bergenre ${genre.label} (~${genre.defaultBpm} BPM) dengan bait bersahut-sahutan antara Penyanyi A ($speakerAName) dan Penyanyi B ($speakerBName)."
        } else {
            "DIALOG / PODCAST 2 pembicara alami yang ekspresif dan mengalir antara Pembicara A ($speakerAName) dan Pembicara B ($speakerBName)."
        }
        val prompt = """
            Kamu adalah penulis naskah dialog & lagu duet profesional.
            Buat $modeDesc
            Topik / Ide: $cleanTopic
            Aturan:
            - Buat 4 sampai 6 giliran (turns) bergantian antara A dan B yang ringkas dan enak didengar (masing-masing 1–2 kalimat singkat).
            - Gunakan bahasa yang sama dengan input pengguna (default bahasa Indonesia yang hidup dan natural).
            - Jangan sertakan nama pembicara, tanda kurung, atau emoji di dalam field 'text'.
            Return strict JSON matching schema.
        """.trimIndent()

        return try {
            val jsonStr = runWithFallback(primaryDuetModel, fallbackDuetModel) { model ->
                val buf = StringBuilder()
                model.generateContentStream(prompt).collect { chunk -> buf.append(chunk.text.orEmpty()) }
                buf.toString()
            }
            if (jsonStr.isBlank()) {
                return Result.failure(IllegalStateException("AI tidak menghasilkan naskah duet."))
            }
            val json = JSONObject(jsonStr)
            val title = json.optString("title", if (mode == DuetMode.SONG_DUET) "Lagu Duet" else "Dialog Studio")
                .ifBlank { "Duet Studio" }.take(70)
            val bpm = json.optInt("bpm", genre.defaultBpm).coerceIn(70, 150)
            val chordsArr = json.optJSONArray("chordProgression")
            val chords = buildList {
                if (chordsArr != null) {
                    for (i in 0 until chordsArr.length()) {
                        val c = chordsArr.optString(i).trim()
                        if (c.isNotEmpty()) add(c)
                    }
                }
            }.ifEmpty { genre.defaultChords }

            val turnsArr = json.optJSONArray("turns")
            val turns = buildList {
                if (turnsArr != null) {
                    for (i in 0 until turnsArr.length()) {
                        val obj = turnsArr.optJSONObject(i) ?: continue
                        val spk = if (obj.optString("speaker").uppercase() == "B") SpeakerSlot.B else SpeakerSlot.A
                        val txt = obj.optString("text").trim()
                        if (txt.isNotEmpty()) {
                            add(DuetTurnLine(id = "turn_${System.currentTimeMillis()}_$i", speaker = spk, text = txt))
                        }
                    }
                }
            }
            if (turns.isEmpty()) {
                return Result.failure(IllegalStateException("Daftar dialog duet kosong."))
            }
            Result.success(GeneratedDuetPlan(title = title, turns = turns, bpm = bpm, chordProgression = chords))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Duet compose timed out", e)
            Result.failure(IllegalStateException("Pembuatan naskah duet timeout. Coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Duet compose failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateChordsFromSong(
        audioBytes: ByteArray?,
        lyrics: String,
        songTitle: String,
        genreLabel: String,
        bpm: Int,
        hintChords: List<String>
    ): Result<GeneratedChordSheet> {
        val cleanLyrics = lyrics.trim()
        if (cleanLyrics.isBlank() && (audioBytes == null || audioBytes.isEmpty())) {
            return Result.failure(IllegalArgumentException("Lirik atau audio lagu belum tersedia untuk analisis chord."))
        }

        val instruction = """
            Kamu adalah arranger musik dan transkriber chord gitar/piano profesional.
            Analisis lagu yang baru di-generate berikut ini${if (audioBytes != null && audioBytes.size <= 18 * 1024 * 1024) " (dengarkan juga file audio lagunya di atas)" else ""}:
            Judul Lagu: $songTitle
            Genre: $genreLabel
            Tempo Referensi: $bpm BPM
            Referensi Progresi Awal: ${hintChords.joinToString(" - ").ifBlank { "C - G - Am - F" }}

            Lirik Lagu:
            $cleanLyrics

            Tugasmu:
            1. Tentukan tangga nada (musicalKey), BPM, posisi Capo gitar terbaik (0-5), dan pola genjrengan (strummingPattern).
            2. Susun progresi chord utama yang harmonis, enak dimainkan di gitar/piano, dan selaras dengan lirik & nuansa lagu.
            3. Bagi lirik ke dalam bagian lagu (Intro, Verse 1, Chorus, Verse 2, dll.) dan sisipkan penanda chord dalam kurung siku [C], [G], [Am], [F], [Dm], [Em], dll. tepat di bagian pergantian akor dalam lyricWithChords.
            4. Berikan panduan jari gitar (guitarFrets format 6 senar mis. 'x32010') dan nada piano (pianoNotes mis. 'C - E - G') untuk setiap chord unik.
            Keluarkan JSON ketat sesuai schema.
        """.trimIndent()

        val promptContent = content {
            if (audioBytes != null && audioBytes.size in 45..(17 * 1024 * 1024)) {
                inlineData(audioBytes, "audio/wav")
            }
            text(instruction)
        }

        return try {
            val jsonStr = runWithFallback(primaryChordModel, fallbackChordModel) { model ->
                val buf = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
            if (jsonStr.isBlank()) {
                return Result.failure(IllegalStateException("AI tidak mengembalikan lembar chord lagu."))
            }

            val json = JSONObject(jsonStr)
            val musicalKey = json.optString("musicalKey", "C Major").ifBlank { "C Major" }.take(32)
            val detectedBpm = json.optInt("bpm", bpm).coerceIn(65, 155)
            val capo = json.optInt("capoFret", 0).coerceIn(0, 7)
            val strumming = json.optString("strummingPattern", "D - D U - U D U")
                .ifBlank { "D - D U - U D U" }
                .take(40)

            val progJson = json.optJSONArray("progression")
            val progression = buildList {
                if (progJson != null) {
                    for (i in 0 until progJson.length()) {
                        val c = progJson.optString(i).trim()
                        if (c.isNotEmpty()) add(c)
                    }
                }
            }.ifEmpty { hintChords.ifEmpty { listOf("C", "G", "Am", "F") } }

            val secJson = json.optJSONArray("sections")
            val sections = buildList {
                if (secJson != null) {
                    for (i in 0 until secJson.length()) {
                        val item = secJson.optJSONObject(i) ?: continue
                        val secName = item.optString("sectionName", "Bagian ${i + 1}").ifBlank { "Bagian ${i + 1}" }
                        val secChordsArr = item.optJSONArray("chords")
                        val secChords = buildList {
                            if (secChordsArr != null) {
                                for (j in 0 until secChordsArr.length()) {
                                    val c = secChordsArr.optString(j).trim()
                                    if (c.isNotEmpty()) add(c)
                                }
                            }
                        }.ifEmpty { progression }
                        val annotated = item.optString("lyricWithChords", "").trim()
                        if (annotated.isNotEmpty() || secChords.isNotEmpty()) {
                            add(SongChordSection(secName, secChords, annotated))
                        }
                    }
                }
            }

            val voicingsJson = json.optJSONArray("voicings")
            val voicings = buildList {
                if (voicingsJson != null) {
                    for (i in 0 until voicingsJson.length()) {
                        val item = voicingsJson.optJSONObject(i) ?: continue
                        val chord = item.optString("chord").trim()
                        val frets = item.optString("guitarFrets", "").trim()
                        val notes = item.optString("pianoNotes", "").trim()
                        if (chord.isNotEmpty()) {
                            add(ChordVoicingGuide(chord, frets.ifBlank { "-" }, notes.ifBlank { "-" }))
                        }
                    }
                }
            }

            Result.success(
                GeneratedChordSheet(
                    songTitle = songTitle.ifBlank { "Lagu AI" },
                    musicalKey = musicalKey,
                    bpm = detectedBpm,
                    capoFret = capo,
                    strummingPattern = strumming,
                    progression = progression.take(8),
                    sections = sections,
                    voicings = voicings
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Auto chord generation timed out", e)
            Result.failure(IllegalStateException("Proses auto generate chord melebihi batas waktu. Coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Auto chord generation failed", e)
            Result.failure(e)
        }
    }
}
