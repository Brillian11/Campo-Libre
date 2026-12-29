package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CustomRouteOrigin
import com.example.core.ExtendedWeatherReport
import com.example.core.GeoMath
import com.example.core.GoogleMapsLinkParser
import com.example.core.GpsFix
import com.example.core.MapStyleMode
import com.example.core.MapTools
import com.example.core.MeasurementUnit
import com.example.core.NavigationTarget
import com.example.core.OnlinePlaceGeocoder
import com.example.core.OnlinePlaceHit
import com.example.core.RouteManeuver
import com.example.core.RouteProfile
import com.example.core.RouteState
import com.example.core.RulerMetrics
import com.example.core.TempSearchPin
import com.example.core.TrackRecordingState
import com.example.core.HumiditySubMode
import com.example.core.TempSubMode
import com.example.core.WeatherCachePayload
import com.example.core.WeatherCacheStatus
import com.example.core.WeatherOverlayMode
import com.example.core.WeatherRasterEngine
import com.example.core.WeatherSubModeSelection
import com.example.core.WeatherUnit
import com.example.core.WindSubMode
import com.example.data.db.FieldPinEntity
import com.example.data.db.FieldTrackEntity
import com.example.ui.components.MapInlineStatus
import com.example.ui.components.MapUnifiedTopBar
import com.example.ui.components.NightDarkMapBanner
import com.example.ui.components.RoutePreviewTopCard
import com.example.ui.components.WeatherSideLayerStack
import com.example.ui.components.inferPlaceIcon
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap

