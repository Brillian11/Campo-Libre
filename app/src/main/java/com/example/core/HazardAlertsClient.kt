package com.example.core

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class HazardPrecautionGuide(
    val id: String,
    val title: String,
    val categoryTag: String,
    val severityHint: String,
    val steps: List<String>
)

/**
 * Built-in offline precaution & response guides tailored to tropical cyclones,
 * tornadoes, severe storms/flash floods, and wildfire smoke exposure.
 */
object HazardPrecautionGuides {
    val all: List<HazardPrecautionGuide> = listOf(
        HazardPrecautionGuide(
            id = "cyclone",
            title = "Cyclone & Hurricane Precautions",
            categoryTag = "CYCLONE",
            severityHint = "Before landfall through eyewall passage",
            steps = listOf(
                "Move inland or to higher ground if inside a storm-surge or coastal flood zone.",
                "Charge phones, power banks, and radios; download offline maps before grid loss.",
                "Store at least 4 L of drinking water per person per day for 3 days plus non-perishable food.",
                "Stay indoors away from windows during peak winds; shelter in an interior room on the lowest dry floor.",
                "Do not walk or drive through floodwater — wait for official all-clear after the calm eye passes."
            )
        ),
        HazardPrecautionGuide(
            id = "tornado",
            title = "Tornado Immediate Shelter",
            categoryTag = "TORNADO",
            severityHint = "Minutes count — act immediately on Warning",
            steps = listOf(
                "Go immediately to a basement, storm cellar, or lowest-floor interior room without windows.",
                "Avoid mobile homes, vehicles, and wide-span roofs; seek sturdy building shelter instead.",
                "Cover head and neck with heavy blankets, mattress, or helmet to guard against flying debris.",
                "Keep shoes, flashlight, and whistle within reach in case you need to signal after impact.",
                "Watch for downed power lines and gas leaks before exiting damaged structures."
            )
        ),
        HazardPrecautionGuide(
            id = "severe_storm",
            title = "Severe Storm & Flash Flood Safety",
            categoryTag = "SEVERE",
            severityHint = "High wind, lightning & rapid runoff",
            steps = listOf(
                "Suspend ridge/exposed travel immediately if lightning is within 10 km (30 sec flash-to-bang).",
                "Avoid camping in dry creek beds, washes, or low valley bottoms during heavy upstream rain.",
                "Turn around rather than crossing flooded roads — 30 cm of moving water can sweep a vehicle.",
                "Secure loose gear, tarps, and awnings against sudden straight-line wind gusts."
            )
        ),
        HazardPrecautionGuide(
            id = "wildfire_smoke",
            title = "Wildfire Evacuation & Smoke",
            categoryTag = "WILDFIRE",
            severityHint = "Ember danger & hazardous PM2.5",
            steps = listOf(
                "Identify at least two exit routes away from the fire flank and prevailing wind direction.",
                "Wear a properly fitted N95/FFP2 respirator when AQI exceeds 150 or smoke visibility drops.",
                "Close vents/windows and run recirculating filtration if sheltering away from direct flames.",
                "Stage go-bags, ID/ICE card, water, and goggles early if placed on Watch/Ready notice."
            )
        )
    )
}

/**
 * Fetches supplementary no-API-key hazard alert feeds (GDACS global tropical cyclones
 * and NOAA/NWS active tornado/hurricane/severe storm warnings) plus detailed single-point
 * extended hourly + 7-day weather & hourly AQI telemetry for the Weather window.
 */
object HazardAlertsClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun fetchGdacsCyclones(): List<HazardEvent> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://www.gdacs.org/gdacsapi/api/events/geteventlist/SEARCH?eventlist=TC"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "CampoLibreAndroid/1.0 (offline-field-research)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val body = resp.body?.string().orEmpty()
                parseGdacsJson(body)
            }
        }.onFailure {
            Log.w("HazardAlertsClient", "GDACS TC fetch failed: ${it.message}")
        }.getOrDefault(emptyList())
    }

    private fun parseGdacsJson(body: String): List<HazardEvent> {
        val root = JSONObject(body)
        val features = root.optJSONArray("features") ?: return emptyList()
        val out = ArrayList<HazardEvent>()
        for (i in 0 until features.length().coerceAtMost(24)) {
            val feat = features.optJSONObject(i) ?: continue
            val geom = feat.optJSONObject("geometry") ?: continue
            val coords = geom.optJSONArray("coordinates") ?: continue
            if (geom.optString("type") != "Point" || coords.length() < 2) continue
            val lon = coords.optDouble(0, Double.NaN)
            val lat = coords.optDouble(1, Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            val props = feat.optJSONObject("properties") ?: continue
            val eventId = props.optString("eventid").ifBlank { i.toString() }
            val name = props.optString("name").ifBlank { props.optString("eventname").ifBlank { "Tropical Cyclone" } }
            val alertLevel = props.optString("alertlevel").replaceFirstChar { it.uppercase() }.ifBlank { "Green" }
            val fromDate = props.optString("fromdate").takeIf { it.isNotBlank() }
            val toDate = props.optString("todate").takeIf { it.isNotBlank() }
            val severityData = props.optJSONObject("severitydata")
            val sevVal = severityData?.optDouble("severity", Double.NaN)?.takeIf { it.isFinite() }
            val sevUnit = severityData?.optString("severityunit")?.takeIf { it.isNotBlank() } ?: "km/h"
            val sevText = severityData?.optString("severitytext")?.takeIf { it.isNotBlank() }
            val desc = props.optString("description").takeIf { it.isNotBlank() }
            val country = props.optString("country").takeIf { it.isNotBlank() }
            val catLabel = buildString {
                if (!sevText.isNullOrBlank()) append(sevText)
                else append("Tropical Cyclone")
            }
            out.add(
                HazardEvent(
                    id = "gdacs_tc_$eventId",
                    title = name,
                    category = HazardCategory.CYCLONE,
                    latitude = lat,
                    longitude = lon,
                    latestDateIso = toDate ?: fromDate.orEmpty(),
                    magnitudeValue = sevVal,
                    magnitudeUnit = sevUnit,
                    alertLevel = alertLevel,
                    categoryLabel = catLabel,
                    scheduleStartIso = fromDate,
                    scheduleEndIso = toDate,
                    sourceName = "GDACS",
                    summary = listOfNotNull(country?.let { "Region: $it" }, desc).joinToString(" · ").ifBlank { null },
                    instructions = "Monitor official basin bulletins, track cone updates, and follow coastal evacuation orders."
                )
            )
        }
        return out
    }

    suspend fun fetchNwsSevereAlerts(): List<HazardEvent> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.weather.gov/alerts/active?status=actual&message_type=alert"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "CampoLibreAndroid/1.0 (offline-field-research)")
                .header("Accept", "application/geo+json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val body = resp.body?.string().orEmpty()
                parseNwsAlertsJson(body)
            }
        }.onFailure {
            Log.w("HazardAlertsClient", "NWS alerts fetch failed: ${it.message}")
        }.getOrDefault(emptyList())
    }

    private fun parseNwsAlertsJson(body: String): List<HazardEvent> {
        val root = JSONObject(body)
        val features = root.optJSONArray("features") ?: return emptyList()
        val out = ArrayList<HazardEvent>()
        val keywords = listOf("tornado", "hurricane", "typhoon", "tropical", "severe thunderstorm", "storm surge")
        for (i in 0 until features.length()) {
            if (out.size >= 30) break
            val feat = features.optJSONObject(i) ?: continue
            val props = feat.optJSONObject("properties") ?: continue
            val eventType = props.optString("event").trim()
            val eventLower = eventType.lowercase(Locale.US)
            if (keywords.none { eventLower.contains(it) }) continue

            val centroid = extractGeoJsonCentroid(feat.optJSONObject("geometry")) ?: continue
            val severity = props.optString("severity").trim().ifBlank { "Moderate" }
            val areaDesc = props.optString("areaDesc").trim()
            val headline = props.optString("headline").trim().ifBlank { eventType }
            val instruction = props.optString("instruction").trim().takeIf { it.isNotBlank() }
            val onset = props.optString("onset").takeIf { it.isNotBlank() } ?: props.optString("effective").takeIf { it.isNotBlank() }
            val expires = props.optString("expires").takeIf { it.isNotBlank() }
            val id = props.optString("id").ifBlank { "nws_$i" }
            val alertBadge = when {
                eventLower.contains("warning") -> "Warning"
                eventLower.contains("watch") -> "Watch"
                severity.equals("Extreme", ignoreCase = true) -> "Red"
                severity.equals("Severe", ignoreCase = true) -> "Orange"
                else -> "Advisory"
            }
            out.add(
                HazardEvent(
                    id = "nws_${id.hashCode()}",
                    title = if (areaDesc.isNotBlank()) "$eventType — ${areaDesc.take(48)}" else eventType,
                    category = HazardCategory.CYCLONE,
                    latitude = centroid.first,
                    longitude = centroid.second,
                    latestDateIso = onset ?: expires.orEmpty(),
                    alertLevel = alertBadge,
                    categoryLabel = eventType,
                    scheduleStartIso = onset,
                    scheduleEndIso = expires,
                    sourceName = "NWS",
                    summary = headline,
                    instructions = instruction,
                    isTornado = eventLower.contains("tornado")
                )
            )
        }
        return out
    }

    private fun extractGeoJsonCentroid(geom: JSONObject?): Pair<Double, Double>? {
        if (geom == null) return null
        val type = geom.optString("type")
        val coords = geom.optJSONArray("coordinates") ?: return null
        return when (type) {
            "Point" -> {
                if (coords.length() < 2) return null
                val lon = coords.optDouble(0, Double.NaN)
                val lat = coords.optDouble(1, Double.NaN)
                if (lat.isNaN() || lon.isNaN()) null else lat to lon
            }
            "Polygon" -> averageRing(coords.optJSONArray(0))
            "MultiPolygon" -> averageRing(coords.optJSONArray(0)?.optJSONArray(0))
            else -> null
        }
    }

    private fun averageRing(ring: JSONArray?): Pair<Double, Double>? {
        if (ring == null || ring.length() == 0) return null
        var sumLat = 0.0
        var sumLon = 0.0
        var count = 0
        for (i in 0 until ring.length()) {
            val pt = ring.optJSONArray(i) ?: continue
            if (pt.length() >= 2) {
                sumLon += pt.optDouble(0, 0.0)
                sumLat += pt.optDouble(1, 0.0)
                count++
            }
        }
        return if (count > 0) (sumLat / count) to (sumLon / count) else null
    }

    fun isNearDuplicate(a: HazardEvent, b: HazardEvent): Boolean {
        if (a.id == b.id) return true
        if (a.category != b.category) return false
        val distKm = GeoMath.haversineKm(a.latitude, a.longitude, b.latitude, b.longitude)
        if (distKm < 250.0) return true
        val normA = a.title.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
        val normB = b.title.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
        if (normA.length >= 6 && normB.length >= 6 && (normA.contains(normB) || normB.contains(normA))) {
            return true
        }
        return false
    }

    fun formatIsoShort(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        val trimmed = iso.trim()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in formats) {
            val parsed = runCatching {
                val sdf = java.text.SimpleDateFormat(pattern, Locale.US)
                if (pattern.endsWith("'Z'")) {
                    sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                }
                sdf.parse(trimmed)
            }.getOrNull()
            if (parsed != null) {
                val outPattern = if (pattern == "yyyy-MM-dd") "MMM d" else "MMM d, HH:mm"
                return java.text.SimpleDateFormat(outPattern, Locale.getDefault()).format(parsed)
            }
        }
        return trimmed.take(16).replace('T', ' ')
    }
}

