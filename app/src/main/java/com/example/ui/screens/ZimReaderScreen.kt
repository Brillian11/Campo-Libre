package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.TtsPlaybackState
import com.example.core.ZimArchiveReader
import com.example.core.ZimArticleSummary
import com.example.core.ZimBlobContent
import com.example.core.ZimFtsProgress
import com.example.core.ZimFullTextIndex
import com.example.core.ZimHeaderInfo
import com.example.core.ZimRecentArticle
import com.example.core.ZimRecentHistoryStore
import com.example.ui.components.ZimArticleThumbnail
import com.example.ui.components.ZimPackageThumbnail
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ZIM_HOST = "zim.local"
private const val ZIM_ORIGIN = "https://$ZIM_HOST/"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ZimReaderScreen(
    packTitle: String,
    zimFilePath: String,
    isDark: Boolean,
    onClose: () -> Unit,
    onShowHeaderInfo: (ZimHeaderInfo) -> Unit,
    onSaveArticleText: (title: String, bodyText: String) -> Unit,
    onSpeakArticle: (title: String, bodyText: String, sourceKey: String) -> Unit = { _, _, _ -> },
    ttsState: TtsPlaybackState = TtsPlaybackState(),
    onAskAboutArticle: (title: String, excerpt: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    initialArticleEntryIndex: Int? = null,
    initialArticlePath: Pair<Char, String>? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var reader by remember(zimFilePath) { mutableStateOf<ZimArchiveReader?>(null) }
    var openError by remember(zimFilePath) { mutableStateOf<String?>(null) }
    var isOpening by remember(zimFilePath) { mutableStateOf(true) }

    var searchQuery by remember(zimFilePath) { mutableStateOf("") }
    var isShowingSearchResults by remember(zimFilePath) { mutableStateOf(false) }
    var isSearching by remember(zimFilePath) { mutableStateOf(false) }
    var searchResults by remember(zimFilePath) { mutableStateOf<List<ZimArticleSummary>>(emptyList()) }
    var browseArticles by remember(zimFilePath) { mutableStateOf<List<ZimArticleSummary>>(emptyList()) }
    var recentArticles by remember(zimFilePath) { mutableStateOf<List<ZimRecentArticle>>(emptyList()) }
    var ftsProgress by remember(zimFilePath) { mutableStateOf(ZimFtsProgress()) }
    var isIndexing by remember(zimFilePath) { mutableStateOf(false) }

    var currentContent by remember(zimFilePath) { mutableStateOf<ZimBlobContent?>(null) }
    var isLoadingPage by remember(zimFilePath) { mutableStateOf(false) }
    val pageHistory = remember(zimFilePath) { mutableStateListOf<ZimBlobContent>() }

    // Open directly to Recently Viewed + Browse list (or directly to a requested article from AI image cards).
    LaunchedEffect(zimFilePath, initialArticleEntryIndex, initialArticlePath) {
        isOpening = true
        openError = null
        val file = File(zimFilePath)
        recentArticles = ZimRecentHistoryStore.getRecents(context, zimFilePath)
        ftsProgress = ZimFullTextIndex.getProgress(context, file)
        val res = ZimArchiveReader.open(file)
        res.onSuccess { opened ->
            reader = opened
            isOpening = false
            browseArticles = opened.browseArticles(limit = 50)
            val target = when {
                initialArticleEntryIndex != null && initialArticleEntryIndex >= 0 ->
                    opened.readByIndex(initialArticleEntryIndex)
                initialArticlePath != null ->
                    opened.readByPath("${initialArticlePath.first}/${initialArticlePath.second}")
                else -> null
            }
            if (target != null) {
                currentContent = target
                recentArticles = ZimRecentHistoryStore.recordView(
                    context = context,
                    zimFilePath = zimFilePath,
                    entryIndex = initialArticleEntryIndex ?: -1,
                    namespace = target.namespace,
                    url = target.url,
                    title = target.title.ifBlank { target.url.replace('_', ' ') }
                )
            }
        }.onFailure { err ->
            isOpening = false
            openError = err.message ?: "Unable to open OpenZIM archive"
        }
    }

    // Build resumable full-text SQLite FTS4 index of article bodies in the background.
    LaunchedEffect(reader) {
        val active = reader ?: return@LaunchedEffect
        if (ftsProgress.isComplete) return@LaunchedEffect
        isIndexing = true
        try {
            ZimFullTextIndex.buildIndex(context, active) { prog ->
                ftsProgress = prog
            }
        } finally {
            isIndexing = false
        }
    }

    DisposableEffect(zimFilePath) {
        onDispose {
            reader?.close()
            reader = null
        }
    }

    fun recordRecent(content: ZimBlobContent, entryIndex: Int = -1) {
        scope.launch {
            recentArticles = ZimRecentHistoryStore.recordView(
                context = context,
                zimFilePath = zimFilePath,
                entryIndex = entryIndex,
                namespace = content.namespace,
                url = content.url,
                title = content.title.ifBlank { content.url.replace('_', ' ') }
            )
        }
    }

    fun navigateToIndex(entryIndex: Int) {
        val active = reader ?: return
        focusManager.clearFocus()
        scope.launch {
            isLoadingPage = true
            val next = active.readByIndex(entryIndex)
            isLoadingPage = false
            if (next != null) {
                currentContent?.let { curr ->
                    if (curr.namespace != next.namespace || curr.url != next.url) {
                        pageHistory.add(curr)
                    }
                }
                isShowingSearchResults = false
                searchQuery = ""
                searchResults = emptyList()
                currentContent = next
                recordRecent(next, entryIndex = entryIndex)
            }
        }
    }

    fun navigateToRecent(item: ZimRecentArticle) {
        val active = reader ?: return
        focusManager.clearFocus()
        scope.launch {
            isLoadingPage = true
            val next = (if (item.entryIndex >= 0) active.readByIndex(item.entryIndex) else null)
                ?: active.readByPath("${item.namespace}/${item.url}")
            isLoadingPage = false
            if (next != null) {
                currentContent?.let { curr ->
                    if (curr.namespace != next.namespace || curr.url != next.url) {
                        pageHistory.add(curr)
                    }
                }
                isShowingSearchResults = false
                searchQuery = ""
                searchResults = emptyList()
                currentContent = next
                recordRecent(next, entryIndex = item.entryIndex)
            }
        }
    }

    fun navigateToPath(path: String) {
        val active = reader ?: return
        val cleanPath = path.substringBefore('#')
        if (cleanPath.isBlank()) return
        focusManager.clearFocus()
        scope.launch {
            isLoadingPage = true
            val next = active.readByPath(cleanPath)
            isLoadingPage = false
            if (next != null && next.mimeType.startsWith("text/html", ignoreCase = true)) {
                val curr = currentContent
                if (curr != null && curr.namespace == next.namespace && curr.url == next.url) {
                    return@launch
                }
                curr?.let { pageHistory.add(it) }
                isShowingSearchResults = false
                currentContent = next
                recordRecent(next, entryIndex = -1)
            }
        }
    }

    fun openMainPage() {
        val active = reader ?: return
        focusManager.clearFocus()
        scope.launch {
            isLoadingPage = true
            val main = active.getMainPage()
            isLoadingPage = false
            if (main != null) {
                currentContent?.let { curr ->
                    if (curr.url != main.url || curr.namespace != main.namespace) pageHistory.add(curr)
                }
                isShowingSearchResults = false
                searchQuery = ""
                searchResults = emptyList()
                currentContent = main
                recordRecent(main, entryIndex = active.header.mainPageIndex.toInt())
            }
        }
    }

    suspend fun executeCombinedSearch(active: ZimArchiveReader, clean: String): List<ZimArticleSummary> {
        val titleHits = active.searchArticles(clean, limit = 30)
        val ftsHits = ZimFullTextIndex.search(context, File(zimFilePath), clean, limit = 40)
        val combined = LinkedHashMap<Int, ZimArticleSummary>()
        // 1) Title matches first (upgrading with body snippet if FTS also matched it)
        val ftsByIdx = ftsHits.associateBy { it.entryIndex }
        for (t in titleHits) {
            val fts = ftsByIdx[t.entryIndex]
            combined[t.entryIndex] = if (fts != null && fts.snippet.isNotBlank()) {
                t.copy(snippet = fts.snippet, matchKind = "TITLE")
            } else t
        }
        // 2) Exact in-article body matches next
        for (hit in ftsHits.filter { it.matchKind == "TITLE" || it.matchKind == "BODY" }) {
            if (!combined.containsKey(hit.entryIndex)) {
                combined[hit.entryIndex] = ZimArticleSummary(
                    entryIndex = hit.entryIndex,
                    namespace = hit.namespace,
                    url = hit.url,
                    title = hit.title,
                    mimeType = "text/html",
                    snippet = hit.snippet.takeIf { it.isNotBlank() },
                    matchKind = hit.matchKind
                )
            }
        }
        // 3) Fuzzy / near-match hits last (e.g. "sadam" -> "Saddam")
        for (hit in ftsHits.filter { it.matchKind == "FUZZY" }) {
            if (!combined.containsKey(hit.entryIndex)) {
                combined[hit.entryIndex] = ZimArticleSummary(
                    entryIndex = hit.entryIndex,
                    namespace = hit.namespace,
                    url = hit.url,
                    title = hit.title,
                    mimeType = "text/html",
                    snippet = hit.snippet.takeIf { it.isNotBlank() },
                    matchKind = "FUZZY"
                )
            }
        }
        return combined.values.toList()
    }

    fun performSearch() {
        val active = reader ?: return
        val clean = searchQuery.trim()
        if (clean.isEmpty()) {
            isShowingSearchResults = false
            searchResults = emptyList()
            currentContent = null
            pageHistory.clear()
            return
        }
        scope.launch {
            isSearching = true
            isShowingSearchResults = true
            currentContent = null
            pageHistory.clear()
            searchResults = executeCombinedSearch(active, clean)
            isSearching = false
        }
    }

    // Live debounced search as the user types (and auto-refresh while background index fills in).
    LaunchedEffect(searchQuery, reader, ftsProgress.indexedArticles) {
        val active = reader ?: return@LaunchedEffect
        val clean = searchQuery.trim()
        if (clean.length < 2) {
            if (clean.isEmpty()) {
                isShowingSearchResults = false
                searchResults = emptyList()
            }
            return@LaunchedEffect
        }
        if (!isShowingSearchResults) delay(240)
        isShowingSearchResults = true
        searchResults = executeCombinedSearch(active, clean)
    }

    fun handleBack() {
        focusManager.clearFocus()
        when {
            pageHistory.isNotEmpty() -> {
                currentContent = pageHistory.removeAt(pageHistory.lastIndex)
            }
            currentContent != null -> {
                currentContent = null
                isShowingSearchResults = false
                searchQuery = ""
                searchResults = emptyList()
            }
            isShowingSearchResults || searchQuery.isNotBlank() -> {
                searchQuery = ""
                isShowingSearchResults = false
                searchResults = emptyList()
            }
            else -> onClose()
        }
    }

    BackHandler(onBack = ::handleBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Reader top toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = ::handleBack,
                    modifier = Modifier.testTag("zim_reader_back")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Go back")
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentContent?.title?.takeIf { it.isNotBlank() } ?: packTitle,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            currentContent != null -> "$packTitle · Offline ZIM"
                            isShowingSearchResults -> "Search results · ${searchResults.size} found"
                            else -> {
                                val count = reader?.header?.articleCount?.toString() ?: "—"
                                "Offline OpenZIM · $count entries"
                            }
                        },
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = NomadTheme.colors.ok,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                var showZimMenu by remember { mutableStateOf(false) }
                Box {
                    IconButton(
                        onClick = { showZimMenu = true },
                        modifier = Modifier.testTag("zim_reader_more_menu")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Archive tools"
                        )
                    }
                    DropdownMenu(
                        expanded = showZimMenu,
                        onDismissRequest = { showZimMenu = false }
                    ) {
                        if (currentContent != null) {
                            val zimTtsKey = "zim_${packTitle}_${currentContent?.url ?: currentContent?.title ?: ""}"
                            val isZimActive = ttsState.isActive && ttsState.sourceKey == zimTtsKey
                            val isZimSpeaking = isZimActive && ttsState.isSpeaking
                            val isZimPaused = isZimActive && ttsState.isPaused
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        when {
                                            isZimSpeaking -> "Pause playback"
                                            isZimPaused -> "Resume playback"
                                            else -> "Listen offline"
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = when {
                                            isZimSpeaking -> Icons.Rounded.Pause
                                            isZimPaused -> Icons.Rounded.PlayArrow
                                            else -> Icons.AutoMirrored.Rounded.VolumeUp
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    showZimMenu = false
                                    val content = currentContent ?: return@DropdownMenuItem
                                    val htmlText = String(content.bytes, Charsets.UTF_8)
                                    val plainText = stripHtmlToReadableText(htmlText)
                                    if (plainText.isNotBlank()) {
                                        onSpeakArticle(content.title.ifBlank { packTitle }, plainText, zimTtsKey)
                                    }
                                },
                                modifier = Modifier.testTag("zim_reader_listen")
                            )
                            DropdownMenuItem(
                                text = { Text("Ask AI about article") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.QuestionAnswer,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showZimMenu = false
                                    val content = currentContent ?: return@DropdownMenuItem
                                    val htmlText = String(content.bytes, Charsets.UTF_8)
                                    val plainText = stripHtmlToReadableText(htmlText)
                                    onAskAboutArticle(content.title.ifBlank { packTitle }, plainText)
                                },
                                modifier = Modifier.testTag("zim_reader_ask")
                            )
                            DropdownMenuItem(
                                text = { Text("Save article to Notes") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkAdd,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    showZimMenu = false
                                    val content = currentContent ?: return@DropdownMenuItem
                                    val htmlText = String(content.bytes, Charsets.UTF_8)
                                    val plainText = stripHtmlToReadableText(htmlText)
                                    if (plainText.isNotBlank()) {
                                        onSaveArticleText(content.title.ifBlank { packTitle }, plainText)
                                    }
                                },
                                modifier = Modifier.testTag("zim_reader_save_note")
                            )
                            DropdownMenuItem(
                                text = { Text("Main page") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Home,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showZimMenu = false
                                    openMainPage()
                                },
                                modifier = Modifier.testTag("zim_reader_main_page")
                            )
                            DropdownMenuItem(
                                text = { Text("Recent articles") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.History,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    focusManager.clearFocus()
                                    showZimMenu = false
                                    currentContent = null
                                    pageHistory.clear()
                                    isShowingSearchResults = false
                                    searchQuery = ""
                                    searchResults = emptyList()
                                },
                                modifier = Modifier.testTag("zim_reader_recents_home")
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        reader?.header?.let { hdr ->
                            DropdownMenuItem(
                                text = { Text("Archive info") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showZimMenu = false
                                    onShowHeaderInfo(hdr)
                                },
                                modifier = Modifier.testTag("zim_reader_info")
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Exit archive") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showZimMenu = false
                                onClose()
                            },
                            modifier = Modifier.testTag("zim_reader_close")
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Search bar inside the ZIM file
        if (reader != null) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    if (it.isBlank()) {
                        isShowingSearchResults = false
                        searchResults = emptyList()
                    }
                },
                placeholder = {
                    Text(
                        "Search articles inside $packTitle…",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            searchQuery = ""
                            isShowingSearchResults = false
                            searchResults = emptyList()
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { performSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("zim_reader_search_input"),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )

            // Compact background indexing status strip (hides automatically when finished)
            if (isIndexing && !ftsProgress.isComplete) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { ftsProgress.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp)),
                        color = NomadTheme.colors.ok
                    )
                    Text(
                        text = if (ftsProgress.totalClusters > 0) {
                            "Indexing article text… ${(ftsProgress.fraction * 100).toInt()}% (${ftsProgress.indexedArticles} articles)"
                        } else {
                            "Preparing full-text article index…"
                        },
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        when {
            isOpening -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("Opening offline archive…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            openError != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = openError ?: "Could not open ZIM archive.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            isLoadingPage || isSearching -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            currentContent != null -> {
                val activePage = currentContent!!
                val activeReader = reader
                val baseUrl = "$ZIM_ORIGIN${activePage.namespace}/${activePage.url}"
                val themedHtml = remember(activePage, isDark) {
                    val raw = String(activePage.bytes, Charsets.UTF_8)
                    val bg = if (isDark) "#111612" else "#FAF7F0"
                    val fg = if (isDark) "#ECEEE9" else "#1E221E"
                    val link = if (isDark) "#9EC4A0" else "#8E5E12"
                    val style = """
                        <style>
                          body { background:$bg !important; color:$fg !important; font-family: Georgia, serif; line-height:1.58; padding:14px 16px 40px 16px; margin:0; max-width:780px; }
                          a { color:$link !important; }
                          img { max-width:100%; height:auto; border-radius:6px; }
                          table { display:block; overflow-x:auto; max-width:100%; border-collapse:collapse; }
                        </style>
                    """.trimIndent()
                    if (raw.contains("</head>", ignoreCase = true)) {
                        raw.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$style</head>")
                    } else {
                        "<!DOCTYPE html><html><head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">$style</head><body>$raw</body></html>"
                    }
                }
                val lastLoadedKey = remember { mutableStateOf("") }
                val loadKey = "$baseUrl|$isDark"

                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("zim_reader_webview"),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.blockNetworkLoads = true
                            settings.cacheMode = WebSettings.LOAD_NO_CACHE
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = false
                            setBackgroundColor(if (isDark) 0xFF111612.toInt() else 0xFFFAF7F0.toInt())
                        }
                    },
                    update = { webView ->
                        webView.setBackgroundColor(if (isDark) 0xFF111612.toInt() else 0xFFFAF7F0.toInt())
                        webView.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val url = request?.url ?: return true
                                if (url.host == ZIM_HOST) {
                                    val path = url.encodedPath.orEmpty()
                                    if (path.isNotBlank()) {
                                        navigateToPath(path)
                                    }
                                }
                                return true
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val url = request?.url ?: return null
                                if (url.host != ZIM_HOST || activeReader == null) return null
                                val path = url.encodedPath.orEmpty()
                                val blob = runBlocking { activeReader.readByPath(path) } ?: return null
                                val cleanMime = blob.mimeType.substringBefore(';').ifBlank { "application/octet-stream" }
                                return WebResourceResponse(cleanMime, "UTF-8", ByteArrayInputStream(blob.bytes))
                            }
                        }
                        if (lastLoadedKey.value != loadKey) {
                            lastLoadedKey.value = loadKey
                            webView.loadDataWithBaseURL(baseUrl, themedHtml, "text/html", "UTF-8", null)
                        }
                    }
                )
            }
            isShowingSearchResults -> {
                if (searchResults.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            Text(
                                text = "No matches for \"$searchQuery\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isIndexing && !ftsProgress.isComplete) {
                                Text(
                                    text = "Still scanning article bodies (${(ftsProgress.fraction * 100).toInt()}%) — results will appear automatically.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(searchResults, key = { it.entryIndex }) { item ->
                            ZimArticleListCard(
                                reader = reader,
                                zimFilePath = zimFilePath,
                                entryIndex = item.entryIndex,
                                namespace = item.namespace,
                                url = item.url,
                                title = item.title,
                                subtitle = item.url,
                                snippet = item.snippet,
                                highlightQuery = searchQuery.trim(),
                                matchBadge = when (item.matchKind) {
                                    "BODY" -> "In article"
                                    "FUZZY" -> "Near match"
                                    else -> null
                                },
                                onClick = { navigateToIndex(item.entryIndex) }
                            )
                        }
                    }
                }
            }
            else -> {
                // Default ZIM Home: Package card + Most Recently Viewed (with thumbnails) + Browse Articles (with thumbnails)
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "zim_pack_home_card") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, NomadTheme.colors.ok.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ZimPackageThumbnail(
                                    title = packTitle,
                                    zimFilePath = zimFilePath,
                                    size = 54.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = packTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${reader?.header?.articleCount ?: 0} entries · 100% offline",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NomadTheme.colors.ok
                                    )
                                }
                                Button(
                                    onClick = ::openMainPage,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("zim_open_main_page")
                                ) {
                                    Text("Main", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    if (recentArticles.isNotEmpty()) {
                        item(key = "zim_recents_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, start = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "RECENTLY VIEWED (${recentArticles.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            ZimRecentHistoryStore.clearForZim(context, zimFilePath)
                                            recentArticles = emptyList()
                                        }
                                    }
                                ) {
                                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        items(recentArticles, key = { "recent_${it.namespace}_${it.url}" }) { item ->
                            ZimArticleListCard(
                                reader = reader,
                                zimFilePath = zimFilePath,
                                entryIndex = item.entryIndex,
                                namespace = item.namespace,
                                url = item.url,
                                title = item.title,
                                subtitle = formatRelativeTime(item.viewedAtMs),
                                onClick = { navigateToRecent(item) }
                            )
                        }
                    }

                    if (browseArticles.isNotEmpty()) {
                        item(key = "zim_browse_header") {
                            Text(
                                text = "BROWSE ARTICLES",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp, start = 2.dp)
                            )
                        }
                        items(browseArticles, key = { "browse_${it.entryIndex}" }) { item ->
                            ZimArticleListCard(
                                reader = reader,
                                zimFilePath = zimFilePath,
                                entryIndex = item.entryIndex,
                                namespace = item.namespace,
                                url = item.url,
                                title = item.title,
                                subtitle = item.url,
                                onClick = { navigateToIndex(item.entryIndex) }
                            )
                        }
                    } else if (recentArticles.isEmpty()) {
                        item(key = "zim_empty_browse") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No readable HTML articles found.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun ZimArticleListCard(
    reader: ZimArchiveReader?,
    zimFilePath: String,
    entryIndex: Int,
    namespace: Char,
    url: String,
    title: String,
    subtitle: String,
    snippet: String? = null,
    highlightQuery: String = "",
    matchBadge: String? = null,
    onClick: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val highlightedSnippet = remember(snippet, highlightQuery, primaryColor) {
        if (snippet.isNullOrBlank()) null
        else highlightTerms(snippet, highlightQuery, primaryColor)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .testTag("zim_article_${entryIndex}_${url.take(12)}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ZimArticleThumbnail(
                reader = reader,
                zimFilePath = zimFilePath,
                entryIndex = entryIndex,
                namespace = namespace,
                url = url,
                title = title,
                size = 52.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (matchBadge != null) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = matchBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (highlightedSnippet != null) {
                    Spacer(Modifier.size(3.dp))
                    Text(
                        text = highlightedSnippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Spacer(Modifier.size(2.dp))
                    Text(
                        text = subtitle,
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

private fun highlightTerms(text: String, query: String, color: androidx.compose.ui.graphics.Color): AnnotatedString {
    val terms = query.lowercase()
        .split(Regex("[^a-z0-9\\u00C0-\\u024F]+"))
        .filter { it.length >= 2 }
        .distinct()
    if (terms.isEmpty()) return AnnotatedString(text)
    val pattern = Regex(terms.joinToString("|") { Regex.escape(it) }, RegexOption.IGNORE_CASE)
    return buildAnnotatedString {
        var cursor = 0
        for (match in pattern.findAll(text)) {
            if (match.range.first > cursor) append(text.substring(cursor, match.range.first))
            pushStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold))
            append(match.value)
            pop()
            cursor = match.range.last + 1
        }
        if (cursor < text.length) append(text.substring(cursor))
    }
}

private fun formatRelativeTime(timestampMs: Long): String {
    val diff = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val sec = diff / 1000L
    val min = sec / 60L
    val hr = min / 60L
    val days = hr / 24L
    return when {
        sec < 60L -> "Viewed just now"
        min < 60L -> "Viewed ${min}m ago"
        hr < 24L -> "Viewed ${hr}h ago"
        days == 1L -> "Viewed yesterday"
        days < 7L -> "Viewed ${days}d ago"
        else -> "Viewed ${SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))}"
    }
}

private fun stripHtmlToReadableText(html: String): String {
    return html
        .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("</(p|div|h[1-6]|li|tr|br)\\s*>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]+>"), " ")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace(Regex("[ \\t]+"), " ")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
        .take(24000)
}
