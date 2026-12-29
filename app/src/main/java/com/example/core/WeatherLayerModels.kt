package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class WeatherOverlayMode(
    val label: String,
    val shortLabel: String,
    val unitHint: String
) {
    NONE("Off", "Off", ""),
    RADAR("Radar", "Radar", "mm/h"),
    PRECIP("Precipitation", "Precip", "mm"),
    TEMP("Temperature", "Temp", "°"),
    WIND("Wind", "Wind", "km/h"),
    AQI("Air Quality", "AQI", "US AQI"),
    CLOUDS("Cloud Cover", "Clouds", "%"),
    PRESSURE("Pressure", "hPa", "hPa"),
    HUMIDITY("Humidity", "Humid", "%"),
    UV("UV Index", "UV", "UV")
}

enum class WindSubMode(val prefValue: String, val label: String, val shortLabel: String) {
    SPEED("SPEED", "Wind Speed", "Speed"),
    GUSTS("GUSTS", "Wind Gusts", "Gusts")
}

enum class TempSubMode(val prefValue: String, val label: String, val shortLabel: String) {
    ACTUAL("ACTUAL", "Actual", "Actual"),
    FEELS_LIKE("FEELS_LIKE", "Feels Like", "Feels Like")
}

enum class HumiditySubMode(val prefValue: String, val label: String, val shortLabel: String) {
    RELATIVE("RELATIVE", "Relative Humidity", "Relative"),
    DEW_POINT("DEW_POINT", "Dew Point", "Dew Point"),
    WET_BULB("WET_BULB", "Wet Bulb", "Wet Bulb")
}

data class WeatherSubModeSelection(
    val wind: WindSubMode = WindSubMode.SPEED,
    val temp: TempSubMode = TempSubMode.ACTUAL,
    val humidity: HumiditySubMode = HumiditySubMode.RELATIVE
) {
    fun tagFor(mode: WeatherOverlayMode): String = when (mode) {
        WeatherOverlayMode.WIND -> wind.name
        WeatherOverlayMode.TEMP -> temp.name
        WeatherOverlayMode.HUMIDITY -> humidity.name
        else -> "DEFAULT"
    }

    fun activeLabel(mode: WeatherOverlayMode): String = when (mode) {
        WeatherOverlayMode.WIND -> wind.label
        WeatherOverlayMode.TEMP -> if (temp == TempSubMode.FEELS_LIKE) "Feels Like" else mode.label
        WeatherOverlayMode.HUMIDITY -> humidity.label
        else -> mode.label
    }
}

enum class WeatherUnit(
    val prefValue: String,
    val label: String,
    val tempSymbol: String,
    val shortDesc: String
) {
    CELSIUS("CELSIUS", "Celsius", "°C", "°C · km/h · mm"),
    FAHRENHEIT("FAHRENHEIT", "Fahrenheit", "°F", "°F · mph · in");

    fun formatTempShort(tempC: Double): String {
        val v = when (this) {
            CELSIUS -> kotlin.math.round(tempC).toInt()
            FAHRENHEIT -> kotlin.math.round(tempC * 9.0 / 5.0 + 32.0).toInt()
        }
        return "${v}°"
    }

    fun formatTemp(tempC: Double): String {
        val v = when (this) {
            CELSIUS -> kotlin.math.round(tempC).toInt()
            FAHRENHEIT -> kotlin.math.round(tempC * 9.0 / 5.0 + 32.0).toInt()
        }
        return "${v}${tempSymbol}"
    }

    fun formatWind(kmh: Double, decimals: Int = 0): String {
        val pattern = "%.${decimals}f"
        return when (this) {
            CELSIUS -> "${pattern.format(Locale.US, kmh)} km/h"
            FAHRENHEIT -> "${pattern.format(Locale.US, kmh * 0.621371)} mph"
        }
    }

    fun formatWindCompact(kmh: Double): String = when (this) {
        CELSIUS -> "${"%.0f".format(Locale.US, kmh)}k"
        FAHRENHEIT -> "${"%.0f".format(Locale.US, kmh * 0.621371)}mph"
    }

    fun formatPrecip(mm: Double): String = when (this) {
        CELSIUS -> "${"%.1f".format(Locale.US, mm)}mm"
        FAHRENHEIT -> "${"%.2f".format(Locale.US, mm / 25.4)}in"
    }

    companion object {
        fun fromPref(value: String?): WeatherUnit =
            entries.firstOrNull { it.prefValue.equals(value, ignoreCase = true) } ?: CELSIUS
    }
}

