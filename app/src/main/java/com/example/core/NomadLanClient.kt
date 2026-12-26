package com.example.core

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DiscoveredNomadPeer(
    val serviceName: String,
    val host: String,
    val port: Int
) {
    val baseUrl: String get() = "http://$host:$port"
}

data class RemoteServerInfo(
    val baseUrl: String,
    val serverName: String,
    val authRequired: Boolean,
    val allowUploads: Boolean,
    val docCount: Int,
    val packCount: Int,
    val token: String = ""
)

data class RemoteSharedDoc(
    val id: Long,
    val title: String,
    val category: String,
    val sourceKind: String,
    val license: String,
    val byteSize: Long,
    val isFile: Boolean,
    val downloadUrl: String,
    val hostName: String
)

data class RemoteSharedPack(
    val id: String,
    val title: String,
    val summary: String,
    val license: String,
    val byteSize: Long,
    val downloadUrl: String,
    val hostName: String
)

data class RemoteDocChunk(
    val heading: String,
    val content: String
)

data class RemoteDocDetail(
    val id: Long,
    val title: String,
    val category: String,
    val sourceKind: String,
    val license: String,
    val byteSize: Long,
    val isPdf: Boolean,
    val downloadUrl: String,
    val chunks: List<RemoteDocChunk>
)

/**
 * Discovers and connects to peer NOMAD Field Servers on the same Wi-Fi network.
 * Supports password authentication, reading remote documents inline, saving shared
 * books/guides to local Library, and pushing local files to a peer server.
 */
object NomadLanClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private var nsdManager: NsdManager? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val _discoveredPeers = MutableStateFlow<List<DiscoveredNomadPeer>>(emptyList())
    val discoveredPeers: StateFlow<List<DiscoveredNomadPeer>> = _discoveredPeers.asStateFlow()

    fun startDiscovery(context: Context) {
        stopDiscovery()
        _discoveredPeers.value = emptyList()
        runCatching {
            val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) = Unit
                override fun onDiscoveryStopped(serviceType: String) = Unit
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    _discoveredPeers.value = _discoveredPeers.value.filterNot {
                        it.serviceName == serviceInfo.serviceName
                    }
                }
                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (!serviceInfo.serviceType.contains("_nomadfield")) return
                    @Suppress("DEPRECATION")
                    runCatching {
                        mgr.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) = Unit
                            override fun onServiceResolved(info: NsdServiceInfo) {
                                @Suppress("DEPRECATION")
                                val host = info.host?.hostAddress ?: return
                                val peer = DiscoveredNomadPeer(
                                    serviceName = info.serviceName ?: "Campo Libre Peer",
                                    host = host,
                                    port = info.port
                                )
                                val current = _discoveredPeers.value.filterNot {
                                    it.host == peer.host && it.port == peer.port
                                }
                                _discoveredPeers.value = current + peer
                            }
                        })
                    }
                }
            }
            nsdManager = mgr
            discoveryListener = listener
            mgr.discoverServices(NomadFieldServer.NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stopDiscovery() {
        runCatching {
            discoveryListener?.let { nsdManager?.stopServiceDiscovery(it) }
        }
        discoveryListener = null
    }

    fun normalizeBaseUrl(rawInput: String): String {
        val trimmed = rawInput.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val withoutScheme = withScheme.substringAfter("://")
        return if (withoutScheme.contains(':')) withScheme else "$withScheme:8765"
    }

    suspend fun connect(rawUrl: String, password: String): Result<RemoteServerInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val base = normalizeBaseUrl(rawUrl)
            require(base.isNotBlank()) { "Enter a Wi-Fi IP or server URL" }
            val infoReq = Request.Builder().url("$base/api/info").build()
            val infoJson = httpClient.newCall(infoReq).execute().use { resp ->
                check(resp.isSuccessful) { "Server returned HTTP ${resp.code}" }
                JSONObject(resp.body?.string() ?: error("Empty response"))
            }
            val authRequired = infoJson.optBoolean("authRequired", false)
            var token = ""
            if (authRequired) {
                require(password.isNotBlank()) { "Password required for this server" }
                val authBody = JSONObject().put("password", password).toString()
                    .toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
                val authReq = Request.Builder().url("$base/api/auth").post(authBody).build()
                val authJson = httpClient.newCall(authReq).execute().use { resp ->
                    check(resp.isSuccessful) { if (resp.code == 401) "Incorrect server password" else "Auth HTTP ${resp.code}" }
                    JSONObject(resp.body?.string() ?: error("Empty auth response"))
                }
                token = authJson.optString("token")
            }
            RemoteServerInfo(
                baseUrl = base,
                serverName = infoJson.optString("serverName", "Campo Libre Hub"),
                authRequired = authRequired,
                allowUploads = infoJson.optBoolean("allowUploads", false),
                docCount = infoJson.optInt("docCount", 0),
                packCount = infoJson.optInt("packCount", 0),
                token = token
            )
        }
    }

    suspend fun fetchLibrary(server: RemoteServerInfo): Result<Pair<List<RemoteSharedDoc>, List<RemoteSharedPack>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${server.baseUrl}/api/library")
                    .apply { if (server.token.isNotBlank()) header("Authorization", "Bearer ${server.token}") }
                    .build()
                val json = httpClient.newCall(req).execute().use { resp ->
                    check(resp.isSuccessful) { if (resp.code == 401) "Session locked — reconnect with password" else "HTTP ${resp.code}" }
                    JSONObject(resp.body?.string() ?: error("Empty library"))
                }
                val docs = buildList {
                    val arr = json.optJSONArray("docs") ?: return@buildList
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            RemoteSharedDoc(
                                id = o.optLong("id"),
                                title = o.optString("title"),
                                category = o.optString("category", "Shared"),
                                sourceKind = o.optString("sourceKind", "FIELD_GUIDE"),
                                license = o.optString("license", "Shared"),
                                byteSize = o.optLong("byteSize", 0L),
                                isFile = o.optBoolean("isFile", false),
                                downloadUrl = server.baseUrl + o.optString("downloadUrl"),
                                hostName = o.optString("hostName", server.serverName)
                            )
                        )
                    }
                }
                val packs = buildList {
                    val arr = json.optJSONArray("packs") ?: return@buildList
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            RemoteSharedPack(
                                id = o.optString("id"),
                                title = o.optString("title"),
                                summary = o.optString("summary"),
                                license = o.optString("license", "OpenZIM"),
                                byteSize = o.optLong("byteSize", 0L),
                                downloadUrl = server.baseUrl + o.optString("downloadUrl"),
                                hostName = o.optString("hostName", server.serverName)
                            )
                        )
                    }
                }
                docs to packs
            }
        }

    suspend fun fetchDocDetail(server: RemoteServerInfo, docId: Long): Result<RemoteDocDetail> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${server.baseUrl}/api/doc/$docId")
                    .apply { if (server.token.isNotBlank()) header("Authorization", "Bearer ${server.token}") }
                    .build()
                val o = httpClient.newCall(req).execute().use { resp ->
                    check(resp.isSuccessful) { "HTTP ${resp.code}" }
                    JSONObject(resp.body?.string() ?: error("Empty document"))
                }
                val chunks = buildList {
                    val arr = o.optJSONArray("chunks") ?: return@buildList
                    for (i in 0 until arr.length()) {
                        val c = arr.getJSONObject(i)
                        add(RemoteDocChunk(c.optString("heading"), c.optString("content")))
                    }
                }
                RemoteDocDetail(
                    id = o.optLong("id"),
                    title = o.optString("title"),
                    category = o.optString("category"),
                    sourceKind = o.optString("sourceKind"),
                    license = o.optString("license"),
                    byteSize = o.optLong("byteSize", 0L),
                    isPdf = o.optBoolean("isPdf", false),
                    downloadUrl = server.baseUrl + o.optString("downloadUrl"),
                    chunks = chunks
                )
            }
        }

    suspend fun downloadDocToCache(
        context: Context,
        server: RemoteServerInfo,
        doc: RemoteSharedDoc
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(doc.downloadUrl)
                .apply { if (server.token.isNotBlank()) header("Authorization", "Bearer ${server.token}") }
                .build()
            val dir = File(context.cacheDir, "lan_downloads").apply { mkdirs() }
            val ext = when (doc.sourceKind) {
                "USER_PDF" -> "pdf"
                "USER_EPUB" -> "epub"
                else -> "md"
            }
            val safe = doc.title.replace(Regex("[^a-zA-Z0-9._ -]+"), " ").trim().replace(Regex("\\s+"), "_").take(56).ifBlank { "shared_doc" }
            val target = File(dir, "$safe.$ext")
            downloadClient.newCall(req).execute().use { resp ->
                check(resp.isSuccessful) { "Download HTTP ${resp.code}" }
                val body = resp.body ?: error("Empty download")
                FileOutputStream(target).use { fos -> body.byteStream().copyTo(fos) }
            }
            target
        }
    }

    suspend fun uploadFileToServer(
        server: RemoteServerInfo,
        file: File,
        displayName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(server.allowUploads) { "Host server has disabled uploads" }
            val encName = URLEncoder.encode(displayName, "UTF-8")
            val body = file.asRequestBody("application/octet-stream".toMediaTypeOrNull())
            val req = Request.Builder()
                .url("${server.baseUrl}/api/upload")
                .header("X-Filename", encName)
                .apply { if (server.token.isNotBlank()) header("Authorization", "Bearer ${server.token}") }
                .post(body)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string() ?: "{}")
                check(resp.isSuccessful) { json.optString("error", "Upload HTTP ${resp.code}") }
                json.optString("title", displayName)
            }
        }
    }

    suspend fun fetchRemoteZimInfo(
        server: RemoteServerInfo,
        packId: String
    ): Result<RemoteZimInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val encId = URLEncoder.encode(packId, "UTF-8").replace("+", "%20")
            val req = Request.Builder()
                .url("${server.baseUrl}/api/zim/$encId/info")
                .apply { if (server.token.isNotBlank()) header("Authorization", "Bearer ${server.token}") }
                .build()
            val o = httpClient.newCall(req).execute().use { resp ->
                check(resp.isSuccessful) { "ZIM info HTTP ${resp.code}" }
                JSONObject(resp.body?.string() ?: error("Empty ZIM info"))
            }
            RemoteZimInfo(
                id = o.optString("id", packId),
                title = o.optString("title", packId),
                summary = o.optString("summary"),
                license = o.optString("license", "OpenZIM"),
                byteSize = o.optLong("byteSize", 0L),
                articleCount = o.optLong("articleCount", 0L),
                hasMainPage = o.optBoolean("hasMainPage", false),
                mainTitle = o.optString("mainTitle"),
                mainUrl = server.baseUrl + o.optString("mainUrl", "/zim/$encId/"),
                indexUrl = server.baseUrl + o.optString("indexUrl", "/zim/$encId/_index"),
                downloadUrl = server.baseUrl + o.optString("downloadUrl", "/api/download/pack/$encId")
            )
        }
    }

    suspend fun searchRemoteZimArticles(
        server: RemoteServerInfo,
        packId: String,
        query: String = "",
        limit: Int = 50
    ): Result<List<RemoteZimArticle>> = withContext(Dispatchers.IO) {
        runCatching {
            val encId = URLEncoder.encode(packId, "UTF-8").replace("+", "%20")
            val encQ = URLEncoder.encode(query.trim(), "UTF-8")
            val req = Request.Builder()
                .url("${server.baseUrl}/api/zim/$encId/articles?limit=$limit&q=$encQ")
                .apply { if (server.token.isNotBlank()) header("Authorization", "Bearer ${server.token}") }
                .build()
            val o = httpClient.newCall(req).execute().use { resp ->
                check(resp.isSuccessful) { "ZIM articles HTTP ${resp.code}" }
                JSONObject(resp.body?.string() ?: error("Empty article list"))
            }
            val arr = o.optJSONArray("articles") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val relView = item.optString("viewUrl")
                    val relThumb = item.optString("thumbUrl")
                    add(
                        RemoteZimArticle(
                            entryIndex = item.optInt("entryIndex", -1),
                            namespace = item.optString("namespace", "C"),
                            url = item.optString("url"),
                            title = item.optString("title"),
                            mimeType = item.optString("mimeType", "text/html"),
                            viewUrl = server.baseUrl + relView,
                            thumbUrl = if (relThumb.isNotBlank()) server.baseUrl + relThumb else null
                        )
                    )
                }
            }
        }
    }

    suspend fun fetchRemoteResource(
        server: RemoteServerInfo,
        targetUrl: String
    ): Result<Pair<String, ByteArray>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(targetUrl)
                .apply { if (server.token.isNotBlank()) header("Authorization", "Bearer ${server.token}") }
                .build()
            httpClient.newCall(req).execute().use { resp ->
                check(resp.isSuccessful) { "HTTP ${resp.code}" }
                val mime = resp.header("Content-Type") ?: "application/octet-stream"
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                mime to bytes
            }
        }
    }

    fun fetchRemoteResourceBlocking(
        server: RemoteServerInfo,
        targetUrl: String
    ): Pair<String, ByteArray>? = runCatching {
        val req = Request.Builder()
            .url(targetUrl)
            .apply { if (server.token.isNotBlank()) header("Authorization", "Bearer ${server.token}") }
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val mime = resp.header("Content-Type") ?: "application/octet-stream"
            val bytes = resp.body?.bytes() ?: return@runCatching null
            mime to bytes
        }
    }.getOrNull()

    suspend fun downloadRemoteZimPack(
        context: Context,
        server: RemoteServerInfo,
        pack: RemoteSharedPack,
        preferredVolumeId: String = StorageLocationManager.PREF_AUTO,
        onProgress: (Int) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val destDir = StorageLocationManager.resolveWritablePacksDir(context, "zim", preferredVolumeId)
            val cleanBase = pack.title
                .replace(Regex("[^a-zA-Z0-9._ -]+"), " ")
                .trim()
                .replace(Regex("\\s+"), "_")
                .take(48)
                .ifBlank { pack.id.replace(Regex("[^a-zA-Z0-9._-]+"), "_") }
            val finalFile = File(destDir, "$cleanBase.zim")
            val partFile = File(destDir, "$cleanBase.zim.part")

            val req = Request.Builder()
                .url(pack.downloadUrl)
                .apply { if (server.token.isNotBlank()) header("Authorization", "Bearer ${server.token}") }
                .build()

            downloadClient.newCall(req).execute().use { resp ->
                check(resp.isSuccessful) { "ZIM download HTTP ${resp.code}" }
                val body = resp.body ?: error("Empty ZIM download")
                val total = body.contentLength().takeIf { it > 0L } ?: pack.byteSize
                FileOutputStream(partFile).use { fos ->
                    val input = body.byteStream()
                    val buf = ByteArray(64 * 1024)
                    var copied = 0L
                    var lastPct = -1
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        fos.write(buf, 0, r)
                        copied += r
                        if (total > 0L) {
                            val pct = ((copied * 100L) / total).toInt().coerceIn(0, 99)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                    fos.flush()
                }
            }
            val inspected = ZimInspector.inspectFile(partFile)
            check(inspected.isValid) {
                partFile.delete()
                "Downloaded file is not a valid OpenZIM archive"
            }
            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            onProgress(100)
            finalFile
        }
    }
}

data class RemoteZimInfo(
    val id: String,
    val title: String,
    val summary: String,
    val license: String,
    val byteSize: Long,
    val articleCount: Long,
    val hasMainPage: Boolean,
    val mainTitle: String,
    val mainUrl: String,
    val indexUrl: String,
    val downloadUrl: String
)

data class RemoteZimArticle(
    val entryIndex: Int,
    val namespace: String,
    val url: String,
    val title: String,
    val mimeType: String,
    val viewUrl: String,
    val thumbUrl: String? = null
)
