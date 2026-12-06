package com.melo.music

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.melo.music.BuildConfig
import com.melo.music.auth.GoogleAuthHelper
import com.melo.music.extractor.Extractor
import com.melo.music.extractor.NewPipeResolver
import com.melo.music.extractor.ResolvedTrack
import com.melo.music.extractor.SoundCloudFix
import com.melo.music.lyrics.LyricsRepository
import com.melo.music.playback.PlaybackService
import com.melo.music.ui.PlayerScreen
import com.melo.music.ui.theme.MeloTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private lateinit var controllerFuture: ListenableFuture<MediaController>
    private var controller by mutableStateOf<MediaController?>(null)

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.melo.music.util.LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.melo.music.util.DisplayRefreshRateHelper.applyRefreshRate(
            this,
            com.melo.music.settings.AppSettings.highRefreshRate,
        )

        GoogleAuthHelper.init(this)
        com.melo.music.auth.YouTubeAccountManager.init(this)

        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture.addListener(
            { controller = controllerFuture.get() },
            ContextCompat.getMainExecutor(this),
        )

        lifecycleScope.launch(Dispatchers.IO) {
            if (!com.melo.music.settings.AppSettings.seenWelcome) return@launch
            // Откладываем синхронизацию библиотеки на 10 секунд после старта,
            // чтобы не забивать сеть и ByeDPI во время первого запуска трека
            kotlinx.coroutines.delay(10000)
            com.melo.music.update.UpdateManager.checkForUpdates(this@MainActivity)
            if (com.melo.music.auth.YouTubeAccountManager.isLoggedIn) {
                runCatching {
                    com.melo.music.sync.YouTubeSyncManager.syncLibrary(this@MainActivity)
                }
            }
        }

        setContent {
            androidx.compose.runtime.LaunchedEffect(com.melo.music.settings.AppSettings.highRefreshRate) {
                com.melo.music.util.DisplayRefreshRateHelper.applyRefreshRate(
                    this@MainActivity,
                    com.melo.music.settings.AppSettings.highRefreshRate,
                )
            }
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            val scale = com.melo.music.settings.AppSettings.uiScale
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density * scale,
                    fontScale = baseDensity.fontScale * scale,
                )
            ) {
                MeloTheme {
                    PlayerScreen(
                        onSearch = { query -> NewPipeResolver.search(this, query) },
                        onGetSuggestions = { query -> NewPipeResolver.getSuggestions(query) },
                        onLoadRecommendations = { NewPipeResolver.recommendations(this) },
                        onLoadArtistTracks = { artist -> NewPipeResolver.artistTracks(this, artist) },
                        onLoadArtistAlbums = { artist -> NewPipeResolver.artistAlbums(this, artist) },
                        onLoadSimilarArtists = { artist, seed -> NewPipeResolver.similarArtists(this, artist, seed) },
                        onLoadAlbumTracks = { url -> NewPipeResolver.albumTracks(this, url) },
                        onLoadShelf = { seed -> NewPipeResolver.shelf(this, seed) },
                        onRelatedTracks = { track -> NewPipeResolver.relatedTracks(this, track) },
                        onGoogleLogin = { GoogleAuthHelper.signIn(this) },
                        onSearchUsers = { q -> com.melo.music.profile.ProfilesRepository.search(q) },
                        scGetId = { SoundCloudFix.currentId(this) },
                        onScSetManual = { id ->
                            withContext(Dispatchers.IO) { SoundCloudFix.setManual(this@MainActivity, id) }
                        },
                        onScRefresh = {
                            withContext(Dispatchers.IO) { SoundCloudFix.refresh(this@MainActivity) }
                        },
                        onResolveAudioUrl = { url, query, title, uploader -> Extractor.resolveAudioUrl(this, url, query, title, uploader) },
                        isCached = { url -> Extractor.isCached(url) },
                        onPrefetch = { url -> Extractor.prefetch(this, url) },
                        onInvalidateCache = { url -> Extractor.invalidate(url) },
                        onFetchLyrics = { title, artist -> LyricsRepository.fetch(title, artist) },
                        onPlayResolved = ::playResolved,
                        onTogglePlayPause = ::togglePlayPause,
                        playerProvider = { controller },
                        audioSessionIdProvider = { PlaybackService.audioSessionId },
                        showGoogle = BuildConfig.FLAVOR == "google",
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        com.melo.music.util.DisplayRefreshRateHelper.applyRefreshRate(
            this,
            com.melo.music.settings.AppSettings.highRefreshRate,
        )
    }

    override fun onDestroy() {
        MediaController.releaseFuture(controllerFuture)
        super.onDestroy()
    }

    private fun playResolved(track: ResolvedTrack) {
        PlaybackService.currentAudioStreamUrl = track.audioUrl
        PlaybackService.setAltAudioStreams(track.altAudioUrls)
        val player = controller ?: return
        val rawArtist = track.artist?.takeIf { it.isNotBlank() }
        val cleanArtist = rawArtist?.let { com.melo.music.extractor.cleanArtistName(it) }
            ?: com.melo.music.extractor.cleanArtistName(null, track.title)
            ?: ""
        val cleanTitle = com.melo.music.extractor.cleanTrackTitle(track.title, cleanArtist)
        val meta = MediaMetadata.Builder()
            .setTitle(cleanTitle)
            .setDisplayTitle(cleanTitle)
            .setArtist(cleanArtist)
            .setAlbumArtist(cleanArtist)
            .setSubtitle(cleanArtist)
        track.thumbnailUrl?.let { meta.setArtworkUri(android.net.Uri.parse(it)) }
        val isHls = com.melo.music.extractor.isHlsUrl(track.audioUrl)
        val item = MediaItem.Builder()
            .setUri(track.audioUrl)
            .apply {
                if (isHls) {
                    setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
                }
            }
            .setMediaMetadata(meta.build())
            .build()
        player.setMediaItem(item)
        player.prepare()
        player.play()
    }

    private fun togglePlayPause() {
        val player = controller ?: return
        if (player.isPlaying) player.pause() else player.play()
    }
}
