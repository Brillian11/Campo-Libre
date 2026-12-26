package com.example.core

import android.app.DownloadManager
import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class TranslatorLanguage(
    val code: String,
    val name: String,
    val nativeName: String
)

data class OfflineTranslationResult(
    val translatedText: String,
    val sourceCode: String,
    val targetCode: String,
    val sourceLabel: String,
    val modelDownloaded: Boolean
)

data class IpRegionDetection(
    val countryCode: String,
    val countryName: String,
    val languageCode: String
)

/**
 * Real offline sentence/context translator powered by ML Kit On-Device Translation.
 * Uses RemoteModelManager to inspect, download, and delete all available ML Kit language models
 * so translations run completely offline without cloud API calls, plus IP geolocation to
 * automatically pre-download the local language pack when online.
 */
object OfflineTranslatorEngine {

    private const val PREFS_NAME = "nomad_offline_translator_prefs"
    private const val KEY_SOURCE_LANG = "source_lang"
    private const val KEY_TARGET_LANG = "target_lang"
    private const val KEY_USER_SELECTED_PAIR = "user_selected_pair"
    private const val KEY_HISTORY = "lookup_history"
    private const val KEY_IP_COUNTRY_CODE = "ip_country_code"
    private const val KEY_IP_COUNTRY_NAME = "ip_country_name"
    private const val KEY_IP_LANG_CODE = "ip_lang_code"
    private const val KEY_IP_LAST_CHECK_MS = "ip_last_check_ms"
    private const val KEY_SKIPPED_AUTO_LANGS = "skipped_auto_langs"
    private const val IP_REFRESH_INTERVAL_MS = 60 * 60 * 1000L
    private const val MAX_HISTORY = 12

    private val customDisplayNames = mapOf(
        "tl" to "Tagalog (Filipino)",
        "ht" to "Haitian Creole",
        "he" to "Hebrew",
        "id" to "Indonesian",
        "zh" to "Chinese"
    )

    val supportedLanguages: List<TranslatorLanguage> by lazy {
        TranslateLanguage.getAllLanguages()
            .distinct()
            .map { code ->
                val locale = Locale.forLanguageTag(code)
                val english = customDisplayNames[code]
                    ?: locale.getDisplayLanguage(Locale.ENGLISH)
                        .takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
                        ?.replaceFirstChar { it.titlecase(Locale.ENGLISH) }
                    ?: code.uppercase(Locale.US)
                val native = locale.getDisplayLanguage(locale)
                    .takeIf { it.isNotBlank() }
                    ?.replaceFirstChar { it.titlecase(locale) }
                    ?: english
                TranslatorLanguage(
                    code = code,
                    name = english,
                    nativeName = native
                )
            }
            .sortedBy { it.name.lowercase(Locale.ENGLISH) }
    }

    private val modelManager: RemoteModelManager by lazy { RemoteModelManager.getInstance() }
    private val translatorCache = LinkedHashMap<String, Translator>()
    private val autoDownloadMutex = Mutex()
    private val downloadJoinMutex = Mutex()
    private val activeDownloads = ConcurrentHashMap<String, Deferred<Result<Unit>>>()
    private val ipClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    private val _downloadedLangs = MutableStateFlow<Set<String>>(emptySet())
    val downloadedLangs: StateFlow<Set<String>> = _downloadedLangs.asStateFlow()

    private val _downloadingLangs = MutableStateFlow<Set<String>>(emptySet())
    val downloadingLangs: StateFlow<Set<String>> = _downloadingLangs.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Map<String, Int>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Int>> = _downloadProgress.asStateFlow()

    private val _ipRegion = MutableStateFlow<IpRegionDetection?>(null)
    val ipRegion: StateFlow<IpRegionDetection?> = _ipRegion.asStateFlow()

    fun findLanguage(code: String): TranslatorLanguage {
        return supportedLanguages.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: supportedLanguages.firstOrNull { it.code == TranslateLanguage.ENGLISH }
            ?: supportedLanguages.first()
    }

    private fun findLanguageOrNull(code: String?): TranslatorLanguage? {
        if (code.isNullOrBlank()) return null
        val norm = code.lowercase(Locale.US).substringBefore('-').substringBefore('_')
        return supportedLanguages.firstOrNull { it.code.equals(norm, ignoreCase = true) }
    }

