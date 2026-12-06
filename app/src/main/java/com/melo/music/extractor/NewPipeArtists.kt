package com.melo.music.extractor

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.Cache
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.File
import java.util.Locale

/**
 * Резолвер YouTube на базе NewPipe Extractor — без yt-dlp.
 * NewPipe сам подбирает аудио-формат и расшифровывает подписи,
 * его прямые URL обычно играются ExoPlayer-ом напрямую.
 *
 * Дисковый кэш OkHttp хранит плеерный base.js между запусками приложения —
 * это снимает основную часть задержки первого резолва.
 */

internal object NewPipeArtists {

    /** Разрешает официальный YouTube Music канал артиста по имени или URL. */
    suspend fun resolveArtistChannelUrl(artist: TrackItem): String? = withContext(Dispatchers.IO) {
        if (NewPipeResolver.isYouTube(artist.url) && (artist.url.contains("/channel/") || artist.url.contains("/@") || artist.url.contains("/user/"))) {
            return@withContext artist.url
        }
        val cleanName = cleanArtistName(artist.title) ?: artist.title
        runCatching {
            val search = SearchInfo.getInfo(
                ServiceList.YouTube,
                ServiceList.YouTube.searchQHFactory.fromQuery(cleanName, listOf("music_artists"), "")
            )
            val channels = search.relatedItems.filterIsInstance<ChannelInfoItem>()
            val target = normalizeArtistName(cleanName)
            val exact = channels.firstOrNull { ch ->
                normalizeArtistName(ch.name) == target
            }
            exact?.url ?: channels.firstOrNull { ch ->
                val norm = normalizeArtistName(ch.name)
                norm == target || norm == "$target - topic" || norm == "$target official"
            }?.url
        }.getOrNull()
    }

    /**
     * Треки исполнителя: ТОЛЬКО официальные треки с канала артиста.
     * Поиск используется исключительно как запасной вариант, если канала нет.
     */
    suspend fun artistTracks(context: Context, artist: TrackItem): List<TrackItem> =
        withContext(Dispatchers.IO) {
            NewPipeResolver.ensureInit(context)
            val cleanName = cleanArtistName(artist.title) ?: artist.title
            val channelUrl = if (artist.url.startsWith("http") && (artist.url.contains("/channel/") || artist.url.contains("/@") || artist.url.contains("/user/"))) {
                artist.url
            } else {
                resolveArtistChannelUrl(artist)
            }

            val viaChannel = if (channelUrl != null && channelUrl.startsWith("http")) {
                runCatching { channelTracks(channelUrl) }
                    .onFailure {
                        android.util.Log.e(
                            "MeloArtist",
                            "artistTracks viaChannel FAILED: ${it.javaClass.simpleName}: ${it.message}",
                        )
                    }
                    .getOrDefault(emptyList())
            } else {
                emptyList()
            }

            // Если треки получены напрямую с официального канала артиста — возвращаем ТОЛЬКО их!
            // Никаких сторонних треков из общего поиска не подмешивается.
            if (viaChannel.isNotEmpty()) {
                android.util.Log.e("MeloArtist", "artistTracks $cleanName: strictly viaChannel count=${viaChannel.size}")
                return@withContext viaChannel
            }

            // Запасной поиск треков (только если у исполнителя нет доступного канала)
            val fromSearch = runCatching {
                val raw = when (artist.source) {
                    Source.SOUNDCLOUD -> {
                        SoundCloudFix.ensure(context)
                        NewPipeSearch.searchService(ServiceList.SoundCloud, cleanName, Source.SOUNDCLOUD, listOf("tracks"))
                    }
                    Source.BANDCAMP -> BandcampSearcher.search(cleanName)
                    else -> NewPipeSearch.searchService(ServiceList.YouTube, cleanName, Source.YOUTUBE_MUSIC, listOf("music_songs"))
                }
                raw.filter { artistMatches(it.uploader, cleanName, it.title) }
            }.getOrDefault(emptyList())

            android.util.Log.e("MeloArtist", "artistTracks $cleanName: fallback search count=${fromSearch.size}")
            fromSearch.distinctBy { it.url }
        }

