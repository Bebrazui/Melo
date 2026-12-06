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
import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Резолвер YouTube на базе NewPipe Extractor — без yt-dlp.
 * NewPipe сам подбирает аудио-формат и расшифровывает подписи,
 * его прямые URL обычно играются ExoPlayer-ом напрямую.
 *
 * Дисковый кэш OkHttp хранит плеерный base.js между запусками приложения —
 * это снимает основную часть задержки первого резолва.
 */
object NewPipeResolver {

    @Volatile
    private var initialized = false

    /** Код страны (ISO, напр. "RU"), по которому строятся рекомендации. */
    val countryCode: String
        get() = Locale.getDefault().country.ifBlank { "US" }

    @Synchronized
    fun ensureInit(context: Context) {
        if (initialized) return
        val cacheDir = File(context.applicationContext.cacheDir, "newpipe_http")
        // Через ОДИН ByeDPI-прокси нельзя гнать лавину запросов: при шторме (prefetch
        // множества SoundCloud-треков, каждый = 6-8 запросов к api-v2) прокси
        // захлёбывается и нужный треку запрос ловит таймаут ~12с. Жёстко ограничиваем
        // одновременные запросы (особенно на хост) — тогда всё отвечает за ~150мс.
        val dispatcher = okhttp3.Dispatcher().apply {
            maxRequests = 8
            maxRequestsPerHost = 4
        }
        val client = OkHttpClient.Builder()
            .cache(Cache(cacheDir, 64L * 1024 * 1024))
            .dispatcher(dispatcher)
            .dns(com.melo.music.net.MeloNet.dns)
            // База под YouTube (base.js крупный). SoundCloud-зависания лечит
            // ScRetryInterceptor в OkHttpDownloader (короткий таймаут + повтор).
            .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .callTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
        // Локаль и страна устройства → региональные результаты (RU → русские песни).
        val locale = Locale.getDefault()
        val localization = Localization(
            locale.language.ifBlank { "en" },
            locale.country.ifBlank { "US" },
        )
        NewPipe.init(OkHttpDownloader(client), localization, ContentCountry(countryCode))
        initialized = true
    }

    fun isYouTube(url: String): Boolean =
        url.contains("youtube.com", ignoreCase = true) ||
            url.contains("youtu.be", ignoreCase = true)

    fun isSoundCloud(url: String): Boolean =
        url.contains("soundcloud.com", ignoreCase = true)

    fun isBandcamp(url: String): Boolean =
        url.contains("bandcamp.com", ignoreCase = true)

    /** Поддерживается ли URL движком NewPipe (иначе — yt-dlp). */
    fun isSupported(url: String): Boolean =
        isYouTube(url) || isSoundCloud(url) || isBandcamp(url)

    internal fun serviceFor(url: String): StreamingService = when {
        isSoundCloud(url) -> ServiceList.SoundCloud
        isBandcamp(url) -> ServiceList.Bandcamp
        else -> ServiceList.YouTube
    }

