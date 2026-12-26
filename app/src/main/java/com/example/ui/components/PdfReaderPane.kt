package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.db.KnowledgeDocEntity
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private class SafePdfSession(
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer
) {
    private val mutex = Mutex()
    val pageCount: Int = renderer.pageCount
    private val pageCache = LruCache<Int, Bitmap>(6)
    private val thumbCache = LruCache<Int, Bitmap>(36)
    private val aspectRatios = HashMap<Int, Float>()

    @Volatile
    private var closed = false

    suspend fun getAspectRatio(pageIndex: Int): Float = withContext(Dispatchers.IO) {
        aspectRatios[pageIndex]?.let { return@withContext it }
        mutex.withLock {
            if (closed || pageIndex !in 0 until pageCount) return@withLock 0.72f
            aspectRatios[pageIndex]?.let { return@withLock it }
            runCatching {
                renderer.openPage(pageIndex).use { page ->
                    val ratio = (page.width.toFloat() / page.height.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 2.2f)
                    aspectRatios[pageIndex] = ratio
                    ratio
                }
            }.getOrDefault(0.72f)
        }
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (closed || pageIndex !in 0 until pageCount) return@withContext null
        val clampedWidth = targetWidthPx.coerceIn(480, 1440)
        pageCache.get(pageIndex)?.let { cached ->
            if (!cached.isRecycled && cached.width >= clampedWidth - 80) return@withContext cached
        }
        mutex.withLock {
            if (closed || pageIndex !in 0 until pageCount) return@withLock null
            pageCache.get(pageIndex)?.let { cached ->
                if (!cached.isRecycled && cached.width >= clampedWidth - 80) return@withLock cached
            }
            runCatching {
                renderer.openPage(pageIndex).use { page ->
                    val ratio = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                    aspectRatios[pageIndex] = (page.width.toFloat() / page.height.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 2.2f)
                    val outW = clampedWidth
                    val outH = (outW * ratio).roundToInt().coerceIn(240, 2200)
                    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    pageCache.put(pageIndex, bmp)
                    bmp
                }
            }.getOrNull()
        }
    }

    suspend fun renderThumbnail(pageIndex: Int, targetWidthPx: Int = 192): Bitmap? = withContext(Dispatchers.IO) {
        if (closed || pageIndex !in 0 until pageCount) return@withContext null
        thumbCache.get(pageIndex)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }
        mutex.withLock {
            if (closed || pageIndex !in 0 until pageCount) return@withLock null
            thumbCache.get(pageIndex)?.let { cached ->
                if (!cached.isRecycled) return@withLock cached
            }
            runCatching {
                renderer.openPage(pageIndex).use { page ->
                    val ratio = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                    aspectRatios[pageIndex] = (page.width.toFloat() / page.height.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 2.2f)
                    val outW = targetWidthPx.coerceIn(120, 240)
                    val outH = (outW * ratio).roundToInt().coerceIn(80, 380)
                    // PdfRenderer requires ARGB_8888 (RGB_565 throws IllegalArgumentException).
                    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    thumbCache.put(pageIndex, bmp)
                    bmp
                }
            }.getOrNull()
        }
    }

    fun close() {
        closed = true
        pageCache.evictAll()
        thumbCache.evictAll()
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}

private val InvertColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

