package com.example.ui.screens

import android.Manifest
import android.content.Context
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.example.core.CustomRouteOrigin
import com.example.core.CustomTileLayer
import com.example.core.GeoMath
import com.example.core.GpsFix
import com.example.core.LiveNavigationSnapshot
import com.example.core.LocationInfoClient
import com.example.core.MapOverlayGeoJson
import com.example.core.MapPlacesEngine
import com.example.core.MapPoiCategory
import com.example.core.MapTools
import com.example.core.MeasurementUnit
import com.example.core.NavVoiceCueScheduler
import com.example.core.NavigationTarget
import com.example.core.NoRoadRouteException
import com.example.core.PlaceDetailsEngine
import com.example.core.RoadRouter
import com.example.core.RouteProfile
import com.example.core.RouteState
import com.example.core.TempSearchPin
import com.example.core.TrackFollowerEngine
import com.example.core.TrackProgressSnapshot
import com.example.core.TrackRecordingState
import com.example.core.TrafficDataEngine
import com.example.core.TrafficSnapshot
import com.example.core.WeatherCacheStore
import com.example.core.WeatherDataSource
import com.example.core.WeatherLayerClient
import com.example.core.WeatherOverlayMode
import com.example.core.WeatherRasterEngine
import com.example.core.WeatherUnit
import com.example.data.db.FieldPinEntity
import com.example.data.db.FieldTrackEntity
import com.example.ui.components.ActiveNavigationBottomBar
import com.example.ui.components.ActiveNavigationTopCard
import com.example.ui.components.LockscreenModeChip
import com.example.ui.components.PipNavigationOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection
import kotlin.math.abs

