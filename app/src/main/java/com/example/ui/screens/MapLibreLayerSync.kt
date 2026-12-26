package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.core.ComputedRoute
import com.example.core.CustomRouteOrigin
import com.example.core.FollowTrackTarget
import com.example.core.GeoMath
import com.example.core.GpsFix
import com.example.core.MapOverlayGeoJson
import com.example.core.MapPoiCategory
import com.example.core.MapPoiItem
import com.example.core.MapStyleMode
import com.example.core.MapTools
import com.example.core.MeasurementUnit
import com.example.core.NavigationTarget
import com.example.core.OfflineBorderGeoJsonBuilder
import com.example.core.OfflineRegionBorderItem
import com.example.core.PinMarkerHelper
import com.example.core.RoadRouter
import com.example.core.RouteProfile
import com.example.core.RouteState
import com.example.core.TempSearchPin
import com.example.core.TrackFollowerEngine
import com.example.core.TrackPoint
import com.example.core.TrackProgressSnapshot
import com.example.core.TrackRecordingState
import com.example.core.TrafficDataEngine
import com.example.core.TrafficSnapshot
import com.example.core.WeatherCachePayload
import com.example.core.WeatherLayerClient
import com.example.core.WeatherOverlayMode
import com.example.core.WeatherRasterOverlay
import com.example.data.db.FieldPinEntity
import com.example.data.db.FieldTrackEntity
import com.example.ui.components.OfflineMapEstimator
import com.example.ui.components.OfflineMapLayer
import org.maplibre.android.geometry.LatLngQuad
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.ImageSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.android.style.sources.VectorSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.net.URI
import kotlin.math.acos

internal const val OFFLINE_BORDERS_POLY_SOURCE_ID = "nomad_offline_borders_poly_source"
internal const val OFFLINE_BORDERS_FILL_LAYER_ID = "nomad_offline_borders_fill_layer"
internal const val OFFLINE_BORDERS_LINE_LAYER_ID = "nomad_offline_borders_line_layer"
internal const val OFFLINE_BORDERS_LABEL_SOURCE_ID = "nomad_offline_borders_label_source"
internal const val OFFLINE_BORDERS_LABEL_LAYER_ID = "nomad_offline_borders_label_layer"
internal const val PLACE_BORDER_SOURCE_ID = "nomad_place_border_source"
internal const val PLACE_BORDER_FILL_LAYER_ID = "nomad_place_border_fill_layer"
internal const val PLACE_BORDER_CASING_LAYER_ID = "nomad_place_border_casing_layer"
internal const val PLACE_BORDER_LINE_LAYER_ID = "nomad_place_border_line_layer"
internal const val FOLLOW_DONE_SOURCE_ID = "nomad_follow_done_source"
internal const val FOLLOW_DONE_LAYER_ID = "nomad_follow_done_layer"
internal const val FOLLOW_REMAINING_SOURCE_ID = "nomad_follow_remaining_source"
internal const val FOLLOW_REMAINING_LAYER_ID = "nomad_follow_remaining_layer"
internal const val FOLLOW_REJOIN_SOURCE_ID = "nomad_follow_rejoin_source"
internal const val FOLLOW_REJOIN_LAYER_ID = "nomad_follow_rejoin_layer"

internal const val PINS_SOURCE_ID = "nomad_pins_source"
internal const val PINS_LAYER_ID = "nomad_pins_layer"
internal const val CUSTOM_PINS_SOURCE_ID = "nomad_custom_pins_source"
internal const val CUSTOM_PINS_LAYER_ID = "nomad_custom_pins_layer"
internal const val SAVED_TRACKS_SOURCE_ID = "nomad_saved_tracks_source"
internal const val SAVED_TRACKS_LAYER_ID = "nomad_saved_tracks_layer"
internal const val ACTIVE_TRACK_SOURCE_ID = "nomad_active_track_source"
internal const val ACTIVE_TRACK_LAYER_ID = "nomad_active_track_layer"
internal const val NAV_ALT_ROUTE_SOURCE_ID = "nomad_nav_alt_route_source"
internal const val NAV_ALT_ROUTE_CASING_LAYER_ID = "nomad_nav_alt_route_casing_layer"
internal const val NAV_ALT_ROUTE_LAYER_ID = "nomad_nav_alt_route_layer"
internal const val NAV_ROUTE_SOURCE_ID = "nomad_nav_route_source"
internal const val NAV_ROUTE_CASING_LAYER_ID = "nomad_nav_route_casing_layer"
internal const val NAV_ROUTE_LAYER_ID = "nomad_nav_route_layer"
internal const val NAV_FALLBACK_SOURCE_ID = "nomad_nav_fallback_source"
internal const val NAV_FALLBACK_CASING_LAYER_ID = "nomad_nav_fallback_casing_layer"
internal const val NAV_FALLBACK_LAYER_ID = "nomad_nav_fallback_layer"
internal const val NAV_ROUTE_ETA_SOURCE_ID = "nomad_nav_route_eta_source"
internal const val NAV_ROUTE_ETA_LAYER_ID = "nomad_nav_route_eta_layer"
internal const val NAV_DEST_SOURCE_ID = "nomad_nav_dest_source"
internal const val NAV_DEST_LAYER_ID = "nomad_nav_dest_layer"
internal const val NAV_START_SOURCE_ID = "nomad_nav_start_source"
internal const val NAV_START_LAYER_ID = "nomad_nav_start_layer"
internal const val GPS_HALO_SOURCE_ID = "nomad_gps_halo_source"
internal const val GPS_HALO_LAYER_ID = "nomad_gps_halo_layer"
internal const val GPS_BEAM_SOURCE_ID = "nomad_gps_beam_source"
internal const val GPS_BEAM_LAYER_ID = "nomad_gps_beam_layer"
internal const val GPS_BEAM_IMAGE_ID = "nomad_gps_beam_icon"
internal const val GPS_DOT_SOURCE_ID = "nomad_gps_dot_source"
internal const val GPS_DOT_LAYER_ID = "nomad_gps_dot_layer"
internal const val GPS_ARROW_SOURCE_ID = "nomad_gps_arrow_source"
internal const val GPS_ARROW_LAYER_ID = "nomad_gps_arrow_layer"
internal const val GPS_ARROW_IMAGE_ID = "nomad_gps_arrow_icon"
internal const val TEMP_PIN_SOURCE_ID = "nomad_temp_pin_source"
internal const val TEMP_PIN_LAYER_ID = "nomad_temp_pin_layer"
internal const val TEMP_PIN_IMAGE_ID = "nomad_dropped_pin_icon"
internal const val RULER_LINE_SOURCE_ID = "nomad_ruler_line_source"
internal const val RULER_LINE_LAYER_ID = "nomad_ruler_line_layer"
internal const val RULER_POINTS_SOURCE_ID = "nomad_ruler_points_source"
internal const val RULER_POINTS_LAYER_ID = "nomad_ruler_points_layer"
internal const val RULER_LABELS_SOURCE_ID = "nomad_ruler_labels_source"
internal const val RULER_LABELS_LAYER_ID = "nomad_ruler_labels_layer"
internal const val RADAR_RASTER_SOURCE_ID = "nomad_radar_raster_source"
internal const val RADAR_RASTER_LAYER_ID = "nomad_radar_raster_layer"
internal const val WEATHER_RASTER_IMAGE_SOURCE_ID = "nomad_weather_raster_image_source"
internal const val WEATHER_RASTER_IMAGE_LAYER_ID = "nomad_weather_raster_image_layer"
internal const val CLOUDS_RASTER_IMAGE_SOURCE_ID = "nomad_clouds_raster_image_source"
internal const val CLOUDS_RASTER_IMAGE_LAYER_ID = "nomad_clouds_raster_image_layer"
internal const val REF_LABELS_RASTER_SOURCE_ID = "nomad_ref_labels_raster_source"
internal const val REF_LABELS_RASTER_LAYER_ID = "nomad_ref_labels_raster_layer"
private const val ESRI_REF_LABELS_TILE_URL =
    "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}"
internal const val WEATHER_BOUNDS_SOURCE_ID = "nomad_weather_bounds_source"
internal const val WEATHER_BOUNDS_LAYER_ID = "nomad_weather_bounds_layer"
internal const val WEATHER_PRECIP_CONTOUR_SOURCE_ID = "nomad_weather_precip_contour_source"
internal const val WEATHER_PRECIP_CONTOUR_LAYER_ID = "nomad_weather_precip_contour_layer"
internal const val WEATHER_ISOBAR_SOURCE_ID = "nomad_weather_isobar_source"
internal const val WEATHER_ISOBAR_LAYER_ID = "nomad_weather_isobar_layer"
internal const val WEATHER_ISOBAR_LABEL_SOURCE_ID = "nomad_weather_isobar_label_source"
internal const val WEATHER_ISOBAR_LABEL_LAYER_ID = "nomad_weather_isobar_label_layer"
internal const val WEATHER_PRESSURE_CENTER_SOURCE_ID = "nomad_weather_pressure_center_source"
internal const val WEATHER_PRESSURE_CENTER_LAYER_ID = "nomad_weather_pressure_center_layer"
internal const val WEATHER_COASTLINE_SOURCE_ID = "nomad_weather_coastline_source"
internal const val WEATHER_COASTLINE_LINE_LAYER_ID = "nomad_weather_coastline_line_layer"
internal const val WEATHER_VECTOR_BORDERS_SOURCE_ID = "nomad_weather_vector_borders_source"
internal const val WEATHER_COUNTRY_BORDER_LAYER_ID = "nomad_weather_country_border_layer"
internal const val WEATHER_PIN_SOURCE_ID = "nomad_weather_pin_source"
internal const val WEATHER_PIN_LAYER_ID = "nomad_weather_pin_layer"
internal const val WEATHER_PIN_IMAGE_ID = "nomad_weather_pin_icon"
internal const val WEATHER_GRID_SOURCE_ID = "nomad_weather_grid_source"
internal const val WEATHER_GRID_CIRCLE_LAYER_ID = "nomad_weather_grid_circle_layer"
internal const val WEATHER_GRID_LABEL_LAYER_ID = "nomad_weather_grid_label_layer"
internal const val WEATHER_GRID_CITY_LAYER_ID = "nomad_weather_grid_city_layer"
internal const val WILDFIRE_SOURCE_ID = "nomad_wildfire_source"
internal const val WILDFIRE_LAYER_ID = "nomad_wildfire_layer"
internal const val WILDFIRE_IMAGE_ID = "nomad_wildfire_icon"
internal const val CYCLONE_TRACK_SOURCE_ID = "nomad_cyclone_track_source"
internal const val CYCLONE_TRACK_LAYER_ID = "nomad_cyclone_track_layer"
internal const val CYCLONE_EYE_SOURCE_ID = "nomad_cyclone_eye_source"
internal const val CYCLONE_EYE_LAYER_ID = "nomad_cyclone_eye_layer"
internal const val CYCLONE_EYE_IMAGE_ID = "nomad_cyclone_eye_icon"
internal const val NIGHT_BOUNDARY_SOURCE_ID = "nomad_night_boundary_source"
internal const val NIGHT_BOUNDARY_FILL_LAYER_ID = "nomad_night_boundary_fill_layer"
internal const val NIGHT_LINE_SOURCE_ID = "nomad_night_line_source"
internal const val NIGHT_LINE_LAYER_ID = "nomad_night_line_layer"
internal const val COORD_GRID_LINE_SOURCE_ID = "nomad_coord_grid_line_source"
internal const val COORD_GRID_LINE_LAYER_ID = "nomad_coord_grid_line_layer"
internal const val COORD_GRID_LABEL_SOURCE_ID = "nomad_coord_grid_label_source"
internal const val COORD_GRID_LABEL_LAYER_ID = "nomad_coord_grid_label_layer"
internal const val MAP_POIS_SOURCE_ID = "nomad_map_pois_source"
internal const val MAP_POIS_LAYER_ID = "nomad_map_pois_layer"
internal const val TRAFFIC_JAMS_SOURCE_ID = "nomad_traffic_jams_source"
internal const val TRAFFIC_JAMS_LAYER_ID = "nomad_traffic_jams_layer"
internal const val TRAFFIC_ALERTS_SOURCE_ID = "nomad_traffic_alerts_source"
internal const val TRAFFIC_ALERTS_LAYER_ID = "nomad_traffic_alerts_layer"

internal data class SavedOfflineRegionUi(
    val id: Long,
    val name: String,
    val layerLabel: String,
    val versionDate: String,
    val sizeBytes: Long,
    val styleUrl: String?,
    val region: OfflineRegion,
    val definition: OfflineTilePyramidRegionDefinition?,
    val isComplete: Boolean = true
)

internal class MapLayerSyncCache(
    var appliedRadarTileUrl: String? = null,
    var radarSourceToggle: Int = 0,
    var appliedWeatherRasterRef: WeatherRasterOverlay? = null,
    var appliedWeatherQuad: LatLngQuad? = null,
    var weatherSourceToggle: Int = 0,
    var appliedCloudsRasterRef: WeatherRasterOverlay? = null,
    var appliedCloudsQuad: LatLngQuad? = null,
    var cloudsSourceToggle: Int = 0
)

private fun quadsEqual(a: LatLngQuad?, b: LatLngQuad?): Boolean {
    if (a == null || b == null) return false
    return kotlin.math.abs(a.topLeft.latitude - b.topLeft.latitude) < 1e-4 &&
        kotlin.math.abs(a.topLeft.longitude - b.topLeft.longitude) < 1e-4 &&
        kotlin.math.abs(a.bottomRight.latitude - b.bottomRight.latitude) < 1e-4 &&
        kotlin.math.abs(a.bottomRight.longitude - b.bottomRight.longitude) < 1e-4
}

internal class MapLayerBitmaps(
    val navArrow: Bitmap,
    val compassBeam: Bitmap,
    val droppedPin: Bitmap,
    val weatherPin: Bitmap,
    val firePin: Bitmap,
    val cycloneEye: Bitmap,
    val poiIcons: MutableMap<String, Bitmap> = HashMap()
)

@Composable
internal fun rememberMapLayerBitmaps(context: Context): MapLayerBitmaps {
    val d = context.resources.displayMetrics.density
    return remember(context) {
        MapLayerBitmaps(
            navArrow = createNavigationArrowBitmap(d),
            compassBeam = createCompassBeamBitmap(d),
            droppedPin = createTeardropPinBitmap(d, fillHex = "#EA4335", borderHex = "#FFFFFF", innerDotHex = "#FFFFFF"),
            weatherPin = createTeardropPinBitmap(d, fillHex = "#FACC15", borderHex = "#0F172A", innerDotHex = "#0F172A"),
            firePin = WeatherLayerClient.createFirePinBitmap(d),
            cycloneEye = WeatherLayerClient.createCycloneEyeBitmap(d)
        )
    }
}

