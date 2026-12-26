package com.example

import com.example.core.HumiditySubMode
import com.example.core.TempSubMode
import com.example.core.WeatherCachePayload
import com.example.core.WeatherCacheStore
import com.example.core.WeatherGridPoint
import com.example.core.WeatherLayerClient
import com.example.core.WeatherOverlayMode
import com.example.core.WeatherRasterEngine
import com.example.core.WeatherSubModeSelection
import com.example.core.WeatherUnit
import com.example.core.WindSubMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherPrecipitationEngineTest {

    private fun buildUtcTimes(hours: Int = 12): List<String> {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:00", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val base = System.currentTimeMillis()
        return List(hours) { idx -> fmt.format(Date(base + idx * 3_600_000L)) }
    }

    private fun makePoint(
        lat: Double,
        lon: Double,
        times: List<String>,
        rainy: Boolean,
        shiftHour: Int = 0,
        pressureOverride: Double? = null
    ): WeatherGridPoint {
        val precip = List(times.size) { h ->
            if (!rainy) 0.0
            else if (h == shiftHour) 4.5 else 0.8
        }
        val prob = List(times.size) { h ->
            if (!rainy) 10
            else if (h == shiftHour) 85 else 55
        }
        val pVal = pressureOverride ?: 1012.0
        return WeatherGridPoint(
            latitude = lat,
            longitude = lon,
            timesIso = times,
            tempC = List(times.size) { 24.0 },
            precipMm = precip,
            precipProbPct = prob,
            windKmh = List(times.size) { 12.0 },
            windDirDeg = List(times.size) { 180.0 },
            cloudPct = List(times.size) { if (rainy) 80 else 15 },
            humidityPct = List(times.size) { 75 },
            pressureHpa = List(times.size) { pVal },
            uvIndex = List(times.size) { 3.0 },
            weatherCode = List(times.size) { if (rainy) 63 else 1 },
            windGustKmh = List(times.size) { 28.0 },
            apparentTempC = List(times.size) { 29.5 },
            dewPointC = List(times.size) { 19.2 },
            wetBulbC = List(times.size) { 20.8 }
        )
    }

    private fun buildTestPayload(
        nowMs: Long = System.currentTimeMillis(),
        synopticPressureWave: Boolean = false
    ): WeatherCachePayload {
        val times = buildUtcTimes(12)
        val globalPoints = WeatherLayerClient.buildGlobalGridCoords().map { (lat, lon) ->
            // Wet band across Southeast Asia at hour 0, shifting west at hour 4
            val rainyNow = lat in -15.0..15.0 && lon in 95.0..135.0
            val p = if (synopticPressureWave) {
                1012.0 + 22.0 * sin(lon * Math.PI / 60.0) * cos(lat * Math.PI / 90.0)
            } else {
                1012.0
            }
            makePoint(
                lat = lat,
                lon = lon,
                times = times,
                rainy = rainyNow,
                shiftHour = if (lon < 110.0) 4 else 0,
                pressureOverride = p
            )
        }
        val (regCoords, span) = WeatherLayerClient.buildGridCoords(
            centerLat = -7.0,
            centerLon = 110.0,
            zoom = 6.5,
            visibleLatSpan = 8.0,
            visibleLonSpan = 10.0
        )
        val regPoints = regCoords.map { (lat, lon) ->
            val rainy = lat in -10.0..-4.0 && lon in 105.0..115.0
            val p = if (synopticPressureWave) {
                1012.0 + 22.0 * sin(lon * Math.PI / 60.0) * cos(lat * Math.PI / 90.0)
            } else {
                1012.0
            }
            makePoint(
                lat = lat,
                lon = lon,
                times = times,
                rainy = rainy,
                shiftHour = if (lon < 110.0) 4 else 0,
                pressureOverride = p
            )
        }
        return WeatherCachePayload(
            gridPoints = regPoints,
            globalGridPoints = globalPoints,
            centerLat = -7.0,
            centerLon = 110.0,
            gridSpanDeg = span,
            fetchedAtMs = nowMs,
            globalFetchedAtMs = nowMs
        )
    }

    @Test
    fun `grid resolutions match 360 global and 81 regional points`() {
        assertEquals(360, WeatherLayerClient.buildGlobalGridCoords().size)
        val (reg, span) = WeatherLayerClient.buildGridCoords(-7.0, 110.0, 7.0)
        assertEquals(81, reg.size)
        assertTrue(span > 0.0)
    }

    @Test
    fun `stale check rejects sparse global grid and narrow zoom-out`() {
        val payload = buildTestPayload()
        assertFalse(
            WeatherCacheStore.isStale(
                payload = payload,
                centerLat = -7.0,
                centerLon = 110.0,
                desiredZoom = 3.0,
                visibleLatSpan = 80.0,
                visibleLonSpan = 110.0
            )
        )
        val sparsePayload = payload.copy(globalGridPoints = payload.globalGridPoints.take(150))
        assertTrue(
            WeatherCacheStore.isStale(
                payload = sparsePayload,
                centerLat = -7.0,
                centerLon = 110.0,
                desiredZoom = 6.5,
                visibleLatSpan = 8.0,
                visibleLonSpan = 10.0
            )
        )
        val narrowPayload = payload.copy(
            gridPoints = payload.gridPoints.filter { it.latitude in -8.0..-6.0 && it.longitude in 109.0..111.0 },
            gridSpanDeg = 2.0
        )
        assertTrue(
            WeatherCacheStore.isStale(
                payload = narrowPayload,
                centerLat = -7.0,
                centerLon = 110.0,
                desiredZoom = 6.5,
                visibleLatSpan = 8.0,
                visibleLonSpan = 10.0
            )
        )
    }

    @Test
    fun `render window scales to zoomed viewport instead of clamping to regional span`() {
        val payload = buildTestPayload()
        val globalWin = WeatherRasterEngine.computeRenderWindow(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            visibleCenterLat = 0.0,
            visibleCenterLon = 110.0,
            visibleLatSpan = 85.0,
            visibleLonSpan = 110.0,
            cameraZoom = 3.2
        )
        assertNotNull(globalWin)
        assertTrue(globalWin!!.isFullGlobe)

        val closeWin = WeatherRasterEngine.computeRenderWindow(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            visibleCenterLat = -7.0,
            visibleCenterLon = 110.0,
            visibleLatSpan = 2.0,
            visibleLonSpan = 2.0,
            cameraZoom = 9.0
        )
        assertNotNull(closeWin)
        assertFalse(closeWin!!.isFullGlobe)
        assertTrue("Expected tight window <= 8 deg, got ${closeWin.maxLonRel - closeWin.minLonRel}", (closeWin.maxLonRel - closeWin.minLonRel) <= 8.0)
    }

    @Test
    fun `renderOverlay produces smooth precip swaths across time without dark outlines and honors cancellation`() {
        val payload = buildTestPayload()

        val cancelled = WeatherRasterEngine.renderOverlay(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 0,
            visibleCenterLat = -7.0,
            visibleCenterLon = 110.0,
            visibleLatSpan = 85.0,
            visibleLonSpan = 110.0,
            cameraZoom = 3.2,
            isCancelled = { true }
        )
        assertNull(cancelled)

        val h0 = WeatherRasterEngine.renderOverlay(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 0,
            visibleCenterLat = -7.0,
            visibleCenterLon = 110.0,
            visibleLatSpan = 85.0,
            visibleLonSpan = 110.0,
            cameraZoom = 3.2
        )
        val h4 = WeatherRasterEngine.renderOverlay(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 4,
            visibleCenterLat = -7.0,
            visibleCenterLon = 110.0,
            visibleLatSpan = 85.0,
            visibleLonSpan = 110.0,
            cameraZoom = 3.2
        )
        assertNotNull(h0)
        assertNotNull(h4)
        assertTrue("Expected high-res precipitation raster width >= 680", h0!!.bitmap.width >= 680)
        assertEquals("Smooth rain swaths should have zero dark contour borders", 0, h0.contourFeatures.features()?.size ?: 0)
        assertEquals("Smooth rain swaths should have zero dark contour borders", 0, h4!!.contourFeatures.features()?.size ?: 0)

        val px0 = IntArray(h0.bitmap.width * h0.bitmap.height)
        val px4 = IntArray(h4.bitmap.width * h4.bitmap.height)
        h0.bitmap.getPixels(px0, 0, h0.bitmap.width, 0, 0, h0.bitmap.width, h0.bitmap.height)
        h4.bitmap.getPixels(px4, 0, h4.bitmap.width, 0, 0, h4.bitmap.width, h4.bitmap.height)
        assertTrue("Expected vivid convective precipitation pixels at h=0", px0.any { (it ushr 24) > 120 })
        assertTrue("Expected crisp dry openings around precipitation bands at h=0", px0.any { (it ushr 24) == 0 })
        assertFalse("Expected precipitation swath pixels to shift between h=0 and h=4", px0.contentEquals(px4))

        h0.bitmap.recycle()
        h4.bitmap.recycle()
    }

    @Test
    fun `pressure mode generates 4hPa isobars labels and synoptic H L centers`() {
        val payload = buildTestPayload(synopticPressureWave = true)
        val overlay = WeatherRasterEngine.renderOverlay(
            mode = WeatherOverlayMode.PRESSURE,
            payload = payload,
            hourOffset = 0,
            visibleCenterLat = 0.0,
            visibleCenterLon = 90.0,
            visibleLatSpan = 90.0,
            visibleLonSpan = 160.0,
            cameraZoom = 2.6
        )
        assertNotNull(overlay)
        val isobars = overlay!!.isobarFeatures.features().orEmpty()
        val labels = overlay.isobarLabelFeatures.features().orEmpty()
        val centers = overlay.pressureCenterFeatures.features().orEmpty()
        assertTrue("Expected 4-hPa pressure isobar lines", isobars.isNotEmpty())
        assertTrue("Expected numeric isobar labels", labels.isNotEmpty())
        assertTrue("Expected synoptic H/L pressure centers", centers.isNotEmpty())
        val kinds = centers.mapNotNull { it.getStringProperty("symbol") }.toSet()
        assertTrue("Expected at least H or L marker", kinds.contains("H") || kinds.contains("L"))
        overlay.bitmap.recycle()
    }

    @Test
    fun `weather submodes produce distinct legends and spot readouts`() {
        val payload = buildTestPayload()
        val baseSub = WeatherSubModeSelection()
        val altSub = WeatherSubModeSelection(
            wind = WindSubMode.GUSTS,
            temp = TempSubMode.FEELS_LIKE,
            humidity = HumiditySubMode.DEW_POINT
        )
        val wetBulbSub = WeatherSubModeSelection(humidity = HumiditySubMode.WET_BULB)

        val windBase = WeatherRasterEngine.sampleSpot(WeatherOverlayMode.WIND, payload, 0, -7.0, 110.0, WeatherUnit.CELSIUS, baseSub)
        val windGust = WeatherRasterEngine.sampleSpot(WeatherOverlayMode.WIND, payload, 0, -7.0, 110.0, WeatherUnit.CELSIUS, altSub)
        assertNotNull(windBase)
        assertNotNull(windGust)
        assertTrue(windGust!!.windSpeedText!!.contains("Gusts", ignoreCase = true) || windGust.detail.contains("Gusts", ignoreCase = true))
        assertNotEquals(windBase!!.windSpeedText, windGust.windSpeedText)

        val tempActual = WeatherRasterEngine.sampleSpot(WeatherOverlayMode.TEMP, payload, 0, -7.0, 110.0, WeatherUnit.CELSIUS, baseSub)
        val tempFeels = WeatherRasterEngine.sampleSpot(WeatherOverlayMode.TEMP, payload, 0, -7.0, 110.0, WeatherUnit.CELSIUS, altSub)
        assertTrue(tempFeels!!.detail.contains("Feels like", ignoreCase = true))
        assertNotEquals(tempActual!!.headline, tempFeels.headline)

        val humRh = WeatherRasterEngine.sampleSpot(WeatherOverlayMode.HUMIDITY, payload, 0, -7.0, 110.0, WeatherUnit.CELSIUS, baseSub)
        val humDew = WeatherRasterEngine.sampleSpot(WeatherOverlayMode.HUMIDITY, payload, 0, -7.0, 110.0, WeatherUnit.CELSIUS, altSub)
        val humWb = WeatherRasterEngine.sampleSpot(WeatherOverlayMode.HUMIDITY, payload, 0, -7.0, 110.0, WeatherUnit.CELSIUS, wetBulbSub)
        assertTrue(humDew!!.detail.contains("Dew Point", ignoreCase = true))
        assertTrue(humWb!!.detail.contains("Wet Bulb", ignoreCase = true))
        assertNotEquals(humRh!!.headline, humDew.headline)
        assertNotEquals(humDew.headline, humWb.headline)

        val dewLegend = WeatherRasterEngine.legendFor(WeatherOverlayMode.HUMIDITY, WeatherUnit.CELSIUS, altSub)
        assertEquals("°C", dewLegend?.unitLabel)
    }

    @Test
    fun `radar spot readout shows No Radar Data in uncovered dry zones`() {
        val payload = buildTestPayload()
        val drySpot = WeatherRasterEngine.sampleSpot(
            mode = WeatherOverlayMode.RADAR,
            payload = payload,
            hourOffset = 0,
            lat = -35.0,
            lon = -60.0,
            weatherUnit = WeatherUnit.CELSIUS
        )
        assertNotNull(drySpot)
        assertEquals("No Radar Data", drySpot!!.headline)
    }

    @Test
    fun `dry spot callout matches transparent pixel in precip raster`() {
        val payload = buildTestPayload()
        val dryLat = -35.0
        val dryLon = -60.0
        val spot = WeatherRasterEngine.sampleSpot(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 0,
            lat = dryLat,
            lon = dryLon,
            weatherUnit = WeatherUnit.CELSIUS
        )
        assertNotNull(spot)
        assertEquals("Dry", spot!!.headline)

        val overlay = WeatherRasterEngine.renderOverlay(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 0,
            visibleCenterLat = dryLat,
            visibleCenterLon = dryLon,
            visibleLatSpan = 6.0,
            visibleLonSpan = 6.0,
            cameraZoom = 6.5
        )
        assertNotNull(overlay)
        val alpha = sampleOverlayAlpha(overlay!!, dryLat, dryLon)
        assertEquals("Dry spot must render transparent in PRECIP raster", 0, alpha)
        overlay.bitmap.recycle()
    }

    private fun sampleOverlayAlpha(
        overlay: com.example.core.WeatherRasterOverlay,
        lat: Double,
        lon: Double
    ): Int {
        val bmp = overlay.bitmap
        val west = overlay.quad.topLeft.longitude
        val east = overlay.quad.topRight.longitude
        val north = overlay.quad.topLeft.latitude
        val south = overlay.quad.bottomLeft.latitude
        fun mercY(d: Double): Double {
            val r = Math.toRadians(d.coerceIn(-85.05112878, 85.05112878))
            return kotlin.math.ln(kotlin.math.tan(Math.PI / 4.0 + r / 2.0))
        }
        val xFrac = ((lon - west) / (east - west)).coerceIn(0.0, 1.0)
        val yNorth = mercY(north)
        val ySouth = mercY(south)
        val yFrac = ((yNorth - mercY(lat)) / (yNorth - ySouth)).coerceIn(0.0, 1.0)
        val pxX = (xFrac * (bmp.width - 1)).toInt().coerceIn(0, bmp.width - 1)
        val pxY = (yFrac * (bmp.height - 1)).toInt().coerceIn(0, bmp.height - 1)
        return bmp.getPixel(pxX, pxY) ushr 24
    }

    @Test
    fun `precip raster stays consistent across zoom window sizes`() {
        val payload = buildTestPayload()
        val sampleLat = -7.0
        val sampleLon = 110.5

        val wideOverlay = WeatherRasterEngine.renderOverlay(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 0,
            visibleCenterLat = -7.0,
            visibleCenterLon = 110.0,
            visibleLatSpan = 10.0,
            visibleLonSpan = 12.0,
            cameraZoom = 6.0
        )
        val closeOverlay = WeatherRasterEngine.renderOverlay(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 0,
            visibleCenterLat = -7.0,
            visibleCenterLon = 110.0,
            visibleLatSpan = 4.0,
            visibleLonSpan = 4.0,
            cameraZoom = 8.0
        )
        assertNotNull(wideOverlay)
        assertNotNull(closeOverlay)

        val wideAlpha = sampleOverlayAlpha(wideOverlay!!, sampleLat, sampleLon)
        val closeAlpha = sampleOverlayAlpha(closeOverlay!!, sampleLat, sampleLon)
        val diff = kotlin.math.abs(wideAlpha - closeAlpha)
        assertTrue("Expected consistent precipitation alpha across zoom levels (wide=$wideAlpha, close=$closeAlpha)", diff <= 25)

        val edgeLat = -9.5
        val edgeWideAlpha = sampleOverlayAlpha(wideOverlay, edgeLat, 110.0)
        val edgeCloseAlpha = sampleOverlayAlpha(closeOverlay, edgeLat, 110.0)
        assertTrue("Expected consistent precipitation alpha near rain-band edge (wide=$edgeWideAlpha, close=$edgeCloseAlpha)", kotlin.math.abs(edgeWideAlpha - edgeCloseAlpha) <= 25)

        wideOverlay.bitmap.recycle()
        closeOverlay.bitmap.recycle()

        // Transition zone (-22.0 is between global wet row -15 and dry row -30): wide and close must agree,
        // and the spot callout must agree with whether precipitation is visibly drawn.
        val transLat = -22.0
        val transLon = 110.0
        val transWide = WeatherRasterEngine.renderOverlay(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 0,
            visibleCenterLat = transLat,
            visibleCenterLon = transLon,
            visibleLatSpan = 10.0,
            visibleLonSpan = 12.0,
            cameraZoom = 6.0
        )!!
        val transClose = WeatherRasterEngine.renderOverlay(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 0,
            visibleCenterLat = transLat,
            visibleCenterLon = transLon,
            visibleLatSpan = 4.0,
            visibleLonSpan = 4.0,
            cameraZoom = 8.0
        )!!
        val wideTransAlpha = sampleOverlayAlpha(transWide, transLat, transLon)
        val closeTransAlpha = sampleOverlayAlpha(transClose, transLat, transLon)
        assertTrue(
            "Expected consistent precipitation alpha across zoom levels in transition zone (wide=$wideTransAlpha, close=$closeTransAlpha)",
            kotlin.math.abs(wideTransAlpha - closeTransAlpha) <= 25
        )
        val transSpot = WeatherRasterEngine.sampleSpot(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 0,
            lat = transLat,
            lon = transLon,
            weatherUnit = WeatherUnit.CELSIUS
        )!!
        if (wideTransAlpha > 60) {
            assertNotEquals("Visible rain must not read Dry in spot callout", "Dry", transSpot.headline)
        }
        transWide.bitmap.recycle()
        transClose.bitmap.recycle()

        // Truly dry zone (-35.0, 110.0): transparent in both wide and close zooms
        val dryLat = -35.0
        val dryLon = 110.0
        val dryWide = WeatherRasterEngine.renderOverlay(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 0,
            visibleCenterLat = dryLat,
            visibleCenterLon = dryLon,
            visibleLatSpan = 10.0,
            visibleLonSpan = 12.0,
            cameraZoom = 6.0
        )!!
        val dryClose = WeatherRasterEngine.renderOverlay(
            mode = WeatherOverlayMode.PRECIP,
            payload = payload,
            hourOffset = 0,
            visibleCenterLat = dryLat,
            visibleCenterLon = dryLon,
            visibleLatSpan = 4.0,
            visibleLonSpan = 4.0,
            cameraZoom = 8.0
        )!!
        assertEquals("Expected transparent dry spot in wide zoom", 0, sampleOverlayAlpha(dryWide, dryLat, dryLon))
        assertEquals("Expected transparent dry spot in close zoom", 0, sampleOverlayAlpha(dryClose, dryLat, dryLon))
        dryWide.bitmap.recycle()
        dryClose.bitmap.recycle()
    }
}