@Composable
internal fun MapWeatherEffects(
    state: MapScreenState,
    gpsFix: GpsFix?,
    weatherAutoCacheEnabled: Boolean,
    weatherDataSource: WeatherDataSource,
    weatherCustomSourceUrl: String,
    isInPipMode: Boolean,
    weatherUnit: WeatherUnit,
    onNotify: (String) -> Unit
) {
    LaunchedEffect(Unit) {
        val cached = WeatherCacheStore.load(state.context)
        if (cached != null) {
            state.weatherPayload = cached
            state.weatherCacheStatus = WeatherCacheStore.getStatus(state.context, cached)
        }
        state.refreshWeatherData(
            force = false,
            gpsFix = gpsFix,
            weatherDataSource = weatherDataSource,
            weatherCustomSourceUrl = weatherCustomSourceUrl,
            weatherAutoCacheEnabled = weatherAutoCacheEnabled,
            onNotify = onNotify
        )
    }

    // Background auto-fetch for accurate live spot weather (top-left corner pill)
    // so it always stays up to date even when the Weather window is never opened.
    LaunchedEffect(
        gpsFix?.latitude != null,
        if (gpsFix != null) (gpsFix.latitude * 10.0).toInt() else (state.cameraCenterLat * 10.0).toInt(),
        if (gpsFix != null) (gpsFix.longitude * 10.0).toInt() else (state.cameraCenterLon * 10.0).toInt(),
        weatherDataSource,
        weatherCustomSourceUrl
    ) {
        val targetLat = gpsFix?.latitude ?: state.cameraCenterLat
        val targetLon = gpsFix?.longitude ?: state.cameraCenterLon
        val isFromPin = false
        val sourceTitle = if (gpsFix != null) "Current Location" else "Map Area"
        val prev = state.extendedWeatherReport
        val movedKm = if (prev != null) GeoMath.haversineKm(prev.latitude, prev.longitude, targetLat, targetLon) else Double.MAX_VALUE
        if (prev == null || movedKm >= 5.0 || prev.isFromPin != isFromPin) {
            state.loadExtendedWeatherForTarget(
                lat = targetLat,
                lon = targetLon,
                isFromPin = isFromPin,
                sourceTitle = sourceTitle,
                weatherDataSource = weatherDataSource,
                weatherCustomSourceUrl = weatherCustomSourceUrl
            )
        }
    }

    // Periodic 10-minute background refresh while map screen stays open
    LaunchedEffect(weatherDataSource, weatherCustomSourceUrl) {
        while (true) {
            delay(10 * 60_000L)
            if (isInPipMode) continue
            val targetLat = gpsFix?.latitude ?: state.cameraCenterLat
            val targetLon = gpsFix?.longitude ?: state.cameraCenterLon
            state.loadExtendedWeatherForTarget(
                lat = targetLat,
                lon = targetLon,
                isFromPin = false,
                sourceTitle = if (gpsFix != null) "Current Location" else "Map Area",
                weatherDataSource = weatherDataSource,
                weatherCustomSourceUrl = weatherCustomSourceUrl
            )
        }
    }

    LaunchedEffect(
        state.weatherOverlayMode,
        state.windAnimationEnabled,
        state.showWildfiresLayer,
        state.showCyclonesLayer,
        state.showWeatherSheet,
        state.weatherStackExpanded,
        weatherAutoCacheEnabled
    ) {
        val anyActive = state.weatherOverlayMode != WeatherOverlayMode.NONE ||
            state.windAnimationEnabled ||
            state.showWildfiresLayer ||
            state.showCyclonesLayer ||
            state.showWeatherSheet ||
            state.weatherStackExpanded
        if (anyActive) {
            state.refreshWeatherData(
                force = false,
                gpsFix = gpsFix,
                weatherDataSource = weatherDataSource,
                weatherCustomSourceUrl = weatherCustomSourceUrl,
                weatherAutoCacheEnabled = weatherAutoCacheEnabled,
                onNotify = onNotify
            )
        }
    }

    LaunchedEffect(state.weatherOverlayMode, state.windAnimationEnabled, state.cameraTick) {
        if (state.weatherOverlayMode == WeatherOverlayMode.NONE && !state.windAnimationEnabled) return@LaunchedEffect
        delay(380L)
        state.refreshWeatherData(
            force = false,
            gpsFix = gpsFix,
            weatherDataSource = weatherDataSource,
            weatherCustomSourceUrl = weatherCustomSourceUrl,
            weatherAutoCacheEnabled = weatherAutoCacheEnabled,
            onNotify = onNotify
        )
    }

    LaunchedEffect(
        state.isPlayingWeatherLoop,
        state.weatherOverlayMode,
        state.weatherPayload?.rainViewerFrames?.size,
        state.weatherPayload?.aqiPoints?.size
    ) {
        val hasHourlyAqi = state.weatherPayload?.aqiPoints?.any { it.hourlyUsAqi.size > 1 } == true
        if (!state.isPlayingWeatherLoop ||
            state.weatherOverlayMode == WeatherOverlayMode.NONE ||
            (state.weatherOverlayMode == WeatherOverlayMode.AQI && !hasHourlyAqi)
        ) {
            return@LaunchedEffect
        }
        val maxStep = when {
            state.weatherOverlayMode == WeatherOverlayMode.RADAR && !state.weatherPayload?.rainViewerFrames.isNullOrEmpty() ->
                state.weatherPayload!!.rainViewerFrames.lastIndex
            state.weatherOverlayMode == WeatherOverlayMode.AQI ->
                (state.weatherPayload?.aqiPoints?.maxOfOrNull { it.hourlyUsAqi.size } ?: 1).minus(1).coerceAtLeast(0)
            else -> 71
        }
        if (maxStep <= 0) return@LaunchedEffect
        while (state.isPlayingWeatherLoop) {
            delay(if (state.weatherOverlayMode == WeatherOverlayMode.RADAR) 850L else 550L)
            state.weatherHourOffset = if (state.weatherHourOffset >= maxStep) 0 else state.weatherHourOffset + 1
        }
    }

    LaunchedEffect(state.weatherOverlayMode) {
        if (state.weatherOverlayMode == WeatherOverlayMode.NONE) {
            state.pinnedWeatherSpot = null
        }
    }

    LaunchedEffect(weatherDataSource, weatherCustomSourceUrl) {
        if (state.weatherPayload != null || state.weatherOverlayMode != WeatherOverlayMode.NONE) {
            state.rasterFrameCache.clear()
            state.refreshWeatherData(
                force = true,
                gpsFix = gpsFix,
                weatherDataSource = weatherDataSource,
                weatherCustomSourceUrl = weatherCustomSourceUrl,
                weatherAutoCacheEnabled = weatherAutoCacheEnabled,
                onNotify = onNotify
            )
        }
    }

    LaunchedEffect(
        state.weatherOverlayMode,
        state.weatherSubModes,
        state.weatherPayload,
        state.weatherHourOffset,
        weatherUnit,
        isInPipMode,
        state.cameraTick
    ) {
        val payload = state.weatherPayload
        if (isInPipMode || state.weatherOverlayMode == WeatherOverlayMode.NONE || payload == null) {
            state.weatherGridGeoJson = FeatureCollection.fromFeatures(emptyList())
            return@LaunchedEffect
        }
        val visBounds = runCatching { state.mapRef?.projection?.visibleRegion?.latLngBounds }.getOrNull()
        val visLatSpan = visBounds?.let { abs(it.latitudeNorth - it.latitudeSouth) }?.takeIf { it.isFinite() && it > 0.01 }
        val visLonSpan = visBounds?.longitudeSpan?.takeIf { it.isFinite() && it > 0.01 }
        val useGlobalGrid = payload.globalGridPoints.size >= 4 && WeatherRasterEngine.shouldUseGlobalCanvas(
            mode = state.weatherOverlayMode,
            payload = payload,
            visibleCenterLat = state.cameraCenterLat,
            visibleCenterLon = state.cameraCenterLon,
            visibleLatSpan = visLatSpan,
            visibleLonSpan = visLonSpan,
            cameraZoom = state.cameraZoomLive
        )
        val effectivePayload = if (useGlobalGrid) {
            payload.copy(gridSpanDeg = maxOf(payload.gridSpanDeg, 60.0))
        } else {
            payload
        }
        val fc = withContext(Dispatchers.Default) {
            WeatherLayerClient.buildWeatherGridGeoJson(
                mode = state.weatherOverlayMode,
                payload = effectivePayload,
                hourOffset = state.weatherHourOffset,
                weatherUnit = weatherUnit,
                subModes = state.weatherSubModes
            )
        }
        state.weatherGridGeoJson = fc
    }

    LaunchedEffect(
        state.weatherOverlayMode,
        state.weatherSubModes,
        state.weatherPayload,
        state.weatherHourOffset,
        isInPipMode,
        state.cameraTick
    ) {
        val payload = state.weatherPayload
        val useRadarTilesOnly = state.weatherOverlayMode == WeatherOverlayMode.RADAR &&
            !payload?.rainViewerFrames.isNullOrEmpty() &&
            payload?.rainViewerHost?.isNotBlank() == true
        if (isInPipMode || state.weatherOverlayMode == WeatherOverlayMode.NONE || payload == null || useRadarTilesOnly) {
            state.weatherRasterOverlay = null
            return@LaunchedEffect
        }
        val visBounds = runCatching { state.mapRef?.projection?.visibleRegion?.latLngBounds }.getOrNull()
        val visLatSpan = visBounds?.let { abs(it.latitudeNorth - it.latitudeSouth) }?.takeIf { it.isFinite() && it > 0.01 }
        val visLonSpan = visBounds?.longitudeSpan?.takeIf { it.isFinite() && it > 0.01 }
        val window = WeatherRasterEngine.computeRenderWindow(
            mode = state.weatherOverlayMode,
            payload = payload,
            visibleCenterLat = state.cameraCenterLat,
            visibleCenterLon = state.cameraCenterLon,
            visibleLatSpan = visLatSpan,
            visibleLonSpan = visLonSpan,
            cameraZoom = state.cameraZoomLive
        )
        val pKey = WeatherRasterEngine.payloadIdentityKey(payload, state.weatherOverlayMode)
        val scopeTag = window?.tag ?: "NONE"
        val subTag = state.weatherSubModes.tagFor(state.weatherOverlayMode)
        val cacheKey = "${state.weatherOverlayMode.name}|$subTag|$pKey|${state.weatherHourOffset}|$scopeTag"
        val cached = state.rasterFrameCache[cacheKey]?.takeIf { !it.bitmap.isRecycled }
        val overlayToApply = if (cached != null) {
            cached
        } else {
            val rendered = withContext(Dispatchers.Default) {
                WeatherRasterEngine.renderOverlay(
                    mode = state.weatherOverlayMode,
                    payload = payload,
                    hourOffset = state.weatherHourOffset,
                    width = 360,
                    height = 360,
                    visibleCenterLat = state.cameraCenterLat,
                    visibleCenterLon = state.cameraCenterLon,
                    visibleLatSpan = visLatSpan,
                    visibleLonSpan = visLonSpan,
                    cameraZoom = state.cameraZoomLive,
                    subModes = state.weatherSubModes,
                    isCancelled = { !isActive }
                )
            }
            if (rendered != null) {
                state.rasterFrameCache[cacheKey] = rendered
            }
            rendered
        }
        if (overlayToApply != null && state.weatherRasterOverlay !== overlayToApply) {
            state.weatherRasterOverlay = overlayToApply
        }
    }

    LaunchedEffect(
        state.isPlayingWeatherLoop,
        state.weatherOverlayMode,
        state.weatherSubModes,
        state.weatherPayload,
        state.weatherHourOffset,
        isInPipMode,
        state.cameraTick
    ) {
        val payload = state.weatherPayload
        val canPreRender = state.isPlayingWeatherLoop &&
            !isInPipMode &&
            payload != null &&
            state.weatherOverlayMode != WeatherOverlayMode.NONE &&
            state.weatherOverlayMode != WeatherOverlayMode.RADAR &&
            (state.weatherOverlayMode != WeatherOverlayMode.AQI || payload.aqiPoints.any { it.hourlyUsAqi.size > 1 })
        if (!canPreRender || payload == null) return@LaunchedEffect

        delay(90L)
        val visBounds = runCatching { state.mapRef?.projection?.visibleRegion?.latLngBounds }.getOrNull()
        val visLatSpan = visBounds?.let { abs(it.latitudeNorth - it.latitudeSouth) }?.takeIf { it.isFinite() && it > 0.01 }
        val visLonSpan = visBounds?.longitudeSpan?.takeIf { it.isFinite() && it > 0.01 }
        val window = WeatherRasterEngine.computeRenderWindow(
            mode = state.weatherOverlayMode,
            payload = payload,
            visibleCenterLat = state.cameraCenterLat,
            visibleCenterLon = state.cameraCenterLon,
            visibleLatSpan = visLatSpan,
            visibleLonSpan = visLonSpan,
            cameraZoom = state.cameraZoomLive
        )
        val pKey = WeatherRasterEngine.payloadIdentityKey(payload, state.weatherOverlayMode)
        val scopeTag = window?.tag ?: "NONE"
        val subTag = state.weatherSubModes.tagFor(state.weatherOverlayMode)
        val totalSteps = if (state.weatherOverlayMode == WeatherOverlayMode.AQI) {
            (payload.aqiPoints.maxOfOrNull { it.hourlyUsAqi.size } ?: 1).coerceAtLeast(1)
        } else 72
        val nextHour = (state.weatherHourOffset + 1) % totalSteps
        val nextKey = "${state.weatherOverlayMode.name}|$subTag|$pKey|$nextHour|$scopeTag"
        if (state.rasterFrameCache[nextKey]?.bitmap?.isRecycled == false) return@LaunchedEffect
        val preRendered = withContext(Dispatchers.Default) {
            WeatherRasterEngine.renderOverlay(
                mode = state.weatherOverlayMode,
                payload = payload,
                hourOffset = nextHour,
                width = 360,
                height = 360,
                visibleCenterLat = state.cameraCenterLat,
                visibleCenterLon = state.cameraCenterLon,
                visibleLatSpan = visLatSpan,
                visibleLonSpan = visLonSpan,
                cameraZoom = state.cameraZoomLive,
                subModes = state.weatherSubModes,
                isCancelled = { !isActive }
            )
        }
        if (preRendered != null) {
            state.rasterFrameCache[nextKey] = preRendered
        }
    }

    LaunchedEffect(
        state.showCloudsOverlay,
        state.weatherPayload,
        state.weatherHourOffset,
        isInPipMode,
        state.cameraTick
    ) {
        val payload = state.weatherPayload
        if (isInPipMode || !state.showCloudsOverlay || payload == null) {
            state.cloudsRasterOverlay = null
            return@LaunchedEffect
        }
        val visBounds = runCatching { state.mapRef?.projection?.visibleRegion?.latLngBounds }.getOrNull()
        val visLatSpan = visBounds?.let { abs(it.latitudeNorth - it.latitudeSouth) }?.takeIf { it.isFinite() && it > 0.01 }
        val visLonSpan = visBounds?.longitudeSpan?.takeIf { it.isFinite() && it > 0.01 }
        val window = WeatherRasterEngine.computeRenderWindow(
            mode = WeatherOverlayMode.CLOUDS,
            payload = payload,
            visibleCenterLat = state.cameraCenterLat,
            visibleCenterLon = state.cameraCenterLon,
            visibleLatSpan = visLatSpan,
            visibleLonSpan = visLonSpan,
            cameraZoom = state.cameraZoomLive
        )
        val pKey = WeatherRasterEngine.payloadIdentityKey(payload, WeatherOverlayMode.CLOUDS)
        val scopeTag = window?.tag ?: "NONE"
        val cloudHour = if (state.weatherOverlayMode == WeatherOverlayMode.RADAR) 0 else state.weatherHourOffset.coerceIn(0, 71)
        val cacheKey = "CLOUDS|$pKey|$cloudHour|$scopeTag"
        val cached = state.rasterFrameCache[cacheKey]?.takeIf { !it.bitmap.isRecycled }
        val overlay = if (cached != null) {
            cached
        } else {
            val rendered = withContext(Dispatchers.Default) {
                WeatherRasterEngine.renderOverlay(
                    mode = WeatherOverlayMode.CLOUDS,
                    payload = payload,
                    hourOffset = cloudHour,
                    width = 360,
                    height = 360,
                    visibleCenterLat = state.cameraCenterLat,
                    visibleCenterLon = state.cameraCenterLon,
                    visibleLatSpan = visLatSpan,
                    visibleLonSpan = visLonSpan,
                    cameraZoom = state.cameraZoomLive,
                    isCancelled = { !isActive }
                )
            }
            if (rendered != null) {
                state.rasterFrameCache[cacheKey] = rendered
            }
            rendered
        }
        if (overlay != null && state.cloudsRasterOverlay !== overlay) {
            state.cloudsRasterOverlay = overlay
        }
    }
}

