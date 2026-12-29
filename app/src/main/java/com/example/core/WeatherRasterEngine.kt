package com.example.core

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngQuad
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class WeatherLegendSpec(
    val mode: WeatherOverlayMode,
    val unitLabel: String,
    val colors: List<Color>,
    val tickLabels: List<String>
)

data class WeatherSpotReadout(
    val mode: WeatherOverlayMode,
    val latitude: Double,
    val longitude: Double,
    val headline: String,
    val detail: String,
    val windSpeedText: String? = null,
    val windDirDeg: Double? = null,
    val windCardinal: String? = null,
    val weatherCode: Int? = null,
    val accentColor: Color
)

data class WeatherRasterOverlay(
    val bitmap: Bitmap,
    val quad: LatLngQuad,
    val mode: WeatherOverlayMode,
    val hourOffset: Int,
    val contourFeatures: FeatureCollection = FeatureCollection.fromFeatures(emptyList()),
    val payloadKey: String = "",
    val isobarFeatures: FeatureCollection = FeatureCollection.fromFeatures(emptyList()),
    val isobarLabelFeatures: FeatureCollection = FeatureCollection.fromFeatures(emptyList()),
    val pressureCenterFeatures: FeatureCollection = FeatureCollection.fromFeatures(emptyList()),
    val subModeTag: String = "DEFAULT"
)

/**
 * Generates smooth Web Mercator-aligned continuous color-field rasters,
 * matching legend specs, wind vector samples, and instant spot readouts
 * from the cached regional Open-Meteo 5x5 grid (free, no API key required).
 */
object WeatherRasterEngine {

    private data class ColorStop(val value: Double, val a: Int, val r: Int, val g: Int, val b: Int)

    private data class SamplePoint(val lat: Double, val lon: Double, val v: Double)

    private class SphereSample(val sx: Double, val sy: Double, val sz: Double, val v: Double)

    data class RenderWindow(
        val isFullGlobe: Boolean,
        val safeMinLat: Double,
        val safeMaxLat: Double,
        val westLon: Double,
        val eastLon: Double,
        val refLon: Double,
        val minLonRel: Double,
        val maxLonRel: Double,
        val tag: String
    ) {
        fun coversViewport(
            centerLat: Double,
            centerLon: Double,
            visLatSpan: Double?,
            visLonSpan: Double?
        ): Boolean {
            if (isFullGlobe) return true
            if (visLatSpan == null || visLonSpan == null || !visLatSpan.isFinite() || !visLonSpan.isFinite()) return true
            val curLonSpan = eastLon - westLon
            if (visLonSpan > curLonSpan * 0.88) return false
            if (curLonSpan > visLonSpan * 4.8 && curLonSpan > 12.0) return false
            val padLat = (visLatSpan * 0.08).coerceAtLeast(0.05)
            val padLon = (visLonSpan * 0.08).coerceAtLeast(0.05)
            val vSouth = (centerLat - visLatSpan * 0.5 - padLat).coerceAtLeast(-82.0)
            val vNorth = (centerLat + visLatSpan * 0.5 + padLat).coerceAtMost(82.0)
            if (vSouth < safeMinLat || vNorth > safeMaxLat) return false
            val relCenter = wrapDeltaLon(centerLon, refLon)
            val vWestRel = relCenter - visLonSpan * 0.5 - padLon
            val vEastRel = relCenter + visLonSpan * 0.5 + padLon
            return vWestRel >= minLonRel && vEastRel <= maxLonRel
        }
    }

    private val TEMP_STOPS = listOf(
        ColorStop(-30.0, 212, 46, 20, 108),
        ColorStop(-16.0, 210, 56, 66, 188),
        ColorStop(-5.0, 206, 44, 134, 238),
        ColorStop(3.0, 202, 54, 198, 224),
        ColorStop(11.0, 200, 74, 218, 154),
        ColorStop(18.0, 202, 194, 232, 92),
        ColorStop(24.0, 206, 248, 206, 68),
        ColorStop(30.0, 212, 244, 136, 46),
        ColorStop(37.0, 220, 216, 56, 44),
        ColorStop(45.0, 226, 154, 22, 82)
    )

    private val WIND_STOPS = listOf(
        ColorStop(0.0, 194, 58, 56, 148),
        ColorStop(10.0, 198, 66, 98, 184),
        ColorStop(20.0, 200, 56, 174, 208),
        ColorStop(32.0, 205, 86, 214, 174),
        ColorStop(46.0, 210, 174, 228, 92),
        ColorStop(62.0, 216, 245, 172, 62),
        ColorStop(80.0, 222, 234, 86, 78),
        ColorStop(105.0, 230, 198, 46, 168)
    )

    // Zoom Earth-style precipitation ramp: crisp icy sky-blue -> periwinkle -> indigo-violet -> magenta -> crimson
    private val PRECIP_STOPS = listOf(
        ColorStop(0.0, 0, 168, 218, 255),
        ColorStop(0.03, 0, 164, 216, 255),
        ColorStop(0.10, 188, 152, 208, 255),
        ColorStop(0.38, 212, 108, 164, 255),
        ColorStop(1.15, 226, 88, 114, 246),
        ColorStop(2.8, 236, 126, 68, 232),
        ColorStop(5.8, 244, 186, 52, 186),
        ColorStop(10.5, 248, 230, 56, 114),
        ColorStop(18.0, 252, 240, 68, 56)
    )

    private val HUMIDITY_STOPS = listOf(
        ColorStop(10.0, 196, 168, 102, 58),
        ColorStop(28.0, 192, 218, 172, 102),
        ColorStop(48.0, 188, 168, 214, 166),
        ColorStop(66.0, 196, 86, 192, 216),
        ColorStop(82.0, 210, 48, 126, 224),
        ColorStop(100.0, 222, 46, 56, 176)
    )

    private val DEW_POINT_STOPS = listOf(
        ColorStop(-12.0, 198, 128, 104, 96),
        ColorStop(0.0, 196, 186, 170, 132),
        ColorStop(8.0, 198, 106, 198, 210),
        ColorStop(15.0, 204, 62, 206, 164),
        ColorStop(20.0, 212, 186, 224, 72),
        ColorStop(25.0, 220, 238, 136, 52),
        ColorStop(30.0, 228, 196, 48, 118)
    )

    private val WET_BULB_STOPS = listOf(
        ColorStop(-10.0, 200, 66, 94, 196),
        ColorStop(2.0, 198, 56, 180, 224),
        ColorStop(12.0, 200, 72, 208, 152),
        ColorStop(20.0, 206, 228, 214, 76),
        ColorStop(26.0, 216, 242, 132, 48),
        ColorStop(31.0, 224, 216, 48, 48),
        ColorStop(36.0, 232, 158, 24, 104)
    )

    // Zoom Earth diverging Pressure field: deep sapphire blue (Low) <-> pale cream (~1013 hPa) <-> terracotta red (High)
    private val PRESSURE_STOPS = listOf(
        ColorStop(972.0, 224, 24, 62, 138),
        ColorStop(988.0, 216, 46, 102, 188),
        ColorStop(1000.0, 208, 122, 166, 224),
        ColorStop(1008.0, 200, 198, 218, 236),
        ColorStop(1013.0, 196, 242, 240, 234),
        ColorStop(1019.0, 204, 242, 192, 168),
        ColorStop(1027.0, 214, 222, 110, 92),
        ColorStop(1038.0, 224, 168, 42, 46)
    )

    private val CLOUD_STOPS = listOf(
        ColorStop(0.0, 0, 220, 230, 242),
        ColorStop(12.0, 0, 220, 230, 242),
        ColorStop(30.0, 88, 212, 224, 240),
        ColorStop(58.0, 152, 224, 232, 244),
        ColorStop(85.0, 206, 240, 245, 250),
        ColorStop(100.0, 228, 252, 253, 255)
    )

    private val UV_STOPS = listOf(
        ColorStop(0.0, 96, 48, 56, 130),
        ColorStop(1.0, 122, 52, 211, 153),
        ColorStop(3.0, 172, 163, 230, 53),
        ColorStop(5.5, 200, 250, 204, 21),
        ColorStop(7.5, 214, 249, 115, 22),
        ColorStop(10.0, 224, 239, 68, 68),
        ColorStop(12.5, 234, 168, 85, 247)
    )

    private val AQI_STOPS = listOf(
        ColorStop(0.0, 140, 34, 197, 94),
        ColorStop(40.0, 175, 110, 216, 76),
        ColorStop(75.0, 192, 234, 198, 36),
        ColorStop(115.0, 208, 245, 146, 28),
        ColorStop(160.0, 218, 239, 68, 68),
        ColorStop(220.0, 228, 168, 52, 164),
        ColorStop(320.0, 236, 126, 24, 72)
    )

    private fun stopsFor(
        mode: WeatherOverlayMode,
        subModes: WeatherSubModeSelection = WeatherSubModeSelection()
    ): List<ColorStop>? = when (mode) {
        WeatherOverlayMode.TEMP -> TEMP_STOPS
        WeatherOverlayMode.WIND -> WIND_STOPS
        WeatherOverlayMode.PRECIP, WeatherOverlayMode.RADAR -> PRECIP_STOPS
        WeatherOverlayMode.HUMIDITY -> when (subModes.humidity) {
            HumiditySubMode.RELATIVE -> HUMIDITY_STOPS
            HumiditySubMode.DEW_POINT -> DEW_POINT_STOPS
            HumiditySubMode.WET_BULB -> WET_BULB_STOPS
        }
        WeatherOverlayMode.PRESSURE -> PRESSURE_STOPS
        WeatherOverlayMode.CLOUDS -> CLOUD_STOPS
        WeatherOverlayMode.UV -> UV_STOPS
        WeatherOverlayMode.AQI -> AQI_STOPS
        WeatherOverlayMode.NONE -> null
    }

    fun badgeHexFor(
        mode: WeatherOverlayMode,
        value: Double,
        subModes: WeatherSubModeSelection = WeatherSubModeSelection()
    ): String {
        val argb = sampleColorArgb(stopsFor(mode, subModes) ?: return "#38BDF8", value)
        return String.format(Locale.US, "#%06X", argb and 0xFFFFFF)
    }

    /** Returns (textColorHex, haloColorHex) with strong contrast against the badge background. */
    fun badgeTextColorsFor(bgHex: String): Pair<String, String> {
        val rgb = runCatching { AndroidColor.parseColor(bgHex) }.getOrNull() ?: return "#0F172A" to "#FFFFFF"
        val r = AndroidColor.red(rgb) / 255.0
        val g = AndroidColor.green(rgb) / 255.0
        val b = AndroidColor.blue(rgb) / 255.0
        val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
        return if (lum < 0.46) "#FFFFFF" to "#0F172A" else "#0F172A" to "#FFFFFF"
    }

