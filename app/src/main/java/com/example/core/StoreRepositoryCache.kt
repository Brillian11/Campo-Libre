package com.example.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class CachedStorePayload<T>(
    val data: T,
    val updatedAtMs: Long,
    val isFresh: Boolean
)

/**
 * Offline disk cache for Store repositories (Kiwix OpenZIM catalog, Hugging Face GGUF models
 * & files, and Open-Access Research results).
 *
 * After the first load, catalogs are stored under `filesDir/store_repo_cache/` so reopening the
 * app displays Store listings instantly with zero wait, while a 24-hour staleness window keeps
 * entries up-to-date via background daily sync.
 */
object StoreRepositoryCache {
    const val ONE_DAY_MS: Long = 24L * 60L * 60L * 1000L
    private const val CACHE_DIR = "store_repo_cache"
    private const val META_FILE = "cache_meta.json"
    private const val DEFAULT_KIWIX_FILE = "default_kiwix.json"
    private const val DEFAULT_HF_MODELS_FILE = "default_hf_models.json"
    private const val DEFAULT_RESEARCH_FILE = "default_research.json"

    private val ioMutex = Mutex()

    private fun cacheDir(context: Context): File =
        File(context.filesDir, CACHE_DIR).apply { if (!exists()) mkdirs() }

    private fun shaKey(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }

    private fun isFresh(updatedAtMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
        updatedAtMs > 0L && (nowMs - updatedAtMs) in 0L until ONE_DAY_MS

    suspend fun getLastDailySyncMs(context: Context): Long = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            readMetaLocked(context).optLong("lastDailySyncMs", 0L)
        }
    }

    suspend fun isDailySyncDue(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = getLastDailySyncMs(context)
        return last <= 0L || (nowMs - last) >= ONE_DAY_MS
    }

    suspend fun markDailySyncDone(context: Context, nowMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val meta = readMetaLocked(context)
                meta.put("lastDailySyncMs", nowMs)
                writeFileAtomically(File(cacheDir(context), META_FILE), meta.toString())
            }
        }

    // --- Kiwix OpenZIM Catalog ---

    suspend fun getKiwix(context: Context, query: String, language: String): CachedStorePayload<List<KiwixCatalogEntry>>? =
        withContext(Dispatchers.IO) {
            val file = File(cacheDir(context), "kiwix_${shaKey("${query.trim().lowercase()}|${language.trim().lowercase()}")}.json")
            readKiwixFile(file)
        }

    suspend fun loadDefaultKiwix(context: Context): CachedStorePayload<List<KiwixCatalogEntry>>? =
        withContext(Dispatchers.IO) {
            readKiwixFile(File(cacheDir(context), DEFAULT_KIWIX_FILE))
        }

    suspend fun putKiwix(
        context: Context,
        query: String,
        language: String,
        items: List<KiwixCatalogEntry>,
        saveAsDefault: Boolean = false
    ) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        val payload = JSONObject().apply {
            put("updatedAtMs", now)
            put("query", query.trim())
            put("language", language.trim())
            put("items", JSONArray().apply {
                items.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("title", e.title)
                        put("summary", e.summary)
                        put("language", e.language)
                        put("category", e.category)
                        put("updated", e.updated)
                        put("articleCount", e.articleCount)
                        put("sizeBytes", e.sizeBytes)
                        put("downloadUrl", e.downloadUrl)
                        put("thumbnailUrl", e.thumbnailUrl ?: "")
                    })
                }
            })
        }.toString()

        ioMutex.withLock {
            val dir = cacheDir(context)
            writeFileAtomically(
                File(dir, "kiwix_${shaKey("${query.trim().lowercase()}|${language.trim().lowercase()}")}.json"),
                payload
            )
            if (saveAsDefault || !File(dir, DEFAULT_KIWIX_FILE).exists()) {
                writeFileAtomically(File(dir, DEFAULT_KIWIX_FILE), payload)
            }
        }
    }

    private fun readKiwixFile(file: File): CachedStorePayload<List<KiwixCatalogEntry>>? {
        if (!file.exists()) return null
        return runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val updatedAt = obj.optLong("updatedAtMs", 0L)
            val arr = obj.optJSONArray("items") ?: return null
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val title = o.optString("title")
                    val dlUrl = o.optString("downloadUrl")
                    if (title.isBlank() || dlUrl.isBlank()) continue
                    add(
                        KiwixCatalogEntry(
                            id = id.ifBlank { dlUrl },
                            title = title,
                            summary = o.optString("summary"),
                            language = o.optString("language", "eng"),
                            category = o.optString("category", "zim"),
                            updated = o.optString("updated"),
                            articleCount = o.optLong("articleCount", 0L),
                            sizeBytes = o.optLong("sizeBytes", 0L),
                            downloadUrl = dlUrl,
                            thumbnailUrl = o.optString("thumbnailUrl").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
            if (list.isEmpty()) null
            else CachedStorePayload(list, updatedAt, isFresh(updatedAt))
        }.getOrNull()
    }

    // --- Hugging Face GGUF Models ---

    suspend fun getHfModels(context: Context, query: String): CachedStorePayload<List<HfGgufModel>>? =
        withContext(Dispatchers.IO) {
            val file = File(cacheDir(context), "hf_models_${shaKey(query.trim().lowercase())}.json")
            readHfModelsFile(file)
        }

    suspend fun loadDefaultHfModels(context: Context): CachedStorePayload<List<HfGgufModel>>? =
        withContext(Dispatchers.IO) {
            readHfModelsFile(File(cacheDir(context), DEFAULT_HF_MODELS_FILE))
        }

    suspend fun putHfModels(
        context: Context,
        query: String,
        items: List<HfGgufModel>,
        saveAsDefault: Boolean = false
    ) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        val payload = JSONObject().apply {
            put("updatedAtMs", now)
            put("query", query.trim())
            put("items", JSONArray().apply {
                items.forEach { m ->
                    put(JSONObject().apply {
                        put("repoId", m.repoId)
                        put("author", m.author)
                        put("displayName", m.displayName)
                        put("downloads", m.downloads)
                        put("likes", m.likes)
                        put("licenseTag", m.licenseTag)
                        put("isLicenseRestricted", m.isLicenseRestricted)
                    })
                }
            })
        }.toString()

        ioMutex.withLock {
            val dir = cacheDir(context)
            writeFileAtomically(File(dir, "hf_models_${shaKey(query.trim().lowercase())}.json"), payload)
            if (saveAsDefault || !File(dir, DEFAULT_HF_MODELS_FILE).exists()) {
                writeFileAtomically(File(dir, DEFAULT_HF_MODELS_FILE), payload)
            }
        }
    }

    private fun readHfModelsFile(file: File): CachedStorePayload<List<HfGgufModel>>? {
        if (!file.exists()) return null
        return runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val updatedAt = obj.optLong("updatedAtMs", 0L)
            val arr = obj.optJSONArray("items") ?: return null
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val repoId = o.optString("repoId")
                    if (repoId.isBlank()) continue
                    add(
                        HfGgufModel(
                            repoId = repoId,
                            author = o.optString("author"),
                            displayName = o.optString("displayName"),
                            downloads = o.optLong("downloads", 0L),
                            likes = o.optInt("likes", 0),
                            licenseTag = o.optString("licenseTag", "Check repo"),
                            isLicenseRestricted = o.optBoolean("isLicenseRestricted", false)
                        )
                    )
                }
            }
            if (list.isEmpty()) null
            else CachedStorePayload(list, updatedAt, isFresh(updatedAt))
        }.getOrNull()
    }

    // --- Hugging Face Repo GGUF Files ---

    suspend fun getHfFiles(context: Context, repoId: String): CachedStorePayload<List<HfGgufFile>>? =
        withContext(Dispatchers.IO) {
            val file = File(cacheDir(context), "hf_files_${shaKey(repoId.trim().lowercase())}.json")
            if (!file.exists()) return@withContext null
            runCatching {
                val obj = JSONObject(file.readText(Charsets.UTF_8))
                val updatedAt = obj.optLong("updatedAtMs", 0L)
                val arr = obj.optJSONArray("items") ?: return@withContext null
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val fileName = o.optString("fileName")
                        val dlUrl = o.optString("downloadUrl")
                        if (fileName.isBlank() || dlUrl.isBlank()) continue
                        add(
                            HfGgufFile(
                                repoId = o.optString("repoId", repoId),
                                fileName = fileName,
                                sizeBytes = o.optLong("sizeBytes", 0L),
                                downloadUrl = dlUrl,
                                quantHint = o.optString("quantHint", "GGUF"),
                                remoteSha256 = o.optString("remoteSha256").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
                if (list.isEmpty()) null
                else CachedStorePayload(list, updatedAt, isFresh(updatedAt))
            }.getOrNull()
        }

    suspend fun putHfFiles(context: Context, repoId: String, files: List<HfGgufFile>) =
        withContext(Dispatchers.IO) {
            if (files.isEmpty()) return@withContext
            val now = System.currentTimeMillis()
            val payload = JSONObject().apply {
                put("updatedAtMs", now)
                put("repoId", repoId)
                put("items", JSONArray().apply {
                    files.forEach { f ->
                        put(JSONObject().apply {
                            put("repoId", f.repoId)
                            put("fileName", f.fileName)
                            put("sizeBytes", f.sizeBytes)
                            put("downloadUrl", f.downloadUrl)
                            put("quantHint", f.quantHint)
                            put("remoteSha256", f.remoteSha256 ?: "")
                        })
                    }
                })
            }.toString()
            ioMutex.withLock {
                writeFileAtomically(File(cacheDir(context), "hf_files_${shaKey(repoId.trim().lowercase())}.json"), payload)
            }
        }

    // --- Open-Access Research & Books ---

    suspend fun getResearch(
        context: Context,
        query: String,
        source: ResearchSource,
        lang2: String,
        lang3: String
    ): CachedStorePayload<ResearchSearchResponse>? = withContext(Dispatchers.IO) {
        val key = "${query.trim().lowercase()}|${source.id}|${lang2.lowercase()}|${lang3.lowercase()}"
        readResearchFile(File(cacheDir(context), "research_${shaKey(key)}.json"))
    }

    suspend fun loadDefaultResearch(context: Context): CachedStorePayload<ResearchSearchResponse>? =
        withContext(Dispatchers.IO) {
            readResearchFile(File(cacheDir(context), DEFAULT_RESEARCH_FILE))
        }

    suspend fun putResearch(
        context: Context,
        query: String,
        source: ResearchSource,
        lang2: String,
        lang3: String,
        response: ResearchSearchResponse,
        saveAsDefault: Boolean = false
    ) = withContext(Dispatchers.IO) {
        if (response.items.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        val key = "${query.trim().lowercase()}|${source.id}|${lang2.lowercase()}|${lang3.lowercase()}"
        val payload = JSONObject().apply {
            put("updatedAtMs", now)
            put("warnings", JSONArray().apply { response.sourceWarnings.forEach { put(it) } })
            put("items", JSONArray().apply {
                response.items.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("title", p.title)
                        put("authors", p.authors)
                        put("year", p.year)
                        put("source", p.source.name)
                        put("abstractText", p.abstractText)
                        put("pdfUrl", p.pdfUrl ?: "")
                        put("landingUrl", p.landingUrl ?: "")
                        put("doi", p.doi ?: "")
                        put("license", p.license ?: "")
                        put("language", p.language ?: "")
                        put("formatLabel", p.formatLabel)
                        put("thumbnailUrl", p.thumbnailUrl ?: "")
                    })
                }
            })
        }.toString()

        ioMutex.withLock {
            val dir = cacheDir(context)
            writeFileAtomically(File(dir, "research_${shaKey(key)}.json"), payload)
            if (saveAsDefault || !File(dir, DEFAULT_RESEARCH_FILE).exists()) {
                writeFileAtomically(File(dir, DEFAULT_RESEARCH_FILE), payload)
            }
        }
    }

    private fun readResearchFile(file: File): CachedStorePayload<ResearchSearchResponse>? {
        if (!file.exists()) return null
        return runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val updatedAt = obj.optLong("updatedAtMs", 0L)
            val warnArr = obj.optJSONArray("warnings")
            val warnings = buildList {
                if (warnArr != null) {
                    for (i in 0 until warnArr.length()) {
                        warnArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            val arr = obj.optJSONArray("items") ?: return null
            val items = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title")
                    if (title.isBlank()) continue
                    val src = runCatching { ResearchSource.valueOf(o.optString("source")) }.getOrNull()
                        ?: ResearchSource.OPENALEX
                    add(
                        ResearchPaperItem(
                            id = o.optString("id"),
                            title = title,
                            authors = o.optString("authors"),
                            year = o.optString("year"),
                            source = src,
                            abstractText = o.optString("abstractText"),
                            pdfUrl = o.optString("pdfUrl").takeIf { it.isNotBlank() },
                            landingUrl = o.optString("landingUrl").takeIf { it.isNotBlank() },
                            doi = o.optString("doi").takeIf { it.isNotBlank() },
                            license = o.optString("license").takeIf { it.isNotBlank() },
                            language = o.optString("language").takeIf { it.isNotBlank() },
                            formatLabel = o.optString("formatLabel", "PDF"),
                            thumbnailUrl = o.optString("thumbnailUrl").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
            if (items.isEmpty()) null
            else CachedStorePayload(ResearchSearchResponse(items, warnings), updatedAt, isFresh(updatedAt))
        }.getOrNull()
    }

    /**
     * Background daily refresh across all primary Store repositories (Kiwix OpenZIM,
     * Hugging Face GGUF models, and Open-Access Research) so opening the app stays instant.
     */
    suspend fun syncDefaultRepositories(
        context: Context,
        preferredLang2: String = "en",
        preferredLang3: String = "eng"
    ): Boolean = withContext(Dispatchers.IO) {
        var anyUpdated = false

        // 1. Kiwix primary catalog
        KiwixCatalogClient.fetchCatalog(query = "wikipedia", language = preferredLang3, count = 20).onSuccess { list ->
            if (list.isNotEmpty()) {
                putKiwix(context, "wikipedia", preferredLang3, list, saveAsDefault = true)
                anyUpdated = true
            }
        }

        // 2. Hugging Face primary GGUF catalog
        HuggingFaceModelClient.searchGgufModels("SmolLM2-360M").onSuccess { list ->
            if (list.isNotEmpty()) {
                putHfModels(context, "SmolLM2-360M", list, saveAsDefault = true)
                anyUpdated = true
            }
        }

        // 3. Open-Access Research default catalog
        val res = OpenResearchClient.search(
            query = "first aid survival",
            source = ResearchSource.ALL,
            lang2 = preferredLang2,
            lang3 = preferredLang3
        )
        if (res.items.isNotEmpty()) {
            putResearch(
                context = context,
                query = "first aid survival",
                source = ResearchSource.ALL,
                lang2 = preferredLang2,
                lang3 = preferredLang3,
                response = res,
                saveAsDefault = true
            )
            anyUpdated = true
        }

        if (anyUpdated) {
            markDailySyncDone(context)
        }
        anyUpdated
    }

    private fun readMetaLocked(context: Context): JSONObject {
        val f = File(cacheDir(context), META_FILE)
        if (!f.exists()) return JSONObject()
        return runCatching { JSONObject(f.readText(Charsets.UTF_8)) }.getOrElse { JSONObject() }
    }

    private fun writeFileAtomically(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }
}
