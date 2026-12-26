package com.example.core

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class ParsedMapLink(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val label: String? = null,
    val searchQuery: String? = null,
    val startNavigation: Boolean = false
) {
    val hasCoordinates: Boolean
        get() = latitude != null && longitude != null &&
            latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0
}

/**
 * Parses incoming or pasted map URLs from Google Maps, Apple Maps, OpenStreetMap, Waze,
 * Bing Maps, HERE WeGo, Yandex Maps, OsmAnd, Organic Maps, geo:, and google.navigation:
 * URIs into coordinates or a place search query. Validates schemes, hosts, and coordinate bounds.
 */
object GoogleMapsLinkParser {

    private val COORD_PAIR_REGEX = Regex("""(-?\d{1,2}\.\d{3,})\s*[,;/]\s*(-?\d{1,3}\.\d{3,})""")
    private val AT_COORD_REGEX = Regex("""@(-?\d{1,2}(?:\.\d+)?),(-?\d{1,3}(?:\.\d+)?)""")
    private val BANG_COORD_REGEX = Regex("""!3d(-?\d{1,2}(?:\.\d+)?)!4d(-?\d{1,3}(?:\.\d+)?)""")
    private val OSM_HASH_REGEX = Regex("""#map=\d+(?:\.\d+)?/(-?\d{1,2}(?:\.\d+)?)/(-?\d{1,3}(?:\.\d+)?)""")
    private val HERE_MAP_REGEX = Regex("""[?&;]map=(-?\d{1,2}(?:\.\d+)?),(-?\d{1,3}(?:\.\d+)?)""")
    private val BING_CP_REGEX = Regex("""(-?\d{1,2}(?:\.\d+)?)~(-?\d{1,3}(?:\.\d+)?)""")
    private val BING_SP_REGEX = Regex("""point\.(-?\d{1,2}(?:\.\d+)?)_(-?\d{1,3}(?:\.\d+)?)(?:_([^&]+))?""")
    private val PLACE_PATH_REGEX = Regex("""/maps/(?:place|search)/([^/@?#]+)""")
    private val URL_IN_TEXT_REGEX = Regex("""(https?://\S+|geo:[^\s]+|google\.navigation:[^\s]+)""", RegexOption.IGNORE_CASE)
    private val HTML_META_TITLE_REGEX = Regex("""<meta\s+[^>]*?(?:property|name|itemprop)=["'](?:og:title|twitter:title|name)["'][^>]*content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val HTML_META_TITLE_REV_REGEX = Regex("""<meta\s+[^>]*?content=["']([^"']+)["'][^>]*(?:property|name|itemprop)=["'](?:og:title|twitter:title|name)["']""", RegexOption.IGNORE_CASE)
    private val HTML_CANONICAL_REGEX = Regex("""<link\s+[^>]*?rel=["']canonical["'][^>]*href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val HTML_OG_URL_REGEX = Regex("""<meta\s+[^>]*?property=["']og:url["'][^>]*content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val HTML_STATICMAP_CENTER_REGEX = Regex("""staticmap\?[^"']*?(?:center|markers)=[^"']*?(-?\d{1,2}\.\d{3,})(?:,|%2C)(-?\d{1,3}\.\d{3,})""", RegexOption.IGNORE_CASE)
    private val HTML_EMBEDDED_MAPS_URL_REGEX = Regex("""https://(?:www\.|maps\.)?google\.[^"'\s<>]+/maps/(?:place|search)/[^"'\s<>]+""", RegexOption.IGNORE_CASE)

    private val SHORT_HOSTS = setOf(
        "maps.app.goo.gl",
        "goo.gl",
        "osm.org",
        "share.here.com",
        "her.is",
        "waze.to",
        "bit.ly",
        "tinyurl.com"
    )
    private val SUPPORTED_HOSTS = setOf(
        "maps.google.com",
        "www.google.com",
        "google.com",
        "maps.app.goo.gl",
        "goo.gl",
        "maps.apple.com",
        "openstreetmap.org",
        "www.openstreetmap.org",
        "osm.org",
        "waze.com",
        "www.waze.com",
        "ul.waze.com",
        "waze.to",
        "bing.com",
        "www.bing.com",
        "wego.here.com",
        "share.here.com",
        "here.com",
        "her.is",
        "yandex.com",
        "yandex.ru",
        "osmand.net",
        "omaps.app",
        "bit.ly",
        "tinyurl.com"
    )

    fun looksLikeMapUrl(rawText: String): Boolean {
        val m = URL_IN_TEXT_REGEX.find(rawText.trim()) ?: return false
        val token = m.value.trimEnd('.', ',', ';', ')', ']')
        val uri = runCatching { Uri.parse(token) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme == "geo" || scheme == "google.navigation") return true
        if (scheme == "http" || scheme == "https") {
            val host = uri.host?.lowercase() ?: return false
            return isSupportedHost(host) || token.contains("google.") && token.contains("/maps")
        }
        return false
    }

    suspend fun extractAndParseFromText(rawText: String): ParsedMapLink? {
        val m = URL_IN_TEXT_REGEX.find(rawText.trim()) ?: return null
        val token = m.value.trimEnd('.', ',', ';', ')', ']')
        val uri = runCatching { Uri.parse(token) }.getOrNull() ?: return null
        return parseUri(uri)
    }

    private fun isSupportedHost(host: String): Boolean {
        if (SUPPORTED_HOSTS.any { host == it || host.endsWith(".$it") }) return true
        // Support localized Google domains such as maps.google.co.id, www.google.co.jp, google.de
        if (Regex("""^(?:www\.|maps\.)?google\.[a-z]{2,3}(?:\.[a-z]{2})?$""").matches(host)) return true
        if (Regex("""^(?:maps\.)?yandex\.[a-z]{2,3}$""").matches(host)) return true
        return false
    }

    suspend fun parseUri(rawUri: Uri): ParsedMapLink? {
        val scheme = rawUri.scheme?.lowercase() ?: return null
        return when (scheme) {
            "geo" -> parseGeoUri(rawUri)
            "google.navigation" -> parseNavigationUri(rawUri)
            "http", "https" -> {
                val host = rawUri.host?.lowercase() ?: return null
                if (!isSupportedHost(host)) return null
                val immediate = parseHttpMapsUrl(rawUri.toString())
                val needsNetworkResolution = SHORT_HOSTS.any { host == it || host.endsWith(".$it") } ||
                    immediate == null ||
                    !immediate.hasCoordinates ||
                    immediate.label.isNullOrBlank()
                if (needsNetworkResolution) {
                    val resolved = resolveUrlAndHtmlMeta(rawUri.toString())
                    val resolvedParsed = resolved.finalUrl?.let(::parseHttpMapsUrl)
                    val best = resolvedParsed ?: immediate
                    if (best != null) {
                        val mergedLat = best.latitude ?: resolved.fallbackLat
                        val mergedLon = best.longitude ?: resolved.fallbackLon
                        val mergedLabel = best.label?.takeIf { !isGenericMapLabel(it) }
                            ?: resolved.htmlTitle?.takeIf { !isGenericMapLabel(it) }
                            ?: best.searchQuery?.takeIf { !isGenericMapLabel(it) }
                        return best.copy(
                            latitude = mergedLat,
                            longitude = mergedLon,
                            label = mergedLabel
                        )
                    } else if (resolved.fallbackLat != null && resolved.fallbackLon != null) {
                        return ParsedMapLink(
                            latitude = resolved.fallbackLat,
                            longitude = resolved.fallbackLon,
                            label = resolved.htmlTitle?.takeIf { !isGenericMapLabel(it) }
                        )
                    } else if (!resolved.htmlTitle.isNullOrBlank() && !isGenericMapLabel(resolved.htmlTitle)) {
                        return ParsedMapLink(searchQuery = resolved.htmlTitle)
                    }
                }
                immediate
            }
            else -> null
        }
    }

    private fun parseGeoUri(uri: Uri): ParsedMapLink? {
        val ssp = uri.schemeSpecificPart.orEmpty()
        val beforeQuery = ssp.substringBefore('?').trim()
        val queryPart = ssp.substringAfter('?', "")
        val qParam = extractQueryParam(queryPart, "q")

        val baseCoords = parseCoordPair(beforeQuery)
        if (baseCoords != null && !(baseCoords.first == 0.0 && baseCoords.second == 0.0)) {
            val label = qParam?.let { q ->
                val parenLabel = Regex("""\((.+)\)$""").find(q)?.groupValues?.getOrNull(1)
                parenLabel?.trim()?.takeIf { it.isNotBlank() }
                    ?: q.takeUnless { parseCoordPair(it) != null }
            }
            return ParsedMapLink(
                latitude = baseCoords.first,
                longitude = baseCoords.second,
                label = label
            )
        }

        if (!qParam.isNullOrBlank()) {
            val qCoords = parseCoordPair(qParam)
            if (qCoords != null) {
                val parenLabel = Regex("""\((.+)\)$""").find(qParam)?.groupValues?.getOrNull(1)?.trim()
                return ParsedMapLink(
                    latitude = qCoords.first,
                    longitude = qCoords.second,
                    label = parenLabel
                )
            }
            return ParsedMapLink(searchQuery = qParam.trim())
        }
        return null
    }

    private fun parseNavigationUri(uri: Uri): ParsedMapLink? {
        val ssp = uri.schemeSpecificPart.orEmpty()
        val qParam = extractQueryParam(ssp, "q") ?: return null
        val coords = parseCoordPair(qParam)
        return if (coords != null) {
            ParsedMapLink(
                latitude = coords.first,
                longitude = coords.second,
                label = "Navigation Target",
                startNavigation = true
            )
        } else {
            ParsedMapLink(
                searchQuery = qParam.trim(),
                startNavigation = true
            )
        }
    }

    private fun parseHttpMapsUrl(urlStr: String): ParsedMapLink? {
        val uri = runCatching { Uri.parse(urlStr) }.getOrNull() ?: return null
        val host = uri.host?.lowercase().orEmpty()
        val rawPathSegment = PLACE_PATH_REGEX.find(uri.path.orEmpty())
            ?.groupValues?.getOrNull(1)
            ?.replace('+', ' ')
            ?.let(::safeDecode)
            ?.trim()
            ?.takeIf { it.isNotBlank() && parseCoordPair(it) == null && !isGenericMapLabel(it) }
        val labelFromPath = rawPathSegment

        val qParamRaw = uri.getQueryParameter("q")?.trim()
        val labelFromParenInQ = qParamRaw?.let { q ->
            Regex("""\(([^)]+)\)\s*$""").find(q)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.isNotBlank() && !isGenericMapLabel(it) }
        }
        val queryLabel = uri.getQueryParameter("name")?.trim()?.takeIf { it.isNotBlank() && !isGenericMapLabel(it) }
            ?: uri.getQueryParameter("title")?.trim()?.takeIf { it.isNotBlank() && !isGenericMapLabel(it) }
            ?: labelFromParenInQ
            ?: qParamRaw?.takeIf { it.isNotBlank() && parseCoordPair(it) == null && !isGenericMapLabel(it) }
            ?: uri.getQueryParameter("query")?.trim()?.takeIf { it.isNotBlank() && parseCoordPair(it) == null && !isGenericMapLabel(it) }
        val fallbackLabel = labelFromPath ?: queryLabel

        // Google Maps exact pin (!3d<lat>!4d<lon>) preferred over viewport center (@<lat>,<lon>)
        BANG_COORD_REGEX.find(urlStr)?.let { m ->
            val lat = m.groupValues[1].toDoubleOrNull()
            val lon = m.groupValues[2].toDoubleOrNull()
            if (isValidCoord(lat, lon)) {
                return ParsedMapLink(latitude = lat, longitude = lon, label = fallbackLabel)
            }
        }

        // OpenStreetMap mlat/mlon or #map=zoom/lat/lon
        val mlat = uri.getQueryParameter("mlat")?.toDoubleOrNull()
        val mlon = uri.getQueryParameter("mlon")?.toDoubleOrNull()
        if (isValidCoord(mlat, mlon)) {
            return ParsedMapLink(latitude = mlat, longitude = mlon, label = labelFromPath ?: "OpenStreetMap Pin")
        }
        OSM_HASH_REGEX.find(urlStr)?.let { m ->
            val lat = m.groupValues[1].toDoubleOrNull()
            val lon = m.groupValues[2].toDoubleOrNull()
            if (isValidCoord(lat, lon)) {
                return ParsedMapLink(latitude = lat, longitude = lon, label = labelFromPath ?: "OpenStreetMap Location")
            }
        }

        // Bing Maps sp=point.<lat>_<lon>_<label> or cp=<lat>~<lon>
        uri.getQueryParameter("sp")?.let { sp ->
            BING_SP_REGEX.find(sp)?.let { m ->
                val lat = m.groupValues[1].toDoubleOrNull()
                val lon = m.groupValues[2].toDoubleOrNull()
                val spLabel = m.groupValues.getOrNull(3)?.let(::safeDecode)?.replace('+', ' ')?.takeIf { it.isNotBlank() }
                if (isValidCoord(lat, lon)) {
                    return ParsedMapLink(latitude = lat, longitude = lon, label = spLabel ?: labelFromPath ?: "Bing Maps Pin")
                }
            }
        }
        uri.getQueryParameter("cp")?.let { cp ->
            BING_CP_REGEX.find(cp)?.let { m ->
                val lat = m.groupValues[1].toDoubleOrNull()
                val lon = m.groupValues[2].toDoubleOrNull()
                if (isValidCoord(lat, lon)) {
                    return ParsedMapLink(latitude = lat, longitude = lon, label = labelFromPath ?: "Bing Maps Location")
                }
            }
        }

        // HERE WeGo map=<lat>,<lon>,<zoom>
        HERE_MAP_REGEX.find(urlStr)?.let { m ->
            val lat = m.groupValues[1].toDoubleOrNull()
            val lon = m.groupValues[2].toDoubleOrNull()
            if (isValidCoord(lat, lon)) {
                return ParsedMapLink(latitude = lat, longitude = lon, label = labelFromPath ?: "HERE Location")
            }
        }

        // Yandex Maps uses lon,lat order in ll= / pt=
        if (host.contains("yandex.")) {
            val yCoord = uri.getQueryParameter("pt") ?: uri.getQueryParameter("ll")
            if (!yCoord.isNullOrBlank()) {
                val pair = yCoord.substringBefore('~').split(',')
                val lon = pair.getOrNull(0)?.toDoubleOrNull()
                val lat = pair.getOrNull(1)?.toDoubleOrNull()
                if (isValidCoord(lat, lon)) {
                    return ParsedMapLink(latitude = lat, longitude = lon, label = labelFromPath ?: "Yandex Maps Pin")
                }
            }
        }

        // OsmAnd / Apple / Waze / Google query params
        val queryCandidates = listOfNotNull(
            uri.getQueryParameter("q"),
            uri.getQueryParameter("query"),
            uri.getQueryParameter("ll"),
            uri.getQueryParameter("coordinate"),
            uri.getQueryParameter("pin"),
            uri.getQueryParameter("destination"),
            uri.getQueryParameter("daddr"),
            uri.getQueryParameter("center"),
            uri.getQueryParameter("sll")
        )
        val isDir = uri.path.orEmpty().contains("/dir") ||
            uri.getQueryParameter("destination") != null ||
            uri.getQueryParameter("daddr") != null ||
            uri.getQueryParameter("navigate")?.equals("yes", ignoreCase = true) == true
        for (q in queryCandidates) {
            val coords = parseCoordPair(q)
            if (coords != null) {
                return ParsedMapLink(
                    latitude = coords.first,
                    longitude = coords.second,
                    label = fallbackLabel,
                    startNavigation = isDir
                )
            }
        }

        AT_COORD_REGEX.find(urlStr)?.let { m ->
            val lat = m.groupValues[1].toDoubleOrNull()
            val lon = m.groupValues[2].toDoubleOrNull()
            if (isValidCoord(lat, lon)) {
                return ParsedMapLink(
                    latitude = lat,
                    longitude = lon,
                    label = fallbackLabel,
                    startNavigation = isDir
                )
            }
        }

        val firstTextQuery = listOfNotNull(
            uri.getQueryParameter("q"),
            uri.getQueryParameter("query"),
            uri.getQueryParameter("address"),
            uri.getQueryParameter("destination"),
            uri.getQueryParameter("daddr")
        ).firstOrNull { it.isNotBlank() } ?: labelFromPath
        if (!firstTextQuery.isNullOrBlank()) {
            return ParsedMapLink(searchQuery = firstTextQuery.trim(), startNavigation = isDir)
        }
        return null
    }

    private data class ResolvedUrlMeta(
        val finalUrl: String? = null,
        val htmlTitle: String? = null,
        val fallbackLat: Double? = null,
        val fallbackLon: Double? = null
    )

    private fun isGenericMapLabel(raw: String): Boolean {
        val norm = raw.trim().lowercase()
        return norm in setOf(
            "", "google maps", "google", "maps", "openstreetmap", "bing maps",
            "here wego", "apple maps", "waze", "yandex maps", "before you continue",
            "sign in", "dropped pin", "shared location", "shared map location"
        )
    }

    private fun cleanHtmlTitle(raw: String): String? {
        val unescaped = raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
        val trimmed = unescaped
            .removeSuffix(" - Google Maps")
            .removeSuffix(" | OpenStreetMap")
            .removeSuffix(" - Bing Maps")
            .substringBefore(" · ")
            .trim()
        return trimmed.takeIf { it.isNotBlank() && !isGenericMapLabel(it) && parseCoordPair(it) == null }
    }

    private suspend fun resolveUrlAndHtmlMeta(startUrl: String): ResolvedUrlMeta = withContext(Dispatchers.IO) {
        var current = startUrl
        var htmlBody = ""
        for (hop in 0 until 6) {
            val parsed = runCatching { URL(current) }.getOrNull() ?: return@withContext ResolvedUrlMeta(finalUrl = current)
            if (parsed.protocol != "https" && parsed.protocol != "http") return@withContext ResolvedUrlMeta()
            val conn = (parsed.openConnection() as? HttpURLConnection) ?: return@withContext ResolvedUrlMeta(finalUrl = current)
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 4500
            conn.readTimeout = 4500
            conn.requestMethod = "GET"
            conn.setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
            )
            var nextLocation: String? = null
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    nextLocation = conn.getHeaderField("Location")?.takeIf { it.isNotBlank() }
                } else if (code in 200..299) {
                    val contentType = conn.contentType.orEmpty().lowercase()
                    if (contentType.contains("text/html") || contentType.isBlank()) {
                        val bytes = conn.inputStream.bufferedReader().use { r ->
                            val buf = CharArray(49152)
                            val read = r.read(buf)
                            if (read > 0) String(buf, 0, read) else ""
                        }
                        htmlBody = bytes
                    }
                }
            } catch (_: Exception) {
                nextLocation = null
            } finally {
                conn.disconnect()
            }
            if (nextLocation == null) break
            current = if (nextLocation.startsWith("http://") || nextLocation.startsWith("https://")) {
                nextLocation
            } else {
                runCatching { URL(parsed, nextLocation).toString() }.getOrElse { current }
            }
        }

