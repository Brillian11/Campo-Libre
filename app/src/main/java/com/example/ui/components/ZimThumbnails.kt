package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.ZimArchiveReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private object ZimThumbnailMemoryCache {
    private val cache = LruCache<String, ImageBitmap>(96)
    private val missing = hashSetOf<String>()

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun isKnownMissing(key: String): Boolean = synchronized(missing) { missing.contains(key) }
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
    fun markMissing(key: String) {
        synchronized(missing) {
            if (missing.size > 512) missing.clear()
            missing.add(key)
        }
    }
}

private fun decodeSampledBitmap(bytes: ByteArray, maxDimPx: Int = 192): ImageBitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) return null
        var sample = 1
        while ((srcW / sample) > maxDimPx * 2 || (srcH / sample) > maxDimPx * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
    }.getOrNull()
}

/**
 * Displays a ZIM package cover thumbnail from:
 * 1) embedded OpenZIM illustration bytes when local file exists (works 100% offline),
 * 2) remote Kiwix OPDS thumbnail URL via Coil when online,
 * 3) a clean Material 3 book/archive placeholder icon.
 */
@Composable
fun ZimPackageThumbnail(
    title: String,
    zimFilePath: String? = null,
    remoteUrl: String? = null,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val localKey = zimFilePath?.takeIf { it.isNotBlank() }?.let { "pkg:$it" }
    var localBitmap by remember(localKey) {
        mutableStateOf(localKey?.let { ZimThumbnailMemoryCache.get(it) })
    }

    LaunchedEffect(localKey) {
        if (localKey == null || localBitmap != null || ZimThumbnailMemoryCache.isKnownMissing(localKey)) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val file = File(zimFilePath ?: return@withContext null)
            if (!file.exists()) return@withContext null
            val reader = ZimArchiveReader.open(file).getOrNull() ?: return@withContext null
            reader.use { zim ->
                val bytes = zim.getPackageIllustration() ?: return@use null
                decodeSampledBitmap(bytes, maxDimPx = 192)
            }
        }
        if (loaded != null) {
            ZimThumbnailMemoryCache.put(localKey, loaded)
            localBitmap = loaded
        } else {
            ZimThumbnailMemoryCache.markMissing(localKey)
        }
    }

    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = modifier
            .size(size)
            .clip(shape),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = shape
    ) {
        when {
            localBitmap != null -> {
                Image(
                    bitmap = localBitmap!!,
                    contentDescription = "$title thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            !remoteUrl.isNullOrBlank() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(size * 0.48f)
                    )
                    AsyncImage(
                        model = remoteUrl,
                        contentDescription = "$title thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = "$title icon",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(size * 0.5f)
                    )
                }
            }
        }
    }
}

/**
 * Displays an offline thumbnail extracted directly from an article inside an open ZIM archive,
 * falling back cleanly to a subtle letter badge / article icon when the article has no image.
 */
@Composable
fun ZimArticleThumbnail(
    reader: ZimArchiveReader?,
    zimFilePath: String,
    entryIndex: Int,
    namespace: Char,
    url: String,
    title: String,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val cacheKey = "art:$zimFilePath:$namespace:$url"
    var bitmap by remember(cacheKey) {
        mutableStateOf(ZimThumbnailMemoryCache.get(cacheKey))
    }

    LaunchedEffect(cacheKey, reader) {
        if (reader == null || bitmap != null || ZimThumbnailMemoryCache.isKnownMissing(cacheKey)) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val bytes = if (entryIndex >= 0) {
                reader.getArticleThumbnail(entryIndex)
            } else {
                reader.getArticleThumbnailByPath(namespace, url)
            } ?: return@withContext null
            decodeSampledBitmap(bytes, maxDimPx = 180)
        }
        if (loaded != null) {
            ZimThumbnailMemoryCache.put(cacheKey, loaded)
            bitmap = loaded
        } else {
            ZimThumbnailMemoryCache.markMissing(cacheKey)
        }
    }

    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = modifier
            .size(size)
            .clip(shape),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = shape
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = "$title thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val initial = title.trim().firstOrNull()?.uppercaseChar()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)),
                contentAlignment = Alignment.Center
            ) {
                if (initial != null && initial.isLetterOrDigit()) {
                    Text(
                        text = initial.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Article,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(size * 0.45f)
                    )
                }
            }
        }
    }
}
