@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.melo.music.map

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.Color as AColor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.melo.music.extractor.TrackItem
import com.melo.music.favorites.FavoritesManager
import com.melo.music.playlists.Playlist
import com.melo.music.playlists.PlaylistManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Marker
import kotlin.math.ln
import kotlin.math.max

private val MAP_BG = Color(0xFF131217)
private val GLASS = Color(0xF21C1A22)
private val SOLID = Color(0xFF24222C)

/** Состояние карты, доступное из не-Compose колбэков (слушатель карты). */
private class MapHolder {
    var drops: List<MapDrop> = emptyList()
    var userLocation: GeoPoint? = null
    val artCache = HashMap<String, Bitmap>()
    var render: () -> Unit = {}
}

/**
 * Карта музыки: пины с треками на реальной OSM-карте. Оставить можно только
 * по своей геолокации (трек выбираешь из избранного/плейлистов/поиска);
 * слушать — что угодно по всему миру. Близкие пины при отдалении сливаются
 * в кластер с числом.
 */
@Composable
fun MusicMapScreen(
    onSearch: (String) -> Flow<List<TrackItem>>,
    onPlay: (TrackItem) -> Unit,
    onClose: () -> Unit,
    topInset: androidx.compose.ui.unit.Dp = 0.dp,
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    nowPlayingBar: @Composable () -> Unit = {},
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    val res = context.resources

    var selected by remember { mutableStateOf<MapDrop?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var captionFor by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var pickerOpen by remember { mutableStateOf(false) }
    var pendingTrack by remember { mutableStateOf<TrackItem?>(null) }
    var reportDrop by remember { mutableStateOf<MapDrop?>(null) }
    var confirmDeleteDrop by remember { mutableStateOf<MapDrop?>(null) }
    var mapQuery by remember { mutableStateOf("") }
    var recentCache by remember { mutableStateOf<List<MapDrop>>(emptyList()) }
    var searchHits by remember { mutableStateOf<List<MapDrop>>(emptyList()) }
    val ms = remember { MapHolder() }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(4.5)
            controller.setCenter(GeoPoint(48.0, 15.0))
            runCatching {
                val matrix = android.graphics.ColorMatrix(floatArrayOf(
                    -0.75f, 0f, 0f, 0f, 210f,
                    0f, -0.75f, 0f, 0f, 210f,
                    0f, 0f, -0.75f, 0f, 210f,
                    0f, 0f, 0f, 1f, 0f,
                ))
                overlayManager.tilesOverlay.setColorFilter(android.graphics.ColorMatrixColorFilter(matrix))
            }
        }
    }
    DisposableEffect(Unit) {
        mapView.onResume()
        onDispose { mapView.onPause() }
    }

    // Рендер маркеров с кластеризацией. Читает ms.drops и ms.userLocation.
    ms.render = render@{
        runCatching {
            if (mapView.repository == null) return@render
            val proj: Projection = mapView.projection ?: return@render
            val clusters = clusterDrops(ms.drops, proj, context.px(64f))
            mapView.overlays.clear()

            // Синяя точка — маркер местоположения самого пользователя
            val uLoc = ms.userLocation
            if (uLoc != null) {
                val userMarker = Marker(mapView).apply {
                    position = uLoc
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    infoWindow = null
                    icon = BitmapDrawable(res, makeUserLocationBitmap(context))
                    setOnMarkerClickListener { _, _ -> true }
                }
                mapView.overlays.add(userMarker)
            }

            for (cl in clusters) {
                if (cl.items.size == 1) {
                    val d = cl.items[0]
                    val m = Marker(mapView)
                    m.position = GeoPoint(d.lat, d.lng)
                    m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    m.infoWindow = null
                    m.icon = BitmapDrawable(res, makePinBitmap(context, ms.artCache[d.thumbnailUrl], accent))
                    m.setOnMarkerClickListener { _, _ -> selected = d; true }
                    mapView.overlays.add(m)
                    val url = d.thumbnailUrl
                    if (!url.isNullOrBlank() && ms.artCache[url] == null) {
                        scope.launch {
                            val bmp = loadArtBitmap(context, url)
                            if (bmp != null) {
                                ms.artCache[url] = bmp
                                m.icon = BitmapDrawable(res, makePinBitmap(context, bmp, accent))
                                mapView.invalidate()
                            }
                        }
                    }
                } else {
                    val center = cl.center()
                    val m = Marker(mapView)
                    m.position = center
                    m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    m.infoWindow = null
                    m.icon = BitmapDrawable(res, makeClusterBitmap(context, cl.items.size, accent))
                    m.setOnMarkerClickListener { _, _ ->
                        mapView.controller.animateTo(center)
                        mapView.controller.setZoom(mapView.zoomLevelDouble + 2.2)
                        true
                    }
                    mapView.overlays.add(m)
                }
            }
            mapView.invalidate()
        }
    }

    val allDiscoveredDrops = remember { java.util.concurrent.ConcurrentHashMap<String, MapDrop>() }

    fun reload() {
        scope.launch {
            val bb = mapView.boundingBox ?: return@launch
            val list = runCatching {
                DropsRepository.listInArea(bb.latSouth, bb.latNorth, bb.lonWest, bb.lonEast)
            }.getOrDefault(emptyList())
            list.forEach { allDiscoveredDrops[it.id] = it }
            val all = allDiscoveredDrops.values.toList()
            if (all.isNotEmpty() || ms.drops.isEmpty()) {
                ms.drops = all
                status = if (all.isEmpty()) com.melo.music.MeloApp.str(com.melo.music.R.string.map_empty_status) else com.melo.music.MeloApp.str(com.melo.music.R.string.map_count_status, all.size)
                ms.render()
            }
        }
    }

    // Первичная загрузка + сверхбыстрый дебаунс при движении карты (80мс вместо 600мс).
    DisposableEffect(Unit) {
        var reloadJob: Job? = null
        var renderJob: Job? = null
        mapView.post {
            val known = DropsRepository.knownDrops.values.toList()
            known.forEach { allDiscoveredDrops[it.id] = it }
            if (known.isNotEmpty() && ms.drops.isEmpty()) {
                ms.drops = known
                status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_count_status, known.size)
                ms.render()
            }
            reload()
        }
        val listener = object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean {
                reloadJob?.cancel(); reloadJob = scope.launch { delay(80); reload() }
                return false
            }
            override fun onZoom(event: ZoomEvent?): Boolean {
                renderJob?.cancel(); renderJob = scope.launch { delay(50); ms.render() }
                reloadJob?.cancel(); reloadJob = scope.launch { delay(80); reload() }
                return false
            }
        }
        mapView.addMapListener(listener)
        onDispose { mapView.removeMapListener(listener); reloadJob?.cancel(); renderJob?.cancel() }
    }

    // Глобальный поиск песен по карте (по свежим пинам, фильтр на клиенте).
    LaunchedEffect(mapQuery) {
        val q = mapQuery.trim()
        if (q.length < 2) { searchHits = emptyList(); return@LaunchedEffect }
        if (recentCache.isEmpty()) {
            recentCache = runCatching { DropsRepository.recent() }.getOrDefault(emptyList())
        }
        val lq = q.lowercase()
        searchHits = recentCache.filter {
            it.title.lowercase().contains(lq) || (it.artist?.lowercase()?.contains(lq) == true)
        }.take(20)
    }

    fun flyTo(d: MapDrop) {
        mapView.controller.animateTo(GeoPoint(d.lat, d.lng))
        mapView.controller.setZoom(13.0)
        selected = d
        mapQuery = ""
        searchHits = emptyList()
    }

    fun updateUserLocation(centerMap: Boolean = false) {
        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!ok) return
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    val geo = GeoPoint(loc.latitude, loc.longitude)
                    ms.userLocation = geo
                    ms.render()
                    if (centerMap) {
                        mapView.controller.animateTo(geo)
                        mapView.controller.setZoom(14.0)
                    }
                }
            }
    }

    LaunchedEffect(Unit) {
        updateUserLocation(centerMap = true)
    }

    fun fetchLocationThenCaption(track: TrackItem) {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_locating)
        fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
            .addOnSuccessListener { loc ->
                if (loc == null) { status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_loc_failed); return@addOnSuccessListener }
                status = null
                val geo = GeoPoint(loc.latitude, loc.longitude)
                ms.userLocation = geo
                ms.render()
                pendingTrack = track
                captionFor = loc.latitude to loc.longitude
            }
            .addOnFailureListener { status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_loc_unavailable) }
    }

    var trackToDrop by remember { mutableStateOf<TrackItem?>(null) }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val t = trackToDrop
        if (granted && t != null) fetchLocationThenCaption(t) else status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_loc_permission)
    }
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val spokenText = result.data
                ?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                mapQuery = spokenText
            }
        }
    }

    fun startDrop(track: TrackItem) {
        pickerOpen = false
        trackToDrop = track
        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (ok) fetchLocationThenCaption(track) else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topInset, bottom = bottomInset)
                .padding(horizontal = 16.dp),
        ) {
            // 1. Верхний ряд: Кнопка назад (56dp tonal) + Строка поиска (56dp pill)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Tonal button (56dp wide/tall)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClose),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.cd_prev),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                // Search bar (56dp tall, pill, surfaceContainerHigh)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (mapQuery.isEmpty()) {
                                Text(
                                    androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_search_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.foundation.text.BasicTextField(
                                value = mapQuery,
                                onValueChange = { mapQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (mapQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { mapQuery = "" },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.cd_clear),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, com.melo.music.MeloApp.str(com.melo.music.R.string.map_voice_prompt))
                                }
                                runCatching { speechLauncher.launch(intent) }
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Mic,
                                contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.cd_voice_search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            // Выпадающий список результатов поиска по карте
            if (searchHits.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .heightIn(max = 240.dp),
                ) {
                    LazyColumn(modifier = Modifier.padding(6.dp)) {
                        items(searchHits, key = { it.id }) { d ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { flyTo(d) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(
                                    model = d.thumbnailUrl,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        d.title,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    d.artist?.let {
                                        Text(
                                            it,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                Icon(
                                    Icons.Rounded.Place,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 2. Центр: Карта в карточке со скруглением 20dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                // OSM MapView
                AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

                // Внизу справа внутри карты: крупная круглая кнопка с near_me (геолокация)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .size(76.dp)
                        .clip(CircleShape)
                        .clickable {
                            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                                PackageManager.PERMISSION_GRANTED ||
                                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                                PackageManager.PERMISSION_GRANTED
                            if (ok) {
                                updateUserLocation(centerMap = true)
                            } else {
                                permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.NearMe,
                            contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.cd_my_location),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }

                // Карточка выбранного пина
                var lastSel by remember { mutableStateOf<MapDrop?>(null) }
                LaunchedEffect(selected) { if (selected != null) lastSel = selected }
                androidx.compose.animation.AnimatedVisibility(
                    visible = selected != null,
                    enter = slideInVertically(tween(260)) { it } + fadeIn(),
                    exit = slideOutVertically(tween(220)) { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                ) {
                    val d = lastSel
                    if (d != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                            shadowElevation = 10.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(
                                        model = d.thumbnailUrl,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            d.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                        d.artist?.let {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                it,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .clickable { selected = null },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.action_close),
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                                if (d.caption.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            "«${d.caption}»",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { onPlay(d.toTrackItem()) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = CircleShape,
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_listen_track), fontWeight = FontWeight.Bold)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(onClick = { reportDrop = d }) {
                                        Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.width(6.dp))
                                        Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_report), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (MapModeration.isMyDrop(d.id, d.ownerId)) {
                                        TextButton(
                                            onClick = { confirmDeleteDrop = d },
                                            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error,
                                            ),
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                            Spacer(Modifier.width(6.dp))
                                            Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_delete_own), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Мини-плеер (если что-то играет)
            nowPlayingBar()

            Spacer(Modifier.height(12.dp))

            // 3. Кнопка «+ Оставить Трек» (56dp tall, pill, primary container)
            DropButton(
                onClick = { pickerOpen = true },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(8.dp))
        }

        // Выбор трека для пина — затемнение + лист, выезжающий снизу.
        AnimatedVisibility(visible = pickerOpen, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable { pickerOpen = false })
        }
        AnimatedVisibility(
            visible = pickerOpen,
            enter = slideInVertically(tween(300)) { it } + fadeIn(),
            exit = slideOutVertically(tween(240)) { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            TrackPickerSheet(
                onSearch = onSearch,
                onPick = { startDrop(it) },
            )
        }
        if (pickerOpen) BackHandler { pickerOpen = false }

        // Диалог описания при создании пина.
        captionFor?.let { (lat, lng) ->
            val track = pendingTrack
            var caption by remember { mutableStateOf("") }
            Dialog(onDismissRequest = { captionFor = null }) {
                Surface(shape = RoundedCornerShape(24.dp), color = GLASS) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_drop_here_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            track?.let { "${it.uploader?.let { u -> "$u — " } ?: ""}${it.title}" } ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            value = caption,
                            onValueChange = { if (it.length <= 200) caption = it },
                            label = { Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_caption_label)) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_copyright_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.5f),
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { captionFor = null }) { Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.action_cancel)) }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = {
                                val t = track ?: return@Button
                                captionFor = null
                                status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_publishing)
                                scope.launch {
                                    runCatching { DropsRepository.create(lat, lng, t, caption.trim()) }
                                        .onSuccess { status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_published); reload() }
                                        .onFailure { status = com.melo.music.MeloApp.str(com.melo.music.R.string.err_generic, it.message ?: "") }
                                }
                            }) { Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_drop_btn)) }
                        }
                    }
                }
            }
        }

        // Жалоба на пин.
        reportDrop?.let { d ->
            Dialog(onDismissRequest = { reportDrop = null }) {
                Surface(shape = RoundedCornerShape(24.dp), color = GLASS) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_report), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(Modifier.height(6.dp))
                        Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_report_question), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f))
                        Spacer(Modifier.height(12.dp))
                        listOf(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_report_copyright),
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_report_spam),
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_report_offensive),
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_report_other),
                        ).forEach { reason ->
                            Text(
                                reason,
                                color = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        reportDrop = null
                                        selected = null
                                        status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_reporting)
                                        scope.launch {
                                            DropsRepository.report(d, reason)
                                                .onSuccess { status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_reported); reload() }
                                                .onFailure { status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_report_failed) }
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }

        // Подтверждение удаления своего пина.
        confirmDeleteDrop?.let { d ->
            Dialog(onDismissRequest = { confirmDeleteDrop = null }) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    shadowElevation = 10.dp,
                ) {
                    Column(modifier = Modifier.padding(22.dp)) {
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_delete_confirm_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_delete_confirm_body, d.title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { confirmDeleteDrop = null }) {
                                Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.action_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    confirmDeleteDrop = null
                                    selected = null
                                    status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_deleting)
                                    scope.launch {
                                        MapModeration.unmarkMyDrop(d.id)
                                        MapModeration.hide(d.id)
                                        allDiscoveredDrops.remove(d.id)
                                        ms.drops = allDiscoveredDrops.values.toList()
                                        ms.render()
                                        runCatching { DropsRepository.delete(d.id) }
                                        status = com.melo.music.MeloApp.str(com.melo.music.R.string.map_deleted)
                                        reload()
                                    }
                                },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                ),
                            ) {
                                Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.action_delete))
                            }
                        }
                    }
                }
            }
        }
    }
}


