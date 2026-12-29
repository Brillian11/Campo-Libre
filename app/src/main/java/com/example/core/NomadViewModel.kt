package com.example.core

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.util.Log
import com.example.data.CitationRef
import com.example.data.FieldGuideLanguages
import com.example.data.LocalImageRef
import com.example.data.NomadRepository
import com.example.data.PreferencesStore
import com.example.data.SemanticSearchOutcome
import com.example.data.db.ArticleHighlightEntity
import com.example.data.db.AskRecordEntity
import com.example.data.db.BenchmarkResultEntity
import com.example.data.db.ChatSessionEntity
import com.example.data.db.ChecklistGroupEntity
import com.example.data.db.ChecklistItemEntity
import com.example.data.db.DocumentChunkEntity
import com.example.data.db.FieldPinEntity
import com.example.data.db.FieldSitrepEntity
import com.example.data.db.FieldTrackEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.NomadDatabase
import com.example.data.db.PackEntryEntity
import com.example.data.db.RoadmapTaskEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NomadTab(val index: Int) {
    ASK(0),
    LIBRARY(1),
    MAP(2),
    TOOLKIT(3),
    PACKS(4)
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class NomadViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesStore(application)
    val hardwareMonitor = HardwareMonitor(application)
    val governor = EngineGovernor(hardwareMonitor)
    private val repository = NomadRepository(
        context = application,
        db = NomadDatabase.getInstance(application)
    )

    val darkTheme: StateFlow<Boolean> = prefs.darkTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val measurementUnit: StateFlow<MeasurementUnit> = prefs.measurementUnit
        .map { MeasurementUnit.fromPref(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MeasurementUnit.METRIC)

    val weatherUnit: StateFlow<WeatherUnit> = prefs.weatherUnit
        .map { WeatherUnit.fromPref(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WeatherUnit.CELSIUS)

    val weatherDataSource: StateFlow<WeatherDataSource> = prefs.weatherDataSource
        .map { WeatherDataSource.fromPref(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WeatherDataSource.OPEN_METEO)

    val weatherCustomSourceUrl: StateFlow<String> = prefs.weatherCustomSourceUrl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val autoRecordNavTrack: StateFlow<Boolean> = prefs.autoRecordNavTrack
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val aiMaxMode: StateFlow<Boolean> = prefs.aiMaxMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val guideLanguageCode: StateFlow<String> = prefs.guideLanguageCode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "en")

    val appLanguageFollowSystem: StateFlow<Boolean> = prefs.appLanguageFollowSystem
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val appLanguageCode: StateFlow<String> = prefs.appLanguageCode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "en")

    val semanticSearchEnabled: StateFlow<Boolean> = prefs.semanticSearchEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val selectedEmbeddingPackId: StateFlow<String?> = prefs.selectedEmbeddingPackId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedEmbeddingVectorCount: StateFlow<Int> = selectedEmbeddingPackId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(0) else repository.observeVectorCountForModel(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _lowModelLoadedAlert = MutableStateFlow<LoadedModelState?>(null)
    val lowModelLoadedAlert: StateFlow<LoadedModelState?> = _lowModelLoadedAlert.asStateFlow()

    private val _hasDndAccess = MutableStateFlow(MaxModeController.hasDndAccess(application))
    val hasDndAccess: StateFlow<Boolean> = _hasDndAccess.asStateFlow()

    val selectedVolumeId: StateFlow<String> = prefs.downloadVolumeId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StorageLocationManager.PREF_AUTO)

    val customSafTreeUri: StateFlow<String?> = prefs.customSafTreeUri
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _storageVolumes = MutableStateFlow(StorageLocationManager.listWritableVolumes(application))
    val storageVolumes: StateFlow<List<StorageVolumeOption>> = _storageVolumes.asStateFlow()

    private val _selectedTab = MutableStateFlow(NomadTab.ASK)
    val selectedTab: StateFlow<NomadTab> = _selectedTab.asStateFlow()

    private val _hardware = MutableStateFlow(hardwareMonitor.snapshot())
    val hardware: StateFlow<HardwareSnapshot> = _hardware.asStateFlow()

    val governorState: StateFlow<GovernorState> = governor.state

    val docs: StateFlow<List<KnowledgeDocEntity>> = repository.docs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chunkCount: StateFlow<Int> = repository.chunkCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val pins: StateFlow<List<FieldPinEntity>> = repository.pins
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tracks: StateFlow<List<FieldTrackEntity>> = repository.tracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val packs: StateFlow<List<PackEntryEntity>> = repository.packs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatSessions: StateFlow<List<ChatSessionEntity>> = repository.chatSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeSessionId = MutableStateFlow(0L)
    val activeSessionId: StateFlow<Long> = _activeSessionId.asStateFlow()

    val askHistory: StateFlow<List<AskRecordEntity>> = _activeSessionId
        .flatMapLatest { id ->
            if (id <= 0L) flowOf(emptyList()) else repository.observeMessagesForSession(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val roadmapTasks: StateFlow<List<RoadmapTaskEntity>> = repository.roadmapTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val benchmarks: StateFlow<List<BenchmarkResultEntity>> = repository.benchmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val highlights: StateFlow<List<ArticleHighlightEntity>> = repository.highlights
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())


    private val _inspectedZim = MutableStateFlow<ZimHeaderInfo?>(null)
    val inspectedZim: StateFlow<ZimHeaderInfo?> = _inspectedZim.asStateFlow()

    private val _activeZimPack = MutableStateFlow<PackEntryEntity?>(null)
    val activeZimPack: StateFlow<PackEntryEntity?> = _activeZimPack.asStateFlow()

    private val _activeZimTarget = MutableStateFlow<Pair<Int, Pair<Char, String>>?>(null)
    val activeZimTarget: StateFlow<Pair<Int, Pair<Char, String>>?> = _activeZimTarget.asStateFlow()

    private val _inspectedGguf = MutableStateFlow<GgufHeaderInfo?>(null)
    val inspectedGguf: StateFlow<GgufHeaderInfo?> = _inspectedGguf.asStateFlow()

    // Ask engine selector (Offline Hybrid Search or Local GGUF) — persisted in DataStore
    private val _askMode = MutableStateFlow(AskEngineMode.LOCAL_BM25)
    val askMode: StateFlow<AskEngineMode> = _askMode.asStateFlow()

    private val _selectedLocalModelPackId = MutableStateFlow<String?>(null)
    val selectedLocalModelPackId: StateFlow<String?> = _selectedLocalModelPackId.asStateFlow()

    private val _localModelLoadError = MutableStateFlow<String?>(null)
    val localModelLoadError: StateFlow<String?> = _localModelLoadError.asStateFlow()

    private val _offlineLlmProfile = MutableStateFlow(OfflineLlmProfile.BALANCED)
    val offlineLlmProfile: StateFlow<OfflineLlmProfile> = _offlineLlmProfile.asStateFlow()

    private val _openModelsNonce = MutableStateFlow(0)
    val openModelsNonce: StateFlow<Int> = _openModelsNonce.asStateFlow()

    private val _onlineAiState = MutableStateFlow<OnlineAiUiState>(OnlineAiUiState.Idle)
    val onlineAiState: StateFlow<OnlineAiUiState> = _onlineAiState.asStateFlow()

    private val cloudAiStore = CloudAiConfigStore(application)
    private val _cloudProviderStates = MutableStateFlow(cloudAiStore.snapshotAllProviders())
    val cloudProviderStates: StateFlow<List<CloudProviderState>> = _cloudProviderStates.asStateFlow()

    private val _activeCloudProvider = MutableStateFlow(cloudAiStore.getActiveProvider())
    val activeCloudProvider: StateFlow<CloudAiProvider> = _activeCloudProvider.asStateFlow()

    private val _activeCloudModelId = MutableStateFlow(cloudAiStore.getActiveModelId())
    val activeCloudModelId: StateFlow<String?> = _activeCloudModelId.asStateFlow()

    private val _cloudKbSearchEnabled = MutableStateFlow(cloudAiStore.isKbSearchEnabled())
    val cloudKbSearchEnabled: StateFlow<Boolean> = _cloudKbSearchEnabled.asStateFlow()

    private val _cloudModelsFetchBusy = MutableStateFlow(false)
    val cloudModelsFetchBusy: StateFlow<Boolean> = _cloudModelsFetchBusy.asStateFlow()

    private val _cloudModelsFetchError = MutableStateFlow<String?>(null)
    val cloudModelsFetchError: StateFlow<String?> = _cloudModelsFetchError.asStateFlow()

    private var onlineAiJob: Job? = null

    // Live Hugging Face GGUF model catalog
    private val _hfModels = MutableStateFlow<List<HfGgufModel>>(emptyList())
    val hfModels: StateFlow<List<HfGgufModel>> = _hfModels.asStateFlow()

    private val _hfLoading = MutableStateFlow(false)
    val hfLoading: StateFlow<Boolean> = _hfLoading.asStateFlow()

    private val _hfError = MutableStateFlow<String?>(null)
    val hfError: StateFlow<String?> = _hfError.asStateFlow()

    // Dedicated Embedding GGUF catalog (kept strictly separate from Chatbot LLMs)
    private val _hfEmbedModels = MutableStateFlow<List<HfGgufModel>>(curatedEmbeddingCatalog())
    val hfEmbedModels: StateFlow<List<HfGgufModel>> = _hfEmbedModels.asStateFlow()

    private val _hfEmbedLoading = MutableStateFlow(false)
    val hfEmbedLoading: StateFlow<Boolean> = _hfEmbedLoading.asStateFlow()

    private val _hfEmbedError = MutableStateFlow<String?>(null)
    val hfEmbedError: StateFlow<String?> = _hfEmbedError.asStateFlow()

    data class EmbedIndexUiState(
        val isIndexing: Boolean = false,
        val done: Int = 0,
        val total: Int = 0,
        val statusNote: String = ""
    )

    private val _embedIndexingState = MutableStateFlow(EmbedIndexUiState())
    val embedIndexingState: StateFlow<EmbedIndexUiState> = _embedIndexingState.asStateFlow()

    private val _selectedHfRepoId = MutableStateFlow<String?>(null)
    val selectedHfRepoId: StateFlow<String?> = _selectedHfRepoId.asStateFlow()

    private val _hfFiles = MutableStateFlow<List<HfGgufFile>>(emptyList())
    val hfFiles: StateFlow<List<HfGgufFile>> = _hfFiles.asStateFlow()

    private val _hfFilesLoading = MutableStateFlow(false)
    val hfFilesLoading: StateFlow<Boolean> = _hfFilesLoading.asStateFlow()

    // Live Kiwix OPDS catalog (Wikipedia, Kolibri/Khan/PhET, Wikimed, Wikivoyage, Gutenberg)
    private val _kiwixCatalog = MutableStateFlow<List<KiwixCatalogEntry>>(emptyList())
    val kiwixCatalog: StateFlow<List<KiwixCatalogEntry>> = _kiwixCatalog.asStateFlow()

    private val _kiwixError = MutableStateFlow<String?>(null)
    val kiwixError: StateFlow<String?> = _kiwixError.asStateFlow()

    private val _kiwixLoading = MutableStateFlow(false)
    val kiwixLoading: StateFlow<Boolean> = _kiwixLoading.asStateFlow()

    // Live Learning Equality Kolibri Studio channels catalog
    private val _kolibriCatalog = MutableStateFlow<List<KolibriChannel>>(emptyList())
    val kolibriCatalog: StateFlow<List<KolibriChannel>> = _kolibriCatalog.asStateFlow()

    private val _kolibriError = MutableStateFlow<String?>(null)
    val kolibriError: StateFlow<String?> = _kolibriError.asStateFlow()

    private val _kolibriLoading = MutableStateFlow(false)
    val kolibriLoading: StateFlow<Boolean> = _kolibriLoading.asStateFlow()

    private val _activeKolibriPack = MutableStateFlow<PackEntryEntity?>(null)
    val activeKolibriPack: StateFlow<PackEntryEntity?> = _activeKolibriPack.asStateFlow()

    private val _activeDownloadId = MutableStateFlow<String?>(null)
    val activeDownloadId: StateFlow<String?> = _activeDownloadId.asStateFlow()

    private val _activeDownloadProgress = MutableStateFlow(0f)
    val activeDownloadProgress: StateFlow<Float> = _activeDownloadProgress.asStateFlow()

    private val _activeDownloadLabel = MutableStateFlow("")
    val activeDownloadLabel: StateFlow<String> = _activeDownloadLabel.asStateFlow()

    private val _downloadError = MutableStateFlow<String?>(null)
    val downloadError: StateFlow<String?> = _downloadError.asStateFlow()

    private val _lastSavedPackName = MutableStateFlow<String?>(null)
    val lastSavedPackName: StateFlow<String?> = _lastSavedPackName.asStateFlow()

    private var downloadJob: Job? = null

    // Live Wikipedia article search for instant offline reading & BM25 RAG
    private val _wikiResults = MutableStateFlow<List<WikiSearchResult>>(emptyList())
    val wikiResults: StateFlow<List<WikiSearchResult>> = _wikiResults.asStateFlow()

    private val _wikiLoading = MutableStateFlow(false)
    val wikiLoading: StateFlow<Boolean> = _wikiLoading.asStateFlow()

    // Multi-language Store recommendations (GPS-detected with Locale fallback & manual override)
    private val _detectedStoreRegion = MutableStateFlow<DetectedStoreRegion?>(null)
    val detectedStoreRegion: StateFlow<DetectedStoreRegion?> = _detectedStoreRegion.asStateFlow()

    private val _storeLanguage = MutableStateFlow(StoreLanguageManager.ENGLISH)
    val storeLanguage: StateFlow<StoreLanguage> = _storeLanguage.asStateFlow()

    private var userOverrodeStoreLang = false
    private var lastDetectedLatLon: Pair<Double, Double>? = null

    // Open-Access Research & Books (OpenAlex, arXiv, Europe PMC, bioRxiv/medRxiv, Semantic Scholar, DOAJ, Zenodo, HAL, IA, OpenLibrary, Unpaywall)
    private val _researchResults = MutableStateFlow<List<ResearchPaperItem>>(emptyList())
    val researchResults: StateFlow<List<ResearchPaperItem>> = _researchResults.asStateFlow()

    private val _researchLoading = MutableStateFlow(false)
    val researchLoading: StateFlow<Boolean> = _researchLoading.asStateFlow()

    private val _researchWarnings = MutableStateFlow<List<String>>(emptyList())
    val researchWarnings: StateFlow<List<String>> = _researchWarnings.asStateFlow()

    private val _selectedResearchSource = MutableStateFlow(ResearchSource.ALL)
    val selectedResearchSource: StateFlow<ResearchSource> = _selectedResearchSource.asStateFlow()

    private val _researchDownloadId = MutableStateFlow<String?>(null)
    val researchDownloadId: StateFlow<String?> = _researchDownloadId.asStateFlow()

    private val _researchDownloadProgress = MutableStateFlow(0f)
    val researchDownloadProgress: StateFlow<Float> = _researchDownloadProgress.asStateFlow()

    private val _researchDownloadLabel = MutableStateFlow("")
    val researchDownloadLabel: StateFlow<String> = _researchDownloadLabel.asStateFlow()

    private val _resolvingDoiId = MutableStateFlow<String?>(null)
    val resolvingDoiId: StateFlow<String?> = _resolvingDoiId.asStateFlow()

    private val _lastRepoSyncMs = MutableStateFlow(0L)
    val lastRepoSyncMs: StateFlow<Long> = _lastRepoSyncMs.asStateFlow()

    // NOMAD Field Server (host & peer client)
    private val _serverConfig = MutableStateFlow(NomadServerConfig())
    val serverConfig: StateFlow<NomadServerConfig> = _serverConfig.asStateFlow()

    private val fieldServer: NomadFieldServer = SharedFieldServerHost.getOrCreate(application)
    val serverStatus: StateFlow<NomadServerStatus> = fieldServer.status
    val discoveredPeers: StateFlow<List<DiscoveredNomadPeer>> = NomadLanClient.discoveredPeers

    private val _connectedPeer = MutableStateFlow<RemoteServerInfo?>(null)
    val connectedPeer: StateFlow<RemoteServerInfo?> = _connectedPeer.asStateFlow()

    private val _remoteSharedDocs = MutableStateFlow<List<RemoteSharedDoc>>(emptyList())
    val remoteSharedDocs: StateFlow<List<RemoteSharedDoc>> = _remoteSharedDocs.asStateFlow()

    private val _remoteSharedPacks = MutableStateFlow<List<RemoteSharedPack>>(emptyList())
    val remoteSharedPacks: StateFlow<List<RemoteSharedPack>> = _remoteSharedPacks.asStateFlow()

    private val _isConnectingPeer = MutableStateFlow(false)
    val isConnectingPeer: StateFlow<Boolean> = _isConnectingPeer.asStateFlow()

    private val _peerError = MutableStateFlow<String?>(null)
    val peerError: StateFlow<String?> = _peerError.asStateFlow()

    private val _activeRemoteDoc = MutableStateFlow<RemoteDocDetail?>(null)
    val activeRemoteDoc: StateFlow<RemoteDocDetail?> = _activeRemoteDoc.asStateFlow()

    private val _savingRemoteDoc = MutableStateFlow(false)
    val savingRemoteDoc: StateFlow<Boolean> = _savingRemoteDoc.asStateFlow()

    private val _activeRemoteZimPack = MutableStateFlow<RemoteSharedPack?>(null)
    val activeRemoteZimPack: StateFlow<RemoteSharedPack?> = _activeRemoteZimPack.asStateFlow()

    private val _remoteZimInfo = MutableStateFlow<RemoteZimInfo?>(null)
    val remoteZimInfo: StateFlow<RemoteZimInfo?> = _remoteZimInfo.asStateFlow()

    private val _remoteZimArticles = MutableStateFlow<List<RemoteZimArticle>>(emptyList())
    val remoteZimArticles: StateFlow<List<RemoteZimArticle>> = _remoteZimArticles.asStateFlow()

    private val _remoteZimLoading = MutableStateFlow(false)
    val remoteZimLoading: StateFlow<Boolean> = _remoteZimLoading.asStateFlow()

    private val _savingRemoteZimId = MutableStateFlow<String?>(null)
    val savingRemoteZimId: StateFlow<String?> = _savingRemoteZimId.asStateFlow()

    private val _remoteZimDownloadPct = MutableStateFlow(0)
    val remoteZimDownloadPct: StateFlow<Int> = _remoteZimDownloadPct.asStateFlow()

    private val ttsController = NomadTtsController(application)
    val ttsState: StateFlow<TtsPlaybackState> = ttsController.state

    private val _selectedDocId = MutableStateFlow<Long?>(null)
    val selectedDocId: StateFlow<Long?> = _selectedDocId.asStateFlow()

    val selectedDocChunks: StateFlow<List<DocumentChunkEntity>> = _selectedDocId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeChunksForDoc(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _scannedBooks = MutableStateFlow<List<ScannedBookCandidate>>(emptyList())
    val scannedBooks: StateFlow<List<ScannedBookCandidate>> = _scannedBooks.asStateFlow()

    private val _isScanningBooks = MutableStateFlow(false)
    val isScanningBooks: StateFlow<Boolean> = _isScanningBooks.asStateFlow()

    private val _showScanBooksSheet = MutableStateFlow(false)
    val showScanBooksSheet: StateFlow<Boolean> = _showScanBooksSheet.asStateFlow()

    private val _askQueryDraft = MutableStateFlow("")
    val askQueryDraft: StateFlow<String> = _askQueryDraft.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _busyLabel = MutableStateFlow("")
    val busyLabel: StateFlow<String> = _busyLabel.asStateFlow()

    private val _packBytesUsed = MutableStateFlow(0L)
    val packBytesUsed: StateFlow<Long> = _packBytesUsed.asStateFlow()

    private val _gpsLocation = MutableStateFlow<Pair<Double, Double>?>(null)
    val gpsLocation: StateFlow<Pair<Double, Double>?> = _gpsLocation.asStateFlow()

    private val _gpsFix = MutableStateFlow<GpsFix?>(null)
    val gpsFix: StateFlow<GpsFix?> = _gpsFix.asStateFlow()

    private val _isLiveGpsActive = MutableStateFlow(false)
    val isLiveGpsActive: StateFlow<Boolean> = _isLiveGpsActive.asStateFlow()

    private val locationTracker = LocationTracker(application)
    private var trackingTimerJob: Job? = null
    private var arrivedTargetKey: String? = null
    private var lastLocationNotifMs: Long = 0L
    private var lastDownloadNotifMs: Long = 0L

    private val _trackRecording = MutableStateFlow(TrackRecordingState())
    val trackRecording: StateFlow<TrackRecordingState> = _trackRecording.asStateFlow()

    private val _selectedTrackId = MutableStateFlow<Long?>(null)
    val selectedTrackId: StateFlow<Long?> = _selectedTrackId.asStateFlow()

    private val _navigationTarget = MutableStateFlow<NavigationTarget?>(null)
    val navigationTarget: StateFlow<NavigationTarget?> = _navigationTarget.asStateFlow()

    private val _liveNavSnapshot = MutableStateFlow(LiveNavigationSnapshot())
    val liveNavSnapshot: StateFlow<LiveNavigationSnapshot> = _liveNavSnapshot.asStateFlow()

    private val _wakeTurnNonce = MutableStateFlow(0)
    val wakeTurnNonce: StateFlow<Int> = _wakeTurnNonce.asStateFlow()

    val mapVoiceGuidanceEnabled: StateFlow<Boolean> = prefs.mapVoiceGuidanceEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val mapAutoRerouteEnabled: StateFlow<Boolean> = prefs.mapAutoRerouteEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val mapPipAutoEnterEnabled: StateFlow<Boolean> = prefs.mapPipAutoEnterEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val mapWakeOnTurnEnabled: StateFlow<Boolean> = prefs.mapWakeOnTurnEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val mapShowOfflineBordersEnabled: StateFlow<Boolean> = prefs.mapShowOfflineBordersEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val mapWeatherAutoCacheEnabled: StateFlow<Boolean> = prefs.mapWeatherAutoCacheEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val mapCustomTileLayers: StateFlow<List<CustomTileLayer>> = prefs.mapCustomTileLayersJson
        .map { MapStyleFactory.deserializeCustomLayers(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val mapActiveCustomLayerId: StateFlow<String?> = prefs.mapActiveCustomLayerId
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _selectedPinId = MutableStateFlow<Long?>(null)
    val selectedPinId: StateFlow<Long?> = _selectedPinId.asStateFlow()

    val iceProfile: StateFlow<IceMedicalProfile> = prefs.iceProfileJson
        .map { IceMedicalProfile.fromJson(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, IceMedicalProfile())

    val safetyTimerTargetMs: StateFlow<Long> = prefs.safetyTimerTargetMs
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    val safetyTimerLabel: StateFlow<String> = prefs.safetyTimerLabel
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val safetyTimerContact: StateFlow<String> = prefs.safetyTimerContact
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val nightVisionEnabled: StateFlow<Boolean> = prefs.nightVisionEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val expeditionPowerModeEnabled: StateFlow<Boolean> = prefs.expeditionPowerModeEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val fxRatesState: StateFlow<FxRatesState> = combine(
        prefs.cachedFxJson,
        prefs.cachedFxUpdatedMs
    ) { json, updated -> TravelCurrencyCatalog.parseCached(json, updated) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            FxRatesState(TravelCurrencyCatalog.BASELINE_RATES_USD, 0L, isLiveFetched = false)
        )

    private val _isRefreshingFx = MutableStateFlow(false)
    val isRefreshingFx: StateFlow<Boolean> = _isRefreshingFx.asStateFlow()

    val worldClockZones: StateFlow<List<String>> = prefs.worldClockZonesJson
        .map { raw ->
            if (raw.isBlank()) WorldClockCatalog.DEFAULT_ZONES
            else runCatching {
                val arr = JSONArray(raw)
                val out = ArrayList<String>(arr.length())
                for (i in 0 until arr.length()) {
                    val z = arr.optString(i).trim()
                    if (z.isNotBlank()) out.add(z)
                }
                out.ifEmpty { WorldClockCatalog.DEFAULT_ZONES }
            }.getOrDefault(WorldClockCatalog.DEFAULT_ZONES)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WorldClockCatalog.DEFAULT_ZONES)

    val sitreps: StateFlow<List<FieldSitrepEntity>> = repository.sitreps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val checklistGroups: StateFlow<List<ChecklistGroupEntity>> = repository.checklistGroups
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val checklistItems: StateFlow<List<ChecklistItemEntity>> = repository.checklistItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _gnssSnapshot = MutableStateFlow(GnssSnapshot())
    val gnssSnapshot: StateFlow<GnssSnapshot> = _gnssSnapshot.asStateFlow()

    private var safetyTimerFiredTargetMs: Long = 0L

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        NomadNotifications.ensureChannels(application)
        viewModelScope.launch {
            while (true) {
                val target = safetyTimerTargetMs.value
                if (target > 0L) {
                    val now = System.currentTimeMillis()
                    if (now >= target && safetyTimerFiredTargetMs != target) {
                        safetyTimerFiredTargetMs = target
                        val label = safetyTimerLabel.value.ifBlank { "Safety check-in" }
                        NomadNotifications.postAlert(
                            context = getApplication(),
                            idOffset = 88,
                            title = "Safety Check-In Due",
                            message = "$label timer expired. Open Emergency Hub to confirm you are OK or send SOS SMS."
                        )
                        _messages.emit("Safety Check-In due: $label")
                    }
                    delay(1000L)
                } else {
                    delay(4000L)
                }
            }
        }
        NomadServiceBridge.onTogglePauseTrack = { togglePauseTrackRecording() }
        NomadServiceBridge.onStopNavigation = { stopNavigation() }
        NomadServiceBridge.onToggleNavVoice = { toggleMapVoiceGuidance() }
        NomadServiceBridge.onCancelDownload = { cancelActiveDownload() }
        SharedFieldServerHost.onPreferLightTheme = { !darkTheme.value }
        SharedFieldServerHost.onFileUploadedCallback = { name ->
            viewModelScope.launch {
                _messages.emit("Received shared item: $name")
                NomadNotifications.postAlert(application, 6, "Received over Wi-Fi", "$name added to Library.")
            }
        }
        NomadServiceBridge.onStopServer = { stopFieldServer() }
        NomadServiceBridge.onToggleServer = { toggleFieldServer() }
        viewModelScope.launch {
            val followSys = prefs.appLanguageFollowSystem.first()
            val explicitGuideLang = prefs.rawGuideLanguageCode.first()
            val initialGuideLang = explicitGuideLang ?: if (followSys) {
                AppLanguage.resolveSystemLanguage(application.resources.configuration).code
            } else {
                AppLanguage.fromCode(prefs.appLanguageCode.first()).code
            }
            if (explicitGuideLang == null && initialGuideLang != "en") {
                prefs.setGuideLanguageCode(initialGuideLang)
            }
            repository.ensureSeeded(initialGuideLang)
            repository.migrateLegacyHistoryIfNeeded()
            _serverConfig.value = NomadServerConfig(
                serverName = prefs.serverName.first(),
                port = prefs.serverPort.first(),
                lockEnabled = prefs.serverLockEnabled.first(),
                passwordSaltHex = prefs.serverPasswordSalt.first(),
                passwordHashHex = prefs.serverPasswordHash.first(),
                allowUploads = prefs.serverAllowUploads.first()
            )
            val savedModeName = prefs.lastAskMode.first()
            val savedLocalId = prefs.lastLocalModelPackId.first()
            val savedProfileName = prefs.offlineLlmProfile.first()
            runCatching { OfflineLlmProfile.valueOf(savedProfileName) }.getOrNull()?.let {
                _offlineLlmProfile.value = it
            }
            if (!savedLocalId.isNullOrBlank()) {
                _selectedLocalModelPackId.value = savedLocalId
            }
            if (!savedModeName.isNullOrBlank()) {
                val restored = runCatching { AskEngineMode.valueOf(savedModeName) }.getOrNull()
                    ?: AskEngineMode.LOCAL_BM25
                _askMode.value = restored
                if (restored.name != savedModeName) {
                    prefs.setLastAskMode(restored.name)
                }
            }
            _packBytesUsed.value = hardwareMonitor.packStorageUsedBytes()
            refreshDetectedStoreLanguage(null)
            viewModelScope.launch {
                OfflineTranslatorEngine.autoDownloadLocalPackByIp(application)
            }

            // Instant offline preload of cached Store repositories so reopening the app has zero wait
            StoreRepositoryCache.loadDefaultKiwix(application)?.let { cached ->
                if (_kiwixCatalog.value.isEmpty()) _kiwixCatalog.value = cached.data
            }
            StoreRepositoryCache.loadDefaultHfModels(application)?.let { cached ->
                if (_hfModels.value.isEmpty()) {
                    _hfModels.value = cached.data.filterNot { ModelRoleClassifier.isEmbeddingRepo(it) }
                }
            }
            StoreRepositoryCache.loadDefaultResearch(application)?.let { cached ->
                if (_researchResults.value.isEmpty()) {
                    _researchResults.value = cached.data.items
                    _researchWarnings.value = cached.data.sourceWarnings
                }
            }
            _lastRepoSyncMs.value = StoreRepositoryCache.getLastDailySyncMs(application)
            StoreRepoSyncScheduler.ensureDailyScheduled(application)

            // Daily background freshness check (>= 24h) without blocking UI
            if (StoreRepositoryCache.isDailySyncDue(application)) {
                launch {
                    val lang = _storeLanguage.value
                    val updated = StoreRepositoryCache.syncDefaultRepositories(
                        context = application,
                        preferredLang2 = lang.code2.ifBlank { "en" },
                        preferredLang3 = lang.code3.ifBlank { "eng" }
                    )
                    if (updated) {
                        _lastRepoSyncMs.value = StoreRepositoryCache.getLastDailySyncMs(application)
                        StoreRepositoryCache.loadDefaultKiwix(application)?.let { _kiwixCatalog.value = it.data }
                        StoreRepositoryCache.loadDefaultHfModels(application)?.let {
                            _hfModels.value = it.data.filterNot { repo -> ModelRoleClassifier.isEmbeddingRepo(repo) }
                        }
                        StoreRepositoryCache.loadDefaultResearch(application)?.let {
                            _researchResults.value = it.data.items
                            _researchWarnings.value = it.data.sourceWarnings
                        }
                    }
                }
            }
        }
        // Refresh RAM & thermal telemetry cleanly every 4 seconds while active
        viewModelScope.launch {
            while (true) {
                delay(4000)
                _hardware.value = hardwareMonitor.snapshot()
            }
        }
    }

    fun selectTab(tab: NomadTab) {
        _selectedTab.value = tab
        viewModelScope.launch {
            prefs.setLastTab(tab.index)
            when (tab) {
                NomadTab.ASK -> Unit
                NomadTab.LIBRARY -> governor.acquire(EngineSlot.LIBRARY_READER, "Tab focus")
                NomadTab.MAP -> governor.acquire(EngineSlot.MAP_CANVAS, "Tab focus")
                NomadTab.TOOLKIT -> Unit
                NomadTab.PACKS -> Unit
            }
            _hardware.value = hardwareMonitor.snapshot()
        }
    }

    fun openModelDownloads() {
        _openModelsNonce.value += 1
        _selectedTab.value = NomadTab.PACKS
    }

    fun openKnowledgeDownloads() {
        _selectedTab.value = NomadTab.PACKS
    }

    fun selectStorageVolume(volumeId: String) {
        viewModelScope.launch {
            prefs.setDownloadVolumeId(volumeId)
            _storageVolumes.value = StorageLocationManager.listWritableVolumes(getApplication())
            val chosen = StorageLocationManager.resolvePreferredVolume(getApplication(), volumeId)
            _messages.emit("Download location set to ${chosen?.label ?: "Internal Storage"}")
        }
    }

    fun setCustomSafFolder(uri: Uri?) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            if (uri == null) {
                prefs.setCustomSafTreeUri(null)
                _messages.emit("Cleared custom SD / external folder")
                return@launch
            }
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { app.contentResolver.takePersistableUriPermission(uri, flags) }
            prefs.setCustomSafTreeUri(uri.toString())
            val label = StorageLocationManager.formatTreeUriLabel(uri.toString()) ?: "selected folder"
            _messages.emit("Finished downloads will also save to $label")
        }
    }

    fun toggleTheme() {
        viewModelScope.launch { prefs.setDarkTheme(!darkTheme.value) }
    }

    fun selectMeasurementUnit(unit: MeasurementUnit) {
        viewModelScope.launch {
            prefs.setMeasurementUnit(unit.prefValue)
            _messages.emit("Map measurements set to ${unit.label} (${unit.shortDesc})")
        }
    }

    fun selectWeatherUnit(unit: WeatherUnit) {
        viewModelScope.launch {
            prefs.setWeatherUnit(unit.prefValue)
            _messages.emit("Weather units set to ${unit.label} (${unit.shortDesc})")
        }
    }

    fun selectWeatherDataSource(source: WeatherDataSource) {
        viewModelScope.launch {
            prefs.setWeatherDataSource(source.prefValue)
            _messages.emit("Weather source set to ${source.label}")
        }
    }

    fun setWeatherCustomSourceUrl(url: String) {
        viewModelScope.launch {
            prefs.setWeatherCustomSourceUrl(url)
            _messages.emit(if (url.isBlank()) "Custom weather URL cleared" else "Custom weather URL saved")
        }
    }

    fun setAutoRecordNavTrack(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAutoRecordNavTrack(enabled)
        }
    }

    fun setGuideLanguage(code: String) {
        val option = FieldGuideLanguages.optionFor(code)
        viewModelScope.launch {
            prefs.setGuideLanguageCode(option.code)
            repository.syncFieldGuideLanguage(option.code)
            if (ttsState.value.isSpeaking || ttsState.value.isPaused) {
                ttsController.stop()
            }
            _messages.emit("Field guides switched to ${option.nativeName}")
        }
    }

    fun setAppLanguageFollowSystem(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAppLanguageFollowSystem(enabled)
            val resolved = if (enabled) {
                AppLanguage.resolveSystemLanguage(getApplication<Application>().resources.configuration)
            } else {
                AppLanguage.fromCode(prefs.appLanguageCode.first())
            }
            val guideOpt = FieldGuideLanguages.optionFor(resolved.code)
            prefs.setGuideLanguageCode(guideOpt.code)
            repository.syncFieldGuideLanguage(guideOpt.code)
        }
    }

    fun setAppLanguage(code: String) {
        val lang = AppLanguage.fromCode(code)
        viewModelScope.launch {
            prefs.setAppLanguageFollowSystem(false)
            prefs.setAppLanguageCode(lang.code)
            val guideOpt = FieldGuideLanguages.optionFor(lang.code)
            prefs.setGuideLanguageCode(guideOpt.code)
            repository.syncFieldGuideLanguage(guideOpt.code)
        }
    }

    fun dismissLowModelLoadedAlert() {
        _lowModelLoadedAlert.value = null
    }

    fun setAiMaxMode(enabled: Boolean) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            prefs.setAiMaxMode(enabled)
            _hasDndAccess.value = MaxModeController.hasDndAccess(app)
            if (enabled) {
                if (governorState.value.loadedModel != null) {
                    val res = MaxModeController.activate(app)
                    val note = when {
                        res.notificationsPaused -> "Notifications paused · caches cleared"
                        res.needsDndPermission -> "Caches cleared · grant DND access in Settings to pause alerts"
                        else -> "Caches cleared · max compute active"
                    }
                    _messages.emit("Max Mode on ($note)")
                } else {
                    _messages.emit("Max Mode armed — applies next time a local AI model loads")
                }
            } else {
                MaxModeController.deactivate(app)
                _messages.emit("Max Mode off — normal notification & CPU profile restored")
            }
        }
    }

    fun refreshDndAccess() {
        _hasDndAccess.value = MaxModeController.hasDndAccess(getApplication())
    }

    fun refreshHardware() {
        _hardware.value = hardwareMonitor.snapshot()
        _packBytesUsed.value = hardwareMonitor.packStorageUsedBytes()
        _storageVolumes.value = StorageLocationManager.listWritableVolumes(getApplication())
        _hasDndAccess.value = MaxModeController.hasDndAccess(getApplication())
    }

    fun unloadAllEngines() {
        viewModelScope.launch {
            LocalLlamaEngine.unload()
            LocalEmbeddingEngine.unload()
            MaxModeController.deactivate(getApplication())
            governor.unloadAll("User triggered")
            _hardware.value = hardwareMonitor.snapshot()
            _messages.emit("All engine leases released · RAM trimmed")
        }
    }

    fun onTrimMemory(level: Int) {
        viewModelScope.launch {
            if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) {
                LocalLlamaEngine.unload()
                LocalEmbeddingEngine.unload()
            }
            governor.onTrimMemory(level)
            _hardware.value = hardwareMonitor.snapshot()
        }
    }

    fun updateAskDraft(text: String) {
        _askQueryDraft.value = text
    }

    fun selectAskMode(mode: AskEngineMode) {
        _askMode.value = mode
        _localModelLoadError.value = null
        viewModelScope.launch { prefs.setLastAskMode(mode.name) }
        if (mode == AskEngineMode.LOCAL_BM25 && _onlineAiState.value is OnlineAiUiState.Error) {
            _onlineAiState.value = OnlineAiUiState.Idle
        }
    }

    fun selectLocalModelPack(pack: PackEntryEntity) {
        if (ModelRoleClassifier.isEmbeddingModel(pack)) {
            selectEmbeddingPack(pack)
            return
        }
        val currentLoaded = governorState.value.loadedModel
        _selectedLocalModelPackId.value = pack.id
        _askMode.value = AskEngineMode.LOCAL_GGUF
        _localModelLoadError.value = null
        viewModelScope.launch {
            prefs.setLastLocalModelPackId(pack.id)
            prefs.setLastAskMode(AskEngineMode.LOCAL_GGUF.name)
            if (currentLoaded != null && currentLoaded.packId != pack.id) {
                LocalLlamaEngine.unload()
                governor.unloadGgufModel()
                _hardware.value = hardwareMonitor.snapshot()
            }
        }
    }

    fun setSemanticSearchEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val embedPacks = packs.value.filter { ModelRoleClassifier.isEmbeddingGgufPack(it) }
            if (enabled && embedPacks.isEmpty()) {
                prefs.setSemanticSearchEnabled(false)
                _messages.emit("Download an embedding model from Store → AI Models first")
                return@launch
            }
            prefs.setSemanticSearchEnabled(enabled)
            if (enabled) {
                val activeId = selectedEmbeddingPackId.value
                val chosen = embedPacks.firstOrNull { it.id == activeId } ?: embedPacks.firstOrNull()
                if (chosen != null) {
                    if (chosen.id != activeId) prefs.setSelectedEmbeddingPackId(chosen.id)
                    indexMissingVectorsInBackground(chosen)
                }
            }
        }
    }

    fun selectEmbeddingPack(pack: PackEntryEntity) {
        viewModelScope.launch {
            prefs.setSelectedEmbeddingPackId(pack.id)
            prefs.setSemanticSearchEnabled(true)
            indexMissingVectorsInBackground(pack)
        }
    }

    fun reindexSemanticVectors() {
        val embedPacks = packs.value.filter { ModelRoleClassifier.isEmbeddingGgufPack(it) }
        val target = embedPacks.firstOrNull { it.id == selectedEmbeddingPackId.value } ?: embedPacks.firstOrNull()
        if (target == null) {
            viewModelScope.launch { _messages.emit("No embedding model downloaded yet") }
            return
        }
        viewModelScope.launch {
            _embedIndexingState.value = EmbedIndexUiState(isIndexing = true, statusNote = "Re-indexing Library…")
            governor.acquire(EngineSlot.EMBEDDING_MODEL, target.name)
            val res = repository.indexMissingChunksForModel(
                pack = target,
                threads = 2,
                forceRebuild = true
            ) { done, total ->
                _embedIndexingState.value = EmbedIndexUiState(
                    isIndexing = true,
                    done = done,
                    total = total,
                    statusNote = "Indexing $done/$total passages…"
                )
            }
            _embedIndexingState.value = EmbedIndexUiState()
            res.onSuccess { count ->
                _messages.emit("Indexed $count passages for Semantic Search")
            }.onFailure { err ->
                _messages.emit("Semantic indexing failed: ${err.message ?: "model error"}")
            }
        }
    }

    private fun indexMissingVectorsInBackground(pack: PackEntryEntity) {
        viewModelScope.launch {
            if (_embedIndexingState.value.isIndexing) return@launch
            _embedIndexingState.value = EmbedIndexUiState(isIndexing = true, statusNote = "Checking semantic index…")
            governor.acquire(EngineSlot.EMBEDDING_MODEL, pack.name)
            val res = repository.indexMissingChunksForModel(
                pack = pack,
                threads = 2,
                forceRebuild = false
            ) { done, total ->
                _embedIndexingState.value = EmbedIndexUiState(
                    isIndexing = true,
                    done = done,
                    total = total,
                    statusNote = "Embedding $done/$total passages…"
                )
            }
            _embedIndexingState.value = EmbedIndexUiState()
            res.onFailure { err ->
                Log.w("NomadViewModel", "Background semantic index error: ${err.message}")
            }
        }
    }

    fun dismissLocalModelLoadError() {
        _localModelLoadError.value = null
    }

    fun selectOfflineLlmProfile(profile: OfflineLlmProfile) {
        _offlineLlmProfile.value = profile
        viewModelScope.launch {
            prefs.setOfflineLlmProfile(profile.name)
            val loaded = governorState.value.loadedModel
            if (loaded != null) {
                val hw = hardwareMonitor.snapshot()
                val (ctx, thr) = profile.resolveConfig(hw)
                _messages.emit("${profile.label} selected ($thr threads, $ctx ctx) — applies next load")
            } else {
                _messages.emit("${profile.label} profile saved (${profile.shortLabel})")
            }
        }
    }

    fun startNewChat() {
        onlineAiJob?.cancel()
        onlineAiJob = null
        _onlineAiState.value = OnlineAiUiState.Idle
        _activeSessionId.value = 0L
        _askQueryDraft.value = ""
    }

    fun openChatSession(sessionId: Long) {
        onlineAiJob?.cancel()
        onlineAiJob = null
        _onlineAiState.value = OnlineAiUiState.Idle
        _activeSessionId.value = sessionId
    }

    fun deleteChatSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteChatSession(sessionId)
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = 0L
            }
            _messages.emit("Deleted saved conversation")
        }
    }

    fun dismissOnlineAiError() {
        if (_onlineAiState.value is OnlineAiUiState.Error) {
            _onlineAiState.value = OnlineAiUiState.Idle
        }
    }

    fun cancelOnlineAi() {
        onlineAiJob?.cancel()
        onlineAiJob = null
        _onlineAiState.value = OnlineAiUiState.Idle
    }

    private fun refreshCloudAiStates() {
        _cloudProviderStates.value = cloudAiStore.snapshotAllProviders()
        _activeCloudProvider.value = cloudAiStore.getActiveProvider()
        _activeCloudModelId.value = cloudAiStore.getActiveModelId()
        _cloudKbSearchEnabled.value = cloudAiStore.isKbSearchEnabled()
    }

    fun dismissCloudModelsFetchError() {
        _cloudModelsFetchError.value = null
    }

    fun saveCloudApiKey(provider: CloudAiProvider, rawKey: String, notify: Boolean = true) {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            clearCloudApiKey(provider)
            return
        }
        cloudAiStore.saveApiKey(provider, clean)
        _cloudModelsFetchError.value = null
        refreshCloudAiStates()
        if (notify) {
            viewModelScope.launch {
                _messages.emit("Saved ${provider.displayName} API key securely on device")
            }
        }
    }

    fun clearCloudApiKey(provider: CloudAiProvider) {
        cloudAiStore.clearApiKey(provider)
        cloudAiStore.clearFetchedModels(provider)
        if (_activeCloudProvider.value == provider) {
            cloudAiStore.setActiveSelection(provider, null)
            if (_askMode.value == AskEngineMode.CLOUD_API) {
                selectAskMode(AskEngineMode.LOCAL_BM25)
            }
        }
        _cloudModelsFetchError.value = null
        refreshCloudAiStates()
        viewModelScope.launch {
            _messages.emit("Removed ${provider.displayName} API key and cached models")
        }
    }

    fun saveCustomCloudEndpoint(baseUrl: String, displayLabel: String) {
        when (val validation = CloudUrlValidator.validateAndNormalizeBaseUrl(baseUrl)) {
            is CloudUrlValidation.Invalid -> {
                _cloudModelsFetchError.value = validation.reason
                return
            }
            is CloudUrlValidation.Valid -> {
                cloudAiStore.saveCustomEndpoint(validation.normalizedBaseUrl, displayLabel)
                _cloudModelsFetchError.value = null
                refreshCloudAiStates()
                viewModelScope.launch {
                    _messages.emit("Saved custom endpoint")
                }
            }
        }
    }

    fun fetchCloudModels(
        provider: CloudAiProvider,
        apiKeyOverride: String? = null,
        customBaseUrlOverride: String? = null,
        customLabelOverride: String? = null
    ) {
        if (_cloudModelsFetchBusy.value) return
        viewModelScope.launch {
            _cloudModelsFetchBusy.value = true
            _cloudModelsFetchError.value = null
            try {
                if (provider.supportsCustomBaseUrl && customBaseUrlOverride != null) {
                    val v = CloudUrlValidator.validateAndNormalizeBaseUrl(customBaseUrlOverride)
                    if (v is CloudUrlValidation.Invalid) {
                        _cloudModelsFetchError.value = v.reason
                        return@launch
                    }
                    val normalized = (v as CloudUrlValidation.Valid).normalizedBaseUrl
                    cloudAiStore.saveCustomEndpoint(normalized, customLabelOverride.orEmpty())
                }
                val keyToUse = apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() }
                    ?.also { cloudAiStore.saveApiKey(provider, it) }
                    ?: cloudAiStore.getApiKey(provider)
                val baseToUse = if (provider.supportsCustomBaseUrl) {
                    cloudAiStore.snapshotProviderState(provider).customBaseUrl
                } else ""

                val result = CloudAiClient.fetchModels(
                    provider = provider,
                    apiKey = keyToUse,
                    customBaseUrl = baseToUse
                )
                result.onSuccess { models ->
                    cloudAiStore.saveFetchedModels(provider, models)
                    val prevSelected = cloudAiStore.snapshotProviderState(provider).selectedModelId
                    if (prevSelected == null || models.none { it.id == prevSelected }) {
                        // Keep active selection cleared if previous model disappeared; let user pick
                        if (_activeCloudProvider.value == provider && _activeCloudModelId.value != null && models.none { it.id == _activeCloudModelId.value }) {
                            cloudAiStore.setActiveSelection(provider, null)
                        }
                    }
                    refreshCloudAiStates()
                    _messages.emit("Fetched ${models.size} models from ${provider.shortName}")
                }.onFailure { err ->
                    _cloudModelsFetchError.value = err.message ?: "Failed to fetch models from server."
                    refreshCloudAiStates()
                }
            } finally {
                _cloudModelsFetchBusy.value = false
            }
        }
    }

    fun selectCloudModel(provider: CloudAiProvider, model: CloudModelInfo) {
        cloudAiStore.setActiveSelection(provider, model.id)
        _askMode.value = AskEngineMode.CLOUD_API
        _localModelLoadError.value = null
        _onlineAiState.value = OnlineAiUiState.Idle
        refreshCloudAiStates()
        viewModelScope.launch {
            prefs.setLastAskMode(AskEngineMode.CLOUD_API.name)
            _messages.emit("Active AI: ${provider.shortName} · ${model.displayName}")
        }
    }

    fun setCloudKbSearchEnabled(enabled: Boolean) {
        cloudAiStore.setKbSearchEnabled(enabled)
        _cloudKbSearchEnabled.value = enabled
    }

    fun getCloudApiKeyForUi(provider: CloudAiProvider): String =
        cloudAiStore.getApiKey(provider)

    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "from", "are", "was", "were",
        "what", "when", "where", "which", "who", "how", "why", "can", "could",
        "will", "would", "should", "have", "has", "had", "does", "did", "about",
        "into", "your", "you", "tell", "give", "show", "make", "like", "know",
        "today", "day", "date", "time", "now", "hello", "hey", "thanks", "thank"
    )

    private fun currentDateContext(): String {
        val now = Date()
        val weekday = SimpleDateFormat("EEEE", Locale.getDefault()).format(now)
        val fullDate = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(now)
        val time = SimpleDateFormat("HH:mm z", Locale.getDefault()).format(now)
        return "Today is $weekday, $fullDate. Current local time is $time."
    }

    private fun isDateTimeQuestion(query: String): Boolean {
        val lower = query.lowercase()
        return lower.contains("what day") ||
            lower.contains("which day") ||
            lower.contains("today's date") ||
            lower.contains("date today") ||
            lower.contains("what date") ||
            lower.contains("what time") ||
            lower.contains("day is it") ||
            lower.contains("day of the week")
    }

    private fun isGreetingOnly(query: String): Boolean {
        val clean = query.lowercase().replace(Regex("[^a-z\\s]"), "").trim()
        return clean in setOf("hi", "hello", "hey", "yo", "good morning", "good afternoon", "good evening", "thanks", "thank you")
    }

    private fun extractKeywords(query: String): List<String> =
        query.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in stopWords }
            .distinct()
            .take(5)

    private fun extractCleanSubject(rawQuery: String): String {
        var text = rawQuery.trim().replace(Regex("\\s+"), " ")
        val leadingPrefixes = listOf(
            "what is the meaning of ", "what is the definition of ",
            "what are ", "what is ", "what's ", "whats ",
            "who are ", "who is ", "who was ", "who were ",
            "where is ", "where are ", "when was ", "when did ",
            "definition of ", "meaning of ", "define ", "explain ",
            "tell me about ", "information about ", "search for ", "find ",
            "apa itu ", "apakah ", "siapa itu ", "siapa ", "dimana ", "di mana "
        )
        val lowerCheck = text.lowercase()
        for (prefix in leadingPrefixes) {
            if (lowerCheck.startsWith(prefix)) {
                text = text.substring(prefix.length).trim()
                break
            }
        }
        text = text.trimEnd('?', '!', '.', ',', ':', ';', '"', '\'')
        val trailingNoise = listOf(" is", " are", " was", " were", " means", " meaning", " definition", " itu", " adalah")
        var changed = true
        while (changed) {
            changed = false
            val lowerTrail = text.lowercase()
            for (suffix in trailingNoise) {
                if (lowerTrail.endsWith(suffix) && text.length > suffix.length + 1) {
                    text = text.dropLast(suffix.length).trim()
                    changed = true
                    break
                }
            }
        }
        return text.trim().ifBlank { rawQuery.trim() }
    }

    private fun decodeHtmlEntities(text: String): String {
        var out = text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
            .replace("&rsquo;", "’")
            .replace("&lsquo;", "‘")
            .replace("&rdquo;", "”")
            .replace("&ldquo;", "“")
        out = Regex("&#(\\d+);").replace(out) { m ->
            val cp = m.groupValues[1].toIntOrNull()
            if (cp != null && cp in 32..0x10FFFF) String(Character.toChars(cp)) else " "
        }
        out = Regex("&#x([0-9a-fA-F]+);").replace(out) { m ->
            val cp = m.groupValues[1].toIntOrNull(16)
            if (cp != null && cp in 32..0x10FFFF) String(Character.toChars(cp)) else " "
        }
        return out
    }

    private fun extractZimLeadDefinition(rawHtml: String, maxChars: Int = 520): String {
        var cleaned = rawHtml
            .replace(Regex("<!--.*?-->", setOf(RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<(script|style|head|nav|footer|noscript|svg)[^>]*>.*?</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
            .replace(Regex("<(figcaption|sup|aside)[^>]*>.*?</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")

        // Strip nested Wikipedia infobox / navbox tables cleanly from innermost to outermost
        val innerTableRegex = Regex("<table\\b[^>]*>(?:(?!</?table\\b).)*?</table>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        repeat(8) {
            val next = innerTableRegex.replace(cleaned, " ")
            if (next == cleaned) return@repeat
            cleaned = next
        }

        val paragraphRegex = Regex("<p\\b([^>]*)>(.*?)</p>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val leadParagraphs = mutableListOf<String>()
        for (match in paragraphRegex.findAll(cleaned)) {
            val attrs = match.groupValues[1].lowercase()
            if (attrs.contains("mw-empty-elt") || attrs.contains("hatnote") || attrs.contains("shortdescription")) {
                continue
            }
            val text = decodeHtmlEntities(
                match.groupValues[2]
                    .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<[^>]+>"), " ")
            )
                .replace(Regex("\\[(?:\\d+|[a-z]|citation needed|note \\d+)\\]", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s+"), " ")
                .replace(" .", ".")
                .replace(" ,", ",")
                .trim()
            if (text.length < 30 || !text.any { it.isLetter() }) continue
            val lower = text.lowercase()
            if (lower.startsWith("for other uses") ||
                lower.startsWith("for a list of") ||
                lower.startsWith("this article is about") ||
                lower.startsWith("coordinates:") ||
                lower.startsWith("redirect") ||
                lower.contains("may refer to:")
            ) continue

            leadParagraphs.add(text)
            if (leadParagraphs.sumOf { it.length } >= maxChars || leadParagraphs.size >= 2) break
        }

        if (leadParagraphs.isNotEmpty()) {
            val joined = leadParagraphs.joinToString("\n\n")
            if (joined.length <= maxChars) return joined
            val cut = joined.take(maxChars)
            val lastStop = maxOf(cut.lastIndexOf(". "), cut.lastIndexOf(" "))
            return (if (lastStop >= maxChars / 2) cut.take(lastStop + 1) else cut).trimEnd() + "…"
        }

        // Fallback if archive uses <div> blocks instead of <p>
        val plain = decodeHtmlEntities(
            cleaned
                .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("</(div|li|h[1-6])>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), " ")
        )
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
        return if (plain.length > maxChars) plain.take(maxChars).trimEnd() + "…" else plain
    }

    private data class ZimKnowledgeHit(
        val snippets: List<Pair<String, String>>,
        val images: List<LocalImageRef>
    )

    private data class ZimScoredCandidate(
        val entryIndex: Int,
        val namespace: Char,
        val url: String,
        val title: String,
        val score: Double
    )

    private fun scoreZimTitleMatch(cleanSubject: String, title: String, url: String, ftsScore: Double): Double {
        val subj = cleanSubject.lowercase().trim()
        val tLow = title.lowercase().trim()
        val urlLeaf = url.substringAfterLast('/').replace('_', ' ').lowercase().trim()
        var score = ftsScore
        if (subj.isNotBlank()) {
            when {
                tLow == subj || urlLeaf == subj -> score += 1200.0
                tLow.startsWith("$subj (") -> score += 850.0
                tLow.startsWith(subj) && !tLow.removePrefix(subj).startsWith("'") && !tLow.removePrefix(subj).startsWith("’") -> score += 500.0
                tLow.contains(subj) -> score += 160.0
            }
            if ((tLow.contains("'") || tLow.contains("’")) && !subj.contains("'") && !subj.contains("’")) {
                score -= 220.0
            }
            if (tLow.startsWith("list of ") && !subj.startsWith("list of ")) {
                score -= 180.0
            }
        }
        score += LocalRetriever.scoreSemanticText(cleanSubject, title) * 140.0
        return score
    }

    private suspend fun searchDownloadedZimKnowledge(
        query: String,
        maxSnippets: Int = 2,
        maxCharsPerSnippet: Int = 520,
        maxImages: Int = 3
    ): ZimKnowledgeHit {
        if (isGreetingOnly(query) || isDateTimeQuestion(query)) {
            return ZimKnowledgeHit(emptyList(), emptyList())
        }
        val cleanSubject = extractCleanSubject(query)
        val keywords = extractKeywords(cleanSubject).ifEmpty { extractKeywords(query) }
        if (keywords.isEmpty() && cleanSubject.length < 2) return ZimKnowledgeHit(emptyList(), emptyList())

        val zimPacks = packs.value.filter {
            it.kind.equals("ZIM", ignoreCase = true) &&
                !it.localFilePath.isNullOrBlank() &&
                java.io.File(it.localFilePath).exists()
        }.take(2)
        if (zimPacks.isEmpty()) return ZimKnowledgeHit(emptyList(), emptyList())

        val results = mutableListOf<Pair<String, String>>()
        val refs = mutableListOf<LocalImageRef>()
        val seenRefs = HashSet<String>()
        val appCtx = getApplication<Application>()

        for (pack in zimPacks) {
            if (results.size >= maxSnippets && refs.size >= maxImages) break
            val file = java.io.File(pack.localFilePath ?: continue)
            val reader = ZimArchiveReader.open(file).getOrNull() ?: continue
            reader.use { zim ->
                val candidateMap = LinkedHashMap<Int, ZimScoredCandidate>()

                // 1) Directory exact & prefix title lookups using clean subject first
                val dirHits = mutableListOf<ZimArticleSummary>()
                if (cleanSubject.length >= 2) {
                    dirHits.addAll(zim.searchArticles(cleanSubject, limit = 8))
                }
                if (dirHits.isEmpty() && keywords.isNotEmpty()) {
                    dirHits.addAll(zim.searchArticles(keywords.joinToString(" "), limit = 6))
                }
                if (dirHits.isEmpty()) {
                    for (kw in keywords) {
                        dirHits.addAll(zim.searchArticles(kw, limit = 4))
                        if (dirHits.isNotEmpty()) break
                    }
                }
                for (entry in dirHits) {
                    val s = scoreZimTitleMatch(cleanSubject, entry.title, entry.url, ftsScore = 40.0)
                    val prev = candidateMap[entry.entryIndex]
                    if (prev == null || s > prev.score) {
                        candidateMap[entry.entryIndex] = ZimScoredCandidate(
                            entryIndex = entry.entryIndex,
                            namespace = entry.namespace,
                            url = entry.url,
                            title = entry.title,
                            score = s
                        )
                    }
                }

                // 2) Full-text SQLite FTS4 hits (clean subject + synonym expansion fallback)
                val primaryQuery = if (cleanSubject.length >= 2) cleanSubject else keywords.joinToString(" ")
                val ftsPool = LinkedHashMap<Int, ZimFtsHit>()
                for (hit in ZimFullTextIndex.search(appCtx, file, primaryQuery, limit = maxSnippets + 6)) {
                    ftsPool.putIfAbsent(hit.entryIndex, hit)
                }
                if (ftsPool.size < maxSnippets && keywords.isNotEmpty()) {
                    val synTerms = LocalRetriever.expandQuerySynonyms(keywords, maxExtras = 3)
                    for (syn in synTerms) {
                        for (hit in ZimFullTextIndex.search(appCtx, file, syn, limit = 3)) {
                            ftsPool.putIfAbsent(hit.entryIndex, hit)
                        }
                        if (ftsPool.size >= maxSnippets + 6) break
                    }
                }
                for (hit in ftsPool.values) {
                    val ftsBase = LocalRetriever.scoreSemanticText(cleanSubject, "${hit.title} ${hit.snippet}") * 80.0
                    val s = scoreZimTitleMatch(cleanSubject, hit.title, hit.url, ftsScore = ftsBase)
                    val prev = candidateMap[hit.entryIndex]
                    if (prev == null || s > prev.score) {
                        candidateMap[hit.entryIndex] = ZimScoredCandidate(
                            entryIndex = hit.entryIndex,
                            namespace = hit.namespace,
                            url = hit.url,
                            title = hit.title,
                            score = s
                        )
                    }
                }

                val subjLower = cleanSubject.lowercase()
                val ranked = candidateMap.values.sortedByDescending { it.score }
                for (cand in ranked) {
                    if (results.size >= maxSnippets && refs.size >= maxImages) break
                    val blob = zim.readByIndex(cand.entryIndex) ?: continue
                    val isHtmlOrText = blob.mimeType.contains("html", ignoreCase = true) ||
                        blob.mimeType.contains("text", ignoreCase = true)
                    if (!isHtmlOrText) continue

                    val plain = extractZimLeadDefinition(blob.bytes.toString(Charsets.UTF_8), maxCharsPerSnippet)
                    if (plain.length < 35) continue

                    val titleLower = cand.title.lowercase()
                    val plainLower = plain.lowercase()
                    val matchedKwCount = keywords.count { kw ->
                        titleLower.contains(kw) || plainLower.contains(kw)
                    }
                    val isRelevant = cand.score >= 160.0 ||
                        (cand.score >= 48.0 && matchedKwCount >= 1 && (
                            keywords.size <= 1 ||
                                matchedKwCount >= 2 ||
                                (subjLower.length >= 3 && (titleLower.contains(subjLower) || plainLower.contains(subjLower)))
                            ))
                    if (!isRelevant) continue

                    if (results.size < maxSnippets && results.none { it.first.startsWith(cand.title, ignoreCase = true) }) {
                        results.add("${cand.title} (${pack.name})" to plain)
                    }
                    if (refs.size < maxImages && seenRefs.add("${file.absolutePath}:${cand.url}")) {
                        val hasThumb = zim.getArticleThumbnail(cand.entryIndex) != null
                        refs.add(
                            LocalImageRef(
                                zimFilePath = file.absolutePath,
                                packName = pack.name,
                                entryIndex = cand.entryIndex,
                                namespace = cand.namespace,
                                url = cand.url,
                                articleTitle = cand.title,
                                hasThumbnail = hasThumb,
                                snippet = plain
                            )
                        )
                    }
                }
            }
        }
        return ZimKnowledgeHit(results, refs)
    }

    private suspend fun streamTextGradually(
        query: String,
        fullText: String,
        modelLabel: String
    ) {
        val tokens = Regex("\\S+\\s*|\\n+").findAll(fullText).map { it.value }.toList()
        if (tokens.size <= 16) {
            _onlineAiState.value = OnlineAiUiState.Streaming(query, fullText, modelLabel)
            return
        }
        val chunkSize = when {
            tokens.size > 160 -> 14
            else -> 8
        }
        val delayMs = 6L
        val buffer = StringBuilder(fullText.length)
        var i = 0
        while (i < tokens.size) {
            val end = (i + chunkSize).coerceAtMost(tokens.size)
            for (j in i until end) {
                buffer.append(tokens[j])
            }
            _onlineAiState.value = OnlineAiUiState.Streaming(query, buffer.toString(), modelLabel)
            i = end
            if (i < tokens.size) delay(delayMs)
        }
    }

    fun submitLocalAsk(rawQuery: String = _askQueryDraft.value) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return
        val mode = _askMode.value
        if (mode == AskEngineMode.CLOUD_API) {
            submitCloudApiAsk(query)
            return
        }
        if (mode == AskEngineMode.LOCAL_GGUF) {
            submitLocalGgufAsk(query)
            return
        }
        viewModelScope.launch {
            val startNs = System.nanoTime()
            if (isDateTimeQuestion(query)) {
                val elapsed = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                val newSessionId = repository.recordAsk(
                    query = query,
                    summary = "**${currentDateContext()}**",
                    citations = emptyList(),
                    retrievalMs = elapsed,
                    chunksScanned = 0,
                    engineUsed = "Device Clock",
                    sessionId = _activeSessionId.value
                )
                _activeSessionId.value = newSessionId
                _askQueryDraft.value = ""
                return@launch
            }
            governor.acquire(EngineSlot.BM25_RETRIEVER, "RAG lookup")
            val activeEmbedPack = if (semanticSearchEnabled.value) {
                val embedId = selectedEmbeddingPackId.value
                packs.value.filter { ModelRoleClassifier.isEmbeddingGgufPack(it) }
                    .let { list -> list.firstOrNull { it.id == embedId } ?: list.firstOrNull() }
            } else null

            val cleanQueryForCorpus = extractCleanSubject(query)
            val corpusQuery = if (cleanQueryForCorpus.length >= 2) cleanQueryForCorpus else query
            val hits: List<ScoredChunk>
            val elapsedMs: Long
            val scanned: Int
            var usedDenseVectors = false
            var semFallbackReason: String? = null

            if (activeEmbedPack != null) {
                governor.acquire(EngineSlot.EMBEDDING_MODEL, activeEmbedPack.name)
                val sem = repository.searchSemanticLibrary(
                    query = corpusQuery,
                    embeddingPack = activeEmbedPack,
                    threads = 2,
                    topK = 4
                ) { done, total ->
                    if (done < total) {
                        _embedIndexingState.value = EmbedIndexUiState(
                            isIndexing = true,
                            done = done,
                            total = total,
                            statusNote = "Indexing $done/$total passages…"
                        )
                    } else {
                        _embedIndexingState.value = EmbedIndexUiState()
                    }
                }
                hits = sem.hits
                elapsedMs = sem.elapsedMs
                scanned = sem.chunksScanned
                usedDenseVectors = sem.usedDenseVectors
                semFallbackReason = sem.fallbackReason
            } else {
                val bm25 = repository.searchLocalCorpus(corpusQuery, topK = 4)
                hits = bm25.first
                elapsedMs = bm25.second
                scanned = bm25.third
            }
            _embedIndexingState.value = EmbedIndexUiState()

            val citations = hits.mapIndexed { idx, hit ->
                CitationRef(
                    index = idx + 1,
                    docId = hit.chunk.documentId,
                    docTitle = hit.docTitle,
                    heading = hit.chunk.heading,
                    excerpt = hit.chunk.content
                        .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
                        .replace(Regex("""\[figure:[^\]]*\|([^\]]*)\]"""), "[Diagram: $1]")
                        .replace(Regex("""\[figure:[^\]]*\]"""), "")
                        .trim(),
                    score = hit.score
                )
            }
            val zimKnowledge = searchDownloadedZimKnowledge(query, maxSnippets = 3, maxCharsPerSnippet = 520, maxImages = 3)
            val zimSnippets = zimKnowledge.snippets
            val hasResults = citations.isNotEmpty() || zimSnippets.isNotEmpty()
            val summary = if (hasResults) {
                buildString {
                    citations.forEachIndexed { idx, cite ->
                        if (idx > 0) appendLine("\n")
                        appendLine("**${cite.docTitle}** · ${cite.heading}")
                        appendLine(cite.excerpt.take(420))
                        append("Source: ${cite.docTitle} [${cite.index}]")
                    }
                    zimKnowledge.images.filter { it.snippet.isNotBlank() }.forEachIndexed { zIdx, ref ->
                        if (isNotEmpty()) appendLine("\n")
                        appendLine("**${ref.articleTitle}** · ${ref.packName}")
                        appendLine(ref.snippet.take(420))
                        append("Source: ${ref.articleTitle} (${ref.packName})")
                    }
                }.trim()
            } else {
                "No reliable match found in $scanned indexed local passages or downloaded `.zim` archives for \"$query\". Try clearer keywords, switch to a **Local AI** model, or import a document in **Library**."
            }
            val totalMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(elapsedMs)
            val engineTag = when {
                activeEmbedPack != null && usedDenseVectors ->
                    "Library Search · Semantic (${activeEmbedPack.name.substringBefore(" (")})"
                activeEmbedPack != null ->
                    "Library Search · Keyword Fallback (${semFallbackReason?.take(34) ?: "embed unavailable"})"
                else -> "Library Search"
            }
            val newSessionId = repository.recordAsk(
                query = query,
                summary = summary,
                citations = citations,
                retrievalMs = totalMs,
                chunksScanned = scanned + zimKnowledge.images.size,
                engineUsed = engineTag,
                sessionId = _activeSessionId.value,
                localImages = if (hasResults) zimKnowledge.images else emptyList()
            )
            _activeSessionId.value = newSessionId
            _askQueryDraft.value = ""
            _hardware.value = hardwareMonitor.snapshot()
        }
    }

    private fun submitLocalGgufAsk(cleanQuery: String) {
        val activeModel = governorState.value.loadedModel
        if (activeModel == null || !LocalLlamaEngine.isLoaded) {
            viewModelScope.launch {
                _messages.emit("Tap Load in the chat box to load your selected local model first.")
            }
            return
        }
        onlineAiJob?.cancel()
        onlineAiJob = viewModelScope.launch {
            _askQueryDraft.value = ""
            _onlineAiState.value = OnlineAiUiState.Loading(activeModel.name, cleanQuery)
            try {
                governor.acquire(EngineSlot.LOCAL_GGUF_MODEL, activeModel.name)
                val modelAssess = ModelCapabilityAdvisor.assess(
                    name = activeModel.name,
                    repoOrPath = activeModel.filePath,
                    fileSizeMb = activeModel.fileSizeMb,
                    tensorCount = activeModel.tensorCount,
                    contextSize = activeModel.contextSize
                )
                val allowKnowledgeBase = modelAssess.supportsKnowledgeBase
                val activeEmbedPack = if (allowKnowledgeBase && semanticSearchEnabled.value) {
                    val embedId = selectedEmbeddingPackId.value
                    packs.value.filter { ModelRoleClassifier.isEmbeddingGgufPack(it) }
                        .let { list -> list.firstOrNull { it.id == embedId } ?: list.firstOrNull() }
                } else null

                val relevantHits: List<ScoredChunk>
                val scanned: Int
                val zimKnowledge: ZimKnowledgeHit
                val zimSnippets: List<Pair<String, String>>
                var usedSemanticRag = false
                var ragFallbackReason: String? = null
                if (allowKnowledgeBase) {
                    val hwNow = hardwareMonitor.snapshot()
                    val canRunEmbedAlongsideLlm = activeEmbedPack != null && hwNow.availRamMb >= 480L
                    val hits: List<ScoredChunk>
                    val totalScanned: Int
                    if (canRunEmbedAlongsideLlm) {
                        governor.acquire(EngineSlot.EMBEDDING_MODEL, activeEmbedPack!!.name)
                        val sem = repository.searchSemanticLibrary(
                            query = cleanQuery,
                            embeddingPack = activeEmbedPack,
                            threads = 2,
                            topK = 4
                        )
                        if (hwNow.availRamMb < 2200L) {
                            LocalEmbeddingEngine.unload()
                        }
                        hits = sem.hits
                        totalScanned = sem.chunksScanned
                        usedSemanticRag = sem.usedDenseVectors
                        ragFallbackReason = sem.fallbackReason
                    } else {
                        if (activeEmbedPack != null) {
                            ragFallbackReason = "Low free RAM (${hwNow.availRamMb} MB)"
                        }
                        val bm25 = repository.searchLocalCorpus(cleanQuery, topK = 4)
                        hits = bm25.first
                        totalScanned = bm25.third
                    }
                    val queryTerms = LocalRetriever.tokenize(cleanQuery, dropStopWords = true)
                    val minMatches = if (queryTerms.size >= 2) 2 else 1
                    relevantHits = hits.filter { hit ->
                        if (usedSemanticRag) {
                            hit.denseScore >= 0.38 ||
                                (hit.denseScore >= 0.30 && hit.matchedTerms.isNotEmpty()) ||
                                (hit.matchedTerms.size >= minMatches && hit.bm25Score >= 2.6)
                        } else {
                            (hit.matchedTerms.size >= minMatches && hit.bm25Score >= 1.8) ||
                                hit.bm25Score >= 3.0
                        }
                    }.take(3)
                    scanned = totalScanned
                    zimKnowledge = searchDownloadedZimKnowledge(cleanQuery, maxSnippets = 2, maxCharsPerSnippet = 320, maxImages = 3)
                    val cleanSubj = extractCleanSubject(cleanQuery)
                    zimSnippets = zimKnowledge.snippets.filter { (title, snippet) ->
                        LocalRetriever.scoreSemanticText(cleanQuery, "$title $snippet") >= 0.28 ||
                            (cleanSubj.length >= 3 && title.contains(cleanSubj, ignoreCase = true))
                    }
                } else {
                    // Knowledge Base context injection is disabled on small/low-context models
                    // to prevent context overflow, fabricated citations, and misleading answers.
                    relevantHits = emptyList()
                    scanned = 0
                    zimKnowledge = ZimKnowledgeHit(emptyList(), emptyList())
                    zimSnippets = emptyList()
                }

                val citations = relevantHits.mapIndexed { idx, hit ->
                    CitationRef(
                        index = idx + 1,
                        docId = hit.chunk.documentId,
                        docTitle = hit.docTitle,
                        heading = hit.chunk.heading,
                        excerpt = hit.chunk.content
                            .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
                            .replace(Regex("""\[figure:[^\]]*\|([^\]]*)\]"""), "[Diagram: $1]")
                            .replace(Regex("""\[figure:[^\]]*\]"""), "")
                            .trim(),
                        score = hit.score
                    )
                }
                val needsDateContext = Regex("""\b(today|date|time|year|month|day|week)\b""", RegexOption.IGNORE_CASE)
                    .containsMatchIn(cleanQuery)
                val recentTurns = askHistory.value.take(if (allowKnowledgeBase) 2 else 1).reversed()
                val hasContext = allowKnowledgeBase && (citations.isNotEmpty() || zimSnippets.isNotEmpty())

                val systemPrompt = buildString {
                    if (allowKnowledgeBase && hasContext) {
                        append("You are an accurate offline field assistant. Answer the user's question concisely in plain English or clean Markdown using ONLY facts from the Reference notes below that directly answer the question. If the Reference notes do not contain a direct answer, say clearly: \"I cannot find a reliable answer to that in the available offline knowledge.\" Do not guess, extrapolate, or invent facts.")
                    } else if (allowKnowledgeBase) {
                        append("You are an offline assistant. Answer directly only if you are certain of the facts. If the question asks about specific facts you do not know or is outside your offline knowledge, clearly reply: \"I cannot find a reliable answer in the available offline knowledge.\" Never invent facts or citations.")
                    } else {
                        append("You are a compact offline assistant. Give a brief, direct answer in plain language only if you are sure. If you are not sure, clearly say \"I am not sure\" and do not guess or invent facts or citations.")
                    }
                    if (needsDateContext) {
                        append(" Today's date is ${currentDateContext()}.")
                    }
                }.trim()

                val prompt = buildString {
                    if (recentTurns.isNotEmpty()) {
                        appendLine("Conversation so far:")
                        recentTurns.forEach { turn ->
                            val cleanA = turn.responseSummary
                                .replace(Regex("\\[\\d+]"), "")
                                .replace(Regex("\\s+"), " ")
                                .trim()
                                .take(if (allowKnowledgeBase) 160 else 100)
                            appendLine("User: ${turn.query.take(if (allowKnowledgeBase) 120 else 80)}")
                            appendLine("Assistant: $cleanA")
                        }
                        appendLine()
                    }
                    if (hasContext) {
                        appendLine("Reference notes (cite [1], [2], etc. only if actually used):")
                        citations.forEach { cite ->
                            appendLine("[${cite.index}] ${cite.docTitle} (${cite.heading}): ${cite.excerpt.take(280)}")
                        }
                        zimSnippets.forEachIndexed { idx, (title, snippet) ->
                            val num = citations.size + idx + 1
                            appendLine("[$num] $title: ${snippet.take(280)}")
                        }
                        appendLine()
                    }
                    append("User: $cleanQuery")
                }

                val reply = LocalLlamaEngine.complete(
                    prompt = prompt,
                    systemPrompt = systemPrompt,
                    maxTokens = if (allowKnowledgeBase) null else 220,
                    maxMode = aiMaxMode.value
                ).getOrThrow()

                streamTextGradually(cleanQuery, reply.text, activeModel.name)

                val speedTag = if (reply.tokensPerSecond > 0f) " · ${"%.1f".format(reply.tokensPerSecond)} tok/s" else ""
                val kbTag = if (!allowKnowledgeBase) " · No KB" else ""
                val semTag = when {
                    usedSemanticRag -> " · Semantic RAG"
                    activeEmbedPack != null && ragFallbackReason != null -> " · RAG fallback"
                    else -> ""
                }
                val extraZimTag = if (zimSnippets.isNotEmpty()) " · +${zimSnippets.size} ZIM" else ""
                val usedImages = if (allowKnowledgeBase && zimSnippets.isNotEmpty()) zimKnowledge.images else emptyList()
                val imgTag = if (usedImages.isNotEmpty()) " · ${usedImages.size} img" else ""
                val newSessionId = repository.recordAsk(
                    query = cleanQuery,
                    summary = reply.text,
                    citations = citations,
                    retrievalMs = reply.elapsedMs,
                    chunksScanned = scanned + zimSnippets.size,
                    engineUsed = "${activeModel.name}$speedTag$kbTag$semTag$extraZimTag$imgTag",
                    sessionId = _activeSessionId.value,
                    userImagePath = null,
                    localImages = usedImages
                )
                _activeSessionId.value = newSessionId
                _onlineAiState.value = OnlineAiUiState.Idle
                _hardware.value = hardwareMonitor.snapshot()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("NomadViewModel", "Local GGUF inference failed", e)
                _onlineAiState.value = OnlineAiUiState.Error(
                    cleanQuery,
                    "Offline model error: ${e.localizedMessage ?: "failed to generate reply"}"
                )
            }
        }
    }

    private fun submitCloudApiAsk(cleanQuery: String) {
        val provider = _activeCloudProvider.value
        val providerState = cloudAiStore.snapshotProviderState(provider)
        val modelId = _activeCloudModelId.value
            ?.takeIf { id -> providerState.fetchedModels.any { it.id == id } }
            ?: providerState.selectedModelId
        val apiKey = cloudAiStore.getApiKey(provider)
        if (provider.requiresApiKey && apiKey.isBlank()) {
            _onlineAiState.value = OnlineAiUiState.Error(
                cleanQuery,
                "No API key configured for ${provider.displayName}. Open AI API Keys to add your key and fetch models."
            )
            return
        }
        if (modelId.isNullOrBlank()) {
            _onlineAiState.value = OnlineAiUiState.Error(
                cleanQuery,
                "No model selected for ${provider.displayName}. Fetch available models from the server and select one."
            )
            return
        }
        val activeModelInfo = providerState.fetchedModels.firstOrNull { it.id == modelId }
        val modelLabel = "${providerState.effectiveShortLabel} · ${activeModelInfo?.displayName ?: modelId}"
        val allowKbSearch = _cloudKbSearchEnabled.value

        onlineAiJob?.cancel()
        onlineAiJob = viewModelScope.launch {
            _askQueryDraft.value = ""
            _onlineAiState.value = OnlineAiUiState.Loading(modelLabel, cleanQuery)
            try {
                governor.acquire(EngineSlot.ONLINE_AI, modelLabel)
                val collectedCitations = LinkedHashMap<String, CitationRef>()
                val collectedImages = LinkedHashMap<String, LocalImageRef>()
                var totalChunksScanned = 0
                var usedDenseVectors = false

                suspend fun runSemanticKbSearch(searchQuery: String, topK: Int): String {
                    val activeEmbedPack = if (semanticSearchEnabled.value) {
                        val embedId = selectedEmbeddingPackId.value
                        packs.value.filter { ModelRoleClassifier.isEmbeddingGgufPack(it) }
                            .let { list -> list.firstOrNull { it.id == embedId } ?: list.firstOrNull() }
                    } else null

                    val hits: List<ScoredChunk>
                    val modeLabel: String
                    if (activeEmbedPack != null) {
                        val sem = repository.searchSemanticLibrary(
                            query = searchQuery,
                            embeddingPack = activeEmbedPack,
                            threads = 2,
                            topK = topK
                        )
                        hits = sem.hits
                        totalChunksScanned = maxOf(totalChunksScanned, sem.chunksScanned)
                        if (sem.usedDenseVectors) {
                            usedDenseVectors = true
                            modeLabel = "dense_neural_plus_bm25_rrf"
                        } else {
                            modeLabel = "local_semantic_plus_bm25_rrf"
                        }
                    } else {
                        val bm25 = repository.searchLocalCorpus(searchQuery, topK = topK)
                        hits = bm25.first
                        totalChunksScanned = maxOf(totalChunksScanned, bm25.third)
                        modeLabel = "local_semantic_plus_bm25_rrf"
                    }

                    val resultsArray = JSONArray()
                    for (hit in hits) {
                        val citeKey = "${hit.chunk.documentId}:${hit.chunk.chunkIndex}"
                        val cleanExcerpt = hit.chunk.content
                            .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
                            .replace(Regex("""\[figure:[^\]]*\|([^\]]*)\]"""), "[Diagram: $1]")
                            .replace(Regex("""\[figure:[^\]]*\]"""), "")
                            .trim()
                        val cite = collectedCitations.getOrPut(citeKey) {
                            CitationRef(
                                index = collectedCitations.size + 1,
                                docId = hit.chunk.documentId,
                                docTitle = hit.docTitle,
                                heading = hit.chunk.heading,
                                excerpt = cleanExcerpt,
                                score = hit.score
                            )
                        }
                        resultsArray.put(
                            org.json.JSONObject()
                                .put("citation", "[${cite.index}]")
                                .put("source_type", "library_document")
                                .put("doc_title", cite.docTitle)
                                .put("heading", cite.heading)
                                .put("score", "%.2f".format(Locale.US, hit.score))
                                .put("excerpt", cite.excerpt.take(650))
                        )
                    }

                    val zimHit = searchDownloadedZimKnowledge(
                        query = searchQuery,
                        maxSnippets = 3,
                        maxCharsPerSnippet = 480,
                        maxImages = 3
                    )
                    totalChunksScanned += zimHit.images.size
                    for (ref in zimHit.images) {
                        val imgKey = "${ref.zimFilePath}:${ref.url}"
                        collectedImages.putIfAbsent(imgKey, ref)
                    }
                    for ((title, snippet) in zimHit.snippets) {
                        resultsArray.put(
                            org.json.JSONObject()
                                .put("source_type", "zim_archive")
                                .put("article_title", title)
                                .put("excerpt", snippet.take(520))
                        )
                    }

                    return org.json.JSONObject()
                        .put("query", searchQuery)
                        .put("search_mode", modeLabel)
                        .put("match_count", resultsArray.length())
                        .put("results", resultsArray)
                        .toString()
                }

                // Pre-run semantic search so even models without function-calling support get grounded local context
                val initialKbContext = if (allowKbSearch) {
                    runSemanticKbSearch(cleanQuery, topK = 5)
                } else ""

                val systemPrompt = buildString {
                    append("You are a helpful, accurate assistant inside Campo Libre.")
                    if (allowKbSearch) {
                        append(" You have access to the user's local offline knowledge base via the `search_local_knowledge` tool (hybrid semantic + BM25 search over local documents, field guides, notes, and OpenZIM archives).")
                        append(" When local facts, guides, or citations help answer the question, cite sources using [1], [2], etc. matching the provided citation numbers. If the question needs deeper or multi-topic lookup, call `search_local_knowledge` with refined queries. Never fabricate citations.")
                    }
                    append(" Current local date/time: ${currentDateContext()}")
                    if (allowKbSearch && (collectedCitations.isNotEmpty() || collectedImages.isNotEmpty())) {
                        append("\n\nInitial local semantic search results for the user's question:\n")
                        append(initialKbContext)
                    }
                }.trim()

                val recentHistory = askHistory.value.take(6).reversed().flatMap { turn ->
                    listOf(
                        CloudChatMessage(role = "user", content = turn.query.take(1000)),
                        CloudChatMessage(role = "assistant", content = turn.responseSummary.take(1800))
                    )
                }
                val conversation = recentHistory + CloudChatMessage(role = "user", content = cleanQuery)

                val outcome = CloudAiClient.completeChat(
                    provider = provider,
                    apiKey = apiKey,
                    modelId = modelId,
                    systemPrompt = systemPrompt,
                    conversation = conversation,
                    customBaseUrl = providerState.customBaseUrl,
                    enableKnowledgeSearchTool = allowKbSearch,
                    onExecuteLocalSearch = if (allowKbSearch) { q, topK ->
                        runSemanticKbSearch(q, topK)
                    } else null
                ).getOrThrow()

                streamTextGradually(cleanQuery, outcome.text, modelLabel)

                val finalCitations = collectedCitations.values.toList()
                val finalImages = collectedImages.values.toList().take(6)
                val kbBadge = when {
                    !allowKbSearch -> ""
                    usedDenseVectors && outcome.toolCallsExecuted > 0 ->
                        " · Dense RAG (${outcome.toolCallsExecuted} search${if (outcome.toolCallsExecuted == 1) "" else "es"})"
                    usedDenseVectors -> " · Dense RAG"
                    outcome.toolCallsExecuted > 0 ->
                        " · Semantic KB (${outcome.toolCallsExecuted} search${if (outcome.toolCallsExecuted == 1) "" else "es"})"
                    finalCitations.isNotEmpty() || finalImages.isNotEmpty() -> " · Semantic KB"
                    else -> ""
                }
                val newSessionId = repository.recordAsk(
                    query = cleanQuery,
                    summary = outcome.text,
                    citations = finalCitations,
                    retrievalMs = outcome.elapsedMs,
                    chunksScanned = totalChunksScanned,
                    engineUsed = "$modelLabel$kbBadge",
                    sessionId = _activeSessionId.value,
                    localImages = finalImages
                )
                _activeSessionId.value = newSessionId
                _onlineAiState.value = OnlineAiUiState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val safeMsg = CloudAiClient.sanitizeError(
                    e.localizedMessage ?: "Cloud AI request failed.",
                    apiKey
                )
                Log.e("NomadViewModel", "Cloud AI request failed: $safeMsg")
                _onlineAiState.value = OnlineAiUiState.Error(
                    cleanQuery,
                    safeMsg
                )
            }
        }
    }

    fun clearAskHistory() {
        viewModelScope.launch {
            repository.clearAskHistory()
            _activeSessionId.value = 0L
            _messages.emit("All saved chat history cleared")
        }
    }

    fun openCitation(docId: Long) {
        _selectedDocId.value = docId
        selectTab(NomadTab.LIBRARY)
    }

    fun sendPassageToAsk(passage: String) {
        val cleaned = passage.replace(Regex("^#+\\s*", RegexOption.MULTILINE), "").trim().take(120)
        _askQueryDraft.value = cleaned
        selectTab(NomadTab.ASK)
    }

    fun askAboutContext(sourceTitle: String, rawPassage: String) {
        val cleanSnippet = rawPassage
            .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(260)
        val cleanTitle = sourceTitle.trim().take(60)
        _askQueryDraft.value = if (cleanSnippet.isBlank()) {
            "Summarize key points from \"$cleanTitle\""
        } else {
            "Explain from \"$cleanTitle\": $cleanSnippet"
        }
        selectTab(NomadTab.ASK)
    }

    fun speakText(title: String, rawText: String, sourceKey: String = "") {
        val activeDoc = if (_selectedTab.value == NomadTab.LIBRARY) {
            _selectedDocId.value?.let { id -> docs.value.firstOrNull { it.id == id } }
        } else null
        val langCode = if (activeDoc?.sourceKind == "FIELD_GUIDE") guideLanguageCode.value else null
        ttsController.toggleOrSpeak(title, rawText, langCode, sourceKey)
    }

    fun toggleTtsPause() {
        ttsController.togglePauseResume()
    }

    fun setTtsSpeed(speed: Float) {
        ttsController.setSpeed(speed)
    }

    fun stopTts() {
        ttsController.stop()
    }

    fun clearTtsError() {
        ttsController.clearError()
    }

    fun selectDocument(docId: Long?) {
        _selectedDocId.value = docId
    }

    fun toggleBookmark(doc: KnowledgeDocEntity) {
        viewModelScope.launch { repository.toggleBookmark(doc) }
    }

    fun updateReadProgress(docId: Long, progressPct: Int) {
        viewModelScope.launch { repository.updateReadProgress(docId, progressPct) }
    }

    fun saveHighlight(doc: KnowledgeDocEntity, heading: String, excerpt: String, note: String) {
        viewModelScope.launch {
            repository.saveHighlight(doc.id, doc.title, heading, excerpt, note)
            _messages.emit("Saved clipping from \"${doc.title}\"")
        }
    }

    fun deleteHighlight(highlight: ArticleHighlightEntity) {
        viewModelScope.launch {
            repository.deleteHighlight(highlight)
            _messages.emit("Clipping removed")
        }
    }

    fun openZimPackReader(pack: PackEntryEntity) {
        if (pack.kind.equals("KOLIBRI", ignoreCase = true) ||
            pack.expectedExtension.equals("sqlite3", ignoreCase = true)
        ) {
            openKolibriPackReader(pack)
            return
        }
        val path = pack.localFilePath
        if (path.isNullOrBlank() || !java.io.File(path).exists()) {
            viewModelScope.launch { _messages.emit("Archive file is missing from storage.") }
            return
        }
        viewModelScope.launch {
            governor.acquire(EngineSlot.LIBRARY_READER, "OpenZIM reader")
            _activeZimTarget.value = null
            _activeZimPack.value = pack
        }
    }

    fun openKolibriPackReader(pack: PackEntryEntity) {
        val path = pack.localFilePath
        if (path.isNullOrBlank() || !java.io.File(path).exists()) {
            viewModelScope.launch { _messages.emit("Kolibri database file is missing from storage.") }
            return
        }
        viewModelScope.launch {
            governor.acquire(EngineSlot.LIBRARY_READER, "Kolibri reader")
            _activeKolibriPack.value = pack
        }
    }

    fun closeKolibriPackReader() {
        _activeKolibriPack.value = null
    }

    fun openKolibriLocalDocument(file: java.io.File, title: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _busyLabel.value = "Opening \"$title\" in Library…"
            val res = repository.importBookFromLocalFile(file)
            _isBusy.value = false
            res.onSuccess { (importedTitle, _) ->
                val allDocs = repository.getDocsSnapshot()
                val match = allDocs.firstOrNull { it.title == importedTitle }
                    ?: allDocs.maxByOrNull { it.id }
                if (match != null) {
                    _selectedDocId.value = match.id
                }
                _activeKolibriPack.value = null
                selectTab(NomadTab.LIBRARY)
                _messages.emit("Opened \"$importedTitle\" from Kolibri")
            }.onFailure { err ->
                _messages.emit("Could not open document: ${err.localizedMessage ?: "import error"}")
            }
        }
    }

    fun openZimArticleFromRef(ref: LocalImageRef) {
        val pack = packs.value.firstOrNull { it.localFilePath == ref.zimFilePath }
            ?: PackEntryEntity(
                id = "temp_${ref.zimFilePath.hashCode()}",
                name = ref.packName,
                kind = "ZIM",
                sizeMb = 0,
                minRamMb = 0,
                license = "OpenZIM",
                recommendedTier = "4GB",
                summary = "",
                expectedExtension = "zim",
                localFilePath = ref.zimFilePath
            )
        viewModelScope.launch {
            governor.acquire(EngineSlot.LIBRARY_READER, "OpenZIM reader")
            _activeZimTarget.value = ref.entryIndex to (ref.namespace to ref.url)
            _activeZimPack.value = pack
        }
    }

    fun closeZimPackReader() {
        _activeZimTarget.value = null
        _activeZimPack.value = null
    }

    fun saveZimArticleToNotes(title: String, bodyText: String, sourcePackName: String) {
        viewModelScope.launch {
            val (_, chunks) = repository.saveWikipediaArticle(
                title = title,
                extract = bodyText,
                url = "zim://$sourcePackName/$title"
            )
            _messages.emit("Saved \"$title\" ($chunks searchable chunks) to Library")
        }
    }

    fun showZimHeaderInfo(info: ZimHeaderInfo) {
        _inspectedZim.value = info
    }

    fun inspectZimPack(pack: PackEntryEntity) {
        viewModelScope.launch {
            governor.acquire(EngineSlot.LIBRARY_READER, "ZIM header inspect")
            _inspectedZim.value = repository.inspectZimPack(pack)
        }
    }

    fun inspectZimUri(uri: Uri) {
        viewModelScope.launch {
            governor.acquire(EngineSlot.LIBRARY_READER, "ZIM header inspect")
            _inspectedZim.value = repository.inspectZimUri(uri)
        }
    }

    fun clearInspectedZim() {
        _inspectedZim.value = null
    }

    fun inspectGgufPack(pack: PackEntryEntity) {
        viewModelScope.launch {
            governor.acquire(EngineSlot.PACK_VERIFIER, "GGUF header inspect")
            _inspectedGguf.value = repository.inspectGgufPack(pack)
        }
    }

    fun clearInspectedGguf() {
        _inspectedGguf.value = null
    }

    fun loadGgufPack(pack: PackEntryEntity) {
        if (ModelRoleClassifier.isEmbeddingModel(pack)) {
            selectEmbeddingPack(pack)
            viewModelScope.launch {
                _messages.emit("${pack.name} is an embedding model — enabled for Semantic Search in Ask")
            }
            return
        }
        viewModelScope.launch {
            _localModelLoadError.value = null
            val path = pack.localFilePath
            if (path.isNullOrBlank() || !java.io.File(path).exists()) {
                val msg = "Model file missing from storage."
                _localModelLoadError.value = msg
                _messages.emit(msg)
                return@launch
            }
            _isBusy.value = true
            _busyLabel.value = "Loading ${pack.name} into offline RAM…"
            val header = repository.inspectGgufPack(pack)
            val preflightMsg = header.preflightError(pack.remoteSizeBytes)
            if (preflightMsg != null) {
                _isBusy.value = false
                _localModelLoadError.value = preflightMsg
                Log.w("NomadViewModel", "Skipping incompatible GGUF: $preflightMsg")
                _messages.emit(preflightMsg)
                return@launch
            }
            val hw = hardwareMonitor.snapshot()
            val fileMb = (header.fileSizeBytes / (1024L * 1024L)).toInt().coerceAtLeast(pack.sizeMb)
            val estRamMb = (fileMb * 1.35f).toInt() + 180
            val fits = estRamMb <= hw.tier.llmRamBudgetMb
            val maxModeOn = aiMaxMode.value
            val (ctxSize, threads) = _offlineLlmProfile.value.resolveConfig(hw, maxMode = maxModeOn)
            val app = getApplication<Application>()
            val maxResult = if (maxModeOn) {
                governor.unloadAll("Preparing Max Mode")
                MaxModeController.activate(app)
            } else null

            val loadRes = LocalLlamaEngine.loadModel(
                modelPath = path,
                contextSize = ctxSize,
                threads = threads
            )
            _isBusy.value = false
            loadRes.onSuccess {
                val actualCtx = LocalLlamaEngine.activeContextSize.takeIf { it > 0 } ?: ctxSize
                val actualThreads = LocalLlamaEngine.activeThreads.takeIf { it > 0 } ?: threads
                val loadedState = LoadedModelState(
                    packId = pack.id,
                    name = header.modelName ?: pack.name,
                    filePath = path,
                    fileSizeMb = fileMb,
                    estRamMb = estRamMb,
                    ggufVersion = header.version,
                    architecture = header.architecture,
                    quantization = header.fileTypeLabel,
                    tensorCount = header.tensorCount,
                    fitsBudget = fits,
                    loadedAtMs = System.currentTimeMillis(),
                    contextSize = actualCtx,
                    threads = actualThreads
                )
                governor.loadGgufModel(loadedState)
                _selectedLocalModelPackId.value = pack.id
                _askMode.value = AskEngineMode.LOCAL_GGUF
                _localModelLoadError.value = null
                prefs.setLastLocalModelPackId(pack.id)
                prefs.setLastAskMode(AskEngineMode.LOCAL_GGUF.name)
                _hardware.value = hardwareMonitor.snapshot()
                _hasDndAccess.value = MaxModeController.hasDndAccess(app)
                val maxTag = when {
                    maxResult == null -> ""
                    maxResult.notificationsPaused -> " · MAX (alerts paused)"
                    maxResult.needsDndPermission -> " · MAX (grant DND in Settings to pause alerts)"
                    else -> " · MAX"
                }
                _messages.emit("Loaded ${pack.name} · ${actualThreads}T / ${actualCtx} ctx$maxTag")
                val modelAssess = ModelCapabilityAdvisor.assess(
                    name = loadedState.name,
                    repoOrPath = pack.sourceKey ?: path,
                    fileSizeMb = loadedState.fileSizeMb,
                    tensorCount = loadedState.tensorCount,
                    contextSize = loadedState.contextSize
                )
                if (modelAssess.isLowModel) {
                    _lowModelLoadedAlert.value = loadedState
                }
            }.onFailure { err ->
                if (maxResult != null) MaxModeController.deactivate(app)
                val detail = LocalLlamaEngine.describeLoadFailure(
                    modelName = header.modelName ?: pack.name,
                    fileName = path.substringAfterLast('/'),
                    header = header,
                    availRamMb = hw.availRamMb,
                    totalRamMb = hw.totalRamMb
                )
                Log.w("NomadViewModel", "GGUF load failed for ${pack.name}: ${err.message}")
                _localModelLoadError.value = detail
                _messages.emit(detail)
            }
        }
    }

    fun unloadGgufModel() {
        viewModelScope.launch {
            LocalLlamaEngine.unload()
            MaxModeController.deactivate(getApplication())
            governor.unloadGgufModel()
            _localModelLoadError.value = null
            _hardware.value = hardwareMonitor.snapshot()
            _messages.emit("Offline AI model unloaded from RAM")
        }
    }

    fun loadHfModels(query: String) = loadHfModelsInternal(query, forceRefresh = false)

    private fun loadHfModelsInternal(query: String, forceRefresh: Boolean) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            _hfError.value = null
            _selectedHfRepoId.value = null
            _hfFiles.value = emptyList()

            val cached = if (!forceRefresh) StoreRepositoryCache.getHfModels(app, query) else null
            val cachedChatOnly = cached?.data?.filterNot { ModelRoleClassifier.isEmbeddingRepo(it) }.orEmpty()
            if (cached != null && cachedChatOnly.isNotEmpty()) {
                _hfModels.value = cachedChatOnly
                _hfLoading.value = false
                if (cached.isFresh) return@launch
            } else {
                _hfLoading.value = true
            }

            val res = HuggingFaceModelClient.searchGgufModels(query)
            _hfLoading.value = false
            res.onSuccess { list ->
                val chatModels = list.filterNot { ModelRoleClassifier.isEmbeddingRepo(it) }
                if (chatModels.isNotEmpty()) {
                    _hfModels.value = chatModels
                    StoreRepositoryCache.putHfModels(app, query, chatModels, saveAsDefault = query.equals("SmolLM2-360M", true))
                } else if (cached == null || cachedChatOnly.isEmpty()) {
                    _hfModels.value = emptyList()
                    _hfError.value = "No public chatbot GGUF repos found for \"$query\". Check Semantic Embedding Models below for vector embedders."
                }
            }.onFailure { err ->
                if (cached == null || cachedChatOnly.isEmpty()) {
                    _hfModels.value = emptyList()
                    _hfError.value = err.message ?: "Unable to reach huggingface.co"
                }
            }
        }
    }

    fun loadHfEmbeddingModels(query: String = "embeddinggemma", forceRefresh: Boolean = false) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            _hfEmbedError.value = null
            val cleanQuery = query.trim().ifBlank { "embedding" }
            val cacheKey = "embed:$cleanQuery"
            val cached = if (!forceRefresh) StoreRepositoryCache.getHfModels(app, cacheKey) else null
            val cachedEmbeds = cached?.data?.filter { ModelRoleClassifier.isEmbeddingRepo(it) }.orEmpty()
            if (cached != null && cachedEmbeds.isNotEmpty()) {
                _hfEmbedModels.value = mergeWithCuratedEmbeddings(cachedEmbeds, cleanQuery)
                _hfEmbedLoading.value = false
                if (cached.isFresh) return@launch
            } else {
                _hfEmbedLoading.value = true
            }

            val res = HuggingFaceModelClient.searchGgufModels(cleanQuery, limit = 16)
            _hfEmbedLoading.value = false
            res.onSuccess { list ->
                val embedOnly = list.filter { ModelRoleClassifier.isEmbeddingRepo(it) }
                val merged = mergeWithCuratedEmbeddings(embedOnly, cleanQuery)
                _hfEmbedModels.value = merged
                if (embedOnly.isNotEmpty()) {
                    StoreRepositoryCache.putHfModels(app, cacheKey, embedOnly, saveAsDefault = false)
                }
            }.onFailure { err ->
                val fallback = mergeWithCuratedEmbeddings(emptyList(), cleanQuery)
                _hfEmbedModels.value = fallback
                if (fallback.isEmpty() && cachedEmbeds.isEmpty()) {
                    _hfEmbedError.value = err.message ?: "Unable to reach huggingface.co"
                }
            }
        }
    }

    private fun mergeWithCuratedEmbeddings(
        live: List<HfGgufModel>,
        query: String
    ): List<HfGgufModel> {
        val curated = curatedEmbeddingCatalog().filter { item ->
            query.isBlank() ||
                query.equals("embedding", true) ||
                item.repoId.contains(query, ignoreCase = true) ||
                item.displayName.contains(query, ignoreCase = true)
        }
        val combined = LinkedHashMap<String, HfGgufModel>()
        for (m in live) combined[m.repoId] = m
        for (c in curated) combined.putIfAbsent(c.repoId, c)
        return if (combined.isNotEmpty()) combined.values.toList() else curatedEmbeddingCatalog()
    }

    private fun curatedEmbeddingCatalog(): List<HfGgufModel> = listOf(
        HfGgufModel(
            repoId = "unsloth/embeddinggemma-300m-GGUF",
            author = "unsloth",
            displayName = "embeddinggemma-300m-GGUF",
            downloads = 95000L,
            likes = 320,
            licenseTag = "GEMMA",
            isLicenseRestricted = true
        ),
        HfGgufModel(
            repoId = "second-state/All-MiniLM-L6-v2-Embedding-GGUF",
            author = "second-state",
            displayName = "All-MiniLM-L6-v2-Embedding-GGUF",
            downloads = 120000L,
            likes = 180,
            licenseTag = "APACHE-2.0",
            isLicenseRestricted = false
        ),
        HfGgufModel(
            repoId = "nomic-ai/nomic-embed-text-v1.5-GGUF",
            author = "nomic-ai",
            displayName = "nomic-embed-text-v1.5-GGUF",
            downloads = 310000L,
            likes = 410,
            licenseTag = "APACHE-2.0",
            isLicenseRestricted = false
        ),
        HfGgufModel(
            repoId = "CompendiumLabs/bge-small-en-v1.5-gguf",
            author = "CompendiumLabs",
            displayName = "bge-small-en-v1.5-gguf",
            downloads = 64000L,
            likes = 95,
            licenseTag = "MIT",
            isLicenseRestricted = false
        ),
        HfGgufModel(
            repoId = "Qwen/Qwen3-Embedding-0.6B-GGUF",
            author = "Qwen",
            displayName = "Qwen3-Embedding-0.6B-GGUF",
            downloads = 140000L,
            likes = 275,
            licenseTag = "APACHE-2.0",
            isLicenseRestricted = false
        )
    )

    fun toggleHfRepoFiles(repoId: String) {
        if (_selectedHfRepoId.value == repoId) {
            _selectedHfRepoId.value = null
            _hfFiles.value = emptyList()
            return
        }
        val app = getApplication<Application>()
        viewModelScope.launch {
            _selectedHfRepoId.value = repoId
            val cached = StoreRepositoryCache.getHfFiles(app, repoId)
            if (cached != null && cached.data.isNotEmpty()) {
                _hfFiles.value = cached.data
                _hfFilesLoading.value = false
                if (cached.isFresh) return@launch
            } else {
                _hfFilesLoading.value = true
                _hfFiles.value = emptyList()
            }
            val res = HuggingFaceModelClient.fetchGgufFiles(repoId)
            _hfFilesLoading.value = false
            res.onSuccess { list ->
                if (list.isNotEmpty()) {
                    _hfFiles.value = list
                    StoreRepositoryCache.putHfFiles(app, repoId, list)
                } else if (cached == null) {
                    _hfFiles.value = emptyList()
                    _messages.emit("No .gguf files found in $repoId")
                }
            }.onFailure { err ->
                if (cached == null) {
                    _messages.emit("Failed to list files: ${err.message}")
                }
            }
        }
    }

    fun dismissDownloadError() {
        _downloadError.value = null
    }

    fun dismissLastSavedPack() {
        _lastSavedPackName.value = null
    }

    fun clearPartialDownloads() {
        viewModelScope.launch {
            val count = PackDownloader.clearPartialFiles(getApplication())
            _downloadError.value = null
            _packBytesUsed.value = hardwareMonitor.packStorageUsedBytes()
            _messages.emit(
                if (count > 0) "Cleared $count incomplete download file${if (count == 1) "" else "s"}"
                else "No incomplete download files found"
            )
        }
    }

    fun exportPackToUri(pack: PackEntryEntity, destUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            _busyLabel.value = "Saving copy of ${pack.name}…"
            val res = repository.exportPackToUri(pack, destUri)
            _isBusy.value = false
            res.onSuccess { bytes ->
                val mb = "%.1f".format(bytes / (1024f * 1024f))
                _messages.emit("Exported ${pack.name} ($mb MB) to selected folder")
            }.onFailure { err ->
                _messages.emit("Export failed: ${err.message ?: "unable to write file"}")
            }
        }
    }

    fun downloadHfGguf(modelFile: HfGgufFile) {
        if (downloadJob?.isActive == true) {
            viewModelScope.launch { _messages.emit("Another download is already running — cancel it first") }
            return
        }
        val dlKey = "hf:${modelFile.repoId}/${modelFile.fileName}"
        downloadJob = viewModelScope.launch {
            _downloadError.value = null
            _lastSavedPackName.value = null
            _activeDownloadId.value = dlKey
            _activeDownloadProgress.value = 0f
            _activeDownloadLabel.value = "Connecting to huggingface.co…"
            governor.acquire(EngineSlot.PACK_VERIFIER, "GGUF download")
            val chosenVolumeId = selectedVolumeId.value
            val app = getApplication<Application>()
            val displayTitle = "Downloading ${modelFile.fileName.substringAfterLast('/')}"
            lastDownloadNotifMs = 0L
            NomadDownloadService.startOrUpdate(app, displayTitle, "Connecting to huggingface.co…", -1, force = true)
            val result = PackDownloader.downloadGguf(app, modelFile, chosenVolumeId) { p ->
                _activeDownloadProgress.value = p.fraction
                val doneMb = "%.1f".format(p.downloadedBytes / (1024f * 1024f))
                val totalMb = if (p.totalBytes > 0) "%.1f".format(p.totalBytes / (1024f * 1024f)) else "?"
                val prefix = if (p.statusNote.isNotBlank()) "${p.statusNote} · " else ""
                val label = "$prefix$doneMb / $totalMb MB"
                _activeDownloadLabel.value = label
                val now = System.nanoTime() / 1_000_000L
                val isTerminal = p.fraction >= 1f || p.statusNote.startsWith("Verifying") || p.statusNote.startsWith("Inspecting")
                if (isTerminal || now - lastDownloadNotifMs >= NomadDownloadService.MIN_NOTIFY_INTERVAL_MS) {
                    lastDownloadNotifMs = now
                    NomadDownloadService.startOrUpdate(
                        app,
                        displayTitle,
                        label,
                        (p.fraction * 100f).toInt().coerceIn(0, 100)
                    )
                }
            }
            NomadDownloadService.stop(app)
            _activeDownloadId.value = null
            _activeDownloadProgress.value = 0f
            _activeDownloadLabel.value = ""
            result.onSuccess { res ->
                runCatching {
                    repository.registerDownloadedGguf(
                        repoId = modelFile.repoId,
                        modelFile = modelFile,
                        file = res.file,
                        sha256 = res.sha256,
                        header = res.headerInfo
                    )
                }.onSuccess {
                    val safUri = customSafTreeUri.value
                    val safNote = if (!safUri.isNullOrBlank()) {
                        val copyRes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            StorageLocationManager.copyFileToTreeUri(getApplication(), res.file, safUri)
                        }
                        if (copyRes.isSuccess) " + copied to custom folder" else " (custom folder copy failed)"
                    } else ""
                    _packBytesUsed.value = hardwareMonitor.packStorageUsedBytes()
                    _storageVolumes.value = StorageLocationManager.listWritableVolumes(getApplication())
                    if (ModelRoleClassifier.resolvePackKind(modelFile.repoId, modelFile.fileName) == "EMBED") {
                        val embedId = "gguf_${(modelFile.repoId + "/" + modelFile.fileName).hashCode().toUInt()}"
                        if (selectedEmbeddingPackId.value.isNullOrBlank()) {
                            prefs.setSelectedEmbeddingPackId(embedId)
                        }
                    }
                    val headerTag = if (res.headerInfo.isValid) "GGUF v${res.headerInfo.version} verified" else "header warning"
                    _lastSavedPackName.value = "${modelFile.fileName.substringAfterLast('/')} ($headerTag$safNote)"
                    _messages.emit("Saved ${modelFile.fileName} · $headerTag$safNote")
                    NomadNotifications.postAlert(app, 1, "Model ready offline", "${modelFile.fileName.substringAfterLast('/')} saved and verified.")
                }.onFailure { dbErr ->
                    Log.e("NomadViewModel", "Failed to register downloaded GGUF in Vault", dbErr)
                    _downloadError.value = "File downloaded to ${res.file.name}, but Vault DB save failed: ${dbErr.message}"
                }
            }.onFailure { err ->
                if (err !is CancellationException) {
                    Log.e("NomadViewModel", "GGUF download failed", err)
                    _downloadError.value = "Model download failed: ${err.message ?: "unknown network/storage error"}"
                    _messages.emit("Model download failed: ${err.message}")
                    NomadNotifications.postAlert(app, 2, "Download paused", "Model download failed: ${err.message ?: "network error"}")
                }
            }
        }
    }

    fun loadKiwixCatalog(query: String, language: String = "eng") =
        loadKiwixCatalogInternal(query, language, forceRefresh = false)

    private fun loadKiwixCatalogInternal(query: String, language: String, forceRefresh: Boolean) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            _kiwixError.value = null
            val cached = if (!forceRefresh) StoreRepositoryCache.getKiwix(app, query, language) else null
            if (cached != null && cached.data.isNotEmpty()) {
                _kiwixCatalog.value = cached.data
                _kiwixLoading.value = false
                if (cached.isFresh) return@launch
            } else {
                _kiwixLoading.value = true
            }

            val fetchCount = if (query.isBlank()) 60 else 40
            val res = KiwixCatalogClient.fetchCatalog(query = query, language = language, count = fetchCount)
            _kiwixLoading.value = false
            res.onSuccess { list ->
                if (list.isNotEmpty()) {
                    _kiwixCatalog.value = list
                    StoreRepositoryCache.putKiwix(app, query, language, list, saveAsDefault = query.equals("wikipedia", true))
                } else if (cached == null) {
                    _kiwixCatalog.value = emptyList()
                    _kiwixError.value = if (query.isBlank()) {
                        "No OpenZIM archives returned by library.kiwix.org."
                    } else {
                        "No matching OpenZIM archives found for \"$query\"."
                    }
                }
            }.onFailure { err ->
                if (cached == null) {
                    _kiwixCatalog.value = emptyList()
                    _kiwixError.value = err.message ?: "Unable to reach library.kiwix.org"
                }
            }
        }
    }

    fun loadMoreKiwixCatalog(query: String, language: String = "") {
        if (_kiwixLoading.value) return
        viewModelScope.launch {
            val current = _kiwixCatalog.value
            val start = current.size
            val res = KiwixCatalogClient.fetchCatalog(query = query, language = language, count = 40, start = start)
            res.onSuccess { nextPage ->
                if (nextPage.isNotEmpty()) {
                    val existingIds = current.map { it.id }.toSet()
                    val merged = current + nextPage.filterNot { it.id in existingIds }
                    _kiwixCatalog.value = merged
                }
            }
        }
    }

    fun downloadKiwixEntry(entry: KiwixCatalogEntry) {
        if (downloadJob?.isActive == true) {
            viewModelScope.launch { _messages.emit("Another download is already running — cancel it first") }
            return
        }
        downloadJob = viewModelScope.launch {
            _downloadError.value = null
            _lastSavedPackName.value = null
            _activeDownloadId.value = entry.id
            _activeDownloadProgress.value = 0f
            _activeDownloadLabel.value = "Connecting to download.kiwix.org…"
            governor.acquire(EngineSlot.PACK_VERIFIER, "ZIM download")
            val chosenVolumeId = selectedVolumeId.value
            val app = getApplication<Application>()
            val displayTitle = "Downloading ${entry.title}"
            lastDownloadNotifMs = 0L
            NomadDownloadService.startOrUpdate(app, displayTitle, "Connecting to download.kiwix.org…", -1, force = true)
            val result = PackDownloader.downloadZim(app, entry, chosenVolumeId) { p ->
                _activeDownloadProgress.value = p.fraction
                val doneMb = "%.1f".format(p.downloadedBytes / (1024f * 1024f))
                val totalMb = if (p.totalBytes > 0) "%.1f".format(p.totalBytes / (1024f * 1024f)) else "?"
                val prefix = if (p.statusNote.isNotBlank()) "${p.statusNote} · " else ""
                val label = "$prefix$doneMb / $totalMb MB"
                _activeDownloadLabel.value = label
                val now = System.nanoTime() / 1_000_000L
                val isTerminal = p.fraction >= 1f || p.statusNote.startsWith("Verifying") || p.statusNote.startsWith("Inspecting")
                if (isTerminal || now - lastDownloadNotifMs >= NomadDownloadService.MIN_NOTIFY_INTERVAL_MS) {
                    lastDownloadNotifMs = now
                    NomadDownloadService.startOrUpdate(
                        app,
                        displayTitle,
                        label,
                        (p.fraction * 100f).toInt().coerceIn(0, 100)
                    )
                }
            }
            NomadDownloadService.stop(app)
            _activeDownloadId.value = null
            _activeDownloadProgress.value = 0f
            _activeDownloadLabel.value = ""
            result.onSuccess { res ->
                runCatching {
                    repository.registerDownloadedZim(
                        entryId = entry.id,
                        title = entry.title,
                        summary = entry.summary,
                        file = res.file,
                        sha256 = res.sha256,
                        headerValid = res.headerInfo.isValid,
                        sourceKey = entry.seriesKey,
                        remoteVersion = entry.updated,
                        remoteSizeBytes = entry.sizeBytes
                    )
                }.onSuccess {
                    val safUri = customSafTreeUri.value
                    val safNote = if (!safUri.isNullOrBlank()) {
                        val copyRes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            StorageLocationManager.copyFileToTreeUri(getApplication(), res.file, safUri)
                        }
                        if (copyRes.isSuccess) " + copied to custom folder" else " (custom folder copy failed)"
                    } else ""
                    _packBytesUsed.value = hardwareMonitor.packStorageUsedBytes()
                    _storageVolumes.value = StorageLocationManager.listWritableVolumes(getApplication())
                    val headerTag = if (res.headerInfo.isValid) "OpenZIM OK" else "Header warning"
                    _lastSavedPackName.value = "${entry.title} ($headerTag$safNote)"
                    _messages.emit("Saved ${entry.title} · SHA-256 verified$safNote")
                    NomadNotifications.postAlert(app, 3, "Offline pack ready", "${entry.title} downloaded and verified.")
                }.onFailure { dbErr ->
                    Log.e("NomadViewModel", "Failed to register downloaded ZIM in Vault", dbErr)
                    _downloadError.value = "File downloaded to ${res.file.name}, but Vault DB save failed: ${dbErr.message}"
                }
            }.onFailure { err ->
                if (err !is kotlinx.coroutines.CancellationException) {
                    Log.e("NomadViewModel", "ZIM download failed", err)
                    _downloadError.value = "Download failed: ${err.message ?: "unknown network/storage error"}"
                    _messages.emit("Download failed: ${err.message}")
                    NomadNotifications.postAlert(app, 4, "Download paused", "${entry.title}: ${err.message ?: "network error"}")
                }
            }
        }
    }

    fun loadKolibriCatalog(query: String = "", languageCode2: String = "") {
        viewModelScope.launch {
            _kolibriError.value = null
            if (_kolibriCatalog.value.isEmpty()) {
                _kolibriLoading.value = true
            }
            val res = KolibriCatalogClient.fetchChannels(query = query, languageCode2 = languageCode2)
            _kolibriLoading.value = false
            res.onSuccess { list ->
                _kolibriCatalog.value = list
                if (list.isEmpty()) {
                    _kolibriError.value = if (query.isBlank()) {
                        "No Kolibri channels found for the selected language."
                    } else {
                        "No Kolibri channels matched \"$query\"."
                    }
                }
            }.onFailure { err ->
                if (_kolibriCatalog.value.isEmpty()) {
                    _kolibriError.value = err.message ?: "Unable to reach studio.learningequality.org"
                }
            }
        }
    }

    fun downloadKolibriChannel(channel: KolibriChannel) {
        if (downloadJob?.isActive == true) {
            viewModelScope.launch { _messages.emit("Another download is already running — cancel it first") }
            return
        }
        val dlId = "kolibri_${channel.id}"
        downloadJob = viewModelScope.launch {
            _downloadError.value = null
            _lastSavedPackName.value = null
            _activeDownloadId.value = dlId
            _activeDownloadProgress.value = 0f
            _activeDownloadLabel.value = "Connecting to studio.learningequality.org…"
            governor.acquire(EngineSlot.PACK_VERIFIER, "Kolibri DB download")
            val chosenVolumeId = selectedVolumeId.value
            val app = getApplication<Application>()
            val displayTitle = "Downloading ${channel.name}"
            lastDownloadNotifMs = 0L
            NomadDownloadService.startOrUpdate(app, displayTitle, "Downloading channel index…", -1, force = true)
            val result = PackDownloader.downloadKolibriDatabase(app, channel, chosenVolumeId) { p ->
                _activeDownloadProgress.value = p.fraction
                val doneMb = "%.1f".format(p.downloadedBytes / (1024f * 1024f))
                val prefix = if (p.statusNote.isNotBlank()) "${p.statusNote} · " else ""
                val label = if (p.totalBytes > 0) {
                    val totalMb = "%.1f".format(p.totalBytes / (1024f * 1024f))
                    "$prefix$doneMb / $totalMb MB"
                } else {
                    "${prefix}${doneMb} MB index"
                }
                _activeDownloadLabel.value = label
                val now = System.nanoTime() / 1_000_000L
                val isTerminal = p.fraction >= 1f || p.statusNote.startsWith("Verifying")
                if (isTerminal || now - lastDownloadNotifMs >= NomadDownloadService.MIN_NOTIFY_INTERVAL_MS) {
                    lastDownloadNotifMs = now
                    val pct = if (p.totalBytes > 0) (p.fraction * 100f).toInt().coerceIn(0, 100) else -1
                    NomadDownloadService.startOrUpdate(app, displayTitle, label, pct)
                }
            }
            NomadDownloadService.stop(app)
            _activeDownloadId.value = null
            _activeDownloadProgress.value = 0f
            _activeDownloadLabel.value = ""
            result.onSuccess { res ->
                runCatching {
                    repository.registerDownloadedKolibri(
                        channelId = channel.id,
                        title = channel.name,
                        summary = channel.description,
                        file = res.file,
                        sha256 = res.sha256,
                        headerValid = res.headerValid,
                        version = channel.version,
                        totalResources = channel.totalResources
                    )
                }.onSuccess {
                    _packBytesUsed.value = hardwareMonitor.packStorageUsedBytes()
                    _storageVolumes.value = StorageLocationManager.listWritableVolumes(getApplication())
                    _lastSavedPackName.value = "${channel.name} (Kolibri index ready)"
                    _messages.emit("Saved Kolibri channel \"${channel.name}\" — tap Open to browse")
                    NomadNotifications.postAlert(app, 7, "Kolibri channel ready", "${channel.name} indexed and ready to browse.")
                }.onFailure { dbErr ->
                    Log.e("NomadViewModel", "Failed to register Kolibri DB in Vault", dbErr)
                    _downloadError.value = "Downloaded ${res.file.name}, but Vault save failed: ${dbErr.message}"
                }
            }.onFailure { err ->
                if (err !is CancellationException) {
                    Log.e("NomadViewModel", "Kolibri download failed", err)
                    _downloadError.value = "Kolibri download failed: ${err.message ?: "network/storage error"}"
                    _messages.emit("Kolibri download failed: ${err.message}")
                }
            }
        }
    }

    fun cancelActiveDownload() {
        downloadJob?.cancel()
        downloadJob = null
        NomadDownloadService.stop(getApplication())
        _activeDownloadId.value = null
        _activeDownloadProgress.value = 0f
        _activeDownloadLabel.value = ""
        viewModelScope.launch { _messages.emit("Download paused (partial file kept for resume)") }
    }

    fun setStoreLanguage(language: StoreLanguage) {
        userOverrodeStoreLang = true
        _storeLanguage.value = language
    }

    fun selectResearchSource(source: ResearchSource) {
        _selectedResearchSource.value = source
    }

    private fun refreshDetectedStoreLanguage(gpsLatLon: Pair<Double, Double>?) {
        if (gpsLatLon != null) {
            val prev = lastDetectedLatLon
            if (prev != null && GeoMath.haversineKm(prev.first, prev.second, gpsLatLon.first, gpsLatLon.second) < 25.0) {
                return
            }
            lastDetectedLatLon = gpsLatLon
        }
        viewModelScope.launch {
            val detected = StoreLanguageManager.detectRegionFromLocation(getApplication(), gpsLatLon)
            _detectedStoreRegion.value = detected
            if (!userOverrodeStoreLang) {
                _storeLanguage.value = detected.language
            }
        }
    }

    fun searchOpenResearch(
        query: String,
        source: ResearchSource = _selectedResearchSource.value,
        language: StoreLanguage = _storeLanguage.value
    ) = searchOpenResearchInternal(query, source, language, forceRefresh = false)

    private fun searchOpenResearchInternal(
        query: String,
        source: ResearchSource,
        language: StoreLanguage,
        forceRefresh: Boolean
    ) {
        val cleanQ = query.trim()
        if (cleanQ.length < 2) return
        _selectedResearchSource.value = source
        val app = getApplication<Application>()
        viewModelScope.launch {
            val cached = if (!forceRefresh) {
                StoreRepositoryCache.getResearch(app, cleanQ, source, language.code2, language.code3)
            } else null
            if (cached != null && cached.data.items.isNotEmpty()) {
                _researchResults.value = cached.data.items
                _researchWarnings.value = cached.data.sourceWarnings
                _researchLoading.value = false
                if (cached.isFresh) return@launch
            } else {
                _researchLoading.value = true
                _researchWarnings.value = emptyList()
            }

            val response = OpenResearchClient.search(
                query = cleanQ,
                source = source,
                lang2 = language.code2,
                lang3 = language.code3
            )
            _researchLoading.value = false
            if (response.items.isNotEmpty()) {
                _researchResults.value = response.items
                _researchWarnings.value = response.sourceWarnings
                StoreRepositoryCache.putResearch(
                    context = app,
                    query = cleanQ,
                    source = source,
                    lang2 = language.code2,
                    lang3 = language.code3,
                    response = response,
                    saveAsDefault = cleanQ.equals("first aid survival", true) && source == ResearchSource.ALL
                )
            } else if (cached == null) {
                _researchResults.value = emptyList()
                _researchWarnings.value = response.sourceWarnings
                if (response.sourceWarnings.isEmpty()) {
                    _messages.emit("No open-access results found for \"$cleanQ\"")
                }
            }
        }
    }

    fun refreshAllStoreRepositories() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val lang = _storeLanguage.value
            val updated = StoreRepositoryCache.syncDefaultRepositories(
                context = app,
                preferredLang2 = lang.code2.ifBlank { "en" },
                preferredLang3 = lang.code3.ifBlank { "eng" }
            )
            _lastRepoSyncMs.value = StoreRepositoryCache.getLastDailySyncMs(app)
            if (updated) {
                StoreRepositoryCache.loadDefaultKiwix(app)?.let { _kiwixCatalog.value = it.data }
                StoreRepositoryCache.loadDefaultHfModels(app)?.let { _hfModels.value = it.data }
                StoreRepositoryCache.loadDefaultResearch(app)?.let {
                    _researchResults.value = it.data.items
                    _researchWarnings.value = it.data.sourceWarnings
                }
                _messages.emit("Store repositories refreshed & cached offline")
            } else {
                _messages.emit("Showing offline cached repositories (offline or unchanged)")
            }
        }
    }

    fun resolveUnpaywallForPaper(item: ResearchPaperItem) {
        val doi = item.doi?.trim().orEmpty()
        if (doi.isBlank()) return
        viewModelScope.launch {
            _resolvingDoiId.value = item.id
            val res = OpenResearchClient.resolveUnpaywallPdf(doi)
            _resolvingDoiId.value = null
            res.onSuccess { pdfUrl ->
                _researchResults.value = _researchResults.value.map {
                    if (it.id == item.id) it.copy(pdfUrl = pdfUrl, license = "Unpaywall OA") else it
                }
                _messages.emit("Found legal open-access PDF via Unpaywall")
            }.onFailure { err ->
                _messages.emit(err.message ?: "No legal open-access copy found")
            }
        }
    }

    fun downloadResearchPdf(item: ResearchPaperItem) {
        val pdfUrl = item.pdfUrl?.trim().orEmpty()
        if (pdfUrl.isBlank()) return
        if (_researchDownloadId.value != null) {
            viewModelScope.launch { _messages.emit("Another PDF download is already running") }
            return
        }
        viewModelScope.launch {
            val app = getApplication<Application>()
            _researchDownloadId.value = item.id
            _researchDownloadProgress.value = 0f
            _researchDownloadLabel.value = "Connecting to ${item.source.label}…"
            lastDownloadNotifMs = 0L
            NomadDownloadService.startOrUpdate(app, "Saving ${item.title}", "Downloading PDF…", -1, force = true)
            val dl = OpenResearchClient.downloadPdfToFile(
                context = app,
                url = pdfUrl,
                title = item.title,
                doi = item.doi,
                landingUrl = item.landingUrl
            ) { frac, label ->
                _researchDownloadProgress.value = frac
                _researchDownloadLabel.value = label
                val now = System.nanoTime() / 1_000_000L
                if (now - lastDownloadNotifMs >= NomadDownloadService.MIN_NOTIFY_INTERVAL_MS || frac >= 1f) {
                    lastDownloadNotifMs = now
                    NomadDownloadService.startOrUpdate(
                        app,
                        "Saving ${item.title}",
                        label,
                        (frac * 100f).toInt().coerceIn(0, 100)
                    )
                }
            }
            NomadDownloadService.stop(app)
            _researchDownloadId.value = null
            _researchDownloadProgress.value = 0f
            _researchDownloadLabel.value = ""
            dl.onSuccess { tempFile ->
                val importRes = repository.importBookFromLocalFile(tempFile)
                runCatching { tempFile.delete() }
                importRes.onSuccess { (name, pages) ->
                    val detail = if (pages > 0) "$pages pages" else "saved"
                    _messages.emit("Added \"$name\" to Library ($detail)")
                    NomadNotifications.postAlert(app, 5, "Paper saved offline", "$name is ready in your Library.")
                }.onFailure { err ->
                    _messages.emit("PDF import failed: ${err.message}")
                }
            }.onFailure { err ->
                _messages.emit(err.message ?: "Could not download PDF")
            }
        }
    }

    fun searchLiveWikipedia(query: String, lang2: String = _storeLanguage.value.code2.ifBlank { "en" }) {
        if (query.trim().length < 2) return
        viewModelScope.launch {
            _wikiLoading.value = true
            val res = WikipediaOfflineClient.searchArticles(query, lang2 = lang2)
            _wikiLoading.value = false
            res.onSuccess {
                _wikiResults.value = it
                if (it.isEmpty()) _messages.emit("No Wikipedia (${lang2.uppercase()}) matches for \"$query\"")
            }.onFailure { err ->
                _messages.emit("Wikipedia search failed: ${err.message}")
            }
        }
    }

    fun saveWikipediaOffline(title: String, lang2: String = _storeLanguage.value.code2.ifBlank { "en" }) {
        viewModelScope.launch {
            _isBusy.value = true
            _busyLabel.value = "Saving Wikipedia article \"$title\" offline…"
            val res = WikipediaOfflineClient.fetchFullArticle(title, lang2 = lang2)
            _isBusy.value = false
            res.onSuccess { article ->
                val (docId, chunks) = repository.saveWikipediaArticle(
                    article.title,
                    article.extract,
                    article.url
                )
                _selectedDocId.value = docId
                _messages.emit("Saved \"${article.title}\" ($chunks passages) for offline reading & Ask")
            }.onFailure { err ->
                _messages.emit("Could not save article: ${err.message}")
            }
        }
    }

    fun deleteDocument(doc: KnowledgeDocEntity) {
        viewModelScope.launch {
            if (_selectedDocId.value == doc.id) _selectedDocId.value = null
            repository.deleteDoc(doc)
            _messages.emit("Removed \"${doc.title}\"")
        }
    }

    fun importDocument(uri: Uri) {
        importDocuments(listOf(uri))
    }

    fun importDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            _busyLabel.value = if (uris.size == 1) "Importing document…" else "Importing ${uris.size} files…"
            governor.acquire(EngineSlot.BM25_RETRIEVER, "Document ingest")
            var okCount = 0
            var failCount = 0
            var lastLabel = ""
            var lastDetail = ""
            for ((idx, uri) in uris.withIndex()) {
                if (uris.size > 1) {
                    _busyLabel.value = "Importing ${idx + 1}/${uris.size}…"
                }
                val result = repository.importDocumentFromUri(uri)
                result.onSuccess { (name, count) ->
                    okCount++
                    lastLabel = name
                    lastDetail = if (count > 0) "$count pages/chunks" else "saved"
                }.onFailure { err ->
                    failCount++
                    lastDetail = err.message ?: "unknown error"
                }
            }
            _isBusy.value = false
            when {
                uris.size == 1 && okCount == 1 -> _messages.emit("Added \"$lastLabel\" ($lastDetail)")
                uris.size == 1 && failCount == 1 -> _messages.emit("Import failed: $lastDetail")
                okCount > 0 && failCount == 0 -> _messages.emit("Imported $okCount offline files")
                okCount > 0 -> _messages.emit("Imported $okCount files ($failCount skipped)")
                else -> _messages.emit("Import failed: $lastDetail")
            }
        }
    }

    fun scanBooksFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isScanningBooks.value = true
            _isBusy.value = true
            _busyLabel.value = "Scanning folder for PDF & EPUB files…"
            val treeResults = repository.scanFolderForBooks(treeUri)
            val appResults = repository.scanAppStorageForBooks()
            val merged = (treeResults + appResults).distinctBy { it.displayName.lowercase() to it.sizeBytes }
            _isScanningBooks.value = false
            _isBusy.value = false
            if (merged.isEmpty()) {
                _messages.emit("No PDF or EPUB files found in that folder")
            } else {
                _scannedBooks.value = merged
                _showScanBooksSheet.value = true
            }
        }
    }

    fun scanAppStorageForBooks() {
        viewModelScope.launch {
            _isScanningBooks.value = true
            _isBusy.value = true
            _busyLabel.value = "Scanning app storage for PDF & EPUB files…"
            val appResults = repository.scanAppStorageForBooks()
            _isScanningBooks.value = false
            _isBusy.value = false
            if (appResults.isEmpty()) {
                _messages.emit("No PDF/EPUB in app storage — pick a folder to scan")
            } else {
                _scannedBooks.value = appResults
                _showScanBooksSheet.value = true
            }
        }
    }

    fun importScannedBooks(selected: List<ScannedBookCandidate>) {
        _showScanBooksSheet.value = false
        if (selected.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            governor.acquire(EngineSlot.BM25_RETRIEVER, "Book scan import")
            var imported = 0
            var failed = 0
            for ((idx, item) in selected.withIndex()) {
                _busyLabel.value = "Adding ${idx + 1}/${selected.size}: ${item.displayName}"
                val res = when {
                    item.uri != null -> repository.importDocumentFromUri(item.uri)
                    item.localFile != null -> repository.importBookFromLocalFile(item.localFile)
                    else -> Result.failure(IllegalStateException("Missing file reference"))
                }
                res.onSuccess { imported++ }.onFailure { failed++ }
            }
            _isBusy.value = false
            _scannedBooks.value = emptyList()
            _messages.emit(
                if (failed == 0) "Added $imported PDF/EPUB book${if (imported == 1) "" else "s"} to Library"
                else "Added $imported book${if (imported == 1) "" else "s"} ($failed failed)"
            )
        }
    }

    fun dismissScannedBooksSheet() {
        _showScanBooksSheet.value = false
    }

    fun importPack(pack: PackEntryEntity, uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            _busyLabel.value = "Verifying SHA-256 for ${pack.name}…"
            governor.acquire(EngineSlot.PACK_VERIFIER, "SAF pack import")
            val result = repository.importPackFromUri(pack, uri)
            _isBusy.value = false
            _packBytesUsed.value = hardwareMonitor.packStorageUsedBytes()
            result.onSuccess { outcome ->
                val status = if (outcome.headerValid) "✓ Valid" else "⚠ Header check"
                val mb = "%.1f".format(outcome.bytesCopied / (1024f * 1024f))
                _messages.emit("$status · Stored ${outcome.packName} ($mb MB)")
            }.onFailure { err ->
                _messages.emit("Pack import failed: ${err.message ?: "unknown error"}")
            }
        }
    }

    fun removePack(pack: PackEntryEntity) {
        viewModelScope.launch {
            repository.removeImportedPack(pack)
            _packBytesUsed.value = hardwareMonitor.packStorageUsedBytes()
            _messages.emit("Removed local copy of ${pack.name}")
        }
    }

    fun reverifyPack(pack: PackEntryEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            _busyLabel.value = "Re-computing SHA-256…"
            governor.acquire(EngineSlot.PACK_VERIFIER, "Integrity check")
            val res = repository.reverifyPack(pack)
            _isBusy.value = false
            res.onSuccess { ok ->
                _messages.emit(if (ok) "SHA-256 verified intact" else "Checksum mismatch detected!")
            }.onFailure { err ->
                _messages.emit("Verify failed: ${err.message}")
            }
        }
    }

    fun savePin(pin: FieldPinEntity) {
        viewModelScope.launch {
            repository.savePin(pin)
            _messages.emit("Saved waypoint \"${pin.name}\"")
        }
    }

    fun deletePin(pin: FieldPinEntity) {
        viewModelScope.launch {
            if (_selectedPinId.value == pin.id) _selectedPinId.value = null
            repository.deletePin(pin)
            _messages.emit("Deleted waypoint \"${pin.name}\"")
        }
    }

    fun selectPin(pinId: Long?) {
        _selectedPinId.value = pinId
    }

    fun selectTrack(trackId: Long?) {
        _selectedTrackId.value = trackId
    }

    fun deleteTrack(track: FieldTrackEntity) {
        viewModelScope.launch {
            if (_selectedTrackId.value == track.id) _selectedTrackId.value = null
            repository.deleteTrack(track)
            _messages.emit("Deleted track \"${track.name}\"")
        }
    }

    fun importMapData(pins: List<FieldPinEntity>, tracks: List<FieldTrackEntity>) {
        if (pins.isEmpty() && tracks.isEmpty()) {
            viewModelScope.launch { _messages.emit("No waypoints or tracks found in file") }
            return
        }
        viewModelScope.launch {
            val (pinCount, trackCount) = repository.importMapData(pins, tracks)
            _messages.emit("Imported $pinCount pin${if (pinCount == 1) "" else "s"} & $trackCount track${if (trackCount == 1) "" else "s"}")
        }
    }

    fun startLiveGpsUpdates(notifyIfMissing: Boolean = false): Boolean {
        if (!locationTracker.hasPermission()) return false
        val last = locationTracker.getLastKnownFix()
        if (last != null) {
            onIncomingGpsFix(last)
        } else if (notifyIfMissing) {
            viewModelScope.launch { _messages.emit("Waiting for GPS lock — move near open sky") }
        }
        val minTime = if (expeditionPowerModeEnabled.value) 10_000L else 2000L
        val minDist = if (expeditionPowerModeEnabled.value) 15f else 2f
        val started = locationTracker.startUpdates(minTimeMs = minTime, minDistanceM = minDist) { fix ->
            onIncomingGpsFix(fix)
        }
        _isLiveGpsActive.value = started
        return last != null || started
    }

    fun stopLiveGpsIfIdle() {
        if (!_trackRecording.value.isRecording && _navigationTarget.value == null) {
            locationTracker.stopUpdates()
            _isLiveGpsActive.value = false
        }
    }

    private fun onIncomingGpsFix(fix: GpsFix) {
        _gpsFix.value = fix
        _gpsLocation.value = fix.pair
        refreshDetectedStoreLanguage(fix.pair)

        val rec = _trackRecording.value
        if (rec.isRecording && !rec.isPaused) {
            val prev = rec.points.lastOrNull()
            val movedKm = if (prev != null) GeoMath.haversineKm(prev.lat, prev.lon, fix.latitude, fix.longitude) else 1.0
            val shouldCapture = prev == null || movedKm >= 0.0025 || (rec.points.size >= 2 && movedKm >= 0.0015 && run {
                val p2 = rec.points[rec.points.size - 2]
                val prevBrng = GeoMath.bearingDegrees(p2.lat, p2.lon, prev.lat, prev.lon)
                val newBrng = GeoMath.bearingDegrees(prev.lat, prev.lon, fix.latitude, fix.longitude)
                val turn = kotlin.math.abs(((newBrng - prevBrng + 540.0) % 360.0) - 180.0)
                turn >= 45.0
            })
            if (shouldCapture) {
                val updated = rec.points + TrackPoint(
                    lat = fix.latitude,
                    lon = fix.longitude,
                    eleM = fix.altitudeM,
                    hasEle = fix.hasAltitude,
                    timeMs = fix.timestampMs
                )
                _trackRecording.value = rec.copy(
                    points = updated,
                    distanceKm = GeoMath.computeTrackDistanceKm(updated),
                    elevationGainM = GeoMath.computeElevationGainM(updated)
                )
            }
        }

        val target = _navigationTarget.value
        if (target != null) {
            val key = "${target.name}_${target.latitude}_${target.longitude}"
            val distKm = GeoMath.haversineKm(fix.latitude, fix.longitude, target.latitude, target.longitude)
            if (distKm <= 0.025 && arrivedTargetKey != key) {
                arrivedTargetKey = key
                viewModelScope.launch { _messages.emit("Arrived near ${target.name}!") }
                NomadNotifications.postAlert(getApplication(), 10, "Arrived", "You have reached ${target.name}.")
            }
        }
        syncLocationService(force = false)
    }

    private fun syncLocationService(force: Boolean = true) {
        val app = getApplication<Application>()
        val rec = _trackRecording.value
        val target = _navigationTarget.value
        val live = _liveNavSnapshot.value
        val navActive = live.isActive || target != null
        if (!rec.isRecording && !navActive) {
            NomadLocationService.stop(app)
            lastLocationNotifMs = 0L
            return
        }
        val now = System.currentTimeMillis()
        if (!force && now - lastLocationNotifMs < 1500L) return
        lastLocationNotifMs = now

        val unit = measurementUnit.value
        val fix = _gpsFix.value
        val title: String
        val subtitle: String
        val isOffRoute = live.isActive && live.isOffRoute
        when {
            live.isActive -> {
                title = when {
                    live.isOffRoute -> if (live.isFollowTrack) "Off trail · ${live.crossTrackMeters.toInt()} m" else "Off route · ${live.crossTrackMeters.toInt()} m"
                    live.isFollowTrack -> "${(live.progressFraction * 100).toInt()}% · ${live.targetName}"
                    else -> "${GeoMath.formatDistance(live.nextTurnDistanceKm, unit)} · ${live.instruction.ifBlank { live.targetName }}"
                }
                subtitle = buildString {
                    if (live.isRerouting) {
                        append("Recalculating route…")
                    } else if (live.isFollowTrack) {
                        append("${GeoMath.formatDistance(live.remainingDistanceKm, unit)} left")
                        if (live.etaText.isNotBlank()) append(" · ${live.etaText}")
                    } else {
                        if (live.streetName.isNotBlank()) append("${live.streetName} · ")
                        append("${GeoMath.formatDistance(live.remainingDistanceKm, unit)} left")
                        if (live.etaText.isNotBlank()) append(" · ${live.etaText}")
                    }
                    if (rec.isRecording) {
                        append(if (rec.isPaused) " · Paused" else " · REC")
                    }
                }
            }
            target != null && rec.isRecording -> {
                title = "Navigating to ${target.name}"
                val navDist = fix?.let {
                    GeoMath.formatDistance(
                        GeoMath.haversineKm(it.latitude, it.longitude, target.latitude, target.longitude),
                        unit
                    )
                } ?: "Waiting for GPS"
                val recTag = if (rec.isPaused) "Paused" else "REC ${GeoMath.formatDistance(rec.distanceKm, unit)}"
                subtitle = "$navDist · $recTag · ${GeoMath.formatDuration(rec.elapsedSec)}"
            }
            target != null -> {
                title = "Navigating to ${target.name}"
                subtitle = if (fix != null) {
                    val distKm = GeoMath.haversineKm(fix.latitude, fix.longitude, target.latitude, target.longitude)
                    val brng = GeoMath.bearingDegrees(fix.latitude, fix.longitude, target.latitude, target.longitude)
                    "${GeoMath.formatDistance(distKm, unit)} · ${"%.0f".format(brng)}° ${GeoMath.cardinal(brng)}"
                } else {
                    "Acquiring GPS signal…"
                }
            }
            else -> {
                title = if (rec.isPaused) "Track recording paused" else "Recording GPS track"
                subtitle = "${GeoMath.formatDistance(rec.distanceKm, unit)} · ${GeoMath.formatDuration(rec.elapsedSec)} · ${rec.points.size} pts"
            }
        }
        NomadLocationService.startOrUpdate(
            context = app,
            title = title,
            subtitle = subtitle,
            showPause = rec.isRecording,
            isPaused = rec.isPaused,
            showStopNav = navActive,
            showVoice = navActive,
            voiceEnabled = mapVoiceGuidanceEnabled.value,
            isOffRoute = isOffRoute
        )
    }

    fun updateGpsFix(lat: Double, lon: Double) {
        onIncomingGpsFix(GpsFix(latitude = lat, longitude = lon))
        viewModelScope.launch { _messages.emit("GPS fix updated") }
    }

    fun startTrackRecording() {
        if (!locationTracker.hasPermission()) {
            viewModelScope.launch { _messages.emit("Grant location permission to record a GPS track") }
            return
        }
        startLiveGpsUpdates(notifyIfMissing = true)
        val now = System.currentTimeMillis()
        val initialPts = _gpsFix.value?.let { fix ->
            listOf(
                TrackPoint(
                    lat = fix.latitude,
                    lon = fix.longitude,
                    eleM = fix.altitudeM,
                    hasEle = fix.hasAltitude,
                    timeMs = fix.timestampMs
                )
            )
        } ?: emptyList()

        _trackRecording.value = TrackRecordingState(
            isRecording = true,
            isPaused = false,
            points = initialPts,
            distanceKm = 0.0,
            elevationGainM = 0,
            elapsedSec = 0L,
            startedAtMs = now
        )
        startTrackingTimer()
        syncLocationService(force = true)
        viewModelScope.launch { _messages.emit("GPS track recording started") }
    }

    fun togglePauseTrackRecording() {
        val cur = _trackRecording.value
        if (!cur.isRecording) return
        val nextPaused = !cur.isPaused
        _trackRecording.value = cur.copy(isPaused = nextPaused)
        if (nextPaused) {
            trackingTimerJob?.cancel()
            trackingTimerJob = null
        } else {
            startTrackingTimer()
        }
        syncLocationService(force = true)
    }

    fun discardTrackRecording() {
        trackingTimerJob?.cancel()
        trackingTimerJob = null
        _trackRecording.value = TrackRecordingState()
        stopLiveGpsIfIdle()
        syncLocationService(force = true)
        viewModelScope.launch { _messages.emit("Track recording discarded") }
    }

    fun saveActiveTrack(name: String) {
        val rec = _trackRecording.value
        trackingTimerJob?.cancel()
        trackingTimerJob = null
        _trackRecording.value = TrackRecordingState()
        stopLiveGpsIfIdle()
        syncLocationService(force = true)

        if (rec.points.size < 2) {
            viewModelScope.launch {
                _messages.emit("Need at least 2 GPS points to save a track — walk a few meters outdoors")
            }
            return
        }
        val cleanName = name.trim().ifBlank { "Field Track" }
        viewModelScope.launch {
            repository.saveTrack(
                FieldTrackEntity(
                    name = cleanName,
                    pointsJson = TrackPoint.serializeList(rec.points),
                    pointCount = rec.points.size,
                    distanceKm = rec.distanceKm,
                    elevationGainM = rec.elevationGainM,
                    durationSec = rec.elapsedSec,
                    startedAtMs = rec.startedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    finishedAtMs = System.currentTimeMillis()
                )
            )
            _messages.emit("Saved track \"$cleanName\" (${GeoMath.formatDistance(rec.distanceKm, measurementUnit.value)})")
        }
    }

    private fun startTrackingTimer() {
        trackingTimerJob?.cancel()
        trackingTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val cur = _trackRecording.value
                if (!cur.isRecording || cur.isPaused) break
                _trackRecording.value = cur.copy(elapsedSec = cur.elapsedSec + 1L)
                if (cur.elapsedSec % 5L == 0L) syncLocationService(force = false)
            }
        }
    }

    fun startNavigation(target: NavigationTarget) {
        arrivedTargetKey = null
        _navigationTarget.value = target
        ttsController.warmup()
        if (locationTracker.hasPermission()) {
            startLiveGpsUpdates(notifyIfMissing = false)
        }
        syncLocationService(force = true)
        viewModelScope.launch {
            _messages.emit("Navigating to ${target.name}")
        }
    }

    fun stopNavigation() {
        arrivedTargetKey = null
        _navigationTarget.value = null
        _liveNavSnapshot.value = LiveNavigationSnapshot(voiceEnabled = mapVoiceGuidanceEnabled.value)
        stopLiveGpsIfIdle()
        syncLocationService(force = true)
    }

    fun updateLiveNavSnapshot(snapshot: LiveNavigationSnapshot) {
        val prev = _liveNavSnapshot.value
        val next = snapshot.copy(voiceEnabled = mapVoiceGuidanceEnabled.value)
        _liveNavSnapshot.value = next
        val significantChange = prev.isActive != next.isActive ||
            prev.isOffRoute != next.isOffRoute ||
            prev.instruction != next.instruction ||
            prev.isFollowTrack != next.isFollowTrack ||
            prev.isRerouting != next.isRerouting ||
            prev.hasArrived != next.hasArrived
        syncLocationService(force = significantChange)
    }

    fun speakNavCue(text: String, urgent: Boolean = false) {
        if (!mapVoiceGuidanceEnabled.value) return
        ttsController.speakNavCue(text, urgent)
    }

    fun triggerWakeScreenForTurn() {
        if (!mapWakeOnTurnEnabled.value) return
        _wakeTurnNonce.value = _wakeTurnNonce.value + 1
    }

    fun toggleMapVoiceGuidance() {
        val next = !mapVoiceGuidanceEnabled.value
        viewModelScope.launch {
            prefs.setMapVoiceGuidanceEnabled(next)
            _liveNavSnapshot.value = _liveNavSnapshot.value.copy(voiceEnabled = next)
            if (next) {
                ttsController.warmup()
                ttsController.speakNavCue("Voice guidance on", urgent = true)
            } else {
                ttsController.stop()
            }
            syncLocationService(force = true)
            _messages.emit(if (next) "Navigation voice unmuted" else "Navigation voice muted")
        }
    }

    fun setMapAutoRerouteEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setMapAutoRerouteEnabled(enabled) }
    }

    fun setMapPipAutoEnterEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setMapPipAutoEnterEnabled(enabled) }
    }

    fun setMapWakeOnTurnEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setMapWakeOnTurnEnabled(enabled) }
    }

    fun setMapShowOfflineBordersEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setMapShowOfflineBordersEnabled(enabled) }
    }

    fun setMapWeatherAutoCacheEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setMapWeatherAutoCacheEnabled(enabled) }
    }

    fun saveCustomTileLayer(layer: CustomTileLayer, activateImmediately: Boolean = true) {
        val current = mapCustomTileLayers.value
        val updated = if (current.any { it.id == layer.id }) {
            current.map { if (it.id == layer.id) layer else it }
        } else {
            current + layer
        }
        viewModelScope.launch {
            prefs.setMapCustomTileLayersJson(MapStyleFactory.serializeCustomLayers(updated))
            if (activateImmediately) {
                prefs.setMapActiveCustomLayerId(layer.id)
            }
            _messages.emit("Saved custom layer \"${layer.name}\"")
        }
    }

    fun deleteCustomTileLayer(layerId: String) {
        val updated = mapCustomTileLayers.value.filterNot { it.id == layerId }
        viewModelScope.launch {
            prefs.setMapCustomTileLayersJson(MapStyleFactory.serializeCustomLayers(updated))
            if (mapActiveCustomLayerId.value == layerId) {
                prefs.setMapActiveCustomLayerId(updated.firstOrNull()?.id)
            }
            _messages.emit("Deleted custom map layer")
        }
    }

    fun selectCustomTileLayer(layerId: String?) {
        viewModelScope.launch {
            prefs.setMapActiveCustomLayerId(layerId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        ttsController.shutdown()
        NomadServiceBridge.onTogglePauseTrack = null
        NomadServiceBridge.onStopNavigation = null
        NomadServiceBridge.onToggleNavVoice = null
        NomadServiceBridge.onCancelDownload = null
        NomadServiceBridge.onStopServer = null
        NomadServiceBridge.onToggleServer = null
        SharedFieldServerHost.onPreferLightTheme = null
        SharedFieldServerHost.onFileUploadedCallback = null
        NomadLanClient.stopDiscovery()
        MaxModeController.deactivate(getApplication())
        NomadLocationService.stop(getApplication())
        NomadDownloadService.stop(getApplication())
        trackingTimerJob?.cancel()
        locationTracker.stopUpdates()
        locationTracker.stopGnssStatusUpdates()
    }

    fun toggleRoadmapTask(task: RoadmapTaskEntity) {
        viewModelScope.launch { repository.toggleRoadmapTask(task) }
    }

    fun runMicroBenchmarks() {
        viewModelScope.launch {
            _isBusy.value = true
            _busyLabel.value = "Running on-device micro-benchmarks…"
            governor.acquire(EngineSlot.BM25_RETRIEVER, "Benchmark suite")
            val hw = hardwareMonitor.snapshot()
            val results = NomadBenchmarks.runSuite(repository, hw.tier.shortBadge)
            repository.saveBenchmarks(results)
            _isBusy.value = false
            _hardware.value = hardwareMonitor.snapshot()
            _messages.emit("Benchmarks complete · ${results.size} real metrics saved")
        }
    }

    fun runLlmThreadBenchmark() {
        viewModelScope.launch {
            val model = governorState.value.loadedModel
            if (model == null) {
                _messages.emit("Load a local .gguf model first to benchmark threads.")
                return@launch
            }
            val hw = hardwareMonitor.snapshot()
            val candidates = buildList {
                add(2)
                if (hw.cpuCores >= 4) add(4)
                if (hw.cpuCores >= 6 && !hw.isLowRamDevice && hw.thermalSeverity < 2) add(6)
            }
            _isBusy.value = true
            val measured = mutableListOf<BenchmarkResultEntity>()
            var bestThreads = candidates.first()
            var bestTps = -1f

            for (threads in candidates) {
                _busyLabel.value = "Benchmarking ${model.name} with $threads threads…"
                val loaded = LocalLlamaEngine.loadModel(
                    modelPath = model.filePath,
                    contextSize = 1024,
                    threads = threads,
                    forceReload = true
                )
                if (loaded.isFailure) continue
                val reply = LocalLlamaEngine.benchmarkShort()
                reply.onSuccess { r ->
                    if (r.tokensPerSecond > bestTps) {
                        bestTps = r.tokensPerSecond
                        bestThreads = threads
                    }
                    measured.add(
                        BenchmarkResultEntity(
                            label = "Local AI · ${threads}T (${hw.cpuSimd.summary.substringBefore(' ')})",
                            metricValue = "%.1f tok/s".format(r.tokensPerSecond),
                            detail = "${r.elapsedMs} ms · ${model.name} · ctx 1024",
                            deviceTier = hw.tier.shortBadge
                        )
                    )
                }
            }

            // Restore the user's configured profile config
            val (restoreCtx, restoreThreads) = _offlineLlmProfile.value.resolveConfig(hardwareMonitor.snapshot())
            val restored = LocalLlamaEngine.loadModel(
                modelPath = model.filePath,
                contextSize = restoreCtx,
                threads = restoreThreads,
                forceReload = true
            )
            if (restored.isSuccess) {
                governor.loadGgufModel(
                    model.copy(
                        contextSize = LocalLlamaEngine.activeContextSize.takeIf { it > 0 } ?: restoreCtx,
                        threads = LocalLlamaEngine.activeThreads.takeIf { it > 0 } ?: restoreThreads
                    )
                )
            }
            if (measured.isNotEmpty()) {
                repository.saveBenchmarks(measured)
                _messages.emit("Fastest: ${bestThreads} threads (${"%.1f".format(bestTps)} tok/s)")
            } else {
                _messages.emit("Thread benchmark failed — verify model stays in RAM.")
            }
            _isBusy.value = false
            _hardware.value = hardwareMonitor.snapshot()
        }
    }

    // --- NOMAD Field Server (host & peer client) ---

    fun updateFieldServerSettings(
        serverName: String,
        port: Int,
        lockEnabled: Boolean,
        newPassword: String?,
        allowUploads: Boolean
    ) {
        viewModelScope.launch {
            val cleanName = serverName.trim().take(40).ifBlank { "Campo Libre Hub" }
            val cleanPort = port.coerceIn(1024, 65535)
            var salt = _serverConfig.value.passwordSaltHex
            var hash = _serverConfig.value.passwordHashHex
            if (!newPassword.isNullOrBlank()) {
                val (s, h) = ServerPasswordCrypto.createCredential(newPassword)
                salt = s
                hash = h
                prefs.setServerPasswordCredential(s, h)
            } else if (!lockEnabled) {
                salt = salt
            }
            prefs.setServerName(cleanName)
            prefs.setServerPort(cleanPort)
            prefs.setServerLockEnabled(lockEnabled)
            prefs.setServerAllowUploads(allowUploads)
            val updated = NomadServerConfig(
                serverName = cleanName,
                port = cleanPort,
                lockEnabled = lockEnabled,
                passwordSaltHex = salt,
                passwordHashHex = hash,
                allowUploads = allowUploads
            )
            _serverConfig.value = updated
            if (fieldServer.status.value.isRunning) {
                fieldServer.start(updated)
            }
            _messages.emit("Saved Campo Libre Server settings")
        }
    }

    fun clearFieldServerPassword() {
        viewModelScope.launch {
            prefs.setServerPasswordCredential("", "")
            prefs.setServerLockEnabled(false)
            val updated = _serverConfig.value.copy(
                lockEnabled = false,
                passwordSaltHex = "",
                passwordHashHex = ""
            )
            _serverConfig.value = updated
            if (fieldServer.status.value.isRunning) fieldServer.start(updated)
            _messages.emit("Server password cleared — server is now open on Wi-Fi")
        }
    }

    fun toggleFieldServer() {
        if (fieldServer.status.value.isRunning) {
            stopFieldServer()
        } else {
            startFieldServer()
        }
    }

    fun startFieldServer() {
        val cfg = _serverConfig.value
        if (cfg.lockEnabled && !cfg.hasPassword) {
            viewModelScope.launch { _messages.emit("Set a server password in Settings before starting in locked mode") }
            return
        }
        fieldServer.start(cfg).onSuccess { st ->
            SharedFieldServerHost.syncWidgetSnapshot(getApplication(), st)
            viewModelScope.launch { _messages.emit("Field Server live at ${st.url}") }
        }.onFailure { err ->
            SharedFieldServerHost.syncWidgetSnapshot(getApplication(), fieldServer.status.value)
            viewModelScope.launch { _messages.emit("Server start failed: ${err.message}") }
        }
    }

    fun stopFieldServer() {
        fieldServer.stop()
        SharedFieldServerHost.syncWidgetSnapshot(getApplication(), fieldServer.status.value)
        viewModelScope.launch { _messages.emit("Campo Libre Server stopped") }
    }

    fun startLanDiscovery() {
        NomadLanClient.startDiscovery(getApplication())
    }

    fun stopLanDiscovery() {
        NomadLanClient.stopDiscovery()
    }

    fun connectToPeerServer(rawUrl: String, password: String) {
        viewModelScope.launch {
            _isConnectingPeer.value = true
            _peerError.value = null
            val res = NomadLanClient.connect(rawUrl, password)
            _isConnectingPeer.value = false
            res.onSuccess { info ->
                _connectedPeer.value = info
                refreshRemoteLibrary()
                _messages.emit("Connected to ${info.serverName}")
            }.onFailure { err ->
                _peerError.value = err.message ?: "Unable to connect"
            }
        }
    }

    fun disconnectPeerServer() {
        _connectedPeer.value = null
        _remoteSharedDocs.value = emptyList()
        _remoteSharedPacks.value = emptyList()
        _activeRemoteDoc.value = null
        _activeRemoteZimPack.value = null
        _remoteZimInfo.value = null
        _remoteZimArticles.value = emptyList()
        _peerError.value = null
        viewModelScope.launch { _messages.emit("Disconnected from Field Server") }
    }

    fun refreshRemoteLibrary() {
        val peer = _connectedPeer.value ?: return
        viewModelScope.launch {
            val res = NomadLanClient.fetchLibrary(peer)
            res.onSuccess { (docs, packs) ->
                _remoteSharedDocs.value = docs
                _remoteSharedPacks.value = packs
            }.onFailure { err ->
                _peerError.value = err.message
                _messages.emit("Sync failed: ${err.message}")
            }
        }
    }

    fun openRemoteZimPack(pack: RemoteSharedPack) {
        val peer = _connectedPeer.value ?: return
        _activeRemoteZimPack.value = pack
        _remoteZimInfo.value = null
        _remoteZimArticles.value = emptyList()
        _remoteZimLoading.value = true
        viewModelScope.launch {
            val infoRes = NomadLanClient.fetchRemoteZimInfo(peer, pack.id)
            val articlesRes = NomadLanClient.searchRemoteZimArticles(peer, pack.id, query = "", limit = 60)
            _remoteZimLoading.value = false
            infoRes.onSuccess { _remoteZimInfo.value = it }
                .onFailure { _messages.emit("Could not inspect shared archive: ${it.message}") }
            articlesRes.onSuccess { _remoteZimArticles.value = it }
        }
    }

    fun searchRemoteZim(query: String) {
        val peer = _connectedPeer.value ?: return
        val pack = _activeRemoteZimPack.value ?: return
        viewModelScope.launch {
            _remoteZimLoading.value = true
            val res = NomadLanClient.searchRemoteZimArticles(peer, pack.id, query = query, limit = 60)
            _remoteZimLoading.value = false
            res.onSuccess { _remoteZimArticles.value = it }
        }
    }

    fun dismissRemoteZimPack() {
        _activeRemoteZimPack.value = null
        _remoteZimInfo.value = null
        _remoteZimArticles.value = emptyList()
        _remoteZimLoading.value = false
    }

    fun downloadRemoteZimPack(pack: RemoteSharedPack) {
        val peer = _connectedPeer.value ?: return
        if (_savingRemoteZimId.value != null) {
            viewModelScope.launch { _messages.emit("Already saving a shared archive…") }
            return
        }
        viewModelScope.launch {
            val app = getApplication<Application>()
            _savingRemoteZimId.value = pack.id
            _remoteZimDownloadPct.value = 0
            val dl = NomadLanClient.downloadRemoteZimPack(
                context = app,
                server = peer,
                pack = pack,
                preferredVolumeId = selectedVolumeId.value
            ) { pct ->
                _remoteZimDownloadPct.value = pct
            }
            dl.onSuccess { file ->
                val sha = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    java.security.MessageDigest.getInstance("SHA-256").let { md ->
                        file.inputStream().use { inp ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val r = inp.read(buf)
                                if (r <= 0) break
                                md.update(buf, 0, r)
                            }
                        }
                        md.digest().joinToString("") { "%02x".format(it) }
                    }
                }
                val inspected = ZimInspector.inspectFile(file)
                repository.registerDownloadedZim(
                    entryId = "lan_${pack.hostName}_${pack.id}",
                    title = pack.title,
                    summary = pack.summary.ifBlank { "Shared via ${pack.hostName}" },
                    file = file,
                    sha256 = sha,
                    headerValid = inspected.isValid,
                    sourceKey = "lan:${pack.hostName}:${pack.id}",
                    remoteSizeBytes = file.length()
                )
                _packBytesUsed.value = hardwareMonitor.packStorageUsedBytes()
                _messages.emit("Saved \"${pack.title}\" for offline use in Library & ZIM Reader")
            }.onFailure { err ->
                _messages.emit("Save ZIM failed: ${err.message ?: "download error"}")
            }
            _savingRemoteZimId.value = null
            _remoteZimDownloadPct.value = 0
        }
    }

    fun dropCoordinatePin(name: String, lat: Double, lon: Double, notes: String) {
        viewModelScope.launch {
            repository.savePin(
                FieldPinEntity(
                    name = name.ifBlank { "Toolkit Pin" },
                    category = "WAYPOINT",
                    latitude = lat,
                    longitude = lon,
                    elevationM = _gpsFix.value?.takeIf { it.hasAltitude }?.altitudeM?.toInt() ?: 0,
                    notes = notes
                )
            )
            _messages.emit("Saved waypoint \"$name\" to Map")
        }
    }

    fun exportFullBackup(destUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            _busyLabel.value = "Creating offline vault backup…"
            val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val json = repository.exportFullBackupJson(prefs)
                    getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?.bufferedWriter(Charsets.UTF_8)
                        ?.use { it.write(json) }
                        ?: error("Unable to open backup destination")
                    json.length
                }
            }
            _isBusy.value = false
            res.onSuccess { bytes ->
                val kb = (bytes / 1024).coerceAtLeast(1)
                _messages.emit("Exported full Campo Libre backup ($kb KB)")
            }.onFailure { err ->
                _messages.emit("Backup export failed: ${err.message ?: "unknown error"}")
            }
        }
    }

    fun readAndInspectBackup(uri: Uri, onResult: (Result<BackupSummary>, String?) -> Unit) {
        viewModelScope.launch {
            val pair = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val raw = runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Could not read selected file")
                }.getOrElse { err ->
                    return@withContext Result.failure<BackupSummary>(err) to null
                }
                NomadBackupManager.inspectBackupJson(raw) to raw
            }
            onResult(pair.first, pair.second)
        }
    }

    fun confirmRestoreBackup(rawJson: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _busyLabel.value = "Merging backup into offline vault…"
            val res = repository.restoreFullBackupJson(rawJson, prefs)
            _isBusy.value = false
            res.onSuccess { msg -> _messages.emit(msg) }
                .onFailure { err -> _messages.emit("Restore failed: ${err.message ?: "invalid file"}") }
        }
    }

    fun exportChatSessionMarkdown(sessionId: Long, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val md = repository.exportChatSessionMarkdown(sessionId)
            if (md.isNullOrBlank()) {
                _messages.emit("Conversation has no saved turns to export.")
            } else {
                onReady(md)
            }
        }
    }

    fun openRemoteSharedDoc(doc: RemoteSharedDoc) {
        val peer = _connectedPeer.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _busyLabel.value = "Loading shared document…"
            val res = NomadLanClient.fetchDocDetail(peer, doc.id)
            _isBusy.value = false
            res.onSuccess { _activeRemoteDoc.value = it }
                .onFailure { _messages.emit("Could not open shared doc: ${it.message}") }
        }
    }

    fun dismissRemoteDoc() {
        _activeRemoteDoc.value = null
    }

    fun saveRemoteDocToLibrary(doc: RemoteSharedDoc) {
        val peer = _connectedPeer.value ?: return
        viewModelScope.launch {
            _savingRemoteDoc.value = true
            val dl = NomadLanClient.downloadDocToCache(getApplication(), peer, doc)
            _savingRemoteDoc.value = false
            dl.onSuccess { tempFile ->
                val res = repository.importSharedLocalFile(tempFile, tempFile.name, peer.serverName)
                runCatching { tempFile.delete() }
                res.onSuccess { (name, _) ->
                    _messages.emit("Saved \"$name\" to Library")
                }.onFailure { err ->
                    _messages.emit("Save failed: ${err.message}")
                }
            }.onFailure { err ->
                _messages.emit("Download failed: ${err.message}")
            }
        }
    }

    fun saveActiveRemoteDocToLibrary() {
        val detail = _activeRemoteDoc.value ?: return
        val doc = _remoteSharedDocs.value.firstOrNull { it.id == detail.id }
            ?: RemoteSharedDoc(
                id = detail.id,
                title = detail.title,
                category = detail.category,
                sourceKind = detail.sourceKind,
                license = detail.license,
                byteSize = detail.byteSize,
                isFile = detail.isPdf,
                downloadUrl = detail.downloadUrl,
                hostName = _connectedPeer.value?.serverName ?: "Wi-Fi Peer"
            )
        saveRemoteDocToLibrary(doc)
    }

    fun pushLocalUriToPeerServer(uri: Uri) {
        val peer = _connectedPeer.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            _busyLabel.value = "Sending file to ${peer.serverName}…"
            val app = getApplication<Application>()
            val copyRes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val name = app.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                        ?: "shared_file.pdf"
                    val dir = java.io.File(app.cacheDir, "lan_outgoing").apply { mkdirs() }
                    val f = java.io.File(dir, name.replace(Regex("[^a-zA-Z0-9._-]+"), "_").take(64))
                    app.contentResolver.openInputStream(uri)?.use { inp ->
                        java.io.FileOutputStream(f).use { out -> inp.copyTo(out) }
                    } ?: error("Cannot read selected file")
                    f to name
                }
            }
            val result = copyRes.fold(
                onSuccess = { (file, name) ->
                    val up = NomadLanClient.uploadFileToServer(peer, file, name)
                    runCatching { file.delete() }
                    up
                },
                onFailure = { Result.failure(it) }
            )
            _isBusy.value = false
            result.onSuccess { title ->
                _messages.emit("Sent \"$title\" to ${peer.serverName}")
                refreshRemoteLibrary()
            }.onFailure { err ->
                _messages.emit("Send failed: ${err.message}")
            }
        }
    }

    fun notifyMessage(text: String) {
        viewModelScope.launch { _messages.emit(text) }
    }

    fun saveIceProfile(profile: IceMedicalProfile) {
        viewModelScope.launch {
            prefs.setIceProfileJson(profile.toJson())
            _messages.emit("Saved ICE medical profile offline")
        }
    }

    fun startSafetyTimer(minutes: Int, label: String, contact: String) {
        val clamped = minutes.coerceIn(1, 24 * 60)
        val targetMs = System.currentTimeMillis() + clamped * 60_000L
        safetyTimerFiredTargetMs = 0L
        viewModelScope.launch {
            prefs.setSafetyTimer(targetMs, label.ifBlank { "Field check-in" }, contact)
            _messages.emit("Safety timer armed for ${clamped}m")
        }
    }

    fun clearSafetyTimer() {
        safetyTimerFiredTargetMs = 0L
        viewModelScope.launch {
            prefs.clearSafetyTimer()
            _messages.emit("Safety timer cleared")
        }
    }

    fun setNightVisionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setNightVisionEnabled(enabled)
        }
    }

    fun setExpeditionPowerModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setExpeditionPowerModeEnabled(enabled)
            if (_isLiveGpsActive.value) {
                startLiveGpsUpdates(notifyIfMissing = false)
            }
            _messages.emit(
                if (enabled) "Expedition Power Mode ON (throttled GPS & paused heavy animations)"
                else "Expedition Power Mode OFF"
            )
        }
    }

    fun refreshCurrencyRates() {
        if (_isRefreshingFx.value) return
        viewModelScope.launch {
            _isRefreshingFx.value = true
            val json = TravelCurrencyCatalog.fetchLiveUsdRatesJson()
            _isRefreshingFx.value = false
            if (json != null) {
                prefs.setCachedFx(json, System.currentTimeMillis())
                _messages.emit("Updated & cached 36 currency rates offline")
            } else {
                _messages.emit("Offline or unreachable — using last saved/baseline rates")
            }
        }
    }

    fun setWorldClockZones(zones: List<String>) {
        val arr = JSONArray()
        zones.distinct().forEach { arr.put(it) }
        viewModelScope.launch {
            prefs.setWorldClockZonesJson(arr.toString())
        }
    }

    fun startGnssDiagnostics(): Boolean {
        if (!locationTracker.hasPermission()) return false
        startLiveGpsUpdates(notifyIfMissing = false)
        return locationTracker.startGnssStatusUpdates { snap ->
            _gnssSnapshot.value = snap
        }
    }

    fun stopGnssDiagnostics() {
        locationTracker.stopGnssStatusUpdates()
        stopLiveGpsIfIdle()
    }

    fun logSitrep(
        title: String,
        category: String,
        severity: String,
        peopleAffected: Int,
        lat: Double,
        lon: Double,
        notes: String,
        alsoDropPin: Boolean
    ) {
        val cleanTitle = title.trim().ifBlank { "$category Report" }
        val mgrs = FieldToolkitMath.toMgrs(lat, lon)
        val ele = _gpsFix.value?.takeIf { it.hasAltitude }?.altitudeM?.toInt() ?: 0
        viewModelScope.launch {
            if (alsoDropPin) {
                repository.savePin(
                    FieldPinEntity(
                        name = cleanTitle,
                        category = if (category == "HAZARD" || category == "MEDICAL") "HAZARD" else "WAYPOINT",
                        latitude = lat,
                        longitude = lon,
                        elevationM = ele,
                        notes = "SITREP [$severity · $category] People: $peopleAffected\n$notes".trim()
                    )
                )
            }
            repository.saveSitrep(
                FieldSitrepEntity(
                    title = cleanTitle,
                    category = category,
                    severity = severity,
                    peopleAffected = peopleAffected.coerceAtLeast(0),
                    status = "OPEN",
                    latitude = lat,
                    longitude = lon,
                    mgrs = mgrs,
                    elevationM = ele,
                    notes = notes.trim()
                )
            )
            _messages.emit("SITREP logged${if (alsoDropPin) " & pinned to Map" else ""}")
        }
    }

    fun updateSitrepStatus(id: Long, status: String) {
        viewModelScope.launch {
            repository.updateSitrepStatus(id, status)
        }
    }

    fun deleteSitrep(sitrep: FieldSitrepEntity) {
        viewModelScope.launch {
            repository.deleteSitrep(sitrep)
            _messages.emit("Removed SITREP \"${sitrep.title}\"")
        }
    }

    fun toggleChecklistItem(item: ChecklistItemEntity) {
        viewModelScope.launch {
            repository.toggleChecklistItem(item)
        }
    }

    fun addChecklistItem(groupId: Long, label: String, isCritical: Boolean) {
        viewModelScope.launch {
            repository.addChecklistItem(groupId, label, isCritical)
        }
    }

    fun addChecklistGroup(title: String, category: String) {
        viewModelScope.launch {
            repository.addChecklistGroup(title, category)
            _messages.emit("Created checklist \"$title\"")
        }
    }

    fun deleteChecklistItem(itemId: Long) {
        viewModelScope.launch {
            repository.deleteChecklistItem(itemId)
        }
    }

    fun deleteChecklistGroup(groupId: Long) {
        viewModelScope.launch {
            repository.deleteChecklistGroup(groupId)
            _messages.emit("Deleted custom checklist")
        }
    }

    fun resetChecklistGroup(groupId: Long) {
        viewModelScope.launch {
            repository.resetChecklistGroup(groupId)
            _messages.emit("Checklist reset for next deployment")
        }
    }
}