private fun createNavigationArrowBitmap(density: Float): Bitmap {
    val sizePx = (38f * density).toInt().coerceIn(72, 160)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val radius = sizePx * 0.34f

    fun buildArrowPath(dy: Float = 0f): Path = Path().apply {
        moveTo(cx, cy - radius * 1.05f + dy)
        lineTo(cx + radius * 0.80f, cy + radius * 0.82f + dy)
        lineTo(cx, cy + radius * 0.40f + dy)
        lineTo(cx - radius * 0.80f, cy + radius * 0.82f + dy)
        close()
    }

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(85, 0, 0, 0)
    }
    canvas.drawPath(buildArrowPath(dy = sizePx * 0.04f), shadowPaint)

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.WHITE
        strokeWidth = sizePx * 0.13f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    val arrowPath = buildArrowPath()
    canvas.drawPath(arrowPath, strokePaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#2563EB")
    }
    canvas.drawPath(arrowPath, fillPaint)

    val leftFacet = Path().apply {
        moveTo(cx, cy - radius * 1.05f)
        lineTo(cx, cy + radius * 0.40f)
        lineTo(cx - radius * 0.80f, cy + radius * 0.82f)
        close()
    }
    val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#3B82F6")
    }
    canvas.drawPath(leftFacet, highlightPaint)
    return bitmap
}

private fun createCompassBeamBitmap(density: Float): Bitmap {
    val sizePx = (96f * density).toInt().coerceIn(192, 320)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val radius = sizePx * 0.46f
    val sweepDeg = 64f
    val startDeg = -90f - sweepDeg / 2f
    val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

    val gradient = RadialGradient(
        cx,
        cy,
        radius,
        intArrayOf(
            Color.argb(150, 37, 99, 235),
            Color.argb(85, 59, 130, 246),
            Color.argb(0, 96, 165, 250)
        ),
        floatArrayOf(0f, 0.48f, 1f),
        Shader.TileMode.CLAMP
    )
    val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        shader = gradient
    }
    canvas.drawArc(oval, startDeg, sweepDeg, true, beamPaint)
    return bitmap
}

private fun createTeardropPinBitmap(
    density: Float,
    fillHex: String = "#EA4335",
    borderHex: String = "#FFFFFF",
    innerDotHex: String = "#FFFFFF"
): Bitmap {
    val w = (38 * density).toInt().coerceAtLeast(38)
    val h = (48 * density).toInt().coerceAtLeast(48)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = w / 2f
    val headR = 12.6f * density
    val headCy = 15.2f * density
    val tipY = h - 3.2f * density

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(105, 0, 0, 0)
        style = Paint.Style.FILL
    }
    canvas.drawOval(
        RectF(cx - 7.5f * density, tipY - 2.6f * density, cx + 7.5f * density, tipY + 2.2f * density),
        shadowPaint
    )

    val d = (tipY - headCy).coerceAtLeast(headR + 1f)
    val thetaDeg = Math.toDegrees(acos((headR / d).toDouble().coerceIn(-1.0, 1.0))).toFloat()
    val startAngle = 90f + thetaDeg
    val sweepAngle = 360f - 2f * thetaDeg

    val oval = RectF(cx - headR, headCy - headR, cx + headR, headCy + headR)
    val pinPath = Path().apply {
        arcTo(oval, startAngle, sweepAngle, true)
        lineTo(cx, tipY)
        close()
    }

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor(borderHex)
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor(fillHex)
        style = Paint.Style.FILL
    }
    canvas.drawPath(pinPath, strokePaint)
    canvas.drawPath(pinPath, fillPaint)

    val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor(innerDotHex)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, headCy, 4.6f * density, holePaint)
    return bitmap
}

internal fun syncAllMapLayers(
    map: MapLibreMap,
    syncCache: MapLayerSyncCache,
    bitmaps: MapLayerBitmaps,
    density: Float,
    isInPipMode: Boolean,
    showOfflineBorders: Boolean,
    isSelectingOfflineArea: Boolean,
    savedRegions: List<SavedOfflineRegionUi>,
    selectedOfflineLayers: Set<OfflineMapLayer>,
    styleMode: MapStyleMode,
    followTrack: FollowTrackTarget?,
    trackProgress: TrackProgressSnapshot?,
    activeFollowPoints: List<Pair<Double, Double>>,
    originLat: Double,
    originLon: Double,
    showSavedTracksLayer: Boolean,
    selectedTrackId: Long?,
    tracks: List<FieldTrackEntity>,
    trackRecording: TrackRecordingState,
    gpsFix: GpsFix?,
    routeProfile: RouteProfile,
    routeState: RouteState,
    navigationTarget: NavigationTarget?,
    routeOriginLat: Double,
    routeOriginLon: Double,
    customOrigin: CustomRouteOrigin?,
    showPinsLayer: Boolean,
    pins: List<FieldPinEntity>,
    isNavigatingActive: Boolean,
    deviceHeadingDeg: Float?,
    computeNavBearing: (Double, Double) -> Double,
    tempSearchPin: TempSearchPin?,
    rulerSnapshot: List<Pair<Double, Double>>,
    measurementUnit: MeasurementUnit,
    weatherPayload: WeatherCachePayload?,
    weatherOverlayMode: WeatherOverlayMode,
    weatherHourOffset: Int,
    weatherRasterOverlay: WeatherRasterOverlay?,
    cloudsRasterOverlay: WeatherRasterOverlay? = null,
    weatherGridGeoJson: FeatureCollection,
    pinnedWeatherSpot: Pair<Double, Double>?,
    showWildfiresLayer: Boolean,
    showCyclonesLayer: Boolean,
    showLabelsOverlay: Boolean,
    showValuesOverlay: Boolean,
    showNightBoundaryOverlay: Boolean,
    showCoordinateGridOverlay: Boolean,
    cameraCenterLat: Double,
    cameraCenterLon: Double,
    cameraZoomLive: Double,
    mapPoiItems: List<MapPoiItem> = emptyList(),
    trafficSnapshot: TrafficSnapshot = TrafficSnapshot(),
    placeBorderGeoJson: FeatureCollection? = null
) {
    val style = map.style ?: return

    syncOfflineAndTrackLayers(
        style = style,
        isInPipMode = isInPipMode,
        showOfflineBorders = showOfflineBorders,
        isSelectingOfflineArea = isSelectingOfflineArea,
        savedRegions = savedRegions,
        selectedOfflineLayers = selectedOfflineLayers,
        styleMode = styleMode,
        followTrack = followTrack,
        trackProgress = trackProgress,
        activeFollowPoints = activeFollowPoints,
        originLat = originLat,
        originLon = originLon,
        showSavedTracksLayer = showSavedTracksLayer,
        selectedTrackId = selectedTrackId,
        tracks = tracks,
        trackRecording = trackRecording,
        gpsFix = gpsFix
    )

    syncPlaceBorderLayer(
        style = style,
        isInPipMode = isInPipMode,
        placeBorderGeoJson = placeBorderGeoJson
    )

    syncNavAndPinLayers(
        style = style,
        density = density,
        routeProfile = routeProfile,
        routeState = routeState,
        navigationTarget = navigationTarget,
        routeOriginLat = routeOriginLat,
        routeOriginLon = routeOriginLon,
        customOrigin = customOrigin,
        showPinsLayer = showPinsLayer,
        pins = pins
    )

    syncGpsAndRulerLayers(
        style = style,
        bitmaps = bitmaps,
        gpsFix = gpsFix,
        isNavigatingActive = isNavigatingActive,
        trackRecording = trackRecording,
        deviceHeadingDeg = deviceHeadingDeg,
        computeNavBearing = computeNavBearing,
        tempSearchPin = tempSearchPin,
        rulerSnapshot = rulerSnapshot,
        measurementUnit = measurementUnit
    )

    syncWeatherAndOverlayLayers(
        style = style,
        syncCache = syncCache,
        bitmaps = bitmaps,
        styleMode = styleMode,
        isInPipMode = isInPipMode,
        weatherPayload = weatherPayload,
        weatherOverlayMode = weatherOverlayMode,
        weatherHourOffset = weatherHourOffset,
        weatherRasterOverlay = weatherRasterOverlay,
        cloudsRasterOverlay = cloudsRasterOverlay,
        weatherGridGeoJson = weatherGridGeoJson,
        pinnedWeatherSpot = pinnedWeatherSpot,
        showLabelsOverlay = showLabelsOverlay,
        showValuesOverlay = showValuesOverlay,
        showNightBoundaryOverlay = showNightBoundaryOverlay,
        showCoordinateGridOverlay = showCoordinateGridOverlay,
        cameraCenterLat = cameraCenterLat,
        cameraCenterLon = cameraCenterLon,
        cameraZoomLive = cameraZoomLive
    )

    syncHazardLayers(
        style = style,
        bitmaps = bitmaps,
        isInPipMode = isInPipMode,
        weatherPayload = weatherPayload,
        showWildfiresLayer = showWildfiresLayer,
        showCyclonesLayer = showCyclonesLayer
    )

    syncMapPoisLayer(
        style = style,
        bitmaps = bitmaps,
        density = density,
        isInPipMode = isInPipMode,
        cameraZoomLive = cameraZoomLive,
        mapPoiItems = mapPoiItems
    )

    syncTrafficLayers(
        style = style,
        isInPipMode = isInPipMode,
        trafficSnapshot = trafficSnapshot
    )
}

