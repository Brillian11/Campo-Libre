package com.example.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class PlacePhotoItem(
    val url: String,
    val title: String = "",
    val attribution: String = "Wikimedia"
)

data class PlaceRichDetails(
    val summary: String? = null,
    val wikipediaUrl: String? = null,
    val photos: List<PlacePhotoItem> = emptyList(),
    val category: String? = null,
    val openingHours: String? = null,
    val phone: String? = null,
    val website: String? = null,
    val address: String? = null,
    val cuisine: String? = null,
    val brand: String? = null,
    val operatorName: String? = null,
    val stars: String? = null,
    val iata: String? = null,
    val religion: String? = null,
    val wheelchair: String? = null,
    val internetAccess: String? = null,
    val fee: String? = null,
    val capacity: String? = null
) {
    val hasAnyExtraInfo: Boolean
        get() = !summary.isNullOrBlank() ||
            photos.isNotEmpty() ||
            !openingHours.isNullOrBlank() ||
            !phone.isNullOrBlank() ||
            !website.isNullOrBlank() ||
            !cuisine.isNullOrBlank() ||
            !brand.isNullOrBlank() ||
            !operatorName.isNullOrBlank() ||
            !stars.isNullOrBlank() ||
            !iata.isNullOrBlank() ||
            !religion.isNullOrBlank() ||
            !wheelchair.isNullOrBlank() ||
            !internetAccess.isNullOrBlank() ||
            !fee.isNullOrBlank() ||
            !capacity.isNullOrBlank() ||
            !category.isNullOrBlank()
}

/**
 * Fetches rich place metadata and real photos from free, zero-API-key public sources:
 * - Wikipedia REST API summary & thumbnail (by tag or GeoSearch)
 * - Wikimedia Commons nearby geotagged photos
 * - OpenStreetMap Overpass nearby element tags (opening hours, phone, website, cuisine, etc.)
 */
object PlaceDetailsEngine {
    private const val USER_AGENT = "CampoLibreAndroid/1.0 (https://campolibre.app; contact@campolibre.app)"
    private val formMediaType = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()
    private val OVERPASS_FAST_MIRRORS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .callTimeout(9, TimeUnit.SECONDS)
        .build()

