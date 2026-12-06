@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.melo.music.ui

import android.Manifest
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import com.melo.music.extractor.NewPipeResolver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ripple
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import com.melo.music.R
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.melo.music.audio.EqualizerManager
import com.melo.music.extractor.ItemKind
import com.melo.music.history.HistoryManager
import com.melo.music.lyrics.LrcLine
import com.melo.music.lyrics.Lyrics
import com.melo.music.playlists.Playlist
import com.melo.music.playlists.PlaylistManager
import com.melo.music.ui.theme.Motion
import com.melo.music.ui.theme.ShapeCache
import com.melo.music.ui.theme.pressScale
import com.melo.music.ui.theme.m3ePress
import com.melo.music.ui.theme.m3eCookiePress
import com.melo.music.ui.theme.carouselCenterItemEffect
import com.melo.music.ui.theme.carouselCenterGridItemEffect
import com.melo.music.ui.theme.verticalScrollEdgeItemEffect
import com.melo.music.ui.theme.bouncyOverscroll
import com.melo.music.ui.theme.bouncyHorizontalOverscroll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import com.melo.music.extractor.ResolvedTrack
import com.melo.music.extractor.Source
import com.melo.music.extractor.TrackItem
import com.melo.music.favorites.FavoritesManager
import com.melo.music.recommend.Recommender
import com.melo.music.recommend.SkipTracker
import com.melo.music.recommend.TasteProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.melo.music.ui.sound.ClickFeedback
import java.util.Locale
import kotlin.math.roundToInt


