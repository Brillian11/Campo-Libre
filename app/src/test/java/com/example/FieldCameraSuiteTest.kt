package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.example.core.FieldMediaType
import com.example.core.FieldPhotoStorage
import com.example.core.FieldQrDecoder
import com.example.core.GeoWatermarkConfig
import com.example.core.GeoWatermarkData
import com.example.core.GeoWatermarkRenderer
import com.example.core.ParsedQrResult
import com.example.ui.components.FieldToolId
import com.example.widgets.WidgetBitmapArtist
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class FieldCameraSuiteTest {

    @Test
    fun `geotag watermark stamps full address weather AQI and telemetry onto landscape and portrait photos`() {
        val fullData = GeoWatermarkData(
            latitude = 39.2373,
            longitude = -123.1500,
            mgrs = "10S EG 87059 42815",
            placeTitle = "CA 20",
            addressLine = "CA 20, Mendocino County, California, 95482, United States",
            elevationM = 449,
            elevationText = "449 m",
            elevationSource = "DEM",
            headingDeg = 142,
            headingCardinal = "SE",
            accuracyM = 5.0f,
            speedText = "0.0 km/h",
            tempText = "11°C",
            weatherCondition = "Rain",
            weatherCode = 63,
            isDay = true,
            feelsLikeText = "7°C",
            humidityPct = 98,
            windText = "25.0 km/h SW",
            aqi = 36,
            aqiLabel = "Good",
            pmText = "2 / 3 µg/m³",
            sunrise = "07:32",
            sunset = "16:56",
            timestampMs = 1735170000000L,
            noteLabel = "Highway culvert check"
        )
        assertTrue(fullData.resolvedDmsCoords().contains("39°14'"))
        assertTrue(fullData.hasWeatherTile)
        assertTrue(fullData.hasAqiTile)
        assertTrue(fullData.hasEnvDetails)
        assertTrue(fullData.hasSunTimes)

        // Landscape check
        val land = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
        Canvas(land).drawColor(Color.rgb(90, 130, 160))
        val landStamped = GeoWatermarkRenderer.stampBitmap(land, fullData)
        assertEquals(1200, landStamped.width)
        assertEquals(900, landStamped.height)
        // Compact card must keep the upper half completely untouched
        assertEquals(land.getPixel(600, 200), landStamped.getPixel(600, 200))
        assertEquals(land.getPixel(600, 420), landStamped.getPixel(600, 420))
        var changedLand = 0
        for (x in 40..1160 step 25) {
            for (y in 660..880 step 12) {
                if (landStamped.getPixel(x, y) != land.getPixel(x, y)) changedLand++
            }
        }
        assertTrue("Compact landscape watermark should render cleanly over bottom region", changedLand > 180)
        land.recycle()
        landStamped.recycle()

        // Portrait check + alternate weather glyph branches (clear night, thunderstorm, snow)
        val port = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888)
        Canvas(port).drawColor(Color.rgb(180, 195, 205))
        val portStamped = GeoWatermarkRenderer.stampBitmap(port, fullData.copy(weatherCode = 0, isDay = false))
        assertEquals(900, portStamped.width)
        assertEquals(1200, portStamped.height)
        assertEquals(port.getPixel(450, 300), portStamped.getPixel(450, 300))
        var changedPort = 0
        for (x in 40..860 step 20) {
            for (y in 940..1170 step 12) {
                if (portStamped.getPixel(x, y) != port.getPixel(x, y)) changedPort++
            }
        }
        assertTrue("Compact portrait watermark should render cleanly over bottom region", changedPort > 180)
        val stormStamped = GeoWatermarkRenderer.stampBitmap(port, fullData.copy(weatherCode = 95, isDay = true))
        val snowStamped = GeoWatermarkRenderer.stampBitmap(port, fullData.copy(weatherCode = 73, isDay = true))
        stormStamped.recycle()
        snowStamped.recycle()
        port.recycle()
        portStamped.recycle()
    }

    @Test
    fun `geotag watermark degrades cleanly when offline without weather or address`() {
        val raw = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
        Canvas(raw).drawColor(Color.rgb(90, 130, 160))

        val offlineData = GeoWatermarkData(
            latitude = -7.9425,
            longitude = 112.9530,
            mgrs = "49M BM 74180 21520",
            elevationM = 2329,
            elevationSource = "GPS",
            headingDeg = 142,
            headingCardinal = "SE",
            accuracyM = 4.2f,
            timestampMs = 1735170000000L
        )
        val stamped = GeoWatermarkRenderer.stampBitmap(raw, offlineData)
        assertEquals(800, stamped.width)
        assertEquals(600, stamped.height)
        // Top of image must remain untouched (card stays compact at bottom)
        assertEquals(raw.getPixel(400, 80), stamped.getPixel(400, 80))

        var changed = 0
        for (x in 40..760 step 20) {
            for (y in 440..580 step 10) {
                if (stamped.getPixel(x, y) != raw.getPixel(x, y)) changed++
            }
        }
        assertTrue("Offline watermark should modify bottom card pixels", changed > 60)
        raw.recycle()
        stamped.recycle()
    }

    @Test
    fun `offline ZXing decoder round-trips generated LAN Server QR bitmap`() {
        val url = "http://192.168.43.1:8765"
        val qrBmp = WidgetBitmapArtist.encodeQrBitmap(url, 320)
        assertNotNull(qrBmp)
        val decoded = FieldQrDecoder.decodeBitmap(qrBmp!!)
        assertEquals(url, decoded)
        val parsed = FieldQrDecoder.parseQrTarget(decoded!!)
        assertTrue(parsed is ParsedQrResult.LanServer)
        assertEquals(url, (parsed as ParsedQrResult.LanServer).url)
        qrBmp.recycle()
    }

    @Test
    fun `QR target parser recognizes LAN URLs geo coordinates and plain text`() {
        val lan = FieldQrDecoder.parseQrTarget("http://10.0.0.5:8765")
        assertEquals(ParsedQrResult.LanServer("http://10.0.0.5:8765"), lan)

        val geo = FieldQrDecoder.parseQrTarget("geo:39.237255,-123.150032?q=39.237255,-123.150032(Base+Camp)")
        assertTrue(geo is ParsedQrResult.GeoLocation)
        geo as ParsedQrResult.GeoLocation
        assertEquals(39.237255, geo.lat, 0.0001)
        assertEquals(-123.150032, geo.lon, 0.0001)
        assertEquals("Base Camp", geo.label)

        val text = FieldQrDecoder.parseQrTarget("EMERGENCY-CHANNEL-7")
        assertEquals(ParsedQrResult.PlainText("EMERGENCY-CHANNEL-7"), text)
    }

    @Test
    fun `media storage lists photos and videos newest-first filters invalid files and deletes cleanly`() {
        val tempDir = Files.createTempDirectory("campo_media_test").toFile()
        try {
            val olderPhoto = File(tempDir, "field_old.jpg").apply {
                writeBytes(byteArrayOf(1, 2, 3))
                setLastModified(1_700_000_000_000L)
            }
            val newerVideo = File(tempDir, "field_new.mp4").apply {
                writeBytes(byteArrayOf(4, 5, 6, 7))
                setLastModified(1_700_000_010_000L)
            }
            val midPhoto = File(tempDir, "field_mid.jpeg").apply {
                writeBytes(byteArrayOf(8, 9))
                setLastModified(1_700_000_005_000L)
            }
            // Should be ignored: empty media file and unsupported extension
            File(tempDir, "empty.jpg").createNewFile()
            File(tempDir, "notes.txt").apply { writeText("ignore me") }

            val items = FieldPhotoStorage.listMediaInDir(tempDir)
            assertEquals(3, items.size)
            assertEquals(newerVideo.name, items[0].file.name)
            assertEquals(FieldMediaType.VIDEO, items[0].type)
            assertEquals(midPhoto.name, items[1].file.name)
            assertEquals(FieldMediaType.PHOTO, items[1].type)
            assertEquals(olderPhoto.name, items[2].file.name)
            assertEquals(FieldMediaType.PHOTO, items[2].type)

            assertTrue(FieldPhotoStorage.deleteMedia(items[0]))
            assertFalse(newerVideo.exists())
            val remaining = FieldPhotoStorage.listMediaInDir(tempDir)
            assertEquals(2, remaining.size)
            assertEquals(midPhoto.name, remaining[0].file.name)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `watermark config hides individual fields and leaves bitmap untouched when all hidden`() {
        val raw = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
        Canvas(raw).drawColor(Color.rgb(90, 130, 160))
        val sample = GeoWatermarkData(
            latitude = 39.2373,
            longitude = -123.1500,
            mgrs = "10S EG 87059 42815",
            placeTitle = "CA 20",
            addressLine = "CA 20, Mendocino County, CA",
            elevationM = 449,
            elevationText = "449 m",
            elevationSource = "DEM",
            headingDeg = 142,
            headingCardinal = "SE",
            accuracyM = 5.0f,
            tempText = "11°C",
            weatherCondition = "Rain",
            aqi = 36,
            aqiLabel = "Good",
            feelsLikeText = "7°C",
            humidityPct = 98,
            windText = "25.0 km/h SW",
            pmText = "2 / 3 µg/m³",
            sunrise = "07:32",
            sunset = "16:56",
            timestampMs = 1735170000000L,
            noteLabel = "Bridge check"
        )

        val allOff = GeoWatermarkConfig(
            showBrandTitle = false, showTimestamp = false, showAccuracy = false,
            showAddress = false, showElevation = false, showWeather = false,
            showAqi = false, showFeelsLike = false, showHumidity = false,
            showWind = false, showPm = false, showSunTimes = false,
            showDecimalCoords = false, showDmsCoords = false, showMgrs = false,
            showBearingSpeed = false, showNote = false
        )
        assertEquals(0, allOff.visibleCount)
        val untouched = GeoWatermarkRenderer.stampBitmap(raw, sample, allOff)
        assertEquals(raw.getPixel(400, 560), untouched.getPixel(400, 560))
        assertEquals(raw.getPixel(400, 480), untouched.getPixel(400, 480))
        untouched.recycle()

        val fullStamped = GeoWatermarkRenderer.stampBitmap(raw, sample, GeoWatermarkConfig.ALL)
        val minStamped = GeoWatermarkRenderer.stampBitmap(raw, sample, GeoWatermarkConfig.MINIMAL)
        // Find the topmost row occupied by the frosted dark card (R < 25 vs background R = 90)
        val fullTopY = (300..595).firstOrNull { Color.red(fullStamped.getPixel(400, it)) < 25 } ?: 600
        val minTopY = (300..595).firstOrNull { Color.red(minStamped.getPixel(400, it)) < 25 } ?: 600
        assertTrue(
            "Full watermark (top=$fullTopY) should be taller than minimal (top=$minTopY)",
            fullTopY < minTopY
        )

        fullStamped.recycle()
        minStamped.recycle()
        raw.recycle()
    }

    @Test
    fun `field camera is placed first in toolkit app list`() {
        assertEquals(FieldToolId.GEO_CAMERA, FieldToolId.entries.first())
    }
}
