package com.example.core

import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * Pure-Kotlin GeoJSON builders for Map Overlays:
 * 1. Solar Night Boundary (astronomical day/night terminator shadow + twilight curve)
 * 2. Adaptive Latitude / Longitude Coordinate Grid (graticule lines + degree labels)
 */
object MapOverlayGeoJson {

    data class NightTwilightBand(
        val idSuffix: String,
        val colorHex: String,
        val opacity: Float,
        val polygon: FeatureCollection
    )

    data class NightBoundaryResult(
        val shadePolygon: FeatureCollection,
        val terminatorLine: FeatureCollection,
        val twilightBands: List<NightTwilightBand> = emptyList()
    )

    data class CoordinateGridResult(
        val lines: FeatureCollection,
        val labels: FeatureCollection
    )

    /**
     * Computes real solar subsolar longitude and declination for [epochMs] and builds
     * layered twilight fade bands stepping smoothly from dusk/dawn (+1.5° solar alt)
     * into deep astronomical night (-18° solar alt), with no harsh border line.
     */
    fun buildNightBoundary(epochMs: Long): NightBoundaryResult {
        // Julian days since J2000.0 (2000-01-01T12:00:00Z = 946728000000 ms)
        val daysSinceJ2000 = (epochMs - 946_728_000_000L) / 86_400_000.0

        // Solar mean anomaly & ecliptic longitude (low-precision astronomical almanac)
        val gRad = ((357.529 + 0.98560028 * daysSinceJ2000) % 360.0) * PI / 180.0
        val qDeg = (280.459 + 0.98564736 * daysSinceJ2000) % 360.0
        val lambdaRad = ((qDeg + 1.915 * sin(gRad) + 0.020 * sin(2.0 * gRad)) % 360.0) * PI / 180.0

        // Obliquity of ecliptic
        val epsRad = (23.439 - 0.00000036 * daysSinceJ2000) * PI / 180.0
        val sinDecl = (sin(epsRad) * sin(lambdaRad)).coerceIn(-1.0, 1.0)
        val declRad = asin(sinDecl)
        val cosDecl = cos(declRad)

        // Equation of time (in hours) via RA vs mean longitude
        val raDeg = kotlin.math.atan2(cos(epsRad) * sin(lambdaRad), cos(lambdaRad)) * 180.0 / PI
        var diffDeg = (qDeg - raDeg) % 360.0
        if (diffDeg > 180.0) diffDeg -= 360.0
        if (diffDeg < -180.0) diffDeg += 360.0
        val eqTimeHours = diffDeg / 15.0

        val utcHours = ((epochMs % 86_400_000L) / 3_600_000.0 + 24.0) % 24.0
        var subsolarLon = (12.0 - utcHours - eqTimeHours) * 15.0
        while (subsolarLon > 180.0) subsolarLon -= 360.0
        while (subsolarLon < -180.0) subsolarLon += 360.0

        // Polar closure latitude: when Sun is North (decl >= 0), South Pole (-85°) is in darkness
        val darkPoleLat = if (declRad >= 0.0) -85.0 else 85.0
        val increasingWithDarkPole = declRad < 0.0

        fun buildAltitudeBandPolygon(altDeg: Double): FeatureCollection {
            val targetSinAlt = sin(altDeg * PI / 180.0)
            val curvePts = ArrayList<Point>(124)
            for (lonDeg in -180..180 step 3) {
                val cosH = cos((lonDeg - subsolarLon) * PI / 180.0)
                // Solar sin(alt) at northernmost and southernmost points
                val sinNorth = sin(84.8 * PI / 180.0) * sinDecl + cos(84.8 * PI / 180.0) * cosDecl * cosH
                val sinSouth = sin(-84.8 * PI / 180.0) * sinDecl + cos(-84.8 * PI / 180.0) * cosDecl * cosH

                val latDeg = when {
                    sinNorth <= targetSinAlt && sinSouth <= targetSinAlt -> if (increasingWithDarkPole) -84.8 else 84.8
                    sinNorth >= targetSinAlt && sinSouth >= targetSinAlt -> if (increasingWithDarkPole) 84.8 else -84.8
                    else -> {
                        var lo = -84.8
                        var hi = 84.8
                        val northIsBrighter = sinNorth > sinSouth
                        repeat(12) {
                            val mid = (lo + hi) * 0.5
                            val mRad = mid * PI / 180.0
                            val sMid = sin(mRad) * sinDecl + cos(mRad) * cosDecl * cosH
                            if (northIsBrighter) {
                                if (sMid > targetSinAlt) hi = mid else lo = mid
                            } else {
                                if (sMid > targetSinAlt) lo = mid else hi = mid
                            }
                        }
                        (lo + hi) * 0.5
                    }
                }
                curvePts.add(Point.fromLngLat(lonDeg.toDouble(), latDeg))
            }
            val ring = ArrayList<Point>(curvePts.size + 4)
            ring.addAll(curvePts)
            ring.add(Point.fromLngLat(180.0, darkPoleLat))
            ring.add(Point.fromLngLat(-180.0, darkPoleLat))
            ring.add(curvePts.first())
            return FeatureCollection.fromFeatures(listOf(Feature.fromGeometry(Polygon.fromLngLats(listOf(ring)))))
        }

        // Overlapping soft gradient bands from subtle golden-blue dusk/dawn fade into deep night
        val bandSpecs = listOf(
            Triple("band_0", 2.0, "#1E293B" to 0.06f),
            Triple("band_1", -2.5, "#152036" to 0.08f),
            Triple("band_2", -6.5, "#0F192E" to 0.10f),
            Triple("band_3", -11.5, "#0B1325" to 0.12f),
            Triple("band_4", -17.0, "#070E1C" to 0.15f)
        )
        val bands = bandSpecs.map { (suffix, altDeg, stylePair) ->
            NightTwilightBand(
                idSuffix = suffix,
                colorHex = stylePair.first,
                opacity = stylePair.second,
                polygon = buildAltitudeBandPolygon(altDeg)
            )
        }

        return NightBoundaryResult(
            shadePolygon = bands.last().polygon,
            terminatorLine = FeatureCollection.fromFeatures(emptyList()),
            twilightBands = bands
        )
    }

