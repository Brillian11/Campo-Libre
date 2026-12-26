package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow

data class ParsedCoord(
    val latitude: Double,
    val longitude: Double,
    val formatted: String
)

data class PlaceBoundsHint(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double
)

data class OnlinePlaceHit(
    val displayName: String,
    val shortName: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val placeType: String? = null,
    val bounds: PlaceBoundsHint? = null,
    val recommendedZoom: Double = 17.0,
    val osmType: String? = null,
    val osmId: Long? = null
)

data class PlaceBorderResult(
    val featureCollectionJson: String,
    val bounds: PlaceBoundsHint? = null,
    val resolvedType: String? = null
)

data class TempSearchPin(
    val name: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val category: String? = null,
    val wikipediaTag: String? = null,
    val previewPhotoUrl: String? = null,
    val openingHours: String? = null,
    val phone: String? = null,
    val website: String? = null,
    val bounds: PlaceBoundsHint? = null,
    val recommendedZoom: Double = 17.0,
    val osmType: String? = null,
    val osmId: Long? = null
)

data class MapScaleBarSpec(
    val label: String,
    val widthDp: Float
)

data class RulerSegment(
    val index: Int,
    val distanceKm: Double,
    val midLat: Double,
    val midLon: Double
)

data class RulerMetrics(
    val segments: List<RulerSegment>,
    val totalDistanceKm: Double
)

object MapTools {

    private const val METERS_PER_PIXEL_ZOOM_0_EQUATOR = 156543.03392
    private const val METERS_TO_FEET = 3.2808399
    private const val FEET_PER_MILE = 5280.0

