package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.core.HardwareSnapshot
import com.example.core.LoadedModelState
import com.example.core.TtsPlaybackState
import com.example.data.FieldGuideLanguages
import com.example.data.db.BenchmarkResultEntity
import com.example.data.db.DocumentChunkEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import com.example.ui.theme.ReadingSerifFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryReaderPane(
    doc: KnowledgeDocEntity,
    allDocs: List<KnowledgeDocEntity>,
    chunks: List<DocumentChunkEntity>,
    isDark: Boolean,
    showBack: Boolean,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onDelete: (() -> Unit)?,
    onSelectRelatedDoc: (Long) -> Unit,
    onSaveHighlight: (heading: String, excerpt: String, note: String) -> Unit,
    onUpdateProgress: (Int) -> Unit,
    onSendPassageToAsk: (String) -> Unit,
    onSpeakText: (title: String, text: String, sourceKey: String) -> Unit = { _, _, _ -> },
    ttsState: TtsPlaybackState = TtsPlaybackState(),
    guideLanguageCode: String = "en",
    onSelectGuideLanguage: (String) -> Unit = {},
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
    var useWebView by remember(doc.id) { mutableStateOf(false) }
    var showFindBar by remember(doc.id) { mutableStateOf(false) }
    var showChaptersDialog by remember(doc.id) { mutableStateOf(false) }
    var showMoreMenu by remember(doc.id) { mutableStateOf(false) }
    var showLanguageSubmenu by remember(doc.id) { mutableStateOf(false) }
    var findQuery by remember(doc.id) { mutableStateOf("") }
    var chunkToClip by remember { mutableStateOf<DocumentChunkEntity?>(null) }
    var activeFigure by remember(doc.id) { mutableStateOf<FieldFigureSpec?>(null) }
    val activeLangOption = remember(doc.sourceKind, guideLanguageCode) {
        FieldGuideLanguages.optionFor(if (doc.sourceKind == "FIELD_GUIDE") guideLanguageCode else "en")
    }
    val isAiModelGuide = remember(doc.title, doc.sourceKind) {
        doc.sourceKind == "FIELD_GUIDE" && FieldGuideLanguages.findGuideKeyByTitle(doc.title) == "ai_model_guide"
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val scrollProgress by remember(chunks.size) {
        derivedStateOf {
            if (chunks.isEmpty()) 0
            else {
                val lastVisible = (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) + 1
                ((lastVisible.toFloat() / chunks.size.coerceAtLeast(1)) * 100f).toInt().coerceIn(0, 100)
            }
        }
    }

    LaunchedEffect(doc.id, scrollProgress, useWebView) {
        if (!useWebView && scrollProgress > doc.readProgressPct) {
            onUpdateProgress(scrollProgress)
        }
    }

    val matchCount = remember(chunks, findQuery) {
        val q = findQuery.trim()
        if (q.length < 2) 0
        else chunks.sumOf { chunk ->
            Regex(Regex.escape(q), RegexOption.IGNORE_CASE).findAll("${chunk.heading} ${chunk.content}").count()
        }
    }

    val relatedDocs = remember(doc.id, allDocs) {
        allDocs.filter { it.id != doc.id }
            .sortedByDescending { other ->
                val sameCategory = if (other.category == doc.category) 2 else 0
                val sharedWord = other.title.lowercase().split(' ')
                    .count { it.length >= 4 && doc.title.lowercase().contains(it) }
                sameCategory + sharedWord
            }
            .take(3)
    }

    Column(modifier = modifier) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBack) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("reader_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to library list")
                        }
                    } else {
                        Spacer(Modifier.width(8.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append("${doc.category} · ${doc.license} · ${maxOf(doc.readProgressPct, scrollProgress)}% read")
                                if (doc.sourceKind == "FIELD_GUIDE") {
                                    append(" · ${activeLangOption.shortBadge}")
                                }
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
                            onClick = {
                                showLanguageSubmenu = false
                                showMoreMenu = true
                            },
                            modifier = Modifier.testTag("reader_more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Document tools and language",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = {
                                showMoreMenu = false
                                showLanguageSubmenu = false
                            }
                        ) {
                            if (!showLanguageSubmenu) {
                                val docTtsKey = "doc_${doc.id}"
                                val isDocTtsActive = ttsState.isActive && ttsState.sourceKey == docTtsKey
                                val isDocSpeaking = isDocTtsActive && ttsState.isSpeaking
                                val isDocPaused = isDocTtsActive && ttsState.isPaused
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            when {
                                                isDocSpeaking -> "Pause listening"
                                                isDocPaused -> "Resume listening"
                                                else -> "Listen offline"
                                            }
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when {
                                                isDocSpeaking -> Icons.Rounded.Pause
                                                isDocPaused -> Icons.Rounded.PlayArrow
                                                else -> Icons.AutoMirrored.Rounded.VolumeUp
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        val speechText = chunks.joinToString("\n\n") { "${it.heading}. ${it.content}" }
                                        if (speechText.isNotBlank()) onSpeakText(doc.title, speechText, docTtsKey)
                                    },
                                    modifier = Modifier.testTag("reader_listen_button")
                                )
                                DropdownMenuItem(
                                    text = { Text("Ask AI about document") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.QuestionAnswer,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        val promptTopic = chunks.firstOrNull()?.let { "${doc.title}: ${it.heading}" } ?: doc.title
                                        onSendPassageToAsk(promptTopic)
                                    },
                                    modifier = Modifier.testTag("reader_ask_doc_button")
                                )
                                if (chunks.size >= 3) {
                                    DropdownMenuItem(
                                        text = { Text("Chapters & sections") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            showChaptersDialog = true
                                        },
                                        modifier = Modifier.testTag("reader_chapters_button")
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(if (showFindBar) "Hide find bar" else "Find in article") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.FindInPage,
                                            contentDescription = null,
                                            tint = if (showFindBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        showFindBar = !showFindBar
                                    },
                                    modifier = Modifier.testTag("reader_find_button")
                                )
                                DropdownMenuItem(
                                    text = { Text(if (useWebView) "Switch to serif reader" else "Switch to sandboxed HTML") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (useWebView) Icons.Rounded.MenuBook else Icons.Rounded.Html,
                                            contentDescription = null,
                                            tint = if (useWebView) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        useWebView = !useWebView
                                    },
                                    modifier = Modifier.testTag("reader_mode_toggle")
                                )
                                DropdownMenuItem(
                                    text = { Text(if (doc.isBookmarked) "Remove bookmark" else "Bookmark article") },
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
                                    modifier = Modifier.testTag("reader_bookmark_button")
                                )
                                if (doc.sourceKind == "FIELD_GUIDE") {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("Guide language")
                                                Text(
                                                    text = "${activeLangOption.nativeName} (${activeLangOption.shortBadge})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Translate,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = { showLanguageSubmenu = true },
                                        modifier = Modifier.testTag("reader_language_menu_item")
                                    )
                                }
                                if (onDelete != null) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    DropdownMenuItem(
                                        text = { Text("Delete document", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onDelete()
                                        },
                                        modifier = Modifier.testTag("reader_delete_doc_button")
                                    )
                                }
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Back to tools") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = { showLanguageSubmenu = false },
                                    modifier = Modifier.testTag("reader_language_back")
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                FieldGuideLanguages.SUPPORTED.forEach { option ->
                                    val selected = option.code == activeLangOption.code
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = option.nativeName,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                                if (option.nativeName != option.englishName) {
                                                    Text(
                                                        text = option.englishName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        },
                                        leadingIcon = {
                                            Text(
                                                text = option.shortBadge,
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        trailingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            onSelectGuideLanguage(option.code)
                                            showLanguageSubmenu = false
                                            showMoreMenu = false
                                        },
                                        modifier = Modifier.testTag("guide_lang_option_${option.code}")
                                    )
                                }
                            }
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { (maxOf(doc.readProgressPct, scrollProgress) / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )

                if (showFindBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = findQuery,
                            onValueChange = { findQuery = it },
                            placeholder = { Text("Find inside article…", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reader_find_input"),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )
                        if (findQuery.length >= 2) {
                            Text(
                                text = "$matchCount hit${if (matchCount == 1) "" else "s"}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (matchCount > 0) NomadTheme.colors.ok else MaterialTheme.colorScheme.error
                            )
                        }
                        IconButton(onClick = {
                            findQuery = ""
                            showFindBar = false
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close find bar")
                        }
                    }
                }
            }
        }

        if (useWebView) {
            OfflineWebViewReader(
                doc = doc,
                chunks = chunks,
                isDark = isDark,
                searchQuery = findQuery,
                guideLanguageCode = activeLangOption.code,
                modifier = Modifier.weight(1f)
            )
        } else {
            val highlightBg = MaterialTheme.colorScheme.primaryContainer
            val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!doc.sha256.isNullOrBlank()) {
                    item(key = "sha_meta") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "SHA-256: ${doc.sha256.take(24)}…",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = NomadTheme.colors.ok,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                if (isAiModelGuide) {
                    item(key = "ai_model_benchmark_card") {
                        LibraryBenchmarkAdvisorCard(
                            hardware = hardware,
                            benchmarks = benchmarks,
                            loadedModel = loadedModel,
                            isBusy = isBenchmarkBusy,
                            onRefreshHardware = onRefreshHardware,
                            onRunBenchmarks = onRunBenchmarks,
                            onRunLlmThreadBenchmark = onRunLlmThreadBenchmark,
                            onBrowseAiModels = onBrowseAiModels
                        )
                    }
                }

                items(chunks, key = { it.id }) { chunk ->
                    val cleanedBody = chunk.content
                        .replace(Regex("^#+\\s*.*\\n?", RegexOption.MULTILINE), "")
                        .trim()
                        .ifBlank { chunk.content }

                    val blocks = remember(cleanedBody) { parseFieldManualBlocks(cleanedBody) }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = chunk.heading,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { chunkToClip = chunk }
                                        .testTag("clip_chunk_${chunk.id}"),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.BookmarkAdd,
                                            contentDescription = "Save clipping",
                                            tint = NomadTheme.colors.ok,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text("Clip", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onSendPassageToAsk(chunk.heading) }
                                        .testTag("ask_about_chunk_${chunk.id}"),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QuestionAnswer,
                                            contentDescription = "Ask about this passage",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text("Ask", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        blocks.forEach { block ->
                            when (block) {
                                is FieldManualBlock.Figure -> {
                                    FieldGuideDiagramCard(
                                        figureKey = block.key,
                                        caption = block.caption,
                                        onZoomClick = { activeFigure = it }
                                    )
                                }
                                is FieldManualBlock.Callout -> {
                                    FieldGuideCalloutCard(
                                        kind = block.kind,
                                        text = block.text,
                                        findQuery = findQuery,
                                        highlightBg = highlightBg,
                                        highlightFg = highlightFg,
                                        warningLabel = activeLangOption.warningLabel,
                                        checklistLabel = activeLangOption.checklistLabel,
                                        tipLabel = activeLangOption.tipLabel
                                    )
                                }
                                is FieldManualBlock.Step -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                            shape = RoundedCornerShape(7.dp)
                                        ) {
                                            Text(
                                                text = "%02d".format(block.number),
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                        val stepAnnotated = remember(block.text, findQuery, highlightBg, highlightFg) {
                                            buildHighlightedText(block.text, findQuery, highlightBg, highlightFg)
                                        }
                                        Text(
                                            text = stepAnnotated,
                                            fontFamily = ReadingSerifFamily,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.15f
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                is FieldManualBlock.Paragraph -> {
                                    val annotatedBody = remember(block.text, findQuery, highlightBg, highlightFg) {
                                        buildHighlightedText(block.text, findQuery, highlightBg, highlightFg)
                                    }
                                    Text(
                                        text = annotatedBody,
                                        fontFamily = ReadingSerifFamily,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.15f
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                if (relatedDocs.isNotEmpty()) {
                    item(key = "related_links") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "CROSS-LINKED OFFLINE ARTICLES",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                relatedDocs.forEach { rel ->
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onSelectRelatedDoc(rel.id) },
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Link,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = rel.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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
    }

    chunkToClip?.let { target ->
        var note by remember(target.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { chunkToClip = null },
            title = { Text("Save Field Clipping") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = target.heading,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = target.content.take(160) + if (target.content.length > 160) "…" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Optional field note") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("clip_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveHighlight(target.heading, target.content, note)
                        chunkToClip = null
                    },
                    modifier = Modifier.testTag("confirm_clip_button")
                ) {
                    Text("Save Clipping")
                }
            },
            dismissButton = {
                TextButton(onClick = { chunkToClip = null }) { Text("Cancel") }
            }
        )
    }

    if (showChaptersDialog) {
        val chapters = remember(chunks) {
            chunks.mapIndexed { idx, chunk -> idx to chunk.heading }
                .distinctBy { it.second }
        }
        AlertDialog(
            onDismissRequest = { showChaptersDialog = false },
            title = { Text("Chapters & Sections") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(chapters, key = { it.first }) { (chunkIdx, heading) ->
                        val headerCount = (if (!doc.sha256.isNullOrBlank()) 1 else 0) + (if (isAiModelGuide) 1 else 0)
                        val targetItemIndex = chunkIdx + headerCount
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    showChaptersDialog = false
                                    useWebView = false
                                    scope.launch { listState.animateScrollToItem(targetItemIndex) }
                                },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = heading,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChaptersDialog = false }) { Text("Close") }
            }
        )
    }
    activeFigure?.let { figureSpec ->
        FieldGuideZoomLightbox(
            spec = figureSpec,
            onDismiss = { activeFigure = null }
        )
    }
}

private enum class CalloutKind { WARNING, CHECKLIST, TIP }

private sealed interface FieldManualBlock {
    data class Figure(val key: String, val caption: String) : FieldManualBlock
    data class Callout(val kind: CalloutKind, val text: String) : FieldManualBlock
    data class Step(val number: Int, val text: String) : FieldManualBlock
    data class Paragraph(val text: String) : FieldManualBlock
}

private val figureLineRegex = Regex("""^\[figure:([a-zA-Z0-9_]+)\|([^\]]*)\]$""")
private val numberedStepRegex = Regex("""^(\d{1,2})\.\s+(.+)$""")

private fun parseFieldManualBlocks(rawBody: String): List<FieldManualBlock> {
    val out = mutableListOf<FieldManualBlock>()
    val paraBuffer = StringBuilder()

    fun flushPara() {
        val text = paraBuffer.toString().trim()
        if (text.isNotEmpty()) out.add(FieldManualBlock.Paragraph(text))
        paraBuffer.clear()
    }

    for (rawLine in rawBody.lines()) {
        val line = rawLine.trim()
        if (line.isEmpty()) {
            flushPara()
            continue
        }
        val figMatch = figureLineRegex.matchEntire(line)
        if (figMatch != null) {
            flushPara()
            out.add(FieldManualBlock.Figure(figMatch.groupValues[1], figMatch.groupValues[2].trim()))
            continue
        }
        when {
            line.startsWith("WARNING:", ignoreCase = true) -> {
                flushPara()
                out.add(FieldManualBlock.Callout(CalloutKind.WARNING, line.substringAfter(":").trim()))
                continue
            }
            line.startsWith("CHECKLIST:", ignoreCase = true) -> {
                flushPara()
                out.add(FieldManualBlock.Callout(CalloutKind.CHECKLIST, line.substringAfter(":").trim()))
                continue
            }
            line.startsWith("TIP:", ignoreCase = true) -> {
                flushPara()
                out.add(FieldManualBlock.Callout(CalloutKind.TIP, line.substringAfter(":").trim()))
                continue
            }
        }
        val stepMatch = numberedStepRegex.matchEntire(line)
        if (stepMatch != null) {
            flushPara()
            val num = stepMatch.groupValues[1].toIntOrNull() ?: 1
            out.add(FieldManualBlock.Step(num, stepMatch.groupValues[2].trim()))
            continue
        }
        if (paraBuffer.isNotEmpty()) paraBuffer.append('\n')
        paraBuffer.append(line)
    }
    flushPara()
    return out
}

@Composable
private fun FieldGuideCalloutCard(
    kind: CalloutKind,
    text: String,
    findQuery: String,
    highlightBg: androidx.compose.ui.graphics.Color,
    highlightFg: androidx.compose.ui.graphics.Color,
    warningLabel: String,
    checklistLabel: String,
    tipLabel: String
) {
    val (bg, accent, label, icon) = when (kind) {
        CalloutKind.WARNING -> QuadCallout(
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
            MaterialTheme.colorScheme.error,
            warningLabel,
            Icons.Rounded.WarningAmber
        )
        CalloutKind.CHECKLIST -> QuadCallout(
            NomadTheme.colors.okContainer.copy(alpha = 0.72f),
            NomadTheme.colors.ok,
            checklistLabel,
            Icons.Rounded.Checklist
        )
        CalloutKind.TIP -> QuadCallout(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f),
            MaterialTheme.colorScheme.primary,
            tipLabel,
            Icons.Rounded.Lightbulb
        )
    }
    val annotated = remember(text, findQuery, highlightBg, highlightFg) {
        buildHighlightedText(text, findQuery, highlightBg, highlightFg)
    }
    Surface(
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.48f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
            Text(
                text = annotated,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private data class QuadCallout(
    val bg: androidx.compose.ui.graphics.Color,
    val accent: androidx.compose.ui.graphics.Color,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private fun buildHighlightedText(
    source: String,
    query: String,
    highlightBg: androidx.compose.ui.graphics.Color,
    highlightFg: androidx.compose.ui.graphics.Color
) = buildAnnotatedString {
    val clean = query.trim()
    if (clean.length < 2) {
        append(source)
        return@buildAnnotatedString
    }
    val regex = Regex(Regex.escape(clean), RegexOption.IGNORE_CASE)
    var cursor = 0
    for (match in regex.findAll(source)) {
        if (match.range.first > cursor) {
            append(source.substring(cursor, match.range.first))
        }
        withStyle(SpanStyle(background = highlightBg, color = highlightFg, fontWeight = FontWeight.SemiBold)) {
            append(match.value)
        }
        cursor = match.range.last + 1
    }
    if (cursor < source.length) {
        append(source.substring(cursor))
    }
}