@Composable
internal fun MapNavigationAndLayerEffects(
    state: MapScreenState,
    lifecycleOwner: LifecycleOwner,
    mapView: MapView,
    activeCustomLayer: CustomTileLayer?,
    navigationTarget: NavigationTarget?,
    gpsFix: GpsFix?,
    originLat: Double,
    originLon: Double,
    routeOriginLat: Double,
    routeOriginLon: Double,
    trackProgress: TrackProgressSnapshot?,
    autoRerouteEnabled: Boolean,
    voiceGuidanceEnabled: Boolean,
    measurementUnit: MeasurementUnit,
    weatherUnit: WeatherUnit,
    trackRecording: TrackRecordingState,
    selectedPinId: Long?,
    pins: List<FieldPinEntity>,
    tracks: List<FieldTrackEntity>,
    selectedTrackId: Long?,
    showOfflineBorders: Boolean,
    isInPipMode: Boolean,
    onStartLiveGps: (Boolean) -> Boolean,
    onStopLiveGpsIfIdle: () -> Unit,
    onUpdateLiveNavSnapshot: (LiveNavigationSnapshot) -> Unit,
    onSpeakNavCue: (String, Boolean) -> Unit,
    onTriggerWakeTurn: () -> Unit,
    onNotify: (String) -> Unit
) {
    val activeStyleKey = state.activeStyleKey(activeCustomLayer)

    fun syncLayersNow(map: MapLibreMap) {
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

    val isTrackingOrNavigating = trackRecording.isRecording || state.isNavigatingActive
    LaunchedEffect(isTrackingOrNavigating) {
        state.isNightHour = MapTools.isNightTimeLocal()
        if (isTrackingOrNavigating) {
            while (true) {
                delay(60_000L)
                state.isNightHour = MapTools.isNightTimeLocal()
            }
        }
    }

    LaunchedEffect(trackProgress?.closestSegmentIndex) {
        val idx = trackProgress?.closestSegmentIndex ?: return@LaunchedEffect
        if (idx > state.followTrackCursorIdx) state.followTrackCursorIdx = idx
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> {
                    mapView.onResume()
                    if (state.hasLocationPermission()) onStartLiveGps(false)
                }
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        state.refreshOfflineRegions(onNotify)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onStopLiveGpsIfIdle()
        }
    }

    LaunchedEffect(activeStyleKey, state.mapRef) {
        state.mapRef?.let { map ->
            state.applyActiveMapStyle(map, activeStyleKey) { syncLayersNow(map) }
        }
    }

    LaunchedEffect(
        state.isNavigatingActive,
        navigationTarget,
        state.followTrack,
        trackProgress,
        state.routeState,
        originLat,
        originLon,
        state.isRoadOffRoute,
        state.roadOffRouteMeters,
        state.isReroutingLive,
        voiceGuidanceEnabled,
        trackRecording.isRecording,
        trackRecording.isPaused
    ) {
        val tgt = navigationTarget
        if (!state.isNavigatingActive || tgt == null) {
            onUpdateLiveNavSnapshot(LiveNavigationSnapshot(voiceEnabled = voiceGuidanceEnabled))
            return@LaunchedEffect
        }
        val activeRoute = (state.routeState as? RouteState.Ready)?.route
        val upcoming = if (state.followTrack == null && activeRoute != null) {
            RoadRouter.findUpcomingManeuver(originLat, originLon, activeRoute.maneuvers)
        } else null
        val directKm = GeoMath.haversineKm(originLat, originLon, tgt.latitude, tgt.longitude)
        val snap = trackProgress
        val offRoute = if (state.followTrack != null) snap?.isOffTrack == true else state.isRoadOffRoute
        val crossM = if (state.followTrack != null) (snap?.crossTrackMeters ?: 0.0) else state.roadOffRouteMeters
        val remainingKm = when {
            state.followTrack != null && snap != null -> snap.remainingKm
            activeRoute != null -> activeRoute.distanceKm
            else -> directKm
        }
        val isNoRoadRoute = (state.routeState as? RouteState.OfflineFallback)?.isNoRoadRoute == true
        val etaStr = when {
            state.followTrack != null -> "${RoadRouter.formatEta(GeoMath.estimateDirectDurationSec(remainingKm, RouteProfile.WALK))} walk"
            activeRoute != null -> "${RoadRouter.formatEta(activeRoute.durationSec)} ${activeRoute.profile.etaUnit}"
            isNoRoadRoute -> "${RoadRouter.formatEta(GeoMath.estimateFlightDurationSec(remainingKm))} air"
            else -> "${RoadRouter.formatEta(GeoMath.estimateDirectDurationSec(remainingKm, state.routeProfile))} est."
        }
        val dirKey = when {
            state.followTrack != null -> "straight"
            else -> upcoming?.first?.directionKey ?: "straight"
        }
        val nextDistKm = if (state.followTrack != null) (snap?.lookaheadDistanceM ?: 0.0) / 1000.0
        else (upcoming?.second ?: directKm)
        val instr = when {
            state.followTrack != null && snap != null -> if (offRoute) "Rejoin trail (${GeoMath.cardinal(snap.rejoinBearingDeg)})"
            else "Follow ${state.followTrack!!.name}"
            else -> upcoming?.first?.instruction ?: "Head toward ${tgt.name}"
        }
        onUpdateLiveNavSnapshot(
            LiveNavigationSnapshot(
                isActive = true,
                isFollowTrack = state.followTrack != null,
                targetName = tgt.name,
                instruction = instr,
                streetName = upcoming?.first?.streetName.orEmpty(),
                directionKey = dirKey,
                nextTurnDistanceKm = nextDistKm,
                remainingDistanceKm = remainingKm,
                etaText = etaStr,
                progressFraction = snap?.progressFraction ?: 0f,
                crossTrackMeters = crossM,
                isOffRoute = offRoute,
                isRerouting = state.isReroutingLive,
                hasArrived = snap?.hasArrived == true,
                voiceEnabled = voiceGuidanceEnabled,
                isRecording = trackRecording.isRecording,
                isRecordingPaused = trackRecording.isPaused
            )
        )

        if (state.followTrack != null && snap != null) {
            if (snap.hasArrived && state.spokenCueKeys.add("track_arrived")) {
                onSpeakNavCue("You have reached the end of ${state.followTrack!!.name}.", true)
                onTriggerWakeTurn()
            } else if (snap.isOffTrack) {
                val cue = NavVoiceCueScheduler.evaluateOffRouteCue(snap.crossTrackMeters, snap.rejoinBearingDeg, true, measurementUnit)
                if (state.spokenCueKeys.add(cue.key)) {
                    onSpeakNavCue(cue.text, true)
                    onTriggerWakeTurn()
                }
            } else {
                NavVoiceCueScheduler.evaluateTrackMilestoneCue(snap.progressFraction, state.followTrack!!.name)?.let { cue ->
                    if (state.spokenCueKeys.add(cue.key)) onSpeakNavCue(cue.text, false)
                }
            }
        } else if (upcoming != null) {
            NavVoiceCueScheduler.evaluateManeuverCue(upcoming.first, upcoming.second, state.routeProfile, measurementUnit)?.let { cue ->
                if (state.spokenCueKeys.add(cue.key)) {
                    onSpeakNavCue(cue.text, cue.urgent)
                    if (cue.urgent) onTriggerWakeTurn()
                }
            }
        }
    }

    LaunchedEffect(gpsFix?.latitude, gpsFix?.longitude, state.isNavigatingActive, autoRerouteEnabled, state.followTrack) {
        val fix = gpsFix ?: return@LaunchedEffect
        val tgt = navigationTarget ?: return@LaunchedEffect
        if (!state.isNavigatingActive || state.followTrack != null || state.customOrigin != null) {
            state.offRouteStreak = 0
            state.isRoadOffRoute = false
            state.roadOffRouteMeters = 0.0
            return@LaunchedEffect
        }
        val activeRoute = (state.routeState as? RouteState.Ready)?.route ?: return@LaunchedEffect
        if (activeRoute.points.size < 2) return@LaunchedEffect
        val distM = TrackFollowerEngine.nearestDistanceToPolylineMeters(fix.latitude, fix.longitude, activeRoute.points)
        state.roadOffRouteMeters = distM
        val thresholdM = TrackFollowerEngine.offRouteThresholdMeters(state.routeProfile)
        if (distM > thresholdM) {
            state.offRouteStreak++
            if (state.offRouteStreak >= 3) {
                state.isRoadOffRoute = true
                val offCue = NavVoiceCueScheduler.evaluateOffRouteCue(distM, null, false, measurementUnit)
                if (state.spokenCueKeys.add(offCue.key)) {
                    onSpeakNavCue(offCue.text, true)
                    onTriggerWakeTurn()
                }
                val now = System.currentTimeMillis()
                if (autoRerouteEnabled && !state.isReroutingLive && now - state.lastAutoRerouteMs >= 15_000L) {
                    state.lastAutoRerouteMs = now
                    state.isReroutingLive = true
                    onSpeakNavCue("Recalculating route.", false)
                    val rerouteResult = RoadRouter.computeRoutes(
                        originLat = fix.latitude,
                        originLon = fix.longitude,
                        destLat = tgt.latitude,
                        destLon = tgt.longitude,
                        profile = state.routeProfile
                    )
                    state.isReroutingLive = false
                    rerouteResult.onSuccess { updatedRoutes ->
                        val primary = updatedRoutes.first()
                        state.routeState = RouteState.Ready(
                            route = primary,
                            allRoutes = updatedRoutes,
                            selectedIndex = 0
                        )
                        state.isRoadOffRoute = false
                        state.offRouteStreak = 0
                        state.spokenCueKeys.clear()
                        onSpeakNavCue("Route updated.", false)
                    }
                }
            }
        } else {
            state.offRouteStreak = 0
            state.isRoadOffRoute = false
        }
    }

    LaunchedEffect(navigationTarget, state.routeProfile, state.customOrigin, gpsFix?.latitude, gpsFix?.longitude, state.followTrack) {
        if (state.followTrack != null) {
            return@LaunchedEffect
        }
        val target = navigationTarget
        if (target == null) {
            state.routeState = RouteState.Idle
            state.isNavigatingActive = false
            state.customOrigin = null
            state.isPickingStartOnMap = false
            if (state.hadNavigationTarget) {
                state.hadNavigationTarget = false
                state.isFollowingCamera = true
            }
            state.navRecordedTrackName = null
            state.lastRoutedOrigin = null
            state.lastRoutedKey = null
            state.lastRoutedHeadingDeg = null
            state.lastAutoFitKey = null
            return@LaunchedEffect
        }
        state.hadNavigationTarget = true
        if (!state.isNavigatingActive) {
            // Release GPS camera-follow immediately so route overview stays zoomed out
            state.isFollowingCamera = false
        }
        val originKey = state.customOrigin?.let { "${it.latitude},${it.longitude}" } ?: "gps"
        val requestKey = "$originKey->${target.latitude},${target.longitude}:${state.routeProfile.name}"
        val curOriginLat = state.customOrigin?.latitude ?: gpsFix?.latitude ?: state.cameraCenterLat
        val curOriginLon = state.customOrigin?.longitude ?: gpsFix?.longitude ?: state.cameraCenterLon
        val prevOrigin = state.lastRoutedOrigin
        val keyChanged = requestKey != state.lastRoutedKey
        val movedKm = if (state.customOrigin == null && gpsFix != null && prevOrigin != null) {
            GeoMath.haversineKm(prevOrigin.first, prevOrigin.second, curOriginLat, curOriginLon)
        } else 0.0
        val currentHeading = if (state.customOrigin == null) {
            gpsFix?.takeIf { it.hasBearing && it.bearingDeg != 0f }?.bearingDeg
        } else null
        val turnedAround = currentHeading != null && state.lastRoutedHeadingDeg != null && movedKm >= 0.015 &&
            abs(((currentHeading - state.lastRoutedHeadingDeg!! + 540f) % 360f) - 180f) >= 110f
        val movedSignificantly = movedKm >= 0.025 || turnedAround

        if (!keyChanged && prevOrigin != null && !movedSignificantly) {
            return@LaunchedEffect
        }

        if (keyChanged || state.routeState !is RouteState.Ready) {
            state.routeState = RouteState.Loading
        }
        state.lastRoutedKey = requestKey
        state.lastRoutedOrigin = curOriginLat to curOriginLon
        state.lastRoutedHeadingDeg = currentHeading

        val result = RoadRouter.computeRoutes(
            originLat = curOriginLat,
            originLon = curOriginLon,
            destLat = target.latitude,
            destLon = target.longitude,
            profile = state.routeProfile
        )
        state.routeState = result.fold(
            onSuccess = { routes ->
                RouteState.Ready(
                    route = routes.first(),
                    allRoutes = routes,
                    selectedIndex = 0
                )
            },
            onFailure = { err ->
                RouteState.OfflineFallback(
                    reason = err.message ?: "No network connection",
                    isNoRoadRoute = err is NoRoadRouteException
                )
            }
        )
    }

    // Dedicated camera auto-fit for route preview: runs reliably as soon as mapRef & route are ready
    // and fits all alternate routes + origin + destination cleanly inside the unobstructed viewport.
    LaunchedEffect(
        state.routeState,
        navigationTarget,
        state.isNavigatingActive,
        state.mapRef,
        state.mapContainerSize.width,
        state.mapContainerSize.height
    ) {
        val target = navigationTarget ?: return@LaunchedEffect
        if (state.isNavigatingActive) return@LaunchedEffect
        val map = state.mapRef ?: return@LaunchedEffect
        val routeState = state.routeState
        if (routeState !is RouteState.Ready && routeState !is RouteState.OfflineFallback) return@LaunchedEffect

        val originKey = state.customOrigin?.let { "${it.latitude},${it.longitude}" } ?: "gps"
        val fitKey = "$originKey->${target.latitude},${target.longitude}:${state.routeProfile.name}:${if (routeState is RouteState.Ready) "ready" else "fb"}"
        if (state.lastAutoFitKey == fitKey) return@LaunchedEffect

        val curOriginLat = state.customOrigin?.latitude ?: gpsFix?.latitude ?: state.cameraCenterLat
        val curOriginLon = state.customOrigin?.longitude ?: gpsFix?.longitude ?: state.cameraCenterLon
        val distKm = GeoMath.haversineKm(curOriginLat, curOriginLon, target.latitude, target.longitude)
        val crossesDateLine = abs(target.longitude - curOriginLon) > 180.0

        state.isFollowingCamera = false
        val fitRan = runCatching {
            if (crossesDateLine || distKm > 3500.0) {
                val (midLat, midLon) = GeoMath.greatCircleMidpoint(
                    curOriginLat, curOriginLon, target.latitude, target.longitude
                )
                val zoom = when {
                    distKm > 12000.0 -> 1.15
                    distKm > 7000.0 -> 1.65
                    distKm > 4000.0 -> 2.15
                    else -> 2.65
                }
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(midLat, midLon), zoom), 700)
                true
            } else {
                val allPts = ArrayList<Pair<Double, Double>>()
                if (routeState is RouteState.Ready) {
                    routeState.allRoutes.forEach { r -> allPts.addAll(r.points) }
                } else {
                    GeoMath.greatCircleSegments(curOriginLat, curOriginLon, target.latitude, target.longitude)
                        .forEach { seg -> allPts.addAll(seg) }
                }
                allPts.add(curOriginLat to curOriginLon)
                allPts.add(target.latitude to target.longitude)

                val minLat = allPts.minOf { it.first }
                val maxLat = allPts.maxOf { it.first }
                val minLon = allPts.minOf { it.second }
                val maxLon = allPts.maxOf { it.second }
                val spanPadLat = if ((maxLat - minLat) < 0.002) 0.0015 else 0.0
                val spanPadLon = if ((maxLon - minLon) < 0.002) 0.0015 else 0.0

                val bounds = LatLngBounds.Builder()
                    .include(LatLng((minLat - spanPadLat).coerceAtLeast(-85.0), (minLon - spanPadLon).coerceAtLeast(-180.0)))
                    .include(LatLng((maxLat + spanPadLat).coerceAtMost(85.0), (maxLon + spanPadLon).coerceAtMost(180.0)))
                    .build()

                val wPx = state.mapContainerSize.width
                val hPx = state.mapContainerSize.height
                val d = state.density.coerceAtLeast(1f)
                val horizPad = if (wPx > 0) (42f * d).toInt().coerceAtMost((wPx * 0.20f).toInt()) else 96
                val topPad = if (hPx > 0) (118f * d).toInt().coerceAtMost((hPx * 0.24f).toInt()) else 200
                val bottomPad = if (hPx > 0) (290f * d).toInt().coerceAtMost((hPx * 0.44f).toInt()) else 420
                map.animateCamera(
                    CameraUpdateFactory.newLatLngBounds(bounds, horizPad, topPad, horizPad, bottomPad),
                    700
                )
                true
            }
        }.getOrDefault(false)

        if (fitRan) {
            state.lastAutoFitKey = fitKey
        }
    }

    LaunchedEffect(gpsFix, state.isNavigatingActive, state.isFollowingCamera, state.mapRef) {
        if (state.isNavigatingActive && state.isFollowingCamera && gpsFix != null && state.mapRef != null) {
            state.focusNavigationCamera(gpsFix.latitude, gpsFix.longitude, gpsFix, navigationTarget, trackProgress, durationMs = 550)
        }
    }

    LaunchedEffect(
        gpsFix?.latitude,
        gpsFix?.longitude,
        state.isFollowingCamera,
        state.isNavigatingActive,
        state.isSelectingOfflineArea,
        state.rulerModeEnabled,
        state.tempSearchPin,
        selectedPinId,
        navigationTarget,
        state.mapRef
    ) {
        val fix = gpsFix ?: return@LaunchedEffect
        val map = state.mapRef ?: return@LaunchedEffect
        if (
            state.isFollowingCamera &&
            !state.isNavigatingActive &&
            !state.isSelectingOfflineArea &&
            !state.rulerModeEnabled &&
            state.tempSearchPin == null &&
            selectedPinId == null &&
            navigationTarget == null
        ) {
            val maxZoom = state.styleMode.maxResolutionZoom(activeCustomLayer?.maxZoom)
            val targetZoom = (if (map.cameraPosition.zoom < 13.0) 14.5 else map.cameraPosition.zoom)
                .coerceAtMost(maxZoom)
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(fix.latitude, fix.longitude), targetZoom),
                450
            )
        }
    }

    LaunchedEffect(
        pins,
        tracks,
        selectedTrackId,
        trackRecording.points,
        trackRecording.isRecording,
        navigationTarget,
        state.routeState,
        state.isNavigatingActive,
        gpsFix,
        state.deviceHeadingDeg,
        originLat,
        originLon,
        state.showPinsLayer,
        state.showSavedTracksLayer,
        state.tempSearchPin,
        state.rulerPoints.size,
        state.rulerPoints.lastOrNull(),
        measurementUnit,
        weatherUnit,
        state.savedRegions,
        showOfflineBorders,
        state.isSelectingOfflineArea,
        state.selectedOfflineLayers,
        state.styleMode,
        state.customOrigin,
        isInPipMode,
        state.followTrack,
        trackProgress,
        state.weatherOverlayMode,
        state.weatherPayload,
        state.weatherRasterOverlay,
        state.cloudsRasterOverlay,
        state.showCloudsOverlay,
        state.weatherGridGeoJson,
        state.pinnedWeatherSpot,
        state.weatherHourOffset,
        state.showWildfiresLayer,
        state.showCyclonesLayer,
        state.showLabelsOverlay,
        state.showValuesOverlay,
        state.showNightBoundaryOverlay,
        state.showCoordinateGridOverlay,
        state.mapPoiItems,
        (state.cameraZoomLive * 2.0).toInt(),
        state.trafficSnapshot,
        state.activePlaceBorderGeoJson,
        state.mapRef
    ) {
        state.mapRef?.let { syncLayersNow(it) }
    }

    var lastPoiCatsNotified by remember { mutableStateOf<Set<MapPoiCategory>>(emptySet()) }
    LaunchedEffect(state.enabledPoiCategories, state.cameraTick, state.mapRef, isInPipMode) {
        if (isInPipMode) return@LaunchedEffect
        val cats = state.enabledPoiCategories
        if (cats.isEmpty()) {
            state.poiFetchJob?.cancel()
            state.mapPoiItems = emptyList()
            state.isLoadingMapPois = false
            state.poiStatusHint = null
            lastPoiCatsNotified = emptySet()
            return@LaunchedEffect
        }
        val map = state.mapRef ?: return@LaunchedEffect
        val immediateZoom = map.cameraPosition.zoom
        if (state.mapPoiItems.isNotEmpty()) {
            val pruned = state.mapPoiItems.filter { it.category in cats && immediateZoom >= it.minZoom }
            if (pruned.size != state.mapPoiItems.size) {
                state.mapPoiItems = pruned
            }
        }
        kotlinx.coroutines.delay(260L)
        val zoom = map.cameraPosition.zoom
        val bounds = runCatching { map.projection.visibleRegion.latLngBounds }.getOrNull() ?: return@LaunchedEffect
        val catsJustChanged = cats != lastPoiCatsNotified
        lastPoiCatsNotified = cats

        state.poiFetchJob?.cancel()
        state.poiFetchJob = state.scope.launch {
            if (zoom < 7.5) {
                state.mapPoiItems = emptyList()
                state.isLoadingMapPois = false
                state.poiStatusHint = if (catsJustChanged) "Zoom in to see local places" else null
                return@launch
            }
            state.isLoadingMapPois = true
            val res = MapPlacesEngine.fetchPoisInBounds(
                south = bounds.latitudeSouth,
                west = bounds.longitudeWest,
                north = bounds.latitudeNorth,
                east = bounds.longitudeEast,
                requestedCategories = cats,
                zoom = zoom
            )
            state.isLoadingMapPois = false
            res.fold(
                onSuccess = { fetched ->
                    state.mapPoiItems = fetched.items
                    state.poiStatusHint = when {
                        fetched.skippedDenseBecauseZoomedOut && fetched.items.isEmpty() && catsJustChanged ->
                            "Zoom in closer to load selected places"
                        fetched.skippedDenseBecauseZoomedOut && catsJustChanged ->
                            "More street places unlock as you zoom in"
                        else -> null
                    }
                },
                onFailure = {
                    val keptInView = state.mapPoiItems.filter { item ->
                        item.category in cats &&
                            zoom >= item.minZoom &&
                            item.latitude in bounds.latitudeSouth..bounds.latitudeNorth &&
                            item.longitude in bounds.longitudeWest..bounds.longitudeEast
                    }
                    state.mapPoiItems = keptInView
                    if (keptInView.isEmpty()) {
                        state.poiStatusHint = "Places temporarily unavailable"
                    }
                }
            )
        }
    }

    LaunchedEffect(
        state.tempSearchPin?.latitude,
        state.tempSearchPin?.longitude,
        state.tempSearchPin?.name
    ) {
        val pin = state.tempSearchPin ?: return@LaunchedEffect
        if (!pin.previewPhotoUrl.isNullOrBlank()) return@LaunchedEffect
        if (pin.name == "Dropped Pin" || pin.name == "Pinned Coordinate") return@LaunchedEffect
        val photo = PlaceDetailsEngine.fetchPreviewPhoto(
            lat = pin.latitude,
            lon = pin.longitude,
            nameHint = pin.name,
            wikipediaTag = pin.wikipediaTag
        ) ?: return@LaunchedEffect
        val cur = state.tempSearchPin
        if (cur != null && cur.latitude == pin.latitude && cur.longitude == pin.longitude && cur.previewPhotoUrl.isNullOrBlank()) {
            state.tempSearchPin = cur.copy(previewPhotoUrl = photo.url)
        }
    }

    LaunchedEffect(
        state.tempSearchPin?.latitude,
        state.tempSearchPin?.longitude,
        state.tempSearchPin?.name,
        state.tempSearchPin?.category,
        state.tempSearchPin?.osmType,
        state.tempSearchPin?.osmId
    ) {
        val pin = state.tempSearchPin
        if (pin == null) {
            state.activePlaceBorderGeoJson = null
            state.activePlaceBorderBoundsKey = null
            return@LaunchedEffect
        }
        val shouldFetchBorder = com.example.core.OnlinePlaceGeocoder.isBorderAreaPlace(pin.category) ||
            pin.osmType == "R" ||
            pin.osmType == "W"
        if (!shouldFetchBorder) {
            state.activePlaceBorderGeoJson = null
            state.activePlaceBorderBoundsKey = null
            return@LaunchedEffect
        }
        state.activePlaceBorderGeoJson = null
        val borderRes = com.example.core.OnlinePlaceGeocoder.fetchPlaceBorder(pin) ?: return@LaunchedEffect
        val fc = runCatching { FeatureCollection.fromJson(borderRes.featureCollectionJson) }.getOrNull()
        val cur = state.tempSearchPin
        if (cur == null || cur.latitude != pin.latitude || cur.longitude != pin.longitude) return@LaunchedEffect
        if (fc != null) {
            state.activePlaceBorderGeoJson = fc
        }
        val effectiveBounds = borderRes.bounds ?: cur.bounds
        if (effectiveBounds != null) {
            if (cur.bounds == null || borderRes.bounds != null) {
                state.tempSearchPin = cur.copy(
                    bounds = effectiveBounds,
                    category = cur.category ?: borderRes.resolvedType
                )
            }
            val borderFitKey = "${cur.osmType ?: ""}:${cur.osmId ?: 0L}:${cur.name}:${effectiveBounds.south},${effectiveBounds.west},${effectiveBounds.north},${effectiveBounds.east}"
            val initialBounds = pin.bounds
            val hadSameInitialBounds = initialBounds != null &&
                kotlin.math.abs(initialBounds.north - effectiveBounds.north) < 0.002 &&
                kotlin.math.abs(initialBounds.south - effectiveBounds.south) < 0.002 &&
                kotlin.math.abs(initialBounds.east - effectiveBounds.east) < 0.002 &&
                kotlin.math.abs(initialBounds.west - effectiveBounds.west) < 0.002
            if (!hadSameInitialBounds && state.activePlaceBorderBoundsKey != borderFitKey && state.mapRef != null) {
                state.activePlaceBorderBoundsKey = borderFitKey
                val maxZoom = state.styleMode.maxResolutionZoom(activeCustomLayer?.maxZoom)
                state.fitCameraToPlaceBounds(
                    bounds = effectiveBounds,
                    fallbackLat = cur.latitude,
                    fallbackLon = cur.longitude,
                    fallbackZoom = cur.recommendedZoom,
                    maxZoom = maxZoom
                )
            }
        }
    }

    LaunchedEffect(state.showTrafficLayer, state.cameraTick, state.mapRef, isInPipMode) {
        if (isInPipMode) return@LaunchedEffect
        if (!state.showTrafficLayer) {
            state.trafficFetchJob?.cancel()
            state.trafficSnapshot = TrafficSnapshot()
            state.isLoadingTraffic = false
            state.trafficStatusHint = null
            return@LaunchedEffect
        }
        val map = state.mapRef ?: return@LaunchedEffect
        delay(600L)
        val bounds = runCatching { map.projection.visibleRegion.latLngBounds }.getOrNull() ?: return@LaunchedEffect
        state.trafficFetchJob?.cancel()
        state.trafficFetchJob = state.scope.launch {
            state.isLoadingTraffic = true
            val res = TrafficDataEngine.fetchTrafficInBounds(
                south = bounds.latitudeSouth,
                west = bounds.longitudeWest,
                north = bounds.latitudeNorth,
                east = bounds.longitudeEast
            )
            state.isLoadingTraffic = false
            res.fold(
                onSuccess = { snap ->
                    state.trafficSnapshot = snap
                    state.trafficStatusHint = if (snap.skippedZoomedOut) {
                        "Zoom in for traffic"
                    } else null
                },
                onFailure = {
                    if (state.trafficSnapshot.jams.isEmpty() && state.trafficSnapshot.alerts.isEmpty()) {
                        state.trafficStatusHint = "Traffic unavailable"
                    }
                }
            )
        }
    }

    LaunchedEffect(state.trafficStatusHint) {
        if (state.trafficStatusHint != null) {
            delay(3500L)
            state.trafficStatusHint = null
        }
    }

    LaunchedEffect(state.poiStatusHint) {
        if (state.poiStatusHint != null) {
            delay(4000L)
            state.poiStatusHint = null
        }
    }

    LaunchedEffect(state.showCoordinateGridOverlay, state.cameraTick, state.mapRef) {
        if (!state.showCoordinateGridOverlay || isInPipMode) return@LaunchedEffect
        val style = state.mapRef?.style ?: return@LaunchedEffect
        val gridRes = MapOverlayGeoJson.buildCoordinateGrid(state.cameraCenterLat, state.cameraCenterLon, state.cameraZoomLive)
        style.getSourceAs<GeoJsonSource>(COORD_GRID_LINE_SOURCE_ID)?.setGeoJson(gridRes.lines)
        style.getSourceAs<GeoJsonSource>(COORD_GRID_LABEL_SOURCE_ID)?.setGeoJson(gridRes.labels)
    }

    LaunchedEffect(gpsFix, state.pendingCenterOnGps, state.mapRef) {
        if (state.pendingCenterOnGps && gpsFix != null && state.mapRef != null) {
            state.pendingCenterOnGps = false
            val maxZoom = state.styleMode.maxResolutionZoom(activeCustomLayer?.maxZoom)
            state.mapRef?.animateCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(gpsFix.latitude, gpsFix.longitude), 14.5.coerceAtMost(maxZoom))
            )
        }
    }

    LaunchedEffect(state.mapRef, state.styleMode, activeCustomLayer?.maxZoom) {
        val map = state.mapRef ?: return@LaunchedEffect
        val maxZoom = state.styleMode.maxResolutionZoom(activeCustomLayer?.maxZoom)
        runCatching {
            map.setMaxZoomPreference(maxZoom)
            if (map.cameraPosition.zoom > maxZoom + 0.01) {
                state.cameraZoomLive = maxZoom
                map.animateCamera(CameraUpdateFactory.zoomTo(maxZoom), 300)
            }
        }
    }

    val density = LocalDensity.current.density
    // Keep the Web Mercator world filling flush up to the top app header at max zoom-out
    // so blank black voids above/below ±85° never appear.
    LaunchedEffect(state.mapRef, state.mapContainerSize.height, density, state.cameraZoomLive) {
        val map = state.mapRef ?: return@LaunchedEffect
        val hPx = state.mapContainerSize.height
        if (hPx <= 0 || density <= 0f) return@LaunchedEffect
        val heightDp = (hPx / density).toDouble()
        val exactFillZoom = kotlin.math.ln((heightDp / 512.0).coerceAtLeast(1.0)) / kotlin.math.ln(2.0)
        val minZoom = (exactFillZoom + 0.15).coerceIn(1.25, 3.0)
        runCatching {
            map.setMinZoomPreference(minZoom)
            val effZoom = state.cameraZoomLive.coerceAtLeast(minZoom)
            val worldHeightDp = 512.0 * Math.pow(2.0, effZoom)
            val halfFrac = ((heightDp * 0.5) / worldHeightDp).coerceIn(0.01, 0.495)
            val maxCenterLat = (kotlin.math.atan(kotlin.math.sinh(kotlin.math.PI * (1.0 - 2.0 * halfFrac))) * 180.0 / kotlin.math.PI)
                .coerceIn(0.0, 84.5)
            map.setLatLngBoundsForCameraTarget(
                LatLngBounds.from(maxCenterLat, 180.0, -maxCenterLat, -180.0)
            )
        }
    }
}

