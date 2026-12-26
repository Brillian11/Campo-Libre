package com.example.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

/**
 * Toggleable OpenStreetMap Map Details categories rendered as interactive badges & labels on the map,
 * gated automatically by Google Maps-like zoom tiers to prevent clutter and Overpass overload.
 */
enum class MapPoiCategory(
    val label: String,
    val badgeHex: String,
    val shortCode: String,
    val isDenseUrban: Boolean = false,
    val minZoom: Double = 11.0,
    val maxAllowedSpan: Double = 2.0
) {
    PLACES("Places", "#0EA5E9", "P", isDenseUrban = false, minZoom = 7.5, maxAllowedSpan = 12.0),
    GAS_STATION("Gas", "#F97316", "G", isDenseUrban = true, minZoom = 13.5, maxAllowedSpan = 0.25),
    RELIGIOUS("Religious", "#A855F7", "R", isDenseUrban = true, minZoom = 13.5, maxAllowedSpan = 0.25),
    PORT("Port", "#0284C7", "⚓", isDenseUrban = false, minZoom = 10.0, maxAllowedSpan = 2.5),
    AIRPORT("Airport", "#38BDF8", "✈", isDenseUrban = false, minZoom = 8.0, maxAllowedSpan = 8.0),
    SCHOOL("School", "#EAB308", "S", isDenseUrban = true, minZoom = 13.5, maxAllowedSpan = 0.25),
    SHOP("Shop", "#EC4899", "B", isDenseUrban = true, minZoom = 13.5, maxAllowedSpan = 0.25),
    RESTAURANT("Dining", "#FB923C", "D", isDenseUrban = true, minZoom = 13.5, maxAllowedSpan = 0.25),
    MOUNTAIN("Mountain", "#78716C", "▲", isDenseUrban = false, minZoom = 8.5, maxAllowedSpan = 6.0),
    GOVERNMENT("Government", "#475569", "G", isDenseUrban = true, minZoom = 12.2, maxAllowedSpan = 0.65),
    MONUMENT("Monument", "#D97706", "M", isDenseUrban = false, minZoom = 11.2, maxAllowedSpan = 1.2),
    MUSEUM("Museum", "#8B5CF6", "U", isDenseUrban = false, minZoom = 11.2, maxAllowedSpan = 1.2),
    BUSINESS("Business", "#64748B", "$", isDenseUrban = true, minZoom = 13.5, maxAllowedSpan = 0.25),
    RIVER("River", "#06B6D4", "~", isDenseUrban = false, minZoom = 11.2, maxAllowedSpan = 1.2),
    LAKE("Lake", "#2563EB", "L", isDenseUrban = false, minZoom = 10.0, maxAllowedSpan = 2.5),
    HOSPITAL("Hospital", "#EF4444", "+", isDenseUrban = true, minZoom = 12.5, maxAllowedSpan = 0.55),
    LODGING("Hotel", "#14B8A6", "H", isDenseUrban = true, minZoom = 12.5, maxAllowedSpan = 0.55),
    PARK("Park", "#22C55E", "T", isDenseUrban = false, minZoom = 10.0, maxAllowedSpan = 2.5),
    TRANSIT("Transit", "#6366F1", "R", isDenseUrban = true, minZoom = 12.5, maxAllowedSpan = 0.55),
    PARKING("Parking", "#3B82F6", "P", isDenseUrban = true, minZoom = 13.5, maxAllowedSpan = 0.25),
    BEACH("Beach", "#F59E0B", "≈", isDenseUrban = false, minZoom = 10.0, maxAllowedSpan = 2.5);

    fun isAllowedAt(zoom: Double, maxSpan: Double): Boolean =
        zoom >= minZoom && maxSpan <= maxAllowedSpan

    fun overpassClauses(bbox: String, zoom: Double = 14.0): List<String> = when (this) {
        PLACES -> listOf(
            when {
                zoom < 9.5 -> "node[\"place\"~\"city|island\"][\"name\"]($bbox);"
                zoom < 11.5 -> "node[\"place\"~\"city|town|island\"][\"name\"]($bbox);"
                else -> "node[\"place\"~\"city|town|village|suburb|island|bay\"][\"name\"]($bbox);"
            }
        )
        GAS_STATION -> listOf(
            "nwr[\"amenity\"=\"fuel\"]($bbox);"
        )
        RELIGIOUS -> listOf(
            "nwr[\"amenity\"=\"place_of_worship\"][\"name\"]($bbox);"
        )
        PORT -> listOf(
            "nwr[\"amenity\"=\"ferry_terminal\"][\"name\"]($bbox);",
            "nwr[\"harbour\"=\"yes\"][\"name\"]($bbox);",
            "nwr[\"industrial\"=\"port\"][\"name\"]($bbox);",
            "nwr[\"landuse\"=\"port\"][\"name\"]($bbox);"
        )
        AIRPORT -> listOf(
            if (zoom < 12.5) "nwr[\"aeroway\"=\"aerodrome\"][\"name\"]($bbox);"
            else "nwr[\"aeroway\"~\"aerodrome|helipad\"][\"name\"]($bbox);"
        )
        SCHOOL -> listOf(
            "nwr[\"amenity\"~\"school|university|college|kindergarten\"][\"name\"]($bbox);"
        )
        SHOP -> listOf(
            "nwr[\"shop\"][\"name\"]($bbox);"
        )
        RESTAURANT -> listOf(
            "nwr[\"amenity\"~\"restaurant|cafe|fast_food|food_court|bakery\"][\"name\"]($bbox);"
        )
        MOUNTAIN -> listOf(
            "node[\"natural\"~\"peak|volcano\"][\"name\"]($bbox);"
        )
        GOVERNMENT -> listOf(
            "nwr[\"amenity\"~\"townhall|courthouse|police|fire_station|embassy|public_building|post_office\"][\"name\"]($bbox);",
            "nwr[\"office\"~\"government|administrative|diplomatic\"][\"name\"]($bbox);",
            "nwr[\"government\"][\"name\"]($bbox);",
            "nwr[\"building\"~\"government|civic\"][\"name\"]($bbox);"
        )
        MONUMENT -> listOf(
            "nwr[\"historic\"~\"monument|memorial|castle|ruins|archaeological_site\"][\"name\"]($bbox);",
            "nwr[\"tourism\"=\"attraction\"][\"name\"]($bbox);"
        )
        MUSEUM -> listOf(
            "nwr[\"tourism\"~\"museum|gallery\"][\"name\"]($bbox);"
        )
        BUSINESS -> listOf(
            "nwr[\"office\"][\"office\"!~\"government|administrative|diplomatic\"][\"government\"!~\".*\"][\"name\"]($bbox);",
            "nwr[\"amenity\"~\"bank|atm|bureau_de_change\"][\"name\"]($bbox);"
        )
        RIVER -> listOf(
            "way[\"waterway\"~\"river|canal\"][\"name\"]($bbox);"
        )
        LAKE -> listOf(
            "nwr[\"natural\"=\"water\"][\"name\"]($bbox);"
        )
        HOSPITAL -> listOf(
            "nwr[\"amenity\"~\"hospital|clinic|pharmacy|doctors\"][\"name\"]($bbox);"
        )
        LODGING -> listOf(
            "nwr[\"tourism\"~\"hotel|hostel|guest_house|camp_site\"][\"name\"]($bbox);"
        )
        PARK -> listOf(
            "nwr[\"leisure\"~\"park|nature_reserve\"][\"name\"]($bbox);"
        )
        TRANSIT -> listOf(
            "nwr[\"railway\"~\"station|halt|subway_entrance\"][\"name\"]($bbox);",
            "nwr[\"amenity\"=\"bus_station\"][\"name\"]($bbox);",
            "nwr[\"public_transport\"=\"station\"][\"name\"]($bbox);"
        )
        PARKING -> listOf(
            "nwr[\"amenity\"=\"parking\"][\"name\"]($bbox);"
        )
        BEACH -> listOf(
            "nwr[\"natural\"=\"beach\"][\"name\"]($bbox);"
        )
    }

    companion object {
        val PRIORITY_ORDER: List<MapPoiCategory> = listOf(
            PLACES, AIRPORT, MOUNTAIN,
            PORT, MONUMENT, MUSEUM, LAKE, PARK, BEACH, RIVER,
            GOVERNMENT, HOSPITAL, TRANSIT, LODGING,
            GAS_STATION, RELIGIOUS, SCHOOL, RESTAURANT, SHOP, BUSINESS, PARKING
        )

        private val GOV_AMENITIES = setOf(
            "townhall", "courthouse", "police", "fire_station",
            "embassy", "public_building", "post_office", "prison",
            "ranger_station", "customs"
        )
        private val GOV_OFFICES = setOf("government", "administrative", "diplomatic")
        private val GOV_BUILDINGS = setOf("government", "civic", "public")
        private val RELIGIOUS_BUILDINGS = setOf(
            "mosque", "church", "temple", "cathedral", "chapel", "synagogue", "shrine", "pagoda"
        )
        private val SCHOOL_BUILDINGS = setOf("school", "university", "college", "kindergarten")
        private val GOV_NAME_HINTS = listOf(
            "kantor desa", "balai desa", "kantor kelurahan", "kelurahan",
            "kantor kecamatan", "kecamatan", "kantor camat",
            "kantor bupati", "kantor gubernur", "kantor walikota",
            "balaikota", "balai kota", "kementerian", "pemkab", "pemkot", "pemprov",
            "polres", "polsek", "polda", "pengadilan", "kejaksaan",
            "city hall", "town hall", "courthouse", "embassy", "consulate",
            "ministry of", "government", "capitol", "parliament", "rathaus"
        )

        fun isGovernmentTags(tags: JSONObject, lowerName: String = ""): Boolean {
            val amenity = tags.optString("amenity").lowercase(Locale.US)
            val office = tags.optString("office").lowercase(Locale.US)
            val government = tags.optString("government").lowercase(Locale.US)
            val building = tags.optString("building").lowercase(Locale.US)
            if (amenity in GOV_AMENITIES ||
                office in GOV_OFFICES ||
                government.isNotBlank() ||
                building in GOV_BUILDINGS
            ) {
                return true
            }
            if (lowerName.isNotBlank() && GOV_NAME_HINTS.any { lowerName.contains(it) }) {
                return office.isNotBlank() || building.isNotBlank() || amenity.isNotBlank()
            }
            return false
        }

        fun fromName(raw: String): MapPoiCategory? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }

        fun inferFromTags(tags: JSONObject, allowed: Set<MapPoiCategory>): MapPoiCategory? {
            fun ok(cat: MapPoiCategory) = cat in allowed
            val amenity = tags.optString("amenity").lowercase(Locale.US)
            val aeroway = tags.optString("aeroway").lowercase(Locale.US)
            val natural = tags.optString("natural").lowercase(Locale.US)
            val historic = tags.optString("historic").lowercase(Locale.US)
            val tourism = tags.optString("tourism").lowercase(Locale.US)
            val waterway = tags.optString("waterway").lowercase(Locale.US)
            val leisure = tags.optString("leisure").lowercase(Locale.US)
            val place = tags.optString("place").lowercase(Locale.US)
            val shop = tags.optString("shop").lowercase(Locale.US)
            val office = tags.optString("office").lowercase(Locale.US)
            val building = tags.optString("building").lowercase(Locale.US)
            val harbour = tags.optString("harbour").lowercase(Locale.US)
            val industrial = tags.optString("industrial").lowercase(Locale.US)
            val landuse = tags.optString("landuse").lowercase(Locale.US)
            val lowerName = tags.optString("name:en").ifBlank { tags.optString("name") }.lowercase(Locale.US)
            val isGov = isGovernmentTags(tags, lowerName)

            return when {
                ok(AIRPORT) && (aeroway == "aerodrome" || aeroway == "helipad") -> AIRPORT
                ok(PORT) && (amenity == "ferry_terminal" || harbour == "yes" || industrial == "port" || landuse == "port") -> PORT
                ok(GAS_STATION) && amenity == "fuel" -> GAS_STATION
                ok(RELIGIOUS) && (amenity == "place_of_worship" || building in RELIGIOUS_BUILDINGS) -> RELIGIOUS
                ok(HOSPITAL) && (amenity in setOf("hospital", "clinic", "pharmacy", "doctors") || building == "hospital") -> HOSPITAL
                ok(SCHOOL) && (amenity in setOf("school", "university", "college", "kindergarten") || building in SCHOOL_BUILDINGS) -> SCHOOL
                ok(MUSEUM) && tourism in setOf("museum", "gallery") -> MUSEUM
                isGov -> if (ok(GOVERNMENT)) GOVERNMENT else null
                ok(RESTAURANT) && amenity in setOf("restaurant", "cafe", "fast_food", "food_court", "bakery") -> RESTAURANT
                ok(LODGING) && tourism in setOf("hotel", "hostel", "guest_house", "camp_site") -> LODGING
                ok(MONUMENT) && (historic in setOf("monument", "memorial", "castle", "ruins", "archaeological_site") || tourism == "attraction") -> MONUMENT
                ok(MOUNTAIN) && natural in setOf("peak", "volcano") -> MOUNTAIN
                ok(RIVER) && waterway in setOf("river", "stream", "canal") -> RIVER
                ok(LAKE) && natural == "water" -> LAKE
                ok(PARK) && leisure in setOf("park", "nature_reserve") -> PARK
                ok(TRANSIT) && (
                    tags.optString("railway").lowercase(Locale.US) in setOf("station", "halt", "subway_entrance") ||
                        amenity == "bus_station" ||
                        tags.optString("public_transport").lowercase(Locale.US) == "station"
                    ) -> TRANSIT
                ok(PARKING) && amenity == "parking" -> PARKING
                ok(BEACH) && natural == "beach" -> BEACH
                ok(SHOP) && shop.isNotBlank() -> SHOP
                ok(BUSINESS) && (office.isNotBlank() || amenity in setOf("bank", "atm", "bureau_de_change")) -> BUSINESS
                ok(PLACES) && place.isNotBlank() -> PLACES
                else -> null
            }
        }
    }
}

