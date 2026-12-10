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

    val allowedBaseVoiceIds: Set<String> = templateVoices.map { it.baseVoiceId }.toSet()
}