@Composable
internal fun MapLibreNativeView(
    state: MapScreenState,
    mapView: MapView,
    activeCustomLayer: CustomTileLayer?,
    gpsFix: GpsFix?,
    onSelectPin: (Long?) -> Unit,
    onSyncLayers: (MapLibreMap) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestSelectPin by rememberUpdatedState(onSelectPin)
    val latestSyncLayers by rememberUpdatedState(onSyncLayers)
    val activeStyleKey = state.activeStyleKey(activeCustomLayer)

    AndroidView(
        modifier = modifier,
        factory = {
            mapView.apply {
                getMapAsync { map ->
                    state.mapRef = map
                    map.uiSettings.isRotateGesturesEnabled = true
                    map.uiSettings.isTiltGesturesEnabled = true
                    map.uiSettings.isCompassEnabled = false
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(state.cameraCenterLat, state.cameraCenterLon))
                        .zoom(if (gpsFix != null) 14.0 else 10.5)
                        .build()
                    map.addOnCameraMoveStartedListener { reason ->
                        if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                            state.isFollowingCamera = false
                        }
                    }
                    map.addOnCameraMoveListener {
                        state.cameraBearing = map.cameraPosition.bearing.toFloat()
                        state.cameraZoomLive = map.cameraPosition.zoom
                        map.cameraPosition.target?.let { tgt ->
                            state.cameraCenterLat = tgt.latitude
                            state.cameraCenterLon = tgt.longitude
                        }
                        if (state.windAnimationEnabled || state.weatherOverlayMode == WeatherOverlayMode.WIND || state.pinnedWeatherSpot != null) {
                            state.cameraMoveNonce++
                        }
                    }
                    map.addOnCameraIdleListener {
                        val tgt = map.cameraPosition.target
                        if (tgt != null) {
                            state.cameraCenterLat = tgt.latitude
                            state.cameraCenterLon = tgt.longitude
                        }
                        state.cameraBearing = map.cameraPosition.bearing.toFloat()
                        state.cameraZoomLive = map.cameraPosition.zoom
                        state.cameraTick++
                    }
                    map.addOnMapClickListener { point ->
                        if (state.isPickingStartOnMap) {
                            val pickedLat = point.latitude
                            val pickedLon = point.longitude
                            state.isPickingStartOnMap = false
                            state.customOrigin = CustomRouteOrigin(
                                name = GeoMath.formatCoord(pickedLat, pickedLon),
                                latitude = pickedLat,
                                longitude = pickedLon,
                                isMapPicked = true
                            )
                            onNotify("Custom start point set")
                            state.scope.launch {
                                val geo = LocationInfoClient.reverseGeocode(pickedLat, pickedLon)
                                if (geo != null) {
                                    val cur = state.customOrigin
                                    if (cur != null && cur.latitude == pickedLat && cur.longitude == pickedLon) {
                                        state.customOrigin = cur.copy(name = geo.shortName)
                                    }
                                }
                            }
                            true
                        } else if (state.rulerModeEnabled) {
                            state.rulerPoints.add(point.latitude to point.longitude)
                            true
                        } else {
                            val screenPt = map.projection.toScreenLocation(point)
                            val readyRouteState = state.routeState as? RouteState.Ready
                            if (readyRouteState != null && readyRouteState.allRoutes.size > 1) {
                                val routeHit = map.queryRenderedFeatures(
                                    screenPt,
                                    NAV_ROUTE_ETA_LAYER_ID,
                                    NAV_ALT_ROUTE_LAYER_ID
                                ).firstOrNull()
                                val tappedRouteIdx = routeHit?.getNumberProperty("route_index")?.toInt()
                                if (tappedRouteIdx != null &&
                                    tappedRouteIdx in readyRouteState.allRoutes.indices &&
                                    tappedRouteIdx != readyRouteState.selectedIndex
                                ) {
                                    state.selectRouteIndex(tappedRouteIdx)
                                    val chosen = readyRouteState.allRoutes[tappedRouteIdx]
                                    onNotify("Route ${tappedRouteIdx + 1} selected · ${RoadRouter.formatEta(chosen.durationSec)}")
                                    return@addOnMapClickListener true
                                }
                            }
                            if (state.showCyclonesLayer || state.showWildfiresLayer) {
                                val hazardHits = map.queryRenderedFeatures(screenPt, CYCLONE_EYE_LAYER_ID, WILDFIRE_LAYER_ID)
                                val evId = hazardHits.firstOrNull()?.getStringProperty("event_id")
                                val ev = evId?.let { id -> state.weatherPayload?.hazards.orEmpty().firstOrNull { it.id == id } }
                                if (ev != null) {
                                    state.selectedHazardEvent = ev
                                    return@addOnMapClickListener true
                                }
                            }
                            val hits = map.queryRenderedFeatures(screenPt, CUSTOM_PINS_LAYER_ID, PINS_LAYER_ID)
                            val pinId = hits.firstOrNull()?.getNumberProperty("pin_id")?.toLong()
                            if (pinId != null) {
                                latestSelectPin(pinId)
                                val hitCoord = hits.firstOrNull()?.geometry() as? org.maplibre.geojson.Point
                                if (hitCoord != null) {
                                    val maxZoom = state.styleMode.maxResolutionZoom(activeCustomLayer?.maxZoom)
                                    val nextZoom = map.cameraPosition.zoom.coerceAtLeast(16.8).coerceAtMost(maxZoom)
                                    map.animateCamera(
                                        CameraUpdateFactory.newLatLngZoom(LatLng(hitCoord.latitude(), hitCoord.longitude()), nextZoom),
                                        450
                                    )
                                }
                                true
                            } else {
                                val poiHits = if (state.mapPoiItems.isNotEmpty()) {
                                    map.queryRenderedFeatures(screenPt, MAP_POIS_LAYER_ID)
                                } else emptyList()
                                val poiFeat = poiHits.firstOrNull()
                                if (poiFeat != null) {
                                    val pLat = poiFeat.getNumberProperty("lat")?.toDouble()
                                    val pLon = poiFeat.getNumberProperty("lon")?.toDouble()
                                    val pLabel = poiFeat.getStringProperty("label").orEmpty()
                                    val pSub = poiFeat.getStringProperty("subtitle").orEmpty()
                                    val pCat = poiFeat.getStringProperty("category").orEmpty()
                                    val pWiki = poiFeat.getStringProperty("wikipedia").orEmpty().ifBlank { null }
                                    val pImg = poiFeat.getStringProperty("image_url").orEmpty().ifBlank { null }
                                    val pHours = poiFeat.getStringProperty("opening_hours").orEmpty().ifBlank { null }
                                    val pPhone = poiFeat.getStringProperty("phone").orEmpty().ifBlank { null }
                                    val pWeb = poiFeat.getStringProperty("website").orEmpty().ifBlank { null }
                                    if (pLat != null && pLon != null && pLabel.isNotBlank()) {
                                        latestSelectPin(null)
                                        state.isFollowingCamera = false
                                        state.tempSearchPin = TempSearchPin(
                                            name = pLabel,
                                            subtitle = if (pSub.isNotBlank()) "$pSub · ${GeoMath.formatCoord(pLat, pLon)}"
                                            else GeoMath.formatCoord(pLat, pLon),
                                            latitude = pLat,
                                            longitude = pLon,
                                            category = pCat,
                                            wikipediaTag = pWiki,
                                            previewPhotoUrl = pImg,
                                            openingHours = pHours,
                                            phone = pPhone,
                                            website = pWeb,
                                            recommendedZoom = 17.0
                                        )
                                        val maxZoom = state.styleMode.maxResolutionZoom(activeCustomLayer?.maxZoom)
                                        val targetZoom = map.cameraPosition.zoom.coerceAtLeast(16.8).coerceAtMost(maxZoom)
                                        map.animateCamera(
                                            CameraUpdateFactory.newLatLngZoom(LatLng(pLat, pLon), targetZoom),
                                            450
                                        )
                                        return@addOnMapClickListener true
                                    }
                                }
                                if (state.showTrafficLayer && (state.trafficSnapshot.alerts.isNotEmpty() || state.trafficSnapshot.jams.isNotEmpty())) {
                                    val alertHit = map.queryRenderedFeatures(screenPt, TRAFFIC_ALERTS_LAYER_ID).firstOrNull()
                                    if (alertHit != null) {
                                        val aLat = alertHit.getNumberProperty("lat")?.toDouble()
                                        val aLon = alertHit.getNumberProperty("lon")?.toDouble()
                                        val aLabel = alertHit.getStringProperty("label").orEmpty().ifBlank { "Traffic alert" }
                                        val aStreet = alertHit.getStringProperty("street").orEmpty()
                                        val aDesc = alertHit.getStringProperty("desc").orEmpty()
                                        if (aLat != null && aLon != null) {
                                            latestSelectPin(null)
                                            val details = listOf(aStreet, aDesc).filter { it.isNotBlank() }.joinToString(" · ")
                                            state.tempSearchPin = TempSearchPin(
                                                name = aLabel,
                                                subtitle = details.ifBlank { GeoMath.formatCoord(aLat, aLon) },
                                                latitude = aLat,
                                                longitude = aLon
                                            )
                                            return@addOnMapClickListener true
                                        }
                                    }
                                    val jamHit = map.queryRenderedFeatures(screenPt, TRAFFIC_JAMS_LAYER_ID).firstOrNull()
                                    if (jamHit != null) {
                                        val jLat = jamHit.getNumberProperty("lat")?.toDouble()
                                        val jLon = jamHit.getNumberProperty("lon")?.toDouble()
                                        val jStreet = jamHit.getStringProperty("street").orEmpty().ifBlank { "Congested road" }
                                        val jSeverity = jamHit.getStringProperty("severity").orEmpty()
                                        val jSpeed = jamHit.getNumberProperty("speed_kmh")?.toInt() ?: 0
                                        val jDelayMin = ((jamHit.getNumberProperty("delay_sec")?.toInt() ?: 0) / 60).coerceAtLeast(0)
                                        if (jLat != null && jLon != null) {
                                            latestSelectPin(null)
                                            val parts = buildList {
                                                if (jSeverity.isNotBlank()) add(jSeverity)
                                                if (jSpeed > 0) add("$jSpeed km/h")
                                                if (jDelayMin > 0) add("+${jDelayMin}m delay")
                                            }
                                            state.tempSearchPin = TempSearchPin(
                                                name = jStreet,
                                                subtitle = parts.joinToString(" · ").ifBlank { GeoMath.formatCoord(jLat, jLon) },
                                                latitude = jLat,
                                                longitude = jLon
                                            )
                                            return@addOnMapClickListener true
                                        }
                                    }
                                }
                                if (state.weatherOverlayMode != WeatherOverlayMode.NONE) {
                                    state.pinnedWeatherSpot = point.latitude to point.longitude
                                    true
                                } else false
                            }
                        }
                    }
                    map.addOnMapLongClickListener { point ->
                        state.dropPinAt(point.latitude, point.longitude, zoomTo = true, onSelectPin = latestSelectPin)
                        true
                    }
                    state.applyActiveMapStyle(map, activeStyleKey) {
                        latestSyncLayers(map)
                    }
                }
            }
        }
    )
}