/** Кнопка «+ Оставить Трек» — pill-кнопка (Material 3 Expressive). */
@Composable
private fun DropButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = CircleShape,
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        elevation = androidx.compose.material3.ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
    ) {
        Icon(
            Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onPrimary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_drop_track_fab),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** Нижний лист выбора трека: избранное / плейлисты / поиск (Material 3 Expressive). */
@Composable
private fun TrackPickerSheet(
    onSearch: (String) -> Flow<List<TrackItem>>,
    onPick: (TrackItem) -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    var openPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    val favorites = remember { FavoritesManager.getAll() }
    val playlists = remember { PlaylistManager.getAll() }

    LaunchedEffect(query) {
        if (query.isBlank()) { results = emptyList(); searching = false; return@LaunchedEffect }
        searching = true
        delay(350)
        onSearch(query).collectLatest { results = it; searching = false }
    }

    Surface(
        color = MAP_BG,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.9f),
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(44.dp).height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.25f)),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_picker_title),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                fontWeight = FontWeight.Black,
                color = Color.White,
            )
            Spacer(Modifier.height(14.dp))

            // Сегменты-вкладки (Expressive Pills)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                PickerTab(androidx.compose.ui.res.stringResource(com.melo.music.R.string.nav_favorites), Icons.Rounded.Favorite, tab == 0, Modifier.weight(1f)) { tab = 0; openPlaylist = null }
                PickerTab(androidx.compose.ui.res.stringResource(com.melo.music.R.string.playlists_title), Icons.Rounded.QueueMusic, tab == 1, Modifier.weight(1f)) { tab = 1 }
                PickerTab(androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_tab_search), Icons.Rounded.Search, tab == 2, Modifier.weight(1f)) { tab = 2 }
            }
            Spacer(Modifier.height(16.dp))

            when (tab) {
                0 -> TrackList(favorites, onPick)
                1 -> {
                    val pl = openPlaylist
                    if (pl == null) {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(playlists, key = { it.id }) { p ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.White.copy(alpha = 0.04f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { openPlaylist = p },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AsyncImage(
                                            model = p.coverUrl,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.White.copy(alpha = 0.06f)),
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(p.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                            Spacer(Modifier.height(2.dp))
                                            Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.tracks_count, p.tracks.size), color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { openPlaylist = null }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = androidx.compose.ui.res.stringResource(com.melo.music.R.string.cd_prev), tint = Color.White)
                                }
                                Text(pl.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            TrackList(pl.tracks, onPick)
                        }
                    }
                }
                else -> {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_search_track_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    if (searching) {
                        Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            LoadingIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                    TrackList(results, onPick)
                }
            }
        }
    }
}