@Composable
fun PdfReaderPane(
    doc: KnowledgeDocEntity,
    isDark: Boolean,
    showBack: Boolean,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onDelete: (() -> Unit)?,
    onUpdateProgress: (Int) -> Unit,
    onAskAboutPdf: (title: String) -> Unit = {},
    onFullscreenChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var session by remember(doc.id, doc.fileUri) { mutableStateOf<SafePdfSession?>(null) }
    var loadError by remember(doc.id, doc.fileUri) { mutableStateOf<String?>(null) }
    var isOpening by remember(doc.id, doc.fileUri) { mutableStateOf(true) }
    var zoomScale by remember(doc.id) { mutableFloatStateOf(1f) }
    var invertPages by remember(doc.id) { mutableStateOf(false) }
    var showPagePreviews by remember(doc.id) { mutableStateOf(false) }
    var showMoreMenu by remember(doc.id) { mutableStateOf(false) }
    var isFullscreen by remember(doc.id) { mutableStateOf(false) }
    var chromeVisible by remember(doc.id) { mutableStateOf(true) }

    val listState = rememberLazyListState()
    val previewListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val context = LocalContext.current
    val view = LocalView.current

    BackHandler(enabled = isFullscreen) {
        isFullscreen = false
    }

    LaunchedEffect(isFullscreen) {
        onFullscreenChange(isFullscreen)
        chromeVisible = !isFullscreen
    }

    // Hide/restore Android system bars cleanly while in fullscreen mode.
    DisposableEffect(isFullscreen, view) {
        val window = context.findActivity()?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        if (isFullscreen && controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (isFullscreen) {
                onFullscreenChange(false)
            }
        }
    }

    // In fullscreen mode, reveal reader header/footer whenever the user scrolls.
    LaunchedEffect(listState.isScrollInProgress, isFullscreen) {
        if (isFullscreen && listState.isScrollInProgress) {
            chromeVisible = true
        }
    }

    // Auto-hide reader header/footer after a brief idle period in fullscreen mode.
    LaunchedEffect(isFullscreen, chromeVisible, listState.isScrollInProgress, showMoreMenu) {
        if (isFullscreen && chromeVisible && !listState.isScrollInProgress && !showMoreMenu) {
            delay(3200L)
            chromeVisible = false
        }
    }

    DisposableEffect(doc.id, doc.fileUri) {
        var activeSession: SafePdfSession? = null
        val job = scope.launch {
            isOpening = true
            loadError = null
            val path = doc.fileUri
            if (path.isNullOrBlank()) {
                loadError = "Local PDF file path is missing."
                isOpening = false
                return@launch
            }
            val file = File(path)
            if (!file.exists()) {
                loadError = "PDF file was moved or deleted from offline storage."
                isOpening = false
                return@launch
            }
            val opened = withContext(Dispatchers.IO) {
                runCatching {
                    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(pfd)
                    SafePdfSession(pfd, renderer)
                }
            }
            opened.onSuccess {
                activeSession = it
                session = it
                val resumeIdx = if (doc.readProgressPct in 5..99 && it.pageCount > 1) {
                    ((doc.readProgressPct / 100f) * (it.pageCount - 1)).roundToInt().coerceIn(0, it.pageCount - 1)
                } else 0
                if (resumeIdx > 0) {
                    listState.scrollToItem(resumeIdx)
                }
            }.onFailure { err ->
                loadError = err.message ?: "Unable to open PDF (it may be password-protected or damaged)."
            }
            isOpening = false
        }
        onDispose {
            job.cancel()
            activeSession?.close()
            session = null
        }
    }

    val pageCount = session?.pageCount ?: 0
    val currentPageIndex by remember(pageCount) {
        derivedStateOf {
            if (pageCount <= 0) 0 else listState.firstVisibleItemIndex.coerceIn(0, pageCount - 1)
        }
    }
    val progressPct = if (pageCount > 0) {
        (((currentPageIndex + 1).toFloat() / pageCount.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    } else doc.readProgressPct

    LaunchedEffect(currentPageIndex, pageCount) {
        if (pageCount > 0 && progressPct > doc.readProgressPct) {
            onUpdateProgress(progressPct)
        }
    }

    LaunchedEffect(currentPageIndex, showPagePreviews, pageCount) {
        if (showPagePreviews && pageCount > 0) {
            val visible = previewListState.layoutInfo.visibleItemsInfo.any { it.index == currentPageIndex }
            if (!visible) {
                previewListState.animateScrollToItem(currentPageIndex)
            }
        }
    }

    val sizeLabel = remember(doc.byteSize) {
        when {
            doc.byteSize >= 1024L * 1024L -> "%.1f MB".format(doc.byteSize / (1024f * 1024f))
            doc.byteSize >= 1024L -> "%.0f KB".format(doc.byteSize / 1024f)
            else -> "${doc.byteSize} B"
        }
    }

    val headerChrome: @Composable () -> Unit = {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isFullscreen) 0.96f else 1f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = if (isFullscreen) Modifier.fillMaxWidth().statusBarsPadding() else Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBack) {
                        IconButton(
                            onClick = {
                                if (isFullscreen) isFullscreen = false else onBack()
                            },
                            modifier = Modifier.testTag("pdf_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = if (isFullscreen) "Exit fullscreen" else "Back to library"
                            )
                        }
                    } else {
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (pageCount > 0) {
                                "PDF · Page ${currentPageIndex + 1}/$pageCount · $sizeLabel"
                            } else {
                                "PDF · $sizeLabel"
                            },
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.testTag("pdf_more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "PDF reader options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isFullscreen) "Exit fullscreen" else "Fullscreen mode") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                        contentDescription = null,
                                        tint = if (isFullscreen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    isFullscreen = !isFullscreen
                                },
                                modifier = Modifier.testTag("pdf_fullscreen_toggle")
                            )
                            if (pageCount > 0) {
                                DropdownMenuItem(
                                    text = { Text(if (showPagePreviews) "Hide page previews" else "Show page previews") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.GridView,
                                            contentDescription = null,
                                            tint = if (showPagePreviews) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        showPagePreviews = !showPagePreviews
                                    },
                                    modifier = Modifier.testTag("pdf_previews_toggle")
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Ask AI about PDF") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.QuestionAnswer,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    if (isFullscreen) isFullscreen = false
                                    onAskAboutPdf(doc.title)
                                },
                                modifier = Modifier.testTag("pdf_ask_button")
                            )
                            DropdownMenuItem(
                                text = { Text(if (invertPages) "Switch to light paper" else "Switch to dark paper") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (invertPages) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                        contentDescription = null,
                                        tint = if (invertPages) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    invertPages = !invertPages
                                },
                                modifier = Modifier.testTag("pdf_invert_toggle")
                            )
                            DropdownMenuItem(
                                text = { Text(if (doc.isBookmarked) "Remove bookmark" else "Bookmark PDF") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (doc.isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = null,
                                        tint = if (doc.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onToggleBookmark()
                                },
                                modifier = Modifier.testTag("pdf_bookmark_button")
                            )
                            if (onDelete != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                DropdownMenuItem(
                                    text = { Text("Delete PDF", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        if (isFullscreen) isFullscreen = false
                                        onDelete()
                                    },
                                    modifier = Modifier.testTag("pdf_delete_button")
                                )
                            }
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { (progressPct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }
        }
    }

    val footerChrome: @Composable () -> Unit = {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isFullscreen) 0.96f else 1f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = if (isFullscreen) Modifier.fillMaxWidth().navigationBarsPadding() else Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val target = (currentPageIndex - 1).coerceAtLeast(0)
                            scope.launch { listState.animateScrollToItem(target) }
                        },
                        enabled = currentPageIndex > 0,
                        modifier = Modifier.testTag("pdf_prev_page")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous page")
                    }
                    Text(
                        text = "${currentPageIndex + 1} / $pageCount",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelLarge
                    )
                    IconButton(
                        onClick = {
                            val target = (currentPageIndex + 1).coerceAtMost(pageCount - 1)
                            scope.launch { listState.animateScrollToItem(target) }
                        },
                        enabled = currentPageIndex < pageCount - 1,
                        modifier = Modifier.testTag("pdf_next_page")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next page")
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { zoomScale = (zoomScale - 0.25f).coerceAtLeast(1f) },
                        enabled = zoomScale > 1.01f,
                        modifier = Modifier.testTag("pdf_zoom_out")
                    ) {
                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
                    }
                    Text(
                        text = "${(zoomScale * 100).roundToInt()}%",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium
                    )
                    IconButton(
                        onClick = { zoomScale = (zoomScale + 0.25f).coerceAtMost(2.5f) },
                        enabled = zoomScale < 2.49f,
                        modifier = Modifier.testTag("pdf_zoom_in")
                    ) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
                    }
                }
            }
        }
    }

    val viewportContent: @Composable (Modifier) -> Unit = { rowModifier ->
        Row(
            modifier = rowModifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        ) {
            if (showPagePreviews && session != null && pageCount > 0) {
                val activeSession = session!!
                Surface(
                    modifier = Modifier
                        .width(88.dp)
                        .fillMaxHeight(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    LazyColumn(
                        state = previewListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("pdf_page_preview_list"),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(count = pageCount, key = { "thumb_$it" }) { pageIndex ->
                            PdfPagePreviewItem(
                                session = activeSession,
                                pageIndex = pageIndex,
                                isSelected = pageIndex == currentPageIndex,
                                invertColors = invertPages,
                                onClick = {
                                    scope.launch { listState.animateScrollToItem(pageIndex) }
                                }
                            )
                        }
                    }
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(isFullscreen) {
                        if (isFullscreen) {
                            detectTapGestures(
                                onTap = { chromeVisible = !chromeVisible }
                            )
                        }
                    }
            ) {
                val containerWidthDp = maxWidth
                val hScroll = rememberScrollState()
                val renderWidthPx = with(density) {
                    (containerWidthDp.toPx() * zoomScale.coerceAtMost(2.0f)).roundToInt().coerceIn(540, 1440)
                }

                when {
                    isOpening -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    "Opening PDF locally…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    loadError != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyFieldState(
                                title = "Could not open PDF",
                                subtitle = loadError ?: "Unknown PDF error"
                            )
                        }
                    }
                    session != null && pageCount > 0 -> {
                        val activeSession = session!!
                        val scaledWidth = (containerWidthDp - 24.dp).coerceAtLeast(120.dp) * zoomScale
                        val scrollModifier = if (zoomScale > 1.02f) {
                            Modifier
                                .fillMaxSize()
                                .horizontalScroll(hScroll)
                        } else {
                            Modifier.fillMaxSize()
                        }
                        Box(modifier = scrollModifier) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .width(scaledWidth + 24.dp)
                                    .fillMaxSize(),
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(count = pageCount, key = { it }) { pageIndex ->
                                    PdfPageCard(
                                        session = activeSession,
                                        pageIndex = pageIndex,
                                        pageCount = pageCount,
                                        renderWidthPx = renderWidthPx,
                                        invertColors = invertPages
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            EmptyFieldState(
                                title = "Empty PDF document",
                                subtitle = "This file contains 0 renderable pages."
                            )
                        }
                    }
                }
            }
        }
    }

    if (isFullscreen) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .testTag("pdf_fullscreen_root")
        ) {
            viewportContent(Modifier.fillMaxSize())

            AnimatedVisibility(
                visible = chromeVisible,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                headerChrome()
            }

            if (pageCount > 0) {
                AnimatedVisibility(
                    visible = chromeVisible,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    footerChrome()
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            headerChrome()
            viewportContent(Modifier.weight(1f))
            if (pageCount > 0) {
                footerChrome()
            }
        }
    }
}

