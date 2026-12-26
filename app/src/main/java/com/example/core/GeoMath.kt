package com.example.core

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.db.FieldPinEntity
import com.example.data.db.FieldTrackEntity
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class TrackPoint(
    val lat: Double,
    val lon: Double,
    val eleM: Double = 0.0,
    val hasEle: Boolean = false,
    val timeMs: Long = System.currentTimeMillis()
) {
    companion object {
        fun serializeList(points: List<TrackPoint>): String {
            if (points.isEmpty()) return "[]"
            val arr = JSONArray()
            for (pt in points) {
                arr.put(
                    JSONObject()
                        .put("lat", pt.lat)
                        .put("lon", pt.lon)
                        .put("ele", pt.eleM)
                        .put("he", pt.hasEle)
                        .put("t", pt.timeMs)
                )
            }
            return arr.toString()
        }

        fun deserializeList(raw: String): List<TrackPoint> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                val out = ArrayList<TrackPoint>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    out.add(
                        TrackPoint(
                            lat = obj.optDouble("lat", 0.0),
                            lon = obj.optDouble("lon", 0.0),
                            eleM = obj.optDouble("ele", 0.0),
                            hasEle = obj.optBoolean("he", false),
                            timeMs = obj.optLong("t", 0L)
                        )
                    )
                }
                out
            }.getOrDefault(emptyList())
        }
    }
}

enum class MeasurementUnit(
    val prefValue: String,
    val label: String,
    val shortDesc: String
) {
    METRIC("METRIC", "Metric", "km & m"),
    IMPERIAL("IMPERIAL", "Imperial", "mi & ft");

    companion object {
        fun fromPref(raw: String?): MeasurementUnit =
            entries.firstOrNull { it.prefValue.equals(raw, ignoreCase = true) } ?: METRIC
    }
}