    /**
     * Returns true during local night hours (19:00–05:59), when Dark Map is recommended
     * for active track recording or navigation.
     */
    fun isNightTimeLocal(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Boolean =
        hourOfDay >= 19 || hourOfDay < 6

    /**
     * Parses decimal coordinates (`-7.2575, 112.7521`, `-7.2575 112.7521`),
     * signed cardinal decimal (`7.2575 S, 112.7521 E`), or DMS (`7°15'27"S 112°45'08"E`).
     */
    fun parseCoordinates(raw: String): ParsedCoord? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        // 1) Plain decimal pair: "-7.2575, 112.7521" or "-7.2575 112.7521"
        val decimalPair = Regex("""^(-?\d{1,3}(?:\.\d+)?)\s*[,;\s]\s*(-?\d{1,3}(?:\.\d+)?)$""")
        decimalPair.matchEntire(text)?.let { m ->
            val lat = m.groupValues[1].toDoubleOrNull() ?: return@let
            val lon = m.groupValues[2].toDoubleOrNull() ?: return@let
            if (lat in -90.0..90.0 && lon in -180.0..180.0) {
                return ParsedCoord(lat, lon, GeoMath.formatCoord(lat, lon))
            }
        }

        // 2) DMS or cardinal-suffixed decimal tokens (e.g., 7°15'27"S 112°45'08"E or 7.25S, 112.75E)
        val dmsRegex = Regex(
            """([NSEW])?\s*(\d{1,3})(?:[°d]\s*(\d{1,2}(?:\.\d+)?)(?:['′m]\s*(\d{1,2}(?:\.\d+)?)(?:["″s])?)?)?\s*([NSEW])?""",
            RegexOption.IGNORE_CASE
        )
        val parts = text.split(Regex("""[,;]\s*|\s+(?=(?:[NSEW]\s*)?\d{1,3}[°d])|\s+(?=\d{1,3}(?:\.\d+)?\s*[NSEW]\b)""", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (parts.size == 2) {
            fun parseOne(token: String): Pair<Double, Char?>? {
                val m = dmsRegex.matchEntire(token.trim()) ?: return null
                val hemiPre = m.groupValues[1].uppercase(Locale.US).firstOrNull()
                val hemiPost = m.groupValues[5].uppercase(Locale.US).firstOrNull()
                val hemi = hemiPre ?: hemiPost
                val deg = m.groupValues[2].toDoubleOrNull() ?: return null
                val min = m.groupValues[3].toDoubleOrNull() ?: 0.0
                val sec = m.groupValues[4].toDoubleOrNull() ?: 0.0
                if (min >= 60.0 || sec >= 60.0) return null
                var dec = deg + (min / 60.0) + (sec / 3600.0)
                if (hemi == 'S' || hemi == 'W') dec = -dec
                return dec to hemi
            }
            val a = parseOne(parts[0])
            val b = parseOne(parts[1])
            if (a != null && b != null) {
                val (valA, hemiA) = a
                val (valB, hemiB) = b
                // Support either order when hemispheres are explicitly specified
                val (lat, lon) = when {
                    hemiA in listOf('E', 'W') && hemiB in listOf('N', 'S') -> valB to valA
                    else -> valA to valB
                }
                val hasHint = hemiA != null || hemiB != null ||
                    text.contains('°') || text.contains('\'') || text.contains('"')
                if (hasHint && lat in -90.0..90.0 && lon in -180.0..180.0) {
                    return ParsedCoord(lat, lon, GeoMath.formatCoord(lat, lon))
                }
            }
        }
        return null
    }

    /**
     * Computes a human-round scale bar label and proportional pixel/dp width synced
     * to MapLibre zoom level, latitude, screen density, and user measurement unit.
     */
    fun computeScaleBar(
        zoom: Double,
        latitude: Double,
        unit: MeasurementUnit,
        density: Float,
        maxBarWidthDp: Float = 116f
    ): MapScaleBarSpec? {
        if (zoom.isNaN() || latitude.isNaN() || density <= 0f) return null
        val clampedLat = latitude.coerceIn(-85.0, 85.0)
        // MapLibre tile size is 512px internally (1 dp ≈ 1 logical point relative to 256px@2x ≈ 512/2).
        val metersPerDp = (METERS_PER_PIXEL_ZOOM_0_EQUATOR * cos(Math.toRadians(clampedLat))) /
            (2.0.pow(zoom.coerceIn(0.0, 22.0)))
        // Note: MapLibre uses 512px tiles at density=1.0, so 1 dp spans 2 * metersPerPixel(256) ≈ metersPerDp above divided by 2.
        // Adjust empirically: at zoom z, world width is 512 * 2^z dp (~0.5 factor vs 256px Web Mercator formula).
        val effectiveMetersPerDp = (metersPerDp / 2.0).coerceAtLeast(0.001)
        val maxMeters = effectiveMetersPerDp * maxBarWidthDp

        return when (unit) {
            MeasurementUnit.METRIC -> {
                val niceMeters = pickNiceStep(maxMeters)
                val barDp = (niceMeters / effectiveMetersPerDp).toFloat().coerceIn(36f, maxBarWidthDp)
                val label = if (niceMeters >= 1000.0) {
                    val km = niceMeters / 1000.0
                    if (km == km.toLong().toDouble()) "${km.toLong()} km" else String.format(Locale.US, "%.1f km", km)
                } else {
                    "${niceMeters.toLong()} m"
                }
                MapScaleBarSpec(label = label, widthDp = barDp)
            }
            MeasurementUnit.IMPERIAL -> {
                val maxFeet = maxMeters * METERS_TO_FEET
                val maxMiles = maxFeet / FEET_PER_MILE
                if (maxMiles >= 0.45) {
                    val niceMiles = pickNiceStep(maxMiles)
                    val meters = (niceMiles * FEET_PER_MILE) / METERS_TO_FEET
                    val barDp = (meters / effectiveMetersPerDp).toFloat().coerceIn(36f, maxBarWidthDp)
                    val label = if (niceMiles >= 1.0 && niceMiles == niceMiles.toLong().toDouble()) {
                        "${niceMiles.toLong()} mi"
                    } else {
                        String.format(Locale.US, "%.1f mi", niceMiles)
                    }
                    MapScaleBarSpec(label = label, widthDp = barDp)
                } else {
                    val niceFeet = pickNiceStep(maxFeet)
                    val meters = niceFeet / METERS_TO_FEET
                    val barDp = (meters / effectiveMetersPerDp).toFloat().coerceIn(36f, maxBarWidthDp)
                    MapScaleBarSpec(label = "${niceFeet.toLong()} ft", widthDp = barDp)
                }
            }
        }
    }

    private fun pickNiceStep(maxVal: Double): Double {
        if (maxVal <= 0.0) return 1.0
        val exponent = kotlin.math.floor(kotlin.math.log10(maxVal))
        val base = 10.0.pow(exponent)
        val fraction = maxVal / base
        val niceFraction = when {
            fraction >= 5.0 -> 5.0
            fraction >= 2.0 -> 2.0
            else -> 1.0
        }
        return niceFraction * base
    }

    fun computeRulerMetrics(points: List<Pair<Double, Double>>): RulerMetrics {
        if (points.size < 2) return RulerMetrics(emptyList(), 0.0)
        val segments = ArrayList<RulerSegment>(points.size - 1)
        var total = 0.0
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            val d = GeoMath.haversineKm(a.first, a.second, b.first, b.second)
            total += d
            segments.add(
                RulerSegment(
                    index = i,
                    distanceKm = d,
                    midLat = (a.first + b.first) / 2.0,
                    midLon = (a.second + b.second) / 2.0
                )
            )
        }
        return RulerMetrics(segments, total)
    }

    fun formatRulerLabel(distanceKm: Double, unit: MeasurementUnit): String =
        GeoMath.formatDistance(distanceKm, unit)

    fun isSamePoint(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Boolean =
        abs(aLat - bLat) < 1e-6 && abs(aLon - bLon) < 1e-6
}

/**
 * Lightweight OpenStreetMap Nominatim place search client (no API key required)
 * with in-memory caching and graceful offline degradation.
 */
object OnlinePlaceGeocoder {
    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(7, TimeUnit.SECONDS)
        .build()

    private val cache = LinkedHashMap<String, List<OnlinePlaceHit>>(32, 0.75f, true)
    private val borderCache = object : LinkedHashMap<String, PlaceBorderResult>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PlaceBorderResult>?): Boolean = size > 24
    }

