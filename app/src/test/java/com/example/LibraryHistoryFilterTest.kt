package com.example

import com.example.data.model.VoiceoverTake
import com.example.ui.screens.HistoryFilterCategory
import com.example.ui.screens.HistorySortOption
import com.example.ui.screens.TakeHistoryClassifier
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryHistoryFilterTest {

    private val sampleTakes = listOf(
        VoiceoverTake(
            id = "vo_1",
            title = "Intro Podcast Pagi",
            scriptText = "Selamat datang kembali di obrolan teknologi.",
            voiceName = "Nadia",
            emotionPreset = "Natural",
            durationMs = 12_000L,
            createdAt = Timestamp(1_700_000_100L, 0)
        ),
        VoiceoverTake(
            id = "song_1",
            title = "Senja Akustik",
            scriptText = "Langit senja memeluk kota dengan nada lembut.",
            voiceName = "Salsa",
            emotionPreset = "Lagu • Pop Akustik",
            durationMs = 42_000L,
            createdAt = Timestamp(1_700_000_300L, 0)
        ),
        VoiceoverTake(
            id = "duet_1",
            title = "[Duet] Diskusi Produk",
            scriptText = "Nadia: Halo!\nRaka: Siap bahas fitur baru.",
            voiceName = "Nadia & Raka",
            emotionPreset = "Duet Dialog",
            durationMs = 28_000L,
            createdAt = Timestamp(1_700_000_200L, 0)
        ),
        VoiceoverTake(
            id = "duet_song_1",
            title = "[Lagu Duet] Harmoni Malam",
            scriptText = "Nadia: Bintang bersinar.\nRaka: Nada mengalir.",
            voiceName = "Nadia & Raka",
            emotionPreset = "Lagu • Ballad R&B",
            durationMs = 55_000L,
            createdAt = Timestamp(1_700_000_400L, 0)
        )
    )

    @Test
    fun classifyAndCountCategories_correctlyDistinguishesVoSongAndDuet() {
        assertFalse(TakeHistoryClassifier.isSongTake(sampleTakes[0]))
        assertTrue(TakeHistoryClassifier.isSongTake(sampleTakes[1]))
        assertTrue(TakeHistoryClassifier.isDuetTake(sampleTakes[2]))
        assertTrue(TakeHistoryClassifier.isDuetTake(sampleTakes[3]))
        assertTrue(TakeHistoryClassifier.isSongTake(sampleTakes[3]))

        assertEquals(4, TakeHistoryClassifier.countForCategory(sampleTakes, HistoryFilterCategory.ALL))
        assertEquals(1, TakeHistoryClassifier.countForCategory(sampleTakes, HistoryFilterCategory.VOICE_OVER))
        assertEquals(2, TakeHistoryClassifier.countForCategory(sampleTakes, HistoryFilterCategory.SONG))
        assertEquals(2, TakeHistoryClassifier.countForCategory(sampleTakes, HistoryFilterCategory.DUET))

        val stats = TakeHistoryClassifier.computeStats(sampleTakes)
        assertEquals(4, stats.totalCount)
        assertEquals(1, stats.voiceOverCount)
        assertEquals(1, stats.songCount)
        assertEquals(2, stats.duetCount)
        assertEquals(137_000L, stats.totalDurationMs)
    }

    @Test
    fun filterAndSortTakes_handlesSearchQueriesAndAllSortModes() {
        val searchByVoice = TakeHistoryClassifier.filterAndSortTakes(
            takes = sampleTakes,
            query = "salsa",
            category = HistoryFilterCategory.ALL,
            sortOption = HistorySortOption.NEWEST
        )
        assertEquals(listOf("song_1"), searchByVoice.map { it.id })

        val searchLyrics = TakeHistoryClassifier.filterAndSortTakes(
            takes = sampleTakes,
            query = "bintang",
            category = HistoryFilterCategory.SONG,
            sortOption = HistorySortOption.NEWEST
        )
        assertEquals(listOf("duet_song_1"), searchLyrics.map { it.id })

        val newestOrder = TakeHistoryClassifier.filterAndSortTakes(
            takes = sampleTakes,
            query = "",
            category = HistoryFilterCategory.ALL,
            sortOption = HistorySortOption.NEWEST
        )
        assertEquals(listOf("duet_song_1", "song_1", "duet_1", "vo_1"), newestOrder.map { it.id })

        val oldestOrder = TakeHistoryClassifier.filterAndSortTakes(
            takes = sampleTakes,
            query = "",
            category = HistoryFilterCategory.ALL,
            sortOption = HistorySortOption.OLDEST
        )
        assertEquals(listOf("vo_1", "duet_1", "song_1", "duet_song_1"), oldestOrder.map { it.id })

        val longestOrder = TakeHistoryClassifier.filterAndSortTakes(
            takes = sampleTakes,
            query = "",
            category = HistoryFilterCategory.ALL,
            sortOption = HistorySortOption.LONGEST
        )
        assertEquals(listOf("duet_song_1", "song_1", "duet_1", "vo_1"), longestOrder.map { it.id })

        val alphaOrder = TakeHistoryClassifier.filterAndSortTakes(
            takes = sampleTakes,
            query = "",
            category = HistoryFilterCategory.ALL,
            sortOption = HistorySortOption.TITLE_AZ
        )
        assertEquals(listOf("duet_1", "duet_song_1", "vo_1", "song_1"), alphaOrder.map { it.id })
    }

    @Test
    fun formatTotalDurationSummary_formatsSecondsMinutesAndHours() {
        assertEquals("42 dtk", TakeHistoryClassifier.formatTotalDurationSummary(42_000L))
        assertEquals("2m 17d", TakeHistoryClassifier.formatTotalDurationSummary(137_000L))
        assertEquals("1j 5m", TakeHistoryClassifier.formatTotalDurationSummary(3_900_000L))
    }
}
