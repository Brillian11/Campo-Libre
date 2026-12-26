package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BookFormat
import com.example.core.HardwareSnapshot
import com.example.core.LoadedModelState
import com.example.core.LocalAppStrings
import com.example.core.RemoteServerInfo
import com.example.core.RemoteSharedDoc
import com.example.core.RemoteSharedPack
import com.example.core.ScannedBookCandidate
import com.example.core.TtsPlaybackState
import com.example.data.FieldGuideLanguages
import com.example.data.db.ArticleHighlightEntity
import com.example.data.db.BenchmarkResultEntity
import com.example.data.db.DocumentChunkEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.PackEntryEntity
import com.example.ui.components.EmptyFieldState
import com.example.ui.components.LibraryBenchmarkAdvisorSheet
import com.example.ui.components.LibraryDocThumbnail
import com.example.ui.components.LibraryReaderPane
import com.example.ui.components.LicenseBadge
import com.example.ui.components.PdfReaderPane
import com.example.ui.components.StatusTag
import com.example.ui.components.ZimPackageThumbnail
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import com.example.ui.theme.ReadingSerifFamily
import java.io.File

private val LibraryFilters = listOf("All", "Shared", "Books & PDF", "Wikipedia", "ZIM Packs", "Field Guide", "Clippings")

private val UploadMimeTypes = arrayOf(
    "application/pdf",
    "application/epub+zip",
    "text/plain",
    "text/markdown",
    "text/html",
    "*/*"
)

