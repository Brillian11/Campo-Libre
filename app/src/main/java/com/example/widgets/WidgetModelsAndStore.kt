package com.example.widgets

import android.content.Context
import com.example.core.DeviceTelemetry
import com.example.core.FieldToolkitMath
import com.example.core.GeoMath
import com.example.core.GovernorState
import com.example.core.HardwareSnapshot
import com.example.core.HazardEvent
import com.example.core.MeasurementUnit
import com.example.core.NomadServerStatus
import com.example.core.SpotWeatherSnapshot
import com.example.core.TrackRecordingState
import com.example.core.WeatherCachePayload
import com.example.core.WeatherDataSource
import com.example.core.WeatherOverlayMode
import com.example.core.WeatherRasterEngine
import com.example.core.WeatherUnit
import com.example.data.db.FieldPinEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.PackEntryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

enum class WidgetCategory(val label: String) {
    ALL("All"),
    LIVE("Live"),
    NAVIGATION("Navigation"),
    SYSTEM("System"),
    TOOLS("Tools")
}

enum class WidgetWeatherStyle {
    SUNNY,
    PARTLY_CLOUDY,
    CLOUDY,
    CLOUDY_NIGHT,
    RAIN_STORM,
    HAZARD
}

enum class WidgetTheme(val label: String, val description: String) {
    GRADIENT("Vibrant", "Glowing gradient banners"),
    MATERIAL_YOU("Material You", "Android 17 dynamic wallpaper theme")
}

enum class WidgetType(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: WidgetCategory,
    val providerClassName: String,
    val targetTab: String,
    val defaultOpenWeather: Boolean = false
) {
    WEATHER_ALERTS(
        id = "weather_alerts",
        title = "Weather & Alerts",
        subtitle = "Location timezone, temp & active hazards",
        category = WidgetCategory.LIVE,
        providerClassName = "com.example.widgets.WeatherAlertsWidgetProvider",
        targetTab = "MAP",
        defaultOpenWeather = true
    ),
    NAVIGATION_MAP(
        id = "navigation_map",
        title = "Navigation & Map",
        subtitle = "GPS, track distance & pinned locations",
        category = WidgetCategory.NAVIGATION,
        providerClassName = "com.example.widgets.NavigationMapWidgetProvider",
        targetTab = "MAP"
    ),
    AI_RAM_STATUS(
        id = "ai_ram_status",
        title = "Device Status",
        subtitle = "Real-time CPU, RAM & disk usage",
        category = WidgetCategory.SYSTEM,
        providerClassName = "com.example.widgets.AiRamWidgetProvider",
        targetTab = "ASK"
    ),
    LAN_SERVER_QR(
        id = "lan_server_qr",
        title = "LAN Server & QR",
        subtitle = "Always-on Wi-Fi hotspot hub & QR code",
        category = WidgetCategory.SYSTEM,
        providerClassName = "com.example.widgets.LanServerQrWidgetProvider",
        targetTab = "WIDGETS"
    ),
    FIELD_TOOLS_SOS(
        id = "field_tools_sos",
        title = "Field Tools & SOS",
        subtitle = "Customizable quick-launch field tools",
        category = WidgetCategory.TOOLS,
        providerClassName = "com.example.widgets.FieldToolsSosWidgetProvider",
        targetTab = "TOOLKIT"
    ),
    LIBRARY_DOWNLOADS(
        id = "library_downloads",
        title = "Library & Downloads",
        subtitle = "3-asset cover carousel & transfer progress",
        category = WidgetCategory.LIVE,
        providerClassName = "com.example.widgets.LibraryDownloadsWidgetProvider",
        targetTab = "LIBRARY"
    )
}

data class WidgetPinnedLocation(
    val id: Long,
    val name: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val distanceLabel: String = ""
)

data class WidgetLibraryItem(
    val key: String, // "DOC:<id>" or "PACK:<id>"
    val kind: String, // "DOC" or "PACK"
    val docId: Long = 0L,
    val packId: String = "",
    val title: String,
    val subtitle: String,
    val badge: String,
    val coverPathOrUri: String = "",
    val fileExt: String = "",
    val category: String = "GUIDE"
)

data class WidgetPreferences(
    val selectedPinIds: List<Long> = emptyList(),
    val selectedToolIds: List<String> = DEFAULT_TOOL_IDS,
    val pinnedLibraryKeys: List<String> = emptyList(),
    val libraryCarouselIndex: Int = 0,
    val hotspotAlwaysOn: Boolean = true,
    val savedTimezoneId: String = ""
) {
    companion object {
        const val MAX_LIBRARY_PINS = 3
        const val TOOL_SLOT_COUNT = 4
        const val TOOL_ID_ALL = "ALL"
        val DEFAULT_TOOL_IDS = listOf("GEO_CAMERA", "COMPASS", "BEACON", TOOL_ID_ALL)
    }
}

