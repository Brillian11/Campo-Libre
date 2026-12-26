package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Thrown when the routing server responds normally but no drivable/walkable/bikeable
 * land path exists between the origin and destination (e.g., across an ocean or remote island).
 */
class NoRoadRouteException(message: String) : Exception(message)

/**
 * Zero-API-key OpenStreetMap road & trail router.
 * Primary: Valhalla (supports fastest road `auto`, trails/footways `pedestrian`, and `bicycle`).
 * Fallback: OSRM public server (`driving`) for road routing if Valhalla is unavailable.
 */
object RoadRouter {
    private const val VALHALLA_URL = "https://valhalla1.openstreetmap.de/route"
    private const val OSRM_BASE_URL = "https://router.project-osrm.org/route/v1"
    private const val USER_AGENT = "CampoLibre/1.0 (Android Offline Field Companion)"

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun computeRoute(
        originLat: Double,
        originLon: Double,
        destLat: Double,
        destLon: Double,
        profile: RouteProfile
    ): Result<ComputedRoute> = computeRoutes(originLat, originLon, destLat, destLon, profile)
        .map { it.first() }

    suspend fun computeRoutes(
        originLat: Double,
        originLon: Double,
        destLat: Double,
        destLon: Double,
        profile: RouteProfile
    ): Result<List<ComputedRoute>> = withContext(Dispatchers.IO) {
        val valhallaResult = fetchValhallaRoutes(originLat, originLon, destLat, destLon, profile)
        if (valhallaResult.isSuccess) return@withContext valhallaResult

        if (profile == RouteProfile.DRIVE) {
            val osrmResult = fetchOsrmDrivingRoutes(originLat, originLon, destLat, destLon)
            if (osrmResult.isSuccess) return@withContext osrmResult
            if (osrmResult.exceptionOrNull() is NoRoadRouteException) return@withContext osrmResult
            if (valhallaResult.exceptionOrNull() is NoRoadRouteException) return@withContext valhallaResult
        }

        valhallaResult
    }