@Composable
private fun PdfPageCard(
    session: SafePdfSession,
    pageIndex: Int,
    pageCount: Int,
    renderWidthPx: Int,
    invertColors: Boolean
) {
    var bitmap by remember(session, pageIndex, renderWidthPx) { mutableStateOf<Bitmap?>(null) }
    var ratio by remember(session, pageIndex) { mutableFloatStateOf(0.72f) }

    LaunchedEffect(session, pageIndex, renderWidthPx) {
        ratio = session.getAspectRatio(pageIndex)
        bitmap = session.renderPage(pageIndex, renderWidthPx)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ratio),
        color = if (invertColors) MaterialTheme.colorScheme.surfaceContainer else androidx.compose.ui.graphics.Color.White,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val bmp = bitmap
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "PDF page ${pageIndex + 1} of $pageCount",
                    contentScale = ContentScale.FillWidth,
                    colorFilter = if (invertColors) InvertColorFilter else null,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                }
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.62f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "${pageIndex + 1}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun PdfPagePreviewItem(
    session: SafePdfSession,
    pageIndex: Int,
    isSelected: Boolean,
    invertColors: Boolean,
    onClick: () -> Unit
) {
    var thumbBitmap by remember(session, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var isLoadingThumb by remember(session, pageIndex) { mutableStateOf(true) }
    var ratio by remember(session, pageIndex) { mutableFloatStateOf(0.72f) }

    LaunchedEffect(session, pageIndex) {
        isLoadingThumb = true
        ratio = session.getAspectRatio(pageIndex)
        thumbBitmap = session.renderThumbnail(pageIndex, targetWidthPx = 192)
        isLoadingThumb = false
    }

    val shape = RoundedCornerShape(6.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .aspectRatio(ratio)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("pdf_preview_page_${pageIndex + 1}"),
        shape = shape,
        color = if (invertColors) MaterialTheme.colorScheme.surfaceContainer else androidx.compose.ui.graphics.Color.White,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val bmp = thumbBitmap
            when {
                bmp != null && !bmp.isRecycled -> {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Jump to page ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        colorFilter = if (invertColors) InvertColorFilter else null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                isLoadingThumb -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
                else -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "${pageIndex + 1}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = "${pageIndex + 1}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}