@Composable
internal fun BoxScope.MapTopChromeOverlay(
    mapRef: MapLibreMap?,
    headerSearchQuery: String,
    headerSearchSubmitNonce: Int,
    pins: List<FieldPinEntity>,
    tracks: List<FieldTrackEntity>,
    selectedTrackId: Long?,
    onlinePlaceHits: List<OnlinePlaceHit>,
    isSearchingPlaces: Boolean,
    showNightDarkBanner: Boolean,
    styleMode: MapStyleMode,
    cameraBearing: Float,
    downloadProgress: Float,
    downloadStatusLabel: String,
    trackRecording: TrackRecordingState,
    rulerModeEnabled: Boolean,
    rulerPointCount: Int,
    rulerMetrics: RulerMetrics,
    measurementUnit: MeasurementUnit,
    navigationTarget: NavigationTarget?,
    isNavigatingActive: Boolean,
    weatherPayload: WeatherCachePayload?,
    extendedWeatherReport: ExtendedWeatherReport? = null,
    gpsFix: GpsFix?,
    cameraCenterLat: Double,
    cameraCenterLon: Double,
    weatherUnit: WeatherUnit,
    weatherOverlayMode: WeatherOverlayMode,
    showWildfiresLayer: Boolean,
    showCyclonesLayer: Boolean,
    weatherStackExpanded: Boolean,
    isLoadingWeather: Boolean,
    weatherCacheStatus: WeatherCacheStatus,
    isSelectingOfflineArea: Boolean,
    isPickingStartOnMap: Boolean,
    routeOriginLat: Double,
    routeOriginLon: Double,
    routeProfile: RouteProfile,
    routeState: RouteState,
    recordNavOnStart: Boolean,
    customOrigin: CustomRouteOrigin?,
    originLat: Double,
    originLon: Double,
    onSetOnlinePlaceHits: (List<OnlinePlaceHit>) -> Unit,
    onSetSearchingPlaces: (Boolean) -> Unit,
    onSetFollowingCamera: (Boolean) -> Unit,
    onSelectPin: (Long?) -> Unit,
    onSetTempSearchPin: (TempSearchPin?) -> Unit,
    onClearHeaderSearch: () -> Unit,
    onSetShowSavedTracksLayer: (Boolean) -> Unit,
    onSelectTrack: (Long?) -> Unit,
    onFitCameraToTrack: (FieldTrackEntity) -> Unit,
    onSwitchToDarkMap: () -> Unit,
    onDismissNightDarkPrompt: () -> Unit,
    onResetCameraBearing: () -> Unit,
    onOpenLayersSheet: () -> Unit,
    onTogglePauseRecording: () -> Unit,
    onOpenSaveTrackDialog: () -> Unit,
    onToggleWeatherStack: () -> Unit,
    onSetWeatherStackExpanded: (Boolean) -> Unit,
    onSelectWeatherOverlay: (WeatherOverlayMode) -> Unit,
    onRefreshWeatherNow: () -> Unit,
    onOpenWeatherSheet: () -> Unit,
    onCancelPickStart: () -> Unit,
    onToggleRecordNavOnStart: () -> Unit,
    onSelectRouteProfile: (RouteProfile) -> Unit,
    onOpenStartOriginDialog: () -> Unit,
    onSetCustomOrigin: (CustomRouteOrigin?) -> Unit,
    onStartNavigation: (NavigationTarget) -> Unit,
    onBeginActiveNavigation: () -> Unit,
    onStopNavigationFlow: () -> Unit,
    onNotify: (String) -> Unit,
    isPreviewingRoute: Boolean = false,
    previewManeuver: RouteManeuver? = null,
    previewStepIndex: Int = 0,
    previewTotalSteps: Int = 0,
    onExitRoutePreview: () -> Unit = {},
    inlineStatus: MapInlineStatus? = null,
    applyStatusBarPadding: Boolean = false,
    onHeaderSearchQueryChange: (String) -> Unit = {},
    onHeaderSearchSubmit: () -> Unit = {},
    weatherSubModes: WeatherSubModeSelection = WeatherSubModeSelection(),
    onSelectWindSubMode: (WindSubMode) -> Unit = {},
    onSelectTempSubMode: (TempSubMode) -> Unit = {},
    onSelectHumiditySubMode: (HumiditySubMode) -> Unit = {}
) {
    var isFullscreenSearchOpen by remember { mutableStateOf(false) }
    var isResolvingMapLink by remember { mutableStateOf(false) }
    val fullscreenSearchFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(applyStatusBarPadding) {
        if (!applyStatusBarPadding) {
            isFullscreenSearchOpen = false
        }
    }
    LaunchedEffect(isFullscreenSearchOpen, applyStatusBarPadding) {
        if (isFullscreenSearchOpen && applyStatusBarPadding) {
            runCatching { fullscreenSearchFocus.requestFocus() }
        }
    }
    BackHandler(enabled = applyStatusBarPadding && isFullscreenSearchOpen) {
        isFullscreenSearchOpen = false
        onClearHeaderSearch()
    }

    Column(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .let { if (applyStatusBarPadding) it.statusBarsPadding() else it }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val mapQuery = headerSearchQuery.trim()
        val parsedCoords = remember(mapQuery) {
            MapTools.parseCoordinates(mapQuery)
        }
        val looksLikeMapUrl = remember(mapQuery) {
            GoogleMapsLinkParser.looksLikeMapUrl(mapQuery)
        }
        val matchingPins = remember(pins, mapQuery) {
            if (mapQuery.isBlank() || looksLikeMapUrl) emptyList()
            else pins.filter {
                it.name.contains(mapQuery, ignoreCase = true) ||
                    it.category.contains(mapQuery, ignoreCase = true) ||
                    it.notes.contains(mapQuery, ignoreCase = true)
            }.take(5)
        }
        val matchingTracks = remember(tracks, mapQuery) {
            if (mapQuery.isBlank() || looksLikeMapUrl) emptyList()
            else tracks.filter { it.name.contains(mapQuery, ignoreCase = true) }.take(4)
        }

        val keyboardController = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current

        fun dismissSearchUi() {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
            isFullscreenSearchOpen = false
            onClearHeaderSearch()
        }

        LaunchedEffect(mapQuery, parsedCoords, looksLikeMapUrl, cameraCenterLat, cameraCenterLon) {
            if (mapQuery.length < 3 || parsedCoords != null || looksLikeMapUrl) {
                onSetOnlinePlaceHits(emptyList())
                onSetSearchingPlaces(false)
                return@LaunchedEffect
            }
            delay(260L)
            onSetSearchingPlaces(true)
            val res = OnlinePlaceGeocoder.search(mapQuery, cameraCenterLat, cameraCenterLon)
            onSetOnlinePlaceHits(res.getOrDefault(emptyList()))
            onSetSearchingPlaces(false)
        }

        fun dropPinAndJump(pin: TempSearchPin, zoom: Double = pin.recommendedZoom) {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
            onSetFollowingCamera(false)
            onSelectPin(null)
            onSetTempSearchPin(pin)
            val maxZoom = styleMode.maxResolutionZoom(null)
            val targetZoom = zoom.coerceAtMost(maxZoom)
            val bounds = pin.bounds
            val latSpan = bounds?.let { kotlin.math.abs(it.north - it.south) } ?: 0.0
            val lonSpan = bounds?.let { kotlin.math.abs(it.east - it.west) } ?: 0.0
            val maxSpan = maxOf(latSpan, lonSpan)
            val minSpan = minOf(latSpan, lonSpan)
            val shouldFitBounds = bounds != null &&
                minSpan > 0.0003 &&
                maxSpan > 0.0008 &&
                latSpan < 140.0 &&
                lonSpan < 175.0 &&
                OnlinePlaceGeocoder.isBorderAreaPlace(pin.category)
            val fitSucceeded = if (shouldFitBounds && bounds != null) {
                runCatching {
                    val latLngBounds = LatLngBounds.from(
                        bounds.north.coerceIn(-84.5, 84.5),
                        bounds.east.coerceIn(-180.0, 180.0),
                        bounds.south.coerceIn(-84.5, 84.5),
                        bounds.west.coerceIn(-180.0, 180.0)
                    )
                    mapRef?.animateCamera(
                        CameraUpdateFactory.newLatLngBounds(latLngBounds, 84, 180, 84, 280),
                        700
                    )
                    mapRef != null
                }.getOrDefault(false)
            } else false
            if (!fitSucceeded) {
                mapRef?.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(LatLng(pin.latitude, pin.longitude), targetZoom),
                    700
                )
            }
            isFullscreenSearchOpen = false
            onClearHeaderSearch()
        }

        fun resolveAndOpenMapUrl(raw: String) {
            if (isResolvingMapLink) return
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
            scope.launch {
                isResolvingMapLink = true
                val parsed = GoogleMapsLinkParser.extractAndParseFromText(raw)
                if (parsed == null) {
                    isResolvingMapLink = false
                    onNotify("Couldn't extract a location from that map link")
                    return@launch
                }
                val resolvedPin = OnlinePlaceGeocoder.resolveMapLinkPin(parsed, cameraCenterLat, cameraCenterLon)
                isResolvingMapLink = false
                if (resolvedPin != null) {
                    dropPinAndJump(resolvedPin, zoom = resolvedPin.recommendedZoom)
                    if (parsed.startNavigation) {
                        onStartNavigation(
                            NavigationTarget(
                                name = resolvedPin.name,
                                latitude = resolvedPin.latitude,
                                longitude = resolvedPin.longitude,
                                subtitle = resolvedPin.subtitle
                            )
                        )
                    }
                    onNotify("Opened link: ${resolvedPin.name}")
                } else if (!parsed.searchQuery.isNullOrBlank()) {
                    val q = parsed.searchQuery
                    onHeaderSearchQueryChange(q)
                    onSetOnlinePlaceHits(emptyList())
                    onNotify("No place match on map for \"$q\"")
                } else {
                    onNotify("Couldn't extract a location from that map link")
                }
            }
        }

        LaunchedEffect(headerSearchSubmitNonce) {
            if (headerSearchSubmitNonce <= 0 || mapQuery.isBlank()) return@LaunchedEffect
            when {
                looksLikeMapUrl -> resolveAndOpenMapUrl(mapQuery)
                parsedCoords != null -> {
                    dropPinAndJump(
                        TempSearchPin(
                            name = "Pinned Coordinate",
                            subtitle = parsedCoords.formatted,
                            latitude = parsedCoords.latitude,
                            longitude = parsedCoords.longitude,
                            recommendedZoom = 17.0
                        )
                    )
                }
                matchingPins.isNotEmpty() -> {
                    val first = matchingPins.first()
                    onSetFollowingCamera(false)
                    onSetTempSearchPin(null)
                    onSelectPin(first.id)
                    val maxZoom = styleMode.maxResolutionZoom(null)
                    mapRef?.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(LatLng(first.latitude, first.longitude), 17.0.coerceAtMost(maxZoom)),
                        650
                    )
                    dismissSearchUi()
                }
                matchingTracks.isNotEmpty() -> {
                    val first = matchingTracks.first()
                    onSetFollowingCamera(false)
                    onSetShowSavedTracksLayer(true)
                    onSelectTrack(first.id)
                    onFitCameraToTrack(first)
                    dismissSearchUi()
                }
                onlinePlaceHits.isNotEmpty() -> {
                    val first = onlinePlaceHits.first()
                    dropPinAndJump(
                        TempSearchPin(
                            name = first.shortName,
                            subtitle = first.subtitle,
                            latitude = first.latitude,
                            longitude = first.longitude,
                            category = first.placeType,
                            bounds = first.bounds,
                            recommendedZoom = first.recommendedZoom,
                            osmType = first.osmType,
                            osmId = first.osmId
                        ),
                        zoom = first.recommendedZoom
                    )
                }
                else -> onNotify("No saved pin, place, or coordinates matched \"$mapQuery\"")
            }
        }

        // Fullscreen inline search bar appearing on top of the compass, weather & map type row
        if (applyStatusBarPadding && isFullscreenSearchOpen) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("map_fullscreen_search_bar"),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { dismissSearchUi() },
                        modifier = Modifier.testTag("map_fullscreen_search_close")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close search bar",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    BasicTextField(
                        value = headerSearchQuery,
                        onValueChange = onHeaderSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            if (looksLikeMapUrl) resolveAndOpenMapUrl(mapQuery)
                            else onHeaderSearchSubmit()
                        }),
                        decorationBox = { innerTextField ->
                            if (headerSearchQuery.isEmpty()) {
                                Text(
                                    text = "Search place, coords, or map URL…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(fullscreenSearchFocus)
                            .testTag("map_fullscreen_search_input")
                    )
                    if (headerSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onHeaderSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search text",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        IconButton(onClick = {
                            if (mapQuery.isNotEmpty()) onHeaderSearchSubmit()
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        if (mapQuery.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("map_header_search_results"),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 6.dp
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    if (looksLikeMapUrl) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { resolveAndOpenMapUrl(mapQuery) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("map_search_open_url_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isResolvingMapLink) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = "Open map link",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isResolvingMapLink) "Resolving map link…" else "Open map link",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Google Maps, Apple Maps, OSM, Waze, Bing, HERE, Yandex",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (parsedCoords != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    dropPinAndJump(
                                        TempSearchPin(
                                            name = "Pinned Coordinate",
                                            subtitle = parsedCoords.formatted,
                                            latitude = parsedCoords.latitude,
                                            longitude = parsedCoords.longitude
                                        )
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pin ${parsedCoords.formatted}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = MonoFontFamily
                                )
                                Text(
                                    text = "Decimal or DMS coordinate · drops a pin",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    matchingPins.forEach { pin ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetFollowingCamera(false)
                                    onSetTempSearchPin(null)
                                    onSelectPin(pin.id)
                                    val maxZoom = styleMode.maxResolutionZoom(null)
                                    mapRef?.animateCamera(
                                        CameraUpdateFactory.newLatLngZoom(LatLng(pin.latitude, pin.longitude), 17.0.coerceAtMost(maxZoom)),
                                        650
                                    )
                                    dismissSearchUi()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pin.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(pin.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    matchingTracks.forEach { trk ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetFollowingCamera(false)
                                    onSetShowSavedTracksLayer(true)
                                    onSelectTrack(trk.id)
                                    onFitCameraToTrack(trk)
                                    dismissSearchUi()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Route, contentDescription = null, tint = NomadTheme.colors.ok, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(trk.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${GeoMath.formatDistance(trk.distanceKm, measurementUnit)} track", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (isSearchingPlaces) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Searching places online…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    onlinePlaceHits.forEach { place ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    dropPinAndJump(
                                        TempSearchPin(
                                            name = place.shortName,
                                            subtitle = place.subtitle,
                                            latitude = place.latitude,
                                            longitude = place.longitude,
                                            category = place.placeType,
                                            bounds = place.bounds,
                                            recommendedZoom = place.recommendedZoom,
                                            osmType = place.osmType,
                                            osmId = place.osmId
                                        ),
                                        zoom = place.recommendedZoom
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = inferPlaceIcon(
                                    category = place.placeType,
                                    name = place.shortName,
                                    subtitle = place.subtitle,
                                    fallback = Icons.Rounded.Public
                                ),
                                contentDescription = place.placeType ?: "Place result",
                                tint = NomadTheme.colors.info,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(place.shortName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val detailSub = if (!place.placeType.isNullOrBlank()) "${place.placeType} · ${place.subtitle}" else place.subtitle
                                Text(detailSub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (!looksLikeMapUrl && !isSearchingPlaces && parsedCoords == null && matchingPins.isEmpty() && matchingTracks.isEmpty() && onlinePlaceHits.isEmpty()) {
                        Text(
                            text = "No places or saved items match. Try a city name, \"lat, lon\", or paste a map URL.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
        if (showNightDarkBanner) {
            NightDarkMapBanner(
                onSwitchToDark = onSwitchToDarkMap,
                onDismiss = onDismissNightDarkPrompt
            )
        }
        val activePreviewRes = when (styleMode) {
            MapStyleMode.STREET -> R.drawable.img_map_preview_street_1797833047807
            MapStyleMode.DARK -> R.drawable.img_map_preview_dark_1797833053394
            MapStyleMode.TOPO -> R.drawable.img_map_preview_topo_1797833428816
            MapStyleMode.SATELLITE -> R.drawable.img_map_preview_satellite_1798069339593
            MapStyleMode.HYBRID -> R.drawable.img_map_preview_satellite_1798069339593
            MapStyleMode.LIVE_SAT -> R.drawable.img_map_preview_satellite_1798069339593
            MapStyleMode.TERRAIN_3D -> R.drawable.img_map_preview_topo_1797833428816
            MapStyleMode.CYCLING -> R.drawable.img_map_preview_topo_1797833428816
            MapStyleMode.NAUTICAL -> R.drawable.img_map_preview_street_1797833047807
            MapStyleMode.NIGHT_LIGHTS -> R.drawable.img_map_preview_dark_1797833053394
            MapStyleMode.CUSTOM -> R.drawable.img_map_preview_street_1797833047807
        }
        val activeViewedTrack = remember(tracks, selectedTrackId) {
            if (selectedTrackId != null) tracks.firstOrNull { it.id == selectedTrackId } else null
        }
        val hasAnyCombinedMenu = trackRecording.isRecording ||
            downloadProgress >= 0f ||
            rulerModeEnabled ||
            activeViewedTrack != null ||
            navigationTarget != null ||
            isNavigatingActive
        LaunchedEffect(hasAnyCombinedMenu, mapQuery.isNotEmpty(), isSelectingOfflineArea) {
            if (hasAnyCombinedMenu || mapQuery.isNotEmpty() || isSelectingOfflineArea) {
                onSetWeatherStackExpanded(false)
            }
        }
        val spotWeather = remember(
            extendedWeatherReport?.tempC,
            extendedWeatherReport?.weatherCode,
            extendedWeatherReport?.latitude,
            extendedWeatherReport?.longitude,
            extendedWeatherReport?.isFromPin,
            weatherPayload,
            gpsFix?.latitude,
            gpsFix?.longitude,
            cameraCenterLat,
            cameraCenterLon
        ) {
            val lat = gpsFix?.latitude ?: cameraCenterLat
            val lon = gpsFix?.longitude ?: cameraCenterLon
            val liveTemp = extendedWeatherReport?.tempC
            val liveCode = extendedWeatherReport?.weatherCode
            val reportNear = extendedWeatherReport != null && (
                !extendedWeatherReport.isFromPin ||
                    GeoMath.haversineKm(lat, lon, extendedWeatherReport.latitude, extendedWeatherReport.longitude) <= 25.0
                )
            if (liveTemp != null && reportNear) {
                liveTemp to liveCode
            } else if (weatherPayload != null) {
                WeatherRasterEngine.sampleTempCAndCode(
                    payload = weatherPayload,
                    hourOffset = 0,
                    lat = lat,
                    lon = lon
                )
            } else {
                null to null
            }
        }
        MapUnifiedTopBar(
            cameraBearing = cameraBearing,
            onResetNorth = {
                mapRef?.animateCamera(CameraUpdateFactory.bearingTo(0.0))
                onResetCameraBearing()
            },
            styleMode = styleMode,
            activePreviewRes = activePreviewRes,
            onOpenLayersSheet = onOpenLayersSheet,
            downloadProgress = downloadProgress,
            downloadStatusLabel = downloadStatusLabel,
            trackRecording = trackRecording,
            onTogglePauseRecording = onTogglePauseRecording,
            onStopAndSaveRecording = onOpenSaveTrackDialog,
            rulerModeEnabled = rulerModeEnabled,
            rulerPointCount = rulerPointCount,
            rulerMetrics = rulerMetrics,
            viewedTrack = activeViewedTrack,
            onClearViewedTrack = { onSelectTrack(null) },
            measurementUnit = measurementUnit,
            hasNavigation = navigationTarget != null || isNavigatingActive,
            spotTempC = spotWeather.first,
            spotWeatherCode = spotWeather.second,
            weatherUnit = weatherUnit,
            weatherOverlayMode = weatherOverlayMode,
            showWildfiresLayer = showWildfiresLayer,
            showCyclonesLayer = showCyclonesLayer,
            weatherStackExpanded = weatherStackExpanded,
            isLoadingWeather = isLoadingWeather,
            onToggleWeatherStack = onToggleWeatherStack,
            inlineStatus = inlineStatus,
            showFullscreenSearchButton = applyStatusBarPadding,
            isFullscreenSearchOpen = isFullscreenSearchOpen,
            onToggleFullscreenSearch = {
                if (isFullscreenSearchOpen) {
                    dismissSearchUi()
                } else {
                    isFullscreenSearchOpen = true
                }
            }
        )

        if (!hasAnyCombinedMenu && mapQuery.isEmpty() && !isSelectingOfflineArea) {
            WeatherSideLayerStack(
                expanded = weatherStackExpanded,
                overlayMode = weatherOverlayMode,
                isLoading = isLoadingWeather,
                cacheStatus = weatherCacheStatus,
                onSelectOverlay = onSelectWeatherOverlay,
                onRefreshNow = onRefreshWeatherNow,
                onOpenDetailsSheet = {
                    onSetWeatherStackExpanded(false)
                    onOpenWeatherSheet()
                },
                modifier = Modifier.align(Alignment.Start),
                subModes = weatherSubModes,
                onSelectWindSubMode = onSelectWindSubMode,
                onSelectTempSubMode = onSelectTempSubMode,
                onSelectHumiditySubMode = onSelectHumiditySubMode
            )
        }

        if (isPickingStartOnMap) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pick_start_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Tap anywhere on the map to set starting point",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onCancelPickStart) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel picking start",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        if (isPreviewingRoute && navigationTarget != null && previewManeuver != null && previewTotalSteps > 0) {
            RoutePreviewTopCard(
                maneuver = previewManeuver,
                stepIndex = previewStepIndex,
                totalSteps = previewTotalSteps,
                targetName = navigationTarget.name,
                onClosePreview = onExitRoutePreview
            )
        }
        @Suppress("UNUSED_EXPRESSION") routeOriginLat
        @Suppress("UNUSED_EXPRESSION") routeOriginLon
        @Suppress("UNUSED_EXPRESSION") routeProfile
        @Suppress("UNUSED_EXPRESSION") routeState
        @Suppress("UNUSED_EXPRESSION") recordNavOnStart
        @Suppress("UNUSED_EXPRESSION") customOrigin
        @Suppress("UNUSED_EXPRESSION") originLat
        @Suppress("UNUSED_EXPRESSION") originLon
        @Suppress("UNUSED_EXPRESSION") onToggleRecordNavOnStart
        @Suppress("UNUSED_EXPRESSION") onSelectRouteProfile
        @Suppress("UNUSED_EXPRESSION") onOpenStartOriginDialog
        @Suppress("UNUSED_EXPRESSION") onSetCustomOrigin
        @Suppress("UNUSED_EXPRESSION") onStartNavigation
        @Suppress("UNUSED_EXPRESSION") onBeginActiveNavigation
        @Suppress("UNUSED_EXPRESSION") onStopNavigationFlow
    }
}
