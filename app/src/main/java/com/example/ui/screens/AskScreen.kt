package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AskEngineMode
import com.example.core.CloudAiProvider
import com.example.core.CloudModelInfo
import com.example.core.CloudProviderState
import com.example.core.LoadedModelState
import com.example.core.LocalAppStrings
import com.example.core.ModelCapabilityAdvisor
import com.example.core.NomadViewModel
import com.example.core.OnlineAiUiState
import com.example.core.TtsPlaybackState
import com.example.data.CitationRef
import com.example.data.LocalImageRef
import com.example.data.db.AskRecordEntity
import com.example.data.db.ChatSessionEntity
import com.example.data.db.PackEntryEntity
import com.example.ui.components.ChatHistorySheet
import com.example.ui.components.CloudAiConfigSheet
import com.example.ui.components.LocalKnowledgeImageStrip
import com.example.ui.components.RichMarkdownText
import com.example.ui.components.StatusTag
import com.example.ui.components.extractHighlightKeywords
import com.example.ui.components.highlightKeywordsText
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskScreen(
    queryDraft: String,
    onQueryChange: (String) -> Unit,
    onSubmitQuery: (String) -> Unit,
    askMode: AskEngineMode,
    onSelectAskMode: (AskEngineMode) -> Unit,
    selectedLocalModelPackId: String?,
    onSelectLocalModelPack: (PackEntryEntity) -> Unit,
    isModelBusyLoading: Boolean,
    localModelLoadError: String?,
    onDismissLocalModelLoadError: () -> Unit,
    onlineAiState: OnlineAiUiState,
    onCancelOnlineAi: () -> Unit,
    onRetryOnlineAi: (String) -> Unit,
    onDismissOnlineError: () -> Unit,
    loadedModel: LoadedModelState?,
    downloadedModels: List<PackEntryEntity>,
    onLoadGgufPack: (PackEntryEntity) -> Unit,
    onUnloadGgufModel: () -> Unit,
    onOpenModelDownloads: () -> Unit,
    chatSessions: List<ChatSessionEntity>,
    activeSessionId: Long,
    onNewChat: () -> Unit,
    onOpenChatSession: (Long) -> Unit,
    onDeleteChatSession: (Long) -> Unit,
    onExportChatSession: (Long) -> Unit = {},
    history: List<AskRecordEntity>,
    onOpenCitation: (Long) -> Unit,
    onOpenLocalImageArticle: (LocalImageRef) -> Unit,
    onSpeakAnswer: (title: String, text: String, sourceKey: String) -> Unit = { _, _, _ -> },
    ttsState: TtsPlaybackState = TtsPlaybackState(),
    onClearHistory: () -> Unit,
    openHistoryNonce: Int = 0,
    openModelPickerNonce: Int = 0,
    aiMaxMode: Boolean = false,
    semanticSearchEnabled: Boolean = false,
    onToggleSemanticSearch: (Boolean) -> Unit = {},
    downloadedEmbedModels: List<PackEntryEntity> = emptyList(),
    selectedEmbeddingPackId: String? = null,
    onSelectEmbeddingPack: (PackEntryEntity) -> Unit = {},
    embedIndexingState: NomadViewModel.EmbedIndexUiState = NomadViewModel.EmbedIndexUiState(),
    semanticVectorCount: Int = 0,
    onReindexSemanticVectors: () -> Unit = {},
    openApiConfigNonce: Int = 0,
    cloudProviderStates: List<CloudProviderState> = emptyList(),
    activeCloudProvider: CloudAiProvider = CloudAiProvider.GEMINI,
    activeCloudModelId: String? = null,
    cloudKbSearchEnabled: Boolean = true,
    cloudDocsCount: Int = 0,
    cloudChunkCount: Int = 0,
    cloudZimPackCount: Int = 0,
    cloudModelsFetchBusy: Boolean = false,
    cloudModelsFetchError: String? = null,
    onReadCloudApiKey: (CloudAiProvider) -> String = { "" },
    onSaveCloudApiKey: (CloudAiProvider, String) -> Unit = { _, _ -> },
    onClearCloudApiKey: (CloudAiProvider) -> Unit = {},
    onSaveCustomCloudEndpoint: (String, String) -> Unit = { _, _ -> },
    onFetchCloudModels: (CloudAiProvider, String?, String?, String?) -> Unit = { _, _, _, _ -> },
    onSelectCloudModel: (CloudAiProvider, CloudModelInfo) -> Unit = { _, _ -> },
    onToggleCloudKbSearch: (Boolean) -> Unit = {},
    onDismissCloudFetchError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val isOnlineBusy = onlineAiState is OnlineAiUiState.Loading || onlineAiState is OnlineAiUiState.Streaming
    // History arrives newest-first from Room; reverse it for natural top-to-bottom chat flow.
    val orderedMessages = remember(history) { history.asReversed() }
    val listState = rememberLazyListState()
    var showModelPicker by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showApiConfigSheet by remember { mutableStateOf(false) }
    val hostView = LocalView.current

    val keepScreenOn = aiMaxMode && askMode == AskEngineMode.LOCAL_GGUF && loadedModel != null
    DisposableEffect(hostView, keepScreenOn) {
        if (keepScreenOn) hostView.keepScreenOn = true
        onDispose {
            if (keepScreenOn) hostView.keepScreenOn = false
        }
    }

    LaunchedEffect(openHistoryNonce) {
        if (openHistoryNonce > 0) showHistorySheet = true
    }
    LaunchedEffect(openModelPickerNonce) {
        if (openModelPickerNonce > 0) showModelPicker = true
    }
    LaunchedEffect(openApiConfigNonce) {
        if (openApiConfigNonce > 0) showApiConfigSheet = true
    }

    val selectedLocalPack = remember(downloadedModels, selectedLocalModelPackId) {
        downloadedModels.firstOrNull { it.id == selectedLocalModelPackId }
    }
    val needsModelLoad = askMode == AskEngineMode.LOCAL_GGUF &&
        selectedLocalPack != null &&
        loadedModel?.packId != selectedLocalPack.id

    val activeModelAssessment = remember(askMode, loadedModel, selectedLocalPack) {
        if (askMode != AskEngineMode.LOCAL_GGUF) null
        else if (loadedModel != null) {
            ModelCapabilityAdvisor.assess(
                name = loadedModel.name,
                repoOrPath = selectedLocalPack?.localFilePath ?: selectedLocalPack?.sourceKey.orEmpty(),
                fileSizeMb = selectedLocalPack?.sizeMb ?: 0,
                contextSize = loadedModel.contextSize
            )
        } else if (selectedLocalPack != null) {
            ModelCapabilityAdvisor.assess(
                name = selectedLocalPack.name,
                repoOrPath = selectedLocalPack.localFilePath ?: selectedLocalPack.sourceKey.orEmpty(),
                fileSizeMb = selectedLocalPack.sizeMb
            )
        } else null
    }
    val isLowModelActive = askMode == AskEngineMode.LOCAL_GGUF && activeModelAssessment?.isLowModel == true

    val activeItemCount = orderedMessages.size + if (onlineAiState !is OnlineAiUiState.Idle) 1 else 0
    val streamingLen = (onlineAiState as? OnlineAiUiState.Streaming)?.text?.length ?: 0

    LaunchedEffect(activeItemCount, activeSessionId) {
        if (activeItemCount > 0) {
            listState.animateScrollToItem(activeItemCount - 1)
        }
    }
    LaunchedEffect(streamingLen) {
        if (activeItemCount > 0 && streamingLen > 0) {
            listState.scrollToItem(activeItemCount - 1, Int.MAX_VALUE / 2)
        }
    }

    val activeCloudState = remember(cloudProviderStates, activeCloudProvider) {
        cloudProviderStates.firstOrNull { it.provider == activeCloudProvider }
    }
    val activeCloudModel = remember(activeCloudState, activeCloudModelId) {
        activeCloudState?.fetchedModels?.firstOrNull { it.id == activeCloudModelId }
    }
    val activeChipLabel = when {
        askMode == AskEngineMode.CLOUD_API && activeCloudModel != null -> activeCloudModel.displayName
        askMode == AskEngineMode.CLOUD_API -> activeCloudState?.effectiveShortLabel ?: askMode.label
        askMode == AskEngineMode.LOCAL_GGUF && loadedModel != null -> loadedModel.name
        askMode == AskEngineMode.LOCAL_GGUF && selectedLocalPack != null -> selectedLocalPack.name
        else -> askMode.label
    }
    val activeChipIcon = when (askMode) {
        AskEngineMode.CLOUD_API -> Icons.Rounded.Cloud
        AskEngineMode.LOCAL_GGUF -> Icons.Rounded.Memory
        AskEngineMode.LOCAL_BM25 -> Icons.Rounded.Search
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Conversation area (model picker, history, and new chat now live in the global top header)
        if (orderedMessages.isEmpty() && onlineAiState is OnlineAiUiState.Idle) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = CircleShape,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = activeChipIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Text(
                        text = when {
                            askMode == AskEngineMode.CLOUD_API && activeCloudModel != null ->
                                "Ask ${activeCloudModel.displayName}"
                            askMode == AskEngineMode.CLOUD_API ->
                                "Configure AI API Key & Fetch Models"
                            needsModelLoad -> "${s.askTapLoadPrefix}${selectedLocalPack?.name?.substringBefore(" (") ?: "model"}"
                            askMode == AskEngineMode.LOCAL_GGUF -> s.askChatOfflineTitle
                            else -> s.askSearchLibraryTitle
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    if (askMode == AskEngineMode.CLOUD_API && activeCloudModel == null) {
                        Button(
                            onClick = { showApiConfigSheet = true },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("ask_empty_configure_api_button")
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("AI API Keys & Models")
                        }
                    } else if (!needsModelLoad) {
                        val starterList = if (isLowModelActive) s.safeStarterPrompts else s.standardStarterPrompts
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            starterList.forEach { prompt ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { onSubmitQuery(prompt) }
                                        .testTag("starter_prompt_${prompt.take(8).lowercase().replace(' ', '_')}"),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(orderedMessages, key = { it.id }) { record ->
                    ChatTurnItem(
                        record = record,
                        onOpenCitation = onOpenCitation,
                        onOpenLocalImageArticle = onOpenLocalImageArticle,
                        onSpeakAnswer = onSpeakAnswer,
                        ttsState = ttsState
                    )
                }

                when (onlineAiState) {
                    is OnlineAiUiState.Loading -> {
                        item(key = "active_loading") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (onlineAiState.query.isNotBlank()) {
                                    UserMessageBubble(
                                        text = onlineAiState.query
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Start,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Thinking with ${onlineAiState.modelLabel}…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    is OnlineAiUiState.Streaming -> {
                        item(key = "active_streaming") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                UserMessageBubble(
                                    text = onlineAiState.query
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    RichMarkdownText(
                                        markdown = onlineAiState.text,
                                        textColor = MaterialTheme.colorScheme.onSurface,
                                        isStreaming = true
                                    )
                                    Text(
                                        text = "${onlineAiState.modelLabel} · typing…",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                    is OnlineAiUiState.Error -> {
                        item(key = "active_error") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                UserMessageBubble(
                                    text = onlineAiState.query
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = onlineAiState.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = onDismissOnlineError) {
                                                Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = "Dismiss error",
                                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (askMode == AskEngineMode.CLOUD_API) {
                                                OutlinedButton(
                                                    onClick = { showApiConfigSheet = true },
                                                    modifier = Modifier.testTag("ask_error_api_settings_button")
                                                ) {
                                                    Text("API Settings")
                                                }
                                            }
                                            OutlinedButton(onClick = { onRetryOnlineAi(onlineAiState.query) }) {
                                                Text("Retry")
                                            }
                                            TextButton(onClick = {
                                                onDismissOnlineError()
                                                onSelectAskMode(AskEngineMode.LOCAL_BM25)
                                            }) {
                                                Text("Offline")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    OnlineAiUiState.Idle -> Unit
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

        // Composer area: shows Load button when a downloaded local model is selected but not yet loaded in RAM
        var isFocused by remember { mutableStateOf(false) }
        val borderColor = if (isFocused) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isLowModelActive) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NomadTheme.colors.warnContainer,
                    border = BorderStroke(1.dp, NomadTheme.colors.warn.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ask_low_model_kb_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = NomadTheme.colors.warn,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.kbDisabledBannerTitle,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = NomadTheme.colors.warn,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = s.kbDisabledBannerBody,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { onSelectAskMode(AskEngineMode.LOCAL_BM25) },
                            modifier = Modifier.testTag("ask_low_model_switch_search")
                        ) {
                            Text(
                                text = s.switchToLibrarySearch,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            if (needsModelLoad && selectedLocalPack != null) {
                val hasLoadError = !localModelLoadError.isNullOrBlank()
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (hasLoadError) MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (hasLoadError) Icons.Rounded.ErrorOutline else Icons.Rounded.Memory,
                                    contentDescription = null,
                                    tint = if (hasLoadError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = selectedLocalPack.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (hasLoadError) "${selectedLocalPack.sizeMb} MB · Unable to load"
                                        else "${selectedLocalPack.sizeMb} MB · Ready to load into RAM",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hasLoadError) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Button(
                                onClick = { onLoadGgufPack(selectedLocalPack) },
                                enabled = !isModelBusyLoading,
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("composer_load_model_button")
                            ) {
                                if (isModelBusyLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.loadingLabel)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.loadLabel)
                                }
                            }
                        }

                        if (hasLoadError) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f))
                                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = localModelLoadError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.testTag("composer_load_error_text")
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { showModelPicker = true },
                                        modifier = Modifier.testTag("composer_switch_model_button")
                                    ) {
                                        Text("Choose Model")
                                    }
                                    TextButton(
                                        onClick = onDismissLocalModelLoadError,
                                        modifier = Modifier.testTag("composer_dismiss_error_button")
                                    ) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Sleek pill message composer with send/stop
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, borderColor),
                    tonalElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Spacer(modifier = Modifier.width(12.dp))

                        BasicTextField(
                            value = queryDraft,
                            onValueChange = onQueryChange,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .onFocusChanged { isFocused = it.isFocused }
                                .testTag("ask_query_input"),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 5,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (!isOnlineBusy && queryDraft.isNotBlank()) {
                                        onSubmitQuery(queryDraft)
                                    }
                                }
                            ),
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (queryDraft.isEmpty()) {
                                        Text(
                                            text = when {
                                                askMode == AskEngineMode.CLOUD_API && activeCloudModel != null ->
                                                    if (cloudKbSearchEnabled) "Ask ${activeCloudModel.displayName} (with local KB)…"
                                                    else "Ask ${activeCloudModel.displayName}…"
                                                askMode == AskEngineMode.CLOUD_API -> "Tap API Settings to pick a model…"
                                                askMode == AskEngineMode.LOCAL_GGUF && loadedModel != null ->
                                                    s.askComposerModelHint.replace("{model}", loadedModel.name)
                                                else -> s.askComposerSearchHint
                                            },
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )

                        if (isOnlineBusy) {
                            IconButton(
                                onClick = onCancelOnlineAi,
                                modifier = Modifier.testTag("ask_stop_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.errorContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = "Stop generating",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else {
                            val canSend = queryDraft.isNotBlank()
                            IconButton(
                                onClick = { onSubmitQuery(queryDraft) },
                                enabled = canSend,
                                modifier = Modifier.testTag("ask_submit_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (canSend) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send message",
                                        tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showModelPicker) {
        ModelPickerSheet(
            askMode = askMode,
            loadedModel = loadedModel,
            selectedLocalModelPackId = selectedLocalModelPackId,
            downloadedModels = downloadedModels,
            onSelectMode = { mode ->
                onSelectAskMode(mode)
                showModelPicker = false
            },
            onSelectLocalModel = { pack ->
                onSelectLocalModelPack(pack)
                showModelPicker = false
            },
            onUnloadModel = {
                onUnloadGgufModel()
            },
            onDownloadModels = {
                showModelPicker = false
                onOpenModelDownloads()
            },
            semanticSearchEnabled = semanticSearchEnabled,
            onToggleSemanticSearch = onToggleSemanticSearch,
            downloadedEmbedModels = downloadedEmbedModels,
            selectedEmbeddingPackId = selectedEmbeddingPackId,
            onSelectEmbeddingPack = onSelectEmbeddingPack,
            embedIndexingState = embedIndexingState,
            semanticVectorCount = semanticVectorCount,
            onReindexSemanticVectors = onReindexSemanticVectors,
            cloudProviderStates = cloudProviderStates,
            activeCloudProvider = activeCloudProvider,
            activeCloudModelId = activeCloudModelId,
            onSelectCloudModel = { provider, model ->
                onSelectCloudModel(provider, model)
                showModelPicker = false
            },
            onOpenCloudApiConfig = {
                showModelPicker = false
                showApiConfigSheet = true
            },
            onDismiss = { showModelPicker = false }
        )
    }

    if (showApiConfigSheet) {
        CloudAiConfigSheet(
            providerStates = cloudProviderStates,
            activeProvider = activeCloudProvider,
            activeModelId = activeCloudModelId,
            kbSearchEnabled = cloudKbSearchEnabled,
            docsCount = cloudDocsCount,
            chunkCount = cloudChunkCount,
            zimPackCount = cloudZimPackCount,
            denseSemanticReady = semanticSearchEnabled &&
                downloadedEmbedModels.any { it.id == selectedEmbeddingPackId },
            isFetchingModels = cloudModelsFetchBusy,
            fetchError = cloudModelsFetchError,
            onReadExistingKey = onReadCloudApiKey,
            onSaveApiKey = onSaveCloudApiKey,
            onClearApiKey = onClearCloudApiKey,
            onSaveCustomEndpoint = onSaveCustomCloudEndpoint,
            onFetchModels = onFetchCloudModels,
            onSelectModel = onSelectCloudModel,
            onToggleKbSearch = onToggleCloudKbSearch,
            onDismissFetchError = onDismissCloudFetchError,
            onDismiss = { showApiConfigSheet = false }
        )
    }

    if (showHistorySheet) {
        ChatHistorySheet(
            sessions = chatSessions,
            activeSessionId = activeSessionId,
            onSelectSession = onOpenChatSession,
            onNewChat = onNewChat,
            onDeleteSession = onDeleteChatSession,
            onExportSession = onExportChatSession,
            onClearAll = onClearHistory,
            onDismiss = { showHistorySheet = false }
        )
    }
}

@Composable
fun AskModelPickerPill(
    askMode: AskEngineMode,
    loadedModel: LoadedModelState?,
    selectedLocalPack: PackEntryEntity?,
    onClick: () -> Unit,
    aiMaxMode: Boolean = false,
    semanticSearchActive: Boolean = false,
    cloudModelLabel: String? = null,
    cloudKbActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val needsModelLoad = askMode == AskEngineMode.LOCAL_GGUF &&
        selectedLocalPack != null &&
        loadedModel?.packId != selectedLocalPack.id
    val showMaxBadge = aiMaxMode && askMode == AskEngineMode.LOCAL_GGUF && loadedModel != null
    val label = when {
        askMode == AskEngineMode.CLOUD_API && !cloudModelLabel.isNullOrBlank() -> cloudModelLabel
        askMode == AskEngineMode.CLOUD_API -> askMode.shortLabel
        askMode == AskEngineMode.LOCAL_GGUF && loadedModel != null -> loadedModel.name
        askMode == AskEngineMode.LOCAL_GGUF && selectedLocalPack != null -> selectedLocalPack.name
        else -> askMode.shortLabel
    }
    val icon = when (askMode) {
        AskEngineMode.CLOUD_API -> Icons.Rounded.Cloud
        AskEngineMode.LOCAL_GGUF -> Icons.Rounded.Memory
        AskEngineMode.LOCAL_BM25 -> Icons.Rounded.Search
    }

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag("ask_model_picker_button"),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            when {
                showMaxBadge -> NomadTheme.colors.ok.copy(alpha = 0.7f)
                needsModelLoad -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = when {
                    askMode == AskEngineMode.LOCAL_GGUF && !needsModelLoad -> NomadTheme.colors.ok
                    askMode == AskEngineMode.LOCAL_GGUF && needsModelLoad -> MaterialTheme.colorScheme.primary
                    else -> NomadTheme.colors.ok
                },
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (showMaxBadge) {
                Surface(
                    color = NomadTheme.colors.okContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "MAX",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = NomadTheme.colors.ok,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            if (semanticSearchActive || (askMode == AskEngineMode.CLOUD_API && cloudKbActive)) {
                Surface(
                    color = NomadTheme.colors.infoContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (askMode == AskEngineMode.CLOUD_API && !semanticSearchActive) "KB" else "RAG",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = NomadTheme.colors.info,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            if (needsModelLoad) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Choose AI model",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun UserMessageBubble(
    text: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (text.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp),
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatTurnItem(
    record: AskRecordEntity,
    onOpenCitation: (Long) -> Unit,
    onOpenLocalImageArticle: (LocalImageRef) -> Unit,
    onSpeakAnswer: (title: String, text: String, sourceKey: String) -> Unit,
    ttsState: TtsPlaybackState
) {
    val citations = remember(record.citationsJson) {
        CitationRef.deserializeList(record.citationsJson)
    }
    val localImages = remember(record.localImagesJson) {
        LocalImageRef.deserializeList(record.localImagesJson)
    }
    val highlightTerms = remember(record.query) {
        extractHighlightKeywords(record.query)
    }
    val zimSnippetRefs = remember(localImages) {
        localImages.filter { it.snippet.isNotBlank() }
    }
    val isStructuredSearchTurn = remember(record.engineUsed, citations, zimSnippetRefs) {
        record.engineUsed.startsWith("Library Search") && (citations.isNotEmpty() || zimSnippetRefs.isNotEmpty())
    }
    val highlightBg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
    val highlightFg = MaterialTheme.colorScheme.onTertiaryContainer

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        UserMessageBubble(
            text = record.query
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isStructuredSearchTurn) {
                val totalSections = citations.size + zimSnippetRefs.size
                Text(
                    text = "Found $totalSections matching ${if (totalSections == 1) "section" else "sections"} across your offline sources:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                citations.forEach { cite ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_result_doc_${record.id}_${cite.index}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusTag(
                                    label = "LIBRARY",
                                    toneColor = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cite.docTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (cite.heading.isNotBlank() && !cite.heading.equals(cite.docTitle, ignoreCase = true)) {
                                        Text(
                                            text = "Section: ${cite.heading}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            Text(
                                text = highlightKeywordsText(
                                    text = cite.excerpt,
                                    keywords = highlightTerms,
                                    highlightBg = highlightBg,
                                    highlightFg = highlightFg
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onOpenCitation(cite.docId) }
                                    .testTag("citation_chip_${record.id}_${cite.index}"),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Article,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Open ${cite.docTitle}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 220.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Open source document",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                zimSnippetRefs.forEachIndexed { idx, ref ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_result_zim_${record.id}_$idx")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusTag(
                                    label = "ZIM ARCHIVE",
                                    toneColor = NomadTheme.colors.ok,
                                    containerColor = NomadTheme.colors.okContainer
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ref.articleTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "From: ${ref.packName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            Text(
                                text = highlightKeywordsText(
                                    text = ref.snippet,
                                    keywords = highlightTerms,
                                    highlightBg = highlightBg,
                                    highlightFg = highlightFg
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onOpenLocalImageArticle(ref) }
                                    .testTag("zim_source_chip_${record.id}_$idx"),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Public,
                                        contentDescription = null,
                                        tint = NomadTheme.colors.ok,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Open ${ref.articleTitle}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 220.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Open article",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                RichMarkdownText(
                    markdown = record.responseSummary,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    highlightTerms = highlightTerms
                )

                // Source links immediately right under the response text
                if (citations.isNotEmpty() || localImages.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        citations.forEach { cite ->
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onOpenCitation(cite.docId) }
                                    .testTag("citation_chip_${record.id}_${cite.index}"),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "[${cite.index}]",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.Article,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = cite.docTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 150.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Open source",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        localImages.forEachIndexed { idx, ref ->
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onOpenLocalImageArticle(ref) }
                                    .testTag("zim_source_chip_${record.id}_$idx"),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Public,
                                        contentDescription = null,
                                        tint = NomadTheme.colors.ok,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${ref.articleTitle} · ${ref.packName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 210.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Open article",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val thumbImages = remember(localImages) { localImages.filter { it.hasThumbnail } }
            if (thumbImages.isNotEmpty()) {
                LocalKnowledgeImageStrip(
                    images = thumbImages,
                    onOpenArticle = onOpenLocalImageArticle
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${record.engineUsed} · ${record.retrievalMs} ms",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (record.responseSummary.isNotBlank()) {
                    val ttsKey = "ask_${record.id}"
                    val isThisActive = ttsState.isActive && ttsState.sourceKey == ttsKey
                    val isThisPlaying = isThisActive && ttsState.isSpeaking
                    val isThisPaused = isThisActive && ttsState.isPaused
                    IconButton(
                        onClick = {
                            onSpeakAnswer(
                                record.query.take(40).ifBlank { "Offline Answer" },
                                record.responseSummary,
                                ttsKey
                            )
                        },
                        modifier = Modifier.testTag("listen_answer_${record.id}")
                    ) {
                        Surface(
                            color = if (isThisActive) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = if (isThisActive) 1.dp else 0.75.dp,
                                color = if (isThisActive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = CircleShape,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        isThisPlaying -> Icons.Rounded.Pause
                                        isThisPaused -> Icons.Rounded.PlayArrow
                                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                                    },
                                    contentDescription = when {
                                        isThisPlaying -> LocalAppStrings.current.pausePlayback
                                        isThisPaused -> LocalAppStrings.current.resumePlayback
                                        else -> LocalAppStrings.current.listenOffline
                                    },
                                    tint = if (isThisActive) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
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
private fun ModelPickerSheet(
    askMode: AskEngineMode,
    loadedModel: LoadedModelState?,
    selectedLocalModelPackId: String?,
    downloadedModels: List<PackEntryEntity>,
    onSelectMode: (AskEngineMode) -> Unit,
    onSelectLocalModel: (PackEntryEntity) -> Unit,
    onUnloadModel: () -> Unit,
    onDownloadModels: () -> Unit,
    semanticSearchEnabled: Boolean,
    onToggleSemanticSearch: (Boolean) -> Unit,
    downloadedEmbedModels: List<PackEntryEntity>,
    selectedEmbeddingPackId: String?,
    onSelectEmbeddingPack: (PackEntryEntity) -> Unit,
    embedIndexingState: NomadViewModel.EmbedIndexUiState,
    semanticVectorCount: Int,
    onReindexSemanticVectors: () -> Unit,
    cloudProviderStates: List<CloudProviderState>,
    activeCloudProvider: CloudAiProvider,
    activeCloudModelId: String?,
    onSelectCloudModel: (CloudAiProvider, CloudModelInfo) -> Unit,
    onOpenCloudApiConfig: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var showEmbedDropdown by remember { mutableStateOf(false) }
    val selectedEmbedPack = remember(downloadedEmbedModels, selectedEmbeddingPackId) {
        downloadedEmbedModels.firstOrNull { it.id == selectedEmbeddingPackId }
    }
    val ragActive = semanticSearchEnabled && selectedEmbedPack != null
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(s.chooseModel, style = MaterialTheme.typography.titleLarge)

            // Same row: Offline Library Search + Semantic Search/Embedding dropdown menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (askMode == AskEngineMode.LOCAL_BM25) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (askMode == AskEngineMode.LOCAL_BM25) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectMode(AskEngineMode.LOCAL_BM25) }
                        .testTag("picker_library_search_option")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = if (askMode == AskEngineMode.LOCAL_BM25) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = s.offlineLibrarySearch,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (askMode == AskEngineMode.LOCAL_BM25) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Box {
                    Surface(
                        color = if (ragActive) NomadTheme.colors.infoContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (ragActive) NomadTheme.colors.info
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showEmbedDropdown = true }
                            .testTag("picker_semantic_dropdown_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hub,
                                contentDescription = "Semantic Search",
                                tint = if (ragActive) NomadTheme.colors.info
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (semanticSearchEnabled) "RAG" else "Off",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (ragActive) NomadTheme.colors.info
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = if (ragActive) NomadTheme.colors.info
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showEmbedDropdown,
                        onDismissRequest = { showEmbedDropdown = false },
                        modifier = Modifier.widthIn(min = 248.dp, max = 320.dp)
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Semantic Search",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Hub,
                                    contentDescription = null,
                                    tint = if (semanticSearchEnabled) NomadTheme.colors.info
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                Switch(
                                    checked = semanticSearchEnabled,
                                    onCheckedChange = onToggleSemanticSearch,
                                    modifier = Modifier.testTag("semantic_search_switch")
                                )
                            },
                            onClick = { onToggleSemanticSearch(!semanticSearchEnabled) },
                            modifier = Modifier.testTag("semantic_search_menu_toggle")
                        )

                        HorizontalDivider()

                        if (downloadedEmbedModels.isEmpty()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "No embedding models",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                enabled = false,
                                onClick = {}
                            )
                        } else {
                            downloadedEmbedModels.forEach { embedPack ->
                                val isSelected = selectedEmbeddingPackId == embedPack.id
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = embedPack.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (isSelected) {
                                                    "${embedPack.sizeMb} MB · $semanticVectorCount vectors"
                                                } else {
                                                    "${embedPack.sizeMb} MB"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Hub,
                                            contentDescription = null,
                                            tint = if (isSelected) NomadTheme.colors.info
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected embedder",
                                                tint = if (semanticSearchEnabled) NomadTheme.colors.info
                                                else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        onSelectEmbeddingPack(embedPack)
                                        showEmbedDropdown = false
                                    },
                                    modifier = Modifier.testTag("picker_embed_model_${embedPack.id}")
                                )
                            }
                        }

                        HorizontalDivider()

                        if (downloadedEmbedModels.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Re-index Library") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                enabled = !embedIndexingState.isIndexing && selectedEmbeddingPackId != null,
                                onClick = {
                                    showEmbedDropdown = false
                                    onReindexSemanticVectors()
                                },
                                modifier = Modifier.testTag("picker_reindex_vectors_button")
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Get Embedders") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showEmbedDropdown = false
                                onDownloadModels()
                            },
                            modifier = Modifier.testTag("picker_more_embed_button")
                        )
                    }
                }
            }

            if (embedIndexingState.isIndexing) {
                Surface(
                    color = NomadTheme.colors.infoContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (embedIndexingState.total > 0) {
                            LinearProgressIndicator(
                                progress = {
                                    (embedIndexingState.done.toFloat() / embedIndexingState.total.toFloat())
                                        .coerceIn(0f, 1f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                        Text(
                            text = embedIndexingState.statusNote.ifBlank { "Indexing…" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (downloadedModels.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    downloadedModels.forEach { pack ->
                        val isLoaded = loadedModel?.packId == pack.id
                        val isSelected = askMode == AskEngineMode.LOCAL_GGUF && selectedLocalModelPackId == pack.id
                        val isSmallModel = remember(pack.id, pack.name, pack.sizeMb) {
                            ModelCapabilityAdvisor.assess(
                                name = pack.name,
                                repoOrPath = pack.localFilePath ?: pack.sourceKey.orEmpty(),
                                fileSizeMb = pack.sizeMb
                            ).isLowModel
                        }
                        Surface(
                            color = when {
                                isLoaded -> NomadTheme.colors.infoContainer
                                isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else -> MaterialTheme.colorScheme.surfaceContainer
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isLoaded -> NomadTheme.colors.info
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectLocalModel(pack) }
                                .testTag("picker_local_model_${pack.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Memory,
                                        contentDescription = null,
                                        tint = when {
                                            isLoaded -> NomadTheme.colors.info
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                pack.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (isSmallModel) {
                                                StatusTag(
                                                    label = s.smallModelTag,
                                                    toneColor = NomadTheme.colors.warn,
                                                    containerColor = NomadTheme.colors.warnContainer
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (isLoaded) "${pack.sizeMb} MB · ${s.loadedInRam}" else "${pack.sizeMb} MB",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (isLoaded) {
                                    TextButton(onClick = onUnloadModel) {
                                        Text(s.unloadLabel)
                                    }
                                } else if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.DownloadDone,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Cloud AI (User API Keys — only live server-fetched models shown)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Cloud AI (API Key)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val configuredCloudItems = remember(cloudProviderStates) {
                    cloudProviderStates.mapNotNull { st ->
                        val picked = st.selectedModelId?.let { selId ->
                            st.fetchedModels.firstOrNull { it.id == selId }
                        } ?: st.fetchedModels.firstOrNull()
                        if (picked != null && st.isConfigured) st to picked else null
                    }
                }

                configuredCloudItems.forEach { (pState, model) ->
                    val isActive = askMode == AskEngineMode.CLOUD_API &&
                        activeCloudProvider == pState.provider &&
                        activeCloudModelId == model.id
                    Surface(
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isActive) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectCloudModel(pState.provider, model) }
                            .testTag("picker_cloud_model_${pState.provider.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cloud,
                                    contentDescription = null,
                                    tint = if (isActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = model.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pState.effectiveShortLabel} · ${pState.fetchedModels.size} fetched",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Active cloud model",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onOpenCloudApiConfig,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("picker_configure_api_keys_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Configure API Keys & Models")
                }
            }

            OutlinedButton(
                onClick = onDownloadModels,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("picker_download_models_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.browseDownloadModels)
            }
        }
    }
}

