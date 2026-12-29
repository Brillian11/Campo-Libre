package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.CustomTileLayer
import com.example.core.GeoMath
import com.example.core.GpsFix
import com.example.core.HazardCategory
import com.example.core.LiveNavigationSnapshot
import com.example.core.MapStyleMode
import com.example.core.NavigationTarget
import com.example.core.PinMarkerHelper
import com.example.core.RouteState
import com.example.core.TempSearchPin
import com.example.core.TrackRecordingState
import com.example.core.WeatherCacheStatus
import com.example.core.WeatherCacheStore
import com.example.core.WeatherDataSource
import com.example.core.WeatherOverlayMode
import java.util.Locale
import com.example.data.db.FieldPinEntity
import com.example.data.db.FieldTrackEntity
import com.example.ui.components.FieldToolId
import com.example.ui.components.MapCrosshairOverlay
import com.example.ui.components.MapInlineStatus
import com.example.ui.components.MapInlineStatusKind
import com.example.ui.components.OfflineAreaSelectorOverlay
import com.example.ui.components.OfflineMapEstimator
import com.example.ui.components.OfflineMapLayer
import com.example.ui.components.WindParticlesOverlay
import com.example.ui.theme.LocalMeasurementUnit
import com.example.ui.theme.LocalWeatherUnit
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/**
 * Full-view offline-first topographic & vector map powered by MapLibre Native 13.x:
 * - Dark / Street (OpenFreeMap) / Topo (OpenTopoMap SRTM contours & hillshading)
 * - Live GPS blue spot + accuracy halo + altitude readout
 * - Jungle/remote GPS track recording with elevation gain, steps & Room persistence
 * - Long-press or FAB waypoint pinning
 * - GPX 1.1 sharing via Android Share Sheet (Bluetooth & Wi-Fi Quick Share)
 * - Direct off-grid navigation banner with distance, bearing, walking time & steps
 */
