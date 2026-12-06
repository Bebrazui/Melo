package com.melo.music.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.ui.unit.dp
import com.melo.music.extractor.ItemKind
import com.melo.music.extractor.Source
import com.melo.music.extractor.TrackItem
import com.melo.music.stats.ArtistStat
import com.melo.music.stats.SourceShare
import com.melo.music.stats.TrackStat
import com.melo.music.stats.YearReviewSummary
import com.melo.music.ui.theme.MeloTheme
import org.junit.Rule
import org.junit.Test

class YearReviewPaparazziTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        theme = "android:Theme.Material.NoTitleBar",
    )

    private fun sampleSummary(): YearReviewSummary {
        val sampleTracks = listOf(
            TrackItem("Городские", "5opka, MellSher", "https://music.youtube.com/watch?v=1", 154L, null, Source.YOUTUBE_MUSIC, ItemKind.TRACK),
            TrackItem("Емеля", "5opka", "https://music.youtube.com/watch?v=2", 168L, null, Source.YOUTUBE_MUSIC, ItemKind.TRACK),
            TrackItem("Magnum", "5opka, MellSher", "https://music.youtube.com/watch?v=3", 192L, null, Source.SOUNDCLOUD, ItemKind.TRACK),
        )
        return YearReviewSummary(
            year = 2026,
            totalMinutes = 1420L,
            isMinutesEstimated = false,
            totalPlays = 384,
            uniqueTracksCount = 96,
            favoriteArtists = listOf(
                ArtistStat("5opka", 120, 84, null, sampleTracks[0]),
                ArtistStat("MellSher", 85, 52, null, sampleTracks[0]),
                ArtistStat("Билли Ногами", 48, 29, null, sampleTracks[1]),
            ),
            topTracks = listOf(
                TrackStat(sampleTracks[0], 42),
                TrackStat(sampleTracks[1], 31),
                TrackStat(sampleTracks[2], 19),
            ),
            tasteKeywords = listOf("Городские", "Емеля", "Synthwave", "Рэп", "Лайв", "Ночь"),
            sourceBreakdown = listOf(
                SourceShare(Source.YOUTUBE_MUSIC, 78, 78),
                SourceShare(Source.SOUNDCLOUD, 22, 22),
            ),
            avgTrackDurationSec = 174L,
            favoritesCount = 47,
            playlistsCount = 4,
            subscriptionsCount = 6,
            hasEnoughData = true,
        )
    }

    private fun snapSlide(name: String, page: Int) {
        val summary = sampleSummary()
        paparazzi.snapshot(name) {
            MeloTheme(darkTheme = true) {
                YearReviewStories(
                    summary = summary,
                    onPlay = { _, _ -> },
                    onOpenArtist = {},
                    onClose = {},
                    bottomInset = 0.dp,
                    initialPage = page,
                    revealImmediate = true,
                )
            }
        }
    }

    @Test fun snapSlide0Intro() = snapSlide("slide0_intro", 0)
    @Test fun snapSlide1Minutes() = snapSlide("slide1_minutes", 1)
    @Test fun snapSlide2Artists() = snapSlide("slide2_artists", 2)
    @Test fun snapSlide3Tracks() = snapSlide("slide3_tracks", 3)
    @Test fun snapSlide4Taste() = snapSlide("slide4_taste", 4)
}
