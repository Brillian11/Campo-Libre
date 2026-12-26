package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SolarPower
import androidx.compose.material.icons.rounded.WaterDrop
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BookDocumentProcessor
import com.example.data.db.KnowledgeDocEntity
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private object LibraryThumbCache {
    private val memory = LruCache<String, ImageBitmap>(64)
    private val missing = hashSetOf<String>()
    private val pdfMutex = Mutex()

    fun getMemory(key: String): ImageBitmap? = memory.get(key)
    fun putMemory(key: String, bitmap: ImageBitmap) {
        memory.put(key, bitmap)
    }
    fun clearMemory() {
        memory.evictAll()
    }
    fun isMissing(key: String): Boolean = synchronized(missing) { missing.contains(key) }
    fun markMissing(key: String) {
        synchronized(missing) {
            if (missing.size > 256) missing.clear()
            missing.add(key)
        }
    }

    fun diskFile(context: Context, key: String): File {
        val dir = File(context.cacheDir, "library_thumbs").apply {
            if (!exists()) mkdirs()
        }
        val safeName = key.replace(Regex("[^A-Za-z0-9._-]"), "_").take(64)
        return File(dir, "$safeName.jpg")
    }

    suspend fun loadOrGenerateCover(context: Context, doc: KnowledgeDocEntity): ImageBitmap? =
        withContext(Dispatchers.IO) {
            val path = doc.fileUri ?: return@withContext null
            val sourceFile = File(path)
            if (!sourceFile.exists()) return@withContext null

            val key = docThumbCacheKey(doc)
            val cachedFile = diskFile(context, key)
            if (cachedFile.exists() && cachedFile.length() > 0L) {
                decodeThumbFile(cachedFile)?.let { return@withContext it }
            }

            val generatedBitmap: Bitmap = when (doc.sourceKind) {
                "USER_PDF" -> pdfMutex.withLock {
                    BookDocumentProcessor.renderPdfCoverBitmap(sourceFile, targetWidthPx = 240)
                }
                "USER_EPUB" -> {
                    val bytes = BookDocumentProcessor.extractEpubCoverBytes(sourceFile)
                    bytes?.let { decodeSampledBytes(it, maxDimPx = 280) }
                }
                else -> null
            } ?: return@withContext null

            runCatching {
                FileOutputStream(cachedFile).use { out ->
                    generatedBitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    out.flush()
                }
            }
            generatedBitmap.asImageBitmap()
        }

    private fun decodeThumbFile(file: File): ImageBitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
    }.getOrNull()

    private fun decodeSampledBytes(bytes: ByteArray, maxDimPx: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while ((bounds.outWidth / sample) > maxDimPx * 2 || (bounds.outHeight / sample) > maxDimPx * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }.getOrNull()
}

private fun docThumbCacheKey(doc: KnowledgeDocEntity): String {
    val hash = doc.sha256?.take(16)?.takeIf { it.isNotBlank() } ?: "doc_${doc.id}"
    return "${doc.sourceKind.lowercase()}_$hash"
}

/**
 * Displays a portrait book-cover thumbnail for any item in the Offline Library:
 * - Real rendered Page 1 for local PDF documents (disk + memory cached)
 * - Real extracted cover artwork for local EPUB ebooks (disk + memory cached)
 * - Stylized topic-matched field-guide / article cover with spine highlight & format tag
 */
