package com.example

import android.Manifest
import android.app.KeyguardManager
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.OkHttpClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.auto.NomadAutoStateHolder
import com.example.core.AppLanguage
import com.example.core.AppStrings
import com.example.core.AppStringsCatalog
import com.example.core.AskEngineMode
import com.example.core.GoogleMapsLinkParser
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.core.ModelCapabilityAdvisor
import com.example.core.ModelRoleClassifier
import com.example.core.NavigationTarget
import com.example.core.NomadNotifications
import com.example.core.NomadTab
import com.example.core.NomadViewModel
import com.example.core.ParsedMapLink
import com.example.core.configureAppCheck
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.launch
import com.example.ui.components.DynamicNomadTopBar
import com.example.ui.components.FieldServerConnectSheet
import com.example.ui.components.FieldToolId
import com.example.ui.components.FieldToolkitDeps
import com.example.ui.components.FieldToolkitDialog
import com.example.ui.components.FieldToolkitPanel
import com.example.ui.components.GgufInspectorDialog
import com.example.ui.components.GovernorBottomSheet
import com.example.ui.components.HeaderMenuAction
import com.example.ui.components.RemoteDocReaderDialog
import com.example.ui.components.RemoteZimBrowserDialog
import com.example.ui.components.ZimInspectorDialog
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AskModelPickerPill
import com.example.ui.screens.AskScreen
import com.example.ui.screens.GamesDialog
import com.example.ui.screens.KolibriReaderScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.PacksScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WidgetsHubScreen
import com.example.ui.screens.ZimReaderScreen
import com.example.core.WeatherCacheStore
import com.example.widgets.CampoLibreWidgetUpdater
import com.example.widgets.WidgetSnapshot
import com.example.widgets.WidgetSnapshotStore
import com.example.widgets.WidgetType
import com.example.ui.theme.LocalMeasurementUnit
import com.example.ui.theme.LocalWeatherUnit
import com.example.ui.theme.NOMADTheme

