package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.PointF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import com.example.core.CustomRouteOrigin
import com.example.core.CustomTileLayer
import com.example.core.ExtendedWeatherClient
import com.example.core.ExtendedWeatherReport
import com.example.core.FollowTrackTarget
import com.example.core.GeoMath
import com.example.core.GpsFix
import com.example.core.HazardEvent
import com.example.core.LiveNavigationSnapshot
import com.example.core.LocationInfoClient
import com.example.core.LocationInfoData
import com.example.core.MapPoiCategory
import com.example.core.MapPoiItem
import com.example.core.MapScaleBarSpec
import com.example.core.MapStyleFactory
import com.example.core.MapStyleMode
import com.example.core.MapTools
import com.example.core.MeasurementUnit
import com.example.core.NavigationTarget
import com.example.core.NomadDownloadService
import com.example.core.NomadNotifications
import com.example.core.OnlinePlaceHit
import com.example.core.PlaceBoundsHint
import com.example.core.RouteManeuver
import com.example.core.RouteProfile
import com.example.core.RouteState
import com.example.core.RulerMetrics
import com.example.core.SpotWeatherSnapshot
import com.example.core.TempSearchPin
import com.example.core.TrafficSnapshot
import com.example.core.TrackFollowerEngine
import com.example.core.TrackPoint
import com.example.core.TrackProgressSnapshot
import com.example.core.TrackRecordingState
import com.example.core.HumiditySubMode
import com.example.core.TempSubMode
import com.example.core.WeatherCachePayload
import com.example.core.WeatherCacheStatus
import com.example.core.WeatherCacheStore
import com.example.core.WeatherDataSource
import com.example.core.WeatherLayerClient
import com.example.core.WeatherOverlayMode
import com.example.core.WeatherRasterOverlay
import com.example.core.WeatherSubModeSelection
import com.example.core.WindSubMode
import com.example.data.db.FieldPinEntity
import com.example.data.db.FieldTrackEntity
import com.example.ui.components.OfflineMapEstimator
import com.example.ui.components.OfflineMapLayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import org.maplibre.geojson.FeatureCollection
import kotlin.math.abs

private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"
private const val STYLE_LIBERTY = "https://tiles.openfreemap.org/styles/liberty"
private const val STYLE_TOPO = "asset://opentopomap_style.json"
private const val STYLE_SATELLITE = "asset://esri_satellite_style.json"
private const val STYLE_HYBRID = "asset://esri_hybrid_style.json"
private const val STYLE_TERRAIN_3D = "asset://terrain_3d_style.json"
private const val STYLE_CYCLING = "asset://cyclosm_style.json"
private const val STYLE_NAUTICAL = "asset://nautical_style.json"
private const val STYLE_NIGHT_LIGHTS = "asset://night_lights_style.json"

