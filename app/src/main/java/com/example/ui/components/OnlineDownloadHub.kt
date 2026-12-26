package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Carpenter
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.HardwareSnapshot
import com.example.core.HfGgufFile
import com.example.core.HfGgufModel
import com.example.core.KiwixCatalogEntry
import com.example.core.StorageLocationManager
import com.example.core.StorageVolumeOption
import com.example.core.WikiSearchResult
import com.example.data.db.PackEntryEntity
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import java.io.File
import kotlin.math.abs

private data class LocalPackMatch(
    val pack: PackEntryEntity,
    val fileSizeBytes: Long,
    val hasUpdate: Boolean
)

private enum class PackCategoryGroup(val label: String) {
    ALL("All"),
    SURVIVAL("Survival"),
    DIY_CRAFT("DIY & Craft"),
    COOKING("Cooking"),
    MEDICAL("Medical"),
    ARMY_FIELD("Army & Field"),
    LEARN("Learn")
}

private data class CatalogPreset(
    val label: String,
    val query: String,
    val lang: String,
    val group: PackCategoryGroup,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private val KiwixPresets = listOf(
    // Reference & Education
    CatalogPreset("Wikipedia", "wikipedia", "eng", PackCategoryGroup.LEARN, Icons.Rounded.Public),
    CatalogPreset("Wikibooks", "wikibooks", "eng", PackCategoryGroup.LEARN, Icons.Rounded.MenuBook),
    CatalogPreset("Wikiversity", "wikiversity", "eng", PackCategoryGroup.LEARN, Icons.Rounded.School),
    CatalogPreset("Vikidia (Kids)", "vikidia", "eng", PackCategoryGroup.LEARN, Icons.Rounded.School),
    CatalogPreset("Khan (Kolibri)", "khan", "eng", PackCategoryGroup.LEARN, Icons.Rounded.School),
    CatalogPreset("PhET Labs", "phet", "eng", PackCategoryGroup.LEARN, Icons.Rounded.School),
    CatalogPreset("Travel", "wikivoyage", "eng", PackCategoryGroup.LEARN, Icons.Rounded.Explore),
    CatalogPreset("Books", "gutenberg", "eng", PackCategoryGroup.LEARN, Icons.Rounded.AutoStories),

    // Survival & Emergency
    CatalogPreset("Survival & Outdoors", "outdoors", "eng", PackCategoryGroup.SURVIVAL, Icons.Rounded.Forest),
    CatalogPreset("Emergency Prep", "ready", "", PackCategoryGroup.SURVIVAL, Icons.Rounded.Warning),
    CatalogPreset("Zimgit Survival", "zimgit", "", PackCategoryGroup.SURVIVAL, Icons.Rounded.Forest),
    CatalogPreset("Appropedia", "appropedia", "", PackCategoryGroup.SURVIVAL, Icons.Rounded.Grass),
    CatalogPreset("Sustainability", "sustainability", "eng", PackCategoryGroup.SURVIVAL, Icons.Rounded.Grass),

    // DIY, Workshop & Craft
    CatalogPreset("Woodworking", "woodworking", "eng", PackCategoryGroup.DIY_CRAFT, Icons.Rounded.Carpenter),
    CatalogPreset("DIY & Home", "diy", "eng", PackCategoryGroup.DIY_CRAFT, Icons.Rounded.Handyman),
    CatalogPreset("iFixit Repair", "ifixit", "eng", PackCategoryGroup.DIY_CRAFT, Icons.Rounded.Build),
    CatalogPreset("Electronics", "electronics", "eng", PackCategoryGroup.DIY_CRAFT, Icons.Rounded.ElectricBolt),
    CatalogPreset("Gardening", "gardening", "eng", PackCategoryGroup.DIY_CRAFT, Icons.Rounded.Grass),
    CatalogPreset("Bicycles", "bicycles", "eng", PackCategoryGroup.DIY_CRAFT, Icons.Rounded.Build),

    // Cooking & Food
    CatalogPreset("Cooking Recipes", "cooking", "eng", PackCategoryGroup.COOKING, Icons.Rounded.Restaurant),
    CatalogPreset("Food & Nutrition", "food", "", PackCategoryGroup.COOKING, Icons.Rounded.Restaurant),

    // Medical & First Aid
    CatalogPreset("Medical (WikiMed)", "wikimed", "eng", PackCategoryGroup.MEDICAL, Icons.Rounded.LocalHospital),
    CatalogPreset("Health & Care", "health", "eng", PackCategoryGroup.MEDICAL, Icons.Rounded.MedicalServices),
    CatalogPreset("Medicine", "medicine", "", PackCategoryGroup.MEDICAL, Icons.Rounded.LocalHospital),

    // Army, Field Manuals, Comms & Mechanics
    CatalogPreset("Military & Army", "military", "", PackCategoryGroup.ARMY_FIELD, Icons.Rounded.Shield),
    CatalogPreset("Amateur Radio", "ham", "eng", PackCategoryGroup.ARMY_FIELD, Icons.Rounded.Radio),
    CatalogPreset("Auto & Mechanics", "mechanics", "eng", PackCategoryGroup.ARMY_FIELD, Icons.Rounded.DirectionsCar),
    CatalogPreset("Astronomy", "astronomy", "eng", PackCategoryGroup.ARMY_FIELD, Icons.Rounded.Explore)
)

private val ModelPresets = listOf(
    "SmolLM2-360M" to "SmolLM2 360M",
    "Qwen2.5-0.5B" to "Qwen2.5 0.5B",
    "Qwen3-0.6B" to "Qwen3 0.6B",
    "Llama-3.2-1B" to "Llama 3.2 1B",
    "TinyLlama-1.1B" to "TinyLlama 1.1B",
    "gemma-3-1b" to "Gemma 3 1B"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineDownloadHub(
    hardware: HardwareSnapshot,
    catalog: List<KiwixCatalogEntry>,
    catalogLoading: Boolean,
    catalogError: String?,
    activeDownloadId: String?,
    activeDownloadProgress: Float,
    activeDownloadLabel: String,
    downloadError: String?,
    lastSavedPackName: String?,
    wikiResults: List<WikiSearchResult>,
    wikiLoading: Boolean,
    hfModels: List<HfGgufModel>,
    hfLoading: Boolean,
    hfError: String?,
    selectedHfRepoId: String?,
    hfFiles: List<HfGgufFile>,
    hfFilesLoading: Boolean,
    onLoadCatalog: (query: String, lang: String) -> Unit,
    onDownloadEntry: (KiwixCatalogEntry) -> Unit,
    onCancelDownload: () -> Unit,
    onDismissDownloadError: () -> Unit,
    onDismissLastSavedPack: () -> Unit,
    onClearPartialDownloads: () -> Unit,
    onOpenVault: () -> Unit,
    onSearchWikipedia: (String) -> Unit,
    onSaveWikiArticle: (String) -> Unit,
    onLoadHfModels: (String) -> Unit,
    onToggleHfRepo: (String) -> Unit,
    onDownloadHfGguf: (HfGgufFile) -> Unit,
    installedPacks: List<PackEntryEntity> = emptyList(),
    storageVolumes: List<StorageVolumeOption> = emptyList(),
    selectedVolumeId: String = StorageLocationManager.PREF_AUTO,
    customSafTreeUri: String? = null,
    onSelectStorageVolume: (String) -> Unit = {},
    onPickCustomSafFolder: () -> Unit = {},
    onClearCustomSafFolder: () -> Unit = {},
    onOpenPack: (PackEntryEntity) -> Unit = {},
    openModelsNonce: Int = 0,
    modifier: Modifier = Modifier
) {
    var hubMode by rememberSaveable { mutableIntStateOf(if (openModelsNonce > 0) 1 else 0) } // 0 = Knowledge, 1 = AI Models
    var selectedCategoryGroup by remember { mutableStateOf(PackCategoryGroup.ALL) }
    var selectedPreset by remember { mutableStateOf(KiwixPresets.first()) }
    var selectedModelPreset by remember { mutableStateOf(ModelPresets.first()) }
    var wikiQuery by remember { mutableStateOf("") }
    var customKiwixQuery by remember { mutableStateOf("") }
    var customHfQuery by remember { mutableStateOf("") }

    val visiblePresets = remember(selectedCategoryGroup) {
        if (selectedCategoryGroup == PackCategoryGroup.ALL) KiwixPresets
        else KiwixPresets.filter { it.group == selectedCategoryGroup }
    }

    // Cache existing local files once per packs update to avoid disk I/O during scrolling.
    val existingLocalSizes = remember(installedPacks) {
        installedPacks
            .filter { !it.localFilePath.isNullOrBlank() }
            .mapNotNull { pack ->
                val f = File(pack.localFilePath!!)
                if (f.exists() && f.length() > 0L) pack.id to f.length() else null
            }
            .toMap()
    }

    LaunchedEffect(openModelsNonce) {
        if (openModelsNonce > 0) {
            hubMode = 1
        }
    }

    LaunchedEffect(hubMode) {
        if (hubMode == 0 && catalog.isEmpty()) {
            onLoadCatalog(selectedPreset.query, selectedPreset.lang)
        } else if (hubMode == 1 && hfModels.isEmpty()) {
            onLoadHfModels(selectedModelPreset.first)
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (downloadError != null) {
            item(key = "download_error_banner") {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "Package Download Failed",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            IconButton(onClick = onDismissDownloadError) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Dismiss download error",
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                        Text(
                            text = downloadError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onClearPartialDownloads,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Clear Partial Files", style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(onClick = onDismissDownloadError) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }

        if (lastSavedPackName != null) {
            item(key = "download_saved_banner") {
                Surface(
                    color = NomadTheme.colors.okContainer,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, NomadTheme.colors.ok.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = NomadTheme.colors.ok,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    "Saved to Vault",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NomadTheme.colors.ok
                                )
                                Text(
                                    lastSavedPackName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                onDismissLastSavedPack()
                                onOpenVault()
                            }) {
                                Text("Open Vault")
                            }
                            IconButton(onClick = onDismissLastSavedPack) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss saved notice")
                            }
                        }
                    }
                }
            }
        }

        item(key = "hub_mode_toggle") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = hubMode == 0,
                    onClick = { hubMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("download_hub_knowledge")
                ) {
                    Text("Wikipedia & Kiwix", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
                SegmentedButton(
                    selected = hubMode == 1,
                    onClick = { hubMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("download_hub_models")
                ) {
                    Text("AI Models (GGUF)", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        item(key = "download_location_card") {
            DownloadLocationCard(
                volumes = storageVolumes,
                selectedVolumeId = selectedVolumeId,
                customSafTreeUri = customSafTreeUri,
                onSelectVolume = onSelectStorageVolume,
                onPickCustomFolder = onPickCustomSafFolder,
                onClearCustomFolder = onClearCustomSafFolder
            )
        }

        if (hubMode == 1) {
            item(key = "hf_header") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Hugging Face GGUF Model Hub", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Live public API · Resumable download, SHA-256 & GGUF header check",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            "Device budget: ≤${hardware.tier.llmRamBudgetMb} MB (${hardware.tier.shortBadge}). Downloaded .gguf models run directly offline in Ask via llama.cpp (CPU).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ModelPresets) { preset ->
                                val active = preset.first == selectedModelPreset.first && customHfQuery.isBlank()
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            selectedModelPreset = preset
                                            customHfQuery = ""
                                            onLoadHfModels(preset.first)
                                        }
                                        .testTag("hf_preset_${preset.first}"),
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        preset.second,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = customHfQuery,
                            onValueChange = { customHfQuery = it },
                            placeholder = { Text("Search Hugging Face GGUF models…", style = MaterialTheme.typography.bodySmall) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { if (customHfQuery.isNotBlank()) onLoadHfModels(customHfQuery.trim()) }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hf_search_input"),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )
                    }
                }
            }

            if (hfLoading) {
                item(key = "hf_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Querying huggingface.co…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else if (hfError != null) {
                item(key = "hf_error") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(hfError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = { onLoadHfModels(customHfQuery.ifBlank { selectedModelPreset.first }) }) {
                                Text("Retry Hugging Face")
                            }
                        }
                    }
                }
            } else {
                items(hfModels, key = { it.repoId }) { repo ->
                    val expanded = selectedHfRepoId == repo.repoId
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            1.dp,
                            if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleHfRepo(repo.repoId) },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(repo.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${repo.author} · ${repo.downloads} dl · ${repo.likes} likes",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (expanded) "Collapse files" else "Show GGUF files"
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                LicenseBadge(label = repo.licenseTag, isWarning = repo.isLicenseRestricted)
                            }
                            if (expanded) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                if (hfFilesLoading) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text("Listing .gguf quant files…", style = MaterialTheme.typography.bodySmall)
                                    }
                                } else if (hfFiles.isEmpty()) {
                                    Text("No direct .gguf files found in repo main branch.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    hfFiles.take(8).forEach { file ->
                                        val dlKey = "hf:${file.repoId}/${file.fileName}"
                                        val isDownloading = activeDownloadId == dlKey
                                        val fits = file.estRamMb <= hardware.tier.llmRamBudgetMb
                                        val localMatch = remember(installedPacks, existingLocalSizes, file) {
                                            matchGgufPack(file, installedPacks, existingLocalSizes)
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(
                                                0.75.dp,
                                                when {
                                                    isDownloading -> NomadTheme.colors.ok
                                                    localMatch?.hasUpdate == true -> NomadTheme.colors.warn
                                                    localMatch != null -> NomadTheme.colors.ok.copy(alpha = 0.65f)
                                                    else -> MaterialTheme.colorScheme.outlineVariant
                                                }
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                                            style = MaterialTheme.typography.labelSmall,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            "${file.quantHint} · ${file.sizeLabel} · ~${file.estRamMb} MB RAM",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        if (file.offlineTierLabel.isNotBlank()) {
                                                            Spacer(Modifier.height(3.dp))
                                                            StatusTag(
                                                                label = file.offlineTierLabel,
                                                                toneColor = if (file.isRecommendedOffline) NomadTheme.colors.ok else NomadTheme.colors.warn,
                                                                containerColor = if (file.isRecommendedOffline) NomadTheme.colors.okContainer else NomadTheme.colors.warnContainer
                                                            )
                                                        }
                                                    }
                                                    when {
                                                        localMatch?.hasUpdate == true -> StatusTag(
                                                            label = "UPDATE",
                                                            toneColor = NomadTheme.colors.warn,
                                                            containerColor = NomadTheme.colors.warnContainer
                                                        )
                                                        localMatch != null -> StatusTag(
                                                            label = "DOWNLOADED",
                                                            toneColor = NomadTheme.colors.ok,
                                                            containerColor = NomadTheme.colors.okContainer
                                                        )
                                                        else -> StatusTag(
                                                            label = if (fits) "FITS" else "HEAVY",
                                                            toneColor = if (fits) NomadTheme.colors.ok else NomadTheme.colors.warn,
                                                            containerColor = if (fits) NomadTheme.colors.okContainer else NomadTheme.colors.warnContainer
                                                        )
                                                    }
                                                }
                                                if (isDownloading) {
                                                    LinearProgressIndicator(
                                                        progress = { activeDownloadProgress },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(6.dp)
                                                            .clip(RoundedCornerShape(999.dp)),
                                                        color = NomadTheme.colors.ok
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            "${(activeDownloadProgress * 100).toInt()}% · $activeDownloadLabel",
                                                            fontFamily = MonoFontFamily,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = NomadTheme.colors.ok
                                                        )
                                                        IconButton(onClick = onCancelDownload) {
                                                            Icon(
                                                                Icons.Rounded.Cancel,
                                                                contentDescription = "Pause download",
                                                                tint = MaterialTheme.colorScheme.error
                                                            )
                                                        }
                                                    }
                                                } else if (localMatch != null) {
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Button(
                                                            onClick = { onOpenPack(localMatch.pack) },
                                                            shape = RoundedCornerShape(8.dp),
                                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                            modifier = Modifier.testTag("open_gguf_${localMatch.pack.id}")
                                                        ) {
                                                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("Open", style = MaterialTheme.typography.labelMedium)
                                                        }
                                                        if (localMatch.hasUpdate) {
                                                            OutlinedButton(
                                                                onClick = { onDownloadHfGguf(file) },
                                                                enabled = activeDownloadId == null,
                                                                shape = RoundedCornerShape(8.dp),
                                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                                modifier = Modifier.testTag("update_gguf_${localMatch.pack.id}")
                                                            ) {
                                                                Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                Spacer(Modifier.width(6.dp))
                                                                Text("Update (${file.sizeLabel})", style = MaterialTheme.typography.labelMedium)
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    Button(
                                                        onClick = { onDownloadHfGguf(file) },
                                                        enabled = activeDownloadId == null,
                                                        shape = RoundedCornerShape(8.dp),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Download .gguf (${file.sizeLabel})", style = MaterialTheme.typography.labelMedium)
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
            return@LazyColumn
        }
        // 1. Instant Real Wikipedia Article Saver
        item(key = "wiki_instant_card") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Save Wikipedia Articles Offline", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Live en.wikipedia.org API · Instant reading & Ask citations",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = wikiQuery,
                            onValueChange = { wikiQuery = it },
                            placeholder = { Text("e.g. Water purification, First aid…", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearchWikipedia(wikiQuery) }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wiki_search_input"),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )
                        Button(
                            onClick = { onSearchWikipedia(wikiQuery) },
                            enabled = !wikiLoading && wikiQuery.trim().length >= 2,
                            modifier = Modifier.testTag("wiki_search_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (wikiLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Search")
                            }
                        }
                    }

                    if (wikiResults.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            wikiResults.take(6).forEach { item ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                item.snippet,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onSaveWikiArticle(item.title) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Save", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Real Kiwix OPDS v2 ZIM Catalog (Wikipedia, Kolibri/Khan/PhET, Medical, Books)
        item(key = "kiwix_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.School, contentDescription = null, tint = NomadTheme.colors.ok)
                    Column {
                        Text("Kiwix & Kolibri OpenZIM Library", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Live library.kiwix.org OPDS v2 feed · Real HTTPS .zim downloads",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Category group pills (All, Survival, DIY & Craft, Cooking, Medical, Army & Field, Learn)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PackCategoryGroup.entries) { group ->
                        val active = group == selectedCategoryGroup
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedCategoryGroup = group
                                    customKiwixQuery = ""
                                    val first = if (group == PackCategoryGroup.ALL) KiwixPresets.first()
                                    else KiwixPresets.first { it.group == group }
                                    selectedPreset = first
                                    onLoadCatalog(first.query, first.lang)
                                }
                                .testTag("kiwix_group_${group.name.lowercase()}"),
                            color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = group.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Topic preset chips with icons (live library.kiwix.org queries)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(visiblePresets) { preset ->
                        val active = preset.label == selectedPreset.label && customKiwixQuery.isBlank()
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    selectedPreset = preset
                                    customKiwixQuery = ""
                                    onLoadCatalog(preset.query, preset.lang)
                                }
                                .testTag("kiwix_preset_${preset.query}"),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = preset.icon,
                                    contentDescription = null,
                                    tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customKiwixQuery,
                    onValueChange = { customKiwixQuery = it },
                    placeholder = { Text("Search all Kiwix ZIM archives…", style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (customKiwixQuery.isNotBlank()) onLoadCatalog(customKiwixQuery.trim(), "")
                        }
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
            }
        }

        if (catalogLoading) {
            item(key = "kiwix_loading") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Querying library.kiwix.org…", style = MaterialTheme.typography.bodySmall)
                }
            }
        } else if (catalogError != null) {
            item(key = "kiwix_error") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(catalogError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = { onLoadCatalog(selectedPreset.query, selectedPreset.lang) }) {
                            Text("Retry Live Catalog")
                        }
                    }
                }
            }
        } else {
            items(catalog, key = { it.id }) { entry ->
                val isDownloading = activeDownloadId == entry.id
                val localMatch = remember(installedPacks, existingLocalSizes, entry) {
                    matchZimPack(entry, installedPacks, existingLocalSizes)
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        1.dp,
                        when {
                            isDownloading -> NomadTheme.colors.ok
                            localMatch?.hasUpdate == true -> NomadTheme.colors.warn
                            localMatch != null -> NomadTheme.colors.ok.copy(alpha = 0.6f)
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            ZimPackageThumbnail(
                                title = entry.title,
                                zimFilePath = localMatch?.pack?.localFilePath,
                                remoteUrl = entry.thumbnailUrl,
                                size = 50.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${entry.language.uppercase()} · ${entry.sizeLabel}" +
                                        if (entry.articleCount > 0) " · ${entry.articleCount} articles" else "",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (entry.updated.isNotBlank()) {
                                    LicenseBadge(label = entry.updated)
                                }
                                if (localMatch?.hasUpdate == true) {
                                    StatusTag(
                                        label = "UPDATE",
                                        toneColor = NomadTheme.colors.warn,
                                        containerColor = NomadTheme.colors.warnContainer
                                    )
                                } else if (localMatch != null) {
                                    StatusTag(
                                        label = "DOWNLOADED",
                                        toneColor = NomadTheme.colors.ok,
                                        containerColor = NomadTheme.colors.okContainer
                                    )
                                }
                            }
                        }

                        Text(
                            text = entry.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (isDownloading) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinearProgressIndicator(
                                    progress = { activeDownloadProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = NomadTheme.colors.ok
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${(activeDownloadProgress * 100).toInt()}% · $activeDownloadLabel",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NomadTheme.colors.ok
                                    )
                                    IconButton(onClick = onCancelDownload) {
                                        Icon(
                                            Icons.Rounded.Cancel,
                                            contentDescription = "Cancel download",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        } else if (localMatch != null) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onOpenPack(localMatch.pack) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("open_zim_${localMatch.pack.id}")
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open", style = MaterialTheme.typography.labelLarge)
                                }
                                if (localMatch.hasUpdate) {
                                    OutlinedButton(
                                        onClick = { onDownloadEntry(entry) },
                                        enabled = activeDownloadId == null,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        modifier = Modifier.testTag("update_zim_${localMatch.pack.id}")
                                    ) {
                                        Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Update (${entry.sizeLabel})", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onDownloadEntry(entry) },
                                    enabled = activeDownloadId == null,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Download .zim (${entry.sizeLabel})", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun matchZimPack(
    entry: KiwixCatalogEntry,
    packs: List<PackEntryEntity>,
    existingLocalSizes: Map<String, Long>
): LocalPackMatch? {
    val exactId = "zim_${entry.id.hashCode().toUInt()}"
    val series = entry.seriesKey
    val candidates = packs.filter { it.kind == "ZIM" && existingLocalSizes.containsKey(it.id) }
    val matched = candidates.firstOrNull { it.id == exactId }
        ?: candidates.firstOrNull { !it.sourceKey.isNullOrBlank() && it.sourceKey == series }
        ?: candidates.firstOrNull { it.sourceKey.isNullOrBlank() && it.name.equals(entry.title, ignoreCase = true) }
        ?: return null

    val localBytes = existingLocalSizes[matched.id] ?: 0L
    val newerDate = entry.updated.isNotBlank() &&
        !matched.remoteVersion.isNullOrBlank() &&
        entry.updated > matched.remoteVersion
    val differentReleaseId = matched.remoteVersion.isNullOrBlank() && matched.id != exactId
    val sizeChanged = when {
        entry.sizeBytes <= 0L -> false
        matched.remoteSizeBytes != null -> abs(entry.sizeBytes - matched.remoteSizeBytes) > 4096L
        localBytes > 0L -> abs(entry.sizeBytes - localBytes) > 512L * 1024L
        else -> false
    }

    return LocalPackMatch(
        pack = matched,
        fileSizeBytes = localBytes,
        hasUpdate = newerDate || differentReleaseId || sizeChanged
    )
}

private fun matchGgufPack(
    file: HfGgufFile,
    packs: List<PackEntryEntity>,
    existingLocalSizes: Map<String, Long>
): LocalPackMatch? {
    val exactId = "gguf_${(file.repoId + "/" + file.fileName).hashCode().toUInt()}"
    val candidates = packs.filter { it.expectedExtension.equals("gguf", ignoreCase = true) && existingLocalSizes.containsKey(it.id) }
    val matched = candidates.firstOrNull { it.id == exactId }
        ?: candidates.firstOrNull { !it.sourceKey.isNullOrBlank() && it.sourceKey == file.sourceKey }
        ?: return null

    val localBytes = existingLocalSizes[matched.id] ?: 0L
    val shaChanged = !file.remoteSha256.isNullOrBlank() &&
        !matched.localSha256.isNullOrBlank() &&
        !file.remoteSha256.equals(matched.localSha256, ignoreCase = true)
    val sizeChanged = file.remoteSha256.isNullOrBlank() &&
        file.sizeBytes > 0L &&
        localBytes > 0L &&
        abs(file.sizeBytes - localBytes) > 4096L

    return LocalPackMatch(
        pack = matched,
        fileSizeBytes = localBytes,
        hasUpdate = shaChanged || sizeChanged
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadLocationCard(
    volumes: List<StorageVolumeOption>,
    selectedVolumeId: String,
    customSafTreeUri: String?,
    onSelectVolume: (String) -> Unit,
    onPickCustomFolder: () -> Unit,
    onClearCustomFolder: () -> Unit
) {
    val activeVolume = remember(volumes, selectedVolumeId) {
        volumes.firstOrNull { it.id == selectedVolumeId }
            ?: volumes.firstOrNull { !it.isRemovableSd && it.id.startsWith("ext:") }
            ?: volumes.firstOrNull()
    }
    val hasSdCard = remember(volumes) { volumes.any { it.isRemovableSd } }
    val customFolderLabel = remember(customSafTreeUri) {
        StorageLocationManager.formatTreeUriLabel(customSafTreeUri)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (activeVolume?.isRemovableSd == true) Icons.Rounded.SdCard else Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = if (activeVolume?.isRemovableSd == true) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Save Location: ${activeVolume?.label ?: "Internal Storage"}",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeVolume?.subtitle ?: "App-private storage",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = onPickCustomFolder,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("choose_sd_folder_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SD Folder", style = MaterialTheme.typography.labelSmall)
                }
            }

            if (volumes.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    volumes.forEach { vol ->
                        val selected = vol.id == activeVolume?.id
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onSelectVolume(vol.id) }
                                .testTag("storage_volume_${if (vol.isRemovableSd) "sd" else vol.id.substringBefore(':')}"),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (vol.isRemovableSd) Icons.Rounded.SdCard else Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${vol.label} (${vol.freeLabel})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (!hasSdCard) {
                Text(
                    text = "No removable MicroSD card detected — tap SD Folder to choose any external folder.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (customFolderLabel != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Auto-copy to: $customFolderLabel",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = NomadTheme.colors.ok,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearCustomFolder) {
                        Text("Clear", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
