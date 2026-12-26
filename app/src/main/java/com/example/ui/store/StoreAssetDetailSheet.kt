package com.example.ui.store

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.core.BookDocumentProcessor
import com.example.core.HardwareSnapshot
import com.example.core.HfGgufFile
import com.example.core.HfGgufModel
import com.example.core.KiwixCatalogEntry
import com.example.core.KolibriChannel
import com.example.core.LocalAppStrings
import com.example.core.ModelCapabilityAdvisor
import com.example.core.ModelCapabilityAssessment
import com.example.core.ModelRoleClassifier
import com.example.core.OpenResearchClient
import com.example.core.ResearchPaperItem
import com.example.core.ResearchSource
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.PackEntryEntity
import com.example.ui.components.LibraryDocThumbnail
import com.example.ui.components.LicenseBadge
import com.example.ui.components.StatusTag
import com.example.ui.components.ZimPackageThumbnail
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed interface StoreAssetDetail {
    data class ZimAsset(val entry: KiwixCatalogEntry) : StoreAssetDetail
    data class KolibriAsset(val channel: KolibriChannel) : StoreAssetDetail
    data class ModelAsset(val repo: HfGgufModel) : StoreAssetDetail
    data class ResearchAsset(val paper: ResearchPaperItem) : StoreAssetDetail
    data class PackAsset(val pack: PackEntryEntity) : StoreAssetDetail
}

/**
 * Matches a research paper/book against already-saved Library documents so the Store
 * can show Downloaded status with Open / Delete / Share actions.
 */
fun matchResearchDoc(paper: ResearchPaperItem, docs: List<KnowledgeDocEntity>): KnowledgeDocEntity? {
    val normTitle = paper.title.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
    if (normTitle.length < 4) return null
    val prefix = normTitle.take(48)
    return docs.firstOrNull { doc ->
        val docNorm = doc.title.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
        docNorm == normTitle || (prefix.length >= 16 && docNorm.startsWith(prefix)) ||
            (docNorm.length >= 16 && normTitle.startsWith(docNorm.take(48)))
    }
}

/**
 * Shares a downloaded local file via FileProvider. Copies to cache/shared_assets/ if the
 * file lives outside app-private FileProvider roots.
 */
fun shareStoreAssetFile(context: Context, filePath: String?, title: String, mimeType: String = "*/*") {
    val rawFile = filePath?.takeIf { it.isNotBlank() }?.let { File(it) }
    if (rawFile == null || !rawFile.exists() || !rawFile.isFile) {
        Toast.makeText(context, "File not available on device", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        val authority = "${context.packageName}.fileprovider"
        val shareUri = runCatching {
            FileProvider.getUriForFile(context, authority, rawFile)
        }.getOrElse {
            val dir = File(context.cacheDir, "shared_assets").apply { mkdirs() }
            val safeName = rawFile.name.replace(Regex("[^A-Za-z0-9._-]+"), "_").take(80).ifBlank { "asset" }
            val copy = File(dir, safeName)
            rawFile.inputStream().use { input -> copy.outputStream().use { output -> input.copyTo(output) } }
            FileProvider.getUriForFile(context, authority, copy)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share $title"))
    }.onFailure {
        Toast.makeText(context, "Could not share file: ${it.message}", Toast.LENGTH_SHORT).show()
    }
}

fun shareStoreAssetLink(context: Context, title: String, url: String?) {
    val shareText = buildString {
        append(title)
        if (!url.isNullOrBlank()) {
            append("\n")
            append(url)
        }
    }
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Share $title"))
    }
}

private fun mimeForExtension(ext: String): String = when (ext.lowercase()) {
    "pdf" -> "application/pdf"
    "epub" -> "application/epub+zip"
    "txt", "md" -> "text/plain"
    else -> "application/octet-stream"
}

private object StorePdfThumbCache {
    private val memory = LruCache<String, ImageBitmap>(48)
    private val failed = HashSet<String>()
    private val semaphore = Semaphore(2)

    fun getMemory(key: String): ImageBitmap? = memory.get(key)

    fun isFailed(key: String): Boolean = synchronized(failed) { failed.contains(key) }

    fun markFailed(key: String) {
        synchronized(failed) {
            if (failed.size > 256) failed.clear()
            failed.add(key)
        }
    }

    private fun diskFile(context: Context, key: String): File {
        val dir = File(context.cacheDir, "store_pdf_thumbs").apply { if (!exists()) mkdirs() }
        val safeName = key.replace(Regex("[^A-Za-z0-9._-]"), "_").take(64)
        return File(dir, "$safeName.jpg")
    }

    suspend fun loadOrRenderCover(context: Context, item: ResearchPaperItem): ImageBitmap? {
        val pdfUrl = item.pdfUrl?.takeIf { it.isNotBlank() } ?: return null
        val key = "pdf_${item.id}_${pdfUrl.hashCode()}"
        memory.get(key)?.let { return it }
        if (isFailed(key)) return null

        return withContext(Dispatchers.IO) {
            val cachedFile = diskFile(context, key)
            if (cachedFile.exists() && cachedFile.length() > 0L) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                    BitmapFactory.decodeFile(cachedFile.absolutePath, opts)?.asImageBitmap()
                }.getOrNull()?.let { bmp ->
                    memory.put(key, bmp)
                    return@withContext bmp
                }
            }

            semaphore.withPermit {
                memory.get(key)?.let { return@withPermit it }
                if (cachedFile.exists() && cachedFile.length() > 0L) {
                    runCatching {
                        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                        BitmapFactory.decodeFile(cachedFile.absolutePath, opts)?.asImageBitmap()
                    }.getOrNull()?.let { bmp ->
                        memory.put(key, bmp)
                        return@withPermit bmp
                    }
                }

                val tmpPdf = OpenResearchClient.downloadPdfPreviewToTempFile(
                    context = context,
                    url = pdfUrl,
                    doi = item.doi,
                    landingUrl = item.landingUrl,
                    maxBytes = 6L * 1024L * 1024L
                )
                if (tmpPdf == null) {
                    markFailed(key)
                    return@withPermit null
                }
                val bmp = try {
                    BookDocumentProcessor.renderPdfCoverBitmap(tmpPdf, targetWidthPx = 220)
                } finally {
                    runCatching { tmpPdf.delete() }
                }
                if (bmp == null) {
                    markFailed(key)
                    return@withPermit null
                }
                runCatching {
                    FileOutputStream(cachedFile).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
                        out.flush()
                    }
                }
                val imageBmp = bmp.asImageBitmap()
                memory.put(key, imageBmp)
                imageBmp
            }
        }
    }
}