object GeoMath {
    private const val EARTH_RADIUS_KM = 6371.0088
    private const val AVG_STRIDE_METERS = 0.76
    private const val HIKE_SPEED_KMH = 4.0
    private const val KM_TO_MILES = 0.62137119
    private const val METERS_TO_FEET = 3.2808399

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_KM * c
    }

    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(rLat2)
        val x = cos(rLat1) * sin(rLat2) - sin(rLat1) * cos(rLat2) * cos(dLon)
        val brng = Math.toDegrees(atan2(y, x))
        return (brng + 360.0) % 360.0
    }

    fun cardinal(degrees: Double): String {
        val dirs = listOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
        val idx = (((degrees + 11.25) % 360.0) / 22.5).toInt().coerceIn(0, 15)
        return dirs[idx]
    }

    fun formatCoord(lat: Double, lon: Double): String {
        val ns = if (lat >= 0) "N" else "S"
        val ew = if (lon >= 0) "E" else "W"
        return String.format(Locale.US, "%.4f°%s  %.4f°%s", kotlin.math.abs(lat), ns, kotlin.math.abs(lon), ew)
    }

    fun computeTrackDistanceKm(points: List<TrackPoint>): Double {
        if (points.size < 2) return 0.0
        var sum = 0.0
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            sum += haversineKm(prev.lat, prev.lon, cur.lat, cur.lon)
        }
        return sum
    }

    fun computeElevationGainM(points: List<TrackPoint>): Int {
        var gain = 0.0
        var prevEle: Double? = null
        for (pt in points) {
            if (!pt.hasEle) continue
            val prev = prevEle
            if (prev != null) {
                val diff = pt.eleM - prev
                // Ignore < 2 m GPS altitude jitter
                if (diff >= 2.0) gain += diff
            }
            prevEle = pt.eleM
        }
        return gain.roundToInt()
    }

    fun estimateSteps(distanceKm: Double): Int {
        if (distanceKm <= 0.0) return 0
        return ((distanceKm * 1000.0) / AVG_STRIDE_METERS).roundToInt()
    }

    fun estimateWalkMinutes(distanceKm: Double): Int {
        if (distanceKm <= 0.0) return 0
        return ((distanceKm / HIKE_SPEED_KMH) * 60.0).roundToInt().coerceAtLeast(1)
    }

    /**
     * Estimates direct travel duration in seconds for a given travel profile when no road graph path is available.
     */
    fun estimateDirectDurationSec(distanceKm: Double, profile: RouteProfile): Long {
        if (distanceKm <= 0.0) return 0L
        val kmh = when (profile) {
            RouteProfile.DRIVE -> if (distanceKm < 30.0) 45.0 else 75.0
            RouteProfile.BIKE -> 16.0
            RouteProfile.WALK -> HIKE_SPEED_KMH
        }
        return ((distanceKm / kmh) * 3600.0).toLong().coerceAtLeast(60L)
    }

    /**
     * Estimates commercial flight time along a great-circle distance (cruising speed + airport buffer).
     */
    fun estimateFlightDurationSec(distanceKm: Double): Long {
        if (distanceKm <= 0.0) return 0L
        return if (distanceKm < 250.0) {
            ((distanceKm / 280.0) * 3600.0 + 900.0).toLong()
        } else {
            ((distanceKm / 830.0) * 3600.0 + 2700.0).toLong()
        }
    }

    /**
     * Estimates ocean/vessel transit time at ~12 knots (~22.2 km/h).
     */
    fun estimateSeaDurationSec(distanceKm: Double): Long {
        if (distanceKm <= 0.0) return 0L
        return ((distanceKm / 22.2) * 3600.0).toLong().coerceAtLeast(60L)
    }

    /**
     * Formats duration cleanly across minutes, hours, and days (e.g. "~42m", "~10h 21m", "~15d 2h").
     */
    fun formatCompactDuration(durationSec: Long): String {
        val totalMin = ((durationSec + 30L) / 60L).coerceAtLeast(1L)
        return when {
            totalMin < 60L -> "~${totalMin}m"
            totalMin < 1440L -> {
                val h = totalMin / 60L
                val m = totalMin % 60L
                if (m == 0L) "~${h}h" else "~${h}h ${m}m"
            }
            else -> {
                val d = totalMin / 1440L
                val h = (totalMin % 1440L) / 60L
                if (h == 0L) "~${d}d" else "~${d}d ${h}h"
            }
        }
    }

    /**
     * Computes the spherical great-circle midpoint between two coordinates.
     */
    fun greatCircleMidpoint(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Pair<Double, Double> {
        val p1 = Math.toRadians(lat1)
        val l1 = Math.toRadians(lon1)
        val p2 = Math.toRadians(lat2)
        val dL = Math.toRadians(lon2 - lon1)
        val bx = cos(p2) * cos(dL)
        val by = cos(p2) * sin(dL)
        val midLat = atan2(sin(p1) + sin(p2), sqrt((cos(p1) + bx) * (cos(p1) + bx) + by * by))
        val midLon = l1 + atan2(by, cos(p1) + bx)
        var degLon = Math.toDegrees(midLon)
        while (degLon > 180.0) degLon -= 360.0
        while (degLon < -180.0) degLon += 360.0
        return Math.toDegrees(midLat) to degLon
    }

    /**
     * Generates smooth great-circle (spherical SLERP) polyline segments between two coordinates,
     * splitting cleanly at the ±180° antimeridian so Pacific crossings never zig-zag across the globe.
     * Returns a list of segments, each a list of (lat, lon) pairs.
     */
    fun greatCircleSegments(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
        maxSegmentDeg: Double = 2.0
    ): List<List<Pair<Double, Double>>> {
        val rLat1 = Math.toRadians(lat1)
        val rLon1 = Math.toRadians(lon1)
        val rLat2 = Math.toRadians(lat2)
        val rLon2 = Math.toRadians(lon2)

        val x1 = cos(rLat1) * cos(rLon1)
        val y1 = cos(rLat1) * sin(rLon1)
        val z1 = sin(rLat1)

        val x2 = cos(rLat2) * cos(rLon2)
        val y2 = cos(rLat2) * sin(rLon2)
        val z2 = sin(rLat2)

        val dot = (x1 * x2 + y1 * y2 + z1 * z2).coerceIn(-1.0, 1.0)
        val angularDist = kotlin.math.acos(dot)
        if (angularDist < 1e-6) {
            return listOf(listOf(lat1 to lon1, lat2 to lon2))
        }

        val totalDeg = Math.toDegrees(angularDist)
        val steps = (totalDeg / maxSegmentDeg).roundToInt().coerceIn(8, 128)
        val sinTotal = sin(angularDist)

        val sampled = ArrayList<Pair<Double, Double>>(steps + 1)
        for (i in 0..steps) {
            val f = i.toDouble() / steps.toDouble()
            val a = sin((1.0 - f) * angularDist) / sinTotal
            val b = sin(f * angularDist) / sinTotal
            val x = a * x1 + b * x2
            val y = a * y1 + b * y2
            val z = a * z1 + b * z2
            val lat = Math.toDegrees(atan2(z, sqrt(x * x + y * y)))
            val lon = Math.toDegrees(atan2(y, x))
            sampled.add(lat to lon)
        }

        // Split cleanly at the ±180° antimeridian by interpolating the crossing latitude
        val segments = ArrayList<MutableList<Pair<Double, Double>>>()
        var current = mutableListOf(sampled.first())
        segments.add(current)

        for (i in 1 until sampled.size) {
            val (prevLat, prevLon) = sampled[i - 1]
            val (curLat, curLon) = sampled[i]
            val diffLon = curLon - prevLon
            if (kotlin.math.abs(diffLon) > 180.0) {
                // Compute fraction along unwrapped step to reach ±180°
                val unwrappedCur = if (diffLon > 0) curLon - 360.0 else curLon + 360.0
                val targetEdge = if (diffLon > 0) -180.0 else 180.0
                val t = ((targetEdge - prevLon) / (unwrappedCur - prevLon)).coerceIn(0.0, 1.0)
                val crossLat = prevLat + (curLat - prevLat) * t
                current.add(crossLat to targetEdge)

                val oppositeEdge = -targetEdge
                current = mutableListOf(crossLat to oppositeEdge, curLat to curLon)
                segments.add(current)
            } else {
                current.add(curLat to curLon)
            }
        }
        return segments.filter { it.size >= 2 }
    }

    fun formatDistance(distanceKm: Double, unit: MeasurementUnit = MeasurementUnit.METRIC): String =
        when (unit) {
            MeasurementUnit.METRIC ->
                if (distanceKm < 1.0) String.format(Locale.US, "%.0f m", distanceKm * 1000.0)
                else String.format(Locale.US, "%.2f km", distanceKm)
            MeasurementUnit.IMPERIAL -> {
                val miles = distanceKm * KM_TO_MILES
                if (miles < 0.2) String.format(Locale.US, "%.0f ft", distanceKm * 1000.0 * METERS_TO_FEET)
                else String.format(Locale.US, "%.2f mi", miles)
            }
        }

    fun formatElevation(elevationM: Int, unit: MeasurementUnit = MeasurementUnit.METRIC): String =
        when (unit) {
            MeasurementUnit.METRIC -> "$elevationM m"
            MeasurementUnit.IMPERIAL -> "${(elevationM * METERS_TO_FEET).roundToInt()} ft"
        }

    fun formatSteps(steps: Int): String =
        NumberFormat.getIntegerInstance(Locale.US).format(steps)

    fun formatDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hrs = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return if (hrs > 0) String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        else String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    private fun escapeXml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    fun exportGpx(pins: List<FieldPinEntity>): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<gpx version="1.1" creator="Campo Libre">""")
        for (pin in pins) {
            appendLine("""  <wpt lat="${pin.latitude}" lon="${pin.longitude}">""")
            if (pin.elevationM != 0) appendLine("""    <ele>${pin.elevationM}</ele>""")
            appendLine("""    <name>${escapeXml(pin.name)}</name>""")
            appendLine("""    <desc>${escapeXml(pin.notes)}</desc>""")
            appendLine("""    <type>${escapeXml(pin.category)}</type>""")
            appendLine("""  </wpt>""")
        }
        appendLine("""</gpx>""")
    }

    fun exportTrackGpx(track: FieldTrackEntity, pins: List<FieldPinEntity> = emptyList()): String {
        val points = TrackPoint.deserializeList(track.pointsJson)
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<gpx version="1.1" creator="Campo Libre">""")
            for (pin in pins) {
                appendLine("""  <wpt lat="${pin.latitude}" lon="${pin.longitude}">""")
                if (pin.elevationM != 0) appendLine("""    <ele>${pin.elevationM}</ele>""")
                appendLine("""    <name>${escapeXml(pin.name)}</name>""")
                appendLine("""    <type>${escapeXml(pin.category)}</type>""")
                appendLine("""  </wpt>""")
            }
            appendLine("""  <trk>""")
            appendLine("""    <name>${escapeXml(track.name)}</name>""")
            appendLine("""    <trkseg>""")
            for (pt in points) {
                appendLine("""      <trkpt lat="${pt.lat}" lon="${pt.lon}">""")
                if (pt.hasEle) appendLine("""        <ele>${String.format(Locale.US, "%.1f", pt.eleM)}</ele>""")
                if (pt.timeMs > 0L) appendLine("""        <time>${iso.format(Date(pt.timeMs))}</time>""")
                appendLine("""      </trkpt>""")
            }
            appendLine("""    </trkseg>""")
            appendLine("""  </trk>""")
            appendLine("""</gpx>""")
        }
    }

    /**
     * Writes a GPX 1.1 file into cacheDir/shared_tracks/ and launches the Android Share Sheet,
     * which natively exposes Bluetooth, Quick Share (Wi-Fi Direct), and other offline transfer tools.
     */
    fun shareGpxFile(context: Context, title: String, gpxXml: String): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "shared_tracks").apply { mkdirs() }
        val safeName = title
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9._-]+"), "_")
            .trim('_')
            .take(48)
            .ifBlank { "nomad_track" }
        val file = File(dir, "$safeName.gpx")
        file.writeText(gpxXml, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/gpx+xml"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$title (.gpx)")
            putExtra(Intent.EXTRA_TEXT, "Campo Libre GPS track: $title")
            clipData = ClipData.newUri(context.contentResolver, title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share track via Bluetooth or Wi-Fi")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    /**
     * Serializes all pins (with custom emoji/icon/color metadata) and tracks into a portable NOMAD JSON backup.
     */
    fun exportBackupJson(pins: List<FieldPinEntity>, tracks: List<FieldTrackEntity>): String {
        val root = JSONObject()
        root.put("format", "nomad_map_backup")
        root.put("version", 1)
        root.put("exportedAtMs", System.currentTimeMillis())

        val pinArr = JSONArray()
        for (pin in pins) {
            pinArr.put(
                JSONObject()
                    .put("name", pin.name)
                    .put("category", pin.category)
                    .put("latitude", pin.latitude)
                    .put("longitude", pin.longitude)
                    .put("elevationM", pin.elevationM)
                    .put("notes", pin.notes)
                    .put("markerGlyph", pin.markerGlyph)
                    .put("markerColor", pin.markerColor)
                    .put("createdAtMs", pin.createdAtMs)
            )
        }
        root.put("pins", pinArr)

        val trkArr = JSONArray()
        for (trk in tracks) {
            trkArr.put(
                JSONObject()
                    .put("name", trk.name)
                    .put("pointsJson", trk.pointsJson)
                    .put("pointCount", trk.pointCount)
                    .put("distanceKm", trk.distanceKm)
                    .put("elevationGainM", trk.elevationGainM)
                    .put("durationSec", trk.durationSec)
                    .put("startedAtMs", trk.startedAtMs)
                    .put("finishedAtMs", trk.finishedAtMs)
            )
        }
        root.put("tracks", trkArr)
        return root.toString(2)
    }

    /**
     * Parses either a NOMAD JSON map backup or a standard GPX 1.1 file (<wpt> + <trk>/<trkpt>).
     */
    fun importBackupOrGpx(raw: String): Result<Pair<List<FieldPinEntity>, List<FieldTrackEntity>>> = runCatching {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) {
            val root = JSONObject(trimmed)
            val pins = mutableListOf<FieldPinEntity>()
            val pinArr = root.optJSONArray("pins") ?: JSONArray()
            for (i in 0 until pinArr.length()) {
                val obj = pinArr.optJSONObject(i) ?: continue
                val lat = obj.optDouble("latitude", Double.NaN)
                val lon = obj.optDouble("longitude", Double.NaN)
                if (lat.isNaN() || lon.isNaN()) continue
                pins.add(
                    FieldPinEntity(
                        name = obj.optString("name", "Imported Pin").ifBlank { "Imported Pin" },
                        category = obj.optString("category", "BASECAMP").ifBlank { "BASECAMP" },
                        latitude = lat.coerceIn(-90.0, 90.0),
                        longitude = lon.coerceIn(-180.0, 180.0),
                        elevationM = obj.optInt("elevationM", 0),
                        notes = obj.optString("notes", ""),
                        markerGlyph = obj.optString("markerGlyph", ""),
                        markerColor = obj.optString("markerColor", PinMarkerHelper.DEFAULT_COLOR).ifBlank { PinMarkerHelper.DEFAULT_COLOR },
                        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                    )
                )
            }

            val tracks = mutableListOf<FieldTrackEntity>()
            val trkArr = root.optJSONArray("tracks") ?: JSONArray()
            for (i in 0 until trkArr.length()) {
                val obj = trkArr.optJSONObject(i) ?: continue
                val pointsJson = obj.optString("pointsJson", "[]")
                val pts = TrackPoint.deserializeList(pointsJson)
                if (pts.size < 2) continue
                tracks.add(
                    FieldTrackEntity(
                        name = obj.optString("name", "Imported Track").ifBlank { "Imported Track" },
                        pointsJson = TrackPoint.serializeList(pts),
                        pointCount = pts.size,
                        distanceKm = obj.optDouble("distanceKm", computeTrackDistanceKm(pts)),
                        elevationGainM = obj.optInt("elevationGainM", computeElevationGainM(pts)),
                        durationSec = obj.optLong("durationSec", 0L),
                        startedAtMs = obj.optLong("startedAtMs", pts.firstOrNull()?.timeMs ?: System.currentTimeMillis()),
                        finishedAtMs = obj.optLong("finishedAtMs", pts.lastOrNull()?.timeMs ?: System.currentTimeMillis())
                    )
                )
            }
            pins to tracks
        } else {
            parseGpx(trimmed)
        }
    }

    private fun parseGpx(xml: String): Pair<List<FieldPinEntity>, List<FieldTrackEntity>> {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        val pins = mutableListOf<FieldPinEntity>()
        val tracks = mutableListOf<FieldTrackEntity>()

        var inWpt = false
        var inTrk = false
        var inTrkPt = false
        var currentTag = ""

        var wptLat = 0.0
        var wptLon = 0.0
        var wptEle = 0
        var wptName = ""
        var wptDesc = ""
        var wptType = "BASECAMP"

        var trkName = ""
        val trkPts = mutableListOf<TrackPoint>()
        var ptLat = 0.0
        var ptLon = 0.0
        var ptEle = 0.0
        var ptHasEle = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.US)
                    currentTag = tag
                    when (tag) {
                        "wpt" -> {
                            inWpt = true
                            wptLat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull() ?: 0.0
                            wptLon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull() ?: 0.0
                            wptEle = 0
                            wptName = ""
                            wptDesc = ""
                            wptType = "BASECAMP"
                        }
                        "trk" -> {
                            inTrk = true
                            trkName = ""
                            trkPts.clear()
                        }
                        "trkpt" -> {
                            inTrkPt = true
                            ptLat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull() ?: 0.0
                            ptLon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull() ?: 0.0
                            ptEle = 0.0
                            ptHasEle = false
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        when {
                            inWpt && currentTag == "name" -> wptName = text
                            inWpt && (currentTag == "desc" || currentTag == "cmt") -> wptDesc = text
                            inWpt && currentTag == "type" -> wptType = text.uppercase(Locale.US)
                            inWpt && currentTag == "ele" -> wptEle = text.toDoubleOrNull()?.roundToInt() ?: 0
                            inTrkPt && currentTag == "ele" -> {
                                val e = text.toDoubleOrNull()
                                if (e != null) {
                                    ptEle = e
                                    ptHasEle = true
                                }
                            }
                            inTrk && !inTrkPt && currentTag == "name" -> trkName = text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty().lowercase(Locale.US)
                    when (tag) {
                        "wpt" -> {
                            if (inWpt) {
                                pins.add(
                                    FieldPinEntity(
                                        name = wptName.ifBlank { "GPX Pin" },
                                        category = wptType.ifBlank { "BASECAMP" },
                                        latitude = wptLat.coerceIn(-90.0, 90.0),
                                        longitude = wptLon.coerceIn(-180.0, 180.0),
                                        elevationM = wptEle,
                                        notes = wptDesc
                                    )
                                )
                            }
                            inWpt = false
                        }
                        "trkpt" -> {
                            if (inTrkPt) {
                                trkPts.add(TrackPoint(lat = ptLat, lon = ptLon, eleM = ptEle, hasEle = ptHasEle))
                            }
                            inTrkPt = false
                        }
                        "trk" -> {
                            if (inTrk && trkPts.size >= 2) {
                                val snapshot = trkPts.toList()
                                tracks.add(
                                    FieldTrackEntity(
                                        name = trkName.ifBlank { "GPX Track" },
                                        pointsJson = TrackPoint.serializeList(snapshot),
                                        pointCount = snapshot.size,
                                        distanceKm = computeTrackDistanceKm(snapshot),
                                        elevationGainM = computeElevationGainM(snapshot)
                                    )
                                )
                            }
                            inTrk = false
                        }
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return pins to tracks
    }

    fun exportAllGpx(pins: List<FieldPinEntity>, tracks: List<FieldTrackEntity>): String {
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<gpx version="1.1" creator="Campo Libre">""")
            for (pin in pins) {
                appendLine("""  <wpt lat="${pin.latitude}" lon="${pin.longitude}">""")
                if (pin.elevationM != 0) appendLine("""    <ele>${pin.elevationM}</ele>""")
                appendLine("""    <name>${escapeXml(pin.name)}</name>""")
                if (pin.notes.isNotBlank()) appendLine("""    <desc>${escapeXml(pin.notes)}</desc>""")
                appendLine("""    <type>${escapeXml(pin.category)}</type>""")
                appendLine("""  </wpt>""")
            }
            for (track in tracks) {
                val points = TrackPoint.deserializeList(track.pointsJson)
                if (points.size < 2) continue
                appendLine("""  <trk>""")
                appendLine("""    <name>${escapeXml(track.name)}</name>""")
                appendLine("""    <trkseg>""")
                for (pt in points) {
                    appendLine("""      <trkpt lat="${pt.lat}" lon="${pt.lon}">""")
                    if (pt.hasEle) appendLine("""        <ele>${String.format(Locale.US, "%.1f", pt.eleM)}</ele>""")
                    if (pt.timeMs > 0L) appendLine("""        <time>${iso.format(Date(pt.timeMs))}</time>""")
                    appendLine("""      </trkpt>""")
                }
                appendLine("""    </trkseg>""")
                appendLine("""  </trk>""")
            }
            appendLine("""</gpx>""")
        }
    }

    fun shareBackupFile(
        context: Context,
        fileName: String,
        content: String,
        mimeType: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "shared_tracks").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            clipData = ClipData.newUri(context.contentResolver, fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle)
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}