@Stable
internal class MapScreenState(
    val context: Context,
    val scope: CoroutineScope,
    val density: Float,
    initialLat: Double,
    initialLon: Double,
    initialZoom: Double,
    val offlineManager: OfflineManager,
    val layerBitmaps: MapLayerBitmaps
) {
    var styleMode by mutableStateOf(MapStyleMode.STREET)
    var liveSatDaysAgo by mutableIntStateOf(0)
    var showCustomLayerDialog by mutableStateOf(false)
    var editingCustomLayer by mutableStateOf<CustomTileLayer?>(null)
    var followTrack by mutableStateOf<FollowTrackTarget?>(null)
    var followTrackCursorIdx by mutableIntStateOf(0)
    var offRouteStreak by mutableIntStateOf(0)
    var lastAutoRerouteMs by mutableStateOf(0L)
    var isReroutingLive by mutableStateOf(false)
    var roadOffRouteMeters by mutableDoubleStateOf(0.0)
    var isRoadOffRoute by mutableStateOf(false)
    val spokenCueKeys = LinkedHashSet<String>()
    var nightDarkPromptDismissed by mutableStateOf(false)
    var isNightHour by mutableStateOf(MapTools.isNightTimeLocal())
    var tempSearchPin by mutableStateOf<TempSearchPin?>(null)
    var activePlaceBorderGeoJson by mutableStateOf<FeatureCollection?>(null)
    var activePlaceBorderBoundsKey by mutableStateOf<String?>(null)
    var rulerModeEnabled by mutableStateOf(false)
    val rulerPoints = mutableStateListOf<Pair<Double, Double>>()
    var onlinePlaceHits by mutableStateOf<List<OnlinePlaceHit>>(emptyList())
    var isSearchingPlaces by mutableStateOf(false)
    var cameraZoomLive by mutableDoubleStateOf(initialZoom)

    var mapRef by mutableStateOf<MapLibreMap?>(null)
    var showAddDialog by mutableStateOf(false)
    var addPinCoord by mutableStateOf<Pair<Double, Double>?>(null)
    var addPinInitialName by mutableStateOf("")
    var showSaveTrackDialog by mutableStateOf(false)
    var showItemsSheet by mutableStateOf(false)
    var showLayersSheet by mutableStateOf(false)
    var showPinsLayer by mutableStateOf(true)
    var showSavedTracksLayer by mutableStateOf(true)
    var isTilted3D by mutableStateOf(false)
    private val poiPrefs = context.getSharedPreferences("nomad_map_poi_prefs", Context.MODE_PRIVATE)
    var enabledPoiCategories by mutableStateOf(
        poiPrefs.getStringSet("enabled_poi_cats", emptySet())
            .orEmpty()
            .mapNotNull { MapPoiCategory.fromName(it) }
            .toSet()
    )
    var mapPoiItems by mutableStateOf<List<MapPoiItem>>(emptyList())
    var isLoadingMapPois by mutableStateOf(false)
    var poiStatusHint by mutableStateOf<String?>(null)
    var poiFetchJob: Job? = null
    var showTrafficLayer by mutableStateOf(poiPrefs.getBoolean("show_traffic_layer", false))
    var trafficSnapshot by mutableStateOf(TrafficSnapshot())
    var isLoadingTraffic by mutableStateOf(false)
    var trafficStatusHint by mutableStateOf<String?>(null)
    var trafficFetchJob: Job? = null
    var isPreviewingRoute by mutableStateOf(false)
    var previewStepIndex by mutableIntStateOf(0)

    fun toggleTrafficLayer() {
        val next = !showTrafficLayer
        showTrafficLayer = next
        poiPrefs.edit().putBoolean("show_traffic_layer", next).apply()
        if (!next) {
            trafficFetchJob?.cancel()
            trafficSnapshot = TrafficSnapshot()
            isLoadingTraffic = false
            trafficStatusHint = null
        }
    }

    fun buildPreviewSteps(
        target: NavigationTarget,
        originLat: Double,
        originLon: Double
    ): List<RouteManeuver> {
        val ready = (routeState as? RouteState.Ready)?.route
        if (ready != null && ready.maneuvers.isNotEmpty()) {
            return ready.maneuvers
        }
        val pts = GeoMath.greatCircleSegments(
            originLat, originLon, target.latitude, target.longitude, maxSegmentDeg = 12.0
        ).flatten()
        if (pts.size < 2) {
            return listOf(
                RouteManeuver(
                    instruction = "Arrive at ${target.name}",
                    streetName = target.subtitle,
                    directionKey = "arrive",
                    distanceKm = 0.0,
                    durationSec = 0L,
                    lat = target.latitude,
                    lon = target.longitude,
                    beginShapeIndex = 0
                )
            )
        }
        val sampled = if (pts.size <= 6) pts else (0..5).map { idx ->
            pts[((idx / 5.0) * (pts.size - 1)).toInt()]
        }
        return sampled.mapIndexed { i, (lat, lon) ->
            val next = sampled.getOrNull(i + 1)
            val distKm = if (next != null) GeoMath.haversineKm(lat, lon, next.first, next.second) else 0.0
            val brng = if (next != null) GeoMath.bearingDegrees(lat, lon, next.first, next.second) else 0.0
            RouteManeuver(
                instruction = when (i) {
                    0 -> "Depart toward ${target.name} (${GeoMath.cardinal(brng)})"
                    sampled.lastIndex -> "Arrive at ${target.name}"
                    else -> "Continue ${GeoMath.cardinal(brng)} (${"%.0f".format(brng)}°)"
                },
                streetName = "Great-circle waypoint ${i + 1}",
                directionKey = if (i == sampled.lastIndex) "arrive" else "straight",
                distanceKm = distKm,
                durationSec = 0L,
                lat = lat,
                lon = lon,
                beginShapeIndex = i
            )
        }
    }

    fun togglePoiCategory(cat: MapPoiCategory) {
        val next = if (cat in enabledPoiCategories) enabledPoiCategories - cat else enabledPoiCategories + cat
        setAllPoiCategories(next)
    }

    fun setAllPoiCategories(next: Set<MapPoiCategory>) {
        enabledPoiCategories = next
        poiPrefs.edit().putStringSet("enabled_poi_cats", next.map { it.name }.toSet()).apply()
        if (next.isEmpty()) {
            poiFetchJob?.cancel()
            mapPoiItems = emptyList()
            isLoadingMapPois = false
            poiStatusHint = null
        }
    }
    var showOfflineSheet by mutableStateOf(false)
    var pendingDeleteRegion by mutableStateOf<SavedOfflineRegionUi?>(null)
    var toolMenuExpanded by mutableStateOf(false)
    var overlaysWindowExpanded by mutableStateOf(false)
    var showFiresWindow by mutableStateOf(false)
    var showTropicalWindow by mutableStateOf(false)
    var extendedWeatherReport by mutableStateOf<ExtendedWeatherReport?>(null)
    var isLoadingExtendedWeather by mutableStateOf(false)
    var extendedWeatherJob: Job? = null
    var showLocationInfoSheet by mutableStateOf(false)
    var locationInfoShowWeather by mutableStateOf(true)
    var locationInfoData by mutableStateOf<LocationInfoData?>(null)
    var isLoadingLocationInfo by mutableStateOf(false)
    var locationInfoTarget by mutableStateOf<Triple<Double, Double, Boolean>?>(null)
    var locationInfoSourceTitle by mutableStateOf("Current Location")
    var customOrigin by mutableStateOf<CustomRouteOrigin?>(null)
    var showStartOriginDialog by mutableStateOf(false)
    var isPickingStartOnMap by mutableStateOf(false)
    var weatherOverlayMode by mutableStateOf(WeatherOverlayMode.NONE)
    var weatherSubModes by mutableStateOf(WeatherSubModeSelection())
    var windAnimationEnabled by mutableStateOf(false)
    var showCloudsOverlay by mutableStateOf(false)
    var showWildfiresLayer by mutableStateOf(false)
    var showCyclonesLayer by mutableStateOf(false)
    var radarAutoEnabledWildfires by mutableStateOf(false)
    var radarAutoEnabledCyclones by mutableStateOf(false)
    var showLabelsOverlay by mutableStateOf(true)
    var showValuesOverlay by mutableStateOf(true)
    var showNightBoundaryOverlay by mutableStateOf(false)
    var showCoordinateGridOverlay by mutableStateOf(false)
    var showCrosshairOverlay by mutableStateOf(false)
    var showWeatherSheet by mutableStateOf(false)
    var weatherSheetInitialExpanded by mutableStateOf(false)
    var showAllLegendsDialog by mutableStateOf(false)
    var weatherStackExpanded by mutableStateOf(false)
    var hasOpenedWeatherStackOnce by mutableStateOf(false)
    var weatherPayload by mutableStateOf<WeatherCachePayload?>(null)
    var weatherCacheStatus by mutableStateOf(WeatherCacheStatus())
    var isLoadingWeather by mutableStateOf(false)
    var weatherFetchJob: Job? = null
    var weatherHourOffset by mutableIntStateOf(0)
    var isPlayingWeatherLoop by mutableStateOf(false)
    var selectedHazardEvent by mutableStateOf<HazardEvent?>(null)
    val layerSyncCache = MapLayerSyncCache()
    var weatherRasterOverlay by mutableStateOf<WeatherRasterOverlay?>(null)
    var cloudsRasterOverlay by mutableStateOf<WeatherRasterOverlay?>(null)
    var weatherGridGeoJson by mutableStateOf(FeatureCollection.fromFeatures(emptyList()))
    val rasterFrameCache = object : LinkedHashMap<String, WeatherRasterOverlay>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, WeatherRasterOverlay>?): Boolean = size > 22
    }
    var pinnedWeatherSpot by mutableStateOf<Pair<Double, Double>?>(null)
    var cameraMoveNonce by mutableIntStateOf(0)
    var mapContainerSize by mutableStateOf(IntSize.Zero)
    var isSelectingOfflineArea by mutableStateOf(false)
    var selectionFrameRect by mutableStateOf<Rect?>(null)
    var selectedOfflineLayers by mutableStateOf(setOf(OfflineMapLayer.STREETS_PLACES))
    var offlineMaxZoom by mutableIntStateOf(13)
    var offlineAreaName by mutableStateOf("")
    var savedRegions by mutableStateOf<List<SavedOfflineRegionUi>>(emptyList())
    var downloadProgress by mutableFloatStateOf(-1f)
    var downloadStatusLabel by mutableStateOf("")
    var cameraCenterLat by mutableDoubleStateOf(initialLat)
    var cameraCenterLon by mutableDoubleStateOf(initialLon)
    var cameraBearing by mutableFloatStateOf(0f)
    var cameraTick by mutableIntStateOf(0)
    var pendingCenterOnGps by mutableStateOf(false)
    var pendingStartRecording by mutableStateOf(false)
    var pendingStartActiveNav by mutableStateOf(false)
    var isNavigatingActive by mutableStateOf(false)
    var isFollowingCamera by mutableStateOf(true)
    var deviceHeadingDeg by mutableStateOf<Float?>(null)
    var navRecordedTrackName by mutableStateOf<String?>(null)
    var exitAfterSaveDialog by mutableStateOf(false)
    var routeProfile by mutableStateOf(RouteProfile.DRIVE)
    var routeState by mutableStateOf<RouteState>(RouteState.Idle)
    var lastRoutedOrigin by mutableStateOf<Pair<Double, Double>?>(null)
    var lastRoutedKey by mutableStateOf<String?>(null)
    var lastRoutedHeadingDeg by mutableStateOf<Float?>(null)
    var lastAutoFitKey by mutableStateOf<String?>(null)
    var hadNavigationTarget by mutableStateOf(false)
    var editingStylePin by mutableStateOf<FieldPinEntity?>(null)
    var previewPhotoPath by mutableStateOf<String?>(null)
    var photoTargetPin by mutableStateOf<FieldPinEntity?>(null)

    val todayVersionDate: String = OfflineMapEstimator.todayVersionDate()

    val isTrackingOrNavigating: Boolean
        get() = isNavigatingActive

    fun selectStyleMode(mode: MapStyleMode) {
        styleMode = mode
        if (mode.lacksBuiltInLabels) {
            showLabelsOverlay = true
        }
    }

    fun selectWeatherOverlayMode(mode: WeatherOverlayMode) {
        weatherOverlayMode = mode
        weatherHourOffset = 0
        isPlayingWeatherLoop = false
        if (mode == WeatherOverlayMode.WIND) {
            windAnimationEnabled = true
        }
        if (mode == WeatherOverlayMode.RADAR) {
            if (!showWildfiresLayer) {
                showWildfiresLayer = true
                radarAutoEnabledWildfires = true
            }
            if (!showCyclonesLayer) {
                showCyclonesLayer = true
                radarAutoEnabledCyclones = true
            }
        } else {
            if (radarAutoEnabledWildfires) {
                showWildfiresLayer = false
                radarAutoEnabledWildfires = false
            }
            if (radarAutoEnabledCyclones) {
                showCyclonesLayer = false
                radarAutoEnabledCyclones = false
            }
        }
        if (mode != WeatherOverlayMode.NONE) {
            styleMode = MapStyleMode.SATELLITE
            showNightBoundaryOverlay = true
            showCloudsOverlay = true
            showLabelsOverlay = true
            if (cameraZoomLive > 9.5) {
                mapRef?.animateCamera(CameraUpdateFactory.zoomTo(7.5), 600)
            }
        }
    }

    fun selectWindSubMode(subMode: WindSubMode) {
        weatherSubModes = weatherSubModes.copy(wind = subMode)
    }

    fun selectTempSubMode(subMode: TempSubMode) {
        weatherSubModes = weatherSubModes.copy(temp = subMode)
    }

    fun selectHumiditySubMode(subMode: HumiditySubMode) {
        weatherSubModes = weatherSubModes.copy(humidity = subMode)
    }

    fun toggleWeatherStack() {
        val willExpand = !weatherStackExpanded
        weatherStackExpanded = willExpand
        if (willExpand && !hasOpenedWeatherStackOnce) {
            hasOpenedWeatherStackOnce = true
            if (weatherOverlayMode == WeatherOverlayMode.NONE) {
                selectWeatherOverlayMode(WeatherOverlayMode.PRECIP)
            }
        }
    }

    val rulerMetrics: RulerMetrics by derivedStateOf {
        MapTools.computeRulerMetrics(rulerPoints.toList())
    }

    val markedBounds: LatLngBounds? by derivedStateOf {
        @Suppress("UNUSED_EXPRESSION") cameraTick
        val map = mapRef ?: return@derivedStateOf null
        val rect = selectionFrameRect ?: return@derivedStateOf null
        runCatching {
            val tl = map.projection.fromScreenLocation(PointF(rect.left, rect.top))
            val tr = map.projection.fromScreenLocation(PointF(rect.right, rect.top))
            val bl = map.projection.fromScreenLocation(PointF(rect.left, rect.bottom))
            val br = map.projection.fromScreenLocation(PointF(rect.right, rect.bottom))
            LatLngBounds.Builder()
                .include(tl)
                .include(tr)
                .include(bl)
                .include(br)
                .build()
        }.getOrNull()
    }

    val offlineMinZoom: Int by derivedStateOf {
        (cameraZoomLive - 1.0).toInt().coerceIn(5, (offlineMaxZoom - 1).coerceAtLeast(5)).coerceAtMost(11)
    }

    val estimatedTilesPerLayer: Long by derivedStateOf {
        val b = markedBounds ?: return@derivedStateOf 0L
        OfflineMapEstimator.estimateTiles(b, offlineMinZoom, offlineMaxZoom)
    }

    val estimatedSizeMb: Double by derivedStateOf {
        OfflineMapEstimator.estimateSizeMb(estimatedTilesPerLayer, selectedOfflineLayers)
    }

    val activeFollowPoints: List<Pair<Double, Double>> by derivedStateOf {
        followTrack?.activePoints.orEmpty()
    }

    val activeFollowCumKm: DoubleArray by derivedStateOf {
        TrackFollowerEngine.buildCumulativeDistancesKm(activeFollowPoints)
    }

    fun activeStyleKey(activeCustomLayer: CustomTileLayer?): String = when (styleMode) {
        MapStyleMode.DARK -> "url:$STYLE_DARK"
        MapStyleMode.STREET -> "url:$STYLE_LIBERTY"
        MapStyleMode.TOPO -> "url:$STYLE_TOPO"
        MapStyleMode.SATELLITE -> "url:$STYLE_SATELLITE"
        MapStyleMode.HYBRID -> "url:$STYLE_HYBRID"
        MapStyleMode.LIVE_SAT -> "json:${MapStyleFactory.buildLiveSatStyleJson(liveSatDaysAgo)}"
        MapStyleMode.TERRAIN_3D -> "url:$STYLE_TERRAIN_3D"
        MapStyleMode.CYCLING -> "url:$STYLE_CYCLING"
        MapStyleMode.NAUTICAL -> "url:$STYLE_NAUTICAL"
        MapStyleMode.NIGHT_LIGHTS -> "url:$STYLE_NIGHT_LIGHTS"
        MapStyleMode.CUSTOM -> {
            if (activeCustomLayer != null) "json:${MapStyleFactory.buildCustomStyleJson(activeCustomLayer)}"
            else "url:$STYLE_LIBERTY"
        }
    }

    fun scaleBarSpec(unit: MeasurementUnit): MapScaleBarSpec? = MapTools.computeScaleBar(
        zoom = cameraZoomLive,
        latitude = cameraCenterLat,
        unit = unit,
        density = density
    )

    fun trackProgress(originLat: Double, originLon: Double): TrackProgressSnapshot? {
        if (followTrack == null) return null
        val pts = activeFollowPoints
        if (pts.size < 2) return null
        return TrackFollowerEngine.evaluate(
            userLat = originLat,
            userLon = originLon,
            points = pts,
            cumulativeKm = activeFollowCumKm,
            previousSegmentIndex = followTrackCursorIdx
        )
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun exitActiveNavigation(
        promptSaveIfRecording: Boolean = true,
        isRecording: Boolean,
        gpsFix: GpsFix?,
        voiceGuidanceEnabled: Boolean,
        onUpdateLiveNavSnapshot: (LiveNavigationSnapshot) -> Unit
    ) {
        if (promptSaveIfRecording && isRecording && navRecordedTrackName != null) {
            exitAfterSaveDialog = true
            showSaveTrackDialog = true
            return
        }
        isNavigatingActive = false
        isFollowingCamera = false
        followTrack = null
        followTrackCursorIdx = 0
        offRouteStreak = 0
        isRoadOffRoute = false
        roadOffRouteMeters = 0.0
        isReroutingLive = false
        spokenCueKeys.clear()
        onUpdateLiveNavSnapshot(LiveNavigationSnapshot(voiceEnabled = voiceGuidanceEnabled))
        mapRef?.let { map ->
            val current = map.cameraPosition
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(current.target ?: LatLng(gpsFix?.latitude ?: cameraCenterLat, gpsFix?.longitude ?: cameraCenterLon))
                        .zoom(current.zoom.coerceAtMost(14.5))
                        .tilt(0.0)
                        .bearing(0.0)
                        .build()
                ),
                600
            )
        }
    }

    fun refreshWeatherData(
        force: Boolean = false,
        gpsFix: GpsFix?,
        weatherDataSource: WeatherDataSource,
        weatherCustomSourceUrl: String,
        weatherAutoCacheEnabled: Boolean,
        onNotify: (String) -> Unit
    ) {
        val useCamera = weatherOverlayMode != WeatherOverlayMode.NONE
        val lat = if (useCamera) cameraCenterLat else (gpsFix?.latitude ?: cameraCenterLat)
        val lon = if (useCamera) cameraCenterLon else (gpsFix?.longitude ?: cameraCenterLon)
        val visBounds = runCatching { mapRef?.projection?.visibleRegion?.latLngBounds }.getOrNull()
        val visLatSpan = visBounds?.let { abs(it.latitudeNorth - it.latitudeSouth) }?.takeIf { it.isFinite() && it > 0.01 }
        val visLonSpan = visBounds?.longitudeSpan?.takeIf { it.isFinite() && it > 0.01 }
        if (
            !force && !WeatherCacheStore.isStale(
                payload = weatherPayload,
                centerLat = lat,
                centerLon = lon,
                desiredZoom = cameraZoomLive,
                visibleLatSpan = if (useCamera) visLatSpan else null,
                visibleLonSpan = if (useCamera) visLonSpan else null
            )
        ) return

        weatherFetchJob?.cancel()
        isLoadingWeather = true
        val resolvedUrl = weatherDataSource.resolveForecastUrl(weatherCustomSourceUrl)
        val targetZoom = cameraZoomLive
        var launchedJob: Job? = null
        val existingGlobal = if (force) emptyList() else weatherPayload?.globalGridPoints.orEmpty()
        val existingGlobalTs = if (force) 0L else (weatherPayload?.globalFetchedAtMs ?: 0L)
        launchedJob = scope.launch {
            try {
                val fetched = WeatherLayerClient.fetchAllProgressive(
                    centerLat = lat,
                    centerLon = lon,
                    zoom = targetZoom,
                    forecastBaseUrl = resolvedUrl,
                    visibleLatSpan = if (useCamera) visLatSpan else null,
                    visibleLonSpan = if (useCamera) visLonSpan else null,
                    existingGlobalGrid = existingGlobal,
                    existingGlobalFetchedAtMs = existingGlobalTs,
                    onGridReady = { freshGrid, spanDeg, gridTs ->
                        val prev = weatherPayload
                        val partial = WeatherCachePayload(
                            gridPoints = freshGrid,
                            globalGridPoints = prev?.globalGridPoints.orEmpty(),
                            aqiPoints = prev?.aqiPoints.orEmpty(),
                            hazards = prev?.hazards.orEmpty(),
                            rainViewerHost = prev?.rainViewerHost.orEmpty(),
                            rainViewerFrames = prev?.rainViewerFrames.orEmpty(),
                            centerLat = lat,
                            centerLon = lon,
                            gridSpanDeg = spanDeg,
                            fetchedAtMs = gridTs,
                            globalFetchedAtMs = prev?.globalFetchedAtMs ?: 0L,
                            aqiFetchedAtMs = prev?.aqiFetchedAtMs ?: 0L,
                            radarFetchedAtMs = prev?.radarFetchedAtMs ?: 0L,
                            hazardsFetchedAtMs = prev?.hazardsFetchedAtMs ?: 0L,
                            timezoneId = prev?.timezoneId,
                            isFromCache = false
                        )
                        weatherPayload = partial
                        weatherCacheStatus = WeatherCacheStore.getStatus(context, partial)
                    },
                    onGlobalReady = { freshGlobal, globalTs ->
                        val prev = weatherPayload
                        val partial = WeatherCachePayload(
                            gridPoints = prev?.gridPoints.orEmpty(),
                            globalGridPoints = freshGlobal,
                            aqiPoints = prev?.aqiPoints.orEmpty(),
                            hazards = prev?.hazards.orEmpty(),
                            rainViewerHost = prev?.rainViewerHost.orEmpty(),
                            rainViewerFrames = prev?.rainViewerFrames.orEmpty(),
                            centerLat = prev?.centerLat ?: lat,
                            centerLon = prev?.centerLon ?: lon,
                            gridSpanDeg = prev?.gridSpanDeg ?: 360.0,
                            fetchedAtMs = prev?.fetchedAtMs ?: 0L,
                            globalFetchedAtMs = globalTs,
                            aqiFetchedAtMs = prev?.aqiFetchedAtMs ?: 0L,
                            radarFetchedAtMs = prev?.radarFetchedAtMs ?: 0L,
                            hazardsFetchedAtMs = prev?.hazardsFetchedAtMs ?: 0L,
                            timezoneId = prev?.timezoneId,
                            isFromCache = false
                        )
                        weatherPayload = partial
                        weatherCacheStatus = WeatherCacheStore.getStatus(context, partial)
                    }
                )
                val hasAnyFresh = fetched.gridPoints.isNotEmpty() ||
                    fetched.globalGridPoints.isNotEmpty() ||
                    fetched.aqiPoints.isNotEmpty() ||
                    fetched.hazards.isNotEmpty() ||
                    fetched.rainViewerFrames.isNotEmpty()
                if (hasAnyFresh) {
                    val prev = weatherPayload
                    val resolvedTz = fetched.timezoneId ?: prev?.timezoneId
                    val merged = WeatherCachePayload(
                        gridPoints = fetched.gridPoints.ifEmpty { prev?.gridPoints.orEmpty() },
                        globalGridPoints = fetched.globalGridPoints.ifEmpty { prev?.globalGridPoints.orEmpty() },
                        aqiPoints = fetched.aqiPoints.ifEmpty { prev?.aqiPoints.orEmpty() },
                        hazards = fetched.hazards.ifEmpty { prev?.hazards.orEmpty() },
                        rainViewerHost = fetched.rainViewerHost.ifBlank { prev?.rainViewerHost.orEmpty() },
                        rainViewerFrames = fetched.rainViewerFrames.ifEmpty { prev?.rainViewerFrames.orEmpty() },
                        centerLat = if (fetched.gridPoints.isNotEmpty()) lat else (prev?.centerLat ?: lat),
                        centerLon = if (fetched.gridPoints.isNotEmpty()) lon else (prev?.centerLon ?: lon),
                        gridSpanDeg = if (fetched.gridPoints.isNotEmpty()) fetched.gridSpanDeg else (prev?.gridSpanDeg ?: fetched.gridSpanDeg),
                        fetchedAtMs = if (fetched.fetchedAtMs > 0L) fetched.fetchedAtMs else (prev?.fetchedAtMs ?: 0L),
                        globalFetchedAtMs = if (fetched.globalFetchedAtMs > 0L) fetched.globalFetchedAtMs else (prev?.globalFetchedAtMs ?: 0L),
                        aqiFetchedAtMs = if (fetched.aqiFetchedAtMs > 0L) fetched.aqiFetchedAtMs else (prev?.aqiFetchedAtMs ?: 0L),
                        radarFetchedAtMs = if (fetched.radarFetchedAtMs > 0L) fetched.radarFetchedAtMs else (prev?.radarFetchedAtMs ?: 0L),
                        hazardsFetchedAtMs = if (fetched.hazardsFetchedAtMs > 0L) fetched.hazardsFetchedAtMs else (prev?.hazardsFetchedAtMs ?: 0L),
                        timezoneId = resolvedTz,
                        isFromCache = false
                    )
                    weatherPayload = merged
                    if (weatherAutoCacheEnabled || force) {
                        WeatherCacheStore.save(context, merged)
                    }
                    com.example.widgets.WidgetSnapshotStore.saveLocationTimezone(context, resolvedTz)
                    com.example.widgets.WidgetSnapshotStore.notifyWeatherSynced()
                    weatherCacheStatus = WeatherCacheStore.getStatus(context, merged)
                    if (force) onNotify("Weather & hazard data cached offline")
                } else if (force) {
                    onNotify(
                        if (weatherCacheStatus.exists) "Offline — using cached weather (${weatherCacheStatus.ageLabel()})"
                        else "Offline — connect to fetch weather & hazard data"
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                if (weatherFetchJob === launchedJob) {
                    isLoadingWeather = false
                }
            }
        }
        weatherFetchJob = launchedJob
    }

    fun loadExtendedWeatherForTarget(
        lat: Double,
        lon: Double,
        isFromPin: Boolean,
        sourceTitle: String,
        weatherDataSource: WeatherDataSource,
        weatherCustomSourceUrl: String
    ) {
        extendedWeatherJob?.cancel()
        isLoadingExtendedWeather = true
        val resolvedUrl = weatherDataSource.resolveForecastUrl(weatherCustomSourceUrl)
        extendedWeatherJob = scope.launch {
            try {
                val report = ExtendedWeatherClient.fetch(
                    lat = lat,
                    lon = lon,
                    isFromPin = isFromPin,
                    sourceTitle = sourceTitle,
                    forecastBaseUrl = resolvedUrl,
                    fallbackPayload = weatherPayload
                )
                extendedWeatherReport = report
                if (!isFromPin && !report.isOfflineFallback && report.tempC != null) {
                    com.example.widgets.WidgetSnapshotStore.saveSpotWeather(
                        context,
                        SpotWeatherSnapshot(
                            latitude = lat,
                            longitude = lon,
                            forecastBaseUrl = resolvedUrl,
                            tempC = report.tempC,
                            apparentTempC = report.apparentTempC,
                            weatherCode = report.weatherCode,
                            isDay = report.isDay,
                            humidityPct = report.humidityPct,
                            windSpeedKmh = report.windSpeedKmh,
                            windDirDeg = report.windDirDeg,
                            cloudPct = report.cloudPct,
                            timezoneId = report.timezoneId,
                            fetchedAtMs = report.fetchedAtMs
                        )
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                isLoadingExtendedWeather = false
            }
        }
    }

    fun openLocationInfo(
        lat: Double,
        lon: Double,
        isFromGps: Boolean,
        title: String,
        gpsFix: GpsFix?,
        weatherDataSource: WeatherDataSource,
        weatherCustomSourceUrl: String,
        showWeather: Boolean = true,
        wikipediaTag: String? = null,
        imageHintUrl: String? = null
    ) {
        val matchingTemp = tempSearchPin?.takeIf {
            kotlin.math.abs(it.latitude - lat) < 0.0005 && kotlin.math.abs(it.longitude - lon) < 0.0005
        }
        val effectiveWiki = wikipediaTag ?: matchingTemp?.wikipediaTag
        val effectiveImg = imageHintUrl ?: matchingTemp?.previewPhotoUrl
        locationInfoTarget = Triple(lat, lon, isFromGps)
        locationInfoSourceTitle = title
        locationInfoShowWeather = showWeather
        showLocationInfoSheet = true
        isLoadingLocationInfo = true
        locationInfoData = LocationInfoData(
            latitude = lat,
            longitude = lon,
            isFromGps = isFromGps,
            gpsAccuracyM = if (isFromGps && gpsFix?.hasAccuracy == true) gpsFix.accuracyM else null,
            gpsSpeedMps = null,
            gpsBearingDeg = if (isFromGps && gpsFix?.hasBearing == true) gpsFix.bearingDeg else null,
            sourceTitle = title,
            elevationM = if (isFromGps && gpsFix?.hasAltitude == true) gpsFix.altitudeM else null,
            elevationSource = if (isFromGps && gpsFix?.hasAltitude == true) "GPS" else "Loading"
        )
        scope.launch {
            val resolvedUrl = weatherDataSource.resolveForecastUrl(weatherCustomSourceUrl)
            val fetched = LocationInfoClient.fetch(
                lat = lat,
                lon = lon,
                isFromGps = isFromGps,
                sourceTitle = title,
                gpsFix = if (isFromGps) gpsFix else null,
                forecastBaseUrl = resolvedUrl,
                wikipediaTag = effectiveWiki,
                imageHintUrl = effectiveImg
            )
            locationInfoData = fetched
            val nearGps = isFromGps || (gpsFix != null && GeoMath.haversineKm(gpsFix.latitude, gpsFix.longitude, lat, lon) <= 15.0)
            if (nearGps && !fetched.isOfflineFallback && fetched.temperatureC != null) {
                com.example.widgets.WidgetSnapshotStore.saveSpotWeather(
                    context,
                    SpotWeatherSnapshot(
                        latitude = lat,
                        longitude = lon,
                        forecastBaseUrl = resolvedUrl,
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
            } else if (nearGps && !fetched.timezoneId.isNullOrBlank()) {
                com.example.widgets.WidgetSnapshotStore.saveLocationTimezone(context, fetched.timezoneId)
                com.example.widgets.WidgetSnapshotStore.notifyWeatherSynced()
            }
            isLoadingLocationInfo = false
        }
    }

    fun selectRouteIndex(index: Int) {
        val ready = routeState as? RouteState.Ready ?: return
        if (index !in ready.allRoutes.indices || index == ready.selectedIndex) return
        routeState = ready.copy(route = ready.allRoutes[index], selectedIndex = index)
        spokenCueKeys.clear()
        isRoadOffRoute = false
        offRouteStreak = 0
    }

    fun dropPinAt(lat: Double, lon: Double, zoomTo: Boolean = false, onSelectPin: (Long?) -> Unit) {
        isFollowingCamera = false
        onSelectPin(null)
        val coordLabel = GeoMath.formatCoord(lat, lon)
        tempSearchPin = TempSearchPin(
            name = "Dropped Pin",
            subtitle = coordLabel,
            latitude = lat,
            longitude = lon,
            recommendedZoom = 17.0
        )
        if (zoomTo) {
            val maxZoom = styleMode.maxResolutionZoom(null)
            val targetZoom = (mapRef?.cameraPosition?.zoom?.coerceAtLeast(16.8) ?: 17.0).coerceAtMost(maxZoom)
            mapRef?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lon), targetZoom), 600)
        }
        scope.launch {
            val geo = LocationInfoClient.reverseGeocode(lat, lon)
            if (geo != null) {
                val cur = tempSearchPin
                if (cur != null && cur.latitude == lat && cur.longitude == lon) {
                    tempSearchPin = cur.copy(
                        name = geo.shortName,
                        subtitle = geo.fullAddress,
                        category = geo.placeType ?: cur.category
                    )
                }
            }
        }
    }

    fun computeNavBearing(
        lat: Double,
        lon: Double,
        gpsFix: GpsFix?,
        navigationTarget: NavigationTarget?,
        trackProgress: TrackProgressSnapshot?
    ): Double {
        if (gpsFix != null && gpsFix.hasBearing && gpsFix.bearingDeg != 0f) {
            return gpsFix.bearingDeg.toDouble()
        }
        val activePts = (routeState as? RouteState.Ready)?.route?.points
        if (activePts != null && activePts.size >= 2) {
            val ahead = activePts.firstOrNull { (pLat, pLon) ->
                GeoMath.haversineKm(lat, lon, pLat, pLon) > 0.03
            } ?: activePts.last()
            return GeoMath.bearingDegrees(lat, lon, ahead.first, ahead.second)
        }
        return when {
            followTrack != null && trackProgress != null -> trackProgress.lookaheadBearingDeg
            navigationTarget != null -> GeoMath.bearingDegrees(lat, lon, navigationTarget.latitude, navigationTarget.longitude)
            else -> 0.0
        }
    }

    fun startFollowTrack(
        track: FieldTrackEntity,
        reversed: Boolean = false,
        onSelectTrack: (Long?) -> Unit,
        onStartNavigation: (NavigationTarget) -> Unit,
        onNotify: (String) -> Unit,
        onSpeakNavCue: (String, Boolean) -> Unit
    ) {
        val pts = TrackPoint.deserializeList(track.pointsJson).map { it.lat to it.lon }
        if (pts.size < 2) {
            onNotify("Track needs at least 2 GPS points to follow")
            return
        }
        val targetTrack = FollowTrackTarget(
            trackId = track.id,
            name = track.name,
            points = pts,
            elevationGainM = track.elevationGainM,
            isReversed = reversed
        )
        followTrack = targetTrack
        followTrackCursorIdx = 0
        spokenCueKeys.clear()
        val endPt = targetTrack.activePoints.last()
        onSelectTrack(track.id)
        showSavedTracksLayer = true
        onStartNavigation(
            NavigationTarget(
                name = targetTrack.name,
                latitude = endPt.first,
                longitude = endPt.second,
                subtitle = if (reversed) "Follow track (reversed)" else "Follow track"
            )
        )
        isNavigatingActive = true
        isFollowingCamera = true
        onNotify("Following \"${track.name}\"" + if (reversed) " (reversed)" else "")
        onSpeakNavCue("Following trail ${track.name}", false)
    }

    fun applyActiveMapStyle(map: MapLibreMap, activeStyleKey: String, onLoaded: () -> Unit) {
        val builder = if (activeStyleKey.startsWith("json:")) {
            Style.Builder().fromJson(activeStyleKey.removePrefix("json:"))
        } else {
            Style.Builder().fromUri(activeStyleKey.removePrefix("url:"))
        }
        map.setStyle(builder) { onLoaded() }
    }

    fun fitCameraToTrack(track: FieldTrackEntity) {
        val pts = TrackPoint.deserializeList(track.pointsJson)
        val map = mapRef ?: return
        if (pts.size < 2) return
        val builder = LatLngBounds.Builder()
        pts.forEach { builder.include(LatLng(it.lat, it.lon)) }
        runCatching {
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 96))
        }
    }

    fun fitCameraToPlaceBounds(
        bounds: PlaceBoundsHint?,
        fallbackLat: Double,
        fallbackLon: Double,
        fallbackZoom: Double,
        maxZoom: Double,
        durationMs: Int = 700
    ) {
        val map = mapRef ?: return
        val latSpan = bounds?.let { abs(it.north - it.south) } ?: 0.0
        val lonSpan = bounds?.let { abs(it.east - it.west) } ?: 0.0
        val minSpan = minOf(latSpan, lonSpan)
        val maxSpan = maxOf(latSpan, lonSpan)
        val fitted = if (
            bounds != null &&
            minSpan > 0.0003 &&
            maxSpan > 0.0008 &&
            latSpan < 140.0 &&
            lonSpan < 175.0
        ) {
            runCatching {
                val llBounds = LatLngBounds.from(
                    bounds.north.coerceIn(-84.5, 84.5),
                    bounds.east.coerceIn(-180.0, 180.0),
                    bounds.south.coerceIn(-84.5, 84.5),
                    bounds.west.coerceIn(-180.0, 180.0)
                )
                val wPx = mapContainerSize.width
                val hPx = mapContainerSize.height
                val d = density.coerceAtLeast(1f)
                val horizPad = if (wPx > 0) (36f * d).toInt().coerceAtMost((wPx * 0.18f).toInt()) else 84
                val topPad = if (hPx > 0) (112f * d).toInt().coerceAtMost((hPx * 0.22f).toInt()) else 180
                val bottomPad = if (hPx > 0) (215f * d).toInt().coerceAtMost((hPx * 0.36f).toInt()) else 280
                map.animateCamera(
                    CameraUpdateFactory.newLatLngBounds(llBounds, horizPad, topPad, horizPad, bottomPad),
                    durationMs
                )
                true
            }.getOrDefault(false)
        } else false

        if (!fitted) {
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(fallbackLat, fallbackLon),
                    fallbackZoom.coerceAtMost(maxZoom)
                ),
                durationMs
            )
        }
    }

    fun focusNavigationCamera(
        lat: Double,
        lon: Double,
        gpsFix: GpsFix?,
        navigationTarget: NavigationTarget?,
        trackProgress: TrackProgressSnapshot?,
        durationMs: Int = 650
    ) {
        val map = mapRef ?: return
        val heading = computeNavBearing(lat, lon, gpsFix, navigationTarget, trackProgress)
        map.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(lat, lon))
                    .zoom(if (routeProfile == RouteProfile.WALK) 17.5 else 16.5)
                    .tilt(48.0)
                    .bearing(heading)
                    .build()
            ),
            durationMs
        )
    }

    fun enterActiveNavigationNow(
        navigationTarget: NavigationTarget?,
        originLat: Double,
        originLon: Double,
        gpsFix: GpsFix?,
        trackProgress: TrackProgressSnapshot?,
        recordNavOnStart: Boolean,
        trackRecording: TrackRecordingState,
        onStartLiveGps: (Boolean) -> Boolean,
        onStartTrackRecording: () -> Unit,
        onNotify: (String) -> Unit
    ) {
        val target = navigationTarget ?: return
        isNavigatingActive = true
        isFollowingCamera = true
        onStartLiveGps(true)
        if (recordNavOnStart && !trackRecording.isRecording) {
            navRecordedTrackName = "Nav to ${target.name}"
            onStartTrackRecording()
            onNotify("Navigation & recording started")
        } else {
            onNotify("Navigation started")
        }
        focusNavigationCamera(originLat, originLon, gpsFix, navigationTarget, trackProgress, durationMs = 750)
    }

    fun refreshOfflineRegions(onNotify: (String) -> Unit) {
        offlineManager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(offlineRegions: Array<OfflineRegion>?) {
                val mapped = offlineRegions.orEmpty().map { region ->
                    val def = region.definition as? OfflineTilePyramidRegionDefinition
                    val fallbackLayer = OfflineMapLayer.fromStyleUrl(def?.styleURL)
                    val metaJson = runCatching {
                        JSONObject(String(region.metadata, Charsets.UTF_8))
                    }.getOrNull()
                    val name = metaJson?.optString("name", "").takeIf { !it.isNullOrBlank() }
                        ?: "Region ${region.id}"
                    val layerLabel = metaJson?.optString("layerLabel", "").takeIf { !it.isNullOrBlank() }
                        ?: fallbackLayer.shortLabel
                    val versionDate = metaJson?.optString("versionDate", "").takeIf { !it.isNullOrBlank() }
                        ?: "Unknown date"
                    SavedOfflineRegionUi(
                        id = region.id,
                        name = name,
                        layerLabel = layerLabel,
                        versionDate = versionDate,
                        sizeBytes = 0L,
                        styleUrl = def?.styleURL,
                        region = region,
                        definition = def
                    )
                }
                savedRegions = mapped
                mapped.forEach { item ->
                    item.region.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
                        override fun onStatus(status: OfflineRegionStatus?) {
                            val bytes = status?.completedResourceSize ?: return
                            savedRegions = savedRegions.map { existing ->
                                if (existing.id == item.id) {
                                    existing.copy(sizeBytes = bytes, isComplete = status.isComplete)
                                } else {
                                    existing
                                }
                            }
                        }

                        override fun onError(error: String?) = Unit
                    })
                }
            }

            override fun onError(error: String) {
                onNotify("Offline region list error: $error")
            }
        })
    }

    fun downloadLayerQueue(
        regionName: String,
        bounds: LatLngBounds,
        minZoom: Double,
        maxZoom: Double,
        layers: List<OfflineMapLayer>,
        index: Int,
        replaceRegion: OfflineRegion? = null,
        onNotify: (String) -> Unit
    ) {
        if (index >= layers.size) {
            downloadProgress = -1f
            downloadStatusLabel = ""
            NomadDownloadService.stop(context)
            refreshOfflineRegions(onNotify)
            val summary = if (layers.size == 1) layers.first().shortLabel else "${layers.size} layers"
            onNotify("Saved \"$regionName\" ($summary · ${OfflineMapEstimator.todayVersionDate()})")
            NomadNotifications.postAlert(context, 5, "Offline map ready", "\"$regionName\" ($summary) is saved offline.")
            return
        }
        val layer = layers[index]
        val versionDate = OfflineMapEstimator.todayVersionDate()
        val def = OfflineTilePyramidRegionDefinition(
            layer.styleUrl,
            bounds,
            minZoom,
            maxZoom.coerceIn(minZoom + 1.0, 17.0),
            context.resources.displayMetrics.density
        )
        val meta = JSONObject()
            .put("name", regionName)
            .put("layerId", layer.id)
            .put("layerLabel", layer.shortLabel)
            .put("versionDate", versionDate)
            .toString()
            .toByteArray(Charsets.UTF_8)

        val layerPrefix = if (layers.size > 1) "Layer ${index + 1}/${layers.size} · " else ""
        downloadProgress = (index.toFloat() / layers.size.toFloat()).coerceIn(0f, 1f)
        downloadStatusLabel = "${layerPrefix}Preparing ${layer.shortLabel}…"
        var lastMapNotifMs = 0L
        NomadDownloadService.startOrUpdate(
            context,
            "Saving map: $regionName",
            downloadStatusLabel,
            (downloadProgress * 100f).toInt().coerceIn(0, 100)
        )

        offlineManager.createOfflineRegion(
            def,
            meta,
            object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) {
                    var handledComplete = false
                    offlineRegion.setObserver(object : OfflineRegion.OfflineRegionObserver {
                        override fun onStatusChanged(status: OfflineRegionStatus) {
                            val layerFrac = if (status.requiredResourceCount > 0) {
                                status.completedResourceCount.toFloat() / status.requiredResourceCount.toFloat()
                            } else 0f
                            val overallFrac = (index + layerFrac.coerceIn(0f, 1f)) / layers.size.toFloat()
                            downloadProgress = overallFrac.coerceIn(0f, 1f)
                            val sizeLabel = OfflineMapEstimator.formatBytes(status.completedResourceSize)
                            downloadStatusLabel =
                                "$layerPrefix${layer.shortLabel} · ${(layerFrac * 100).toInt()}% ($sizeLabel)"
                            val now = System.currentTimeMillis()
                            if (now - lastMapNotifMs >= 600L || status.isComplete) {
                                lastMapNotifMs = now
                                NomadDownloadService.startOrUpdate(
                                    context,
                                    "Saving map: $regionName",
                                    downloadStatusLabel,
                                    (overallFrac * 100f).toInt().coerceIn(0, 100)
                                )
                            }
                            if (status.isComplete && !handledComplete) {
                                handledComplete = true
                                offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                if (replaceRegion != null && index == 0) {
                                    replaceRegion.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                                        override fun onDelete() {
                                            downloadLayerQueue(regionName, bounds, minZoom, maxZoom, layers, index + 1, null, onNotify)
                                        }

                                        override fun onError(error: String) {
                                            downloadLayerQueue(regionName, bounds, minZoom, maxZoom, layers, index + 1, null, onNotify)
                                        }
                                    })
                                } else {
                                    downloadLayerQueue(regionName, bounds, minZoom, maxZoom, layers, index + 1, null, onNotify)
                                }
                            }
                        }

                        override fun onError(error: OfflineRegionError) {
                            downloadProgress = -1f
                            downloadStatusLabel = ""
                            NomadDownloadService.stop(context)
                            refreshOfflineRegions(onNotify)
                            onNotify("Map download error (${layer.shortLabel}): ${error.message}")
                        }

                        override fun mapboxTileCountLimitExceeded(limit: Long) {
                            downloadProgress = -1f
                            downloadStatusLabel = ""
                            NomadDownloadService.stop(context)
                            onNotify("Area exceeded tile limit ($limit tiles) — lower detail or split region")
                        }
                    })
                    offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
                }

                override fun onError(error: String) {
                    downloadProgress = -1f
                    downloadStatusLabel = ""
                    NomadDownloadService.stop(context)
                    onNotify("Could not create offline area: $error")
                }
            }
        )
    }

    fun startSelectedAreaDownload(regionName: String, onNotify: (String) -> Unit) {
        val bounds = markedBounds ?: run {
            onNotify("Map area is not ready yet — pan slightly and retry")
            return
        }
        val layers = selectedOfflineLayers.toList()
        if (layers.isEmpty()) {
            onNotify("Select at least one map layer to download")
            return
        }
        isSelectingOfflineArea = false
        downloadLayerQueue(
            regionName = regionName.trim().ifBlank { "Offline Area" },
            bounds = bounds,
            minZoom = offlineMinZoom.toDouble(),
            maxZoom = offlineMaxZoom.toDouble(),
            layers = layers,
            index = 0,
            replaceRegion = null,
            onNotify = onNotify
        )
    }
}

@Composable
internal fun rememberMapScreenState(
    context: Context,
    scope: CoroutineScope,
    density: Float,
    gpsLocation: Pair<Double, Double>?
): MapScreenState {
    val offlineManager = remember {
        MapLibre.getInstance(context)
        OfflineManager.getInstance(context).apply {
            runCatching { setOfflineMapboxTileCountLimit(OfflineMapEstimator.MAPLIBRE_SAFE_TILE_LIMIT) }
            runCatching {
                setMaximumAmbientCacheSize(2L * 1024L * 1024L * 1024L, object : OfflineManager.FileSourceCallback {
                    override fun onSuccess() = Unit
                    override fun onError(message: String) = Unit
                })
            }
        }
    }
    val layerBitmaps = rememberMapLayerBitmaps(context)
    return remember {
        MapScreenState(
            context = context,
            scope = scope,
            density = density,
            initialLat = gpsLocation?.first ?: 45.3736,
            initialLon = gpsLocation?.second ?: -121.6959,
            initialZoom = if (gpsLocation != null) 14.0 else 10.5,
            offlineManager = offlineManager,
            layerBitmaps = layerBitmaps
        )
    }
}