@Composable
private fun PickerTab(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        color = if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.06f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.08f)),
        modifier = modifier.height(44.dp).clickable(onClick = onClick),
    ) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = if (active) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.8f))
            Spacer(Modifier.width(6.dp))
            Text(label, color = if (active) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TrackList(tracks: List<TrackItem>, onPick: (TrackItem) -> Unit) {
    if (tracks.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(androidx.compose.ui.res.stringResource(com.melo.music.R.string.map_empty_list), color = Color.White.copy(alpha = 0.4f))
        }
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 6.dp)) {
        items(tracks, key = { it.url + "@" + it.speed }) { t ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.04f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onPick(t) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = t.thumbnailUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.06f)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, color = Color.White, maxLines = 1, fontWeight = FontWeight.SemiBold)
                        t.uploader?.let { Text(it, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                    }
                    Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

// ---------- Кластеризация ----------

private class Cluster {
    val items = ArrayList<MapDrop>()
    fun center(): GeoPoint = GeoPoint(items.sumOf { it.lat } / items.size, items.sumOf { it.lng } / items.size)
}

private fun clusterDrops(list: List<MapDrop>, proj: Projection, radiusPx: Float): List<Cluster> {
    if (list.isEmpty()) return emptyList()
    val pts = list.map { proj.toPixels(GeoPoint(it.lat, it.lng), null) ?: Point(0, 0) }
    val used = BooleanArray(list.size)
    val out = ArrayList<Cluster>()
    val r2 = radiusPx * radiusPx
    for (i in list.indices) {
        if (used[i]) continue
        used[i] = true
        val cl = Cluster().apply { items.add(list[i]) }
        for (j in i + 1 until list.size) {
            if (used[j]) continue
            val dx = (pts[j].x - pts[i].x).toFloat()
            val dy = (pts[j].y - pts[i].y).toFloat()
            if (dx * dx + dy * dy <= r2) { used[j] = true; cl.items.add(list[j]) }
        }
        out.add(cl)
    }
    return out
}

// ---------- Отрисовка маркеров ----------

private fun Context.px(dp: Float): Float = dp * resources.displayMetrics.density

private suspend fun loadArtBitmap(context: Context, url: String): Bitmap? = runCatching {
    val req = ImageRequest.Builder(context).data(url).allowHardware(false).size(140).build()
    val r = context.imageLoader.execute(req)
    (r as? SuccessResult)?.drawable?.let { (it as? BitmapDrawable)?.bitmap }
}.getOrNull()

/** Синяя точка текущего местоположения пользователя (стиль GPS). */
private fun makeUserLocationBitmap(context: Context): Bitmap {
    val size = context.px(28f).toInt().coerceAtLeast(24)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val cx = size / 2f
    val r = size / 2f

    // Полупрозрачный ореол
    val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AColor.argb(0x44, 0x1E, 0x88, 0xE5) }
    c.drawCircle(cx, cx, r, halo)

    // Белая окантовка
    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AColor.WHITE }
    c.drawCircle(cx, cx, r * 0.72f, border)

    // Синий центральный круг
    val blue = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AColor.rgb(0x1E, 0x88, 0xE5) }
    c.drawCircle(cx, cx, r * 0.52f, blue)

    return bmp
}