    suspend fun search(
        rawQuery: String,
        biasLat: Double? = null,
        biasLon: Double? = null
    ): Result<List<OnlinePlaceHit>> = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.length < 3) return@withContext Result.success(emptyList())
        val validBias = biasLat != null && biasLon != null &&
            !biasLat.isNaN() && !biasLon.isNaN() &&
            biasLat in -85.0..85.0 && biasLon in -180.0..180.0 &&
            !(abs(biasLat) < 0.001 && abs(biasLon) < 0.001)
        val biasKey = if (validBias) String.format(Locale.US, "@%.1f,%.1f", biasLat, biasLon) else ""
        val cacheKey = "${query.lowercase(Locale.US)}$biasKey"
        synchronized(cache) {
            cache[cacheKey]?.let { return@withContext Result.success(it) }
        }
        // Query Photon and Nominatim in parallel; merge & deduplicate for richer Google Maps-like results
        coroutineScope {
            val photonDeferred = async(Dispatchers.IO) {
                searchPhoton(query, if (validBias) biasLat else null, if (validBias) biasLon else null)
                    .getOrDefault(emptyList())
            }
            val nominatimDeferred = async(Dispatchers.IO) {
                searchNominatim(query, if (validBias) biasLat else null, if (validBias) biasLon else null)
                    .getOrDefault(emptyList())
            }
            val firstHits = select<Pair<Boolean, List<OnlinePlaceHit>>> {
                photonDeferred.onAwait { true to it }
                nominatimDeferred.onAwait { false to it }
            }
            val merged = if (firstHits.second.size >= 6) {
                // Already plenty of fast results; give the second provider a brief window to enrich
                val second = withTimeoutOrNull(260L) {
                    if (firstHits.first) nominatimDeferred.await() else photonDeferred.await()
                }.orEmpty()
                photonDeferred.cancel()
                nominatimDeferred.cancel()
                mergePlaceHits(firstHits.second, second)
            } else {
                val second = if (firstHits.first) nominatimDeferred.await() else photonDeferred.await()
                mergePlaceHits(firstHits.second, second)
            }
            if (merged.isNotEmpty()) {
                synchronized(cache) {
                    if (cache.size >= 48) {
                        val firstKey = cache.entries.firstOrNull()?.key
                        if (firstKey != null) cache.remove(firstKey)
                    }
                    cache[cacheKey] = merged
                }
            }
            Result.success(merged)
        }
    }

    private fun mergePlaceHits(
        primary: List<OnlinePlaceHit>,
        secondary: List<OnlinePlaceHit>
    ): List<OnlinePlaceHit> {
        val seen = HashSet<String>()
        val out = ArrayList<OnlinePlaceHit>(12)
        for (hit in primary + secondary) {
            val dedupKey = String.format(
                Locale.US,
                "%s:%.3f,%.3f",
                hit.shortName.lowercase(Locale.US).take(24),
                hit.latitude,
                hit.longitude
            )
            if (seen.add(dedupKey)) {
                out.add(hit)
                if (out.size >= 12) break
            }
        }
        return out
    }

    private val BROAD_AREA_TYPES = setOf(
        "country", "nation", "state", "province", "region", "county",
        "city", "municipality", "regency", "district", "subdistrict",
        "borough", "suburb", "neighbourhood", "neighborhood", "quarter",
        "prefecture", "governorate", "department", "canton", "ward",
        "parish", "township", "village", "town", "hamlet", "locality",
        "administrative", "metropolitan", "island", "archipelago",
        "sea", "ocean", "desert"
    )

    fun isBroadAreaPlace(placeType: String?): Boolean {
        val t = placeType?.trim()?.lowercase(Locale.US) ?: return false
        return t in BROAD_AREA_TYPES
    }

    fun isBorderAreaPlace(placeType: String?): Boolean = isBroadAreaPlace(placeType)

    private fun doesPlaceNameMatch(a: String, b: String): Boolean {
        val na = a.trim().lowercase(Locale.US)
        val nb = b.trim().lowercase(Locale.US)
        if (na.isBlank() || nb.isBlank()) return false
        if (na == nb || na.contains(nb) || nb.contains(na)) return true
        val wordsA = na.split(Regex("""[\s,._\-/]+""")).filter { it.length >= 3 }.toSet()
        val wordsB = nb.split(Regex("""[\s,._\-/]+""")).filter { it.length >= 3 }.toSet()
        return wordsA.isNotEmpty() && wordsB.isNotEmpty() && wordsA.intersect(wordsB).isNotEmpty()
    }

    /**
     * Resolves a parsed map URL into a TempSearchPin. Enriches with OSM category/bounds/OSM ID
     * when a matching place exists on the map, and strictly preserves the fetched map URL's
     * location name whenever no matching place is found on the map.
     */
    suspend fun resolveMapLinkPin(
        parsed: ParsedMapLink,
        biasLat: Double? = null,
        biasLon: Double? = null
    ): TempSearchPin? {
        val urlName = parsed.label?.trim()?.takeIf { it.isNotBlank() }
        if (parsed.hasCoordinates) {
            val lat = parsed.latitude!!
            val lon = parsed.longitude!!
            if (urlName != null) {
                val hits = withTimeoutOrNull(2600L) {
                    search(urlName, lat, lon).getOrDefault(emptyList())
                }.orEmpty()
                val matchedHit = hits.firstOrNull { hit ->
                    val maxDistKm = if (isBorderAreaPlace(hit.placeType)) 250.0 else 3.5
                    GeoMath.haversineKm(lat, lon, hit.latitude, hit.longitude) <= maxDistKm &&
                        doesPlaceNameMatch(urlName, hit.shortName)
                }
                if (matchedHit != null) {
                    return TempSearchPin(
                        name = urlName,
                        subtitle = matchedHit.subtitle.ifBlank { GeoMath.formatCoord(lat, lon) },
                        latitude = lat,
                        longitude = lon,
                        category = matchedHit.placeType,
                        bounds = matchedHit.bounds,
                        recommendedZoom = matchedHit.recommendedZoom,
                        osmType = matchedHit.osmType,
                        osmId = matchedHit.osmId
                    )
                }
                val revAddr = withTimeoutOrNull(1800L) {
                    LocationInfoClient.reverseGeocode(lat, lon)?.fullAddress
                }
                return TempSearchPin(
                    name = urlName,
                    subtitle = revAddr ?: GeoMath.formatCoord(lat, lon),
                    latitude = lat,
                    longitude = lon,
                    recommendedZoom = 17.0
                )
            } else {
                val rev = withTimeoutOrNull(1800L) {
                    LocationInfoClient.reverseGeocode(lat, lon)
                }
                return TempSearchPin(
                    name = rev?.shortName?.takeUnless { it == "Dropped Pin" } ?: "Shared Map Location",
                    subtitle = rev?.fullAddress ?: GeoMath.formatCoord(lat, lon),
                    latitude = lat,
                    longitude = lon,
                    recommendedZoom = 17.0
                )
            }
        }
        val query = parsed.searchQuery?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val hits = withTimeoutOrNull(3500L) {
            search(query, biasLat, biasLon).getOrDefault(emptyList())
        }.orEmpty()
        val first = hits.firstOrNull() ?: return null
        val resolvedName = if (doesPlaceNameMatch(query, first.shortName)) first.shortName else query
        return TempSearchPin(
            name = resolvedName,
            subtitle = first.subtitle,
            latitude = first.latitude,
            longitude = first.longitude,
            category = first.placeType,
            bounds = first.bounds,
            recommendedZoom = first.recommendedZoom,
            osmType = first.osmType,
            osmId = first.osmId
        )
    }

    private fun zoomForPlaceType(placeType: String?, bounds: PlaceBoundsHint?): Double {
        val normalized = placeType?.trim()?.lowercase(Locale.US)
        val isBroad = normalized in BROAD_AREA_TYPES
        if (bounds != null && isBroad) {
            val span = maxOf(abs(bounds.north - bounds.south), abs(bounds.east - bounds.west))
            return when {
                span <= 0.015 -> 15.2
                span <= 0.05 -> 13.8
                span <= 0.15 -> 12.6
                span <= 0.45 -> 11.4
                span <= 1.5 -> 10.0
                span <= 5.0 -> 8.0
                else -> 5.6
            }
        }
        return when (normalized) {
            "house", "building", "address", "shop", "supermarket", "mall", "convenience",
            "restaurant", "cafe", "bakery", "fast_food", "bar", "fuel", "hospital",
            "clinic", "pharmacy", "hotel", "hostel", "guest_house", "school",
            "university", "college", "museum", "gallery", "monument", "memorial",
            "attraction", "amenity", "place_of_worship", "bank", "atm", "office",
            "government", "townhall", "courthouse", "police", "fire_station",
            "embassy", "public_building", "post_office", "civic",
            "cinema", "parking", "bus_stop", "station", "subway_entrance" -> 17.4
            "street", "road", "residential", "primary", "secondary", "tertiary",
            "park", "garden", "stadium", "playground", "campus", "square", "plaza", "beach" -> 16.8
            "suburb", "neighbourhood", "neighborhood", "district", "subdistrict", "quarter", "hamlet", "ward", "parish" -> 14.6
            "village", "town", "locality", "township" -> 13.8
            "city", "municipality", "regency", "borough" -> 12.2
            "county", "prefecture", "governorate", "department", "canton", "administrative" -> 10.4
            "state", "province", "region", "island", "archipelago" -> 7.8
            "country", "nation" -> 5.6
            else -> 16.8
        }
    }

    private fun normalizeOsmType(raw: String?): String? = when (raw?.trim()?.lowercase(Locale.US)) {
        "relation", "r" -> "R"
        "way", "w" -> "W"
        "node", "n" -> "N"
        else -> null
    }

    suspend fun fetchPlaceBorder(pin: TempSearchPin): PlaceBorderResult? = withContext(Dispatchers.IO) {
        val isArea = isBorderAreaPlace(pin.category) || pin.osmType == "R" || pin.osmType == "W"
        if (!isArea || pin.name.isBlank()) return@withContext null
        val key = String.format(
            Locale.US,
            "%s:%d:%s:%.3f,%.3f",
            pin.osmType ?: "",
            pin.osmId ?: 0L,
            pin.name.trim().lowercase(Locale.US),
            pin.latitude,
            pin.longitude
        )
        synchronized(borderCache) {
            borderCache[key]?.let { return@withContext it }
        }

        val initialSpan = pin.bounds?.let {
            maxOf(abs(it.north - it.south), abs(it.east - it.west))
        } ?: when (pin.category?.trim()?.lowercase(Locale.US)) {
            "country", "nation" -> 15.0
            "state", "province", "region" -> 4.0
            "county", "regency", "city", "municipality" -> 0.5
            else -> 0.08
        }
        val threshold = when {
            initialSpan > 20.0 -> "0.025"
            initialSpan > 5.0 -> "0.008"
            initialSpan > 1.0 -> "0.0025"
            initialSpan > 0.2 -> "0.0008"
            else -> "0.0002"
        }

        // 1) Fast direct lookup if OSM Relation / Way ID is known
        val fromLookup = if ((pin.osmType == "R" || pin.osmType == "W") && (pin.osmId ?: 0L) > 0L) {
            runCatching {
                val url = "https://nominatim.openstreetmap.org/lookup?osm_ids=${pin.osmType}${pin.osmId}&format=jsonv2&polygon_geojson=1&polygon_threshold=$threshold"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "CampoLibreAndroid/1.0 (https://campolibre.app; contact@campolibre.app)")
                    .header("Accept-Language", Locale.getDefault().language.ifBlank { "en" })
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    val obj = arr.optJSONObject(0) ?: return@use null
                    extractPolygonResult(obj, pin.name)
                }
            }.getOrNull()
        } else null

        // 2) Fallback search with polygon_geojson=1 matched against coordinates & admin boundary types
        val fromSearch = fromLookup ?: runCatching {
            val encoded = URLEncoder.encode(pin.name.trim(), "UTF-8")
            val viewbox = String.format(
                Locale.US,
                "&viewbox=%.3f,%.3f,%.3f,%.3f&bounded=0",
                (pin.longitude - 1.5).coerceAtLeast(-180.0),
                (pin.latitude + 1.5).coerceAtMost(85.0),
                (pin.longitude + 1.5).coerceAtMost(180.0),
                (pin.latitude - 1.5).coerceAtLeast(-85.0)
            )
            val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=6&addressdetails=1&polygon_geojson=1&polygon_threshold=$threshold&q=$encoded$viewbox"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "CampoLibreAndroid/1.0 (https://campolibre.app; contact@campolibre.app)")
                .header("Accept-Language", Locale.getDefault().language.ifBlank { "en" })
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val arr = JSONArray(resp.body?.string().orEmpty())
                var bestScore = Double.NEGATIVE_INFINITY
                var bestResult: PlaceBorderResult? = null
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val parsed = extractPolygonResult(obj, pin.name) ?: continue
                    val cLat = obj.optString("lat").toDoubleOrNull() ?: continue
                    val cLon = obj.optString("lon").toDoubleOrNull() ?: continue
                    val distKm = GeoMath.haversineKm(pin.latitude, pin.longitude, cLat, cLon)
                    val insideBounds = parsed.bounds?.let { b ->
                        pin.latitude in (b.south - 0.15)..(b.north + 0.15) &&
                            pin.longitude in (b.west - 0.15)..(b.east + 0.15)
                    } ?: false
                    if (!insideBounds && distKm > 250.0 && initialSpan < 5.0) continue
                    val objClass = obj.optString("class").lowercase(Locale.US)
                    val addrType = obj.optString("addresstype").lowercase(Locale.US)
                    var score = 100.0 - distKm.coerceAtMost(500.0)
                    if (insideBounds) score += 120.0
                    if (objClass == "boundary" || objClass == "place") score += 45.0
                    if (isBorderAreaPlace(addrType)) score += 35.0
                    if (pin.category != null && addrType.equals(pin.category.trim(), ignoreCase = true)) score += 40.0
                    if (score > bestScore) {
                        bestScore = score
                        bestResult = parsed
                    }
                }
                bestResult
            }
        }.getOrNull()

        // 3) Fallback rectangle polygon if only bounds are available and Nominatim yielded no polygon
        val finalResult = fromSearch ?: pin.bounds?.let { b ->
            val latSpan = abs(b.north - b.south)
            val lonSpan = abs(b.east - b.west)
            if (isBorderAreaPlace(pin.category) && latSpan > 0.0005 && lonSpan > 0.0005 && lonSpan < 180.0) {
                PlaceBorderResult(
                    featureCollectionJson = buildBoundsPolygonGeoJson(pin.name, b),
                    bounds = b,
                    resolvedType = pin.category
                )
            } else null
        }

        if (finalResult != null) {
            synchronized(borderCache) {
                borderCache[key] = finalResult
            }
        }
        finalResult
    }

    private fun extractPolygonResult(obj: JSONObject, fallbackName: String): PlaceBorderResult? {
        val geo = obj.optJSONObject("geojson") ?: return null
        val geoType = geo.optString("type")
        if (geoType != "Polygon" && geoType != "MultiPolygon") return null
        val bbArr = obj.optJSONArray("boundingbox")
        val bounds = if (bbArr != null && bbArr.length() == 4) {
            val s = bbArr.optString(0).toDoubleOrNull()
            val n = bbArr.optString(1).toDoubleOrNull()
            val w = bbArr.optString(2).toDoubleOrNull()
            val e = bbArr.optString(3).toDoubleOrNull()
            if (s != null && n != null && w != null && e != null) PlaceBoundsHint(s, w, n, e) else null
        } else null
        val rawAddrType = obj.optString("addresstype").takeIf { it.isNotBlank() && it != "yes" }
            ?: obj.optString("type").takeIf { it.isNotBlank() && it != "yes" && it != "administrative" }
            ?: obj.optString("class").takeIf { it.isNotBlank() }
        val resolvedName = obj.optString("name").trim().ifBlank { fallbackName }
        val feature = JSONObject()
            .put("type", "Feature")
            .put(
                "properties",
                JSONObject()
                    .put("name", resolvedName)
                    .put("category", rawAddrType.orEmpty())
            )
            .put("geometry", geo)
        val fc = JSONObject()
            .put("type", "FeatureCollection")
            .put("features", JSONArray().put(feature))
        return PlaceBorderResult(
            featureCollectionJson = fc.toString(),
            bounds = bounds,
            resolvedType = rawAddrType?.replace('_', ' ')?.replaceFirstChar { it.uppercase(Locale.US) }
        )
    }

    private fun buildBoundsPolygonGeoJson(name: String, b: PlaceBoundsHint): String {
        val ring = JSONArray()
            .put(JSONArray().put(b.west).put(b.south))
            .put(JSONArray().put(b.east).put(b.south))
            .put(JSONArray().put(b.east).put(b.north))
            .put(JSONArray().put(b.west).put(b.north))
            .put(JSONArray().put(b.west).put(b.south))
        val geom = JSONObject()
            .put("type", "Polygon")
            .put("coordinates", JSONArray().put(ring))
        val feat = JSONObject()
            .put("type", "Feature")
            .put("properties", JSONObject().put("name", name))
            .put("geometry", geom)
        return JSONObject()
            .put("type", "FeatureCollection")
            .put("features", JSONArray().put(feat))
            .toString()
    }

    private fun searchNominatim(
        query: String,
        biasLat: Double?,
        biasLon: Double?
    ): Result<List<OnlinePlaceHit>> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val biasParams = if (biasLat != null && biasLon != null) {
            String.format(
                Locale.US,
                "&viewbox=%.3f,%.3f,%.3f,%.3f&bounded=0",
                (biasLon - 0.8).coerceAtLeast(-180.0),
                (biasLat + 0.8).coerceAtMost(85.0),
                (biasLon + 0.8).coerceAtMost(180.0),
                (biasLat - 0.8).coerceAtLeast(-85.0)
            )
        } else ""
        val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=10&addressdetails=1&q=$encoded$biasParams"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "CampoLibreAndroid/1.0 (https://campolibre.app; contact@campolibre.app)")
            .header("Accept-Language", Locale.getDefault().language.ifBlank { "en" })
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Place search HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            val arr = JSONArray(body)
            val out = ArrayList<OnlinePlaceHit>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                val display = obj.optString("display_name").trim()
                if (display.isEmpty()) continue
                val name = obj.optString("name").trim().ifBlank { display.substringBefore(",").trim() }
                val addrType = obj.optString("addresstype").takeIf { it.isNotBlank() && it != "yes" }
                val rawTypeVal = obj.optString("type").takeIf { it.isNotBlank() && it != "yes" }
                val rawClass = obj.optString("category").ifBlank { obj.optString("class") }.takeIf { it.isNotBlank() }
                val rawType = when {
                    addrType != null && (rawTypeVal == null || rawTypeVal == "administrative") -> addrType
                    else -> rawTypeVal ?: addrType ?: rawClass
                }
                val refinedLabel = refinePlaceTypeLabel(rawType, rawClass, name)
                val osmType = normalizeOsmType(obj.optString("osm_type"))
                val osmId = obj.optLong("osm_id", -1L).takeIf { it > 0L }
                val bbArr = obj.optJSONArray("boundingbox")
                val bounds = if (bbArr != null && bbArr.length() == 4) {
                    val s = bbArr.optString(0).toDoubleOrNull()
                    val n = bbArr.optString(1).toDoubleOrNull()
                    val w = bbArr.optString(2).toDoubleOrNull()
                    val e = bbArr.optString(3).toDoubleOrNull()
                    if (s != null && n != null && w != null && e != null) PlaceBoundsHint(s, w, n, e) else null
                } else null
                val subtitle = display.removePrefix(name).trimStart(',', ' ').ifBlank {
                    GeoMath.formatCoord(lat, lon)
                }
                out.add(
                    OnlinePlaceHit(
                        displayName = display,
                        shortName = name,
                        subtitle = subtitle,
                        latitude = lat,
                        longitude = lon,
                        placeType = refinedLabel,
                        bounds = bounds,
                        recommendedZoom = zoomForPlaceType(rawType, bounds),
                        osmType = osmType,
                        osmId = osmId
                    )
                )
            }
            out
        }
    }

    private fun searchPhoton(
        query: String,
        biasLat: Double?,
        biasLon: Double?
    ): Result<List<OnlinePlaceHit>> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val lang = Locale.getDefault().language.takeIf { it in setOf("en", "de", "fr", "it") } ?: "en"
        val biasParams = if (biasLat != null && biasLon != null) {
            String.format(Locale.US, "&lat=%.4f&lon=%.4f", biasLat, biasLon)
        } else ""
        val url = "https://photon.komoot.io/api/?limit=10&lang=$lang&q=$encoded$biasParams"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "CampoLibreAndroid/1.0 (https://campolibre.app; contact@campolibre.app)")
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Photon HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            val features = JSONObject(body).optJSONArray("features") ?: return@use emptyList()
            val out = ArrayList<OnlinePlaceHit>(features.length())
            for (i in 0 until features.length()) {
                val feat = features.optJSONObject(i) ?: continue
                val coords = feat.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                if (coords.length() < 2) continue
                val lon = coords.optDouble(0, Double.NaN)
                val lat = coords.optDouble(1, Double.NaN)
                if (lat.isNaN() || lon.isNaN()) continue
                val props = feat.optJSONObject("properties") ?: continue
                val name = props.optString("name").trim()
                val city = props.optString("city").trim().ifBlank { props.optString("county").trim() }
                val state = props.optString("state").trim()
                val country = props.optString("country").trim()
                val photonType = props.optString("type").takeIf { it.isNotBlank() }
                val osmKey = props.optString("osm_key").takeIf { it.isNotBlank() }
                val osmVal = props.optString("osm_value").takeIf { it.isNotBlank() && it != "yes" }
                val rawType = when {
                    osmVal == "administrative" && photonType != null -> photonType
                    else -> osmVal ?: photonType ?: osmKey
                }
                val osmType = normalizeOsmType(props.optString("osm_type"))
                val osmId = props.optLong("osm_id", -1L).takeIf { it > 0L }
                val extent = props.optJSONArray("extent")
                val bounds = if (extent != null && extent.length() == 4) {
                    val w = extent.optDouble(0, Double.NaN)
                    val n = extent.optDouble(1, Double.NaN)
                    val e = extent.optDouble(2, Double.NaN)
                    val s = extent.optDouble(3, Double.NaN)
                    if (!w.isNaN() && !n.isNaN() && !e.isNaN() && !s.isNaN()) PlaceBoundsHint(s, w, n, e) else null
                } else null
                val parts = listOfNotNull(
                    city.takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) },
                    state.takeIf { it.isNotBlank() && !it.equals(city, ignoreCase = true) },
                    country.takeIf { it.isNotBlank() }
                )
                val subtitle = parts.joinToString(", ").ifBlank { GeoMath.formatCoord(lat, lon) }
                val shortName = name.ifBlank { parts.firstOrNull() ?: GeoMath.formatCoord(lat, lon) }
                val display = if (subtitle.isNotBlank() && subtitle != shortName) "$shortName, $subtitle" else shortName
                val refinedLabel = refinePlaceTypeLabel(rawType, osmKey, shortName)
                out.add(
                    OnlinePlaceHit(
                        displayName = display,
                        shortName = shortName,
                        subtitle = subtitle,
                        latitude = lat,
                        longitude = lon,
                        placeType = refinedLabel,
                        bounds = bounds,
                        recommendedZoom = zoomForPlaceType(rawType, bounds),
                        osmType = osmType,
                        osmId = osmId
                    )
                )
            }
            out
        }
    }
}

