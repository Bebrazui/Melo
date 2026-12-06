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

internal object NewPipeSearch {

    fun search(context: Context, query: String): Flow<List<TrackItem>> = channelFlow {
        NewPipeResolver.ensureInit(context)

        // Если в поле вставили ссылку — предлагаем только этот трек.
        if (NewPipeResolver.isTrackUrl(query)) {
            val item = NewPipeResolver.resolveSingleTrack(context, query.trim())
            if (item != null) send(listOf(item))
            return@channelFlow
        }

        val mutex = Mutex()
        val allItems = mutableListOf<TrackItem>()

        // 1. YouTube Music — главный источник. Его порядок Google ранжирует сам по популярности/ML,
        // поэтому результаты YouTube выводим первыми и сохраняем их исходный порядок.
        launch(Dispatchers.IO) {
            val ytItems = searchYouTube(query)
            if (ytItems.isNotEmpty()) {
                mutex.withLock {
                    allItems.addAll(0, ytItems)
                    send(allItems.toList())
                }
            }
        }

        // 2. SoundCloud — дополнительный источник (подмешивается в конец)
        launch(Dispatchers.IO) {
            val scItems = runCatching {
                SoundCloudFix.ensure(context)
                val tracks = try {
                    searchService(ServiceList.SoundCloud, query, Source.SOUNDCLOUD, listOf("tracks"))
                } catch (e: Exception) {
                    SoundCloudFix.invalidate(context)
                    SoundCloudFix.ensure(context)
                    searchService(ServiceList.SoundCloud, query, Source.SOUNDCLOUD, listOf("tracks"))
                }
                val artists = SoundCloudFix.searchUsers(context, query, limit = 3)
                artists + tracks
            }.getOrDefault(emptyList()).take(15)

            if (scItems.isNotEmpty()) {
                mutex.withLock {
                    allItems.addAll(scItems)
                    send(allItems.toList())
                }
            }
        }

        // 3. Bandcamp — дополнительный источник (в конец)
        launch(Dispatchers.IO) {
            val bcItems = runCatching {
                BandcampSearcher.search(query)
            }.getOrDefault(emptyList()).take(10)

            if (bcItems.isNotEmpty()) {
                mutex.withLock {
                    allItems.addAll(bcItems)
                    send(allItems.toList())
                }
            }
        }
    }

    /** Нативный поиск YouTube Music (InnerTube) с фолбэком на NewPipe. */
    private suspend fun searchYouTube(query: String): List<TrackItem> {
        // 1. Пробуем нативный InnerTube API (тот же поиск, что в официальном YouTube Music с ML-ранжированием)
        val fromInnerTube = runCatching {
            YouTubeMusicSearcher.search(query)
        }.getOrNull()

        if (!fromInnerTube.isNullOrEmpty()) {
            return fromInnerTube
        }

        // 2. Фолбэк на NewPipe, если сеть/InnerTube временно недоступен
        return coroutineScope {
            val service = ServiceList.YouTube
            val songsDeferred = async {
                runCatching {
                    SearchInfo.getInfo(
                        service,
                        service.searchQHFactory.fromQuery(query, listOf("music_songs"), ""),
                    ).relatedItems.filterIsInstance<StreamInfoItem>().map { it.toTrackItem(Source.YOUTUBE_MUSIC) }
                }.getOrDefault(emptyList())
            }

            val artistsDeferred = async {
                runCatching {
                    SearchInfo.getInfo(
                        service,
                        service.searchQHFactory.fromQuery(query, listOf("music_artists"), ""),
                    ).relatedItems.filterIsInstance<ChannelInfoItem>().map { it.toArtistItem(Source.YOUTUBE_MUSIC) }
                }.getOrDefault(emptyList())
            }

            val albumsDeferred = async {
                runCatching {
                    SearchInfo.getInfo(
                        service,
                        service.searchQHFactory.fromQuery(query, listOf("music_albums"), ""),
                    ).relatedItems.filterIsInstance<PlaylistInfoItem>().map { it.toAlbumItem(Source.YOUTUBE_MUSIC) }
                }.getOrDefault(emptyList())
            }

            val artists = artistsDeferred.await()
            val albums = albumsDeferred.await()
            val songs = songsDeferred.await()

            artists.take(2) + albums.take(2) + songs
        }
    }

    /**
     * Подсказки для поиска через YouTube suggest API.
     * Возвращает список строк — кандидатов для autocomplete.
     */
    fun getSuggestions(query: String): List<String> {
        if (query.isBlank()) return emptyList()
        return try {
            val url = "https://suggestqueries.google.com/complete/search" +
                "?client=firefox&ds=yt&q=${
                    java.net.URLEncoder.encode(query.trim(), "UTF-8")
                }"
            val request = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()
            val client = okhttp3.OkHttpClient.Builder()
                .callTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                // Ответ — JSON array: [query, [suggestion1, suggestion2, ...]]
                val json = org.json.JSONArray(body)
                if (json.length() < 2) return emptyList()
                val arr = json.getJSONArray(1)
                (0 until arr.length()).mapNotNull { arr.optString(it)?.takeIf { s -> s.isNotBlank() } }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Лучшее совпадение по тексту (для матчинга импортируемых треков). */
    suspend fun searchOne(context: Context, query: String): TrackItem? =
        withContext(Dispatchers.IO) {
            NewPipeResolver.ensureInit(context)
            runCatching { searchYouTube(query) }.getOrDefault(emptyList())
                .firstOrNull { it.kind == ItemKind.TRACK }
        }

    internal fun searchService(
        service: StreamingService,
        query: String,
        source: Source,
        contentFilters: List<String>?,
    ): List<TrackItem> {
        val handler = if (contentFilters != null) {
            service.searchQHFactory.fromQuery(query, contentFilters, "")
        } else {
            service.searchQHFactory.fromQuery(query)
        }
        val info = SearchInfo.getInfo(service, handler)
        val items = mutableListOf<TrackItem>()
        for (item in info.relatedItems) {
            when (item) {
                is StreamInfoItem -> items.add(item.toTrackItem(source))
                is ChannelInfoItem -> items.add(item.toArtistItem(source))
                is PlaylistInfoItem -> items.add(item.toAlbumItem(source))
            }
        }
        return items
    }

}
