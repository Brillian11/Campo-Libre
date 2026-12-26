package com.example.core

import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.geometry.LatLngBounds
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Persisted user-defined raster XYZ tile source (e.g., CyclOSM, OpenSeaMap, local tile server).
 */
data class CustomTileLayer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val urlTemplate: String,
    val attribution: String = "",
    val maxZoom: Int = 18,
    val createdAtMs: Long = System.currentTimeMillis()
)

object MapStyleFactory {
    // Public Esri World Imagery uses {z}/{y}/{x} order (row before column).
    const val ESRI_SATELLITE_TILE_URL =
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"

    const val ESRI_SATELLITE_ATTRIBUTION =
        "Tiles © Esri — Source: Esri, USGS, Maxar, Earthstar Geographics, GIS User Community"

    val quickPresets: List<CustomTileLayer> = listOf(
        CustomTileLayer(
            id = "preset_osm_standard",
            name = "OSM Standard",
            urlTemplate = "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png",
            attribution = "© OpenStreetMap contributors",
            maxZoom = 19
        ),
        CustomTileLayer(
            id = "preset_cyclosm",
            name = "CyclOSM",
            urlTemplate = "https://{s}.tile-cyclosm.openstreetmap.fr/cyclosm/{z}/{x}/{y}.png",
            attribution = "© CyclOSM · OpenStreetMap contributors",
            maxZoom = 18
        ),
        CustomTileLayer(
            id = "preset_carto_voyager",
            name = "Voyager Light",
            urlTemplate = "https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png",
            attribution = "© CARTO · OpenStreetMap contributors",
            maxZoom = 19
        )
    )

