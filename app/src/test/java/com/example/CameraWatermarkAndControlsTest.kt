package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.core.GeoWatermarkConfig
import com.example.core.GeoWatermarkData
import com.example.core.GeoWatermarkRenderer
import com.example.core.GpsFix
import com.example.ui.components.CameraCaptureSettings
import com.example.ui.components.CameraCaptureSettingsStore
import com.example.ui.components.CameraGridMode
import com.example.ui.components.CameraVideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CameraWatermarkAndControlsTest {

    private val sampleData = GeoWatermarkData(
        latitude = 39.237255,
        longitude = -123.150032,
        dmsCoords = "39°14'14.1\"N 123°09'00.1\"W",
        mgrs = "10S DJ 87051 43116",
        placeTitle = "CA 20",
        addressLine = "CA 20, Mendocino County, California, 95482",
        elevationM = 449,
        elevationText = "449 m",
        elevationSource = "DEM",
        headingDeg = 42,
        headingCardinal = "NE",
        accuracyM = 5f,
        tempText = "11°C",
        weatherCondition = "Rain",
        weatherCode = 61,
        isDay = true,
        feelsLikeText = "7°C",
        humidityPct = 98,
        windText = "25.0 km/h SW",
        aqi = 36,
        aqiLabel = "Good",
        pmText = "2 / 3 µg/m³",
        sunrise = "07:32",
        sunset = "16:56",
        noteLabel = "Trail bridge check",
        locationSourceLabel = "NET"
    )

    @Test
    fun `watermark height scales proportionally on high resolution photos without tiny cap`() {
        val smallOverlay = GeoWatermarkRenderer.renderOverlayBitmap(900, 1200, sampleData, GeoWatermarkConfig.ALL)
        val largeOverlay = GeoWatermarkRenderer.renderOverlayBitmap(2700, 3600, sampleData, GeoWatermarkConfig.ALL)

        val smallFrac = opaqueHeightFraction(smallOverlay)
        val largeFrac = opaqueHeightFraction(largeOverlay)
        smallOverlay.recycle()
        largeOverlay.recycle()

        assertTrue("Small overlay must have visible watermark band ($smallFrac)", smallFrac > 0.10f)
        assertTrue("Large overlay must have visible watermark band ($largeFrac)", largeFrac > 0.10f)
        // High-res photo watermark must occupy roughly the same fraction of frame height as preview/small photo!
        assertEquals(smallFrac, largeFrac, 0.04f)
    }

    @Test
    fun `transparent video overlay leaves top frame clear and renders watermark at bottom`() {
        val overlay = GeoWatermarkRenderer.renderOverlayBitmap(720, 1280, sampleData, GeoWatermarkConfig.ALL)
        val topAlpha = overlay.getPixel(360, 120) ushr 24
        val bottomAlpha = overlay.getPixel(360, 1180) ushr 24
        overlay.recycle()

        assertEquals("Top video area must remain transparent", 0, topAlpha)
        assertTrue("Bottom watermark area must be opaque/frosted ($bottomAlpha)", bottomAlpha > 150)
    }

    @Test
    fun `camera capture settings persist ISO timer grid spirit level and video quality`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        assertFalse(CameraCaptureSettings.DEFAULT.hasActiveOverride)

        val custom = CameraCaptureSettings(
            iso = 800,
            exposureIndex = 0,
            timerSec = 5,
            gridMode = CameraGridMode.GOLDEN,
            showLevel = true,
            videoQuality = CameraVideoQuality.FHD
        )
        assertTrue(custom.hasActiveOverride)
        CameraCaptureSettingsStore.save(app, custom)

        val loaded = CameraCaptureSettingsStore.load(app)
        assertEquals(custom, loaded)
    }

    @Test
    fun `gps fix stores network and gps provider label`() {
        val netFix = GpsFix(latitude = -6.2, longitude = 106.8, provider = "network")
        assertEquals("network", netFix.provider)
        val gpsFix = GpsFix(latitude = -6.2, longitude = 106.8, provider = "gps")
        assertEquals("gps", gpsFix.provider)
    }

    @Test
    fun `resolveIsoStops filters standard stops to device sensor range`() {
        val defaults = com.example.ui.components.resolveIsoStops(null)
        assertTrue(defaults.contains(100) && defaults.contains(3200))

        val limited = com.example.ui.components.resolveIsoStops(200..1600)
        assertEquals(200, limited.first())
        assertEquals(1600, limited.last())
        assertTrue(limited.all { it in 200..1600 })
    }

    @Test
    fun `formatExposureEv and exposureIndexFromFraction map hardware range accurately`() {
        assertEquals("0.0", com.example.ui.components.formatExposureEv(0, 1f / 3f))
        assertEquals("+1.0", com.example.ui.components.formatExposureEv(3, 1f / 3f))
        assertEquals("-0.7", com.example.ui.components.formatExposureEv(-2, 1f / 3f))
        assertEquals("0.0", com.example.ui.components.formatExposureEv(-1, 0.01f))

        val range = -6..6
        assertEquals(-6, com.example.ui.components.exposureIndexFromFraction(0f, range))
        assertEquals(0, com.example.ui.components.exposureIndexFromFraction(0.5f, range))
        assertEquals(6, com.example.ui.components.exposureIndexFromFraction(1f, range))
        assertEquals(0, com.example.ui.components.exposureIndexFromFraction(0.8f, 0..0))
    }

    @Test
    fun `camera watermark draws distinct weather icons for clear partly cloudy and overcast`() {
        val clear = GeoWatermarkRenderer.renderOverlayBitmap(
            720, 1280, sampleData.copy(weatherCode = 0, weatherCondition = "Clear sky", isDay = true), GeoWatermarkConfig.ALL
        )
        val partly = GeoWatermarkRenderer.renderOverlayBitmap(
            720, 1280, sampleData.copy(weatherCode = 2, weatherCondition = "Partly cloudy", isDay = true), GeoWatermarkConfig.ALL
        )
        val overcast = GeoWatermarkRenderer.renderOverlayBitmap(
            720, 1280, sampleData.copy(weatherCode = 3, weatherCondition = "Overcast", isDay = true), GeoWatermarkConfig.ALL
        )

        var diffClearPartly = 0
        var diffPartlyOvercast = 0
        for (x in 0 until 720 step 4) {
            for (y in 900 until 1280 step 4) {
                val c = clear.getPixel(x, y)
                val p = partly.getPixel(x, y)
                val o = overcast.getPixel(x, y)
                if (c != p) diffClearPartly++
                if (p != o) diffPartlyOvercast++
            }
        }
        clear.recycle()
        partly.recycle()
        overcast.recycle()

        assertTrue("Clear and partly cloudy watermarks must differ visually ($diffClearPartly)", diffClearPartly > 15)
        assertTrue("Partly cloudy and overcast watermarks must differ visually ($diffPartlyOvercast)", diffPartlyOvercast > 15)
    }

    private fun opaqueHeightFraction(bmp: Bitmap): Float {
        val x = bmp.width / 2
        var firstOpaqueY = -1
        for (y in 0 until bmp.height) {
            val alpha = bmp.getPixel(x, y) ushr 24
            if (alpha > 180) {
                firstOpaqueY = y
                break
            }
        }
        if (firstOpaqueY < 0) return 0f
        return (bmp.height - firstOpaqueY).toFloat() / bmp.height.toFloat()
    }
}