private data class NavDestination(
    val tab: NomadTab,
    val labelSelector: (AppStrings) -> String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(NomadTab.ASK, { it.navAsk }, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ask"),
    NavDestination(NomadTab.LIBRARY, { it.navLibrary }, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook, "nav_library"),
    NavDestination(NomadTab.MAP, { it.navMap }, Icons.Rounded.Map, Icons.Outlined.Map, "nav_map"),
    NavDestination(NomadTab.TOOLKIT, { it.navToolkit }, Icons.Rounded.Construction, Icons.Outlined.Construction, "nav_toolkit"),
    NavDestination(NomadTab.PACKS, { it.navStore }, Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_packs")
)

class MainActivity : ComponentActivity() {

    private val viewModel: NomadViewModel by viewModels()
    private val isInPipModeState = mutableStateOf(false)
    private val pendingMapLinkState = mutableStateOf<ParsedMapLink?>(null)
    private val pendingMapSearchState = mutableStateOf<String?>(null)
    private val pendingWidgetLaunchState = mutableStateOf<WidgetLaunchRequest?>(null)
    private var pipReceiverRegistered = false

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_TOGGLE_VOICE -> viewModel.toggleMapVoiceGuidance()
                ACTION_PIP_END_NAV -> {
                    viewModel.stopNavigation()
                    if (isInPictureInPictureMode) {
                        moveTaskToBack(true)
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check with launch intent before rendering UI, ViewModels, or Firebase ops.
        configureAppCheck(this, intent)
        Coil.setImageLoader {
            val httpClient = OkHttpClient.Builder()
                .followRedirects(true)
                .followSslRedirects(true)
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("User-Agent", "CampoLibreAndroid/1.0 (https://campolibre.app; contact@campolibre.app) OkHttp/4")
                        .header("Accept", "image/webp,image/avif,image/apng,image/*,*/*;q=0.8")
                        .build()
                    chain.proceed(request)
                }
                .build()
            ImageLoader.Builder(this)
                .okHttpClient(httpClient)
                .crossfade(true)
                .respectCacheHeaders(false)
                .memoryCache {
                    MemoryCache.Builder(this)
                        .maxSizePercent(0.20)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(cacheDir.resolve("image_cache"))
                        .maxSizeBytes(64L * 1024L * 1024L)
                        .build()
                }
                .build()
        }
        NomadNotifications.ensureChannels(this)
        enableEdgeToEdge()
        registerPipActionReceiver()
        handleIncomingMapIntent(intent)
        handleIncomingWidgetIntent(intent)
        setContent {
            val darkThemePref by viewModel.darkTheme.collectAsStateWithLifecycle()
            val nightVisionActive by viewModel.nightVisionEnabled.collectAsStateWithLifecycle()
            val effectiveDarkTheme = darkThemePref || nightVisionActive
            val liveNav by viewModel.liveNavSnapshot.collectAsStateWithLifecycle()
            val navTarget by viewModel.navigationTarget.collectAsStateWithLifecycle()
            val pipAutoEnter by viewModel.mapPipAutoEnterEnabled.collectAsStateWithLifecycle()
            val voiceEnabled by viewModel.mapVoiceGuidanceEnabled.collectAsStateWithLifecycle()
            val wakeTurnNonce by viewModel.wakeTurnNonce.collectAsStateWithLifecycle()
            val isNavActive = liveNav.isActive || navTarget != null

            LaunchedEffect(isNavActive) {
                applyLockscreenNavigationFlags(isNavActive)
            }
            LaunchedEffect(isNavActive, pipAutoEnter, voiceEnabled) {
                updatePipParams(isNavActive && pipAutoEnter, voiceEnabled)
            }
            LaunchedEffect(wakeTurnNonce) {
                if (wakeTurnNonce > 0 && isNavActive) {
                    pulseWakeScreenForTurn()
                }
            }

            NOMADTheme(darkTheme = effectiveDarkTheme) {
                NomadApp(
                    viewModel = viewModel,
                    darkTheme = effectiveDarkTheme,
                    isInPipMode = isInPipModeState.value,
                    pendingMapLink = pendingMapLinkState.value,
                    onConsumePendingMapLink = { pendingMapLinkState.value = null },
                    pendingMapSearch = pendingMapSearchState.value,
                    onConsumePendingMapSearch = { pendingMapSearchState.value = null },
                    pendingWidgetLaunch = pendingWidgetLaunchState.value,
                    onConsumePendingWidgetLaunch = { pendingWidgetLaunchState.value = null },
                    onRequestEnterPip = { enterNavPipIfSupported() },
                    onEnsureUnlockedThen = { action -> runAfterUnlockIfNeeded(action) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingMapIntent(intent)
        handleIncomingWidgetIntent(intent)
    }

    private fun handleIncomingWidgetIntent(intent: Intent?) {
        val target = intent?.getStringExtra(CampoLibreWidgetUpdater.EXTRA_WIDGET_TARGET) ?: return
        val openWeather = intent.getBooleanExtra(CampoLibreWidgetUpdater.EXTRA_WIDGET_OPEN_WEATHER, false)
        val toolId = intent.getStringExtra(CampoLibreWidgetUpdater.EXTRA_WIDGET_TOOL_ID)
        val openQr = intent.getBooleanExtra(CampoLibreWidgetUpdater.EXTRA_WIDGET_OPEN_QR, false)
        val nextNonce = System.currentTimeMillis().coerceAtLeast((pendingWidgetLaunchState.value?.nonce ?: 0L) + 1L)
        pendingWidgetLaunchState.value = WidgetLaunchRequest(
            targetTab = target,
            openWeather = openWeather,
            toolId = toolId,
            openQr = openQr,
            nonce = nextNonce
        )
        intent.removeExtra(CampoLibreWidgetUpdater.EXTRA_WIDGET_TARGET)
    }

    private fun handleIncomingMapIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        lifecycleScope.launch {
            val parsed = GoogleMapsLinkParser.parseUri(uri) ?: return@launch
            viewModel.selectTab(NomadTab.MAP)
            if (parsed.hasCoordinates) {
                pendingMapLinkState.value = parsed
                if (parsed.startNavigation) {
                    viewModel.startNavigation(
                        NavigationTarget(
                            name = parsed.label ?: "Shared Location",
                            latitude = parsed.latitude!!,
                            longitude = parsed.longitude!!,
                            subtitle = "Opened from map link"
                        )
                    )
                }
            } else if (!parsed.searchQuery.isNullOrBlank()) {
                pendingMapSearchState.value = parsed.searchQuery
            } else {
                viewModel.notifyMessage("Couldn't read coordinates from that map link")
            }
        }
    }

    private fun registerPipActionReceiver() {
        if (pipReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_TOGGLE_VOICE)
            addAction(ACTION_PIP_END_NAV)
        }
        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        pipReceiverRegistered = true
    }

    private fun supportsPip(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    private fun buildPipParams(autoEnter: Boolean, voiceEnabled: Boolean): PictureInPictureParams? {
        if (!supportsPip()) return null
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(4, 3))

        val voiceIcon = Icon.createWithResource(
            this,
            if (voiceEnabled) android.R.drawable.ic_lock_silent_mode_off
            else android.R.drawable.ic_lock_silent_mode
        )
        val voiceIntent = Intent(ACTION_PIP_TOGGLE_VOICE).setPackage(packageName)
        val voicePi = PendingIntent.getBroadcast(
            this,
            501,
            voiceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(ACTION_PIP_END_NAV).setPackage(packageName)
        val stopPi = PendingIntent.getBroadcast(
            this,
            502,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIcon = Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel)

        builder.setActions(
            listOf(
                RemoteAction(
                    voiceIcon,
                    if (voiceEnabled) "Mute" else "Unmute",
                    if (voiceEnabled) "Mute navigation voice" else "Unmute navigation voice",
                    voicePi
                ),
                RemoteAction(
                    stopIcon,
                    "End Nav",
                    "Stop navigation",
                    stopPi
                )
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun updatePipParams(autoEnter: Boolean, voiceEnabled: Boolean) {
        val params = buildPipParams(autoEnter, voiceEnabled) ?: return
        runCatching { setPictureInPictureParams(params) }
    }

    private fun enterNavPipIfSupported() {
        val params = buildPipParams(
            autoEnter = viewModel.mapPipAutoEnterEnabled.value,
            voiceEnabled = viewModel.mapVoiceGuidanceEnabled.value
        ) ?: return
        runCatching { enterPictureInPictureMode(params) }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            val isNavActive = viewModel.liveNavSnapshot.value.isActive || viewModel.navigationTarget.value != null
            if (isNavActive && viewModel.mapPipAutoEnterEnabled.value && !isInPictureInPictureMode) {
                viewModel.selectTab(NomadTab.MAP)
                enterNavPipIfSupported()
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            viewModel.selectTab(NomadTab.MAP)
        }
    }

    @Suppress("DEPRECATION")
    private fun applyLockscreenNavigationFlags(enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(enabled)
            if (!enabled) setTurnScreenOn(false)
        } else {
            if (enabled) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
            } else {
                window.clearFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun pulseWakeScreenForTurn() {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isKeyguardLocked != true) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setTurnScreenOn(true)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
    }

    private fun runAfterUnlockIfNeeded(action: () -> Unit) {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isKeyguardLocked == true && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            km.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        action()
                    }
                }
            )
        } else {
            action()
        }
    }

    override fun onDestroy() {
        if (pipReceiverRegistered) {
            runCatching { unregisterReceiver(pipActionReceiver) }
            pipReceiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        viewModel.onTrimMemory(level)
    }

    companion object {
        private const val ACTION_PIP_TOGGLE_VOICE = "com.example.action.PIP_TOGGLE_VOICE"
        private const val ACTION_PIP_END_NAV = "com.example.action.PIP_END_NAV"
    }
}

private data class WidgetLaunchRequest(
    val targetTab: String,
    val openWeather: Boolean,
    val toolId: String?,
    val openQr: Boolean,
    val nonce: Long = System.currentTimeMillis()
)

@Composable
private fun NomadApp(
    viewModel: NomadViewModel,
    darkTheme: Boolean,
    isInPipMode: Boolean = false,
    pendingMapLink: ParsedMapLink? = null,
    onConsumePendingMapLink: () -> Unit = {},
    pendingMapSearch: String? = null,
    onConsumePendingMapSearch: () -> Unit = {},
    pendingWidgetLaunch: WidgetLaunchRequest? = null,
    onConsumePendingWidgetLaunch: () -> Unit = {},
    onRequestEnterPip: () -> Unit = {},
    onEnsureUnlockedThen: (() -> Unit) -> Unit = { it() }
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val hardware by viewModel.hardware.collectAsStateWithLifecycle()
    val governorState by viewModel.governorState.collectAsStateWithLifecycle()
    val docs by viewModel.docs.collectAsStateWithLifecycle()
    val chunkCount by viewModel.chunkCount.collectAsStateWithLifecycle()
    val pins by viewModel.pins.collectAsStateWithLifecycle()
    val packs by viewModel.packs.collectAsStateWithLifecycle()
    val chatSessions by viewModel.chatSessions.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val askHistory by viewModel.askHistory.collectAsStateWithLifecycle()
    val roadmapTasks by viewModel.roadmapTasks.collectAsStateWithLifecycle()
    val benchmarks by viewModel.benchmarks.collectAsStateWithLifecycle()
    val highlights by viewModel.highlights.collectAsStateWithLifecycle()
    val inspectedZim by viewModel.inspectedZim.collectAsStateWithLifecycle()
    val activeZimPack by viewModel.activeZimPack.collectAsStateWithLifecycle()
    val activeZimTarget by viewModel.activeZimTarget.collectAsStateWithLifecycle()
    val inspectedGguf by viewModel.inspectedGguf.collectAsStateWithLifecycle()
    val askMode by viewModel.askMode.collectAsStateWithLifecycle()
    val selectedLocalModelPackId by viewModel.selectedLocalModelPackId.collectAsStateWithLifecycle()
    val localModelLoadError by viewModel.localModelLoadError.collectAsStateWithLifecycle()
    val offlineLlmProfile by viewModel.offlineLlmProfile.collectAsStateWithLifecycle()
    val openModelsNonce by viewModel.openModelsNonce.collectAsStateWithLifecycle()
    val onlineAiState by viewModel.onlineAiState.collectAsStateWithLifecycle()
    val hfModels by viewModel.hfModels.collectAsStateWithLifecycle()
    val hfLoading by viewModel.hfLoading.collectAsStateWithLifecycle()
    val hfError by viewModel.hfError.collectAsStateWithLifecycle()
    val selectedHfRepoId by viewModel.selectedHfRepoId.collectAsStateWithLifecycle()
    val hfFiles by viewModel.hfFiles.collectAsStateWithLifecycle()
    val hfFilesLoading by viewModel.hfFilesLoading.collectAsStateWithLifecycle()
    val kiwixCatalog by viewModel.kiwixCatalog.collectAsStateWithLifecycle()
    val kiwixLoading by viewModel.kiwixLoading.collectAsStateWithLifecycle()
    val kiwixError by viewModel.kiwixError.collectAsStateWithLifecycle()
    val kolibriCatalog by viewModel.kolibriCatalog.collectAsStateWithLifecycle()
    val kolibriLoading by viewModel.kolibriLoading.collectAsStateWithLifecycle()
    val kolibriError by viewModel.kolibriError.collectAsStateWithLifecycle()
    val activeKolibriPack by viewModel.activeKolibriPack.collectAsStateWithLifecycle()
    val activeDownloadId by viewModel.activeDownloadId.collectAsStateWithLifecycle()
    val activeDownloadProgress by viewModel.activeDownloadProgress.collectAsStateWithLifecycle()
    val activeDownloadLabel by viewModel.activeDownloadLabel.collectAsStateWithLifecycle()
    val downloadError by viewModel.downloadError.collectAsStateWithLifecycle()
    val lastSavedPackName by viewModel.lastSavedPackName.collectAsStateWithLifecycle()
    val wikiResults by viewModel.wikiResults.collectAsStateWithLifecycle()
    val wikiLoading by viewModel.wikiLoading.collectAsStateWithLifecycle()
    val selectedDocId by viewModel.selectedDocId.collectAsStateWithLifecycle()
    val selectedDocChunks by viewModel.selectedDocChunks.collectAsStateWithLifecycle()
    val scannedBooks by viewModel.scannedBooks.collectAsStateWithLifecycle()
    val showScanBooksSheet by viewModel.showScanBooksSheet.collectAsStateWithLifecycle()
    val askDraft by viewModel.askQueryDraft.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val busyLabel by viewModel.busyLabel.collectAsStateWithLifecycle()
    val packBytesUsed by viewModel.packBytesUsed.collectAsStateWithLifecycle()
    val gpsLocation by viewModel.gpsLocation.collectAsStateWithLifecycle()
    val gpsFix by viewModel.gpsFix.collectAsStateWithLifecycle()
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val trackRecording by viewModel.trackRecording.collectAsStateWithLifecycle()
    val selectedTrackId by viewModel.selectedTrackId.collectAsStateWithLifecycle()
    val navigationTarget by viewModel.navigationTarget.collectAsStateWithLifecycle()
    val selectedPinId by viewModel.selectedPinId.collectAsStateWithLifecycle()
    val storageVolumes by viewModel.storageVolumes.collectAsStateWithLifecycle()
    val selectedVolumeId by viewModel.selectedVolumeId.collectAsStateWithLifecycle()
    val customSafTreeUri by viewModel.customSafTreeUri.collectAsStateWithLifecycle()
    val measurementUnit by viewModel.measurementUnit.collectAsStateWithLifecycle()
    val weatherUnit by viewModel.weatherUnit.collectAsStateWithLifecycle()
    val weatherDataSource by viewModel.weatherDataSource.collectAsStateWithLifecycle()
    val weatherCustomSourceUrl by viewModel.weatherCustomSourceUrl.collectAsStateWithLifecycle()
    val autoRecordNavTrack by viewModel.autoRecordNavTrack.collectAsStateWithLifecycle()
    val aiMaxMode by viewModel.aiMaxMode.collectAsStateWithLifecycle()
    val hasDndAccess by viewModel.hasDndAccess.collectAsStateWithLifecycle()
    val guideLanguageCode by viewModel.guideLanguageCode.collectAsStateWithLifecycle()
    val detectedStoreRegion by viewModel.detectedStoreRegion.collectAsStateWithLifecycle()
    val storeLanguage by viewModel.storeLanguage.collectAsStateWithLifecycle()
    val researchResults by viewModel.researchResults.collectAsStateWithLifecycle()
    val researchLoading by viewModel.researchLoading.collectAsStateWithLifecycle()
    val researchWarnings by viewModel.researchWarnings.collectAsStateWithLifecycle()
    val selectedResearchSource by viewModel.selectedResearchSource.collectAsStateWithLifecycle()
    val researchDownloadId by viewModel.researchDownloadId.collectAsStateWithLifecycle()
    val researchDownloadProgress by viewModel.researchDownloadProgress.collectAsStateWithLifecycle()
    val researchDownloadLabel by viewModel.researchDownloadLabel.collectAsStateWithLifecycle()
    val resolvingDoiId by viewModel.resolvingDoiId.collectAsStateWithLifecycle()
    val lastRepoSyncMs by viewModel.lastRepoSyncMs.collectAsStateWithLifecycle()
    val serverConfig by viewModel.serverConfig.collectAsStateWithLifecycle()
    val serverStatus by viewModel.serverStatus.collectAsStateWithLifecycle()
    val discoveredPeers by viewModel.discoveredPeers.collectAsStateWithLifecycle()
    val connectedPeer by viewModel.connectedPeer.collectAsStateWithLifecycle()
    val remoteSharedDocs by viewModel.remoteSharedDocs.collectAsStateWithLifecycle()
    val isConnectingPeer by viewModel.isConnectingPeer.collectAsStateWithLifecycle()
    val peerError by viewModel.peerError.collectAsStateWithLifecycle()
    val activeRemoteDoc by viewModel.activeRemoteDoc.collectAsStateWithLifecycle()
    val savingRemoteDoc by viewModel.savingRemoteDoc.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val remoteSharedPacks by viewModel.remoteSharedPacks.collectAsStateWithLifecycle()
    val activeRemoteZimPack by viewModel.activeRemoteZimPack.collectAsStateWithLifecycle()
    val remoteZimInfo by viewModel.remoteZimInfo.collectAsStateWithLifecycle()
    val remoteZimArticles by viewModel.remoteZimArticles.collectAsStateWithLifecycle()
    val remoteZimLoading by viewModel.remoteZimLoading.collectAsStateWithLifecycle()
    val savingRemoteZimId by viewModel.savingRemoteZimId.collectAsStateWithLifecycle()
    val remoteZimDownloadPct by viewModel.remoteZimDownloadPct.collectAsStateWithLifecycle()
    val appLanguageFollowSystem by viewModel.appLanguageFollowSystem.collectAsStateWithLifecycle()
    val appLanguageCode by viewModel.appLanguageCode.collectAsStateWithLifecycle()
    val lowModelLoadedAlert by viewModel.lowModelLoadedAlert.collectAsStateWithLifecycle()
    val semanticSearchEnabled by viewModel.semanticSearchEnabled.collectAsStateWithLifecycle()
    val selectedEmbeddingPackId by viewModel.selectedEmbeddingPackId.collectAsStateWithLifecycle()
    val selectedEmbeddingVectorCount by viewModel.selectedEmbeddingVectorCount.collectAsStateWithLifecycle()
    val embedIndexingState by viewModel.embedIndexingState.collectAsStateWithLifecycle()
    val hfEmbedModels by viewModel.hfEmbedModels.collectAsStateWithLifecycle()
    val hfEmbedLoading by viewModel.hfEmbedLoading.collectAsStateWithLifecycle()
    val hfEmbedError by viewModel.hfEmbedError.collectAsStateWithLifecycle()
    val cloudProviderStates by viewModel.cloudProviderStates.collectAsStateWithLifecycle()
    val activeCloudProvider by viewModel.activeCloudProvider.collectAsStateWithLifecycle()
    val activeCloudModelId by viewModel.activeCloudModelId.collectAsStateWithLifecycle()
    val cloudKbSearchEnabled by viewModel.cloudKbSearchEnabled.collectAsStateWithLifecycle()
    val cloudModelsFetchBusy by viewModel.cloudModelsFetchBusy.collectAsStateWithLifecycle()
    val cloudModelsFetchError by viewModel.cloudModelsFetchError.collectAsStateWithLifecycle()
    val mapVoiceGuidanceEnabled by viewModel.mapVoiceGuidanceEnabled.collectAsStateWithLifecycle()
    val mapAutoRerouteEnabled by viewModel.mapAutoRerouteEnabled.collectAsStateWithLifecycle()
    val mapPipAutoEnterEnabled by viewModel.mapPipAutoEnterEnabled.collectAsStateWithLifecycle()
    val mapWakeOnTurnEnabled by viewModel.mapWakeOnTurnEnabled.collectAsStateWithLifecycle()
    val mapShowOfflineBordersEnabled by viewModel.mapShowOfflineBordersEnabled.collectAsStateWithLifecycle()
    val mapWeatherAutoCacheEnabled by viewModel.mapWeatherAutoCacheEnabled.collectAsStateWithLifecycle()
    val mapCustomTileLayers by viewModel.mapCustomTileLayers.collectAsStateWithLifecycle()
    val mapActiveCustomLayerId by viewModel.mapActiveCustomLayerId.collectAsStateWithLifecycle()
    val iceProfile by viewModel.iceProfile.collectAsStateWithLifecycle()
    val safetyTimerTargetMs by viewModel.safetyTimerTargetMs.collectAsStateWithLifecycle()
    val safetyTimerLabel by viewModel.safetyTimerLabel.collectAsStateWithLifecycle()
    val nightVisionEnabled by viewModel.nightVisionEnabled.collectAsStateWithLifecycle()
    val expeditionPowerModeEnabled by viewModel.expeditionPowerModeEnabled.collectAsStateWithLifecycle()
    val gnssSnapshot by viewModel.gnssSnapshot.collectAsStateWithLifecycle()
    val sitreps by viewModel.sitreps.collectAsStateWithLifecycle()
    val checklistGroups by viewModel.checklistGroups.collectAsStateWithLifecycle()
    val checklistItems by viewModel.checklistItems.collectAsStateWithLifecycle()
    val fxRatesState by viewModel.fxRatesState.collectAsStateWithLifecycle()
    val isRefreshingFx by viewModel.isRefreshingFx.collectAsStateWithLifecycle()
    val worldClockZones by viewModel.worldClockZones.collectAsStateWithLifecycle()
    val liveNavSnapshot by viewModel.liveNavSnapshot.collectAsStateWithLifecycle()

    LaunchedEffect(gpsFix, navigationTarget, liveNavSnapshot, pins) {
        NomadAutoStateHolder.update(
            gpsFix = gpsFix,
            navigationTarget = navigationTarget,
            liveNavSnapshot = liveNavSnapshot,
            pins = pins
        )
    }

    DisposableEffect(viewModel) {
        NomadAutoStateHolder.onStartNavigationRequested = { target ->
            viewModel.selectTab(NomadTab.MAP)
            viewModel.startNavigation(target)
        }
        NomadAutoStateHolder.onStopNavigationRequested = {
            viewModel.stopNavigation()
        }
        onDispose {
            NomadAutoStateHolder.onStartNavigationRequested = null
            NomadAutoStateHolder.onStopNavigationRequested = null
        }
    }

    var showConnectServerSheet by remember { mutableStateOf(false) }

    val toolkitDeps = remember(
        iceProfile,
        safetyTimerTargetMs,
        safetyTimerLabel,
        nightVisionEnabled,
        expeditionPowerModeEnabled,
        gnssSnapshot,
        sitreps,
        checklistGroups,
        checklistItems,
        fxRatesState,
        isRefreshingFx,
        worldClockZones,
        weatherDataSource,
        weatherCustomSourceUrl
    ) {
        FieldToolkitDeps(
            iceProfile = iceProfile,
            safetyTimerTargetMs = safetyTimerTargetMs,
            safetyTimerLabel = safetyTimerLabel,
            nightVisionEnabled = nightVisionEnabled,
            expeditionPowerModeEnabled = expeditionPowerModeEnabled,
            gnssSnapshot = gnssSnapshot,
            sitreps = sitreps,
            checklistGroups = checklistGroups,
            checklistItems = checklistItems,
            fxRatesState = fxRatesState,
            isRefreshingFx = isRefreshingFx,
            worldClockZones = worldClockZones,
            forecastBaseUrl = weatherDataSource.resolveForecastUrl(weatherCustomSourceUrl),
            onSaveIce = viewModel::saveIceProfile,
            onStartTimer = viewModel::startSafetyTimer,
            onClearTimer = viewModel::clearSafetyTimer,
            onSetNightVision = viewModel::setNightVisionEnabled,
            onSetExpeditionPowerMode = viewModel::setExpeditionPowerModeEnabled,
            onStartGnss = viewModel::startGnssDiagnostics,
            onStopGnss = viewModel::stopGnssDiagnostics,
            onSaveSitrep = viewModel::logSitrep,
            onUpdateSitrepStatus = viewModel::updateSitrepStatus,
            onDeleteSitrep = viewModel::deleteSitrep,
            onToggleChecklistItem = viewModel::toggleChecklistItem,
            onAddChecklistItem = viewModel::addChecklistItem,
            onAddChecklistGroup = viewModel::addChecklistGroup,
            onDeleteChecklistItem = viewModel::deleteChecklistItem,
            onDeleteChecklistGroup = viewModel::deleteChecklistGroup,
            onResetChecklistGroup = viewModel::resetChecklistGroup,
            onRefreshFx = viewModel::refreshCurrencyRates,
            onUpdateWorldClocks = viewModel::setWorldClockZones,
            onSavePhotoPin = { name, lat, lon, elevationM, notes, photoUri ->
                viewModel.savePin(
                    com.example.data.db.FieldPinEntity(
                        name = name,
                        category = "WAYPOINT",
                        latitude = lat,
                        longitude = lon,
                        elevationM = elevationM,
                        notes = notes,
                        photoUrisJson = org.json.JSONArray(listOf(photoUri)).toString(),
                        markerGlyph = "icon:camera"
                    )
                )
            },
            onConnectPeerFromQr = { url ->
                showConnectServerSheet = true
                viewModel.connectToPeerServer(url, "")
            },
            onNotify = viewModel::notifyMessage
        )
    }

    val configuration = LocalConfiguration.current
    val effectiveLanguage = remember(appLanguageFollowSystem, appLanguageCode, configuration) {
        if (appLanguageFollowSystem) AppLanguage.resolveSystemLanguage(configuration)
        else AppLanguage.fromCode(appLanguageCode)
    }
    val appStrings = remember(effectiveLanguage) { AppStringsCatalog.forLanguage(effectiveLanguage) }
    val layoutDirection = if (effectiveLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppLanguage provides effectiveLanguage,
        LocalAppStrings provides appStrings,
        LocalLayoutDirection provides layoutDirection,
        LocalMeasurementUnit provides measurementUnit,
        LocalWeatherUnit provides weatherUnit
    ) {

    val context = androidx.compose.ui.platform.LocalContext.current
    var notificationsAllowed by remember {
        mutableStateOf(NomadNotifications.areNotificationsEnabled(context))
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        notificationsAllowed = NomadNotifications.areNotificationsEnabled(context)
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NomadNotifications.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDndAccess()
                notificationsAllowed = NomadNotifications.areNotificationsEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showGovernorSheet by remember { mutableStateOf(false) }
    var showSettingsScreen by remember { mutableStateOf(false) }
    var showAboutScreen by remember { mutableStateOf(false) }
    var showWidgetsScreen by remember { mutableStateOf(false) }
    var widgetsInitialQr by remember { mutableStateOf(false) }
    var widgetRefreshNonce by remember { mutableIntStateOf(0) }
    var widgetSnapshot by remember { mutableStateOf(WidgetSnapshotStore.load(context)) }
    var showFieldToolkit by remember { mutableStateOf(false) }
    var fieldToolkitInitialTool by remember { mutableStateOf<FieldToolId?>(null) }
    var showGamesDialog by remember { mutableStateOf(false) }
    var isPdfFullscreen by remember { mutableStateOf(false) }
    var isCameraFullscreen by remember { mutableStateOf(false) }
    var isMapChromeHidden by remember { mutableStateOf(false) }
    var pendingOpenExpandedWeatherNonce by remember { mutableStateOf(0L) }

    LaunchedEffect(pendingWidgetLaunch) {
        val req = pendingWidgetLaunch ?: return@LaunchedEffect
        when (req.targetTab) {
            "ASK" -> {
                showWidgetsScreen = false
                viewModel.selectTab(NomadTab.ASK)
            }
            "LIBRARY" -> {
                showWidgetsScreen = false
                viewModel.selectTab(NomadTab.LIBRARY)
            }
            "MAP" -> {
                showWidgetsScreen = false
                viewModel.selectTab(NomadTab.MAP)
                if (req.openWeather) {
                    pendingOpenExpandedWeatherNonce++
                }
            }
            "TOOLKIT" -> {
                showWidgetsScreen = false
                viewModel.selectTab(NomadTab.TOOLKIT)
                fieldToolkitInitialTool = FieldToolId.entries.firstOrNull { it.name == req.toolId }
                if (fieldToolkitInitialTool != null) showFieldToolkit = true
            }
            "WIDGETS" -> {
                widgetsInitialQr = req.openQr
                showWidgetsScreen = true
            }
        }
        onConsumePendingWidgetLaunch()
    }

    val widgetSyncTick by WidgetSnapshotStore.syncTick.collectAsStateWithLifecycle()
    val gpsWeatherBucket = gpsLocation?.let { (lat, lon) ->
        "${kotlin.math.round(lat / 0.01).toLong()}_${kotlin.math.round(lon / 0.01).toLong()}"
    }

    LaunchedEffect(gpsWeatherBucket, weatherDataSource, weatherCustomSourceUrl) {
        val (lat, lon) = gpsLocation ?: return@LaunchedEffect
        val activeUrl = weatherDataSource.resolveForecastUrl(weatherCustomSourceUrl)
        val existing = WidgetSnapshotStore.loadSpotWeather(context)
        val isFresh = existing != null &&
            existing.tempC != null &&
            existing.forecastBaseUrl.equals(activeUrl, ignoreCase = true) &&
            com.example.core.GeoMath.haversineKm(lat, lon, existing.latitude, existing.longitude) <= 5.0 &&
            (System.currentTimeMillis() - existing.fetchedAtMs) < 15 * 60_000L
        if (!isFresh) {
            val fetched = runCatching {
                com.example.core.LocationInfoClient.fetch(
                    lat = lat,
                    lon = lon,
                    isFromGps = true,
                    sourceTitle = "Current Location",
                    gpsFix = gpsFix,
                    forecastBaseUrl = activeUrl
                )
            }.getOrNull()
            if (fetched != null && !fetched.isOfflineFallback && fetched.temperatureC != null) {
                WidgetSnapshotStore.saveSpotWeather(
                    context,
                    com.example.core.SpotWeatherSnapshot(
                        latitude = lat,
                        longitude = lon,
                        forecastBaseUrl = activeUrl,
                        tempC = fetched.temperatureC,
                        apparentTempC = fetched.apparentTempC,
                        weatherCode = fetched.weatherCode,
                        isDay = fetched.isDay,
                        humidityPct = fetched.humidityPct,
                        windSpeedKmh = fetched.windSpeedKmh,
                        windDirDeg = fetched.windDirDeg?.toDouble(),
                        cloudPct = fetched.cloudPct,
                        timezoneId = fetched.timezoneId,
                        fetchedAtMs = fetched.fetchedAtMs
                    )
                )
            }
        }
    }

    // Quantize download progress for home-screen widgets so large downloads never trigger
    // continuous bitmap redraws and binder IPC on every progress tick.
    val widgetDownloadActive = activeDownloadId != null && activeDownloadProgress > 0f && activeDownloadProgress < 1f
    val widgetDownloadPct = if (widgetDownloadActive) {
        ((activeDownloadProgress * 10f).toInt() * 10).coerceIn(5, 95)
    } else if (activeDownloadProgress >= 1f) {
        100
    } else {
        0
    }
    val widgetDownloadPhase = remember(activeDownloadId, activeDownloadLabel) {
        if (activeDownloadId == null) ""
        else activeDownloadLabel.substringBefore(" ·").substringBefore(" (").trim()
    }
    val widgetDownloadProgress = widgetDownloadPct / 100f

    LaunchedEffect(
        weatherUnit,
        measurementUnit,
        gpsLocation,
        trackRecording,
        navigationTarget,
        pins.size,
        tracks.size,
        governorState.loadedModel,
        hardware.availRamMb,
        hardware.totalRamMb,
        offlineLlmProfile,
        serverStatus,
        docs.size,
        packs.size,
        widgetDownloadActive,
        widgetDownloadPhase,
        widgetDownloadPct,
        widgetRefreshNonce,
        widgetSyncTick,
        weatherDataSource,
        weatherCustomSourceUrl
    ) {
        val snap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val cachedWeather = WeatherCacheStore.load(context)
            val activeUrl = weatherDataSource.resolveForecastUrl(weatherCustomSourceUrl)
            val spotWeather = WidgetSnapshotStore.loadSpotWeather(context)
                ?.takeIf { it.forecastBaseUrl.equals(activeUrl, ignoreCase = true) }
            val telemetry = com.example.core.DeviceTelemetryCollector.collect(context, hardware)
            val widgetPrefs = com.example.widgets.WidgetSnapshotStore.loadPreferences(context)
            val refCoord = gpsLocation ?: cachedWeather?.let { it.centerLat to it.centerLon }
            val nearbyHazards = if (refCoord != null) {
                cachedWeather?.hazards.orEmpty().filter { h ->
                    com.example.core.GeoMath.haversineKm(refCoord.first, refCoord.second, h.latitude, h.longitude) <= 250.0
                }
            } else emptyList()
            val widgetDlLabel = if (widgetDownloadActive && widgetDownloadPhase.isNotBlank()) {
                widgetDownloadPhase
            } else {
                ""
            }
            val built = WidgetSnapshotStore.buildSnapshot(
                weatherPayload = cachedWeather,
                hazards = nearbyHazards,
                weatherUnit = weatherUnit,
                measurementUnit = measurementUnit,
                gpsLocation = gpsLocation,
                trackRecording = trackRecording,
                activeRouteName = navigationTarget?.name,
                pinsCount = pins.size,
                tracksCount = tracks.size,
                governorState = governorState,
                hardware = hardware,
                aiProfileLabel = offlineLlmProfile.name.lowercase().replaceFirstChar { it.uppercase() },
                serverStatus = serverStatus,
                docs = docs,
                packs = packs,
                activeDownloadLabel = widgetDlLabel,
                activeDownloadProgress = widgetDownloadProgress,
                timezoneId = spotWeather?.timezoneId ?: cachedWeather?.timezoneId,
                telemetry = telemetry,
                pins = pins,
                preferences = widgetPrefs,
                hotspotActive = com.example.core.NomadServerService.isHotspotActive,
                hotspotSsid = com.example.core.NomadServerService.activeHotspotSsid,
                spotWeather = spotWeather
            )
            WidgetSnapshotStore.save(context, built)
            CampoLibreWidgetUpdater.refreshAll(context)
            built
        }
        widgetSnapshot = snap
    }
    var librarySearchQuery by remember { mutableStateOf("") }
    var mapSearchQuery by remember { mutableStateOf("") }
    var mapSearchSubmitNonce by remember { mutableIntStateOf(0) }
    var toolkitSearchQuery by remember { mutableStateOf("") }
    var storeSearchQuery by remember { mutableStateOf("") }
    var storeSearchSubmitNonce by remember { mutableIntStateOf(0) }
    var libraryUploadDocNonce by remember { mutableIntStateOf(0) }
    var libraryScanFolderNonce by remember { mutableIntStateOf(0) }
    var libraryScanAppStorageNonce by remember { mutableIntStateOf(0) }
    var libraryInspectZimNonce by remember { mutableIntStateOf(0) }
    var chatOpenHistoryNonce by remember { mutableIntStateOf(0) }
    var chatOpenModelPickerNonce by remember { mutableIntStateOf(0) }
    var chatOpenApiConfigNonce by remember { mutableIntStateOf(0) }
    var storeOpenStorageNonce by remember { mutableIntStateOf(0) }
    var storeOpenVaultNonce by remember { mutableIntStateOf(0) }
    var storeOpenWikiNonce by remember { mutableIntStateOf(0) }
    var storeOpenHardwareNonce by remember { mutableIntStateOf(0) }
    var storeOpenRoadmapNonce by remember { mutableIntStateOf(0) }
    var storeOpenSourcesEvalNonce by remember { mutableIntStateOf(0) }
    var storeOpenFilterNonce by remember { mutableIntStateOf(0) }
    var storeActiveFilterCount by remember { mutableIntStateOf(0) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(ttsState.errorMessage) {
        val err = ttsState.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearTtsError()
        }
    }

    LaunchedEffect(pendingMapSearch) {
        val q = pendingMapSearch ?: return@LaunchedEffect
        mapSearchQuery = q
        mapSearchSubmitNonce++
        viewModel.selectTab(NomadTab.MAP)
        onConsumePendingMapSearch()
    }

    val activeSearchQuery = when (selectedTab) {
        NomadTab.ASK -> ""
        NomadTab.LIBRARY -> librarySearchQuery
        NomadTab.MAP -> mapSearchQuery
        NomadTab.TOOLKIT -> toolkitSearchQuery
        NomadTab.PACKS -> storeSearchQuery
    }
    val s = LocalAppStrings.current
    val activeSearchPlaceholder = when (selectedTab) {
        NomadTab.LIBRARY -> s.searchLibrary
        NomadTab.MAP -> s.searchMap
        NomadTab.TOOLKIT -> s.searchToolkit
        NomadTab.PACKS -> s.searchStore
        NomadTab.ASK -> ""
    }
    val installedPackCount = remember(packs) { packs.count { !it.localFilePath.isNullOrBlank() } }
    val contextualHeaderActions = remember(selectedTab, installedPackCount, s) {
        when (selectedTab) {
            NomadTab.ASK -> listOf(
                HeaderMenuAction(
                    label = s.newChat,
                    icon = Icons.Rounded.AddComment,
                    onClick = viewModel::startNewChat
                ),
                HeaderMenuAction(
                    label = "AI API Keys & Models",
                    icon = Icons.Rounded.Key,
                    onClick = { chatOpenApiConfigNonce++ }
                ),
                HeaderMenuAction(
                    label = s.chatHistory,
                    icon = Icons.Rounded.History,
                    onClick = { chatOpenHistoryNonce++ }
                )
            )
            NomadTab.LIBRARY -> listOf(
                HeaderMenuAction(
                    label = s.uploadPdfEpub,
                    icon = Icons.Outlined.UploadFile,
                    onClick = { libraryUploadDocNonce++ }
                ),
                HeaderMenuAction(
                    label = s.scanFolderForBooks,
                    icon = Icons.Rounded.DocumentScanner,
                    onClick = { libraryScanFolderNonce++ }
                ),
                HeaderMenuAction(
                    label = s.scanAppStorage,
                    icon = Icons.Outlined.FolderCopy,
                    onClick = { libraryScanAppStorageNonce++ }
                ),
                HeaderMenuAction(
                    label = s.inspectZimArchive,
                    icon = Icons.Outlined.Archive,
                    onClick = { libraryInspectZimNonce++ }
                )
            )
            NomadTab.PACKS -> listOf(
                HeaderMenuAction(
                    label = "${s.installedVault} ($installedPackCount)",
                    icon = Icons.Rounded.Inventory2,
                    onClick = { storeOpenVaultNonce++ }
                ),
                HeaderMenuAction(
                    label = s.saveWikipediaArticle,
                    icon = Icons.Rounded.Public,
                    onClick = { storeOpenWikiNonce++ }
                ),
                HeaderMenuAction(
                    label = s.sourcesAndLegal,
                    icon = Icons.Rounded.Gavel,
                    onClick = { storeOpenSourcesEvalNonce++ }
                ),
                HeaderMenuAction(
                    label = s.syncOfflineCatalog,
                    icon = Icons.Rounded.Storage,
                    onClick = viewModel::refreshAllStoreRepositories
                )
            )
            else -> emptyList()
        }
    }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
        val useRail = maxWidth >= 600.dp
        val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        LaunchedEffect(selectedTab) {
            if (selectedTab != NomadTab.MAP) {
                isMapChromeHidden = false
            }
            if (selectedTab != NomadTab.TOOLKIT) {
                isCameraFullscreen = false
            }
        }
        BackHandler(enabled = isMapChromeHidden && selectedTab == NomadTab.MAP && !isInPipMode) {
            isMapChromeHidden = false
        }
        val hideAppChrome = isInPipMode ||
            (isPdfFullscreen && selectedTab == NomadTab.LIBRARY) ||
            (isMapChromeHidden && selectedTab == NomadTab.MAP) ||
            (isCameraFullscreen && selectedTab == NomadTab.TOOLKIT)

        val keyguardManager = remember(context) {
            context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        }
        var isDeviceLocked by remember { mutableStateOf(keyguardManager?.isKeyguardLocked == true) }
        DisposableEffect(lifecycleOwner, keyguardManager) {
            val obs = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_START) {
                    isDeviceLocked = keyguardManager?.isKeyguardLocked == true
                }
            }
            lifecycleOwner.lifecycle.addObserver(obs)
            onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (!hideAppChrome) {
                DynamicNomadTopBar(
                    showSearchBar = selectedTab != NomadTab.ASK,
                    searchQuery = activeSearchQuery,
                    searchPlaceholder = activeSearchPlaceholder,
                    onSearchQueryChange = { query ->
                        when (selectedTab) {
                            NomadTab.LIBRARY -> librarySearchQuery = query
                            NomadTab.MAP -> mapSearchQuery = query
                            NomadTab.TOOLKIT -> toolkitSearchQuery = query
                            NomadTab.PACKS -> storeSearchQuery = query
                            NomadTab.ASK -> Unit
                        }
                    },
                    onSearchSubmit = {
                        when (selectedTab) {
                            NomadTab.MAP -> mapSearchSubmitNonce++
                            NomadTab.PACKS -> storeSearchSubmitNonce++
                            else -> Unit
                        }
                    },
                    governorState = governorState,
                    hardware = hardware,
                    darkTheme = darkTheme,
                    isBusy = isBusy,
                    busyLabel = busyLabel,
                    onOpenGovernor = {
                        viewModel.refreshHardware()
                        showGovernorSheet = true
                    },
                    onToggleTheme = viewModel::toggleTheme,
                    onOpenSettings = {
                        viewModel.refreshHardware()
                        showSettingsScreen = true
                    },
                    onOpenWidgets = {
                        viewModel.refreshHardware()
                        widgetsInitialQr = false
                        showWidgetsScreen = true
                    },
                    onOpenGames = { showGamesDialog = true },
                    trailingBeforeMenu = if (selectedTab == NomadTab.ASK) {
                        {
                            val downloadedModels = remember(packs) {
                                packs.filter { ModelRoleClassifier.isChatbotGgufPack(it) }
                            }
                            val downloadedEmbedModels = remember(packs) {
                                packs.filter { ModelRoleClassifier.isEmbeddingGgufPack(it) }
                            }
                            val selectedLocalPack = remember(downloadedModels, selectedLocalModelPackId) {
                                downloadedModels.firstOrNull { it.id == selectedLocalModelPackId }
                            }
                            val semanticActive = semanticSearchEnabled &&
                                downloadedEmbedModels.any { it.id == selectedEmbeddingPackId }
                            val activeCloudModelLabel = remember(cloudProviderStates, activeCloudProvider, activeCloudModelId) {
                                cloudProviderStates
                                    .firstOrNull { it.provider == activeCloudProvider }
                                    ?.fetchedModels
                                    ?.firstOrNull { it.id == activeCloudModelId }
                                    ?.displayName
                            }
                            AskModelPickerPill(
                                askMode = askMode,
                                loadedModel = governorState.loadedModel,
                                selectedLocalPack = selectedLocalPack,
                                aiMaxMode = aiMaxMode,
                                semanticSearchActive = semanticActive,
                                cloudModelLabel = activeCloudModelLabel,
                                cloudKbActive = cloudKbSearchEnabled,
                                onClick = { chatOpenModelPickerNonce++ }
                            )
                        }
                    } else null,
                    extraMenuActions = contextualHeaderActions,
                    isServerRunning = serverStatus.isRunning,
                    serverUrlLabel = serverStatus.url,
                    connectedPeerName = connectedPeer?.serverName,
                    onToggleServer = viewModel::toggleFieldServer,
                    onOpenConnectServer = { showConnectServerSheet = true },
                    showFilterButton = selectedTab == NomadTab.PACKS,
                    activeFilterCount = storeActiveFilterCount,
                    onOpenFilter = { storeOpenFilterNonce++ }
                )
                }
            },
            bottomBar = {
                if (!hideAppChrome && !useRail && !isImeVisible) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        Destinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            val navLabel = dest.labelSelector(s)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (dest.tab != NomadTab.MAP && isDeviceLocked) {
                                        onEnsureUnlockedThen { viewModel.selectTab(dest.tab) }
                                    } else {
                                        viewModel.selectTab(dest.tab)
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = navLabel
                                    )
                                },
                                label = null,
                                alwaysShowLabel = false,
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .let { base ->
                        if (hideAppChrome) base
                        else if (useRail) base.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                        else base.imePadding()
                    }
            ) {
                if (useRail && !hideAppChrome) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.size(12.dp))
                        Destinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            val navLabel = dest.labelSelector(s)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (dest.tab != NomadTab.MAP && isDeviceLocked) {
                                        onEnsureUnlockedThen { viewModel.selectTab(dest.tab) }
                                    } else {
                                        viewModel.selectTab(dest.tab)
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = navLabel
                                    )
                                },
                                label = null,
                                alwaysShowLabel = false,
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (selectedTab) {
                        NomadTab.ASK -> AskScreen(
                            queryDraft = askDraft,
                            onQueryChange = viewModel::updateAskDraft,
                            onSubmitQuery = viewModel::submitLocalAsk,
                            askMode = askMode,
                            onSelectAskMode = viewModel::selectAskMode,
                            selectedLocalModelPackId = selectedLocalModelPackId,
                            onSelectLocalModelPack = viewModel::selectLocalModelPack,
                            isModelBusyLoading = isBusy,
                            localModelLoadError = localModelLoadError,
                            onDismissLocalModelLoadError = viewModel::dismissLocalModelLoadError,
                            onlineAiState = onlineAiState,
                            onCancelOnlineAi = viewModel::cancelOnlineAi,
                            onRetryOnlineAi = { q -> viewModel.submitLocalAsk(q) },
                            onDismissOnlineError = viewModel::dismissOnlineAiError,
                            loadedModel = governorState.loadedModel,
                            downloadedModels = remember(packs) {
                                packs.filter { ModelRoleClassifier.isChatbotGgufPack(it) }
                            },
                            downloadedEmbedModels = remember(packs) {
                                packs.filter { ModelRoleClassifier.isEmbeddingGgufPack(it) }
                            },
                            onLoadGgufPack = viewModel::loadGgufPack,
                            onUnloadGgufModel = viewModel::unloadGgufModel,
                            onOpenModelDownloads = viewModel::openModelDownloads,
                            chatSessions = chatSessions,
                            activeSessionId = activeSessionId,
                            onNewChat = viewModel::startNewChat,
                            onOpenChatSession = viewModel::openChatSession,
                            onDeleteChatSession = viewModel::deleteChatSession,
                            onExportChatSession = { sessionId ->
                                viewModel.exportChatSessionMarkdown(sessionId) { markdown ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/markdown"
                                        putExtra(Intent.EXTRA_SUBJECT, "Campo Libre Chat Export")
                                        putExtra(Intent.EXTRA_TEXT, markdown)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Export Chat as Markdown"))
                                }
                            },
                            history = askHistory,
                            onOpenCitation = viewModel::openCitation,
                            onOpenLocalImageArticle = viewModel::openZimArticleFromRef,
                            ttsState = ttsState,
                            onSpeakAnswer = viewModel::speakText,
                            onClearHistory = viewModel::clearAskHistory,
                            openHistoryNonce = chatOpenHistoryNonce,
                            openModelPickerNonce = chatOpenModelPickerNonce,
                            aiMaxMode = aiMaxMode,
                            semanticSearchEnabled = semanticSearchEnabled,
                            onToggleSemanticSearch = viewModel::setSemanticSearchEnabled,
                            selectedEmbeddingPackId = selectedEmbeddingPackId,
                            onSelectEmbeddingPack = viewModel::selectEmbeddingPack,
                            embedIndexingState = embedIndexingState,
                            semanticVectorCount = selectedEmbeddingVectorCount,
                            onReindexSemanticVectors = viewModel::reindexSemanticVectors,
                            openApiConfigNonce = chatOpenApiConfigNonce,
                            cloudProviderStates = cloudProviderStates,
                            activeCloudProvider = activeCloudProvider,
                            activeCloudModelId = activeCloudModelId,
                            cloudKbSearchEnabled = cloudKbSearchEnabled,
                            cloudDocsCount = docs.size,
                            cloudChunkCount = chunkCount,
                            cloudZimPackCount = remember(packs) {
                                packs.count {
                                    it.kind.equals("ZIM", ignoreCase = true) && !it.localFilePath.isNullOrBlank()
                                }
                            },
                            cloudModelsFetchBusy = cloudModelsFetchBusy,
                            cloudModelsFetchError = cloudModelsFetchError,
                            onReadCloudApiKey = viewModel::getCloudApiKeyForUi,
                            onSaveCloudApiKey = viewModel::saveCloudApiKey,
                            onClearCloudApiKey = viewModel::clearCloudApiKey,
                            onSaveCustomCloudEndpoint = viewModel::saveCustomCloudEndpoint,
                            onFetchCloudModels = viewModel::fetchCloudModels,
                            onSelectCloudModel = viewModel::selectCloudModel,
                            onToggleCloudKbSearch = viewModel::setCloudKbSearchEnabled,
                            onDismissCloudFetchError = viewModel::dismissCloudModelsFetchError
                        )
                        NomadTab.LIBRARY -> LibraryScreen(
                            docs = docs,
                            packs = packs,
                            highlights = highlights,
                            selectedDocId = selectedDocId,
                            selectedChunks = selectedDocChunks,
                            scannedBooks = scannedBooks,
                            showScanBooksSheet = showScanBooksSheet,
                            isDark = darkTheme,
                            searchText = librarySearchQuery,
                            uploadDocNonce = libraryUploadDocNonce,
                            scanFolderNonce = libraryScanFolderNonce,
                            scanAppStorageNonce = libraryScanAppStorageNonce,
                            inspectZimNonce = libraryInspectZimNonce,
                            onSelectDoc = viewModel::selectDocument,
                            onToggleBookmark = viewModel::toggleBookmark,
                            onDeleteDoc = viewModel::deleteDocument,
                            onImportDocuments = viewModel::importDocuments,
                            onScanBooksFolder = viewModel::scanBooksFolder,
                            onScanAppStorage = viewModel::scanAppStorageForBooks,
                            onImportScannedBooks = viewModel::importScannedBooks,
                            onDismissScanSheet = viewModel::dismissScannedBooksSheet,
                            onInspectZimUri = viewModel::inspectZimUri,
                            onOpenZimPack = viewModel::openZimPackReader,
                            onBrowseDownloads = viewModel::openKnowledgeDownloads,
                            onSaveHighlight = viewModel::saveHighlight,
                            onDeleteHighlight = viewModel::deleteHighlight,
                            onUpdateProgress = viewModel::updateReadProgress,
                            onSendPassageToAsk = viewModel::sendPassageToAsk,
                            connectedPeer = connectedPeer,
                            remoteSharedDocs = remoteSharedDocs,
                            remoteSharedPacks = remoteSharedPacks,
                            savingRemoteZimId = savingRemoteZimId,
                            remoteZimDownloadPct = remoteZimDownloadPct,
                            onOpenRemoteDoc = viewModel::openRemoteSharedDoc,
                            onSaveRemoteDoc = viewModel::saveRemoteDocToLibrary,
                            onOpenRemoteZimPack = viewModel::openRemoteZimPack,
                            onSaveRemoteZimPack = viewModel::downloadRemoteZimPack,
                            onDisconnectPeer = viewModel::disconnectPeerServer,
                            ttsState = ttsState,
                            onSpeakText = viewModel::speakText,
                            onAskAboutContext = viewModel::askAboutContext,
                            guideLanguageCode = guideLanguageCode,
                            onSelectGuideLanguage = viewModel::setGuideLanguage,
                            onPdfFullscreenChange = { isPdfFullscreen = it },
                            hardware = hardware,
                            benchmarks = benchmarks,
                            loadedModel = governorState.loadedModel,
                            isBenchmarkBusy = isBusy,
                            onRefreshHardware = viewModel::refreshHardware,
                            onRunBenchmarks = viewModel::runMicroBenchmarks,
                            onRunLlmThreadBenchmark = viewModel::runLlmThreadBenchmark,
                            onBrowseAiModels = viewModel::openModelDownloads
                        )
                        NomadTab.MAP -> MapScreen(
                            pins = pins,
                            tracks = tracks,
                            selectedPinId = selectedPinId,
                            selectedTrackId = selectedTrackId,
                            gpsFix = gpsFix,
                            gpsLocation = gpsLocation,
                            trackRecording = trackRecording,
                            navigationTarget = navigationTarget,
                            darkTheme = darkTheme,
                            onSelectPin = viewModel::selectPin,
                            onSavePin = viewModel::savePin,
                            onDeletePin = viewModel::deletePin,
                            onSelectTrack = viewModel::selectTrack,
                            onDeleteTrack = viewModel::deleteTrack,
                            onStartLiveGps = viewModel::startLiveGpsUpdates,
                            onStopLiveGpsIfIdle = viewModel::stopLiveGpsIfIdle,
                            onStartTrackRecording = viewModel::startTrackRecording,
                            onTogglePauseTrackRecording = viewModel::togglePauseTrackRecording,
                            onDiscardTrackRecording = viewModel::discardTrackRecording,
                            onSaveActiveTrack = viewModel::saveActiveTrack,
                            onStartNavigation = viewModel::startNavigation,
                            onStopNavigation = viewModel::stopNavigation,
                            onNotify = viewModel::notifyMessage,
                            headerSearchQuery = mapSearchQuery,
                            headerSearchSubmitNonce = mapSearchSubmitNonce,
                            onHeaderSearchQueryChange = { mapSearchQuery = it },
                            onHeaderSearchSubmit = { mapSearchSubmitNonce++ },
                            onClearHeaderSearch = { mapSearchQuery = "" },
                            autoRecordNavTrack = autoRecordNavTrack,
                            onSetAutoRecordNavTrack = viewModel::setAutoRecordNavTrack,
                            onImportMapData = viewModel::importMapData,
                            onOpenFieldToolkit = { tool ->
                                fieldToolkitInitialTool = tool
                                showFieldToolkit = true
                            },
                            nightVisionEnabled = nightVisionEnabled,
                            expeditionPowerModeEnabled = expeditionPowerModeEnabled,
                            onToggleNightVision = viewModel::setNightVisionEnabled,
                            onToggleExpeditionPowerMode = viewModel::setExpeditionPowerModeEnabled,
                            isInPipMode = isInPipMode,
                            isMapChromeHidden = isMapChromeHidden && !isInPipMode,
                            showMapChromeToggleArrow = selectedTab == NomadTab.MAP && !isInPipMode && !isImeVisible,
                            onToggleMapChromeHidden = { isMapChromeHidden = !isMapChromeHidden },
                            isLockscreenMode = isDeviceLocked && (navigationTarget != null),
                            voiceGuidanceEnabled = mapVoiceGuidanceEnabled,
                            autoRerouteEnabled = mapAutoRerouteEnabled,
                            pipAutoEnterEnabled = mapPipAutoEnterEnabled,
                            wakeOnTurnEnabled = mapWakeOnTurnEnabled,
                            showOfflineBorders = mapShowOfflineBordersEnabled,
                            weatherAutoCacheEnabled = mapWeatherAutoCacheEnabled,
                            weatherDataSource = weatherDataSource,
                            weatherCustomSourceUrl = weatherCustomSourceUrl,
                            customTileLayers = mapCustomTileLayers,
                            activeCustomLayerId = mapActiveCustomLayerId,
                            onToggleVoiceGuidance = viewModel::toggleMapVoiceGuidance,
                            onSetAutoRerouteEnabled = viewModel::setMapAutoRerouteEnabled,
                            onSetPipAutoEnterEnabled = viewModel::setMapPipAutoEnterEnabled,
                            onSetWakeOnTurnEnabled = viewModel::setMapWakeOnTurnEnabled,
                            onSetShowOfflineBorders = viewModel::setMapShowOfflineBordersEnabled,
                            onSetWeatherAutoCacheEnabled = viewModel::setMapWeatherAutoCacheEnabled,
                            onSaveCustomTileLayer = viewModel::saveCustomTileLayer,
                            onDeleteCustomTileLayer = viewModel::deleteCustomTileLayer,
                            onSelectCustomTileLayer = viewModel::selectCustomTileLayer,
                            onSpeakNavCue = viewModel::speakNavCue,
                            onUpdateLiveNavSnapshot = viewModel::updateLiveNavSnapshot,
                            onTriggerWakeTurn = viewModel::triggerWakeScreenForTurn,
                            onRequestEnterPip = onRequestEnterPip,
                            pendingMapLink = pendingMapLink,
                            onConsumePendingMapLink = onConsumePendingMapLink,
                            pendingOpenExpandedWeatherNonce = pendingOpenExpandedWeatherNonce,
                            onConsumePendingOpenExpandedWeather = { pendingOpenExpandedWeatherNonce = 0L }
                        )
                        NomadTab.TOOLKIT -> FieldToolkitPanel(
                            searchQuery = toolkitSearchQuery,
                            gpsLocation = gpsLocation,
                            gpsFix = gpsFix,
                            onDropPin = viewModel::dropCoordinatePin,
                            deps = toolkitDeps,
                            showHeaderChrome = false,
                            onCameraFullscreenChange = { isCameraFullscreen = it }
                        )
                        NomadTab.PACKS -> PacksScreen(
                            packs = packs,
                            hardware = hardware,
                            packBytesUsed = packBytesUsed,
                            loadedModel = governorState.loadedModel,
                            roadmapTasks = roadmapTasks,
                            benchmarks = benchmarks,
                            isBusy = isBusy,
                            kiwixCatalog = kiwixCatalog,
                            kiwixLoading = kiwixLoading,
                            kiwixError = kiwixError,
                            kolibriCatalog = kolibriCatalog,
                            kolibriLoading = kolibriLoading,
                            kolibriError = kolibriError,
                            activeDownloadId = activeDownloadId,
                            activeDownloadProgress = activeDownloadProgress,
                            activeDownloadLabel = activeDownloadLabel,
                            downloadError = downloadError,
                            lastSavedPackName = lastSavedPackName,
                            wikiResults = wikiResults,
                            wikiLoading = wikiLoading,
                            hfModels = hfModels,
                            hfLoading = hfLoading,
                            hfError = hfError,
                            hfEmbedModels = hfEmbedModels,
                            hfEmbedLoading = hfEmbedLoading,
                            hfEmbedError = hfEmbedError,
                            selectedHfRepoId = selectedHfRepoId,
                            hfFiles = hfFiles,
                            hfFilesLoading = hfFilesLoading,
                            onLoadKiwixCatalog = viewModel::loadKiwixCatalog,
                            onLoadMoreKiwix = viewModel::loadMoreKiwixCatalog,
                            onDownloadKiwixEntry = viewModel::downloadKiwixEntry,
                            onLoadKolibriCatalog = viewModel::loadKolibriCatalog,
                            onDownloadKolibriChannel = viewModel::downloadKolibriChannel,
                            onCancelDownload = viewModel::cancelActiveDownload,
                            onDismissDownloadError = viewModel::dismissDownloadError,
                            onDismissLastSavedPack = viewModel::dismissLastSavedPack,
                            onClearPartialDownloads = viewModel::clearPartialDownloads,
                            onSearchWikipedia = { q -> viewModel.searchLiveWikipedia(q) },
                            onSaveWikiArticle = { title -> viewModel.saveWikipediaOffline(title) },
                            onLoadHfModels = viewModel::loadHfModels,
                            onLoadHfEmbedModels = viewModel::loadHfEmbeddingModels,
                            onToggleHfRepo = viewModel::toggleHfRepoFiles,
                            onDownloadHfGguf = viewModel::downloadHfGguf,
                            onImportPack = viewModel::importPack,
                            onExportPack = viewModel::exportPackToUri,
                            onReverifyPack = viewModel::reverifyPack,
                            onInspectZimPack = viewModel::openZimPackReader,
                            onInspectGgufPack = viewModel::inspectGgufPack,
                            onLoadGgufPack = viewModel::loadGgufPack,
                            onUnloadGgufModel = viewModel::unloadGgufModel,
                            onRemovePack = viewModel::removePack,
                            onRefreshHardware = viewModel::refreshHardware,
                            onRunBenchmarks = viewModel::runMicroBenchmarks,
                            onToggleRoadmapTask = viewModel::toggleRoadmapTask,
                            offlineLlmProfile = offlineLlmProfile,
                            onSelectOfflineLlmProfile = viewModel::selectOfflineLlmProfile,
                            onRunLlmThreadBenchmark = viewModel::runLlmThreadBenchmark,
                            storageVolumes = storageVolumes,
                            selectedVolumeId = selectedVolumeId,
                            customSafTreeUri = customSafTreeUri,
                            onSelectStorageVolume = viewModel::selectStorageVolume,
                            onSelectCustomSafFolder = viewModel::setCustomSafFolder,
                            openModelsNonce = openModelsNonce,
                            externalSearchQuery = storeSearchQuery,
                            externalSearchSubmitNonce = storeSearchSubmitNonce,
                            onExternalSearchQueryChange = { storeSearchQuery = it },
                            openStorageNonce = storeOpenStorageNonce,
                            openVaultNonce = storeOpenVaultNonce,
                            openWikiNonce = storeOpenWikiNonce,
                            openHardwareNonce = storeOpenHardwareNonce,
                            openRoadmapNonce = storeOpenRoadmapNonce,
                            openSourcesEvalNonce = storeOpenSourcesEvalNonce,
                            detectedStoreRegion = detectedStoreRegion,
                            storeLanguage = storeLanguage,
                            onSelectStoreLanguage = viewModel::setStoreLanguage,
                            researchResults = researchResults,
                            researchLoading = researchLoading,
                            researchWarnings = researchWarnings,
                            selectedResearchSource = selectedResearchSource,
                            researchDownloadId = researchDownloadId,
                            researchDownloadProgress = researchDownloadProgress,
                            researchDownloadLabel = researchDownloadLabel,
                            resolvingDoiId = resolvingDoiId,
                            onSearchResearch = { q, src -> viewModel.searchOpenResearch(q, src) },
                            onSelectResearchSource = viewModel::selectResearchSource,
                            onDownloadResearchPdf = viewModel::downloadResearchPdf,
                            onResolveUnpaywall = viewModel::resolveUnpaywallForPaper,
                            docs = docs,
                            openFilterNonce = storeOpenFilterNonce,
                            onOpenDoc = { doc ->
                                viewModel.selectDocument(doc.id)
                                viewModel.selectTab(NomadTab.LIBRARY)
                            },
                            onDeleteDoc = viewModel::deleteDocument,
                            onActiveFilterCountChange = { storeActiveFilterCount = it },
                            lastRepoSyncMs = lastRepoSyncMs,
                            onRefreshRepositories = viewModel::refreshAllStoreRepositories
                        )
                    }
                }
                }
            }
        }
        }

    if (showSettingsScreen && !showAboutScreen && !showWidgetsScreen) {
        SettingsScreen(
            darkTheme = darkTheme,
            appLanguageFollowSystem = appLanguageFollowSystem,
            appLanguageCode = appLanguageCode,
            onSetAppLanguageFollowSystem = viewModel::setAppLanguageFollowSystem,
            onSelectAppLanguage = viewModel::setAppLanguage,
            measurementUnit = measurementUnit,
            weatherUnit = weatherUnit,
            weatherDataSource = weatherDataSource,
            weatherCustomSourceUrl = weatherCustomSourceUrl,
            weatherAutoCacheEnabled = mapWeatherAutoCacheEnabled,
            weatherCacheGpsLocation = gpsLocation,
            autoRecordNavTrack = autoRecordNavTrack,
            voiceGuidanceEnabled = mapVoiceGuidanceEnabled,
            autoRerouteEnabled = mapAutoRerouteEnabled,
            pipAutoEnterEnabled = mapPipAutoEnterEnabled,
            wakeOnTurnEnabled = mapWakeOnTurnEnabled,
            offlineLlmProfile = offlineLlmProfile,
            aiMaxMode = aiMaxMode,
            hasDndAccess = hasDndAccess,
            notificationsAllowed = notificationsAllowed,
            onRequestNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !NomadNotifications.hasNotificationPermission(context)
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    NomadNotifications.openNotificationSettings(context)
                }
            },
            hardware = hardware,
            packBytesUsed = packBytesUsed,
            volumes = storageVolumes,
            selectedVolumeId = selectedVolumeId,
            customSafTreeUri = customSafTreeUri,
            installedPackCount = installedPackCount,
            onToggleTheme = viewModel::toggleTheme,
            onSelectMeasurementUnit = viewModel::selectMeasurementUnit,
            onSelectWeatherUnit = viewModel::selectWeatherUnit,
            onSelectWeatherDataSource = viewModel::selectWeatherDataSource,
            onSaveWeatherCustomSourceUrl = viewModel::setWeatherCustomSourceUrl,
            onSetWeatherAutoCacheEnabled = viewModel::setMapWeatherAutoCacheEnabled,
            onSetAutoRecordNavTrack = viewModel::setAutoRecordNavTrack,
            onToggleVoiceGuidance = viewModel::toggleMapVoiceGuidance,
            onSetAutoRerouteEnabled = viewModel::setMapAutoRerouteEnabled,
            onSetPipAutoEnterEnabled = viewModel::setMapPipAutoEnterEnabled,
            onSetWakeOnTurnEnabled = viewModel::setMapWakeOnTurnEnabled,
            onSelectOfflineLlmProfile = viewModel::selectOfflineLlmProfile,
            onSetAiMaxMode = viewModel::setAiMaxMode,
            onSelectVolume = viewModel::selectStorageVolume,
            onSetCustomSafFolder = viewModel::setCustomSafFolder,
            onClearPartialDownloads = viewModel::clearPartialDownloads,
            onOpenGovernor = {
                viewModel.refreshHardware()
                showGovernorSheet = true
            },
            onOpenWidgets = {
                viewModel.refreshHardware()
                widgetsInitialQr = false
                showWidgetsScreen = true
            },
            onOpenAbout = { showAboutScreen = true },
            onBack = { showSettingsScreen = false },
            serverConfig = serverConfig,
            serverStatus = serverStatus,
            onSaveServerSettings = viewModel::updateFieldServerSettings,
            onClearServerPassword = viewModel::clearFieldServerPassword,
            onToggleServer = viewModel::toggleFieldServer,
            onExportBackup = viewModel::exportFullBackup,
            onPickRestoreBackup = viewModel::readAndInspectBackup,
            onConfirmRestoreBackup = viewModel::confirmRestoreBackup
        )
    }

    if (showWidgetsScreen) {
        WidgetsHubScreen(
            snapshot = widgetSnapshot,
            pins = pins,
            docs = docs,
            packs = packs,
            initialShowQrDialog = widgetsInitialQr,
            onBack = {
                showWidgetsScreen = false
                widgetsInitialQr = false
            },
            onOpenWidgetTarget = { type ->
                showWidgetsScreen = false
                when (type) {
                    WidgetType.WEATHER_ALERTS -> {
                        viewModel.selectTab(NomadTab.MAP)
                        pendingOpenExpandedWeatherNonce++
                    }
                    WidgetType.NAVIGATION_MAP -> viewModel.selectTab(NomadTab.MAP)
                    WidgetType.AI_RAM_STATUS -> viewModel.selectTab(NomadTab.ASK)
                    WidgetType.LIBRARY_DOWNLOADS -> {
                        if (activeDownloadProgress > 0f && activeDownloadProgress < 1f) {
                            viewModel.selectTab(NomadTab.PACKS)
                        } else {
                            viewModel.selectTab(NomadTab.LIBRARY)
                        }
                    }
                    WidgetType.FIELD_TOOLS_SOS -> viewModel.selectTab(NomadTab.TOOLKIT)
                    WidgetType.LAN_SERVER_QR -> Unit
                }
            },
            onToggleServer = {
                viewModel.toggleFieldServer()
                widgetRefreshNonce++
            },
            onOpenFieldTool = { toolId ->
                showWidgetsScreen = false
                viewModel.selectTab(NomadTab.TOOLKIT)
                fieldToolkitInitialTool = toolId
                if (toolId != null) showFieldToolkit = true
            },
            onRefreshSnapshot = {
                viewModel.refreshHardware()
                widgetRefreshNonce++
            },
            onNotify = viewModel::notifyMessage
        )
    }

    if (showAboutScreen) {
        AboutScreen(
            onBack = { showAboutScreen = false }
        )
    }

    if (showGovernorSheet) {
        GovernorBottomSheet(
            governorState = governorState,
            hardware = hardware,
            onUnloadAll = {
                viewModel.unloadAllEngines()
                showGovernorSheet = false
            },
            onDismiss = { showGovernorSheet = false }
        )
    }

    activeZimPack?.let { zimPack ->
        val path = zimPack.localFilePath
        if (!path.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                ZimReaderScreen(
                    packTitle = zimPack.name,
                    zimFilePath = path,
                    isDark = darkTheme,
                    onClose = viewModel::closeZimPackReader,
                    onShowHeaderInfo = viewModel::showZimHeaderInfo,
                    onSaveArticleText = { title, body ->
                        viewModel.saveZimArticleToNotes(title, body, zimPack.name)
                    },
                    ttsState = ttsState,
                    onSpeakArticle = viewModel::speakText,
                    onAskAboutArticle = viewModel::askAboutContext,
                    modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
                    initialArticleEntryIndex = activeZimTarget?.first,
                    initialArticlePath = activeZimTarget?.second
                )
            }
        }
    }

    activeKolibriPack?.let { kolibriPack ->
        val path = kolibriPack.localFilePath
        if (!path.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                KolibriReaderScreen(
                    packTitle = kolibriPack.name,
                    dbFilePath = path,
                    onClose = viewModel::closeKolibriPackReader,
                    onOpenDocumentFile = viewModel::openKolibriLocalDocument,
                    modifier = Modifier.statusBarsPadding().navigationBarsPadding()
                )
            }
        }
    }

    inspectedZim?.let { zimInfo ->
        ZimInspectorDialog(
            info = zimInfo,
            onDismiss = viewModel::clearInspectedZim
        )
    }

    inspectedGguf?.let { ggufInfo ->
        GgufInspectorDialog(
            info = ggufInfo,
            onDismiss = viewModel::clearInspectedGguf
        )
    }

    if (showConnectServerSheet) {
        FieldServerConnectSheet(
            discoveredPeers = discoveredPeers,
            connectedServer = connectedPeer,
            isConnecting = isConnectingPeer,
            errorText = peerError,
            onStartDiscovery = viewModel::startLanDiscovery,
            onStopDiscovery = viewModel::stopLanDiscovery,
            onConnect = viewModel::connectToPeerServer,
            onDisconnect = viewModel::disconnectPeerServer,
            onRefreshRemote = viewModel::refreshRemoteLibrary,
            onUploadLocalUri = viewModel::pushLocalUriToPeerServer,
            onDismiss = { showConnectServerSheet = false }
        )
    }

    activeRemoteDoc?.let { detail ->
        RemoteDocReaderDialog(
            detail = detail,
            isSaving = savingRemoteDoc,
            onSaveToDevice = viewModel::saveActiveRemoteDocToLibrary,
            onDismiss = viewModel::dismissRemoteDoc
        )
    }

    activeRemoteZimPack?.let { pack ->
        connectedPeer?.let { server ->
            RemoteZimBrowserDialog(
                server = server,
                pack = pack,
                info = remoteZimInfo,
                articles = remoteZimArticles,
                isLoading = remoteZimLoading,
                isSaving = savingRemoteZimId == pack.id,
                downloadProgressPct = remoteZimDownloadPct,
                onSearchArticles = viewModel::searchRemoteZim,
                onSaveOffline = { viewModel.downloadRemoteZimPack(pack) },
                onDismiss = viewModel::dismissRemoteZimPack
            )
        }
    }

    if (showFieldToolkit) {
        FieldToolkitDialog(
            initialTool = fieldToolkitInitialTool,
            gpsLocation = gpsLocation,
            gpsFix = gpsFix,
            onDropPin = viewModel::dropCoordinatePin,
            deps = toolkitDeps,
            onDismiss = {
                showFieldToolkit = false
                fieldToolkitInitialTool = null
            }
        )
    }

    if (showGamesDialog) {
        GamesDialog(
            onDismiss = { showGamesDialog = false }
        )
    }

    lowModelLoadedAlert?.let { alertModel ->
        val matchedPack = remember(packs, alertModel.packId) {
            packs.firstOrNull { it.id == alertModel.packId }
        }
        val assess = remember(alertModel, matchedPack) {
            ModelCapabilityAdvisor.assess(
                name = alertModel.name,
                repoOrPath = matchedPack?.localFilePath ?: matchedPack?.sourceKey.orEmpty(),
                fileSizeMb = matchedPack?.sizeMb ?: 0,
                contextSize = alertModel.contextSize
            )
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissLowModelLoadedAlert,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = com.example.ui.theme.NomadTheme.colors.warn
                )
            },
            title = {
                Text(
                    text = s.lowModelAlertTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = assess.buildLoadAlertMessage(s, alertModel.name),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::dismissLowModelLoadedAlert,
                    modifier = Modifier.testTag("low_model_alert_understand_button")
                ) {
                    Text(s.iUnderstand)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.selectAskMode(AskEngineMode.LOCAL_BM25)
                        viewModel.dismissLowModelLoadedAlert()
                    },
                    modifier = Modifier.testTag("low_model_alert_switch_search_button")
                ) {
                    Text(s.switchToLibrarySearch)
                }
            }
        )
    }

    if (nightVisionEnabled) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x4D5C0000))
        )
    }
    }
}