@Composable
internal fun SeaCard(
    loading: Boolean,
    playingTitle: String?,
    playingArtist: String?,
    isPlaying: Boolean,
    isLiked: Boolean,
    recentThumbs: List<String> = emptyList(),
    topArtistsHint: String = "",
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onLike: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isDark = cs.background.luminance() < 0.5f
    val outerShape = remember { CookieShape(8, 0.11f) }
    val btnShape = remember { CookieShape(8, 0.16f) }
    val btnPressedShape = remember { RoundedCornerShape(12.dp) }
    val playPressedShape = remember { RoundedCornerShape(14.dp) }
    val innerColor = if (isDark) {
        lerp(cs.secondaryContainer, Color.Black, 0.25f)
    } else {
        cs.primaryContainer
    }
    val onColor = if (isDark) Color.White else cs.onPrimaryContainer
    val sideBtnBg = if (isDark) cs.primaryContainer else cs.surfaceContainerHighest.copy(alpha = 0.85f)
    val sideBtnTint = if (isDark) cs.onPrimaryContainer else cs.onSurface

    val outerSize = if (isLandscape) 180.dp else 300.dp
    val innerSize = if (isLandscape) 140.dp else 232.dp

    // Лепестки медленно крутятся при воспроизведении (на паузе замирают, без рывка).
    val rotOuter = remember { Animatable(0f) }
    val rotInner = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        launch { while (isActive) { rotOuter.animateTo(rotOuter.value + 360f, tween(28000, easing = LinearEasing)) } }
        launch { while (isActive) { rotInner.animateTo(rotInner.value - 360f, tween(19000, easing = LinearEasing)) } }
    }
    // Лёгкая пульсация лепестков.
    val pulse = rememberInfiniteTransition(label = "seaPulse")
    val pOuter by pulse.animateFloat(1f, 1.04f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "po")
    val pInner by pulse.animateFloat(1.03f, 0.98f, infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pi")
    val sOuter = if (isPlaying) pOuter else 1f
    val sInner = if (isPlaying) pInner else 1f

    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = if (isLandscape) 2.dp else 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Внешний лепесток (вращается в одну сторону).
        Box(
            modifier = Modifier
                .size(outerSize)
                .graphicsLayer { rotationZ = rotOuter.value; scaleX = sOuter; scaleY = sOuter }
                .clip(outerShape)
                .background(cs.secondaryContainer),
        )
        // Внутренний лепесток (вращается в другую сторону, чуть быстрее).
        Box(
            modifier = Modifier
                .size(innerSize)
                .graphicsLayer { rotationZ = rotInner.value; scaleX = sInner; scaleY = sInner }
                .clip(outerShape)
                .background(innerColor),
        )
        // Контент поверх — не вращается.
        Box(modifier = Modifier.width(innerSize), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Sea",
                    style = if (isLandscape) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = onColor,
                )
                Spacer(Modifier.height(if (isLandscape) 4.dp else 10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp),
                ) {
                    // Лайк (лепесток -> плавно морфирует в скругленный квадрат при зажатии)
                    val likeSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(if (isLandscape) 36.dp else 46.dp)
                            .m3eCookiePress(
                                petals = 8,
                                amp = 0.16f,
                                cornerRadiusDp = 12.dp,
                                pressedScale = 0.88f,
                                interactionSource = likeSource,
                            )
                            .background(sideBtnBg)
                            .clickable(
                                interactionSource = likeSource,
                                indication = ripple(bounded = true),
                                onClick = {
                                    ClickFeedback.play()
                                    onLike()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.cd_like),
                            tint = if (isLiked) (if (isDark) cs.primary else Color(0xFFE53935)) else sideBtnTint,
                            modifier = Modifier.size(if (isLandscape) 16.dp else 20.dp),
                        )
                    }
                    // Плей/пауза (лепесток -> плавно морфирует в скругленный квадрат при зажатии)
                    val playSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(if (isLandscape) 44.dp else 58.dp)
                            .m3eCookiePress(
                                petals = 8,
                                amp = 0.16f,
                                cornerRadiusDp = 14.dp,
                                pressedScale = 0.88f,
                                interactionSource = playSource,
                            )
                            .background(cs.primary)
                            .clickable(
                                enabled = !loading,
                                interactionSource = playSource,
                                indication = ripple(bounded = true),
                                onClick = {
                                    ClickFeedback.play()
                                    onPlayPause()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = loading,
                            enter = fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.65f),
                            exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.65f),
                        ) {
                            LoadingIndicator(
                                modifier = Modifier.size(if (isLandscape) 18.dp else 24.dp),
                                color = cs.onPrimary,
                            )
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !loading,
                            enter = fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.65f),
                            exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.65f),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.cd_play),
                                tint = cs.onPrimary,
                                modifier = Modifier.size(if (isLandscape) 22.dp else 28.dp),
                            )
                        }
                    }
                    // Следующий (лепесток -> плавно морфирует в скругленный квадрат при зажатии)
                    val nextSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(if (isLandscape) 36.dp else 46.dp)
                            .m3eCookiePress(
                                petals = 8,
                                amp = 0.16f,
                                cornerRadiusDp = 12.dp,
                                pressedScale = 0.88f,
                                interactionSource = nextSource,
                            )
                            .background(sideBtnBg)
                            .clickable(
                                interactionSource = nextSource,
                                indication = ripple(bounded = true),
                                onClick = {
                                    ClickFeedback.play()
                                    onNext()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.cd_next),
                            tint = sideBtnTint,
                            modifier = Modifier.size(if (isLandscape) 18.dp else 22.dp),
                        )
                    }
                }
                Spacer(Modifier.height(if (isLandscape) 4.dp else 12.dp))
                Text(
                    text = playingTitle ?: androidx.compose.ui.res.stringResource(com.melo.music.R.string.sea_default_title),
                    style = if (isLandscape) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = onColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = if (isLandscape) 8.dp else 18.dp),
                )
                Text(
                    text = playingArtist ?: androidx.compose.ui.res.stringResource(com.melo.music.R.string.sea_default_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = onColor.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = if (isLandscape) 8.dp else 18.dp),
                )
            }
        }
    }
}

