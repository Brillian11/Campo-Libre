package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

data class KolibriChannel(
    val id: String,
    val name: String,
    val description: String,
    val languages: List<String>,
    val totalResources: Int,
    val publishedSizeBytes: Long,
    val version: Int,
    val lastUpdated: String,
    val thumbnailUrl: String?
) {
    val dbDownloadUrl: String
        get() = "https://studio.learningequality.org/content/databases/$id.sqlite3"

    val dbDownloadUrls: List<String>
        get() = listOf(
            "https://studio.learningequality.org/content/databases/$id.sqlite3",
            "https://studio.learningequality.org/content/databases/${id.lowercase()}.sqlite3"
        ).distinct()

    val primaryLanguage: String
        get() = languages.firstOrNull()?.uppercase() ?: "MUL"

    val sizeLabel: String
        get() = when {
            publishedSizeBytes >= 1_073_741_824L -> "%.2f GB".format(publishedSizeBytes / 1_073_741_824f)
            publishedSizeBytes >= 1_048_576L -> "%.1f MB".format(publishedSizeBytes / 1_048_576f)
            publishedSizeBytes >= 1024L -> "${publishedSizeBytes / 1024L} KB"
            else -> "On-demand"
        }

    val indexSizeHint: String
        get() = when {
            totalResources >= 10_000 -> "Index ~15–60 MB"
            totalResources >= 2_000 -> "Index ~5–20 MB"
            totalResources >= 300 -> "Index ~1–8 MB"
            else -> "Index < 2 MB"
        }
}

/**
 * Queries Learning Equality Kolibri Studio public channels API:
 * https://studio.learningequality.org/api/public/v1/channels
 * Caches the channel directory briefly in memory so category/search filtering is instant.
 */
object KolibriCatalogClient {
    private const val CHANNELS_API = "https://studio.learningequality.org/api/public/v1/channels"
    private const val STUDIO_BASE = "https://studio.learningequality.org"
    private const val CACHE_TTL_MS = 15L * 60L * 1000L

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedAtMs: Long = 0L

    @Volatile
    private var cachedChannels: List<KolibriChannel> = emptyList()

    suspend fun fetchChannels(
        query: String = "",
        languageCode2: String = ""
    ): Result<List<KolibriChannel>> = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            val all = if (cachedChannels.isNotEmpty() && (now - cachedAtMs) < CACHE_TTL_MS) {
                cachedChannels
            } else {
                val req = Request.Builder()
                    .url(CHANNELS_API)
                    .header("User-Agent", "CampoLibreAndroid/1.0")
                    .header("Accept", "application/json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Kolibri Studio HTTP ${resp.code}")
                    val raw = resp.body?.string().orEmpty()
                    val parsed = parseChannelsJson(raw)
                    cachedChannels = parsed
                    cachedAtMs = System.currentTimeMillis()
                    parsed
                }
            }

            val q = query.trim().lowercase()
            val lang = languageCode2.trim().lowercase()

            all.asSequence()
                .filter { ch ->
                    val nonEmpty = ch.totalResources > 0
                    val langMatch = lang.isBlank() ||
                        ch.languages.isEmpty() ||
                        ch.languages.any { it.lowercase().startsWith(lang) }
                    val queryMatch = q.isBlank() ||
                        ch.name.lowercase().contains(q) ||
                        ch.description.lowercase().contains(q) ||
                        ch.id.lowercase().startsWith(q)
                    nonEmpty && langMatch && queryMatch
                }
                .sortedWith(
                    compareByDescending<KolibriChannel> {
                        if (q.isNotBlank() && it.name.lowercase().contains(q)) 1 else 0
                    }.thenByDescending {
                        if (q.isBlank() && it.name.contains("Khan", true) || it.name.contains("PhET", true) || it.name.contains("CK-12", true)) 1 else 0
                    }.thenByDescending { it.totalResources }
                        .thenBy { it.name.lowercase() }
                )
                .take(100)
                .toList()
        }
    }

    suspend fun fetchChannelById(rawId: String): Result<KolibriChannel> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = rawId.trim().lowercase()
            require(cleanId.matches(Regex("^[a-f0-9]{16,64}$"))) {
                "Enter a valid Kolibri channel ID (32 hex characters)."
            }
            val existing = cachedChannels.firstOrNull { it.id.equals(cleanId, ignoreCase = true) }
            if (existing != null) return@runCatching existing

            val req = Request.Builder()
                .url("$STUDIO_BASE/api/public/v1/channels/lookup/$cleanId")
                .header("User-Agent", "CampoLibreAndroid/1.0")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty().trim()
                    val parsed = if (raw.startsWith("[")) parseChannelsJson(raw) else parseChannelsJson("[$raw]")
                    parsed.firstOrNull()?.let { return@runCatching it }
                }
            }
            // Fallback: build a minimal descriptor so the user can download the SQLite DB directly by ID.
            KolibriChannel(
                id = cleanId,
                name = "Kolibri Channel ${cleanId.take(8)}",
                description = "Added directly by Kolibri channel ID.",
                languages = emptyList(),
                totalResources = 0,
                publishedSizeBytes = 0L,
                version = 1,
                lastUpdated = "",
                thumbnailUrl = null
            )
        }
    }

    private fun parseChannelsJson(raw: String): List<KolibriChannel> {
        val arr = JSONArray(raw)
        val out = ArrayList<KolibriChannel>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val name = obj.optString("name").trim()
            if (id.isBlank() || name.isBlank()) continue
            val desc = obj.optString("description").trim()
            val totalResources = obj.optInt("total_resource_count", 0)
            val pubSize = obj.optLong("published_size", 0L)
            val version = obj.optInt("version", 1)
            val lastUpdated = obj.optString("last_updated").trim()
            val rawThumb = obj.optString("thumbnail").trim()
            val normalizedThumb = when {
                rawThumb.isBlank() -> null
                rawThumb.startsWith("http://", true) || rawThumb.startsWith("https://", true) -> rawThumb
                rawThumb.startsWith("data:image", true) -> rawThumb
                rawThumb.startsWith("/") -> "$STUDIO_BASE$rawThumb"
                else -> "$STUDIO_BASE/$rawThumb"
            }
            val langsArr = obj.optJSONArray("included_languages")
            val langs = buildList {
                if (langsArr != null) {
                    for (j in 0 until langsArr.length()) {
                        val code = langsArr.optString(j).trim()
                        if (code.isNotBlank()) add(code)
                    }
                }
            }
            out.add(
                KolibriChannel(
                    id = id,
                    name = name,
                    description = desc,
                    languages = langs,
                    totalResources = totalResources,
                    publishedSizeBytes = pubSize,
                    version = version,
                    lastUpdated = lastUpdated,
                    thumbnailUrl = normalizedThumb
                )
            )
        }
        return out
    }
}