    suspend fun resolve(context: Context, url: String): ResolvedTrack = withContext(Dispatchers.IO) {
        val t0 = android.os.SystemClock.elapsedRealtime()
        ensureInit(context)
        if (isSoundCloud(url)) {
            return@withContext SoundCloudResolver.resolve(context, url)
        }
        val t1 = android.os.SystemClock.elapsedRealtime()
        val info = try {
            StreamInfo.getInfo(serviceFor(url), url)
        } catch (e: Exception) {
            val msg = e.message.orEmpty().lowercase()
            val isAge = e is org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException ||
                msg.contains("age-restricted") ||
                msg.contains("confirm your age") ||
                msg.contains("inappropriate for some users")
            if (isAge && isYouTube(url) && com.melo.music.auth.YouTubeAccountManager.isLoggedIn) {
                val authed = resolveAgeRestrictedViaInnerTube(url)
                if (authed != null) return@withContext authed
            }
            throw e
        }
        val t2 = android.os.SystemClock.elapsedRealtime()
        val candidates = info.audioStreams.filter { it.content.isNotBlank() }
        val ordered = if (isSoundCloud(url)) {
            val hls = candidates.filter { it.deliveryMethod == DeliveryMethod.HLS }
            val best = hls.filter { it.averageBitrate in 1 until 160 }.maxByOrNull { it.averageBitrate }
                ?: hls.filter { it.averageBitrate <= 0 }.firstOrNull()
                ?: hls.minByOrNull { it.averageBitrate }
                ?: candidates.maxByOrNull { it.averageBitrate }
            listOfNotNull(best)
        } else {
            // YouTube/Bandcamp: сначала прогрессив по убыванию битрейта, затем остальные (другие itag/CDN на случай 503).
            val prog = candidates.filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
                .sortedByDescending { it.averageBitrate }
            val rest = candidates.filter { it.deliveryMethod != DeliveryMethod.PROGRESSIVE_HTTP }
                .sortedByDescending { it.averageBitrate }
            prog + rest
        }
        val audio = ordered.firstOrNull() ?: throw IllegalStateException(com.melo.music.MeloApp.str(com.melo.music.R.string.err_newpipe_no_streams))
        val altUrls = buildFallbackAudioUrls(audio.content, ordered.drop(1).map { it.content })
        val t3 = android.os.SystemClock.elapsedRealtime()
        val source = when {
            isSoundCloud(url) -> Source.SOUNDCLOUD
            isBandcamp(url) -> Source.BANDCAMP
            else -> Source.YOUTUBE_MUSIC
        }
        val perfMsg = "resolve init=${t1 - t0}ms getInfo=${t2 - t1}ms pick=${t3 - t2}ms TOTAL=${t3 - t0}ms url=$url audio=${audio.content.take(60)}"
        android.util.Log.d("MeloPerf", perfMsg)
        com.melo.music.util.FileLog.d("MeloPerf", perfMsg)

        val video = if (isYouTube(url)) {
            info.videoStreams.filter { it.content.isNotBlank() && !it.isVideoOnly }
                .maxByOrNull { it.height }
                ?: info.videoStreams.filter { it.content.isNotBlank() }.maxByOrNull { it.height }
                ?: info.videoOnlyStreams.filter { it.content.isNotBlank() }.maxByOrNull { it.height }
        } else null

        val author = info.uploaderName?.takeIf { it.isNotBlank() }
        ResolvedTrack(
            title = info.name,
            audioUrl = audio.content,
            thumbnailUrl = info.thumbnails.firstOrNull()?.url,
            artist = author,
            videoUrl = video?.content,
            altAudioUrls = altUrls,
        )
    }