/**
 * Portrait document/book cover thumbnail for PDFs, preprints, and open-access books.
 * Prefers the genuine Page-1 PDF cover from [savedDoc] when already saved offline,
 * remote book artwork ([ResearchPaperItem.thumbnailUrl]) via Coil, or an asynchronously
 * rendered Page-1 PDF cover cached in [StorePdfThumbCache] for unsaved open-access PDFs.
 */
@Composable
fun ResearchThumbnailPreview(
    item: ResearchPaperItem,
    savedDoc: KnowledgeDocEntity? = null,
    width: Dp = 56.dp,
    height: Dp = 74.dp,
    modifier: Modifier = Modifier
) {
    if (savedDoc != null && !savedDoc.fileUri.isNullOrBlank() &&
        (savedDoc.sourceKind == "USER_PDF" || savedDoc.sourceKind == "USER_EPUB")
    ) {
        LibraryDocThumbnail(
            doc = savedDoc,
            width = width,
            height = height,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    val thumbKey = remember(item.id, item.pdfUrl) { "pdf_${item.id}_${item.pdfUrl?.hashCode() ?: 0}" }
    var renderedPdfCover by remember(thumbKey) {
        mutableStateOf(
            if (item.thumbnailUrl.isNullOrBlank() && !item.pdfUrl.isNullOrBlank()) {
                StorePdfThumbCache.getMemory(thumbKey)
            } else null
        )
    }

    LaunchedEffect(thumbKey, item.thumbnailUrl, item.pdfUrl) {
        if (item.thumbnailUrl.isNullOrBlank() && !item.pdfUrl.isNullOrBlank() && renderedPdfCover == null) {
            renderedPdfCover = StorePdfThumbCache.loadOrRenderCover(context, item)
        }
    }

    val (cStart, cEnd) = remember(item.source) { researchSourcePalette(item.source) }
    val isBook = item.formatLabel.contains("Book", true) ||
        item.source == ResearchSource.OPEN_LIBRARY ||
        item.source == ResearchSource.INTERNET_ARCHIVE
    val fallbackIcon = when {
        isBook -> Icons.Rounded.AutoStories
        item.pdfUrl != null -> Icons.Outlined.Article
        else -> Icons.Rounded.Science
    }
    val badgeText = when {
        isBook -> "BOOK"
        item.pdfUrl != null -> "PDF"
        else -> "REF"
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        color = cEnd,
        modifier = modifier.size(width = width, height = height)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Styled fallback document/book cover rendered until real cover loads
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(cStart, cEnd)))
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(height)
                        .background(Color.White.copy(alpha = 0.14f))
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 10.dp, end = 8.dp, top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(2.dp)
                            .background(Color.White.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(2.dp)
                            .background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(2.dp))
                    )
                }
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = item.title,
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier
                        .size(width * 0.4f)
                        .align(Alignment.Center)
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 5.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }

            when {
                !item.thumbnailUrl.isNullOrBlank() -> {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                renderedPdfCover != null -> {
                    Image(
                        bitmap = renderedPdfCover!!,
                        contentDescription = "${item.title} page 1 preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent)
                                )
                            )
                    )
                }
            }
        }
    }
}

private enum class LlmLogoBrand {
    HUGGINGFACE_SMOL,
    QWEN,
    META_LLAMA,
    TINY_LLAMA,
    GOOGLE_GEMMA,
    MISTRAL,
    MICROSOFT_PHI,
    DEEPSEEK,
    OPENAI_GPT,
    GENERIC_GGUF
}

private fun detectLlmLogoBrand(repoName: String, repoId: String): LlmLogoBrand {
    val s = "$repoId $repoName".lowercase()
    return when {
        "smollm" in s || "huggingfacetb" in s || "smol" in s -> LlmLogoBrand.HUGGINGFACE_SMOL
        "qwen" in s -> LlmLogoBrand.QWEN
        "tinyllama" in s -> LlmLogoBrand.TINY_LLAMA
        "llama" in s || "meta-llama" in s -> LlmLogoBrand.META_LLAMA
        "gemma" in s -> LlmLogoBrand.GOOGLE_GEMMA
        "mistral" in s || "mixtral" in s -> LlmLogoBrand.MISTRAL
        "phi-" in s || "phi3" in s || "phi4" in s || "microsoft/" in s -> LlmLogoBrand.MICROSOFT_PHI
        "deepseek" in s -> LlmLogoBrand.DEEPSEEK
        "gpt" in s || "openai" in s -> LlmLogoBrand.OPENAI_GPT
        else -> LlmLogoBrand.GENERIC_GGUF
    }
}

