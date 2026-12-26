package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface as DisplaySurface
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.example.core.CustomRouteOrigin
import com.example.core.GeoMath
import com.example.core.GpsFix
import com.example.core.HazardCategory
import com.example.core.MeasurementUnit
import com.example.core.NavigationTarget
import com.example.core.RouteProfile
import com.example.core.RouteState
import com.example.core.RulerMetrics
import com.example.core.MapScaleBarSpec
import com.example.core.TempSearchPin
import com.example.core.TrackRecordingState
import com.example.core.WeatherCachePayload
import com.example.core.WeatherCacheStatus
import com.example.core.WeatherOverlayMode
import com.example.core.WeatherRasterEngine
import com.example.core.WeatherSubModeSelection
import com.example.core.WeatherUnit
import com.example.data.db.FieldPinEntity
import com.example.ui.components.FieldToolId
import com.example.ui.components.MapOverlaysWindow
import com.example.ui.components.MapScaleBarPill
import com.example.ui.components.MapToolsAndOverlaysSidebar
import com.example.ui.components.NavigationBanner
import com.example.ui.components.RoutePreviewBottomBar
import com.example.ui.components.RulerBottomControls
import com.example.ui.components.SelectedPinCard
import com.example.ui.components.TempSearchPinCard
import com.example.ui.components.WeatherLegendPill
import com.example.ui.components.WeatherPinnedInfoPill
import com.example.ui.components.WeatherSpotCalloutBubble
import com.example.ui.components.WeatherTimelineBar
import com.example.ui.theme.NomadTheme
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import kotlin.math.abs

@Composable
internal fun MapCompassSensorEffect(
    lifecycleOwner: LifecycleOwner,
    context: Context,
    onHeadingUpdate: (Float) -> Unit
) {
    DisposableEffect(lifecycleOwner, context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            return@DisposableEffect onDispose {}
        }
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = if (rotationSensor == null) sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null
        val magSensor = if (rotationSensor == null) sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) else null

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        val accelValues = FloatArray(3)
        val magValues = FloatArray(3)
        var hasAccel = false
        var hasMag = false
        var smoothedHeading: Float? = null
        var lastEmittedHeading: Float? = null

        fun currentDisplayRotation(): Int = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display?.rotation ?: DisplaySurface.ROTATION_0
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
                    ?.defaultDisplay?.rotation ?: DisplaySurface.ROTATION_0
            }
        }.getOrDefault(DisplaySurface.ROTATION_0)

        fun pushRotationMatrix() {
            val (axisX, axisY) = when (currentDisplayRotation()) {
                DisplaySurface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                DisplaySurface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                DisplaySurface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            if (!SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)) return
            SensorManager.getOrientation(remappedMatrix, orientationAngles)
            val rawDeg = ((Math.toDegrees(orientationAngles[0].toDouble()).toFloat()) + 360f) % 360f

            val prev = smoothedHeading
            val next = if (prev == null) {
                rawDeg
            } else {
                val delta = ((rawDeg - prev + 540f) % 360f) - 180f
                ((prev + delta * 0.18f) + 360f) % 360f
            }
            smoothedHeading = next

            val emitted = lastEmittedHeading
            val diff = if (emitted == null) 999f else {
                abs(((next - emitted + 540f) % 360f) - 180f)
            }
            if (diff >= 2.0f) {
                lastEmittedHeading = next
                onHeadingUpdate(next)
            }
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        pushRotationMatrix()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accelValues, 0, 3)
                        hasAccel = true
                        if (hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, accelValues, magValues)) {
                            pushRotationMatrix()
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, magValues, 0, 3)
                        hasMag = true
                        if (hasAccel && SensorManager.getRotationMatrix(rotationMatrix, null, accelValues, magValues)) {
                            pushRotationMatrix()
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun registerSensors() {
            if (rotationSensor != null) {
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            } else {
                if (accelSensor != null) sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                if (magSensor != null) sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerSensors()
                Lifecycle.Event.ON_PAUSE -> sensorManager.unregisterListener(listener)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registerSensors()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorManager.unregisterListener(listener)
        }
    }
}

