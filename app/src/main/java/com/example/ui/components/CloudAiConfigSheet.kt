package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CloudAiProvider
import com.example.core.CloudModelInfo
import com.example.core.CloudProviderState
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudAiConfigSheet(
    providerStates: List<CloudProviderState>,
    activeProvider: CloudAiProvider,
    activeModelId: String?,
    kbSearchEnabled: Boolean,
    docsCount: Int,
    chunkCount: Int,
    zimPackCount: Int,
    denseSemanticReady: Boolean,
    isFetchingModels: Boolean,
    fetchError: String?,
    onReadExistingKey: (CloudAiProvider) -> String,
    onSaveApiKey: (CloudAiProvider, String) -> Unit,
    onClearApiKey: (CloudAiProvider) -> Unit,
    onSaveCustomEndpoint: (String, String) -> Unit,
    onFetchModels: (provider: CloudAiProvider, keyOverride: String?, customBaseUrl: String?, customLabel: String?) -> Unit,
    onSelectModel: (CloudAiProvider, CloudModelInfo) -> Unit,
    onToggleKbSearch: (Boolean) -> Unit,
    onDismissFetchError: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedProvider by remember { mutableStateOf(activeProvider) }

    val stateForProvider = remember(providerStates, selectedProvider) {
        providerStates.firstOrNull { it.provider == selectedProvider }
            ?: CloudProviderState(selectedProvider)
    }

    var keyDraft by remember(selectedProvider, stateForProvider.hasApiKey) {
        mutableStateOf(onReadExistingKey(selectedProvider))
    }
    var showKeyText by remember(selectedProvider) { mutableStateOf(false) }
    var customUrlDraft by remember(selectedProvider, stateForProvider.customBaseUrl) {
        mutableStateOf(stateForProvider.customBaseUrl)
    }
    var customLabelDraft by remember(selectedProvider, stateForProvider.customLabel) {
        mutableStateOf(stateForProvider.customLabel)
    }
    var modelFilterQuery by remember(selectedProvider) { mutableStateOf("") }

    val filteredModels = remember(stateForProvider.fetchedModels, modelFilterQuery) {
        val q = modelFilterQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) stateForProvider.fetchedModels
        else stateForProvider.fetchedModels.filter {
            it.id.lowercase(Locale.US).contains(q) ||
                it.displayName.lowercase(Locale.US).contains(q) ||
                it.ownedBy.lowercase(Locale.US).contains(q)
        }
    }

    val fetchedTimeLabel = remember(stateForProvider.fetchedAtMs) {
        if (stateForProvider.fetchedAtMs <= 0L) ""
        else SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()).format(Date(stateForProvider.fetchedAtMs))
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI API Keys & Models",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Keys stay encrypted on this device. Models are fetched live from the server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Semantic Search on Local Knowledge Base card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (kbSearchEnabled) NomadTheme.colors.infoContainer.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (kbSearchEnabled) NomadTheme.colors.info.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cloud_ai_kb_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Hub,
                        contentDescription = null,
                        tint = if (kbSearchEnabled) NomadTheme.colors.info
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Local Knowledge Base Search",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val modeDesc = if (denseSemanticReady) "Dense Neural + BM25" else "Semantic + BM25 Hybrid"
                        Text(
                            text = "$docsCount docs · $chunkCount passages · $zimPackCount ZIM · $modeDesc",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Only matched excerpts are shared with your selected AI provider.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }
                    Switch(
                        checked = kbSearchEnabled,
                        onCheckedChange = onToggleKbSearch,
                        modifier = Modifier.testTag("cloud_ai_kb_switch")
                    )
                }
            }

            // Provider picker strip
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Provider",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CloudAiProvider.entries.forEach { provider ->
                        val pState = providerStates.firstOrNull { it.provider == provider }
                        val configured = pState?.isConfigured == true
                        FilterChip(
                            selected = selectedProvider == provider,
                            onClick = {
                                selectedProvider = provider
                                onDismissFetchError()
                            },
                            label = { Text(provider.shortName, maxLines = 1) },
                            leadingIcon = if (configured) {
                                {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(NomadTheme.colors.ok)
                                    )
                                }
                            } else null,
                            modifier = Modifier.testTag("cloud_provider_chip_${provider.id}")
                        )
                    }
                }
            }

            // Active Provider Configuration Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stateForProvider.effectiveLabel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (selectedProvider.supportsCustomBaseUrl) {
                                    stateForProvider.customBaseUrl.ifBlank { "OpenAI-compatible endpoint" }
                                } else {
                                    selectedProvider.defaultBaseUrl
                                },
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (stateForProvider.hasApiKey) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = NomadTheme.colors.okContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = NomadTheme.colors.ok,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Saved",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = NomadTheme.colors.ok
                                    )
                                }
                            }
                        }
                    }

                    // Custom provider Base URL & Label
                    if (selectedProvider.supportsCustomBaseUrl) {
                        OutlinedTextField(
                            value = customLabelDraft,
                            onValueChange = { customLabelDraft = it },
                            label = { Text("Provider Name (optional)") },
                            placeholder = { Text("e.g. Ollama, Fireworks, SiliconFlow") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cloud_custom_label_input")
                        )
                        OutlinedTextField(
                            value = customUrlDraft,
                            onValueChange = { customUrlDraft = it },
                            label = { Text("Base URL") },
                            placeholder = { Text("https://your-server/v1") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cloud_custom_url_input")
                        )
                        Text(
                            text = "Use https:// for remote APIs. http:// is allowed for local LAN servers.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // API Key input
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = {
                            Text(if (selectedProvider.requiresApiKey) "API Key" else "API Key (optional)")
                        },
                        placeholder = { Text("Paste API key") },
                        singleLine = true,
                        visualTransformation = if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                                        if (!clip.isNullOrBlank()) keyDraft = clip
                                    },
                                    modifier = Modifier.testTag("cloud_paste_key_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentPaste,
                                        contentDescription = "Paste API key"
                                    )
                                }
                                IconButton(
                                    onClick = { showKeyText = !showKeyText },
                                    modifier = Modifier.testTag("cloud_toggle_key_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (showKeyText) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showKeyText) "Hide API key" else "Show API key"
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cloud_api_key_input")
                    )

                    if (stateForProvider.hasApiKey && stateForProvider.maskedKeyPreview.isNotBlank()) {
                        Text(
                            text = "Stored key: ${stateForProvider.maskedKeyPreview}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Action buttons: Fetch Models (saves key too) + Save Key + Clear
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                onFetchModels(
                                    selectedProvider,
                                    keyDraft.trim().takeIf { it.isNotEmpty() },
                                    if (selectedProvider.supportsCustomBaseUrl) customUrlDraft else null,
                                    if (selectedProvider.supportsCustomBaseUrl) customLabelDraft else null
                                )
                            },
                            enabled = !isFetchingModels && (
                                (!selectedProvider.requiresApiKey && customUrlDraft.isNotBlank()) ||
                                    keyDraft.isNotBlank() ||
                                    stateForProvider.hasApiKey
                                ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cloud_fetch_models_button")
                        ) {
                            if (isFetchingModels) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Fetching…", maxLines = 1)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Fetch Models", maxLines = 1)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                if (selectedProvider.supportsCustomBaseUrl) {
                                    onSaveCustomEndpoint(customUrlDraft, customLabelDraft)
                                }
                                if (keyDraft.isNotBlank()) {
                                    onSaveApiKey(selectedProvider, keyDraft)
                                }
                            },
                            enabled = !isFetchingModels && (keyDraft.isNotBlank() || (selectedProvider.supportsCustomBaseUrl && customUrlDraft.isNotBlank())),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("cloud_save_key_button")
                        ) {
                            Text("Save", maxLines = 1)
                        }

                        if (stateForProvider.hasApiKey || stateForProvider.fetchedModels.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    keyDraft = ""
                                    onClearApiKey(selectedProvider)
                                },
                                modifier = Modifier.testTag("cloud_clear_key_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove API key",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    // Error banner
                    if (!fetchError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = fetchError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Server-fetched models section (NO placeholder models)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (stateForProvider.fetchedModels.isEmpty()) {
                            "Available Models (Server)"
                        } else {
                            "Available Models (${stateForProvider.fetchedModels.size})"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (fetchedTimeLabel.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = fetchedTimeLabel,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = {
                                    onFetchModels(
                                        selectedProvider,
                                        keyDraft.trim().takeIf { it.isNotEmpty() },
                                        if (selectedProvider.supportsCustomBaseUrl) customUrlDraft else null,
                                        if (selectedProvider.supportsCustomBaseUrl) customLabelDraft else null
                                    )
                                },
                                enabled = !isFetchingModels
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh models from server",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (stateForProvider.fetchedModels.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cloud_models_empty_state")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cloud,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "No models loaded yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Enter your API key${if (selectedProvider.supportsCustomBaseUrl) " and Base URL" else ""}, then tap Fetch Models to load real models directly from ${stateForProvider.effectiveShortLabel}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    if (stateForProvider.fetchedModels.size > 6) {
                        OutlinedTextField(
                            value = modelFilterQuery,
                            onValueChange = { modelFilterQuery = it },
                            placeholder = { Text("Filter fetched models…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cloud_model_filter_input")
                        )
                    }

                    if (filteredModels.isEmpty()) {
                        Text(
                            text = "No fetched models match \"$modelFilterQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            filteredModels.take(120).forEach { model ->
                                val isActive = activeProvider == selectedProvider && activeModelId == model.id
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isActive) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (keyDraft.isNotBlank() && !stateForProvider.hasApiKey) {
                                                onSaveApiKey(selectedProvider, keyDraft)
                                            }
                                            onSelectModel(selectedProvider, model)
                                            onDismiss()
                                        }
                                        .testTag("cloud_model_item_${model.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = model.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (model.isFreeTier) {
                                                    StatusTag(
                                                        label = "FREE",
                                                        toneColor = NomadTheme.colors.ok,
                                                        containerColor = NomadTheme.colors.okContainer
                                                    )
                                                }
                                            }
                                            val meta = buildString {
                                                append(model.id)
                                                model.contextLength?.let { ctx ->
                                                    val ctxLabel = if (ctx >= 1000) "${ctx / 1000}k ctx" else "$ctx ctx"
                                                    append(" · $ctxLabel")
                                                }
                                            }
                                            Text(
                                                text = meta,
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isActive) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Active model",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (filteredModels.size > 120) {
                                Text(
                                    text = "Showing first 120 of ${filteredModels.size} models. Use the filter above to narrow results.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Done")
            }
        }
    }
}