@Composable
fun LibraryDocThumbnail(
    doc: KnowledgeDocEntity,
    width: Dp = 56.dp,
    height: Dp = 76.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isBook = doc.sourceKind == "USER_PDF" || doc.sourceKind == "USER_EPUB"
    val cacheKey = remember(doc.id, doc.sha256, doc.sourceKind) { docThumbCacheKey(doc) }

    var coverBitmap by remember(cacheKey) {
        mutableStateOf(if (isBook) LibraryThumbCache.getMemory(cacheKey) else null)
    }

    LaunchedEffect(cacheKey, doc.fileUri) {
        if (!isBook || coverBitmap != null || LibraryThumbCache.isMissing(cacheKey)) return@LaunchedEffect
        val loaded = LibraryThumbCache.loadOrGenerateCover(context, doc)
        if (loaded != null) {
            LibraryThumbCache.putMemory(cacheKey, loaded)
            coverBitmap = loaded
        } else {
            LibraryThumbCache.markMissing(cacheKey)
        }
    }

    val shape = RoundedCornerShape(10.dp)
    val style = rememberLibraryCoverStyle(doc)

    Surface(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(shape),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.85.dp, style.borderColor),
        shape = shape
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                coverBitmap != null -> {
                    Image(
                        bitmap = coverBitmap!!,
                        contentDescription = "${doc.title} cover thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle left spine shading for book depth
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Black.copy(alpha = 0.24f), Color.Transparent)
                                )
                            )
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(style.gradientColors))
                    ) {
                        // Book spine stripe
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .fillMaxHeight()
                                .background(style.accent.copy(alpha = 0.45f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = style.icon,
                                contentDescription = "${doc.title} cover",
                                tint = style.accent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class LibraryCoverStyle(
    val icon: ImageVector,
    val accent: Color,
    val borderColor: Color,
    val gradientColors: List<Color>
)

@Composable
private fun rememberLibraryCoverStyle(doc: KnowledgeDocEntity): LibraryCoverStyle {
    val lowerTitle = doc.title.lowercase()
    return when {
        doc.sourceKind == "USER_PDF" -> LibraryCoverStyle(
            icon = Icons.Rounded.PictureAsPdf,
            accent = MaterialTheme.colorScheme.error,
            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
            gradientColors = listOf(
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
        doc.sourceKind == "USER_EPUB" -> LibraryCoverStyle(
            icon = Icons.Rounded.MenuBook,
            accent = NomadTheme.colors.ok,
            borderColor = NomadTheme.colors.ok.copy(alpha = 0.4f),
            gradientColors = listOf(
                NomadTheme.colors.okContainer.copy(alpha = 0.9f),
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
        doc.category.equals("Wikipedia", ignoreCase = true) -> LibraryCoverStyle(
            icon = Icons.Rounded.Public,
            accent = MaterialTheme.colorScheme.primary,
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            gradientColors = listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
        com.example.data.FieldGuideLanguages.findGuideKeyByTitle(doc.title) == "ai_model_guide" ||
            lowerTitle.contains("ai model") || lowerTitle.contains("benchmark") -> LibraryCoverStyle(
            icon = Icons.Rounded.Memory,
            accent = NomadTheme.colors.info,
            borderColor = NomadTheme.colors.info.copy(alpha = 0.45f),
            gradientColors = listOf(
                NomadTheme.colors.infoContainer.copy(alpha = 0.85f),
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
        lowerTitle.contains("water") || lowerTitle.contains("hydration") || lowerTitle.contains("wild food") -> LibraryCoverStyle(
            icon = Icons.Rounded.WaterDrop,
            accent = NomadTheme.colors.info,
            borderColor = NomadTheme.colors.info.copy(alpha = 0.4f),
            gradientColors = listOf(
                NomadTheme.colors.info.copy(alpha = 0.24f),
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
        lowerTitle.contains("first aid") || lowerTitle.contains("cpr") || lowerTitle.contains("bleeding") ||
            lowerTitle.contains("triage") || lowerTitle.contains("hypothermia") || lowerTitle.contains("medical") -> LibraryCoverStyle(
            icon = Icons.Rounded.MedicalServices,
            accent = MaterialTheme.colorScheme.error,
            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
            gradientColors = listOf(
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
        lowerTitle.contains("shelter") || lowerTitle.contains("fire") -> LibraryCoverStyle(
            icon = Icons.Rounded.LocalFireDepartment,
            accent = MaterialTheme.colorScheme.primary,
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
            gradientColors = listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
        lowerTitle.contains("knot") || lowerTitle.contains("rope") || lowerTitle.contains("rescue") -> LibraryCoverStyle(
            icon = Icons.Rounded.Link,
            accent = NomadTheme.colors.warn,
            borderColor = NomadTheme.colors.warn.copy(alpha = 0.4f),
            gradientColors = listOf(
                NomadTheme.colors.warnContainer.copy(alpha = 0.75f),
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
        lowerTitle.contains("solar") || lowerTitle.contains("radio") || lowerTitle.contains("sos") -> LibraryCoverStyle(
            icon = Icons.Rounded.SolarPower,
            accent = NomadTheme.colors.info,
            borderColor = NomadTheme.colors.info.copy(alpha = 0.4f),
            gradientColors = listOf(
                NomadTheme.colors.infoContainer.copy(alpha = 0.75f),
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
        lowerTitle.contains("navigation") || lowerTitle.contains("bearing") || lowerTitle.contains("compass") ||
            lowerTitle.contains("map reading") || lowerTitle.contains("weather") -> LibraryCoverStyle(
            icon = Icons.Rounded.Explore,
            accent = NomadTheme.colors.ok,
            borderColor = NomadTheme.colors.ok.copy(alpha = 0.4f),
            gradientColors = listOf(
                NomadTheme.colors.okContainer.copy(alpha = 0.85f),
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
        else -> LibraryCoverStyle(
            icon = Icons.Outlined.Description,
            accent = MaterialTheme.colorScheme.primary,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            gradientColors = listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
    }
}

fun clearLibraryThumbnailMemoryCache() {
    LibraryThumbCache.clearMemory()
}