@Composable
internal fun BoxScope.MapBottomChromeOverlay(
    mapRef: MapLibreMap?,
    mapContainerSize: IntSize,
    density: Float,
    isInPipMode: Boolean,
    toolMenuExpanded: Boolean,
    overlaysWindowExpanded: Boolean,
    windAnimationEnabled: Boolean,
    showCloudsOverlay: Boolean,
    showWildfiresLayer: Boolean,
    showCyclonesLayer: Boolean,
    showLabelsOverlay: Boolean,
    showValuesOverlay: Boolean,
    showNightBoundaryOverlay: Boolean,
    showCoordinateGridOverlay: Boolean,
    showCrosshairOverlay: Boolean,
    nightVisionEnabled: Boolean,
    expeditionPowerModeEnabled: Boolean,
    rulerModeEnabled: Boolean,
    rulerPointCount: Int,
    rulerMetrics: RulerMetrics,
    trackRecording: TrackRecordingState,
    hasOfflineRegions: Boolean,
    weatherOverlayMode: WeatherOverlayMode,
    weatherPayload: WeatherCachePayload?,
    weatherHourOffset: Int,
    weatherUnit: WeatherUnit,
    isPlayingWeatherLoop: Boolean,
    isLoadingWeather: Boolean,
    weatherCacheStatus: WeatherCacheStatus,
    pinnedWeatherSpot: Pair<Double, Double>?,
    scaleBarSpec: MapScaleBarSpec?,
    selectedPin: FieldPinEntity?,
    tempSearchPin: TempSearchPin?,
    gpsFix: GpsFix?,
    cameraCenterLat: Double,
    cameraCenterLon: Double,
    cameraZoomLive: Double,
    originLat: Double,
    originLon: Double,
    measurementUnit: MeasurementUnit,
    onSetToolMenuExpanded: (Boolean) -> Unit,
    onSetOverlaysWindowExpanded: (Boolean) -> Unit,
    onToggleWindAnimation: () -> Unit,
    onToggleClouds: () -> Unit,
    onToggleWildfires: () -> Unit,
    onOpenFiresWindow: () -> Unit,
    onToggleCyclones: () -> Unit,
    onOpenTropicalWindow: () -> Unit,
    onToggleLabels: () -> Unit,
    onToggleValues: () -> Unit,
    onToggleNightBoundary: () -> Unit,
    onToggleCoordinateGrid: () -> Unit,
    onToggleCrosshair: () -> Unit,
    onOpenFieldToolkit: (FieldToolId?) -> Unit,
    onToggleNightVision: (Boolean) -> Unit,
    onToggleExpeditionPowerMode: (Boolean) -> Unit,
    onOpenLocationInfo: (Double, Double, Boolean, String, Boolean) -> Unit,
    onToggleRuler: () -> Unit,
    onOpenOfflineRegions: () -> Unit,
    onOpenTracksPins: () -> Unit,
    onToggleRecordTrack: () -> Unit,
    onDropPin: (Double, Double, Boolean) -> Unit,
    onRecenterGpsClick: () -> Unit,
    onDismissPinnedWeatherSpot: () -> Unit,
    onRulerUndo: () -> Unit,
    onRulerClear: () -> Unit,
    onRulerDone: () -> Unit,
    onSaveTempPinAsWaypoint: (TempSearchPin) -> Unit,
    onStartNavigation: (NavigationTarget) -> Unit,
    onClearTempSearchPin: () -> Unit,
    onMeasureFromTempPin: (TempSearchPin) -> Unit,
    onSetCustomOriginFromTempPin: (CustomRouteOrigin) -> Unit,
    onSelectPin: (Long?) -> Unit,
    onDeletePin: (FieldPinEntity) -> Unit,
    onAddPhotosToPin: (FieldPinEntity) -> Unit,
    onOpenPhotoPreview: (String) -> Unit,
    onCustomizePinMarker: (FieldPinEntity) -> Unit,
    onWeatherHourChange: (Int) -> Unit,
    onTogglePlayWeatherLoop: () -> Unit,
    onOpenWeatherSheet: () -> Unit,
    onOpenAllLegends: () -> Unit,
    onCloseWeatherOverlay: () -> Unit,
    navigationTarget: NavigationTarget? = null,
    routeOriginLat: Double = originLat,
    routeOriginLon: Double = originLon,
    routeProfile: RouteProfile = RouteProfile.DRIVE,
    routeState: RouteState = RouteState.Idle,
    recordNavOnStart: Boolean = false,
    customOrigin: CustomRouteOrigin? = null,
    onToggleRecordNavOnStart: () -> Unit = {},
    onSelectRouteProfile: (RouteProfile) -> Unit = {},
    onSelectRouteIndex: (Int) -> Unit = {},
    onOpenStartOriginDialog: () -> Unit = {},
    onSetCustomOrigin: (CustomRouteOrigin?) -> Unit = {},
    onBeginActiveNavigation: () -> Unit = {},
    onStopNavigationFlow: () -> Unit = {},
    isPreviewingRoute: Boolean = false,
    previewStepIndex: Int = 0,
    previewTotalSteps: Int = 0,
    onStartRoutePreview: () -> Unit = {},
    onPrevPreviewStep: () -> Unit = {},
    onNextPreviewStep: () -> Unit = {},
    onExitRoutePreview: () -> Unit = {},
    weatherSubModes: WeatherSubModeSelection = WeatherSubModeSelection(),
    cameraTick: Int = 0,
    cameraMoveNonce: Int = 0
) {
    val maxSidebarHeight = remember(mapContainerSize.height, density) {
        if (mapContainerSize.height > 0) {
            with(Density(density)) {
                (mapContainerSize.height * 0.60f).toDp().coerceIn(240.dp, 460.dp)
            }
        } else 380.dp
    }
    val firesCount = remember(weatherPayload?.hazards) {
        weatherPayload?.hazards?.count { it.category == HazardCategory.WILDFIRE } ?: 0
    }
    val cyclonesCount = remember(weatherPayload?.hazards) {
        weatherPayload?.hazards?.count { it.category == HazardCategory.CYCLONE } ?: 0
    }

    val frames = weatherPayload?.rainViewerFrames.orEmpty()
    val isRadarWithFrames = weatherOverlayMode == WeatherOverlayMode.RADAR && frames.isNotEmpty()
    val aqiMaxStep = (weatherPayload?.aqiPoints?.maxOfOrNull { it.hourlyUsAqi.size } ?: 0).minus(1).coerceAtLeast(0)
    val hasTimelineForecast = when (weatherOverlayMode) {
        WeatherOverlayMode.NONE -> false
        WeatherOverlayMode.AQI -> aqiMaxStep > 0
        WeatherOverlayMode.RADAR -> isRadarWithFrames ||
            (weatherPayload?.gridPoints?.isNotEmpty() == true) ||
            (weatherPayload?.globalGridPoints?.isNotEmpty() == true)
        else -> (weatherPayload?.gridPoints?.isNotEmpty() == true) ||
            (weatherPayload?.globalGridPoints?.isNotEmpty() == true)
    }

    Column(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(
                end = 14.dp,
                bottom = when {
                    isPreviewingRoute && navigationTarget != null -> 88.dp
                    navigationTarget != null -> 268.dp
                    selectedPin != null -> 256.dp
                    tempSearchPin != null -> 196.dp
                    hasTimelineForecast -> 134.dp
                    rulerModeEnabled -> 90.dp
                    else -> 16.dp
                }
            ),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val activeOverlaysCount = listOf(
            showCloudsOverlay,
            windAnimationEnabled,
            showWildfiresLayer,
            showCyclonesLayer,
            showLabelsOverlay,
            showValuesOverlay,
            showNightBoundaryOverlay,
            showCoordinateGridOverlay,
            showCrosshairOverlay
        ).count { it }

        MapOverlaysWindow(
            expanded = overlaysWindowExpanded,
            maxHeight = maxSidebarHeight,
            windAnimationEnabled = windAnimationEnabled,
            showClouds = showCloudsOverlay,
            showWildfires = showWildfiresLayer,
            showCyclones = showCyclonesLayer,
            showLabels = showLabelsOverlay,
            showValues = showValuesOverlay,
            showNightBoundary = showNightBoundaryOverlay,
            showCoordinateGrid = showCoordinateGridOverlay,
            showCrosshair = showCrosshairOverlay,
            wildfiresCount = firesCount,
            cyclonesCount = cyclonesCount,
            onToggleWindAnimation = onToggleWindAnimation,
            onToggleClouds = onToggleClouds,
            onToggleWildfires = onToggleWildfires,
            onOpenFiresWindow = {
                onSetOverlaysWindowExpanded(false)
                onSetToolMenuExpanded(false)
                onOpenFiresWindow()
            },
            onToggleCyclones = onToggleCyclones,
            onOpenTropicalWindow = {
                onSetOverlaysWindowExpanded(false)
                onSetToolMenuExpanded(false)
                onOpenTropicalWindow()
            },
            onToggleLabels = onToggleLabels,
            onToggleValues = onToggleValues,
            onToggleNightBoundary = onToggleNightBoundary,
            onToggleCoordinateGrid = onToggleCoordinateGrid,
            onToggleCrosshair = onToggleCrosshair,
            onBackToSidebar = {
                onSetOverlaysWindowExpanded(false)
                onSetToolMenuExpanded(true)
            },
            onCloseAll = {
                onSetOverlaysWindowExpanded(false)
                onSetToolMenuExpanded(false)
            }
        )

        val anyMenuOpen = toolMenuExpanded || overlaysWindowExpanded
        val hasActiveOverlayOrTool = trackRecording.isRecording ||
            rulerModeEnabled ||
            nightVisionEnabled ||
            expeditionPowerModeEnabled ||
            showCloudsOverlay ||
            windAnimationEnabled ||
            showWildfiresLayer ||
            showCyclonesLayer ||
            showNightBoundaryOverlay ||
            showCoordinateGridOverlay ||
            showCrosshairOverlay

        // Center-aligned vertical dock so the combined sidebar rail, toggle arrow,
        // hidden-tools chevron, and 56.dp GPS button share the exact same center line.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MapToolsAndOverlaysSidebar(
                expanded = toolMenuExpanded && !overlaysWindowExpanded,
                anyMenuOpen = anyMenuOpen,
                hasActiveIndicator = hasActiveOverlayOrTool,
                isRecordingTrack = trackRecording.isRecording,
                maxHeight = maxSidebarHeight,
                activeOverlaysCount = activeOverlaysCount,
                onToggleMenu = {
                    if (anyMenuOpen) {
                        onSetOverlaysWindowExpanded(false)
                        onSetToolMenuExpanded(false)
                    } else {
                        onSetToolMenuExpanded(true)
                    }
                },
                onOpenMapOverlaysWindow = {
                    onSetOverlaysWindowExpanded(true)
                },
                nightVisionEnabled = nightVisionEnabled,
                expeditionPowerModeEnabled = expeditionPowerModeEnabled,
                rulerModeEnabled = rulerModeEnabled,
                hasOfflineRegions = hasOfflineRegions,
                onOpenEmergencyHub = {
                    onOpenFieldToolkit(FieldToolId.EMERGENCY_ICE)
                    onSetToolMenuExpanded(false)
                    onSetOverlaysWindowExpanded(false)
                },
                onOpenSitrep = {
                    onOpenFieldToolkit(FieldToolId.SITREP)
                    onSetToolMenuExpanded(false)
                    onSetOverlaysWindowExpanded(false)
                },
                onToggleNightVision = { onToggleNightVision(!nightVisionEnabled) },
                onToggleExpeditionPower = { onToggleExpeditionPowerMode(!expeditionPowerModeEnabled) },
                onOpenLocationInfo = {
                    val targetLat = gpsFix?.latitude ?: cameraCenterLat
                    val targetLon = gpsFix?.longitude ?: cameraCenterLon
                    onOpenLocationInfo(
                        targetLat,
                        targetLon,
                        gpsFix != null,
                        if (gpsFix != null) "Current Location" else "Map Center",
                        false
                    )
                    onSetToolMenuExpanded(false)
                    onSetOverlaysWindowExpanded(false)
                },
                onToggleRuler = {
                    onToggleRuler()
                    onSetToolMenuExpanded(false)
                    onSetOverlaysWindowExpanded(false)
                },
                onOpenOfflineRegions = {
                    onOpenOfflineRegions()
                    onSetToolMenuExpanded(false)
                    onSetOverlaysWindowExpanded(false)
                },
                onOpenTracksPins = {
                    onOpenTracksPins()
                    onSetToolMenuExpanded(false)
                    onSetOverlaysWindowExpanded(false)
                },
                onToggleRecordTrack = {
                    onToggleRecordTrack()
                    onSetToolMenuExpanded(false)
                    onSetOverlaysWindowExpanded(false)
                },
                onDropPin = {
                    onDropPin(
                        gpsFix?.latitude ?: cameraCenterLat,
                        gpsFix?.longitude ?: cameraCenterLon,
                        true
                    )
                    onSetToolMenuExpanded(false)
                    onSetOverlaysWindowExpanded(false)
                },
                onCollapse = {
                    onSetOverlaysWindowExpanded(false)
                    onSetToolMenuExpanded(false)
                }
            )

            FloatingActionButton(
                onClick = onRecenterGpsClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier.testTag("map_locate_button")
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = "Center on my GPS location")
            }
        }
    }

    val spotReadout = remember(
        isInPipMode,
        weatherOverlayMode,
        pinnedWeatherSpot,
        weatherPayload,
        weatherHourOffset,
        weatherUnit,
        weatherSubModes
    ) {
        val spot = pinnedWeatherSpot
        if (!isInPipMode && weatherOverlayMode != WeatherOverlayMode.NONE && spot != null && weatherPayload != null) {
            WeatherRasterEngine.sampleSpot(
                mode = weatherOverlayMode,
                payload = weatherPayload,
                hourOffset = weatherHourOffset,
                lat = spot.first,
                lon = spot.second,
                weatherUnit = weatherUnit,
                subModes = weatherSubModes
            )
        } else {
            null
        }
    }
    val spotScreenPoint = remember(pinnedWeatherSpot, cameraTick, cameraMoveNonce, mapRef) {
        val spot = pinnedWeatherSpot ?: return@remember null
        val map = mapRef ?: return@remember null
        runCatching { map.projection.toScreenLocation(LatLng(spot.first, spot.second)) }.getOrNull()
    }
    val showFloatingCallout = spotReadout != null &&
        spotScreenPoint != null &&
        mapContainerSize.width > 0 &&
        mapContainerSize.height > 0

    if (showFloatingCallout) {
        val spot = pinnedWeatherSpot!!
        val pt = spotScreenPoint!!
        WeatherSpotCalloutBubble(
            readout = spotReadout!!,
            anchorX = pt.x,
            anchorY = pt.y,
            containerWidthPx = mapContainerSize.width.toFloat(),
            containerHeightPx = mapContainerSize.height.toFloat(),
            onOpenDetails = {
                onOpenLocationInfo(spot.first, spot.second, false, "Spot Weather", true)
            },
            onDismiss = onDismissPinnedWeatherSpot
        )
    }

    val scaleBottomPad = when {
        isPreviewingRoute && navigationTarget != null -> 88.dp
        navigationTarget != null -> 268.dp
        selectedPin != null -> 256.dp
        tempSearchPin != null -> 196.dp
        hasTimelineForecast -> 134.dp
        rulerModeEnabled -> 82.dp
        else -> 44.dp
    }
    Column(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 12.dp, bottom = scaleBottomPad),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.Start
    ) {
        if (!showFloatingCallout && spotReadout != null && pinnedWeatherSpot != null) {
            val spot = pinnedWeatherSpot
            WeatherPinnedInfoPill(
                readout = spotReadout,
                onOpenDetails = {
                    onOpenLocationInfo(spot.first, spot.second, false, "Spot Weather", true)
                },
                onDismiss = onDismissPinnedWeatherSpot
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            scaleBarSpec?.let { spec ->
                MapScaleBarPill(spec = spec)
            }
            if (weatherOverlayMode != WeatherOverlayMode.NONE) {
                WeatherLegendPill(
                    mode = weatherOverlayMode,
                    weatherUnit = weatherUnit,
                    onClick = onOpenAllLegends,
                    subModes = weatherSubModes
                )
            }
        }
    }

    when {
        isPreviewingRoute && navigationTarget != null && previewTotalSteps > 0 -> {
            RoutePreviewBottomBar(
                stepIndex = previewStepIndex,
                totalSteps = previewTotalSteps,
                onPrevStep = onPrevPreviewStep,
                onNextStep = onNextPreviewStep,
                onStartNavigation = {
                    onExitRoutePreview()
                    onBeginActiveNavigation()
                },
                onExitPreview = onExitRoutePreview,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
        navigationTarget != null -> {
            NavigationBanner(
                target = navigationTarget,
                originLat = routeOriginLat,
                originLon = routeOriginLon,
                hasLiveGps = gpsFix != null,
                routeProfile = routeProfile,
                routeState = routeState,
                recordNavOnStart = recordNavOnStart,
                onToggleRecordNavOnStart = onToggleRecordNavOnStart,
                onSelectRouteProfile = onSelectRouteProfile,
                onSelectRouteIndex = onSelectRouteIndex,
                onPreviewRoute = onStartRoutePreview,
                customOrigin = customOrigin,
                onChangeOrigin = onOpenStartOriginDialog,
                onResetOriginToGps = { onSetCustomOrigin(null) },
                onSwapEndpoints = {
                    val prevTarget = navigationTarget
                    val oldOrigin = customOrigin
                    val newOrigin = CustomRouteOrigin(
                        name = prevTarget.name,
                        latitude = prevTarget.latitude,
                        longitude = prevTarget.longitude
                    )
                    val newTarget = if (oldOrigin != null) {
                        NavigationTarget(
                            name = oldOrigin.name,
                            latitude = oldOrigin.latitude,
                            longitude = oldOrigin.longitude
                        )
                    } else {
                        NavigationTarget(
                            name = "Previous Location",
                            latitude = originLat,
                            longitude = originLon
                        )
                    }
                    onSetCustomOrigin(newOrigin)
                    onStartNavigation(newTarget)
                },
                onStartNavigation = onBeginActiveNavigation,
                onStop = onStopNavigationFlow,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
        rulerModeEnabled -> {
            RulerBottomControls(
                canUndo = rulerPointCount > 0,
                canClear = rulerPointCount > 0,
                onUndo = onRulerUndo,
                onClear = onRulerClear,
                onDone = onRulerDone,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            )
        }
        tempSearchPin != null -> {
            val distKm = gpsFix?.let { GeoMath.haversineKm(it.latitude, it.longitude, tempSearchPin.latitude, tempSearchPin.longitude) }
            TempSearchPinCard(
                pin = tempSearchPin,
                distanceFromUserKm = distKm,
                measurementUnit = measurementUnit,
                onSaveAsPin = { onSaveTempPinAsWaypoint(tempSearchPin) },
                onNavigateHere = {
                    onStartNavigation(
                        NavigationTarget(
                            name = tempSearchPin.name,
                            latitude = tempSearchPin.latitude,
                            longitude = tempSearchPin.longitude,
                            subtitle = tempSearchPin.subtitle
                        )
                    )
                    onClearTempSearchPin()
                },
                onMeasureFromHere = { onMeasureFromTempPin(tempSearchPin) },
                onSetAsStart = {
                    onSetCustomOriginFromTempPin(
                        CustomRouteOrigin(
                            name = tempSearchPin.name,
                            latitude = tempSearchPin.latitude,
                            longitude = tempSearchPin.longitude
                        )
                    )
                    onClearTempSearchPin()
                },
                onOpenInfo = {
                    onOpenLocationInfo(tempSearchPin.latitude, tempSearchPin.longitude, false, tempSearchPin.name, true)
                },
                onClear = onClearTempSearchPin,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            )
        }
        selectedPin != null -> {
            SelectedPinCard(
                pin = selectedPin,
                originLat = originLat,
                originLon = originLon,
                onNavigate = {
                    onStartNavigation(
                        NavigationTarget(
                            name = selectedPin.name,
                            latitude = selectedPin.latitude,
                            longitude = selectedPin.longitude,
                            subtitle = selectedPin.category,
                            elevationM = selectedPin.elevationM
                        )
                    )
                    onSelectPin(null)
                },
                onDelete = { onDeletePin(selectedPin) },
                onClose = { onSelectPin(null) },
                onAddPhotos = { onAddPhotosToPin(selectedPin) },
                onOpenPhoto = onOpenPhotoPreview,
                onCustomizeMarker = { onCustomizePinMarker(selectedPin) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            )
        }
        hasTimelineForecast -> {
            val maxStep = when {
                isRadarWithFrames -> frames.lastIndex
                weatherOverlayMode == WeatherOverlayMode.AQI -> aqiMaxStep
                else -> 71
            }
            val radarTimesMs = if (isRadarWithFrames) frames.map { it.timeEpochSec * 1000L } else emptyList()
            val forecastStartIdx = if (isRadarWithFrames) {
                val idx = frames.indexOfFirst { it.isForecast }
                if (idx >= 0) idx else Int.MAX_VALUE
            } else Int.MAX_VALUE
            WeatherTimelineBar(
                mode = weatherOverlayMode,
                hourOffset = weatherHourOffset,
                maxHourOffset = maxStep,
                radarFrameTimesMs = radarTimesMs,
                radarForecastStartIdx = forecastStartIdx,
                isPlaying = isPlayingWeatherLoop,
                isLoading = isLoadingWeather,
                cacheStatus = weatherCacheStatus,
                onHourChange = onWeatherHourChange,
                onTogglePlay = onTogglePlayWeatherLoop,
                onOpenSheet = onOpenWeatherSheet,
                onClose = onCloseWeatherOverlay,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            )
        }
        else -> Unit
    }
    @Suppress("UNUSED_EXPRESSION") mapRef
    @Suppress("UNUSED_EXPRESSION") cameraZoomLive
}
