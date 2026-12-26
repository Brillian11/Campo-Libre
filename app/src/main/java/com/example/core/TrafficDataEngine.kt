package com.example.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

data class TrafficJam(
    val id: String,
    val street: String,
    val level: Int,
    val speedKmh: Double,
    val delaySec: Int,
    val points: List<Pair<Double, Double>>
) {
    val colorHex: String
        get() = when {
            level >= 5 -> "#7F1D1D" // standstill / blocked
            level >= 4 -> "#EF4444" // severe congestion
            level == 3 -> "#F97316" // heavy traffic
            level == 2 -> "#F59E0B" // moderate slowdown
            else -> "#FACC15"       // light traffic
        }

    val severityLabel: String
        get() = when {
            level >= 5 -> "Blocked / Standstill"
            level >= 4 -> "Severe traffic"
            level == 3 -> "Heavy traffic"
            level == 2 -> "Moderate traffic"
            else -> "Slow traffic"
        }
}

data class TrafficAlert(
    val id: String,
    val type: String,
    val subtype: String,
    val street: String,
    val latitude: Double,
    val longitude: Double,
    val description: String
) {
    val label: String
        get() = when (type.uppercase(Locale.US)) {
            "ACCIDENT" -> "Accident"
            "ROAD_CLOSED" -> "Road closed"
            "CONSTRUCTION" -> "Roadwork"
            "JAM" -> "Heavy jam"
            "HAZARD" -> "Hazard"
            "POLICE" -> "Police"
            else -> "Traffic alert"
        }

    val colorHex: String
        get() = when (type.uppercase(Locale.US)) {
            "ACCIDENT", "ROAD_CLOSED" -> "#EF4444"
            "CONSTRUCTION", "HAZARD" -> "#F97316"
            "POLICE" -> "#38BDF8"
            else -> "#FACC15"
        }
}

data class TrafficSnapshot(
    val jams: List<TrafficJam> = emptyList(),
    val alerts: List<TrafficAlert> = emptyList(),
    val skippedZoomedOut: Boolean = false,
    val sourceName: String = ""
)

/**
 * Zero-API-key live traffic flow & road incident engine.
 * Races Waze Live Map GeoRSS + regional TGeoRSS feeds with browser-compatible CORS headers,
 * and gracefully falls back to OpenStreetMap Overpass roadwork/closures if Waze blocks the request.
 */
object TrafficDataEngine {
    private const val WAZE_LIVE_URL = "https://www.waze.com/live-map/api/georss"
    private val OVERPASS_ENDPOINTS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private const val OSM_UA = "CampoLibreAndroid/1.0"
    private val FORM_MEDIA = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .callTimeout(11, TimeUnit.SECONDS)
        .build()

