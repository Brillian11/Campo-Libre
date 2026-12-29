package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Fetches free, no-API-key global weather, air quality, precipitation radar,
 * active wildfire, and cyclone/tropical storm data:
 * - Open-Meteo Forecast API (batched 5x5 regional 72h hourly grid)
 * - Open-Meteo Air Quality API (batched 5x5 regional US AQI / PM2.5 grid)
 * - RainViewer Weather Maps API (past + nowcast radar tile frames)
 * - NASA EONET v3 API (open wildfires & severe storms / cyclones with track history)
 */
object WeatherLayerClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    fun buildGlobalGridCoords(): List<Pair<Double, Double>> {
        val lats = listOf(-72.0, -60.0, -48.0, -36.0, -24.0, -14.0, -6.0, 0.0, 6.0, 14.0, 24.0, 36.0, 48.0, 60.0, 72.0)
        val lons = List(24) { idx -> -172.5 + idx * 15.0 }
        val out = ArrayList<Pair<Double, Double>>(lats.size * lons.size)
        for (lat in lats) {
            for (lon in lons) {
                out.add(lat to lon)
            }
        }
        return out
    }

    fun buildGridCoords(
        centerLat: Double,
        centerLon: Double,
        zoom: Double,
        visibleLatSpan: Double? = null,
        visibleLonSpan: Double? = null
    ): Pair<List<Pair<Double, Double>>, Double> {
        val (rawLatSpan, rawLonSpan) = if (
            visibleLatSpan != null && visibleLatSpan.isFinite() && visibleLatSpan > 0.01 &&
            visibleLonSpan != null && visibleLonSpan.isFinite() && visibleLonSpan > 0.01
        ) {
            // Generous overscan (~2.2x visible viewport) up to continental scale; global grid handles macro views
            val latS = (visibleLatSpan * 2.2).coerceIn(0.6, 44.0)
            val lonS = (visibleLonSpan * 2.2).coerceIn(0.6, 50.0)
            latS to lonS
        } else {
            val baseLat = when {
                zoom >= 11.0 -> 2.8
                zoom >= 9.0 -> 6.5
                zoom >= 7.0 -> 15.0
                zoom >= 5.0 -> 30.0
                else -> 44.0
            }
            baseLat to (baseLat * 1.12).coerceAtMost(50.0)
        }

        // Shift box latitude if clamped near the poles so the requested lat span stays full height
        val clampedCenterLat = centerLat.coerceIn(-82.0 + rawLatSpan * 0.5, 82.0 - rawLatSpan * 0.5)
            .let { if (rawLatSpan >= 164.0) 0.0 else it }
        val minLat = (clampedCenterLat - rawLatSpan * 0.5).coerceAtLeast(-82.0)
        val maxLat = (clampedCenterLat + rawLatSpan * 0.5).coerceAtMost(82.0)
        val actualLatSpan = (maxLat - minLat).coerceAtLeast(0.5)

        val steps = 8 // 9x9 = 81 points: single batched Open-Meteo call with ~65% denser regional resolution
        val out = ArrayList<Pair<Double, Double>>((steps + 1) * (steps + 1))
        for (r in 0..steps) {
            val latFrac = r.toDouble() / steps
            val lat = (minLat + latFrac * actualLatSpan).coerceIn(-82.0, 82.0)
            for (c in 0..steps) {
                val lonFrac = c.toDouble() / steps - 0.5
                val lon = (centerLon + lonFrac * rawLonSpan).let { raw ->
                    when {
                        raw > 180.0 -> raw - 360.0
                        raw < -180.0 -> raw + 360.0
                        else -> raw
                    }
                }
                out.add(lat to lon)
            }
        }
        return out to maxOf(actualLatSpan, rawLonSpan)
    }

    private suspend fun executeGetCancellable(url: String, tag: String): String? =
        suspendCancellableCoroutine { cont ->
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "CampoLibreAndroid/1.0")
                .build()
            val call = client.newCall(req)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) {
                        Log.w("WeatherLayerClient", "$tag fetch failed: ${e.message}")
                        cont.resume(null)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    val body = runCatching {
                        response.use { resp ->
                            val text = resp.body?.string().orEmpty()
                            if (!resp.isSuccessful) {
                                Log.w("WeatherLayerClient", "$tag HTTP ${resp.code}: ${text.take(180)}")
                                null
                            } else {
                                text
                            }
                        }
                    }.onFailure {
                        Log.w("WeatherLayerClient", "$tag read failed: ${it.message}")
                    }.getOrNull()
                    if (cont.isActive) cont.resume(body)
                }
            })
        }

    suspend fun fetchAll(
        centerLat: Double,
        centerLon: Double,
        zoom: Double,
        forecastBaseUrl: String = WeatherDataSource.OPEN_METEO.baseUrl
    ): WeatherCachePayload = fetchAllProgressive(
        centerLat = centerLat,
        centerLon = centerLon,
        zoom = zoom,
        forecastBaseUrl = forecastBaseUrl,
        onGridReady = { _, _, _ -> }
    )

    suspend fun fetchAllProgressive(
        centerLat: Double,
        centerLon: Double,
        zoom: Double,
        forecastBaseUrl: String = WeatherDataSource.OPEN_METEO.baseUrl,
        visibleLatSpan: Double? = null,
        visibleLonSpan: Double? = null,
        existingGlobalGrid: List<WeatherGridPoint> = emptyList(),
        existingGlobalFetchedAtMs: Long = 0L,
        onGridReady: suspend (List<WeatherGridPoint>, Double, Long) -> Unit,
        onGlobalReady: suspend (List<WeatherGridPoint>, Long) -> Unit = { _, _ -> }
    ): WeatherCachePayload = coroutineScope {
        val (coords, spanDeg) = buildGridCoords(
            centerLat = centerLat,
            centerLon = centerLon,
            zoom = zoom,
            visibleLatSpan = visibleLatSpan,
            visibleLonSpan = visibleLonSpan
        )
        val needGlobal = existingGlobalGrid.size < 280 ||
            (System.currentTimeMillis() - existingGlobalFetchedAtMs) > 30 * 60_000L

        val gridDef = async(Dispatchers.IO) { fetchForecastGrid(coords, forecastBaseUrl) }
        val tzDef = async(Dispatchers.IO) { fetchLocationTimezone(centerLat, centerLon) }
        val globalDef = if (needGlobal) {
            async(Dispatchers.IO) { fetchGlobalForecastGrid(forecastBaseUrl) }
        } else null
        val aqiDef = async(Dispatchers.IO) { fetchAqiGrid(coords) }
        val radarDef = async(Dispatchers.IO) { fetchRainViewer() }
        val hazardsDef = async(Dispatchers.IO) { fetchEonetHazards() }
        val gdacsDef = async(Dispatchers.IO) { HazardAlertsClient.fetchGdacsCyclones() }
        val nwsDef = async(Dispatchers.IO) { HazardAlertsClient.fetchNwsSevereAlerts() }

        // Push regional + global forecast grids as soon as ready; share exact timestamps with final payload
        val grid = gridDef.await()
        val gridTs = if (!grid.isNullOrEmpty()) System.currentTimeMillis() else 0L
        if (!grid.isNullOrEmpty()) {
            onGridReady(grid, spanDeg, gridTs)
        }
        val globalGrid = globalDef?.let { def ->
            val fetchedGlobal = def.await()
            if (!fetchedGlobal.isNullOrEmpty()) {
                val ts = System.currentTimeMillis()
                onGlobalReady(fetchedGlobal, ts)
                fetchedGlobal to ts
            } else null
        }
        val aqi = aqiDef.await()
        val radar = radarDef.await()
        val eonetHazards = hazardsDef.await().orEmpty()
        val gdacsCyclones = gdacsDef.await()
        val nwsAlerts = nwsDef.await()
        val mergedHazards = buildList {
            addAll(eonetHazards)
            gdacsCyclones.forEach { g ->
                if (none { HazardAlertsClient.isNearDuplicate(it, g) }) add(g)
            }
            nwsAlerts.forEach { n ->
                if (none { it.id == n.id }) add(n)
            }
        }
        val hazardsPresent = eonetHazards.isNotEmpty() || gdacsCyclones.isNotEmpty() || nwsAlerts.isNotEmpty()
        val now = System.currentTimeMillis()

        val finalGlobalGrid = globalGrid?.first ?: existingGlobalGrid
        val finalGlobalTs = globalGrid?.second ?: if (existingGlobalGrid.isNotEmpty()) existingGlobalFetchedAtMs else 0L

        val resolvedTz = tzDef.await()
        WeatherCachePayload(
            gridPoints = grid.orEmpty(),
            globalGridPoints = finalGlobalGrid,
            aqiPoints = aqi.orEmpty(),
            hazards = mergedHazards,
            rainViewerHost = radar?.first.orEmpty(),
            rainViewerFrames = radar?.second.orEmpty(),
            centerLat = centerLat,
            centerLon = centerLon,
            gridSpanDeg = spanDeg,
            fetchedAtMs = gridTs,
            globalFetchedAtMs = finalGlobalTs,
            aqiFetchedAtMs = if (aqi != null) now else 0L,
            radarFetchedAtMs = if (radar != null) now else 0L,
            hazardsFetchedAtMs = if (hazardsPresent) now else 0L,
            timezoneId = resolvedTz,
            isFromCache = false
        )
    }

    private suspend fun fetchLocationTimezone(lat: Double, lon: Double): String? = runCatching {
        val url = String.format(
            Locale.US,
            "%s?latitude=%.4f&longitude=%.4f&current=is_day&timezone=auto",
            WeatherDataSource.OPEN_METEO.baseUrl,
            lat,
            lon
        )
        val body = executeGetCancellable(url, "Timezone") ?: return@runCatching null
        JSONObject(body).optString("timezone").takeIf { it.isNotBlank() && it != "null" }
    }.getOrNull()

    private suspend fun fetchGlobalForecastGrid(forecastBaseUrl: String): List<WeatherGridPoint>? = coroutineScope {
        val chunks = buildGlobalGridCoords().chunked(45)
        val sem = kotlinx.coroutines.sync.Semaphore(4)
        val results = chunks.map { chunk ->
            async(Dispatchers.IO) {
                sem.acquire()
                try {
                    fetchForecastGrid(chunk, forecastBaseUrl)
                } finally {
                    sem.release()
                }
            }
        }.mapNotNull { it.await() }.flatten()
        results.takeIf { it.isNotEmpty() }
    }

    private suspend fun fetchForecastGrid(
        coords: List<Pair<Double, Double>>,
        forecastBaseUrl: String
    ): List<WeatherGridPoint>? = runCatching {
        val lats = coords.joinToString(",") { String.format(Locale.US, "%.3f", it.first) }
        val lons = coords.joinToString(",") { String.format(Locale.US, "%.3f", it.second) }
        val base = forecastBaseUrl.trim().takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        } ?: WeatherDataSource.OPEN_METEO.baseUrl
        val sep = if (base.contains("?")) "&" else "?"
        val fullUrl = "$base${sep}latitude=$lats&longitude=$lons" +
            "&hourly=temperature_2m,apparent_temperature,dew_point_2m,wet_bulb_temperature_2m,precipitation_probability,precipitation,weather_code,cloud_cover,wind_speed_10m,wind_gusts_10m,wind_direction_10m,relative_humidity_2m,pressure_msl,uv_index" +
            "&forecast_days=4&timezone=GMT"
        val body = executeGetCancellable(fullUrl, "Forecast")
            ?: executeGetCancellable(
                "$base${sep}latitude=$lats&longitude=$lons" +
                    "&hourly=temperature_2m,apparent_temperature,dew_point_2m,precipitation_probability,precipitation,weather_code,cloud_cover,wind_speed_10m,wind_gusts_10m,wind_direction_10m,relative_humidity_2m,pressure_msl,uv_index" +
                    "&forecast_days=4&timezone=GMT",
                "Forecast fallback"
            )
            ?: return@runCatching null
        val parsed = parseForecastGridJson(body)
        if (parsed.isEmpty()) return@runCatching parsed

        // Some model endpoints (ECMWF/GFS/ICON/custom) omit uv_index; patch from default Open-Meteo if missing
        val needsUvFallback = parsed.all { pt -> pt.uvIndex.all { it == null } }
        val defaultBase = WeatherDataSource.OPEN_METEO.baseUrl
        if (needsUvFallback && !base.startsWith(defaultBase, ignoreCase = true)) {
            val uvUrl = "$defaultBase?latitude=$lats&longitude=$lons&hourly=uv_index&forecast_days=4&timezone=GMT"
            val uvBody = executeGetCancellable(uvUrl, "UV fallback")
            if (uvBody != null) {
                val uvPoints = parseForecastGridJson(uvBody)
                if (uvPoints.size == parsed.size) {
                    return@runCatching parsed.mapIndexed { idx, pt ->
                        val fallbackUv = uvPoints[idx].uvIndex
                        if (fallbackUv.any { it != null }) pt.copy(uvIndex = fallbackUv) else pt
                    }
                }
            }
        }
        parsed
    }.onFailure {
        if (it is kotlinx.coroutines.CancellationException) throw it
        Log.w("WeatherLayerClient", "Forecast fetch failed: ${it.message}")
    }.getOrNull()

    fun parseForecastGridJson(body: String): List<WeatherGridPoint> {
        val trimmed = body.trim()
        val arr = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray().put(JSONObject(trimmed))
        val out = ArrayList<WeatherGridPoint>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val lat = obj.optDouble("latitude", Double.NaN)
            val lon = obj.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            val hourly = obj.optJSONObject("hourly") ?: continue
            val timesArr = hourly.optJSONArray("time") ?: continue
            val times = List(timesArr.length()) { idx -> timesArr.optString(idx) }
            val tempList = hourly.optDoubleList("temperature_2m", times.size)
            val windList = hourly.optDoubleList("wind_speed_10m", times.size)
            val rhList = hourly.optIntList("relative_humidity_2m", times.size)
            val rawGust = hourly.optDoubleList("wind_gusts_10m", times.size)
            val rawApparent = hourly.optDoubleList("apparent_temperature", times.size)
            val rawDew = hourly.optDoubleList("dew_point_2m", times.size)
            val rawWetBulb = hourly.optDoubleList("wet_bulb_temperature_2m", times.size)

            val gustList = List(times.size) { idx ->
                rawGust.getOrNull(idx) ?: windList.getOrNull(idx)?.let { it * 1.38 }
            }
            val dewList = List(times.size) { idx ->
                rawDew.getOrNull(idx) ?: computeMagnusDewPoint(tempList.getOrNull(idx), rhList.getOrNull(idx))
            }
            val wetBulbList = List(times.size) { idx ->
                rawWetBulb.getOrNull(idx) ?: computeStullWetBulb(tempList.getOrNull(idx), rhList.getOrNull(idx))
            }
            val apparentList = List(times.size) { idx ->
                rawApparent.getOrNull(idx) ?: computeApparentTemp(
                    tempList.getOrNull(idx),
                    rhList.getOrNull(idx),
                    windList.getOrNull(idx)
                )
            }

            out.add(
                WeatherGridPoint(
                    latitude = lat,
                    longitude = lon,
                    timesIso = times,
                    tempC = tempList,
                    precipMm = hourly.optDoubleList("precipitation", times.size),
                    precipProbPct = hourly.optIntList("precipitation_probability", times.size),
                    windKmh = windList,
                    windDirDeg = hourly.optDoubleList("wind_direction_10m", times.size),
                    cloudPct = hourly.optIntList("cloud_cover", times.size),
                    humidityPct = rhList,
                    pressureHpa = hourly.optDoubleList("pressure_msl", times.size),
                    uvIndex = hourly.optDoubleList("uv_index", times.size),
                    weatherCode = hourly.optIntList("weather_code", times.size),
                    windGustKmh = gustList,
                    apparentTempC = apparentList,
                    dewPointC = dewList,
                    wetBulbC = wetBulbList
                )
            )
        }
        return out
    }

    internal fun computeMagnusDewPoint(tempC: Double?, humidityPct: Int?): Double? {
        if (tempC == null || !tempC.isFinite() || humidityPct == null) return null
        val rh = humidityPct.coerceIn(1, 100).toDouble()
        val a = 17.625
        val b = 243.04
        val gamma = ln(rh / 100.0) + (a * tempC) / (b + tempC)
        return (b * gamma) / (a - gamma)
    }

    internal fun computeStullWetBulb(tempC: Double?, humidityPct: Int?): Double? {
        if (tempC == null || !tempC.isFinite() || humidityPct == null) return null
        val rh = humidityPct.coerceIn(5, 100).toDouble()
        return tempC * atan(0.151977 * sqrt(rh + 8.313659)) +
            atan(tempC + rh) -
            atan(rh - 1.676331) +
            0.00391838 * rh.pow(1.5) * atan(0.023101 * rh) -
            4.686035
    }

    internal fun computeApparentTemp(tempC: Double?, humidityPct: Int?, windKmh: Double?): Double? {
        if (tempC == null || !tempC.isFinite()) return null
        val rh = (humidityPct ?: 50).coerceIn(1, 100).toDouble()
        val wsMs = (windKmh ?: 0.0).coerceAtLeast(0.0) / 3.6
        val vaporPressure = (rh / 100.0) * 6.105 * exp((17.27 * tempC) / (237.7 + tempC))
        return tempC + 0.33 * vaporPressure - 0.70 * wsMs - 4.0
    }

    private suspend fun fetchAqiGrid(coords: List<Pair<Double, Double>>): List<AqiGridPoint>? = runCatching {
        val lats = coords.joinToString(",") { String.format(Locale.US, "%.3f", it.first) }
        val lons = coords.joinToString(",") { String.format(Locale.US, "%.3f", it.second) }
        val url = "https://air-quality-api.open-meteo.com/v1/air-quality" +
            "?latitude=$lats&longitude=$lons&current=us_aqi,pm2_5,pm10&hourly=us_aqi&forecast_days=4&timezone=GMT"
        val body = executeGetCancellable(url, "AQI") ?: return@runCatching null
        parseAqiGridJson(body)
    }.onFailure {
        if (it is kotlinx.coroutines.CancellationException) throw it
        Log.w("WeatherLayerClient", "AQI fetch failed: ${it.message}")
    }.getOrNull()

    fun parseAqiGridJson(body: String): List<AqiGridPoint> {
        val trimmed = body.trim()
        val arr = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray().put(JSONObject(trimmed))
        val out = ArrayList<AqiGridPoint>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val lat = obj.optDouble("latitude", Double.NaN)
            val lon = obj.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            val cur = obj.optJSONObject("current")
            val hourly = obj.optJSONObject("hourly")
            val hTimesArr = hourly?.optJSONArray("time")
            val hTimes = if (hTimesArr != null) List(hTimesArr.length()) { idx -> hTimesArr.optString(idx) } else emptyList()
            val hAqi = if (hourly != null && hTimes.isNotEmpty()) hourly.optIntList("us_aqi", hTimes.size) else emptyList()
            val curAqi = if (cur != null && cur.has("us_aqi") && !cur.isNull("us_aqi")) cur.optInt("us_aqi")
            else hAqi.firstOrNull { it != null }
            val curPm25 = if (cur != null && cur.has("pm2_5") && !cur.isNull("pm2_5")) cur.optDouble("pm2_5") else null
            val curPm10 = if (cur != null && cur.has("pm10") && !cur.isNull("pm10")) cur.optDouble("pm10") else null
            if (curAqi == null && hAqi.isEmpty()) continue
            out.add(
                AqiGridPoint(
                    latitude = lat,
                    longitude = lon,
                    usAqi = curAqi,
                    pm25 = curPm25,
                    pm10 = curPm10,
                    hourlyTimesIso = hTimes,
                    hourlyUsAqi = hAqi
                )
            )
        }
        return out
    }

    private suspend fun fetchRainViewer(): Pair<String, List<RainViewerFrame>>? = runCatching {
        val body = executeGetCancellable("https://api.rainviewer.com/public/weather-maps.json", "RainViewer")
            ?: return@runCatching null
        parseRainViewerJson(body)
    }.onFailure {
        if (it is kotlinx.coroutines.CancellationException) throw it
        Log.w("WeatherLayerClient", "RainViewer fetch failed: ${it.message}")
    }.getOrNull()

    fun parseRainViewerJson(body: String): Pair<String, List<RainViewerFrame>> {
        val root = JSONObject(body)
        val host = root.optString("host", "https://tilecache.rainviewer.com")
        val radar = root.optJSONObject("radar") ?: return host to emptyList()
        val frames = mutableListOf<RainViewerFrame>()
        radar.optJSONArray("past")?.let { past ->
            for (i in 0 until past.length()) {
                val f = past.optJSONObject(i) ?: continue
                val path = f.optString("path").takeIf { it.isNotBlank() } ?: continue
                val time = f.optLong("time", 0L)
                frames.add(RainViewerFrame(timeEpochSec = time, path = path, isForecast = false))
            }
        }
        radar.optJSONArray("nowcast")?.let { fc ->
            for (i in 0 until fc.length()) {
                val f = fc.optJSONObject(i) ?: continue
                val path = f.optString("path").takeIf { it.isNotBlank() } ?: continue
                val time = f.optLong("time", 0L)
                frames.add(RainViewerFrame(timeEpochSec = time, path = path, isForecast = true))
            }
        }
        return host to frames
    }

    private suspend fun fetchEonetHazards(): List<HazardEvent>? = runCatching {
        val body = executeGetCancellable(
            "https://eonet.gsfc.nasa.gov/api/v3/events?status=open&category=wildfires,severeStorms&limit=120",
            "EONET"
        ) ?: return@runCatching null
        parseEonetJson(body)
    }.onFailure {
        if (it is kotlinx.coroutines.CancellationException) throw it
        Log.w("WeatherLayerClient", "EONET fetch failed: ${it.message}")
    }.getOrNull()

    fun parseEonetJson(body: String): List<HazardEvent> {
        val root = JSONObject(body)
        val events = root.optJSONArray("events") ?: return emptyList()
        val out = ArrayList<HazardEvent>(events.length())
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val id = ev.optString("id").takeIf { it.isNotBlank() } ?: continue
            val title = ev.optString("title").trim().ifBlank { "Active Event" }
            val cats = ev.optJSONArray("categories") ?: continue
            var cat: HazardCategory? = null
            for (c in 0 until cats.length()) {
                val cid = cats.optJSONObject(c)?.optString("id").orEmpty()
                if (cid == "severeStorms") {
                    cat = HazardCategory.CYCLONE
                    break
                } else if (cid == "wildfires") {
                    cat = HazardCategory.WILDFIRE
                }
            }
            val category = cat ?: continue
            val geomArr = ev.optJSONArray("geometry") ?: continue
            val trackPoints = mutableListOf<HazardTrackPoint>()
            for (g in 0 until geomArr.length()) {
                val geo = geomArr.optJSONObject(g) ?: continue
                val type = geo.optString("type")
                val coords = geo.optJSONArray("coordinates") ?: continue
                val dateIso = geo.optString("date")
                val mag = if (geo.has("magnitudeValue") && !geo.isNull("magnitudeValue")) geo.optDouble("magnitudeValue") else null
                val magUnit = geo.optString("magnitudeUnit").takeIf { it.isNotBlank() && it != "null" }
                if (type == "Point" && coords.length() >= 2) {
                    val lon = coords.optDouble(0, Double.NaN)
                    val lat = coords.optDouble(1, Double.NaN)
                    if (!lat.isNaN() && !lon.isNaN()) {
                        trackPoints.add(HazardTrackPoint(lat, lon, dateIso, mag, magUnit))
                    }
                } else if (type == "Polygon" && coords.length() >= 1) {
                    val ring = coords.optJSONArray(0) ?: continue
                    var sumLat = 0.0
                    var sumLon = 0.0
                    var count = 0
                    for (p in 0 until ring.length()) {
                        val pt = ring.optJSONArray(p) ?: continue
                        if (pt.length() >= 2) {
                            sumLon += pt.optDouble(0, 0.0)
                            sumLat += pt.optDouble(1, 0.0)
                            count++
                        }
                    }
                    if (count > 0) {
                        trackPoints.add(HazardTrackPoint(sumLat / count, sumLon / count, dateIso, mag, magUnit))
                    }
                }
            }
            val latest = trackPoints.maxByOrNull { it.dateIso } ?: continue
            out.add(
                HazardEvent(
                    id = id,
                    title = title,
                    category = category,
                    latitude = latest.latitude,
                    longitude = latest.longitude,
                    latestDateIso = latest.dateIso,
                    magnitudeValue = latest.magnitudeValue,
                    magnitudeUnit = latest.magnitudeUnit,
                    trackPoints = trackPoints.sortedBy { it.dateIso }
                )
            )
        }
        return out
    }

    private fun JSONObject.optDoubleList(key: String, size: Int): List<Double?> {
        val arr = optJSONArray(key) ?: return List(size) { null }
        return List(size) { idx ->
            if (idx >= arr.length() || arr.isNull(idx)) null else arr.optDouble(idx)
        }
    }

    private fun JSONObject.optIntList(key: String, size: Int): List<Int?> {
        val arr = optJSONArray(key) ?: return List(size) { null }
        return List(size) { idx ->
            if (idx >= arr.length() || arr.isNull(idx)) null else arr.optInt(idx)
        }
    }

    // ---- Color ramps & GeoJSON builders ----

    fun buildWeatherGridGeoJson(
        mode: WeatherOverlayMode,
        payload: WeatherCachePayload,
        hourOffset: Int,
        weatherUnit: WeatherUnit,
        subModes: WeatherSubModeSelection = WeatherSubModeSelection()
    ): FeatureCollection {
        if (mode == WeatherOverlayMode.NONE) return FeatureCollection.fromFeatures(emptyList())

        val isMacroGlobal = mode != WeatherOverlayMode.AQI &&
            payload.globalGridPoints.isNotEmpty() &&
            payload.gridSpanDeg >= 45.0
        val sourceCoords: List<Pair<Double, Double>> = when {
            mode == WeatherOverlayMode.AQI -> payload.aqiPoints.mapNotNull { pt ->
                if (pt.usAqi == null || !pt.latitude.isFinite() || !pt.longitude.isFinite()) null
                else pt.latitude to pt.longitude
            }
            isMacroGlobal -> payload.globalGridPoints.mapNotNull { pt ->
                if (!pt.latitude.isFinite() || !pt.longitude.isFinite()) null
                else pt.latitude to pt.longitude
            }
            else -> payload.gridPoints.ifEmpty { payload.globalGridPoints }.mapNotNull { pt ->
                if (!pt.latitude.isFinite() || !pt.longitude.isFinite()) null
                else pt.latitude to pt.longitude
            }
        }
        if (sourceCoords.isEmpty()) return FeatureCollection.fromFeatures(emptyList())

        val refLon = if (isMacroGlobal) 0.0 else payload.centerLon
        var minLat = Double.POSITIVE_INFINITY
        var maxLat = Double.NEGATIVE_INFINITY
        var minLonRel = Double.POSITIVE_INFINITY
        var maxLonRel = Double.NEGATIVE_INFINITY
        for ((lat, lon) in sourceCoords) {
            val rel = wrapLonDelta(lon, refLon)
            if (lat < minLat) minLat = lat
            if (lat > maxLat) maxLat = lat
            if (rel < minLonRel) minLonRel = rel
            if (rel > maxLonRel) maxLonRel = rel
        }

        // Anchor weather badges to real spaced cities instead of forming a raw 5x5 dot mesh
        val minSepDeg = if (isMacroGlobal) 20.0 else (payload.gridSpanDeg * 0.21).coerceAtLeast(0.18)
        val cities = WeatherCityCatalog.pickVisibleCities(
            minLat = minLat,
            maxLat = maxLat,
            centerLon = refLon,
            minLonRel = minLonRel,
            maxLonRel = maxLonRel,
            minSepDeg = minSepDeg,
            maxCount = if (isMacroGlobal) 24 else 14
        )

        val anchors: List<Triple<Double, Double, String>> = if (cities.isNotEmpty()) {
            cities.map { Triple(it.lat, it.lon, it.name) }
        } else {
            // Very zoomed-in rural/ocean view: show a single center readout rather than a mesh
            listOf(Triple(payload.centerLat, payload.centerLon, ""))
        }

        val features = anchors.mapNotNull { (lat, lon, cityName) ->
            val (label, color, radius) = when (mode) {
                WeatherOverlayMode.AQI -> {
                    val aqi = WeatherRasterEngine.sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes)
                        ?: return@mapNotNull null
                    val rounded = aqi.toInt().coerceAtLeast(0)
                    Triple(rounded.toString(), WeatherRasterEngine.badgeHexFor(mode, aqi, subModes), 14.5)
                }
                WeatherOverlayMode.TEMP -> {
                    val c = WeatherRasterEngine.sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes)
                        ?: return@mapNotNull null
                    Triple(weatherUnit.formatTempShort(c), WeatherRasterEngine.badgeHexFor(mode, c, subModes), 14.5)
                }
                WeatherOverlayMode.PRECIP, WeatherOverlayMode.RADAR -> {
                    val mm = WeatherRasterEngine.sampleScalarAt(WeatherOverlayMode.PRECIP, payload, hourOffset, lat, lon, subModes)
                        ?: 0.0
                    val prob = WeatherRasterEngine.samplePrecipProbAt(payload, hourOffset, lat, lon)?.toInt() ?: 0
                    if (mm < 0.10 && prob < 50) return@mapNotNull null
                    val txt = if (mm >= 0.10) weatherUnit.formatPrecip(mm) else "$prob%"
                    Triple(txt, WeatherRasterEngine.badgeHexFor(WeatherOverlayMode.PRECIP, mm.coerceAtLeast(0.25), subModes), 15.0)
                }
                WeatherOverlayMode.WIND -> {
                    val vec = WeatherRasterEngine.sampleWindVector(payload, hourOffset, lat, lon)
                        ?: return@mapNotNull null
                    val vecSpd = sqrt(vec.first * vec.first + vec.second * vec.second)
                    val scalarKmh = if (subModes.wind == WindSubMode.GUSTS) {
                        WeatherRasterEngine.sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes) ?: (vecSpd * 1.38)
                    } else {
                        vecSpd
                    }
                    val fromDeg = ((atan2(-vec.first, -vec.second) * 180.0 / PI) + 360.0) % 360.0
                    val speedNum = if (weatherUnit == WeatherUnit.FAHRENHEIT) {
                        "%.0f".format(Locale.US, scalarKmh * 0.621371)
                    } else {
                        "%.0f".format(Locale.US, scalarKmh)
                    }
                    val arrow = WeatherRasterEngine.windFlowArrow(fromDeg)
                    Triple("$speedNum $arrow", WeatherRasterEngine.badgeHexFor(mode, scalarKmh, subModes), 15.5)
                }
                WeatherOverlayMode.CLOUDS -> {
                    val pct = WeatherRasterEngine.sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes)?.toInt()
                        ?: return@mapNotNull null
                    if (pct < 15) return@mapNotNull null
                    Triple("$pct%", WeatherRasterEngine.badgeHexFor(mode, pct.toDouble(), subModes), 14.5)
                }
                WeatherOverlayMode.PRESSURE -> {
                    val hpa = WeatherRasterEngine.sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes)
                        ?: return@mapNotNull null
                    Triple("%.0f".format(Locale.US, hpa), WeatherRasterEngine.badgeHexFor(mode, hpa, subModes), 16.0)
                }
                WeatherOverlayMode.HUMIDITY -> {
                    val value = WeatherRasterEngine.sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes)
                        ?: return@mapNotNull null
                    val text = when (subModes.humidity) {
                        HumiditySubMode.RELATIVE -> "${value.toInt()}%"
                        HumiditySubMode.DEW_POINT, HumiditySubMode.WET_BULB -> weatherUnit.formatTempShort(value)
                    }
                    Triple(text, WeatherRasterEngine.badgeHexFor(mode, value, subModes), 14.5)
                }
                WeatherOverlayMode.UV -> {
                    val uv = (WeatherRasterEngine.sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes)
                        ?: return@mapNotNull null).coerceAtLeast(0.0)
                    // Always display UV badges including 0.0 at night so UV mode is never blank
                    Triple("%.1f".format(Locale.US, uv), WeatherRasterEngine.badgeHexFor(mode, uv, subModes), 14.5)
                }
                else -> return@mapNotNull null
            }
            val (textColor, haloColor) = WeatherRasterEngine.badgeTextColorsFor(color)
            Feature.fromGeometry(Point.fromLngLat(lon, lat)).apply {
                addStringProperty("label", label)
                addStringProperty("city", cityName)
                addStringProperty("color", color)
                addStringProperty("textColor", textColor)
                addStringProperty("haloColor", haloColor)
                addNumberProperty("radius", radius)
            }
        }
        return FeatureCollection.fromFeatures(features)
    }

    private fun wrapLonDelta(lon: Double, refLon: Double): Double {
        var d = lon - refLon
        while (d > 180.0) d -= 360.0
        while (d < -180.0) d += 360.0
        return d
    }

    fun buildWildfiresGeoJson(hazards: List<HazardEvent>): FeatureCollection =
        FeatureCollection.fromFeatures(
            hazards.filter { it.category == HazardCategory.WILDFIRE }.map { ev ->
                Feature.fromGeometry(Point.fromLngLat(ev.longitude, ev.latitude)).apply {
                    addStringProperty("event_id", ev.id)
                    addStringProperty("title", ev.title)
                }
            }
        )

    fun buildCycloneTracksGeoJson(hazards: List<HazardEvent>): FeatureCollection =
        FeatureCollection.fromFeatures(
            hazards.filter { it.category == HazardCategory.CYCLONE && it.trackPoints.size >= 2 }.map { ev ->
                Feature.fromGeometry(
                    LineString.fromLngLats(
                        ev.trackPoints.map { Point.fromLngLat(it.longitude, it.latitude) }
                    )
                ).apply {
                    addStringProperty("event_id", ev.id)
                    addStringProperty("title", ev.title)
                }
            }
        )

    fun buildCycloneEyesGeoJson(hazards: List<HazardEvent>): FeatureCollection =
        FeatureCollection.fromFeatures(
            hazards.filter { it.category == HazardCategory.CYCLONE }.map { ev ->
                val badge = ev.magnitudeValue?.let { v ->
                    "${ev.title} (${v.toInt()} ${ev.magnitudeUnit ?: "kts"})"
                } ?: ev.title
                Feature.fromGeometry(Point.fromLngLat(ev.longitude, ev.latitude)).apply {
                    addStringProperty("event_id", ev.id)
                    addStringProperty("label", badge)
                }
            }
        )

    private fun tempHex(c: Double): String = when {
        c <= 0.0 -> "#3B82F6"
        c <= 10.0 -> "#06B6D4"
        c <= 20.0 -> "#22C55E"
        c <= 28.0 -> "#F59E0B"
        c <= 35.0 -> "#F97316"
        else -> "#EF4444"
    }

    private fun windHex(kmh: Double): String = when {
        kmh < 12.0 -> "#38BDF8"
        kmh < 28.0 -> "#22C55E"
        kmh < 48.0 -> "#F59E0B"
        kmh < 72.0 -> "#F97316"
        else -> "#EC4899"
    }

    private fun precipHex(mm: Double, prob: Int): String = when {
        mm >= 8.0 -> "#A855F7"
        mm >= 3.0 -> "#2563EB"
        mm >= 0.5 -> "#06B6D4"
        prob >= 50 -> "#38BDF8"
        else -> "#64748B"
    }

    private fun aqiHex(aqi: Int): String = when {
        aqi <= 50 -> "#22C55E"
        aqi <= 100 -> "#EAB308"
        aqi <= 150 -> "#F97316"
        aqi <= 200 -> "#EF4444"
        else -> "#A855F7"
    }

    private fun cloudHex(pct: Int): String = when {
        pct < 20 -> "#38BDF8"
        pct < 50 -> "#94A3B8"
        pct < 80 -> "#64748B"
        else -> "#475569"
    }

    private fun pressureHex(hpa: Double): String = when {
        hpa < 995.0 -> "#EC4899"
        hpa < 1006.0 -> "#F59E0B"
        hpa < 1018.0 -> "#22C55E"
        else -> "#38BDF8"
    }

    private fun humidityHex(pct: Int): String = when {
        pct < 30 -> "#F59E0B"
        pct < 60 -> "#22C55E"
        pct < 80 -> "#06B6D4"
        else -> "#2563EB"
    }

    private fun uvHex(uv: Double): String = when {
        uv < 3.0 -> "#22C55E"
        uv < 6.0 -> "#EAB308"
        uv < 8.0 -> "#F97316"
        uv < 11.0 -> "#EF4444"
        else -> "#A855F7"
    }

    // ---- Custom MapLibre marker bitmaps ----

    fun createFirePinBitmap(density: Float): Bitmap {
        val sz = (32 * density).toInt().coerceAtLeast(32)
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sz / 2f
        val cy = sz / 2f
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 255, 87, 34)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, sz * 0.46f, halo)
        val outer = Path().apply {
            moveTo(cx, sz * 0.14f)
            cubicTo(sz * 0.80f, sz * 0.46f, sz * 0.80f, sz * 0.82f, cx, sz * 0.86f)
            cubicTo(sz * 0.20f, sz * 0.82f, sz * 0.20f, sz * 0.46f, cx, sz * 0.14f)
            close()
        }
        val flamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF5722")
            style = Paint.Style.FILL
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * density
        }
        canvas.drawPath(outer, stroke)
        canvas.drawPath(outer, flamePaint)
        val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FEF08A")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, sz * 0.64f, sz * 0.14f, inner)
        return bmp
    }

    fun createCycloneEyeBitmap(density: Float): Bitmap {
        val sz = (36 * density).toInt().coerceAtLeast(36)
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sz / 2f
        val cy = sz / 2f
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 236, 72, 153)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, sz * 0.47f, halo)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EC4899")
            style = Paint.Style.STROKE
            strokeWidth = 3.2f * density
            strokeCap = Paint.Cap.ROUND
        }
        val r = sz * 0.28f
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        canvas.drawArc(oval, -20f, 120f, false, ring)
        canvas.drawArc(oval, 160f, 120f, false, ring)
        val arm = Path().apply {
            moveTo(cx + r * 0.9f, cy - r * 0.3f)
            quadTo(cx + r * 1.45f, cy - r * 1.0f, cx + r * 0.2f, cy - r * 1.25f)
        }
        canvas.drawPath(arm, ring)
        val arm2 = Path().apply {
            moveTo(cx - r * 0.9f, cy + r * 0.3f)
            quadTo(cx - r * 1.45f, cy + r * 1.0f, cx - r * 0.2f, cy + r * 1.25f)
        }
        canvas.drawPath(arm2, ring)
        val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, sz * 0.11f, eye)
        return bmp
    }

    fun createWindArrowBitmap(density: Float): Bitmap {
        val sz = (28 * density).toInt().coerceAtLeast(28)
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sz / 2f
        val p = Path().apply {
            moveTo(cx, sz * 0.12f)
            lineTo(sz * 0.74f, sz * 0.80f)
            lineTo(cx, sz * 0.64f)
            lineTo(sz * 0.26f, sz * 0.80f)
            close()
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38BDF8")
            style = Paint.Style.FILL
        }
        canvas.drawPath(p, stroke)
        canvas.drawPath(p, fill)
        return bmp
    }
}