    private fun fetchValhallaRoutes(
        originLat: Double,
        originLon: Double,
        destLat: Double,
        destLon: Double,
        profile: RouteProfile
    ): Result<List<ComputedRoute>> = runCatching {
        val payload = JSONObject()
            .put(
                "locations",
                JSONArray()
                    .put(JSONObject().put("lat", originLat).put("lon", originLon))
                    .put(JSONObject().put("lat", destLat).put("lon", destLon))
            )
            .put("costing", profile.valhallaCosting)
            .put("alternates", 2)
            .put("directions_options", JSONObject().put("units", "kilometers"))
            .toString()

        val request = Request.Builder()
            .url(VALHALLA_URL)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val lower = body.lowercase(Locale.US)
                val serverErrorMsg = runCatching {
                    JSONObject(body).optString("error", "")
                }.getOrDefault("")
                val isNoRoute = response.code == 400 || response.code == 404 || response.code == 422 ||
                    lower.contains("no path") ||
                    lower.contains("no route") ||
                    lower.contains("suitable edge") ||
                    lower.contains("exceeds") ||
                    lower.contains("not found")
                if (isNoRoute) {
                    throw NoRoadRouteException(serverErrorMsg.ifBlank { "No road route found" })
                }
                error("Routing HTTP ${response.code}")
            }
            val root = JSONObject(body)
            val parsed = ArrayList<ComputedRoute>(3)
            root.optJSONObject("trip")?.let { primaryTrip ->
                parseValhallaTrip(primaryTrip, originLat, originLon, profile)?.let(parsed::add)
            }
            root.optJSONArray("alternates")?.let { alternates ->
                for (i in 0 until alternates.length()) {
                    val altTrip = alternates.optJSONObject(i)?.optJSONObject("trip") ?: continue
                    parseValhallaTrip(altTrip, originLat, originLon, profile)?.let(parsed::add)
                }
            }
            if (parsed.isEmpty()) throw NoRoadRouteException("No road route found")
            dedupeAndSortRoutes(parsed)
        }
    }

    private fun parseValhallaTrip(
        trip: JSONObject,
        originLat: Double,
        originLon: Double,
        profile: RouteProfile
    ): ComputedRoute? {
        val legs = trip.optJSONArray("legs") ?: return null
        if (legs.length() == 0) return null

        val allPoints = ArrayList<Pair<Double, Double>>()
        val maneuvers = ArrayList<RouteManeuver>()
        var legDistanceKm = 0.0
        var legTimeSec = 0.0

        for (i in 0 until legs.length()) {
            val leg = legs.optJSONObject(i) ?: continue
            val legStartIndex = allPoints.size
            val shape = leg.optString("shape", "")
            if (shape.isNotBlank()) {
                val decoded = decodePolyline(shape, precision = 1e6)
                if (allPoints.isNotEmpty() && decoded.isNotEmpty() && allPoints.last() == decoded.first()) {
                    allPoints.addAll(decoded.drop(1))
                } else {
                    allPoints.addAll(decoded)
                }
            }
            leg.optJSONObject("summary")?.let { s ->
                legDistanceKm += s.optDouble("length", s.optDouble("distance", 0.0))
                legTimeSec += s.optDouble("time", 0.0)
            }
            leg.optJSONArray("maneuvers")?.let { arr ->
                for (j in 0 until arr.length()) {
                    val m = arr.optJSONObject(j) ?: continue
                    val localIdx = m.optInt("begin_shape_index", 0)
                    val globalIdx = (legStartIndex + localIdx).coerceIn(0, (allPoints.size - 1).coerceAtLeast(0))
                    val coord = allPoints.getOrNull(globalIdx) ?: (originLat to originLon)
                    val streets = m.optJSONArray("street_names")
                    val street = if (streets != null && streets.length() > 0) streets.optString(0, "") else ""
                    val instruction = m.optString("instruction", "").ifBlank {
                        if (street.isNotBlank()) "Continue on $street" else "Continue"
                    }
                    maneuvers.add(
                        RouteManeuver(
                            instruction = instruction,
                            streetName = street,
                            directionKey = mapValhallaManeuverType(m.optInt("type", 8)),
                            distanceKm = m.optDouble("length", 0.0),
                            durationSec = m.optDouble("time", 0.0).toLong(),
                            lat = coord.first,
                            lon = coord.second,
                            beginShapeIndex = globalIdx
                        )
                    )
                }
            }
        }

        if (allPoints.size < 2) return null

        val tripSummary = trip.optJSONObject("summary")
        val totalKm = when {
            tripSummary != null && tripSummary.has("length") -> tripSummary.optDouble("length", legDistanceKm)
            legDistanceKm > 0.0 -> legDistanceKm
            else -> computePathDistanceKm(allPoints)
        }
        val totalSec = when {
            tripSummary != null && tripSummary.has("time") -> tripSummary.optDouble("time", legTimeSec).toLong()
            legTimeSec > 0.0 -> legTimeSec.toLong()
            else -> estimateDurationSec(totalKm, profile)
        }

        return ComputedRoute(
            profile = profile,
            points = allPoints,
            distanceKm = totalKm,
            durationSec = totalSec.coerceAtLeast(1L),
            sourceLabel = "Valhalla",
            maneuvers = maneuvers
        )
    }

    private fun fetchOsrmDrivingRoutes(
        originLat: Double,
        originLon: Double,
        destLat: Double,
        destLon: Double
    ): Result<List<ComputedRoute>> = runCatching {
        val url = String.format(
            Locale.US,
            "%s/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&steps=true&alternatives=true",
            OSRM_BASE_URL,
            originLon,
            originLat,
            destLon,
            destLat
        )
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val lower = body.lowercase(Locale.US)
                val code = runCatching { JSONObject(body).optString("code", "") }.getOrDefault("")
                val isNoRoute = response.code == 400 || response.code == 404 ||
                    code.equals("NoRoute", ignoreCase = true) ||
                    code.equals("NoSegment", ignoreCase = true) ||
                    lower.contains("noroute") ||
                    lower.contains("nosegment")
                if (isNoRoute) {
                    throw NoRoadRouteException("No road route found")
                }
                error("OSRM HTTP ${response.code}")
            }
            val root = JSONObject(body)
            val code = root.optString("code", "")
            if (code.equals("NoRoute", ignoreCase = true) || code.equals("NoSegment", ignoreCase = true)) {
                throw NoRoadRouteException("No road route found")
            }
            val routes = root.optJSONArray("routes") ?: throw NoRoadRouteException("No road route found")
            if (routes.length() == 0) throw NoRoadRouteException("No road route found")

            val parsed = ArrayList<ComputedRoute>(routes.length().coerceAtMost(3))
            for (rIdx in 0 until routes.length().coerceAtMost(3)) {
                val routeObj = routes.optJSONObject(rIdx) ?: continue
                val coords = routeObj.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                val points = ArrayList<Pair<Double, Double>>(coords.length())
                for (i in 0 until coords.length()) {
                    val c = coords.optJSONArray(i) ?: continue
                    if (c.length() >= 2) {
                        points.add(c.getDouble(1) to c.getDouble(0))
                    }
                }
                if (points.size < 2) continue

                val maneuvers = ArrayList<RouteManeuver>()
                routeObj.optJSONArray("legs")?.optJSONObject(0)?.optJSONArray("steps")?.let { steps ->
                    for (i in 0 until steps.length()) {
                        val s = steps.optJSONObject(i) ?: continue
                        val man = s.optJSONObject("maneuver")
                        val loc = man?.optJSONArray("location")
                        val mLon = if (loc != null && loc.length() >= 2) loc.optDouble(0, originLon) else originLon
                        val mLat = if (loc != null && loc.length() >= 2) loc.optDouble(1, originLat) else originLat
                        val type = man?.optString("type", "continue") ?: "continue"
                        val mod = man?.optString("modifier", "") ?: ""
                        val street = s.optString("name", "")
                        val dirKey = mapOsrmManeuverType(type, mod)
                        val instruction = buildString {
                            when {
                                type == "arrive" -> append("Arrive at destination")
                                type == "depart" -> append(if (street.isNotBlank()) "Head on $street" else "Start route")
                                mod.isNotBlank() -> {
                                    append(type.replaceFirstChar { it.uppercase(Locale.US) })
                                    append(" ")
                                    append(mod)
                                    if (street.isNotBlank()) append(" onto $street")
                                }
                                street.isNotBlank() -> append("Continue on $street")
                                else -> append("Continue")
                            }
                        }
                        maneuvers.add(
                            RouteManeuver(
                                instruction = instruction,
                                streetName = street,
                                directionKey = dirKey,
                                distanceKm = s.optDouble("distance", 0.0) / 1000.0,
                                durationSec = s.optDouble("duration", 0.0).toLong(),
                                lat = mLat,
                                lon = mLon,
                                beginShapeIndex = i
                            )
                        )
                    }
                }

                val distanceKm = (routeObj.optDouble("distance", 0.0) / 1000.0)
                    .takeIf { it > 0.0 } ?: computePathDistanceKm(points)
                val durationSec = routeObj.optDouble("duration", 0.0).toLong()
                    .takeIf { it > 0L } ?: estimateDurationSec(distanceKm, RouteProfile.DRIVE)

                parsed.add(
                    ComputedRoute(
                        profile = RouteProfile.DRIVE,
                        points = points,
                        distanceKm = distanceKm,
                        durationSec = durationSec,
                        sourceLabel = "OSRM",
                        maneuvers = maneuvers
                    )
                )
            }
            if (parsed.isEmpty()) error("Empty road geometry")
            dedupeAndSortRoutes(parsed)
        }
    }

    private fun dedupeAndSortRoutes(routes: List<ComputedRoute>): List<ComputedRoute> {
        val sorted = routes.sortedBy { it.durationSec }
        val kept = ArrayList<ComputedRoute>(3)
        for (r in sorted) {
            val isDuplicate = kept.any { existing ->
                val midA = existing.points[existing.points.size / 2]
                val midB = r.points[r.points.size / 2]
                val distDiffKm = kotlin.math.abs(existing.distanceKm - r.distanceKm)
                val timeDiffSec = kotlin.math.abs(existing.durationSec - r.durationSec)
                val midGapKm = GeoMath.haversineKm(midA.first, midA.second, midB.first, midB.second)
                distDiffKm < 0.15 && timeDiffSec < 25L && midGapKm < 0.25
            }
            if (!isDuplicate) {
                kept.add(r)
                if (kept.size >= 3) break
            }
        }
        return kept.ifEmpty { listOf(sorted.first()) }
    }

    /**
     * Decodes a Google/Valhalla encoded polyline string.
     * Valhalla uses precision = 1e6 (Polyline6); OSRM/Google use 1e5.
     */
    fun decodePolyline(encoded: String, precision: Double = 1e6): List<Pair<Double, Double>> {
        val poly = ArrayList<Pair<Double, Double>>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                if (index >= len) break
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLat = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
            lat += dLat

            shift = 0
            result = 0
            do {
                if (index >= len) break
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLng = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
            lng += dLng

            poly.add((lat / precision) to (lng / precision))
        }
        return poly
    }

    private fun computePathDistanceKm(points: List<Pair<Double, Double>>): Double {
        if (points.size < 2) return 0.0
        var sum = 0.0
        for (i in 1 until points.size) {
            sum += GeoMath.haversineKm(points[i - 1].first, points[i - 1].second, points[i].first, points[i].second)
        }
        return sum
    }

    private fun estimateDurationSec(distanceKm: Double, profile: RouteProfile): Long {
        val kmh = when (profile) {
            RouteProfile.DRIVE -> 45.0
            RouteProfile.BIKE -> 15.0
            RouteProfile.WALK -> 4.0
        }
        return ((distanceKm / kmh) * 3600.0).toLong().coerceAtLeast(1L)
    }

    fun formatEta(durationSec: Long): String = GeoMath.formatCompactDuration(durationSec)

    fun formatArrivalClock(durationSec: Long): String? {
        if (durationSec <= 0L || durationSec >= 86400L) return null
        val etaMs = System.currentTimeMillis() + durationSec * 1000L
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(etaMs))
    }

    /**
     * Picks the most relevant upcoming maneuver relative to the user's current position.
     * Skips the initial "depart" maneuver if there is a turn ahead within the route.
     */
    fun findUpcomingManeuver(
        userLat: Double,
        userLon: Double,
        maneuvers: List<RouteManeuver>
    ): Pair<RouteManeuver, Double>? {
        if (maneuvers.isEmpty()) return null
        val meaningful = if (maneuvers.size > 1) maneuvers.drop(1) else maneuvers
        val target = meaningful.firstOrNull { m ->
            GeoMath.haversineKm(userLat, userLon, m.lat, m.lon) > 0.025
        } ?: meaningful.last()
        val distKm = GeoMath.haversineKm(userLat, userLon, target.lat, target.lon)
        return target to distKm
    }

    private fun mapValhallaManeuverType(type: Int): String = when (type) {
        4, 5, 6 -> "arrive"
        9 -> "slight_right"
        10 -> "right"
        11 -> "sharp_right"
        12, 13, 14 -> "uturn"
        15 -> "sharp_left"
        16 -> "left"
        17 -> "slight_left"
        18, 19, 20, 21 -> "exit"
        25 -> "merge"
        26, 27 -> "roundabout"
        else -> "straight"
    }

    private fun mapOsrmManeuverType(type: String, modifier: String): String = when {
        type == "arrive" -> "arrive"
        type == "roundabout" || type == "rotary" -> "roundabout"
        type == "merge" -> "merge"
        modifier.contains("uturn") -> "uturn"
        modifier.contains("sharp left") -> "sharp_left"
        modifier.contains("slight left") -> "slight_left"
        modifier.contains("left") -> "left"
        modifier.contains("sharp right") -> "sharp_right"
        modifier.contains("slight right") -> "slight_right"
        modifier.contains("right") -> "right"
        else -> "straight"
    }
}