    /** Находит прямой видеопоток (клип) для трека. */
    suspend fun resolveVideo(context: Context, url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit(context)
            if (!isYouTube(url)) return@runCatching null
            val info = StreamInfo.getInfo(serviceFor(url), url)
            val progressive = info.videoStreams.filter { it.content.isNotBlank() && !it.isVideoOnly }
                .maxByOrNull { it.height }
            if (progressive != null) return@runCatching progressive.content
            val anyVideo = info.videoStreams.filter { it.content.isNotBlank() }.maxByOrNull { it.height }
                ?: info.videoOnlyStreams.filter { it.content.isNotBlank() }.maxByOrNull { it.height }
            anyVideo?.content
        }.getOrNull()
    }

    /**
     * Потоковый поиск: результаты приходят по мере готовности источника, а не «махом».
     * YouTube обычно быстрее (~0.4с), SoundCloud — позже (~2с) и дописывается снизу.
     * Каждый emit — это накопленный список (исполнители сверху, затем треки).
     */
    /** Похоже ли на ссылку трека одного из источников. */
    fun isTrackUrl(q: String): Boolean {
        val s = q.trim()
        if (!s.startsWith("http", ignoreCase = true)) return false
        return isYouTube(s) || isSoundCloud(s) || isBandcamp(s)
    }

    /** Один трек по ссылке (для поля поиска): метаданные без воспроизведения. */
    suspend fun resolveSingleTrack(context: Context, url: String): TrackItem? =
        withContext(Dispatchers.IO) {
            ensureInit(context)
            runCatching {
                when {
                    isYouTube(url) || isSoundCloud(url) -> {
                        try {
                            if (isSoundCloud(url)) SoundCloudFix.ensure(context)
                            val info = StreamInfo.getInfo(serviceFor(url), url)
                            TrackItem(
                                title = info.name,
                                uploader = info.uploaderName?.takeIf { it.isNotBlank() },
                                url = info.url ?: url,
                                durationSeconds = info.duration,
                                thumbnailUrl = fixThumb(
                                    info.thumbnails.maxByOrNull { it.height }?.url
                                        ?: info.thumbnails.firstOrNull()?.url,
                                    if (isSoundCloud(url)) Source.SOUNDCLOUD else Source.YOUTUBE_MUSIC,
                                ),
                                source = if (isSoundCloud(url)) Source.SOUNDCLOUD else Source.YOUTUBE_MUSIC,
                                kind = ItemKind.TRACK,
                            )
                        } catch (e: Exception) {
                            if (isYouTube(url)) {
                                Extractor.fetchMeta(context, url)
                            } else null
                        }
                    }
                    isBandcamp(url) -> Extractor.fetchMeta(context, url)
                    else -> Extractor.fetchMeta(context, url)
                }
            }.getOrNull()
        }


    fun search(context: Context, query: String): Flow<List<TrackItem>> =
        NewPipeSearch.search(context, query)

    fun getSuggestions(query: String): List<String> =
        NewPipeSearch.getSuggestions(query)

    suspend fun searchOne(context: Context, query: String): TrackItem? =
        NewPipeSearch.searchOne(context, query)

    suspend fun resolveArtistChannelUrl(artist: TrackItem): String? =
        NewPipeArtists.resolveArtistChannelUrl(artist)

    suspend fun artistTracks(context: Context, artist: TrackItem): List<TrackItem> =
        NewPipeArtists.artistTracks(context, artist)

    suspend fun artistAlbums(context: Context, artist: TrackItem): List<TrackItem> =
        NewPipeArtists.artistAlbums(context, artist)

    suspend fun similarArtists(
        context: Context,
        artist: TrackItem,
        seedTracks: List<TrackItem>? = null,
    ): List<TrackItem> =
        NewPipeArtists.similarArtists(context, artist, seedTracks)

    /** Извлекает video id из YouTube-ссылки (?v=ID или youtu.be/ID). */
    private fun videoId(url: String): String? =
        Regex("[?&]v=([\\w-]+)").find(url)?.groupValues?.get(1)
            ?: Regex("youtu\\.be/([\\w-]+)").find(url)?.groupValues?.get(1)

    private fun watchUrlFor(url: String): String? =
        videoId(url)?.let { "https://www.youtube.com/watch?v=$it" }

    /**
     * Статистика трека с YouTube: просмотры, лайки, число комментариев.
     * null = источник не YouTube либо данные недоступны.
     */
    suspend fun trackStats(context: Context, item: TrackItem): TrackStats? =
        withContext(Dispatchers.IO) {
            ensureInit(context)
            val watch = watchUrlFor(item.url) ?: return@withContext null
            runCatching {
                val info = StreamInfo.getInfo(ServiceList.YouTube, watch)
                val commentsCount = runCatching {
                    org.schabi.newpipe.extractor.comments.CommentsInfo
                        .getInfo(ServiceList.YouTube, watch).commentsCount
                }.getOrDefault(-1)
                TrackStats(
                    viewCount = info.viewCount,
                    likeCount = if (info.likeCount > 0) info.likeCount else -1L,
                    commentsCount = commentsCount,
                )
            }.onFailure {
                android.util.Log.e("MeloArtist", "trackStats FAILED: ${it.javaClass.simpleName}: ${it.message}")
            }.getOrNull()
        }

    /** Топ-комментарии к YouTube-треку. */
    suspend fun trackComments(context: Context, item: TrackItem, maxCount: Int = 15): List<TrackComment> =
        withContext(Dispatchers.IO) {
            ensureInit(context)
            val watch = watchUrlFor(item.url) ?: return@withContext emptyList()
            runCatching {
                val info = org.schabi.newpipe.extractor.comments.CommentsInfo
                    .getInfo(ServiceList.YouTube, watch)
                info.relatedItems.take(maxCount).map { c ->
                    TrackComment(
                        author = c.uploaderName ?: "",
                        text = c.commentText?.content.orEmpty(),
                        likeCount = c.likeCount,
                        dateText = c.textualUploadDate,
                        authorAvatar = c.uploaderAvatars.lastOrNull()?.url
                            ?: c.uploaderAvatars.firstOrNull()?.url,
                    )
                }
            }.onFailure {
                android.util.Log.e("MeloArtist", "trackComments FAILED: ${it.javaClass.simpleName}: ${it.message}")
            }.getOrDefault(emptyList())
        }

    /**
     * НАСТОЯЩИЕ рекомендации: «похожее» к треку — основа волны «Sea».
     * Для YouTube берём чистое радио YouTube Music (RDAMVM<id>) — связные песни
     * без мусора (обычный related-граф youtube.com отдаёт роблокс/клипы/реапы).
     * Для SoundCloud/Bandcamp — related/autoplay их сервиса.
     */
    suspend fun relatedTracks(context: Context, seed: TrackItem): List<TrackItem> =
        withContext(Dispatchers.IO) {
            ensureInit(context)
            // YouTube → нативное радио YouTube Music (InnerTube)
            if (!isSoundCloud(seed.url) && !isBandcamp(seed.url)) {
                val vid = videoId(seed.url)
                if (vid != null) {
                    val nativeRadio = runCatching { YouTubeMusicSearcher.getRadio(vid) }.getOrDefault(emptyList())
                    if (nativeRadio.isNotEmpty()) return@withContext nativeRadio

                    val mix = runCatching {
                        albumTracks(context, "https://music.youtube.com/playlist?list=RDAMVM$vid")
                    }.getOrDefault(emptyList()).filter { videoId(it.url) != vid }
                    if (mix.isNotEmpty()) return@withContext mix
                }
            }
            // SoundCloud/Bandcamp или фолбэк: related-граф сервиса.
            if (isSoundCloud(seed.url)) SoundCloudFix.ensure(context)
            val source = when {
                isSoundCloud(seed.url) -> Source.SOUNDCLOUD
                isBandcamp(seed.url) -> Source.BANDCAMP
                else -> Source.YOUTUBE_MUSIC
            }
            runCatching {
                StreamInfo.getInfo(serviceFor(seed.url), seed.url).relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .map { it.toTrackItem(source) }
                    .filter {
                        it.url != seed.url &&
                            (it.durationSeconds == 0L || it.durationSeconds in 30..900) &&
                            !YouTubeMusicSearcher.isLikelyNonMusic(it.title)
                    }
            }.getOrDefault(emptyList())
        }


    /** Треки альбома/плейлиста по ссылке. */
    suspend fun albumTracks(context: Context, albumUrl: String): List<TrackItem> =
        withContext(Dispatchers.IO) {
            ensureInit(context)
            val source = when {
                isSoundCloud(albumUrl) -> Source.SOUNDCLOUD
                isBandcamp(albumUrl) -> Source.BANDCAMP
                else -> Source.YOUTUBE_MUSIC
            }
            runCatching {
                org.schabi.newpipe.extractor.playlist.PlaylistInfo
                    .getInfo(serviceFor(albumUrl), albumUrl)
                    .relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .map { it.toTrackItem(source) }
            }.getOrDefault(emptyList())
        }

    /** Плейлист по ссылке: имя + играбельные треки (для импорта). */
    suspend fun importPlaylist(context: Context, url: String): Pair<String, List<TrackItem>> =
        withContext(Dispatchers.IO) {
            ensureInit(context)
            if (isSoundCloud(url)) SoundCloudFix.ensure(context)
            val source = when {
                isSoundCloud(url) -> Source.SOUNDCLOUD
                isBandcamp(url) -> Source.BANDCAMP
                else -> Source.YOUTUBE_MUSIC
            }
            val info = org.schabi.newpipe.extractor.playlist.PlaylistInfo
                .getInfo(serviceFor(url), url)
            val tracks = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .map { it.toTrackItem(source) }
            (info.name ?: com.melo.music.MeloApp.str(com.melo.music.R.string.default_import_name)) to tracks
        }


    /**
     * «Рекомендации» — популярная музыка с YouTube Music по региону устройства.
     * Фильтр music_songs уводит запрос на music.youtube.com, а ContentCountry/
     * Localization делают выдачу локальной (RU → русские песни).
     */
    suspend fun recommendations(context: Context): List<TrackItem> =
        withContext(Dispatchers.IO) {
            ensureInit(context)
            val service = ServiceList.YouTube
            val handler = service.searchQHFactory.fromQuery(
                popularMusicSeed(),
                listOf("music_songs"),
                "",
            )
            val info = SearchInfo.getInfo(service, handler)
            info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .map { it.toTrackItem(Source.YOUTUBE_MUSIC) }
        }

    /** Полка главной: YouTube Music по произвольному seed-запросу (региональная выдача). */
    suspend fun shelf(context: Context, seed: String): List<TrackItem> =
        withContext(Dispatchers.IO) {
            ensureInit(context)
            val service = ServiceList.YouTube
            val handler = service.searchQHFactory.fromQuery(seed, listOf("music_songs"), "")
            val info = SearchInfo.getInfo(service, handler)
            info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .map { it.toTrackItem(Source.YOUTUBE_MUSIC) }
        }

    /** Локализованный «затравочный» запрос под популярную музыку. */
    private fun popularMusicSeed(): String = when (Locale.getDefault().language) {
        "ru" -> "популярная музыка"
        "uk" -> "популярна музика"
        "es" -> "música popular"
        "fr" -> "musique populaire"
        "de" -> "beliebte musik"
        else -> "popular music"
    }

    /**
     * Генерирует резервные URL для googlevideo.com:
     * 1) Второй GGC-кластер из параметра `mn=primary,fallback` (+ `fallback_count=1`)
     * 2) Соседний сервер (`rr1` <-> `rr2`) того же кластера
     * 3) Альтернативные потоки других itag / форматов
     */
    internal fun buildFallbackAudioUrls(primaryUrl: String, otherStreamUrls: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        val uri = runCatching { URI(primaryUrl) }.getOrNull()
        val host = uri?.host
        if (uri != null && host != null && host.contains("googlevideo.com", ignoreCase = true)) {
            val query = uri.rawQuery.orEmpty()
            val mnRaw = query.split('&')
                .firstOrNull { it.startsWith("mn=") }
                ?.substringAfter("mn=")
                ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
            val mnParts = mnRaw?.split(',')?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
            val rrPrefix = Regex("""^(rr\d+)---""").find(host)?.groupValues?.getOrNull(1) ?: "rr1"
            if (mnParts.size >= 2) {
                val fallbackCluster = mnParts.firstOrNull { !host.contains(it, ignoreCase = true) } ?: mnParts[1]
                val fbHost = "$rrPrefix---$fallbackCluster.googlevideo.com"
                var fbUrl = primaryUrl.replaceFirst("://$host/", "://$fbHost/")
                if (!query.contains("fallback_count=")) {
                    fbUrl += "&fallback_count=1"
                }
                if (fbUrl != primaryUrl) out.add(fbUrl)
            }
            val altRr = if (host.startsWith("rr1---")) host.replaceFirst("rr1---", "rr2---")
            else if (host.startsWith("rr2---")) host.replaceFirst("rr2---", "rr1---")
            else null
            if (altRr != null) {
                val altUrl = primaryUrl.replaceFirst("://$host/", "://$altRr/")
                if (altUrl != primaryUrl) out.add(altUrl)
            }
        }
        otherStreamUrls.forEach { if (it != primaryUrl && it.isNotBlank()) out.add(it) }
        return out.take(3)
    }

    private fun extractVideoId(url: String): String? {
        return Regex("""(?:[?&]v=|youtu\.be/|/shorts/)([a-zA-Z0-9_-]{11})""").find(url)?.groupValues?.getOrNull(1)
    }

    private fun resolveAgeRestrictedViaInnerTube(url: String): ResolvedTrack? {
        val videoId = extractVideoId(url) ?: return null
        val cookies = com.melo.music.auth.YouTubeAccountManager.getCookies() ?: return null
        val auth = com.melo.music.auth.YouTubeAccountManager.getSapisidHash()
        val apiKey = com.melo.music.sync.InnerTubeConfig.getApiKey()
        val clientVer = com.melo.music.sync.InnerTubeConfig.getClientVersion()
        val body = JSONObject().apply {
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", clientVer)
                    put("hl", com.melo.music.util.LocaleHelper.resolveLangCode())
                    put("gl", countryCode)
                })
            })
            put("videoId", videoId)
            put("racyCheckOk", true)
            put("contentCheckOk", true)
        }
        val req = okhttp3.Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/player?key=$apiKey&prettyPrint=false")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
            .addHeader("Referer", "https://music.youtube.com/")
            .addHeader("Origin", "https://music.youtube.com")
            .addHeader("X-Origin", "https://music.youtube.com")
            .addHeader("X-YouTube-Client-Name", "67")
            .addHeader("X-YouTube-Client-Version", clientVer)
            .addHeader("Cookie", cookies)
            .apply { if (!auth.isNullOrBlank()) addHeader("Authorization", auth) }
            .build()

        val http = OkHttpClient.Builder()
            .dns(com.melo.music.net.MeloNet.dns)
            .proxySelector(com.melo.music.net.MeloNet.byedpiSelector)
            .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
            .build()

        return runCatching<ResolvedTrack?> {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string() ?: return@use null
                val root = JSONObject(raw)
                val formats = root.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats") ?: return@use null
                val audioUrls = mutableListOf<Pair<Int, String>>()
                for (i in 0 until formats.length()) {
                    val f = formats.optJSONObject(i) ?: continue
                    val mime = f.optString("mimeType", "")
                    val directUrl = f.optString("url", "")
                    if (mime.startsWith("audio/") && directUrl.isNotBlank()) {
                        audioUrls.add(f.optInt("bitrate", 0) to directUrl)
                    }
                }
                val sorted = audioUrls.sortedByDescending { it.first }.map { it.second }
                val primary = sorted.firstOrNull() ?: return@use null
                val details = root.optJSONObject("videoDetails")
                val title = details?.optString("title")?.takeIf { it.isNotBlank() } ?: "Track"
                val author = details?.optString("author")?.takeIf { it.isNotBlank() }
                val thumbs = details?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                val thumbUrl = thumbs?.let { arr ->
                    if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url")?.takeIf { it.isNotBlank() } else null
                }
                com.melo.music.util.FileLog.i("MeloExtract", "Age-restricted resolved via authed InnerTube: $videoId")
                ResolvedTrack(
                    title = title,
                    audioUrl = primary,
                    thumbnailUrl = thumbUrl,
                    artist = author,
                    altAudioUrls = buildFallbackAudioUrls(primary, sorted.drop(1)),
                )
            }
        }.getOrNull()
    }


}

