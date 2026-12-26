package com.example.core

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class UtmCoordinate(
    val zone: Int,
    val band: Char,
    val hemisphere: Char,
    val easting: Double,
    val northing: Double
) {
    fun format(): String =
        "$zone$band ${easting.roundToInt()}m E ${northing.roundToInt()}m N"
}

/**
 * Pure-Kotlin WGS84 offline coordinate conversion (DD <-> DMS <-> UTM <-> MGRS),
 * barometric pressure altitude math, and emergency field unit conversions.
 */
object FieldToolkitMath {

    private const val WGS84_A = 6378137.0
    private const val WGS84_E2 = 0.0066943799901413165
    private const val WGS84_EP2 = WGS84_E2 / (1.0 - WGS84_E2)
    private const val UTM_K0 = 0.9996
    private const val MGRS_BANDS = "CDEFGHJKLMNPQRSTUVWX"
    private const val SET_COLS = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val SET_ROWS_ODD = "ABCDEFGHJKLMNPQRSTUV"
    private const val SET_ROWS_EVEN = "FGHJKLMNPQRSTUVABCDE"

    fun formatDecimalDegrees(lat: Double, lon: Double): String =
        String.format(Locale.US, "%.6f, %.6f", lat, lon)

    fun parseDecimalDegrees(input: String): Pair<Double, Double>? {
        val nums = Regex("""-?\d+(?:\.\d+)?""").findAll(input.trim()).mapNotNull {
            it.value.toDoubleOrNull()
        }.toList()
        if (nums.size < 2) return null
        val lat = nums[0]
        val lon = nums[1]
        if (lat !in -80.0..84.0 || lon !in -180.0..180.0) return null
        return lat to lon
    }

    fun formatDms(lat: Double, lon: Double): String {
        fun part(value: Double, pos: Char, neg: Char): String {
            val hemi = if (value >= 0) pos else neg
            val absVal = abs(value)
            val deg = floor(absVal).toInt()
            val minFull = (absVal - deg) * 60.0
            val min = floor(minFull).toInt()
            val sec = (minFull - min) * 60.0
            return String.format(Locale.US, "%d°%02d'%05.2f\"%c", deg, min, sec, hemi)
        }
        return "${part(lat, 'N', 'S')} ${part(lon, 'E', 'W')}"
    }

    fun parseDms(input: String): Pair<Double, Double>? {
        // Accepts formats like: 45°22'24.6"N 121°41'45.2"W or 45 22 24.6 N, 121 41 45.2 W
        val pattern = Regex("""(\d+(?:\.\d+)?)\D+(\d+(?:\.\d+)?)?\D*(\d+(?:\.\d+)?)?\s*([NSEW])""", RegexOption.IGNORE_CASE)
        val matches = pattern.findAll(input.trim()).toList()
        if (matches.size != 2) return null
        fun decode(m: MatchResult): Double {
            val d = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val min = m.groupValues[2].toDoubleOrNull() ?: 0.0
            val sec = m.groupValues[3].toDoubleOrNull() ?: 0.0
            val dir = m.groupValues[4].uppercase(Locale.US)
            val v = d + min / 60.0 + sec / 3600.0
            return if (dir == "S" || dir == "W") -v else v
        }
        val a = decode(matches[0])
        val b = decode(matches[1])
        val firstDir = matches[0].groupValues[4].uppercase(Locale.US)
        val (lat, lon) = if (firstDir in listOf("N", "S")) a to b else b to a
        if (lat !in -80.0..84.0 || lon !in -180.0..180.0) return null
        return lat to lon
    }

    fun toUtm(lat: Double, lon: Double): UtmCoordinate {
        val clampedLat = lat.coerceIn(-80.0, 84.0)
        val zone = (((lon + 180.0) / 6.0).toInt() + 1).coerceIn(1, 60)
        val latRad = clampedLat * PI / 180.0
        val lonRad = lon * PI / 180.0
        val lonOrigin = ((zone - 1) * 6 - 180 + 3) * PI / 180.0

        val n = WGS84_A / sqrt(1.0 - WGS84_E2 * sin(latRad).pow(2))
        val t = tan(latRad).pow(2)
        val c = WGS84_EP2 * cos(latRad).pow(2)
        val a = cos(latRad) * (lonRad - lonOrigin)

        val e4 = WGS84_E2 * WGS84_E2
        val e6 = e4 * WGS84_E2
        val m = WGS84_A * (
            (1.0 - WGS84_E2 / 4.0 - 3.0 * e4 / 64.0 - 5.0 * e6 / 256.0) * latRad -
                (3.0 * WGS84_E2 / 8.0 + 3.0 * e4 / 32.0 + 45.0 * e6 / 1024.0) * sin(2.0 * latRad) +
                (15.0 * e4 / 256.0 + 45.0 * e6 / 1024.0) * sin(4.0 * latRad) -
                (35.0 * e6 / 3072.0) * sin(6.0 * latRad)
            )

        val easting = UTM_K0 * n * (
            a + (1.0 - t + c) * a.pow(3) / 6.0 +
                (5.0 - 18.0 * t + t * t + 72.0 * c - 58.0 * WGS84_EP2) * a.pow(5) / 120.0
            ) + 500000.0

        var northing = UTM_K0 * (
            m + n * tan(latRad) * (
                a * a / 2.0 +
                    (5.0 - t + 9.0 * c + 4.0 * c * c) * a.pow(4) / 24.0 +
                    (61.0 - 58.0 * t + t * t + 600.0 * c - 330.0 * WGS84_EP2) * a.pow(6) / 720.0
                )
            )
        if (clampedLat < 0.0) northing += 10_000_000.0

        val bandIdx = (((clampedLat + 80.0) / 8.0).toInt()).coerceIn(0, MGRS_BANDS.lastIndex)
        val band = MGRS_BANDS[bandIdx]
        val hemi = if (clampedLat >= 0.0) 'N' else 'S'
        return UtmCoordinate(zone, band, hemi, easting, northing)
    }

