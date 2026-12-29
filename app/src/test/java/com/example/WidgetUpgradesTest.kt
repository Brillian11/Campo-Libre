package com.example

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.core.DeviceTelemetry
import com.example.core.DeviceTier
import com.example.core.GovernorState
import com.example.core.HardwareSnapshot
import com.example.core.MeasurementUnit
import com.example.core.NomadServerStatus
import com.example.core.TrackRecordingState
import com.example.core.WeatherUnit
import com.example.data.db.FieldPinEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.PackEntryEntity
import com.example.widgets.CampoLibreWidgetUpdater
import com.example.widgets.LibraryDownloadsWidgetProvider
import com.example.widgets.MaterialYouPalette
import com.example.widgets.WidgetBitmapArtist
import com.example.widgets.WidgetCoverLoader
import com.example.widgets.WidgetLibraryItem
import com.example.widgets.WidgetPinnedLocation
import com.example.widgets.WidgetPreferences
import com.example.widgets.WidgetSnapshot
import com.example.widgets.WidgetSnapshotStore
import com.example.widgets.WidgetTheme
import com.example.widgets.WidgetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetUpgradesTest {

    @Test
    fun `weather snapshot uses place timezone rather than device default`() {
        // 2026-06-15T18:00:00Z -> 11:00 PDT in Los Angeles, 01:00+1 WIB in Jakarta
        val epochMs = 1781546400000L
        val la = WidgetSnapshotStore.buildSnapshot(
            weatherPayload = null,
            hazards = emptyList(),
            weatherUnit = WeatherUnit.CELSIUS,
            measurementUnit = MeasurementUnit.METRIC,
            gpsLocation = 34.05 to -118.24,
            trackRecording = TrackRecordingState(),
            activeRouteName = null,
            pinsCount = 0,
            tracksCount = 0,
            governorState = GovernorState(),
            hardware = dummyHardware(),
            aiProfileLabel = "Balanced",
            serverStatus = NomadServerStatus(),
            docs = emptyList(),
            packs = emptyList(),
            activeDownloadLabel = "",
            activeDownloadProgress = 0f,
            timezoneId = "America/Los_Angeles",
            nowMs = epochMs
        )
        val jkt = WidgetSnapshotStore.buildSnapshot(
            weatherPayload = null,
            hazards = emptyList(),
            weatherUnit = WeatherUnit.CELSIUS,
            measurementUnit = MeasurementUnit.METRIC,
            gpsLocation = -6.20 to 106.82,
            trackRecording = TrackRecordingState(),
            activeRouteName = null,
            pinsCount = 0,
            tracksCount = 0,
            governorState = GovernorState(),
            hardware = dummyHardware(),
            aiProfileLabel = "Balanced",
            serverStatus = NomadServerStatus(),
            docs = emptyList(),
            packs = emptyList(),
            activeDownloadLabel = "",
            activeDownloadProgress = 0f,
            timezoneId = "Asia/Jakarta",
            nowMs = epochMs
        )
        assertEquals("America/Los_Angeles", la.weatherTimezoneId)
        assertEquals("Asia/Jakarta", jkt.weatherTimezoneId)
        assertEquals("11:00", la.weatherTimeLabel)
        assertEquals("01:00", jkt.weatherTimeLabel)
        assertNotEquals(la.weatherDateLabel, jkt.weatherDateLabel)
    }

    @Test
    fun `snapshot JSON round-trip preserves new telemetry pins tools hotspot and carousel fields`() {
        val original = WidgetSnapshot(
            weatherTimezoneId = "Asia/Tokyo",
            weatherTimezoneShort = "JST",
            weatherTimeLabel = "14:25",
            pinnedLocations = listOf(
                WidgetPinnedLocation(1L, "Basecamp", "BASECAMP", 35.68, 139.76, "2.4 km"),
                WidgetPinnedLocation(2L, "Water Spring", "WATER", 35.69, 139.77, "420 m")
            ),
            cpuRatio = 0.42f,
            cpuPercent = 42,
            cpuDetail = "2.1 GHz · 8c",
            cpuCores = 8,
            ramUsedMb = 4096L,
            ramTotalMb = 8192L,
            ramRatio = 0.50f,
            diskUsedGb = 64.5f,
            diskTotalGb = 128.0f,
            diskRatio = 0.504f,
            hotspotAlwaysOn = true,
            hotspotActive = true,
            hotspotSsid = "AndroidShare_42",
            selectedToolIds = listOf("GEO_CAMERA", "QR_SCANNER", "EMERGENCY_ICE", "COMPASS"),
            pinnedLibraryItems = listOf(
                WidgetLibraryItem("DOC:1", "DOC", docId = 1L, title = "First Aid Guide", subtitle = "MEDICAL", badge = "GUIDE", category = "MEDICAL"),
                WidgetLibraryItem("PACK:p1", "PACK", packId = "p1", title = "Wiki Mini", subtitle = "ZIM · 512 MB", badge = "ZIM", category = "ZIM")
            ),
            libraryCarouselIndex = 1,
            updatedAtMs = 1781546400000L
        )
        val restored = WidgetSnapshotStore.fromJson(WidgetSnapshotStore.toJson(original))
        assertEquals(original, restored)
    }

    @Test
    fun `library pins clamp to 3 and carousel cycles with wrap-around via provider broadcast`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val docs = (1L..4L).map { id ->
            KnowledgeDocEntity(id = id, title = "Field Manual $id", category = "SURVIVAL", sourceKind = "FIELD_GUIDE", license = "CC-BY")
        }
        WidgetSnapshotStore.savePinnedLibraryKeys(app, listOf("DOC:1", "DOC:2", "DOC:3", "DOC:4"))
        val prefs = WidgetSnapshotStore.loadPreferences(app)
        assertEquals(3, prefs.pinnedLibraryKeys.size)

        val snap = WidgetSnapshotStore.buildSnapshot(
            weatherPayload = null,
            hazards = emptyList(),
            weatherUnit = WeatherUnit.CELSIUS,
            measurementUnit = MeasurementUnit.METRIC,
            gpsLocation = null,
            trackRecording = TrackRecordingState(),
            activeRouteName = null,
            pinsCount = 0,
            tracksCount = 0,
            governorState = GovernorState(),
            hardware = dummyHardware(),
            aiProfileLabel = "Balanced",
            serverStatus = NomadServerStatus(),
            docs = docs,
            packs = emptyList(),
            activeDownloadLabel = "",
            activeDownloadProgress = 0f,
            preferences = prefs
        )
        assertEquals(3, snap.pinnedLibraryItems.size)
        WidgetSnapshotStore.save(app, snap)

        val provider = LibraryDownloadsWidgetProvider()
        provider.onReceive(app, Intent(CampoLibreWidgetUpdater.ACTION_LIBRARY_NEXT))
        assertEquals(1, WidgetSnapshotStore.load(app).libraryCarouselIndex)
        provider.onReceive(app, Intent(CampoLibreWidgetUpdater.ACTION_LIBRARY_NEXT))
        assertEquals(2, WidgetSnapshotStore.load(app).libraryCarouselIndex)
        provider.onReceive(app, Intent(CampoLibreWidgetUpdater.ACTION_LIBRARY_NEXT))
        assertEquals(0, WidgetSnapshotStore.load(app).libraryCarouselIndex)
        provider.onReceive(app, Intent(CampoLibreWidgetUpdater.ACTION_LIBRARY_PREV))
        assertEquals(2, WidgetSnapshotStore.load(app).libraryCarouselIndex)
    }

    @Test
    fun `map pins device stats custom tools and library cover carousel render in both themes`() {
        val pins = listOf(
            FieldPinEntity(id = 10L, name = "Ridge Camp", category = "BASECAMP", latitude = 39.25, longitude = -123.16),
            FieldPinEntity(id = 11L, name = "Creek Source", category = "WATER", latitude = 39.24, longitude = -123.155)
        )
        val docs = listOf(
            KnowledgeDocEntity(id = 1L, title = "Wilderness First Aid", category = "MEDICAL", sourceKind = "FIELD_GUIDE", license = "CC-BY"),
            KnowledgeDocEntity(id = 2L, title = "Water Purification", category = "WATER", sourceKind = "USER_PDF", license = "Local", fileUri = "/tmp/water.pdf")
        )
        val packs = listOf(
            PackEntryEntity(
                id = "wiki_mini",
                name = "Wikipedia Mini",
                kind = "ZIM",
                sizeMb = 420,
                minRamMb = 1024,
                license = "CC-BY-SA",
                recommendedTier = "4GB",
                summary = "Compact encyclopedia",
                expectedExtension = "zim",
                localFilePath = "/tmp/wiki.zim"
            )
        )
        val snap = WidgetSnapshotStore.buildSnapshot(
            weatherPayload = null,
            hazards = emptyList(),
            weatherUnit = WeatherUnit.CELSIUS,
            measurementUnit = MeasurementUnit.METRIC,
            gpsLocation = 39.237 to -123.150,
            trackRecording = TrackRecordingState(),
            activeRouteName = null,
            pinsCount = pins.size,
            tracksCount = 1,
            governorState = GovernorState(),
            hardware = dummyHardware(),
            aiProfileLabel = "Balanced",
            serverStatus = NomadServerStatus(isRunning = true, localIp = "192.168.43.1", port = 8765),
            docs = docs,
            packs = packs,
            activeDownloadLabel = "",
            activeDownloadProgress = 0f,
            timezoneId = "America/Los_Angeles",
            telemetry = DeviceTelemetry(
                cpuRatio = 0.55f,
                cpuPercent = 55,
                cpuLabel = "CPU",
                cpuDetail = "2.2 GHz · 8c",
                cpuCores = 8,
                ramUsedMb = 3600L,
                ramTotalMb = 8192L,
                ramRatio = 0.44f,
                diskUsedGb = 54f,
                diskTotalGb = 128f,
                diskRatio = 0.42f
            ),
            pins = pins,
            preferences = WidgetPreferences(
                selectedPinIds = listOf(10L, 11L),
                selectedToolIds = listOf("GEO_CAMERA", "QR_SCANNER", "EMERGENCY_ICE", "SITREP"),
                pinnedLibraryKeys = listOf("DOC:1", "DOC:2", "PACK:wiki_mini"),
                libraryCarouselIndex = 0
            ),
            hotspotActive = true,
            hotspotSsid = "CampoHub"
        )
        assertEquals(2, snap.pinnedLocations.size)
        assertEquals(3, snap.pinnedLibraryItems.size)
        assertEquals(listOf("GEO_CAMERA", "QR_SCANNER", "EMERGENCY_ICE", "SITREP"), snap.selectedToolIds)

        val cover = WidgetCoverLoader.generateTypographicCover(snap.pinnedLibraryItems.first())
        assertTrue(cover.width > 0 && cover.height > 0)
        cover.recycle()

        val palette = MaterialYouPalette.fallback(isDark = true)
        listOf(WidgetTheme.GRADIENT, WidgetTheme.MATERIAL_YOU).forEach { theme ->
            listOf(960 to 270, 680 to 440).forEach { (w, h) ->
                listOf(
                    WidgetType.WEATHER_ALERTS,
                    WidgetType.NAVIGATION_MAP,
                    WidgetType.AI_RAM_STATUS,
                    WidgetType.LAN_SERVER_QR,
                    WidgetType.FIELD_TOOLS_SOS,
                    WidgetType.LIBRARY_DOWNLOADS
                ).forEach { type ->
                    val bmp = WidgetBitmapArtist.renderWidget(type, snap, w, h, theme, palette)
                    assertEquals(w, bmp.width)
                    assertEquals(h, bmp.height)
                    assertTrue((bmp.getPixel(w / 2, h / 2) ushr 24) > 200)
                    bmp.recycle()
                }
            }
        }
    }

    @Test
    fun `buildSnapshot prefers matching SpotWeatherSnapshot and withLiveClock refreshes time in location timezone`() {
        val t0 = 1781546400000L // 2026-06-15T18:00:00Z -> 01:00+1 WIB in Asia/Jakarta
        val spot = com.example.core.SpotWeatherSnapshot(
            latitude = -8.1844,
            longitude = 111.7423,
            forecastBaseUrl = com.example.core.WeatherDataSource.OPEN_METEO_ECMWF.baseUrl,
            tempC = 34.2,
            apparentTempC = 37.0,
            weatherCode = 3,
            isDay = true,
            humidityPct = 70,
            windSpeedKmh = 13.4,
            cloudPct = 85,
            timezoneId = "Asia/Jakarta",
            fetchedAtMs = t0
        )
        val snap = WidgetSnapshotStore.buildSnapshot(
            weatherPayload = null,
            hazards = emptyList(),
            weatherUnit = WeatherUnit.CELSIUS,
            measurementUnit = MeasurementUnit.METRIC,
            gpsLocation = -8.18444 to 111.74229,
            trackRecording = TrackRecordingState(),
            activeRouteName = null,
            pinsCount = 0,
            tracksCount = 0,
            governorState = GovernorState(),
            hardware = dummyHardware(),
            aiProfileLabel = "Balanced",
            serverStatus = NomadServerStatus(),
            docs = emptyList(),
            packs = emptyList(),
            activeDownloadLabel = "",
            activeDownloadProgress = 0f,
            nowMs = t0,
            spotWeather = spot
        )
        assertEquals("34°", snap.weatherTempText)
        assertEquals("Overcast", snap.weatherCondition)
        assertEquals(com.example.widgets.WidgetWeatherStyle.CLOUDY, snap.weatherStyle)
        assertEquals("Asia/Jakarta", snap.weatherTimezoneId)
        assertEquals("01:00", snap.weatherTimeLabel)

        // 5 minutes later, withLiveClock updates the displayed minute and switches to night when after sunset
        val tLater = t0 + 5 * 60_000L
        val refreshed = WidgetSnapshotStore.withLiveClock(snap, nowMs = tLater)
        assertEquals("01:05", refreshed.weatherTimeLabel)
    }

    private fun dummyHardware() = HardwareSnapshot(
        totalRamMb = 8192L,
        availRamMb = 4096L,
        appHeapUsedMb = 128L,
        appHeapMaxMb = 512L,
        isLowMemory = false,
        isLowRamDevice = false,
        storageFreeGb = 64f,
        storageTotalGb = 128f,
        cpuCores = 8,
        primaryAbi = "arm64-v8a",
        thermalStatusLabel = "Nominal",
        thermalSeverity = 0,
        thermalHeadroom = 0.8f,
        androidVersion = "16",
        apiLevel = 36,
        tier = DeviceTier.entries.first(),
        externalPackDir = "/tmp/packs"
    )
}