data class MapPoiItem(
    val id: String,
    val name: String,
    val category: MapPoiCategory,
    val latitude: Double,
    val longitude: Double,
    val subtitle: String,
    val wikipediaTag: String? = null,
    val imageUrl: String? = null,
    val openingHours: String? = null,
    val phone: String? = null,
    val website: String? = null,
    val minZoom: Double = category.minZoom,
    val priorityScore: Int = 0
)

data class MapPoiFetchResult(
    val items: List<MapPoiItem>,
    val skippedDenseBecauseZoomedOut: Boolean = false
)

/**
 * Zero-API-key OpenStreetMap Overpass API client for live viewport POIs and landmarks.
 * Uses progressive Google Maps-like zoom tiers, category batching, mirror health tracking,
 * and LRU viewport fallback so queries stay responsive and never bloat macro views.
 */
object MapPlacesEngine {
    private val ENDPOINTS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://lz4.overpass-api.de/api/interpreter",
        "https://overpass.private.coffee/api/interpreter"
    )
    private const val USER_AGENT = "CampoLibreAndroid/1.0 (offline-field-research)"
    private val formMediaType = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()
    private val mirrorCooldownUntilMs = ConcurrentHashMap<String, Long>()
    private const val MIRROR_COOLDOWN_MS = 45_000L

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(14, TimeUnit.SECONDS)
        .build()

    private val cache = object : LinkedHashMap<String, Pair<Long, List<MapPoiItem>>>(40, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, List<MapPoiItem>>>?): Boolean =
            size > 40
    }
    private const val CACHE_TTL_MS = 180_000L

    suspend fun fetchPoisInBounds(
        south: Double,
        west: Double,
        north: Double,
        east: Double,
        requestedCategories: Set<MapPoiCategory>,
        zoom: Double = 14.0
    ): Result<MapPoiFetchResult> = withContext(Dispatchers.IO) {
        if (requestedCategories.isEmpty()) {
            return@withContext Result.success(MapPoiFetchResult(emptyList()))
        }
        val clampedS = south.coerceIn(-85.0, 85.0)
        val clampedN = north.coerceIn(-85.0, 85.0)
        val clampedW = west.coerceIn(-180.0, 180.0)
        val clampedE = east.coerceIn(-180.0, 180.0)
        val latSpan = abs(clampedN - clampedS)
        val lonSpan = abs(clampedE - clampedW)
        if (latSpan <= 0.0 || lonSpan <= 0.0 || lonSpan > 180.0) {
            return@withContext Result.success(MapPoiFetchResult(emptyList(), skippedDenseBecauseZoomedOut = true))
        }

        val maxSpan = maxOf(latSpan, lonSpan)
        val effectiveCats = requestedCategories
            .filter { it.isAllowedAt(zoom = zoom, maxSpan = maxSpan) }
            .toSet()
        val skippedDense = effectiveCats.size < requestedCategories.size

        if (effectiveCats.isEmpty()) {
            return@withContext Result.success(MapPoiFetchResult(emptyList(), skippedDenseBecauseZoomedOut = true))
        }

        val tierBucket = when {
            zoom < 9.5 -> 8
            zoom < 11.5 -> 10
            zoom < 13.5 -> 12
            else -> 14
        }
        val roundStep = when {
            maxSpan > 2.0 -> 0.5
            maxSpan <= 0.15 -> 0.01
            else -> 0.03
        }
        fun snapDown(v: Double) = kotlin.math.floor(v / roundStep) * roundStep
        fun snapUp(v: Double) = kotlin.math.ceil(v / roundStep) * roundStep
        val bboxKey = String.format(
            Locale.US, "%.2f,%.2f,%.2f,%.2f",
            snapDown(clampedS), snapDown(clampedW), snapUp(clampedN), snapUp(clampedE)
        )
        val cacheKey = "${effectiveCats.map { it.name }.sorted().joinToString(",")}:$tierBucket:$bboxKey"
        val now = System.currentTimeMillis()
        synchronized(cache) {
            cache[cacheKey]?.let { (ts, items) ->
                if (now - ts < CACHE_TTL_MS) {
                    val filtered = items.filter { zoom >= it.minZoom }
                    return@withContext Result.success(MapPoiFetchResult(filtered, skippedDense))
                }
            }
        }

        val queryBbox = String.format(Locale.US, "%.3f,%.3f,%.3f,%.3f", clampedS, clampedW, clampedN, clampedE)
        val orderedCats = MapPoiCategory.PRIORITY_ORDER.filter { it in effectiveCats }
        // Split oversized selections into small batches so Overpass never hits timeout / rate-limit walls
        val batches = orderedCats.chunked(5)
        val totalCap = when {
            zoom < 9.5 -> 30
            zoom < 11.5 -> 55
            zoom < 13.5 -> 85
            else -> 125
        }
        val perBatchLimit = when {
            batches.size == 1 -> (totalCap + 20).coerceAtMost(140)
            batches.size == 2 -> 80
            else -> 60
        }

        val batchResults = coroutineScope {
            batches.mapIndexed { batchIdx, batchCats ->
                async(Dispatchers.IO) {
                    executeOverpassBatch(
                        batchIndex = batchIdx,
                        queryBbox = queryBbox,
                        zoom = zoom,
                        batchCats = batchCats,
                        perBatchLimit = perBatchLimit
                    )
                }
            }.awaitAll()
        }

        val succeededItems = batchResults.mapNotNull { it.getOrNull() }.flatten()
        val anySuccess = batchResults.any { it.isSuccess }

        if (anySuccess) {
            val merged = deduplicateAndRank(succeededItems, totalCap)
            synchronized(cache) { cache[cacheKey] = System.currentTimeMillis() to merged }
            return@withContext Result.success(MapPoiFetchResult(merged, skippedDense))
        }

        // Fallback to any matching in-bounds items already in memory cache before reporting failure
        val fallbackCached = findCachedInBounds(
            south = clampedS,
            west = clampedW,
            north = clampedN,
            east = clampedE,
            allowed = effectiveCats,
            zoom = zoom,
            limit = totalCap
        )
        if (fallbackCached.isNotEmpty()) {
            return@withContext Result.success(MapPoiFetchResult(fallbackCached, skippedDense))
        }

        val firstErr = batchResults.firstNotNullOfOrNull { it.exceptionOrNull() }
            ?: IllegalStateException("Could not load map places")
        Result.failure(firstErr)
    }

    private suspend fun executeOverpassBatch(
        batchIndex: Int,
        queryBbox: String,
        zoom: Double,
        batchCats: List<MapPoiCategory>,
        perBatchLimit: Int
    ): Result<List<MapPoiItem>> {
        val catSet = batchCats.toSet()
        val clauses = batchCats.flatMap { it.overpassClauses(queryBbox, zoom) }.joinToString("\n  ")
        val query = """
            [out:json][timeout:12];
            (
              $clauses
            );
            out center tags $perBatchLimit;
        """.trimIndent()
        val bodyStr = "data=" + java.net.URLEncoder.encode(query, "UTF-8")

        val now = System.currentTimeMillis()
        val rotated = ENDPOINTS.indices.map { i -> ENDPOINTS[(i + batchIndex) % ENDPOINTS.size] }
        val healthy = rotated.filter { (mirrorCooldownUntilMs[it] ?: 0L) <= now }
        val candidates = if (healthy.isNotEmpty()) healthy else rotated

        // Race top 2 mirrors first to stay fast while cutting mirror rate-limit load in half
        val primaryMirrors = candidates.take(2)
        val primaryResult = raceMirrors(primaryMirrors, bodyStr, catSet)
        if (primaryResult.isSuccess) return primaryResult

        val backupMirrors = candidates.drop(2)
        if (backupMirrors.isEmpty()) return primaryResult
        return raceMirrors(backupMirrors, bodyStr, catSet)
    }

    private suspend fun raceMirrors(
        mirrors: List<String>,
        bodyStr: String,
        allowed: Set<MapPoiCategory>
    ): Result<List<MapPoiItem>> = coroutineScope {
        val winner = CompletableDeferred<Result<List<MapPoiItem>>>()
        val remaining = AtomicInteger(mirrors.size)
        val lastError = AtomicReference<Throwable?>(null)

        val jobs = mirrors.map { endpoint ->
            launch(Dispatchers.IO) {
                val attempt = runCatching {
                    val request = Request.Builder()
                        .url(endpoint)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json")
                        .post(bodyStr.toRequestBody(formMediaType))
                        .build()
                    client.newCall(request).execute().use { response ->
                        val code = response.code
                        if (code == 429 || code == 503 || code == 504) {
                            mirrorCooldownUntilMs[endpoint] = System.currentTimeMillis() + MIRROR_COOLDOWN_MS
                            error("Overpass HTTP $code")
                        }
                        if (!response.isSuccessful) error("Overpass HTTP $code")
                        val raw = response.body?.string().orEmpty()
                        parseOverpassResponse(raw, allowed)
                    }
                }
                if (attempt.isSuccess) {
                    winner.complete(attempt)
                } else {
                    val ex = attempt.exceptionOrNull()
                    if (ex is CancellationException) throw ex
                    lastError.set(ex)
                    if (remaining.decrementAndGet() == 0) {
                        winner.complete(
                            Result.failure(lastError.get() ?: IllegalStateException("Could not load map places"))
                        )
                    }
                }
            }
        }

        val result = winner.await()
        jobs.forEach { it.cancel() }
        result
    }

    private fun findCachedInBounds(
        south: Double,
        west: Double,
        north: Double,
        east: Double,
        allowed: Set<MapPoiCategory>,
        zoom: Double,
        limit: Int
    ): List<MapPoiItem> {
        val collected = ArrayList<MapPoiItem>()
        synchronized(cache) {
            for ((_, items) in cache.values) {
                for (item in items) {
                    if (item.category in allowed &&
                        zoom >= item.minZoom &&
                        item.latitude in south..north &&
                        item.longitude in west..east
                    ) {
                        collected.add(item)
                    }
                }
            }
        }
        return deduplicateAndRank(collected, limit)
    }

    private fun deduplicateAndRank(items: List<MapPoiItem>, limit: Int): List<MapPoiItem> {
        val seenIds = HashSet<String>(items.size)
        val seenSpatial = HashSet<String>(items.size)
        val sorted = items.sortedByDescending { it.priorityScore }
        val out = ArrayList<MapPoiItem>(minOf(sorted.size, limit))
        for (item in sorted) {
            if (!seenIds.add(item.id)) continue
            val spatialKey = "${item.category.name}:${item.name.lowercase(Locale.US)}:${"%.3f".format(Locale.US, item.latitude)}:${"%.3f".format(Locale.US, item.longitude)}"
            if (!seenSpatial.add(spatialKey)) continue
            out.add(item)
            if (out.size >= limit) break
        }
        return out
    }

    private fun parseOverpassResponse(raw: String, allowed: Set<MapPoiCategory>): List<MapPoiItem> {
        val root = JSONObject(raw)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val seen = HashSet<String>()
        val items = ArrayList<MapPoiItem>(elements.length().coerceAtMost(140))

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val tags = el.optJSONObject("tags") ?: continue
            val cat = MapPoiCategory.inferFromTags(tags, allowed) ?: continue

            val center = el.optJSONObject("center")
            val lat = when {
                el.has("lat") -> el.optDouble("lat", Double.NaN)
                center != null -> center.optDouble("lat", Double.NaN)
                else -> Double.NaN
            }
            val lon = when {
                el.has("lon") -> el.optDouble("lon", Double.NaN)
                center != null -> center.optDouble("lon", Double.NaN)
                else -> Double.NaN
            }
            if (lat.isNaN() || lon.isNaN()) continue

            val name = tags.optString("name:en").ifBlank { tags.optString("name") }.ifBlank {
                tags.optString("brand").ifBlank { cat.label }
            }.trim()

            val dedupKey = "${cat.name}:${name.lowercase(Locale.US)}:${"%.3f".format(Locale.US, lat)}:${"%.3f".format(Locale.US, lon)}"
            if (!seen.add(dedupKey)) continue

            val openingHours = tags.optString("opening_hours").takeIf { it.isNotBlank() }
            val phone = tags.optString("contact:phone").ifBlank { tags.optString("phone") }.takeIf { it.isNotBlank() }
            val website = tags.optString("contact:website").ifBlank { tags.optString("website") }.takeIf { it.isNotBlank() }
            val wikiTag = tags.optString("wikipedia").takeIf { it.isNotBlank() }
            val imgUrl = PlaceDetailsEngine.sanitizeImageUrl(tags.optString("image"))

            val place = tags.optString("place")
            val aeroway = tags.optString("aeroway")
            val naturalTag = tags.optString("natural")
            val iata = tags.optString("iata")
            val ele = tags.optString("ele")
            val religion = tags.optString("religion")
            val cuisine = tags.optString("cuisine")
            val stars = tags.optString("stars")

            val itemMinZoom = when (cat) {
                MapPoiCategory.PLACES -> when (place) {
                    "city" -> 7.5
                    "island" -> 8.0
                    "town" -> 9.5
                    "bay" -> 10.5
                    else -> 11.5
                }
                MapPoiCategory.AIRPORT -> if (aeroway == "helipad") 12.5 else 8.0
                else -> cat.minZoom
            }

            val baseScore = when (cat) {
                MapPoiCategory.PLACES -> 40
                MapPoiCategory.AIRPORT -> 36
                MapPoiCategory.MOUNTAIN -> 30
                MapPoiCategory.PORT, MapPoiCategory.MONUMENT, MapPoiCategory.MUSEUM -> 28
                MapPoiCategory.GOVERNMENT -> 26
                MapPoiCategory.HOSPITAL, MapPoiCategory.TRANSIT -> 25
                MapPoiCategory.PARK, MapPoiCategory.LAKE, MapPoiCategory.BEACH, MapPoiCategory.RIVER -> 22
                MapPoiCategory.LODGING, MapPoiCategory.GAS_STATION, MapPoiCategory.RELIGIOUS, MapPoiCategory.SCHOOL -> 18
                MapPoiCategory.RESTAURANT, MapPoiCategory.SHOP, MapPoiCategory.BUSINESS, MapPoiCategory.PARKING -> 14
            }
            var score = baseScore
            if (cat == MapPoiCategory.PLACES) {
                score += when (place) {
                    "city" -> 45
                    "island" -> 30
                    "town" -> 20
                    "village" -> 8
                    else -> 4
                }
            }
            if (cat == MapPoiCategory.AIRPORT) {
                if (iata.isNotBlank()) score += 35
                if (aeroway == "aerodrome") score += 15
            }
            if (cat == MapPoiCategory.MOUNTAIN && naturalTag == "volcano") score += 15
            if (wikiTag != null) score += 40
            if (imgUrl != null) score += 20
            if (website != null || phone != null || openingHours != null) score += 10
            if (name == cat.label) score -= 25

            val govSub = tags.optString("government").ifBlank {
                tags.optString("amenity").takeIf { it in setOf("townhall", "courthouse", "police", "fire_station", "embassy", "post_office") }.orEmpty()
            }
            val subtitle = buildString {
                append(cat.label)
                when {
                    cat == MapPoiCategory.PLACES && place.isNotBlank() ->
                        append(" · ${place.replaceFirstChar { it.uppercase(Locale.US) }}")
                    cat == MapPoiCategory.GOVERNMENT && govSub.isNotBlank() ->
                        append(" · ${govSub.replace('_', ' ').replaceFirstChar { it.uppercase(Locale.US) }}")
                    cat == MapPoiCategory.MOUNTAIN && ele.isNotBlank() -> append(" · ${ele}m")
                    cat == MapPoiCategory.AIRPORT && iata.isNotBlank() -> append(" · $iata")
                    cat == MapPoiCategory.RELIGIOUS && religion.isNotBlank() -> append(" · ${religion.replaceFirstChar { it.uppercase(Locale.US) }}")
                    cat == MapPoiCategory.RESTAURANT && cuisine.isNotBlank() -> append(" · ${cuisine.substringBefore(';').replace('_', ' ')}")
                    cat == MapPoiCategory.LODGING && stars.isNotBlank() -> append(" · ${stars}★")
                }
            }

            val id = "${el.optString("type", "n")}_${el.optLong("id", i.toLong())}"
            items.add(
                MapPoiItem(
                    id = id,
                    name = name,
                    category = cat,
                    latitude = lat,
                    longitude = lon,
                    subtitle = subtitle,
                    wikipediaTag = wikiTag,
                    imageUrl = imgUrl,
                    openingHours = openingHours,
                    phone = phone,
                    website = website,
                    minZoom = itemMinZoom,
                    priorityScore = score
                )
            )
        }
        return items
    }
}