    fun utmToLatLon(zone: Int, northern: Boolean, easting: Double, northing: Double): Pair<Double, Double>? {
        if (zone !in 1..60) return null
        val x = easting - 500000.0
        val y = if (northern) northing else northing - 10_000_000.0
        val e1 = (1.0 - sqrt(1.0 - WGS84_E2)) / (1.0 + sqrt(1.0 - WGS84_E2))
        val m = y / UTM_K0
        val mu = m / (WGS84_A * (1.0 - WGS84_E2 / 4.0 - 3.0 * WGS84_E2 * WGS84_E2 / 64.0 - 5.0 * WGS84_E2.pow(3) / 256.0))
        val phi1Rad = mu +
            (3.0 * e1 / 2.0 - 27.0 * e1.pow(3) / 32.0) * sin(2.0 * mu) +
            (21.0 * e1.pow(2) / 16.0 - 55.0 * e1.pow(4) / 32.0) * sin(4.0 * mu) +
            (151.0 * e1.pow(3) / 96.0) * sin(6.0 * mu) +
            (1097.0 * e1.pow(4) / 512.0) * sin(8.0 * mu)

        val n1 = WGS84_A / sqrt(1.0 - WGS84_E2 * sin(phi1Rad).pow(2))
        val t1 = tan(phi1Rad).pow(2)
        val c1 = WGS84_EP2 * cos(phi1Rad).pow(2)
        val r1 = WGS84_A * (1.0 - WGS84_E2) / (1.0 - WGS84_E2 * sin(phi1Rad).pow(2)).pow(1.5)
        val d = x / (n1 * UTM_K0)

        val latRad = phi1Rad - (n1 * tan(phi1Rad) / r1) * (
            d * d / 2.0 -
                (5.0 + 3.0 * t1 + 10.0 * c1 - 4.0 * c1 * c1 - 9.0 * WGS84_EP2) * d.pow(4) / 24.0 +
                (61.0 + 90.0 * t1 + 298.0 * c1 + 45.0 * t1 * t1 - 252.0 * WGS84_EP2 - 3.0 * c1 * c1) * d.pow(6) / 720.0
            )
        val lonOrigin = ((zone - 1) * 6 - 180 + 3) * PI / 180.0
        val lonRad = lonOrigin + (
            d - (1.0 + 2.0 * t1 + c1) * d.pow(3) / 6.0 +
                (5.0 - 2.0 * c1 + 28.0 * t1 - 3.0 * c1 * c1 + 8.0 * WGS84_EP2 + 24.0 * t1 * t1) * d.pow(5) / 120.0
            ) / cos(phi1Rad)
        val lat = latRad * 180.0 / PI
        val lon = lonRad * 180.0 / PI
        if (lat !in -85.0..85.0 || lon !in -180.0..180.0) return null
        return lat to lon
    }

    fun parseUtm(input: String): Pair<Double, Double>? {
        val m = Regex("""^(\d{1,2})\s*([C-HJ-NP-X])\s+(\d+(?:\.\d+)?)\s*m?\s*E?\s+(\d+(?:\.\d+)?)\s*m?\s*N?$""", RegexOption.IGNORE_CASE)
            .find(input.trim()) ?: return null
        val zone = m.groupValues[1].toIntOrNull() ?: return null
        val band = m.groupValues[2].uppercase(Locale.US).first()
        val easting = m.groupValues[3].toDoubleOrNull() ?: return null
        val northing = m.groupValues[4].toDoubleOrNull() ?: return null
        val northern = band >= 'N'
        return utmToLatLon(zone, northern, easting, northing)
    }

