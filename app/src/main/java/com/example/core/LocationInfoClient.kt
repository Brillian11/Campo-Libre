package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.floor

data class LocationInfoData(
    val latitude: Double,
    val longitude: Double,
    val isFromGps: Boolean,
    val gpsAccuracyM: Float? = null,
    val gpsSpeedMps: Float? = null,
    val gpsBearingDeg: Float? = null,
    val sourceTitle: String = "Current Location",
    val placeName: String? = null,
    val addressLine: String? = null,
    val elevationM: Double? = null,
    val elevationSource: String = "Unavailable",
    val temperatureC: Double? = null,
    val apparentTempC: Double? = null,
    val weatherCode: Int? = null,
    val weatherLabel: String? = null,
    val isDay: Boolean? = null,
    val humidityPct: Int? = null,
    val windSpeedKmh: Double? = null,
    val windDirDeg: Int? = null,
    val cloudPct: Int? = null,
    val sunrise: String? = null,
    val sunset: String? = null,
    val usAqi: Int? = null,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val aqiCategory: String? = null,
    val dailyForecast: List<DailyForecastDay> = emptyList(),
    val richDetails: PlaceRichDetails = PlaceRichDetails(),
    val timezoneId: String? = null,
    val isOfflineFallback: Boolean = false,
    val fetchedAtMs: Long = System.currentTimeMillis()
)

data class DailyForecastDay(
    val dateIso: String,
    val weatherCode: Int? = null,
    val tempMinC: Double? = null,
    val tempMaxC: Double? = null,
    val precipProbMaxPct: Int? = null,
    val precipSumMm: Double? = null,
    val windMaxKmh: Double? = null,
    val uvMax: Double? = null,
    val sunrise: String? = null,
    val sunset: String? = null
)

data class ReverseGeocodeResult(
    val shortName: String,
    val fullAddress: String,
    val placeType: String? = null
)

/**
 * Fetches free, no-API-key environmental & place details for a map coordinate:
 * - Reverse geocoded address via OpenStreetMap Nominatim
 * - Weather, wind, humidity, elevation & sun times via Open-Meteo Forecast API
 * - US AQI, PM2.5 & PM10 via Open-Meteo Air Quality API
 *
 * Designed offline-first: every call degrades gracefully so GPS coordinates,
 * accuracy, speed, bearing, and device elevation always remain available.
 */
object LocationInfoClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun reverseGeocode(lat: Double, lon: Double): ReverseGeocodeResult? =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = String.format(
                    Locale.US,
                    "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=18&addressdetails=1",
                    lat,
                    lon
                )
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "CampoLibreAndroid/1.0 (offline-field-research)")
                    .header("Accept-Language", Locale.getDefault().language.ifBlank { "en" })
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val body = resp.body?.string().orEmpty()
                    val obj = JSONObject(body)
                    val display = obj.optString("display_name").trim()
                    val name = obj.optString("name").trim()
                    val addr = obj.optJSONObject("address")
                    val shortName = when {
                        name.isNotBlank() -> name
                        addr != null -> listOfNotNull(
                            addr.optString("road").takeIf { it.isNotBlank() },
                            addr.optString("suburb").takeIf { it.isNotBlank() }
                                ?: addr.optString("village").takeIf { it.isNotBlank() }
                                ?: addr.optString("town").takeIf { it.isNotBlank() }
                                ?: addr.optString("city").takeIf { it.isNotBlank() }
                                ?: addr.optString("county").takeIf { it.isNotBlank() }
                        ).take(2).joinToString(", ").ifBlank {
                            display.substringBefore(",").trim()
                        }
                        else -> display.substringBefore(",").trim()
                    }.ifBlank { "Dropped Pin" }
                    if (display.isBlank() && shortName.isBlank()) return@runCatching null
                    val rawType = obj.optString("type").takeIf { it.isNotBlank() && it != "yes" }
                        ?: obj.optString("addresstype").takeIf { it.isNotBlank() && it != "yes" }
                        ?: obj.optString("category").takeIf { it.isNotBlank() }
                    val refinedType = refinePlaceTypeLabel(
                        rawType = rawType,
                        rawClass = obj.optString("category").ifBlank { obj.optString("class") },
                        placeName = shortName
                    )
                    ReverseGeocodeResult(
                        shortName = shortName,
                        fullAddress = display.ifBlank { GeoMath.formatCoord(lat, lon) },
                        placeType = refinedType
                    )
                }
            }.getOrNull()
        }

    suspend fun fetch(
        lat: Double,
        lon: Double,
        isFromGps: Boolean,
        sourceTitle: String,
        gpsFix: GpsFix?,
        forecastBaseUrl: String = WeatherDataSource.OPEN_METEO.baseUrl,
        wikipediaTag: String? = null,
        imageHintUrl: String? = null
    ): LocationInfoData = coroutineScope {
        val geocodeDef = async(Dispatchers.IO) { reverseGeocode(lat, lon) }
        val weatherDef = async(Dispatchers.IO) { fetchWeather(lat, lon, forecastBaseUrl) }
        val aqiDef = async(Dispatchers.IO) { fetchAirQuality(lat, lon) }
        val richDef = async(Dispatchers.IO) {
            PlaceDetailsEngine.fetchRichDetails(
                lat = lat,
                lon = lon,
                nameHint = sourceTitle,
                wikipediaTag = wikipediaTag,
                imageHintUrl = imageHintUrl
            )
        }

        val geo = geocodeDef.await()
        val weather = weatherDef.await()
        val aqi = aqiDef.await()
        val rich = richDef.await()

        val hasGpsAlt = isFromGps && gpsFix?.hasAltitude == true
        val eleValue = when {
            hasGpsAlt -> gpsFix!!.altitudeM
            weather?.elevationM != null -> weather.elevationM
            else -> null
        }
        val eleSource = when {
            hasGpsAlt -> "GPS"
            weather?.elevationM != null -> "DEM"
            else -> "Unavailable"
        }

        val genericTitles = setOf(
            "", "Current Location", "Dropped Pin", "Pinned Coordinate",
            "Shared Location", "Shared Map Location", "Map Area", "Spot Weather"
        )
        val trimmedSource = sourceTitle.trim()
        val effectivePlaceName = if (trimmedSource !in genericTitles) {
            trimmedSource
        } else {
            geo?.shortName
        }

        LocationInfoData(
            latitude = lat,
            longitude = lon,
            isFromGps = isFromGps,
            gpsAccuracyM = if (isFromGps && gpsFix?.hasAccuracy == true) gpsFix.accuracyM else null,
            gpsSpeedMps = null,
            gpsBearingDeg = if (isFromGps && gpsFix?.hasBearing == true) gpsFix.bearingDeg else null,
            sourceTitle = sourceTitle,
            placeName = effectivePlaceName,
            addressLine = geo?.fullAddress ?: rich.address,
            elevationM = eleValue,
            elevationSource = eleSource,
            temperatureC = weather?.temperatureC,
            apparentTempC = weather?.apparentTempC,
            weatherCode = weather?.weatherCode,
            weatherLabel = weather?.weatherCode?.let { wmoWeatherLabel(it) },
            isDay = weather?.isDay,
            humidityPct = weather?.humidityPct,
            windSpeedKmh = weather?.windSpeedKmh,
            windDirDeg = weather?.windDirDeg,
            cloudPct = weather?.cloudPct,
            sunrise = weather?.sunrise,
            sunset = weather?.sunset,
            usAqi = aqi?.usAqi,
            pm25 = aqi?.pm25,
            pm10 = aqi?.pm10,
            aqiCategory = aqi?.usAqi?.let { aqiCategoryLabel(it) },
            dailyForecast = weather?.dailyForecast.orEmpty(),
            richDetails = rich,
            timezoneId = weather?.timezoneId,
            isOfflineFallback = (geo == null && weather == null && aqi == null && !rich.hasAnyExtraInfo),
            fetchedAtMs = System.currentTimeMillis()
        )
    }

    private data class WeatherPayload(
        val elevationM: Double?,
        val temperatureC: Double?,
        val apparentTempC: Double?,
        val weatherCode: Int?,
        val isDay: Boolean?,
        val humidityPct: Int?,
        val windSpeedKmh: Double?,
        val windDirDeg: Int?,
        val cloudPct: Int?,
        val sunrise: String?,
        val sunset: String?,
        val timezoneId: String?,
        val dailyForecast: List<DailyForecastDay>
    )

    private data class AqiPayload(
        val usAqi: Int?,
        val pm25: Double?,
        val pm10: Double?
    )

    private fun fetchWeather(lat: Double, lon: Double, forecastBaseUrl: String): WeatherPayload? = runCatching {
        val base = forecastBaseUrl.trim().takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        } ?: WeatherDataSource.OPEN_METEO.baseUrl
        val sep = if (base.contains("?")) "&" else "?"
        val url = String.format(
            Locale.US,
            "%s%slatitude=%.5f&longitude=%.5f" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,cloud_cover,wind_speed_10m,wind_direction_10m" +
                "&hourly=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,cloud_cover,wind_speed_10m,wind_direction_10m" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,sunrise,sunset" +
                "&forecast_days=7&timezone=auto",
            base,
            sep,
            lat,
            lon
        )
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "CampoLibreAndroid/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val obj = JSONObject(resp.body?.string().orEmpty())
            val timezoneId = obj.optString("timezone").takeIf { it.isNotBlank() && it != "null" }
            val cur = obj.optJSONObject("current")
            val hourly = obj.optJSONObject("hourly")
            if (cur == null && hourly == null) return@runCatching null

            val timesArr = hourly?.optJSONArray("time")
            val times = if (timesArr != null) List(timesArr.length()) { timesArr.optString(it) } else emptyList()
            val nowIdx = ExtendedWeatherClient.findCurrentHourIndex(times, timezoneId)

            fun hourlyDouble(key: String): Double? {
                val arr = hourly?.optJSONArray(key) ?: return null
                return if (nowIdx in 0 until arr.length() && !arr.isNull(nowIdx)) {
                    arr.optDouble(nowIdx).takeIf { it.isFinite() }
                } else null
            }

            fun hourlyInt(key: String): Int? {
                val arr = hourly?.optJSONArray(key) ?: return null
                return if (nowIdx in 0 until arr.length() && !arr.isNull(nowIdx)) {
                    arr.optInt(nowIdx)
                } else null
            }

            val daily = obj.optJSONObject("daily")
            val sunriseRaw = daily?.optJSONArray("sunrise")?.optString(0)?.takeIf { it.isNotBlank() }
            val sunsetRaw = daily?.optJSONArray("sunset")?.optString(0)?.takeIf { it.isNotBlank() }

            val dailyList = mutableListOf<DailyForecastDay>()
            val datesArr = daily?.optJSONArray("time")
            if (datesArr != null) {
                val codesArr = daily.optJSONArray("weather_code")
                val maxArr = daily.optJSONArray("temperature_2m_max")
                val minArr = daily.optJSONArray("temperature_2m_min")
                val probArr = daily.optJSONArray("precipitation_probability_max")
                val sumArr = daily.optJSONArray("precipitation_sum")
                val windArr = daily.optJSONArray("wind_speed_10m_max")
                for (i in 0 until datesArr.length().coerceAtMost(7)) {
                    val dateStr = datesArr.optString(i).takeIf { it.isNotBlank() } ?: continue
                    dailyList.add(
                        DailyForecastDay(
                            dateIso = dateStr,
                            weatherCode = if (codesArr != null && i < codesArr.length() && !codesArr.isNull(i)) codesArr.optInt(i) else null,
                            tempMinC = if (minArr != null && i < minArr.length() && !minArr.isNull(i)) minArr.optDouble(i).takeIf { it.isFinite() } else null,
                            tempMaxC = if (maxArr != null && i < maxArr.length() && !maxArr.isNull(i)) maxArr.optDouble(i).takeIf { it.isFinite() } else null,
                            precipProbMaxPct = if (probArr != null && i < probArr.length() && !probArr.isNull(i)) probArr.optInt(i) else null,
                            precipSumMm = if (sumArr != null && i < sumArr.length() && !sumArr.isNull(i)) sumArr.optDouble(i).takeIf { it.isFinite() } else null,
                            windMaxKmh = if (windArr != null && i < windArr.length() && !windArr.isNull(i)) windArr.optDouble(i).takeIf { it.isFinite() } else null
                        )
                    )
                }
            }

            val curIsDay = if (cur != null && cur.has("is_day") && !cur.isNull("is_day")) {
                cur.optInt("is_day") == 1
            } else null

            WeatherPayload(
                elevationM = if (obj.has("elevation") && !obj.isNull("elevation")) obj.optDouble("elevation") else null,
                temperatureC = cur?.takeIf { it.has("temperature_2m") && !it.isNull("temperature_2m") }
                    ?.optDouble("temperature_2m")?.takeIf { it.isFinite() }
                    ?: hourlyDouble("temperature_2m"),
                apparentTempC = cur?.takeIf { it.has("apparent_temperature") && !it.isNull("apparent_temperature") }
                    ?.optDouble("apparent_temperature")?.takeIf { it.isFinite() }
                    ?: hourlyDouble("apparent_temperature"),
                weatherCode = cur?.takeIf { it.has("weather_code") && !it.isNull("weather_code") }
                    ?.optInt("weather_code")
                    ?: hourlyInt("weather_code"),
                isDay = curIsDay,
                humidityPct = cur?.takeIf { it.has("relative_humidity_2m") && !it.isNull("relative_humidity_2m") }
                    ?.optInt("relative_humidity_2m")
                    ?: hourlyInt("relative_humidity_2m"),
                windSpeedKmh = cur?.takeIf { it.has("wind_speed_10m") && !it.isNull("wind_speed_10m") }
                    ?.optDouble("wind_speed_10m")?.takeIf { it.isFinite() }
                    ?: hourlyDouble("wind_speed_10m"),
                windDirDeg = cur?.takeIf { it.has("wind_direction_10m") && !it.isNull("wind_direction_10m") }
                    ?.optInt("wind_direction_10m")
                    ?: hourlyInt("wind_direction_10m"),
                cloudPct = cur?.takeIf { it.has("cloud_cover") && !it.isNull("cloud_cover") }
                    ?.optInt("cloud_cover")
                    ?: hourlyInt("cloud_cover"),
                sunrise = sunriseRaw?.substringAfter('T')?.take(5),
                sunset = sunsetRaw?.substringAfter('T')?.take(5),
                timezoneId = timezoneId,
                dailyForecast = dailyList
            )
        }
    }.getOrNull()

    private fun fetchAirQuality(lat: Double, lon: Double): AqiPayload? = runCatching {
        val url = String.format(
            Locale.US,
            "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=%.5f&longitude=%.5f" +
                "&current=us_aqi,pm2_5,pm10",
            lat,
            lon
        )
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "CampoLibreAndroid/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val obj = JSONObject(resp.body?.string().orEmpty())
            val cur = obj.optJSONObject("current") ?: return@runCatching null
            AqiPayload(
                usAqi = if (cur.has("us_aqi") && !cur.isNull("us_aqi")) cur.optInt("us_aqi") else null,
                pm25 = if (cur.has("pm2_5") && !cur.isNull("pm2_5")) cur.optDouble("pm2_5") else null,
                pm10 = if (cur.has("pm10") && !cur.isNull("pm10")) cur.optDouble("pm10") else null
            )
        }
    }.getOrNull()

    fun wmoWeatherLabel(code: Int): String = when (code) {
        0 -> "Clear sky"
        1 -> "Mainly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61 -> "Light rain"
        63 -> "Rain"
        65 -> "Heavy rain"
        66, 67 -> "Freezing rain"
        71, 73, 75 -> "Snowfall"
        77 -> "Snow grains"
        80, 81, 82 -> "Rain showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Storm with hail"
        else -> "Conditions"
    }

    fun aqiCategoryLabel(aqi: Int): String = when {
        aqi <= 50 -> "Good"
        aqi <= 100 -> "Moderate"
        aqi <= 150 -> "Sensitive"
        aqi <= 200 -> "Unhealthy"
        aqi <= 300 -> "Very Unhealthy"
        else -> "Hazardous"
    }

    fun formatDms(lat: Double, lon: Double): String {
        fun single(value: Double, pos: String, neg: String): String {
            val hemi = if (value >= 0) pos else neg
            val absVal = abs(value)
            val deg = floor(absVal).toInt()
            val minFloat = (absVal - deg) * 60.0
            val min = floor(minFloat).toInt()
            val sec = (minFloat - min) * 60.0
            return String.format(Locale.US, "%d°%02d'%04.1f\"%s", deg, min, sec, hemi)
        }
        return "${single(lat, "N", "S")}  ${single(lon, "E", "W")}"
    }
}