private fun syncOfflineAndTrackLayers(
    style: Style,
    isInPipMode: Boolean,
    showOfflineBorders: Boolean,
    isSelectingOfflineArea: Boolean,
    savedRegions: List<SavedOfflineRegionUi>,
    selectedOfflineLayers: Set<OfflineMapLayer>,
    styleMode: MapStyleMode,
    followTrack: FollowTrackTarget?,
    trackProgress: TrackProgressSnapshot?,
    activeFollowPoints: List<Pair<Double, Double>>,
    originLat: Double,
    originLon: Double,
    showSavedTracksLayer: Boolean,
    selectedTrackId: Long?,
    tracks: List<FieldTrackEntity>,
    trackRecording: TrackRecordingState,
    gpsFix: GpsFix?
) {
    val shouldShowBorders = !isInPipMode && (showOfflineBorders || isSelectingOfflineArea)
    val borderItems = if (shouldShowBorders) {
        savedRegions.mapNotNull { reg ->
            val def = reg.definition ?: return@mapNotNull null
            val b = def.bounds ?: return@mapNotNull null
            val regionLayer = OfflineMapLayer.fromStyleUrl(reg.styleUrl)
            val matchesActiveView = if (isSelectingOfflineArea) {
                regionLayer in selectedOfflineLayers || selectedOfflineLayers.isEmpty()
            } else {
                regionLayer.targetStyleMode == styleMode
            }
            if (!matchesActiveView) return@mapNotNull null
            OfflineRegionBorderItem(
                id = reg.id,
                name = reg.name,
                bounds = b,
                minZoom = def.minZoom.toInt(),
                maxZoom = def.maxZoom.toInt(),
                isComplete = reg.isComplete,
                sizeLabel = OfflineMapEstimator.formatBytes(reg.sizeBytes)
            )
        }
    } else emptyList()
    val borderPolyJson = OfflineBorderGeoJsonBuilder.buildPolygonsGeoJson(borderItems)
    val borderLabelJson = OfflineBorderGeoJsonBuilder.buildLabelsGeoJson(borderItems)
    val borderPolySrc = style.getSourceAs<GeoJsonSource>(OFFLINE_BORDERS_POLY_SOURCE_ID)
    if (borderPolySrc != null) {
        borderPolySrc.setGeoJson(borderPolyJson)
    } else {
        style.addSource(GeoJsonSource(OFFLINE_BORDERS_POLY_SOURCE_ID, borderPolyJson))
        style.addLayer(
            FillLayer(OFFLINE_BORDERS_FILL_LAYER_ID, OFFLINE_BORDERS_POLY_SOURCE_ID).withProperties(
                PropertyFactory.fillColor(
                    Expression.switchCase(
                        Expression.eq(Expression.get("complete"), Expression.literal(true)),
                        Expression.literal("#22C55E"),
                        Expression.literal("#F59E0B")
                    )
                ),
                PropertyFactory.fillOpacity(0.08f)
            )
        )
        style.addLayer(
            LineLayer(OFFLINE_BORDERS_LINE_LAYER_ID, OFFLINE_BORDERS_POLY_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(
                    Expression.switchCase(
                        Expression.eq(Expression.get("complete"), Expression.literal(true)),
                        Expression.literal("#22C55E"),
                        Expression.literal("#F59E0B")
                    )
                ),
                PropertyFactory.lineWidth(2.4f),
                PropertyFactory.lineDasharray(arrayOf(3.0f, 2.0f)),
                PropertyFactory.lineOpacity(0.92f)
            )
        )
    }
    val borderLabelSrc = style.getSourceAs<GeoJsonSource>(OFFLINE_BORDERS_LABEL_SOURCE_ID)
    if (borderLabelSrc != null) {
        borderLabelSrc.setGeoJson(borderLabelJson)
    } else {
        style.addSource(GeoJsonSource(OFFLINE_BORDERS_LABEL_SOURCE_ID, borderLabelJson))
        style.addLayer(
            SymbolLayer(OFFLINE_BORDERS_LABEL_LAYER_ID, OFFLINE_BORDERS_LABEL_SOURCE_ID).withProperties(
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(10.5f),
                PropertyFactory.textColor("#0E4D2B"),
                PropertyFactory.textHaloColor("#FFFFFF"),
                PropertyFactory.textHaloWidth(1.8f),
                PropertyFactory.textAllowOverlap(false),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP)
            )
        )
    }

    val progSnap = trackProgress
    val (donePts, remPts) = if (followTrack != null && progSnap != null && activeFollowPoints.size >= 2) {
        TrackFollowerEngine.splitPolyline(activeFollowPoints, progSnap)
    } else emptyList<Pair<Double, Double>>() to emptyList()

    val doneFc = FeatureCollection.fromFeatures(
        if (donePts.size >= 2) listOf(Feature.fromGeometry(LineString.fromLngLats(donePts.map { Point.fromLngLat(it.second, it.first) })))
        else emptyList()
    )
    val doneSrc = style.getSourceAs<GeoJsonSource>(FOLLOW_DONE_SOURCE_ID)
    if (doneSrc != null) doneSrc.setGeoJson(doneFc) else {
        style.addSource(GeoJsonSource(FOLLOW_DONE_SOURCE_ID, doneFc))
        style.addLayer(
            LineLayer(FOLLOW_DONE_LAYER_ID, FOLLOW_DONE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#94A3B8"),
                PropertyFactory.lineWidth(5f),
                PropertyFactory.lineOpacity(0.55f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    val remFc = FeatureCollection.fromFeatures(
        if (remPts.size >= 2) listOf(Feature.fromGeometry(LineString.fromLngLats(remPts.map { Point.fromLngLat(it.second, it.first) })))
        else emptyList()
    )
    val remSrc = style.getSourceAs<GeoJsonSource>(FOLLOW_REMAINING_SOURCE_ID)
    if (remSrc != null) remSrc.setGeoJson(remFc) else {
        style.addSource(GeoJsonSource(FOLLOW_REMAINING_SOURCE_ID, remFc))
        style.addLayer(
            LineLayer(FOLLOW_REMAINING_LAYER_ID, FOLLOW_REMAINING_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#06B6D4"),
                PropertyFactory.lineWidth(5.5f),
                PropertyFactory.lineOpacity(0.95f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    val rejoinFc = FeatureCollection.fromFeatures(
        if (followTrack != null && progSnap != null && progSnap.isOffTrack) {
            listOf(
                Feature.fromGeometry(
                    LineString.fromLngLats(
                        listOf(
                            Point.fromLngLat(originLon, originLat),
                            Point.fromLngLat(progSnap.snappedLon, progSnap.snappedLat)
                        )
                    )
                )
            )
        } else emptyList()
    )
    val rejoinSrc = style.getSourceAs<GeoJsonSource>(FOLLOW_REJOIN_SOURCE_ID)
    if (rejoinSrc != null) rejoinSrc.setGeoJson(rejoinFc) else {
        style.addSource(GeoJsonSource(FOLLOW_REJOIN_SOURCE_ID, rejoinFc))
        style.addLayer(
            LineLayer(FOLLOW_REJOIN_LAYER_ID, FOLLOW_REJOIN_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#F59E0B"),
                PropertyFactory.lineWidth(3.5f),
                PropertyFactory.lineDasharray(arrayOf(2.0f, 1.5f)),
                PropertyFactory.lineOpacity(0.95f)
            )
        )
    }

    val viewedTrack = if (showSavedTracksLayer && selectedTrackId != null) {
        tracks.firstOrNull { it.id == selectedTrackId }
    } else null
    val savedFeatures = if (viewedTrack != null) {
        val pts = TrackPoint.deserializeList(viewedTrack.pointsJson)
        if (pts.size >= 2) {
            val coords = pts.map { Point.fromLngLat(it.lon, it.lat) }
            listOf(
                Feature.fromGeometry(LineString.fromLngLats(coords)).apply {
                    addBooleanProperty("selected", true)
                    addNumberProperty("track_id", viewedTrack.id)
                }
            )
        } else emptyList()
    } else emptyList()
    val savedFc = FeatureCollection.fromFeatures(savedFeatures)
    val savedSrc = style.getSourceAs<GeoJsonSource>(SAVED_TRACKS_SOURCE_ID)
    if (savedSrc != null) {
        savedSrc.setGeoJson(savedFc)
    } else {
        style.addSource(GeoJsonSource(SAVED_TRACKS_SOURCE_ID, savedFc))
        style.addLayer(
            LineLayer(SAVED_TRACKS_LAYER_ID, SAVED_TRACKS_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#38BDF8"),
                PropertyFactory.lineWidth(4.5f),
                PropertyFactory.lineOpacity(0.9f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }

    val activePts = buildList {
        addAll(trackRecording.points.map { Point.fromLngLat(it.lon, it.lat) })
        val fix = gpsFix
        if (trackRecording.isRecording && fix != null) {
            val last = trackRecording.points.lastOrNull()
            if (last == null || GeoMath.haversineKm(last.lat, last.lon, fix.latitude, fix.longitude) >= 0.001) {
                add(Point.fromLngLat(fix.longitude, fix.latitude))
            }
        }
    }
    val activeFeatures = if (activePts.size >= 2) {
        listOf(Feature.fromGeometry(LineString.fromLngLats(activePts)))
    } else emptyList()
    val activeFc = FeatureCollection.fromFeatures(activeFeatures)
    val activeSrc = style.getSourceAs<GeoJsonSource>(ACTIVE_TRACK_SOURCE_ID)
    if (activeSrc != null) {
        activeSrc.setGeoJson(activeFc)
    } else {
        style.addSource(GeoJsonSource(ACTIVE_TRACK_SOURCE_ID, activeFc))
        style.addLayer(
            LineLayer(ACTIVE_TRACK_LAYER_ID, ACTIVE_TRACK_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#FF5722"),
                PropertyFactory.lineWidth(5.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
}

private fun syncPlaceBorderLayer(
    style: Style,
    isInPipMode: Boolean,
    placeBorderGeoJson: FeatureCollection?
) {
    val fc = if (!isInPipMode && placeBorderGeoJson != null) {
        placeBorderGeoJson
    } else {
        FeatureCollection.fromFeatures(emptyList())
    }
    val existingSrc = style.getSourceAs<GeoJsonSource>(PLACE_BORDER_SOURCE_ID)
    if (existingSrc != null) {
        existingSrc.setGeoJson(fc)
    } else {
        style.addSource(GeoJsonSource(PLACE_BORDER_SOURCE_ID, fc))
        val fillLayer = FillLayer(PLACE_BORDER_FILL_LAYER_ID, PLACE_BORDER_SOURCE_ID).withProperties(
            PropertyFactory.fillColor("#EF4444"),
            PropertyFactory.fillOpacity(0.08f)
        )
        val casingLayer = LineLayer(PLACE_BORDER_CASING_LAYER_ID, PLACE_BORDER_SOURCE_ID).withProperties(
            PropertyFactory.lineColor("#FFFFFF"),
            PropertyFactory.lineWidth(4.5f),
            PropertyFactory.lineOpacity(0.65f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
        val lineLayer = LineLayer(PLACE_BORDER_LINE_LAYER_ID, PLACE_BORDER_SOURCE_ID).withProperties(
            PropertyFactory.lineColor("#EF4444"),
            PropertyFactory.lineWidth(2.6f),
            PropertyFactory.lineDasharray(arrayOf(3.5f, 1.8f)),
            PropertyFactory.lineOpacity(0.95f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
        val anchorBelow = listOf(
            NAV_ALT_ROUTE_CASING_LAYER_ID,
            NAV_ROUTE_CASING_LAYER_ID,
            CUSTOM_PINS_LAYER_ID,
            PINS_LAYER_ID,
            TEMP_PIN_LAYER_ID
        ).firstOrNull { style.getLayer(it) != null }
        if (anchorBelow != null) {
            style.addLayerBelow(fillLayer, anchorBelow)
            style.addLayerBelow(casingLayer, anchorBelow)
            style.addLayerBelow(lineLayer, anchorBelow)
        } else {
            style.addLayer(fillLayer)
            style.addLayer(casingLayer)
            style.addLayer(lineLayer)
        }
    }
}

private fun syncNavAndPinLayers(
    style: Style,
    density: Float,
    routeProfile: RouteProfile,
    routeState: RouteState,
    navigationTarget: NavigationTarget?,
    routeOriginLat: Double,
    routeOriginLon: Double,
    customOrigin: CustomRouteOrigin?,
    showPinsLayer: Boolean,
    pins: List<FieldPinEntity>
) {
    val readyState = routeState as? RouteState.Ready
    val computedRoute = readyState?.route
    val altFeatures = if (navigationTarget != null && readyState != null && readyState.allRoutes.size > 1) {
        readyState.allRoutes.mapIndexedNotNull { idx, candidate ->
            if (idx == readyState.selectedIndex || candidate.points.size < 2) null
            else Feature.fromGeometry(
                LineString.fromLngLats(
                    candidate.points.map { (lat, lon) -> Point.fromLngLat(lon, lat) }
                )
            ).apply {
                addNumberProperty("route_index", idx)
            }
        }
    } else emptyList()
    val altFc = FeatureCollection.fromFeatures(altFeatures)
    val altSrc = style.getSourceAs<GeoJsonSource>(NAV_ALT_ROUTE_SOURCE_ID)
    if (altSrc != null) {
        altSrc.setGeoJson(altFc)
    } else {
        style.addSource(GeoJsonSource(NAV_ALT_ROUTE_SOURCE_ID, altFc))
        style.addLayer(
            LineLayer(NAV_ALT_ROUTE_CASING_LAYER_ID, NAV_ALT_ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#1E293B"),
                PropertyFactory.lineWidth(7.5f),
                PropertyFactory.lineOpacity(0.70f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
        style.addLayer(
            LineLayer(NAV_ALT_ROUTE_LAYER_ID, NAV_ALT_ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#60A5FA"),
                PropertyFactory.lineWidth(4.5f),
                PropertyFactory.lineOpacity(0.88f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }

    val roadFeatures = if (navigationTarget != null && computedRoute != null && computedRoute.points.size >= 2) {
        listOf(
            Feature.fromGeometry(
                LineString.fromLngLats(
                    computedRoute.points.map { (lat, lon) -> Point.fromLngLat(lon, lat) }
                )
            )
        )
    } else emptyList()
    val roadFc = FeatureCollection.fromFeatures(roadFeatures)
    val roadSrc = style.getSourceAs<GeoJsonSource>(NAV_ROUTE_SOURCE_ID)
    if (roadSrc != null) {
        roadSrc.setGeoJson(roadFc)
    } else {
        style.addSource(GeoJsonSource(NAV_ROUTE_SOURCE_ID, roadFc))
        style.addLayer(
            LineLayer(NAV_ROUTE_CASING_LAYER_ID, NAV_ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#0B3B1E"),
                PropertyFactory.lineWidth(9.0f),
                PropertyFactory.lineOpacity(0.85f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
        style.addLayer(
            LineLayer(NAV_ROUTE_LAYER_ID, NAV_ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#22C55E"),
                PropertyFactory.lineWidth(5.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }

    val isNoRoadRoute = (routeState as? RouteState.OfflineFallback)?.isNoRoadRoute == true
    val fallbackFeatures = if (navigationTarget != null && computedRoute == null) {
        GeoMath.greatCircleSegments(
            lat1 = routeOriginLat,
            lon1 = routeOriginLon,
            lat2 = navigationTarget.latitude,
            lon2 = navigationTarget.longitude,
            maxSegmentDeg = 2.0
        ).map { seg ->
            Feature.fromGeometry(
                LineString.fromLngLats(seg.map { (lat, lon) -> Point.fromLngLat(lon, lat) })
            )
        }
    } else emptyList()
    val fallbackLineColor = if (isNoRoadRoute) "#38BDF8" else "#F59E0B"
    val fallbackCasingColor = if (isNoRoadRoute) "#082F49" else "#451A03"
    val fallbackFc = FeatureCollection.fromFeatures(fallbackFeatures)
    val fallbackSrc = style.getSourceAs<GeoJsonSource>(NAV_FALLBACK_SOURCE_ID)
    if (fallbackSrc != null) {
        fallbackSrc.setGeoJson(fallbackFc)
        style.getLayerAs<LineLayer>(NAV_FALLBACK_CASING_LAYER_ID)?.setProperties(
            PropertyFactory.lineColor(fallbackCasingColor)
        )
        style.getLayerAs<LineLayer>(NAV_FALLBACK_LAYER_ID)?.setProperties(
            PropertyFactory.lineColor(fallbackLineColor)
        )
    } else {
        style.addSource(GeoJsonSource(NAV_FALLBACK_SOURCE_ID, fallbackFc))
        style.addLayer(
            LineLayer(NAV_FALLBACK_CASING_LAYER_ID, NAV_FALLBACK_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(fallbackCasingColor),
                PropertyFactory.lineWidth(6.5f),
                PropertyFactory.lineOpacity(0.55f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
        style.addLayer(
            LineLayer(NAV_FALLBACK_LAYER_ID, NAV_FALLBACK_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(fallbackLineColor),
                PropertyFactory.lineWidth(3.8f),
                PropertyFactory.lineDasharray(arrayOf(2.4f, 1.8f)),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }

    // Time estimation pill labels placed directly on top of the active & alternate routes
    val etaFeatures = ArrayList<Feature>(3)
    if (navigationTarget != null) {
        if (readyState != null && readyState.allRoutes.isNotEmpty()) {
            val all = readyState.allRoutes
            val fastestSec = all.first().durationSec
            // Draw alternates first so the selected route pill always renders on top
            val orderedIndices = all.indices.sortedBy { if (it == readyState.selectedIndex) 1 else 0 }
            for (idx in orderedIndices) {
                val r = all[idx]
                if (r.points.size < 2) continue
                val isSelected = idx == readyState.selectedIndex
                val others = all.filterIndexed { oIdx, _ -> oIdx != idx }
                val anchorPt = pickDistinctRouteEtaPoint(r.points, others.map { it.points }, idx, all.size)
                val etaStr = RoadRouter.formatEta(r.durationSec)
                val labelText = if (!isSelected && r.durationSec > fastestSec + 45L) {
                    val diffMin = ((r.durationSec - fastestSec) / 60L).coerceAtLeast(1L)
                    "$etaStr (+${diffMin}m)"
                } else {
                    etaStr
                }
                val iconId = "nomad_route_eta_${if (isSelected) "sel" else "alt"}_${labelText.hashCode()}"
                if (style.getImage(iconId) == null) {
                    style.addImage(
                        iconId,
                        createRouteEtaBadgeBitmap(
                            label = labelText,
                            isSelected = isSelected,
                            isNoRoad = false,
                            density = density
                        )
                    )
                }
                etaFeatures.add(
                    Feature.fromGeometry(Point.fromLngLat(anchorPt.second, anchorPt.first)).apply {
                        addStringProperty("icon_id", iconId)
                        addNumberProperty("route_index", idx)
                    }
                )
            }
        } else if (routeState is RouteState.OfflineFallback) {
            val distKm = GeoMath.haversineKm(
                routeOriginLat, routeOriginLon,
                navigationTarget.latitude, navigationTarget.longitude
            )
            val (midLat, midLon) = GeoMath.greatCircleMidpoint(
                routeOriginLat, routeOriginLon,
                navigationTarget.latitude, navigationTarget.longitude
            )
            val labelText = if (isNoRoadRoute) {
                "${GeoMath.formatCompactDuration(GeoMath.estimateFlightDurationSec(distKm))} air"
            } else {
                "${GeoMath.formatCompactDuration(GeoMath.estimateDirectDurationSec(distKm, routeProfile))} est."
            }
            val iconId = "nomad_route_eta_${if (isNoRoadRoute) "air" else "est"}_${labelText.hashCode()}"
            if (style.getImage(iconId) == null) {
                style.addImage(
                    iconId,
                    createRouteEtaBadgeBitmap(
                        label = labelText,
                        isSelected = true,
                        isNoRoad = isNoRoadRoute,
                        density = density
                    )
                )
            }
            etaFeatures.add(
                Feature.fromGeometry(Point.fromLngLat(midLon, midLat)).apply {
                    addStringProperty("icon_id", iconId)
                    addNumberProperty("route_index", 0)
                }
            )
        }
    }
    val etaFc = FeatureCollection.fromFeatures(etaFeatures)
    val etaSrc = style.getSourceAs<GeoJsonSource>(NAV_ROUTE_ETA_SOURCE_ID)
    if (etaSrc != null) {
        etaSrc.setGeoJson(etaFc)
    } else {
        style.addSource(GeoJsonSource(NAV_ROUTE_ETA_SOURCE_ID, etaFc))
        style.addLayer(
            SymbolLayer(NAV_ROUTE_ETA_LAYER_ID, NAV_ROUTE_ETA_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(Expression.get("icon_id")),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER)
            )
        )
    }

    val destFeatures = if (navigationTarget != null) {
        listOf(Feature.fromGeometry(Point.fromLngLat(navigationTarget.longitude, navigationTarget.latitude)))
    } else emptyList()
    val destFc = FeatureCollection.fromFeatures(destFeatures)
    val destSrc = style.getSourceAs<GeoJsonSource>(NAV_DEST_SOURCE_ID)
    if (destSrc != null) {
        destSrc.setGeoJson(destFc)
    } else {
        style.addSource(GeoJsonSource(NAV_DEST_SOURCE_ID, destFc))
        style.addLayer(
            CircleLayer(NAV_DEST_LAYER_ID, NAV_DEST_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(9f),
                PropertyFactory.circleColor("#22C55E"),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2.5f)
            )
        )
    }

    val startFeatures = if (navigationTarget != null && customOrigin != null) {
        listOf(Feature.fromGeometry(Point.fromLngLat(customOrigin.longitude, customOrigin.latitude)))
    } else emptyList()
    val startFc = FeatureCollection.fromFeatures(startFeatures)
    val startSrc = style.getSourceAs<GeoJsonSource>(NAV_START_SOURCE_ID)
    if (startSrc != null) {
        startSrc.setGeoJson(startFc)
    } else {
        style.addSource(GeoJsonSource(NAV_START_SOURCE_ID, startFc))
        style.addLayer(
            CircleLayer(NAV_START_LAYER_ID, NAV_START_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(8.5f),
                PropertyFactory.circleColor("#3B82F6"),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2.5f)
            )
        )
    }

    val defaultPins = if (showPinsLayer) {
        pins.filter { it.markerGlyph.isBlank() && it.markerColor.equals(PinMarkerHelper.DEFAULT_COLOR, ignoreCase = true) }
    } else emptyList()
    val customPins = if (showPinsLayer) {
        pins.filter { it.markerGlyph.isNotBlank() || !it.markerColor.equals(PinMarkerHelper.DEFAULT_COLOR, ignoreCase = true) }
    } else emptyList()

    val pinFeatures = defaultPins.map { pin ->
        Feature.fromGeometry(Point.fromLngLat(pin.longitude, pin.latitude)).apply {
            addNumberProperty("pin_id", pin.id)
            addStringProperty("name", pin.name)
            addStringProperty("category", pin.category)
        }
    }
    val pinFc = FeatureCollection.fromFeatures(pinFeatures)
    val pinSrc = style.getSourceAs<GeoJsonSource>(PINS_SOURCE_ID)
    if (pinSrc != null) {
        pinSrc.setGeoJson(pinFc)
    } else {
        style.addSource(GeoJsonSource(PINS_SOURCE_ID, pinFc))
        style.addLayer(
            CircleLayer(PINS_LAYER_ID, PINS_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(8.5f),
                PropertyFactory.circleColor("#E89D3C"),
                PropertyFactory.circleStrokeColor("#111514"),
                PropertyFactory.circleStrokeWidth(2f)
            )
        )
    }

    val customPinFeatures = customPins.map { pin ->
        val iconId = PinMarkerHelper.markerImageId(pin.markerGlyph, pin.markerColor)
        if (style.getImage(iconId) == null) {
            style.addImage(iconId, PinMarkerHelper.renderPinBitmap(pin.markerGlyph, pin.markerColor, density))
        }
        Feature.fromGeometry(Point.fromLngLat(pin.longitude, pin.latitude)).apply {
            addNumberProperty("pin_id", pin.id)
            addStringProperty("icon_id", iconId)
        }
    }
    val customPinFc = FeatureCollection.fromFeatures(customPinFeatures)
    val customPinSrc = style.getSourceAs<GeoJsonSource>(CUSTOM_PINS_SOURCE_ID)
    if (customPinSrc != null) {
        customPinSrc.setGeoJson(customPinFc)
    } else {
        style.addSource(GeoJsonSource(CUSTOM_PINS_SOURCE_ID, customPinFc))
        style.addLayer(
            SymbolLayer(CUSTOM_PINS_LAYER_ID, CUSTOM_PINS_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(Expression.get("icon_id")),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
        )
    }
}

private fun syncGpsAndRulerLayers(
    style: Style,
    bitmaps: MapLayerBitmaps,
    gpsFix: GpsFix?,
    isNavigatingActive: Boolean,
    trackRecording: TrackRecordingState,
    deviceHeadingDeg: Float?,
    computeNavBearing: (Double, Double) -> Double,
    tempSearchPin: TempSearchPin?,
    rulerSnapshot: List<Pair<Double, Double>>,
    measurementUnit: MeasurementUnit
) {
    val showDirectionalArrow = isNavigatingActive || trackRecording.isRecording
    val gpsPoint = gpsFix?.let { Point.fromLngLat(it.longitude, it.latitude) }
    val haloFc = FeatureCollection.fromFeatures(
        if (gpsPoint != null) listOf(Feature.fromGeometry(gpsPoint)) else emptyList()
    )
    val dotFc = FeatureCollection.fromFeatures(
        if (gpsPoint != null && !showDirectionalArrow) listOf(Feature.fromGeometry(gpsPoint)) else emptyList()
    )
    val arrowFc = FeatureCollection.fromFeatures(
        if (gpsPoint != null && gpsFix != null && showDirectionalArrow) {
            val heading = if (isNavigatingActive) {
                computeNavBearing(gpsFix.latitude, gpsFix.longitude).toFloat()
            } else {
                deviceHeadingDeg ?: gpsFix.takeIf { it.hasBearing && it.bearingDeg != 0f }?.bearingDeg ?: 0f
            }
            listOf(
                Feature.fromGeometry(gpsPoint).apply {
                    addNumberProperty("bearing", heading)
                }
            )
        } else emptyList()
    )

    val haloSrc = style.getSourceAs<GeoJsonSource>(GPS_HALO_SOURCE_ID)
    if (haloSrc != null) {
        haloSrc.setGeoJson(haloFc)
    } else {
        style.addSource(GeoJsonSource(GPS_HALO_SOURCE_ID, haloFc))
        style.addLayer(
            CircleLayer(GPS_HALO_LAYER_ID, GPS_HALO_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(22f),
                PropertyFactory.circleColor("#2563EB"),
                PropertyFactory.circleOpacity(0.20f),
                PropertyFactory.circleStrokeColor("#3B82F6"),
                PropertyFactory.circleStrokeOpacity(0.45f),
                PropertyFactory.circleStrokeWidth(1f)
            )
        )
    }

    val beamHeading = deviceHeadingDeg
        ?: gpsFix?.takeIf { it.hasBearing && it.bearingDeg != 0f }?.bearingDeg
    val beamFc = FeatureCollection.fromFeatures(
        if (gpsPoint != null && beamHeading != null) {
            listOf(
                Feature.fromGeometry(gpsPoint).apply {
                    addNumberProperty("bearing", beamHeading)
                }
            )
        } else emptyList()
    )
    if (style.getImage(GPS_BEAM_IMAGE_ID) == null) {
        style.addImage(GPS_BEAM_IMAGE_ID, bitmaps.compassBeam)
    }
    val beamSrc = style.getSourceAs<GeoJsonSource>(GPS_BEAM_SOURCE_ID)
    if (beamSrc != null) {
        beamSrc.setGeoJson(beamFc)
    } else {
        style.addSource(GeoJsonSource(GPS_BEAM_SOURCE_ID, beamFc))
        style.addLayer(
            SymbolLayer(GPS_BEAM_LAYER_ID, GPS_BEAM_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(GPS_BEAM_IMAGE_ID),
                PropertyFactory.iconRotate(Expression.get("bearing")),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
        )
    }

    val dotSrc = style.getSourceAs<GeoJsonSource>(GPS_DOT_SOURCE_ID)
    if (dotSrc != null) {
        dotSrc.setGeoJson(dotFc)
    } else {
        style.addSource(GeoJsonSource(GPS_DOT_SOURCE_ID, dotFc))
        style.addLayer(
            CircleLayer(GPS_DOT_LAYER_ID, GPS_DOT_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(7.5f),
                PropertyFactory.circleColor("#2563EB"),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2.5f)
            )
        )
    }

    if (style.getImage(GPS_ARROW_IMAGE_ID) == null) {
        style.addImage(GPS_ARROW_IMAGE_ID, bitmaps.navArrow)
    }
    val arrowSrc = style.getSourceAs<GeoJsonSource>(GPS_ARROW_SOURCE_ID)
    if (arrowSrc != null) {
        arrowSrc.setGeoJson(arrowFc)
    } else {
        style.addSource(GeoJsonSource(GPS_ARROW_SOURCE_ID, arrowFc))
        style.addLayer(
            SymbolLayer(GPS_ARROW_LAYER_ID, GPS_ARROW_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(GPS_ARROW_IMAGE_ID),
                PropertyFactory.iconRotate(Expression.get("bearing")),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
        )
    }

    if (style.getImage(TEMP_PIN_IMAGE_ID) == null) {
        style.addImage(TEMP_PIN_IMAGE_ID, bitmaps.droppedPin)
    }
    val tempPinFc = FeatureCollection.fromFeatures(
        tempSearchPin?.let { listOf(Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude))) }
            ?: emptyList()
    )
    val tempPinSrc = style.getSourceAs<GeoJsonSource>(TEMP_PIN_SOURCE_ID)
    if (tempPinSrc != null) {
        tempPinSrc.setGeoJson(tempPinFc)
    } else {
        style.addSource(GeoJsonSource(TEMP_PIN_SOURCE_ID, tempPinFc))
        style.addLayer(
            SymbolLayer(TEMP_PIN_LAYER_ID, TEMP_PIN_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(TEMP_PIN_IMAGE_ID),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
        )
    }

    val rulerLineFc = FeatureCollection.fromFeatures(
        if (rulerSnapshot.size >= 2) {
            listOf(
                Feature.fromGeometry(
                    LineString.fromLngLats(rulerSnapshot.map { Point.fromLngLat(it.second, it.first) })
                )
            )
        } else emptyList()
    )
    val rulerLineSrc = style.getSourceAs<GeoJsonSource>(RULER_LINE_SOURCE_ID)
    if (rulerLineSrc != null) {
        rulerLineSrc.setGeoJson(rulerLineFc)
    } else {
        style.addSource(GeoJsonSource(RULER_LINE_SOURCE_ID, rulerLineFc))
        style.addLayer(
            LineLayer(RULER_LINE_LAYER_ID, RULER_LINE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#06B6D4"),
                PropertyFactory.lineWidth(3.5f),
                PropertyFactory.lineDasharray(arrayOf(2.5f, 1.5f)),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }

    val rulerPtsFc = FeatureCollection.fromFeatures(
        rulerSnapshot.mapIndexed { idx, pt ->
            Feature.fromGeometry(Point.fromLngLat(pt.second, pt.first)).apply {
                addStringProperty("idx", (idx + 1).toString())
            }
        }
    )
    val rulerPtsSrc = style.getSourceAs<GeoJsonSource>(RULER_POINTS_SOURCE_ID)
    if (rulerPtsSrc != null) {
        rulerPtsSrc.setGeoJson(rulerPtsFc)
    } else {
        style.addSource(GeoJsonSource(RULER_POINTS_SOURCE_ID, rulerPtsFc))
        style.addLayer(
            CircleLayer(RULER_POINTS_LAYER_ID, RULER_POINTS_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(7f),
                PropertyFactory.circleColor("#06B6D4"),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2.5f)
            )
        )
    }

    val segMetrics = MapTools.computeRulerMetrics(rulerSnapshot)
    val rulerLabelFc = FeatureCollection.fromFeatures(
        segMetrics.segments.map { seg ->
            Feature.fromGeometry(Point.fromLngLat(seg.midLon, seg.midLat)).apply {
                addStringProperty("label", MapTools.formatRulerLabel(seg.distanceKm, measurementUnit))
            }
        }
    )
    val rulerLabelSrc = style.getSourceAs<GeoJsonSource>(RULER_LABELS_SOURCE_ID)
    if (rulerLabelSrc != null) {
        rulerLabelSrc.setGeoJson(rulerLabelFc)
    } else {
        style.addSource(GeoJsonSource(RULER_LABELS_SOURCE_ID, rulerLabelFc))
        style.addLayer(
            SymbolLayer(RULER_LABELS_LAYER_ID, RULER_LABELS_SOURCE_ID).withProperties(
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(12f),
                PropertyFactory.textColor("#0E1726"),
                PropertyFactory.textHaloColor("#FFFFFF"),
                PropertyFactory.textHaloWidth(2.2f),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true)
            )
        )
    }
}

private fun findWeatherAnchorBelowId(
    style: Style,
    includeNight: Boolean = true,
    includeBorders: Boolean = true
): String? {
    if (includeNight) {
        val firstNight = "${NIGHT_BOUNDARY_FILL_LAYER_ID}_band_0"
        if (style.getLayer(firstNight) != null) return firstNight
    }
    if (includeBorders) {
        if (style.getLayer(WEATHER_COASTLINE_LINE_LAYER_ID) != null) return WEATHER_COASTLINE_LINE_LAYER_ID
        if (style.getLayer(WEATHER_COUNTRY_BORDER_LAYER_ID) != null) return WEATHER_COUNTRY_BORDER_LAYER_ID
    }
    if (style.getLayer(WEATHER_ISOBAR_LAYER_ID) != null) return WEATHER_ISOBAR_LAYER_ID
    if (style.getLayer(WEATHER_ISOBAR_LABEL_LAYER_ID) != null) return WEATHER_ISOBAR_LABEL_LAYER_ID
    if (style.getLayer(WEATHER_PRESSURE_CENTER_LAYER_ID) != null) return WEATHER_PRESSURE_CENTER_LAYER_ID
    if (style.getLayer(REF_LABELS_RASTER_LAYER_ID) != null) return REF_LABELS_RASTER_LAYER_ID
    if (style.getLayer("esri-hybrid-labels") != null) return "esri-hybrid-labels"

    style.layers.firstOrNull { l ->
        !l.id.startsWith("nomad_") && (
            l.id.contains("label", ignoreCase = true) ||
                l.id.contains("place", ignoreCase = true) ||
                l.id.contains("city", ignoreCase = true) ||
                l.id.contains("town", ignoreCase = true) ||
                l.id.contains("water_name", ignoreCase = true) ||
                l.id.contains("poi", ignoreCase = true)
            )
    }?.let { return it.id }

    style.layers.firstOrNull { l ->
        l is SymbolLayer &&
            !l.id.startsWith("nomad_") &&
            !l.id.contains("arrow", ignoreCase = true)
    }?.let { return it.id }

    style.layers.firstOrNull { l ->
        !l.id.startsWith("nomad_") && (
            l.id.contains("boundary", ignoreCase = true) ||
                l.id.contains("border", ignoreCase = true)
            )
    }?.let { return it.id }

    return listOf(
        OFFLINE_BORDERS_FILL_LAYER_ID,
        PLACE_BORDER_FILL_LAYER_ID,
        SAVED_TRACKS_LAYER_ID,
        NAV_ROUTE_CASING_LAYER_ID,
        WEATHER_GRID_CIRCLE_LAYER_ID
    ).firstOrNull { style.getLayer(it) != null }
}

private fun syncWeatherAndOverlayLayers(
    style: Style,
    syncCache: MapLayerSyncCache,
    bitmaps: MapLayerBitmaps,
    styleMode: MapStyleMode,
    isInPipMode: Boolean,
    weatherPayload: WeatherCachePayload?,
    weatherOverlayMode: WeatherOverlayMode,
    weatherHourOffset: Int,
    weatherRasterOverlay: WeatherRasterOverlay?,
    cloudsRasterOverlay: WeatherRasterOverlay?,
    weatherGridGeoJson: FeatureCollection,
    pinnedWeatherSpot: Pair<Double, Double>?,
    showLabelsOverlay: Boolean,
    showValuesOverlay: Boolean,
    showNightBoundaryOverlay: Boolean,
    showCoordinateGridOverlay: Boolean,
    cameraCenterLat: Double,
    cameraCenterLon: Double,
    cameraZoomLive: Double
) {
    val radarFrames = weatherPayload?.rainViewerFrames.orEmpty()
    val desiredRadarUrl = if (!isInPipMode && weatherOverlayMode == WeatherOverlayMode.RADAR && radarFrames.isNotEmpty() && weatherPayload?.rainViewerHost?.isNotBlank() == true) {
        val frame = radarFrames[weatherHourOffset.coerceIn(0, radarFrames.lastIndex)]
        frame.buildTileUrl(weatherPayload.rainViewerHost)
    } else null
    if (desiredRadarUrl != syncCache.appliedRadarTileUrl || (desiredRadarUrl != null && style.getLayer(RADAR_RASTER_LAYER_ID) == null)) {
        if (style.getLayer(RADAR_RASTER_LAYER_ID) != null) style.removeLayer(RADAR_RASTER_LAYER_ID)
        listOf(RADAR_RASTER_SOURCE_ID, "${RADAR_RASTER_SOURCE_ID}_0", "${RADAR_RASTER_SOURCE_ID}_1").forEach { srcId ->
            if (style.getSource(srcId) != null) style.removeSource(srcId)
        }
        if (desiredRadarUrl != null) {
            runCatching {
                syncCache.radarSourceToggle = 1 - syncCache.radarSourceToggle
                val nextRadarSrcId = "${RADAR_RASTER_SOURCE_ID}_${syncCache.radarSourceToggle}"
                val ts = TileSet("2.2.0", desiredRadarUrl).apply {
                    minZoom = 0f
                    maxZoom = 7f
                }
                style.addSource(RasterSource(nextRadarSrcId, ts, 256))
                val rasterLayer = RasterLayer(RADAR_RASTER_LAYER_ID, nextRadarSrcId).withProperties(
                    PropertyFactory.rasterOpacity(0.80f),
                    PropertyFactory.rasterFadeDuration(120f)
                )
                val belowId = findWeatherAnchorBelowId(style, includeNight = true, includeBorders = true)
                if (belowId != null) {
                    style.addLayerBelow(rasterLayer, belowId)
                } else {
                    style.addLayer(rasterLayer)
                }
            }.onFailure {
                android.util.Log.w("MapScreen", "Radar raster layer error: ${it.message}")
            }
        }
        syncCache.appliedRadarTileUrl = desiredRadarUrl
    }

    val desiredOverlay = if (!isInPipMode && desiredRadarUrl == null) weatherRasterOverlay else null
    if (desiredOverlay == null) {
        if (style.getLayer(WEATHER_RASTER_IMAGE_LAYER_ID) != null) style.removeLayer(WEATHER_RASTER_IMAGE_LAYER_ID)
        listOf(WEATHER_RASTER_IMAGE_SOURCE_ID, "${WEATHER_RASTER_IMAGE_SOURCE_ID}_0", "${WEATHER_RASTER_IMAGE_SOURCE_ID}_1").forEach { srcId ->
            if (style.getSource(srcId) != null) style.removeSource(srcId)
        }
        syncCache.appliedWeatherRasterRef = null
        syncCache.appliedWeatherQuad = null
    } else if (desiredOverlay !== syncCache.appliedWeatherRasterRef || style.getLayer(WEATHER_RASTER_IMAGE_LAYER_ID) == null) {
        if (!desiredOverlay.bitmap.isRecycled) {
            val opacity = when (desiredOverlay.mode) {
                WeatherOverlayMode.PRECIP, WeatherOverlayMode.RADAR -> 0.86f
                WeatherOverlayMode.CLOUDS -> 0.90f
                WeatherOverlayMode.PRESSURE -> 0.78f
                WeatherOverlayMode.TEMP, WeatherOverlayMode.WIND, WeatherOverlayMode.HUMIDITY -> 0.74f
                else -> 0.68f
            }
            // Recreate ImageSource with an alternating source ID so MapLibre always uploads
            // the new frame bitmap to GPU memory when time changes (setImage alone can stale).
            if (style.getLayer(WEATHER_RASTER_IMAGE_LAYER_ID) != null) style.removeLayer(WEATHER_RASTER_IMAGE_LAYER_ID)
            listOf(WEATHER_RASTER_IMAGE_SOURCE_ID, "${WEATHER_RASTER_IMAGE_SOURCE_ID}_0", "${WEATHER_RASTER_IMAGE_SOURCE_ID}_1").forEach { srcId ->
                if (style.getSource(srcId) != null) style.removeSource(srcId)
            }
            runCatching {
                syncCache.weatherSourceToggle = 1 - syncCache.weatherSourceToggle
                val nextSrcId = "${WEATHER_RASTER_IMAGE_SOURCE_ID}_${syncCache.weatherSourceToggle}"
                val imgSrc = ImageSource(nextSrcId, desiredOverlay.quad, desiredOverlay.bitmap)
                style.addSource(imgSrc)
                val imgLayer = RasterLayer(WEATHER_RASTER_IMAGE_LAYER_ID, nextSrcId).withProperties(
                    PropertyFactory.rasterOpacity(opacity),
                    PropertyFactory.rasterFadeDuration(0f)
                )
                val belowId = findWeatherAnchorBelowId(style, includeNight = true, includeBorders = true)
                if (belowId != null) {
                    style.addLayerBelow(imgLayer, belowId)
                } else {
                    style.addLayer(imgLayer)
                }
            }.onFailure {
                android.util.Log.w("MapScreen", "Weather raster image layer error: ${it.message}")
            }
        }
        syncCache.appliedWeatherRasterRef = desiredOverlay
        syncCache.appliedWeatherQuad = desiredOverlay.quad
    }

    // Independent Clouds overlay (lives beneath precipitation/weather heatmaps like Zoom Earth)
    val desiredClouds = if (!isInPipMode) cloudsRasterOverlay else null
    if (desiredClouds == null || desiredClouds.bitmap.isRecycled) {
        if (style.getLayer(CLOUDS_RASTER_IMAGE_LAYER_ID) != null) style.removeLayer(CLOUDS_RASTER_IMAGE_LAYER_ID)
        listOf(CLOUDS_RASTER_IMAGE_SOURCE_ID, "${CLOUDS_RASTER_IMAGE_SOURCE_ID}_0", "${CLOUDS_RASTER_IMAGE_SOURCE_ID}_1").forEach { srcId ->
            if (style.getSource(srcId) != null) style.removeSource(srcId)
        }
        syncCache.appliedCloudsRasterRef = null
        syncCache.appliedCloudsQuad = null
    } else if (desiredClouds !== syncCache.appliedCloudsRasterRef || style.getLayer(CLOUDS_RASTER_IMAGE_LAYER_ID) == null) {
        val cloudOpacity = when {
            desiredOverlay?.mode == WeatherOverlayMode.PRECIP || desiredRadarUrl != null -> 0.66f
            desiredOverlay != null -> 0.28f
            else -> 0.86f
        }
        if (style.getLayer(CLOUDS_RASTER_IMAGE_LAYER_ID) != null) style.removeLayer(CLOUDS_RASTER_IMAGE_LAYER_ID)
        listOf(CLOUDS_RASTER_IMAGE_SOURCE_ID, "${CLOUDS_RASTER_IMAGE_SOURCE_ID}_0", "${CLOUDS_RASTER_IMAGE_SOURCE_ID}_1").forEach { srcId ->
            if (style.getSource(srcId) != null) style.removeSource(srcId)
        }
        runCatching {
            syncCache.cloudsSourceToggle = 1 - syncCache.cloudsSourceToggle
            val nextCloudsSrcId = "${CLOUDS_RASTER_IMAGE_SOURCE_ID}_${syncCache.cloudsSourceToggle}"
            style.addSource(ImageSource(nextCloudsSrcId, desiredClouds.quad, desiredClouds.bitmap))
            val cLayer = RasterLayer(CLOUDS_RASTER_IMAGE_LAYER_ID, nextCloudsSrcId).withProperties(
                PropertyFactory.rasterOpacity(cloudOpacity),
                PropertyFactory.rasterFadeDuration(0f)
            )
            val belowId = when {
                style.getLayer(RADAR_RASTER_LAYER_ID) != null -> RADAR_RASTER_LAYER_ID
                style.getLayer(WEATHER_RASTER_IMAGE_LAYER_ID) != null -> WEATHER_RASTER_IMAGE_LAYER_ID
                else -> findWeatherAnchorBelowId(style, includeNight = true, includeBorders = true)
            }
            if (belowId != null) {
                style.addLayerBelow(cLayer, belowId)
            } else {
                style.addLayer(cLayer)
            }
        }.onFailure {
            android.util.Log.w("MapScreen", "Clouds raster image layer error: ${it.message}")
        }
        syncCache.appliedCloudsRasterRef = desiredClouds
        syncCache.appliedCloudsQuad = desiredClouds.quad
    }

    // Never draw a rectangular bounding box or dark precipitation outlines
    if (style.getLayer(WEATHER_BOUNDS_LAYER_ID) != null) style.removeLayer(WEATHER_BOUNDS_LAYER_ID)
    if (style.getSource(WEATHER_BOUNDS_SOURCE_ID) != null) style.removeSource(WEATHER_BOUNDS_SOURCE_ID)
    if (style.getLayer(WEATHER_PRECIP_CONTOUR_LAYER_ID) != null) style.removeLayer(WEATHER_PRECIP_CONTOUR_LAYER_ID)
    if (style.getSource(WEATHER_PRECIP_CONTOUR_SOURCE_ID) != null) style.removeSource(WEATHER_PRECIP_CONTOUR_SOURCE_ID)

    // Night terminator shadow placed softly ABOVE forecast rasters and BELOW crisp coastlines & labels
    val nightResult = if (!isInPipMode && showNightBoundaryOverlay) {
        val offsetHours = if (weatherOverlayMode != WeatherOverlayMode.NONE && weatherOverlayMode != WeatherOverlayMode.RADAR) {
            weatherHourOffset
        } else 0
        MapOverlayGeoJson.buildNightBoundary(System.currentTimeMillis() + offsetHours * 3_600_000L)
    } else null

    if (style.getLayer(NIGHT_LINE_LAYER_ID) != null) style.removeLayer(NIGHT_LINE_LAYER_ID)
    if (style.getSource(NIGHT_LINE_SOURCE_ID) != null) style.removeSource(NIGHT_LINE_SOURCE_ID)
    if (style.getLayer(NIGHT_BOUNDARY_FILL_LAYER_ID) != null) style.removeLayer(NIGHT_BOUNDARY_FILL_LAYER_ID)
    if (style.getSource(NIGHT_BOUNDARY_SOURCE_ID) != null) style.removeSource(NIGHT_BOUNDARY_SOURCE_ID)

    val emptyFc = FeatureCollection.fromFeatures(emptyList())
    val nightHeatmapScale = if (
        weatherOverlayMode == WeatherOverlayMode.TEMP ||
        weatherOverlayMode == WeatherOverlayMode.WIND ||
        weatherOverlayMode == WeatherOverlayMode.PRESSURE ||
        weatherOverlayMode == WeatherOverlayMode.HUMIDITY ||
        weatherOverlayMode == WeatherOverlayMode.UV ||
        weatherOverlayMode == WeatherOverlayMode.AQI
    ) 0.72f else 1.0f

    val bandDefaults = listOf(
        Triple("band_0", "#1E293B", 0.06f),
        Triple("band_1", "#152036", 0.08f),
        Triple("band_2", "#0F192E", 0.10f),
        Triple("band_3", "#0B1325", 0.12f),
        Triple("band_4", "#070E1C", 0.15f)
    )
    val computedBySuffix = nightResult?.twilightBands?.associateBy { it.idSuffix }.orEmpty()
    for ((suffix, fallbackHex, fallbackAlpha) in bandDefaults) {
        val srcId = "${NIGHT_BOUNDARY_SOURCE_ID}_$suffix"
        val lyrId = "${NIGHT_BOUNDARY_FILL_LAYER_ID}_$suffix"
        val band = computedBySuffix[suffix]
        val fc = band?.polygon ?: emptyFc
        val desiredOpacity = ((band?.opacity ?: fallbackAlpha) * nightHeatmapScale).coerceIn(0.02f, 0.25f)
        val existingSrc = style.getSourceAs<GeoJsonSource>(srcId)
        if (existingSrc != null) {
            existingSrc.setGeoJson(fc)
            style.getLayerAs<FillLayer>(lyrId)?.setProperties(PropertyFactory.fillOpacity(desiredOpacity))
        } else {
            style.addSource(GeoJsonSource(srcId, fc))
            val fillLayer = FillLayer(lyrId, srcId).withProperties(
                PropertyFactory.fillColor(band?.colorHex ?: fallbackHex),
                PropertyFactory.fillOpacity(desiredOpacity),
                PropertyFactory.fillAntialias(false)
            )
            val nightBelowId = findWeatherAnchorBelowId(style, includeNight = false, includeBorders = true)
            if (nightBelowId != null) {
                style.addLayerBelow(fillLayer, nightBelowId)
            } else {
                style.addLayer(fillLayer)
            }
        }
    }

    // Crisp adaptive coastlines & country borders drawn ABOVE weather heatmaps and twilight bands
    val isWeatherOrCloudVisible = !isInPipMode && (weatherOverlayMode != WeatherOverlayMode.NONE || desiredClouds != null)
    val isBrightHeatmap = weatherOverlayMode == WeatherOverlayMode.TEMP ||
        weatherOverlayMode == WeatherOverlayMode.WIND ||
        weatherOverlayMode == WeatherOverlayMode.PRESSURE ||
        weatherOverlayMode == WeatherOverlayMode.HUMIDITY ||
        weatherOverlayMode == WeatherOverlayMode.UV ||
        weatherOverlayMode == WeatherOverlayMode.AQI
    val useDarkBorders = isBrightHeatmap || (
        (weatherOverlayMode == WeatherOverlayMode.CLOUDS || weatherOverlayMode == WeatherOverlayMode.NONE) &&
            (styleMode == MapStyleMode.STREET || styleMode == MapStyleMode.TOPO || styleMode == MapStyleMode.CYCLING || styleMode == MapStyleMode.NAUTICAL)
        )
    val borderVis = if (isWeatherOrCloudVisible) Property.VISIBLE else Property.NONE
    val coastlineHex = if (useDarkBorders) "#111827" else "#F8FAFC"
    val countryBorderHex = if (useDarkBorders) "#1F2937" else "#CBD5E1"
    val coastlineOpacity = if (useDarkBorders) 0.78f else 0.72f
    val countryBorderOpacity = if (useDarkBorders) 0.56f else 0.46f

    if (style.getSource(WEATHER_VECTOR_BORDERS_SOURCE_ID) == null) {
        runCatching {
            style.addSource(VectorSource(WEATHER_VECTOR_BORDERS_SOURCE_ID, "https://tiles.openfreemap.org/planet"))
        }.onFailure {
            android.util.Log.w("MapScreen", "Vector borders source error: ${it.message}")
        }
    }
    if (style.getSource(WEATHER_VECTOR_BORDERS_SOURCE_ID) != null) {
        val existingCountryLayer = style.getLayerAs<LineLayer>(WEATHER_COUNTRY_BORDER_LAYER_ID)
        if (existingCountryLayer != null) {
            existingCountryLayer.setProperties(
                PropertyFactory.lineColor(countryBorderHex),
                PropertyFactory.lineOpacity(countryBorderOpacity),
                PropertyFactory.visibility(borderVis)
            )
        } else {
            val countryLayer = LineLayer(WEATHER_COUNTRY_BORDER_LAYER_ID, WEATHER_VECTOR_BORDERS_SOURCE_ID).apply {
                sourceLayer = "boundary"
                setFilter(
                    Expression.all(
                        Expression.eq(Expression.get("admin_level"), Expression.literal(2)),
                        Expression.neq(Expression.get("maritime"), Expression.literal(1))
                    )
                )
                withProperties(
                    PropertyFactory.lineColor(countryBorderHex),
                    PropertyFactory.lineOpacity(countryBorderOpacity),
                    PropertyFactory.lineWidth(
                        Expression.interpolate(
                            Expression.linear(),
                            Expression.zoom(),
                            Expression.stop(1.0f, 0.75f),
                            Expression.stop(6.0f, 1.15f),
                            Expression.stop(12.0f, 1.65f)
                        )
                    ),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    PropertyFactory.visibility(borderVis)
                )
            }
            val anchor = findWeatherAnchorBelowId(style, includeNight = false, includeBorders = false)
            if (anchor != null) style.addLayerBelow(countryLayer, anchor) else style.addLayer(countryLayer)
        }
    }

    if (style.getSource(WEATHER_COASTLINE_SOURCE_ID) == null) {
        runCatching {
            style.addSource(GeoJsonSource(WEATHER_COASTLINE_SOURCE_ID, URI("asset://ne_coastlines.geojson")))
        }.onFailure {
            android.util.Log.w("MapScreen", "Coastline asset source error: ${it.message}")
        }
    }
    if (style.getSource(WEATHER_COASTLINE_SOURCE_ID) != null) {
        val existingCoastLayer = style.getLayerAs<LineLayer>(WEATHER_COASTLINE_LINE_LAYER_ID)
        if (existingCoastLayer != null) {
            existingCoastLayer.setProperties(
                PropertyFactory.lineColor(coastlineHex),
                PropertyFactory.lineOpacity(coastlineOpacity),
                PropertyFactory.visibility(borderVis)
            )
        } else {
            val coastLayer = LineLayer(WEATHER_COASTLINE_LINE_LAYER_ID, WEATHER_COASTLINE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(coastlineHex),
                PropertyFactory.lineOpacity(coastlineOpacity),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.linear(),
                        Expression.zoom(),
                        Expression.stop(1.0f, 0.9f),
                        Expression.stop(6.0f, 1.3f),
                        Expression.stop(11.0f, 1.75f)
                    )
                ),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.visibility(borderVis)
            )
            val anchor = findWeatherAnchorBelowId(style, includeNight = false, includeBorders = false)
            if (anchor != null) style.addLayerBelow(coastLayer, anchor) else style.addLayer(coastLayer)
        }
    }

    // Pressure 4-hPa white isobars, inline numeric pressure labels, and synoptic H/L centers
    val showPressureVectors = !isInPipMode && weatherOverlayMode == WeatherOverlayMode.PRESSURE && desiredOverlay != null
    val pressureVis = if (showPressureVectors) Property.VISIBLE else Property.NONE
    val isobarFc = if (showPressureVectors) desiredOverlay!!.isobarFeatures else emptyFc
    val isobarLabelFc = if (showPressureVectors) desiredOverlay!!.isobarLabelFeatures else emptyFc
    val centerFc = if (showPressureVectors) desiredOverlay!!.pressureCenterFeatures else emptyFc

    val isobarSrc = style.getSourceAs<GeoJsonSource>(WEATHER_ISOBAR_SOURCE_ID)
    if (isobarSrc != null) {
        isobarSrc.setGeoJson(isobarFc)
        style.getLayerAs<LineLayer>(WEATHER_ISOBAR_LAYER_ID)?.setProperties(PropertyFactory.visibility(pressureVis))
    } else {
        style.addSource(GeoJsonSource(WEATHER_ISOBAR_SOURCE_ID, isobarFc))
        val isobarLayer = LineLayer(WEATHER_ISOBAR_LAYER_ID, WEATHER_ISOBAR_SOURCE_ID).withProperties(
            PropertyFactory.lineColor("#FFFFFF"),
            PropertyFactory.lineOpacity(0.86f),
            PropertyFactory.lineWidth(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(1.0f, 1.0f),
                    Expression.stop(6.0f, 1.35f),
                    Expression.stop(11.0f, 1.7f)
                )
            ),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            PropertyFactory.visibility(pressureVis)
        )
        val anchor = findWeatherAnchorBelowId(style, includeNight = false, includeBorders = false)
        if (anchor != null) style.addLayerBelow(isobarLayer, anchor) else style.addLayer(isobarLayer)
    }

    val isobarLabelSrc = style.getSourceAs<GeoJsonSource>(WEATHER_ISOBAR_LABEL_SOURCE_ID)
    if (isobarLabelSrc != null) {
        isobarLabelSrc.setGeoJson(isobarLabelFc)
        style.getLayerAs<SymbolLayer>(WEATHER_ISOBAR_LABEL_LAYER_ID)?.setProperties(PropertyFactory.visibility(pressureVis))
    } else {
        style.addSource(GeoJsonSource(WEATHER_ISOBAR_LABEL_SOURCE_ID, isobarLabelFc))
        val isobarLabelLayer = SymbolLayer(WEATHER_ISOBAR_LABEL_LAYER_ID, WEATHER_ISOBAR_LABEL_SOURCE_ID).withProperties(
            PropertyFactory.textField(Expression.get("label")),
            PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
            PropertyFactory.textSize(11f),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textHaloColor("#1E293B"),
            PropertyFactory.textHaloWidth(1.4f),
            PropertyFactory.textPadding(18f),
            PropertyFactory.textAllowOverlap(false),
            PropertyFactory.visibility(pressureVis)
        )
        val anchor = findWeatherAnchorBelowId(style, includeNight = false, includeBorders = false)
        if (anchor != null) style.addLayerBelow(isobarLabelLayer, anchor) else style.addLayer(isobarLabelLayer)
    }

    val centerSrc = style.getSourceAs<GeoJsonSource>(WEATHER_PRESSURE_CENTER_SOURCE_ID)
    if (centerSrc != null) {
        centerSrc.setGeoJson(centerFc)
        style.getLayerAs<SymbolLayer>(WEATHER_PRESSURE_CENTER_LAYER_ID)?.setProperties(PropertyFactory.visibility(pressureVis))
    } else {
        style.addSource(GeoJsonSource(WEATHER_PRESSURE_CENTER_SOURCE_ID, centerFc))
        val centerLayer = SymbolLayer(WEATHER_PRESSURE_CENTER_LAYER_ID, WEATHER_PRESSURE_CENTER_SOURCE_ID).withProperties(
            PropertyFactory.textField(Expression.get("title")),
            PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
            PropertyFactory.textSize(15f),
            PropertyFactory.textLineHeight(1.05f),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textHaloColor(
                Expression.match(
                    Expression.get("kind"),
                    Expression.literal("#1E293B"),
                    Expression.stop("high", "#991B1B"),
                    Expression.stop("low", "#1E3A8A")
                )
            ),
            PropertyFactory.textHaloWidth(2.2f),
            PropertyFactory.textAllowOverlap(true),
            PropertyFactory.textIgnorePlacement(true),
            PropertyFactory.visibility(pressureVis)
        )
        val anchor = findWeatherAnchorBelowId(style, includeNight = false, includeBorders = false)
        if (anchor != null) style.addLayerBelow(centerLayer, anchor) else style.addLayer(centerLayer)
    }

    val gridOverlayResult = if (!isInPipMode && showCoordinateGridOverlay) {
        MapOverlayGeoJson.buildCoordinateGrid(cameraCenterLat, cameraCenterLon, cameraZoomLive)
    } else null
    val coordGridLineFc = gridOverlayResult?.lines ?: FeatureCollection.fromFeatures(emptyList())
    val coordGridLabelFc = gridOverlayResult?.labels ?: FeatureCollection.fromFeatures(emptyList())
    val cgLineSrc = style.getSourceAs<GeoJsonSource>(COORD_GRID_LINE_SOURCE_ID)
    if (cgLineSrc != null) {
        cgLineSrc.setGeoJson(coordGridLineFc)
    } else {
        style.addSource(GeoJsonSource(COORD_GRID_LINE_SOURCE_ID, coordGridLineFc))
        val cgLineLayer = LineLayer(COORD_GRID_LINE_LAYER_ID, COORD_GRID_LINE_SOURCE_ID).withProperties(
            PropertyFactory.lineColor("#94A3B8"),
            PropertyFactory.lineWidth(1.0f),
            PropertyFactory.lineDasharray(arrayOf(2.0f, 2.0f)),
            PropertyFactory.lineOpacity(0.45f)
        )
        if (style.getLayer(SAVED_TRACKS_LAYER_ID) != null) {
            style.addLayerBelow(cgLineLayer, SAVED_TRACKS_LAYER_ID)
        } else {
            style.addLayer(cgLineLayer)
        }
    }
    val cgLabelSrc = style.getSourceAs<GeoJsonSource>(COORD_GRID_LABEL_SOURCE_ID)
    if (cgLabelSrc != null) {
        cgLabelSrc.setGeoJson(coordGridLabelFc)
    } else {
        style.addSource(GeoJsonSource(COORD_GRID_LABEL_SOURCE_ID, coordGridLabelFc))
        style.addLayer(
            SymbolLayer(COORD_GRID_LABEL_LAYER_ID, COORD_GRID_LABEL_SOURCE_ID).withProperties(
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(9.5f),
                PropertyFactory.textColor("#E2E8F0"),
                PropertyFactory.textHaloColor("#0F172A"),
                PropertyFactory.textHaloWidth(1.3f),
                PropertyFactory.textAllowOverlap(false)
            )
        )
    }

    val labelVis = if (showLabelsOverlay) Property.VISIBLE else Property.NONE
    style.layers.forEach { layer ->
        if (layer is SymbolLayer && !layer.id.startsWith("nomad_")) {
            layer.setProperties(PropertyFactory.visibility(labelVis))
        }
    }

    // Add Esri World Boundaries & Places transparent reference overlay (countries,
    // states, cities, and borders) on pure-imagery/non-labeled base maps whenever
    // the Labels toggle is enabled, positioned above weather/clouds/twilight layers
    // and below tracks, pins, and weather value dots.
    val shouldHaveRefLabels = !isInPipMode && styleMode.lacksBuiltInLabels
    val existingRefLabels = style.getLayerAs<RasterLayer>(REF_LABELS_RASTER_LAYER_ID)
    if (!shouldHaveRefLabels) {
        if (existingRefLabels != null) style.removeLayer(REF_LABELS_RASTER_LAYER_ID)
        if (style.getSource(REF_LABELS_RASTER_SOURCE_ID) != null) style.removeSource(REF_LABELS_RASTER_SOURCE_ID)
    } else if (existingRefLabels != null) {
        existingRefLabels.setProperties(PropertyFactory.visibility(labelVis))
    } else {
        runCatching {
            val ts = TileSet("2.2.0", ESRI_REF_LABELS_TILE_URL).apply {
                minZoom = 0f
                maxZoom = 19f
            }
            style.addSource(RasterSource(REF_LABELS_RASTER_SOURCE_ID, ts, 256))
            val refLayer = RasterLayer(REF_LABELS_RASTER_LAYER_ID, REF_LABELS_RASTER_SOURCE_ID).withProperties(
                PropertyFactory.rasterOpacity(0.95f),
                PropertyFactory.rasterFadeDuration(0f),
                PropertyFactory.visibility(labelVis)
            )
            val anchorBelowId = listOf(
                SAVED_TRACKS_LAYER_ID,
                NAV_ROUTE_CASING_LAYER_ID,
                CUSTOM_PINS_LAYER_ID,
                PINS_LAYER_ID,
                WEATHER_GRID_CIRCLE_LAYER_ID
            ).firstOrNull { style.getLayer(it) != null }
            if (anchorBelowId != null) {
                style.addLayerBelow(refLayer, anchorBelowId)
            } else {
                style.addLayer(refLayer)
            }
        }.onFailure {
            android.util.Log.w("MapScreen", "Reference labels raster layer error: ${it.message}")
        }
    }

    val weatherGridFc = if (!isInPipMode && weatherPayload != null && weatherOverlayMode != WeatherOverlayMode.NONE) {
        weatherGridGeoJson
    } else FeatureCollection.fromFeatures(emptyList())

    val valuesVis = if (showValuesOverlay) Property.VISIBLE else Property.NONE
    val cityLayerVis = if (showLabelsOverlay && !shouldHaveRefLabels) Property.VISIBLE else Property.NONE
    val gridSrc = style.getSourceAs<GeoJsonSource>(WEATHER_GRID_SOURCE_ID)
    if (gridSrc != null) {
        gridSrc.setGeoJson(weatherGridFc)
        style.getLayerAs<CircleLayer>(WEATHER_GRID_CIRCLE_LAYER_ID)?.setProperties(PropertyFactory.visibility(valuesVis))
        style.getLayerAs<SymbolLayer>(WEATHER_GRID_LABEL_LAYER_ID)?.setProperties(PropertyFactory.visibility(valuesVis))
        style.getLayerAs<SymbolLayer>(WEATHER_GRID_CITY_LAYER_ID)?.setProperties(PropertyFactory.visibility(cityLayerVis))
    } else {
        style.addSource(GeoJsonSource(WEATHER_GRID_SOURCE_ID, weatherGridFc))
        style.addLayer(
            CircleLayer(WEATHER_GRID_CIRCLE_LAYER_ID, WEATHER_GRID_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(Expression.toNumber(Expression.get("radius"))),
                PropertyFactory.circleColor(Expression.toColor(Expression.get("color"))),
                PropertyFactory.circleOpacity(0.88f),
                PropertyFactory.circleStrokeColor("#0F172A"),
                PropertyFactory.circleStrokeOpacity(0.32f),
                PropertyFactory.circleStrokeWidth(1.1f),
                PropertyFactory.visibility(valuesVis)
            )
        )
        style.addLayer(
            SymbolLayer(WEATHER_GRID_LABEL_LAYER_ID, WEATHER_GRID_SOURCE_ID).withProperties(
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(10f),
                PropertyFactory.textColor(Expression.toColor(Expression.get("textColor"))),
                PropertyFactory.textHaloColor(Expression.toColor(Expression.get("haloColor"))),
                PropertyFactory.textHaloWidth(0.8f),
                PropertyFactory.textOffset(arrayOf(0f, 0.0f)),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true),
                PropertyFactory.visibility(valuesVis)
            )
        )
        style.addLayer(
            SymbolLayer(WEATHER_GRID_CITY_LAYER_ID, WEATHER_GRID_SOURCE_ID).withProperties(
                PropertyFactory.textField(Expression.get("city")),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(10.5f),
                PropertyFactory.textColor("#FFFFFF"),
                PropertyFactory.textHaloColor("#0F172A"),
                PropertyFactory.textHaloWidth(1.4f),
                PropertyFactory.textOffset(arrayOf(0f, -1.75f)),
                PropertyFactory.textPadding(6f),
                PropertyFactory.textAllowOverlap(false),
                PropertyFactory.textIgnorePlacement(false),
                PropertyFactory.visibility(cityLayerVis)
            ).withFilter(Expression.neq(Expression.get("city"), Expression.literal("")))
        )
    }

    // Subtle glowing dot at the tapped weather spot so the floating WeatherSpotCalloutBubble pointer anchors cleanly
    val weatherPinFc = if (!isInPipMode && weatherOverlayMode != WeatherOverlayMode.NONE && pinnedWeatherSpot != null) {
        FeatureCollection.fromFeatures(
            listOf(Feature.fromGeometry(Point.fromLngLat(pinnedWeatherSpot.second, pinnedWeatherSpot.first)))
        )
    } else FeatureCollection.fromFeatures(emptyList())
    val weatherPinSrc = style.getSourceAs<GeoJsonSource>(WEATHER_PIN_SOURCE_ID)
    if (weatherPinSrc != null) {
        weatherPinSrc.setGeoJson(weatherPinFc)
    } else {
        if (style.getLayer(WEATHER_PIN_LAYER_ID) != null) style.removeLayer(WEATHER_PIN_LAYER_ID)
        style.addSource(GeoJsonSource(WEATHER_PIN_SOURCE_ID, weatherPinFc))
        style.addLayer(
            CircleLayer(WEATHER_PIN_LAYER_ID, WEATHER_PIN_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(5.0f),
                PropertyFactory.circleColor("#38BDF8"),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2.0f)
            )
        )
    }
}

private fun syncHazardLayers(
    style: Style,
    bitmaps: MapLayerBitmaps,
    isInPipMode: Boolean,
    weatherPayload: WeatherCachePayload?,
    showWildfiresLayer: Boolean,
    showCyclonesLayer: Boolean
) {
    if (style.getImage(WILDFIRE_IMAGE_ID) == null) {
        style.addImage(WILDFIRE_IMAGE_ID, bitmaps.firePin)
    }
    if (style.getImage(CYCLONE_EYE_IMAGE_ID) == null) {
        style.addImage(CYCLONE_EYE_IMAGE_ID, bitmaps.cycloneEye)
    }
    val hazardsList = weatherPayload?.hazards.orEmpty()
    val fireFc = if (!isInPipMode && showWildfiresLayer) WeatherLayerClient.buildWildfiresGeoJson(hazardsList)
    else FeatureCollection.fromFeatures(emptyList())
    val fireSrc = style.getSourceAs<GeoJsonSource>(WILDFIRE_SOURCE_ID)
    if (fireSrc != null) {
        fireSrc.setGeoJson(fireFc)
    } else {
        style.addSource(GeoJsonSource(WILDFIRE_SOURCE_ID, fireFc))
        style.addLayer(
            SymbolLayer(WILDFIRE_LAYER_ID, WILDFIRE_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(WILDFIRE_IMAGE_ID),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
        )
    }

    val cycTrackFc = if (!isInPipMode && showCyclonesLayer) WeatherLayerClient.buildCycloneTracksGeoJson(hazardsList)
    else FeatureCollection.fromFeatures(emptyList())
    val cycTrackSrc = style.getSourceAs<GeoJsonSource>(CYCLONE_TRACK_SOURCE_ID)
    if (cycTrackSrc != null) {
        cycTrackSrc.setGeoJson(cycTrackFc)
    } else {
        style.addSource(GeoJsonSource(CYCLONE_TRACK_SOURCE_ID, cycTrackFc))
        style.addLayer(
            LineLayer(CYCLONE_TRACK_LAYER_ID, CYCLONE_TRACK_SOURCE_ID).withProperties(
                PropertyFactory.lineColor("#EC4899"),
                PropertyFactory.lineWidth(3.5f),
                PropertyFactory.lineDasharray(arrayOf(2.0f, 1.4f)),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND)
            )
        )
    }

    val cycEyeFc = if (!isInPipMode && showCyclonesLayer) WeatherLayerClient.buildCycloneEyesGeoJson(hazardsList)
    else FeatureCollection.fromFeatures(emptyList())
    val cycEyeSrc = style.getSourceAs<GeoJsonSource>(CYCLONE_EYE_SOURCE_ID)
    if (cycEyeSrc != null) {
        cycEyeSrc.setGeoJson(cycEyeFc)
    } else {
        style.addSource(GeoJsonSource(CYCLONE_EYE_SOURCE_ID, cycEyeFc))
        style.addLayer(
            SymbolLayer(CYCLONE_EYE_LAYER_ID, CYCLONE_EYE_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(CYCLONE_EYE_IMAGE_ID),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(11f),
                PropertyFactory.textColor("#FCE7F3"),
                PropertyFactory.textHaloColor("#831843"),
                PropertyFactory.textHaloWidth(1.8f),
                PropertyFactory.textOffset(arrayOf(0f, 2.0f)),
                PropertyFactory.textAllowOverlap(false)
            )
        )
    }
}

private fun syncMapPoisLayer(
    style: Style,
    bitmaps: MapLayerBitmaps,
    density: Float,
    isInPipMode: Boolean,
    cameraZoomLive: Double,
    mapPoiItems: List<MapPoiItem>
) {
    val activeItems = if (isInPipMode) {
        emptyList()
    } else {
        val cap = when {
            cameraZoomLive < 7.5 -> 0
            cameraZoomLive < 9.5 -> 25
            cameraZoomLive < 11.5 -> 45
            cameraZoomLive < 13.5 -> 70
            else -> 110
        }
        if (cap <= 0) {
            emptyList()
        } else {
            mapPoiItems
                .asSequence()
                .filter { cameraZoomLive >= it.minZoom }
                .sortedByDescending { it.priorityScore }
                .take(cap)
                .toList()
        }
    }
    val features = ArrayList<Feature>(activeItems.size)
    val registeredCats = HashSet<MapPoiCategory>()

    for (item in activeItems) {
        val cat = item.category
        val iconId = "nomad_poi_${cat.name.lowercase()}"
        if (registeredCats.add(cat) && style.getImage(iconId) == null) {
            val bmp = bitmaps.poiIcons.getOrPut(iconId) {
                createPoiBadgeBitmap(cat, density)
            }
            style.addImage(iconId, bmp)
        }
        val feat = Feature.fromGeometry(Point.fromLngLat(item.longitude, item.latitude))
        feat.addStringProperty("poi_id", item.id)
        feat.addStringProperty("icon_id", iconId)
        feat.addStringProperty("label", item.name)
        feat.addStringProperty("subtitle", item.subtitle)
        feat.addStringProperty("category", cat.label)
        feat.addStringProperty("wikipedia", item.wikipediaTag.orEmpty())
        feat.addStringProperty("image_url", item.imageUrl.orEmpty())
        feat.addStringProperty("opening_hours", item.openingHours.orEmpty())
        feat.addStringProperty("phone", item.phone.orEmpty())
        feat.addStringProperty("website", item.website.orEmpty())
        feat.addNumberProperty("lat", item.latitude)
        feat.addNumberProperty("lon", item.longitude)
        feat.addNumberProperty("sort_key", -item.priorityScore)
        features.add(feat)
    }

    val fc = FeatureCollection.fromFeatures(features)
    val src = style.getSourceAs<GeoJsonSource>(MAP_POIS_SOURCE_ID)
    if (src != null) {
        src.setGeoJson(fc)
    } else {
        style.addSource(GeoJsonSource(MAP_POIS_SOURCE_ID, fc))
        style.addLayer(
            SymbolLayer(MAP_POIS_LAYER_ID, MAP_POIS_SOURCE_ID).withProperties(
                PropertyFactory.symbolSortKey(Expression.get("sort_key")),
                PropertyFactory.iconImage(Expression.get("icon_id")),
                PropertyFactory.iconSize(0.92f),
                PropertyFactory.iconPadding(6f),
                PropertyFactory.iconAllowOverlap(false),
                PropertyFactory.iconIgnorePlacement(false),
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                PropertyFactory.textSize(10.5f),
                PropertyFactory.textColor("#F8FAFC"),
                PropertyFactory.textHaloColor("#0F172A"),
                PropertyFactory.textHaloWidth(1.6f),
                PropertyFactory.textOffset(arrayOf(0f, 1.4f)),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                PropertyFactory.textMaxWidth(9.0f),
                PropertyFactory.textPadding(4f),
                PropertyFactory.textOptional(true),
                PropertyFactory.textAllowOverlap(false)
            )
        )
    }
}

private fun createPoiBadgeBitmap(category: MapPoiCategory, density: Float): Bitmap {
    val sizePx = (26f * density).toInt().coerceIn(38, 108)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val c = sizePx / 2f
    val r = c - (2.2f * density)

    val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        style = Paint.Style.FILL
    }
    canvas.drawCircle(c, c, r + (1.4f * density), outerPaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor(category.badgeHex)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(c, c, r, fillPaint)

    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
    }
    canvas.drawCircle(c, c, r, ringPaint)

    drawPoiCategoryGlyph(canvas, category, c, c, r * 0.54f)
    return bmp
}

private fun drawPoiCategoryGlyph(
    canvas: Canvas,
    category: MapPoiCategory,
    cx: Float,
    cy: Float,
    g: Float
) {
    val fg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = (g * 0.22f).coerceAtLeast(2.2f)
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    when (category) {
        MapPoiCategory.GOVERNMENT -> {
            // Classical government hall: pediment triangle, entablature, 3 columns, plinth
            val roof = Path().apply {
                moveTo(cx, cy - g * 0.92f)
                lineTo(cx + g * 0.88f, cy - g * 0.34f)
                lineTo(cx - g * 0.88f, cy - g * 0.34f)
                close()
            }
            canvas.drawPath(roof, fg)
            canvas.drawRect(cx - g * 0.82f, cy - g * 0.32f, cx + g * 0.82f, cy - g * 0.16f, fg)
            val colW = g * 0.17f
            for (xOff in floatArrayOf(-g * 0.56f, 0f, g * 0.56f)) {
                canvas.drawRect(cx + xOff - colW, cy - g * 0.14f, cx + xOff + colW, cy + g * 0.56f, fg)
            }
            canvas.drawRect(cx - g * 0.88f, cy + g * 0.58f, cx + g * 0.88f, cy + g * 0.84f, fg)
        }
        MapPoiCategory.MONUMENT -> {
            // Tapered obelisk monument on a two-step plinth
            val spire = Path().apply {
                moveTo(cx, cy - g * 0.95f)
                lineTo(cx + g * 0.28f, cy - g * 0.55f)
                lineTo(cx + g * 0.38f, cy + g * 0.45f)
                lineTo(cx - g * 0.38f, cy + g * 0.45f)
                lineTo(cx - g * 0.28f, cy - g * 0.55f)
                close()
            }
            canvas.drawPath(spire, fg)
            canvas.drawRect(cx - g * 0.60f, cy + g * 0.46f, cx + g * 0.60f, cy + g * 0.66f, fg)
            canvas.drawRect(cx - g * 0.84f, cy + g * 0.68f, cx + g * 0.84f, cy + g * 0.88f, fg)
        }
        MapPoiCategory.MUSEUM -> {
            // Museum arch gallery frame with 2 pillars and roof
            canvas.drawRect(cx - g * 0.84f, cy - g * 0.72f, cx + g * 0.84f, cy - g * 0.44f, fg)
            canvas.drawRect(cx - g * 0.70f, cy - g * 0.42f, cx - g * 0.38f, cy + g * 0.62f, fg)
            canvas.drawRect(cx + g * 0.38f, cy - g * 0.42f, cx + g * 0.70f, cy + g * 0.62f, fg)
            canvas.drawArc(
                RectF(cx - g * 0.34f, cy - g * 0.30f, cx + g * 0.34f, cy + g * 0.38f),
                180f,
                180f,
                false,
                stroke
            )
            canvas.drawRect(cx - g * 0.86f, cy + g * 0.62f, cx + g * 0.86f, cy + g * 0.84f, fg)
        }
        MapPoiCategory.BUSINESS -> {
            // Briefcase (not a dollar sign)
            canvas.drawRoundRect(
                RectF(cx - g * 0.36f, cy - g * 0.76f, cx + g * 0.36f, cy - g * 0.32f),
                g * 0.14f,
                g * 0.14f,
                stroke
            )
            canvas.drawRoundRect(
                RectF(cx - g * 0.82f, cy - g * 0.36f, cx + g * 0.82f, cy + g * 0.70f),
                g * 0.18f,
                g * 0.18f,
                fg
            )
        }
        MapPoiCategory.PLACES -> {
            // City / place skyline (tall tower + lower block)
            canvas.drawRect(cx - g * 0.76f, cy - g * 0.68f, cx - g * 0.04f, cy + g * 0.78f, fg)
            canvas.drawRect(cx + g * 0.08f, cy - g * 0.22f, cx + g * 0.76f, cy + g * 0.78f, fg)
        }
        MapPoiCategory.HOSPITAL -> {
            val t = g * 0.28f
            canvas.drawRoundRect(RectF(cx - t, cy - g * 0.84f, cx + t, cy + g * 0.84f), t * 0.35f, t * 0.35f, fg)
            canvas.drawRoundRect(RectF(cx - g * 0.84f, cy - t, cx + g * 0.84f, cy + t), t * 0.35f, t * 0.35f, fg)
        }
        MapPoiCategory.SCHOOL -> {
            // Graduation mortarboard cap
            val diamond = Path().apply {
                moveTo(cx, cy - g * 0.72f)
                lineTo(cx + g * 0.92f, cy - g * 0.18f)
                lineTo(cx, cy + g * 0.34f)
                lineTo(cx - g * 0.92f, cy - g * 0.18f)
                close()
            }
            canvas.drawPath(diamond, fg)
            canvas.drawRoundRect(
                RectF(cx - g * 0.44f, cy + g * 0.16f, cx + g * 0.44f, cy + g * 0.68f),
                g * 0.12f,
                g * 0.12f,
                fg
            )
        }
        MapPoiCategory.RELIGIOUS -> {
            // Sanctuary dome + spire + arch hall
            canvas.drawLine(cx, cy - g * 0.94f, cx, cy - g * 0.52f, stroke)
            canvas.drawArc(
                RectF(cx - g * 0.62f, cy - g * 0.56f, cx + g * 0.62f, cy + g * 0.48f),
                180f,
                180f,
                true,
                fg
            )
            canvas.drawRect(cx - g * 0.76f, cy + g * 0.04f, cx + g * 0.76f, cy + g * 0.78f, fg)
        }
        MapPoiCategory.GAS_STATION -> {
            canvas.drawRoundRect(RectF(cx - g * 0.58f, cy - g * 0.74f, cx + g * 0.28f, cy + g * 0.78f), g * 0.16f, g * 0.16f, fg)
            canvas.drawLine(cx + g * 0.28f, cy - g * 0.34f, cx + g * 0.68f, cy - g * 0.10f, stroke)
            canvas.drawLine(cx + g * 0.68f, cy - g * 0.10f, cx + g * 0.68f, cy + g * 0.56f, stroke)
        }
        MapPoiCategory.SHOP -> {
            // Shopping tote bag with arched handle
            canvas.drawArc(
                RectF(cx - g * 0.36f, cy - g * 0.80f, cx + g * 0.36f, cy - g * 0.14f),
                180f,
                180f,
                false,
                stroke
            )
            canvas.drawRoundRect(
                RectF(cx - g * 0.70f, cy - g * 0.32f, cx + g * 0.70f, cy + g * 0.76f),
                g * 0.16f,
                g * 0.16f,
                fg
            )
        }
        MapPoiCategory.RESTAURANT -> {
            // Knife & fork
            canvas.drawLine(cx - g * 0.40f, cy - g * 0.76f, cx - g * 0.40f, cy + g * 0.78f, stroke)
            canvas.drawLine(cx - g * 0.60f, cy - g * 0.76f, cx - g * 0.60f, cy - g * 0.20f, stroke)
            canvas.drawLine(cx - g * 0.20f, cy - g * 0.76f, cx - g * 0.20f, cy - g * 0.20f, stroke)
            canvas.drawLine(cx + g * 0.38f, cy - g * 0.72f, cx + g * 0.38f, cy + g * 0.78f, stroke)
            canvas.drawOval(RectF(cx + g * 0.16f, cy - g * 0.76f, cx + g * 0.60f, cy - g * 0.16f), fg)
        }
        MapPoiCategory.LODGING -> {
            // Bed headboard, mattress, pillow
            canvas.drawLine(cx - g * 0.80f, cy - g * 0.56f, cx - g * 0.80f, cy + g * 0.68f, stroke)
            canvas.drawLine(cx + g * 0.80f, cy - g * 0.12f, cx + g * 0.80f, cy + g * 0.68f, stroke)
            canvas.drawRect(cx - g * 0.80f, cy + g * 0.10f, cx + g * 0.80f, cy + g * 0.46f, fg)
            canvas.drawCircle(cx - g * 0.42f, cy - g * 0.18f, g * 0.22f, fg)
        }
        MapPoiCategory.TRANSIT -> {
            // Train front + rails
            canvas.drawRoundRect(RectF(cx - g * 0.62f, cy - g * 0.76f, cx + g * 0.62f, cy + g * 0.52f), g * 0.24f, g * 0.24f, fg)
            canvas.drawLine(cx - g * 0.36f, cy + g * 0.54f, cx - g * 0.62f, cy + g * 0.84f, stroke)
            canvas.drawLine(cx + g * 0.36f, cy + g * 0.54f, cx + g * 0.62f, cy + g * 0.84f, stroke)
        }
        MapPoiCategory.AIRPORT -> {
            val plane = Path().apply {
                moveTo(cx, cy - g * 0.90f)
                lineTo(cx + g * 0.18f, cy - g * 0.24f)
                lineTo(cx + g * 0.88f, cy + g * 0.18f)
                lineTo(cx + g * 0.88f, cy + g * 0.36f)
                lineTo(cx + g * 0.18f, cy + g * 0.14f)
                lineTo(cx + g * 0.14f, cy + g * 0.64f)
                lineTo(cx + g * 0.42f, cy + g * 0.82f)
                lineTo(cx - g * 0.42f, cy + g * 0.82f)
                lineTo(cx - g * 0.14f, cy + g * 0.64f)
                lineTo(cx - g * 0.18f, cy + g * 0.14f)
                lineTo(cx - g * 0.88f, cy + g * 0.36f)
                lineTo(cx - g * 0.88f, cy + g * 0.18f)
                lineTo(cx - g * 0.18f, cy - g * 0.24f)
                close()
            }
            canvas.drawPath(plane, fg)
        }
        MapPoiCategory.PORT -> {
            // Anchor
            canvas.drawCircle(cx, cy - g * 0.62f, g * 0.20f, stroke)
            canvas.drawLine(cx, cy - g * 0.42f, cx, cy + g * 0.72f, stroke)
            canvas.drawLine(cx - g * 0.46f, cy - g * 0.14f, cx + g * 0.46f, cy - g * 0.14f, stroke)
            canvas.drawArc(RectF(cx - g * 0.72f, cy + g * 0.04f, cx + g * 0.72f, cy + g * 0.78f), 15f, 150f, false, stroke)
        }
        MapPoiCategory.MOUNTAIN -> {
            val peak = Path().apply {
                moveTo(cx - g * 0.92f, cy + g * 0.68f)
                lineTo(cx - g * 0.20f, cy - g * 0.72f)
                lineTo(cx + g * 0.22f, cy + g * 0.08f)
                lineTo(cx + g * 0.48f, cy - g * 0.36f)
                lineTo(cx + g * 0.92f, cy + g * 0.68f)
                close()
            }
            canvas.drawPath(peak, fg)
        }
        MapPoiCategory.PARK -> {
            val tree = Path().apply {
                moveTo(cx, cy - g * 0.88f)
                lineTo(cx + g * 0.74f, cy + g * 0.46f)
                lineTo(cx - g * 0.74f, cy + g * 0.46f)
                close()
            }
            canvas.drawPath(tree, fg)
            canvas.drawRect(cx - g * 0.16f, cy + g * 0.44f, cx + g * 0.16f, cy + g * 0.86f, fg)
        }
        MapPoiCategory.BEACH -> {
            // Beach umbrella
            canvas.drawArc(RectF(cx - g * 0.82f, cy - g * 0.78f, cx + g * 0.82f, cy + g * 0.36f), 185f, 170f, true, fg)
            canvas.drawLine(cx, cy - g * 0.20f, cx, cy + g * 0.78f, stroke)
        }
        MapPoiCategory.RIVER, MapPoiCategory.LAKE -> {
            for (yOff in floatArrayOf(-g * 0.28f, g * 0.28f)) {
                val wave = Path().apply {
                    moveTo(cx - g * 0.78f, cy + yOff)
                    quadTo(cx - g * 0.38f, cy + yOff - g * 0.28f, cx, cy + yOff)
                    quadTo(cx + g * 0.38f, cy + yOff + g * 0.28f, cx + g * 0.78f, cy + yOff)
                }
                canvas.drawPath(wave, stroke)
            }
        }
        MapPoiCategory.PARKING -> {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = g * 1.95f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            val fm = textPaint.fontMetrics
            val baseline = cy - (fm.ascent + fm.descent) / 2f
            canvas.drawText("P", cx, baseline, textPaint)
        }
    }
}

private fun syncTrafficLayers(
    style: Style,
    isInPipMode: Boolean,
    trafficSnapshot: TrafficSnapshot
) {
    val jamsFc = if (!isInPipMode && trafficSnapshot.jams.isNotEmpty()) {
        TrafficDataEngine.buildJamsGeoJson(trafficSnapshot.jams)
    } else FeatureCollection.fromFeatures(emptyList())

    val jamsSrc = style.getSourceAs<GeoJsonSource>(TRAFFIC_JAMS_SOURCE_ID)
    if (jamsSrc != null) {
        jamsSrc.setGeoJson(jamsFc)
    } else {
        style.addSource(GeoJsonSource(TRAFFIC_JAMS_SOURCE_ID, jamsFc))
        val jamsLayer = LineLayer(TRAFFIC_JAMS_LAYER_ID, TRAFFIC_JAMS_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(Expression.toColor(Expression.get("color"))),
            PropertyFactory.lineWidth(4.5f),
            PropertyFactory.lineOpacity(0.90f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
        val anchorId = listOf(
            NAV_ROUTE_CASING_LAYER_ID,
            CUSTOM_PINS_LAYER_ID,
            PINS_LAYER_ID,
            GPS_HALO_LAYER_ID
        ).firstOrNull { style.getLayer(it) != null }
        if (anchorId != null) {
            style.addLayerBelow(jamsLayer, anchorId)
        } else {
            style.addLayer(jamsLayer)
        }
    }

    val alertsFc = if (!isInPipMode && trafficSnapshot.alerts.isNotEmpty()) {
        TrafficDataEngine.buildAlertsGeoJson(trafficSnapshot.alerts)
    } else FeatureCollection.fromFeatures(emptyList())

    val alertsSrc = style.getSourceAs<GeoJsonSource>(TRAFFIC_ALERTS_SOURCE_ID)
    if (alertsSrc != null) {
        alertsSrc.setGeoJson(alertsFc)
    } else {
        style.addSource(GeoJsonSource(TRAFFIC_ALERTS_SOURCE_ID, alertsFc))
        val alertsLayer = CircleLayer(TRAFFIC_ALERTS_LAYER_ID, TRAFFIC_ALERTS_SOURCE_ID).withProperties(
            PropertyFactory.circleColor(Expression.toColor(Expression.get("color"))),
            PropertyFactory.circleRadius(6.5f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(1.8f),
            PropertyFactory.circleOpacity(0.95f)
        )
        val anchorId = listOf(
            NAV_DEST_LAYER_ID,
            CUSTOM_PINS_LAYER_ID,
            PINS_LAYER_ID,
            GPS_HALO_LAYER_ID
        ).firstOrNull { style.getLayer(it) != null }
        if (anchorId != null) {
            style.addLayerBelow(alertsLayer, anchorId)
        } else {
            style.addLayer(alertsLayer)
        }
    }
}

private fun pointAtRouteFraction(
    points: List<Pair<Double, Double>>,
    fraction: Double
): Pair<Double, Double> {
    if (points.isEmpty()) return 0.0 to 0.0
    if (points.size == 1) return points.first()
    val clamped = fraction.coerceIn(0.05, 0.95)
    val cumDist = DoubleArray(points.size)
    var total = 0.0
    for (i in 1 until points.size) {
        val (lat1, lon1) = points[i - 1]
        val (lat2, lon2) = points[i]
        total += GeoMath.haversineKm(lat1, lon1, lat2, lon2)
        cumDist[i] = total
    }
    if (total <= 1e-6) {
        val idx = ((points.size - 1) * clamped).toInt().coerceIn(0, points.lastIndex)
        return points[idx]
    }
    val targetDist = total * clamped
    for (i in 1 until points.size) {
        if (cumDist[i] >= targetDist) {
            val prevDist = cumDist[i - 1]
            val segLen = (cumDist[i] - prevDist).coerceAtLeast(1e-9)
            val t = ((targetDist - prevDist) / segLen).coerceIn(0.0, 1.0)
            val (lat1, lon1) = points[i - 1]
            val (lat2, lon2) = points[i]
            return (lat1 + (lat2 - lat1) * t) to (lon1 + (lon2 - lon1) * t)
        }
    }
    return points[points.size / 2]
}

private fun pickDistinctRouteEtaPoint(
    points: List<Pair<Double, Double>>,
    otherRoutes: List<List<Pair<Double, Double>>>,
    routeIndex: Int,
    totalRoutes: Int
): Pair<Double, Double> {
    if (points.isEmpty()) return 0.0 to 0.0
    if (points.size == 1 || totalRoutes <= 1 || otherRoutes.isEmpty()) {
        return pointAtRouteFraction(points, 0.50)
    }

    val candidateFractions = when (routeIndex % 3) {
        0 -> doubleArrayOf(0.50, 0.40, 0.62, 0.30, 0.72)
        1 -> doubleArrayOf(0.36, 0.66, 0.25, 0.76, 0.50)
        else -> doubleArrayOf(0.68, 0.28, 0.78, 0.20, 0.46)
    }

    // Sample points along alternate routes for fast separation scoring
    val otherSamples = ArrayList<Pair<Double, Double>>()
    for (other in otherRoutes) {
        if (other.isEmpty()) continue
        val step = (other.size / 40).coerceAtLeast(1)
        var i = 0
        while (i < other.size) {
            otherSamples.add(other[i])
            i += step
        }
        otherSamples.add(other.last())
    }

    if (otherSamples.isEmpty()) {
        return pointAtRouteFraction(points, candidateFractions.first())
    }

    var bestPt = pointAtRouteFraction(points, candidateFractions.first())
    var bestMinDistKm = -1.0
    for (frac in candidateFractions) {
        val pt = pointAtRouteFraction(points, frac)
        var minDist = Double.MAX_VALUE
        for (o in otherSamples) {
            val d = GeoMath.haversineKm(pt.first, pt.second, o.first, o.second)
            if (d < minDist) minDist = d
        }
        if (minDist > bestMinDistKm) {
            bestMinDistKm = minDist
            bestPt = pt
        }
    }
    return bestPt
}

private fun createRouteEtaBadgeBitmap(
    label: String,
    isSelected: Boolean,
    isNoRoad: Boolean,
    density: Float
): Bitmap {
    val safeDensity = density.coerceIn(1f, 4f)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 11.5f * safeDensity
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val textWidth = textPaint.measureText(label)
    val fm = textPaint.fontMetrics
    val textHeight = fm.descent - fm.ascent

    val hPad = 9f * safeDensity
    val vPad = 4.5f * safeDensity
    val strokePx = 1.6f * safeDensity
    val shadowPad = 2f * safeDensity

    val pillW = textWidth + hPad * 2f
    val pillH = textHeight + vPad * 2f
    val bmpW = (pillW + (strokePx + shadowPad) * 2f).toInt().coerceAtLeast(32)
    val bmpH = (pillH + (strokePx + shadowPad) * 2f).toInt().coerceAtLeast(20)

    val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val rect = RectF(
        strokePx + shadowPad,
        strokePx + shadowPad,
        bmpW - strokePx - shadowPad,
        bmpH - strokePx - shadowPad
    )
    val radius = rect.height() / 2f

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(115, 2, 6, 23)
        style = Paint.Style.FILL
    }
    val shadowRect = RectF(rect).apply { offset(0f, 1.2f * safeDensity) }
    canvas.drawRoundRect(shadowRect, radius, radius, shadowPaint)

    val bgColor = when {
        isNoRoad -> Color.parseColor("#0C4A6E")
        isSelected -> Color.parseColor("#14532D")
        else -> Color.parseColor("#1E293B")
    }
    val borderColor = when {
        isNoRoad -> Color.parseColor("#38BDF8")
        isSelected -> Color.parseColor("#4ADE80")
        else -> Color.parseColor("#60A5FA")
    }

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgColor
        style = Paint.Style.FILL
    }
    canvas.drawRoundRect(rect, radius, radius, fillPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = strokePx
    }
    canvas.drawRoundRect(rect, radius, radius, borderPaint)

    val textCenterY = rect.centerY() - (fm.ascent + fm.descent) / 2f
    canvas.drawText(label, rect.centerX(), textCenterY, textPaint)
    return bmp
}