@Composable
fun AiModelThumbnail(
    repoName: String,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier,
    repoId: String = ""
) {
    val brand = remember(repoName, repoId) { detectLlmLogoBrand(repoName, repoId) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = modifier.size(size)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(size * 0.16f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val cx = w / 2f
                val cy = h / 2f
                val r = minOf(w, h) / 2f

                when (brand) {
                    LlmLogoBrand.HUGGINGFACE_SMOL -> {
                        // Hugging Face golden smiley emblem
                        drawCircle(
                            color = Color(0xFFFFD21E),
                            radius = r * 0.92f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = Color(0xFFE09F00),
                            radius = r * 0.92f,
                            center = Offset(cx, cy),
                            style = Stroke(width = w * 0.05f)
                        )
                        // Rosy cheeks
                        drawCircle(
                            color = Color(0xFFFF8A00).copy(alpha = 0.55f),
                            radius = r * 0.17f,
                            center = Offset(cx - r * 0.45f, cy + r * 0.08f)
                        )
                        drawCircle(
                            color = Color(0xFFFF8A00).copy(alpha = 0.55f),
                            radius = r * 0.17f,
                            center = Offset(cx + r * 0.45f, cy + r * 0.08f)
                        )
                        // Smiling eyes
                        val eyeColor = Color(0xFF3E2723)
                        drawArc(
                            color = eyeColor,
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(cx - r * 0.46f, cy - r * 0.34f),
                            size = Size(r * 0.28f, r * 0.24f),
                            style = Stroke(width = w * 0.065f, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = eyeColor,
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(cx + r * 0.18f, cy - r * 0.34f),
                            size = Size(r * 0.28f, r * 0.24f),
                            style = Stroke(width = w * 0.065f, cap = StrokeCap.Round)
                        )
                        // Smile
                        drawArc(
                            color = eyeColor,
                            startAngle = 15f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(cx - r * 0.42f, cy - r * 0.05f),
                            size = Size(r * 0.84f, r * 0.62f),
                            style = Stroke(width = w * 0.07f, cap = StrokeCap.Round)
                        )
                        // Hugging hands
                        drawCircle(
                            color = Color(0xFFFFBE0B),
                            radius = r * 0.22f,
                            center = Offset(cx - r * 0.68f, cy + r * 0.54f)
                        )
                        drawCircle(
                            color = Color(0xFFFFBE0B),
                            radius = r * 0.22f,
                            center = Offset(cx + r * 0.68f, cy + r * 0.54f)
                        )
                    }

                    LlmLogoBrand.QWEN -> {
                        // Qwen signature violet hexagonal/flower Q ring + inner star
                        val qGrad = Brush.linearGradient(
                            colors = listOf(Color(0xFF615CED), Color(0xFF7B5CFF)),
                            start = Offset(0f, 0f),
                            end = Offset(w, h)
                        )
                        val hexPath = Path().apply {
                            for (i in 0 until 6) {
                                val angle = Math.toRadians((60 * i - 30).toDouble())
                                val px = cx + (r * 0.92f * kotlin.math.cos(angle)).toFloat()
                                val py = cy + (r * 0.92f * kotlin.math.sin(angle)).toFloat()
                                if (i == 0) moveTo(px, py) else lineTo(px, py)
                            }
                            close()
                        }
                        drawPath(path = hexPath, brush = qGrad)
                        // Inner 4-point white sparkle
                        val starPath = Path().apply {
                            moveTo(cx, cy - r * 0.48f)
                            quadraticTo(cx + r * 0.1f, cy - r * 0.1f, cx + r * 0.48f, cy)
                            quadraticTo(cx + r * 0.1f, cy + r * 0.1f, cx, cy + r * 0.48f)
                            quadraticTo(cx - r * 0.1f, cy + r * 0.1f, cx - r * 0.48f, cy)
                            quadraticTo(cx - r * 0.1f, cy - r * 0.1f, cx, cy - r * 0.48f)
                            close()
                        }
                        drawPath(path = starPath, color = Color.White)
                        // Q tail accent
                        drawLine(
                            color = Color.White,
                            start = Offset(cx + r * 0.18f, cy + r * 0.18f),
                            end = Offset(cx + r * 0.56f, cy + r * 0.56f),
                            strokeWidth = w * 0.11f,
                            cap = StrokeCap.Round
                        )
                    }

                    LlmLogoBrand.META_LLAMA -> {
                        // Meta blue infinity loop emblem
                        val loopPath = Path().apply {
                            moveTo(cx, cy)
                            cubicTo(
                                cx - r * 0.22f, cy - r * 0.56f,
                                cx - r * 0.96f, cy - r * 0.56f,
                                cx - r * 0.92f, cy + r * 0.04f
                            )
                            cubicTo(
                                cx - r * 0.88f, cy + r * 0.58f,
                                cx - r * 0.26f, cy + r * 0.56f,
                                cx, cy
                            )
                            cubicTo(
                                cx + r * 0.26f, cy - r * 0.56f,
                                cx + r * 0.88f, cy - r * 0.58f,
                                cx + r * 0.92f, cy + r * 0.04f
                            )
                            cubicTo(
                                cx + r * 0.96f, cy + r * 0.56f,
                                cx + r * 0.22f, cy + r * 0.56f,
                                cx, cy
                            )
                        }
                        drawPath(
                            path = loopPath,
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF0064E0), Color(0xFF0082FB))
                            ),
                            style = Stroke(
                                width = w * 0.16f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    LlmLogoBrand.TINY_LLAMA -> {
                        // Stylized sky-blue compact llama head silhouette
                        val llamaColor = Color(0xFF0284C7)
                        val llamaPath = Path().apply {
                            // Left & right ears + head + neck
                            moveTo(cx - r * 0.35f, cy - r * 0.25f)
                            lineTo(cx - r * 0.42f, cy - r * 0.85f)
                            lineTo(cx - r * 0.12f, cy - r * 0.42f)
                            lineTo(cx + r * 0.12f, cy - r * 0.42f)
                            lineTo(cx + r * 0.38f, cy - r * 0.85f)
                            lineTo(cx + r * 0.34f, cy - r * 0.22f)
                            lineTo(cx + r * 0.62f, cy + r * 0.02f)
                            quadraticTo(cx + r * 0.66f, cy + r * 0.28f, cx + r * 0.25f, cy + r * 0.32f)
                            lineTo(cx + r * 0.22f, cy + r * 0.85f)
                            lineTo(cx - r * 0.38f, cy + r * 0.85f)
                            lineTo(cx - r * 0.35f, cy - r * 0.25f)
                            close()
                        }
                        drawPath(path = llamaPath, color = llamaColor)
                        drawCircle(
                            color = Color.White,
                            radius = r * 0.09f,
                            center = Offset(cx + r * 0.18f, cy - r * 0.1f)
                        )
                    }

                    LlmLogoBrand.GOOGLE_GEMMA -> {
                        // Gemma 4-point faceted star gem with Google multi-tone cyan/blue/violet
                        val topFacet = Path().apply {
                            moveTo(cx, cy - r * 0.94f)
                            quadraticTo(cx + r * 0.18f, cy - r * 0.18f, cx + r * 0.94f, cy)
                            lineTo(cx, cy)
                            close()
                        }
                        val bottomFacet = Path().apply {
                            moveTo(cx + r * 0.94f, cy)
                            quadraticTo(cx + r * 0.18f, cy + r * 0.18f, cx, cy + r * 0.94f)
                            lineTo(cx, cy)
                            close()
                        }
                        val leftBottomFacet = Path().apply {
                            moveTo(cx, cy + r * 0.94f)
                            quadraticTo(cx - r * 0.18f, cy + r * 0.18f, cx - r * 0.94f, cy)
                            lineTo(cx, cy)
                            close()
                        }
                        val leftTopFacet = Path().apply {
                            moveTo(cx - r * 0.94f, cy)
                            quadraticTo(cx - r * 0.18f, cy - r * 0.18f, cx, cy - r * 0.94f)
                            lineTo(cx, cy)
                            close()
                        }
                        drawPath(topFacet, color = Color(0xFF4285F4))
                        drawPath(bottomFacet, color = Color(0xFF24C1E0))
                        drawPath(leftBottomFacet, color = Color(0xFF34A853))
                        drawPath(leftTopFacet, color = Color(0xFF8E75FF))
                    }

                    LlmLogoBrand.MISTRAL -> {
                        // Mistral AI iconic 5-stripe stepped pixel M logo
                        val colors = listOf(
                            Color(0xFFFFD800),
                            Color(0xFFFFAF00),
                            Color(0xFFFF8205),
                            Color(0xFFFA500F),
                            Color(0xFFE10500)
                        )
                        val rows = 5
                        val cols = 7
                        val cellW = w / cols
                        val cellH = h * 0.8f / rows
                        val startY = h * 0.1f
                        val pattern = listOf(
                            listOf(1, 0, 0, 0, 0, 0, 1),
                            listOf(1, 1, 0, 0, 0, 1, 1),
                            listOf(1, 1, 1, 0, 1, 1, 1),
                            listOf(1, 0, 1, 1, 1, 0, 1),
                            listOf(1, 0, 0, 1, 0, 0, 1)
                        )
                        for (row in 0 until rows) {
                            for (col in 0 until cols) {
                                if (pattern[row][col] == 1) {
                                    drawRect(
                                        color = colors[row],
                                        topLeft = Offset(col * cellW, startY + row * cellH),
                                        size = Size(cellW + 0.5f, cellH + 0.5f)
                                    )
                                }
                            }
                        }
                    }

                    LlmLogoBrand.MICROSOFT_PHI -> {
                        // Microsoft 4-square emblem + clean Phi accent
                        val gap = w * 0.07f
                        val sq = (minOf(w, h) - gap) / 2f
                        val sx = cx - sq - gap / 2f
                        val sy = cy - sq - gap / 2f
                        drawRoundRect(
                            color = Color(0xFFF25022),
                            topLeft = Offset(sx, sy),
                            size = Size(sq, sq),
                            cornerRadius = CornerRadius(w * 0.06f)
                        )
                        drawRoundRect(
                            color = Color(0xFF7FBA00),
                            topLeft = Offset(sx + sq + gap, sy),
                            size = Size(sq, sq),
                            cornerRadius = CornerRadius(w * 0.06f)
                        )
                        drawRoundRect(
                            color = Color(0xFF00A4EF),
                            topLeft = Offset(sx, sy + sq + gap),
                            size = Size(sq, sq),
                            cornerRadius = CornerRadius(w * 0.06f)
                        )
                        drawRoundRect(
                            color = Color(0xFFFFB900),
                            topLeft = Offset(sx + sq + gap, sy + sq + gap),
                            size = Size(sq, sq),
                            cornerRadius = CornerRadius(w * 0.06f)
                        )
                    }

                    LlmLogoBrand.DEEPSEEK -> {
                        // DeepSeek cobalt blue whale emblem
                        val whaleBlue = Color(0xFF4D6BFE)
                        val whaleBody = Path().apply {
                            moveTo(cx - r * 0.72f, cy + r * 0.15f)
                            cubicTo(
                                cx - r * 0.72f, cy - r * 0.55f,
                                cx + r * 0.25f, cy - r * 0.65f,
                                cx + r * 0.55f, cy - r * 0.05f
                            )
                            lineTo(cx + r * 0.88f, cy - r * 0.28f)
                            lineTo(cx + r * 0.74f, cy + r * 0.18f)
                            cubicTo(
                                cx + r * 0.5f, cy + r * 0.65f,
                                cx - r * 0.72f, cy + r * 0.65f,
                                cx - r * 0.72f, cy + r * 0.15f
                            )
                            close()
                        }
                        drawPath(whaleBody, color = whaleBlue)
                        drawCircle(
                            color = Color.White,
                            radius = r * 0.1f,
                            center = Offset(cx - r * 0.34f, cy + r * 0.04f)
                        )
                    }

                    LlmLogoBrand.OPENAI_GPT -> {
                        // Emerald hexagonal knot mark
                        val teal = Color(0xFF10A37F)
                        drawCircle(
                            color = teal,
                            radius = r * 0.78f,
                            center = Offset(cx, cy),
                            style = Stroke(width = w * 0.14f)
                        )
                        for (i in 0 until 6) {
                            val angle = Math.toRadians((60 * i).toDouble())
                            val px = cx + (r * 0.42f * kotlin.math.cos(angle)).toFloat()
                            val py = cy + (r * 0.42f * kotlin.math.sin(angle)).toFloat()
                            drawCircle(
                                color = teal,
                                radius = r * 0.16f,
                                center = Offset(px, py)
                            )
                        }
                    }

                    LlmLogoBrand.GENERIC_GGUF -> {
                        // Clean AI sparkle mark on white
                        val sparkle = Path().apply {
                            moveTo(cx, cy - r * 0.88f)
                            quadraticTo(cx + r * 0.16f, cy - r * 0.16f, cx + r * 0.88f, cy)
                            quadraticTo(cx + r * 0.16f, cy + r * 0.16f, cx, cy + r * 0.88f)
                            quadraticTo(cx - r * 0.16f, cy + r * 0.16f, cx - r * 0.88f, cy)
                            quadraticTo(cx - r * 0.16f, cy - r * 0.16f, cx, cy - r * 0.88f)
                            close()
                        }
                        drawPath(
                            path = sparkle,
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF4F46E5), Color(0xFF0EA5E9))
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WikiArticleThumbnail(
    size: Dp = 50.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier.size(size)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(Color(0xFF37474F), Color(0xFF1C262B)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.MenuBook,
                contentDescription = "Wikipedia article",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(size * 0.46f)
            )
            Surface(
                color = Color.Black.copy(alpha = 0.45f),
                shape = RoundedCornerShape(3.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
            ) {
                Text(
                    text = "WIKI",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp, fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                )
            }
        }
    }
}

private fun researchSourcePalette(source: ResearchSource): Pair<Color, Color> = when (source) {
    ResearchSource.OPENALEX -> Color(0xFF1E3A5F) to Color(0xFF0E1D30)
    ResearchSource.ARXIV -> Color(0xFF7B241C) to Color(0xFF33110D)
    ResearchSource.EUROPE_PMC -> Color(0xFF145A32) to Color(0xFF0B2918)
    ResearchSource.BIORXIV_MEDRXIV -> Color(0xFF0E6251) to Color(0xFF072E26)
    ResearchSource.SEMANTIC_SCHOLAR -> Color(0xFF283747) to Color(0xFF121A22)
    ResearchSource.DOAJ -> Color(0xFF7D6608) to Color(0xFF302705)
    ResearchSource.ZENODO -> Color(0xFF1B4F72) to Color(0xFF0D2434)
    ResearchSource.HAL -> Color(0xFF4A235A) to Color(0xFF200F28)
    ResearchSource.INTERNET_ARCHIVE -> Color(0xFF424949) to Color(0xFF1B1F1F)
    ResearchSource.OPEN_LIBRARY -> Color(0xFF6E2C00) to Color(0xFF2D1304)
    ResearchSource.ALL -> Color(0xFF2C3E50) to Color(0xFF141E26)
}

/**
 * Play Store–style asset detail page for any Store item (ZIM pack, AI model repo,
 * research PDF / book, or installed vault pack). Contains NO reviews or comments.
 * Once an asset is downloaded, displays Open, Delete, and a compact Share icon button.
 */
@Composable
fun StoreAssetDetailDialog(
    asset: StoreAssetDetail,
    packs: List<PackEntryEntity>,
    docs: List<KnowledgeDocEntity>,
    existingLocalSizes: Map<String, Long>,
    hardware: HardwareSnapshot,
    hfFiles: List<HfGgufFile>,
    hfFilesLoading: Boolean,
    activeDownloadId: String?,
    activeDownloadProgress: Float,
    activeDownloadLabel: String,
    researchDownloadId: String?,
    researchDownloadProgress: Float,
    researchDownloadLabel: String,
    resolvingDoiId: String?,
    onDownloadZim: (KiwixCatalogEntry) -> Unit,
    onDownloadKolibri: (KolibriChannel) -> Unit = {},
    onDownloadHfFile: (HfGgufFile) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenPack: (PackEntryEntity) -> Unit,
    onRemovePack: (PackEntryEntity) -> Unit,
    onDownloadResearchPdf: (ResearchPaperItem) -> Unit,
    onResolveUnpaywall: (ResearchPaperItem) -> Unit,
    onOpenDoc: (KnowledgeDocEntity) -> Unit,
    onDeleteDoc: (KnowledgeDocEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                val topCategoryLabel = when (asset) {
                    is StoreAssetDetail.ZimAsset -> "Offline ZIM Archive"
                    is StoreAssetDetail.KolibriAsset -> "Kolibri Learning Channel"
                    is StoreAssetDetail.ModelAsset -> s.localAiModelTitle
                    is StoreAssetDetail.ResearchAsset -> asset.paper.source.label
                    is StoreAssetDetail.PackAsset -> when {
                        asset.pack.expectedExtension.equals("gguf", true) -> s.installedAiModelTitle
                        asset.pack.kind == "KOLIBRI" -> "Installed Kolibri Channel"
                        else -> "Installed ZIM Archive"
                    }
                }

                // Top App Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("asset_detail_back")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            text = topCategoryLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            when (asset) {
                                is StoreAssetDetail.ZimAsset -> {
                                    val m = matchZimPackForStore(asset.entry, packs, existingLocalSizes)
                                    if (m != null) shareStoreAssetFile(context, m.pack.localFilePath, m.pack.name, "application/octet-stream")
                                    else shareStoreAssetLink(context, asset.entry.title, asset.entry.downloadUrl)
                                }
                                is StoreAssetDetail.KolibriAsset -> {
                                    val m = matchKolibriPackForStore(asset.channel, packs, existingLocalSizes)
                                    if (m != null) shareStoreAssetFile(context, m.pack.localFilePath, m.pack.name, "application/octet-stream")
                                    else shareStoreAssetLink(context, asset.channel.name, asset.channel.dbDownloadUrl)
                                }
                                is StoreAssetDetail.ModelAsset -> shareStoreAssetLink(
                                    context,
                                    asset.repo.displayName,
                                    "https://huggingface.co/${asset.repo.repoId}"
                                )
                                is StoreAssetDetail.ResearchAsset -> {
                                    val doc = matchResearchDoc(asset.paper, docs)
                                    if (doc != null && !doc.fileUri.isNullOrBlank()) {
                                        shareStoreAssetFile(context, doc.fileUri, doc.title, "application/pdf")
                                    } else {
                                        shareStoreAssetLink(context, asset.paper.title, asset.paper.landingUrl ?: asset.paper.pdfUrl)
                                    }
                                }
                                is StoreAssetDetail.PackAsset -> shareStoreAssetFile(
                                    context,
                                    asset.pack.localFilePath,
                                    asset.pack.name,
                                    mimeForExtension(asset.pack.expectedExtension)
                                )
                            }
                        },
                        modifier = Modifier.testTag("asset_detail_top_share")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share asset")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    when (asset) {
                        is StoreAssetDetail.ZimAsset -> {
                            val entry = asset.entry
                            val localMatch = matchZimPackForStore(entry, packs, existingLocalSizes)
                            val isDownloading = activeDownloadId == entry.id

                            item {
                                AssetHeroHeader(
                                    thumbnail = {
                                        ZimPackageThumbnail(
                                            title = entry.title,
                                            zimFilePath = localMatch?.pack?.localFilePath,
                                            remoteUrl = entry.thumbnailUrl,
                                            size = 76.dp
                                        )
                                    },
                                    title = entry.title,
                                    subtitle = "Kiwix OpenZIM • ${entry.category.ifBlank { "Reference" }}",
                                    badge = if (localMatch != null) "Installed offline" else "Free OpenZIM",
                                    badgeOk = localMatch != null
                                )
                            }
                            item {
                                AssetStatsRow(
                                    listOf(
                                        "Size" to entry.sizeLabel,
                                        "Format" to "ZIM",
                                        "Language" to entry.language.uppercase(),
                                        "Articles" to if (entry.articleCount > 0) formatCompactCount(entry.articleCount) else "Archive"
                                    )
                                )
                            }
                            item {
                                if (isDownloading) {
                                    DownloadProgressActionBlock(
                                        progress = activeDownloadProgress,
                                        label = activeDownloadLabel,
                                        onCancel = onCancelDownload
                                    )
                                } else if (localMatch != null) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        DownloadedTripleActionRow(
                                            openLabel = "Open",
                                            onOpen = {
                                                onOpenPack(localMatch.pack)
                                                onDismiss()
                                            },
                                            onDelete = {
                                                onRemovePack(localMatch.pack)
                                            },
                                            onShare = {
                                                shareStoreAssetFile(
                                                    context,
                                                    localMatch.pack.localFilePath,
                                                    localMatch.pack.name,
                                                    "application/octet-stream"
                                                )
                                            }
                                        )
                                        if (localMatch.hasUpdate) {
                                            OutlinedButton(
                                                onClick = { onDownloadZim(entry) },
                                                enabled = activeDownloadId == null,
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Update available (${entry.sizeLabel})")
                                            }
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = { onDownloadZim(entry) },
                                        enabled = activeDownloadId == null,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("asset_detail_download")
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Download (${entry.sizeLabel})")
                                    }
                                }
                            }
                            item {
                                AboutSectionBlock(
                                    description = entry.summary.ifBlank {
                                        "Offline Kiwix OpenZIM knowledge archive ready for full-text search and reading without internet."
                                    },
                                    facts = buildList {
                                        if (entry.updated.isNotBlank()) add("Updated" to entry.updated.take(10))
                                        add("Language" to entry.language.uppercase())
                                        add("Storage" to entry.sizeLabel)
                                        add("Source" to "library.kiwix.org")
                                    }
                                )
                            }
                        }

                        is StoreAssetDetail.KolibriAsset -> {
                            val ch = asset.channel
                            val dlId = "kolibri_${ch.id}"
                            val localMatch = matchKolibriPackForStore(ch, packs, existingLocalSizes)
                            val isDownloading = activeDownloadId == dlId

                            item {
                                AssetHeroHeader(
                                    thumbnail = {
                                        KolibriChannelThumbnail(
                                            title = ch.name,
                                            thumbnailUrl = ch.thumbnailUrl,
                                            size = 76.dp
                                        )
                                    },
                                    title = ch.name,
                                    subtitle = "Learning Equality Kolibri Studio",
                                    badge = if (localMatch != null) "Channel Index Installed" else "Open Educational Resource",
                                    badgeOk = localMatch != null
                                )
                            }
                            item {
                                AssetStatsRow(
                                    listOf(
                                        "Resources" to ch.totalResources.toString(),
                                        "Index" to ch.indexSizeHint.removePrefix("Index "),
                                        "Media" to ch.sizeLabel,
                                        "Lang" to ch.primaryLanguage
                                    )
                                )
                            }
                            item {
                                if (isDownloading) {
                                    DownloadProgressActionBlock(
                                        progress = activeDownloadProgress,
                                        label = activeDownloadLabel,
                                        onCancel = onCancelDownload
                                    )
                                } else if (localMatch != null) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        DownloadedTripleActionRow(
                                            openLabel = "Browse",
                                            onOpen = {
                                                onOpenPack(localMatch.pack)
                                                onDismiss()
                                            },
                                            onDelete = {
                                                onRemovePack(localMatch.pack)
                                            },
                                            onShare = {
                                                shareStoreAssetFile(
                                                    context,
                                                    localMatch.pack.localFilePath,
                                                    localMatch.pack.name,
                                                    "application/octet-stream"
                                                )
                                            }
                                        )
                                        if (localMatch.hasUpdate) {
                                            OutlinedButton(
                                                onClick = { onDownloadKolibri(ch) },
                                                enabled = activeDownloadId == null,
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Update channel index (v${ch.version})")
                                            }
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = { onDownloadKolibri(ch) },
                                        enabled = activeDownloadId == null,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("asset_detail_download_kolibri")
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Download ${ch.indexSizeHint}")
                                    }
                                }
                            }
                            item {
                                AboutSectionBlock(
                                    description = ch.description.ifBlank {
                                        "Kolibri open learning channel containing nested topics, PDFs, EPUBs, interactive HTML5 apps, and instructional media. Download the compact SQLite content index first, then browse and fetch individual lessons on demand."
                                    },
                                    facts = buildList {
                                        if (ch.lastUpdated.isNotBlank()) add("Updated" to ch.lastUpdated.take(10))
                                        add("Resources" to "${ch.totalResources} items")
                                        add("Full Archive" to ch.sizeLabel)
                                        add("Source" to "studio.learningequality.org")
                                    }
                                )
                            }
                        }

                        is StoreAssetDetail.ModelAsset -> {
                            val repo = asset.repo
                            val isEmbed = ModelRoleClassifier.isEmbeddingRepo(repo)
                            val firstFileMb = hfFiles.firstOrNull()?.let { (it.sizeBytes / (1024L * 1024L)).toInt() } ?: 0
                            val assessment = if (!isEmbed) {
                                ModelCapabilityAdvisor.assess(
                                    name = repo.displayName,
                                    repoOrPath = repo.repoId,
                                    fileSizeMb = firstFileMb
                                )
                            } else null
                            item {
                                AssetHeroHeader(
                                    thumbnail = {
                                        AiModelThumbnail(repoName = repo.displayName, size = 76.dp, repoId = repo.repoId)
                                    },
                                    title = repo.displayName,
                                    subtitle = repo.author,
                                    badge = when {
                                        isEmbed -> "Embedding · RAG Only"
                                        assessment?.isLowModel == true -> s.lowModelBadge
                                        else -> repo.licenseTag
                                    },
                                    badgeOk = isEmbed || (assessment?.isLowModel != true && !repo.isLicenseRestricted)
                                )
                            }
                            item {
                                AssetStatsRow(
                                    listOf(
                                        "Format" to "GGUF",
                                        "Role" to if (isEmbed) "RAG Embed" else "Chatbot LLM",
                                        "Downloads" to formatCompactCount(repo.downloads),
                                        "RAM Limit" to "${hardware.tier.llmRamBudgetMb} MB"
                                    )
                                )
                            }
                            if (isEmbed) {
                                item {
                                    Surface(
                                        color = NomadTheme.colors.infoContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, NomadTheme.colors.info.copy(alpha = 0.45f))
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Semantic Embedding Model (RAG Only)",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = NomadTheme.colors.info
                                            )
                                            Text(
                                                text = "Indexes your offline Library into dense meaning vectors so Semantic Search finds relevant passages even when exact words differ. Enable it in Ask → Model Chooser → Semantic Search (not used as a standalone chatbot).",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            } else if (assessment != null) {
                                item {
                                    ModelCapabilityCautionCard(
                                        assessment = assessment,
                                        isLowModelBadge = s.lowModelBadge,
                                        cautionTitle = if (assessment.isLowModel) s.modelCautionTitle else s.standardCautionTitle,
                                        kbBadge = if (assessment.supportsKnowledgeBase) s.kbReadyBadge else s.kbDisabledBadge,
                                        bullets = assessment.buildCautionBullets(s)
                                    )
                                }
                            }
                            item {
                                AboutSectionBlock(
                                    title = s.aboutThisAsset,
                                    description = if (isEmbed) {
                                        "Local GGUF text embedding model for vector semantic search and Retrieval-Augmented Generation (RAG) across your offline Library. Pairs cleanly with any Chatbot LLM or Offline Search."
                                    } else {
                                        assessment?.buildModelPageDescription(s).orEmpty()
                                    },
                                    facts = listOf(
                                        s.repositoryLabel to repo.repoId,
                                        s.licenseLabel to repo.licenseTag,
                                        s.deviceTierLabel to hardware.tier.shortBadge,
                                        s.contextSupportLabel to when {
                                            isEmbed -> "Semantic Vector Indexer"
                                            assessment?.supportsKnowledgeBase == true -> s.kbReadyBadge
                                            else -> s.kbDisabledBadge
                                        }
                                    )
                                )
                            }
                            item {
                                Text(
                                    text = s.quantizationFiles,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            if (hfFilesLoading) {
                                item {
                                    Row(
                                        modifier = Modifier.padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Text("Loading available .gguf files…", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            } else if (hfFiles.isEmpty()) {
                                item {
                                    Text(
                                        text = "No direct .gguf files found in this repository.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                items(hfFiles, key = { it.fileName }) { file ->
                                    val dlKey = "hf:${file.repoId}/${file.fileName}"
                                    val isDownloading = activeDownloadId == dlKey
                                    val fits = file.estRamMb <= hardware.tier.llmRamBudgetMb
                                    val localMatch = remember(packs, existingLocalSizes, file) {
                                        matchGgufPackForStore(
                                            repoId = file.repoId,
                                            fileName = file.fileName,
                                            sourceKey = file.sourceKey,
                                            remoteSha256 = file.remoteSha256,
                                            sizeBytes = file.sizeBytes,
                                            packs = packs,
                                            existingLocalSizes = existingLocalSizes
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        file.fileName,
                                                        fontFamily = MonoFontFamily,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        "${file.quantHint} · ${file.sizeLabel} · ~${file.estRamMb} MB RAM",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                StatusTag(
                                                    label = when {
                                                        localMatch?.hasUpdate == true -> "UPDATE"
                                                        localMatch != null -> "SAVED"
                                                        fits -> "FITS"
                                                        else -> "HEAVY"
                                                    },
                                                    toneColor = if (localMatch != null || fits) NomadTheme.colors.ok else NomadTheme.colors.warn,
                                                    containerColor = if (localMatch != null || fits) NomadTheme.colors.okContainer else NomadTheme.colors.warnContainer
                                                )
                                            }
                                            if (isDownloading) {
                                                DownloadProgressActionBlock(
                                                    progress = activeDownloadProgress,
                                                    label = activeDownloadLabel,
                                                    onCancel = onCancelDownload
                                                )
                                            } else if (localMatch != null) {
                                                DownloadedTripleActionRow(
                                                    openLabel = "Open",
                                                    onOpen = {
                                                        onOpenPack(localMatch.pack)
                                                        onDismiss()
                                                    },
                                                    onDelete = { onRemovePack(localMatch.pack) },
                                                    onShare = {
                                                        shareStoreAssetFile(
                                                            context,
                                                            localMatch.pack.localFilePath,
                                                            localMatch.pack.name,
                                                            "application/octet-stream"
                                                        )
                                                    }
                                                )
                                            } else {
                                                Button(
                                                    onClick = { onDownloadHfFile(file) },
                                                    enabled = activeDownloadId == null,
                                                    shape = RoundedCornerShape(999.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Download (${file.sizeLabel})")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        is StoreAssetDetail.ResearchAsset -> {
                            val paper = asset.paper
                            val savedDoc = matchResearchDoc(paper, docs)
                            val isDownloading = researchDownloadId == paper.id
                            val isResolving = resolvingDoiId == paper.id

                            item {
                                AssetHeroHeader(
                                    thumbnail = {
                                        ResearchThumbnailPreview(
                                            item = paper,
                                            savedDoc = savedDoc,
                                            width = 72.dp,
                                            height = 96.dp
                                        )
                                    },
                                    title = paper.title,
                                    subtitle = paper.authors.ifBlank { paper.source.label },
                                    badge = if (savedDoc != null) "Saved in Library" else (paper.license ?: "Open Access"),
                                    badgeOk = true
                                )
                            }
                            item {
                                AssetStatsRow(
                                    listOf(
                                        "Source" to paper.source.shortBadge,
                                        "Format" to paper.formatLabel,
                                        "Year" to paper.year.ifBlank { "—" },
                                        "Lang" to (paper.language?.uppercase() ?: "AUTO")
                                    )
                                )
                            }
                            item {
                                if (isDownloading) {
                                    DownloadProgressActionBlock(
                                        progress = researchDownloadProgress,
                                        label = researchDownloadLabel.ifBlank { "Downloading PDF…" },
                                        onCancel = null
                                    )
                                } else if (savedDoc != null) {
                                    DownloadedTripleActionRow(
                                        openLabel = "Open",
                                        onOpen = {
                                            onOpenDoc(savedDoc)
                                            onDismiss()
                                        },
                                        onDelete = { onDeleteDoc(savedDoc) },
                                        onShare = {
                                            val path = savedDoc.fileUri
                                            if (!path.isNullOrBlank()) {
                                                shareStoreAssetFile(context, path, savedDoc.title, "application/pdf")
                                            } else {
                                                shareStoreAssetLink(context, paper.title, paper.landingUrl ?: paper.pdfUrl)
                                            }
                                        }
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!paper.pdfUrl.isNullOrBlank()) {
                                            Button(
                                                onClick = { onDownloadResearchPdf(paper) },
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("asset_detail_download_pdf")
                                            ) {
                                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text("Download ${paper.formatLabel}")
                                            }
                                        } else if (!paper.doi.isNullOrBlank()) {
                                            Button(
                                                onClick = { onResolveUnpaywall(paper) },
                                                enabled = !isResolving,
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                            ) {
                                                Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(if (isResolving) "Checking Unpaywall…" else "Find Open-Access PDF")
                                            }
                                        }
                                        if (!paper.landingUrl.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(paper.landingUrl)))
                                                    }
                                                },
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("View Source Page")
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                AboutSectionBlock(
                                    description = paper.abstractText.ifBlank {
                                        "No extended abstract was provided by ${paper.source.label}. Open the source page or download the ${paper.formatLabel} to read it offline in your Library."
                                    },
                                    facts = buildList {
                                        add("Repository" to paper.source.label)
                                        if (!paper.license.isNullOrBlank()) add("License" to paper.license)
                                        if (!paper.doi.isNullOrBlank()) add("DOI" to paper.doi)
                                        if (!paper.year.isNullOrBlank()) add("Published" to paper.year)
                                    }
                                )
                            }
                        }

                        is StoreAssetDetail.PackAsset -> {
                            val pack = asset.pack
                            val isInstalled = !pack.localFilePath.isNullOrBlank()
                            val isGgufPack = pack.expectedExtension.equals("gguf", true)
                            val isEmbedPack = isGgufPack && ModelRoleClassifier.isEmbeddingModel(pack)
                            val assessment = if (isGgufPack && !isEmbedPack) {
                                ModelCapabilityAdvisor.assess(
                                    name = pack.name,
                                    repoOrPath = pack.localFilePath ?: pack.sourceKey.orEmpty(),
                                    fileSizeMb = pack.sizeMb
                                )
                            } else null
                            item {
                                AssetHeroHeader(
                                    thumbnail = {
                                        if (isGgufPack) {
                                            AiModelThumbnail(
                                                repoName = pack.name,
                                                size = 76.dp,
                                                repoId = pack.sourceKey.orEmpty()
                                            )
                                        } else if (pack.kind == "KOLIBRI") {
                                            KolibriChannelThumbnail(
                                                title = pack.name,
                                                thumbnailUrl = null,
                                                size = 76.dp
                                            )
                                        } else {
                                            ZimPackageThumbnail(
                                                title = pack.name,
                                                zimFilePath = pack.localFilePath,
                                                size = 76.dp
                                            )
                                        }
                                    },
                                    title = pack.name,
                                    subtitle = "${pack.kind} • .${pack.expectedExtension}",
                                    badge = when {
                                        isEmbedPack && isInstalled -> "Embedding · RAG Ready"
                                        isEmbedPack -> "Embedding · RAG Only"
                                        assessment?.isLowModel == true -> s.lowModelBadge
                                        isInstalled -> "Installed offline"
                                        else -> "Not installed"
                                    },
                                    badgeOk = isInstalled && assessment?.isLowModel != true
                                )
                            }
                            item {
                                AssetStatsRow(
                                    listOf(
                                        "Size" to "${pack.sizeMb} MB",
                                        "Format" to pack.expectedExtension.uppercase(),
                                        "License" to pack.license.take(12),
                                        "Status" to if (isInstalled) "Ready" else "Missing"
                                    )
                                )
                            }
                            if (isInstalled) {
                                item {
                                    DownloadedTripleActionRow(
                                        openLabel = s.openLabel,
                                        onOpen = {
                                            onOpenPack(pack)
                                            onDismiss()
                                        },
                                        onDelete = {
                                            onRemovePack(pack)
                                            onDismiss()
                                        },
                                        onShare = {
                                            shareStoreAssetFile(
                                                context,
                                                pack.localFilePath,
                                                pack.name,
                                                mimeForExtension(pack.expectedExtension)
                                            )
                                        }
                                    )
                                }
                            }
                            if (isEmbedPack) {
                                item {
                                    Surface(
                                        color = NomadTheme.colors.infoContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, NomadTheme.colors.info.copy(alpha = 0.45f))
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Semantic Search Embedding Model",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = NomadTheme.colors.info
                                            )
                                            Text(
                                                text = "Use this model in Ask → Model Chooser → Semantic Search to build dense vector indexes over your Library.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            } else if (assessment != null) {
                                item {
                                    ModelCapabilityCautionCard(
                                        assessment = assessment,
                                        isLowModelBadge = s.lowModelBadge,
                                        cautionTitle = if (assessment.isLowModel) s.modelCautionTitle else s.standardCautionTitle,
                                        kbBadge = if (assessment.supportsKnowledgeBase) s.kbReadyBadge else s.kbDisabledBadge,
                                        bullets = assessment.buildCautionBullets(s)
                                    )
                                }
                            }
                            item {
                                AboutSectionBlock(
                                    title = s.aboutThisAsset,
                                    description = when {
                                        isEmbedPack -> "Offline embedding GGUF model stored in your Campo Libre Vault for Semantic Search and RAG retrieval."
                                        assessment != null -> assessment.buildModelPageDescription(s)
                                        else -> pack.summary.ifBlank { "Offline pack stored inside your Campo Libre Vault." }
                                    },
                                    facts = buildList {
                                        add("Type" to if (isEmbedPack) "EMBED (RAG Only)" else pack.kind)
                                        add(s.licenseLabel to pack.license)
                                        if (isEmbedPack) {
                                            add(s.contextSupportLabel to "Semantic Vector Indexer")
                                        } else if (assessment != null) {
                                            add(
                                                s.contextSupportLabel to if (assessment.supportsKnowledgeBase) {
                                                    s.kbReadyBadge
                                                } else {
                                                    s.kbDisabledBadge
                                                }
                                            )
                                        }
                                        if (!pack.remoteVersion.isNullOrBlank()) add("Version" to pack.remoteVersion)
                                    }
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun AssetHeroHeader(
    thumbnail: @Composable () -> Unit,
    title: String,
    subtitle: String,
    badge: String,
    badgeOk: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        thumbnail()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LicenseBadge(label = badge, isWarning = !badgeOk)
        }
    }
}

@Composable
private fun AssetStatsRow(stats: List<Pair<String, String>>) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            stats.forEachIndexed { idx, (label, value) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
                if (idx < stats.lastIndex) {
                    VerticalDivider(
                        modifier = Modifier.height(26.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

/**
 * Exact three-button row for downloaded Store assets:
 * Open | Delete | small Share icon button.
 */
@Composable
fun DownloadedTripleActionRow(
    openLabel: String,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onOpen,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("asset_action_open")
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(openLabel, maxLines = 1)
        }
        OutlinedButton(
            onClick = onDelete,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("asset_action_delete")
        ) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("Delete", maxLines = 1)
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            IconButton(
                onClick = onShare,
                modifier = Modifier.testTag("asset_action_share")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Share downloaded file",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DownloadProgressActionBlock(
    progress: Float,
    label: String,
    onCancel: (() -> Unit)?
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = NomadTheme.colors.ok
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${(progress * 100).toInt()}% · $label",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = NomadTheme.colors.ok,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onCancel != null) {
                TextButton(onClick = onCancel) {
                    Icon(Icons.Rounded.Cancel, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun ModelCapabilityCautionCard(
    assessment: ModelCapabilityAssessment,
    isLowModelBadge: String,
    cautionTitle: String,
    kbBadge: String,
    bullets: List<String>
) {
    val accent = if (assessment.isLowModel) NomadTheme.colors.warn else NomadTheme.colors.info
    val bg = if (assessment.isLowModel) NomadTheme.colors.warnContainer else MaterialTheme.colorScheme.surfaceContainerLow
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("model_capability_caution_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = cautionTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
            }
            if (assessment.isLowModel) {
                StatusTag(
                    label = "$isLowModelBadge · $kbBadge",
                    toneColor = accent,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                )
            }
            bullets.forEach { bullet ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                    Text(
                        text = bullet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 19.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutSectionBlock(
    description: String,
    facts: List<Pair<String, String>>,
    title: String = "About this asset"
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 22.sp
        )
        if (facts.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    facts.forEachIndexed { idx, (k, v) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = k,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = v,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (idx < facts.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                    }
                }
            }
        }
    }
}

private fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000L -> "${"%.1f".format(count / 1_000_000f)}M"
    count >= 1_000L -> "${count / 1_000L}k"
    else -> count.toString()
}