/**
 * Single-point extended forecast & hourly AQI client used by the Weather window.
 * Automatically resolves reverse-geocoded address and falls back to cached regional
 * grid data when offline.
 */
object ExtendedWeatherClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun fetch(
        lat: Double,
        lon: Double,
        isFromPin: Boolean,
        sourceTitle: String,
        forecastBaseUrl: String,
        fallbackPayload: WeatherCachePayload?
    ): ExtendedWeatherReport = coroutineScope {
        val geoDef = async(Dispatchers.IO) { LocationInfoClient.reverseGeocode(lat, lon) }
        val forecastDef = async(Dispatchers.IO) { fetchForecast(lat, lon, forecastBaseUrl) }
        val aqiDef = async(Dispatchers.IO) { fetchHourlyAqi(lat, lon) }

        val geo = geoDef.await()
        val fc = forecastDef.await()
        val aqi = aqiDef.await()

        if (fc != null) {
            val nowIdx = findCurrentHourIndex(fc.hourlyTimesIso, fc.timezoneId)
            val pressureNow = fc.hourlyPressureHpa.getOrNull(nowIdx) ?: fc.currentPressureHpa
            val pressureLater = fc.hourlyPressureHpa.getOrNull((nowIdx + 3).coerceAtMost(fc.hourlyPressureHpa.lastIndex.coerceAtLeast(0)))
            val pressureTrend = when {
                pressureNow == null || pressureLater == null -> "Steady"
                pressureLater - pressureNow >= 1.2 -> "Rising"
                pressureNow - pressureLater >= 1.2 -> "Falling"
                else -> "Steady"
            }
            val hourlyAqiAligned = if (aqi != null && aqi.hourlyAqi.isNotEmpty()) {
                val aqiStart = findCurrentHourIndex(aqi.hourlyTimesIso, fc.timezoneId)
                List(fc.hourlyTimesIso.size) { i ->
                    aqi.hourlyAqi.getOrNull(aqiStart + i - nowIdx)
                }
            } else emptyList()

            val fallbackDay = isLocalDaytime(fc.timezoneId)
            ExtendedWeatherReport(
                latitude = lat,
                longitude = lon,
                isFromPin = isFromPin,
                sourceTitle = sourceTitle,
                placeName = geo?.shortName,
                addressLine = geo?.fullAddress,
                tempC = fc.currentTempC ?: fc.hourlyTempC.getOrNull(nowIdx),
                apparentTempC = fc.currentApparentC ?: fc.hourlyApparentC.getOrNull(nowIdx),
                weatherCode = fc.currentCode ?: fc.hourlyWeatherCode.getOrNull(nowIdx),
                isDay = fc.currentIsDay ?: fallbackDay,
                humidityPct = fc.currentHumidityPct ?: fc.hourlyHumidityPct.getOrNull(nowIdx),
                dewPointC = fc.hourlyDewPointC.getOrNull(nowIdx),
                pressureHpa = pressureNow,
                pressureTrendLabel = pressureTrend,
                windSpeedKmh = fc.currentWindKmh ?: fc.hourlyWindKmh.getOrNull(nowIdx),
                windGustKmh = fc.currentWindGustKmh ?: fc.hourlyWindGustKmh.getOrNull(nowIdx),
                windDirDeg = fc.currentWindDirDeg ?: fc.hourlyWindDirDeg.getOrNull(nowIdx),
                cloudPct = fc.currentCloudPct ?: fc.hourlyCloudPct.getOrNull(nowIdx),
                visibilityM = fc.hourlyVisibilityM.getOrNull(nowIdx),
                uvIndex = fc.hourlyUvIndex.getOrNull(nowIdx),
                usAqi = aqi?.currentAqi ?: hourlyAqiAligned.getOrNull(nowIdx),
                pm25 = aqi?.currentPm25,
                pm10 = aqi?.currentPm10,
                sunriseIso = fc.dailyForecast.firstOrNull()?.sunrise,
                sunsetIso = fc.dailyForecast.firstOrNull()?.sunset,
                hourlyTimesIso = fc.hourlyTimesIso,
                hourlyTempC = fc.hourlyTempC,
                hourlyApparentC = fc.hourlyApparentC,
                hourlyPrecipMm = fc.hourlyPrecipMm,
                hourlyPrecipProbPct = fc.hourlyPrecipProbPct,
                hourlyWindKmh = fc.hourlyWindKmh,
                hourlyWindGustKmh = fc.hourlyWindGustKmh,
                hourlyWindDirDeg = fc.hourlyWindDirDeg,
                hourlyCloudPct = fc.hourlyCloudPct,
                hourlyHumidityPct = fc.hourlyHumidityPct,
                hourlyDewPointC = fc.hourlyDewPointC,
                hourlyPressureHpa = fc.hourlyPressureHpa,
                hourlyVisibilityM = fc.hourlyVisibilityM,
                hourlyUvIndex = fc.hourlyUvIndex,
                hourlyWeatherCode = fc.hourlyWeatherCode,
                hourlyAqi = hourlyAqiAligned,
                dailyForecast = fc.dailyForecast,
                timezoneId = fc.timezoneId,
                isOfflineFallback = false,
                fetchedAtMs = System.currentTimeMillis()
            )
        } else {
            // Graceful offline fallback from cached WeatherCachePayload grid
            val nearest = fallbackPayload?.gridPoints?.minByOrNull {
                GeoMath.haversineKm(lat, lon, it.latitude, it.longitude)
            }
            val nearestAqi = fallbackPayload?.aqiPoints?.minByOrNull {
                GeoMath.haversineKm(lat, lon, it.latitude, it.longitude)
            }
            val utcNowIdx = findCurrentHourIndex(nearest?.timesIso.orEmpty(), "GMT")
            ExtendedWeatherReport(
                latitude = lat,
                longitude = lon,
                isFromPin = isFromPin,
                sourceTitle = sourceTitle,
                placeName = geo?.shortName,
                addressLine = geo?.fullAddress,
                tempC = nearest?.tempC?.getOrNull(utcNowIdx) ?: nearest?.tempC?.firstOrNull(),
                apparentTempC = nearest?.apparentTempC?.getOrNull(utcNowIdx),
                weatherCode = nearest?.weatherCode?.getOrNull(utcNowIdx) ?: nearest?.weatherCode?.firstOrNull(),
                isDay = isLocalDaytime(fallbackPayload?.timezoneId),
                humidityPct = nearest?.humidityPct?.getOrNull(utcNowIdx) ?: nearest?.humidityPct?.firstOrNull(),
                pressureHpa = nearest?.pressureHpa?.getOrNull(utcNowIdx) ?: nearest?.pressureHpa?.firstOrNull(),
                windSpeedKmh = nearest?.windKmh?.getOrNull(utcNowIdx) ?: nearest?.windKmh?.firstOrNull(),
                windDirDeg = nearest?.windDirDeg?.getOrNull(utcNowIdx) ?: nearest?.windDirDeg?.firstOrNull(),
                cloudPct = nearest?.cloudPct?.getOrNull(utcNowIdx) ?: nearest?.cloudPct?.firstOrNull(),
                uvIndex = nearest?.uvIndex?.getOrNull(utcNowIdx) ?: nearest?.uvIndex?.firstOrNull(),
                usAqi = nearestAqi?.usAqi,
                pm25 = nearestAqi?.pm25,
                pm10 = nearestAqi?.pm10,
                hourlyTimesIso = nearest?.timesIso.orEmpty(),
                hourlyTempC = nearest?.tempC.orEmpty(),
                hourlyPrecipMm = nearest?.precipMm.orEmpty(),
                hourlyPrecipProbPct = nearest?.precipProbPct.orEmpty(),
                hourlyWindKmh = nearest?.windKmh.orEmpty(),
                hourlyWindDirDeg = nearest?.windDirDeg.orEmpty(),
                hourlyCloudPct = nearest?.cloudPct.orEmpty(),
                hourlyHumidityPct = nearest?.humidityPct.orEmpty(),
                hourlyPressureHpa = nearest?.pressureHpa.orEmpty(),
                hourlyUvIndex = nearest?.uvIndex.orEmpty(),
                hourlyWeatherCode = nearest?.weatherCode.orEmpty(),
                timezoneId = fallbackPayload?.timezoneId,
                isOfflineFallback = true,
                fetchedAtMs = fallbackPayload?.fetchedAtMs ?: System.currentTimeMillis()
            )
        }
    }

    private fun resolveTimeZoneOrDefault(tzId: String?): java.util.TimeZone {
        val candidate = tzId?.trim().orEmpty()
        if (candidate.isNotBlank() && candidate != "null") {
            val tz = java.util.TimeZone.getTimeZone(candidate)
            if (tz.id.equals(candidate, ignoreCase = true) ||
                candidate.equals("GMT", ignoreCase = true) ||
                candidate.equals("UTC", ignoreCase = true) ||
                candidate.startsWith("GMT", ignoreCase = true) ||
                candidate.startsWith("UTC", ignoreCase = true)
            ) {
                return tz
            }
        }
        return java.util.TimeZone.getDefault()
    }

    private fun isLocalDaytime(tzId: String?): Boolean {
        val cal = java.util.Calendar.getInstance(resolveTimeZoneOrDefault(tzId))
        return cal.get(java.util.Calendar.HOUR_OF_DAY) in 6..17
    }

    internal fun findCurrentHourIndex(timesIso: List<String>, timezoneId: String? = null): Int {
        if (timesIso.isEmpty()) return 0
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US).apply {
            timeZone = resolveTimeZoneOrDefault(timezoneId)
        }
        val nowHourPrefix = fmt.format(java.util.Date())
        val exact = timesIso.indexOfFirst { it.startsWith(nowHourPrefix) }
        return if (exact >= 0) exact else 0
    }

    private data class RawForecast(
        val timezoneId: String?,
        val currentTempC: Double?,
        val currentApparentC: Double?,
        val currentCode: Int?,
        val currentIsDay: Boolean?,
        val currentHumidityPct: Int?,
        val currentPressureHpa: Double?,
        val currentWindKmh: Double?,
        val currentWindGustKmh: Double?,
        val currentWindDirDeg: Double?,
        val currentCloudPct: Int?,
        val hourlyTimesIso: List<String>,
        val hourlyTempC: List<Double?>,
        val hourlyApparentC: List<Double?>,
        val hourlyPrecipMm: List<Double?>,
        val hourlyPrecipProbPct: List<Int?>,
        val hourlyWindKmh: List<Double?>,
        val hourlyWindGustKmh: List<Double?>,
        val hourlyWindDirDeg: List<Double?>,
        val hourlyCloudPct: List<Int?>,
        val hourlyHumidityPct: List<Int?>,
        val hourlyDewPointC: List<Double?>,
        val hourlyPressureHpa: List<Double?>,
        val hourlyVisibilityM: List<Double?>,
        val hourlyUvIndex: List<Double?>,
        val hourlyWeatherCode: List<Int?>,
        val dailyForecast: List<DailyForecastDay>
    )

    private data class RawAqi(
        val currentAqi: Int?,
        val currentPm25: Double?,
        val currentPm10: Double?,
        val hourlyTimesIso: List<String>,
        val hourlyAqi: List<Int?>
    )

    private fun fetchForecast(lat: Double, lon: Double, forecastBaseUrl: String): RawForecast? = runCatching {
        val base = forecastBaseUrl.trim().takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        } ?: WeatherDataSource.OPEN_METEO.baseUrl
        val sep = if (base.contains("?")) "&" else "?"
        val url = String.format(
            Locale.US,
            "%s%slatitude=%.5f&longitude=%.5f" +
                "&current=temperature_2m,apparent_temperature,is_day,weather_code,relative_humidity_2m,pressure_msl,cloud_cover,wind_speed_10m,wind_gusts_10m,wind_direction_10m" +
                "&hourly=temperature_2m,apparent_temperature,precipitation,precipitation_probability,weather_code,cloud_cover,wind_speed_10m,wind_gusts_10m,wind_direction_10m,relative_humidity_2m,dew_point_2m,pressure_msl,visibility,uv_index" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,uv_index_max,sunrise,sunset" +
                "&forecast_days=7&timezone=auto",
            base, sep, lat, lon
        )
        val req = Request.Builder().url(url).header("User-Agent", "CampoLibreAndroid/1.0").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val obj = JSONObject(resp.body?.string().orEmpty())
            val timezoneId = obj.optString("timezone").takeIf { it.isNotBlank() && it != "null" }
            val cur = obj.optJSONObject("current")
            val hourly = obj.optJSONObject("hourly") ?: return@runCatching null
            val timesArr = hourly.optJSONArray("time") ?: return@runCatching null
            val size = timesArr.length()
            val times = List(size) { timesArr.optString(it) }

            val dailyList = mutableListOf<DailyForecastDay>()
            val daily = obj.optJSONObject("daily")
            val datesArr = daily?.optJSONArray("time")
            if (datesArr != null) {
                for (i in 0 until datesArr.length().coerceAtMost(7)) {
                    val d = datesArr.optString(i).takeIf { it.isNotBlank() } ?: continue
                    dailyList.add(
                        DailyForecastDay(
                            dateIso = d,
                            weatherCode = daily.optIntAt("weather_code", i),
                            tempMinC = daily.optDoubleAt("temperature_2m_min", i),
                            tempMaxC = daily.optDoubleAt("temperature_2m_max", i),
                            precipProbMaxPct = daily.optIntAt("precipitation_probability_max", i),
                            precipSumMm = daily.optDoubleAt("precipitation_sum", i),
                            windMaxKmh = daily.optDoubleAt("wind_speed_10m_max", i),
                            uvMax = daily.optDoubleAt("uv_index_max", i),
                            sunrise = daily.optJSONArray("sunrise")?.optString(i)?.takeIf { it.isNotBlank() },
                            sunset = daily.optJSONArray("sunset")?.optString(i)?.takeIf { it.isNotBlank() }
                        )
                    )
                }
            }

            RawForecast(
                timezoneId = timezoneId,
                currentTempC = cur?.optDoubleOrNull("temperature_2m"),
                currentApparentC = cur?.optDoubleOrNull("apparent_temperature"),
                currentCode = cur?.optIntOrNull("weather_code"),
                currentIsDay = cur?.optIntOrNull("is_day")?.let { it != 0 },
                currentHumidityPct = cur?.optIntOrNull("relative_humidity_2m"),
                currentPressureHpa = cur?.optDoubleOrNull("pressure_msl"),
                currentWindKmh = cur?.optDoubleOrNull("wind_speed_10m"),
                currentWindGustKmh = cur?.optDoubleOrNull("wind_gusts_10m"),
                currentWindDirDeg = cur?.optDoubleOrNull("wind_direction_10m"),
                currentCloudPct = cur?.optIntOrNull("cloud_cover"),
                hourlyTimesIso = times,
                hourlyTempC = hourly.optDoubleList("temperature_2m", size),
                hourlyApparentC = hourly.optDoubleList("apparent_temperature", size),
                hourlyPrecipMm = hourly.optDoubleList("precipitation", size),
                hourlyPrecipProbPct = hourly.optIntList("precipitation_probability", size),
                hourlyWindKmh = hourly.optDoubleList("wind_speed_10m", size),
                hourlyWindGustKmh = hourly.optDoubleList("wind_gusts_10m", size),
                hourlyWindDirDeg = hourly.optDoubleList("wind_direction_10m", size),
                hourlyCloudPct = hourly.optIntList("cloud_cover", size),
                hourlyHumidityPct = hourly.optIntList("relative_humidity_2m", size),
                hourlyDewPointC = hourly.optDoubleList("dew_point_2m", size),
                hourlyPressureHpa = hourly.optDoubleList("pressure_msl", size),
                hourlyVisibilityM = hourly.optDoubleList("visibility", size),
                hourlyUvIndex = hourly.optDoubleList("uv_index", size),
                hourlyWeatherCode = hourly.optIntList("weather_code", size),
                dailyForecast = dailyList
            )
        }
    }.onFailure {
        Log.w("HazardAlertsClient", "Extended forecast failed: ${it.message}")
    }.getOrNull()

    private fun fetchHourlyAqi(lat: Double, lon: Double): RawAqi? = runCatching {
        val url = String.format(
            Locale.US,
            "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=%.5f&longitude=%.5f" +
                "&current=us_aqi,pm2_5,pm10&hourly=us_aqi&forecast_days=2&timezone=auto",
            lat, lon
        )
        val req = Request.Builder().url(url).header("User-Agent", "CampoLibreAndroid/1.0").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val obj = JSONObject(resp.body?.string().orEmpty())
            val cur = obj.optJSONObject("current")
            val hourly = obj.optJSONObject("hourly")
            val tArr = hourly?.optJSONArray("time")
            val size = tArr?.length() ?: 0
            val times = if (tArr != null) List(size) { tArr.optString(it) } else emptyList()
            val aqis = if (hourly != null && size > 0) hourly.optIntList("us_aqi", size) else emptyList()
            RawAqi(
                currentAqi = cur?.optIntOrNull("us_aqi"),
                currentPm25 = cur?.optDoubleOrNull("pm2_5"),
                currentPm10 = cur?.optDoubleOrNull("pm10"),
                hourlyTimesIso = times,
                hourlyAqi = aqis
            )
        }
    }.onFailure {
        Log.w("HazardAlertsClient", "Hourly AQI failed: ${it.message}")
    }.getOrNull()

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key).takeIf { it.isFinite() } else null

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optDoubleAt(key: String, idx: Int): Double? {
        val arr = optJSONArray(key) ?: return null
        return if (idx < arr.length() && !arr.isNull(idx)) arr.optDouble(idx).takeIf { it.isFinite() } else null
    }

    private fun JSONObject.optIntAt(key: String, idx: Int): Int? {
        val arr = optJSONArray(key) ?: return null
        return if (idx < arr.length() && !arr.isNull(idx)) arr.optInt(idx) else null
    }

    private fun JSONObject.optDoubleList(key: String, size: Int): List<Double?> {
        val arr = optJSONArray(key) ?: return List(size) { null }
        return List(size) { if (it < arr.length() && !arr.isNull(it)) arr.optDouble(it).takeIf { v -> v.isFinite() } else null }
    }

    private fun JSONObject.optIntList(key: String, size: Int): List<Int?> {
        val arr = optJSONArray(key) ?: return List(size) { null }
        return List(size) { if (it < arr.length() && !arr.isNull(it)) arr.optInt(it) else null }
    }

    fun formatIsoShort(iso: String?): String {
        if (iso.isNullOrBlank()) return "—"
        return iso.replace("T", " ").take(16)
    }

    fun isNearDuplicate(a: HazardEvent, b: HazardEvent): Boolean =
        abs(a.latitude - b.latitude) < 1.5 && abs(a.longitude - b.longitude) < 1.5 &&
            a.category == b.category && a.title.take(10).equals(b.title.take(10), ignoreCase = true)
}