private val DeletableSourceKinds = setOf("USER_IMPORT", "USER_PDF", "USER_EPUB", "LAN_SHARED")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    docs: List<KnowledgeDocEntity>,
    packs: List<PackEntryEntity> = emptyList(),
    highlights: List<ArticleHighlightEntity>,
    selectedDocId: Long?,
    selectedChunks: List<DocumentChunkEntity>,
    scannedBooks: List<ScannedBookCandidate> = emptyList(),
    showScanBooksSheet: Boolean = false,
    isDark: Boolean,
    searchText: String = "",
    uploadDocNonce: Int = 0,
    scanFolderNonce: Int = 0,
    scanAppStorageNonce: Int = 0,
    inspectZimNonce: Int = 0,
    onSelectDoc: (Long?) -> Unit,
    onToggleBookmark: (KnowledgeDocEntity) -> Unit,
    onDeleteDoc: (KnowledgeDocEntity) -> Unit,
    onImportDocuments: (List<Uri>) -> Unit,
    onScanBooksFolder: (Uri) -> Unit = {},
    onScanAppStorage: () -> Unit = {},
    onImportScannedBooks: (List<ScannedBookCandidate>) -> Unit = {},
    onDismissScanSheet: () -> Unit = {},
    onInspectZimUri: (Uri) -> Unit,
    onOpenZimPack: (PackEntryEntity) -> Unit = {},
    onBrowseDownloads: () -> Unit = {},
    onSaveHighlight: (KnowledgeDocEntity, String, String, String) -> Unit,
    onDeleteHighlight: (ArticleHighlightEntity) -> Unit,
    onUpdateProgress: (Long, Int) -> Unit,
    onSendPassageToAsk: (String) -> Unit,
    connectedPeer: RemoteServerInfo? = null,
    remoteSharedDocs: List<RemoteSharedDoc> = emptyList(),
    remoteSharedPacks: List<RemoteSharedPack> = emptyList(),
    savingRemoteZimId: String? = null,
    remoteZimDownloadPct: Int = 0,
    onOpenRemoteDoc: (RemoteSharedDoc) -> Unit = {},
    onSaveRemoteDoc: (RemoteSharedDoc) -> Unit = {},
    onOpenRemoteZimPack: (RemoteSharedPack) -> Unit = {},
    onSaveRemoteZimPack: (RemoteSharedPack) -> Unit = {},
    onDisconnectPeer: () -> Unit = {},
    onSpeakText: (title: String, text: String, sourceKey: String) -> Unit = { _, _, _ -> },
    ttsState: TtsPlaybackState = TtsPlaybackState(),
    onAskAboutContext: (title: String, excerpt: String) -> Unit = { _, _ -> },
    guideLanguageCode: String = "en",
    onSelectGuideLanguage: (String) -> Unit = {},
    onPdfFullscreenChange: (Boolean) -> Unit = {},
    hardware: HardwareSnapshot? = null,
    benchmarks: List<BenchmarkResultEntity> = emptyList(),
    loadedModel: LoadedModelState? = null,
    isBenchmarkBusy: Boolean = false,
    onRefreshHardware: () -> Unit = {},
    onRunBenchmarks: () -> Unit = {},
    onRunLlmThreadBenchmark: () -> Unit = {},
    onBrowseAiModels: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeFilter by rememberSaveable { mutableStateOf("All") }
    var showBenchmarkSheet by remember { mutableStateOf(false) }

    val multiDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onImportDocuments(uris)
    }

    val folderScanPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) onScanBooksFolder(treeUri)
    }

    val zimPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onInspectZimUri(uri)
    }

    androidx.compose.runtime.LaunchedEffect(uploadDocNonce) {
        if (uploadDocNonce > 0) multiDocPicker.launch(UploadMimeTypes)
    }
    androidx.compose.runtime.LaunchedEffect(scanFolderNonce) {
        if (scanFolderNonce > 0) folderScanPicker.launch(null)
    }
    androidx.compose.runtime.LaunchedEffect(scanAppStorageNonce) {
        if (scanAppStorageNonce > 0) onScanAppStorage()
    }
    androidx.compose.runtime.LaunchedEffect(inspectZimNonce) {
        if (inspectZimNonce > 0) zimPicker.launch(arrayOf("*/*"))
    }

    val downloadedZimPacks = remember(packs, searchText, activeFilter) {
        if (activeFilter !in listOf("All", "Wikipedia", "ZIM Packs")) emptyList()
        else packs.filter { pack ->
            val path = pack.localFilePath
            val isRealZim = pack.kind in setOf("ZIM", "KOLIBRI") && !path.isNullOrBlank() && File(path).exists()
            if (!isRealZim) return@filter false
            val matchesFilter = when (activeFilter) {
                "Wikipedia" -> pack.name.contains("wiki", ignoreCase = true) ||
                    pack.summary.contains("wiki", ignoreCase = true) ||
                    pack.sourceKey?.contains("wiki", ignoreCase = true) == true
                else -> true
            }
            val matchesSearch = searchText.isBlank() ||
                pack.name.contains(searchText, ignoreCase = true) ||
                pack.summary.contains(searchText, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    val filteredRemoteDocs = remember(remoteSharedDocs, searchText, activeFilter) {
        if (activeFilter !in listOf("All", "Shared")) emptyList()
        else remoteSharedDocs.filter { rd ->
            searchText.isBlank() ||
                rd.title.contains(searchText, ignoreCase = true) ||
                rd.category.contains(searchText, ignoreCase = true) ||
                rd.hostName.contains(searchText, ignoreCase = true)
        }
    }

    val filteredRemotePacks = remember(remoteSharedPacks, searchText, activeFilter) {
        if (activeFilter !in listOf("All", "Shared", "ZIM Packs")) emptyList()
        else remoteSharedPacks.filter { rp ->
            searchText.isBlank() ||
                rp.title.contains(searchText, ignoreCase = true) ||
                rp.summary.contains(searchText, ignoreCase = true) ||
                rp.hostName.contains(searchText, ignoreCase = true)
        }
    }

    val filteredDocs = remember(docs, searchText, activeFilter) {
        if (activeFilter == "Clippings" || activeFilter == "ZIM Packs") emptyList()
        else docs.filter { doc ->
            val isShared = doc.sourceKind == "LAN_SHARED" || doc.license.startsWith("Shared ·")
            val matchCategory = when (activeFilter) {
                "All" -> true
                "Shared" -> isShared
                "Books & PDF" -> doc.sourceKind in DeletableSourceKinds &&
                    doc.sourceKind != "LAN_SHARED" &&
                    !doc.category.equals("Wikipedia", ignoreCase = true)
                "Wikipedia" -> doc.category.equals("Wikipedia", ignoreCase = true)
                "Field Guide" -> doc.sourceKind == "FIELD_GUIDE" ||
                    doc.category.equals("Field Guide", ignoreCase = true)
                else -> doc.category.equals(activeFilter, ignoreCase = true)
            }
            val matchSearch = searchText.isBlank() ||
                doc.title.contains(searchText, ignoreCase = true) ||
                doc.category.contains(searchText, ignoreCase = true) ||
                doc.license.contains(searchText, ignoreCase = true)
            matchCategory && matchSearch
        }
    }

    val filteredHighlights = remember(highlights, searchText, activeFilter) {
        if (activeFilter != "Clippings") emptyList()
        else highlights.filter { hl ->
            searchText.isBlank() ||
                hl.docTitle.contains(searchText, ignoreCase = true) ||
                hl.excerpt.contains(searchText, ignoreCase = true) ||
                hl.note.contains(searchText, ignoreCase = true)
        }
    }

    val activeDoc = remember(docs, selectedDocId) {
        docs.firstOrNull { it.id == selectedDocId }
    }
    val aiModelGuideDoc = remember(docs) {
        docs.firstOrNull {
            it.sourceKind == "FIELD_GUIDE" &&
                FieldGuideLanguages.findGuideKeyByTitle(it.title) == "ai_model_guide"
        }
    }

    androidx.compose.runtime.LaunchedEffect(activeDoc?.id, activeDoc?.sourceKind) {
        if (activeDoc?.sourceKind != "USER_PDF") {
            onPdfFullscreenChange(false)
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onPdfFullscreenChange(false) }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWide = maxWidth >= 700.dp

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                LibraryListPane(
                    docs = filteredDocs,
                    zimPacks = downloadedZimPacks,
                    highlights = filteredHighlights,
                    highlightTotal = highlights.size,
                    selectedDocId = selectedDocId,
                    activeFilter = activeFilter,
                    onFilterChange = { activeFilter = it },
                    onSelectDoc = { onSelectDoc(it.id) },
                    onOpenZimPack = onOpenZimPack,
                    onBrowseDownloads = onBrowseDownloads,
                    onOpenHighlightDoc = { onSelectDoc(it.documentId) },
                    onDeleteHighlight = onDeleteHighlight,
                    onSendPassageToAsk = onSendPassageToAsk,
                    onUploadClick = { multiDocPicker.launch(UploadMimeTypes) },
                    onScanFolderClick = { folderScanPicker.launch(null) },
                    connectedPeer = connectedPeer,
                    remoteSharedDocs = filteredRemoteDocs,
                    remoteSharedPacks = filteredRemotePacks,
                    savingRemoteZimId = savingRemoteZimId,
                    remoteZimDownloadPct = remoteZimDownloadPct,
                    onOpenRemoteDoc = onOpenRemoteDoc,
                    onSaveRemoteDoc = onSaveRemoteDoc,
                    onOpenRemoteZimPack = onOpenRemoteZimPack,
                    onSaveRemoteZimPack = onSaveRemoteZimPack,
                    onDisconnectPeer = onDisconnectPeer,
                    onOpenBenchmarkSheet = { showBenchmarkSheet = true },
                    modifier = Modifier
                        .width(360.dp)
                        .fillMaxHeight()
                )
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (activeDoc != null) {
                    LibraryActiveDocViewer(
                        doc = activeDoc,
                        allDocs = docs,
                        chunks = selectedChunks,
                        isDark = isDark,
                        showBack = false,
                        onBack = {},
                        onToggleBookmark = { onToggleBookmark(activeDoc) },
                        onDelete = if (activeDoc.sourceKind in DeletableSourceKinds) {
                            { onDeleteDoc(activeDoc) }
                        } else null,
                        onSelectRelatedDoc = { onSelectDoc(it) },
                        onSaveHighlight = { heading, excerpt, note ->
                            onSaveHighlight(activeDoc, heading, excerpt, note)
                        },
                        onUpdateProgress = { pct -> onUpdateProgress(activeDoc.id, pct) },
                        onSendPassageToAsk = onSendPassageToAsk,
                        onSpeakText = onSpeakText,
                        ttsState = ttsState,
                        onAskAboutPdf = { title ->
                            onAskAboutContext(title, selectedChunks.firstOrNull()?.content.orEmpty())
                        },
                        guideLanguageCode = guideLanguageCode,
                        onSelectGuideLanguage = onSelectGuideLanguage,
                        onPdfFullscreenChange = onPdfFullscreenChange,
                        hardware = hardware,
                        benchmarks = benchmarks,
                        loadedModel = loadedModel,
                        isBenchmarkBusy = isBenchmarkBusy,
                        onRefreshHardware = onRefreshHardware,
                        onRunBenchmarks = onRunBenchmarks,
                        onRunLlmThreadBenchmark = onRunLlmThreadBenchmark,
                        onBrowseAiModels = onBrowseAiModels,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyFieldState(
                            title = "Select a Book or Guide",
                            subtitle = "Upload PDF/EPUB files, scan a folder for ebooks, or open a saved offline guide."
                        )
                    }
                }
            }
        } else {
            if (activeDoc != null) {
                BackHandler { onSelectDoc(null) }
                LibraryActiveDocViewer(
                    doc = activeDoc,
                    allDocs = docs,
                    chunks = selectedChunks,
                    isDark = isDark,
                    showBack = true,
                    onBack = { onSelectDoc(null) },
                    onToggleBookmark = { onToggleBookmark(activeDoc) },
                    onDelete = if (activeDoc.sourceKind in DeletableSourceKinds) {
                        { onDeleteDoc(activeDoc) }
                    } else null,
                    onSelectRelatedDoc = { onSelectDoc(it) },
                    onSaveHighlight = { heading, excerpt, note ->
                        onSaveHighlight(activeDoc, heading, excerpt, note)
                    },
                    onUpdateProgress = { pct -> onUpdateProgress(activeDoc.id, pct) },
                    onSendPassageToAsk = onSendPassageToAsk,
                    onSpeakText = onSpeakText,
                    ttsState = ttsState,
                    onAskAboutPdf = { title ->
                        onAskAboutContext(title, selectedChunks.firstOrNull()?.content.orEmpty())
                    },
                    guideLanguageCode = guideLanguageCode,
                    onSelectGuideLanguage = onSelectGuideLanguage,
                    onPdfFullscreenChange = onPdfFullscreenChange,
                    hardware = hardware,
                    benchmarks = benchmarks,
                    loadedModel = loadedModel,
                    isBenchmarkBusy = isBenchmarkBusy,
                    onRefreshHardware = onRefreshHardware,
                    onRunBenchmarks = onRunBenchmarks,
                    onRunLlmThreadBenchmark = onRunLlmThreadBenchmark,
                    onBrowseAiModels = onBrowseAiModels,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LibraryListPane(
                    docs = filteredDocs,
                    zimPacks = downloadedZimPacks,
                    highlights = filteredHighlights,
                    highlightTotal = highlights.size,
                    selectedDocId = selectedDocId,
                    activeFilter = activeFilter,
                    onFilterChange = { activeFilter = it },
                    onSelectDoc = { onSelectDoc(it.id) },
                    onOpenZimPack = onOpenZimPack,
                    onBrowseDownloads = onBrowseDownloads,
                    onOpenHighlightDoc = { onSelectDoc(it.documentId) },
                    onDeleteHighlight = onDeleteHighlight,
                    onSendPassageToAsk = onSendPassageToAsk,
                    onUploadClick = { multiDocPicker.launch(UploadMimeTypes) },
                    onScanFolderClick = { folderScanPicker.launch(null) },
                    connectedPeer = connectedPeer,
                    remoteSharedDocs = filteredRemoteDocs,
                    remoteSharedPacks = filteredRemotePacks,
                    savingRemoteZimId = savingRemoteZimId,
                    remoteZimDownloadPct = remoteZimDownloadPct,
                    onOpenRemoteDoc = onOpenRemoteDoc,
                    onSaveRemoteDoc = onSaveRemoteDoc,
                    onOpenRemoteZimPack = onOpenRemoteZimPack,
                    onSaveRemoteZimPack = onSaveRemoteZimPack,
                    onDisconnectPeer = onDisconnectPeer,
                    onOpenBenchmarkSheet = { showBenchmarkSheet = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showScanBooksSheet && scannedBooks.isNotEmpty()) {
        ScanBooksResultSheet(
            candidates = scannedBooks,
            onDismiss = onDismissScanSheet,
            onImportSelected = onImportScannedBooks
        )
    }

    if (showBenchmarkSheet) {
        LibraryBenchmarkAdvisorSheet(
            hardware = hardware,
            benchmarks = benchmarks,
            loadedModel = loadedModel,
            isBusy = isBenchmarkBusy,
            onRefreshHardware = onRefreshHardware,
            onRunBenchmarks = onRunBenchmarks,
            onRunLlmThreadBenchmark = onRunLlmThreadBenchmark,
            onBrowseAiModels = onBrowseAiModels,
            onOpenGuide = { aiModelGuideDoc?.let { onSelectDoc(it.id) } },
            onDismiss = { showBenchmarkSheet = false }
        )
    }
}

@Composable
private fun LibraryActiveDocViewer(
    doc: KnowledgeDocEntity,
    allDocs: List<KnowledgeDocEntity>,
    chunks: List<DocumentChunkEntity>,
    isDark: Boolean,
    showBack: Boolean,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onDelete: (() -> Unit)?,
    onSelectRelatedDoc: (Long) -> Unit,
    onSaveHighlight: (String, String, String) -> Unit,
    onUpdateProgress: (Int) -> Unit,
    onSendPassageToAsk: (String) -> Unit,
    onSpeakText: (String, String, String) -> Unit = { _, _, _ -> },
    ttsState: TtsPlaybackState = TtsPlaybackState(),
    onAskAboutPdf: (String) -> Unit = {},
    guideLanguageCode: String = "en",
    onSelectGuideLanguage: (String) -> Unit = {},
    onPdfFullscreenChange: (Boolean) -> Unit = {},
    hardware: HardwareSnapshot? = null,
    benchmarks: List<BenchmarkResultEntity> = emptyList(),
    loadedModel: LoadedModelState? = null,
    isBenchmarkBusy: Boolean = false,
    onRefreshHardware: () -> Unit = {},
    onRunBenchmarks: () -> Unit = {},
    onRunLlmThreadBenchmark: () -> Unit = {},
    onBrowseAiModels: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (doc.sourceKind == "USER_PDF") {
        PdfReaderPane(
            doc = doc,
            isDark = isDark,
            showBack = showBack,
            onBack = onBack,
            onToggleBookmark = onToggleBookmark,
            onDelete = onDelete,
            onUpdateProgress = onUpdateProgress,
            onAskAboutPdf = onAskAboutPdf,
            onFullscreenChange = onPdfFullscreenChange,
            modifier = modifier
        )
    } else {
        LibraryReaderPane(
            doc = doc,
            allDocs = allDocs,
            chunks = chunks,
            isDark = isDark,
            showBack = showBack,
            onBack = onBack,
            onToggleBookmark = onToggleBookmark,
            onDelete = onDelete,
            onSelectRelatedDoc = onSelectRelatedDoc,
            onSaveHighlight = onSaveHighlight,
            onUpdateProgress = onUpdateProgress,
            onSendPassageToAsk = onSendPassageToAsk,
            onSpeakText = onSpeakText,
            ttsState = ttsState,
            guideLanguageCode = guideLanguageCode,
            onSelectGuideLanguage = onSelectGuideLanguage,
            hardware = hardware,
            benchmarks = benchmarks,
            loadedModel = loadedModel,
            isBenchmarkBusy = isBenchmarkBusy,
            onRefreshHardware = onRefreshHardware,
            onRunBenchmarks = onRunBenchmarks,
            onRunLlmThreadBenchmark = onRunLlmThreadBenchmark,
            onBrowseAiModels = onBrowseAiModels,
            modifier = modifier
        )
    }
}

@Composable
private fun LibraryListPane(
    docs: List<KnowledgeDocEntity>,
    zimPacks: List<PackEntryEntity>,
    highlights: List<ArticleHighlightEntity>,
    highlightTotal: Int,
    selectedDocId: Long?,
    activeFilter: String,
    onFilterChange: (String) -> Unit,
    onSelectDoc: (KnowledgeDocEntity) -> Unit,
    onOpenZimPack: (PackEntryEntity) -> Unit,
    onBrowseDownloads: () -> Unit,
    onOpenHighlightDoc: (ArticleHighlightEntity) -> Unit,
    onDeleteHighlight: (ArticleHighlightEntity) -> Unit,
    onSendPassageToAsk: (String) -> Unit,
    onUploadClick: () -> Unit,
    onScanFolderClick: () -> Unit,
    connectedPeer: RemoteServerInfo? = null,
    remoteSharedDocs: List<RemoteSharedDoc> = emptyList(),
    remoteSharedPacks: List<RemoteSharedPack> = emptyList(),
    savingRemoteZimId: String? = null,
    remoteZimDownloadPct: Int = 0,
    onOpenRemoteDoc: (RemoteSharedDoc) -> Unit = {},
    onSaveRemoteDoc: (RemoteSharedDoc) -> Unit = {},
    onOpenRemoteZimPack: (RemoteSharedPack) -> Unit = {},
    onSaveRemoteZimPack: (RemoteSharedPack) -> Unit = {},
    onDisconnectPeer: () -> Unit = {},
    onOpenBenchmarkSheet: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val s = LocalAppStrings.current
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LibraryFilters.size) { index ->
                    val filter = LibraryFilters[index]
                    val localized = s.libraryFilters.getOrElse(index) { filter }
                    val selected = filter == activeFilter
                    val displayLabel = if (filter == "Clippings" && highlightTotal > 0) "$localized ($highlightTotal)" else localized
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onFilterChange(filter) }
                            .testTag("library_filter_${filter.lowercase().replace(' ', '_').replace("&", "and")}"),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (activeFilter == "Clippings") {
            if (highlights.isEmpty()) {
                EmptyFieldState(
                    title = "No field clippings yet",
                    subtitle = "Open any guide or EPUB book and tap Clip on a passage to save it with a note."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(highlights, key = { it.id }) { hl ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onOpenHighlightDoc(hl) },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, NomadTheme.colors.ok.copy(alpha = 0.4f)),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${hl.docTitle} · ${hl.heading}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onDeleteHighlight(hl) }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete clipping",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = hl.excerpt,
                                    fontFamily = ReadingSerifFamily,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (hl.note.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "Note: ${hl.note}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NomadTheme.colors.ok,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onSendPassageToAsk(hl.heading) },
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.QuestionAnswer,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            "Cite & Ask",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (docs.isEmpty() && zimPacks.isEmpty() && remoteSharedDocs.isEmpty() && remoteSharedPacks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EmptyFieldState(
                    title = when (activeFilter) {
                        "Wikipedia" -> "No Wikipedia packs saved yet"
                        "Books & PDF" -> "No PDF or EPUB books yet"
                        else -> "No matching documents"
                    },
                    subtitle = when (activeFilter) {
                        "Wikipedia", "ZIM Packs" ->
                            "Download a Wikipedia or Kiwix .zim pack in Store, or save individual articles offline."
                        "Books & PDF" ->
                            "Upload local PDF or EPUB books, or tap Scan to find ebooks inside a folder on your device."
                        else ->
                            "Upload PDF, EPUB, .txt, .md, or .html files for offline reading."
                    }
                )
                if (activeFilter in listOf("All", "Wikipedia", "ZIM Packs")) {
                    Button(
                        onClick = onBrowseDownloads,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("library_download_packs_button")
                    ) {
                        Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Browse Store Packs")
                    }
                } else if (activeFilter == "Books & PDF") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onUploadClick, shape = RoundedCornerShape(10.dp)) {
                            Text("Upload Books")
                        }
                        OutlinedButton(onClick = onScanFolderClick, shape = RoundedCornerShape(10.dp)) {
                            Text("Scan Folder")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (connectedPeer != null) {
                    item(key = "connected_peer_banner") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = NomadTheme.colors.okContainer,
                            border = BorderStroke(1.dp, NomadTheme.colors.ok.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Wifi,
                                    contentDescription = null,
                                    tint = NomadTheme.colors.ok,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Connected · ${connectedPeer.serverName}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${remoteSharedDocs.size + remoteSharedPacks.size} shared items on Wi-Fi",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = onDisconnectPeer) {
                                    Text("Disconnect", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                if (remoteSharedDocs.isNotEmpty()) {
                    item(key = "remote_shared_header") {
                        Text(
                            text = "SHARED ON WI-FI (${remoteSharedDocs.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    items(remoteSharedDocs, key = { "remote_${it.id}_${it.hostName}" }) { rdoc ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onOpenRemoteDoc(rdoc) }
                                .testTag("library_remote_doc_${rdoc.id}"),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(width = 56.dp, height = 76.dp)) {
                                    Surface(
                                        modifier = Modifier.fillMaxSize(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = when (rdoc.sourceKind) {
                                                    "USER_PDF" -> "PDF"
                                                    "USER_EPUB" -> "EPUB"
                                                    else -> rdoc.category.take(4).uppercase()
                                                },
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    // Small shared icon on bottom-left corner of the content
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(2.dp)
                                            .size(20.dp),
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surfaceContainer)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = "Shared from ${rdoc.hostName}",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${rdoc.category.uppercase()} · ${rdoc.hostName.uppercase()}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = rdoc.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${rdoc.license} · ${formatByteLabel(rdoc.byteSize)}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onSaveRemoteDoc(rdoc) },
                                    modifier = Modifier.testTag("library_save_remote_${rdoc.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "Save to Library",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
                if (remoteSharedPacks.isNotEmpty()) {
                    item(key = "remote_zim_packs_header") {
                        Text(
                            text = "SHARED OPENZIM PACKS (${remoteSharedPacks.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(remoteSharedPacks, key = { "remote_pack_${it.id}_${it.hostName}" }) { rpack ->
                        val isSavingThis = savingRemoteZimId == rpack.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onOpenRemoteZimPack(rpack) }
                                .testTag("library_remote_pack_${rpack.id}"),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(width = 56.dp, height = 76.dp)) {
                                    Surface(
                                        modifier = Modifier.fillMaxSize(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "ZIM",
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = NomadTheme.colors.ok
                                            )
                                        }
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(2.dp)
                                            .size(20.dp),
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surfaceContainer)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = "Shared from ${rpack.hostName}",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "OPENZIM · ${rpack.hostName.uppercase()}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = rpack.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatByteLabel(rpack.byteSize)} · Tap to browse over Wi-Fi",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onOpenRemoteZimPack(rpack) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.testTag("browse_remote_zim_${rpack.id}")
                                    ) {
                                        Text("Browse", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Button(
                                        onClick = { onSaveRemoteZimPack(rpack) },
                                        enabled = savingRemoteZimId == null,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.testTag("save_remote_zim_${rpack.id}")
                                    ) {
                                        if (isSavingThis) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(12.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("$remoteZimDownloadPct%", style = MaterialTheme.typography.labelSmall)
                                        } else {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Save", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (zimPacks.isNotEmpty()) {
                    item(key = "downloaded_zim_header") {
                        Text(
                            text = "DOWNLOADED OFFLINE PACKS (${zimPacks.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    items(zimPacks, key = { "zim_${it.id}" }) { pack ->
                        val sizeLabel = if (pack.sizeMb >= 1024) "%.2f GB".format(pack.sizeMb / 1024f) else "${pack.sizeMb} MB"
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onOpenZimPack(pack) }
                                .testTag("library_zim_card_${pack.id}"),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, NomadTheme.colors.ok.copy(alpha = 0.55f)),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (pack.kind == "KOLIBRI") "KOLIBRI CHANNEL · $sizeLabel" else "OPENZIM PACK · $sizeLabel",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NomadTheme.colors.ok
                                    )
                                    StatusTag("DOWNLOADED", NomadTheme.colors.ok, NomadTheme.colors.okContainer)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    if (pack.kind == "KOLIBRI") {
                                        com.example.ui.store.KolibriChannelThumbnail(
                                            title = pack.name,
                                            thumbnailUrl = null,
                                            size = 54.dp
                                        )
                                    } else {
                                        ZimPackageThumbnail(
                                            title = pack.name,
                                            zimFilePath = pack.localFilePath,
                                            size = 54.dp
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = pack.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = pack.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LicenseBadge(label = pack.license)
                                    Button(
                                        onClick = { onOpenZimPack(pack) },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("library_open_zim_${pack.id}")
                                    ) {
                                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                    if (docs.isNotEmpty()) {
                        item(key = "library_docs_header") {
                            Text(
                                text = "BOOKS, PDFS & GUIDES (${docs.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
                items(docs, key = { it.id }) { doc ->
                    val isSelected = doc.id == selectedDocId
                    val isPdf = doc.sourceKind == "USER_PDF"
                    val isEpub = doc.sourceKind == "USER_EPUB"
                    val accentColor = when {
                        isPdf -> MaterialTheme.colorScheme.error
                        isEpub -> NomadTheme.colors.ok
                        doc.sourceKind == "USER_IMPORT" -> NomadTheme.colors.info
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onSelectDoc(doc) }
                            .testTag("library_doc_card_${doc.id}"),
                        color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isSharedLocal = doc.sourceKind == "LAN_SHARED" || doc.license.startsWith("Shared ·")
                            Box {
                                LibraryDocThumbnail(
                                    doc = doc,
                                    width = 56.dp,
                                    height = 76.dp
                                )
                                if (isSharedLocal) {
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(2.dp)
                                            .size(20.dp),
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surfaceContainer)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = "Shared content",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = when {
                                            isPdf -> "PDF DOCUMENT"
                                            isEpub -> "EPUB EBOOK"
                                            else -> doc.category.uppercase()
                                        },
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentColor
                                    )
                                    if (doc.isBookmarked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bookmark,
                                            contentDescription = "Bookmarked",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (doc.readProgressPct > 0) {
                                    LinearProgressIndicator(
                                        progress = { (doc.readProgressPct / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = NomadTheme.colors.ok,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LicenseBadge(label = doc.license)
                                    Text(
                                        text = "${if (doc.readProgressPct > 0) "${doc.readProgressPct}% · " else ""}${formatByteLabel(doc.byteSize)}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (doc.sourceKind == "FIELD_GUIDE" &&
                                    FieldGuideLanguages.findGuideKeyByTitle(doc.title) == "ai_model_guide"
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        OutlinedButton(
                                            onClick = onOpenBenchmarkSheet,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("library_ai_guide_benchmark_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Speed,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Benchmark", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScanBooksResultSheet(
    candidates: List<ScannedBookCandidate>,
    onDismiss: () -> Unit,
    onImportSelected: (List<ScannedBookCandidate>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedMap = remember(candidates) {
        mutableStateMapOf<String, Boolean>().apply {
            candidates.forEach { put(it.id, true) }
        }
    }
    val selectedCount = candidates.count { selectedMap[it.id] == true }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Found ${candidates.size} book${if (candidates.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        "Select PDF or EPUB files to add to your offline Library",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = {
                        val selectAll = selectedCount < candidates.size
                        candidates.forEach { selectedMap[it.id] = selectAll }
                    }
                ) {
                    Text(if (selectedCount < candidates.size) "All" else "None")
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(candidates, key = { it.id }) { item ->
                    val checked = selectedMap[item.id] == true
                    val isPdf = item.format == BookFormat.PDF
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedMap[item.id] = !checked },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { selectedMap[item.id] = it }
                            )
                            Icon(
                                imageVector = if (isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.MenuBook,
                                contentDescription = null,
                                tint = if (isPdf) MaterialTheme.colorScheme.error else NomadTheme.colors.ok,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.format.label} · ${item.sourceFolder} · ${formatByteLabel(item.sizeBytes)}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onImportSelected(candidates.filter { selectedMap[it.id] == true })
                    },
                    enabled = selectedCount > 0,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("confirm_scan_import_button")
                ) {
                    Text("Import $selectedCount")
                }
            }
        }
    }
}

private fun formatByteLabel(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024f * 1024f))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024f)
    bytes > 0L -> "$bytes B"
    else -> "Unknown"
}