    fun legendFor(
        mode: WeatherOverlayMode,
        weatherUnit: WeatherUnit,
        subModes: WeatherSubModeSelection = WeatherSubModeSelection()
    ): WeatherLegendSpec? {
        val stops = stopsFor(mode, subModes) ?: return null
        val colors = stops.map {
            // Keep legend bar opaque enough to read clearly even if low end is transparent on map
            val a = if (mode == WeatherOverlayMode.PRECIP || mode == WeatherOverlayMode.RADAR ||
                mode == WeatherOverlayMode.CLOUDS || mode == WeatherOverlayMode.UV
            ) {
                (it.a.coerceAtLeast(110)).coerceAtMost(255)
            } else {
                255
            }
            Color(it.r / 255f, it.g / 255f, it.b / 255f, a / 255f)
        }
        val (unitLabel, ticks) = when (mode) {
            WeatherOverlayMode.TEMP -> weatherUnit.tempSymbol to listOf(
                weatherUnit.formatTempShort(-20.0),
                weatherUnit.formatTempShort(0.0),
                weatherUnit.formatTempShort(20.0),
                weatherUnit.formatTempShort(40.0)
            )
            WeatherOverlayMode.WIND -> (if (weatherUnit == WeatherUnit.FAHRENHEIT) "mph" else "km/h") to if (weatherUnit == WeatherUnit.FAHRENHEIT) {
                listOf("0", "15", "35", "65+")
            } else {
                listOf("0", "25", "60", "105+")
            }
            WeatherOverlayMode.PRECIP, WeatherOverlayMode.RADAR -> (if (weatherUnit == WeatherUnit.FAHRENHEIT) "in/h" else "mm/h") to if (weatherUnit == WeatherUnit.FAHRENHEIT) {
                listOf("0", "0.05", "0.25", "0.8+")
            } else {
                listOf("0", "1", "6", "20+")
            }
            WeatherOverlayMode.HUMIDITY -> when (subModes.humidity) {
                HumiditySubMode.RELATIVE -> "%" to listOf("10", "40", "70", "100")
                HumiditySubMode.DEW_POINT -> weatherUnit.tempSymbol to listOf(
                    weatherUnit.formatTempShort(-10.0),
                    weatherUnit.formatTempShort(5.0),
                    weatherUnit.formatTempShort(18.0),
                    weatherUnit.formatTempShort(28.0)
                )
                HumiditySubMode.WET_BULB -> weatherUnit.tempSymbol to listOf(
                    weatherUnit.formatTempShort(-5.0),
                    weatherUnit.formatTempShort(10.0),
                    weatherUnit.formatTempShort(22.0),
                    weatherUnit.formatTempShort(34.0)
                )
            }
            WeatherOverlayMode.PRESSURE -> "hPa" to listOf("976", "1000", "1013", "1036")
            WeatherOverlayMode.CLOUDS -> "%" to listOf("0", "35", "70", "100")
            WeatherOverlayMode.UV -> "UV" to listOf("0", "3", "7", "11+")
            WeatherOverlayMode.AQI -> "AQI" to listOf("0", "50", "150", "300+")
            WeatherOverlayMode.NONE -> return null
        }
        return WeatherLegendSpec(mode, unitLabel, colors, ticks)
    }

    /**
     * Renders a Web Mercator-aligned continuous weather raster bitmap anchored to the
     * actual bounds of the cached regional grid points.
     * - PRECIP / RADAR render smooth glowing rain swaths without dark outlines.
     * - PRESSURE renders a diverging blue-cream-red field with 4-hPa white isobars & H/L centers.
     * - CLOUDS render realistic 3D multi-octave fBm cloud decks with self-shadowing.
     */
    fun payloadIdentityKey(payload: WeatherCachePayload, mode: WeatherOverlayMode? = null): String {
        val aqiTs = if (mode == null || mode == WeatherOverlayMode.AQI) payload.aqiFetchedAtMs else 0L
        return "${payload.fetchedAtMs}:${payload.globalFetchedAtMs}:${payload.globalGridPoints.size}:$aqiTs:${"%.3f".format(Locale.US, payload.centerLat)}:${"%.3f".format(Locale.US, payload.centerLon)}:${"%.2f".format(Locale.US, payload.gridSpanDeg)}"
    }

    fun shouldUseGlobalCanvas(
        mode: WeatherOverlayMode,
        payload: WeatherCachePayload,
        visibleCenterLat: Double? = null,
        visibleCenterLon: Double? = null,
        visibleLatSpan: Double? = null,
        visibleLonSpan: Double? = null,
        cameraZoom: Double? = null
    ): Boolean {
        if (mode == WeatherOverlayMode.AQI || mode == WeatherOverlayMode.NONE) return false
        if (payload.globalGridPoints.size < 4) return false
        if (payload.gridPoints.size < 4) return true
        if (cameraZoom != null && cameraZoom <= 4.6) return true
        if (visibleLonSpan != null && visibleLonSpan >= 55.0) return true

        val regPts = payload.gridPoints
        val refLon = payload.centerLon
        var minLat = Double.POSITIVE_INFINITY
        var maxLat = Double.NEGATIVE_INFINITY
        var minLonRel = Double.POSITIVE_INFINITY
        var maxLonRel = Double.NEGATIVE_INFINITY
        for (p in regPts) {
            val rel = wrapDeltaLon(p.longitude, refLon)
            if (p.latitude < minLat) minLat = p.latitude
            if (p.latitude > maxLat) maxLat = p.latitude
            if (rel < minLonRel) minLonRel = rel
            if (rel > maxLonRel) maxLonRel = rel
        }
        val regLonSpan = maxLonRel - minLonRel
        val regWest = normalizeLon(refLon + minLonRel)
        val regEast = normalizeLon(refLon + maxLonRel)
        if (regLonSpan >= 170.0 || regWest >= regEast) return true

        if (
            visibleCenterLat != null && visibleCenterLon != null &&
            visibleLatSpan != null && visibleLatSpan.isFinite() && visibleLatSpan > 0.01 &&
            visibleLonSpan != null && visibleLonSpan.isFinite() && visibleLonSpan > 0.01
        ) {
            val visSouth = (visibleCenterLat - visibleLatSpan * 0.5).coerceAtLeast(-82.0)
            val visNorth = (visibleCenterLat + visibleLatSpan * 0.5).coerceAtMost(82.0)
            val relCenter = wrapDeltaLon(visibleCenterLon, refLon)
            val visWestRel = relCenter - visibleLonSpan * 0.5
            val visEastRel = relCenter + visibleLonSpan * 0.5
            val fitsRegional = visSouth >= minLat && visNorth <= maxLat &&
                visWestRel >= minLonRel && visEastRel <= maxLonRel
            if (!fitsRegional) return true
            return false
        }
        return payload.gridSpanDeg >= 50.0
    }

    /**
     * Computes a stable, viewport-covering geographic window so zooming out scales
     * smoothly into the full-globe canvas with no sudden regional-vs-global snap.
     */
    fun computeRenderWindow(
        mode: WeatherOverlayMode,
        payload: WeatherCachePayload,
        visibleCenterLat: Double? = null,
        visibleCenterLon: Double? = null,
        visibleLatSpan: Double? = null,
        visibleLonSpan: Double? = null,
        cameraZoom: Double? = null
    ): RenderWindow? {
        val regPts = if (mode == WeatherOverlayMode.AQI) emptyList() else payload.gridPoints
        val hasReg = mode == WeatherOverlayMode.AQI && payload.aqiPoints.size >= 4 || regPts.size >= 4
        val hasGlobal = mode != WeatherOverlayMode.AQI && payload.globalGridPoints.size >= 4

        var regMinLat = Double.POSITIVE_INFINITY
        var regMaxLat = Double.NEGATIVE_INFINITY
        var regMinLonRel = Double.POSITIVE_INFINITY
        var regMaxLonRel = Double.NEGATIVE_INFINITY
        val regRefLon = payload.centerLon

        if (mode == WeatherOverlayMode.AQI) {
            for (p in payload.aqiPoints) {
                if (!p.latitude.isFinite() || !p.longitude.isFinite()) continue
                val rel = wrapDeltaLon(p.longitude, regRefLon)
                if (p.latitude < regMinLat) regMinLat = p.latitude
                if (p.latitude > regMaxLat) regMaxLat = p.latitude
                if (rel < regMinLonRel) regMinLonRel = rel
                if (rel > regMaxLonRel) regMaxLonRel = rel
            }
        } else {
            for (p in regPts) {
                if (!p.latitude.isFinite() || !p.longitude.isFinite()) continue
                val rel = wrapDeltaLon(p.longitude, regRefLon)
                if (p.latitude < regMinLat) regMinLat = p.latitude
                if (p.latitude > regMaxLat) regMaxLat = p.latitude
                if (rel < regMinLonRel) regMinLonRel = rel
                if (rel > regMaxLonRel) regMaxLonRel = rel
            }
        }

        val validReg = regMinLat.isFinite() && regMaxLat > regMinLat + 0.01 && regMaxLonRel > regMinLonRel + 0.01
        if (!hasGlobal && !validReg) return null

        val wantFullGlobe = hasGlobal && (
            !validReg ||
                (cameraZoom != null && cameraZoom <= 3.8) ||
                (visibleLonSpan != null && visibleLonSpan >= 72.0) ||
                (visibleLatSpan != null && visibleLatSpan >= 65.0)
            )
        if (wantFullGlobe) {
            return RenderWindow(
                isFullGlobe = true,
                safeMinLat = -82.0,
                safeMaxLat = 82.0,
                westLon = -179.999,
                eastLon = 179.999,
                refLon = 0.0,
                minLonRel = -179.999,
                maxLonRel = 179.999,
                tag = "GLB"
            )
        }

        if (!hasGlobal) {
            val sMinLat = regMinLat.coerceIn(-82.0, 82.0)
            val sMaxLat = regMaxLat.coerceIn(-82.0, 82.0)
            if (sMaxLat <= sMinLat + 0.01) return null
            val regLonSpan = (regMaxLonRel - regMinLonRel).coerceAtLeast(0.05)
            val unclampedW = regRefLon + regMinLonRel
            val unclampedE = regRefLon + regMaxLonRel
            val (wLon, eLon, minRel, maxRel) = if (regLonSpan >= 175.0 || unclampedW < -179.999 || unclampedE > 179.999) {
                val cw = unclampedW.coerceIn(-179.999, 179.0)
                val ce = unclampedE.coerceIn(cw + 0.05, 179.999)
                listOf(cw, ce, cw - regRefLon, ce - regRefLon)
            } else {
                listOf(unclampedW, unclampedE, regMinLonRel, regMaxLonRel)
            }
            return RenderWindow(
                isFullGlobe = false,
                safeMinLat = sMinLat,
                safeMaxLat = sMaxLat,
                westLon = wLon,
                eastLon = eLon,
                refLon = regRefLon,
                minLonRel = minRel,
                maxLonRel = maxRel,
                tag = "REG"
            )
        }

        // We have global coverage AND we're zoomed closer than full-globe threshold:
        // Build a generous quantized viewport window (~2.6x visible span) so panning/zooming never hits a tile edge.
        val cLat = (visibleCenterLat ?: payload.centerLat).coerceIn(-80.0, 80.0)
        val cLon = normalizeLon(visibleCenterLon ?: payload.centerLon)
        val vLatS = visibleLatSpan?.takeIf { it.isFinite() && it > 0.01 } ?: (regMaxLat - regMinLat)
        val vLonS = visibleLonSpan?.takeIf { it.isFinite() && it > 0.01 } ?: (regMaxLonRel - regMinLonRel)

        val targetLatSpan = (vLatS * 2.6).coerceIn(1.0, 120.0)
        val targetLonSpan = (vLonS * 2.6).coerceIn(1.0, 155.0)

        // Snap center & span to coarse buckets so minor camera movements hit cache smoothly
        val stepDeg = when {
            targetLonSpan >= 60.0 -> 8.0
            targetLonSpan >= 24.0 -> 4.0
            targetLonSpan >= 8.0 -> 1.5
            else -> 0.5
        }
        val qCenterLat = (kotlin.math.round(cLat / stepDeg) * stepDeg).coerceIn(-78.0, 78.0)
        val qCenterLon = normalizeLon(kotlin.math.round(cLon / stepDeg) * stepDeg)
        val qLatSpan = kotlin.math.ceil(targetLatSpan / stepDeg) * stepDeg
        val qLonSpan = kotlin.math.ceil(targetLonSpan / stepDeg) * stepDeg

        val sMinLat = (qCenterLat - qLatSpan * 0.5).coerceAtLeast(-82.0)
        val sMaxLat = (qCenterLat + qLatSpan * 0.5).coerceAtMost(82.0)
        val unclampedW = qCenterLon - qLonSpan * 0.5
        val unclampedE = qCenterLon + qLonSpan * 0.5

        // If the generous window crosses the antimeridian or spans nearly half the globe, seamlessly use full globe
        if (qLonSpan >= 145.0 || unclampedW < -179.9 || unclampedE > 179.9) {
            return RenderWindow(
                isFullGlobe = true,
                safeMinLat = -82.0,
                safeMaxLat = 82.0,
                westLon = -179.999,
                eastLon = 179.999,
                refLon = 0.0,
                minLonRel = -179.999,
                maxLonRel = 179.999,
                tag = "GLB"
            )
        }

        val tag = "WIN:${"%.1f".format(Locale.US, qCenterLat)},${"%.1f".format(Locale.US, qCenterLon)}:${"%.1f".format(Locale.US, qLatSpan)}x${"%.1f".format(Locale.US, qLonSpan)}"
        return RenderWindow(
            isFullGlobe = false,
            safeMinLat = sMinLat,
            safeMaxLat = sMaxLat,
            westLon = unclampedW,
            eastLon = unclampedE,
            refLon = qCenterLon,
            minLonRel = -qLonSpan * 0.5,
            maxLonRel = qLonSpan * 0.5,
            tag = tag
        )
    }