    fun validateUrlTemplate(raw: String): String? {
        val url = raw.trim()
        if (url.isEmpty()) return "Enter a tile URL template."
        if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) {
            return "URL must start with https:// or http://"
        }
        val hasZ = url.contains("{z}")
        val hasX = url.contains("{x}")
        val hasY = url.contains("{y}")
        if (!hasZ || !hasX || !hasY) {
            return "URL must contain {z}, {x}, and {y} placeholders."
        }
        return null
    }

    fun expandTileUrls(template: String): List<String> {
        val clean = template.trim()
        return if (clean.contains("{s}")) {
            listOf("a", "b", "c").map { sub -> clean.replace("{s}", sub) }
        } else {
            listOf(clean)
        }
    }

    fun buildRasterStyleJson(
        name: String,
        tiles: List<String>,
        attribution: String,
        maxZoom: Int,
        tileSize: Int = 256
    ): String {
        val clampedZoom = maxZoom.coerceIn(10, 20)
        val sourceObj = JSONObject()
            .put("type", "raster")
            .put("tiles", JSONArray(tiles))
            .put("tileSize", tileSize)
            .put("minzoom", 0)
            .put("maxzoom", clampedZoom)
            .put("attribution", attribution.ifBlank { "Custom XYZ tile layer" })

        val layerObj = JSONObject()
            .put("id", "nomad-raster-layer")
            .put("type", "raster")
            .put("source", "nomad-raster-source")
            .put("minzoom", 0)
            .put("maxzoom", (clampedZoom + 2).coerceAtMost(22))

        return JSONObject()
            .put("version", 8)
            .put("name", name)
            .put("glyphs", "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf")
            .put("sources", JSONObject().put("nomad-raster-source", sourceObj))
            .put("layers", JSONArray().put(layerObj))
            .toString()
    }

    fun buildSatelliteStyleJson(): String = buildRasterStyleJson(
        name = "Esri World Imagery",
        tiles = listOf(ESRI_SATELLITE_TILE_URL),
        attribution = ESRI_SATELLITE_ATTRIBUTION,
        maxZoom = 19
    )

    fun liveSatDateIso(daysAgo: Int): String {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.add(java.util.Calendar.DAY_OF_YEAR, -daysAgo.coerceIn(0, 14))
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return fmt.format(cal.time)
    }

    fun liveSatShortLabel(daysAgo: Int): String {
        val d = daysAgo.coerceIn(0, 14)
        if (d == 0) return "Today"
        if (d == 1) return "Yesterday"
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.add(java.util.Calendar.DAY_OF_YEAR, -d)
        val fmt = java.text.SimpleDateFormat("MMM d", Locale.US)
        fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return fmt.format(cal.time)
    }

    fun liveSatDayNumber(daysAgo: Int): String {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.add(java.util.Calendar.DAY_OF_YEAR, -daysAgo.coerceIn(0, 14))
        return cal.get(java.util.Calendar.DAY_OF_MONTH).toString()
    }

    fun liveSatMonthShort(daysAgo: Int): String {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.add(java.util.Calendar.DAY_OF_YEAR, -daysAgo.coerceIn(0, 14))
        val fmt = java.text.SimpleDateFormat("MMM", Locale.US)
        fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return fmt.format(cal.time).uppercase(Locale.US)
    }

    fun liveSatTileUrl(daysAgo: Int): String {
        val date = liveSatDateIso(daysAgo)
        return "https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/" +
            "VIIRS_SNPP_CorrectedReflectance_TrueColor/default/$date/" +
            "GoogleMapsCompatible_Level9/{z}/{y}/{x}.jpg"
    }

    /**
     * Real NASA GIBS satellite tile URL for a specific date (used for thumbnail previews).
     */
    fun liveSatPreviewTileUrl(daysAgo: Int, z: Int = 2, x: Int = 1, y: Int = 1): String {
        val date = liveSatDateIso(daysAgo)
        return "https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/" +
            "VIIRS_SNPP_CorrectedReflectance_TrueColor/default/$date/" +
            "GoogleMapsCompatible_Level9/$z/$y/$x.jpg"
    }

    fun buildLiveSatStyleJson(daysAgo: Int): String {
        val date = liveSatDateIso(daysAgo)
        val baseEsri = JSONObject()
            .put("type", "raster")
            .put("tiles", JSONArray(listOf(ESRI_SATELLITE_TILE_URL)))
            .put("tileSize", 256)
            .put("minzoom", 0)
            .put("maxzoom", 19)
            .put("attribution", ESRI_SATELLITE_ATTRIBUTION)

        val gibsSource = JSONObject()
            .put("type", "raster")
            .put("tiles", JSONArray(listOf(liveSatTileUrl(daysAgo))))
            .put("tileSize", 256)
            .put("minzoom", 0)
            .put("maxzoom", 9)
            .put("attribution", "Imagery © NASA EOSDIS GIBS (VIIRS $date)")

        val layers = JSONArray()
            .put(
                JSONObject()
                    .put("id", "live-sat-bg")
                    .put("type", "background")
                    .put("paint", JSONObject().put("background-color", "#08121E"))
            )
            .put(
                JSONObject()
                    .put("id", "live-sat-esri-underlay")
                    .put("type", "raster")
                    .put("source", "esri-underlay")
                    .put("minzoom", 0)
                    .put("maxzoom", 21)
            )
            .put(
                JSONObject()
                    .put("id", "live-sat-gibs-layer")
                    .put("type", "raster")
                    .put("source", "gibs-live")
                    .put("minzoom", 0)
                    .put("maxzoom", 21)
                    .put("paint", JSONObject().put("raster-opacity", 0.96))
            )

        return JSONObject()
            .put("version", 8)
            .put("name", "NASA Live Satellite ($date)")
            .put("glyphs", "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf")
            .put(
                "sources",
                JSONObject()
                    .put("esri-underlay", baseEsri)
                    .put("gibs-live", gibsSource)
            )
            .put("layers", layers)
            .toString()
    }

    fun buildTerrain3dStyleJson(): String {
        val satSource = JSONObject()
            .put("type", "raster")
            .put("tiles", JSONArray(listOf(ESRI_SATELLITE_TILE_URL)))
            .put("tileSize", 256)
            .put("minzoom", 0)
            .put("maxzoom", 19)
            .put("attribution", ESRI_SATELLITE_ATTRIBUTION)

        val demSource = JSONObject()
            .put("type", "raster-dem")
            .put(
                "tiles",
                JSONArray(listOf("https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png"))
            )
            .put("encoding", "terrarium")
            .put("tileSize", 256)
            .put("minzoom", 0)
            .put("maxzoom", 15)
            .put("attribution", "Elevation © Mapzen / AWS Open Data Terrarium")

        val layers = JSONArray()
            .put(
                JSONObject()
                    .put("id", "terrain-3d-base")
                    .put("type", "raster")
                    .put("source", "esri-sat-3d")
                    .put("minzoom", 0)
                    .put("maxzoom", 21)
            )
            .put(
                JSONObject()
                    .put("id", "terrain-3d-hillshade")
                    .put("type", "hillshade")
                    .put("source", "aws-terrarium-dem")
                    .put("minzoom", 0)
                    .put("maxzoom", 18)
                    .put(
                        "paint",
                        JSONObject()
                            .put("hillshade-exaggeration", 0.72)
                            .put("hillshade-shadow-color", "#0F172A")
                            .put("hillshade-highlight-color", "#FFF7ED")
                            .put("hillshade-accent-color", "#334155")
                    )
            )

        return JSONObject()
            .put("version", 8)
            .put("name", "3D Terrain")
            .put("glyphs", "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf")
            .put(
                "sources",
                JSONObject()
                    .put("esri-sat-3d", satSource)
                    .put("aws-terrarium-dem", demSource)
            )
            .put("layers", layers)
            .toString()
    }

    fun buildCyclingStyleJson(): String = buildRasterStyleJson(
        name = "CyclOSM Trails",
        tiles = expandTileUrls("https://{s}.tile-cyclosm.openstreetmap.fr/cyclosm/{z}/{x}/{y}.png"),
        attribution = "© CyclOSM · OpenStreetMap contributors",
        maxZoom = 18
    )

    fun buildNauticalStyleJson(): String {
        val oceanSource = JSONObject()
            .put("type", "raster")
            .put(
                "tiles",
                JSONArray(listOf("https://server.arcgisonline.com/ArcGIS/rest/services/Ocean/World_Ocean_Base/MapServer/tile/{z}/{y}/{x}"))
            )
            .put("tileSize", 256)
            .put("minzoom", 0)
            .put("maxzoom", 13)
            .put("attribution", "Tiles © Esri Ocean Basemap")

        val seamarkSource = JSONObject()
            .put("type", "raster")
            .put(
                "tiles",
                JSONArray(listOf("https://tiles.openseamap.org/seamark/{z}/{x}/{y}.png"))
            )
            .put("tileSize", 256)
            .put("minzoom", 0)
            .put("maxzoom", 18)
            .put("attribution", "Seamarks © OpenSeaMap")

        val layers = JSONArray()
            .put(
                JSONObject()
                    .put("id", "nautical-ocean-layer")
                    .put("type", "raster")
                    .put("source", "esri-ocean")
                    .put("minzoom", 0)
                    .put("maxzoom", 21)
            )
            .put(
                JSONObject()
                    .put("id", "nautical-seamark-layer")
                    .put("type", "raster")
                    .put("source", "openseamap")
                    .put("minzoom", 0)
                    .put("maxzoom", 21)
            )

        return JSONObject()
            .put("version", 8)
            .put("name", "Marine & Nautical")
            .put("glyphs", "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf")
            .put(
                "sources",
                JSONObject()
                    .put("esri-ocean", oceanSource)
                    .put("openseamap", seamarkSource)
            )
            .put("layers", layers)
            .toString()
    }

    fun buildNightLightsStyleJson(): String {
        val blackMarble = JSONObject()
            .put("type", "raster")
            .put(
                "tiles",
                JSONArray(
                    listOf(
                        "https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/" +
                            "VIIRS_Black_Marble/default/2016-01-01/GoogleMapsCompatible_Level8/{z}/{y}/{x}.png"
                    )
                )
            )
            .put("tileSize", 256)
            .put("minzoom", 0)
            .put("maxzoom", 8)
            .put("attribution", "Night Lights © NASA Earth Observatory / GIBS")

        val layers = JSONArray()
            .put(
                JSONObject()
                    .put("id", "night-lights-bg")
                    .put("type", "background")
                    .put("paint", JSONObject().put("background-color", "#020617"))
            )
            .put(
                JSONObject()
                    .put("id", "night-lights-layer")
                    .put("type", "raster")
                    .put("source", "nasa-black-marble")
                    .put("minzoom", 0)
                    .put("maxzoom", 20)
            )

        return JSONObject()
            .put("version", 8)
            .put("name", "Night Lights")
            .put("glyphs", "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf")
            .put("sources", JSONObject().put("nasa-black-marble", blackMarble))
            .put("layers", layers)
            .toString()
    }

    fun buildCustomStyleJson(layer: CustomTileLayer): String = buildRasterStyleJson(
        name = layer.name,
        tiles = expandTileUrls(layer.urlTemplate),
        attribution = layer.attribution,
        maxZoom = layer.maxZoom
    )

    fun serializeCustomLayers(layers: List<CustomTileLayer>): String {
        val arr = JSONArray()
        layers.forEach { layer ->
            arr.put(
                JSONObject()
                    .put("id", layer.id)
                    .put("name", layer.name)
                    .put("urlTemplate", layer.urlTemplate)
                    .put("attribution", layer.attribution)
                    .put("maxZoom", layer.maxZoom.coerceIn(10, 20))
                    .put("createdAtMs", layer.createdAtMs)
            )
        }
        return arr.toString()
    }

    fun deserializeCustomLayers(raw: String?): List<CustomTileLayer> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name").trim()
                    val url = o.optString("urlTemplate").trim()
                    if (name.isEmpty() || url.isEmpty()) continue
                    add(
                        CustomTileLayer(
                            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                            name = name,
                            urlTemplate = url,
                            attribution = o.optString("attribution"),
                            maxZoom = o.optInt("maxZoom", 18).coerceIn(10, 20),
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Shared live navigation telemetry used by the Full HUD, compact PiP overlay,
 * and lockscreen ongoing notification.
 */
data class LiveNavigationSnapshot(
    val isActive: Boolean = false,
    val isFollowTrack: Boolean = false,
    val targetName: String = "",
    val instruction: String = "",
    val streetName: String = "",
    val directionKey: String = "straight",
    val nextTurnDistanceKm: Double = 0.0,
    val remainingDistanceKm: Double = 0.0,
    val etaText: String = "",
    val progressFraction: Float = 0f,
    val crossTrackMeters: Double = 0.0,
    val isOffRoute: Boolean = false,
    val isRerouting: Boolean = false,
    val hasArrived: Boolean = false,
    val voiceEnabled: Boolean = true,
    val isRecording: Boolean = false,
    val isRecordingPaused: Boolean = false
)

/**
 * Active GPX/saved track reference for Follow-Track navigation mode.
 */
data class FollowTrackTarget(
    val trackId: Long,
    val name: String,
    val points: List<Pair<Double, Double>>,
    val elevationGainM: Int = 0,
    val isReversed: Boolean = false
) {
    val activePoints: List<Pair<Double, Double>>
        get() = if (isReversed) points.asReversed() else points
}

data class TrackProgressSnapshot(
    val snappedLat: Double,
    val snappedLon: Double,
    val closestSegmentIndex: Int,
    val crossTrackMeters: Double,
    val isOffTrack: Boolean,
    val completedKm: Double,
    val remainingKm: Double,
    val totalKm: Double,
    val progressFraction: Float,
    val lookaheadBearingDeg: Double,
    val lookaheadDistanceM: Double,
    val rejoinBearingDeg: Double,
    val hasArrived: Boolean
)

/**
 * Fast, zero-network geometric snapper for GPX tracks and polyline routes.
 * Uses local equirectangular projection with forward-biased monotonic cursor tracking
 * so out-and-back or crossing trails don't jump backward unexpectedly.
 */
object TrackFollowerEngine {
    const val OFF_TRACK_THRESHOLD_M = 40.0
    const val ARRIVAL_THRESHOLD_M = 35.0
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun offRouteThresholdMeters(profile: RouteProfile): Double = when (profile) {
        RouteProfile.WALK -> 40.0
        RouteProfile.BIKE -> 60.0
        RouteProfile.DRIVE -> 100.0
    }

    fun buildCumulativeDistancesKm(points: List<Pair<Double, Double>>): DoubleArray {
        if (points.isEmpty()) return DoubleArray(0)
        val out = DoubleArray(points.size)
        for (i in 1 until points.size) {
            out[i] = out[i - 1] + GeoMath.haversineKm(
                points[i - 1].first, points[i - 1].second,
                points[i].first, points[i].second
            )
        }
        return out
    }

    fun evaluate(
        userLat: Double,
        userLon: Double,
        points: List<Pair<Double, Double>>,
        cumulativeKm: DoubleArray,
        previousSegmentIndex: Int,
        offTrackThresholdM: Double = OFF_TRACK_THRESHOLD_M
    ): TrackProgressSnapshot? {
        if (points.size < 2 || cumulativeKm.size != points.size) return null
        val totalKm = cumulativeKm.last().coerceAtLeast(0.001)
        val maxSeg = points.lastIndex - 1

        // Prefer searching near/ahead of the previous segment first to keep progress smooth on loops.
        val windowStart = (previousSegmentIndex - 3).coerceIn(0, maxSeg)
        val windowEnd = (previousSegmentIndex + 35).coerceIn(windowStart, maxSeg)

        var bestSeg = windowStart
        var bestT = 0.0
        var bestDistM = Double.MAX_VALUE
        var bestLat = points[windowStart].first
        var bestLon = points[windowStart].second

        for (i in windowStart..windowEnd) {
            val proj = projectOntoSegment(userLat, userLon, points[i], points[i + 1])
            if (proj.distMeters < bestDistM) {
                bestDistM = proj.distMeters
                bestSeg = i
                bestT = proj.t
                bestLat = proj.lat
                bestLon = proj.lon
            }
        }

        // If user is far from the local window (e.g., started mid-track or rejoined elsewhere), scan full track.
        if (bestDistM > offTrackThresholdM * 2.5) {
            for (i in 0..maxSeg) {
                val proj = projectOntoSegment(userLat, userLon, points[i], points[i + 1])
                if (proj.distMeters < bestDistM) {
                    bestDistM = proj.distMeters
                    bestSeg = i
                    bestT = proj.t
                    bestLat = proj.lat
                    bestLon = proj.lon
                }
            }
        }

        val segLenKm = (cumulativeKm[bestSeg + 1] - cumulativeKm[bestSeg]).coerceAtLeast(0.0)
        val completedKm = (cumulativeKm[bestSeg] + segLenKm * bestT).coerceIn(0.0, totalKm)
        val remainingKm = (totalKm - completedKm).coerceAtLeast(0.0)
        val progress = (completedKm / totalKm).toFloat().coerceIn(0f, 1f)

        // Pick a lookahead point ~60 m ahead along the polyline for smooth compass/arrow guidance.
        val targetDistKm = (completedKm + 0.060).coerceAtMost(totalKm)
        var lookIdx = bestSeg + 1
        while (lookIdx < points.lastIndex && cumulativeKm[lookIdx] < targetDistKm) {
            lookIdx++
        }
        val lookPoint = points[lookIdx.coerceIn(0, points.lastIndex)]
        val lookBearing = GeoMath.bearingDegrees(userLat, userLon, lookPoint.first, lookPoint.second)
        val lookDistM = GeoMath.haversineKm(userLat, userLon, lookPoint.first, lookPoint.second) * 1000.0
        val rejoinBearing = GeoMath.bearingDegrees(userLat, userLon, bestLat, bestLon)

        val distToEndM = GeoMath.haversineKm(
            userLat, userLon, points.last().first, points.last().second
        ) * 1000.0
        val hasArrived = distToEndM <= ARRIVAL_THRESHOLD_M && progress >= 0.85f

        return TrackProgressSnapshot(
            snappedLat = bestLat,
            snappedLon = bestLon,
            closestSegmentIndex = bestSeg,
            crossTrackMeters = bestDistM,
            isOffTrack = bestDistM > offTrackThresholdM && !hasArrived,
            completedKm = completedKm,
            remainingKm = remainingKm,
            totalKm = totalKm,
            progressFraction = if (hasArrived) 1f else progress,
            lookaheadBearingDeg = lookBearing,
            lookaheadDistanceM = lookDistM,
            rejoinBearingDeg = rejoinBearing,
            hasArrived = hasArrived
        )
    }

    /**
     * Splits a polyline at the snapped progress point into (completed, remaining) lists.
     */
    fun splitPolyline(
        points: List<Pair<Double, Double>>,
        snapshot: TrackProgressSnapshot
    ): Pair<List<Pair<Double, Double>>, List<Pair<Double, Double>>> {
        if (points.size < 2) return emptyList<Pair<Double, Double>>() to points
        val seg = snapshot.closestSegmentIndex.coerceIn(0, points.lastIndex - 1)
        val snap = snapshot.snappedLat to snapshot.snappedLon
        val completed = buildList {
            for (i in 0..seg) add(points[i])
            add(snap)
        }
        val remaining = buildList {
            add(snap)
            for (i in (seg + 1)..points.lastIndex) add(points[i])
        }
        return completed to remaining
    }

    fun nearestDistanceToPolylineMeters(
        userLat: Double,
        userLon: Double,
        points: List<Pair<Double, Double>>
    ): Double {
        if (points.size < 2) return 0.0
        var minDist = Double.MAX_VALUE
        for (i in 0 until points.lastIndex) {
            val p = projectOntoSegment(userLat, userLon, points[i], points[i + 1])
            if (p.distMeters < minDist) minDist = p.distMeters
        }
        return if (minDist == Double.MAX_VALUE) 0.0 else minDist
    }

    private data class SegmentProjection(
        val lat: Double,
        val lon: Double,
        val t: Double,
        val distMeters: Double
    )

    private fun projectOntoSegment(
        pLat: Double,
        pLon: Double,
        a: Pair<Double, Double>,
        b: Pair<Double, Double>
    ): SegmentProjection {
        val refLatRad = Math.toRadians((a.first + b.first) * 0.5)
        val cosLat = cos(refLatRad).coerceAtLeast(0.01)
        val mPerDegLat = Math.toRadians(1.0) * EARTH_RADIUS_M
        val mPerDegLon = mPerDegLat * cosLat

        val ax = 0.0
        val ay = 0.0
        val bx = (b.second - a.second) * mPerDegLon
        val by = (b.first - a.first) * mPerDegLat
        val px = (pLon - a.second) * mPerDegLon
        val py = (pLat - a.first) * mPerDegLat

        val lenSq = bx * bx + by * by
        val t = if (lenSq < 1e-6) 0.0 else ((px * bx + py * by) / lenSq).coerceIn(0.0, 1.0)
        val cx = ax + bx * t
        val cy = ay + by * t
        val dx = px - cx
        val dy = py - cy
        val distM = kotlin.math.sqrt(dx * dx + dy * dy)
        val snapLat = a.first + (b.first - a.first) * t
        val snapLon = a.second + (b.second - a.second) * t
        return SegmentProjection(snapLat, snapLon, t, distM)
    }
}

/**
 * Generates deduplicated, concise spoken cues for turn-by-turn and follow-track navigation.
 */
object NavVoiceCueScheduler {
    data class Cue(
        val key: String,
        val text: String,
        val urgent: Boolean = false
    )

    fun formatSpokenDistance(distanceKm: Double, unit: MeasurementUnit): String {
        return when (unit) {
            MeasurementUnit.METRIC -> {
                val meters = (distanceKm * 1000.0).roundToInt()
                when {
                    meters >= 1000 -> String.format(Locale.US, "%.1f kilometers", distanceKm)
                    meters >= 100 -> "${(meters / 50) * 50} meters"
                    meters >= 30 -> "${(meters / 10) * 10} meters"
                    else -> "now"
                }
            }
            MeasurementUnit.IMPERIAL -> {
                val feet = (distanceKm * 3280.84).roundToInt()
                val miles = distanceKm * 0.621371
                when {
                    miles >= 0.35 -> String.format(Locale.US, "%.1f miles", miles)
                    feet >= 150 -> "${(feet / 50) * 50} feet"
                    else -> "now"
                }
            }
        }
    }

    fun evaluateManeuverCue(
        maneuver: RouteManeuver,
        distanceKm: Double,
        profile: RouteProfile,
        unit: MeasurementUnit
    ): Cue? {
        val meters = distanceKm * 1000.0
        val preAlertM = if (profile == RouteProfile.DRIVE) 400.0 else 180.0
        val turnAlertM = if (profile == RouteProfile.DRIVE) 75.0 else 45.0
        val band = when {
            maneuver.directionKey == "arrive" && meters <= 45.0 -> "arrive"
            meters <= turnAlertM -> "now"
            meters <= preAlertM -> "pre"
            else -> return null
        }
        val key = "m_${maneuver.beginShapeIndex}_$band"
        val spoken = when (band) {
            "arrive" -> "You have arrived at your destination."
            "now" -> maneuver.instruction
            else -> "In ${formatSpokenDistance(distanceKm, unit)}, ${maneuver.instruction}"
        }
        return Cue(key = key, text = spoken, urgent = band == "now" || band == "arrive")
    }

    fun evaluateOffRouteCue(
        crossTrackMeters: Double,
        rejoinBearingDeg: Double?,
        isFollowTrack: Boolean,
        unit: MeasurementUnit
    ): Cue {
        val distText = formatSpokenDistance(crossTrackMeters / 1000.0, unit)
        val dir = rejoinBearingDeg?.let { " Head ${GeoMath.cardinal(it)} to rejoin." } ?: ""
        val label = if (isFollowTrack) "Off trail" else "Off route"
        return Cue(
            key = "off_route_${(System.currentTimeMillis() / 20_000L)}",
            text = "$label, $distText away.$dir",
            urgent = true
        )
    }

    fun evaluateTrackMilestoneCue(progressFraction: Float, trackName: String): Cue? {
        val pct = (progressFraction * 100f).toInt()
        val milestone = when {
            pct >= 75 -> 75
            pct >= 50 -> 50
            pct >= 25 -> 25
            else -> return null
        }
        return Cue(
            key = "track_milestone_$milestone",
            text = "$milestone percent complete on $trackName.",
            urgent = false
        )
    }
}

/**
 * Pure GeoJSON builder for rendering dashed borders, subtle fill, and corner labels
 * around already-downloaded MapLibre offline map regions.
 */
data class OfflineRegionBorderItem(
    val id: Long,
    val name: String,
    val bounds: LatLngBounds,
    val minZoom: Int,
    val maxZoom: Int,
    val isComplete: Boolean,
    val sizeLabel: String
)

object OfflineBorderGeoJsonBuilder {
    fun buildPolygonsGeoJson(items: List<OfflineRegionBorderItem>): String {
        val features = JSONArray()
        items.forEach { item ->
            val b = item.bounds
            val west = b.longitudeWest
            val east = b.longitudeEast
            val south = b.latitudeSouth
            val north = b.latitudeNorth
            if (abs(east - west) < 1e-6 && abs(north - south) < 1e-6) return@forEach

            val ring = JSONArray()
                .put(JSONArray().put(west).put(south))
                .put(JSONArray().put(east).put(south))
                .put(JSONArray().put(east).put(north))
                .put(JSONArray().put(west).put(north))
                .put(JSONArray().put(west).put(south))

            val props = JSONObject()
                .put("id", item.id)
                .put("name", item.name)
                .put("complete", item.isComplete)
                .put("zoomLabel", "Z${item.minZoom}–${item.maxZoom}")

            features.put(
                JSONObject()
                    .put("type", "Feature")
                    .put("properties", props)
                    .put(
                        "geometry",
                        JSONObject()
                            .put("type", "Polygon")
                            .put("coordinates", JSONArray().put(ring))
                    )
            )
        }
        return JSONObject()
            .put("type", "FeatureCollection")
            .put("features", features)
            .toString()
    }

    fun buildLabelsGeoJson(items: List<OfflineRegionBorderItem>): String {
        val features = JSONArray()
        items.forEach { item ->
            val b = item.bounds
            val centerLon = (b.longitudeWest + b.longitudeEast) * 0.5
            val topLat = b.latitudeNorth
            val label = buildString {
                append(item.name.take(24))
                append(" · Z${item.minZoom}–${item.maxZoom}")
                if (item.sizeLabel.isNotBlank() && !item.sizeLabel.contains("pending", true)) {
                    append(" · ${item.sizeLabel}")
                }
            }
            features.put(
                JSONObject()
                    .put("type", "Feature")
                    .put(
                        "properties",
                        JSONObject()
                            .put("label", label)
                            .put("complete", item.isComplete)
                    )
                    .put(
                        "geometry",
                        JSONObject()
                            .put("type", "Point")
                            .put("coordinates", JSONArray().put(centerLon).put(topLat))
                    )
            )
        }
        return JSONObject()
            .put("type", "FeatureCollection")
            .put("features", features)
            .toString()
    }
}
