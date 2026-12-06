package com.melo.music.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.melo.music.extractor.Source
import com.melo.music.extractor.TrackItem
import com.melo.music.stats.YearReviewSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val STORY_SLIDE_COUNT = 5
private const val STORY_DURATION_MS = 6500L

@Composable
internal fun YearReviewScreen(
    onPlay: (List<TrackItem>, Int) -> Unit,
    onOpenArtist: (TrackItem) -> Unit,
    onClose: () -> Unit,
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    vm: YearReviewViewModel = viewModel(),
) {
    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { vm.refresh() }

    val state by vm.uiState.collectAsState()
    val cs = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = cs.background,
    ) {
        when (val s = state) {
            is YearReviewUiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = cs.primary)
                }
            }
            is YearReviewUiState.Ready -> {
                val summary = s.summary
                if (!summary.hasEnoughData) {
                    YearReviewEmptyState(year = summary.year, onClose = onClose)
                } else {
                    YearReviewStories(
                        summary = summary,
                        onPlay = onPlay,
                        onOpenArtist = onOpenArtist,
                        onClose = onClose,
                        bottomInset = bottomInset,
                    )
                }
            }
        }
    }
}

@Composable
private fun YearReviewEmptyState(year: Int, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.action_close), tint = cs.onBackground)
            }
        }
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Insights, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(14.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_low_data_title, year),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onBackground,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_low_data_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun YearReviewStories(
    summary: YearReviewSummary,
    onPlay: (List<TrackItem>, Int) -> Unit,
    onOpenArtist: (TrackItem) -> Unit,
    onClose: () -> Unit,
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    initialPage: Int = 0,
    revealImmediate: Boolean = false,
) {
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { STORY_SLIDE_COUNT })
    val scope = rememberCoroutineScope()

    val pageFloat = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
        .coerceIn(0f, (STORY_SLIDE_COUNT - 1).toFloat())
    val basePage = pageFloat.toInt().coerceIn(0, STORY_SLIDE_COUNT - 1)
    val nextPage = (basePage + 1).coerceIn(0, STORY_SLIDE_COUNT - 1)
    val frac = (pageFloat - basePage).coerceIn(0f, 1f)
    val livePalette = lerpPalette(slideColors(basePage), slideColors(nextPage), frac)

    val inf = rememberInfiniteTransition(label = "m3eSceneRot")
    val bgAngle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(28000, easing = LinearEasing), RepeatMode.Restart),
        label = "bgAngle",
    )
    val rot = if (revealImmediate) 0f else bgAngle

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(livePalette.bg)
            .pointerInput(pagerState.currentPage) {
                detectTapGestures(
                    onTap = { offset ->
                        val width = size.width
                        if (offset.x < width * 0.25f) {
                            if (pagerState.currentPage > 0) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            }
                        } else if (offset.x > width * 0.75f) {
                            if (pagerState.currentPage < STORY_SLIDE_COUNT - 1) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            } else {
                                onClose()
                            }
                        }
                    },
                )
            },
    ) {
        // Единые фоновые фигуры, которые плавно трансформируются при свайпе
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(340.dp)
                .graphicsLayer {
                    val wave = kotlin.math.sin(pageFloat * 1.15f)
                    translationX = 90.dp.toPx() - wave * 52.dp.toPx()
                    translationY = (-40).dp.toPx() + pageFloat * 24.dp.toPx()
                    val s = 1f + kotlin.math.cos(pageFloat * 1.4f) * 0.14f
                    scaleX = s
                    scaleY = s
                    rotationZ = rot + pageFloat * 48f
                }
                .clip(
                    when (pagerState.currentPage) {
                        0 -> MaterialShapes.SoftBurst.toShape()
                        1 -> MaterialShapes.Cookie9Sided.toShape()
                        2 -> MaterialShapes.Clover4Leaf.toShape()
                        3 -> MaterialShapes.Sunny.toShape()
                        else -> MaterialShapes.Flower.toShape()
                    },
                )
                .background(livePalette.shapeTone),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(280.dp)
                .graphicsLayer {
                    val wave = kotlin.math.cos(pageFloat * 1.2f)
                    translationX = (-90).dp.toPx() + pageFloat * 28.dp.toPx()
                    translationY = 80.dp.toPx() - wave * 34.dp.toPx()
                    val s = 1f + kotlin.math.sin(pageFloat * 1.3f) * 0.12f
                    scaleX = s
                    scaleY = s
                    rotationZ = -rot * 0.7f - pageFloat * 40f
                }
                .clip(MaterialShapes.Cookie12Sided.toShape())
                .background(livePalette.shapeTone),
        )

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
        ) { page ->
            val isActive = pagerState.currentPage == page
            val dist = kotlin.math.abs(page - pageFloat)
            val pageAlpha = if (revealImmediate) 1f else (1f - dist * 1.55f).coerceIn(0f, 1f)
            val pageScale = if (revealImmediate) 1f else (1f - dist * 0.08f).coerceIn(0.9f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = pageAlpha
                        scaleX = pageScale
                        scaleY = pageScale
                    },
            ) {
                YearReviewSlideHost(
                    page = page,
                    summary = summary,
                    palette = livePalette,
                    rot = rot,
                    isActive = isActive || revealImmediate,
                    revealImmediate = revealImmediate,
                    bottomInset = bottomInset,
                    onNext = {
                        if (pagerState.currentPage < STORY_SLIDE_COUNT - 1) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                    onPlay = onPlay,
                    onOpenArtist = onOpenArtist,
                )
            }
        }

        // Верхняя панель шагов (без автопрокрутки)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (i in 0 until STORY_SLIDE_COUNT) {
                    val segFill by animateFloatAsState(
                        targetValue = if (i <= pagerState.currentPage) 1f else 0f,
                        animationSpec = tween(260),
                        label = "seg_$i",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(livePalette.content.copy(alpha = 0.22f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(segFill)
                                .clip(CircleShape)
                                .background(livePalette.content),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Melo · ${summary.year}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = livePalette.content.copy(alpha = 0.85f),
                )
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.action_close), tint = livePalette.content)
                }
            }
        }
    }
}