    private val cache = object : LinkedHashMap<String, Pair<Long, PlaceRichDetails>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, PlaceRichDetails>>?): Boolean =
            size > 32
    }
    private const val CACHE_TTL_MS = 10 * 60_000L

    private fun cacheKey(lat: Double, lon: Double, name: String): String =
        String.format(Locale.US, "%.4f,%.4f:%s", lat, lon, name.trim().lowercase(Locale.US))

    fun sanitizeImageUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val upgraded = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("File:", ignoreCase = true) -> {
                val fileName = trimmed.substringAfter(':').replace(' ', '_')
                "https://commons.wikimedia.org/wiki/Special:FilePath/${URLEncoder.encode(fileName, "UTF-8")}?width=640"
            }
            else -> return null
        }
        val lower = upgraded.lowercase(Locale.US)
        if (lower.contains("commons.wikimedia.org/wiki/file:")) {
            val fileName = upgraded.substringAfter("/wiki/File:").substringAfter("/wiki/file:").substringBefore('?').substringBefore('#')
            if (fileName.isBlank()) return null
            val lowerFile = fileName.lowercase(Locale.US)
            if (lowerFile.endsWith(".svg") || lowerFile.endsWith(".pdf") || lowerFile.endsWith(".ogg") || lowerFile.endsWith(".webm")) return null
            return "https://commons.wikimedia.org/wiki/Special:FilePath/$fileName?width=640"
        }
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        if (pathOnly.endsWith(".svg") || pathOnly.endsWith(".pdf") || pathOnly.endsWith(".html") || pathOnly.endsWith(".htm")) {
            return null
        }
        if (lower.contains("wikipedia.org/wiki/") && !lower.contains("special:filepath")) return null
        if (lower.contains("instagram.com") || lower.contains("facebook.com") || lower.contains("tiktok.com") || lower.contains("youtu")) return null
        return upgraded
    }

    suspend fun fetchRichDetails(
        lat: Double,
        lon: Double,
        nameHint: String = "",
        wikipediaTag: String? = null,
        imageHintUrl: String? = null
    ): PlaceRichDetails = withContext(Dispatchers.IO) {
        val key = cacheKey(lat, lon, nameHint)
        val now = System.currentTimeMillis()
        synchronized(cache) {
            cache[key]?.let { (ts, data) ->
                if (now - ts < CACHE_TTL_MS) return@withContext data
            }
        }

        val merged = coroutineScope {
            val wikiDef = async { fetchWikipediaSummaryAndPhoto(lat, lon, nameHint, wikipediaTag) }
            val commonsDef = async { fetchWikimediaCommonsPhotos(lat, lon) }
            val osmDef = async { fetchNearbyOsmTags(lat, lon, nameHint) }

            val wiki = wikiDef.await()
            val commons = commonsDef.await()
            val osm = osmDef.await()

            val photoList = LinkedHashMap<String, PlacePhotoItem>()
            sanitizeImageUrl(imageHintUrl)?.let { url ->
                val attr = if (url.contains("wikimedia.org", ignoreCase = true) || url.contains("wikipedia.org", ignoreCase = true)) {
                    "Wikipedia"
                } else {
                    "OpenStreetMap"
                }
                photoList[url] = PlacePhotoItem(url = url, title = nameHint, attribution = attr)
            }
            sanitizeImageUrl(osm?.directImageUrl)?.let { url ->
                val attr = if (url.contains("wikimedia.org", ignoreCase = true) || url.contains("wikipedia.org", ignoreCase = true)) {
                    "Wikimedia Commons"
                } else {
                    "OpenStreetMap"
                }
                photoList.putIfAbsent(url, PlacePhotoItem(url = url, title = nameHint, attribution = attr))
            }
            wiki?.photos.orEmpty().forEach { p ->
                sanitizeImageUrl(p.url)?.let { safeUrl ->
                    photoList.putIfAbsent(safeUrl, p.copy(url = safeUrl))
                }
            }
            commons.forEach { p ->
                if (photoList.size < 8) {
                    photoList.putIfAbsent(p.url, p)
                }
            }

            PlaceRichDetails(
                summary = wiki?.summary,
                wikipediaUrl = wiki?.pageUrl,
                photos = photoList.values.take(8),
                category = osm?.category,
                openingHours = osm?.openingHours,
                phone = osm?.phone,
                website = osm?.website,
                address = osm?.address,
                cuisine = osm?.cuisine,
                brand = osm?.brand,
                operatorName = osm?.operatorName,
                stars = osm?.stars,
                iata = osm?.iata,
                religion = osm?.religion,
                wheelchair = osm?.wheelchair,
                internetAccess = osm?.internetAccess,
                fee = osm?.fee,
                capacity = osm?.capacity
            )
        }

        synchronized(cache) {
            cache[key] = now to merged
        }
        merged
    }

    /**
     * Ultra-light photo preview lookup for the compact search/dropped pin card.
     */
    suspend fun fetchPreviewPhoto(
        lat: Double,
        lon: Double,
        nameHint: String = "",
        wikipediaTag: String? = null
    ): PlacePhotoItem? = withContext(Dispatchers.IO) {
        val key = cacheKey(lat, lon, nameHint)
        synchronized(cache) {
            cache[key]?.second?.photos?.firstOrNull()?.let { return@withContext it }
        }
        fetchWikipediaSummaryAndPhoto(lat, lon, nameHint, wikipediaTag)?.photos?.firstOrNull()
            ?: fetchWikimediaCommonsPhotos(lat, lon, limit = 3).firstOrNull()
    }

    private data class WikiResult(
        val summary: String?,
        val pageUrl: String?,
        val photos: List<PlacePhotoItem>
    )

    private fun fetchWikipediaSummaryAndPhoto(
        lat: Double,
        lon: Double,
        nameHint: String,
        wikipediaTag: String?
    ): WikiResult? {
        // 1) Exact OSM wikipedia tag (e.g. "en:Petronas Towers")
        if (!wikipediaTag.isNullOrBlank()) {
            val lang = wikipediaTag.substringBefore(':', "en").takeIf { it.length in 2..3 } ?: "en"
            val title = wikipediaTag.substringAfter(':').replace(' ', '_')
            fetchWikiRestSummary(
                lang = lang,
                rawTitle = title,
                expectedLat = lat,
                expectedLon = lon,
                maxDistanceKm = 120.0,
                requireCoordinates = false
            )?.let { return it }
        }

        // 2) Wikipedia GeoSearch near the coordinate (fast & accurate for landmarks/cities)
        val geo = runCatching {
            val url = String.format(
                Locale.US,
                "https://en.wikipedia.org/w/api.php?action=query&generator=geosearch&ggscoord=%.5f|%.5f" +
                    "&ggsradius=450&ggslimit=5&prop=pageimages|extracts|info&inprop=url" +
                    "&pithumbsize=640&exintro=1&explaintext=1&exsentences=3&format=json",
                lat, lon
            )
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val pagesObj = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("query")
                    ?.optJSONObject("pages") ?: return@runCatching null
                val keys = pagesObj.keys()
                val candidates = mutableListOf<Triple<Int, JSONObject, Int>>()
                val lowerHint = nameHint.trim().lowercase(Locale.US)
                while (keys.hasNext()) {
                    val p = pagesObj.optJSONObject(keys.next()) ?: continue
                    val title = p.optString("title")
                    val hasThumb = p.optJSONObject("thumbnail") != null
                    val score = buildScore(title.lowercase(Locale.US), lowerHint, hasThumb)
                    candidates.add(Triple(score, p, p.optInt("index", 99)))
                }
                val best = candidates.sortedWith(compareByDescending<Triple<Int, JSONObject, Int>> { it.first }.thenBy { it.third })
                    .firstOrNull()?.second ?: return@runCatching null

                val photos = mutableListOf<PlacePhotoItem>()
                candidates.sortedByDescending { it.first }.forEach { (_, p, _) ->
                    val thumb = p.optJSONObject("thumbnail")?.optString("source").orEmpty()
                    if (thumb.startsWith("http") && photos.none { it.url == thumb }) {
                        photos.add(PlacePhotoItem(thumb, p.optString("title"), "Wikipedia"))
                    }
                }
                val extract = best.optString("extract").trim().takeIf { it.isNotBlank() }
                val pageUrl = best.optString("fullurl").trim().takeIf { it.isNotBlank() }
                if (extract == null && photos.isEmpty()) null else WikiResult(extract, pageUrl, photos.take(4))
            }
        }.getOrNull()
        if (geo != null && (geo.photos.isNotEmpty() || geo.summary != null)) return geo

        // 3) Fallback by place title ONLY if the Wikipedia article's coordinates match this location
        //    (prevents duplicate-name places like Monas village vs Monas monument in Jakarta!)
        val cleanName = nameHint.trim()
        if (cleanName.length >= 3 && cleanName !in setOf("Dropped Pin", "Pinned Coordinate", "Shared Location", "Current Location", "Map Area")) {
            return fetchWikiRestSummary(
                lang = "en",
                rawTitle = cleanName.replace(' ', '_'),
                expectedLat = lat,
                expectedLon = lon,
                maxDistanceKm = 25.0,
                requireCoordinates = true
            )
        }
        return null
    }

    private fun buildScore(titleLower: String, hintLower: String, hasThumb: Boolean): Int {
        var score = if (hasThumb) 20 else 0
        if (hintLower.length >= 3) {
            if (titleLower == hintLower) score += 100
            else if (titleLower.contains(hintLower) || hintLower.contains(titleLower)) score += 60
        }
        return score
    }

    private fun fetchWikiRestSummary(
        lang: String,
        rawTitle: String,
        expectedLat: Double,
        expectedLon: Double,
        maxDistanceKm: Double,
        requireCoordinates: Boolean
    ): WikiResult? = runCatching {
        val encoded = URLEncoder.encode(rawTitle, "UTF-8").replace("+", "%20")
        val url = "https://$lang.wikipedia.org/api/rest_v1/page/summary/$encoded"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val obj = JSONObject(resp.body?.string().orEmpty())
            if (obj.optString("type") == "disambiguation") return@runCatching null
            val coords = obj.optJSONObject("coordinates")
            val artLat = coords?.optDouble("lat", Double.NaN) ?: Double.NaN
            val artLon = coords?.optDouble("lon", Double.NaN) ?: Double.NaN
            if (!artLat.isNaN() && !artLon.isNaN()) {
                val distKm = GeoMath.haversineKm(expectedLat, expectedLon, artLat, artLon)
                if (distKm > maxDistanceKm) return@runCatching null
            } else if (requireCoordinates) {
                // Reject blind title matches with no coordinates so duplicate names never show misleading info
                return@runCatching null
            }
            val extract = obj.optString("extract").trim().takeIf { it.isNotBlank() }
            val thumb = obj.optJSONObject("thumbnail")?.optString("source")?.takeIf { it.startsWith("http") }
            val original = obj.optJSONObject("originalimage")?.optString("source")?.takeIf { it.startsWith("http") }
            val chosen = thumb ?: original
            val pageUrl = obj.optJSONObject("content_urls")
                ?.optJSONObject("mobile")
                ?.optString("page")
                ?.takeIf { it.startsWith("http") }
            val photos = if (chosen != null) listOf(PlacePhotoItem(chosen, obj.optString("title"), "Wikipedia")) else emptyList()
            if (extract == null && photos.isEmpty()) null else WikiResult(extract, pageUrl, photos)
        }
    }.getOrNull()

    private fun fetchWikimediaCommonsPhotos(
        lat: Double,
        lon: Double,
        limit: Int = 6
    ): List<PlacePhotoItem> = runCatching {
        val url = String.format(
            Locale.US,
            "https://commons.wikimedia.org/w/api.php?action=query&generator=geosearch&ggsnamespace=6" +
                "&ggscoord=%.5f|%.5f&ggsradius=350&ggslimit=%d&prop=imageinfo&iiprop=url|mime&iiurlwidth=640&format=json",
            lat, lon, limit
        )
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList()
            val pagesObj = JSONObject(resp.body?.string().orEmpty())
                .optJSONObject("query")
                ?.optJSONObject("pages") ?: return@runCatching emptyList()
            val out = ArrayList<PlacePhotoItem>()
            val keys = pagesObj.keys()
            while (keys.hasNext()) {
                val p = pagesObj.optJSONObject(keys.next()) ?: continue
                val info = p.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val mime = info.optString("mime").lowercase(Locale.US)
                if (!mime.startsWith("image/jpeg") && !mime.startsWith("image/png") && !mime.startsWith("image/webp")) continue
                val imgUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                if (!imgUrl.startsWith("http")) continue
                val title = p.optString("title").removePrefix("File:").substringBeforeLast('.').replace('_', ' ')
                out.add(PlacePhotoItem(imgUrl, title, "Wikimedia Commons"))
            }
            out
        }
    }.getOrDefault(emptyList())

    private data class OsmTagDetails(
        val category: String?,
        val openingHours: String?,
        val phone: String?,
        val website: String?,
        val address: String?,
        val cuisine: String?,
        val brand: String?,
        val operatorName: String?,
        val stars: String?,
        val iata: String?,
        val religion: String?,
        val wheelchair: String?,
        val internetAccess: String?,
        val fee: String?,
        val capacity: String?,
        val directImageUrl: String?
    )

    private suspend fun fetchNearbyOsmTags(
        lat: Double,
        lon: Double,
        nameHint: String
    ): OsmTagDetails? = coroutineScope {
        val query = String.format(
            Locale.US,
            """[out:json][timeout:6];nwr(around:45,%.6f,%.6f)[name];out tags center 12;""",
            lat, lon
        )
        val bodyStr = "data=" + URLEncoder.encode(query, "UTF-8")
        val winner = CompletableDeferred<OsmTagDetails?>()
        val remaining = java.util.concurrent.atomic.AtomicInteger(OVERPASS_FAST_MIRRORS.size)

        val jobs = OVERPASS_FAST_MIRRORS.map { endpoint ->
            launch(Dispatchers.IO) {
                val res = runCatching {
                    val req = Request.Builder()
                        .url(endpoint)
                        .header("User-Agent", USER_AGENT)
                        .post(bodyStr.toRequestBody(formMediaType))
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        parseBestOsmElement(resp.body?.string().orEmpty(), nameHint)
                    }
                }.getOrNull()
                if (res != null) {
                    winner.complete(res)
                } else if (remaining.decrementAndGet() == 0) {
                    winner.complete(null)
                }
            }
        }
        val best = winner.await()
        jobs.forEach { it.cancel() }
        best
    }

    private fun parseBestOsmElement(raw: String, nameHint: String): OsmTagDetails? {
        val arr = JSONObject(raw).optJSONArray("elements") ?: return null
        if (arr.length() == 0) return null
        val lowerHint = nameHint.trim().lowercase(Locale.US)
        var bestTags: JSONObject? = null
        var bestScore = -1
        for (i in 0 until arr.length()) {
            val tags = arr.optJSONObject(i)?.optJSONObject("tags") ?: continue
            val name = tags.optString("name:en").ifBlank { tags.optString("name") }.lowercase(Locale.US)
            var score = tags.length()
            if (lowerHint.length >= 2) {
                if (name == lowerHint) score += 100
                else if (name.contains(lowerHint) || lowerHint.contains(name)) score += 50
            }
            if (score > bestScore) {
                bestScore = score
                bestTags = tags
            }
        }
        val t = bestTags ?: return null
        val street = t.optString("addr:street").trim()
        val house = t.optString("addr:housenumber").trim()
        val city = t.optString("addr:city").trim()
        val addr = listOfNotNull(
            listOf(house, street).filter { it.isNotBlank() }.joinToString(" ").takeIf { it.isNotBlank() },
            city.takeIf { it.isNotBlank() }
        ).joinToString(", ").takeIf { it.isNotBlank() }

        val ignoredCategoryValues = setOf(
            "yes", "no", "true", "false", "1", "0", "none", "unknown", "designated",
            "house", "residential", "detached", "terrace", "apartments", "shed", "roof", "garage"
        )
        val amenityTag = t.optString("amenity").trim().lowercase(Locale.US)
        val officeTag = t.optString("office").trim().lowercase(Locale.US)
        val govTag = t.optString("government").trim().lowercase(Locale.US)
        val bldTag = t.optString("building").trim().lowercase(Locale.US)
        val rawValue = listOf(
            t.optString("tourism"),
            t.optString("amenity"),
            t.optString("historic"),
            t.optString("government"),
            t.optString("leisure"),
            t.optString("shop"),
            t.optString("natural"),
            t.optString("aeroway"),
            t.optString("office"),
            t.optString("railway"),
            t.optString("public_transport"),
            if (bldTag !in ignoredCategoryValues) t.optString("building") else ""
        ).firstOrNull { value ->
            val v = value.trim().lowercase(Locale.US)
            v.isNotBlank() && v !in ignoredCategoryValues
        }?.trim()?.lowercase(Locale.US)

        val rawCategory = when {
            govTag.isNotBlank() -> "Government · ${govTag.replace('_', ' ').replaceFirstChar { it.uppercase(Locale.US) }}"
            officeTag in setOf("government", "administrative", "diplomatic") -> "Government"
            amenityTag == "townhall" -> "Town Hall / Government"
            amenityTag == "public_building" || bldTag == "government" || bldTag == "civic" -> "Government Building"
            amenityTag == "courthouse" -> "Courthouse"
            amenityTag == "police" -> "Police Station"
            amenityTag == "embassy" -> "Embassy"
            amenityTag == "place_of_worship" -> t.optString("religion").takeIf { it.isNotBlank() }
                ?.replace('_', ' ')
                ?.replaceFirstChar { it.uppercase(Locale.US) }
                ?: "Place of Worship"
            rawValue != null -> rawValue.replace('_', ' ').replaceFirstChar { it.uppercase(Locale.US) }
            else -> null
        }

        val phone = t.optString("contact:phone").ifBlank { t.optString("phone") }.takeIf { it.isNotBlank() }
        val website = t.optString("contact:website").ifBlank { t.optString("website") }.takeIf { it.isNotBlank() }
        val directImg = sanitizeImageUrl(t.optString("image"))

        return OsmTagDetails(
            category = rawCategory,
            openingHours = t.optString("opening_hours").takeIf { it.isNotBlank() },
            phone = phone,
            website = website,
            address = addr,
            cuisine = t.optString("cuisine").replace(';', ',').replace('_', ' ').takeIf { it.isNotBlank() },
            brand = t.optString("brand").takeIf { it.isNotBlank() },
            operatorName = t.optString("operator").takeIf { it.isNotBlank() },
            stars = t.optString("stars").takeIf { it.isNotBlank() },
            iata = t.optString("iata").takeIf { it.isNotBlank() },
            religion = t.optString("religion").replaceFirstChar { it.uppercase(Locale.US) }.takeIf { it.isNotBlank() },
            wheelchair = t.optString("wheelchair").replaceFirstChar { it.uppercase(Locale.US) }.takeIf { it.isNotBlank() },
            internetAccess = t.optString("internet_access").replaceFirstChar { it.uppercase(Locale.US) }.takeIf { it.isNotBlank() },
            fee = t.optString("fee").replaceFirstChar { it.uppercase(Locale.US) }.takeIf { it.isNotBlank() },
            capacity = t.optString("capacity").takeIf { it.isNotBlank() },
            directImageUrl = directImg
        )
    }
}
