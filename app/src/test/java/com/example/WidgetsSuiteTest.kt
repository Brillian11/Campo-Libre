package com.example

import com.example.widgets.WidgetBitmapArtist
import com.example.widgets.WidgetSnapshot
import com.example.widgets.WidgetSnapshotStore
import com.example.widgets.WidgetType
import com.example.widgets.WidgetWeatherStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetsSuiteTest {

    @Test
    fun `snapshot JSON round-trip preserves all fields`() {
        val original = WidgetSnapshot(
            weatherTempText = "25°",
            weatherCondition = "Sunny",
            weatherDateLabel = "Monday, 21 September",
            weatherLocationLabel = "San Francisco",
            weatherStyle = WidgetWeatherStyle.SUNNY,
            hazardCount = 2,
            topHazardTitle = "Tropical Cyclone",
            gpsActive = true,
            coordsLabel = "-7.2500, 112.7500",
            trackRecordingActive = true,
            activeRouteName = "Mount Bromo Trail",
            trackDistanceLabel = "6.4 km",
            pinsCount = 12,
            tracksCount = 3,
            aiModelName = "Qwen2.5-0.5B",
            aiLoaded = true,
            aiProfileLabel = "Fast",
            ramUsedMb = 2400L,
            ramTotalMb = 6144L,
            ramRatio = 0.39f,
            serverRunning = true,
            serverName = "Campo Libre Hub",
            serverUrl = "http://192.168.43.1:8765",
            serverPort = 8765,
            serverLocked = true,
            serverRequests = 14,
            headingDeg = 185,
            headingCardinal = "S",
            docsCount = 9,
            packsCount = 4,
            activeDownloadLabel = "Wikipedia Mini",
            activeDownloadProgress = 0.62f,
            updatedAtMs = 1735170000000L
        )
        val json = WidgetSnapshotStore.toJson(original)
        val restored = WidgetSnapshotStore.fromJson(json)
        assertEquals(original, restored)
    }

    @Test
    fun `weather style resolver prioritizes hazards storms and day-night`() {
        assertEquals(
            WidgetWeatherStyle.HAZARD,
            WidgetSnapshotStore.resolveWeatherStyle(weatherCode = 0, isDay = true, hazardCount = 1)
        )
        assertEquals(
            WidgetWeatherStyle.RAIN_STORM,
            WidgetSnapshotStore.resolveWeatherStyle(weatherCode = 95, isDay = true, hazardCount = 0)
        )
        assertEquals(
            WidgetWeatherStyle.CLOUDY_NIGHT,
            WidgetSnapshotStore.resolveWeatherStyle(weatherCode = 3, isDay = false, hazardCount = 0)
        )
        assertEquals(
            WidgetWeatherStyle.SUNNY,
            WidgetSnapshotStore.resolveWeatherStyle(weatherCode = 0, isDay = true, hazardCount = 0)
        )
        assertEquals(
            WidgetWeatherStyle.PARTLY_CLOUDY,
            WidgetSnapshotStore.resolveWeatherStyle(weatherCode = 2, isDay = true, hazardCount = 0)
        )
        assertEquals(
            WidgetWeatherStyle.CLOUDY,
            WidgetSnapshotStore.resolveWeatherStyle(weatherCode = 3, isDay = true, hazardCount = 0)
        )
        assertEquals("Overcast", WidgetSnapshotStore.conditionLabelForCode(3, isDay = true))
        assertEquals("Partly Cloudy", WidgetSnapshotStore.conditionLabelForCode(2, isDay = true))
    }

    @Test
    fun `QR encoder produces non-empty scannable bitmap for LAN server URL`() {
        val qr = WidgetBitmapArtist.encodeQrBitmap("http://192.168.43.1:8765", 240)
        assertNotNull(qr)
        assertEquals(240, qr!!.width)
        assertEquals(240, qr.height)
        val pixels = IntArray(qr.width * qr.height)
        qr.getPixels(pixels, 0, qr.width, 0, 0, qr.width, qr.height)
        assertTrue("QR bitmap should contain dark modules", pixels.any { (it and 0x00FFFFFF) < 0x404040 })
        assertTrue("QR bitmap should contain white quiet zone", pixels.any { (it and 0x00FFFFFF) > 0xF0F0F0 })
        qr.recycle()
    }

    @Test
    fun `all 6 home-screen widget banners and weather variants render cleanly`() {
        val base = WidgetSnapshot(
            weatherTempText = "22°",
            weatherCondition = "Cloudy Night",
            weatherDateLabel = "Tuesday, 22 September",
            weatherLocationLabel = "Paris",
            weatherStyle = WidgetWeatherStyle.CLOUDY_NIGHT,
            gpsActive = true,
            coordsLabel = "48.8566, 2.3522",
            trackRecordingActive = true,
            trackDistanceLabel = "4.2 km",
            pinsCount = 7,
            tracksCount = 2,
            aiModelName = "SmolLM2-360M",
            aiLoaded = true,
            ramUsedMb = 3072L,
            ramTotalMb = 8192L,
            ramRatio = 0.375f,
            serverRunning = true,
            serverUrl = "http://192.168.1.42:8765",
            headingDeg = 92,
            headingCardinal = "E",
            docsCount = 15,
            packsCount = 5,
            activeDownloadLabel = "First Aid Pack",
            activeDownloadProgress = 0.45f
        )

        WidgetType.entries.forEach { type ->
            val bmp = WidgetBitmapArtist.renderWidget(type, base, widthPx = 960, heightPx = 270)
            assertEquals(960, bmp.width)
            assertEquals(270, bmp.height)
            bmp.recycle()
        }

        WidgetWeatherStyle.entries.forEach { style ->
            val bmp = WidgetBitmapArtist.renderWidget(
                WidgetType.WEATHER_ALERTS,
                base.copy(weatherStyle = style, hazardCount = if (style == WidgetWeatherStyle.HAZARD) 2 else 0),
                widthPx = 960,
                heightPx = 270
            )
            assertNotNull(bmp)
            assertTrue(bmp.getPixel(480, 135) ushr 24 > 200)
            bmp.recycle()
        }
    }

    @Test
    fun `all 6 widgets fill 3x2 4x2 2x2 and 4x1 canvases edge-to-edge without letterboxing`() {
        val sample = WidgetSnapshot(
            weatherTempText = "10°",
            weatherCondition = "Cloudy Night",
            weatherDateLabel = "Saturday, 26 December",
            weatherLocationLabel = "39.237255, -123.150032",
            weatherStyle = WidgetWeatherStyle.CLOUDY_NIGHT,
            gpsActive = true,
            coordsLabel = "39.2372, -123.1500",
            pinsCount = 5,
            tracksCount = 2,
            aiModelName = "Qwen2.5-0.5B",
            aiLoaded = true,
            ramUsedMb = 2200L,
            ramTotalMb = 6144L,
            ramRatio = 0.36f,
            serverRunning = false,
            serverUrl = "http://192.168.43.1:8765",
            headingDeg = 180,
            headingCardinal = "S",
            docsCount = 8,
            packsCount = 3
        )
        val sizes = listOf(
            960 to 270, // 4x1 banner
            680 to 440, // 3x2 card
            960 to 480, // 4x2 card
            440 to 440  // 2x2 square card
        )
        sizes.forEach { (w, h) ->
            WidgetType.entries.forEach { type ->
                val bmp = WidgetBitmapArtist.renderWidget(type, sample, widthPx = w, heightPx = h)
                assertEquals(w, bmp.width)
                assertEquals(h, bmp.height)
                // Top-center and bottom-center pixels must be opaque (no vertical floating strip!)
                assertTrue("${type.name} ${w}x$h top band should be filled", (bmp.getPixel(w / 2, h / 12) ushr 24) > 220)
                assertTrue("${type.name} ${w}x$h bottom band should be filled", (bmp.getPixel(w / 2, h - h / 12) ushr 24) > 220)
                bmp.recycle()
            }
        }
    }

    @Test
    fun `scaled pixel bounds preserve aspect ratio and stay within RemoteViews limits`() {
        val (w1, h1) = com.example.widgets.CampoLibreWidgetUpdater.computeScaledPixelBounds(270f, 180f)
        assertTrue(w1 in 280..1080 && h1 in 120..720)
        val ratioIn = 270f / 180f
        val ratioOut = w1.toFloat() / h1.toFloat()
        assertEquals(ratioIn, ratioOut, 0.03f)

        val (w2, h2) = com.example.widgets.CampoLibreWidgetUpdater.computeScaledPixelBounds(600f, 400f)
        assertTrue(w2 <= 1080 && h2 <= 720)
        assertEquals(600f / 400f, w2.toFloat() / h2.toFloat(), 0.03f)
    }

    @Test
    fun `LAN server toggle button renders distinct OFF and ON states and never opens MainActivity`() {
        val offSnap = WidgetSnapshot(serverRunning = false, serverUrl = "http://192.168.1.42:8765")
        val onSnap = WidgetSnapshot(serverRunning = true, serverUrl = "http://192.168.1.42:8765")

        val sizes = listOf(960 to 270, 680 to 440, 960 to 480)
        sizes.forEach { (w, h) ->
            val offBmp = WidgetBitmapArtist.renderWidget(WidgetType.LAN_SERVER_QR, offSnap, w, h)
            val onBmp = WidgetBitmapArtist.renderWidget(WidgetType.LAN_SERVER_QR, onSnap, w, h)
            var diffs = 0
            for (x in 0 until w step 16) {
                for (y in 0 until h step 16) {
                    if (offBmp.getPixel(x, y) != onBmp.getPixel(x, y)) diffs++
                }
            }
            assertTrue("OFF vs ON LAN widget ${w}x$h should visibly change", diffs > 20)
            offBmp.recycle()
            onBmp.recycle()
        }

        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val shadowApp = org.robolectric.Shadows.shadowOf(app)
        shadowApp.clearStartedServices()
        val provider = com.example.widgets.LanServerQrWidgetProvider()
        val toggleIntent = android.content.Intent(com.example.widgets.CampoLibreWidgetUpdater.ACTION_WIDGET_TOGGLE_SERVER)
        provider.onReceive(app, toggleIntent)

        // Must NOT launch MainActivity
        org.junit.Assert.assertNull(shadowApp.nextStartedActivity)
        // Must dispatch headless ACTION_TOGGLE to NomadServerService
        val startedService = shadowApp.nextStartedService
        assertNotNull(startedService)
        assertEquals(com.example.core.NomadServerService.ACTION_TOGGLE, startedService.action)
    }

    @Test
    fun `Material You theme persists and renders distinct A17 widgets in light and dark modes`() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        assertEquals(com.example.widgets.WidgetTheme.GRADIENT, WidgetSnapshotStore.loadTheme(app))
        WidgetSnapshotStore.saveTheme(app, com.example.widgets.WidgetTheme.MATERIAL_YOU)
        assertEquals(com.example.widgets.WidgetTheme.MATERIAL_YOU, WidgetSnapshotStore.loadTheme(app))
        WidgetSnapshotStore.saveTheme(app, com.example.widgets.WidgetTheme.GRADIENT)

        val snap = WidgetSnapshot(
            weatherTempText = "21°",
            weatherCondition = "Sunny",
            weatherDateLabel = "Saturday, 26 December",
            weatherLocationLabel = "Field Camp",
            weatherStyle = WidgetWeatherStyle.SUNNY,
            gpsActive = true,
            coordsLabel = "39.2372, -123.1500",
            pinsCount = 6,
            tracksCount = 2,
            aiModelName = "Qwen2.5-0.5B",
            aiLoaded = true,
            ramUsedMb = 2500L,
            ramTotalMb = 6144L,
            ramRatio = 0.41f,
            serverRunning = true,
            serverUrl = "http://192.168.43.1:8765",
            headingDeg = 270,
            headingCardinal = "W",
            docsCount = 12,
            packsCount = 4
        )
        val palettes = listOf(
            com.example.widgets.MaterialYouPalette.fallback(isDark = false),
            com.example.widgets.MaterialYouPalette.fallback(isDark = true)
        )
        val sizes = listOf(960 to 270, 680 to 440, 960 to 480, 440 to 440)
        palettes.forEach { pal ->
            sizes.forEach { (w, h) ->
                WidgetType.entries.forEach { type ->
                    val bmp = WidgetBitmapArtist.renderWidget(
                        type = type,
                        snapshot = snap,
                        widthPx = w,
                        heightPx = h,
                        theme = com.example.widgets.WidgetTheme.MATERIAL_YOU,
                        materialPalette = pal
                    )
                    assertEquals(w, bmp.width)
                    assertEquals(h, bmp.height)
                    assertTrue("${type.name} MY top band filled", (bmp.getPixel(w / 2, h / 12) ushr 24) > 220)
                    assertTrue("${type.name} MY bottom band filled", (bmp.getPixel(w / 2, h - h / 12) ushr 24) > 220)
                    bmp.recycle()
                }
            }
        }

        // Visually distinct from Vibrant Gradient theme
        val grad = WidgetBitmapArtist.renderWidget(WidgetType.WEATHER_ALERTS, snap, 960, 270, com.example.widgets.WidgetTheme.GRADIENT)
        val my = WidgetBitmapArtist.renderWidget(WidgetType.WEATHER_ALERTS, snap, 960, 270, com.example.widgets.WidgetTheme.MATERIAL_YOU, palettes.first())
        assertTrue("Material You must differ visually from Vibrant Gradient", grad.getPixel(40, 135) != my.getPixel(40, 135))
        grad.recycle()
        my.recycle()
    }

    @Test
    fun `weather widget click intent opens MAP tab and expanded weather page`() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val views = com.example.widgets.CampoLibreWidgetUpdater.buildRemoteViews(
            context = app,
            type = WidgetType.WEATHER_ALERTS,
            snapshot = WidgetSnapshot(weatherTempText = "28°", weatherCondition = "Sunny")
        )
        val host = android.appwidget.AppWidgetHostView(app)
        val view = views.apply(app, host)
        val root = view.findViewById<android.view.View>(R.id.widget_root)
        assertNotNull(root)
        assertTrue(root.performClick())

        val shadowApp = org.robolectric.Shadows.shadowOf(app)
        val launched = shadowApp.nextStartedActivity
        assertNotNull("Clicking weather widget should launch MainActivity", launched)
        assertEquals("MAP", launched.getStringExtra(com.example.widgets.CampoLibreWidgetUpdater.EXTRA_WIDGET_TARGET))
        assertTrue(
            "Weather widget launch intent must request openWeather = true",
            launched.getBooleanExtra(com.example.widgets.CampoLibreWidgetUpdater.EXTRA_WIDGET_OPEN_WEATHER, false)
        )
    }
}
