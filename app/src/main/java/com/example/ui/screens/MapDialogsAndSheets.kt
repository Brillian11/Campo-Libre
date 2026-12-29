package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CustomRouteOrigin
import com.example.core.CustomTileLayer
import com.example.core.ExtendedWeatherReport
import com.example.core.GeoMath
import com.example.core.GpsFix
import com.example.core.HazardCategory
import com.example.core.HazardEvent
import com.example.core.LocationInfoData
import com.example.core.MapPoiCategory
import com.example.core.MapStyleMode
import com.example.core.NavigationTarget
import com.example.core.PinMarkerHelper
import com.example.core.TempSearchPin
import com.example.core.TrackPoint
import com.example.core.TrackRecordingState
import com.example.core.WeatherCachePayload
import com.example.core.WeatherCacheStatus
import com.example.core.WeatherOverlayMode
import com.example.data.db.FieldPinEntity
import com.example.data.db.FieldTrackEntity
import com.example.ui.components.ActiveFiresWindow
import com.example.ui.components.AddPinDialog
import com.example.ui.components.CustomStartOriginDialog
import com.example.ui.components.CustomTileLayerDialog
import com.example.ui.components.EditPinStyleDialog
import com.example.ui.components.HazardEventDialog
import com.example.ui.components.LocationInfoSheet
import com.example.ui.components.MapItemsSheet
import com.example.ui.components.MapLayersSheet
import com.example.ui.components.OfflineMapEstimator
import com.example.ui.components.OfflineMapKindThumbnail
import com.example.ui.components.OfflineMapLayer
import com.example.ui.components.PinPhotoFullscreenDialog
import com.example.ui.components.SaveTrackDialog
import com.example.ui.components.TropicalSystemsWindow
import com.example.ui.components.WeatherDashboardSheet
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.offline.OfflineRegion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapDialogsAndSheets(
    context: Context,
    mapRef: MapLibreMap?,
    isInPipMode: Boolean,
    pins: List<FieldPinEntity>,
    tracks: List<FieldTrackEntity>,
    selectedPin: FieldPinEntity?,
    selectedTrackId: Long?,
    gpsFix: GpsFix?,
    trackRecording: TrackRecordingState,
    navRecordedTrackName: String?,
    exitAfterSaveDialog: Boolean,
    showSaveTrackDialog: Boolean,
    showItemsSheet: Boolean,
    editingStylePin: FieldPinEntity?,
    previewPhotoPath: String?,
    showOfflineSheet: Boolean,
    savedRegions: List<SavedOfflineRegionUi>,
    downloadProgress: Float,
    showLayersSheet: Boolean,
    styleMode: MapStyleMode,
    liveSatDaysAgo: Int,
    showPinsLayer: Boolean,
    showSavedTracksLayer: Boolean,
    isTilted3D: Boolean,
    showOfflineBorders: Boolean,
    showTrafficLayer: Boolean = false,
    onToggleTrafficLayer: () -> Unit = {},
    enabledPoiCategories: Set<MapPoiCategory> = emptySet(),
    onTogglePoiCategory: (MapPoiCategory) -> Unit = {},
    onSetAllPoiCategories: (Set<MapPoiCategory>) -> Unit = {},
    recommendDarkMap: Boolean,
    customTileLayers: List<CustomTileLayer>,
    activeCustomLayerId: String?,
    voiceGuidanceEnabled: Boolean,
    autoRerouteEnabled: Boolean,
    pipAutoEnterEnabled: Boolean,
    wakeOnTurnEnabled: Boolean,
    showCustomLayerDialog: Boolean,
    editingCustomLayer: CustomTileLayer?,
    pendingDeleteRegion: SavedOfflineRegionUi?,
    showLocationInfoSheet: Boolean,
    locationInfoShowWeather: Boolean,
    locationInfoData: LocationInfoData?,
    isLoadingLocationInfo: Boolean,
    locationInfoTarget: Triple<Double, Double, Boolean>?,
    locationInfoSourceTitle: String,
    showStartOriginDialog: Boolean,
    customOrigin: CustomRouteOrigin?,
    tempSearchPin: TempSearchPin?,
    showWeatherSheet: Boolean,
    weatherSheetInitialExpanded: Boolean = false,
    showFiresWindow: Boolean,
    showTropicalWindow: Boolean,
    extendedWeatherReport: ExtendedWeatherReport?,
    isLoadingExtendedWeather: Boolean,
    weatherTargetLat: Double,
    weatherTargetLon: Double,
    weatherTargetIsPin: Boolean,
    weatherTargetTitle: String,
    weatherOverlayMode: WeatherOverlayMode,
    showWildfiresLayer: Boolean,
    showCyclonesLayer: Boolean,
    weatherAutoCacheEnabled: Boolean,
    isLoadingWeather: Boolean,
    weatherPayload: WeatherCachePayload?,
    weatherCacheStatus: WeatherCacheStatus,
    weatherHourOffset: Int,
    selectedHazardEvent: HazardEvent?,
    showAddDialog: Boolean,
    addPinCoord: Pair<Double, Double>?,
    addPinInitialName: String,
    cameraCenterLat: Double,
    cameraCenterLon: Double,
    cameraZoomLive: Double,
    originLat: Double,
    originLon: Double,
    onDismissSaveTrack: () -> Unit,
    onDiscardTrackRecording: () -> Unit,
    onSaveActiveTrack: (String) -> Unit,
    onExitActiveNavigationAfterSave: () -> Unit,
    onDismissItemsSheet: () -> Unit,
    onSelectPin: (Long?) -> Unit,
    onSelectTrack: (Long?) -> Unit,
    onSetFollowingCamera: (Boolean) -> Unit,
    onSetShowSavedTracksLayer: (Boolean) -> Unit,
    onFitCameraToTrack: (FieldTrackEntity) -> Unit,
    onClearFollowTrack: () -> Unit,
    onStartFollowTrack: (FieldTrackEntity, Boolean) -> Unit,
    onStartNavigation: (NavigationTarget) -> Unit,
    onDeletePin: (FieldPinEntity) -> Unit,
    onDeleteTrack: (FieldTrackEntity) -> Unit,
    onImportBackup: () -> Unit,
    onExportBackup: () -> Unit,
    onSavePin: (FieldPinEntity) -> Unit,
    onDismissEditingStylePin: () -> Unit,
    onDismissPreviewPhoto: () -> Unit,
    onDismissOfflineSheet: () -> Unit,
    onStartMarkNewOfflineArea: () -> Unit,
    onSelectStyleMode: (MapStyleMode) -> Unit,
    onSelectLiveSatDaysAgo: (Int) -> Unit,
    onDownloadSingleLayerUpdate: (SavedOfflineRegionUi, OfflineMapLayer) -> Unit,
    onRequestDeleteRegion: (SavedOfflineRegionUi?) -> Unit,
    onRefreshOfflineRegions: () -> Unit,
    onOpenOfflineSheet: () -> Unit,
    onDismissLayersSheet: () -> Unit,
    onSelectCustomTileLayer: (String?) -> Unit,
    onOpenCustomLayerDialog: (CustomTileLayer?) -> Unit,
    onDismissCustomLayerDialog: () -> Unit,
    onSaveCustomTileLayer: (CustomTileLayer, Boolean) -> Unit,
    onDeleteCustomTileLayer: (String) -> Unit,
    onTogglePinsLayer: () -> Unit,
    onToggleTilted3D: (Boolean) -> Unit,
    onSetShowOfflineBorders: (Boolean) -> Unit,
    onToggleVoiceGuidance: () -> Unit,
    onSetAutoRerouteEnabled: (Boolean) -> Unit,
    onSetPipAutoEnterEnabled: (Boolean) -> Unit,
    onSetWakeOnTurnEnabled: (Boolean) -> Unit,
    onOpenLocationInfo: (Double, Double, Boolean, String, Boolean) -> Unit,
    onDismissLocationInfoSheet: () -> Unit,
    onOpenAddDialog: (Pair<Double, Double>, String) -> Unit,
    onDismissAddDialog: () -> Unit,
    onSetCustomOrigin: (CustomRouteOrigin?) -> Unit,
    onPickStartOnMap: () -> Unit,
    onDismissStartOriginDialog: () -> Unit,
    onOpenWeatherSheet: () -> Unit,
    onDismissWeatherSheet: () -> Unit,
    onRefreshExtendedWeather: () -> Unit,
    onDismissFiresWindow: () -> Unit,
    onDismissTropicalWindow: () -> Unit,
    onSelectWeatherOverlay: (WeatherOverlayMode) -> Unit,
    onToggleWildfires: () -> Unit,
    onToggleCyclones: () -> Unit,
    onSetWeatherAutoCacheEnabled: (Boolean) -> Unit,
    onRefreshWeatherNow: () -> Unit,
    onClearWeatherCache: () -> Unit,
    onSelectHazardEvent: (HazardEvent?) -> Unit,
    onFocusHazardEvent: (HazardEvent) -> Unit,
    onNotify: (String) -> Unit
) {
    if (showSaveTrackDialog) {
        SaveTrackDialog(
            recording = trackRecording,
            suggestedName = navRecordedTrackName,
            onDiscard = {
                onDismissSaveTrack()
                onDiscardTrackRecording()
                if (exitAfterSaveDialog) onExitActiveNavigationAfterSave()
            },
            onSave = { name ->
                onDismissSaveTrack()
                onSaveActiveTrack(name)
                if (exitAfterSaveDialog) onExitActiveNavigationAfterSave()
            },
            onDismiss = onDismissSaveTrack
        )
    }

    if (showItemsSheet && !isInPipMode) {
        MapItemsSheet(
            pins = pins,
            tracks = tracks,
            selectedTrackId = selectedTrackId,
            onSelectPin = { pin ->
                onSetFollowingCamera(false)
                onSelectPin(pin.id)
                mapRef?.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(LatLng(pin.latitude, pin.longitude), 17.0)
                )
            },
            onNavigatePin = { pin ->
                onStartNavigation(
                    NavigationTarget(
                        name = pin.name,
                        latitude = pin.latitude,
                        longitude = pin.longitude,
                        subtitle = pin.category,
                        elevationM = pin.elevationM
                    )
                )
            },
            onDeletePin = onDeletePin,
            onSelectTrack = { trk ->
                onSetFollowingCamera(false)
                if (trk == null || trk.id == selectedTrackId) {
                    onSelectTrack(null)
                } else {
                    onSetShowSavedTracksLayer(true)
                    onSelectTrack(trk.id)
                    onFitCameraToTrack(trk)
                }
            },
            onNavigateTrackStart = { trk ->
                val startPt = TrackPoint.deserializeList(trk.pointsJson).firstOrNull()
                if (startPt != null) {
                    onClearFollowTrack()
                    onStartNavigation(
                        NavigationTarget(
                            name = "${trk.name} Start",
                            latitude = startPt.lat,
                            longitude = startPt.lon,
                            elevationM = startPt.eleM.toInt()
                        )
                    )
                } else {
                    onNotify("Track has no GPS points")
                }
            },
            onFollowTrack = onStartFollowTrack,
            onShareTrack = { trk ->
                val gpx = GeoMath.exportTrackGpx(trk)
                GeoMath.shareGpxFile(context, trk.name, gpx)
                    .onFailure {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(trk.name, gpx))
                        onNotify("Share unavailable — copied GPX XML to clipboard")
                    }
            },
            onShareAllGpx = {
                val gpx = GeoMath.exportAllGpx(pins, tracks)
                GeoMath.shareBackupFile(
                    context = context,
                    fileName = "nomad_map_data.gpx",
                    content = gpx,
                    mimeType = "application/gpx+xml",
                    chooserTitle = "Share pins & tracks (.gpx)"
                ).onFailure {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Campo Libre GPX", gpx))
                    onNotify("Copied ${pins.size} pins & ${tracks.size} tracks as GPX XML")
                }
            },
            onImportBackup = onImportBackup,
            onExportBackup = onExportBackup,
            onDeleteTrack = onDeleteTrack,
            onDismiss = onDismissItemsSheet
        )
    }

    editingStylePin?.let { pinToEdit ->
        EditPinStyleDialog(
            pin = pinToEdit,
            onSave = { updated ->
                onSavePin(updated)
                onDismissEditingStylePin()
            },
            onDismiss = onDismissEditingStylePin
        )
    }

    previewPhotoPath?.let { path ->
        PinPhotoFullscreenDialog(
            photoPath = path,
            onDelete = {
                val ownerPin = selectedPin
                if (ownerPin != null) {
                    val remaining = PinMarkerHelper.deserializePhotos(ownerPin.photoUrisJson).filterNot { it == path }
                    PinMarkerHelper.deletePinPhoto(path)
                    onSavePin(ownerPin.copy(photoUrisJson = PinMarkerHelper.serializePhotos(remaining)))
                }
                onDismissPreviewPhoto()
            },
            onDismiss = onDismissPreviewPhoto
        )
    }

    if (showOfflineSheet && !isInPipMode) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val totalSavedBytes = remember(savedRegions) { savedRegions.sumOf { it.sizeBytes } }
        ModalBottomSheet(
            onDismissRequest = onDismissOfflineSheet,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Saved Offline Map Areas", style = MaterialTheme.typography.titleLarge)
                        if (savedRegions.isNotEmpty() && totalSavedBytes > 0L) {
                            Text(
                                text = "${savedRegions.size} saved · ${OfflineMapEstimator.formatBytes(totalSavedBytes)} total",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onStartMarkNewOfflineArea,
                        enabled = downloadProgress < 0f,
                        modifier = Modifier.testTag("offline_sheet_new_area_button")
                    ) {
                        Text("Mark New")
                    }
                }
                if (savedRegions.isEmpty()) {
                    Text(
                        text = "No regions downloaded yet. Tap \"Mark New\" to select an area and pick any map types to store separately offline (up to GBs).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(savedRegions, key = { it.id }) { item ->
                            val layer = OfflineMapLayer.fromStyleUrl(item.styleUrl)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(
                                    1.dp,
                                    if (item.isComplete) MaterialTheme.colorScheme.outlineVariant
                                    else NomadTheme.colors.warn.copy(alpha = 0.7f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        OfflineMapKindThumbnail(
                                            layer = layer,
                                            modifier = Modifier.size(52.dp)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val zoomText = item.definition?.let { def ->
                                                "Z${def.minZoom.toInt()}–${def.maxZoom.toInt()}"
                                            } ?: "Offline"
                                            Text(
                                                text = "$zoomText · ${OfflineMapEstimator.formatBytes(item.sizeBytes)} · ${item.versionDate}",
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (item.isComplete) NomadTheme.colors.ok else NomadTheme.colors.warn,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = if (item.isComplete) item.layerLabel else "${item.layerLabel} · Incomplete",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                onSetFollowingCamera(false)
                                                onSelectStyleMode(layer.targetStyleMode)
                                                item.definition?.bounds?.let { b ->
                                                    mapRef?.animateCamera(CameraUpdateFactory.newLatLngBounds(b, 48))
                                                }
                                                onDismissOfflineSheet()
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("View")
                                        }
                                        OutlinedButton(
                                            onClick = { onDownloadSingleLayerUpdate(item, layer) },
                                            enabled = downloadProgress < 0f && item.definition?.bounds != null,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("update_offline_region_${item.id}")
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (item.isComplete) "Update" else "Resume")
                                        }
                                        IconButton(
                                            onClick = { onRequestDeleteRegion(item) },
                                            modifier = Modifier.testTag("delete_offline_region_${item.id}")
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Delete offline region",
                                                tint = MaterialTheme.colorScheme.error
                                            )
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

    if (showLayersSheet && !isInPipMode) {
        MapLayersSheet(
            currentStyle = styleMode,
            liveSatDaysAgo = liveSatDaysAgo,
            onSelectLiveSatDaysAgo = onSelectLiveSatDaysAgo,
            showPinsLayer = showPinsLayer,
            showSavedTracksLayer = showSavedTracksLayer,
            isTilted3D = isTilted3D,
            showOfflineBorders = showOfflineBorders,
            showTrafficLayer = showTrafficLayer,
            onToggleTrafficLayer = onToggleTrafficLayer,
            enabledPoiCategories = enabledPoiCategories,
            onTogglePoiCategory = onTogglePoiCategory,
            onSetAllPoiCategories = onSetAllPoiCategories,
            savedRegionsCount = savedRegions.size,
            recommendDarkMap = recommendDarkMap,
            customLayers = customTileLayers,
            activeCustomLayerId = activeCustomLayerId,
            voiceEnabled = voiceGuidanceEnabled,
            autoRerouteEnabled = autoRerouteEnabled,
            pipAutoEnterEnabled = pipAutoEnterEnabled,
            wakeOnTurnEnabled = wakeOnTurnEnabled,
            onSelectStyle = { mode ->
                onSelectStyleMode(mode)
                if (mode == MapStyleMode.TERRAIN_3D) {
                    onToggleTilted3D(true)
                    mapRef?.let { map ->
                        val current = map.cameraPosition
                        map.animateCamera(
                            CameraUpdateFactory.newCameraPosition(
                                CameraPosition.Builder()
                                    .target(current.target ?: LatLng(originLat, originLon))
                                    .zoom(current.zoom.coerceAtLeast(10.5))
                                    .tilt(55.0)
                                    .bearing(current.bearing)
                                    .build()
                            ),
                            650
                        )
                    }
                } else if (mode == MapStyleMode.LIVE_SAT) {
                    mapRef?.let { map ->
                        if (map.cameraPosition.zoom > 9.0) {
                            map.animateCamera(CameraUpdateFactory.zoomTo(6.0), 650)
                        }
                    }
                }
                val suffix = when (mode) {
                    MapStyleMode.TOPO -> " (SRTM contours)"
                    MapStyleMode.SATELLITE -> " (Esri imagery)"
                    MapStyleMode.HYBRID -> " (Satellite + streets & labels)"
                    MapStyleMode.LIVE_SAT -> " (${com.example.core.MapStyleFactory.liveSatDateIso(liveSatDaysAgo)})"
                    MapStyleMode.TERRAIN_3D -> " (DEM relief + 3D tilt)"
                    MapStyleMode.CYCLING -> " (CyclOSM trails)"
                    MapStyleMode.NAUTICAL -> " (Ocean & seamarks)"
                    MapStyleMode.NIGHT_LIGHTS -> " (NASA Black Marble)"
                    else -> ""
                }
                onNotify("Map layer: ${mode.label}$suffix")
            },
            onSelectCustomLayer = { layer ->
                onSelectCustomTileLayer(layer.id)
                onSelectStyleMode(MapStyleMode.CUSTOM)
                onNotify("Custom layer: ${layer.name}")
            },
            onAddCustomLayer = { onOpenCustomLayerDialog(null) },
            onEditCustomLayer = { layer -> onOpenCustomLayerDialog(layer) },
            onDeleteCustomLayer = { layer ->
                onDeleteCustomTileLayer(layer.id)
                if (styleMode == MapStyleMode.CUSTOM && activeCustomLayerId == layer.id) {
                    onSelectStyleMode(MapStyleMode.STREET)
                }
            },
            onTogglePinsLayer = onTogglePinsLayer,
            onToggleSavedTracksLayer = { onSetShowSavedTracksLayer(!showSavedTracksLayer) },
            onToggleTilted3D = {
                val nextTilt = !isTilted3D
                onToggleTilted3D(nextTilt)
                mapRef?.let { map ->
                    val current = map.cameraPosition
                    map.animateCamera(
                        CameraUpdateFactory.newCameraPosition(
                            CameraPosition.Builder()
                                .target(current.target ?: LatLng(originLat, originLon))
                                .zoom(current.zoom)
                                .bearing(current.bearing)
                                .tilt(if (nextTilt) 45.0 else 0.0)
                                .build()
                        ),
                        500
                    )
                }
            },
            onToggleOfflineBorders = { onSetShowOfflineBorders(!showOfflineBorders) },
            onToggleVoice = onToggleVoiceGuidance,
            onToggleAutoReroute = { onSetAutoRerouteEnabled(!autoRerouteEnabled) },
            onTogglePipAutoEnter = { onSetPipAutoEnterEnabled(!pipAutoEnterEnabled) },
            onToggleWakeOnTurn = { onSetWakeOnTurnEnabled(!wakeOnTurnEnabled) },
            onOpenOfflineSelector = onStartMarkNewOfflineArea,
            onOpenSavedOfflineAreas = {
                onRefreshOfflineRegions()
                onOpenOfflineSheet()
            },
            weatherSummaryLabel = buildString {
                val parts = mutableListOf<String>()
                if (weatherOverlayMode != WeatherOverlayMode.NONE) parts.add("Active: ${weatherOverlayMode.shortLabel}")
                if (showCyclonesLayer) parts.add("Cyclones")
                if (showWildfiresLayer) parts.add("Wildfires")
                if (parts.isEmpty()) append("Radar, Forecast, AQI, Wildfires & Cyclones")
                else append(parts.joinToString(" · "))
                if (weatherCacheStatus.exists) append(" · Cached ${weatherCacheStatus.ageLabel()}")
            },
            onOpenWeatherLayers = onOpenWeatherSheet,
            onDismiss = onDismissLayersSheet
        )
    }

    if (showCustomLayerDialog && !isInPipMode) {
        CustomTileLayerDialog(
            initialLayer = editingCustomLayer,
            onSave = { layer ->
                onSaveCustomTileLayer(layer, true)
                onSelectStyleMode(MapStyleMode.CUSTOM)
                onDismissCustomLayerDialog()
            },
            onDismiss = onDismissCustomLayerDialog
        )
    }

    pendingDeleteRegion?.let { item ->
        AlertDialog(
            onDismissRequest = { onRequestDeleteRegion(null) },
            title = { Text("Delete Downloaded Area?") },
            text = {
                Text(
                    "Remove \"${item.name}\" (${item.layerLabel} · ${OfflineMapEstimator.formatBytes(item.sizeBytes)}) from offline storage? You can re-download it later."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRequestDeleteRegion(null)
                        item.region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                            override fun onDelete() {
                                onRefreshOfflineRegions()
                                onNotify("Deleted offline area \"${item.name}\"")
                            }

                            override fun onError(error: String) {
                                onNotify("Delete failed: $error")
                            }
                        })
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_offline_region_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { onRequestDeleteRegion(null) }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showLocationInfoSheet && !isInPipMode) {
        val target = locationInfoTarget
        LocationInfoSheet(
            info = locationInfoData,
            isLoading = isLoadingLocationInfo,
            showWeather = locationInfoShowWeather,
            onRefresh = {
                if (target != null) {
                    onOpenLocationInfo(target.first, target.second, target.third, locationInfoSourceTitle, locationInfoShowWeather)
                }
            },
            onCopyCoords = { coords -> onNotify("Copied $coords") },
            onDropOrSavePin = {
                val info = locationInfoData
                if (info != null) {
                    onOpenAddDialog(info.latitude to info.longitude, info.placeName.orEmpty())
                }
            },
            onNavigateHere = if (target != null && !target.third) {
                {
                    val info = locationInfoData
                    onStartNavigation(
                        NavigationTarget(
                            name = info?.placeName ?: locationInfoSourceTitle,
                            latitude = target.first,
                            longitude = target.second,
                            elevationM = info?.elevationM?.toInt() ?: 0
                        )
                    )
                }
            } else null,
            onSetAsStart = if (target != null && !target.third) {
                {
                    val info = locationInfoData
                    onSetCustomOrigin(
                        CustomRouteOrigin(
                            name = info?.placeName ?: GeoMath.formatCoord(target.first, target.second),
                            latitude = target.first,
                            longitude = target.second
                        )
                    )
                    onNotify("Starting point updated")
                }
            } else null,
            onDismiss = onDismissLocationInfoSheet
        )
    }

    if (showStartOriginDialog && !isInPipMode) {
        CustomStartOriginDialog(
            currentCustomOrigin = customOrigin,
            hasLiveGps = gpsFix != null,
            pins = pins,
            droppedPin = tempSearchPin,
            onSelectLiveGps = {
                onSetCustomOrigin(null)
                onNotify("Starting point set to live GPS")
            },
            onPickOnMap = onPickStartOnMap,
            onSelectOrigin = { origin ->
                onSetCustomOrigin(origin)
                onNotify("Starting point: ${origin.name}")
            },
            onDismiss = onDismissStartOriginDialog
        )
    }

    if (showWeatherSheet && !isInPipMode) {
        WeatherDashboardSheet(
            report = extendedWeatherReport,
            targetLat = weatherTargetLat,
            targetLon = weatherTargetLon,
            isFromPin = weatherTargetIsPin,
            sourceTitle = weatherTargetTitle,
            isLoading = isLoadingExtendedWeather,
            hourOffset = weatherHourOffset,
            initialExpanded = weatherSheetInitialExpanded,
            onRefresh = onRefreshExtendedWeather,
            onCopyCoords = { coords -> onNotify("Copied $coords") },
            onDismiss = onDismissWeatherSheet
        )
    }

    if (showFiresWindow && !isInPipMode) {
        ActiveFiresWindow(
            hazards = weatherPayload?.hazards.orEmpty(),
            userLat = gpsFix?.latitude ?: cameraCenterLat,
            userLon = gpsFix?.longitude ?: cameraCenterLon,
            isLoading = isLoadingWeather,
            onRefresh = onRefreshWeatherNow,
            onFocusHazard = onFocusHazardEvent,
            onDismiss = onDismissFiresWindow
        )
    }

    if (showTropicalWindow && !isInPipMode) {
        TropicalSystemsWindow(
            hazards = weatherPayload?.hazards.orEmpty(),
            userLat = gpsFix?.latitude ?: cameraCenterLat,
            userLon = gpsFix?.longitude ?: cameraCenterLon,
            isLoading = isLoadingWeather,
            onRefresh = onRefreshWeatherNow,
            onFocusHazard = onFocusHazardEvent,
            onDismiss = onDismissTropicalWindow
        )
    }
    @Suppress("UNUSED_EXPRESSION") weatherAutoCacheEnabled
    @Suppress("UNUSED_EXPRESSION") onSelectWeatherOverlay
    @Suppress("UNUSED_EXPRESSION") onToggleWildfires
    @Suppress("UNUSED_EXPRESSION") onToggleCyclones
    @Suppress("UNUSED_EXPRESSION") onSetWeatherAutoCacheEnabled
    @Suppress("UNUSED_EXPRESSION") onClearWeatherCache

    selectedHazardEvent?.let { ev ->
        if (!isInPipMode) {
            HazardEventDialog(
                event = ev,
                userLat = gpsFix?.latitude ?: cameraCenterLat,
                userLon = gpsFix?.longitude ?: cameraCenterLon,
                onZoomToTrack = if (ev.category == HazardCategory.CYCLONE && ev.trackPoints.size >= 2) {
                    {
                        runCatching {
                            val b = LatLngBounds.Builder().apply {
                                ev.trackPoints.forEach { include(LatLng(it.latitude, it.longitude)) }
                            }.build()
                            mapRef?.animateCamera(CameraUpdateFactory.newLatLngBounds(b, 100), 650)
                        }
                    }
                } else null,
                onOpenLocationInfo = {
                    onOpenLocationInfo(ev.latitude, ev.longitude, false, ev.title, true)
                },
                onDismiss = { onSelectHazardEvent(null) }
            )
        }
    }

    if (showAddDialog && !isInPipMode) {
        val (dLat, dLon) = addPinCoord ?: (cameraCenterLat to cameraCenterLon)
        AddPinDialog(
            defaultLat = dLat,
            defaultLon = dLon,
            gpsFix = gpsFix,
            initialName = addPinInitialName,
            onDismiss = onDismissAddDialog,
            onSave = { pin ->
                onSavePin(pin)
                onDismissAddDialog()
            }
        )
    }
    @Suppress("UNUSED_EXPRESSION") cameraZoomLive
}