    fun renderOverlay(
        mode: WeatherOverlayMode,
        payload: WeatherCachePayload,
        hourOffset: Int,
        width: Int = 208,
        height: Int = 208,
        visibleCenterLat: Double? = null,
        visibleCenterLon: Double? = null,
        visibleLatSpan: Double? = null,
        visibleLonSpan: Double? = null,
        cameraZoom: Double? = null,
        subModes: WeatherSubModeSelection = WeatherSubModeSelection(),
        isCancelled: () -> Boolean = { false }
    ): WeatherRasterOverlay? {
        if (isCancelled()) return null
        val stops = stopsFor(mode, subModes) ?: return null
        val window = computeRenderWindow(
            mode = mode,
            payload = payload,
            visibleCenterLat = visibleCenterLat,
            visibleCenterLon = visibleCenterLon,
            visibleLatSpan = visibleLatSpan,
            visibleLonSpan = visibleLonSpan,
            cameraZoom = cameraZoom
        ) ?: return null

        val regionalSamples = extractScalarSamples(mode, payload, hourOffset, subModes)
        val globalSamples = if (mode == WeatherOverlayMode.AQI) emptyList()
        else extractScalarSamplesFromPoints(mode, payload.globalGridPoints, hourOffset, subModes)

        val hasGlobal = globalSamples.size >= 4
        if (!hasGlobal && regionalSamples.size < 4) return null

        val regionalProbs = if (mode == WeatherOverlayMode.PRECIP || mode == WeatherOverlayMode.RADAR) {
            extractPrecipProbSamples(payload, hourOffset)
        } else emptyList()
        val globalProbs = if (mode == WeatherOverlayMode.PRECIP || mode == WeatherOverlayMode.RADAR) {
            extractPrecipProbSamplesFromPoints(payload.globalGridPoints, hourOffset)
        } else emptyList()

        val isPrecipMode = mode == WeatherOverlayMode.PRECIP || mode == WeatherOverlayMode.RADAR
        val isCloudMode = mode == WeatherOverlayMode.CLOUDS

        // Unwrap regional samples around payload.centerLon once for seamless blending
        var regMinLat = Double.POSITIVE_INFINITY
        var regMaxLat = Double.NEGATIVE_INFINITY
        var regMinLonRel = Double.POSITIVE_INFINITY
        var regMaxLonRel = Double.NEGATIVE_INFINITY
        val regUnwrapped = ArrayList<SamplePoint>(regionalSamples.size)
        val regUnwrappedProbs = ArrayList<SamplePoint>(regionalProbs.size)
        if (regionalSamples.size >= 4) {
            val rLon = payload.centerLon
            for (s in regionalSamples) {
                val rel = wrapDeltaLon(s.lon, rLon)
                if (s.lat < regMinLat) regMinLat = s.lat
                if (s.lat > regMaxLat) regMaxLat = s.lat
                if (rel < regMinLonRel) regMinLonRel = rel
                if (rel > regMaxLonRel) regMaxLonRel = rel
                regUnwrapped.add(SamplePoint(s.lat, rel, s.v))
            }
            for (p in regionalProbs) {
                regUnwrappedProbs.add(SamplePoint(p.lat, wrapDeltaLon(p.lon, rLon), p.v))
            }
        }
        val hasReg = regUnwrapped.size >= 4 && regMaxLat > regMinLat + 0.01 && regMaxLonRel > regMinLonRel + 0.01
        val regLatSpan = (regMaxLat - regMinLat).coerceAtLeast(0.05)
        val regLonSpan = (regMaxLonRel - regMinLonRel).coerceAtLeast(0.05)
        val regCosMid = if (hasReg) {
            cos(((regMinLat + regMaxLat) * 0.5) * PI / 180.0).coerceAtLeast(0.2)
        } else 1.0

        val safeMinLat = window.safeMinLat
        val safeMaxLat = window.safeMaxLat
        val westLon = window.westLon
        val eastLon = window.eastLon
        val refLon = window.refLon
        val minLonRel = window.minLonRel
        val maxLonRel = window.maxLonRel

        val latSpan = (safeMaxLat - safeMinLat).coerceAtLeast(0.05)
        val lonSpan = (maxLonRel - minLonRel).coerceAtLeast(0.05)
        val yTop = latToMercY(safeMaxLat)
        val yBot = latToMercY(safeMinLat)
        val cosMid = cos(((safeMinLat + safeMaxLat) * 0.5) * PI / 180.0).coerceAtLeast(0.2)
        val featherEdge = !hasGlobal && !isPrecipMode && !isCloudMode

        val gCols = when {
            window.isFullGlobe && (isPrecipMode || isCloudMode) -> 220
            window.isFullGlobe -> 200
            hasGlobal && (isPrecipMode || isCloudMode) -> 132
            hasGlobal -> 104
            isPrecipMode || isCloudMode -> 96
            else -> 72
        }
        val gRows = when {
            window.isFullGlobe && (isPrecipMode || isCloudMode) -> 154
            window.isFullGlobe -> 140
            hasGlobal && (isPrecipMode || isCloudMode) -> 132
            hasGlobal -> 104
            isPrecipMode || isCloudMode -> 96
            else -> 72
        }
        val gMercY = DoubleArray(gRows)
        val gLats = DoubleArray(gRows)
        val gLons = DoubleArray(gCols)
        for (r in 0 until gRows) {
            val fy = r.toDouble() / (gRows - 1)
            val my = yTop + (yBot - yTop) * fy
            gMercY[r] = my
            gLats[r] = mercYToLat(my)
        }
        for (c in 0 until gCols) {
            val fx = c.toDouble() / (gCols - 1)
            gLons[c] = if (window.isFullGlobe) {
                -179.999 + 359.998 * fx
            } else {
                normalizeLon(refLon + minLonRel + lonSpan * fx)
            }
        }

        val hasGlobalProbs = hasGlobal && globalProbs.size >= 4
        val hasRegProbs = regUnwrappedProbs.size >= 4
        val hasProbs = isPrecipMode && (hasGlobalProbs || hasRegProbs)

        val (prunedGlobalSamples, prunedGlobalProbs) = if (hasGlobal && !window.isFullGlobe) {
            val marginLat = 32.0
            val marginLon = maxOf(lonSpan * 0.5 + 36.0, 42.0)
            val winCenterLat = (safeMinLat + safeMaxLat) * 0.5
            val winHalfLat = latSpan * 0.5 + marginLat
            val fs = globalSamples.filter { s ->
                abs(s.lat - winCenterLat) <= winHalfLat && abs(wrapDeltaLon(s.lon, refLon)) <= marginLon
            }
            val fp = if (hasGlobalProbs) {
                globalProbs.filter { p ->
                    abs(p.lat - winCenterLat) <= winHalfLat && abs(wrapDeltaLon(p.lon, refLon)) <= marginLon
                }
            } else emptyList()
            (if (fs.size >= 6) fs else globalSamples) to (if (fp.size >= 6) fp else globalProbs)
        } else {
            globalSamples to globalProbs
        }

        val globalSphere = if (hasGlobal) toSphereSamples(prunedGlobalSamples) else emptyList()
        val globalProbSphere = if (hasGlobalProbs) toSphereSamples(prunedGlobalProbs) else emptyList()

        var scalarGrid = DoubleArray(gRows * gCols)
        var probGrid = if (hasProbs) DoubleArray(gRows * gCols) else DoubleArray(0)

        // Precompute cos/sin for grid columns once
        val colCos = DoubleArray(gCols)
        val colSin = DoubleArray(gCols)
        for (c in 0 until gCols) {
            val lonRad = gLons[c] * PI / 180.0
            colCos[c] = cos(lonRad)
            colSin[c] = sin(lonRad)
        }

        for (r in 0 until gRows) {
            if ((r and 7) == 0 && isCancelled()) return null
            val lat = gLats[r]
            val latRad = lat * PI / 180.0
            val cosLat = cos(latRad)
            val sinLat = sin(latRad)
            val rowOff = r * gCols
            val regFy = if (hasReg && lat in regMinLat..regMaxLat) {
                (lat - regMinLat) / regLatSpan
            } else -1.0

            for (c in 0 until gCols) {
                val lon = gLons[c]
                if (hasGlobal) {
                    val px = cosLat * colCos[c]
                    val py = cosLat * colSin[c]
                    var baseV = if (window.isFullGlobe) {
                        interpolateIdwSphereCutoff(globalSphere, px, py, sinLat)
                    } else {
                        interpolateIdwSphere(globalSphere, px, py, sinLat)
                    }
                    var baseP = if (hasGlobalProbs) {
                        if (window.isFullGlobe) {
                            interpolateIdwSphereCutoff(globalProbSphere, px, py, sinLat)
                        } else {
                            interpolateIdwSphere(globalProbSphere, px, py, sinLat)
                        }
                    } else 0.0

                    if (regFy in 0.0..1.0) {
                        val relFromRegCenter = wrapDeltaLon(lon, payload.centerLon)
                        if (relFromRegCenter in regMinLonRel..regMaxLonRel) {
                            val regFx = (relFromRegCenter - regMinLonRel) / regLonSpan
                            // Viewport-independent regional blend so panning/zooming never shifts field values
                            val blend = edgeFade(regFx, 0.25) * edgeFade(regFy, 0.25)
                            if (blend > 0.005) {
                                val regV = interpolateIdwFast(regUnwrapped, lat, relFromRegCenter, regCosMid)
                                baseV = baseV + (regV - baseV) * blend
                                if (hasRegProbs) {
                                    val regP = interpolateIdwFast(regUnwrappedProbs, lat, relFromRegCenter, regCosMid)
                                    baseP = baseP + (regP - baseP) * blend
                                }
                            }
                        }
                    }
                    scalarGrid[rowOff + c] = baseV
                    if (hasProbs) probGrid[rowOff + c] = baseP
                } else {
                    val relFromRegCenter = wrapDeltaLon(lon, payload.centerLon)
                    scalarGrid[rowOff + c] = interpolateIdwFast(regUnwrapped, lat, relFromRegCenter, regCosMid)
                    if (hasRegProbs) {
                        probGrid[rowOff + c] = interpolateIdwFast(regUnwrappedProbs, lat, relFromRegCenter, regCosMid)
                    }
                }
            }
        }

        if (isCancelled()) return null
        if (mode == WeatherOverlayMode.PRESSURE) {
            scalarGrid = smoothGrid3x3(smoothGrid3x3(scalarGrid, gRows, gCols), gRows, gCols)
        }

        val outW = when {
            window.isFullGlobe && (isPrecipMode || isCloudMode) -> maxOf(width, 680)
            window.isFullGlobe -> maxOf(width, 500)
            isPrecipMode || isCloudMode -> maxOf(width, 440)
            hasGlobal -> maxOf(width, 300)
            else -> width
        }
        val outH = when {
            window.isFullGlobe && (isPrecipMode || isCloudMode) -> maxOf(height, 460)
            window.isFullGlobe -> maxOf(height, 360)
            isPrecipMode || isCloudMode -> maxOf(height, 440)
            hasGlobal -> maxOf(height, 300)
            else -> height
        }
        val pixels = IntArray(outW * outH)

        // Fixed world-space frequencies so rain cells & cloud banks stay strictly locked to lat/lon across all zooms
        val cloudFreq = 0.24
        val cloudDriftX = hourOffset * 0.14
        val cloudDriftY = hourOffset * 0.05
        val rainFreq = 0.62
        val rainDriftX = hourOffset * 0.18
        val rainDriftY = hourOffset * 0.06

        fun sampleBilinear(grid: DoubleArray, fx: Double, fy: Double): Double {
            val gx = fx * (gCols - 1)
            val gy = fy * (gRows - 1)
            val c0 = gx.toInt().coerceIn(0, gCols - 2)
            val r0 = gy.toInt().coerceIn(0, gRows - 2)
            val tx = gx - c0
            val ty = gy - r0
            val i00 = r0 * gCols + c0
            val v00 = grid[i00]
            val v10 = grid[i00 + 1]
            val v01 = grid[i00 + gCols]
            val v11 = grid[i00 + gCols + 1]
            val top = v00 + (v10 - v00) * tx
            val bot = v01 + (v11 - v01) * tx
            return top + (bot - top) * ty
        }

        for (py in 0 until outH) {
            if ((py and 15) == 0 && isCancelled()) return null
            val fy = if (outH > 1) py.toDouble() / (outH - 1) else 0.5
            val lat = if (isCloudMode || isPrecipMode) mercYToLat(yTop + (yBot - yTop) * fy) else 0.0
            val cosRow = if (isCloudMode || isPrecipMode) {
                cos(lat * PI / 180.0).coerceAtLeast(0.25)
            } else 1.0
            val edgeY = if (featherEdge) edgeFade(fy, 0.08) else 1.0
            val rowPixelOffset = py * outW

            for (px in 0 until outW) {
                val fx = if (outW > 1) px.toDouble() / (outW - 1) else 0.5
                val edgeAlpha = edgeY * if (featherEdge) edgeFade(fx, 0.08) else 1.0

                val v = sampleBilinear(scalarGrid, fx, fy)
                var argb: Int

                if (isCloudMode) {
                    val cover = (v / 100.0).coerceIn(0.0, 1.0)
                    if (cover < 0.08) {
                        argb = 0
                    } else {
                        val absLon = normalizeLon(refLon + minLonRel + lonSpan * fx)
                        val nx = absLon * cosRow * cloudFreq + cloudDriftX
                        val ny = lat * cloudFreq + cloudDriftY
                        val warpX = fbm2d(nx * 0.55 + 11.3, ny * 0.55 + 4.7, octaves = 2) * 0.88
                        val warpY = fbm2d(nx * 0.55 + 2.9, ny * 0.55 + 19.1, octaves = 2) * 0.88
                        val baseN = fbm2d(nx + warpX, ny + warpY, octaves = 4)
                        val detailN = fbm2d(nx * 2.3 + 7.1, ny * 2.3 + 3.4, octaves = 2)
                        val shaped = baseN * 0.75 + detailN * 0.25

                        val thresh = 0.74 - cover * 0.58
                        val density = smoothStep(thresh - 0.12, thresh + 0.20, shaped)
                        if (density <= 0.015) {
                            argb = 0
                        } else {
                            val sunSample = fbm2d(nx + warpX - 0.18, ny + warpY + 0.18, octaves = 3)
                            val lit = ((shaped - sunSample) * 2.5 + 0.62).coerceIn(0.0, 1.0)
                            val shadowR = 132.0
                            val shadowG = 152.0
                            val shadowB = 182.0
                            val topR = 255.0
                            val topG = 255.0
                            val topB = 255.0
                            val thick = (density * (0.48 + cover * 0.52)).coerceIn(0.0, 1.0)
                            val r = (shadowR + (topR - shadowR) * (0.35 + lit * 0.65)).toInt().coerceIn(0, 255)
                            val g = (shadowG + (topG - shadowG) * (0.35 + lit * 0.65)).toInt().coerceIn(0, 255)
                            val b = (shadowB + (topB - shadowB) * (0.35 + lit * 0.65)).toInt().coerceIn(0, 255)
                            val latEdgeFade = if (window.isFullGlobe) edgeFade(fy, 0.04) else 1.0
                            val a = (thick * latEdgeFade * 246.0).toInt().coerceIn(0, 246)
                            argb = AndroidColor.argb(a, r, g, b)
                        }
                    }
                } else if (isPrecipMode) {
                    val macroRain = v.coerceAtLeast(0.0)
                    val prob = if (hasProbs) sampleBilinear(probGrid, fx, fy) else 0.0
                    // Strict cutoff aligned 1:1 with sampleSpot: dry/low-chance areas MUST stay transparent
                    if (macroRain < 0.04 && prob < 48.0) {
                        argb = 0
                    } else {
                        val absLon = normalizeLon(refLon + minLonRel + lonSpan * fx)
                        val rx = absLon * cosRow * rainFreq + rainDriftX
                        val ry = lat * rainFreq + rainDriftY
                        val wx = (fbm2d(rx * 0.45 + 7.3, ry * 0.45 + 13.1, octaves = 2) - 0.5) * 1.15
                        val wy = (fbm2d(rx * 0.45 + 21.7, ry * 0.45 + 3.9, octaves = 2) - 0.5) * 1.15
                        val bandFbm = fbm2d(rx + wx, ry + wy, octaves = 4)
                        val cellFbm = valueNoise2d(rx * 2.1 + wx + 4.1, ry * 2.1 + wy + 9.7)
                        val structure = (bandFbm * 0.70 + cellFbm * 0.30).coerceIn(0.0, 1.0)

                        val baseMm = if (macroRain >= 0.04) {
                            macroRain
                        } else {
                            // High-probability "possible rain" stays soft icy sky-blue, never purple/magenta
                            ((prob - 48.0) / 52.0).coerceIn(0.0, 1.0) * 0.16
                        }
                        // Gentle zero-bias organic modulation so colors stay faithful to actual forecast mm/h & legend
                        val strength = (ln(1.0 + baseMm * 2.5) / ln(1.0 + 18.0)).coerceIn(0.0, 1.0)
                        val edgeThresh = (0.48 - strength * 0.28).coerceIn(0.16, 0.52)
                        val rainMask = smoothStep(edgeThresh - 0.06, edgeThresh + 0.08, structure)

                        if (rainMask <= 0.02) {
                            argb = 0
                        } else {
                            val modGain = if (macroRain >= 0.8) {
                                0.78 + 0.54 * structure
                            } else {
                                0.80 + 0.40 * structure
                            }
                            val localMm = (baseMm * modGain).coerceAtLeast(0.06)
                            val sampled = sampleColorArgb(stops, localMm)
                            val baseA = (sampled ushr 24) and 0xFF
                            val finalA = (baseA * rainMask).toInt().coerceIn(0, 245)
                            argb = (finalA shl 24) or (sampled and 0x00FFFFFF)
                        }
                    }
                } else {
                    argb = sampleColorArgb(stops, v)
                    if (featherEdge && edgeAlpha < 0.999) {
                        val a = (((argb ushr 24) and 0xFF) * edgeAlpha).toInt().coerceIn(0, 255)
                        argb = (a shl 24) or (argb and 0x00FFFFFF)
                    }
                }

                pixels[rowPixelOffset + px] = argb
            }
        }

        if (isCancelled()) return null
        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, outW, 0, 0, outW, outH)

