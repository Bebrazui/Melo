package com.melo.music.stats

import com.melo.music.extractor.ItemKind
import com.melo.music.extractor.Source
import com.melo.music.extractor.TrackItem
import com.melo.music.recommend.TasteProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class YearReviewAggregatorTest {

    @Test
    fun `empty inputs produce hasEnoughData false and zero minutes`() {
        val summary = YearReviewAggregator.aggregate(
            year = 2026,
            history = emptyList(),
            favorites = emptyList(),
            playlists = emptyList(),
            subscriptions = emptyList(),
            playCounts = emptyMap(),
            trackedSeconds = 0L,
            tasteProfile = TasteProfile.Profile(emptyList(), emptyList(), emptyMap(), 0L),
        )
        assertFalse(summary.hasEnoughData)
        assertEquals(0L, summary.totalMinutes)
        assertEquals(0, summary.totalPlays)
    }

    @Test
    fun `merges Topic suffix artists and ranks top tracks by playCount within year`() {
        val t1 = TrackItem(
            title = "Городские",
            uploader = "5opka - Topic",
            url = "https://music.youtube.com/watch?v=1",
            durationSeconds = 180L,
            thumbnailUrl = "https://img/1.jpg",
            source = Source.YOUTUBE_MUSIC,
            kind = ItemKind.TRACK,
        )
        val t2 = TrackItem(
            title = "Другой трек",
            uploader = "5opka",
            url = "https://music.youtube.com/watch?v=2",
            durationSeconds = 120L,
            thumbnailUrl = "https://img/2.jpg",
            source = Source.SOUNDCLOUD,
            kind = ItemKind.TRACK,
        )
        val oldTrack = TrackItem(
            title = "Прошлый год",
            uploader = "Old Artist",
            url = "https://music.youtube.com/watch?v=old",
            durationSeconds = 200L,
            thumbnailUrl = null,
            source = Source.YOUTUBE_MUSIC,
            kind = ItemKind.TRACK,
        )

        val cal2026 = Calendar.getInstance().apply { set(2026, Calendar.MAY, 10, 12, 0, 0) }.timeInMillis
        val cal2025 = Calendar.getInstance().apply { set(2025, Calendar.MAY, 10, 12, 0, 0) }.timeInMillis

        val summary = YearReviewAggregator.aggregate(
            year = 2026,
            history = listOf(t1, t2, oldTrack),
            favorites = listOf(t1),
            playlists = emptyList(),
            subscriptions = emptyList(),
            playCounts = mapOf(
                t1.url to (5 to cal2026),
                t2.url to (2 to cal2026),
                oldTrack.url to (10 to cal2025),
            ),
            trackedSeconds = 1800L, // 30 min exact
            tasteProfile = TasteProfile.Profile(
                topArtists = listOf("5opka" to 10),
                topKeywords = listOf("городские" to 3),
                sourceDistribution = mapOf(Source.YOUTUBE_MUSIC to 2, Source.SOUNDCLOUD to 1),
                avgDurationSec = 150L,
            ),
        )

        assertTrue(summary.hasEnoughData)
        assertEquals(30L, summary.totalMinutes)
        assertFalse(summary.isMinutesEstimated)
        assertEquals(7, summary.totalPlays)
        assertEquals(1, summary.favoriteArtists.size)
        assertEquals("5opka", summary.favoriteArtists.first().name)
        assertEquals(7, summary.favoriteArtists.first().playsCount)
        assertEquals(t1.url, summary.topTracks.first().track.url)
        assertEquals(5, summary.topTracks.first().playCount)
    }
}