@Composable
fun MapScreen(
    pins: List<FieldPinEntity>,
    tracks: List<FieldTrackEntity>,
    selectedPinId: Long?,
    selectedTrackId: Long?,
    gpsFix: GpsFix?,
    gpsLocation: Pair<Double, Double>?,
    trackRecording: TrackRecordingState,
    navigationTarget: NavigationTarget?,
    darkTheme: Boolean,
    onSelectPin: (Long?) -> Unit,
    onSavePin: (FieldPinEntity) -> Unit,
    onDeletePin: (FieldPinEntity) -> Unit,
    onSelectTrack: (Long?) -> Unit,
    onDeleteTrack: (FieldTrackEntity) -> Unit,
    onStartLiveGps: (Boolean) -> Boolean,
    onStopLiveGpsIfIdle: () -> Unit,
    onStartTrackRecording: () -> Unit,
    onTogglePauseTrackRecording: () -> Unit,
    onDiscardTrackRecording: () -> Unit,
    onSaveActiveTrack: (String) -> Unit,
    onStartNavigation: (NavigationTarget) -> Unit,
    onStopNavigation: () -> Unit,
    onNotify: (String) -> Unit,
    headerSearchQuery: String = "",
    headerSearchSubmitNonce: Int = 0,
    onHeaderSearchQueryChange: (String) -> Unit = {},
    onHeaderSearchSubmit: () -> Unit = {},
    onClearHeaderSearch: () -> Unit = {},
    autoRecordNavTrack: Boolean = false,
    onSetAutoRecordNavTrack: (Boolean) -> Unit = {},
    onImportMapData: (List<FieldPinEntity>, List<FieldTrackEntity>) -> Unit = { _, _ -> },
    onOpenFieldToolkit: (FieldToolId?) -> Unit = {},
    nightVisionEnabled: Boolean = false,
    expeditionPowerModeEnabled: Boolean = false,
    onToggleNightVision: (Boolean) -> Unit = {},
    onToggleExpeditionPowerMode: (Boolean) -> Unit = {},
    isInPipMode: Boolean = false,
    isMapChromeHidden: Boolean = false,
    showMapChromeToggleArrow: Boolean = false,
    onToggleMapChromeHidden: () -> Unit = {},
    isLockscreenMode: Boolean = false,
    voiceGuidanceEnabled: Boolean = true,
    autoRerouteEnabled: Boolean = true,
    pipAutoEnterEnabled: Boolean = true,
    wakeOnTurnEnabled: Boolean = true,
    showOfflineBorders: Boolean = true,
    weatherAutoCacheEnabled: Boolean = true,
    weatherDataSource: WeatherDataSource = WeatherDataSource.OPEN_METEO,
    weatherCustomSourceUrl: String = "",
    customTileLayers: List<CustomTileLayer> = emptyList(),
    activeCustomLayerId: String? = null,
    onToggleVoiceGuidance: () -> Unit = {},
    onSetAutoRerouteEnabled: (Boolean) -> Unit = {},
    onSetPipAutoEnterEnabled: (Boolean) -> Unit = {},
    onSetWakeOnTurnEnabled: (Boolean) -> Unit = {},
    onSetShowOfflineBorders: (Boolean) -> Unit = {},
    onSetWeatherAutoCacheEnabled: (Boolean) -> Unit = {},
    onSaveCustomTileLayer: (CustomTileLayer, Boolean) -> Unit = { _, _ -> },
    onDeleteCustomTileLayer: (String) -> Unit = {},
    onSelectCustomTileLayer: (String?) -> Unit = {},
    onSpeakNavCue: (String, Boolean) -> Unit = { _, _ -> },
    onUpdateLiveNavSnapshot: (LiveNavigationSnapshot) -> Unit = {},
    onTriggerWakeTurn: () -> Unit = {},
    onRequestEnterPip: () -> Unit = {},
    pendingMapLink: com.example.core.ParsedMapLink? = null,
    onConsumePendingMapLink: () -> Unit = {},
    pendingOpenExpandedWeatherNonce: Long = 0L,
    onConsumePendingOpenExpandedWeather: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    @Suppress("UNUSED_EXPRESSION") darkTheme
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val measurementUnit = LocalMeasurementUnit.current
    val weatherUnit = LocalWeatherUnit.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val state = rememberMapScreenState(
        context = context,
        scope = scope,
        density = density,
        gpsLocation = gpsLocation
    )
    val activeCustomLayer = remember(customTileLayers, activeCustomLayerId) {
        customTileLayers.firstOrNull { it.id == activeCustomLayerId } ?: customTileLayers.firstOrNull()
    }
    val selectedPin = remember(pins, selectedPinId) {
        pins.firstOrNull { it.id == selectedPinId }
    }
    val originLat = gpsFix?.latitude ?: state.cameraCenterLat
    val originLon = gpsFix?.longitude ?: state.cameraCenterLon
    val routeOriginLat = state.customOrigin?.latitude ?: originLat
    val routeOriginLon = state.customOrigin?.longitude ?: originLon
    val trackProgress = state.trackProgress(originLat, originLon)

    val previewSteps = remember(navigationTarget, routeOriginLat, routeOriginLon, state.routeState) {
        if (navigationTarget != null) state.buildPreviewSteps(navigationTarget, routeOriginLat, routeOriginLon)
        else emptyList()
    }
    val activePreviewManeuver = if (state.isPreviewingRoute && previewSteps.isNotEmpty()) {
        previewSteps[state.previewStepIndex.coerceIn(0, previewSteps.lastIndex)]
    } else null

    LaunchedEffect(navigationTarget?.latitude, navigationTarget?.longitude, navigationTarget?.name) {
        state.isPreviewingRoute = false
        state.previewStepIndex = 0
        if (navigationTarget != null) {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
        }
    }

    LaunchedEffect(pendingOpenExpandedWeatherNonce) {
        if (pendingOpenExpandedWeatherNonce > 0L) {
            state.weatherSheetInitialExpanded = true
            state.showWeatherSheet = true
            onConsumePendingOpenExpandedWeather()
        }
    }

    LaunchedEffect(state.isPreviewingRoute, state.previewStepIndex, activePreviewManeuver, state.mapRef) {
        val m = activePreviewManeuver ?: return@LaunchedEffect
        val map = state.mapRef ?: return@LaunchedEffect
        state.isFollowingCamera = false
        val maxZoom = state.styleMode.maxResolutionZoom(activeCustomLayer?.maxZoom)
        val targetZoom = (if (state.routeState is RouteState.Ready) 15.5 else 4.5).coerceAtMost(maxZoom)
        map.animateCamera(
            CameraUpdateFactory.newLatLngZoom(LatLng(m.lat, m.lon), targetZoom),
            650
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(6)
    ) { uris ->
        val target = state.photoTargetPin ?: return@rememberLauncherForActivityResult
        state.photoTargetPin = null
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val savedPaths = withContext(Dispatchers.IO) {
                uris.mapNotNull { PinMarkerHelper.copyUriToPinPhoto(context, it) }
            }
            if (savedPaths.isNotEmpty()) {
                val existing = PinMarkerHelper.deserializePhotos(target.photoUrisJson)
                val updated = existing + savedPaths
                onSavePin(target.copy(photoUrisJson = PinMarkerHelper.serializePhotos(updated)))
                onNotify("Added ${savedPaths.size} photo${if (savedPaths.size == 1) "" else "s"} to ${target.name}")
            } else {
                onNotify("Could not attach selected photos")
            }
        }
    }

    val importMapLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Could not read file")
                }.mapCatching { text ->
                    GeoMath.importBackupOrGpx(text).getOrThrow()
                }
            }
            parsed.onSuccess { (impPins, impTracks) ->
                onImportMapData(impPins, impTracks)
                state.showItemsSheet = false
            }.onFailure { err ->
                onNotify("Import failed: ${err.message ?: "invalid file"}")
            }
        }
    }

    val exportMapLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val snapshotPins = pins
        val snapshotTracks = tracks
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val json = GeoMath.exportBackupJson(snapshotPins, snapshotTracks)
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                        it.write(json)
                    } ?: error("Cannot open destination")
                }
            }
            ok.onSuccess {
                onNotify("Exported ${snapshotPins.size} pins & ${snapshotTracks.size} tracks")
            }.onFailure { err ->
                onNotify("Export failed: ${err.message ?: "unknown error"}")
            }
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onStartLiveGps(true)
            when {
                state.pendingStartActiveNav -> {
                    state.pendingStartActiveNav = false
                    state.enterActiveNavigationNow(
                        navigationTarget = navigationTarget,
                        originLat = originLat,
                        originLon = originLon,
                        gpsFix = gpsFix,
                        trackProgress = trackProgress,
                        recordNavOnStart = autoRecordNavTrack,
                        trackRecording = trackRecording,
                        onStartLiveGps = onStartLiveGps,
                        onStartTrackRecording = onStartTrackRecording,
                        onNotify = onNotify
                    )
                }
                state.pendingStartRecording -> {
                    state.pendingStartRecording = false
                    onStartTrackRecording()
                }
                else -> state.pendingCenterOnGps = true
            }
        } else {
            val startWithoutGps = state.pendingStartActiveNav
            state.pendingStartActiveNav = false
            state.pendingStartRecording = false
            state.pendingCenterOnGps = false
            if (startWithoutGps) {
                state.enterActiveNavigationNow(
                    navigationTarget = navigationTarget,
                    originLat = originLat,
                    originLon = originLon,
                    gpsFix = gpsFix,
                    trackProgress = trackProgress,
                    recordNavOnStart = autoRecordNavTrack,
                    trackRecording = trackRecording,
                    onStartLiveGps = onStartLiveGps,
                    onStartTrackRecording = onStartTrackRecording,
                    onNotify = onNotify
                )
            }
            onNotify("Location denied — saved offline areas & pins still work")
        }
    }

    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(null) }
    }

    val recommendDarkMap = (trackRecording.isRecording || state.isNavigatingActive) &&
        state.isNightHour &&
        state.styleMode != MapStyleMode.DARK
    val showNightDarkBanner = recommendDarkMap &&
        !state.nightDarkPromptDismissed &&
        !state.rulerModeEnabled &&
        !state.isSelectingOfflineArea

    BackHandler(enabled = state.showFiresWindow) { state.showFiresWindow = false }
    BackHandler(enabled = state.showTropicalWindow && !state.showFiresWindow) { state.showTropicalWindow = false }
    BackHandler(enabled = state.overlaysWindowExpanded && !state.showFiresWindow && !state.showTropicalWindow) { state.overlaysWindowExpanded = false }
    BackHandler(enabled = state.rulerModeEnabled && !state.overlaysWindowExpanded) { state.rulerModeEnabled = false }
    BackHandler(enabled = state.pinnedWeatherSpot != null && !state.rulerModeEnabled && !state.overlaysWindowExpanded) { state.pinnedWeatherSpot = null }
    BackHandler(enabled = state.isSelectingOfflineArea) { state.isSelectingOfflineArea = false }
    BackHandler(enabled = state.isPreviewingRoute && !state.isSelectingOfflineArea) { state.isPreviewingRoute = false }
    BackHandler(enabled = state.isNavigatingActive && !state.isSelectingOfflineArea) {
        state.exitActiveNavigation(
            promptSaveIfRecording = true,
            isRecording = trackRecording.isRecording,
            gpsFix = gpsFix,
            voiceGuidanceEnabled = voiceGuidanceEnabled,
            onUpdateLiveNavSnapshot = onUpdateLiveNavSnapshot
        )
    }

    MapCompassSensorEffect(
        lifecycleOwner = lifecycleOwner,
        context = context,
        onHeadingUpdate = { state.deviceHeadingDeg = it }
    )

    MapWeatherEffects(
        state = state,
        gpsFix = gpsFix,
        weatherAutoCacheEnabled = weatherAutoCacheEnabled,
        weatherDataSource = weatherDataSource,
        weatherCustomSourceUrl = weatherCustomSourceUrl,
        isInPipMode = isInPipMode,
        weatherUnit = weatherUnit,
        onNotify = onNotify
    )

    MapNavigationAndLayerEffects(
        state = state,
        lifecycleOwner = lifecycleOwner,
        mapView = mapView,
        activeCustomLayer = activeCustomLayer,
        navigationTarget = navigationTarget,
        gpsFix = gpsFix,
        originLat = originLat,
        originLon = originLon,
        routeOriginLat = routeOriginLat,
        routeOriginLon = routeOriginLon,
        trackProgress = trackProgress,
        autoRerouteEnabled = autoRerouteEnabled,
        voiceGuidanceEnabled = voiceGuidanceEnabled,
        measurementUnit = measurementUnit,
        weatherUnit = weatherUnit,
        trackRecording = trackRecording,
        selectedPinId = selectedPinId,
        pins = pins,
        tracks = tracks,
        selectedTrackId = selectedTrackId,
        showOfflineBorders = showOfflineBorders,
        isInPipMode = isInPipMode,
        onStartLiveGps = onStartLiveGps,
        onStopLiveGpsIfIdle = onStopLiveGpsIfIdle,
        onUpdateLiveNavSnapshot = onUpdateLiveNavSnapshot,
        onSpeakNavCue = onSpeakNavCue,
        onTriggerWakeTurn = onTriggerWakeTurn,
        onNotify = onNotify
    )

    val syncLayersForMap: (MapLibreMap) -> Unit = { map ->
        syncAllMapLayers(
            map = map,
            syncCache = state.layerSyncCache,
            bitmaps = state.layerBitmaps,
            density = state.density,
            isInPipMode = isInPipMode,
            showOfflineBorders = showOfflineBorders,
            isSelectingOfflineArea = state.isSelectingOfflineArea,
            savedRegions = state.savedRegions,
            selectedOfflineLayers = state.selectedOfflineLayers,
            styleMode = state.styleMode,
            followTrack = state.followTrack,
            trackProgress = trackProgress,
            activeFollowPoints = state.activeFollowPoints,
            originLat = originLat,
            originLon = originLon,
            showSavedTracksLayer = state.showSavedTracksLayer,
            selectedTrackId = selectedTrackId,
            tracks = tracks,
            trackRecording = trackRecording,
            gpsFix = gpsFix,
            routeProfile = state.routeProfile,
            routeState = state.routeState,
            navigationTarget = navigationTarget,
            routeOriginLat = routeOriginLat,
            routeOriginLon = routeOriginLon,
            customOrigin = state.customOrigin,
            showPinsLayer = state.showPinsLayer,
            pins = pins,
            isNavigatingActive = state.isNavigatingActive,
            deviceHeadingDeg = state.deviceHeadingDeg,
            computeNavBearing = { lat, lon -> state.computeNavBearing(lat, lon, gpsFix, navigationTarget, trackProgress) },
            tempSearchPin = state.tempSearchPin,
            rulerSnapshot = state.rulerPoints.toList(),
            measurementUnit = measurementUnit,
            weatherPayload = state.weatherPayload,
            weatherOverlayMode = state.weatherOverlayMode,
            weatherHourOffset = state.weatherHourOffset,
            weatherRasterOverlay = state.weatherRasterOverlay,
            cloudsRasterOverlay = state.cloudsRasterOverlay,
            weatherGridGeoJson = state.weatherGridGeoJson,
            pinnedWeatherSpot = state.pinnedWeatherSpot,
            showWildfiresLayer = state.showWildfiresLayer,
            showCyclonesLayer = state.showCyclonesLayer,
            showLabelsOverlay = state.showLabelsOverlay,
            showValuesOverlay = state.showValuesOverlay,
            showNightBoundaryOverlay = state.showNightBoundaryOverlay,
            showCoordinateGridOverlay = state.showCoordinateGridOverlay,
            cameraCenterLat = state.cameraCenterLat,
            cameraCenterLon = state.cameraCenterLon,
            cameraZoomLive = state.cameraZoomLive,
            mapPoiItems = state.mapPoiItems,
            trafficSnapshot = state.trafficSnapshot,
            placeBorderGeoJson = state.activePlaceBorderGeoJson
        )
    }

    LaunchedEffect(pendingMapLink, state.mapRef) {
        val link = pendingMapLink ?: return@LaunchedEffect
        val maxZoom = state.styleMode.maxResolutionZoom(activeCustomLayer?.maxZoom)
        val resolved = com.example.core.OnlinePlaceGeocoder.resolveMapLinkPin(
            parsed = link,
            biasLat = state.cameraCenterLat,
            biasLon = state.cameraCenterLon
        )
        if (resolved != null) {
            state.isFollowingCamera = false
            onSelectPin(null)
            if (!link.startNavigation) {
                state.tempSearchPin = resolved
            } else {
                onStartNavigation(
                    NavigationTarget(
                        name = resolved.name,
                        latitude = resolved.latitude,
                        longitude = resolved.longitude,
                        subtitle = resolved.subtitle
                    )
                )
            }
            if (com.example.core.OnlinePlaceGeocoder.isBorderAreaPlace(resolved.category) && resolved.bounds != null) {
                state.fitCameraToPlaceBounds(
                    bounds = resolved.bounds,
                    fallbackLat = resolved.latitude,
                    fallbackLon = resolved.longitude,
                    fallbackZoom = resolved.recommendedZoom,
                    maxZoom = maxZoom,
                    durationMs = 650
                )
            } else {
                state.mapRef?.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(resolved.latitude, resolved.longitude),
                        resolved.recommendedZoom.coerceAtMost(maxZoom)
                    ),
                    650
                )
            }
            onNotify("Opened ${resolved.name}")
            onConsumePendingMapLink()
        } else if (!link.searchQuery.isNullOrBlank()) {
            onNotify("No place match on map for \"${link.searchQuery}\"")
            onConsumePendingMapLink()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { state.mapContainerSize = it }
    ) {
        MapLibreNativeView(
            state = state,
            mapView = mapView,
            activeCustomLayer = activeCustomLayer,
            gpsFix = gpsFix,
            onSelectPin = onSelectPin,
            onSyncLayers = syncLayersForMap,
            onNotify = onNotify,
            modifier = Modifier.fillMaxSize()
        )

        if (!isInPipMode && state.windAnimationEnabled && !expeditionPowerModeEnabled) {
            WindParticlesOverlay(
                map = state.mapRef,
                payload = state.weatherPayload,
                hourOffset = state.weatherHourOffset,
                cameraNonce = state.cameraMoveNonce + state.cameraTick,
                cameraBearingDeg = state.cameraBearing
            )
        }

        if (!isInPipMode && state.showCrosshairOverlay && !state.isSelectingOfflineArea) {
            MapCrosshairOverlay(
                centerLat = state.cameraCenterLat,
                centerLon = state.cameraCenterLon
            )
        }

        // Collapse/restore handle rendered above the map canvas but strictly behind all bottom info cards/overlays.
        AnimatedVisibility(
            visible = showMapChromeToggleArrow,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .let { if (isMapChromeHidden) it.navigationBarsPadding() else it }
        ) {
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .width(68.dp)
                    .height(48.dp)
                    .clickable(onClick = onToggleMapChromeHidden)
                    .testTag("map_chrome_toggle_arrow")
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    ),
                    shadowElevation = 0.dp
                ) {
                    Icon(
                        imageVector = if (isMapChromeHidden) Icons.Rounded.KeyboardArrowUp
                        else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (isMapChromeHidden) "Show header and navigation bar"
                        else "Hide header and navigation bar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 2.dp)
                            .size(16.dp)
                    )
                }
            }
        }

        when {
            isInPipMode -> {
                MapPipOverlay(
                    state = state,
                    navigationTarget = navigationTarget,
                    originLat = originLat,
                    originLon = originLon,
                    trackProgress = trackProgress,
                    voiceGuidanceEnabled = voiceGuidanceEnabled
                )
            }
            state.isSelectingOfflineArea -> {
                OfflineAreaSelectorOverlay(
                    areaName = state.offlineAreaName,
                    onAreaNameChange = { state.offlineAreaName = it },
                    selectedLayers = state.selectedOfflineLayers,
                    onToggleLayer = { layer ->
                        state.selectedOfflineLayers = if (layer in state.selectedOfflineLayers) {
                            state.selectedOfflineLayers - layer
                        } else {
                            state.selectedOfflineLayers + layer
                        }
                    },
                    maxZoom = state.offlineMaxZoom,
                    onMaxZoomChange = { state.offlineMaxZoom = it },
                    estimatedTilesPerLayer = state.estimatedTilesPerLayer,
                    estimatedSizeMb = state.estimatedSizeMb,
                    versionDate = state.todayVersionDate,
                    isDownloading = state.downloadProgress >= 0f,
                    onFrameRectMeasured = { rect ->
                        if (state.selectionFrameRect != rect) {
                            state.selectionFrameRect = rect
                            state.cameraTick++
                        }
                    },
                    onDownload = { state.startSelectedAreaDownload(state.offlineAreaName, onNotify) },
                    onCancel = { state.isSelectingOfflineArea = false }
                )
            }
            state.isNavigatingActive && navigationTarget != null -> {
                MapActiveNavigationHud(
                    state = state,
                    navigationTarget = navigationTarget,
                    originLat = originLat,
                    originLon = originLon,
                    gpsFix = gpsFix,
                    trackProgress = trackProgress,
                    trackRecording = trackRecording,
                    isLockscreenMode = isLockscreenMode,
                    voiceGuidanceEnabled = voiceGuidanceEnabled,
                    locationLauncher = locationLauncher,
                    onToggleVoiceGuidance = onToggleVoiceGuidance,
                    onStartLiveGps = onStartLiveGps,
                    onStartTrackRecording = onStartTrackRecording,
                    onTogglePauseTrackRecording = onTogglePauseTrackRecording,
                    onRequestEnterPip = onRequestEnterPip,
                    onUpdateLiveNavSnapshot = onUpdateLiveNavSnapshot,
                    onNotify = onNotify
                )
            }
            else -> {
                val beginActiveNavAction: () -> Unit = {
                    state.isPreviewingRoute = false
                    if (state.hasLocationPermission()) {
                        state.enterActiveNavigationNow(
                            navigationTarget = navigationTarget,
                            originLat = originLat,
                            originLon = originLon,
                            gpsFix = gpsFix,
                            trackProgress = trackProgress,
                            recordNavOnStart = autoRecordNavTrack,
                            trackRecording = trackRecording,
                            onStartLiveGps = onStartLiveGps,
                            onStartTrackRecording = onStartTrackRecording,
                            onNotify = onNotify
                        )
                    } else {
                        state.pendingStartActiveNav = true
                        locationLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }
                val stopNavFlowAction: () -> Unit = {
                    state.isPreviewingRoute = false
                    state.previewStepIndex = 0
                    state.isNavigatingActive = false
                    state.customOrigin = null
                    state.isPickingStartOnMap = false
                    state.navRecordedTrackName = null
                    onStopNavigation()
                }
                val currentMaxZoomTop = state.styleMode.maxResolutionZoom(activeCustomLayer?.maxZoom)
                val isMaxZoomReachedTop = !isInPipMode &&
                    !state.isSelectingOfflineArea &&
                    state.cameraZoomLive >= currentMaxZoomTop - 0.12
                val computedInlineStatus: MapInlineStatus? = when {
                    isInPipMode || state.isSelectingOfflineArea -> null
                    isMaxZoomReachedTop -> MapInlineStatus(
                        text = "${state.styleMode.label} max",
                        kind = MapInlineStatusKind.MAX_ZOOM,
                        badge = "Z${currentMaxZoomTop.toInt()}"
                    )
                    state.isLoadingTraffic -> MapInlineStatus(
                        text = "Traffic…",
                        kind = MapInlineStatusKind.LOADING_TRAFFIC
                    )
                    state.isLoadingMapPois -> MapInlineStatus(
                        text = "Places…",
                        kind = MapInlineStatusKind.LOADING_PLACES
                    )
                    state.trafficStatusHint != null -> MapInlineStatus(
                        text = state.trafficStatusHint.orEmpty(),
                        kind = MapInlineStatusKind.TRAFFIC_NOTICE
                    )
                    state.poiStatusHint != null -> MapInlineStatus(
                        text = state.poiStatusHint.orEmpty(),
                        kind = MapInlineStatusKind.PLACES_NOTICE
                    )
                    else -> null
                }
                MapTopChromeOverlay(
                    mapRef = state.mapRef,
                    headerSearchQuery = headerSearchQuery,
                    headerSearchSubmitNonce = headerSearchSubmitNonce,
                    pins = pins,
                    tracks = tracks,
                    selectedTrackId = selectedTrackId,
                    onlinePlaceHits = state.onlinePlaceHits,
                    isSearchingPlaces = state.isSearchingPlaces,
                    showNightDarkBanner = showNightDarkBanner,
                    styleMode = state.styleMode,
                    cameraBearing = state.cameraBearing,
                    downloadProgress = state.downloadProgress,
                    downloadStatusLabel = state.downloadStatusLabel,
                    trackRecording = trackRecording,
                    rulerModeEnabled = state.rulerModeEnabled,
                    rulerPointCount = state.rulerPoints.size,
                    rulerMetrics = state.rulerMetrics,
                    measurementUnit = measurementUnit,
                    navigationTarget = navigationTarget,
                    isNavigatingActive = state.isNavigatingActive,
                    weatherPayload = state.weatherPayload,
                    extendedWeatherReport = state.extendedWeatherReport,
                    gpsFix = gpsFix,
                    cameraCenterLat = state.cameraCenterLat,
                    cameraCenterLon = state.cameraCenterLon,
                    weatherUnit = weatherUnit,
                    weatherOverlayMode = state.weatherOverlayMode,
                    showWildfiresLayer = state.showWildfiresLayer,
                    showCyclonesLayer = state.showCyclonesLayer,
                    weatherStackExpanded = state.weatherStackExpanded,
                    isLoadingWeather = state.isLoadingWeather || state.isLoadingExtendedWeather,
                    weatherCacheStatus = state.weatherCacheStatus,
                    isSelectingOfflineArea = state.isSelectingOfflineArea,
                    isPickingStartOnMap = state.isPickingStartOnMap,
                    routeOriginLat = routeOriginLat,
                    routeOriginLon = routeOriginLon,
                    routeProfile = state.routeProfile,
                    routeState = state.routeState,
                    recordNavOnStart = autoRecordNavTrack,
                    customOrigin = state.customOrigin,
                    originLat = originLat,
                    originLon = originLon,
                    onSetOnlinePlaceHits = { state.onlinePlaceHits = it },
                    onSetSearchingPlaces = { state.isSearchingPlaces = it },
                    onSetFollowingCamera = { state.isFollowingCamera = it },
                    onSelectPin = onSelectPin,
                    onSetTempSearchPin = { state.tempSearchPin = it },
                    onClearHeaderSearch = onClearHeaderSearch,
                    onSetShowSavedTracksLayer = { state.showSavedTracksLayer = it },
                    onSelectTrack = onSelectTrack,
                    onFitCameraToTrack = { state.fitCameraToTrack(it) },
                    onSwitchToDarkMap = {
                        state.styleMode = MapStyleMode.DARK
                        state.nightDarkPromptDismissed = true
                        onNotify("Switched to Dark Map for night tracking")
                    },
                    onDismissNightDarkPrompt = { state.nightDarkPromptDismissed = true },
                    onResetCameraBearing = { state.cameraBearing = 0f },
                    onOpenLayersSheet = { state.showLayersSheet = true },
                    onTogglePauseRecording = onTogglePauseTrackRecording,
                    onOpenSaveTrackDialog = { state.showSaveTrackDialog = true },
                    onToggleWeatherStack = { state.toggleWeatherStack() },
                    onSetWeatherStackExpanded = { state.weatherStackExpanded = it },
                    onSelectWeatherOverlay = { mode -> state.selectWeatherOverlayMode(mode) },
                    onRefreshWeatherNow = {
                        state.refreshWeatherData(
                            force = true,
                            gpsFix = gpsFix,
                            weatherDataSource = weatherDataSource,
                            weatherCustomSourceUrl = weatherCustomSourceUrl,
                            weatherAutoCacheEnabled = weatherAutoCacheEnabled,
                            onNotify = onNotify
                        )
                    },
                    onOpenWeatherSheet = {
                        state.weatherSheetInitialExpanded = false
                        state.showWeatherSheet = true
                    },
                    onCancelPickStart = { state.isPickingStartOnMap = false },
                    onToggleRecordNavOnStart = { onSetAutoRecordNavTrack(!autoRecordNavTrack) },
                    onSelectRouteProfile = { state.routeProfile = it },
                    onOpenStartOriginDialog = { state.showStartOriginDialog = true },
                    onSetCustomOrigin = { state.customOrigin = it },
                    onStartNavigation = onStartNavigation,
                    onBeginActiveNavigation = beginActiveNavAction,
                    onStopNavigationFlow = stopNavFlowAction,
                    onNotify = onNotify,
                    isPreviewingRoute = state.isPreviewingRoute,
                    previewManeuver = activePreviewManeuver,
                    previewStepIndex = state.previewStepIndex.coerceIn(0, (previewSteps.size - 1).coerceAtLeast(0)),
                    previewTotalSteps = previewSteps.size,
                    onExitRoutePreview = { state.isPreviewingRoute = false },
                    inlineStatus = computedInlineStatus,
                    applyStatusBarPadding = isMapChromeHidden,
                    onHeaderSearchQueryChange = onHeaderSearchQueryChange,
                    onHeaderSearchSubmit = onHeaderSearchSubmit,
                    weatherSubModes = state.weatherSubModes,
                    onSelectWindSubMode = { state.selectWindSubMode(it) },
                    onSelectTempSubMode = { state.selectTempSubMode(it) },
                    onSelectHumiditySubMode = { state.selectHumiditySubMode(it) }
                )

                MapBottomChromeOverlay(
                    mapRef = state.mapRef,
                    mapContainerSize = state.mapContainerSize,
                    density = density,
                    isInPipMode = isInPipMode,
                    toolMenuExpanded = state.toolMenuExpanded,
                    overlaysWindowExpanded = state.overlaysWindowExpanded,
                    windAnimationEnabled = state.windAnimationEnabled,
                    showCloudsOverlay = state.showCloudsOverlay,
                    showWildfiresLayer = state.showWildfiresLayer,
                    showCyclonesLayer = state.showCyclonesLayer,
                    showLabelsOverlay = state.showLabelsOverlay,
                    showValuesOverlay = state.showValuesOverlay,
                    showNightBoundaryOverlay = state.showNightBoundaryOverlay,
                    showCoordinateGridOverlay = state.showCoordinateGridOverlay,
                    showCrosshairOverlay = state.showCrosshairOverlay,
                    nightVisionEnabled = nightVisionEnabled,
                    expeditionPowerModeEnabled = expeditionPowerModeEnabled,
                    rulerModeEnabled = state.rulerModeEnabled,
                    rulerPointCount = state.rulerPoints.size,
                    rulerMetrics = state.rulerMetrics,
                    trackRecording = trackRecording,
                    hasOfflineRegions = state.savedRegions.isNotEmpty(),
                    weatherOverlayMode = state.weatherOverlayMode,
                    weatherPayload = state.weatherPayload,
                    weatherHourOffset = state.weatherHourOffset,
                    weatherUnit = weatherUnit,
                    isPlayingWeatherLoop = state.isPlayingWeatherLoop,
                    isLoadingWeather = state.isLoadingWeather,
                    weatherCacheStatus = state.weatherCacheStatus,
                    pinnedWeatherSpot = state.pinnedWeatherSpot,
                    scaleBarSpec = state.scaleBarSpec(measurementUnit),
                    selectedPin = selectedPin,
                    tempSearchPin = state.tempSearchPin,
                    gpsFix = gpsFix,
                    cameraCenterLat = state.cameraCenterLat,
                    cameraCenterLon = state.cameraCenterLon,
                    cameraZoomLive = state.cameraZoomLive,
                    originLat = originLat,
                    originLon = originLon,
                    measurementUnit = measurementUnit,
                    onSetToolMenuExpanded = { state.toolMenuExpanded = it },
                    onSetOverlaysWindowExpanded = { state.overlaysWindowExpanded = it },
                    onToggleWindAnimation = { state.windAnimationEnabled = !state.windAnimationEnabled },
                    onToggleClouds = { state.showCloudsOverlay = !state.showCloudsOverlay },
                    onToggleWildfires = {
                        state.radarAutoEnabledWildfires = false
                        state.showWildfiresLayer = !state.showWildfiresLayer
                        if (state.showWildfiresLayer && state.cameraZoomLive > 8.0) {
                            state.mapRef?.animateCamera(CameraUpdateFactory.zoomTo(5.5), 600)
                        }
                    },
                    onOpenFiresWindow = { state.showFiresWindow = true },
                    onToggleCyclones = {
                        state.radarAutoEnabledCyclones = false
                        state.showCyclonesLayer = !state.showCyclonesLayer
                        if (state.showCyclonesLayer && state.cameraZoomLive > 6.5) {
                            state.mapRef?.animateCamera(CameraUpdateFactory.zoomTo(4.0), 600)
                        }
                    },
                    onOpenTropicalWindow = { state.showTropicalWindow = true },
                    onToggleLabels = { state.showLabelsOverlay = !state.showLabelsOverlay },
                    onToggleValues = { state.showValuesOverlay = !state.showValuesOverlay },
                    onToggleNightBoundary = { state.showNightBoundaryOverlay = !state.showNightBoundaryOverlay },
                    onToggleCoordinateGrid = { state.showCoordinateGridOverlay = !state.showCoordinateGridOverlay },
                    onToggleCrosshair = { state.showCrosshairOverlay = !state.showCrosshairOverlay },
                    onOpenFieldToolkit = onOpenFieldToolkit,
                    onToggleNightVision = onToggleNightVision,
                    onToggleExpeditionPowerMode = onToggleExpeditionPowerMode,
                    onOpenLocationInfo = { lat, lon, fromGps, title, showWeather ->
                        state.openLocationInfo(lat, lon, fromGps, title, gpsFix, weatherDataSource, weatherCustomSourceUrl, showWeather)
                    },
                    onToggleRuler = {
                        state.rulerModeEnabled = !state.rulerModeEnabled
                        if (state.rulerModeEnabled) onSelectPin(null)
                    },
                    onOpenOfflineRegions = {
                        state.refreshOfflineRegions(onNotify)
                        state.showOfflineSheet = true
                    },
                    onOpenTracksPins = { state.showItemsSheet = true },
                    onToggleRecordTrack = {
                        if (trackRecording.isRecording) {
                            state.showSaveTrackDialog = true
                        } else if (state.hasLocationPermission()) {
                            onStartTrackRecording()
                        } else {
                            state.pendingStartRecording = true
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    onDropPin = { lat, lon, zoomTo -> state.dropPinAt(lat, lon, zoomTo, onSelectPin) },
                    onRecenterGpsClick = {
                        state.isFollowingCamera = true
                        if (state.hasLocationPermission()) {
                            onStartLiveGps(true)
                            val cur = gpsFix
                            if (cur != null) {
                                val maxZoom = state.styleMode.maxResolutionZoom(activeCustomLayer?.maxZoom)
                                state.mapRef?.animateCamera(
                                    CameraUpdateFactory.newLatLngZoom(LatLng(cur.latitude, cur.longitude), 15.0.coerceAtMost(maxZoom))
                                )
                            } else {
                                state.pendingCenterOnGps = true
                            }
                        } else {
                            state.pendingCenterOnGps = true
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    onDismissPinnedWeatherSpot = { state.pinnedWeatherSpot = null },
                    onRulerUndo = {
                        if (state.rulerPoints.isNotEmpty()) state.rulerPoints.removeAt(state.rulerPoints.lastIndex)
                    },
                    onRulerClear = { state.rulerPoints.clear() },
                    onRulerDone = {
                        state.rulerModeEnabled = false
                        if (state.rulerPoints.size >= 2) {
                            onNotify("Measured ${GeoMath.formatDistance(state.rulerMetrics.totalDistanceKm, measurementUnit)}")
                        }
                    },
                    onSaveTempPinAsWaypoint = { dropped ->
                        state.addPinCoord = dropped.latitude to dropped.longitude
                        state.addPinInitialName = dropped.name.takeUnless { it == "Dropped Pin" || it == "Pinned Coordinate" }.orEmpty()
                        state.showAddDialog = true
                        state.tempSearchPin = null
                    },
                    onStartNavigation = onStartNavigation,
                    onClearTempSearchPin = { state.tempSearchPin = null },
                    onMeasureFromTempPin = { dropped ->
                        state.rulerPoints.clear()
                        state.rulerPoints.add(dropped.latitude to dropped.longitude)
                        state.tempSearchPin = null
                        state.rulerModeEnabled = true
                    },
                    onSetCustomOriginFromTempPin = { origin ->
                        state.customOrigin = origin
                        onNotify("Starting point set to ${origin.name}")
                    },
                    onSelectPin = onSelectPin,
                    onDeletePin = onDeletePin,
                    onAddPhotosToPin = { pin ->
                        state.photoTargetPin = pin
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onOpenPhotoPreview = { state.previewPhotoPath = it },
                    onCustomizePinMarker = { state.editingStylePin = it },
                    onWeatherHourChange = {
                        state.isPlayingWeatherLoop = false
                        state.weatherHourOffset = it
                    },
                    onTogglePlayWeatherLoop = { state.isPlayingWeatherLoop = !state.isPlayingWeatherLoop },
                    onOpenWeatherSheet = {
                        state.weatherSheetInitialExpanded = false
                        state.showWeatherSheet = true
                    },
                    onOpenAllLegends = { state.showAllLegendsDialog = true },
                    onCloseWeatherOverlay = {
                        state.isPlayingWeatherLoop = false
                        state.weatherOverlayMode = WeatherOverlayMode.NONE
                        state.weatherHourOffset = 0
                    },
                    navigationTarget = navigationTarget,
                    routeOriginLat = routeOriginLat,
                    routeOriginLon = routeOriginLon,
                    routeProfile = state.routeProfile,
                    routeState = state.routeState,
                    recordNavOnStart = autoRecordNavTrack,
                    customOrigin = state.customOrigin,
                    onToggleRecordNavOnStart = { onSetAutoRecordNavTrack(!autoRecordNavTrack) },
                    onSelectRouteProfile = { state.routeProfile = it },
                    onSelectRouteIndex = { idx -> state.selectRouteIndex(idx) },
                    onOpenStartOriginDialog = { state.showStartOriginDialog = true },
                    onSetCustomOrigin = { state.customOrigin = it },
                    onBeginActiveNavigation = beginActiveNavAction,
                    onStopNavigationFlow = stopNavFlowAction,
                    isPreviewingRoute = state.isPreviewingRoute,
                    previewStepIndex = state.previewStepIndex.coerceIn(0, (previewSteps.size - 1).coerceAtLeast(0)),
                    previewTotalSteps = previewSteps.size,
                    onStartRoutePreview = {
                        keyboardController?.hide()
                        focusManager.clearFocus(force = true)
                        if (previewSteps.isNotEmpty()) {
                            state.previewStepIndex = 0
                            state.isPreviewingRoute = true
                        }
                    },
                    onPrevPreviewStep = {
                        if (state.previewStepIndex > 0) state.previewStepIndex--
                    },
                    onNextPreviewStep = {
                        if (state.previewStepIndex < previewSteps.lastIndex) state.previewStepIndex++
                    },
                    onExitRoutePreview = { state.isPreviewingRoute = false },
                    weatherSubModes = state.weatherSubModes,
                    cameraTick = state.cameraTick,
                    cameraMoveNonce = state.cameraMoveNonce
                )
            }
        }

        // All max-resolution, loading, places, and traffic notices are combined directly
        // into the unified top compass + weather pill (MapUnifiedTopBar) to keep the map clear.
    }

    MapScreenDialogsHost(
        state = state,
        context = context,
        scope = scope,
        isInPipMode = isInPipMode,
        pins = pins,
        tracks = tracks,
        selectedPin = selectedPin,
        selectedTrackId = selectedTrackId,
        gpsFix = gpsFix,
        trackRecording = trackRecording,
        showOfflineBorders = showOfflineBorders,
        recommendDarkMap = recommendDarkMap,
        customTileLayers = customTileLayers,
        activeCustomLayerId = activeCustomLayerId,
        voiceGuidanceEnabled = voiceGuidanceEnabled,
        autoRerouteEnabled = autoRerouteEnabled,
        pipAutoEnterEnabled = pipAutoEnterEnabled,
        wakeOnTurnEnabled = wakeOnTurnEnabled,
        weatherDataSource = weatherDataSource,
        weatherCustomSourceUrl = weatherCustomSourceUrl,
        weatherAutoCacheEnabled = weatherAutoCacheEnabled,
        originLat = originLat,
        originLon = originLon,
        onSelectPin = onSelectPin,
        onSavePin = onSavePin,
        onDeletePin = onDeletePin,
        onSelectTrack = onSelectTrack,
        onDeleteTrack = onDeleteTrack,
        onDiscardTrackRecording = onDiscardTrackRecording,
        onSaveActiveTrack = onSaveActiveTrack,
        onStartNavigation = onStartNavigation,
        onUpdateLiveNavSnapshot = onUpdateLiveNavSnapshot,
        onSpeakNavCue = onSpeakNavCue,
        onLaunchImportBackup = {
            importMapLauncher.launch(arrayOf("application/json", "application/gpx+xml", "application/xml", "text/xml", "*/*"))
        },
        onLaunchExportBackup = {
            exportMapLauncher.launch("nomad_map_backup_${OfflineMapEstimator.todayVersionDate()}.json")
        },
        onSelectCustomTileLayer = onSelectCustomTileLayer,
        onSaveCustomTileLayer = onSaveCustomTileLayer,
        onDeleteCustomTileLayer = onDeleteCustomTileLayer,
        onSetShowOfflineBorders = onSetShowOfflineBorders,
        onToggleVoiceGuidance = onToggleVoiceGuidance,
        onSetAutoRerouteEnabled = onSetAutoRerouteEnabled,
        onSetPipAutoEnterEnabled = onSetPipAutoEnterEnabled,
        onSetWakeOnTurnEnabled = onSetWakeOnTurnEnabled,
        onSetWeatherAutoCacheEnabled = onSetWeatherAutoCacheEnabled,
        onNotify = onNotify
    )
}

@Composable
private fun MapScreenDialogsHost(
    state: MapScreenState,
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    isInPipMode: Boolean,
    pins: List<FieldPinEntity>,
    tracks: List<FieldTrackEntity>,
    selectedPin: FieldPinEntity?,
    selectedTrackId: Long?,
    gpsFix: GpsFix?,
    trackRecording: TrackRecordingState,
    showOfflineBorders: Boolean,
    recommendDarkMap: Boolean,
    customTileLayers: List<CustomTileLayer>,
    activeCustomLayerId: String?,
    voiceGuidanceEnabled: Boolean,
    autoRerouteEnabled: Boolean,
    pipAutoEnterEnabled: Boolean,
    wakeOnTurnEnabled: Boolean,
    weatherDataSource: WeatherDataSource,
    weatherCustomSourceUrl: String,
    weatherAutoCacheEnabled: Boolean,
    originLat: Double,
    originLon: Double,
    onSelectPin: (Long?) -> Unit,
    onSavePin: (FieldPinEntity) -> Unit,
    onDeletePin: (FieldPinEntity) -> Unit,
    onSelectTrack: (Long?) -> Unit,
    onDeleteTrack: (FieldTrackEntity) -> Unit,
    onDiscardTrackRecording: () -> Unit,
    onSaveActiveTrack: (String) -> Unit,
    onStartNavigation: (NavigationTarget) -> Unit,
    onUpdateLiveNavSnapshot: (LiveNavigationSnapshot) -> Unit,
    onSpeakNavCue: (String, Boolean) -> Unit,
    onLaunchImportBackup: () -> Unit,
    onLaunchExportBackup: () -> Unit,
    onSelectCustomTileLayer: (String?) -> Unit,
    onSaveCustomTileLayer: (CustomTileLayer, Boolean) -> Unit,
    onDeleteCustomTileLayer: (String) -> Unit,
    onSetShowOfflineBorders: (Boolean) -> Unit,
    onToggleVoiceGuidance: () -> Unit,
    onSetAutoRerouteEnabled: (Boolean) -> Unit,
    onSetPipAutoEnterEnabled: (Boolean) -> Unit,
    onSetWakeOnTurnEnabled: (Boolean) -> Unit,
    onSetWeatherAutoCacheEnabled: (Boolean) -> Unit,
    onNotify: (String) -> Unit
) {
    val weatherTargetLat = selectedPin?.latitude ?: state.tempSearchPin?.latitude ?: gpsFix?.latitude ?: state.cameraCenterLat
    val weatherTargetLon = selectedPin?.longitude ?: state.tempSearchPin?.longitude ?: gpsFix?.longitude ?: state.cameraCenterLon
    val weatherTargetIsPin = selectedPin != null || state.tempSearchPin != null
    val weatherTargetTitle = selectedPin?.name ?: state.tempSearchPin?.name ?: if (gpsFix != null) "GPS Location" else "Map Center"

    LaunchedEffect(state.showWeatherSheet, weatherTargetLat, weatherTargetLon, weatherDataSource, weatherCustomSourceUrl) {
        if (state.showWeatherSheet) {
            state.loadExtendedWeatherForTarget(
                lat = weatherTargetLat,
                lon = weatherTargetLon,
                isFromPin = weatherTargetIsPin,
                sourceTitle = weatherTargetTitle,
                weatherDataSource = weatherDataSource,
                weatherCustomSourceUrl = weatherCustomSourceUrl
            )
        }
    }

    MapDialogsAndSheets(
        context = context,
        mapRef = state.mapRef,
        isInPipMode = isInPipMode,
        pins = pins,
        tracks = tracks,
        selectedPin = selectedPin,
        selectedTrackId = selectedTrackId,
        gpsFix = gpsFix,
        trackRecording = trackRecording,
        navRecordedTrackName = state.navRecordedTrackName,
        exitAfterSaveDialog = state.exitAfterSaveDialog,
        showSaveTrackDialog = state.showSaveTrackDialog,
        showItemsSheet = state.showItemsSheet,
        editingStylePin = state.editingStylePin,
        previewPhotoPath = state.previewPhotoPath,
        showOfflineSheet = state.showOfflineSheet,
        savedRegions = state.savedRegions,
        downloadProgress = state.downloadProgress,
        showLayersSheet = state.showLayersSheet,
        styleMode = state.styleMode,
        liveSatDaysAgo = state.liveSatDaysAgo,
        showPinsLayer = state.showPinsLayer,
        showSavedTracksLayer = state.showSavedTracksLayer,
        isTilted3D = state.isTilted3D,
        showOfflineBorders = showOfflineBorders,
        showTrafficLayer = state.showTrafficLayer,
        onToggleTrafficLayer = {
            state.toggleTrafficLayer()
            onNotify(if (state.showTrafficLayer) "Live traffic layer enabled" else "Live traffic layer hidden")
        },
        enabledPoiCategories = state.enabledPoiCategories,
        onTogglePoiCategory = { cat ->
            state.togglePoiCategory(cat)
            val added = cat in state.enabledPoiCategories
            onNotify(if (added) "Showing ${cat.label} on map" else "Hidden ${cat.label}")
        },
        onSetAllPoiCategories = { cats ->
            state.setAllPoiCategories(cats)
            onNotify(if (cats.isEmpty()) "Cleared map places" else "Showing all map places")
        },
        recommendDarkMap = recommendDarkMap,
        customTileLayers = customTileLayers,
        activeCustomLayerId = activeCustomLayerId,
        voiceGuidanceEnabled = voiceGuidanceEnabled,
        autoRerouteEnabled = autoRerouteEnabled,
        pipAutoEnterEnabled = pipAutoEnterEnabled,
        wakeOnTurnEnabled = wakeOnTurnEnabled,
        showCustomLayerDialog = state.showCustomLayerDialog,
        editingCustomLayer = state.editingCustomLayer,
        pendingDeleteRegion = state.pendingDeleteRegion,
        showLocationInfoSheet = state.showLocationInfoSheet,
        locationInfoShowWeather = state.locationInfoShowWeather,
        locationInfoData = state.locationInfoData,
        isLoadingLocationInfo = state.isLoadingLocationInfo,
        locationInfoTarget = state.locationInfoTarget,
        locationInfoSourceTitle = state.locationInfoSourceTitle,
        showStartOriginDialog = state.showStartOriginDialog,
        customOrigin = state.customOrigin,
        tempSearchPin = state.tempSearchPin,
        showWeatherSheet = state.showWeatherSheet,
        weatherSheetInitialExpanded = state.weatherSheetInitialExpanded,
        showFiresWindow = state.showFiresWindow,
        showTropicalWindow = state.showTropicalWindow,
        extendedWeatherReport = state.extendedWeatherReport,
        isLoadingExtendedWeather = state.isLoadingExtendedWeather,
        weatherTargetLat = weatherTargetLat,
        weatherTargetLon = weatherTargetLon,
        weatherTargetIsPin = weatherTargetIsPin,
        weatherTargetTitle = weatherTargetTitle,
        weatherOverlayMode = state.weatherOverlayMode,
        showWildfiresLayer = state.showWildfiresLayer,
        showCyclonesLayer = state.showCyclonesLayer,
        weatherAutoCacheEnabled = weatherAutoCacheEnabled,
        isLoadingWeather = state.isLoadingWeather,
        weatherPayload = state.weatherPayload,
        weatherCacheStatus = state.weatherCacheStatus,
        weatherHourOffset = state.weatherHourOffset,
        selectedHazardEvent = state.selectedHazardEvent,
        showAddDialog = state.showAddDialog,
        addPinCoord = state.addPinCoord,
        addPinInitialName = state.addPinInitialName,
        cameraCenterLat = state.cameraCenterLat,
        cameraCenterLon = state.cameraCenterLon,
        cameraZoomLive = state.cameraZoomLive,
        originLat = originLat,
        originLon = originLon,
        onDismissSaveTrack = {
            state.showSaveTrackDialog = false
            state.exitAfterSaveDialog = false
        },
        onDiscardTrackRecording = {
            state.navRecordedTrackName = null
            onDiscardTrackRecording()
        },
        onSaveActiveTrack = { name ->
            state.navRecordedTrackName = null
            onSaveActiveTrack(name)
        },
        onExitActiveNavigationAfterSave = {
            state.exitActiveNavigation(
                promptSaveIfRecording = false,
                isRecording = trackRecording.isRecording,
                gpsFix = gpsFix,
                voiceGuidanceEnabled = voiceGuidanceEnabled,
                onUpdateLiveNavSnapshot = onUpdateLiveNavSnapshot
            )
        },
        onDismissItemsSheet = { state.showItemsSheet = false },
        onSelectPin = onSelectPin,
        onSelectTrack = onSelectTrack,
        onSetFollowingCamera = { state.isFollowingCamera = it },
        onSetShowSavedTracksLayer = { state.showSavedTracksLayer = it },
        onFitCameraToTrack = { state.fitCameraToTrack(it) },
        onClearFollowTrack = { state.followTrack = null },
        onStartFollowTrack = { track, reversed ->
            state.startFollowTrack(
                track = track,
                reversed = reversed,
                onSelectTrack = onSelectTrack,
                onStartNavigation = onStartNavigation,
                onNotify = onNotify,
                onSpeakNavCue = onSpeakNavCue
            )
        },
        onStartNavigation = onStartNavigation,
        onDeletePin = onDeletePin,
        onDeleteTrack = onDeleteTrack,
        onImportBackup = onLaunchImportBackup,
        onExportBackup = onLaunchExportBackup,
        onSavePin = onSavePin,
        onDismissEditingStylePin = { state.editingStylePin = null },
        onDismissPreviewPhoto = { state.previewPhotoPath = null },
        onDismissOfflineSheet = { state.showOfflineSheet = false },
        onStartMarkNewOfflineArea = {
            state.showOfflineSheet = false
            val initialLayer = when (state.styleMode) {
                MapStyleMode.STREET, MapStyleMode.CUSTOM -> OfflineMapLayer.STREETS_PLACES
                MapStyleMode.DARK -> OfflineMapLayer.DARK_VECTOR
                MapStyleMode.TOPO -> OfflineMapLayer.TOPO_CONTOURS
                MapStyleMode.SATELLITE, MapStyleMode.LIVE_SAT -> OfflineMapLayer.SATELLITE_IMAGERY
                MapStyleMode.HYBRID -> OfflineMapLayer.HYBRID_MAP
                MapStyleMode.TERRAIN_3D -> OfflineMapLayer.TERRAIN_3D
                MapStyleMode.CYCLING -> OfflineMapLayer.CYCLING_TRAILS
                MapStyleMode.NAUTICAL -> OfflineMapLayer.NAUTICAL_MARINE
                MapStyleMode.NIGHT_LIGHTS -> OfflineMapLayer.NIGHT_LIGHTS
            }
            state.selectedOfflineLayers = setOf(initialLayer)
            state.offlineMaxZoom = initialLayer.defaultMaxZoom
            state.offlineAreaName = "Area (${"%.2f".format(state.cameraCenterLat)}, ${"%.2f".format(state.cameraCenterLon)})"
            state.cameraTick++
            state.isSelectingOfflineArea = true
        },
        onSelectStyleMode = { state.selectStyleMode(it) },
        onSelectLiveSatDaysAgo = { days ->
            state.liveSatDaysAgo = days
            onNotify("Live satellite: ${com.example.core.MapStyleFactory.liveSatShortLabel(days)}")
        },
        onDownloadSingleLayerUpdate = { item, layer ->
            val def = item.definition ?: return@MapDialogsAndSheets
            val b = def.bounds ?: return@MapDialogsAndSheets
            state.showOfflineSheet = false
            state.downloadLayerQueue(
                regionName = item.name,
                bounds = b,
                minZoom = def.minZoom,
                maxZoom = def.maxZoom,
                layers = listOf(layer),
                index = 0,
                replaceRegion = item.region,
                onNotify = onNotify
            )
        },
        onRequestDeleteRegion = { state.pendingDeleteRegion = it },
        onRefreshOfflineRegions = { state.refreshOfflineRegions(onNotify) },
        onOpenOfflineSheet = { state.showOfflineSheet = true },
        onDismissLayersSheet = { state.showLayersSheet = false },
        onSelectCustomTileLayer = onSelectCustomTileLayer,
        onOpenCustomLayerDialog = { layer ->
            state.editingCustomLayer = layer
            state.showCustomLayerDialog = true
        },
        onDismissCustomLayerDialog = {
            state.showCustomLayerDialog = false
            state.editingCustomLayer = null
        },
        onSaveCustomTileLayer = onSaveCustomTileLayer,
        onDeleteCustomTileLayer = onDeleteCustomTileLayer,
        onTogglePinsLayer = {
            state.showPinsLayer = !state.showPinsLayer
            if (!state.showPinsLayer) onSelectPin(null)
        },
        onToggleTilted3D = { state.isTilted3D = it },
        onSetShowOfflineBorders = onSetShowOfflineBorders,
        onToggleVoiceGuidance = onToggleVoiceGuidance,
        onSetAutoRerouteEnabled = onSetAutoRerouteEnabled,
        onSetPipAutoEnterEnabled = onSetPipAutoEnterEnabled,
        onSetWakeOnTurnEnabled = onSetWakeOnTurnEnabled,
        onOpenLocationInfo = { lat, lon, fromGps, title, showWeather ->
            state.openLocationInfo(lat, lon, fromGps, title, gpsFix, weatherDataSource, weatherCustomSourceUrl, showWeather)
        },
        onDismissLocationInfoSheet = { state.showLocationInfoSheet = false },
        onOpenAddDialog = { coord, name ->
            state.addPinCoord = coord
            state.addPinInitialName = name
            state.showAddDialog = true
        },
        onDismissAddDialog = {
            state.showAddDialog = false
            state.addPinInitialName = ""
        },
        onSetCustomOrigin = { state.customOrigin = it },
        onPickStartOnMap = {
            state.isPickingStartOnMap = true
            state.isFollowingCamera = false
        },
        onDismissStartOriginDialog = { state.showStartOriginDialog = false },
        onOpenWeatherSheet = {
            state.weatherSheetInitialExpanded = false
            state.showWeatherSheet = true
        },
        onDismissWeatherSheet = {
            state.showWeatherSheet = false
            state.weatherSheetInitialExpanded = false
        },
        onRefreshExtendedWeather = {
            state.loadExtendedWeatherForTarget(
                lat = weatherTargetLat,
                lon = weatherTargetLon,
                isFromPin = weatherTargetIsPin,
                sourceTitle = weatherTargetTitle,
                weatherDataSource = weatherDataSource,
                weatherCustomSourceUrl = weatherCustomSourceUrl
            )
        },
        onDismissFiresWindow = { state.showFiresWindow = false },
        onDismissTropicalWindow = { state.showTropicalWindow = false },
        onSelectWeatherOverlay = { mode -> state.selectWeatherOverlayMode(mode) },
        onToggleWildfires = {
            state.radarAutoEnabledWildfires = false
            state.showWildfiresLayer = !state.showWildfiresLayer
            if (state.showWildfiresLayer && state.cameraZoomLive > 8.0) {
                state.mapRef?.animateCamera(CameraUpdateFactory.zoomTo(5.5), 600)
            }
        },
        onToggleCyclones = {
            state.radarAutoEnabledCyclones = false
            state.showCyclonesLayer = !state.showCyclonesLayer
            if (state.showCyclonesLayer && state.cameraZoomLive > 6.5) {
                state.mapRef?.animateCamera(CameraUpdateFactory.zoomTo(4.0), 600)
            }
        },
        onSetWeatherAutoCacheEnabled = onSetWeatherAutoCacheEnabled,
        onRefreshWeatherNow = {
            state.refreshWeatherData(
                force = true,
                gpsFix = gpsFix,
                weatherDataSource = weatherDataSource,
                weatherCustomSourceUrl = weatherCustomSourceUrl,
                weatherAutoCacheEnabled = weatherAutoCacheEnabled,
                onNotify = onNotify
            )
        },
        onClearWeatherCache = {
            scope.launch {
                WeatherCacheStore.clear(context)
                state.weatherPayload = null
                state.weatherCacheStatus = WeatherCacheStatus()
                onNotify("Cleared cached weather data")
            }
        },
        onSelectHazardEvent = { state.selectedHazardEvent = it },
        onFocusHazardEvent = { event ->
            state.isFollowingCamera = false
            if (event.category == HazardCategory.CYCLONE) state.showCyclonesLayer = true
            else state.showWildfiresLayer = true
            state.selectedHazardEvent = event
            if (event.category == HazardCategory.CYCLONE && event.trackPoints.size >= 2) {
                runCatching {
                    val b = LatLngBounds.Builder().apply {
                        event.trackPoints.forEach { include(LatLng(it.latitude, it.longitude)) }
                    }.build()
                    state.mapRef?.animateCamera(CameraUpdateFactory.newLatLngBounds(b, 100), 650)
                }
            } else {
                state.mapRef?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(event.latitude, event.longitude), 8.0), 650)
            }
        },
        onNotify = onNotify
    )

    if (state.showAllLegendsDialog) {
        val currentWeatherUnit = LocalWeatherUnit.current
        com.example.ui.components.WeatherAllLegendsDialog(
            activeMode = state.weatherOverlayMode,
            weatherUnit = currentWeatherUnit,
            onSelectMode = { mode -> state.selectWeatherOverlayMode(mode) },
            onDismiss = { state.showAllLegendsDialog = false },
            subModes = state.weatherSubModes
        )
    }
}