        // Smooth rain swaths without dark outlines on PRECIP / RADAR
        val contourFc = FeatureCollection.fromFeatures(emptyList())

        val (isobarFc, isobarLabelFc, centerFc) = if (mode == WeatherOverlayMode.PRESSURE) {
            buildPressureIsobarsAndCenters(
                pressureField = scalarGrid,
                rows = gRows,
                cols = gCols,
                mercY = gMercY,
                lons = gLons,
                isFullGlobe = window.isFullGlobe,
                latSpan = latSpan
            )
        } else {
            Triple(
                FeatureCollection.fromFeatures(emptyList()),
                FeatureCollection.fromFeatures(emptyList()),
                FeatureCollection.fromFeatures(emptyList())
            )
        }

        val quad = LatLngQuad(
            LatLng(safeMaxLat, westLon), // topLeft (NW)
            LatLng(safeMaxLat, eastLon), // topRight (NE)
            LatLng(safeMinLat, eastLon), // bottomRight (SE)
            LatLng(safeMinLat, westLon)  // bottomLeft (SW)
        )
        return WeatherRasterOverlay(
            bitmap = bitmap,
            quad = quad,
            mode = mode,
            hourOffset = hourOffset,
            contourFeatures = contourFc,
            payloadKey = payloadIdentityKey(payload, mode),
            isobarFeatures = isobarFc,
            isobarLabelFeatures = isobarLabelFc,
            pressureCenterFeatures = centerFc,
            subModeTag = subModes.tagFor(mode)
        )
    }

    /**
     * Generates smooth white 4-hPa synoptic isobars, inline numeric pressure labels,
     * and bold H (High) / L (Low) synoptic pressure centers for Pressure mode.
     */
    private fun buildPressureIsobarsAndCenters(
        pressureField: DoubleArray,
        rows: Int,
        cols: Int,
        mercY: DoubleArray,
        lons: DoubleArray,
        isFullGlobe: Boolean,
        latSpan: Double
    ): Triple<FeatureCollection, FeatureCollection, FeatureCollection> {
        val lineFeatures = ArrayList<Feature>(96)
        for (hpa in 948..1052 step 4) {
            extractStitchedContourLevel(pressureField, rows, cols, mercY, lons, hpa.toDouble(), hpa, lineFeatures)
        }

        // Pick evenly-spaced interior points on longer isobar chains for crisp numeric hPa labels
        val labelFeatures = ArrayList<Feature>(48)
        val placedLabels = ArrayList<Pair<Double, Double>>(48)
        val labelMinSepDeg = if (isFullGlobe) 14.0 else (latSpan * 0.16).coerceIn(0.6, 10.0)
        for (feature in lineFeatures) {
            val line = feature.geometry() as? LineString ?: continue
            val pts = line.coordinates()
            if (pts.size < 8) continue
            val hpa = feature.getNumberProperty("level")?.toInt() ?: continue
            feature.addStringProperty("label", hpa.toString())

            val stepIndices = if (pts.size >= 36) {
                listOf(pts.size / 4, (pts.size * 3) / 4)
            } else {
                listOf(pts.size / 2)
            }
            for (idx in stepIndices) {
                val p = pts[idx]
                val pLat = p.latitude()
                val pLon = p.longitude()
                if (abs(pLat) > 76.0) continue
                val tooClose = placedLabels.any { (eLat, eLon) ->
                    val dLat = pLat - eLat
                    val dLon = wrapDeltaLon(pLon, eLon) * cos(pLat * PI / 180.0).coerceAtLeast(0.25)
                    sqrt(dLat * dLat + dLon * dLon) < labelMinSepDeg
                }
                if (!tooClose) {
                    placedLabels.add(pLat to pLon)
                    labelFeatures.add(
                        Feature.fromGeometry(Point.fromLngLat(pLon, pLat)).apply {
                            addStringProperty("label", hpa.toString())
                        }
                    )
                }
            }
        }

        // Detect synoptic H (High) and L (Low) local extrema on the smoothed pressure grid
        data class CenterCandidate(val lat: Double, val lon: Double, val hpa: Double, val isHigh: Boolean)
        val highs = ArrayList<CenterCandidate>(16)
        val lows = ArrayList<CenterCandidate>(16)
        for (r in 3 until rows - 3) {
            val lat = mercYToLat(mercY[r])
            if (abs(lat) > 74.0) continue
            for (c in 3 until cols - 3) {
                val v = pressureField[r * cols + c]
                var isMax = true
                var isMin = true
                var sumNeighbors = 0.0
                var countNeighbors = 0
                for (dr in -3..3) {
                    for (dc in -3..3) {
                        if (dr == 0 && dc == 0) continue
                        val nv = pressureField[(r + dr) * cols + (c + dc)]
                        sumNeighbors += nv
                        countNeighbors++
                        if (nv > v) isMax = false
                        if (nv < v) isMin = false
                    }
                }
                val avg = sumNeighbors / countNeighbors.coerceAtLeast(1)
                if (isMax && v >= 1017.5 && (v - avg) >= 0.08) {
                    highs.add(CenterCandidate(lat, lons[c], v, true))
                } else if (isMin && v <= 1005.5 && (avg - v) >= 0.08) {
                    lows.add(CenterCandidate(lat, lons[c], v, false))
                }
            }
        }

        val centerFeatures = ArrayList<Feature>(14)
        val centerMinSepDeg = if (isFullGlobe) 22.0 else (latSpan * 0.28).coerceIn(1.0, 18.0)

        fun selectCenters(sorted: List<CenterCandidate>, maxCount: Int) {
            val chosen = ArrayList<CenterCandidate>(maxCount)
            for (cand in sorted) {
                val tooClose = chosen.any { ex ->
                    val dLat = cand.lat - ex.lat
                    val dLon = wrapDeltaLon(cand.lon, ex.lon) * cos(cand.lat * PI / 180.0).coerceAtLeast(0.25)
                    sqrt(dLat * dLat + dLon * dLon) < centerMinSepDeg
                }
                if (!tooClose) {
                    chosen.add(cand)
                    val sym = if (cand.isHigh) "H" else "L"
                    val hpaRounded = kotlin.math.round(cand.hpa).toInt()
                    centerFeatures.add(
                        Feature.fromGeometry(Point.fromLngLat(cand.lon, cand.lat)).apply {
                            addStringProperty("symbol", sym)
                            addStringProperty("pressure", hpaRounded.toString())
                            addStringProperty("title", "$sym\n$hpaRounded")
                            addStringProperty("kind", if (cand.isHigh) "high" else "low")
                        }
                    )
                    if (chosen.size >= maxCount) break
                }
            }
        }

        selectCenters(highs.sortedByDescending { it.hpa }, maxCount = 6)
        selectCenters(lows.sortedBy { it.hpa }, maxCount = 6)

        return Triple(
            FeatureCollection.fromFeatures(lineFeatures),
            FeatureCollection.fromFeatures(labelFeatures),
            FeatureCollection.fromFeatures(centerFeatures)
        )
    }

    private fun extractStitchedContourLevel(
        field: DoubleArray,
        rows: Int,
        cols: Int,
        mercY: DoubleArray,
        lons: DoubleArray,
        threshold: Double,
        level: Int,
        out: MutableList<Feature>
    ) {
        fun interp(v0: Double, v1: Double, p0: Double, p1: Double): Double {
            val dv = v1 - v0
            if (abs(dv) < 1e-6) return (p0 + p1) * 0.5
            val t = ((threshold - v0) / dv).coerceIn(0.0, 1.0)
            return p0 + (p1 - p0) * t
        }
        fun quantKey(lon: Double, lat: Double): Long {
            val qlon = Math.round((lon + 180.0) * 10000.0)
            val qlat = Math.round((lat + 90.0) * 10000.0)
            return (qlon shl 28) or (qlat and 0xFFFFFFFL)
        }

        val segLon0 = ArrayList<Double>(256)
        val segLat0 = ArrayList<Double>(256)
        val segLon1 = ArrayList<Double>(256)
        val segLat1 = ArrayList<Double>(256)
        val key0 = ArrayList<Long>(256)
        val key1 = ArrayList<Long>(256)

        fun addSeg(lon0: Double, lat0: Double, lon1: Double, lat1: Double) {
            if (abs(lon0 - lon1) > 180.0) return
            val k0 = quantKey(lon0, lat0)
            val k1 = quantKey(lon1, lat1)
            if (k0 == k1) return
            segLon0.add(lon0)
            segLat0.add(lat0)
            segLon1.add(lon1)
            segLat1.add(lat1)
            key0.add(k0)
            key1.add(k1)
        }

        for (r in 0 until rows - 1) {
            val yTop = mercY[r]
            val yBot = mercY[r + 1]
            val latTop = mercYToLat(yTop)
            val latBot = mercYToLat(yBot)
            for (c in 0 until cols - 1) {
                val v00 = field[r * cols + c]
                val v10 = field[r * cols + c + 1]
                val v11 = field[(r + 1) * cols + c + 1]
                val v01 = field[(r + 1) * cols + c]
                var mask = 0
                if (v00 >= threshold) mask = mask or 8
                if (v10 >= threshold) mask = mask or 4
                if (v11 >= threshold) mask = mask or 2
                if (v01 >= threshold) mask = mask or 1
                if (mask == 0 || mask == 15) continue

                val lonL = lons[c]
                val lonR = lons[c + 1]
                // Interpolate vertical edge crossings in Web Mercator Y so vector contours match the Mercator raster at all zoom levels
                val tx = interp(v00, v10, lonL, lonR); val ty = latTop
                val rx = lonR; val ry = mercYToLat(interp(v10, v11, yTop, yBot))
                val bx = interp(v01, v11, lonL, lonR); val by = latBot
                val lx = lonL; val ly = mercYToLat(interp(v00, v01, yTop, yBot))

                when (mask) {
                    1, 14 -> addSeg(lx, ly, bx, by)
                    2, 13 -> addSeg(bx, by, rx, ry)
                    3, 12 -> addSeg(lx, ly, rx, ry)
                    4, 11 -> addSeg(tx, ty, rx, ry)
                    5 -> {
                        addSeg(lx, ly, tx, ty)
                        addSeg(bx, by, rx, ry)
                    }
                    6, 9 -> addSeg(tx, ty, bx, by)
                    7, 8 -> addSeg(lx, ly, tx, ty)
                    10 -> {
                        addSeg(lx, ly, bx, by)
                        addSeg(tx, ty, rx, ry)
                    }
                }
            }
        }

        val count = segLon0.size
        if (count == 0) return

        val adj = HashMap<Long, MutableList<Int>>(count * 2)
        for (i in 0 until count) {
            adj.getOrPut(key0[i]) { ArrayList(2) }.add(i)
            adj.getOrPut(key1[i]) { ArrayList(2) }.add(i)
        }
        val used = BooleanArray(count)

        for (start in 0 until count) {
            if (used[start]) continue
            used[start] = true

            val chain = ArrayDeque<Point>(16)
            chain.addFirst(Point.fromLngLat(segLon0[start], segLat0[start]))
            chain.addLast(Point.fromLngLat(segLon1[start], segLat1[start]))

            // Extend forward from tail
            var tailKey = key1[start]
            while (true) {
                val list = adj[tailKey] ?: break
                var nextIdx = -1
                for (cand in list) {
                    if (!used[cand]) {
                        nextIdx = cand
                        break
                    }
                }
                if (nextIdx < 0) break
                used[nextIdx] = true
                if (key0[nextIdx] == tailKey) {
                    chain.addLast(Point.fromLngLat(segLon1[nextIdx], segLat1[nextIdx]))
                    tailKey = key1[nextIdx]
                } else {
                    chain.addLast(Point.fromLngLat(segLon0[nextIdx], segLat0[nextIdx]))
                    tailKey = key0[nextIdx]
                }
            }

            // Extend backward from head
            var headKey = key0[start]
            while (true) {
                val list = adj[headKey] ?: break
                var prevIdx = -1
                for (cand in list) {
                    if (!used[cand]) {
                        prevIdx = cand
                        break
                    }
                }
                if (prevIdx < 0) break
                used[prevIdx] = true
                if (key1[prevIdx] == headKey) {
                    chain.addFirst(Point.fromLngLat(segLon0[prevIdx], segLat0[prevIdx]))
                    headKey = key0[prevIdx]
                } else {
                    chain.addFirst(Point.fromLngLat(segLon1[prevIdx], segLat1[prevIdx]))
                    headKey = key1[prevIdx]
                }
            }

            if (chain.size >= 2) {
                out.add(
                    Feature.fromGeometry(LineString.fromLngLats(chain.toList())).apply {
                        addNumberProperty("level", level)
                    }
                )
            }
        }
    }

    // ---- Deterministic smooth 2D fBm noise for realistic geographic cloud formations ----

    private fun fbm2d(x: Double, y: Double, octaves: Int): Double {
        var sum = 0.0
        var amp = 0.5
        var freq = 1.0
        var norm = 0.0
        for (i in 0 until octaves) {
            sum += valueNoise2d(x * freq, y * freq) * amp
            norm += amp
            amp *= 0.5
            freq *= 2.04
        }
        return if (norm > 0.0) sum / norm else 0.0
    }

    private fun valueNoise2d(x: Double, y: Double): Double {
        val ix = kotlin.math.floor(x).toInt()
        val iy = kotlin.math.floor(y).toInt()
        val fx = x - ix
        val fy = y - iy
        val ux = fx * fx * (3.0 - 2.0 * fx)
        val uy = fy * fy * (3.0 - 2.0 * fy)

        val a = hash2(ix, iy)
        val b = hash2(ix + 1, iy)
        val c = hash2(ix, iy + 1)
        val d = hash2(ix + 1, iy + 1)
        return (a + (b - a) * ux) + ((c - a) + (a - b - c + d) * ux) * uy
    }

    private fun hash2(ix: Int, iy: Int): Double {
        var h = ix * 374761393 + iy * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0x7FFFFFFF).toDouble() / 2147483647.0
    }

    private fun smoothStep(edge0: Double, edge1: Double, x: Double): Double {
        val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(1e-6)).coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    /**
     * Checks whether a given lat/lon lies inside (with small tolerance) the cached regional or global grid.
     */
    fun isInsideGrid(payload: WeatherCachePayload, lat: Double, lon: Double, padFraction: Double = 0.05): Boolean {
        if (payload.globalGridPoints.size >= 4 && lat in -85.0..85.0) return true
        return isInsideRegionalGrid(payload, lat, lon, padFraction)
    }

    private fun isInsideRegionalGrid(
        payload: WeatherCachePayload,
        lat: Double,
        lon: Double,
        padFraction: Double = 0.05
    ): Boolean {
        val pts = payload.gridPoints
        if (pts.isEmpty()) return false
        val refLon = payload.centerLon
        var minLat = Double.POSITIVE_INFINITY
        var maxLat = Double.NEGATIVE_INFINITY
        var minLonRel = Double.POSITIVE_INFINITY
        var maxLonRel = Double.NEGATIVE_INFINITY
        for (p in pts) {
            val rel = wrapDeltaLon(p.longitude, refLon)
            if (p.latitude < minLat) minLat = p.latitude
            if (p.latitude > maxLat) maxLat = p.latitude
            if (rel < minLonRel) minLonRel = rel
            if (rel > maxLonRel) maxLonRel = rel
        }
        val padLat = (maxLat - minLat) * padFraction
        val padLon = (maxLonRel - minLonRel) * padFraction
        val relLon = wrapDeltaLon(lon, refLon)
        return lat in (minLat - padLat)..(maxLat + padLat) &&
            relLon in (minLonRel - padLon)..(maxLonRel + padLon)
    }

    /**
     * Returns meteorological wind velocity vector (uEastKmh, vNorthKmh) interpolated
     * via smooth IDW in vector space (avoiding 359° <-> 1° wrap glitches).
     */
    fun sampleWindVector(
        payload: WeatherCachePayload,
        hourOffset: Int,
        lat: Double,
        lon: Double
    ): Pair<Double, Double>? {
        val pts = if (isInsideRegionalGrid(payload, lat, lon, padFraction = 0.04)) {
            payload.gridPoints
        } else {
            payload.globalGridPoints.ifEmpty { payload.gridPoints }
        }
        if (pts.isEmpty()) return null
        val cosMid = cos(lat * PI / 180.0).coerceAtLeast(0.2)

        var sumW = 0.0
        var sumU = 0.0
        var sumV = 0.0
        for (pt in pts) {
            val idx = resolveUtcHourIndex(pt.timesIso, hourOffset, pt.timesIso.size)
            val spd = pt.windKmh.getOrNull(idx)?.takeIf { it.isFinite() } ?: continue
            val dir = pt.windDirDeg.getOrNull(idx)?.takeIf { it.isFinite() } ?: continue
            // Meteorological convention: dirDeg is where wind blows FROM
            val rad = dir * PI / 180.0
            val u = -spd * sin(rad) // +East
            val v = -spd * cos(rad) // +North

            val dLat = pt.latitude - lat
            val dLon = wrapDeltaLon(pt.longitude, lon) * cosMid
            val d2 = dLat * dLat + dLon * dLon
            if (d2 < 1e-8) return u to v
            val w = 1.0 / d2.pow(1.25)
            sumW += w
            sumU += w * u
            sumV += w * v
        }
        if (sumW <= 0.0) return null
        return (sumU / sumW) to (sumV / sumW)
    }

    private fun sampleUnifiedSamplesAt(
        regSamples: List<SamplePoint>,
        globalSamples: List<SamplePoint>,
        regCenterLon: Double,
        lat: Double,
        lon: Double,
        power: Double = 3.0
    ): Double? {
        val baseV = if (globalSamples.isNotEmpty()) {
            val sphere = toSphereSamples(globalSamples)
            val latRad = lat * PI / 180.0
            val lonRad = lon * PI / 180.0
            val cosLat = cos(latRad)
            interpolateIdwSphere(sphere, cosLat * cos(lonRad), cosLat * sin(lonRad), sin(latRad))
        } else null

        if (regSamples.size < 4) return baseV

        var minLat = Double.POSITIVE_INFINITY
        var maxLat = Double.NEGATIVE_INFINITY
        var minLonRel = Double.POSITIVE_INFINITY
        var maxLonRel = Double.NEGATIVE_INFINITY
        val regUnwrapped = ArrayList<SamplePoint>(regSamples.size)
        for (s in regSamples) {
            val rel = wrapDeltaLon(s.lon, regCenterLon)
            if (s.lat < minLat) minLat = s.lat
            if (s.lat > maxLat) maxLat = s.lat
            if (rel < minLonRel) minLonRel = rel
            if (rel > maxLonRel) maxLonRel = rel
            regUnwrapped.add(SamplePoint(s.lat, rel, s.v))
        }
        val relTarget = wrapDeltaLon(lon, regCenterLon)
        if (lat !in minLat..maxLat || relTarget !in minLonRel..maxLonRel) {
            return baseV
        }
        val regCosMid = cos(((minLat + maxLat) * 0.5) * PI / 180.0).coerceAtLeast(0.2)
        val regV = if (power == 3.0) {
            interpolateIdwFast(regUnwrapped, lat, relTarget, regCosMid)
        } else {
            interpolateIdw(regUnwrapped, lat, relTarget, regCosMid, power = power)
        }
        if (baseV == null) return regV
        val regFx = (relTarget - minLonRel) / (maxLonRel - minLonRel).coerceAtLeast(0.05)
        val regFy = (lat - minLat) / (maxLat - minLat).coerceAtLeast(0.05)
        val blend = edgeFade(regFx, 0.25) * edgeFade(regFy, 0.25)
        return baseV + (regV - baseV) * blend
    }

    /**
     * Smoothly interpolates the active scalar weather value at any geographic coordinate
     * using the same unified global+regional field as the raster & vector contour layers.
     */
    fun sampleScalarAt(
        mode: WeatherOverlayMode,
        payload: WeatherCachePayload,
        hourOffset: Int,
        lat: Double,
        lon: Double,
        subModes: WeatherSubModeSelection = WeatherSubModeSelection()
    ): Double? {
        if (mode == WeatherOverlayMode.AQI) {
            val samples = extractScalarSamples(mode, payload, hourOffset, subModes)
            if (samples.isEmpty()) return null
            val cosMid = cos(lat * PI / 180.0).coerceAtLeast(0.2)
            val unwrapped = samples.map { SamplePoint(it.lat, wrapDeltaLon(it.lon, lon), it.v) }
            return interpolateIdw(unwrapped, lat, 0.0, cosMid, power = 3.0)
        }
        val regSamples = extractScalarSamples(mode, payload, hourOffset, subModes)
        val globalSamples = extractScalarSamplesFromPoints(mode, payload.globalGridPoints, hourOffset, subModes)
        return sampleUnifiedSamplesAt(regSamples, globalSamples, payload.centerLon, lat, lon, power = 3.0)
    }

    fun samplePrecipProbAt(
        payload: WeatherCachePayload,
        hourOffset: Int,
        lat: Double,
        lon: Double
    ): Double? {
        val regSamples = extractPrecipProbSamples(payload, hourOffset)
        val globalSamples = extractPrecipProbSamplesFromPoints(payload.globalGridPoints, hourOffset)
        return sampleUnifiedSamplesAt(regSamples, globalSamples, payload.centerLon, lat, lon, power = 3.0)
    }

    fun sampleTempCAndCode(
        payload: WeatherCachePayload,
        hourOffset: Int,
        lat: Double,
        lon: Double
    ): Pair<Double?, Int?> {
        val tempC = sampleScalarAt(WeatherOverlayMode.TEMP, payload, hourOffset, lat, lon)
        val cosMid = cos(lat * PI / 180.0).coerceAtLeast(0.2)
        val useReg = isInsideRegionalGrid(payload, lat, lon, padFraction = 0.04) || payload.globalGridPoints.isEmpty()
        val pool = if (useReg) payload.gridPoints else payload.globalGridPoints
        val nearestPt = pool.minByOrNull { pt ->
            val dLat = pt.latitude - lat
            val dLon = wrapDeltaLon(pt.longitude, lon) * cosMid
            dLat * dLat + dLon * dLon
        }
        val code = nearestPt?.let { pt ->
            val idx = resolveUtcHourIndex(pt.timesIso, hourOffset, pt.timesIso.size)
            pt.weatherCode.getOrNull(idx)
        }
        return tempC to code
    }

    /**
     * Produces an instant Zoom Earth-style spot readout for any tapped coordinate on the map.
     * Recomputed seamlessly as the ruler timeline scrubs.
     */
    fun sampleSpot(
        mode: WeatherOverlayMode,
        payload: WeatherCachePayload,
        hourOffset: Int,
        lat: Double,
        lon: Double,
        weatherUnit: WeatherUnit,
        subModes: WeatherSubModeSelection = WeatherSubModeSelection()
    ): WeatherSpotReadout? {
        if (mode == WeatherOverlayMode.NONE) return null
        val stops = stopsFor(mode, subModes) ?: return null
        val cosMid = cos(lat * PI / 180.0).coerceAtLeast(0.2)
        val useRegForSpot = mode == WeatherOverlayMode.AQI ||
            isInsideRegionalGrid(payload, lat, lon, padFraction = 0.04) ||
            payload.globalGridPoints.isEmpty()

        val spotGridPool = if (useRegForSpot) payload.gridPoints else payload.globalGridPoints
        val nearestPt = spotGridPool.minByOrNull { pt ->
            val dLat = pt.latitude - lat
            val dLon = wrapDeltaLon(pt.longitude, lon) * cosMid
            dLat * dLat + dLon * dLon
        }
        val code = nearestPt?.let { pt ->
            val idx = resolveUtcHourIndex(pt.timesIso, hourOffset, pt.timesIso.size)
            pt.weatherCode.getOrNull(idx)
        }

        return when (mode) {
            WeatherOverlayMode.WIND -> {
                val vec = sampleWindVector(payload, hourOffset, lat, lon) ?: return null
                val vecSpd = sqrt(vec.first * vec.first + vec.second * vec.second)
                val spd = if (subModes.wind == WindSubMode.GUSTS) {
                    sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes) ?: (vecSpd * 1.38)
                } else {
                    vecSpd
                }
                // Convert flow vector back to meteorological "FROM" bearing
                val fromDeg = ((atan2(-vec.first, -vec.second) * 180.0 / PI) + 360.0) % 360.0
                val card = cardinal16(fromDeg)
                val accent = Color(sampleColorArgb(stops, spd) or (0xFF shl 24))
                val detailText = if (subModes.wind == WindSubMode.GUSTS) "Gusts · $card" else card
                WeatherSpotReadout(
                    mode = mode,
                    latitude = lat,
                    longitude = lon,
                    headline = weatherUnit.formatWind(spd),
                    detail = detailText,
                    windSpeedText = weatherUnit.formatWind(spd),
                    windDirDeg = fromDeg,
                    windCardinal = card,
                    weatherCode = code,
                    accentColor = accent
                )
            }
            WeatherOverlayMode.PRECIP, WeatherOverlayMode.RADAR -> {
                val mm = sampleScalarAt(WeatherOverlayMode.PRECIP, payload, hourOffset, lat, lon, subModes) ?: return null
                val prob = samplePrecipProbAt(payload, hourOffset, lat, lon) ?: 0.0
                if (mode == WeatherOverlayMode.RADAR && mm < 0.08 && prob < 45.0) {
                    return WeatherSpotReadout(
                        mode = mode,
                        latitude = lat,
                        longitude = lon,
                        headline = "No Radar Data",
                        detail = if (hourOffset == 0) "Live precipitation radar" else "Forecast radar",
                        weatherCode = code ?: 2,
                        accentColor = Color(0xFF94A3B8)
                    )
                }
                val title = when {
                    mm >= 10.0 -> "Heavy Rain"
                    mm >= 2.5 -> "Moderate Rain"
                    mm >= 0.04 -> "Light Rain"
                    prob >= 48.0 -> "Possible Rain"
                    else -> "Dry"
                }
                val suffix = if (hourOffset == 0 && mode == WeatherOverlayMode.RADAR) "(Radar)" else "(Forecast)"
                val detail = when {
                    mm >= 0.04 -> "${weatherUnit.formatPrecip(mm)}/h $suffix"
                    else -> "${prob.toInt()}% chance $suffix"
                }
                val accent = Color(sampleColorArgb(stops, mm.coerceAtLeast(0.25)) or (0xFF shl 24))
                WeatherSpotReadout(
                    mode = mode,
                    latitude = lat,
                    longitude = lon,
                    headline = title,
                    detail = detail,
                    weatherCode = if (mm >= 0.04) (code ?: 61) else (code ?: 2),
                    accentColor = accent
                )
            }
            WeatherOverlayMode.TEMP -> {
                val c = sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes) ?: return null
                val accent = Color(sampleColorArgb(stops, c) or (0xFF shl 24))
                val feel = when {
                    c <= 0.0 -> "Freezing"
                    c <= 10.0 -> "Cold"
                    c <= 19.0 -> "Cool"
                    c <= 26.0 -> "Comfortable"
                    c <= 32.0 -> "Warm"
                    else -> "Hot"
                }
                val prefix = if (subModes.temp == TempSubMode.FEELS_LIKE) "Feels like · " else ""
                WeatherSpotReadout(
                    mode = mode,
                    latitude = lat,
                    longitude = lon,
                    headline = weatherUnit.formatTemp(c),
                    detail = "$prefix$feel · ${wmoShortLabel(code)}",
                    weatherCode = code,
                    accentColor = accent
                )
            }
            WeatherOverlayMode.HUMIDITY -> {
                val value = sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes) ?: return null
                val accent = Color(sampleColorArgb(stops, value) or (0xFF shl 24))
                when (subModes.humidity) {
                    HumiditySubMode.RELATIVE -> {
                        val desc = when {
                            value < 30 -> "Very dry"
                            value < 55 -> "Comfortable"
                            value < 78 -> "Humid"
                            else -> "Very humid"
                        }
                        WeatherSpotReadout(
                            mode = mode,
                            latitude = lat,
                            longitude = lon,
                            headline = "${value.toInt()}% RH",
                            detail = desc,
                            weatherCode = code,
                            accentColor = accent
                        )
                    }
                    HumiditySubMode.DEW_POINT -> {
                        val desc = when {
                            value < 8 -> "Dry air"
                            value < 16 -> "Comfortable"
                            value < 21 -> "Humid"
                            else -> "Muggy"
                        }
                        WeatherSpotReadout(
                            mode = mode,
                            latitude = lat,
                            longitude = lon,
                            headline = weatherUnit.formatTemp(value),
                            detail = "Dew Point · $desc",
                            weatherCode = code,
                            accentColor = accent
                        )
                    }
                    HumiditySubMode.WET_BULB -> {
                        val desc = when {
                            value < 15 -> "Low stress"
                            value < 24 -> "Moderate"
                            value < 29 -> "High stress"
                            else -> "Extreme"
                        }
                        WeatherSpotReadout(
                            mode = mode,
                            latitude = lat,
                            longitude = lon,
                            headline = weatherUnit.formatTemp(value),
                            detail = "Wet Bulb · $desc",
                            weatherCode = code,
                            accentColor = accent
                        )
                    }
                }
            }
            WeatherOverlayMode.PRESSURE -> {
                val p = sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes) ?: return null
                val accent = Color(sampleColorArgb(stops, p) or (0xFF shl 24))
                val desc = when {
                    p < 1002 -> "Low pressure"
                    p < 1018 -> "Normal"
                    else -> "High pressure"
                }
                WeatherSpotReadout(
                    mode = mode,
                    latitude = lat,
                    longitude = lon,
                    headline = "${p.toInt()} hPa",
                    detail = desc,
                    weatherCode = code,
                    accentColor = accent
                )
            }
            WeatherOverlayMode.CLOUDS -> {
                val cld = sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes) ?: return null
                val accent = Color(sampleColorArgb(stops, cld) or (0xFF shl 24))
                val desc = when {
                    cld < 15 -> "Clear sky"
                    cld < 45 -> "Partly cloudy"
                    cld < 80 -> "Mostly cloudy"
                    else -> "Overcast"
                }
                WeatherSpotReadout(
                    mode = mode,
                    latitude = lat,
                    longitude = lon,
                    headline = "${cld.toInt()}% Cloud",
                    detail = desc,
                    weatherCode = code,
                    accentColor = accent
                )
            }
            WeatherOverlayMode.UV -> {
                val uv = sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes) ?: return null
                val accent = Color(sampleColorArgb(stops, uv) or (0xFF shl 24))
                val desc = when {
                    uv < 3 -> "Low"
                    uv < 6 -> "Moderate"
                    uv < 8 -> "High"
                    uv < 11 -> "Very high"
                    else -> "Extreme"
                }
                WeatherSpotReadout(
                    mode = mode,
                    latitude = lat,
                    longitude = lon,
                    headline = "UV ${"%.1f".format(Locale.US, uv)}",
                    detail = desc,
                    weatherCode = code,
                    accentColor = accent
                )
            }
            WeatherOverlayMode.AQI -> {
                val aqi = sampleScalarAt(mode, payload, hourOffset, lat, lon, subModes) ?: return null
                val accent = Color(sampleColorArgb(stops, aqi) or (0xFF shl 24))
                val desc = when {
                    aqi <= 50 -> "Good"
                    aqi <= 100 -> "Moderate"
                    aqi <= 150 -> "Sensitive"
                    aqi <= 200 -> "Unhealthy"
                    else -> "Very unhealthy"
                }
                WeatherSpotReadout(
                    mode = mode,
                    latitude = lat,
                    longitude = lon,
                    headline = "${aqi.toInt()} AQI",
                    detail = desc,
                    weatherCode = code,
                    accentColor = accent
                )
            }
            WeatherOverlayMode.NONE -> null
        }
    }

    private val isoUtcHourEpochCache = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private fun parseUtcIsoHourMs(iso: String): Long? {
        if (iso.length < 13) return null
        isoUtcHourEpochCache[iso]?.let { return it }
        return runCatching {
            val yr = iso.substring(0, 4).toInt()
            val mo = iso.substring(5, 7).toInt() - 1
            val day = iso.substring(8, 10).toInt()
            val hr = iso.substring(11, 13).toInt()
            val cal = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC"), Locale.US).apply {
                set(yr, mo, day, hr, 0, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val ms = cal.timeInMillis
            if (isoUtcHourEpochCache.size < 256) isoUtcHourEpochCache[iso] = ms
            ms
        }.getOrNull()
    }

    private fun resolveUtcHourIndex(timesIso: List<String>, hourOffset: Int, fallbackSize: Int): Int {
        val maxIdx = (fallbackSize - 1).coerceAtLeast(0)
        if (maxIdx == 0) return 0
        val nowUtcHourMs = (System.currentTimeMillis() / 3_600_000L) * 3_600_000L
        val targetMs = nowUtcHourMs + hourOffset.coerceAtLeast(0) * 3_600_000L
        val firstMs = timesIso.firstOrNull()?.let { parseUtcIsoHourMs(it) }
        if (firstMs != null) {
            val idx = ((targetMs - firstMs) / 3_600_000L).toInt()
            return idx.coerceIn(0, maxIdx)
        }
        return hourOffset.coerceIn(0, maxIdx)
    }

    private fun extractScalarSamples(
        mode: WeatherOverlayMode,
        payload: WeatherCachePayload,
        hourOffset: Int,
        subModes: WeatherSubModeSelection = WeatherSubModeSelection()
    ): List<SamplePoint> {
        if (mode == WeatherOverlayMode.AQI) {
            return payload.aqiPoints.mapNotNull { pt ->
                val v = if (pt.hourlyUsAqi.isNotEmpty()) {
                    val idx = resolveUtcHourIndex(pt.hourlyTimesIso, hourOffset, pt.hourlyUsAqi.size)
                    pt.hourlyUsAqi.getOrNull(idx) ?: pt.usAqi
                } else {
                    pt.usAqi
                } ?: return@mapNotNull null
                SamplePoint(pt.latitude, pt.longitude, v.toDouble())
            }
        }
        return extractScalarSamplesFromPoints(mode, payload.gridPoints, hourOffset, subModes)
    }

    private fun extractScalarSamplesFromPoints(
        mode: WeatherOverlayMode,
        points: List<WeatherGridPoint>,
        hourOffset: Int,
        subModes: WeatherSubModeSelection = WeatherSubModeSelection()
    ): List<SamplePoint> = points.mapNotNull { pt ->
        if (!pt.latitude.isFinite() || !pt.longitude.isFinite()) return@mapNotNull null
        val idx = resolveUtcHourIndex(pt.timesIso, hourOffset, pt.timesIso.size)
        val v: Double = when (mode) {
            WeatherOverlayMode.TEMP -> when (subModes.temp) {
                TempSubMode.ACTUAL -> pt.tempC.getOrNull(idx)
                TempSubMode.FEELS_LIKE -> pt.apparentTempC.getOrNull(idx)
                    ?: WeatherLayerClient.computeApparentTemp(
                        pt.tempC.getOrNull(idx),
                        pt.humidityPct.getOrNull(idx),
                        pt.windKmh.getOrNull(idx)
                    )
                    ?: pt.tempC.getOrNull(idx)
            }
            WeatherOverlayMode.WIND -> when (subModes.wind) {
                WindSubMode.SPEED -> pt.windKmh.getOrNull(idx)
                WindSubMode.GUSTS -> pt.windGustKmh.getOrNull(idx)
                    ?: pt.windKmh.getOrNull(idx)?.times(1.38)
            }
            WeatherOverlayMode.PRECIP, WeatherOverlayMode.RADAR -> pt.precipMm.getOrNull(idx)
            WeatherOverlayMode.HUMIDITY -> when (subModes.humidity) {
                HumiditySubMode.RELATIVE -> pt.humidityPct.getOrNull(idx)?.toDouble()
                HumiditySubMode.DEW_POINT -> pt.dewPointC.getOrNull(idx)
                    ?: WeatherLayerClient.computeMagnusDewPoint(pt.tempC.getOrNull(idx), pt.humidityPct.getOrNull(idx))
                HumiditySubMode.WET_BULB -> pt.wetBulbC.getOrNull(idx)
                    ?: WeatherLayerClient.computeStullWetBulb(pt.tempC.getOrNull(idx), pt.humidityPct.getOrNull(idx))
            }
            WeatherOverlayMode.PRESSURE -> pt.pressureHpa.getOrNull(idx)
            WeatherOverlayMode.CLOUDS -> pt.cloudPct.getOrNull(idx)?.toDouble()
            WeatherOverlayMode.UV -> pt.uvIndex.getOrNull(idx)
            else -> null
        }?.takeIf { it.isFinite() } ?: return@mapNotNull null
        SamplePoint(pt.latitude, pt.longitude, v)
    }

    private fun extractPrecipProbSamples(payload: WeatherCachePayload, hourOffset: Int): List<SamplePoint> =
        extractPrecipProbSamplesFromPoints(payload.gridPoints, hourOffset)

    private fun extractPrecipProbSamplesFromPoints(
        points: List<WeatherGridPoint>,
        hourOffset: Int
    ): List<SamplePoint> = points.mapNotNull { pt ->
        val idx = resolveUtcHourIndex(pt.timesIso, hourOffset, pt.timesIso.size)
        val prob = pt.precipProbPct.getOrNull(idx) ?: return@mapNotNull null
        SamplePoint(pt.latitude, pt.longitude, prob.toDouble())
    }

    private fun toSphereSamples(points: List<SamplePoint>): List<SphereSample> =
        points.map { p ->
            val latR = p.lat * PI / 180.0
            val lonR = p.lon * PI / 180.0
            val cl = cos(latR)
            SphereSample(cl * cos(lonR), cl * sin(lonR), sin(latR), p.v)
        }

    private fun interpolateIdwSphere(
        points: List<SphereSample>,
        px: Double,
        py: Double,
        pz: Double
    ): Double {
        var sumW = 0.0
        var sumWV = 0.0
        for (i in points.indices) {
            val s = points[i]
            val dx = s.sx - px
            val dy = s.sy - py
            val dz = s.sz - pz
            val d2 = dx * dx + dy * dy + dz * dz
            if (d2 < 1e-10) return s.v
            val w = 1.0 / (d2 * sqrt(d2))
            sumW += w
            sumWV += w * s.v
        }
        return if (sumW > 0.0) sumWV / sumW else points.first().v
    }

    private fun interpolateIdwSphereCutoff(
        points: List<SphereSample>,
        px: Double,
        py: Double,
        pz: Double,
        minDot: Double = 0.35
    ): Double {
        var sumW = 0.0
        var sumWV = 0.0
        val taperSpan = 0.15
        for (i in points.indices) {
            val s = points[i]
            val dot = s.sx * px + s.sy * py + s.sz * pz
            if (dot <= minDot) continue
            if (dot >= 0.99999995) return s.v
            val d2 = (2.0 - 2.0 * dot).coerceAtLeast(1e-10)
            var w = 1.0 / (d2 * sqrt(d2))
            val edge = dot - minDot
            if (edge < taperSpan) {
                w *= edge / taperSpan
            }
            sumW += w
            sumWV += w * s.v
        }
        return if (sumW > 0.0) sumWV / sumW else interpolateIdwSphere(points, px, py, pz)
    }

    private fun smoothGrid3x3(grid: DoubleArray, rows: Int, cols: Int): DoubleArray {
        if (rows < 3 || cols < 3 || grid.size != rows * cols) return grid
        val tmp = DoubleArray(grid.size)
        for (r in 0 until rows) {
            val off = r * cols
            tmp[off] = (grid[off] * 3.0 + grid[off + 1]) * 0.25
            for (c in 1 until cols - 1) {
                tmp[off + c] = (grid[off + c - 1] + grid[off + c] * 2.0 + grid[off + c + 1]) * 0.25
            }
            val last = off + cols - 1
            tmp[last] = (grid[last - 1] + grid[last] * 3.0) * 0.25
        }
        val out = DoubleArray(grid.size)
        for (c in 0 until cols) {
            out[c] = (tmp[c] * 3.0 + tmp[cols + c]) * 0.25
            for (r in 1 until rows - 1) {
                val idx = r * cols + c
                out[idx] = (tmp[idx - cols] + tmp[idx] * 2.0 + tmp[idx + cols]) * 0.25
            }
            val last = (rows - 1) * cols + c
            out[last] = (tmp[last - cols] + tmp[last] * 3.0) * 0.25
        }
        return out
    }

    private fun interpolateIdwFast(
        points: List<SamplePoint>,
        lat: Double,
        lonRel: Double,
        cosMid: Double
    ): Double {
        var sumW = 0.0
        var sumWV = 0.0
        for (i in points.indices) {
            val p = points[i]
            val dLat = p.lat - lat
            val dLon = (p.lon - lonRel) * cosMid
            val d2 = dLat * dLat + dLon * dLon
            if (d2 < 1e-8) return p.v
            val w = 1.0 / (d2 * sqrt(d2))
            sumW += w
            sumWV += w * p.v
        }
        return if (sumW > 0.0) sumWV / sumW else points.first().v
    }

    private fun interpolateIdw(
        points: List<SamplePoint>,
        lat: Double,
        lonRel: Double,
        cosMid: Double,
        power: Double
    ): Double {
        var sumW = 0.0
        var sumWV = 0.0
        val halfP = power * 0.5
        for (i in points.indices) {
            val p = points[i]
            val dLat = p.lat - lat
            val dLon = (p.lon - lonRel) * cosMid
            val d2 = dLat * dLat + dLon * dLon
            if (d2 < 1e-8) return p.v
            val w = 1.0 / d2.pow(halfP)
            sumW += w
            sumWV += w * p.v
        }
        return if (sumW > 0.0) sumWV / sumW else points.first().v
    }

    private fun sampleColorArgb(stops: List<ColorStop>, value: Double): Int {
        if (value <= stops.first().value) {
            val s = stops.first()
            return AndroidColor.argb(s.a, s.r, s.g, s.b)
        }
        if (value >= stops.last().value) {
            val s = stops.last()
            return AndroidColor.argb(s.a, s.r, s.g, s.b)
        }
        for (i in 0 until stops.lastIndex) {
            val s0 = stops[i]
            val s1 = stops[i + 1]
            if (value in s0.value..s1.value) {
                val t = ((value - s0.value) / (s1.value - s0.value)).coerceIn(0.0, 1.0)
                val a = (s0.a + (s1.a - s0.a) * t).toInt().coerceIn(0, 255)
                val r = (s0.r + (s1.r - s0.r) * t).toInt().coerceIn(0, 255)
                val g = (s0.g + (s1.g - s0.g) * t).toInt().coerceIn(0, 255)
                val b = (s0.b + (s1.b - s0.b) * t).toInt().coerceIn(0, 255)
                return AndroidColor.argb(a, r, g, b)
            }
        }
        val s = stops.last()
        return AndroidColor.argb(s.a, s.r, s.g, s.b)
    }

    private fun edgeFade(f: Double, margin: Double): Double {
        if (margin <= 0.0) return 1.0
        val lo = (f / margin).coerceIn(0.0, 1.0)
        val hi = ((1.0 - f) / margin).coerceIn(0.0, 1.0)
        val t = minOf(lo, hi)
        return t * t * (3.0 - 2.0 * t) // smoothstep
    }

    private fun latToMercY(latDeg: Double): Double {
        val rad = latDeg.coerceIn(-85.05, 85.05) * PI / 180.0
        return ln(tan(PI / 4.0 + rad / 2.0))
    }

    private fun mercYToLat(y: Double): Double =
        (2.0 * atan(exp(y)) - PI / 2.0) * 180.0 / PI

    private fun wrapDeltaLon(lon: Double, refLon: Double): Double {
        var d = lon - refLon
        while (d > 180.0) d -= 360.0
        while (d < -180.0) d += 360.0
        return d
    }

    private fun normalizeLon(lon: Double): Double {
        var l = lon
        while (l > 180.0) l -= 360.0
        while (l < -180.0) l += 360.0
        return l
    }

    fun cardinal16(deg: Double): String {
        val dirs = arrayOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
        val idx = (((deg % 360.0) + 360.0) % 360.0 / 22.5 + 0.5).toInt() % 16
        return dirs[idx]
    }

    /** Unicode arrow showing the direction the wind is blowing TOWARD. */
    fun windFlowArrow(fromDeg: Double): String {
        val towardDeg = ((fromDeg + 180.0) % 360.0 + 360.0) % 360.0
        val arrows = arrayOf("↑", "↗", "→", "↘", "↓", "↙", "←", "↖")
        val idx = ((towardDeg / 45.0) + 0.5).toInt() % 8
        return arrows[idx]
    }

    private fun wmoShortLabel(code: Int?): String = when (code) {
        0 -> "Clear"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Forecast"
    }

    fun disposeOverlay(overlay: WeatherRasterOverlay?) {
        overlay?.bitmap?.takeIf { !it.isRecycled }?.recycle()
    }
}