/** Круглый пин с обложкой (или акцентной заливкой и нотой) и белым хвостиком снизу. */
private fun makePinBitmap(context: Context, art: Bitmap?, accent: Int): Bitmap {
    val diam = context.px(46f)
    val ring = context.px(3f)
    val tail = context.px(11f)
    val w = diam.toInt()
    val h = (diam + tail).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val cx = w / 2f
    val cy = diam / 2f
    val r = diam / 2f
    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AColor.WHITE }

    // Хвостик-капля.
    val path = Path().apply {
        moveTo(cx - r * 0.46f, cy + r * 0.62f)
        lineTo(cx, h.toFloat())
        lineTo(cx + r * 0.46f, cy + r * 0.62f)
        close()
    }
    c.drawPath(path, white)
    c.drawCircle(cx, cy, r, white)

    val ir = r - ring
    if (art != null) {
        val cropped = scaleCrop(art, (ir * 2).toInt())
        val shader = BitmapShader(cropped, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        shader.setLocalMatrix(Matrix().apply { setTranslate(cx - ir, cy - ir) })
        c.drawCircle(cx, cy, ir, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
    } else {
        c.drawCircle(cx, cy, ir, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AColor.WHITE; textAlign = Paint.Align.CENTER
            textSize = ir * 1.15f; typeface = Typeface.DEFAULT_BOLD
        }
        val fm = tp.fontMetrics
        c.drawText("♪", cx, cy - (fm.ascent + fm.descent) / 2, tp)
    }
    return bmp
}

/** Кружок кластера с числом; растёт с количеством. */
private fun makeClusterBitmap(context: Context, count: Int, accent: Int): Bitmap {
    val base = context.px(40f)
    val grow = context.px((ln(count.toDouble()) * 6.5f).toFloat())
    val diam = (base + grow).coerceAtMost(context.px(80f))
    val halo = context.px(7f)
    val total = (diam + halo * 2).toInt()
    val bmp = Bitmap.createBitmap(total, total, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val cx = total / 2f
    val r = diam / 2f

    // Внешнее свечение.
    c.drawCircle(cx, cx, r + halo * 0.7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 0x4D) })
    // Градиентная заливка.
    val grad = LinearGradient(cx - r, cx - r, cx + r, cx + r, lighten(accent, 0.35f), accent, Shader.TileMode.CLAMP)
    c.drawCircle(cx, cx, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = grad })
    // Тонкая белая обводка.
    c.drawCircle(cx, cx, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = context.px(2f); color = withAlpha(AColor.WHITE, 0x66)
    })

    val label = if (count >= 1000) "${count / 1000}k+" else count.toString()
    val factor = when {
        label.length >= 4 -> 0.58f
        label.length == 3 -> 0.74f
        else -> 0.92f
    }
    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.WHITE; textAlign = Paint.Align.CENTER
        textSize = r * factor; typeface = Typeface.DEFAULT_BOLD
    }
    val fm = tp.fontMetrics
    c.drawText(label, cx, cx - (fm.ascent + fm.descent) / 2, tp)
    return bmp
}

private fun scaleCrop(src: Bitmap, size: Int): Bitmap {
    if (size <= 0) return src
    val scale = max(size.toFloat() / src.width, size.toFloat() / src.height)
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val cv = Canvas(out)
    val m = Matrix().apply {
        setScale(scale, scale)
        postTranslate((size - src.width * scale) / 2f, (size - src.height * scale) / 2f)
    }
    cv.drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    return out
}

private fun lighten(c: Int, f: Float): Int = AColor.rgb(
    (AColor.red(c) + (255 - AColor.red(c)) * f).toInt(),
    (AColor.green(c) + (255 - AColor.green(c)) * f).toInt(),
    (AColor.blue(c) + (255 - AColor.blue(c)) * f).toInt(),
)

private fun withAlpha(c: Int, a: Int): Int = AColor.argb(a, AColor.red(c), AColor.green(c), AColor.blue(c))
