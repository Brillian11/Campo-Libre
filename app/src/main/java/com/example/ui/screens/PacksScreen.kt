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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DetectedStoreRegion
import com.example.core.HardwareSnapshot
import com.example.core.HfGgufFile
import com.example.core.HfGgufModel
import com.example.core.KiwixCatalogEntry
import com.example.core.KolibriCatalogClient
import com.example.core.KolibriChannel
import com.example.core.LoadedModelState
import com.example.core.LocalAppStrings
import com.example.core.ModelRoleClassifier
import com.example.core.OfflineLlmProfile
import com.example.core.ResearchPaperItem
import com.example.core.ResearchSource
import com.example.core.StorageLocationManager
import com.example.core.StorageVolumeOption
import com.example.core.StoreLanguage
import com.example.core.StoreLanguageManager
import com.example.core.WikiSearchResult
import com.example.data.db.BenchmarkResultEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.PackEntryEntity
import com.example.data.db.RoadmapTaskEntity
import com.example.ui.components.LicenseBadge
import com.example.ui.components.StatusTag
import com.example.ui.components.ZimPackageThumbnail
import com.example.ui.store.CatalogVaultView
import com.example.ui.store.FeaturedBannerSpec
import com.example.ui.store.HardwareBenchmarkView
import com.example.ui.store.PlayStoreCuratedVaultRow
import com.example.ui.store.PlayStoreFeaturedCarousel
import com.example.ui.store.PlayStoreHfModelCard
import com.example.ui.store.PlayStoreKolibriRowItem
import com.example.ui.store.PlayStoreSectionHeader
import com.example.ui.store.PlayStoreWikiResultsList
import com.example.ui.store.PlayStoreZimRowItem
import com.example.ui.store.ResearchPaperRowCard
import com.example.ui.store.ResearchSourceChipsRow
import com.example.ui.store.RoadmapTasksView
import com.example.ui.store.SourceEvaluationSheet
import com.example.ui.store.StoreAssetDetail
import com.example.ui.store.StoreAssetDetailDialog
import com.example.ui.store.StoreCategory
import com.example.ui.store.StoreCategoryChipsRow
import com.example.ui.store.StoreEmbeddingPresets
import com.example.ui.store.StoreFilterSheet
import com.example.ui.store.StoreKiwixPresets
import com.example.ui.store.StoreLanguagePickerSheet
import com.example.ui.store.StoreModelPresets
import com.example.ui.store.StoreStorageSettingsSheet
import com.example.ui.store.StoreUtilityView
import com.example.ui.store.WikiQuickSaveSheet
import com.example.ui.store.buildLocalSizeMap
import com.example.ui.store.matchResearchDoc
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme

@Composable
fun PacksScreen(
    packs: List<PackEntryEntity>,
    hardware: HardwareSnapshot,
    packBytesUsed: Long,
    loadedModel: LoadedModelState?,
    roadmapTasks: List<RoadmapTaskEntity>,
    benchmarks: List<BenchmarkResultEntity>,
    isBusy: Boolean,
    kiwixCatalog: List<KiwixCatalogEntry>,
    kiwixLoading: Boolean,
    kiwixError: String?,
    kolibriCatalog: List<KolibriChannel> = emptyList(),
    kolibriLoading: Boolean = false,
    kolibriError: String? = null,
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
    hfEmbedModels: List<HfGgufModel> = emptyList(),
    hfEmbedLoading: Boolean = false,
    hfEmbedError: String? = null,
    selectedHfRepoId: String?,
    hfFiles: List<HfGgufFile>,
    hfFilesLoading: Boolean,
    onLoadKiwixCatalog: (String, String) -> Unit,
    onLoadMoreKiwix: (String, String) -> Unit = { _, _ -> },
    onDownloadKiwixEntry: (KiwixCatalogEntry) -> Unit,
    onLoadKolibriCatalog: (String, String) -> Unit = { _, _ -> },
    onDownloadKolibriChannel: (KolibriChannel) -> Unit = {},
    onCancelDownload: () -> Unit,
    onDismissDownloadError: () -> Unit,
    onDismissLastSavedPack: () -> Unit,
    onClearPartialDownloads: () -> Unit,
    onSearchWikipedia: (String) -> Unit,
    onSaveWikiArticle: (String) -> Unit,
    onLoadHfModels: (String) -> Unit,
    onLoadHfEmbedModels: (String) -> Unit = {},
    onToggleHfRepo: (String) -> Unit,
    onDownloadHfGguf: (HfGgufFile) -> Unit,
    onImportPack: (PackEntryEntity, Uri) -> Unit,
    onExportPack: (PackEntryEntity, Uri) -> Unit,
    onReverifyPack: (PackEntryEntity) -> Unit,
    onInspectZimPack: (PackEntryEntity) -> Unit,
    onInspectGgufPack: (PackEntryEntity) -> Unit,
    onLoadGgufPack: (PackEntryEntity) -> Unit,
    onUnloadGgufModel: () -> Unit,
    onRemovePack: (PackEntryEntity) -> Unit,
    onRefreshHardware: () -> Unit,
    onRunBenchmarks: () -> Unit,
    onToggleRoadmapTask: (RoadmapTaskEntity) -> Unit,
    offlineLlmProfile: OfflineLlmProfile = OfflineLlmProfile.BALANCED,
    onSelectOfflineLlmProfile: (OfflineLlmProfile) -> Unit = {},
    onRunLlmThreadBenchmark: () -> Unit = {},
    storageVolumes: List<StorageVolumeOption> = emptyList(),
    selectedVolumeId: String = StorageLocationManager.PREF_AUTO,
    customSafTreeUri: String? = null,
    onSelectStorageVolume: (String) -> Unit = {},
    onSelectCustomSafFolder: (Uri?) -> Unit = {},
    openModelsNonce: Int = 0,
    externalSearchQuery: String = "",
    externalSearchSubmitNonce: Int = 0,
    onExternalSearchQueryChange: (String) -> Unit = {},
    openStorageNonce: Int = 0,
    openVaultNonce: Int = 0,
    openWikiNonce: Int = 0,
    openHardwareNonce: Int = 0,
    openRoadmapNonce: Int = 0,
    openSourcesEvalNonce: Int = 0,
    detectedStoreRegion: DetectedStoreRegion? = null,
    storeLanguage: StoreLanguage = StoreLanguageManager.ENGLISH,
    onSelectStoreLanguage: (StoreLanguage) -> Unit = {},
    researchResults: List<ResearchPaperItem> = emptyList(),
    researchLoading: Boolean = false,
    researchWarnings: List<String> = emptyList(),
    selectedResearchSource: ResearchSource = ResearchSource.ALL,
    researchDownloadId: String? = null,
    researchDownloadProgress: Float = 0f,
    researchDownloadLabel: String = "",
    resolvingDoiId: String? = null,
    onSearchResearch: (String, ResearchSource) -> Unit = { _, _ -> },
    onSelectResearchSource: (ResearchSource) -> Unit = {},
    onDownloadResearchPdf: (ResearchPaperItem) -> Unit = {},
    onResolveUnpaywall: (ResearchPaperItem) -> Unit = {},
    docs: List<KnowledgeDocEntity> = emptyList(),
    openFilterNonce: Int = 0,
    onOpenDoc: (KnowledgeDocEntity) -> Unit = {},
    onDeleteDoc: (KnowledgeDocEntity) -> Unit = {},
    onActiveFilterCountChange: (Int) -> Unit = {},
    lastRepoSyncMs: Long = 0L,
    onRefreshRepositories: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedCategory by rememberSaveable { mutableStateOf(StoreCategory.FOR_YOU) }
    var activeUtility by rememberSaveable { mutableStateOf(StoreUtilityView.HOME) }
    var showStorageSheet by remember { mutableStateOf(false) }
    var showWikiSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showSourcesEvalSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showKolibriIdDialog by remember { mutableStateOf(false) }
    var kolibriIdInput by remember { mutableStateOf("") }
    var kolibriIdError by remember { mutableStateOf<String?>(null) }
    var kolibriIdBusy by remember { mutableStateOf(false) }
    var selectedKolibriTopic by rememberSaveable { mutableStateOf("All") }
    val storeScope = rememberCoroutineScope()
    var activeAssetDetail by remember { mutableStateOf<StoreAssetDetail?>(null) }
    val searchQuery = externalSearchQuery
    var submittedQuery by rememberSaveable { mutableStateOf("") }
    var selectedModelPreset by remember { mutableStateOf(StoreModelPresets.first()) }
    var selectedEmbedPreset by remember { mutableStateOf(StoreEmbeddingPresets.first()) }
    var selectedPresetLabel by remember {
        mutableStateOf(
            StoreKiwixPresets.firstOrNull { it.query == "wikipedia" }?.label
                ?: StoreKiwixPresets.first().label
        )
    }
    var activeKiwixQuery by rememberSaveable { mutableStateOf("wikipedia") }
    var activeKiwixLang by rememberSaveable { mutableStateOf("eng") }
    var selectedResearchTopic by rememberSaveable { mutableStateOf("first aid survival") }

    var pendingPackForImport by remember { mutableStateOf<PackEntryEntity?>(null) }
    var pendingPackForExport by remember { mutableStateOf<PackEntryEntity?>(null) }

    val existingLocalSizes = remember(packs) { buildLocalSizeMap(packs) }
    val installedPacks = remember(packs) { packs.filter { !it.localFilePath.isNullOrBlank() } }
    val isSearchActive = searchQuery.trim().isNotEmpty() || submittedQuery.isNotEmpty()
    val effectiveKiwixLang: (String) -> String = { fallback ->
        if (storeLanguage.isAll) "" else storeLanguage.code3.ifBlank { fallback }
    }
    val loadKiwixWithTracking: (String, String) -> Unit = { q, lang ->
        activeKiwixQuery = q
        activeKiwixLang = lang
        onLoadKiwixCatalog(q, lang)
    }

    val runUnifiedSearch: () -> Unit = {
        val q = searchQuery.trim()
        if (q.isNotEmpty()) {
            activeUtility = StoreUtilityView.HOME
            submittedQuery = q
            if (q.length >= 2) {
                onSearchWikipedia(q)
                onSearchResearch(q, selectedResearchSource)
            }
            loadKiwixWithTracking(q, effectiveKiwixLang(""))
            onLoadKolibriCatalog(q, if (storeLanguage.isAll) "" else storeLanguage.code2)
            onLoadHfModels(q)
            onLoadHfEmbedModels(q)
        }
    }

    val clearUnifiedSearch: () -> Unit = {
        onExternalSearchQueryChange("")
        submittedQuery = ""
        val fallbackPreset = StoreKiwixPresets.firstOrNull { it.query == "wikipedia" } ?: StoreKiwixPresets.first()
        selectedPresetLabel = fallbackPreset.label
        loadKiwixWithTracking(fallbackPreset.query, effectiveKiwixLang(fallbackPreset.lang))
        onLoadKolibriCatalog("", if (storeLanguage.isAll) "" else storeLanguage.code2)
        onLoadHfModels(selectedModelPreset.first)
        onLoadHfEmbedModels(selectedEmbedPreset.first)
    }

    LaunchedEffect(externalSearchSubmitNonce) {
        if (externalSearchSubmitNonce > 0) runUnifiedSearch()
    }
    LaunchedEffect(externalSearchQuery) {
        if (externalSearchQuery.isBlank() && submittedQuery.isNotEmpty()) {
            submittedQuery = ""
            val fallbackPreset = StoreKiwixPresets.firstOrNull { it.query == "wikipedia" } ?: StoreKiwixPresets.first()
            selectedPresetLabel = fallbackPreset.label
            loadKiwixWithTracking(fallbackPreset.query, effectiveKiwixLang(fallbackPreset.lang))
            onLoadKolibriCatalog("", if (storeLanguage.isAll) "" else storeLanguage.code2)
            onLoadHfModels(selectedModelPreset.first)
            onLoadHfEmbedModels(selectedEmbedPreset.first)
        }
    }
    LaunchedEffect(openStorageNonce) { if (openStorageNonce > 0) showStorageSheet = true }
    LaunchedEffect(openVaultNonce) { if (openVaultNonce > 0) activeUtility = StoreUtilityView.VAULT }
    LaunchedEffect(openWikiNonce) { if (openWikiNonce > 0) showWikiSheet = true }
    LaunchedEffect(openHardwareNonce) { if (openHardwareNonce > 0) activeUtility = StoreUtilityView.HARDWARE }
    LaunchedEffect(openRoadmapNonce) { if (openRoadmapNonce > 0) activeUtility = StoreUtilityView.ROADMAP }
    LaunchedEffect(openSourcesEvalNonce) { if (openSourcesEvalNonce > 0) showSourcesEvalSheet = true }
    LaunchedEffect(openFilterNonce) { if (openFilterNonce > 0) showFilterSheet = true }

    val activeFilterCount = (if (selectedResearchSource != ResearchSource.ALL) 1 else 0) +
        (if (selectedResearchTopic != "first aid survival") 1 else 0) +
        (if (!storeLanguage.isAll && storeLanguage.code2 != (detectedStoreRegion?.language?.code2 ?: "en")) 1 else 0) +
        (if (selectedModelPreset.first != StoreModelPresets.first().first) 1 else 0)
    LaunchedEffect(activeFilterCount) {
        onActiveFilterCountChange(activeFilterCount)
    }

    LaunchedEffect(openModelsNonce) {
        if (openModelsNonce > 0) {
            activeUtility = StoreUtilityView.HOME
            selectedCategory = StoreCategory.AI_MODELS
            if (hfModels.isEmpty()) onLoadHfModels(selectedModelPreset.first)
            onLoadHfEmbedModels(selectedEmbedPreset.first)
        }
    }

    // Refresh live downloadable recommendations whenever category or store language changes
    LaunchedEffect(selectedCategory, storeLanguage.code2, storeLanguage.code3) {
        when (selectedCategory) {
            StoreCategory.AI_MODELS -> {
                if (hfModels.isEmpty()) onLoadHfModels(selectedModelPreset.first)
                onLoadHfEmbedModels(selectedEmbedPreset.first)
            }
            StoreCategory.RESEARCH -> {
                val q = submittedQuery.ifBlank { selectedResearchTopic }
                onSearchResearch(q, selectedResearchSource)
            }
            StoreCategory.KOLIBRI -> {
                onLoadKolibriCatalog(submittedQuery, if (storeLanguage.isAll) "" else storeLanguage.code2)
            }
            StoreCategory.FOR_YOU -> {
                val activePreset = StoreKiwixPresets.firstOrNull { it.label == selectedPresetLabel }
                val activeQuery = submittedQuery.ifBlank { activePreset?.query ?: "wikipedia" }
                val activeLang = if (activePreset != null && activePreset.query.isBlank() && activePreset.lang.isBlank()) {
                    ""
                } else {
                    effectiveKiwixLang(activePreset?.lang ?: "eng")
                }
                loadKiwixWithTracking(activeQuery, activeLang)
                if (kolibriCatalog.isEmpty()) {
                    onLoadKolibriCatalog(submittedQuery, if (storeLanguage.isAll) "" else storeLanguage.code2)
                }
                if (hfModels.isEmpty()) onLoadHfModels(selectedModelPreset.first)
                if (researchResults.isEmpty()) onSearchResearch(selectedResearchTopic, selectedResearchSource)
            }
            else -> {
                val first = StoreKiwixPresets.firstOrNull { it.category == selectedCategory && it.query.isNotBlank() }
                    ?: StoreKiwixPresets.firstOrNull { it.category == selectedCategory }
                if (first != null) {
                    selectedPresetLabel = first.label
                    val presetLang = if (first.query.isBlank() && first.lang.isBlank()) "" else effectiveKiwixLang(first.lang)
                    loadKiwixWithTracking(first.query, presetLang)
                }
                if (selectedCategory == StoreCategory.LEARN) {
                    onLoadKolibriCatalog(submittedQuery, if (storeLanguage.isAll) "" else storeLanguage.code2)
                }
            }
        }
    }

    val packPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val pack = pendingPackForImport
        pendingPackForImport = null
        if (uri != null && pack != null) onImportPack(pack, uri)
    }

    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val pack = pendingPackForExport
        pendingPackForExport = null
        if (uri != null && pack != null) onExportPack(pack, uri)
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) onSelectCustomSafFolder(uri)
    }

    if (activeUtility != StoreUtilityView.HOME) {
        BackHandler { activeUtility = StoreUtilityView.HOME }
    }

    val openPackSmart: (PackEntryEntity) -> Unit = { pack ->
        if (pack.expectedExtension.equals("gguf", ignoreCase = true)) onInspectGgufPack(pack)
        else onInspectZimPack(pack)
    }

    val featuredBanners = remember(hardware.tier.shortBadge) {
        listOf(
            FeaturedBannerSpec(
                id = "open_research",
                badge = "10+ Open APIs",
                headline = "OpenAlex, arXiv, Europe PMC, DOAJ, Zenodo, HAL, Archive & Books.",
                title = "Open-Access Research Hub",
                subtitle = "Legal PDFs · Save straight to Library",
                actionLabel = "Explore",
                actionCaption = "Zero paywalls",
                imageRes = R.drawable.img_field_hero_1797788879940,
                gradientStart = Color(0xFF0D47A1),
                gradientEnd = Color(0xFF102027),
                icon = Icons.Rounded.Public,
                iconTint = Color(0xFF1565C0),
                onAction = { selectedCategory = StoreCategory.RESEARCH }
            ),
            FeaturedBannerSpec(
                id = "field_library",
                badge = "Live Catalog",
                headline = "Download survival, woodworking, DIY & cooking guides.",
                title = "Field Knowledge Packs",
                subtitle = "Kiwix OpenZIM · Real HTTPS downloads",
                actionLabel = "Browse",
                actionCaption = "Free OpenZIM",
                imageRes = null,
                gradientStart = Color(0xFF263238),
                gradientEnd = Color(0xFF102027),
                icon = Icons.Rounded.Public,
                iconTint = Color(0xFF00695C),
                onAction = { selectedCategory = StoreCategory.SURVIVAL }
            ),
            FeaturedBannerSpec(
                id = "local_ai",
                badge = "Fits ${hardware.tier.shortBadge}",
                headline = "Run compact GGUF models privately with zero internet.",
                title = "Local AI Model Hub",
                subtitle = "Hugging Face · ≤${hardware.tier.llmRamBudgetMb} MB RAM budget",
                actionLabel = "Explore",
                actionCaption = "llama.cpp CPU",
                imageRes = null,
                gradientStart = Color(0xFF4A148C),
                gradientEnd = Color(0xFF1A237E),
                icon = Icons.Rounded.Memory,
                iconTint = Color(0xFF6A1B9A),
                onAction = { selectedCategory = StoreCategory.AI_MODELS }
            ),
            FeaturedBannerSpec(
                id = "medical_pack",
                badge = "Essential",
                headline = "WikiMed first aid & clinical reference right in your pocket.",
                title = "Medical & First Aid",
                subtitle = "Offline ZIM · Emergency ready",
                actionLabel = "Get",
                actionCaption = "Verified",
                imageRes = null,
                gradientStart = Color(0xFF8E0000),
                gradientEnd = Color(0xFF3E2723),
                icon = Icons.Rounded.LocalHospital,
                iconTint = Color(0xFFC62828),
                onAction = { selectedCategory = StoreCategory.MEDICAL }
            )
        )
    }

    val matchingInstalled = remember(installedPacks, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) installedPacks
        else installedPacks.filter {
            it.name.lowercase().contains(q) || it.summary.lowercase().contains(q) || it.kind.lowercase().contains(q)
        }
    }
    val chatbotModels = remember(hfModels) {
        hfModels.filterNot { ModelRoleClassifier.isEmbeddingRepo(it) }
    }

    val categorySubPresets = remember(selectedCategory) {
        if (selectedCategory == StoreCategory.FOR_YOU) StoreKiwixPresets
        else StoreKiwixPresets.filter { it.category == selectedCategory }
    }
    val visibleKiwixChips = remember(selectedCategory, categorySubPresets) {
        (listOfNotNull(
            StoreKiwixPresets.firstOrNull { it.label == "All Kiwix Library" },
            StoreKiwixPresets.firstOrNull { it.label == "wikiHow" }
        ) + categorySubPresets).distinctBy { it.label }
    }

    val researchTopics = remember {
        listOf(
            "Survival" to "wilderness survival",
            "First Aid" to "first aid emergency",
            "Water" to "water purification",
            "Solar" to "solar power off-grid",
            "Botany" to "medicinal plants",
            "Agriculture" to "sustainable agriculture",
            "Physics" to "quantum physics"
        )
    }

    val overflowMenuActions = listOf(
        "Content language (${storeLanguage.nativeName})" to { showLanguageSheet = true },
        "Refresh offline cache now" to onRefreshRepositories,
        "Sources & legal evaluation" to { showSourcesEvalSheet = true },
        "Storage & SD folder" to { showStorageSheet = true },
        "Installed Vault (${packs.count { !it.localFilePath.isNullOrBlank() }})" to {
            activeUtility = StoreUtilityView.VAULT
        },
        "Save Wikipedia article" to { showWikiSheet = true },
        "Hardware & AI profile" to { activeUtility = StoreUtilityView.HARDWARE },
        "Project roadmap" to { activeUtility = StoreUtilityView.ROADMAP },
        "Clear partial downloads" to onClearPartialDownloads
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val s = LocalAppStrings.current
        // Sub-view back bar (shown only inside Vault, Hardware, or Roadmap utilities)
        if (activeUtility != StoreUtilityView.HOME) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = { activeUtility = StoreUtilityView.HOME }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back)
                }
                Text(
                    text = when (activeUtility) {
                        StoreUtilityView.HOME -> s.navStore
                        StoreUtilityView.VAULT -> s.storeVaultTitle
                        StoreUtilityView.HARDWARE -> s.storeHardwareTitle
                        StoreUtilityView.ROADMAP -> s.storeRoadmapTitle
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        when (activeUtility) {
            StoreUtilityView.VAULT -> CatalogVaultView(
                packs = packs,
                hardware = hardware,
                packBytesUsed = packBytesUsed,
                loadedModel = loadedModel,
                isBusy = isBusy,
                onPickFile = { pack -> pendingPackForImport = pack; packPicker.launch(arrayOf("*/*")) },
                onExportPack = { pack ->
                    pendingPackForExport = pack
                    val suggested = pack.name.lowercase().replace(Regex("[^a-z0-9._-]+"), "_").trim('_').take(48).ifBlank { pack.id } + ".${pack.expectedExtension}"
                    exportPicker.launch(suggested)
                },
                onReverify = onReverifyPack,
                onInspectZim = onInspectZimPack,
                onInspectGguf = onInspectGgufPack,
                onLoadGguf = onLoadGgufPack,
                onUnloadGguf = onUnloadGgufModel,
                onRemove = onRemovePack
            )

            StoreUtilityView.HARDWARE -> HardwareBenchmarkView(
                hardware = hardware,
                loadedModel = loadedModel,
                offlineLlmProfile = offlineLlmProfile,
                onSelectOfflineLlmProfile = onSelectOfflineLlmProfile,
                benchmarks = benchmarks,
                isBusy = isBusy,
                onRefresh = onRefreshHardware,
                onRunBenchmarks = onRunBenchmarks,
                onRunLlmThreadBenchmark = onRunLlmThreadBenchmark
            )

            StoreUtilityView.ROADMAP -> RoadmapTasksView(
                tasks = roadmapTasks,
                onToggle = onToggleRoadmapTask
            )

            StoreUtilityView.HOME -> {
                val trimmed = searchQuery.trim()
                if (trimmed.isNotEmpty() && !trimmed.equals(submittedQuery, ignoreCase = true)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = runUnifiedSearch)
                            .testTag("store_unified_search_button"),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Search Research, Wikipedia, OpenZIM & AI for \"$trimmed\"",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Status banners
                    if (downloadError != null) {
                        item(key = "dl_error") {
                            StoreErrorBanner(downloadError, onClearPartialDownloads, onDismissDownloadError)
                        }
                    }
                    if (lastSavedPackName != null) {
                        item(key = "dl_saved") {
                            StoreSavedBanner(
                                packName = lastSavedPackName,
                                onOpenVault = {
                                    onDismissLastSavedPack()
                                    activeUtility = StoreUtilityView.VAULT
                                },
                                onDismiss = onDismissLastSavedPack
                            )
                        }
                    }

                    // Top category pill chips (For you | AI Models | Research | ...)
                    item(key = "category_chips") {
                        StoreCategoryChipsRow(
                            selected = selectedCategory,
                            onSelect = { selectedCategory = it }
                        )
                    }

                    // Featured peeking carousel (hidden while searching)
                    if (!isSearchActive && (selectedCategory == StoreCategory.FOR_YOU || selectedCategory == StoreCategory.RESEARCH)) {
                        item(key = "featured_carousel") {
                            PlayStoreFeaturedCarousel(banners = featuredBanners)
                        }
                    }

                    // OPEN-ACCESS RESEARCH & PUBLIC-DOMAIN BOOKS
                    if (selectedCategory == StoreCategory.FOR_YOU || selectedCategory == StoreCategory.RESEARCH || isSearchActive) {
                        item(key = "research_header") {
                            PlayStoreSectionHeader(
                                prefix = "Open Access",
                                title = if (storeLanguage.isAll) "Papers & books" else "Papers & books (${storeLanguage.nativeName})",
                                menuActions = listOf(
                                    "Filters" to { showFilterSheet = true },
                                    "See all research" to { selectedCategory = StoreCategory.RESEARCH },
                                    "Sources & legal evaluation" to { showSourcesEvalSheet = true },
                                    "Content language" to { showLanguageSheet = true }
                                )
                            )
                        }

                        if (researchLoading) {
                            item(key = "research_loading") { LoadingRow("Querying open-access repositories…") }
                        } else {
                            if (researchWarnings.isNotEmpty() && selectedCategory == StoreCategory.RESEARCH) {
                                item(key = "research_warnings") {
                                    Text(
                                        text = "Unavailable right now: ${researchWarnings.take(2).joinToString(" · ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                            val displayList = if (selectedCategory == StoreCategory.FOR_YOU && !isSearchActive) {
                                researchResults.take(5)
                            } else {
                                researchResults
                            }
                            if (displayList.isEmpty()) {
                                item(key = "research_empty") {
                                    ErrorRetryCard("No open-access papers loaded yet. Tap Retry to search.") {
                                        onSearchResearch(submittedQuery.ifBlank { selectedResearchTopic }, selectedResearchSource)
                                    }
                                }
                            } else {
                                items(displayList, key = { "res_${it.id}" }) { paper ->
                                    val savedDoc = remember(docs, paper.id) { matchResearchDoc(paper, docs) }
                                    ResearchPaperRowCard(
                                        item = paper,
                                        isDownloading = researchDownloadId == paper.id,
                                        downloadProgress = researchDownloadProgress,
                                        downloadLabel = researchDownloadLabel,
                                        isResolvingDoi = resolvingDoiId == paper.id,
                                        onDownloadPdf = onDownloadResearchPdf,
                                        onResolveUnpaywall = onResolveUnpaywall,
                                        savedDoc = savedDoc,
                                        onOpenDetail = { activeAssetDetail = StoreAssetDetail.ResearchAsset(paper) },
                                        onOpenSavedDoc = onOpenDoc,
                                        onDeleteSavedDoc = onDeleteDoc
                                    )
                                }
                            }
                        }
                    }

                    // WIKIPEDIA RESULTS (shown automatically on unified search OR when articles are loaded)
                    if (isSearchActive || wikiResults.isNotEmpty() || wikiLoading) {
                        item(key = "wiki_inline_header") {
                            PlayStoreSectionHeader(
                                prefix = "Wikipedia",
                                title = "Save articles offline",
                                menuActions = listOf(
                                    "Open full Wiki search" to { showWikiSheet = true },
                                    "Installed Vault" to { activeUtility = StoreUtilityView.VAULT }
                                )
                            )
                        }
                        item(key = "wiki_inline_results") {
                            PlayStoreWikiResultsList(
                                wikiResults = wikiResults,
                                wikiLoading = wikiLoading,
                                onSaveWikiArticle = onSaveWikiArticle
                            )
                        }
                    }

                    // INSTALLED PACKS (only shown when user actually has downloaded/installed packs on device)
                    if ((selectedCategory == StoreCategory.FOR_YOU || isSearchActive) && matchingInstalled.isNotEmpty()) {
                        item(key = "installed_vault_header") {
                            PlayStoreSectionHeader(
                                prefix = "Installed",
                                title = "Ready offline on device",
                                menuActions = listOf(
                                    "Manage Vault & verify" to { activeUtility = StoreUtilityView.VAULT },
                                    "Storage & SD folder" to { showStorageSheet = true }
                                )
                            )
                        }
                        item(key = "installed_vault_carousel") {
                            val columns = remember(matchingInstalled) { matchingInstalled.chunked(3) }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(columns.size) { colIdx ->
                                    Column(
                                        modifier = Modifier.width(308.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        columns[colIdx].forEach { pack ->
                                            PlayStoreCuratedVaultRow(
                                                pack = pack,
                                                onAction = { activeAssetDetail = StoreAssetDetail.PackAsset(pack) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // KIWIX LIVE KNOWLEDGE PACKS (shown on For You, non-AI/Research/Kolibri categories, AND always during unified search)
                    if ((selectedCategory != StoreCategory.AI_MODELS && selectedCategory != StoreCategory.RESEARCH && selectedCategory != StoreCategory.KOLIBRI) || isSearchActive) {
                        item(key = "kiwix_header") {
                            PlayStoreSectionHeader(
                                prefix = "Kiwix",
                                title = when (selectedCategory) {
                                    StoreCategory.FOR_YOU -> if (storeLanguage.isAll) "Live OpenZIM catalog" else "OpenZIM · ${storeLanguage.nativeName}"
                                    else -> selectedCategory.label
                                },
                                menuActions = overflowMenuActions
                            )
                        }

                        if (!isSearchActive && visibleKiwixChips.isNotEmpty()) {
                            item(key = "kiwix_preset_chips") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(visibleKiwixChips, key = { it.label }) { preset ->
                                        val isSelected = selectedPresetLabel == preset.label
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedPresetLabel = preset.label
                                                val presetLang = if (preset.query.isBlank() && preset.lang.isBlank()) {
                                                    ""
                                                } else {
                                                    effectiveKiwixLang(preset.lang)
                                                }
                                                loadKiwixWithTracking(preset.query, presetLang)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = preset.icon,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = { Text(preset.label) },
                                            modifier = Modifier.testTag("kiwix_preset_${preset.label}")
                                        )
                                    }
                                }
                            }
                        }

                        if (kiwixLoading) {
                            item(key = "kiwix_loading") { LoadingRow("Querying library.kiwix.org…") }
                        } else if (kiwixError != null) {
                            item(key = "kiwix_error") {
                                ErrorRetryCard(kiwixError) {
                                    val fallback = categorySubPresets.firstOrNull() ?: StoreKiwixPresets.first()
                                    val presetLang = if (fallback.query.isBlank() && fallback.lang.isBlank()) "" else effectiveKiwixLang(fallback.lang)
                                    loadKiwixWithTracking(fallback.query, presetLang)
                                }
                            }
                        } else {
                            val showAllKiwix = selectedCategory != StoreCategory.FOR_YOU ||
                                isSearchActive ||
                                selectedPresetLabel == "All Kiwix Library" ||
                                selectedPresetLabel == "wikiHow"
                            items(
                                items = if (showAllKiwix) kiwixCatalog else kiwixCatalog.take(15),
                                key = { it.id }
                            ) { entry ->
                                Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                                    PlayStoreZimRowItem(
                                        entry = entry,
                                        installedPacks = packs,
                                        existingLocalSizes = existingLocalSizes,
                                        activeDownloadId = activeDownloadId,
                                        activeDownloadProgress = activeDownloadProgress,
                                        activeDownloadLabel = activeDownloadLabel,
                                        onDownloadEntry = onDownloadKiwixEntry,
                                        onCancelDownload = onCancelDownload,
                                        onOpenPack = openPackSmart,
                                        onOpenDetail = { activeAssetDetail = StoreAssetDetail.ZimAsset(entry) }
                                    )
                                }
                            }
                            if (kiwixCatalog.size >= 40) {
                                item(key = "kiwix_load_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        OutlinedButton(
                                            onClick = { onLoadMoreKiwix(activeKiwixQuery, activeKiwixLang) },
                                            modifier = Modifier.testTag("kiwix_load_more_button")
                                        ) {
                                            Text("Load more from Kiwix")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // KOLIBRI STUDIO LEARNING CHANNELS (browseable topic trees & openable assets)
                    if (selectedCategory == StoreCategory.KOLIBRI ||
                        selectedCategory == StoreCategory.LEARN ||
                        selectedCategory == StoreCategory.FOR_YOU ||
                        isSearchActive
                    ) {
                        item(key = "kolibri_header") {
                            PlayStoreSectionHeader(
                                prefix = "Kolibri Studio",
                                title = "Interactive Channels & Lessons",
                                menuActions = listOf(
                                    "See all Kolibri channels" to { selectedCategory = StoreCategory.KOLIBRI },
                                    "Add channel by ID" to {
                                        kolibriIdError = null
                                        showKolibriIdDialog = true
                                    },
                                    "Content language" to { showLanguageSheet = true },
                                    "Installed Vault" to { activeUtility = StoreUtilityView.VAULT }
                                )
                            )
                        }
                        item(key = "kolibri_helper_and_chips") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Downloads a compact index first — open any lesson or video on demand.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                if (selectedCategory == StoreCategory.KOLIBRI) {
                                    val topics = listOf("All", "Khan", "PhET", "CK-12", "Math", "Science", "Health", "Books")
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(topics, key = { "kol_topic_$it" }) { topic ->
                                            FilterChip(
                                                selected = selectedKolibriTopic == topic,
                                                onClick = {
                                                    selectedKolibriTopic = topic
                                                    val q = if (topic == "All") submittedQuery else topic
                                                    onLoadKolibriCatalog(q, if (storeLanguage.isAll) "" else storeLanguage.code2)
                                                },
                                                label = { Text(topic) }
                                            )
                                        }
                                        item(key = "kol_add_by_id") {
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    kolibriIdError = null
                                                    showKolibriIdDialog = true
                                                },
                                                label = { Text("+ By ID") }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (kolibriLoading && kolibriCatalog.isEmpty()) {
                            item(key = "kolibri_loading") { LoadingRow("Querying studio.learningequality.org…") }
                        } else if (kolibriError != null && kolibriCatalog.isEmpty()) {
                            item(key = "kolibri_error") {
                                ErrorRetryCard(kolibriError) {
                                    onLoadKolibriCatalog(submittedQuery, if (storeLanguage.isAll) "" else storeLanguage.code2)
                                }
                            }
                        } else {
                            val kolibriVisible = when {
                                selectedCategory == StoreCategory.KOLIBRI || isSearchActive -> kolibriCatalog
                                selectedCategory == StoreCategory.LEARN -> kolibriCatalog.take(15)
                                else -> kolibriCatalog.take(6)
                            }
                            items(kolibriVisible, key = { "kolibri_${it.id}" }) { channel ->
                                Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                                    PlayStoreKolibriRowItem(
                                        channel = channel,
                                        installedPacks = packs,
                                        existingLocalSizes = existingLocalSizes,
                                        activeDownloadId = activeDownloadId,
                                        activeDownloadProgress = activeDownloadProgress,
                                        activeDownloadLabel = activeDownloadLabel,
                                        onDownloadChannel = onDownloadKolibriChannel,
                                        onCancelDownload = onCancelDownload,
                                        onOpenPack = openPackSmart,
                                        onOpenDetail = { activeAssetDetail = StoreAssetDetail.KolibriAsset(channel) }
                                    )
                                }
                            }
                        }
                    }

                    // DEDICATED SEMANTIC EMBEDDING MODELS (RAG ONLY) — strictly separate from Chatbot LLMs
                    if (selectedCategory == StoreCategory.AI_MODELS || (isSearchActive && hfEmbedModels.isNotEmpty())) {
                        item(key = "hf_embed_header") {
                            PlayStoreSectionHeader(
                                prefix = "Semantic Search",
                                title = "Embedding Models (RAG Only)",
                                menuActions = listOf(
                                    "See all AI & Embedders" to { selectedCategory = StoreCategory.AI_MODELS },
                                    "Installed Vault" to { activeUtility = StoreUtilityView.VAULT }
                                )
                            )
                        }
                        item(key = "hf_embed_caption_and_presets") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Vector indexers for Ask → Semantic Search. Cannot be selected as a standalone chatbot.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                if (selectedCategory == StoreCategory.AI_MODELS) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(StoreEmbeddingPresets, key = { it.first }) { preset ->
                                            val selected = selectedEmbedPreset.first == preset.first
                                            FilterChip(
                                                selected = selected,
                                                onClick = {
                                                    selectedEmbedPreset = preset
                                                    onLoadHfEmbedModels(preset.first)
                                                },
                                                label = { Text(preset.second) },
                                                modifier = Modifier.testTag("embed_preset_${preset.first}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (hfEmbedLoading && hfEmbedModels.isEmpty()) {
                            item(key = "hf_embed_loading") { LoadingRow("Querying GGUF embedding models…") }
                        } else if (hfEmbedError != null && hfEmbedModels.isEmpty()) {
                            item(key = "hf_embed_error") {
                                ErrorRetryCard(hfEmbedError) {
                                    onLoadHfEmbedModels(submittedQuery.ifBlank { selectedEmbedPreset.first })
                                }
                            }
                        } else {
                            val embedList = if (selectedCategory == StoreCategory.AI_MODELS) hfEmbedModels else hfEmbedModels.take(3)
                            items(
                                items = embedList,
                                key = { "embed_${it.repoId}" }
                            ) { repo ->
                                PlayStoreHfModelCard(
                                    repo = repo,
                                    expanded = selectedHfRepoId == repo.repoId,
                                    hardware = hardware,
                                    files = hfFiles,
                                    filesLoading = hfFilesLoading,
                                    installedPacks = packs,
                                    existingLocalSizes = existingLocalSizes,
                                    activeDownloadId = activeDownloadId,
                                    activeDownloadProgress = activeDownloadProgress,
                                    activeDownloadLabel = activeDownloadLabel,
                                    onToggleExpand = { onToggleHfRepo(repo.repoId) },
                                    onDownloadFile = onDownloadHfGguf,
                                    onCancelDownload = onCancelDownload,
                                    onOpenPack = openPackSmart,
                                    onOpenDetail = {
                                        if (selectedHfRepoId != repo.repoId) onToggleHfRepo(repo.repoId)
                                        activeAssetDetail = StoreAssetDetail.ModelAsset(repo)
                                    }
                                )
                            }
                        }
                    }

                    // LOCAL CHATBOT LLMS (Hugging Face GGUF) — strictly non-embedding models
                    if (selectedCategory == StoreCategory.FOR_YOU || selectedCategory == StoreCategory.AI_MODELS || isSearchActive) {
                        item(key = "hf_header") {
                            PlayStoreSectionHeader(
                                prefix = "Chatbot LLMs",
                                title = "GGUF Models (${hardware.tier.shortBadge})",
                                menuActions = listOf(
                                    "Filters" to { showFilterSheet = true },
                                    "See all AI models" to { selectedCategory = StoreCategory.AI_MODELS },
                                    "Hardware & AI profile" to { activeUtility = StoreUtilityView.HARDWARE },
                                    "Installed Vault" to { activeUtility = StoreUtilityView.VAULT }
                                )
                            )
                        }

                        if (hfLoading) {
                            item(key = "hf_loading") { LoadingRow("Querying huggingface.co…") }
                        } else if (hfError != null) {
                            item(key = "hf_error") {
                                ErrorRetryCard(hfError) {
                                    onLoadHfModels(submittedQuery.ifBlank { selectedModelPreset.first })
                                }
                            }
                        } else {
                            items(
                                items = if (selectedCategory == StoreCategory.FOR_YOU && !isSearchActive) chatbotModels.take(6) else chatbotModels,
                                key = { it.repoId }
                            ) { repo ->
                                PlayStoreHfModelCard(
                                    repo = repo,
                                    expanded = selectedHfRepoId == repo.repoId,
                                    hardware = hardware,
                                    files = hfFiles,
                                    filesLoading = hfFilesLoading,
                                    installedPacks = packs,
                                    existingLocalSizes = existingLocalSizes,
                                    activeDownloadId = activeDownloadId,
                                    activeDownloadProgress = activeDownloadProgress,
                                    activeDownloadLabel = activeDownloadLabel,
                                    onToggleExpand = { onToggleHfRepo(repo.repoId) },
                                    onDownloadFile = onDownloadHfGguf,
                                    onCancelDownload = onCancelDownload,
                                    onOpenPack = openPackSmart,
                                    onOpenDetail = {
                                        if (selectedHfRepoId != repo.repoId) onToggleHfRepo(repo.repoId)
                                        activeAssetDetail = StoreAssetDetail.ModelAsset(repo)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStorageSheet) {
        StoreStorageSettingsSheet(
            hardware = hardware,
            packBytesUsed = packBytesUsed,
            volumes = storageVolumes,
            selectedVolumeId = selectedVolumeId,
            customSafTreeUri = customSafTreeUri,
            onSelectVolume = onSelectStorageVolume,
            onPickCustomFolder = { folderPicker.launch(null) },
            onClearCustomFolder = { onSelectCustomSafFolder(null) },
            onClearPartialDownloads = onClearPartialDownloads,
            onDismiss = { showStorageSheet = false }
        )
    }

    if (showWikiSheet) {
        WikiQuickSaveSheet(
            wikiResults = wikiResults,
            wikiLoading = wikiLoading,
            onSearchWikipedia = onSearchWikipedia,
            onSaveWikiArticle = onSaveWikiArticle,
            onDismiss = { showWikiSheet = false }
        )
    }

    if (showLanguageSheet) {
        StoreLanguagePickerSheet(
            detectedRegion = detectedStoreRegion,
            selectedLanguage = storeLanguage,
            onSelect = onSelectStoreLanguage,
            onDismiss = { showLanguageSheet = false }
        )
    }

    if (showSourcesEvalSheet) {
        SourceEvaluationSheet(onDismiss = { showSourcesEvalSheet = false })
    }

    if (showFilterSheet) {
        StoreFilterSheet(
            detectedRegion = detectedStoreRegion,
            selectedLanguage = storeLanguage,
            selectedResearchSource = selectedResearchSource,
            selectedResearchTopic = selectedResearchTopic,
            researchTopics = researchTopics,
            kiwixPresets = categorySubPresets,
            selectedKiwixPresetLabel = selectedPresetLabel,
            modelPresets = StoreModelPresets,
            selectedModelPreset = selectedModelPreset,
            onSelectLanguage = onSelectStoreLanguage,
            onOpenFullLanguagePicker = { showLanguageSheet = true },
            onSelectResearchSource = { src ->
                onSelectResearchSource(src)
                val q = submittedQuery.ifBlank { selectedResearchTopic }
                onSearchResearch(q, src)
            },
            onSelectResearchTopic = { topicQuery ->
                selectedResearchTopic = topicQuery
                onSearchResearch(topicQuery, selectedResearchSource)
            },
            onSelectKiwixPreset = { preset ->
                selectedPresetLabel = preset.label
                val presetLang = if (preset.query.isBlank() && preset.lang.isBlank()) "" else effectiveKiwixLang(preset.lang)
                loadKiwixWithTracking(preset.query, presetLang)
            },
            onSelectModelPreset = { preset ->
                selectedModelPreset = preset
                onLoadHfModels(preset.first)
            },
            onOpenSourceEvaluation = { showSourcesEvalSheet = true },
            onResetFilters = {
                val defaultLang = detectedStoreRegion?.language ?: StoreLanguageManager.ENGLISH
                onSelectStoreLanguage(defaultLang)
                onSelectResearchSource(ResearchSource.ALL)
                selectedResearchTopic = "first aid survival"
                onSearchResearch("first aid survival", ResearchSource.ALL)
                selectedModelPreset = StoreModelPresets.first()
                onLoadHfModels(selectedModelPreset.first)
                val firstKiwix = StoreKiwixPresets.firstOrNull { it.query == "wikipedia" } ?: StoreKiwixPresets.first()
                selectedPresetLabel = firstKiwix.label
                loadKiwixWithTracking(firstKiwix.query, effectiveKiwixLang(firstKiwix.lang))
            },
            lastRepoSyncMs = lastRepoSyncMs,
            onRefreshRepositories = onRefreshRepositories,
            onDismiss = { showFilterSheet = false }
        )
    }

    activeAssetDetail?.let { detail ->
        StoreAssetDetailDialog(
            asset = detail,
            packs = packs,
            docs = docs,
            existingLocalSizes = existingLocalSizes,
            hardware = hardware,
            hfFiles = hfFiles,
            hfFilesLoading = hfFilesLoading,
            activeDownloadId = activeDownloadId,
            activeDownloadProgress = activeDownloadProgress,
            activeDownloadLabel = activeDownloadLabel,
            researchDownloadId = researchDownloadId,
            researchDownloadProgress = researchDownloadProgress,
            researchDownloadLabel = researchDownloadLabel,
            resolvingDoiId = resolvingDoiId,
            onDownloadZim = onDownloadKiwixEntry,
            onDownloadKolibri = onDownloadKolibriChannel,
            onDownloadHfFile = onDownloadHfGguf,
            onCancelDownload = onCancelDownload,
            onOpenPack = openPackSmart,
            onRemovePack = onRemovePack,
            onDownloadResearchPdf = onDownloadResearchPdf,
            onResolveUnpaywall = onResolveUnpaywall,
            onOpenDoc = onOpenDoc,
            onDeleteDoc = onDeleteDoc,
            onDismiss = { activeAssetDetail = null }
        )
    }

    if (showKolibriIdDialog) {
        AlertDialog(
            onDismissRequest = { if (!kolibriIdBusy) showKolibriIdDialog = false },
            title = { Text("Add Kolibri Channel by ID") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a 32-character public Kolibri Studio channel ID to download its compact index directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = kolibriIdInput,
                        onValueChange = {
                            kolibriIdInput = it
                            kolibriIdError = null
                        },
                        singleLine = true,
                        label = { Text("Channel ID") },
                        placeholder = { Text("e.g. c9d7f950ab6b5a1199e3d6c1...") },
                        isError = kolibriIdError != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (kolibriIdError != null) {
                        Text(
                            text = kolibriIdError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !kolibriIdBusy && kolibriIdInput.trim().length >= 16,
                    onClick = {
                        kolibriIdBusy = true
                        kolibriIdError = null
                        storeScope.launch {
                            val res = KolibriCatalogClient.fetchChannelById(kolibriIdInput)
                            kolibriIdBusy = false
                            res.onSuccess { ch ->
                                showKolibriIdDialog = false
                                kolibriIdInput = ""
                                onDownloadKolibriChannel(ch)
                            }.onFailure { err ->
                                kolibriIdError = err.message ?: "Invalid channel ID"
                            }
                        }
                    }
                ) {
                    Text(if (kolibriIdBusy) "Looking up…" else "Download Index")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !kolibriIdBusy,
                    onClick = { showKolibriIdDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun LoadingRow(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ErrorRetryCard(message: String, onRetry: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
private fun StoreErrorBanner(
    error: String,
    onClearPartial: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Text("Download Failed", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Dismiss") }
            }
            Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onClearPartial) { Text("Clear Partial") }
                TextButton(onClick = onDismiss) { Text("Dismiss") }
            }
        }
    }
}

@Composable
private fun StoreSavedBanner(
    packName: String,
    onOpenVault: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = NomadTheme.colors.okContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NomadTheme.colors.ok.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NomadTheme.colors.ok, modifier = Modifier.size(18.dp))
                Column {
                    Text("Saved to Vault", style = MaterialTheme.typography.titleSmall, color = NomadTheme.colors.ok)
                    Text(packName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            TextButton(onClick = onOpenVault) { Text("Open") }
            IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Dismiss") }
        }
    }
}