    fun loadPair(context: Context): Pair<String, String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedIpLang = prefs.getString(KEY_IP_LANG_CODE, null)
        val defaultSrc = cachedIpLang
            ?.takeIf { it != TranslateLanguage.ENGLISH && findLanguageOrNull(it) != null }
            ?: TranslateLanguage.INDONESIAN
        val src = prefs.getString(KEY_SOURCE_LANG, defaultSrc) ?: defaultSrc
        val tgt = prefs.getString(KEY_TARGET_LANG, TranslateLanguage.ENGLISH) ?: TranslateLanguage.ENGLISH
        return src to tgt
    }

    fun hasUserSelectedPair(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_USER_SELECTED_PAIR, false)
    }

    fun savePair(
        context: Context,
        sourceCode: String,
        targetCode: String,
        userInitiated: Boolean = true
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SOURCE_LANG, sourceCode)
            .putString(KEY_TARGET_LANG, targetCode)
            .apply {
                if (userInitiated) putBoolean(KEY_USER_SELECTED_PAIR, true)
            }
            .apply()
    }

    fun loadCachedIpRegion(context: Context): IpRegionDetection? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cc = prefs.getString(KEY_IP_COUNTRY_CODE, null).orEmpty()
        val cn = prefs.getString(KEY_IP_COUNTRY_NAME, null).orEmpty()
        val lc = prefs.getString(KEY_IP_LANG_CODE, null).orEmpty()
        if (cc.isBlank() || lc.isBlank()) return null
        return IpRegionDetection(cc, cn.ifBlank { cc }, lc).also {
            if (_ipRegion.value == null) _ipRegion.value = it
        }
    }

    fun loadHistory(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HISTORY, "") ?: ""
        return raw.split("\n").map { it.trim() }.filter { it.isNotBlank() }.distinct().take(MAX_HISTORY)
    }

    fun pushHistory(context: Context, query: String): List<String> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return loadHistory(context)
        val updated = (listOf(trimmed) + loadHistory(context).filterNot { it.equals(trimmed, ignoreCase = true) })
            .take(MAX_HISTORY)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HISTORY, updated.joinToString("\n"))
            .apply()
        return updated
    }

    fun clearHistory(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_HISTORY)
            .apply()
    }

    suspend fun getDownloadedLanguageCodes(): Set<String> = withContext(Dispatchers.IO) {
        val codes = runCatching {
            val models = modelManager.getDownloadedModels(TranslateRemoteModel::class.java).awaitTask()
            models.map { it.language }.toSet()
        }.getOrDefault(emptySet())
        _downloadedLangs.value = codes
        codes
    }

    suspend fun downloadLanguageModel(
        langCode: String,
        requireWifi: Boolean = false,
        context: Context? = null,
        clearSkipFlag: Boolean = true
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (context != null && clearSkipFlag) {
            unmarkAutoDownloadSkipped(context, langCode)
        }
        val existing = activeDownloads[langCode]
        if (existing != null && existing.isActive) {
            return@withContext existing.await()
        }

        val deferred = downloadJoinMutex.withLock {
            val recheck = activeDownloads[langCode]
            if (recheck != null && recheck.isActive) {
                recheck
            } else {
                async {
                    performDownloadLanguageModel(
                        langCode = langCode,
                        requireWifi = requireWifi,
                        context = context
                    )
                }.also { activeDownloads[langCode] = it }
            }
        }
        try {
            deferred.await()
        } finally {
            downloadJoinMutex.withLock {
                if (activeDownloads[langCode] === deferred) {
                    activeDownloads.remove(langCode)
                }
            }
        }
    }

    private suspend fun performDownloadLanguageModel(
        langCode: String,
        requireWifi: Boolean,
        context: Context?
    ): Result<Unit> {
        _downloadingLangs.value = _downloadingLangs.value + langCode
        _downloadProgress.value = _downloadProgress.value + (langCode to 0)
        try {
            val model = TranslateRemoteModel.Builder(langCode).build()
            val alreadyPresent = runCatching {
                modelManager.isModelDownloaded(model).awaitTask()
            }.getOrDefault(false)
            if (alreadyPresent) {
                _downloadProgress.value = _downloadProgress.value + (langCode to 100)
                getDownloadedLanguageCodes()
                return Result.success(Unit)
            }

            val dm = context?.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            val baselineIds = if (dm != null) queryActiveDownloadIds(dm) else emptySet()
            val downloadedObserved = CompletableDeferred<Unit>()

            val result = coroutineScope {
                val monitorJob = launch {
                    val startMs = System.currentTimeMillis()
                    var tick = 0
                    while (isActive) {
                        val dmStatus = if (dm != null) {
                            readMlKitDownloadStatus(dm, baselineIds, langCode)
                        } else null
                        if (dmStatus?.failedMessage != null) {
                            // Play Services / DownloadManager reported an explicit failure
                            _downloadProgress.value = _downloadProgress.value + (langCode to (_downloadProgress.value[langCode] ?: 0))
                        }

                        // Periodically verify via ML Kit directly because GMS downloads often complete
                        // before the Task callback resolves or without exposing UID-owned DownloadManager rows.
                        if (tick % 5 == 4) {
                            val nowDownloaded = runCatching {
                                modelManager.isModelDownloaded(model).awaitTask()
                            }.getOrDefault(false)
                            if (nowDownloaded) {
                                _downloadProgress.value = _downloadProgress.value + (langCode to 100)
                                downloadedObserved.complete(Unit)
                                break
                            }
                        }

                        val realPct = dmStatus?.progressPct
                        val pct = realPct ?: run {
                            val elapsedSec = (System.currentTimeMillis() - startMs) / 1000f
                            // Smooth indicator up to 92% over ~45s while Play Services downloads ~30 MB
                            ((1.0 - kotlin.math.exp((-elapsedSec / 14.0).toDouble())) * 92.0)
                                .toInt()
                                .coerceIn(3, 92)
                        }
                        val prev = _downloadProgress.value[langCode] ?: 0
                        if (pct > prev || realPct != null) {
                            _downloadProgress.value = _downloadProgress.value + (langCode to pct)
                        }
                        tick++
                        delay(300L)
                    }
                }
                try {
                    val conditions = DownloadConditions.Builder().apply {
                        if (requireWifi) requireWifi()
                    }.build()
                    val downloadTaskDeferred = async {
                        runCatching {
                            modelManager.download(model, conditions).awaitTask()
                        }
                    }
                    val observedWin = async {
                        downloadedObserved.await()
                        Result.success(Unit)
                    }
                    val finished = withTimeoutOrNull(120_000L) {
                        kotlinx.coroutines.selects.select<Result<Unit>> {
                            downloadTaskDeferred.onAwait { res -> res.map { } }
                            observedWin.onAwait { res -> res }
                        }
                    }
                    when {
                        finished != null -> {
                            if (finished.isSuccess) {
                                _downloadProgress.value = _downloadProgress.value + (langCode to 100)
                            }
                            finished
                        }
                        runCatching { modelManager.isModelDownloaded(model).awaitTask() }.getOrDefault(false) -> {
                            _downloadProgress.value = _downloadProgress.value + (langCode to 100)
                            Result.success(Unit)
                        }
                        else -> {
                            downloadTaskDeferred.cancel()
                            Result.failure(
                                IllegalStateException("Download timed out for ${findLanguage(langCode).name}. Check connection and tap Download to retry.")
                            )
                        }
                    }
                } finally {
                    monitorJob.cancel()
                }
            }
            getDownloadedLanguageCodes()
            return result
        } finally {
            _downloadingLangs.value = _downloadingLangs.value - langCode
            _downloadProgress.value = _downloadProgress.value - langCode
        }
    }

    private data class MlKitDmStatus(
        val progressPct: Int? = null,
        val failedMessage: String? = null
    )

    private fun queryActiveDownloadIds(dm: DownloadManager): Set<Long> = runCatching {
        val ids = HashSet<Long>()
        val query = DownloadManager.Query()
        dm.query(query)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
            if (idIdx >= 0) {
                while (cursor.moveToNext()) {
                    ids.add(cursor.getLong(idIdx))
                }
            }
        }
        ids
    }.getOrDefault(emptySet())

    private fun readMlKitDownloadStatus(
        dm: DownloadManager,
        baselineIds: Set<Long>,
        langCode: String
    ): MlKitDmStatus? = runCatching {
        val query = DownloadManager.Query().setFilterByStatus(
            DownloadManager.STATUS_RUNNING or
                DownloadManager.STATUS_PENDING or
                DownloadManager.STATUS_PAUSED or
                DownloadManager.STATUS_FAILED
        )
        dm.query(query)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
            val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val reasonIdx = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
            val titleIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val uriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_URI)
            val dlIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            var fallbackPct: Int? = null
            var failedMsg: String? = null
            while (cursor.moveToNext()) {
                val id = if (idIdx >= 0) cursor.getLong(idIdx) else -1L
                val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else 0
                val reason = if (reasonIdx >= 0) cursor.getInt(reasonIdx) else 0
                val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty() else ""
                val uri = if (uriIdx >= 0) cursor.getString(uriIdx).orEmpty() else ""
                val downloaded = if (dlIdx >= 0) cursor.getLong(dlIdx) else 0L
                val total = if (totalIdx >= 0) cursor.getLong(totalIdx) else -1L
                val isDirectMatch = uri.contains(langCode, ignoreCase = true) ||
                    title.contains(langCode, ignoreCase = true) ||
                    uri.contains("translate", ignoreCase = true) ||
                    title.contains("translate", ignoreCase = true)
                if (status == DownloadManager.STATUS_FAILED && (isDirectMatch || id !in baselineIds)) {
                    failedMsg = "Download failed (code $reason)"
                    continue
                }
                if (total > 0L) {
                    val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 99)
                    if (isDirectMatch) return@use MlKitDmStatus(progressPct = pct)
                    if (id !in baselineIds && fallbackPct == null) {
                        fallbackPct = pct
                    }
                }
            }
            if (fallbackPct != null || failedMsg != null) {
                MlKitDmStatus(progressPct = fallbackPct, failedMessage = failedMsg)
            } else null
        }
    }.getOrNull()

    suspend fun deleteLanguageModel(
        langCode: String,
        context: Context? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val result = runCatching {
            // Close cached translators referencing this model before deleting.
            synchronized(translatorCache) {
                val keysToDrop = translatorCache.keys.filter { it.startsWith("${langCode}_") || it.endsWith("_${langCode}") }
                keysToDrop.forEach { key ->
                    runCatching { translatorCache.remove(key)?.close() }
                }
            }
            val model = TranslateRemoteModel.Builder(langCode).build()
            modelManager.deleteDownloadedModel(model).awaitTask()
            if (context != null) {
                markAutoDownloadSkipped(context, langCode)
            }
            Unit
        }
        getDownloadedLanguageCodes()
        result
    }

    /**
     * Detects the user's country and local language via device IP address and automatically
     * downloads the corresponding ML Kit offline pack when not yet present on device.
     */
    suspend fun autoDownloadLocalPackByIp(
        context: Context,
        forceRefreshIp: Boolean = false
    ): IpRegionDetection? = withContext(Dispatchers.IO) {
        autoDownloadMutex.withLock {
            val downloaded = getDownloadedLanguageCodes()
            val detected = detectIpRegion(context, forceRefreshIp) ?: return@withLock null
            _ipRegion.value = detected

            val localCode = detected.languageCode
            val isSupported = findLanguageOrNull(localCode) != null
            if (!hasUserSelectedPair(context) && isSupported) {
                val defaultSrc = if (localCode == TranslateLanguage.ENGLISH) {
                    TranslateLanguage.INDONESIAN
                } else {
                    localCode
                }
                val defaultTgt = TranslateLanguage.ENGLISH
                savePair(context, defaultSrc, defaultTgt, userInitiated = false)
            }

            if (
                isSupported &&
                localCode != TranslateLanguage.ENGLISH &&
                localCode !in downloaded &&
                !isAutoDownloadSkipped(context, localCode)
            ) {
                downloadLanguageModel(localCode, requireWifi = false, context = context, clearSkipFlag = false)
            }
            detected
        }
    }

    private fun detectIpRegion(context: Context, forceRefresh: Boolean): IpRegionDetection? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cached = loadCachedIpRegion(context)
        val lastCheck = prefs.getLong(KEY_IP_LAST_CHECK_MS, 0L)
        if (!forceRefresh && cached != null && (System.currentTimeMillis() - lastCheck) < IP_REFRESH_INTERVAL_MS) {
            return cached
        }

        val fresh = queryIpWhoIs() ?: queryIpApiCo() ?: queryCountryIs()
        if (fresh != null) {
            prefs.edit()
                .putString(KEY_IP_COUNTRY_CODE, fresh.countryCode)
                .putString(KEY_IP_COUNTRY_NAME, fresh.countryName)
                .putString(KEY_IP_LANG_CODE, fresh.languageCode)
                .putLong(KEY_IP_LAST_CHECK_MS, System.currentTimeMillis())
                .apply()
            return fresh
        }
        return cached
    }

    private fun queryIpWhoIs(): IpRegionDetection? = runCatching {
        val req = Request.Builder()
            .url("https://ipwho.is/")
            .header("User-Agent", "CampoLibreAndroid/1.0")
            .build()
        ipClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string().orEmpty()
            val json = JSONObject(body)
            if (!json.optBoolean("success", true)) return@runCatching null
            val countryCode = json.optString("country_code").uppercase(Locale.US)
            if (countryCode.isBlank()) return@runCatching null
            val countryName = json.optString("country").ifBlank { countryCode }
            val langCode = resolveTranslatorLanguage(countryCode, preferredLangsHeader = null)
            IpRegionDetection(countryCode, countryName, langCode)
        }
    }.getOrNull()

    private fun queryIpApiCo(): IpRegionDetection? = runCatching {
        val req = Request.Builder()
            .url("https://ipapi.co/json/")
            .header("User-Agent", "CampoLibreAndroid/1.0")
            .build()
        ipClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string().orEmpty()
            val json = JSONObject(body)
            val countryCode = json.optString("country_code").uppercase(Locale.US)
            if (countryCode.isBlank()) return@runCatching null
            val countryName = json.optString("country_name").ifBlank { countryCode }
            val langs = json.optString("languages").takeIf { it.isNotBlank() }
            val langCode = resolveTranslatorLanguage(countryCode, preferredLangsHeader = langs)
            IpRegionDetection(countryCode, countryName, langCode)
        }
    }.getOrNull()

    private fun queryCountryIs(): IpRegionDetection? = runCatching {
        val req = Request.Builder()
            .url("https://api.country.is/")
            .header("User-Agent", "CampoLibreAndroid/1.0")
            .build()
        ipClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string().orEmpty()
            val json = JSONObject(body)
            val countryCode = json.optString("country").uppercase(Locale.US)
            if (countryCode.isBlank()) return@runCatching null
            val langCode = resolveTranslatorLanguage(countryCode, preferredLangsHeader = null)
            IpRegionDetection(countryCode, countryCode, langCode)
        }
    }.getOrNull()

    private val extraCountryLangMap = mapOf(
        "UA" to TranslateLanguage.UKRAINIAN,
        "RO" to TranslateLanguage.ROMANIAN,
        "CZ" to TranslateLanguage.CZECH,
        "HU" to TranslateLanguage.HUNGARIAN,
        "GR" to TranslateLanguage.GREEK,
        "CY" to TranslateLanguage.GREEK,
        "FI" to TranslateLanguage.FINNISH,
        "SE" to TranslateLanguage.SWEDISH,
        "NO" to TranslateLanguage.NORWEGIAN,
        "DK" to TranslateLanguage.DANISH,
        "IL" to TranslateLanguage.HEBREW,
        "IR" to TranslateLanguage.PERSIAN,
        "PK" to TranslateLanguage.URDU,
        "BD" to TranslateLanguage.BENGALI,
        "PH" to TranslateLanguage.TAGALOG,
        "TZ" to TranslateLanguage.SWAHILI,
        "KE" to TranslateLanguage.SWAHILI,
        "BG" to TranslateLanguage.BULGARIAN,
        "HR" to TranslateLanguage.CROATIAN,
        "SK" to TranslateLanguage.SLOVAK,
        "SI" to TranslateLanguage.SLOVENIAN,
        "AL" to TranslateLanguage.ALBANIAN,
        "EE" to TranslateLanguage.ESTONIAN,
        "LV" to TranslateLanguage.LATVIAN,
        "LT" to TranslateLanguage.LITHUANIAN,
        "IS" to TranslateLanguage.ICELANDIC,
        "MT" to TranslateLanguage.MALTESE,
        "GE" to TranslateLanguage.GEORGIAN,
        "MK" to TranslateLanguage.MACEDONIAN,
        "BY" to TranslateLanguage.BELARUSIAN,
        "HT" to TranslateLanguage.HAITIAN_CREOLE
    )

    private fun resolveTranslatorLanguage(countryCode: String, preferredLangsHeader: String?): String {
        val byExtra = extraCountryLangMap[countryCode.uppercase(Locale.US)]
        findLanguageOrNull(byExtra)?.let { return it.code }
        val byCountry = StoreLanguageManager.findByCountryCode(countryCode)?.code2
        findLanguageOrNull(byCountry)?.let { return it.code }
        if (!preferredLangsHeader.isNullOrBlank()) {
            preferredLangsHeader.split(",").forEach { tag ->
                findLanguageOrNull(tag.trim())?.let { return it.code }
            }
        }
        return TranslateLanguage.ENGLISH
    }

    private fun isAutoDownloadSkipped(context: Context, langCode: String): Boolean {
        val set = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_SKIPPED_AUTO_LANGS, emptySet()) ?: emptySet()
        return langCode in set
    }

    private fun markAutoDownloadSkipped(context: Context, langCode: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = (prefs.getStringSet(KEY_SKIPPED_AUTO_LANGS, emptySet()) ?: emptySet()) + langCode
        prefs.edit().putStringSet(KEY_SKIPPED_AUTO_LANGS, next).apply()
    }

    private fun unmarkAutoDownloadSkipped(context: Context, langCode: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = (prefs.getStringSet(KEY_SKIPPED_AUTO_LANGS, emptySet()) ?: emptySet()) - langCode
        prefs.edit().putStringSet(KEY_SKIPPED_AUTO_LANGS, next).apply()
    }

    /**
     * Translates text strictly using downloaded on-device ML Kit models (never hits the network implicitly).
     * If either model is missing, returns a failure so the UI can prompt the user to download the pack.
     */
    suspend fun translateOffline(
        text: String,
        sourceCode: String,
        targetCode: String
    ): Result<OfflineTranslationResult> = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter text to translate."))
        }
        if (sourceCode == targetCode) {
            return@withContext Result.success(
                OfflineTranslationResult(
                    translatedText = trimmed,
                    sourceCode = sourceCode,
                    targetCode = targetCode,
                    sourceLabel = "Same language",
                    modelDownloaded = true
                )
            )
        }
        runCatching {
            val downloaded = getDownloadedLanguageCodes()
            val needSrc = sourceCode != TranslateLanguage.ENGLISH && sourceCode !in downloaded
            val needTgt = targetCode != TranslateLanguage.ENGLISH && targetCode !in downloaded
            if (needSrc || needTgt) {
                val missing = buildList {
                    if (needSrc) add(findLanguage(sourceCode).name)
                    if (needTgt) add(findLanguage(targetCode).name)
                }
                throw IllegalStateException("Pack required: ${missing.joinToString(" & ")}")
            }
            val translator = getOrCreateTranslator(sourceCode, targetCode)
            // Models are verified local above, so downloadModelIfNeeded resolves instantly offline.
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).awaitTask()
            val translated = translator.translate(trimmed).awaitTask()
            OfflineTranslationResult(
                translatedText = translated,
                sourceCode = sourceCode,
                targetCode = targetCode,
                sourceLabel = "${sourceCode.uppercase()} → ${targetCode.uppercase()}",
                modelDownloaded = true
            )
        }
    }

    private fun getOrCreateTranslator(sourceCode: String, targetCode: String): Translator {
        val key = "${sourceCode}_${targetCode}"
        return synchronized(translatorCache) {
            translatorCache.getOrPut(key) {
                val options = TranslatorOptions.Builder()
                    .setSourceLanguage(sourceCode)
                    .setTargetLanguage(targetCode)
                    .build()
                Translation.getClient(options)
            }
        }
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}