    fun toMgrs(lat: Double, lon: Double): String {
        val utm = toUtm(lat, lon)
        val setNumber = ((utm.zone - 1) % 6) + 1
        val colOrigin = when (setNumber % 3) {
            1 -> 0
            2 -> 8
            else -> 16
        }
        val colIdx = ((floor(utm.easting / 100_000.0).toInt() - 1) + colOrigin) % SET_COLS.length
        val colChar = SET_COLS[colIdx]
        val rowSet = if (utm.zone % 2 == 1) SET_ROWS_ODD else SET_ROWS_EVEN
        val rowIdx = floor(utm.northing / 100_000.0).toInt() % rowSet.length
        val rowChar = rowSet[rowIdx]
        val e5 = (floor(utm.easting).toInt() % 100_000).coerceIn(0, 99_999)
        val n5 = (floor(utm.northing).toInt() % 100_000).coerceIn(0, 99_999)
        return String.format(Locale.US, "%d%c %c%c %05d %05d", utm.zone, utm.band, colChar, rowChar, e5, n5)
    }

    fun parseMgrs(input: String): Pair<Double, Double>? {
        val clean = input.trim().uppercase(Locale.US).replace(Regex("\\s+"), "")
        val m = Regex("""^(\d{1,2})([C-HJ-NP-X])([A-HJ-NP-Z])([A-HJ-NP-V])(\d+)$""").find(clean) ?: return null
        val zone = m.groupValues[1].toIntOrNull()?.takeIf { it in 1..60 } ?: return null
        val band = m.groupValues[2].first()
        val colLetter = m.groupValues[3].first()
        val rowLetter = m.groupValues[4].first()
        val digits = m.groupValues[5]
        if (digits.length % 2 != 0 || digits.length !in 2..10) return null
        val half = digits.length / 2
        val scale = 10.0.pow(5 - half)
        val eastGrid = digits.substring(0, half).toDouble() * scale + scale * 0.5
        val northGrid = digits.substring(half).toDouble() * scale + scale * 0.5

        val setNumber = ((zone - 1) % 6) + 1
        val colOrigin = when (setNumber % 3) {
            1 -> 0
            2 -> 8
            else -> 16
        }
        val rawColOffset = SET_COLS.indexOf(colLetter)
        if (rawColOffset < 0) return null
        val colNum = ((rawColOffset - colOrigin + 24) % 24) + 1
        if (colNum !in 1..8) return null
        val easting = colNum * 100_000.0 + eastGrid

        val rowSet = if (zone % 2 == 1) SET_ROWS_ODD else SET_ROWS_EVEN
        val rowOffset = rowSet.indexOf(rowLetter)
        if (rowOffset < 0) return null

        // Approximate northing at the bottom of the latitude band
        val bandIdx = MGRS_BANDS.indexOf(band)
        val bandBottomLat = -80.0 + bandIdx * 8.0
        val approxBandNorthing = toUtm(bandBottomLat.coerceIn(-80.0, 76.0), ((zone - 1) * 6 - 180 + 3).toDouble()).northing
        val cycleBase = floor(approxBandNorthing / 2_000_000.0) * 2_000_000.0
        var northing = cycleBase + rowOffset * 100_000.0 + northGrid
        if (northing < approxBandNorthing - 150_000.0) northing += 2_000_000.0

        return utmToLatLon(zone, band >= 'N', easting, northing)
    }

    /**
     * Standard ICAO barometric formula: altitude (m) from station pressure (hPa) & sea-level QNH (hPa).
     */
    fun barometricAltitudeMeters(pressureHpa: Double, qnhHpa: Double = 1013.25): Double {
        if (pressureHpa <= 0.0 || qnhHpa <= 0.0) return 0.0
        return 44330.0 * (1.0 - (pressureHpa / qnhHpa).pow(0.19029495))
    }

    fun seaLevelPressureFromKnownElevation(stationPressureHpa: Double, knownElevationM: Double): Double {
        if (stationPressureHpa <= 0.0) return 1013.25
        val denom = (1.0 - knownElevationM / 44330.0).coerceIn(0.1, 1.5)
        return stationPressureHpa / denom.pow(5.255)
    }

    /**
     * Standard emergency water disinfection dosing (EPA / Wilderness medicine baseline):
     * ~2 drops (0.1 mL) of unscented 6% household bleach per 1 Liter of clear water;
     * double dosage (4 drops/L) for cloudy water. Minimum 30 min wait (60 min cold/cloudy).
     */
    fun waterBleachDrops(liters: Double, concentrationPct: Int = 6, cloudy: Boolean = false): Int {
        if (liters <= 0.0) return 0
        val baseDropsPerLiter = if (concentrationPct >= 8) 1.5 else 2.0
        val mult = if (cloudy) 2.0 else 1.0
        return (liters * baseDropsPerLiter * mult).roundToInt().coerceAtLeast(1)
    }
}