data class WidgetSnapshot(
    // Weather & Hazards (always formatted in location's local timezone)
    val weatherTempText: String = "--°",
    val weatherCondition: String = "Weather Ready",
    val weatherDateLabel: String = "",
    val weatherTimeLabel: String = "",
    val weatherTimezoneId: String = "",
    val weatherTimezoneShort: String = "",
    val weatherLocationLabel: String = "Open map to sync",
    val weatherStyle: WidgetWeatherStyle = WidgetWeatherStyle.SUNNY,
    val weatherCode: Int? = null,
    val hazardCount: Int = 0,
    val topHazardTitle: String = "",
    // Navigation & Map
    val gpsActive: Boolean = false,
    val coordsLabel: String = "Waiting for GPS",
    val elevationLabel: String = "",
    val trackRecordingActive: Boolean = false,
    val activeRouteName: String = "",
    val trackDistanceLabel: String = "0.0 km",
    val pinsCount: Int = 0,
    val tracksCount: Int = 0,
    val pinnedLocations: List<WidgetPinnedLocation> = emptyList(),
    // Device Stats (CPU, RAM, Disk) — replaces old AI/RAM-only card
    val aiModelName: String = "Offline Search",
    val aiLoaded: Boolean = false,
    val aiProfileLabel: String = "Balanced",
    val cpuRatio: Float = 0f,
    val cpuPercent: Int = 0,
    val cpuDetail: String = "",
    val cpuCores: Int = 0,
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val ramRatio: Float = 0f,
    val diskUsedGb: Float = 0f,
    val diskTotalGb: Float = 0f,
    val diskRatio: Float = 0f,
    // LAN Server & Always-On Hotspot
    val serverRunning: Boolean = false,
    val serverName: String = "Campo Libre Hub",
    val serverUrl: String = "http://localhost:8765",
    val serverPort: Int = 8765,
    val serverLocked: Boolean = false,
    val serverRequests: Int = 0,
    val hotspotAlwaysOn: Boolean = true,
    val hotspotActive: Boolean = false,
    val hotspotSsid: String = "",
    // Field Tools (4 user-manageable slots)
    val headingDeg: Int = 0,
    val headingCardinal: String = "N",
    val selectedToolIds: List<String> = WidgetPreferences.DEFAULT_TOOL_IDS,
    // Library & Downloads (carousel of up to 3 pinned assets with covers)
    val docsCount: Int = 0,
    val packsCount: Int = 0,
    val activeDownloadLabel: String = "",
    val activeDownloadProgress: Float = 0f,
    val pinnedLibraryItems: List<WidgetLibraryItem> = emptyList(),
    val libraryCarouselIndex: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

object WidgetSnapshotStore {
    private const val PREFS_NAME = "campo_libre_widgets_prefs"
    private const val KEY_SNAPSHOT_JSON = "widget_snapshot_json"
    private const val KEY_WIDGET_THEME = "widget_theme_style"
    private const val KEY_SELECTED_PIN_IDS = "widget_selected_pin_ids"
    private const val KEY_SELECTED_TOOL_IDS = "widget_selected_tool_ids"
    private const val KEY_PINNED_LIBRARY_KEYS = "widget_pinned_library_keys"
    private const val KEY_LIBRARY_CAROUSEL_IDX = "widget_library_carousel_idx"
    private const val KEY_HOTSPOT_ALWAYS_ON = "widget_hotspot_always_on"
    private const val KEY_LOCATION_TZ_ID = "widget_location_tz_id"
    private const val KEY_SPOT_WEATHER_JSON = "widget_spot_weather_json"

    private val _syncTick = MutableStateFlow(0L)
    val syncTick: StateFlow<Long> = _syncTick.asStateFlow()

    fun notifyWeatherSynced() {
        _syncTick.value = _syncTick.value + 1L
    }

    fun resolveToolShortLabel(toolId: String): String = when (toolId) {
        "GEO_CAMERA" -> "Camera"
        "COMPASS" -> "Compass"
        "BEACON" -> "SOS"
        "ALTIMETER" -> "Baro"
        "CLINOMETER" -> "Slope"
        "COORDS" -> "Coords"
        "UNITS" -> "Units"
        "TRANSLATOR" -> "Trans."
        "EMERGENCY_ICE" -> "ICE"
        "SITREP" -> "SITREP"
        "SKY_GNSS" -> "GNSS"
        "CHECKLISTS_SOS" -> "Kits"
        "TRAVEL_REF" -> "Travel"
        "QR_SCANNER" -> "QR Scan"
        WidgetPreferences.TOOL_ID_ALL -> "Tools"
        else -> "Tools"
    }

    fun isEmergencyTool(toolId: String): Boolean =
        toolId == "BEACON" || toolId == "EMERGENCY_ICE"

    fun normalizeToolIds(raw: List<String>): List<String> {
        val cleaned = raw.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.take(WidgetPreferences.TOOL_SLOT_COUNT)
        if (cleaned.size == WidgetPreferences.TOOL_SLOT_COUNT) return cleaned
        val out = cleaned.toMutableList()
        for (def in WidgetPreferences.DEFAULT_TOOL_IDS) {
            if (out.size >= WidgetPreferences.TOOL_SLOT_COUNT) break
            if (def !in out) out.add(def)
        }
        while (out.size < WidgetPreferences.TOOL_SLOT_COUNT) out.add(WidgetPreferences.TOOL_ID_ALL)
        return out
    }

    fun resolveTimeZone(tzId: String?): TimeZone {
        val candidate = tzId?.trim().orEmpty()
        if (candidate.isNotBlank() && candidate != "null") {
            val tz = TimeZone.getTimeZone(candidate)
            if (tz.id.equals(candidate, ignoreCase = true) || candidate.equals("GMT", ignoreCase = true) || candidate.equals("UTC", ignoreCase = true)) {
                return tz
            }
            // Also accept valid GMT offsets like GMT+07:00
            if (candidate.startsWith("GMT", ignoreCase = true) || candidate.startsWith("UTC", ignoreCase = true)) {
                return tz
            }
        }
        return TimeZone.getDefault()
    }

    fun formatShortTimezone(tz: TimeZone, atMs: Long): String {
        val abbr = tz.getDisplayName(tz.inDaylightTime(Date(atMs)), TimeZone.SHORT, Locale.getDefault())
        if (!abbr.isNullOrBlank() && abbr.length <= 6 && !abbr.startsWith("GMT+", true) && !abbr.startsWith("GMT-", true)) {
            return abbr
        }
        val offsetMs = tz.getOffset(atMs)
        val totalMin = offsetMs / 60_000
        val sign = if (totalMin >= 0) "+" else "-"
        val absMin = kotlin.math.abs(totalMin)
        val hrs = absMin / 60
        val mins = absMin % 60
        return if (mins == 0) "UTC$sign$hrs" else String.format(Locale.US, "UTC%s%d:%02d", sign, hrs, mins)
    }

    fun resolveWeatherStyle(
        weatherCode: Int?,
        isDay: Boolean,
        hazardCount: Int
    ): WidgetWeatherStyle {
        if (hazardCount > 0) return WidgetWeatherStyle.HAZARD
        if (weatherCode != null) {
            when (weatherCode) {
                in 51..67, in 80..82, in 95..99, 71, 73, 75, 77, 85, 86 ->
                    return WidgetWeatherStyle.RAIN_STORM
                1, 2 ->
                    return if (isDay) WidgetWeatherStyle.PARTLY_CLOUDY else WidgetWeatherStyle.CLOUDY_NIGHT
                3, 45, 48 ->
                    return if (isDay) WidgetWeatherStyle.CLOUDY else WidgetWeatherStyle.CLOUDY_NIGHT
                0 ->
                    return if (isDay) WidgetWeatherStyle.SUNNY else WidgetWeatherStyle.CLOUDY_NIGHT
            }
        }
        return if (isDay) WidgetWeatherStyle.SUNNY else WidgetWeatherStyle.CLOUDY_NIGHT
    }

    fun conditionLabelForCode(code: Int?, isDay: Boolean): String = when (code) {
        0 -> if (isDay) "Sunny" else "Clear Night"
        1 -> if (isDay) "Mainly Clear" else "Mostly Clear"
        2 -> if (isDay) "Partly Cloudy" else "Cloudy Night"
        3 -> if (isDay) "Overcast" else "Overcast Night"
        45, 48 -> "Foggy"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Rain"
        71, 73, 75, 77, 85, 86 -> "Snow"
        95, 96, 99 -> "Thunderstorm"
        else -> if (isDay) "Clear" else "Night"
    }

    fun withLiveClock(snapshot: WidgetSnapshot, nowMs: Long = System.currentTimeMillis()): WidgetSnapshot {
        if (snapshot.weatherTimezoneId.isBlank()) return snapshot
        val tz = resolveTimeZone(snapshot.weatherTimezoneId)
        val nowDate = Date(nowMs)
        val dateFmt = SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).apply { timeZone = tz }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = tz }
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
        val isDay = cal.get(Calendar.HOUR_OF_DAY) in 6..17
        val tzShort = formatShortTimezone(tz, nowMs)
        val updatedCondition = if (snapshot.hazardCount == 0 && snapshot.weatherCode != null) {
            conditionLabelForCode(snapshot.weatherCode, isDay)
        } else {
            snapshot.weatherCondition
        }
        val updatedStyle = if (snapshot.weatherCode != null || snapshot.hazardCount > 0) {
            resolveWeatherStyle(snapshot.weatherCode, isDay, snapshot.hazardCount)
        } else {
            snapshot.weatherStyle
        }
        return snapshot.copy(
            weatherDateLabel = dateFmt.format(nowDate),
            weatherTimeLabel = timeFmt.format(nowDate),
            weatherTimezoneShort = tzShort,
            weatherCondition = updatedCondition,
            weatherStyle = updatedStyle
        )
    }

    fun buildLibraryKeyForDoc(docId: Long): String = "DOC:$docId"
    fun buildLibraryKeyForPack(packId: String): String = "PACK:$packId"

    fun cycleCarouselIndex(currentIndex: Int, itemCount: Int, delta: Int): Int {
        if (itemCount <= 1) return 0
        return ((currentIndex + delta) % itemCount + itemCount) % itemCount
    }

    fun buildSnapshot(
        weatherPayload: WeatherCachePayload?,
        hazards: List<HazardEvent>,
        weatherUnit: WeatherUnit,
        measurementUnit: MeasurementUnit,
        gpsLocation: Pair<Double, Double>?,
        trackRecording: TrackRecordingState,
        activeRouteName: String?,
        pinsCount: Int,
        tracksCount: Int,
        governorState: GovernorState,
        hardware: HardwareSnapshot,
        aiProfileLabel: String,
        serverStatus: NomadServerStatus,
        docs: List<KnowledgeDocEntity>,
        packs: List<PackEntryEntity>,
        activeDownloadLabel: String,
        activeDownloadProgress: Float,
        headingDeg: Int = 0,
        timezoneId: String? = null,
        telemetry: DeviceTelemetry? = null,
        pins: List<FieldPinEntity> = emptyList(),
        preferences: WidgetPreferences = WidgetPreferences(),
        hotspotActive: Boolean = false,
        hotspotSsid: String = "",
        nowMs: Long = System.currentTimeMillis(),
        spotWeather: SpotWeatherSnapshot? = null
    ): WidgetSnapshot {
        val sampleLat = gpsLocation?.first ?: weatherPayload?.centerLat ?: spotWeather?.latitude
        val sampleLon = gpsLocation?.second ?: weatherPayload?.centerLon ?: spotWeather?.longitude

        val spotMatchesLocation = spotWeather != null && spotWeather.tempC != null && (
            sampleLat == null || sampleLon == null ||
                GeoMath.haversineKm(sampleLat, sampleLon, spotWeather.latitude, spotWeather.longitude) <= 25.0
            )
        val spotIsFreshEnough = spotWeather != null && (
            weatherPayload == null ||
                weatherPayload.gridPoints.isEmpty() ||
                spotWeather.fetchedAtMs >= weatherPayload.fetchedAtMs - 10 * 60_000L
            )
        val useSpotWeather = spotMatchesLocation && spotIsFreshEnough

        val tz = resolveTimeZone(
            timezoneId?.takeIf { it.isNotBlank() }
                ?: (if (useSpotWeather) spotWeather?.timezoneId?.takeIf { it.isNotBlank() } else null)
                ?: weatherPayload?.timezoneId?.takeIf { it.isNotBlank() }
                ?: preferences.savedTimezoneId.takeIf { it.isNotBlank() }
        )
        val nowDate = Date(nowMs)
        val dateFmt = SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).apply { timeZone = tz }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = tz }
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
        val hourNow = cal.get(Calendar.HOUR_OF_DAY)
        val isDay = if (useSpotWeather && spotWeather?.isDay != null && abs(nowMs - spotWeather.fetchedAtMs) < 45 * 60_000L) {
            spotWeather.isDay
        } else {
            hourNow in 6..17
        }
        val tzShort = formatShortTimezone(tz, nowMs)

        var tempText = "--°"
        var condition = conditionLabelForCode(null, isDay)
        var weatherCode: Int? = null
        if (useSpotWeather && spotWeather?.tempC != null) {
            val formatted = weatherUnit.formatTemp(spotWeather.tempC).replace("C", "").replace("F", "").trim()
            tempText = if (formatted.contains("°")) formatted else "$formatted°"
            weatherCode = spotWeather.weatherCode
            condition = conditionLabelForCode(weatherCode, isDay)
        } else if (weatherPayload != null && sampleLat != null && sampleLon != null) {
            val tempSpot = WeatherRasterEngine.sampleSpot(
                mode = WeatherOverlayMode.TEMP,
                payload = weatherPayload,
                hourOffset = 0,
                lat = sampleLat,
                lon = sampleLon,
                weatherUnit = weatherUnit
            )
            if (tempSpot != null && tempSpot.headline.isNotBlank()) {
                tempText = tempSpot.headline.replace("C", "").replace("F", "").trim()
                if (!tempText.contains("°")) tempText += "°"
                weatherCode = tempSpot.weatherCode
            }
            if (weatherCode == null) {
                val precipSpot = WeatherRasterEngine.sampleSpot(
                    mode = WeatherOverlayMode.PRECIP,
                    payload = weatherPayload,
                    hourOffset = 0,
                    lat = sampleLat,
                    lon = sampleLon,
                    weatherUnit = weatherUnit
                )
                weatherCode = precipSpot?.weatherCode
            }
            condition = conditionLabelForCode(weatherCode, isDay)
        }

        val topHazard = hazards.firstOrNull()
        val weatherStyle = resolveWeatherStyle(weatherCode, isDay, hazards.size)
        val locationLabel = when {
            topHazard != null && hazards.size == 1 -> topHazard.title.take(26)
            gpsLocation != null -> FieldToolkitMath.formatDecimalDegrees(gpsLocation.first, gpsLocation.second)
            weatherPayload != null -> FieldToolkitMath.formatDecimalDegrees(weatherPayload.centerLat, weatherPayload.centerLon)
            spotWeather != null -> FieldToolkitMath.formatDecimalDegrees(spotWeather.latitude, spotWeather.longitude)
            else -> "Open map to sync"
        }

        val distMeters = trackRecording.distanceKm * 1000.0
        val distLabel = when (measurementUnit) {
            MeasurementUnit.METRIC ->
                if (distMeters >= 1000.0) String.format(Locale.US, "%.1f km", distMeters / 1000.0)
                else "${distMeters.roundToInt()} m"
            MeasurementUnit.IMPERIAL -> {
                val miles = distMeters / 1609.344
                String.format(Locale.US, "%.1f mi", miles)
            }
        }

        // Resolve pinned map locations (user selection first, otherwise newest 2 pins)
        val chosenPins = if (preferences.selectedPinIds.isNotEmpty()) {
            val byId = pins.associateBy { it.id }
            preferences.selectedPinIds.mapNotNull { byId[it] }.take(3)
        } else {
            pins.sortedByDescending { it.createdAtMs }.take(2)
        }
        val refLat = gpsLocation?.first ?: weatherPayload?.centerLat
        val refLon = gpsLocation?.second ?: weatherPayload?.centerLon
        val widgetPins = chosenPins.map { p ->
            val dLabel = if (refLat != null && refLon != null && (refLat != 0.0 || refLon != 0.0)) {
                val km = GeoMath.haversineKm(refLat, refLon, p.latitude, p.longitude)
                when (measurementUnit) {
                    MeasurementUnit.METRIC -> if (km >= 1.0) String.format(Locale.US, "%.1f km", km) else "${(km * 1000).roundToInt()} m"
                    MeasurementUnit.IMPERIAL -> String.format(Locale.US, "%.1f mi", km * 0.621371)
                }
            } else ""
            WidgetPinnedLocation(
                id = p.id,
                name = p.name,
                category = p.category,
                latitude = p.latitude,
                longitude = p.longitude,
                distanceLabel = dLabel
            )
        }

        val ramUsed = telemetry?.ramUsedMb ?: (hardware.totalRamMb - hardware.availRamMb).coerceAtLeast(0L)
        val ramTotal = telemetry?.ramTotalMb ?: hardware.totalRamMb
        val ramRatio = telemetry?.ramRatio ?: if (ramTotal > 0L) (ramUsed.toFloat() / ramTotal.toFloat()).coerceIn(0f, 1f) else 0f

        val cardinals = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val normHeading = ((headingDeg % 360) + 360) % 360
        val cardinal = cardinals[((normHeading + 22.5) / 45.0).toInt() % 8]

        val loadedModelName = governorState.loadedModel?.name
        val shortModel = loadedModelName
            ?.substringBefore(" (")
            ?.take(22)
            ?.ifBlank { null }
            ?: "Offline Search"

        val installedPacksList = packs.filter { !it.localFilePath.isNullOrBlank() }

        // Resolve up to 3 pinned offline library assets for carousel
        val pinnedLibItems = buildList {
            val docsByKey = docs.associateBy { buildLibraryKeyForDoc(it.id) }
            val packsByKey = installedPacksList.associateBy { buildLibraryKeyForPack(it.id) }
            val keys = preferences.pinnedLibraryKeys.take(WidgetPreferences.MAX_LIBRARY_PINS)
            keys.forEach { key ->
                docsByKey[key]?.let { d ->
                    val ext = d.fileUri?.substringAfterLast('.', "")?.lowercase(Locale.US).orEmpty()
                    add(
                        WidgetLibraryItem(
                            key = key,
                            kind = "DOC",
                            docId = d.id,
                            title = d.title,
                            subtitle = if (d.readProgressPct > 0) "${d.category} · ${d.readProgressPct}% read" else d.category,
                            badge = when {
                                ext == "pdf" -> "PDF"
                                ext == "epub" -> "EPUB"
                                d.sourceKind == "FIELD_GUIDE" -> "GUIDE"
                                else -> "BOOK"
                            },
                            coverPathOrUri = d.fileUri.orEmpty(),
                            fileExt = ext,
                            category = d.category
                        )
                    )
                } ?: packsByKey[key]?.let { pk ->
                    add(
                        WidgetLibraryItem(
                            key = key,
                            kind = "PACK",
                            packId = pk.id,
                            title = pk.name,
                            subtitle = "${pk.kind} · ${pk.sizeMb} MB offline",
                            badge = pk.kind.uppercase(Locale.US).take(6),
                            coverPathOrUri = pk.localFilePath.orEmpty(),
                            fileExt = pk.expectedExtension.lowercase(Locale.US),
                            category = pk.kind
                        )
                    )
                }
            }
        }
        val safeCarouselIdx = if (pinnedLibItems.isEmpty()) 0 else preferences.libraryCarouselIndex.coerceIn(0, pinnedLibItems.lastIndex)

        return WidgetSnapshot(
            weatherTempText = tempText,
            weatherCondition = if (hazards.isNotEmpty()) "${hazards.size} Alert${if (hazards.size > 1) "s" else ""}" else condition,
            weatherDateLabel = dateFmt.format(nowDate),
            weatherTimeLabel = timeFmt.format(nowDate),
            weatherTimezoneId = tz.id,
            weatherTimezoneShort = tzShort,
            weatherLocationLabel = locationLabel,
            weatherStyle = weatherStyle,
            weatherCode = weatherCode,
            hazardCount = hazards.size,
            topHazardTitle = topHazard?.title.orEmpty(),
            gpsActive = gpsLocation != null,
            coordsLabel = gpsLocation?.let {
                FieldToolkitMath.formatDecimalDegrees(it.first, it.second)
            } ?: "GPS standby",
            elevationLabel = "",
            trackRecordingActive = trackRecording.isRecording,
            activeRouteName = activeRouteName.orEmpty(),
            trackDistanceLabel = distLabel,
            pinsCount = pinsCount,
            tracksCount = tracksCount,
            pinnedLocations = widgetPins,
            aiModelName = shortModel,
            aiLoaded = !loadedModelName.isNullOrBlank(),
            aiProfileLabel = aiProfileLabel,
            cpuRatio = telemetry?.cpuRatio ?: 0f,
            cpuPercent = telemetry?.cpuPercent ?: 0,
            cpuDetail = telemetry?.cpuDetail.orEmpty(),
            cpuCores = telemetry?.cpuCores ?: Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            ramUsedMb = ramUsed,
            ramTotalMb = ramTotal,
            ramRatio = ramRatio,
            diskUsedGb = telemetry?.diskUsedGb ?: 0f,
            diskTotalGb = telemetry?.diskTotalGb ?: 0f,
            diskRatio = telemetry?.diskRatio ?: 0f,
            serverRunning = serverStatus.isRunning,
            serverName = serverStatus.serverName,
            serverUrl = serverStatus.url,
            serverPort = serverStatus.port,
            serverLocked = serverStatus.isLocked,
            serverRequests = serverStatus.requestCount,
            hotspotAlwaysOn = preferences.hotspotAlwaysOn,
            hotspotActive = hotspotActive,
            hotspotSsid = hotspotSsid,
            headingDeg = normHeading,
            headingCardinal = cardinal,
            selectedToolIds = normalizeToolIds(preferences.selectedToolIds),
            docsCount = docs.size,
            packsCount = installedPacksList.size,
            activeDownloadLabel = activeDownloadLabel,
            activeDownloadProgress = activeDownloadProgress.coerceIn(0f, 1f),
            pinnedLibraryItems = pinnedLibItems,
            libraryCarouselIndex = safeCarouselIdx,
            updatedAtMs = nowMs
        )
    }

    fun toJson(s: WidgetSnapshot): String = JSONObject().apply {
        put("weatherTempText", s.weatherTempText)
        put("weatherCondition", s.weatherCondition)
        put("weatherDateLabel", s.weatherDateLabel)
        put("weatherTimeLabel", s.weatherTimeLabel)
        put("weatherTimezoneId", s.weatherTimezoneId)
        put("weatherTimezoneShort", s.weatherTimezoneShort)
        put("weatherLocationLabel", s.weatherLocationLabel)
        put("weatherStyle", s.weatherStyle.name)
        if (s.weatherCode != null) put("weatherCode", s.weatherCode)
        put("hazardCount", s.hazardCount)
        put("topHazardTitle", s.topHazardTitle)
        put("gpsActive", s.gpsActive)
        put("coordsLabel", s.coordsLabel)
        put("elevationLabel", s.elevationLabel)
        put("trackRecordingActive", s.trackRecordingActive)
        put("activeRouteName", s.activeRouteName)
        put("trackDistanceLabel", s.trackDistanceLabel)
        put("pinsCount", s.pinsCount)
        put("tracksCount", s.tracksCount)
        put("pinnedLocations", JSONArray().apply {
            s.pinnedLocations.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("category", p.category)
                    put("lat", p.latitude)
                    put("lon", p.longitude)
                    put("dist", p.distanceLabel)
                })
            }
        })
        put("aiModelName", s.aiModelName)
        put("aiLoaded", s.aiLoaded)
        put("aiProfileLabel", s.aiProfileLabel)
        put("cpuRatio", s.cpuRatio.toDouble())
        put("cpuPercent", s.cpuPercent)
        put("cpuDetail", s.cpuDetail)
        put("cpuCores", s.cpuCores)
        put("ramUsedMb", s.ramUsedMb)
        put("ramTotalMb", s.ramTotalMb)
        put("ramRatio", s.ramRatio.toDouble())
        put("diskUsedGb", s.diskUsedGb.toDouble())
        put("diskTotalGb", s.diskTotalGb.toDouble())
        put("diskRatio", s.diskRatio.toDouble())
        put("serverRunning", s.serverRunning)
        put("serverName", s.serverName)
        put("serverUrl", s.serverUrl)
        put("serverPort", s.serverPort)
        put("serverLocked", s.serverLocked)
        put("serverRequests", s.serverRequests)
        put("hotspotAlwaysOn", s.hotspotAlwaysOn)
        put("hotspotActive", s.hotspotActive)
        put("hotspotSsid", s.hotspotSsid)
        put("headingDeg", s.headingDeg)
        put("headingCardinal", s.headingCardinal)
        put("selectedToolIds", JSONArray(s.selectedToolIds))
        put("docsCount", s.docsCount)
        put("packsCount", s.packsCount)
        put("activeDownloadLabel", s.activeDownloadLabel)
        put("activeDownloadProgress", s.activeDownloadProgress.toDouble())
        put("pinnedLibraryItems", JSONArray().apply {
            s.pinnedLibraryItems.forEach { item ->
                put(JSONObject().apply {
                    put("key", item.key)
                    put("kind", item.kind)
                    put("docId", item.docId)
                    put("packId", item.packId)
                    put("title", item.title)
                    put("subtitle", item.subtitle)
                    put("badge", item.badge)
                    put("cover", item.coverPathOrUri)
                    put("ext", item.fileExt)
                    put("cat", item.category)
                })
            }
        })
        put("libraryCarouselIndex", s.libraryCarouselIndex)
        put("updatedAtMs", s.updatedAtMs)
    }.toString()

    fun fromJson(raw: String?): WidgetSnapshot {
        if (raw.isNullOrBlank()) return WidgetSnapshot()
        return runCatching {
            val o = JSONObject(raw)
            val styleName = o.optString("weatherStyle", WidgetWeatherStyle.SUNNY.name)
            val style = WidgetWeatherStyle.entries.firstOrNull { it.name == styleName }
                ?: WidgetWeatherStyle.SUNNY

            val pinsArr = o.optJSONArray("pinnedLocations")
            val pinsList = buildList {
                if (pinsArr != null) {
                    for (i in 0 until pinsArr.length()) {
                        val po = pinsArr.optJSONObject(i) ?: continue
                        add(
                            WidgetPinnedLocation(
                                id = po.optLong("id", 0L),
                                name = po.optString("name", "Pin"),
                                category = po.optString("category", "BASECAMP"),
                                latitude = po.optDouble("lat", 0.0),
                                longitude = po.optDouble("lon", 0.0),
                                distanceLabel = po.optString("dist", "")
                            )
                        )
                    }
                }
            }

            val toolsArr = o.optJSONArray("selectedToolIds")
            val toolsList = if (toolsArr != null && toolsArr.length() > 0) {
                normalizeToolIds(List(toolsArr.length()) { idx -> toolsArr.optString(idx) })
            } else {
                WidgetPreferences.DEFAULT_TOOL_IDS
            }

            val libArr = o.optJSONArray("pinnedLibraryItems")
            val libList = buildList {
                if (libArr != null) {
                    for (i in 0 until libArr.length().coerceAtMost(WidgetPreferences.MAX_LIBRARY_PINS)) {
                        val lo = libArr.optJSONObject(i) ?: continue
                        add(
                            WidgetLibraryItem(
                                key = lo.optString("key"),
                                kind = lo.optString("kind", "DOC"),
                                docId = lo.optLong("docId", 0L),
                                packId = lo.optString("packId", ""),
                                title = lo.optString("title", "Library item"),
                                subtitle = lo.optString("subtitle", ""),
                                badge = lo.optString("badge", "DOC"),
                                coverPathOrUri = lo.optString("cover", ""),
                                fileExt = lo.optString("ext", ""),
                                category = lo.optString("cat", "GUIDE")
                            )
                        )
                    }
                }
            }

            WidgetSnapshot(
                weatherTempText = o.optString("weatherTempText", "--°"),
                weatherCondition = o.optString("weatherCondition", "Weather Ready"),
                weatherDateLabel = o.optString("weatherDateLabel", ""),
                weatherTimeLabel = o.optString("weatherTimeLabel", ""),
                weatherTimezoneId = o.optString("weatherTimezoneId", ""),
                weatherTimezoneShort = o.optString("weatherTimezoneShort", ""),
                weatherLocationLabel = o.optString("weatherLocationLabel", "Open map to sync"),
                weatherStyle = style,
                weatherCode = if (o.has("weatherCode") && !o.isNull("weatherCode")) o.optInt("weatherCode") else null,
                hazardCount = o.optInt("hazardCount", 0),
                topHazardTitle = o.optString("topHazardTitle", ""),
                gpsActive = o.optBoolean("gpsActive", false),
                coordsLabel = o.optString("coordsLabel", "GPS standby"),
                elevationLabel = o.optString("elevationLabel", ""),
                trackRecordingActive = o.optBoolean("trackRecordingActive", false),
                activeRouteName = o.optString("activeRouteName", ""),
                trackDistanceLabel = o.optString("trackDistanceLabel", "0.0 km"),
                pinsCount = o.optInt("pinsCount", 0),
                tracksCount = o.optInt("tracksCount", 0),
                pinnedLocations = pinsList,
                aiModelName = o.optString("aiModelName", "Offline Search"),
                aiLoaded = o.optBoolean("aiLoaded", false),
                aiProfileLabel = o.optString("aiProfileLabel", "Balanced"),
                cpuRatio = o.optDouble("cpuRatio", 0.0).toFloat(),
                cpuPercent = o.optInt("cpuPercent", 0),
                cpuDetail = o.optString("cpuDetail", ""),
                cpuCores = o.optInt("cpuCores", 0),
                ramUsedMb = o.optLong("ramUsedMb", 0L),
                ramTotalMb = o.optLong("ramTotalMb", 0L),
                ramRatio = o.optDouble("ramRatio", 0.0).toFloat(),
                diskUsedGb = o.optDouble("diskUsedGb", 0.0).toFloat(),
                diskTotalGb = o.optDouble("diskTotalGb", 0.0).toFloat(),
                diskRatio = o.optDouble("diskRatio", 0.0).toFloat(),
                serverRunning = o.optBoolean("serverRunning", false),
                serverName = o.optString("serverName", "Campo Libre Hub"),
                serverUrl = o.optString("serverUrl", "http://localhost:8765"),
                serverPort = o.optInt("serverPort", 8765),
                serverLocked = o.optBoolean("serverLocked", false),
                serverRequests = o.optInt("serverRequests", 0),
                hotspotAlwaysOn = o.optBoolean("hotspotAlwaysOn", true),
                hotspotActive = o.optBoolean("hotspotActive", false),
                hotspotSsid = o.optString("hotspotSsid", ""),
                headingDeg = o.optInt("headingDeg", 0),
                headingCardinal = o.optString("headingCardinal", "N"),
                selectedToolIds = toolsList,
                docsCount = o.optInt("docsCount", 0),
                packsCount = o.optInt("packsCount", 0),
                activeDownloadLabel = o.optString("activeDownloadLabel", ""),
                activeDownloadProgress = o.optDouble("activeDownloadProgress", 0.0).toFloat(),
                pinnedLibraryItems = libList,
                libraryCarouselIndex = o.optInt("libraryCarouselIndex", 0),
                updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
            )
        }.getOrElse { WidgetSnapshot() }
    }

    fun save(context: Context, snapshot: WidgetSnapshot) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SNAPSHOT_JSON, toJson(snapshot)).apply()
    }

    fun load(context: Context): WidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return fromJson(prefs.getString(KEY_SNAPSHOT_JSON, null))
    }

    fun saveTheme(context: Context, theme: WidgetTheme) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_WIDGET_THEME, theme.name).apply()
    }

    fun loadTheme(context: Context): WidgetTheme {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_WIDGET_THEME, null)
        return WidgetTheme.entries.firstOrNull { it.name == raw } ?: WidgetTheme.GRADIENT
    }

    fun saveSelectedPinIds(context: Context, pinIds: List<Long>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SELECTED_PIN_IDS, JSONArray(pinIds).toString()).apply()
    }

    fun saveSelectedToolIds(context: Context, toolIds: List<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SELECTED_TOOL_IDS, JSONArray(normalizeToolIds(toolIds)).toString()).apply()
    }

    fun savePinnedLibraryKeys(context: Context, keys: List<String>) {
        val trimmed = keys.distinct().take(WidgetPreferences.MAX_LIBRARY_PINS)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PINNED_LIBRARY_KEYS, JSONArray(trimmed).toString()).apply()
        val snap = load(context)
        if (snap.libraryCarouselIndex >= trimmed.size) {
            saveLibraryCarouselIndex(context, 0)
        }
    }

    fun saveLibraryCarouselIndex(context: Context, index: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_LIBRARY_CAROUSEL_IDX, index.coerceAtLeast(0)).apply()
    }

    fun cycleLibraryCarousel(context: Context, delta: Int): Int {
        val snap = load(context)
        val next = cycleCarouselIndex(snap.libraryCarouselIndex, snap.pinnedLibraryItems.size, delta)
        saveLibraryCarouselIndex(context, next)
        save(context, snap.copy(libraryCarouselIndex = next, updatedAtMs = System.currentTimeMillis()))
        return next
    }

    fun saveHotspotAlwaysOn(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_HOTSPOT_ALWAYS_ON, enabled).apply()
    }

    fun loadHotspotAlwaysOn(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_HOTSPOT_ALWAYS_ON, true)
    }

    fun saveLocationTimezone(context: Context, timezoneId: String?) {
        val tz = timezoneId?.trim().orEmpty()
        if (tz.isBlank() || tz == "null") return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prev = prefs.getString(KEY_LOCATION_TZ_ID, "").orEmpty()
        if (prev != tz) {
            prefs.edit().putString(KEY_LOCATION_TZ_ID, tz).apply()
        }
    }

    fun saveSpotWeather(context: Context, spot: SpotWeatherSnapshot) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = JSONObject().apply {
            put("lat", spot.latitude)
            put("lon", spot.longitude)
            put("baseUrl", spot.forecastBaseUrl)
            spot.tempC?.let { put("tempC", it) }
            spot.apparentTempC?.let { put("apparentTempC", it) }
            spot.weatherCode?.let { put("weatherCode", it) }
            spot.isDay?.let { put("isDay", it) }
            spot.humidityPct?.let { put("humidityPct", it) }
            spot.windSpeedKmh?.let { put("windSpeedKmh", it) }
            spot.windDirDeg?.let { put("windDirDeg", it) }
            spot.cloudPct?.let { put("cloudPct", it) }
            spot.timezoneId?.takeIf { it.isNotBlank() }?.let { put("tzId", it) }
            put("fetchedAtMs", spot.fetchedAtMs)
        }.toString()
        prefs.edit().putString(KEY_SPOT_WEATHER_JSON, json).apply()
        saveLocationTimezone(context, spot.timezoneId)
        notifyWeatherSynced()
    }

    fun loadSpotWeather(context: Context): SpotWeatherSnapshot? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SPOT_WEATHER_JSON, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            SpotWeatherSnapshot(
                latitude = o.optDouble("lat", Double.NaN).takeIf { it.isFinite() } ?: return@runCatching null,
                longitude = o.optDouble("lon", Double.NaN).takeIf { it.isFinite() } ?: return@runCatching null,
                forecastBaseUrl = o.optString("baseUrl", WeatherDataSource.OPEN_METEO.baseUrl),
                tempC = if (o.has("tempC") && !o.isNull("tempC")) o.optDouble("tempC").takeIf { it.isFinite() } else null,
                apparentTempC = if (o.has("apparentTempC") && !o.isNull("apparentTempC")) o.optDouble("apparentTempC").takeIf { it.isFinite() } else null,
                weatherCode = if (o.has("weatherCode") && !o.isNull("weatherCode")) o.optInt("weatherCode") else null,
                isDay = if (o.has("isDay") && !o.isNull("isDay")) o.optBoolean("isDay") else null,
                humidityPct = if (o.has("humidityPct") && !o.isNull("humidityPct")) o.optInt("humidityPct") else null,
                windSpeedKmh = if (o.has("windSpeedKmh") && !o.isNull("windSpeedKmh")) o.optDouble("windSpeedKmh").takeIf { it.isFinite() } else null,
                windDirDeg = if (o.has("windDirDeg") && !o.isNull("windDirDeg")) o.optDouble("windDirDeg").takeIf { it.isFinite() } else null,
                cloudPct = if (o.has("cloudPct") && !o.isNull("cloudPct")) o.optInt("cloudPct") else null,
                timezoneId = o.optString("tzId").takeIf { it.isNotBlank() && it != "null" },
                fetchedAtMs = o.optLong("fetchedAtMs", 0L)
            )
        }.getOrNull()
    }

    fun loadPreferences(context: Context): WidgetPreferences {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pinIds = runCatching {
            val arr = JSONArray(prefs.getString(KEY_SELECTED_PIN_IDS, "[]"))
            List(arr.length()) { arr.optLong(it) }
        }.getOrDefault(emptyList())

        val toolIds = runCatching {
            val raw = prefs.getString(KEY_SELECTED_TOOL_IDS, null)
            if (raw.isNullOrBlank()) WidgetPreferences.DEFAULT_TOOL_IDS
            else {
                val arr = JSONArray(raw)
                normalizeToolIds(List(arr.length()) { arr.optString(it) })
            }
        }.getOrDefault(WidgetPreferences.DEFAULT_TOOL_IDS)

        val libKeys = runCatching {
            val arr = JSONArray(prefs.getString(KEY_PINNED_LIBRARY_KEYS, "[]"))
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }.take(WidgetPreferences.MAX_LIBRARY_PINS)
        }.getOrDefault(emptyList())

        return WidgetPreferences(
            selectedPinIds = pinIds,
            selectedToolIds = toolIds,
            pinnedLibraryKeys = libKeys,
            libraryCarouselIndex = prefs.getInt(KEY_LIBRARY_CAROUSEL_IDX, 0),
            hotspotAlwaysOn = prefs.getBoolean(KEY_HOTSPOT_ALWAYS_ON, true),
            savedTimezoneId = prefs.getString(KEY_LOCATION_TZ_ID, "").orEmpty()
        )
    }
}