/**
 * Offline-first disk cache storing fetched weather predictions, AQI grid,
 * RainViewer radar metadata, and NASA EONET wildfire/cyclone snapshots in JSON.
 */
object WeatherCacheStore {
    private const val DIR_NAME = "weather_cache"
    private const val FILE_PAYLOAD = "prediction_bundle.json"

    private fun cacheFile(context: Context): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, FILE_PAYLOAD)
    }

    suspend fun save(context: Context, payload: WeatherCachePayload) = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().apply {
                put("tz", "GMT")
                if (!payload.timezoneId.isNullOrBlank()) put("timezoneId", payload.timezoneId)
                put("centerLat", payload.centerLat)
                put("centerLon", payload.centerLon)
                put("gridSpanDeg", payload.gridSpanDeg)
                put("fetchedAtMs", payload.fetchedAtMs)
                put("aqiFetchedAtMs", payload.aqiFetchedAtMs)
                put("radarFetchedAtMs", payload.radarFetchedAtMs)
                put("hazardsFetchedAtMs", payload.hazardsFetchedAtMs)
                put("rainViewerHost", payload.rainViewerHost)
                put("rainViewerFrames", JSONArray().apply {
                    payload.rainViewerFrames.forEach { f ->
                        put(JSONObject().apply {
                            put("t", f.timeEpochSec)
                            put("p", f.path)
                            put("fc", f.isForecast)
                        })
                    }
                })
                put("aqiPoints", JSONArray().apply {
                    payload.aqiPoints.forEach { a ->
                        put(JSONObject().apply {
                            put("lat", a.latitude)
                            put("lon", a.longitude)
                            if (a.usAqi != null) put("aqi", a.usAqi)
                            if (a.pm25 != null) put("pm25", a.pm25)
                            if (a.pm10 != null) put("pm10", a.pm10)
                            if (a.hourlyTimesIso.isNotEmpty()) {
                                put("times", JSONArray(a.hourlyTimesIso))
                                put("haqi", JSONArray(a.hourlyUsAqi.map { it ?: JSONObject.NULL }))
                            }
                        })
                    }
                })
                put("hazards", JSONArray().apply {
                    payload.hazards.forEach { h ->
                        put(JSONObject().apply {
                            put("id", h.id)
                            put("title", h.title)
                            put("cat", h.category.name)
                            put("lat", h.latitude)
                            put("lon", h.longitude)
                            put("date", h.latestDateIso)
                            if (h.magnitudeValue != null) put("mag", h.magnitudeValue)
                            if (h.magnitudeUnit != null) put("unit", h.magnitudeUnit)
                            if (h.alertLevel != null) put("alertLevel", h.alertLevel)
                            if (h.categoryLabel != null) put("categoryLabel", h.categoryLabel)
                            if (h.scheduleStartIso != null) put("scheduleStart", h.scheduleStartIso)
                            if (h.scheduleEndIso != null) put("scheduleEnd", h.scheduleEndIso)
                            put("sourceName", h.sourceName)
                            if (h.summary != null) put("summary", h.summary)
                            if (h.instructions != null) put("instructions", h.instructions)
                            if (h.isTornado) put("isTornado", true)
                            put("track", JSONArray().apply {
                                h.trackPoints.forEach { tp ->
                                    put(JSONObject().apply {
                                        put("lat", tp.latitude)
                                        put("lon", tp.longitude)
                                        put("d", tp.dateIso)
                                        if (tp.magnitudeValue != null) put("m", tp.magnitudeValue)
                                        if (tp.magnitudeUnit != null) put("u", tp.magnitudeUnit)
                                    })
                                }
                            })
                        })
                    }
                })
                put("gridPoints", encodeGridPoints(payload.gridPoints))
                put("globalGridPoints", encodeGridPoints(payload.globalGridPoints))
                put("globalFetchedAtMs", payload.globalFetchedAtMs)
            }
            cacheFile(context).writeText(root.toString())
        }
    }

    private fun encodeGridPoints(list: List<WeatherGridPoint>): JSONArray = JSONArray().apply {
        list.forEach { g ->
            put(JSONObject().apply {
                put("lat", g.latitude)
                put("lon", g.longitude)
                put("times", JSONArray(g.timesIso))
                put("temp", JSONArray(g.tempC.map { it ?: JSONObject.NULL }))
                put("pmm", JSONArray(g.precipMm.map { it ?: JSONObject.NULL }))
                put("pprob", JSONArray(g.precipProbPct.map { it ?: JSONObject.NULL }))
                put("wspd", JSONArray(g.windKmh.map { it ?: JSONObject.NULL }))
                put("wdir", JSONArray(g.windDirDeg.map { it ?: JSONObject.NULL }))
                put("cld", JSONArray(g.cloudPct.map { it ?: JSONObject.NULL }))
                put("hum", JSONArray(g.humidityPct.map { it ?: JSONObject.NULL }))
                put("pres", JSONArray(g.pressureHpa.map { it ?: JSONObject.NULL }))
                put("uv", JSONArray(g.uvIndex.map { it ?: JSONObject.NULL }))
                put("code", JSONArray(g.weatherCode.map { it ?: JSONObject.NULL }))
                if (g.windGustKmh.isNotEmpty()) put("wgst", JSONArray(g.windGustKmh.map { it ?: JSONObject.NULL }))
                if (g.apparentTempC.isNotEmpty()) put("app", JSONArray(g.apparentTempC.map { it ?: JSONObject.NULL }))
                if (g.dewPointC.isNotEmpty()) put("dewp", JSONArray(g.dewPointC.map { it ?: JSONObject.NULL }))
                if (g.wetBulbC.isNotEmpty()) put("wb", JSONArray(g.wetBulbC.map { it ?: JSONObject.NULL }))
            })
        }
    }

    private fun decodeGridPoints(arr: JSONArray?): List<WeatherGridPoint> {
        if (arr == null) return emptyList()
        val out = ArrayList<WeatherGridPoint>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val timesArr = o.optJSONArray("times") ?: continue
            val size = timesArr.length()
            val temp = o.nullableDoubles("temp", size)
            val wind = o.nullableDoubles("wspd", size)
            val hum = o.nullableInts("hum", size)
            val rawGust = if (o.has("wgst")) o.nullableDoubles("wgst", size) else List(size) { wind.getOrNull(it)?.times(1.38) }
            val rawApp = if (o.has("app")) o.nullableDoubles("app", size) else List(size) {
                WeatherLayerClient.computeApparentTemp(temp.getOrNull(it), hum.getOrNull(it), wind.getOrNull(it))
            }
            val rawDew = if (o.has("dewp")) o.nullableDoubles("dewp", size) else List(size) {
                WeatherLayerClient.computeMagnusDewPoint(temp.getOrNull(it), hum.getOrNull(it))
            }
            val rawWb = if (o.has("wb")) o.nullableDoubles("wb", size) else List(size) {
                WeatherLayerClient.computeStullWetBulb(temp.getOrNull(it), hum.getOrNull(it))
            }
            out.add(
                WeatherGridPoint(
                    latitude = o.optDouble("lat"),
                    longitude = o.optDouble("lon"),
                    timesIso = List(size) { timesArr.optString(it) },
                    tempC = temp,
                    precipMm = o.nullableDoubles("pmm", size),
                    precipProbPct = o.nullableInts("pprob", size),
                    windKmh = wind,
                    windDirDeg = o.nullableDoubles("wdir", size),
                    cloudPct = o.nullableInts("cld", size),
                    humidityPct = hum,
                    pressureHpa = o.nullableDoubles("pres", size),
                    uvIndex = o.nullableDoubles("uv", size),
                    weatherCode = o.nullableInts("code", size),
                    windGustKmh = rawGust,
                    apparentTempC = rawApp,
                    dewPointC = rawDew,
                    wetBulbC = rawWb
                )
            )
        }
        return out
    }

    suspend fun load(context: Context): WeatherCachePayload? = withContext(Dispatchers.IO) {
        val file = cacheFile(context)
        if (!file.exists()) return@withContext null
        runCatching {
            val root = JSONObject(file.readText())
            if (root.optString("tz") != "GMT") return@withContext null
            val frames = mutableListOf<RainViewerFrame>()
            root.optJSONArray("rainViewerFrames")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    frames.add(RainViewerFrame(o.optLong("t"), o.optString("p"), o.optBoolean("fc")))
                }
            }
            val aqis = mutableListOf<AqiGridPoint>()
            root.optJSONArray("aqiPoints")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val timesArr = o.optJSONArray("times")
                    val size = timesArr?.length() ?: 0
                    val hTimes = if (timesArr != null) List(size) { timesArr.optString(it) } else emptyList()
                    val hAqi = if (size > 0) o.nullableInts("haqi", size) else emptyList()
                    aqis.add(
                        AqiGridPoint(
                            latitude = o.optDouble("lat"),
                            longitude = o.optDouble("lon"),
                            usAqi = if (o.has("aqi") && !o.isNull("aqi")) o.optInt("aqi") else null,
                            pm25 = if (o.has("pm25") && !o.isNull("pm25")) o.optDouble("pm25").takeIf { it.isFinite() } else null,
                            pm10 = if (o.has("pm10") && !o.isNull("pm10")) o.optDouble("pm10").takeIf { it.isFinite() } else null,
                            hourlyTimesIso = hTimes,
                            hourlyUsAqi = hAqi
                        )
                    )
                }
            }
            val hazards = mutableListOf<HazardEvent>()
            root.optJSONArray("hazards")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val cat = runCatching { HazardCategory.valueOf(o.optString("cat")) }.getOrNull() ?: continue
                    val tps = mutableListOf<HazardTrackPoint>()
                    o.optJSONArray("track")?.let { tArr ->
                        for (j in 0 until tArr.length()) {
                            val to = tArr.optJSONObject(j) ?: continue
                            tps.add(
                                HazardTrackPoint(
                                    latitude = to.optDouble("lat"),
                                    longitude = to.optDouble("lon"),
                                    dateIso = to.optString("d"),
                                    magnitudeValue = if (to.has("m") && !to.isNull("m")) to.optDouble("m").takeIf { it.isFinite() } else null,
                                    magnitudeUnit = to.optString("u").takeIf { it.isNotBlank() && it != "null" }
                                )
                            )
                        }
                    }
                    hazards.add(
                        HazardEvent(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            category = cat,
                            latitude = o.optDouble("lat"),
                            longitude = o.optDouble("lon"),
                            latestDateIso = o.optString("date"),
                            magnitudeValue = if (o.has("mag") && !o.isNull("mag")) o.optDouble("mag").takeIf { it.isFinite() } else null,
                            magnitudeUnit = o.optString("unit").takeIf { it.isNotBlank() && it != "null" },
                            trackPoints = tps,
                            alertLevel = o.optString("alertLevel").takeIf { it.isNotBlank() && it != "null" },
                            categoryLabel = o.optString("categoryLabel").takeIf { it.isNotBlank() && it != "null" },
                            scheduleStartIso = o.optString("scheduleStart").takeIf { it.isNotBlank() && it != "null" },
                            scheduleEndIso = o.optString("scheduleEnd").takeIf { it.isNotBlank() && it != "null" },
                            sourceName = o.optString("sourceName").takeIf { it.isNotBlank() } ?: "NASA EONET",
                            summary = o.optString("summary").takeIf { it.isNotBlank() && it != "null" },
                            instructions = o.optString("instructions").takeIf { it.isNotBlank() && it != "null" },
                            isTornado = o.optBoolean("isTornado", false)
                        )
                    )
                }
            }
            val grids = decodeGridPoints(root.optJSONArray("gridPoints"))
            val globalGrids = decodeGridPoints(root.optJSONArray("globalGridPoints"))
            WeatherCachePayload(
                gridPoints = grids,
                globalGridPoints = globalGrids,
                aqiPoints = aqis,
                hazards = hazards,
                rainViewerHost = root.optString("rainViewerHost"),
                rainViewerFrames = frames,
                centerLat = root.optDouble("centerLat"),
                centerLon = root.optDouble("centerLon"),
                gridSpanDeg = root.optDouble("gridSpanDeg", 6.0),
                fetchedAtMs = root.optLong("fetchedAtMs"),
                globalFetchedAtMs = root.optLong("globalFetchedAtMs"),
                aqiFetchedAtMs = root.optLong("aqiFetchedAtMs"),
                radarFetchedAtMs = root.optLong("radarFetchedAtMs"),
                hazardsFetchedAtMs = root.optLong("hazardsFetchedAtMs"),
                timezoneId = root.optString("timezoneId").takeIf { it.isNotBlank() && it != "null" },
                isFromCache = true
            )
        }.getOrNull()
    }

    fun getStatus(context: Context, payload: WeatherCachePayload?): WeatherCacheStatus {
        val file = cacheFile(context)
        val size = if (file.exists()) file.length() else 0L
        val latestTs = listOfNotNull(
            payload?.fetchedAtMs?.takeIf { it > 0L },
            payload?.globalFetchedAtMs?.takeIf { it > 0L },
            payload?.aqiFetchedAtMs?.takeIf { it > 0L },
            payload?.hazardsFetchedAtMs?.takeIf { it > 0L },
            payload?.radarFetchedAtMs?.takeIf { it > 0L }
        ).maxOrNull() ?: 0L
        val wildfires = payload?.hazards?.count { it.category == HazardCategory.WILDFIRE } ?: 0
        val cyclones = payload?.hazards?.count { it.category == HazardCategory.CYCLONE } ?: 0
        return WeatherCacheStatus(
            exists = file.exists() || latestTs > 0L,
            fetchedAtMs = latestTs,
            sizeBytes = size,
            hasGrid = !payload?.gridPoints.isNullOrEmpty() || !payload?.globalGridPoints.isNullOrEmpty(),
            hasAqi = !payload?.aqiPoints.isNullOrEmpty(),
            hasRadar = !payload?.rainViewerFrames.isNullOrEmpty(),
            wildfiresCount = wildfires,
            cyclonesCount = cyclones
        )
    }

    fun isStale(
        payload: WeatherCachePayload?,
        centerLat: Double,
        centerLon: Double,
        desiredZoom: Double? = null,
        visibleLatSpan: Double? = null,
        visibleLonSpan: Double? = null,
        maxAgeMs: Long = 20 * 60_000L
    ): Boolean {
        if (payload == null) return true
        val now = System.currentTimeMillis()
        if (payload.globalGridPoints.size < 280 || (now - payload.globalFetchedAtMs) > 30 * 60_000L) {
            return true
        }
        // On full-globe scale, fresh 360-pt globalGridPoints already covers Earth uniformly;
        // on continent scale, re-fetch a wide 7x7 regional grid if the cached regional grid is too small or far away.
        val isFullGlobeView = (desiredZoom != null && desiredZoom <= 3.6) ||
            (visibleLonSpan != null && visibleLonSpan >= 95.0)
        if (isFullGlobeView && payload.gridPoints.isNotEmpty() && (now - payload.globalFetchedAtMs) <= maxAgeMs) {
            return false
        }
        val isMacroView = (desiredZoom != null && desiredZoom <= 5.2) ||
            (visibleLonSpan != null && visibleLonSpan >= 45.0)
        if (
            isMacroView &&
            payload.gridPoints.isNotEmpty() &&
            payload.gridSpanDeg >= 28.0 &&
            (now - payload.globalFetchedAtMs) <= maxAgeMs &&
            GeoMath.haversineKm(payload.centerLat, payload.centerLon, centerLat, centerLon) <= 2200.0
        ) {
            return false
        }
        // Never let hazardsFetchedAtMs mask missing forecast grid data
        if (payload.gridPoints.isEmpty() || payload.fetchedAtMs <= 0L) return true
        if (now - payload.fetchedAtMs > maxAgeMs) return true

        // If we know the actual visible map viewport, check whether the cached grid fully covers it
        if (
            visibleLatSpan != null && visibleLatSpan.isFinite() && visibleLatSpan > 0.01 &&
            visibleLonSpan != null && visibleLonSpan.isFinite() && visibleLonSpan > 0.01
        ) {
            val refLon = payload.centerLon
            var minLat = Double.POSITIVE_INFINITY
            var maxLat = Double.NEGATIVE_INFINITY
            var minLonRel = Double.POSITIVE_INFINITY
            var maxLonRel = Double.NEGATIVE_INFINITY
            for (p in payload.gridPoints) {
                var dLon = p.longitude - refLon
                while (dLon > 180.0) dLon -= 360.0
                while (dLon < -180.0) dLon += 360.0
                if (p.latitude < minLat) minLat = p.latitude
                if (p.latitude > maxLat) maxLat = p.latitude
                if (dLon < minLonRel) minLonRel = dLon
                if (dLon > maxLonRel) maxLonRel = dLon
            }
            val cachedLatSpan = (maxLat - minLat).coerceAtLeast(0.1)
            val cachedLonSpan = (maxLonRel - minLonRel).coerceAtLeast(0.1)

            val padLat = (visibleLatSpan * 0.08).coerceAtLeast(0.05)
            val padLon = (visibleLonSpan * 0.08).coerceAtLeast(0.05)
            val visSouth = (centerLat - visibleLatSpan * 0.5 - padLat).coerceAtLeast(-82.0)
            val visNorth = (centerLat + visibleLatSpan * 0.5 + padLat).coerceAtMost(82.0)
            var relCenterLon = centerLon - refLon
            while (relCenterLon > 180.0) relCenterLon -= 360.0
            while (relCenterLon < -180.0) relCenterLon += 360.0
            val visWestRel = relCenterLon - visibleLonSpan * 0.5 - padLon
            val visEastRel = relCenterLon + visibleLonSpan * 0.5 + padLon

            val fitsLat = visSouth >= minLat && visNorth <= maxLat
            val fitsLon = cachedLonSpan >= 330.0 || (visWestRel >= minLonRel && visEastRel <= maxLonRel)
            val zoomMuchCloser = (cachedLatSpan / visibleLatSpan) > 3.6 && (cachedLonSpan / visibleLonSpan) > 3.6
            val zoomMuchWider = (visibleLatSpan > cachedLatSpan * 1.15 && cachedLatSpan < 36.0) ||
                (visibleLonSpan > cachedLonSpan * 1.15 && cachedLonSpan < 42.0)
            if (!fitsLat || !fitsLon || zoomMuchCloser || zoomMuchWider) return true
            return false
        }

        if (desiredZoom != null && payload.gridSpanDeg > 0.0) {
            val desiredSpan = WeatherLayerClient.buildGridCoords(centerLat, centerLon, desiredZoom).second
            val ratio = (desiredSpan / payload.gridSpanDeg).coerceAtLeast(payload.gridSpanDeg / desiredSpan)
            if (ratio >= 1.85) return true
        }
        val movedKm = GeoMath.haversineKm(payload.centerLat, payload.centerLon, centerLat, centerLon)
        val spanKm = (payload.gridSpanDeg * 111.0).coerceAtLeast(65.0)
        return movedKm > (spanKm * 0.28).coerceAtLeast(30.0)
    }

    suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
        val file = cacheFile(context)
        if (file.exists()) file.delete()
    }

    private fun JSONObject.nullableDoubles(key: String, size: Int): List<Double?> {
        val a = optJSONArray(key) ?: return List(size) { null }
        return List(size) { if (it >= a.length() || a.isNull(it)) null else a.optDouble(it) }
    }

    private fun JSONObject.nullableInts(key: String, size: Int): List<Int?> {
        val a = optJSONArray(key) ?: return List(size) { null }
        return List(size) { if (it >= a.length() || a.isNull(it)) null else a.optInt(it) }
    }
}
