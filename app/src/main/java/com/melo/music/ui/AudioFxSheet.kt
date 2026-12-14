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


/**
 * Официальный Material 3 Expressive ButtonGroup из Jetpack Compose (Google I/O 2025):
 * Использует ButtonGroup со встроенными toggleableItem и автоматической анимацией ширины (animatedWidth).
 * Компактно располагается под обложкой прямо над названием трека в цвет текущей обложки.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun ExpressiveSpeedButtonGroup(
    speed: Float,
    onSetSpeed: (Float) -> Unit,
    hasActiveFx: Boolean,
    onOpenFxPanel: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    onLongPressSlowed: () -> Unit = {},
    onLongPressSpeed: () -> Unit = {},
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val speeds = remember { listOf(0.93f, 1.0f, 1.15f) }

    val isDarkAccent = accent.luminance() < 0.40f
    val activeColor = if (isDarkAccent) lerp(accent, Color.White, 0.32f) else accent
    val activeOnColor = if (activeColor.luminance() > 0.55f) Color(0xFF141210) else Color.White

    val speedColorScheme = MaterialTheme.colorScheme.copy(
        primary = activeColor,
        onPrimary = activeOnColor,
        primaryContainer = activeColor,
        onPrimaryContainer = activeOnColor,
        secondaryContainer = lerp(Color(0xFF282420), accent, 0.30f),
        onSecondaryContainer = Color.White.copy(alpha = 0.92f),
        surfaceContainer = lerp(Color(0xFF221E1C), accent, 0.25f).copy(alpha = 0.85f),
        onSurface = Color.White.copy(alpha = 0.90f),
        outline = lerp(Color.White.copy(alpha = 0.15f), accent, 0.35f),
    )

    val compactStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp,
    )
    val compactTypography = MaterialTheme.typography.copy(
        labelLarge = compactStyle,
        labelMedium = compactStyle,
        labelSmall = compactStyle,
        bodyMedium = compactStyle,
    )

    MaterialTheme(
        colorScheme = speedColorScheme,
        typography = compactTypography,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalTextStyle provides compactStyle,
        ) {
            ButtonGroup(
                modifier = modifier
                    .padding(horizontal = 2.dp)
                    .fillMaxWidth(),
                expandedRatio = 0f,
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            ) {
                val buttons = listOf(
                    Triple(
                        if (speed < 0.985f && kotlin.math.abs(speed - 0.93f) >= 0.015f) {
                            String.format(java.util.Locale.US, "%.2fx", speed)
                        } else "Slowed",
                        Icons.Rounded.SlowMotionVideo,
                        0,
                    ),
                    Triple("Original", Icons.Rounded.PlayArrow, 1),
                    Triple(
                        if (speed > 1.015f && kotlin.math.abs(speed - 1.15f) >= 0.015f) {
                            String.format(java.util.Locale.US, "%.2fx", speed)
                        } else "Speed",
                        Icons.Rounded.Bolt,
                        2,
                    ),
                )
                val viewConfig = androidx.compose.ui.platform.LocalViewConfiguration.current
                buttons.forEach { (label, icon, index) ->
                    val targetSpeed = speeds[index]
                    val isChecked = when (index) {
                        0 -> speed < 0.985f
                        1 -> kotlin.math.abs(speed - 1.0f) <= 0.015f
                        else -> speed > 1.015f
                    }
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressScope = rememberCoroutineScope()
                    var longPressed by remember { mutableStateOf(false) }

                    if (index == 0 || index == 2) {
                        LaunchedEffect(interactionSource) {
                            var pressJob: kotlinx.coroutines.Job? = null
                            interactionSource.interactions.collect { interaction ->
                                when (interaction) {
                                    is androidx.compose.foundation.interaction.PressInteraction.Press -> {
                                        longPressed = false
                                        pressJob?.cancel()
                                        pressJob = pressScope.launch {
                                            kotlinx.coroutines.delay(viewConfig.longPressTimeoutMillis)
                                            longPressed = true
                                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                            if (index == 0) onLongPressSlowed() else onLongPressSpeed()
                                        }
                                    }
                                    is androidx.compose.foundation.interaction.PressInteraction.Release,
                                    is androidx.compose.foundation.interaction.PressInteraction.Cancel -> {
                                        pressJob?.cancel()
                                    }
                                }
                            }
                        }
                    }

                    ToggleButton(
                        checked = isChecked,
                        onCheckedChange = {
                            if (longPressed) {
                                longPressed = false
                            } else {
                                ClickFeedback.play()
                                onSetSpeed(targetSpeed)
                            }
                        },
                        interactionSource = interactionSource,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (isChecked && targetSpeed == 1.0f) Icons.Rounded.Check else icon,
                                contentDescription = label,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = label,
                                maxLines = 1,
                                softWrap = false,
                                style = compactStyle,
                            )
                        }
                    }
                }

                // ── Троеточие (...) — кнопка вызова расширенной панели FX ──
                ToggleButton(
                    checked = hasActiveFx,
                    onCheckedChange = {
                        ClickFeedback.play()
                        onOpenFxPanel()
                    },
                    modifier = Modifier.weight(0.72f),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "FX",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpeedFineTuneBottomSheet(
    isSlowed: Boolean,
    speed: Float,
    trackTitle: String?,
    onSetSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val minSpeed = if (isSlowed) 0.50f else 1.01f
    val maxSpeed = if (isSlowed) 0.99f else 2.00f
    val presets = if (isSlowed) listOf(0.75f, 0.85f, 0.90f, 0.93f) else listOf(1.10f, 1.15f, 1.25f, 1.50f)
    val clamped = speed.coerceIn(minSpeed, maxSpeed)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(
                            if (isSlowed) com.melo.music.R.string.fx_slowed_tune_title
                            else com.melo.music.R.string.fx_speed_tune_title,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                    Text(
                        text = buildString {
                            append(androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_for_this_track))
                            if (!trackTitle.isNullOrBlank()) append(" · ").append(trackTitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = {
                        ClickFeedback.play()
                        onSetSpeed(1.0f)
                    },
                ) {
                    Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_reset_speed), color = cs.primary)
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = {
                        ClickFeedback.play()
                        val next = ((clamped - 0.05f) * 100f).toInt() / 100f
                        onSetSpeed(next.coerceIn(minSpeed, maxSpeed))
                    },
                ) {
                    Text("-0.05x")
                }
                Text(
                    text = String.format(java.util.Locale.US, "%.2fx", speed),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.primary,
                )
                OutlinedButton(
                    onClick = {
                        ClickFeedback.play()
                        val next = ((clamped + 0.05f) * 100f).toInt() / 100f
                        onSetSpeed(next.coerceIn(minSpeed, maxSpeed))
                    },
                ) {
                    Text("+0.05x")
                }
            }

            Spacer(Modifier.height(10.dp))

            Slider(
                value = clamped,
                onValueChange = { raw ->
                    val rounded = kotlin.math.round(raw * 100f) / 100f
                    onSetSpeed(rounded.coerceIn(minSpeed, maxSpeed))
                },
                valueRange = minSpeed..maxSpeed,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    val active = kotlin.math.abs(speed - preset) < 0.01f
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) cs.primary else cs.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                ClickFeedback.play()
                                onSetSpeed(preset)
                            },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 10.dp),
                        ) {
                            Text(
                                text = String.format(java.util.Locale.US, "%.2fx", preset),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) cs.onPrimary else cs.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioFxBottomSheet(
    bassBoost: Boolean,
    onSetBassBoost: (Boolean) -> Unit,
    bassStrength: Int = 85,
    onSetBassStrength: (Int) -> Unit = {},
    crushAmount: Float,
    onSetCrush: (Float) -> Unit,
    pitchSemi: Float,
    onSetPitchSemi: (Float) -> Unit,
    noteShiftSeed: Long,
    onRandomizeNotes: () -> Unit,
    onResetAll: () -> Unit,
    accent: Color,
    onDismiss: () -> Unit,
    trackTitle: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val titleColor = cs.onSurface
    val subColor = cs.onSurfaceVariant

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp)
                .padding(bottom = 48.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                    )
                    Text(
                        text = buildString {
                            append(androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_for_this_track))
                            if (!trackTitle.isNullOrBlank()) append(" · ").append(trackTitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = {
                    ClickFeedback.play()
                    onResetAll()
                }) {
                    Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.action_reset), color = cs.primary)
                }
            }

            Spacer(Modifier.height(16.dp))

            // 1. Усиление басов (Bass Boost) + сила для этого трека
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isDark) cs.surfaceContainer else cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (bassBoost) cs.primary else subColor,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_bass_boost),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = titleColor,
                            )
                            Text(
                                androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_bass_boost_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = subColor,
                            )
                        }
                        Text(
                            text = "${bassStrength}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (bassBoost) cs.primary else subColor,
                        )
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = bassBoost,
                            onCheckedChange = {
                                ClickFeedback.play()
                                onSetBassBoost(it)
                            },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Slider(
                        value = bassStrength.toFloat(),
                        onValueChange = { onSetBassStrength(it.toInt()) },
                        valueRange = 10f..100f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 2. Искусственное ухудшение качества (Lo-Fi запись)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isDark) cs.surfaceContainer else cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Lo-Fi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${(crushAmount * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_lofi_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = subColor,
                    )
                    Spacer(Modifier.height(6.dp))
                    Slider(
                        value = crushAmount,
                        onValueChange = onSetCrush,
                        valueRange = 0f..1f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 3. Изменение тональности (Pitch Shift)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isDark) cs.surfaceContainer else cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_pitch),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor,
                            modifier = Modifier.weight(1f),
                        )
                        val sign = if (pitchSemi > 0) "+" else ""
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_pitch_value, sign, pitchSemi.toInt()),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_pitch_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = subColor,
                    )
                    Spacer(Modifier.height(6.dp))
                    Slider(
                        value = pitchSemi,
                        onValueChange = onSetPitchSemi,
                        valueRange = -6f..6f,
                        steps = 11,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 4. Рандомное смещение нот (Random Note Shifter)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isDark) cs.surfaceContainer else cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Casino,
                            contentDescription = null,
                            tint = if (noteShiftSeed != 0L) cs.primary else subColor,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_random_notes),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = titleColor,
                            )
                            Text(
                                if (noteShiftSeed != 0L) androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_random_notes_var, (noteShiftSeed % 10000).toInt()) else androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_random_notes_off),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (noteShiftSeed != 0L) cs.primary else subColor,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        androidx.compose.ui.res.stringResource(com.melo.music.R.string.fx_random_notes_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = subColor,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                ClickFeedback.play()
                                onRandomizeNotes()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(androidx.compose.ui.res.stringResource(if (noteShiftSeed == 0L) com.melo.music.R.string.fx_generate_notes else com.melo.music.R.string.fx_new_variation))
                        }
                        if (noteShiftSeed != 0L) {
                            OutlinedButton(
                                onClick = {
                                    ClickFeedback.play()
                                    onResetAll()
                                },
                            ) {
                                Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.action_off))
                            }
                        }
                    }
                }
            }
        }
    }
}

