package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VoiceSourceType {
    CLONED,
    TEMPLATE
}

@Keep
@IgnoreExtraProperties
data class VoiceProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sourceType: String = VoiceSourceType.CLONED.name,
    val baseVoiceId: String = "Kore",
    val vocalCharacter: String = "",
    val accentStyle: String = "",
    val directionPrompt: String = "",
    val sampleFileName: String = "",
    val pitch: Double = 1.0,
    val speed: Double = 1.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceoverTake(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val scriptText: String = "",
    val voiceName: String = "",
    val voiceSourceType: String = VoiceSourceType.TEMPLATE.name,
    val baseVoiceId: String = "Kore",
    val emotionPreset: String = "Natural",
    val pitch: Double = 1.0,
    val speed: Double = 1.0,
    val durationMs: Long = 0L,
    val audioFileName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class TemplateVoice(
    val baseVoiceId: String,
    val displayName: String,
    val roleTag: String,
    val genderLabel: String,
    val vocalCharacter: String,
    val accentStyle: String,
    val directionPrompt: String,
    val defaultPitch: Double = 1.0,
    val defaultSpeed: Double = 1.0,
    val samplePreviewLine: String
)

data class EmotionPreset(
    val id: String,
    val label: String,
    val styleInstruction: String
)

data class VoiceCloneAnalysis(
    val suggestedName: String,
    val baseVoiceId: String,
    val vocalCharacter: String,
    val accentStyle: String,
    val directionPrompt: String,
    val recommendedPitch: Double,
    val recommendedSpeed: Double,
    val sampleFileName: String
)

data class VoiceEffectSettings(
    val reverb: Float = 0f,
    val pitchSemitones: Float = 0f,
    val pitchFineCents: Float = 0f,
    val formantShift: Float = 0f,
    val echo: Float = 0f,
    val noiseClean: Boolean = false,
    val enhanceClarity: Boolean = false
) {
    val totalPitchSemitones: Float
        get() = pitchSemitones + (pitchFineCents / 100f)

    val isDefault: Boolean
        get() = reverb <= 0.01f &&
            kotlin.math.abs(pitchSemitones) < 0.1f &&
            kotlin.math.abs(pitchFineCents) < 1f &&
            kotlin.math.abs(formantShift) < 0.1f &&
            echo <= 0.01f &&
            !noiseClean &&
            !enhanceClarity

    fun presetIdMatches(preset: VoiceEffectPreset): Boolean {
        return kotlin.math.abs(reverb - preset.settings.reverb) < 0.02f &&
            kotlin.math.abs(pitchSemitones - preset.settings.pitchSemitones) < 0.2f &&
            kotlin.math.abs(pitchFineCents - preset.settings.pitchFineCents) < 2f &&
            kotlin.math.abs(formantShift - preset.settings.formantShift) < 0.2f &&
            kotlin.math.abs(echo - preset.settings.echo) < 0.02f &&
            noiseClean == preset.settings.noiseClean &&
            enhanceClarity == preset.settings.enhanceClarity
    }
}

data class VoiceEffectPreset(
    val id: String,
    val label: String,
    val settings: VoiceEffectSettings
)

enum class AmbientCategory(val label: String) {
    ALL("Semua"),
    AMBIENCE("Ambience"),
    CINEMATIC("Sinematik"),
    SFX("Efek SFX")
}

data class AmbientTrackPreset(
    val id: String,
    val title: String,
    val category: AmbientCategory,
    val subtitle: String,
    val defaultMixLevel: Float,
    val recommendedDucking: Boolean,
    val durationHintLabel: String,
    val badgeLabel: String
)

data class AmbientMixSettings(
    val trackId: String = "none",
    val voiceVolume: Float = 1.0f,
    val ambientVolume: Float = 0.32f,
    val autoDucking: Boolean = true
) {
    val isActive: Boolean
        get() = trackId != "none" || kotlin.math.abs(voiceVolume - 1.0f) >= 0.02f
}

enum class SongVoiceSourceMode {
    TEMPLATE,
    UPLOAD,
    RECORD
}

data class SongGenrePreset(
    val id: String,
    val label: String,
    val tagline: String,
    val defaultBpm: Int,
    val defaultChords: List<String>,
    val musicalDirection: String
)

data class GeneratedSongPlan(
    val title: String,
    val genreId: String,
    val bpm: Int,
    val musicalKey: String,
    val chordProgression: List<String>,
    val lyrics: String,
    val vocalDeliveryCue: String
)

data class SongChordSection(
    val sectionName: String,
    val chords: List<String>,
    val lyricWithChords: String
)

data class ChordVoicingGuide(
    val chord: String,
    val guitarFrets: String,
    val pianoNotes: String
)

data class GeneratedChordSheet(
    val songTitle: String,
    val musicalKey: String,
    val bpm: Int,
    val capoFret: Int,
    val strummingPattern: String,
    val progression: List<String>,
    val sections: List<SongChordSection>,
    val voicings: List<ChordVoicingGuide>
)

data class DubbingLanguage(
    val code: String,
    val label: String,
    val nativeLabel: String,
    val dubbingInstruction: String
)

data class DubbingAudioTranslation(
    val detectedOriginalText: String,
    val translatedDubScript: String,
    val baseVoiceId: String,
    val vocalCharacter: String,
    val directionPrompt: String
)

enum class DuetMode {
    DIALOG,
    SONG_DUET
}

enum class SpeakerSlot {
    A,
    B
}

data class DuetTurnLine(
    val id: String,
    val speaker: SpeakerSlot,
    val text: String
)

data class GeneratedDuetPlan(
    val title: String,
    val turns: List<DuetTurnLine>,
    val bpm: Int,
    val chordProgression: List<String>
)

enum class ExportAudioFormat(
    val extension: String,
    val mimeType: String,
    val label: String
) {
    WAV("wav", "audio/wav", "WAV HD (Lossless)"),
    M4A("m4a", "audio/mp4", "M4A Ringan (AAC)")
}

object StudioCatalog {
    val templateVoices: List<TemplateVoice> = listOf(
        TemplateVoice(
            baseVoiceId = "Kore",
            displayName = "Nadia",
            roleTag = "Host Podcast",
            genderLabel = "Wanita • Hangat",
            vocalCharacter = "Jernih, hangat, intonasi komunikatif dan akrab",
            accentStyle = "Indonesia & English Natural",
            directionPrompt = "Speak in a warm, clear, approachable podcast host voice with natural conversational pauses and friendly emphasis.",
            defaultPitch = 1.0,
            defaultSpeed = 1.0,
            samplePreviewLine = "Halo semuanya, selamat datang kembali di obrolan studio hari ini!"
        ),
        TemplateVoice(
            baseVoiceId = "Charon",
            displayName = "Raka",
            roleTag = "Narator Dokumenter",
            genderLabel = "Pria • Bariton",
            vocalCharacter = "Dalam, tenang, berwibawa dengan resonansi studio",
            accentStyle = "Cinematic Deep Narration",
            directionPrompt = "Speak in a deep, composed, authoritative documentary narrator tone with deliberate pacing and rich vocal resonance.",
            defaultPitch = 0.96,
            defaultSpeed = 0.95,
            samplePreviewLine = "Di balik setiap suara yang kuat, ada cerita yang menunggu untuk didengar."
        ),
        TemplateVoice(
            baseVoiceId = "Aoede",
            displayName = "Salsa",
            roleTag = "Iklan & Reels",
            genderLabel = "Wanita • Energik",
            vocalCharacter = "Cerah, ekspresif, penuh semangat untuk promosi",
            accentStyle = "Upbeat Commercial",
            directionPrompt = "Speak with bright commercial energy, crisp articulation, enthusiastic upward inflections, and engaging advertising rhythm.",
            defaultPitch = 1.04,
            defaultSpeed = 1.06,
            samplePreviewLine = "Siap bikin kontenmu makin menonjol? Saatnya coba suara studio sekarang!"
        ),
        TemplateVoice(
            baseVoiceId = "Fenrir",
            displayName = "Bima",
            roleTag = "Trailer & Epik",
            genderLabel = "Pria • Bertenaga",
            vocalCharacter = "Tegas, berat, dramatis untuk trailer dan intro game",
            accentStyle = "Epic Dramatic Trailer",
            directionPrompt = "Speak with intense cinematic gravitas, powerful chest resonance, dramatic pauses, and bold trailer narration.",
            defaultPitch = 0.92,
            defaultSpeed = 0.94,
            samplePreviewLine = "Satu keputusan akan mengubah segalanya. Bersiaplah menghadapi babak baru."
        ),
        TemplateVoice(
            baseVoiceId = "Zephyr",
            displayName = "Tania",
            roleTag = "Presenter Bisnis",
            genderLabel = "Wanita • Profesional",
            vocalCharacter = "Modern, presisi, elegan untuk presentasi & e-learning",
            accentStyle = "Corporate Crisp",
            directionPrompt = "Speak with poised, articulate, modern corporate clarity, balanced tempo, and confident instructional delivery.",
            defaultPitch = 1.0,
            defaultSpeed = 1.0,
            samplePreviewLine = "Berikut adalah ringkasan strategi utama untuk kuartal berikutnya."
        ),
        TemplateVoice(
            baseVoiceId = "Puck",
            displayName = "Dika",
            roleTag = "Kreator & Story",
            genderLabel = "Pria • Lincah",
            vocalCharacter = "Ekspresif, lincah, cocok untuk YouTube & storytelling",
            accentStyle = "Expressive Creator",
            directionPrompt = "Speak with lively storytelling flair, dynamic pitch variety, youthful energy, and engaging conversational flow.",
            defaultPitch = 1.02,
            defaultSpeed = 1.04,
            samplePreviewLine = "Bayangin kalau kamu bisa ubah naskah teks jadi suara profesional dalam hitungan detik!"
        ),
        TemplateVoice(
            baseVoiceId = "Leda",
            displayName = "Maya",
            roleTag = "Audiobook & Tenang",
            genderLabel = "Wanita • Lembut",
            vocalCharacter = "Lembut, intim, menenangkan untuk cerita & meditasi",
            accentStyle = "Soft Intimate Calm",
            directionPrompt = "Speak softly and soothingly with gentle breath support, relaxed unhurried rhythm, and comforting warmth.",
            defaultPitch = 0.98,
            defaultSpeed = 0.92,
            samplePreviewLine = "Tarik napas perlahan, dan biarkan setiap kata mengalir dengan tenang."
        ),
        TemplateVoice(
            baseVoiceId = "Orus",
            displayName = "Arga",
            roleTag = "News & Radio",
            genderLabel = "Pria • Tegas",
            vocalCharacter = "Cepat, akurat, berkarakter penyiar berita radio",
            accentStyle = "Broadcast News Anchor",
            directionPrompt = "Speak in a crisp, authoritative broadcast news anchor style with sharp diction, steady cadence, and polished studio projection.",
            defaultPitch = 0.99,
            defaultSpeed = 1.05,
            samplePreviewLine = "Laporan utama malam ini: inovasi audio AI kini semakin dekat dengan kreator lokal."
        )
    )

    val emotionPresets: List<EmotionPreset> = listOf(
        EmotionPreset("Natural", "Natural", "natural, balanced, authentic studio delivery"),
        EmotionPreset("Energetic", "Energik", "upbeat, lively, enthusiastic, punchy commercial energy"),
        EmotionPreset("Calm", "Tenang", "calm, soothing, unhurried, gentle reassuring warmth"),
        EmotionPreset("Dramatic", "Dramatis", "cinematic, dramatic, intense gravitas with purposeful pauses"),
        EmotionPreset("News", "Berita", "crisp, authoritative broadcast news anchor diction"),
        EmotionPreset("Storyteller", "Bercerita", "expressive narrative storytelling with vivid vocal dynamics")
    )

    val voiceEffectPresets: List<VoiceEffectPreset> = listOf(
        VoiceEffectPreset("dry", "Asli", VoiceEffectSettings(reverb = 0f, pitchSemitones = 0f, echo = 0f)),
        VoiceEffectPreset("clone_warm", "Clone Hangat", VoiceEffectSettings(reverb = 0.12f, pitchSemitones = -0.5f, pitchFineCents = -15f, formantShift = -2.2f, echo = 0f)),
        VoiceEffectPreset("clone_bright", "Clone Cerah", VoiceEffectSettings(reverb = 0.14f, pitchSemitones = 0.5f, pitchFineCents = 15f, formantShift = 2.2f, echo = 0f)),
        VoiceEffectPreset("studio", "Studio Room", VoiceEffectSettings(reverb = 0.28f, pitchSemitones = 0f, echo = 0f)),
        VoiceEffectPreset("hall", "Aula / Hall", VoiceEffectSettings(reverb = 0.68f, pitchSemitones = 0f, echo = 0.15f)),
        VoiceEffectPreset("echo_radio", "Radio Echo", VoiceEffectSettings(reverb = 0.22f, pitchSemitones = 0f, echo = 0.55f)),
        VoiceEffectPreset("deep_bass", "Deep Bass", VoiceEffectSettings(reverb = 0.35f, pitchSemitones = -4f, formantShift = -3.0f, echo = 0.10f)),
        VoiceEffectPreset("high_chip", "High Pitch", VoiceEffectSettings(reverb = 0.15f, pitchSemitones = 4.5f, formantShift = 3.2f, echo = 0f)),
        VoiceEffectPreset("scifi", "Arena Sci-Fi", VoiceEffectSettings(reverb = 0.55f, pitchSemitones = -2f, formantShift = -1.5f, echo = 0.65f))
    )

    val songGenrePresets: List<SongGenrePreset> = listOf(
        SongGenrePreset(
            id = "pop_akustik",
            label = "Pop Akustik",
            tagline = "Hangat • 102 BPM",
            defaultBpm = 102,
            defaultChords = listOf("C", "G", "Am", "F"),
            musicalDirection = "melodic warm acoustic pop singing with smooth phrasing and uplifting chorus lift"
        ),
        SongGenrePreset(
            id = "lofi_chill",
            label = "Lo-Fi Chill",
            tagline = "Santai • 82 BPM",
            defaultBpm = 82,
            defaultChords = listOf("F", "Em", "Dm", "C"),
            musicalDirection = "soft intimate dreamy R&B-lofi vocal cadence, laid-back behind-the-beat feel"
        ),
        SongGenrePreset(
            id = "hiphop_rap",
            label = "Hip-Hop / Rap",
            tagline = "Ritmik • 94 BPM",
            defaultBpm = 94,
            defaultChords = listOf("Am", "F", "Dm", "E"),
            musicalDirection = "tight rhythmic rap-singing flow with crisp consonant punch and confident cadence"
        ),
        SongGenrePreset(
            id = "edm_synth",
            label = "EDM / Synth",
            tagline = "Enerjik • 124 BPM",
            defaultBpm = 124,
            defaultChords = listOf("Am", "F", "C", "G"),
            musicalDirection = "high-energy festival synth-pop vocal with bright soaring chorus intensity"
        ),
        SongGenrePreset(
            id = "rock_anthem",
            label = "Rock Antem",
            tagline = "Gahar • 116 BPM",
            defaultBpm = 116,
            defaultChords = listOf("E", "B", "C#m", "A"),
            musicalDirection = "powerful stadium rock vocal projection with gritty emotional drive"
        ),
        SongGenrePreset(
            id = "ballad_rnb",
            label = "Ballad R&B",
            tagline = "Emosional • 74 BPM",
            defaultBpm = 74,
            defaultChords = listOf("G", "D", "Em", "C"),
            musicalDirection = "soulful expressive ballad vocal with sustained melodic warmth and tender vibrato"
        ),
        SongGenrePreset(
            id = "dangdut_koplo",
            label = "Koplo / Tropis",
            tagline = "Joget • 134 BPM",
            defaultBpm = 134,
            defaultChords = listOf("Am", "G", "F", "E"),
            musicalDirection = "lively festive Indonesian dangdut-pop vocal ornamentation and cheerful danceable rhythm"
        )
    )

    val dubbingLanguages: List<DubbingLanguage> = listOf(
        DubbingLanguage("en", "Inggris", "English", "Natural American/International English dubbing"),
        DubbingLanguage("id", "Indonesia", "Bahasa Indonesia", "Natural conversational Indonesian dubbing"),
        DubbingLanguage("ja", "Jepang", "日本語", "Natural expressive Japanese anime/broadcast dubbing"),
        DubbingLanguage("ko", "Korea", "한국어", "Natural Seoul Korean drama/creator dubbing"),
        DubbingLanguage("ar", "Arab", "العربية", "Clear Modern Standard Arabic narration"),
        DubbingLanguage("zh", "Mandarin", "中文", "Natural Mandarin Chinese broadcast dubbing"),
        DubbingLanguage("es", "Spanyol", "Español", "Natural Latin/Neutral Spanish dubbing"),
        DubbingLanguage("fr", "Prancis", "Français", "Natural Parisian French dubbing")
    )

    val ambientTracks: List<AmbientTrackPreset> = listOf(
        AmbientTrackPreset(
            id = "none",
            title = "Tanpa Latar (Dry)",
            category = AmbientCategory.ALL,
            subtitle = "Vokal studio murni tanpa suara latar",
            defaultMixLevel = 0f,
            recommendedDucking = false,
            durationHintLabel = "Murni",
            badgeLabel = "Dry"
        ),
        AmbientTrackPreset(
            id = "rain_window",
            title = "Hujan & Jendela",
            category = AmbientCategory.AMBIENCE,
            subtitle = "Rintik hujan lembut & suasana kamar tenang",
            defaultMixLevel = 0.34f,
            recommendedDucking = true,
            durationHintLabel = "Loop Halus",
            badgeLabel = "Relaks"
        ),
        AmbientTrackPreset(
            id = "office_chatter",
            title = "Suasana Kantor & Kafe",
            category = AmbientCategory.AMBIENCE,
            subtitle = "Obrolan ruang kerja lembut & ketikan keyboard",
            defaultMixLevel = 0.30f,
            recommendedDucking = true,
            durationHintLabel = "Loop Halus",
            badgeLabel = "Kantor"
        ),
        AmbientTrackPreset(
            id = "night_forest",
            title = "Hutan Malam & Angin",
            category = AmbientCategory.AMBIENCE,
            subtitle = "Desir angin malam & suara jangkrik alami",
            defaultMixLevel = 0.32f,
            recommendedDucking = true,
            durationHintLabel = "Loop Halus",
            badgeLabel = "Alam"
        ),
        AmbientTrackPreset(
            id = "ocean_waves",
            title = "Ombak Pantai Tenang",
            category = AmbientCategory.AMBIENCE,
            subtitle = "Alunan ombak laut pelan untuk narasi & meditasi",
            defaultMixLevel = 0.35f,
            recommendedDucking = true,
            durationHintLabel = "Loop Halus",
            badgeLabel = "Pantai"
        ),
        AmbientTrackPreset(
            id = "cozy_fireplace",
            title = "Perapian Hangat",
            category = AmbientCategory.AMBIENCE,
            subtitle = "Gemeretak api kayu hangat untuk storytelling",
            defaultMixLevel = 0.30f,
            recommendedDucking = true,
            durationHintLabel = "Loop Halus",
            badgeLabel = "Hangat"
        ),
        AmbientTrackPreset(
            id = "cinematic_drone",
            title = "Drone Sinematik Dalam",
            category = AmbientCategory.CINEMATIC,
            subtitle = "Pad bass atmosferik untuk dokumenter & trailer",
            defaultMixLevel = 0.36f,
            recommendedDucking = true,
            durationHintLabel = "Atmosfer",
            badgeLabel = "Epik"
        ),
        AmbientTrackPreset(
            id = "suspense_pulse",
            title = "Ketegangan Misteri",
            category = AmbientCategory.CINEMATIC,
            subtitle = "Detak sub gelap & ketegangan sinematik",
            defaultMixLevel = 0.34f,
            recommendedDucking = true,
            durationHintLabel = "75 BPM",
            badgeLabel = "Misteri"
        ),
        AmbientTrackPreset(
            id = "uplifting_pad",
            title = "Pad Inspirasi Hangat",
            category = AmbientCategory.CINEMATIC,
            subtitle = "Harmoni hangat untuk presentasi & iklan brand",
            defaultMixLevel = 0.32f,
            recommendedDucking = true,
            durationHintLabel = "Harmonis",
            badgeLabel = "Inspirasi"
        ),
        AmbientTrackPreset(
            id = "sfx_whoosh",
            title = "Transisi Whoosh",
            category = AmbientCategory.SFX,
            subtitle = "Sapu angin pembuka transisi konten & podcast",
            defaultMixLevel = 0.45f,
            recommendedDucking = false,
            durationHintLabel = "Intro SFX",
            badgeLabel = "Whoosh"
        ),
        AmbientTrackPreset(
            id = "sfx_chime",
            title = "Chime Studio Jernih",
            category = AmbientCategory.SFX,
            subtitle = "Dentingan lonceng pembuka segmen & intro",
            defaultMixLevel = 0.42f,
            recommendedDucking = false,
            durationHintLabel = "Intro SFX",
            badgeLabel = "Chime"
        ),
        AmbientTrackPreset(
            id = "sfx_lofi_crackle",
            title = "Vinyl Lo-Fi Crackle",
            category = AmbientCategory.SFX,
            subtitle = "Tekstur piringan hitam hangat bergaya retro",
            defaultMixLevel = 0.28f,
            recommendedDucking = true,
            durationHintLabel = "Tekstur",
            badgeLabel = "Retro"
        ),
        AmbientTrackPreset(
            id = "sfx_clock_tick",
            title = "Detak Jam Fokus",
            category = AmbientCategory.SFX,
            subtitle = "Irama detik jam presisi untuk intro berita/kuis",
            defaultMixLevel = 0.30f,
            recommendedDucking = true,
            durationHintLabel = "Ritmik",
            badgeLabel = "Timer"
        )
    )

    val allowedBaseVoiceIds: Set<String> = templateVoices.map { it.baseVoiceId }.toSet()
}