private fun lerpPalette(a: SlidePalette, b: SlidePalette, t: Float): SlidePalette = SlidePalette(
    bg = androidx.compose.ui.graphics.lerp(a.bg, b.bg, t),
    content = androidx.compose.ui.graphics.lerp(a.content, b.content, t),
    accent = androidx.compose.ui.graphics.lerp(a.accent, b.accent, t),
    onAccent = androidx.compose.ui.graphics.lerp(a.onAccent, b.onAccent, t),
    surfaceTile = androidx.compose.ui.graphics.lerp(a.surfaceTile, b.surfaceTile, t),
    shapeTone = androidx.compose.ui.graphics.lerp(a.shapeTone, b.shapeTone, t),
)

private data class SlidePalette(
    val bg: Color,
    val content: Color,
    val accent: Color,
    val onAccent: Color,
    val surfaceTile: Color,
    val shapeTone: Color,
)

@Composable
private fun slideColors(page: Int): SlidePalette {
    val cs = MaterialTheme.colorScheme
    return when (page) {
        0 -> SlidePalette(cs.surfaceContainerLow, cs.onSurface, cs.primary, cs.onPrimary, cs.surfaceContainerHigh, cs.primaryContainer.copy(alpha = 0.55f))
        1 -> SlidePalette(cs.primaryContainer, cs.onPrimaryContainer, cs.primary, cs.onPrimary, cs.surface.copy(alpha = 0.22f), cs.surface.copy(alpha = 0.14f))
        2 -> SlidePalette(cs.secondaryContainer, cs.onSecondaryContainer, cs.secondary, cs.onSecondary, cs.surface.copy(alpha = 0.22f), cs.surface.copy(alpha = 0.14f))
        3 -> SlidePalette(cs.tertiaryContainer, cs.onTertiaryContainer, cs.tertiary, cs.onTertiary, cs.surface.copy(alpha = 0.22f), cs.surface.copy(alpha = 0.14f))
        else -> SlidePalette(cs.surfaceContainer, cs.onSurface, cs.primary, cs.onPrimary, cs.surfaceContainerHighest, cs.primaryContainer.copy(alpha = 0.45f))
    }
}