internal fun refinePlaceTypeLabel(
    rawType: String?,
    rawClass: String? = null,
    placeName: String? = null
): String? {
    val normType = rawType?.trim()?.lowercase(Locale.US)
    val normClass = rawClass?.trim()?.lowercase(Locale.US)
    val lowerName = placeName?.trim()?.lowercase(Locale.US).orEmpty()

    when (normType) {
        "townhall" -> return "Town Hall / Government"
        "government", "public_building", "civic" -> return "Government"
        "courthouse" -> return "Courthouse"
        "police" -> return "Police Station"
        "fire_station" -> return "Fire Station"
        "embassy" -> return "Embassy"
        "post_office" -> return "Post Office"
        "place_of_worship" -> return "Place of Worship"
        "aerodrome" -> return "Airport"
        "subway_entrance" -> return "Subway Station"
    }
    if (normClass == "government") return "Government"

    val isGeneric = normType == null || normType in setOf(
        "yes", "house", "building", "address", "office", "amenity", "residential", "detached", "terrace"
    )
    if (isGeneric && lowerName.isNotBlank()) {
        val inferred = when {
            listOf(
                "kantor desa", "balai desa", "kantor kelurahan", "kantor kecamatan", "kantor camat",
                "kantor bupati", "kantor gubernur", "kantor walikota", "balaikota", "balai kota",
                "kementerian", "pemkab", "pemkot", "pemprov", "dinas ", "pengadilan", "kejaksaan",
                "polres", "polsek", "polda", "city hall", "town hall", "courthouse", "embassy",
                "consulate", "ministry", "government", "capitol", "parliament", "dpr", "dprd"
            ).any { lowerName.contains(it) } -> "Government"
            listOf("smk ", "sma ", "smp ", "sdn ", "sd ", "school", "sekolah", "madrasah", "pesantren", "universitas", "university", "college", "institut", "politeknik", "academy")
                .any { lowerName.contains(it) } -> "School"
            listOf("rsud", "rs ", "rumah sakit", "hospital", "klinik", "clinic", "puskesmas", "apotek", "pharmacy")
                .any { lowerName.contains(it) } -> "Hospital"
            listOf("masjid", "musholla", "mosque", "gereja", "church", "cathedral", "pura ", "vihara", "klenteng", "temple")
                .any { lowerName.contains(it) } -> "Place of Worship"
            listOf("bandara", "airport", "aerodrome").any { lowerName.contains(it) } -> "Airport"
            listOf("stasiun", "station", "terminal").any { lowerName.contains(it) } -> "Transit Station"
            listOf("pelabuhan", "harbour", "harbor", "port ").any { lowerName.contains(it) } -> "Port"
            listOf("hotel", "resort", "hostel", "villa", "penginapan").any { lowerName.contains(it) } -> "Hotel"
            listOf("museum", "galeri", "gallery").any { lowerName.contains(it) } -> "Museum"
            listOf("monumen", "monument", "tugu ", "memorial", "candi", "castle", "fort ").any { lowerName.contains(it) } -> "Monument"
            else -> null
        }
        if (inferred != null) return inferred
    }
    if (normType == "yes") return null
    return normType?.replace('_', ' ')?.replaceFirstChar { it.uppercase(Locale.US) }
}