@Composable
internal fun HomeFeed(
    recommendations: List<TrackItem>,
    history: List<TrackItem>,
    loading: Boolean,
    onLoadShelf: suspend (String) -> List<TrackItem>,
    nowPlayingUrl: String?,
    isPlaying: Boolean,
    resolvingUrl: String?,
    onPlay: (List<TrackItem>, Int) -> Unit,
    onTrackLongClick: (TrackItem) -> Unit,
    onMood: (String) -> Unit,
    onOpenAccount: () -> Unit,
    onPrefetch: (String) -> Unit,
    seaLoading: Boolean,
    seaIsPlaying: Boolean,
    seaTitle: String?,
    seaArtist: String?,
    seaIsLiked: Boolean,
    onSeaPlayPause: () -> Unit,
    onSeaNext: () -> Unit,
    onSeaLike: () -> Unit,
    onRelatedTracks: suspend (TrackItem) -> List<TrackItem>,
    onOpenArtist: (TrackItem) -> Unit = {},
    topInset: androidx.compose.ui.unit.Dp = 0.dp,
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    homeViewModel: HomeViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
) {
    val recTracks = recommendations.filter { it.kind == ItemKind.TRACK }.distinctBy { it.url }

    val personalizedShelves by homeViewModel.personalizedShelves.collectAsState()
    val quickPicks by homeViewModel.quickPicks.collectAsState()
    val shelvesLoading by homeViewModel.shelvesLoading.collectAsState()
    val quickPicksLoading by homeViewModel.quickPicksLoading.collectAsState()
    val shelfCache = homeViewModel.shelfCache

    LaunchedEffect(history.size, recommendations.size) {
        homeViewModel.ensureLoaded(recTracks, onLoadShelf, onRelatedTracks)
    }
    val subscriptions by com.melo.music.artists.ArtistSubscriptionManager.subscriptionsFlow.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize().bouncyOverscroll(),
        contentPadding = PaddingValues(top = topInset, bottom = 16.dp + bottomInset),
    ) {
        item(key = "home_greeting") { Greeting(onOpenAccount) }

        item(key = "home_sea") {
            val thumbs = remember(history, recommendations) {
                (history + recommendations).mapNotNull { it.thumbnailUrl }.distinct().take(3)
            }
            val topArtists = remember(history) {
                history.mapNotNull { it.uploader }.distinct().take(2).joinToString(", ")
            }
            SeaCard(
                loading = seaLoading,
                playingTitle = seaTitle,
                playingArtist = seaArtist,
                isPlaying = seaIsPlaying,
                isLiked = seaIsLiked,
                recentThumbs = thumbs,
                topArtistsHint = topArtists,
                onPlayPause = onSeaPlayPause,
                onNext = onSeaNext,
                onLike = onSeaLike,
            )
        }

        if (subscriptions.isNotEmpty()) {
            item(key = "home_subs_title") { SectionTitle(androidx.compose.ui.res.stringResource(com.melo.music.R.string.section_subscriptions)) }
            item(key = "home_subs_row") {
                val subRowState = rememberLazyListState()
                LazyRow(
                    state = subRowState,
                    modifier = Modifier.bouncyHorizontalOverscroll(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(subscriptions, key = { "home_sub_${it.url}" }) { artist ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(84.dp)
                                .clickable { onOpenArtist(artist) },
                        ) {
                            Artwork(
                                url = artist.thumbnailUrl,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = artist.cleanTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item(key = "home_history_title") { SectionTitle(androidx.compose.ui.res.stringResource(com.melo.music.R.string.section_recently_played)) }
            item(key = "home_history_row") {
                val histRowState = rememberLazyListState()
                LazyRow(
                    state = histRowState,
                    modifier = Modifier.bouncyHorizontalOverscroll(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(history.take(20), key = { idx, t -> "hist_${idx}_${t.url}" }) { index, t ->
                        ShelfCard(
                            item = t,
                            playing = nowPlayingUrl == t.url && isPlaying,
                            resolving = resolvingUrl == t.url,
                            onClick = { onPlay(history, history.indexOf(t)) },
                            onLongClick = { onTrackLongClick(t) },
                            modifier = Modifier.carouselCenterItemEffect(histRowState, index),
                        )
                    }
                }
            }
        }

        val displayedQuickPicks = if (quickPicks.isNotEmpty()) quickPicks else recTracks.take(12)
        val quickLoading = (quickPicksLoading || loading) && displayedQuickPicks.isEmpty()
        if (quickLoading || displayedQuickPicks.isNotEmpty()) {
            item(key = "home_quick_title") { SectionTitle(androidx.compose.ui.res.stringResource(com.melo.music.R.string.section_quick_picks)) }
            item(key = "home_quick_grid") {
                QuickPickGrid(
                    displayedQuickPicks, quickLoading, nowPlayingUrl, isPlaying, resolvingUrl,
                    onPlay, onTrackLongClick,
                )
            }
        }

        // Персонализированные полки: фиксированные слоты с Crossfade, чтобы скелеты плавно переходили в карточки
        val showShelfSkeletons = shelvesLoading && personalizedShelves.isEmpty()
        if (showShelfSkeletons || personalizedShelves.isNotEmpty()) {
            val slotCount = if (showShelfSkeletons) 2 else personalizedShelves.size
            items(slotCount, key = { idx -> "pers_slot_$idx" }) { idx ->
                val shelf = personalizedShelves.getOrNull(idx)
                Crossfade(
                    targetState = shelf,
                    animationSpec = tween(320),
                    label = "persSlotFade_$idx",
                ) { loadedShelf ->
                    if (loadedShelf == null) {
                        Column {
                            SectionTitleSkeleton()
                            ShelfSkeletonRow()
                        }
                    } else {
                        val (title, tracks) = loadedShelf
                        Column {
                            SectionTitle(title)
                            if (tracks.isEmpty()) {
                                HorizontalShelf(
                                    title.lowercase(), shelfCache, onLoadShelf, nowPlayingUrl, isPlaying,
                                    resolvingUrl, onPlay, onTrackLongClick, onPrefetch,
                                )
                            } else {
                                val persRowState = rememberLazyListState()
                                LazyRow(
                                    state = persRowState,
                                    modifier = Modifier.bouncyHorizontalOverscroll(),
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(tracks, key = { itemIdx, t -> "pers_${idx}_${itemIdx}_${t.url}" }) { index, t ->
                                        ShelfCard(
                                            item = t,
                                            playing = nowPlayingUrl == t.url && isPlaying,
                                            resolving = resolvingUrl == t.url,
                                            onClick = { onPlay(tracks, index) },
                                            onLongClick = { onTrackLongClick(t) },
                                            modifier = Modifier.carouselCenterItemEffect(persRowState, index),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "rec_title") { SectionTitle(androidx.compose.ui.res.stringResource(com.melo.music.R.string.section_recommended)) }
        item(key = "rec_initial_slot") {
            Crossfade(
                targetState = loading && recTracks.isEmpty(),
                animationSpec = tween(320),
                label = "recInitialFade",
            ) { isRecLoading ->
                Column {
                    if (isRecLoading) {
                        repeat(4) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                                TrackCardSkeleton()
                            }
                        }
                    } else {
                        recTracks.take(4).forEachIndexed { index, t ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                                TrackCard(
                                    item = t,
                                    resolving = resolvingUrl == t.url,
                                    playing = nowPlayingUrl == t.url && isPlaying,
                                    onClick = { onPlay(recTracks, index) },
                                    onLongClick = { onTrackLongClick(t) },
                                )
                            }
                        }
                    }
                }
            }
        }
        itemsIndexed(recTracks.drop(4), key = { index, it -> "rec_${index + 4}_${it.url}" }) { index, t ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 5.dp)
                    .animateItem(fadeInSpec = tween(280)),
            ) {
                TrackCard(
                    item = t,
                    resolving = resolvingUrl == t.url,
                    playing = nowPlayingUrl == t.url && isPlaying,
                    onClick = { onPlay(recTracks, index + 4) },
                    onLongClick = { onTrackLongClick(t) },
                )
            }
        }
    }
}

@Composable
internal fun Greeting(onOpenAccount: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val greet = androidx.compose.ui.res.stringResource(
        when (hour) {
            in 5..11 -> com.melo.music.R.string.greeting_morning
            in 12..17 -> com.melo.music.R.string.greeting_day
            in 18..22 -> com.melo.music.R.string.greeting_evening
            else -> com.melo.music.R.string.greeting_night
        }
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = if (isLandscape) 4.dp else 16.dp, bottom = if (isLandscape) 2.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(
            com.melo.music.auth.AuthManager.avatarUrl,
            if (isLandscape) 36.dp else 46.dp,
            Modifier.clip(CircleShape).clickable(onClick = onOpenAccount),
        )
        Spacer(Modifier.width(if (isLandscape) 10.dp else 14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = greet,
                style = (if (isLandscape) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge).copy(
                    fontSize = if (isLandscape) 18.sp else 22.sp,
                    letterSpacing = (-0.3).sp,
                ),
                fontWeight = FontWeight.Bold,
                color = cs.onBackground,
            )
            Text(
                text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.home_subtitle),
                style = if (isLandscape) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                color = cs.onBackground.copy(alpha = 0.65f),
            )
        }
    }
}