private fun fixThumb(url: String?, source: Source): String? {
    if (url == null) return null
    if (source == Source.SOUNDCLOUD || url.contains("sndcdn.com") || url.contains("soundcloud.com")) {
        if (url.contains("default_avatar")) return url
        return url.replace(Regex("-(?:large|badge|small|mini)\\.(jpg|jpeg|png)"), "-t500x500.$1")
    }
    return url
}

internal fun StreamInfoItem.toTrackItem(source: Source) = TrackItem(
    title = name,
    uploader = uploaderName?.takeIf { it.isNotBlank() },
    url = url,
    durationSeconds = duration,
    thumbnailUrl = fixThumb(
        thumbnails.maxByOrNull { it.height }?.url ?: thumbnails.firstOrNull()?.url,
        source,
    ),
    source = source,
    kind = ItemKind.TRACK,
    viewCount = runCatching { viewCount }.getOrDefault(0L),
)

internal fun ChannelInfoItem.toArtistItem(source: Source) = TrackItem(
    title = name,
    uploader = com.melo.music.MeloApp.str(com.melo.music.R.string.default_artist_name),
    url = url,
    durationSeconds = 0,
    thumbnailUrl = fixThumb(
        thumbnails.maxByOrNull { it.height }?.url ?: thumbnails.firstOrNull()?.url,
        source,
    ),
    source = source,
    kind = ItemKind.ARTIST,
)

internal fun PlaylistInfoItem.toAlbumItem(source: Source) = TrackItem(
    title = name,
    uploader = uploaderName?.takeIf { it.isNotBlank() },
    url = url,
    durationSeconds = 0,
    thumbnailUrl = fixThumb(
        thumbnails.maxByOrNull { it.height }?.url ?: thumbnails.firstOrNull()?.url,
        source,
    ),
    source = source,
    kind = ItemKind.ALBUM,
)

/** Статистика трека с YouTube. */
data class TrackStats(
    val viewCount: Long,
    /** -1 = лайки скрыты или недоступны. */
    val likeCount: Long,
    /** -1 = число комментариев неизвестно. */
    val commentsCount: Int,
)

/** Комментарий под YouTube-треком. */
data class TrackComment(
    val author: String,
    val text: String,
    val likeCount: Int,
    val dateText: String?,
    val authorAvatar: String?,
)