    /**
     * Builds an adaptive lat/lon coordinate graticule around the current viewport center
     * with clean major/minor step intervals matched to zoom.
     */
    fun buildCoordinateGrid(
        centerLat: Double,
        centerLon: Double,
        zoom: Double
    ): CoordinateGridResult {
        val stepDeg = when {
            zoom < 3.0 -> 20.0
            zoom < 4.5 -> 10.0
            zoom < 6.5 -> 5.0
            zoom < 8.5 -> 2.0
            zoom < 10.5 -> 1.0
            zoom < 12.5 -> 0.5
            else -> 0.1
        }
        val halfSpanLat = when {
            zoom < 3.0 -> 82.0
            zoom < 4.5 -> 55.0
            zoom < 6.5 -> 28.0
            zoom < 8.5 -> 12.0
            zoom < 10.5 -> 5.5
            zoom < 12.5 -> 2.2
            else -> 0.7
        }
        val cosLat = cos(centerLat.coerceIn(-75.0, 75.0) * PI / 180.0).coerceAtLeast(0.25)
        val halfSpanLon = (halfSpanLat / cosLat).coerceIn(stepDeg * 2.0, 179.0)

        val minLat = (centerLat - halfSpanLat).coerceAtLeast(-84.0)
        val maxLat = (centerLat + halfSpanLat).coerceAtMost(84.0)
        val minLon = centerLon - halfSpanLon
        val maxLon = centerLon + halfSpanLon

        val lineFeatures = ArrayList<Feature>(64)
        val labelFeatures = ArrayList<Feature>(48)

        val startLatIdx = floor(minLat / stepDeg).toInt()
        val endLatIdx = floor(maxLat / stepDeg).toInt() + 1
        val clampedMinLon = minLon.coerceIn(-180.0, 180.0)
        val clampedMaxLon = maxLon.coerceIn(-180.0, 180.0)
        val labelLonAnchor = centerLon.coerceIn(-178.0, 178.0)
        val labelLatAnchor = centerLat.coerceIn(-82.0, 82.0)

        for (i in startLatIdx..endLatIdx) {
            val lat = (i * stepDeg).coerceIn(-84.0, 84.0)
            if (lat < minLat || lat > maxLat) continue
            val pts = if (maxLon - minLon >= 350.0) {
                listOf(
                    Point.fromLngLat(-180.0, lat),
                    Point.fromLngLat(0.0, lat),
                    Point.fromLngLat(180.0, lat)
                )
            } else {
                listOf(
                    Point.fromLngLat(clampedMinLon, lat),
                    Point.fromLngLat(clampedMaxLon, lat)
                )
            }
            lineFeatures.add(Feature.fromGeometry(LineString.fromLngLats(pts)))
            labelFeatures.add(
                Feature.fromGeometry(Point.fromLngLat(labelLonAnchor, lat)).apply {
                    addStringProperty("label", formatGridDeg(lat, isLat = true, step = stepDeg))
                }
            )
        }

        val startLonIdx = floor(minLon / stepDeg).toInt()
        val endLonIdx = floor(maxLon / stepDeg).toInt() + 1
        for (i in startLonIdx..endLonIdx) {
            var lon = i * stepDeg
            if (lon < minLon || lon > maxLon) continue
            while (lon > 180.0) lon -= 360.0
            while (lon < -180.0) lon += 360.0
            val pts = listOf(
                Point.fromLngLat(lon, minLat),
                Point.fromLngLat(lon, maxLat)
            )
            lineFeatures.add(Feature.fromGeometry(LineString.fromLngLats(pts)))
            labelFeatures.add(
                Feature.fromGeometry(Point.fromLngLat(lon, labelLatAnchor)).apply {
                    addStringProperty("label", formatGridDeg(lon, isLat = false, step = stepDeg))
                }
            )
        }

        return CoordinateGridResult(
            lines = FeatureCollection.fromFeatures(lineFeatures),
            labels = FeatureCollection.fromFeatures(labelFeatures)
        )
    }

    private fun formatGridDeg(deg: Double, isLat: Boolean, step: Double): String {
        val dir = if (isLat) {
            if (deg >= 0.0) "N" else "S"
        } else {
            if (deg >= 0.0) "E" else "W"
        }
        val mag = abs(deg)
        return if (step < 1.0) {
            "${"%.1f".format(Locale.US, mag)}°$dir"
        } else {
            "${mag.toInt()}°$dir"
        }
    }
}