        if (htmlBody.isBlank()) return@withContext ResolvedUrlMeta(finalUrl = current)

        val embeddedMapsUrl = HTML_CANONICAL_REGEX.find(htmlBody)?.groupValues?.getOrNull(1)
            ?.takeIf { it.contains("/maps/") }
            ?: HTML_OG_URL_REGEX.find(htmlBody)?.groupValues?.getOrNull(1)
                ?.takeIf { it.contains("/maps/") }
            ?: HTML_EMBEDDED_MAPS_URL_REGEX.find(htmlBody)?.value

        val rawTitle = HTML_META_TITLE_REGEX.find(htmlBody)?.groupValues?.getOrNull(1)
            ?: HTML_META_TITLE_REV_REGEX.find(htmlBody)?.groupValues?.getOrNull(1)
        val cleanTitle = rawTitle?.let(::cleanHtmlTitle)

        var fbLat: Double? = null
        var fbLon: Double? = null
        HTML_STATICMAP_CENTER_REGEX.find(htmlBody)?.let { m ->
            val la = m.groupValues[1].toDoubleOrNull()
            val lo = m.groupValues[2].toDoubleOrNull()
            if (isValidCoord(la, lo)) {
                fbLat = la
                fbLon = lo
            }
        }

        ResolvedUrlMeta(
            finalUrl = embeddedMapsUrl ?: current,
            htmlTitle = cleanTitle,
            fallbackLat = fbLat,
            fallbackLon = fbLon
        )
    }

    private fun parseCoordPair(text: String): Pair<Double, Double>? {
        val m = COORD_PAIR_REGEX.find(text) ?: return null
        val lat = m.groupValues[1].toDoubleOrNull()
        val lon = m.groupValues[2].toDoubleOrNull()
        return if (isValidCoord(lat, lon)) lat!! to lon!! else null
    }

    private fun isValidCoord(lat: Double?, lon: Double?): Boolean =
        lat != null && lon != null && lat.isFinite() && lon.isFinite() &&
            lat in -90.0..90.0 && lon in -180.0..180.0

    private fun extractQueryParam(raw: String, key: String): String? {
        val parts = raw.split('&')
        for (part in parts) {
            val eq = part.indexOf('=')
            if (eq > 0 && part.substring(0, eq).equals(key, ignoreCase = true)) {
                return safeDecode(part.substring(eq + 1))
            }
        }
        return null
    }

    private fun safeDecode(s: String): String =
        runCatching { URLDecoder.decode(s, StandardCharsets.UTF_8.name()) }.getOrDefault(s)
}
