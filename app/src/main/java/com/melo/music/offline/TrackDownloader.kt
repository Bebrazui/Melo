package com.melo.music.offline

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.melo.music.extractor.Extractor
import com.melo.music.extractor.ResolvedTrack
import com.melo.music.extractor.TrackItem
import com.melo.music.net.MeloNet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Надежный загрузчик треков в память устройства с интеграцией ByeDPI и точным прогрессом.
 */
object TrackDownloader {

    private const val MELO_DIR = "Melo"
    private const val DL_CHANNEL = "melo_downloads"
    private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"

    /** Расширения, в которых хранятся офлайн-треки (по реальному контейнеру файла). */
    private val SUPPORTED_EXTENSIONS = listOf("mp3", "m4a", "webm", "ogg")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isBatchDownloading = AtomicBoolean(false)

    private val httpClient = OkHttpClient.Builder()
        .dns(MeloNet.dns)
        .proxySelector(MeloNet.byedpiSelector)
        .eventListener(MeloNet.connectFailureTracker)
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            var req = chain.request()
            val host = req.url.host
            if (host.contains("googlevideo.com")) {
                val clientParam = req.url.queryParameter("c")?.uppercase()
                val matchedUa = when (clientParam) {
                    "ANDROID", "ANDROID_MUSIC", "ANDROID_TESTSUITE", "ANDROID_VR" ->
                        "com.google.android.youtube/19.29.37 (Linux; U; Android 14) gzip"
                    "IOS", "IOS_MUSIC" ->
                        "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X)"
                    else -> null
                }
                if (matchedUa != null) {
                    req = req.newBuilder().header("User-Agent", matchedUa).build()
                }
            }
            if (com.melo.music.auth.YouTubeAccountManager.isLoggedIn) {
                if (host.contains("youtube.com") && !host.contains("googlevideo.com")) {
                    com.melo.music.auth.YouTubeAccountManager.getCookies()?.let { cookies ->
                        val curCookie = req.header("Cookie")
                        val newCookie = if (!curCookie.isNullOrBlank()) "$curCookie; $cookies" else cookies
                        req = req.newBuilder().header("Cookie", newCookie).build()
                    }
                }
            }
            chain.proceed(req)
        }
        .build()

    fun download(context: Context, item: TrackItem) {
        scope.launch {
            downloadSingleTrack(context.applicationContext, item)
        }
    }

    fun downloadAll(context: Context, items: List<TrackItem>) {
        val appContext = context.applicationContext
        val toDownload = items.filter { !OfflineManager.isOffline(it.url) }
        if (toDownload.isEmpty()) {
            toast(appContext, com.melo.music.MeloApp.str(com.melo.music.R.string.dl_all_already_downloaded))
            return
        }

        if (!isBatchDownloading.compareAndSet(false, true)) {
            toast(appContext, com.melo.music.MeloApp.str(com.melo.music.R.string.dl_already_in_progress))
            return
        }

        toast(appContext, com.melo.music.MeloApp.str(com.melo.music.R.string.dl_batch_started, toDownload.size))
        scope.launch {
            try {
                toDownload.forEachIndexed { index, track ->
                    downloadSingleTrack(appContext, track, batchIndex = index + 1, batchTotal = toDownload.size)
                }
                toast(appContext, com.melo.music.MeloApp.str(com.melo.music.R.string.dl_batch_finished, toDownload.size))
            } finally {
                isBatchDownloading.set(false)
            }
        }
    }

    private suspend fun downloadSingleTrack(
        context: Context,
        item: TrackItem,
        batchIndex: Int? = null,
        batchTotal: Int? = null,
    ) {
        val notifId = item.url.hashCode()
        val label = "${item.uploader?.let { "$it — " } ?: ""}${item.title}"
        ensureChannel(context)

        try {
            val baseName = sanitizeFilename("${item.uploader ?: "Unknown"} - ${item.title}")

            // Уже скачан? Ищем по всем поддерживаемым расширениям.
            for (ext in SUPPORTED_EXTENSIONS) {
                val existingName = "$baseName.$ext"
                val existingUri = OfflineManager.findUriInMusic(context, existingName)
                if (existingUri != null) {
                    if (OfflineManager.isPlayableLocal(context, existingUri)) {
                        OfflineManager.add(item.url, existingUri, label)
                        if (batchIndex == null) toast(context, com.melo.music.MeloApp.str(com.melo.music.R.string.dl_already_downloaded))
                        return
                    }
                    // Битый файл (например, fMP4-склейка под видом .mp3) — вычищаем.
                    com.melo.music.util.FileLog.w("MeloDownload", "Removing broken offline file: $existingName")
                    OfflineManager.deleteLocal(context, existingUri)
                }
            }

            val prefix = if (batchIndex != null && batchTotal != null) "[$batchIndex/$batchTotal] " else ""
            notifyProgress(context, notifId, "$prefix$label", com.melo.music.MeloApp.str(com.melo.music.R.string.dl_getting_link), 0, indeterminate = true)

            val fallbackQuery = listOfNotNull(item.title, item.uploader).joinToString(" ").takeIf { it.isNotBlank() }
            // preferProgressive: для офлайна нужен цельный progressive-поток — HLS-сегменты
            // SoundCloud склеиваются в нечитаемый Media3 файл.
            val resolved: ResolvedTrack = Extractor.resolveAudioUrl(
                context, item.url, fallbackQuery, item.title, item.uploader, preferProgressive = true,
            )

            // 2. Скачивание обложки
            val artworkBytes: ByteArray? = item.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { url ->
                runCatching {
                    httpClient.newCall(Request.Builder().url(url).header("User-Agent", USER_AGENT).build()).execute().use {
                        if (it.isSuccessful) it.body?.bytes() else null
                    }
                }.getOrNull()
            }

            // 3. Сборка ID3-тегов
            val id3 = runCatching { buildId3v2(item.title, item.uploader, artworkBytes) }
                .getOrDefault(ByteArray(0))

            notifyProgress(context, notifId, "$prefix$label", com.melo.music.MeloApp.str(com.melo.music.R.string.dl_downloading_audio), 5, indeterminate = false)

            // 4. Скачивание аудио (до 2 попыток: при таймауте/SOCKS пере-резолвим свежую ссылку)
            var currentResolved = resolved
            var mp3Bytes: ByteArray? = null
            var lastDlError: Exception? = null
            for (attempt in 1..2) {
                try {
                    val isHls = com.melo.music.extractor.isHlsUrl(currentResolved.audioUrl)
                    mp3Bytes = if (isHls) {
                        val playlistText = httpClient.newCall(
                            Request.Builder().url(currentResolved.audioUrl).header("User-Agent", USER_AGENT).build()
                        ).execute().use { resp ->
                            if (!resp.isSuccessful) throw Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.dl_hls_error, resp.code))
                            resp.body?.string() ?: throw Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.dl_hls_empty))
                        }
                        val segments = playlistText.lineSequence()
                            .map { it.trim() }
                            .filter { it.startsWith("http://") || it.startsWith("https://") }
                            .toList()
                        if (segments.isEmpty()) throw Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.dl_hls_no_segments))

                        val initSegment = Regex("""#EXT-X-MAP:.*URI="([^"]+)"""")
                            .find(playlistText)?.groupValues?.getOrNull(1)

                        val out = ByteArrayOutputStream()
                        initSegment?.let { mapUrl ->
                            runCatching {
                                httpClient.newCall(
                                    Request.Builder().url(mapUrl).header("User-Agent", USER_AGENT).build()
                                ).execute().use { r ->
                                    if (r.isSuccessful) out.write(r.body?.bytes() ?: ByteArray(0))
                                }
                            }
                        }
                        val totalSegs = segments.size
                        segments.forEachIndexed { i, segUrl ->
                            val segBytes = httpClient.newCall(
                                Request.Builder().url(segUrl).header("User-Agent", USER_AGENT).build()
                            ).execute().use { r ->
                                if (!r.isSuccessful) throw Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.dl_segment_error, r.code))
                                r.body?.bytes() ?: ByteArray(0)
                            }
                            out.write(segBytes)
                            val pct = ((i + 1) * 90 / totalSegs) + 5
                            val mbText = com.melo.music.MeloApp.str(com.melo.music.R.string.dl_segment_progress, i + 1, totalSegs, out.size() / 1048576f)
                            notifyProgress(context, notifId, "$prefix$label", mbText, pct.coerceIn(5, 98), indeterminate = false)
                        }
                        out.toByteArray()
                    } else {
                        val mp3Request = Request.Builder()
                            .url(currentResolved.audioUrl)
                            .header("User-Agent", USER_AGENT)
                            .header("Connection", "close")
                            .build()

                        httpClient.newCall(mp3Request).execute().use { resp ->
                            if (!resp.isSuccessful) throw Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.dl_server_error, resp.code))
                            val body = resp.body ?: throw Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.dl_empty_response))
                            val total = body.contentLength()
                            val estimatedTotal = if (total > 0) total else (item.durationSeconds.coerceAtLeast(60) * 16_000L)
                            val input = body.byteStream()
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(32 * 1024)
                            var downloaded = 0L
                            var lastPct = -1

                            while (true) {
                                val r = input.read(buf)
                                if (r < 0) break
                                out.write(buf, 0, r)
                                downloaded += r

                                val pct = ((downloaded * 100) / estimatedTotal).toInt().coerceIn(5, 98)
                                if (pct >= lastPct + 4) {
                                    val mbText = if (total > 0) {
                                        com.melo.music.MeloApp.str(com.melo.music.R.string.dl_progress_total, downloaded / 1048576f, total / 1048576f)
                                    } else {
                                        com.melo.music.MeloApp.str(com.melo.music.R.string.dl_progress_current, downloaded / 1048576f)
                                    }
                                    notifyProgress(context, notifId, "$prefix$label", mbText, pct, indeterminate = false)
                                    lastPct = pct
                                }
                            }
                            out.toByteArray()
                        }
                    }
                    break
                } catch (e: Exception) {
                    lastDlError = e
                    com.melo.music.util.FileLog.w("MeloDownload", "Attempt $attempt failed for '$label': ${e.javaClass.simpleName}: ${e.message}")
                    if (attempt == 1) {
                        val altUrl = resolved.altAudioUrls.firstOrNull()
                        if (altUrl != null && altUrl != currentResolved.audioUrl) {
                            notifyProgress(context, notifId, "$prefix$label", com.melo.music.MeloApp.str(com.melo.music.R.string.dl_trying_alt_stream), 5, indeterminate = true)
                            currentResolved = currentResolved.copy(audioUrl = altUrl)
                        } else {
                            notifyProgress(context, notifId, "$prefix$label", com.melo.music.MeloApp.str(com.melo.music.R.string.dl_reconnecting), 5, indeterminate = true)
                            currentResolved = Extractor.resolveAudioUrl(
                                context, item.url, fallbackQuery, item.title, item.uploader, preferProgressive = true,
                            )
                        }
                    }
                }
            }
            val finalAudioBytes = mp3Bytes ?: throw (lastDlError ?: Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.dl_failed_audio)))

            // 5. Определяем реальный контейнер потока и сохраняем в Music/Melo.
            // Раньше сюда всегда дописывался ID3-тег и файл назывался .mp3 с MIME audio/mpeg —
            // для WebM/fMP4 это ломало файл, и Media3 отдавал 3003 (контейнер не поддерживается).
            val format = AudioContainer.detect(finalAudioBytes)
            if (!format.isPlayable) {
                throw Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.dl_unsupported_format))
            }
            val filename = "$baseName.${format.extension}"
            // ID3-тег умеет читать только MP3; для остальных контейнеров он ломает файл.
            val payload = if (format == AudioFormat.MP3) id3 + finalAudioBytes else finalAudioBytes
            com.melo.music.util.FileLog.d(
                "MeloDownload",
                "Saving ${format.extension} for '$label' (${payload.size} bytes)",
            )
            val savedUri = saveToMusic(context, filename, payload, format.mimeType)

            // 6. Добавление в OfflineManager
            if (savedUri != null) {
                OfflineManager.add(item.url, savedUri, label)
            }

            notifyDone(context, notifId, label, ok = true, error = null)
        } catch (e: Exception) {
            notifyDone(context, notifId, label, ok = false, error = e.message ?: e.javaClass.simpleName)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(DL_CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(DL_CHANNEL, com.melo.music.MeloApp.str(com.melo.music.R.string.dl_channel_name), NotificationManager.IMPORTANCE_LOW),
                )
            }
        }
    }

    private fun notifyProgress(
        context: Context,
        id: Int,
        title: String,
        statusText: String,
        percent: Int,
        indeterminate: Boolean,
    ) {
        val n = NotificationCompat.Builder(context, DL_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, indeterminate)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, n) }
    }

    private fun notifyDone(context: Context, id: Int, label: String, ok: Boolean, error: String?) {
        val n = NotificationCompat.Builder(context, DL_CHANNEL)
            .setSmallIcon(
                if (ok) android.R.drawable.stat_sys_download_done
                else android.R.drawable.stat_notify_error,
            )
            .setContentTitle(if (ok) com.melo.music.MeloApp.str(com.melo.music.R.string.dl_notif_done) else com.melo.music.MeloApp.str(com.melo.music.R.string.dl_notif_failed))
            .setContentText(if (ok) label else (error ?: com.melo.music.MeloApp.str(com.melo.music.R.string.dl_unknown_error)))
            .setOngoing(false)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, n) }
    }

    private fun sanitizeFilename(s: String): String =
        s.replace(Regex("""[\\/:*?"<>|]"""), "_").trim()

    private fun saveToMusic(context: Context, filename: String, bytes: ByteArray, mimeType: String): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            // MediaStore.Audio.Media на Android 10+ отклоняет audio/webm (Unsupported MIME type audio/webm).
            // Для webm (и при отказе Audio-таблицы) сохраняем в MediaStore.Downloads/Melo — Media3 читает content:// URI так же.
            val useDownloadsOnly = mimeType.equals("audio/webm", ignoreCase = true)
            val uri = if (!useDownloadsOnly) {
                val audioCollection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val audioValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$MELO_DIR")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                try {
                    resolver.insert(audioCollection, audioValues)
                } catch (_: IllegalArgumentException) {
                    null
                }
            } else {
                null
            }

            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: throw Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.dl_mediastore_open_failed))
                    val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                    resolver.update(uri, done, null, null)
                    return uri.toString()
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
            }

            val dlCollection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val dlValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, filename)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$MELO_DIR")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val dlUri = resolver.insert(dlCollection, dlValues)
                ?: throw Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.dl_mediastore_no_uri))
            try {
                resolver.openOutputStream(dlUri)?.use { it.write(bytes) }
                    ?: throw Exception(com.melo.music.MeloApp.str(com.melo.music.R.string.dl_mediastore_open_failed))
                dlValues.clear()
                dlValues.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(dlUri, dlValues, null, null)
                return dlUri.toString()
            } catch (e: Exception) {
                runCatching { resolver.delete(dlUri, null, null) }
                throw e
            }
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                MELO_DIR,
            )
            dir.mkdirs()
            val file = File(dir, filename)
            file.writeBytes(bytes)
            android.media.MediaScannerConnection.scanFile(
                context, arrayOf(file.absolutePath), arrayOf(mimeType), null,
            )
            return android.net.Uri.fromFile(file).toString()
        }
    }

    private fun buildId3v2(title: String, artist: String?, artwork: ByteArray?): ByteArray {
        val frames = mutableListOf<ByteArray>()
        frames.add(textFrame("TIT2", title))
        if (!artist.isNullOrBlank()) frames.add(textFrame("TPE1", artist))
        if (artwork != null && artwork.isNotEmpty()) frames.add(coverFrame(artwork))

        val frameBytes = frames.fold(ByteArray(0)) { acc, f -> acc + f }

        val size = synchsafe(frameBytes.size + 10)
        val header = ByteArray(10)
        header[0] = 'I'.code.toByte()
        header[1] = 'D'.code.toByte()
        header[2] = '3'.code.toByte()
        header[3] = 0x03
        header[4] = 0x00
        header[5] = 0x00
        header[6] = ((size shr 21) and 0x7F).toByte()
        header[7] = ((size shr 14) and 0x7F).toByte()
        header[8] = ((size shr 7) and 0x7F).toByte()
        header[9] = (size and 0x7F).toByte()

        return header + frameBytes
    }

    private fun textFrame(frameId: String, value: String): ByteArray {
        val text = value.toByteArray(Charsets.UTF_8)
        val frameData = ByteArray(1 + text.size)
        frameData[0] = 0x03
        System.arraycopy(text, 0, frameData, 1, text.size)
        return frameHeader(frameId, frameData.size) + frameData
    }

    private fun coverFrame(jpegData: ByteArray): ByteArray {
        val mime = "image/jpeg".toByteArray(Charsets.US_ASCII)
        val desc = ByteArray(1)
        val frameData = ByteArray(1 + mime.size + 1 + desc.size + jpegData.size)
        var pos = 0
        frameData[pos++] = 0x00
        System.arraycopy(mime, 0, frameData, pos, mime.size)
        pos += mime.size
        frameData[pos++] = 0x00
        frameData[pos++] = 0x03
        frameData[pos++] = 0x00
        System.arraycopy(jpegData, 0, frameData, pos, jpegData.size)
        return frameHeader("APIC", frameData.size) + frameData
    }

    private fun frameHeader(frameId: String, dataSize: Int): ByteArray {
        val header = ByteArray(10)
        header[0] = frameId[0].code.toByte()
        header[1] = frameId[1].code.toByte()
        header[2] = frameId[2].code.toByte()
        header[3] = frameId[3].code.toByte()
        header[4] = ((dataSize shr 24) and 0xFF).toByte()
        header[5] = ((dataSize shr 16) and 0xFF).toByte()
        header[6] = ((dataSize shr 8) and 0xFF).toByte()
        header[7] = (dataSize and 0xFF).toByte()
        header[8] = 0x00
        header[9] = 0x00
        return header
    }

    private fun synchsafe(value: Int): Int {
        return ((value and 0x0FE00000) shl 3) or
            ((value and 0x001FC000) shl 2) or
            ((value and 0x00003F80) shl 1) or
            (value and 0x0000007F)
    }

    private fun toast(context: Context, text: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }
}
