package com.melo.music.stats

import com.melo.music.extractor.ItemKind
import com.melo.music.extractor.Source
import com.melo.music.extractor.TrackItem
import com.melo.music.playlists.Playlist
import com.melo.music.recommend.TasteProfile
import java.util.Calendar
import java.util.TimeZone

data class ArtistStat(
    val name: String,
    val score: Int,
    val playsCount: Int,
    val thumbnailUrl: String?,
    val artistItem: TrackItem,
)

data class TrackStat(
    val track: TrackItem,
    val playCount: Int,
)

data class SourceShare(
    val source: Source,
    val count: Int,
    val percent: Int,
)

data class YearReviewSummary(
    val year: Int,
    val totalMinutes: Long,
    val isMinutesEstimated: Boolean,
    val totalPlays: Int,
    val uniqueTracksCount: Int,
    val favoriteArtists: List<ArtistStat>,
    val topTracks: List<TrackStat>,
    val tasteKeywords: List<String>,
    val sourceBreakdown: List<SourceShare>,
    val avgTrackDurationSec: Long,
    val favoritesCount: Int,
    val playlistsCount: Int,
    val subscriptionsCount: Int,
    val hasEnoughData: Boolean,
)

object YearReviewAggregator {

    fun aggregate(
        year: Int,
        history: List<TrackItem>,
        favorites: List<TrackItem>,
        playlists: List<Playlist>,
        subscriptions: List<TrackItem>,
        playCounts: Map<String, Pair<Int, Long>>,
        trackedSeconds: Long,
        tasteProfile: TasteProfile.Profile,
    ): YearReviewSummary {
        val (yearStartMs, nextYearStartMs) = yearBoundsMs(year)

        // Собираем индекс всех известных треков по URL (история + избранное + плейлисты)
        val knownTracksByUrl = LinkedHashMap<String, TrackItem>()
        for (t in history) {
            if (t.kind == ItemKind.TRACK) knownTracksByUrl.putIfAbsent(t.url, t)
        }
        for (t in favorites) {
            if (t.kind == ItemKind.TRACK) knownTracksByUrl.putIfAbsent(t.url, t)
        }
        for (pl in playlists) {
            for (t in pl.tracks) {
                if (t.kind == ItemKind.TRACK) knownTracksByUrl.putIfAbsent(t.url, t)
            }
        }

        // Учитываем прослушивания за выбранный год (или без метки времени из старой миграции)
        val yearPlays = playCounts.filter { (_, pair) ->
            val ts = pair.second
            ts == 0L || (ts >= yearStartMs && ts < nextYearStartMs)
        }

        val totalPlaysFromCounts = yearPlays.values.sumOf { it.first.coerceAtLeast(0) }
        val totalPlays = if (totalPlaysFromCounts > 0) totalPlaysFromCounts else history.size
        val uniqueTracksCount = maxOf(yearPlays.size, knownTracksByUrl.size)

        // Оценка минут по известным длительностям треков (для истории до включения посекундного трекера)
        val defaultDur = tasteProfile.avgDurationSec.takeIf { it > 0L } ?: 180L
        var estimatedSeconds = 0L
        for ((url, pair) in yearPlays) {
            val count = pair.first.coerceAtLeast(0)
            val dur = knownTracksByUrl[url]?.durationSeconds?.takeIf { it > 0L } ?: defaultDur
            estimatedSeconds += count * dur
        }
        if (estimatedSeconds == 0L && history.isNotEmpty()) {
            estimatedSeconds = history.sumOf { it.durationSeconds.takeIf { d -> d > 0L } ?: defaultDur }
        }

        val effectiveSeconds = maxOf(trackedSeconds.coerceAtLeast(0L), estimatedSeconds)
        val isEstimated = trackedSeconds < estimatedSeconds
        val totalMinutes = effectiveSeconds / 60L

        // Топ-треки по количеству прослушиваний (фолбэк — недавняя история / избранное)
        val topTracks = if (yearPlays.isNotEmpty()) {
            yearPlays.entries
                .mapNotNull { (url, pair) ->
                    val track = knownTracksByUrl[url] ?: return@mapNotNull null
                    TrackStat(track = track, playCount = pair.first.coerceAtLeast(1))
                }
                .sortedByDescending { it.playCount }
                .take(5)
        } else {
            (history + favorites)
                .distinctBy { it.url }
                .take(5)
                .map { TrackStat(track = it, playCount = 1) }
        }

        // Любимые исполнители: объединяем прослушивания (вес = playCount), лайки (+3) и подписки (+4)
        val artistMap = LinkedHashMap<String, MutableArtistAcc>()
        fun addArtistSignal(rawName: String?, scoreDelta: Int, playsDelta: Int, thumb: String?, artistItem: TrackItem?) {
            val cleaned = cleanDisplayArtist(rawName) ?: return
            val key = cleaned.lowercase()
            val acc = artistMap.getOrPut(key) {
                MutableArtistAcc(
                    displayName = cleaned,
                    score = 0,
                    playsCount = 0,
                    thumbnailUrl = thumb,
                    artistItem = artistItem ?: TrackItem(
                        title = cleaned,
                        uploader = "Исполнитель",
                        url = "melo://artist/$key",
                        durationSeconds = 0L,
                        thumbnailUrl = thumb,
                        source = Source.YOUTUBE_MUSIC,
                        kind = ItemKind.ARTIST,
                    ),
                )
            }
            acc.score += scoreDelta
            acc.playsCount += playsDelta
            if (acc.thumbnailUrl.isNullOrBlank() && !thumb.isNullOrBlank()) {
                acc.thumbnailUrl = thumb
            }
            if (artistItem != null && artistItem.kind == ItemKind.ARTIST && artistItem.url.isNotBlank()) {
                acc.artistItem = artistItem
            }
        }

        for ((url, pair) in yearPlays) {
            val track = knownTracksByUrl[url] ?: continue
            val plays = pair.first.coerceAtLeast(1)
            addArtistSignal(track.uploader, scoreDelta = plays * 2, playsDelta = plays, thumb = track.thumbnailUrl, artistItem = null)
        }
        if (yearPlays.isEmpty()) {
            for (t in history) {
                addArtistSignal(t.uploader, scoreDelta = 2, playsDelta = 1, thumb = t.thumbnailUrl, artistItem = null)
            }
        }
        for (t in favorites) {
            addArtistSignal(t.uploader, scoreDelta = 3, playsDelta = 0, thumb = t.thumbnailUrl, artistItem = null)
        }
        for (sub in subscriptions) {
            addArtistSignal(sub.title, scoreDelta = 4, playsDelta = 0, thumb = sub.thumbnailUrl, artistItem = sub)
        }

        val favoriteArtists = artistMap.values
            .sortedWith(compareByDescending<MutableArtistAcc> { it.score }.thenByDescending { it.playsCount })
            .take(5)
            .map {
                ArtistStat(
                    name = it.displayName,
                    score = it.score,
                    playsCount = it.playsCount,
                    thumbnailUrl = it.thumbnailUrl,
                    artistItem = it.artistItem,
                )
            }

        // Распределение по платформам в процентах
        val allDist = tasteProfile.sourceDistribution
        val distTotal = allDist.values.sum().coerceAtLeast(1)
        val sourceBreakdown = allDist.entries
            .sortedByDescending { it.value }
            .map { (src, cnt) ->
                SourceShare(
                    source = src,
                    count = cnt,
                    percent = ((cnt * 100f) / distTotal).toInt().coerceIn(1, 100),
                )
            }

        // Ключевые слова вкуса (очищенные, с заглавной буквы)
        val tasteKeywords = tasteProfile.topKeywords
            .map { it.first.trim() }
            .filter { it.length >= 3 }
            .distinct()
            .take(8)
            .map { word -> word.replaceFirstChar { c -> c.uppercase() } }

        val hasEnoughData = totalPlays > 0 || favorites.isNotEmpty() || subscriptions.isNotEmpty()

        return YearReviewSummary(
            year = year,
            totalMinutes = totalMinutes,
            isMinutesEstimated = isEstimated,
            totalPlays = totalPlays,
            uniqueTracksCount = uniqueTracksCount,
            favoriteArtists = favoriteArtists,
            topTracks = topTracks,
            tasteKeywords = tasteKeywords,
            sourceBreakdown = sourceBreakdown,
            avgTrackDurationSec = tasteProfile.avgDurationSec,
            favoritesCount = favorites.size,
            playlistsCount = playlists.size,
            subscriptionsCount = subscriptions.size,
            hasEnoughData = hasEnoughData,
        )
    }

    private fun cleanDisplayArtist(raw: String?): String? {
        val cleaned = raw
            ?.removeSuffix(" - Topic")
            ?.removeSuffix(" - topic")
            ?.trim()
            ?: return null
        if (cleaned.length < 2 || cleaned.equals("YouTube Music", ignoreCase = true)) return null
        return cleaned
    }

    private fun yearBoundsMs(year: Int): Pair<Long, Long> {
        val cal = Calendar.getInstance(TimeZone.getDefault())
        cal.clear()
        cal.set(year, Calendar.JANUARY, 1, 0, 0, 0)
        val start = cal.timeInMillis
        cal.set(year + 1, Calendar.JANUARY, 1, 0, 0, 0)
        val end = cal.timeInMillis
        return start to end
    }

    private class MutableArtistAcc(
        val displayName: String,
        var score: Int,
        var playsCount: Int,
        var thumbnailUrl: String?,
        var artistItem: TrackItem,
    )
}