enum class WeatherDataSource(
    val prefValue: String,
    val label: String,
    val shortDesc: String,
    val baseUrl: String
) {
    OPEN_METEO(
        prefValue = "OPEN_METEO",
        label = "Open-Meteo (Default)",
        shortDesc = "Free global best-match forecast · No API key",
        baseUrl = "https://api.open-meteo.com/v1/forecast"
    ),
    OPEN_METEO_ECMWF(
        prefValue = "OPEN_METEO_ECMWF",
        label = "ECMWF (European)",
        shortDesc = "High-resolution European weather model",
        baseUrl = "https://api.open-meteo.com/v1/ecmwf"
    ),
    OPEN_METEO_GFS(
        prefValue = "OPEN_METEO_GFS",
        label = "GFS (NOAA US)",
        shortDesc = "US NOAA global forecast system",
        baseUrl = "https://api.open-meteo.com/v1/gfs"
    ),
    OPEN_METEO_ICON(
        prefValue = "OPEN_METEO_ICON",
        label = "ICON (DWD Germany)",
        shortDesc = "German Weather Service global model",
        baseUrl = "https://api.open-meteo.com/v1/dwd-icon"
    ),
    CUSTOM(
        prefValue = "CUSTOM",
        label = "Custom Endpoint",
        shortDesc = "Self-hosted or custom Open-Meteo compatible URL",
        baseUrl = ""
    );

    fun resolveForecastUrl(customUrl: String): String {
        if (this != CUSTOM) return baseUrl
        val trimmed = customUrl.trim().trimEnd('?', '&')
        return if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            OPEN_METEO.baseUrl
        }
    }

    companion object {
        fun fromPref(value: String?): WeatherDataSource =
            entries.firstOrNull { it.prefValue.equals(value, ignoreCase = true) } ?: OPEN_METEO
    }
}

enum class HazardCategory {
    WILDFIRE,
    CYCLONE
}

data class HazardTrackPoint(
    val latitude: Double,
    val longitude: Double,
    val dateIso: String,
    val magnitudeValue: Double? = null,
    val magnitudeUnit: String? = null
)

data class HazardEvent(
    val id: String,
    val title: String,
    val category: HazardCategory,
    val latitude: Double,
    val longitude: Double,
    val latestDateIso: String,
    val magnitudeValue: Double? = null,
    val magnitudeUnit: String? = null,
    val trackPoints: List<HazardTrackPoint> = emptyList(),
    val alertLevel: String? = null,
    val categoryLabel: String? = null,
    val scheduleStartIso: String? = null,
    val scheduleEndIso: String? = null,
    val sourceName: String = "NASA EONET",
    val summary: String? = null,
    val instructions: String? = null,
    val isTornado: Boolean = false
)

data class ExtendedWeatherReport(
    val latitude: Double,
    val longitude: Double,
    val isFromPin: Boolean,
    val sourceTitle: String,
    val placeName: String? = null,
    val addressLine: String? = null,
    val tempC: Double? = null,
    val apparentTempC: Double? = null,
    val weatherCode: Int? = null,
    val isDay: Boolean = true,
    val humidityPct: Int? = null,
    val dewPointC: Double? = null,
    val pressureHpa: Double? = null,
    val pressureTrendLabel: String = "Steady",
    val windSpeedKmh: Double? = null,
    val windGustKmh: Double? = null,
    val windDirDeg: Double? = null,
    val cloudPct: Int? = null,
    val visibilityM: Double? = null,
    val uvIndex: Double? = null,
    val usAqi: Int? = null,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val sunriseIso: String? = null,
    val sunsetIso: String? = null,
    val hourlyTimesIso: List<String> = emptyList(),
    val hourlyTempC: List<Double?> = emptyList(),
    val hourlyApparentC: List<Double?> = emptyList(),
    val hourlyPrecipMm: List<Double?> = emptyList(),
    val hourlyPrecipProbPct: List<Int?> = emptyList(),
    val hourlyWindKmh: List<Double?> = emptyList(),
    val hourlyWindGustKmh: List<Double?> = emptyList(),
    val hourlyWindDirDeg: List<Double?> = emptyList(),
    val hourlyCloudPct: List<Int?> = emptyList(),
    val hourlyHumidityPct: List<Int?> = emptyList(),
    val hourlyDewPointC: List<Double?> = emptyList(),
    val hourlyPressureHpa: List<Double?> = emptyList(),
    val hourlyVisibilityM: List<Double?> = emptyList(),
    val hourlyUvIndex: List<Double?> = emptyList(),
    val hourlyWeatherCode: List<Int?> = emptyList(),
    val hourlyAqi: List<Int?> = emptyList(),
    val dailyForecast: List<DailyForecastDay> = emptyList(),
    val timezoneId: String? = null,
    val isOfflineFallback: Boolean = false,
    val fetchedAtMs: Long = System.currentTimeMillis()
)