    /** Альбомы/релизы исполнителя (вкладка ALBUMS канала, иначе поиск music_albums). */
    suspend fun artistAlbums(context: Context, artist: TrackItem): List<TrackItem> =
        withContext(Dispatchers.IO) {
            NewPipeResolver.ensureInit(context)
            val channelUrl = if (artist.url.startsWith("http") && (artist.url.contains("/channel/") || artist.url.contains("/@") || artist.url.contains("/user/"))) {
                artist.url
            } else {
                resolveArtistChannelUrl(artist)
            }

            val viaChannel = if (channelUrl != null && channelUrl.startsWith("http")) {
                runCatching {
                    val service = NewPipeResolver.serviceFor(channelUrl)
                    val channel = ChannelInfo.getInfo(service, channelUrl)
                    val tab = channel.tabs.firstOrNull { lh ->
                        lh.contentFilters.any { it == ChannelTabs.ALBUMS }
                    } ?: throw IllegalStateException("no ALBUMS tab, all=${channel.tabs.map { it.contentFilters }}")
                    ChannelTabInfo.getInfo(service, tab).relatedItems
                        .filterIsInstance<PlaylistInfoItem>()
                        .map { pl ->
                            TrackItem(
                                title = pl.name,
                                uploader = cleanArtistName(artist.title) ?: artist.title,
                                url = pl.url,
                                durationSeconds = 0,
                                thumbnailUrl = pl.thumbnails.maxByOrNull { it.height }?.url
                                    ?: pl.thumbnails.firstOrNull()?.url,
                                source = artist.source,
                                kind = ItemKind.ALBUM,
                            )
                        }
                }.onFailure {
                    android.util.Log.e(
                        "MeloArtist",
                        "albums viaChannel FAILED: ${it.javaClass.simpleName}: ${it.message}",
                    )
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            if (viaChannel.isNotEmpty()) return@withContext viaChannel

            // Запасной поиск альбомов со строгой фильтрацией
            runCatching {
                SearchInfo.getInfo(
                    ServiceList.YouTube,
                    ServiceList.YouTube.searchQHFactory.fromQuery(artist.title, listOf("music_albums"), ""),
                ).relatedItems.filterIsInstance<PlaylistInfoItem>()
                    .map { it.toAlbumItem(Source.YOUTUBE_MUSIC) }
                    .filter { albumMatches(it.uploader, artist.title) }
            }.getOrDefault(emptyList())
        }

    /** Совпадение релиза со строгим именем исполнителя. */
    private fun albumMatches(uploader: String?, artistName: String): Boolean {
        val u = uploader?.let(::normalizeArtistName) ?: return false
        val n = normalizeArtistName(artistName)
        if (u.isBlank() || n.isBlank()) return false
        if (u == n) return true
        val parts = u.split(Regex("[,&/+]|\\b(feat\\.?|ft\\.?|featuring|vs\\.?|with|x|и)\\b", RegexOption.IGNORE_CASE))
            .map { normalizeArtistName(it) }
        return parts.any { it == n }
    }


    /**
     * Похожие исполнители: берём related-граф топ-трека исполнителя, собираем
     * чужие имена uploaders и подтягиваем на каждого настоящего артиста
     * (аватар + канал) через music_artists поиск. Максимум 4 запроса параллельно.
     *
     * [seedTracks] — уже загруженные треки исполнителя (чтобы не качать вкладку
     * канала второй раз); если пусто, загрузим сами.
     */
    suspend fun similarArtists(
        context: Context,
        artist: TrackItem,
        seedTracks: List<TrackItem>? = null,
    ): List<TrackItem> =
        withContext(Dispatchers.IO) {
            NewPipeResolver.ensureInit(context)
            val own = seedTracks?.takeIf { it.isNotEmpty() }
                ?: runCatching { artistTracks(context, artist) }.getOrDefault(emptyList())
            val top = own.maxByOrNull { it.viewCount } ?: own.firstOrNull()
                ?: return@withContext emptyList()
            val related = runCatching { NewPipeResolver.relatedTracks(context, top) }.getOrDefault(emptyList())
            val self = normalizeArtistName(artist.title)
            val names = related.asSequence()
                .mapNotNull { it.uploader?.let(::normalizeArtistName) }
                .filter { it.isNotBlank() && it != self }
                .distinct()
                .take(4)
                .toList()
            if (names.isEmpty()) return@withContext emptyList()
            coroutineScope {
                names.map { name ->
                    async {
                        runCatching {
                            SearchInfo.getInfo(
                                ServiceList.YouTube,
                                ServiceList.YouTube.searchQHFactory.fromQuery(name, listOf("music_artists"), ""),
                            ).relatedItems.filterIsInstance<ChannelInfoItem>()
                                .firstOrNull()?.toArtistItem(Source.YOUTUBE_MUSIC)
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull()
                    .filter { normalizeArtistName(it.title) != self }
                    .distinctBy { it.url }
                    .take(6)
            }
        }

    private fun normalizeArtistName(name: String): String =
        name.lowercase()
            .removeSuffix(" - topic")
            .removeSuffix(" official")
            .removeSuffix("vevo")
            .replace(Regex("[\"']"), "")
            .trim()


    /** Совпадает ли исполнитель трека с именем артиста (с учётом Topic, VEVO, коллабораций и названий). */
    private fun artistMatches(uploader: String?, name: String, trackTitle: String? = null): Boolean {
        val n = normalizeArtistName(name)
        if (n.isBlank()) return false
        val u = uploader?.let(::normalizeArtistName)
        if (u != null && u.isNotBlank()) {
            if (u == n) return true
            // Поддержка коллабораций: "Artist 1, Artist 2" или "Artist 1 feat. Artist 2"
            val parts = u.split(Regex("[,&/+]|\\b(feat\\.?|ft\\.?|featuring|vs\\.?|with|x|и)\\b", RegexOption.IGNORE_CASE))
            if (parts.any { normalizeArtistName(it) == n }) return true
            // Матчинг по границам слов (чтобы "OG" не подходило под "OG Buda", "Платина" не цепляло сторонние фразы)
            val pattern = Regex("\\b" + Regex.escape(n) + "\\b", RegexOption.IGNORE_CASE)
            if (pattern.containsMatchIn(u)) return true
        }

        if (trackTitle != null) {
            val titleLower = trackTitle.lowercase().trim()
            if (titleLower.startsWith("$n - ") || titleLower.startsWith("$n – ") || titleLower.startsWith("$n — ") || titleLower.startsWith("$n : ")) {
                return true
            }
        }
        return false
    }

    private fun channelTracks(channelUrl: String): List<TrackItem> {
        val service = NewPipeResolver.serviceFor(channelUrl)
        val source = when {
            NewPipeResolver.isSoundCloud(channelUrl) -> Source.SOUNDCLOUD
            NewPipeResolver.isBandcamp(channelUrl) -> Source.BANDCAMP
            else -> Source.YOUTUBE_MUSIC
        }
        val channel = runCatching { ChannelInfo.getInfo(service, channelUrl) }
            .onFailure {
                android.util.Log.e(
                    "MeloArtist",
                    "ChannelInfo FAILED $channelUrl: ${it.javaClass.simpleName}: ${it.message}",
                )
            }
            .getOrNull() ?: return emptyList()
        val tab = channel.tabs.firstOrNull { lh ->
            lh.contentFilters.any { it == ChannelTabs.TRACKS || it == ChannelTabs.VIDEOS }
        } ?: channel.tabs.firstOrNull() ?: run {
            android.util.Log.e("MeloArtist", "no usable tab, all=${channel.tabs.map { it.contentFilters }}")
            return emptyList()
        }
        val tabInfo = ChannelTabInfo.getInfo(service, tab)
        val items = tabInfo.relatedItems.filterIsInstance<StreamInfoItem>().toMutableList()
        android.util.Log.e("MeloArtist", "tab=${tab.contentFilters} firstPage=${items.size}")
        // Пагинация вкладки канала: без этого видны только первые ~30 треков.
        var page = tabInfo.nextPage
        var guard = 0
        while (org.schabi.newpipe.extractor.Page.isValid(page) && guard < 25) {
            val result = runCatching {
                ChannelTabInfo.getMoreItems(service, tab, page)
            }.onFailure {
                android.util.Log.e("MeloArtist", "page ${guard + 1} FAILED: ${it.javaClass.simpleName}: ${it.message}")
            }.getOrNull() ?: break
            val more = result.items.filterIsInstance<StreamInfoItem>()
            if (more.isEmpty()) break
            items += more
            android.util.Log.e("MeloArtist", "page ${guard + 1}: +${more.size} (total ${items.size})")
            page = if (result.hasNextPage()) result.nextPage else null
            guard++
        }
        return items.distinctBy { it.url }.map { it.toTrackItem(source) }
    }

}