@Composable
internal fun MapPipOverlay(
    state: MapScreenState,
    navigationTarget: NavigationTarget?,
    originLat: Double,
    originLon: Double,
    trackProgress: TrackProgressSnapshot?,
    voiceGuidanceEnabled: Boolean
) {
    val activeRoute = (state.routeState as? RouteState.Ready)?.route
    val upcoming = if (state.followTrack == null && activeRoute != null) {
        RoadRouter.findUpcomingManeuver(originLat, originLon, activeRoute.maneuvers)
    } else null
    val tgt = navigationTarget
    val directKm = if (tgt != null) GeoMath.haversineKm(originLat, originLon, tgt.latitude, tgt.longitude) else 0.0
    val snap = trackProgress
    val remainingKm = when {
        state.followTrack != null && snap != null -> snap.remainingKm
        activeRoute != null -> activeRoute.distanceKm
        else -> directKm
    }
    val pipSnapshot = LiveNavigationSnapshot(
        isActive = true,
        isFollowTrack = state.followTrack != null,
        targetName = tgt?.name ?: "Campo Libre Map",
        instruction = upcoming?.first?.instruction ?: (state.followTrack?.name ?: ""),
        streetName = upcoming?.first?.streetName.orEmpty(),
        directionKey = upcoming?.first?.directionKey ?: "straight",
        nextTurnDistanceKm = upcoming?.second ?: directKm,
        remainingDistanceKm = remainingKm,
        etaText = when {
            state.followTrack != null -> RoadRouter.formatEta(GeoMath.estimateDirectDurationSec(remainingKm, RouteProfile.WALK))
            activeRoute != null -> RoadRouter.formatEta(activeRoute.durationSec)
            (state.routeState as? RouteState.OfflineFallback)?.isNoRoadRoute == true ->
                "${RoadRouter.formatEta(GeoMath.estimateFlightDurationSec(remainingKm))} air"
            else -> RoadRouter.formatEta(GeoMath.estimateDirectDurationSec(remainingKm, state.routeProfile))
        },
        progressFraction = snap?.progressFraction ?: 0f,
        crossTrackMeters = if (state.followTrack != null) (snap?.crossTrackMeters ?: 0.0) else state.roadOffRouteMeters,
        isOffRoute = if (state.followTrack != null) snap?.isOffTrack == true else state.isRoadOffRoute,
        isRerouting = state.isReroutingLive,
        voiceEnabled = voiceGuidanceEnabled
    )
    PipNavigationOverlay(snapshot = pipSnapshot)
}