@Composable
private fun YearReviewSlideHost(
    page: Int,
    summary: YearReviewSummary,
    palette: SlidePalette,
    rot: Float,
    isActive: Boolean,
    revealImmediate: Boolean,
    bottomInset: androidx.compose.ui.unit.Dp,
    onNext: () -> Unit,
    onPlay: (List<TrackItem>, Int) -> Unit,
    onOpenArtist: (TrackItem) -> Unit,
) {
    var step1 by remember(page, revealImmediate) { mutableStateOf(revealImmediate) }
    var step2 by remember(page, revealImmediate) { mutableStateOf(revealImmediate) }
    var step3 by remember(page, revealImmediate) { mutableStateOf(revealImmediate) }

    LaunchedEffect(isActive, page, revealImmediate) {
        if (revealImmediate) {
            step1 = true; step2 = true; step3 = true
            return@LaunchedEffect
        }
        if (!isActive) {
            step1 = false; step2 = false; step3 = false
            return@LaunchedEffect
        }
        delay(60)
        step1 = true
        delay(180)
        step2 = true
        delay(220)
        step3 = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 72.dp, bottom = 20.dp + bottomInset),
    ) {
        when (page) {
            0 -> SlideIntro(summary, palette, step1, step2, step3, rot, onNext)
            1 -> SlideMinutes(summary, palette, step1, step2, step3, revealImmediate, rot)
            2 -> SlideArtists(summary, palette, step1, step2, step3, revealImmediate, onOpenArtist)
            3 -> SlideTracks(summary, palette, step1, step2, step3, onPlay)
            else -> SlideTaste(summary, palette, step1, step2, step3, revealImmediate)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SlideIntro(
    summary: YearReviewSummary,
    palette: SlidePalette,
    step1: Boolean,
    step2: Boolean,
    step3: Boolean,
    rot: Float,
    onNext: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Верхний крупный выразительный герб года
        RevealBlock(visible = step1, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(250.dp)
                        .graphicsLayer { rotationZ = rot * 0.4f }
                        .clip(MaterialShapes.SoftBurst.toShape())
                        .background(palette.shapeTone),
                )
                Box(
                    modifier = Modifier
                        .size(188.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            tint = palette.onAccent,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${summary.year}",
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 48.sp, letterSpacing = (-1.5).sp),
                            fontWeight = FontWeight.Black,
                            color = palette.onAccent,
                        )
                    }
                }
            }
        }

        // Нижняя плотная редакционная типографика + Pill-кнопка
        Column(modifier = Modifier.fillMaxWidth()) {
            RevealBlock(visible = step2) {
                Column {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_hero_title),
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 44.sp, lineHeight = 46.sp, letterSpacing = (-1.2).sp),
                        fontWeight = FontWeight.Black,
                        color = palette.content,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_hero_sub),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.content.copy(alpha = 0.78f),
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            RevealBlock(visible = step3) {
                Surface(
                    shape = CircleShape,
                    color = palette.accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onNext),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_view_review),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.onAccent,
                        )
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = palette.onAccent)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SlideMinutes(
    summary: YearReviewSummary,
    palette: SlidePalette,
    step1: Boolean,
    step2: Boolean,
    step3: Boolean,
    revealImmediate: Boolean,
    rot: Float,
) {
    val animatedMinutes by animateIntAsState(
        targetValue = if (step2) summary.totalMinutes.toInt() else 0,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "minutesRoll",
    )
    val displayMinutes = if (revealImmediate) summary.totalMinutes.toInt() else animatedMinutes
    val hours = summary.totalMinutes / 60

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Верхний заголовок-плашка
        RevealBlock(visible = step1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = CircleShape, color = palette.surfaceTile) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = palette.content, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_time_in_sound), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = palette.content)
                    }
                }
                if (hours > 0) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_approx_hours, hours),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = palette.content,
                    )
                }
            }
        }

        // Центр: гигантская фигура Cookie9Sided с цифрой минут
        RevealBlock(visible = step2, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(292.dp)
                        .graphicsLayer { rotationZ = if (revealImmediate) 0f else rot * 0.2f }
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(palette.accent),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$displayMinutes",
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 84.sp, lineHeight = 84.sp, letterSpacing = (-3.0).sp),
                        fontWeight = FontWeight.Black,
                        color = palette.onAccent,
                    )
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_minutes_of_music),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.onAccent.copy(alpha = 0.88f),
                    )
                }
            }
        }

        // Низ: асимметричная Bento-сетка показателей
        RevealBlock(visible = step3) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 32.dp, bottomStart = 32.dp, topEnd = 14.dp, bottomEnd = 14.dp),
                        color = palette.surfaceTile,
                        modifier = Modifier.weight(1.2f).height(96.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text("${summary.totalPlays}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = palette.content)
                            Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_plays), style = MaterialTheme.typography.labelMedium, color = palette.content.copy(alpha = 0.78f))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp, topEnd = 32.dp, bottomEnd = 32.dp),
                        color = palette.surfaceTile,
                        modifier = Modifier.weight(1f).height(96.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text("${summary.uniqueTracksCount}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = palette.content)
                            Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_unique_tracks), style = MaterialTheme.typography.labelMedium, color = palette.content.copy(alpha = 0.78f))
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = palette.surfaceTile,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_saved_favorites), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = palette.content)
                        Text("${summary.favoritesCount}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = palette.content)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SlideArtists(
    summary: YearReviewSummary,
    palette: SlidePalette,
    step1: Boolean,
    step2: Boolean,
    step3: Boolean,
    revealImmediate: Boolean,
    onOpenArtist: (TrackItem) -> Unit,
) {
    val top = summary.favoriteArtists.firstOrNull()
    val morphProgress by animateFloatAsState(
        targetValue = if (step2) 0.14f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "artistSeal",
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        RevealBlock(visible = step1) {
            Surface(shape = CircleShape, color = palette.surfaceTile) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.content, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_artist_of_year), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = palette.content)
                }
            }
        }

        // Главный артист: крупный портрет + наклонённый бейдж #1
        if (top != null) {
            RevealBlock(visible = step2, modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(32.dp))
                        .clickable { onOpenArtist(top.artistItem) },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Artwork(
                            url = top.thumbnailUrl,
                            modifier = Modifier
                                .size(204.dp)
                                .clip(
                                    MorphingCookieShape(
                                        petals = 10,
                                        amp = 0.08f,
                                        cornerRadiusDp = 32.dp,
                                        progress = if (revealImmediate) 0.14f else morphProgress,
                                    ),
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = 8.dp, y = 4.dp)
                                .size(62.dp)
                                .clip(MaterialShapes.SoftBurst.toShape())
                                .background(palette.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("#1", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = palette.onAccent)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = top.name,
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp, letterSpacing = (-1.0).sp),
                        fontWeight = FontWeight.Black,
                        color = palette.content,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (top.playsCount > 0) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_artist_plays_year, top.playsCount),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.content.copy(alpha = 0.78f),
                        )
                    }
                }
            }
        }

        // Низ: 2 крупные плитки #2 и #3 рядом
        RevealBlock(visible = step3) {
            val rest = summary.favoriteArtists.drop(1).take(2)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rest.forEachIndexed { idx, artist ->
                    val shape = if (idx == 0) {
                        RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 16.dp, bottomEnd = 16.dp)
                    } else {
                        RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp, topEnd = 28.dp, bottomEnd = 28.dp)
                    }
                    Surface(
                        shape = shape,
                        color = palette.surfaceTile,
                        modifier = Modifier
                            .weight(1f)
                            .height(132.dp)
                            .clip(shape)
                            .clickable { onOpenArtist(artist.artistItem) },
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Artwork(url = artist.thumbnailUrl, modifier = Modifier.size(44.dp).clip(CircleShape))
                                Text("#${idx + 2}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = palette.content.copy(alpha = 0.75f))
                            }
                            Column {
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (artist.playsCount > 0) {
                                    Text(
                                        text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_times_short, artist.playsCount),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.content.copy(alpha = 0.75f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SlideTracks(
    summary: YearReviewSummary,
    palette: SlidePalette,
    step1: Boolean,
    step2: Boolean,
    step3: Boolean,
    onPlay: (List<TrackItem>, Int) -> Unit,
) {
    val trackList = summary.topTracks.map { it.track }
    val top = summary.topTracks.firstOrNull()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        RevealBlock(visible = step1) {
            Surface(shape = CircleShape, color = palette.surfaceTile) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = palette.content, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_track_on_repeat), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = palette.content)
                }
            }
        }

        // Главный трек #1 — крупная фигурная карточка
        if (top != null) {
            RevealBlock(visible = step2, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(36.dp),
                        color = palette.surfaceTile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(36.dp))
                            .clickable { onPlay(trackList, 0) },
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Artwork(
                                    url = top.track.thumbnailUrl,
                                    modifier = Modifier
                                        .size(164.dp)
                                        .clip(MaterialShapes.Clover4Leaf.toShape()),
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = palette.accent,
                                    modifier = Modifier.offset(x = 6.dp, y = (-6).dp),
                                ) {
                                    Text(
                                        text = "${top.playCount}x",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Black,
                                        color = palette.onAccent,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = top.track.title,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                                color = palette.content,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            top.track.uploader?.let { up ->
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = up,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.content.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            Surface(
                                shape = CircleShape,
                                color = palette.accent,
                                modifier = Modifier.height(46.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.onAccent)
                                    Spacer(Modifier.width(6.dp))
                                    Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_play_top_1), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = palette.onAccent)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Низ: ступенчатые смещённые карточки #2 и #3
        RevealBlock(visible = step3) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                summary.topTracks.drop(1).take(2).forEachIndexed { idx, stat ->
                    val endPad = if (idx == 0) 24.dp else 0.dp
                    val startPad = if (idx == 1) 24.dp else 0.dp
                    Surface(
                        shape = CircleShape,
                        color = palette.surfaceTile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = startPad, end = endPad)
                            .clip(CircleShape)
                            .clickable { onPlay(trackList, idx + 1) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Artwork(
                                url = stat.track.thumbnailUrl,
                                modifier = Modifier.size(44.dp).clip(CircleShape),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stat.track.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                stat.track.uploader?.let { up ->
                                    Text(
                                        text = up,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.content.copy(alpha = 0.75f),
                                        maxLines = 1,
                                    )
                                }
                            }
                            Text(
                                text = "#${idx + 2} · ${stat.playCount}x",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Black,
                                color = palette.content,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlideTaste(
    summary: YearReviewSummary,
    palette: SlidePalette,
    step1: Boolean,
    step2: Boolean,
    step3: Boolean,
    revealImmediate: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Верх: крупный заголовок + длительность
        RevealBlock(visible = step1) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_rotation_profile), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = palette.accent)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_taste_profile),
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 38.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp),
                    fontWeight = FontWeight.Black,
                    color = palette.content,
                )
                if (summary.avgTrackDurationSec > 0L) {
                    Spacer(Modifier.height(10.dp))
                    val m = summary.avgTrackDurationSec / 60
                    val sec = summary.avgTrackDurationSec % 60
                    Surface(shape = CircleShape, color = palette.surfaceTile) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_avg_track, m, sec),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.content,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        // Середина: разноразмерные теги вкуса (крупные лидеры + средние)
        if (summary.tasteKeywords.isNotEmpty()) {
            RevealBlock(visible = step2, modifier = Modifier.weight(1f)) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        summary.tasteKeywords.forEachIndexed { idx, kw ->
                            val isHero = idx < 2
                            val pillShape = when (idx % 3) {
                                0 -> CircleShape
                                1 -> RoundedCornerShape(topStart = 24.dp, bottomEnd = 24.dp, topEnd = 10.dp, bottomStart = 10.dp)
                                else -> RoundedCornerShape(16.dp)
                            }
                            val bg = if (isHero) palette.accent else palette.surfaceTile
                            val fg = if (isHero) palette.onAccent else palette.content
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(bg)
                                    .padding(
                                        horizontal = if (isHero) 22.dp else 16.dp,
                                        vertical = if (isHero) 14.dp else 10.dp,
                                    ),
                            ) {
                                Text(
                                    text = kw,
                                    style = if (isHero) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isHero) FontWeight.Black else FontWeight.SemiBold,
                                    color = fg,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Низ: крупные пропорциональные блоки платформ
        if (summary.sourceBreakdown.isNotEmpty()) {
            RevealBlock(visible = step3) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_platforms_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.content.copy(alpha = 0.7f),
                    )
                    summary.sourceBreakdown.forEachIndexed { idx, share ->
                        val label = when (share.source) {
                            Source.YOUTUBE_MUSIC -> "YouTube Music"
                            Source.SOUNDCLOUD -> "SoundCloud"
                            Source.BANDCAMP -> "Bandcamp"
                            Source.DEEZER -> "Deezer"
                            Source.TIDAL -> "Tidal"
                            Source.LOCAL -> androidx.compose.ui.res.stringResource(com.melo.music.R.string.yr_local_files)
                        }
                        val barAnim by animateFloatAsState(
                            targetValue = if (step3) share.percent / 100f else 0f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
                            label = "bar_${share.source}",
                        )
                        val fillFraction = (if (revealImmediate) share.percent / 100f else barAnim).coerceIn(0.08f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceTile),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fillFraction)
                                    .clip(CircleShape)
                                    .background(if (idx == 0) palette.accent else palette.content.copy(alpha = 0.22f)),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (idx == 0) palette.onAccent else palette.content,
                                )
                                Text(
                                    text = "${share.percent}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = palette.content,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RevealBlock(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Элемент всегда занимает своё место в разметке, чтобы при появлении не подбрасывать соседей.
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(260),
        label = "revealAlpha",
    )
    val shiftY by animateFloatAsState(
        targetValue = if (visible) 0f else 22f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "revealShift",
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.96f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "revealScale",
    )
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            this.translationY = shiftY.dp.toPx()
            this.scaleX = scale
            this.scaleY = scale
        },
    ) {
        content()
    }
}
