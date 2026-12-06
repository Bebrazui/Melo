package com.melo.desktop.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.melo.desktop.net.DesktopMeloNet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.jetbrains.skia.Image
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO
import java.awt.image.BufferedImage

val imageMemoryCache = ConcurrentHashMap<String, ImageBitmap>()

/**
 * Умная обрезка для YouTube/YouTube Music обложек на Desktop:
 * 1. 4:3 (480x360 hqdefault.jpg) -> срезает черные полосы сверху/снизу (12.5%) и берет центральный 1:1 квадрат
 * 2. 16:9 (1280x720, 640x360) -> вырезает центральный 1:1 квадрат без боковых плашек
 * 3. Любые другие неквадратные картинки -> центрированный квадрат 1:1
 */
private fun cropSquareThumbnail(rawBytes: ByteArray): ByteArray {
    return runCatching {
        val src = ImageIO.read(ByteArrayInputStream(rawBytes)) ?: return rawBytes
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return rawBytes

        val aspect = w.toFloat() / h.toFloat()

        val cropped: BufferedImage = when {
            // 1. YouTube hqdefault.jpg 4:3 (~1.33) с черными полосами сверху/снизу
            aspect in 1.30f..1.38f -> {
                val topBlack = (h * 0.125f).toInt()
                val activeH = h - topBlack * 2
                val cropSize = activeH
                val left = (w - cropSize) / 2
                if (cropSize > 0 && left >= 0 && topBlack >= 0 && left + cropSize <= w && topBlack + cropSize <= h) {
                    src.getSubimage(left, topBlack, cropSize, cropSize)
                } else src
            }
            // 2. YouTube 16:9 (~1.777)
            aspect in 1.70f..1.85f -> {
                val cropSize = h
                val left = (w - cropSize) / 2
                if (cropSize > 0 && left >= 0 && left + cropSize <= w) {
                    src.getSubimage(left, 0, cropSize, h)
                } else src
            }
            // 3. Другие соотношения (не 1:1)
            kotlin.math.abs(aspect - 1.0f) > 0.05f -> {
                val cropSize = kotlin.math.min(w, h)
                val left = (w - cropSize) / 2
                val top = (h - cropSize) / 2
                if (cropSize > 0 && left >= 0 && top >= 0 && left + cropSize <= w && top + cropSize <= h) {
                    src.getSubimage(left, top, cropSize, cropSize)
                } else src
            }
            else -> src
        }

        if (cropped === src) return rawBytes

        val baos = ByteArrayOutputStream()
        ImageIO.write(cropped, "png", baos)
        baos.toByteArray()
    }.getOrDefault(rawBytes)
}

/**
 * Хук для загрузки и кэширования обложки трека в ImageBitmap.
 */
@Composable
fun rememberCoverBitmap(url: String?): ImageBitmap? {
    var bitmap by remember(url) { mutableStateOf(url?.let { imageMemoryCache[it] }) }

    LaunchedEffect(url) {
        if (url.isNullOrBlank() || bitmap != null) return@LaunchedEffect

        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0")
                    .build()

                DesktopMeloNet.okHttpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val bytes = resp.body?.bytes()
                        if (bytes != null && bytes.isNotEmpty()) {
                            val squareBytes = cropSquareThumbnail(bytes)
                            val skiaImg = Image.makeFromEncoded(squareBytes)
                            val composeBitmap = skiaImg.toComposeImageBitmap()
                            imageMemoryCache[url] = composeBitmap
                            bitmap = composeBitmap
                        }
                    }
                }
            }
        }
    }
    return bitmap
}

/**
 * Асинхронная загрузка обложек треков через OkHttp + ByeDPI.
 */
@Composable
fun AsyncCoverImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: Shape = RoundedCornerShape(8.dp),
) {
    val bitmap = rememberCoverBitmap(url)

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val currentBitmap = bitmap
        if (currentBitmap != null) {
            Image(
                painter = BitmapPainter(currentBitmap),
                contentDescription = null,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxSize(0.5f),
            )
        }
    }
}