data class SpotWeatherSnapshot(
    val latitude: Double,
    val longitude: Double,
    val forecastBaseUrl: String = WeatherDataSource.OPEN_METEO.baseUrl,
    val tempC: Double? = null,
    val apparentTempC: Double? = null,
    val weatherCode: Int? = null,
    val isDay: Boolean? = null,
    val humidityPct: Int? = null,
    val windSpeedKmh: Double? = null,
    val windDirDeg: Double? = null,
    val cloudPct: Int? = null,
    val timezoneId: String? = null,
    val fetchedAtMs: Long = System.currentTimeMillis()
)

data class RainViewerFrame(
    val timeEpochSec: Long,
    val path: String,
    val isForecast: Boolean
) {
    fun buildTileUrl(host: String): String =
        "${host.trimEnd('/')}$path/256/{z}/{x}/{y}/2/1_1.png"

    fun formattedTime(): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.US)
        return fmt.format(Date(timeEpochSec * 1000L))
    }
}

data class WeatherGridPoint(
    val latitude: Double,
    val longitude: Double,
    val timesIso: List<String>,
    val tempC: List<Double?>,
    val precipMm: List<Double?>,
    val precipProbPct: List<Int?>,
    val windKmh: List<Double?>,
    val windDirDeg: List<Double?>,
    val cloudPct: List<Int?>,
    val humidityPct: List<Int?>,
    val pressureHpa: List<Double?>,
    val uvIndex: List<Double?>,
    val weatherCode: List<Int?>,
    val windGustKmh: List<Double?> = emptyList(),
    val apparentTempC: List<Double?> = emptyList(),
    val dewPointC: List<Double?> = emptyList(),
    val wetBulbC: List<Double?> = emptyList()
)

data class AqiGridPoint(
    val latitude: Double,
    val longitude: Double,
    val usAqi: Int?,
    val pm25: Double?,
    val pm10: Double?,
    val hourlyTimesIso: List<String> = emptyList(),
    val hourlyUsAqi: List<Int?> = emptyList()
)

data class WeatherCachePayload(
    val gridPoints: List<WeatherGridPoint> = emptyList(),
    val globalGridPoints: List<WeatherGridPoint> = emptyList(),
    val aqiPoints: List<AqiGridPoint> = emptyList(),
    val hazards: List<HazardEvent> = emptyList(),
    val rainViewerHost: String = "",
    val rainViewerFrames: List<RainViewerFrame> = emptyList(),
    val centerLat: Double = 0.0,
    val centerLon: Double = 0.0,
    val gridSpanDeg: Double = 6.0,
    val fetchedAtMs: Long = 0L,
    val globalFetchedAtMs: Long = 0L,
    val hazardsFetchedAtMs: Long = 0L,
    val aqiFetchedAtMs: Long = 0L,
    val radarFetchedAtMs: Long = 0L,
    val timezoneId: String? = null,
    val isFromCache: Boolean = false
)

data class WeatherCacheStatus(
    val exists: Boolean = false,
    val fetchedAtMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val hasGrid: Boolean = false,
    val hasAqi: Boolean = false,
    val hasRadar: Boolean = false,
    val wildfiresCount: Int = 0,
    val cyclonesCount: Int = 0
) {
    fun ageLabel(nowMs: Long = System.currentTimeMillis()): String {
        if (!exists || fetchedAtMs <= 0L) return "No cache"
        val mins = ((nowMs - fetchedAtMs) / 60_000L).coerceAtLeast(0L)
        return when {
            mins < 1L -> "Just now"
            mins < 60L -> "${mins}m ago"
            mins < 1440L -> "${mins / 60L}h ago"
            else -> "${mins / 1440L}d ago"
        }
    }
}
