package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.WebAsset
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.core.KolibriArchiveReader
import com.example.core.KolibriContentNode
import com.example.core.KolibriFileAsset
import com.example.core.KolibriFolderProgress
import com.example.core.KolibriFolderSummary
import com.example.core.formatKolibriBytes
import com.example.ui.components.StatusTag
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.io.File

private sealed interface KolibriOpenTarget {
    data class HtmlApp(val title: String, val indexFile: File) : KolibriOpenTarget
    data class MediaPlayer(val title: String, val mediaFile: File, val isAudio: Boolean) : KolibriOpenTarget
    data class ImagePreview(val title: String, val imageFile: File) : KolibriOpenTarget
}

@Composable
fun KolibriReaderScreen(
    packTitle: String,
    dbFilePath: String,
    onClose: () -> Unit,
    onOpenDocumentFile: (file: File, title: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var stack by remember(dbFilePath) { mutableStateOf(listOf<Pair<String?, String>>(null to packTitle)) }
    var searchQuery by remember(dbFilePath) { mutableStateOf("") }
    var nodes by remember(dbFilePath) { mutableStateOf<List<KolibriContentNode>>(emptyList()) }
    var loading by remember(dbFilePath) { mutableStateOf(true) }
    var loadError by remember(dbFilePath) { mutableStateOf<String?>(null) }

    var activeAssetTitle by remember { mutableStateOf<String?>(null) }
    var activeDownloadProgress by remember { mutableFloatStateOf(0f) }
    var activeOpenTarget by remember { mutableStateOf<KolibriOpenTarget?>(null) }
    var cacheTick by remember { mutableIntStateOf(0) }

    // Recursive folder download state
    var inspectingTopicId by remember(dbFilePath) { mutableStateOf<String?>(null) }
    var pendingFolderConfirm by remember(dbFilePath) { mutableStateOf<Pair<String, KolibriFolderSummary>?>(null) }
    var folderDownloadJob by remember(dbFilePath) { mutableStateOf<Job?>(null) }
    var activeFolderTopicId by remember(dbFilePath) { mutableStateOf<String?>(null) }
    var activeFolderTitle by remember(dbFilePath) { mutableStateOf<String?>(null) }
    var folderProgress by remember(dbFilePath) { mutableStateOf<KolibriFolderProgress?>(null) }
    var folderStatusMap by remember(dbFilePath) { mutableStateOf<Map<String, Pair<Int, Int>>>(emptyMap()) }

    val currentFolderId = stack.last().first
    val isSearching = searchQuery.trim().isNotEmpty()

    BackHandler(enabled = activeOpenTarget != null || stack.size > 1 || isSearching) {
        when {
            activeOpenTarget != null -> activeOpenTarget = null
            isSearching -> searchQuery = ""
            stack.size > 1 -> stack = stack.dropLast(1)
        }
    }

    LaunchedEffect(dbFilePath, currentFolderId, searchQuery) {
        loading = true
        loadError = null
        val q = searchQuery.trim()
        if (q.isNotEmpty()) {
            val res = KolibriArchiveReader.searchNodes(dbFilePath, q, limit = 75)
            res.onSuccess { list ->
                nodes = list
            }.onFailure { err ->
                loadError = err.localizedMessage ?: "Failed to search Kolibri channel"
            }
        } else {
            val res = KolibriArchiveReader.listChildren(dbFilePath, currentFolderId)
            res.onSuccess { (_, list) ->
                nodes = list
            }.onFailure { err ->
                loadError = err.localizedMessage ?: "Failed to open Kolibri channel database"
            }
        }
        loading = false
    }

    fun openNode(node: KolibriContentNode) {
        if (node.isTopic) {
            searchQuery = ""
            stack = stack + (node.id to node.title)
            return
        }
        scope.launch {
            activeAssetTitle = node.title
            activeDownloadProgress = 0f
            val filesRes = KolibriArchiveReader.resolvePrimaryFiles(dbFilePath, node.id)
            val assets = filesRes.getOrNull().orEmpty()
            val primary = assets.firstOrNull { asset ->
                asset.extension.lowercase() in setOf(
                    "pdf", "epub", "zip", "h5p", "mp4", "webm", "mkv",
                    "mp3", "ogg", "m4a", "wav", "png", "jpg", "jpeg", "webp", "gif", "txt", "md", "html"
                )
            } ?: assets.firstOrNull()

            if (primary == null) {
                activeAssetTitle = null
                Toast.makeText(context, "No openable file attached to \"${node.title}\"", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val dlRes = KolibriArchiveReader.downloadNodeAsset(context, primary) { pct ->
                activeDownloadProgress = pct
            }
            activeAssetTitle = null
            val localFile = dlRes.getOrElse { err ->
                Toast.makeText(
                    context,
                    "Download failed: ${err.localizedMessage ?: "offline"}",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            cacheTick++

            val ext = primary.extension.lowercase()
            when {
                ext == "pdf" || ext == "epub" -> {
                    onOpenDocumentFile(localFile, node.title)
                }
                ext == "zip" || ext == "h5p" -> {
                    val htmlRes = KolibriArchiveReader.extractHtml5Package(context, localFile, primary.localFileId)
                    htmlRes.onSuccess { indexFile ->
                        activeOpenTarget = KolibriOpenTarget.HtmlApp(node.title, indexFile)
                    }.onFailure { err ->
                        Toast.makeText(context, "Could not unpack HTML5 app: ${err.message}", Toast.LENGTH_LONG).show()
                    }
                }
                ext == "html" || ext == "htm" -> {
                    activeOpenTarget = KolibriOpenTarget.HtmlApp(node.title, localFile)
                }
                ext in setOf("mp4", "webm", "mkv", "3gp") -> {
                    activeOpenTarget = KolibriOpenTarget.MediaPlayer(node.title, localFile, isAudio = false)
                }
                ext in setOf("mp3", "ogg", "m4a", "wav", "aac") -> {
                    activeOpenTarget = KolibriOpenTarget.MediaPlayer(node.title, localFile, isAudio = true)
                }
                ext in setOf("png", "jpg", "jpeg", "webp", "gif") -> {
                    activeOpenTarget = KolibriOpenTarget.ImagePreview(node.title, localFile)
                }
                else -> {
                    openKolibriFileExternally(context, localFile, ext, node.title)
                }
            }
        }
    }

    fun requestFolderDownload(topicId: String, topicTitle: String) {
        if (folderDownloadJob?.isActive == true) {
            Toast.makeText(context, "A folder download is already running", Toast.LENGTH_SHORT).show()
            return
        }
        if (inspectingTopicId != null) return
        inspectingTopicId = topicId
        scope.launch {
            val res = KolibriArchiveReader.inspectFolderAssets(context, dbFilePath, topicId)
            inspectingTopicId = null
            res.onSuccess { summary ->
                folderStatusMap = folderStatusMap + (topicId to (summary.cachedFiles to summary.totalFiles))
                if (summary.totalFiles == 0) {
                    Toast.makeText(context, "No downloadable files found in \"$topicTitle\"", Toast.LENGTH_SHORT).show()
                } else {
                    pendingFolderConfirm = topicTitle to summary
                }
            }.onFailure { err ->
                Toast.makeText(context, "Could not inspect folder: ${err.localizedMessage ?: "error"}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun startFolderDownload(topicTitle: String, summary: KolibriFolderSummary) {
        pendingFolderConfirm = null
        activeFolderTopicId = summary.topicId
        activeFolderTitle = topicTitle
        folderProgress = KolibriFolderProgress(
            doneFiles = summary.cachedFiles,
            totalFiles = summary.totalFiles,
            failedFiles = 0,
            currentTitle = "Starting…",
            downloadedBytes = (summary.totalBytes - summary.remainingBytes).coerceAtLeast(0L),
            totalBytes = summary.totalBytes
        )
        folderDownloadJob = scope.launch {
            try {
                val result = KolibriArchiveReader.downloadFolderAssets(context, summary.items) { p ->
                    folderProgress = p
                }
                cacheTick++
                val cachedNow = result.skippedCachedCount + result.downloadedCount
                folderStatusMap = folderStatusMap + (summary.topicId to (cachedNow to summary.totalFiles))
                val msg = if (result.failedCount > 0) {
                    "Downloaded ${result.downloadedCount} items (${result.failedCount} failed)"
                } else {
                    "Folder \"$topicTitle\" ready offline (${cachedNow} items)"
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            } catch (_: CancellationException) {
                cacheTick++
                Toast.makeText(context, "Folder download cancelled — saved items kept", Toast.LENGTH_SHORT).show()
            } finally {
                activeFolderTopicId = null
                activeFolderTitle = null
                folderProgress = null
                folderDownloadJob = null
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = {
                    if (stack.size > 1) stack = stack.dropLast(1)
                    else onClose()
                },
                modifier = Modifier.testTag("kolibri_reader_back")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stack.last().second,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (stack.size > 1) "$packTitle · Kolibri Channel" else "Kolibri Offline Channel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (currentFolderId != null && !isSearching) {
                val curInspecting = inspectingTopicId == currentFolderId
                val curDownloading = activeFolderTopicId == currentFolderId
                IconButton(
                    onClick = { requestFolderDownload(currentFolderId, stack.last().second) },
                    enabled = !curInspecting && !curDownloading && activeFolderTopicId == null,
                    modifier = Modifier.testTag("kolibri_download_current_folder")
                ) {
                    if (curInspecting || curDownloading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = "Download entire folder")
                    }
                }
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("kolibri_reader_close")
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close Kolibri channel")
            }
        }

        // In-channel search input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search topics, videos, PDFs inside channel…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { }),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("kolibri_search_input")
        )

        // Breadcrumb trail
        if (stack.size > 1 && !isSearching) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(stack.size) { index ->
                    val (_, label) = stack[index]
                    val isLast = index == stack.lastIndex
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                if (!isLast) stack = stack.take(index + 1)
                            },
                            enabled = !isLast,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isLast) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!isLast) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (activeAssetTitle != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Fetching \"${activeAssetTitle}\" for offline playback…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeDownloadProgress > 0f) {
                        LinearProgressIndicator(
                            progress = { activeDownloadProgress },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp))
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)))
                    }
                }
            }
        }

        if (activeFolderTitle != null && folderProgress != null) {
            val fp = folderProgress!!
            Surface(
                color = Color(0xFFAB47BC).copy(alpha = 0.14f),
                border = BorderStroke(0.9.dp, Color(0xFFAB47BC).copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Downloading folder: $activeFolderTitle",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${fp.doneFiles}/${fp.totalFiles} files · ${fp.currentTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { folderDownloadJob?.cancel() },
                            modifier = Modifier.testTag("kolibri_cancel_folder_download")
                        ) {
                            Text("Cancel")
                        }
                    }
                    LinearProgressIndicator(
                        progress = { fp.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = Color(0xFFAB47BC)
                    )
                    val byteText = if (fp.totalBytes > 0L) {
                        "${formatKolibriBytes(fp.downloadedBytes)} / ${formatKolibriBytes(fp.totalBytes)}"
                    } else {
                        "${(fp.fraction * 100).toInt()}%"
                    }
                    Text(
                        text = buildString {
                            append(byteText)
                            if (fp.failedFiles > 0) append(" · ${fp.failedFiles} failed")
                        },
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when {
            loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        Text("Reading Kolibri database…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            loadError != null -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = loadError ?: "Unable to read database",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            nodes.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.LocalLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = if (isSearching) "No matching items in this channel." else "This folder has no openable items.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(nodes, key = { it.id }) { node ->
                        val cached = remember(node.primaryLocalFileId, node.primaryExt, cacheTick) {
                            val lid = node.primaryLocalFileId
                            val ext = node.primaryExt
                            if (!lid.isNullOrBlank() && !ext.isNullOrBlank()) {
                                KolibriArchiveReader.isAssetCached(
                                    context,
                                    KolibriFileAsset(lid, ext, node.primarySizeBytes, "", "")
                                )
                            } else false
                        }
                        KolibriNodeCard(
                            node = node,
                            isCachedOffline = cached,
                            folderCacheStatus = if (node.isTopic) folderStatusMap[node.id] else null,
                            isInspectingFolder = node.isTopic && inspectingTopicId == node.id,
                            isDownloadingFolder = node.isTopic && activeFolderTopicId == node.id,
                            folderDownloadBusy = activeFolderTopicId != null,
                            onDownloadFolder = { requestFolderDownload(node.id, node.title) },
                            onClick = { openNode(node) }
                        )
                    }
                }
            }
        }
    }

    pendingFolderConfirm?.let { (folderTitle, summary) ->
        val allCached = summary.remainingFiles == 0
        AlertDialog(
            onDismissRequest = { pendingFolderConfirm = null },
            title = {
                Text(
                    text = if (allCached) "Folder Already Offline" else "Download \"$folderTitle\"?",
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = buildString {
                            append("${summary.totalFiles} lessons inside this folder")
                            if (summary.cachedFiles > 0) {
                                append(" (${summary.cachedFiles} already cached offline).")
                            } else {
                                append(".")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!allCached) {
                        Text(
                            text = "Estimated download: ${formatKolibriBytes(summary.remainingBytes)} (${summary.remainingFiles} files).",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (summary.remainingBytes >= 1_073_741_824L) {
                            Text(
                                text = "This is a large folder. Consider opening a subfolder first if storage or bandwidth is limited.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NomadTheme.colors.warn
                            )
                        }
                    }
                    if (summary.truncated) {
                        Text(
                            text = "Showing the first ${summary.totalFiles} files in this large folder tree.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                if (allCached) {
                    Button(onClick = { pendingFolderConfirm = null }) {
                        Text("OK")
                    }
                } else {
                    Button(
                        onClick = { startFolderDownload(folderTitle, summary) },
                        modifier = Modifier.testTag("kolibri_confirm_folder_download")
                    ) {
                        Text(if (summary.cachedFiles > 0) "Download Remaining" else "Download Folder")
                    }
                }
            },
            dismissButton = {
                if (!allCached) {
                    TextButton(onClick = { pendingFolderConfirm = null }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    activeOpenTarget?.let { target ->
        when (target) {
            is KolibriOpenTarget.HtmlApp -> KolibriHtmlDialog(
                title = target.title,
                indexFile = target.indexFile,
                onDismiss = { activeOpenTarget = null }
            )
            is KolibriOpenTarget.MediaPlayer -> KolibriMediaDialog(
                title = target.title,
                mediaFile = target.mediaFile,
                isAudio = target.isAudio,
                onDismiss = { activeOpenTarget = null }
            )
            is KolibriOpenTarget.ImagePreview -> KolibriImageDialog(
                title = target.title,
                imageFile = target.imageFile,
                onDismiss = { activeOpenTarget = null }
            )
        }
    }
}

@Composable
private fun KolibriNodeCard(
    node: KolibriContentNode,
    isCachedOffline: Boolean,
    folderCacheStatus: Pair<Int, Int>? = null,
    isInspectingFolder: Boolean = false,
    isDownloadingFolder: Boolean = false,
    folderDownloadBusy: Boolean = false,
    onDownloadFolder: () -> Unit = {},
    onClick: () -> Unit
) {
    val icon: ImageVector = when {
        node.isTopic -> Icons.Outlined.Folder
        node.kind.equals("video", true) || node.primaryExt in setOf("mp4", "webm", "mkv") -> Icons.Outlined.Movie
        node.kind.equals("audio", true) || node.primaryExt in setOf("mp3", "ogg", "m4a", "wav") -> Icons.Outlined.AudioFile
        node.kind.equals("html5", true) || node.kind.equals("exercise", true) || node.primaryExt in setOf("zip", "h5p", "html") -> Icons.Outlined.WebAsset
        node.primaryExt in setOf("png", "jpg", "jpeg", "webp") -> Icons.Outlined.Image
        else -> Icons.Outlined.Description
    }
    val iconTint = if (node.isTopic) Color(0xFFAB47BC) else MaterialTheme.colorScheme.primary

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("kolibri_node_${node.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = iconTint.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = node.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (node.description.isNotBlank()) {
                    Text(
                        text = node.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (node.isTopic) {
                        StatusTag(
                            label = if (node.childCount > 0) "${node.childCount} ITEMS" else "FOLDER",
                            toneColor = Color(0xFFAB47BC),
                            containerColor = Color(0xFFAB47BC).copy(alpha = 0.12f)
                        )
                        if (folderCacheStatus != null && folderCacheStatus.second > 0) {
                            val (cachedN, totalN) = folderCacheStatus
                            val fullyCached = cachedN >= totalN
                            if (fullyCached || cachedN > 0) {
                                StatusTag(
                                    label = if (fullyCached) "OFFLINE READY" else "$cachedN/$totalN CACHED",
                                    toneColor = if (fullyCached) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary,
                                    containerColor = if (fullyCached) NomadTheme.colors.okContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                )
                            }
                        }
                    } else {
                        val badge = buildString {
                            append((node.primaryExt ?: node.kind).uppercase())
                            if (node.sizeLabel.isNotBlank()) append(" · ${node.sizeLabel}")
                        }
                        StatusTag(
                            label = badge,
                            toneColor = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        )
                        if (isCachedOffline) {
                            StatusTag(
                                label = "OFFLINE READY",
                                toneColor = NomadTheme.colors.ok,
                                containerColor = NomadTheme.colors.okContainer
                            )
                        }
                    }
                }
            }
            if (node.isTopic) {
                val isFullyCached = folderCacheStatus != null && folderCacheStatus.second > 0 && folderCacheStatus.first >= folderCacheStatus.second
                IconButton(
                    onClick = onDownloadFolder,
                    enabled = !isInspectingFolder && !isDownloadingFolder && !folderDownloadBusy,
                    modifier = Modifier.testTag("kolibri_download_folder_${node.id}")
                ) {
                    when {
                        isInspectingFolder || isDownloadingFolder -> CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        isFullyCached -> Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Folder downloaded offline",
                            tint = NomadTheme.colors.ok,
                            modifier = Modifier.size(20.dp)
                        )
                        else -> Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download folder ${node.title}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Open folder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = if (isCachedOffline) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                    contentDescription = "Open resource",
                    tint = if (isCachedOffline) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun KolibriHtmlDialog(
    title: String,
    indexFile: File,
    onDismiss: () -> Unit
) {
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
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close interactive app")
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider()
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = true
                            @Suppress("DEPRECATION")
                            settings.allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            settings.allowUniversalAccessFromFileURLs = false
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val scheme = request?.url?.scheme?.lowercase()
                                    if (scheme == "http" || scheme == "https") {
                                        return WebResourceResponse(
                                            "text/plain",
                                            "utf-8",
                                            ByteArrayInputStream(ByteArray(0))
                                        )
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }
                            }
                            loadUrl(Uri.fromFile(indexFile).toString())
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun KolibriMediaDialog(
    title: String,
    mediaFile: File,
    isAudio: Boolean,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = Color.Black
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close player", tint = Color.White)
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().height(if (isAudio) 160.dp else 340.dp),
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(Uri.fromFile(mediaFile))
                                setOnPreparedListener { mp ->
                                    mp.start()
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun KolibriImageDialog(
    title: String,
    imageFile: File,
    onDismiss: () -> Unit
) {
    val bmp = remember(imageFile.absolutePath) {
        runCatching { BitmapFactory.decodeFile(imageFile.absolutePath)?.asImageBitmap() }.getOrNull()
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = Color.Black
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close image", tint = Color.White)
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(12.dp)
                        )
                    } else {
                        Text("Unable to decode image", color = Color.White)
                    }
                }
            }
        }
    }
}

private fun openKolibriFileExternally(context: Context, file: File, ext: String, title: String) {
    runCatching {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val mime = when (ext) {
            "txt", "md", "csv" -> "text/plain"
            "pdf" -> "application/pdf"
            "epub" -> "application/epub+zip"
            else -> "*/*"
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Open $title"))
    }.onFailure {
        Toast.makeText(context, "Saved offline to ${file.name}", Toast.LENGTH_LONG).show()
    }
}