    private val cache = object : LinkedHashMap<String, Pair<Long, TrafficSnapshot>>(20, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, TrafficSnapshot>>?): Boolean =
            size > 20
    }
    private const val CACHE_TTL_MS = 90_000L

    private fun resolveEnv(centerLat: Double, centerLon: Double): String = when {
        centerLat in 29.0..33.6 && centerLon in 34.1..36.0 -> "il"
        centerLat in 7.0..83.0 && centerLon in -170.0..-50.0 -> "na"
        else -> "row"
    }

    private fun resolveRtPrefix(env: String): String = when (env) {
        "na" -> ""
        "il" -> "il-"
        else -> "row-"
    }

    suspend fun fetchTrafficInBounds(
        south: Double,
        west: Double,
        north: Double,
        east: Double
    ): Result<TrafficSnapshot> = withContext(Dispatchers.IO) {
        val latSpan = abs(north - south)
        val lonSpan = abs(east - west)
        if (latSpan <= 0.0 || lonSpan <= 0.0 || maxOf(latSpan, lonSpan) > 3.2) {
            return@withContext Result.success(TrafficSnapshot(skippedZoomedOut = true))
        }

        val s = south.coerceIn(-85.0, 85.0)
        val n = north.coerceIn(-85.0, 85.0)
        val w = west.coerceIn(-180.0, 180.0)
        val e = east.coerceIn(-180.0, 180.0)
        val env = resolveEnv((s + n) * 0.5, (w + e) * 0.5)
        val key = String.format(Locale.US, "%s:%.2f,%.2f,%.2f,%.2f", env, s, w, n, e)

        val now = System.currentTimeMillis()
        synchronized(cache) {
            cache[key]?.let { (ts, snap) ->
                if (now - ts < CACHE_TTL_MS) return@withContext Result.success(snap)
            }
        }

        val wazeLiveUrl = String.format(
            Locale.US,
            "%s?top=%.4f&bottom=%.4f&left=%.4f&right=%.4f&env=%s&types=traffic,alerts",
            WAZE_LIVE_URL, n, s, w, e, env
        )
        val rtPrefix = resolveRtPrefix(env)
        val wazeRtUrl = String.format(
            Locale.US,
            "https://www.waze.com/%srtserver/web/TGeoRSS?ma=600&mj=100&mu=0&top=%.4f&bottom=%.4f&left=%.4f&right=%.4f&types=alerts,traffic",
            rtPrefix, n, s, w, e
        )

        val wazeResult = raceWazeEndpoints(listOf(wazeLiveUrl, wazeRtUrl))
        if (wazeResult.isSuccess) {
            val snap = wazeResult.getOrThrow()
            synchronized(cache) { cache[key] = now to snap }
            return@withContext Result.success(snap)
        }

        // Fallback to real OpenStreetMap roadwork/closures if Waze blocks this IP or network
        val osmResult = fetchOsmRoadworkFallback(s, w, n, e)
        if (osmResult.isSuccess) {
            val snap = osmResult.getOrThrow()
            synchronized(cache) { cache[key] = now to snap }
            return@withContext Result.success(snap)
        }

        Result.failure(
            wazeResult.exceptionOrNull()
                ?: osmResult.exceptionOrNull()
                ?: IllegalStateException("Traffic feed unavailable")
        )
    }

    private suspend fun raceWazeEndpoints(urls: List<String>): Result<TrafficSnapshot> = coroutineScope {
        val winner = CompletableDeferred<Result<TrafficSnapshot>>()
        val remaining = AtomicInteger(urls.size)
        val lastError = AtomicReference<Throwable?>(null)

        val jobs = urls.map { url ->
            launch(Dispatchers.IO) {
                val attempt = runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json, text/plain, */*")
                        .header("Accept-Language", "en-US,en;q=0.9")
                        .header("Origin", "https://www.waze.com")
                        .header("Referer", "https://www.waze.com/live-map/")
                        .header("Sec-Fetch-Dest", "empty")
                        .header("Sec-Fetch-Mode", "cors")
                        .header("Sec-Fetch-Site", "same-origin")
                        .build()

                    client.newCall(req).execute().use { response ->
                        if (!response.isSuccessful) error("Waze HTTP ${response.code}")
                        val raw = response.body?.string().orEmpty().trim()
                        if (!raw.startsWith("{")) error("Unexpected traffic payload")
                        parseWazeSnapshot(raw)
                    }
                }
                if (attempt.isSuccess) {
                    winner.complete(attempt)
                } else {
                    lastError.set(attempt.exceptionOrNull())
                    if (remaining.decrementAndGet() == 0) {
                        winner.complete(
                            Result.failure(lastError.get() ?: IllegalStateException("Traffic feed unavailable"))
                        )
                    }
                }
            }
        }
        val res = winner.await()
        jobs.forEach { it.cancel() }
        res
    }

    private suspend fun fetchOsmRoadworkFallback(
        south: Double,
        west: Double,
        north: Double,
        east: Double
    ): Result<TrafficSnapshot> = coroutineScope {
        if (maxOf(abs(north - south), abs(east - west)) > 1.5) {
            return@coroutineScope Result.success(TrafficSnapshot(sourceName = "OSM"))
        }
        val bbox = String.format(Locale.US, "%.4f,%.4f,%.4f,%.4f", south, west, north, east)
        val query = """
            [out:json][timeout:7];
            (
              way["highway"="construction"]($bbox);
              node["barrier"="road_block"]($bbox);
              node["highway"="traffic_calming"]["traffic_calming"="closure"]($bbox);
            );
            out center tags 60;
        """.trimIndent()
        val bodyStr = "data=" + URLEncoder.encode(query, "UTF-8")

        val winner = CompletableDeferred<Result<TrafficSnapshot>>()
        val remaining = AtomicInteger(OVERPASS_ENDPOINTS.size)
        val lastError = AtomicReference<Throwable?>(null)

        val jobs = OVERPASS_ENDPOINTS.map { endpoint ->
            launch(Dispatchers.IO) {
                val attempt = runCatching {
                    val req = Request.Builder()
                        .url(endpoint)
                        .header("User-Agent", OSM_UA)
                        .header("Accept", "application/json")
                        .post(bodyStr.toRequestBody(FORM_MEDIA))
                        .build()
                    client.newCall(req).execute().use { response ->
                        if (!response.isSuccessful) error("Overpass HTTP ${response.code}")
                        val raw = response.body?.string().orEmpty()
                        parseOsmRoadwork(raw)
                    }
                }
                if (attempt.isSuccess) {
                    winner.complete(attempt)
                } else {
                    lastError.set(attempt.exceptionOrNull())
                    if (remaining.decrementAndGet() == 0) {
                        winner.complete(
                            Result.failure(lastError.get() ?: IllegalStateException("Roadwork unavailable"))
                        )
                    }
                }
            }
        }
        val res = winner.await()
        jobs.forEach { it.cancel() }
        res
    }

    private fun parseOsmRoadwork(raw: String): TrafficSnapshot {
        val root = JSONObject(raw)
        val elements = root.optJSONArray("elements") ?: return TrafficSnapshot(sourceName = "OSM")
        val alerts = ArrayList<TrafficAlert>()
        for (i in 0 until elements.length().coerceAtMost(60)) {
            val el = elements.optJSONObject(i) ?: continue
            val lat = when {
                el.has("lat") -> el.optDouble("lat", Double.NaN)
                el.has("center") -> el.optJSONObject("center")?.optDouble("lat", Double.NaN) ?: Double.NaN
                else -> Double.NaN
            }
            val lon = when {
                el.has("lon") -> el.optDouble("lon", Double.NaN)
                el.has("center") -> el.optJSONObject("center")?.optDouble("lon", Double.NaN) ?: Double.NaN
                else -> Double.NaN
            }
            if (lat.isNaN() || lon.isNaN()) continue
            val tags = el.optJSONObject("tags")
            val isBarrier = tags?.optString("barrier") == "road_block"
            val name = tags?.optString("name")?.takeIf { it.isNotBlank() }
                ?: tags?.optString("ref")?.takeIf { it.isNotBlank() }
                ?: if (isBarrier) "Road block" else "Road under construction"
            val detail = tags?.optString("description")?.takeIf { it.isNotBlank() }
                ?: tags?.optString("note")?.takeIf { it.isNotBlank() }
                ?: tags?.optString("construction")?.takeIf { it.isNotBlank() }?.let { "Construction: $it" }
                ?: "OpenStreetMap report"
            alerts.add(
                TrafficAlert(
                    id = "osm_${el.optLong("id", i.toLong())}",
                    type = if (isBarrier) "ROAD_CLOSED" else "CONSTRUCTION",
                    subtype = tags?.optString("construction").orEmpty(),
                    street = name,
                    latitude = lat,
                    longitude = lon,
                    description = detail
                )
            )
        }
        return TrafficSnapshot(alerts = alerts, sourceName = "OSM")
    }

    private fun parseWazeSnapshot(raw: String): TrafficSnapshot {
        val root = JSONObject(raw)
        val jams = ArrayList<TrafficJam>()
        val jamArr = root.optJSONArray("jams")
        if (jamArr != null) {
            for (i in 0 until jamArr.length().coerceAtMost(260)) {
                val obj = jamArr.optJSONObject(i) ?: continue
                val lineArr = obj.optJSONArray("line") ?: continue
                val pts = ArrayList<Pair<Double, Double>>(lineArr.length())
                for (j in 0 until lineArr.length()) {
                    val p = lineArr.optJSONObject(j) ?: continue
                    val lat = p.optDouble("y", Double.NaN)
                    val lon = p.optDouble("x", Double.NaN)
                    if (!lat.isNaN() && !lon.isNaN()) {
                        pts.add(lat to lon)
                    }
                }
                if (pts.size < 2) continue
                jams.add(
                    TrafficJam(
                        id = obj.optString("id", obj.optString("uuid", "jam_$i")),
                        street = obj.optString("street").ifBlank { obj.optString("city").ifBlank { "Congested road" } },
                        level = obj.optInt("level", 2).coerceIn(1, 5),
                        speedKmh = obj.optDouble("speedKMH", obj.optDouble("speed", 0.0) * 3.6),
                        delaySec = obj.optInt("delay", 0).coerceAtLeast(0),
                        points = pts
                    )
                )
            }
        }

        val alerts = ArrayList<TrafficAlert>()
        val alertArr = root.optJSONArray("alerts")
        if (alertArr != null) {
            for (i in 0 until alertArr.length().coerceAtMost(120)) {
                val obj = alertArr.optJSONObject(i) ?: continue
                val loc = obj.optJSONObject("location") ?: continue
                val lat = loc.optDouble("y", Double.NaN)
                val lon = loc.optDouble("x", Double.NaN)
                if (lat.isNaN() || lon.isNaN()) continue
                val type = obj.optString("type", "HAZARD")
                if (type.equals("CHIT_CHAT", ignoreCase = true)) continue
                alerts.add(
                    TrafficAlert(
                        id = obj.optString("uuid", "alert_$i"),
                        type = type,
                        subtype = obj.optString("subtype", ""),
                        street = obj.optString("street").ifBlank { obj.optString("city").ifBlank { "Road incident" } },
                        latitude = lat,
                        longitude = lon,
                        description = obj.optString("reportDescription", "")
                    )
                )
            }
        }
        return TrafficSnapshot(jams = jams, alerts = alerts, sourceName = "Waze")
    }

    fun buildJamsGeoJson(jams: List<TrafficJam>): FeatureCollection {
        val features = jams.mapNotNull { jam ->
            if (jam.points.size < 2) return@mapNotNull null
            val feat = Feature.fromGeometry(
                LineString.fromLngLats(jam.points.map { (lat, lon) -> Point.fromLngLat(lon, lat) })
            )
            feat.addStringProperty("color", jam.colorHex)
            feat.addStringProperty("street", jam.street)
            feat.addStringProperty("severity", jam.severityLabel)
            feat.addNumberProperty("level", jam.level)
            feat.addNumberProperty("speed_kmh", jam.speedKmh)
            feat.addNumberProperty("delay_sec", jam.delaySec)
            val mid = jam.points[jam.points.size / 2]
            feat.addNumberProperty("lat", mid.first)
            feat.addNumberProperty("lon", mid.second)
            feat
        }
        return FeatureCollection.fromFeatures(features)
    }

    fun buildAlertsGeoJson(alerts: List<TrafficAlert>): FeatureCollection {
        val features = alerts.map { alert ->
            val feat = Feature.fromGeometry(Point.fromLngLat(alert.longitude, alert.latitude))
            feat.addStringProperty("color", alert.colorHex)
            feat.addStringProperty("label", alert.label)
            feat.addStringProperty("street", alert.street)
            feat.addStringProperty("desc", alert.description)
            feat.addNumberProperty("lat", alert.latitude)
            feat.addNumberProperty("lon", alert.longitude)
            feat
        }
        return FeatureCollection.fromFeatures(features)
    }
}