@Composable
internal fun BoxScope.MapActiveNavigationHud(
    state: MapScreenState,
    navigationTarget: NavigationTarget,
    originLat: Double,
    originLon: Double,
    gpsFix: GpsFix?,
    trackProgress: TrackProgressSnapshot?,
    trackRecording: TrackRecordingState,
    isLockscreenMode: Boolean,
    voiceGuidanceEnabled: Boolean,
    locationLauncher: ManagedActivityResultLauncher<Array<String>, Map<String, Boolean>>,
    onToggleVoiceGuidance: () -> Unit,
    onStartLiveGps: (Boolean) -> Boolean,
    onStartTrackRecording: () -> Unit,
    onTogglePauseTrackRecording: () -> Unit,
    onRequestEnterPip: () -> Unit,
    onUpdateLiveNavSnapshot: (LiveNavigationSnapshot) -> Unit,
    onNotify: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isLockscreenMode) {
            LockscreenModeChip(modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        ActiveNavigationTopCard(
            target = navigationTarget,
            originLat = originLat,
            originLon = originLon,
            routeState = state.routeState,
            routeProfile = state.routeProfile,
            isRecording = trackRecording.isRecording,
            isPaused = trackRecording.isPaused,
            followTrack = state.followTrack,
            trackProgress = trackProgress,
            isOffRoute = if (state.followTrack != null) trackProgress?.isOffTrack == true else state.isRoadOffRoute,
            crossTrackMeters = if (state.followTrack != null) (trackProgress?.crossTrackMeters ?: 0.0) else state.roadOffRouteMeters,
            isRerouting = state.isReroutingLive,
            voiceEnabled = voiceGuidanceEnabled,
            onToggleVoice = onToggleVoiceGuidance,
            onToggleReverseTrack = {
                val cur = state.followTrack ?: return@ActiveNavigationTopCard
                val nextRev = !cur.isReversed
                state.followTrack = cur.copy(isReversed = nextRev)
                state.followTrackCursorIdx = 0
                state.spokenCueKeys.clear()
                onNotify(if (nextRev) "Track direction reversed" else "Track direction forward")
            }
        )
    }

    ActiveNavigationBottomBar(
        target = navigationTarget,
        originLat = originLat,
        originLon = originLon,
        routeState = state.routeState,
        routeProfile = state.routeProfile,
        recording = trackRecording,
        isFollowingCamera = state.isFollowingCamera,
        onRecenter = {
            state.isFollowingCamera = true
            state.focusNavigationCamera(originLat, originLon, gpsFix, navigationTarget, trackProgress, durationMs = 600)
        },
        onStartRecording = {
            state.navRecordedTrackName = "Nav to ${navigationTarget.name}"
            if (state.hasLocationPermission()) {
                onStartLiveGps(true)
                onStartTrackRecording()
                onNotify("Recording navigation track")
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
        onTogglePauseRecording = onTogglePauseTrackRecording,
        onStopAndSaveRecording = {
            state.exitAfterSaveDialog = false
            state.showSaveTrackDialog = true
        },
        onExit = {
            state.exitActiveNavigation(
                promptSaveIfRecording = true,
                isRecording = trackRecording.isRecording,
                gpsFix = gpsFix,
                voiceGuidanceEnabled = voiceGuidanceEnabled,
                onUpdateLiveNavSnapshot = onUpdateLiveNavSnapshot
            )
        },
        followTrack = state.followTrack,
        trackProgress = trackProgress,
        onEnterPip = onRequestEnterPip,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    )
}
