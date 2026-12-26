package com.example.core

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class KiwixCatalogEntry(
    val id: String,
    val title: String,
    val summary: String,
    val language: String,
    val category: String,
    val updated: String,
    val articleCount: Long,
    val sizeBytes: Long,
    val downloadUrl: String,
    val thumbnailUrl: String? = null
) {
    val sizeLabel: String
        get() = when {
            sizeBytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(sizeBytes / (1024.0 * 1024.0 * 1024.0))
            sizeBytes >= 1024L * 1024L -> "%.0f MB".format(sizeBytes / (1024.0 * 1024.0))
            sizeBytes > 0L -> "${sizeBytes / 1024L} KB"
            else -> "Size on server"
        }

    /**
     * Stable identifier across dated Kiwix releases (strips trailing _YYYY-MM from the .zim filename).
     */
    val seriesKey: String
        get() {
            val fileBase = downloadUrl
                .substringBefore('?')
                .substringAfterLast('/')
                .removeSuffix(".zim")
                .lowercase()
                .replace(Regex("_\\d{4}-\\d{2}$"), "")
            val fallback = "${title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}_${language.lowercase()}"
            return "kiwix:${fileBase.ifBlank { fallback }}"
        }
}

/**
 * Live client for the official Kiwix OPDS v2 catalog (library.kiwix.org).
 * Fetches real downloadable Wikipedia, Kolibri/Khan/PhET, Wikimed, Wikivoyage,
 * and Project Gutenberg ZIM archives with zero API keys.
 */
object KiwixCatalogClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchCatalog(
        query: String,
        language: String = "eng",
        count: Int = 40,
        start: Int = 0
    ): Result<List<KiwixCatalogEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val params = buildList {
                if (query.isNotBlank()) add("q=${URLEncoder.encode(query.trim(), "UTF-8")}")
                if (language.isNotBlank()) add("lang=${URLEncoder.encode(language.trim(), "UTF-8")}")
                add("count=${count.coerceIn(1, 100)}")
                if (start > 0) add("start=$start")
            }
            val url = "https://library.kiwix.org/catalog/v2/entries?${params.joinToString("&")}"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "CampoLibreAndroid/1.0 (OpenSource Offline Companion)")
                .build()
            val body = httpClient.newCall(req).execute().use { resp ->
                check(resp.isSuccessful) { "Kiwix catalog returned HTTP ${resp.code}" }
                resp.body?.string() ?: error("Empty catalog response")
            }
            parseOpdsXml(body)
        }
    }

    internal fun parseOpdsXml(xmlText: String): List<KiwixCatalogEntry> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlText))

        val entries = mutableListOf<KiwixCatalogEntry>()
        var inEntry = false
        var currentTag = ""
        var id = ""
        var title = ""
        var summary = ""
        var language = ""
        var category = ""
        var updated = ""
        var articleCount = 0L
        var sizeBytes = 0L
        var downloadUrl = ""
        var downloadLinkRank = -1
        var thumbnailUrl: String? = null
        var thumbRank = -1

        fun reset() {
            id = ""
            title = ""
            summary = ""
            language = ""
            category = ""
            updated = ""
            articleCount = 0L
            sizeBytes = 0L
            downloadUrl = ""
            downloadLinkRank = -1
            thumbnailUrl = null
            thumbRank = -1
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val rawName = parser.name ?: ""
                    val name = rawName.substringAfter(':')
                    if (name == "entry") {
                        inEntry = true
                        reset()
                    } else if (inEntry) {
                        currentTag = name
                        if (name == "link") {
                            val rel = parser.getAttributeValue(null, "rel").orEmpty().lowercase()
                            val type = parser.getAttributeValue(null, "type").orEmpty().lowercase()
                            val rawHref = parser.getAttributeValue(null, "href").orEmpty().trim()
                            val lengthAttr = parser.getAttributeValue(null, "length")?.toLongOrNull() ?: 0L

                            if (type.startsWith("image/") || rel.contains("image")) {
                                val normalizedImg = when {
                                    rawHref.startsWith("https://") -> rawHref
                                    rawHref.startsWith("http://") -> rawHref.replaceFirst("http://", "https://")
                                    rawHref.startsWith("//") -> "https:$rawHref"
                                    rawHref.startsWith("/") -> "https://library.kiwix.org$rawHref"
                                    else -> ""
                                }
                                if (normalizedImg.isNotBlank()) {
                                    val candidateThumbRank = when {
                                        rel.contains("thumbnail") -> 3
                                        rel.contains("image") -> 2
                                        type.startsWith("image/") -> 1
                                        else -> 0
                                    }
                                    if (candidateThumbRank > thumbRank) {
                                        thumbnailUrl = normalizedImg
                                        thumbRank = candidateThumbRank
                                    }
                                }
                            }

                            val lowerHref = rawHref.lowercase()
                            val isForbidden = lowerHref.endsWith(".torrent") ||
                                lowerHref.contains(".torrent?") ||
                                lowerHref.startsWith("magnet:") ||
                                type.contains("bittorrent") ||
                                type.startsWith("image/") ||
                                type.contains("text/html") ||
                                type.contains("application/atom+xml") ||
                                type.contains("application/opds")

                            val candidateRank = when {
                                isForbidden || !rawHref.startsWith("http") -> -1
                                (lowerHref.endsWith(".zim") || lowerHref.contains(".zim?")) && type.contains("zim") -> 4
                                lowerHref.endsWith(".zim") || lowerHref.contains(".zim?") -> 3
                                lowerHref.endsWith(".zim.meta4") || lowerHref.endsWith(".meta4") -> 2
                                rel.contains("acquisition") && type.contains("zim") -> 2
                                rel.contains("acquisition") && lowerHref.contains(".zim") -> 1
                                else -> -1
                            }

                            if (candidateRank >= downloadLinkRank && candidateRank > 0) {
                                val normalized = rawHref
                                    .removeSuffix(".meta4")
                                    .let {
                                        if (it.startsWith("http://download.kiwix.org")) {
                                            it.replaceFirst("http://", "https://")
                                        } else it
                                    }
                                downloadUrl = normalized
                                downloadLinkRank = candidateRank
                                if (lengthAttr > 0L) sizeBytes = lengthAttr
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inEntry) {
                        val txt = parser.text?.trim().orEmpty()
                        if (txt.isNotEmpty()) {
                            when (currentTag) {
                                "id" -> id += txt
                                "title" -> title += if (title.isEmpty()) txt else " $txt"
                                "summary" -> summary += if (summary.isEmpty()) txt else " $txt"
                                "language" -> language = txt
                                "category" -> category = txt
                                "updated" -> updated = txt.take(10)
                                "articleCount" -> articleCount = txt.toLongOrNull() ?: articleCount
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = (parser.name ?: "").substringAfter(':')
                    if (name == "entry" && inEntry) {
                        inEntry = false
                        if (title.isNotBlank() && downloadUrl.isNotBlank()) {
                            entries.add(
                                KiwixCatalogEntry(
                                    id = id.ifBlank { downloadUrl },
                                    title = title.trim(),
                                    summary = summary.trim().ifBlank { "Offline OpenZIM archive from Kiwix library." },
                                    language = language.ifBlank { "eng" },
                                    category = category.ifBlank { "zim" },
                                    updated = updated,
                                    articleCount = articleCount,
                                    sizeBytes = sizeBytes,
                                    downloadUrl = downloadUrl,
                                    thumbnailUrl = thumbnailUrl
                                )
                            )
                        }
                    }
                    if (name == currentTag) currentTag = ""
                }
            }
            event = parser.next()
        }
        return entries
    }
}
