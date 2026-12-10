package com.example.ui.screens

import com.example.data.model.VoiceoverTake

enum class HistoryFilterCategory(val label: String) {
    ALL("Semua"),
    VOICE_OVER("Voice Over"),
    SONG("Lagu AI"),
    DUET("Duet")
}

enum class HistorySortOption(val label: String) {
    NEWEST("Terbaru"),
    OLDEST("Terlama"),
    LONGEST("Durasi"),
    TITLE_AZ("A-Z")
}

data class LibraryStats(
    val totalCount: Int,
    val voiceOverCount: Int,
    val songCount: Int,
    val duetCount: Int,
    val totalDurationMs: Long
)

object TakeHistoryClassifier {

    fun isSongTake(take: VoiceoverTake): Boolean {
        return take.emotionPreset.startsWith("Lagu", ignoreCase = true) ||
            take.title.startsWith("[Lagu]", ignoreCase = true) ||
            take.title.startsWith("[Lagu Duet]", ignoreCase = true)
    }

    fun isDuetTake(take: VoiceoverTake): Boolean {
        return take.emotionPreset.equals("Duet Dialog", ignoreCase = true) ||
            take.title.startsWith("[Duet]", ignoreCase = true) ||
            take.title.startsWith("[Lagu Duet]", ignoreCase = true)
    }

    fun categoryBadgeLabel(take: VoiceoverTake): String {
        val isSong = isSongTake(take)
        val isDuet = isDuetTake(take)
        return when {
            isSong && isDuet -> "Lagu Duet"
            isDuet -> "Duet"
            isSong -> "Lagu AI"
            else -> "Voice Over"
        }
    }

    fun primaryCategory(take: VoiceoverTake): HistoryFilterCategory {
        return when {
            isDuetTake(take) -> HistoryFilterCategory.DUET
            isSongTake(take) -> HistoryFilterCategory.SONG
            else -> HistoryFilterCategory.VOICE_OVER
        }
    }

    fun matchesCategory(take: VoiceoverTake, category: HistoryFilterCategory): Boolean {
        return when (category) {
            HistoryFilterCategory.ALL -> true
            HistoryFilterCategory.DUET -> isDuetTake(take)
            HistoryFilterCategory.SONG -> isSongTake(take)
            HistoryFilterCategory.VOICE_OVER -> !isDuetTake(take) && !isSongTake(take)
        }
    }

    fun countForCategory(takes: List<VoiceoverTake>, category: HistoryFilterCategory): Int {
        return takes.count { matchesCategory(it, category) }
    }

    fun computeStats(takes: List<VoiceoverTake>): LibraryStats {
        var voCount = 0
        var songCount = 0
        var duetCount = 0
        var totalDuration = 0L

        takes.forEach { take ->
            when (primaryCategory(take)) {
                HistoryFilterCategory.VOICE_OVER -> voCount++
                HistoryFilterCategory.SONG -> songCount++
                HistoryFilterCategory.DUET -> duetCount++
                HistoryFilterCategory.ALL -> Unit
            }
            totalDuration += take.durationMs.coerceAtLeast(0L)
        }

        return LibraryStats(
            totalCount = takes.size,
            voiceOverCount = voCount,
            songCount = songCount,
            duetCount = duetCount,
            totalDurationMs = totalDuration
        )
    }

    fun filterAndSortTakes(
        takes: List<VoiceoverTake>,
        query: String,
        category: HistoryFilterCategory,
        sortOption: HistorySortOption
    ): List<VoiceoverTake> {
        val cleanQuery = query.trim().lowercase()
        val filtered = takes.filter { take ->
            val categoryMatch = matchesCategory(take, category)
            if (!categoryMatch) return@filter false
            if (cleanQuery.isEmpty()) return@filter true

            take.title.lowercase().contains(cleanQuery) ||
                take.scriptText.lowercase().contains(cleanQuery) ||
                take.voiceName.lowercase().contains(cleanQuery) ||
                take.emotionPreset.lowercase().contains(cleanQuery)
        }

        return when (sortOption) {
            HistorySortOption.NEWEST -> filtered.sortedByDescending {
                it.createdAt?.toDate()?.time ?: Long.MAX_VALUE
            }
            HistorySortOption.OLDEST -> filtered.sortedBy {
                it.createdAt?.toDate()?.time ?: Long.MAX_VALUE
            }
            HistorySortOption.LONGEST -> filtered.sortedByDescending { it.durationMs }
            HistorySortOption.TITLE_AZ -> filtered.sortedBy { it.title.trim().lowercase() }
        }
    }

    fun formatTotalDurationSummary(totalMs: Long): String {
        val totalSeconds = (totalMs.coerceAtLeast(0L) / 1000L).toInt()
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return when {
            hours > 0 -> "${hours}j ${minutes}m"
            minutes > 0 -> "${minutes}m ${seconds}d"
            else -> "${seconds} dtk"
        }
    }
}
