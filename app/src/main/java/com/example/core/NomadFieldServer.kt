package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.ParcelFileDescriptor
import android.util.Log
import com.example.data.FieldGuideLanguages
import com.example.data.db.DocumentChunkEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.PackEntryEntity
import com.example.ui.components.FieldGuideDiagramRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class NomadServerConfig(
    val serverName: String = "Campo Libre Hub",
    val port: Int = 8765,
    val lockEnabled: Boolean = false,
    val passwordSaltHex: String = "",
    val passwordHashHex: String = "",
    val allowUploads: Boolean = true
) {
    val hasPassword: Boolean get() = passwordSaltHex.isNotBlank() && passwordHashHex.isNotBlank()
    val isPasswordLocked: Boolean get() = lockEnabled && hasPassword
}

data class NomadServerStatus(
    val isRunning: Boolean = false,
    val serverName: String = "Campo Libre Hub",
    val port: Int = 8765,
    val localIp: String = "",
    val isLocked: Boolean = false,
    val allowUploads: Boolean = true,
    val requestCount: Int = 0,
    val receivedFilesCount: Int = 0,
    val errorMessage: String? = null
) {
    val url: String get() = if (localIp.isNotBlank()) "http://$localIp:$port" else "http://localhost:$port"
}

interface NomadServerDataBridge {
    suspend fun getDocs(): List<KnowledgeDocEntity>
    suspend fun getChunksForDoc(docId: Long): List<DocumentChunkEntity>
    suspend fun getZimPacks(): List<PackEntryEntity>
    suspend fun getKolibriPacks(): List<PackEntryEntity> = emptyList()
    fun preferLightTheme(): Boolean = false
    suspend fun onFileUploaded(tempFile: File, originalName: String): Result<String>
}

object ServerPasswordCrypto {
    private val rng = SecureRandom()

    fun createCredential(rawPassword: String): Pair<String, String> {
        val salt = ByteArray(16)
        rng.nextBytes(salt)
        val saltHex = salt.toHex()
        return saltHex to hash(rawPassword, saltHex)
    }

    fun verify(rawPassword: String, saltHex: String, expectedHashHex: String): Boolean {
        if (saltHex.isBlank() || expectedHashHex.isBlank()) return false
        val actual = hash(rawPassword, saltHex).toByteArray(Charsets.US_ASCII)
        val expected = expectedHashHex.toByteArray(Charsets.US_ASCII)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun hash(password: String, saltHex: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(saltHex.toByteArray(Charsets.UTF_8))
        md.update(password.toByteArray(Charsets.UTF_8))
        var digest = md.digest()
        // Lightweight key stretching suitable for Android without blocking UI
        repeat(2000) {
            md.reset()
            md.update(digest)
            digest = md.digest()
        }
        return digest.toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}

/**
 * Embedded LAN HTTP server ("Kiwix Server on steroids") with:
 * - Zero-config NSD/mDNS advertisement (_nomadfield._tcp.)
 * - Optional salted password lock + HttpOnly session cookie / Bearer tokens
 * - Responsive mobile + desktop Web UI matching NOMAD Field's aesthetic
 * - Native in-browser OpenZIM reader & asset server (/zim/:packId/...)
 * - Inline PDF, image, audio/video, HTML, and text viewing with HTTP Range & HEAD
 * - Structured EPUB chapter extraction endpoint for native browser reading
 * - Two-way sharing: browsers & peer apps can upload files directly into this Library
 */
class NomadFieldServer(
    private val context: Context,
    private val dataBridge: NomadServerDataBridge
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var acceptJob: Job? = null
    private var serverSocket: ServerSocket? = null
    private var activeConfig = NomadServerConfig()
    private val validTokens = ConcurrentHashMap<String, Long>()
    private val zimReaderCache = ConcurrentHashMap<String, ZimArchiveReader>()
    private val zimOpenLock = Any()
    private val pdfRenderLock = Any()
    private val pdfInfoCache = ConcurrentHashMap<String, Pair<Int, List<Float>>>()
    private var nsdManager: NsdManager? = null
    private var nsdListener: NsdManager.RegistrationListener? = null

    private val _status = MutableStateFlow(NomadServerStatus())
    val status: StateFlow<NomadServerStatus> = _status.asStateFlow()

    @Synchronized
    fun start(config: NomadServerConfig): Result<NomadServerStatus> = runCatching {
        stopInternal(stopService = false)
        activeConfig = config
        validTokens.clear()
        val ip = detectLocalIpv4().orEmpty()
        val sock = ServerSocket(config.port)
        serverSocket = sock

        val newStatus = NomadServerStatus(
            isRunning = true,
            serverName = config.serverName,
            port = config.port,
            localIp = ip,
            isLocked = config.isPasswordLocked,
            allowUploads = config.allowUploads
        )
        _status.value = newStatus

        NomadServerService.startOrUpdate(
            context,
            title = "${config.serverName} · ${newStatus.url}",
            subtitle = if (config.isPasswordLocked) "Password protected on Wi-Fi" else "Open on local Wi-Fi"
        )
        registerNsd(config.serverName, config.port)

        acceptJob = scope.launch {
            while (!sock.isClosed) {
                val client = runCatching { sock.accept() }.getOrNull() ?: break
                launch { handleClient(client) }
            }
        }
        newStatus
    }.onFailure { err ->
        _status.value = _status.value.copy(
            isRunning = false,
            errorMessage = err.message ?: "Could not bind port ${config.port}"
        )
    }

    @Synchronized
    fun stop() {
        stopInternal(stopService = true)
    }

    private fun stopInternal(stopService: Boolean) {
        unregisterNsd()
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        validTokens.clear()
        closeAllZimReaders()
        if (stopService) {
            NomadServerService.stop(context)
        }
        _status.value = _status.value.copy(isRunning = false, errorMessage = null)
    }

    private fun closeAllZimReaders() {
        synchronized(zimOpenLock) {
            zimReaderCache.values.forEach { reader -> runCatching { reader.close() } }
            zimReaderCache.clear()
        }
    }

    private fun getOrOpenZimReader(file: File): ZimArchiveReader? {
        val key = runCatching { file.canonicalPath }.getOrNull() ?: return null
        val cached = zimReaderCache[key]
        if (cached != null) {
            if (file.exists()) return cached
            synchronized(zimOpenLock) {
                zimReaderCache.remove(key)?.let { runCatching { it.close() } }
            }
            return null
        }
        return synchronized(zimOpenLock) {
            zimReaderCache[key]?.let { return@synchronized it }
            val opened = runBlockingSafe { ZimArchiveReader.open(file).getOrNull() } ?: return@synchronized null
            // Keep at most 4 open ZIM readers simultaneously to bound memory usage.
            if (zimReaderCache.size >= 4) {
                val oldestKey = zimReaderCache.keys.firstOrNull()
                if (oldestKey != null) {
                    zimReaderCache.remove(oldestKey)?.let { runCatching { it.close() } }
                }
            }
            zimReaderCache[key] = opened
            opened
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 25_000
                val input = BufferedInputStream(s.getInputStream())
                val output = BufferedOutputStream(s.getOutputStream())

                val reqLine = readAsciiLine(input) ?: return
                val parts = reqLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0].uppercase(Locale.US)
                val isHead = method == "HEAD"
                val rawTarget = parts[1]
                val path = rawTarget.substringBefore('?')
                val queryMap = parseQuery(rawTarget.substringAfter('?', ""))

                val headers = mutableMapOf<String, String>()
                while (true) {
                    val line = readAsciiLine(input) ?: break
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        headers[line.substring(0, colon).trim().lowercase(Locale.US)] =
                            line.substring(colon + 1).trim()
                    }
                }

                _status.value = _status.value.copy(requestCount = _status.value.requestCount + 1)

                when {
                    method == "OPTIONS" -> sendSimple(output, 204, "No Content", "text/plain", ByteArray(0), headOnly = true)
                    (method == "GET" || isHead) && (path == "/" || path == "/index.html") -> {
                        val initialTheme = resolveRequestTheme(queryMap, headers)
                        val themedHtml = NomadServerWebUi.INDEX_HTML
                            .replaceFirst("<html lang=\"en\">", "<html lang=\"en\" data-theme=\"$initialTheme\">")
                        sendSimple(
                            output, 200, "OK", "text/html; charset=utf-8",
                            themedHtml.toByteArray(Charsets.UTF_8),
                            headOnly = isHead
                        )
                    }
                    method == "GET" && path == "/api/info" -> {
                        val docs = runBlockingSafe { dataBridge.getDocs() }.orEmpty()
                        val packs = runBlockingSafe { dataBridge.getZimPacks() }.orEmpty()
                        val kolibriPacks = runBlockingSafe { dataBridge.getKolibriPacks() }.orEmpty()
                        val json = JSONObject()
                            .put("serverName", activeConfig.serverName)
                            .put("authRequired", activeConfig.isPasswordLocked)
                            .put("allowUploads", activeConfig.allowUploads)
                            .put("docCount", docs.size)
                            .put("packCount", packs.size)
                            .put("kolibriCount", kolibriPacks.size)
                            .put("defaultTheme", if (dataBridge.preferLightTheme()) "light" else "dark")
                            .put("version", "1.2")
                        sendJson(output, 200, json.toString())
                    }
                    method == "POST" && path == "/api/auth" -> {
                        val contentLen = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 8192) ?: 0
                        val bodyBytes = readFixedBytes(input, contentLen)
                        val bodyPw = runCatching {
                            JSONObject(bodyBytes.toString(Charsets.UTF_8)).optString("password")
                        }.getOrDefault("")
                        val pw = bodyPw.ifBlank { headers["x-nomad-password"].orEmpty() }
                        if (!activeConfig.isPasswordLocked ||
                            ServerPasswordCrypto.verify(pw, activeConfig.passwordSaltHex, activeConfig.passwordHashHex)
                        ) {
                            val token = UUID.randomUUID().toString().replace("-", "")
                            validTokens[token] = System.currentTimeMillis()
                            val json = JSONObject().put("ok", true).put("token", token)
                            val extra = "Set-Cookie: nomad_session=$token; HttpOnly; SameSite=Strict; Path=/\r\n"
                            sendJson(output, 200, json.toString(), extra)
                        } else {
                            sendJson(output, 401, JSONObject().put("error", "Invalid password").toString())
                        }
                    }
                    method == "GET" && path == "/api/library" -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val docs = runBlockingSafe { dataBridge.getDocs() }.orEmpty()
                        val packs = runBlockingSafe { dataBridge.getZimPacks() }.orEmpty()
                        val docsArr = JSONArray()
                        for (d in docs) {
                            val localFile = d.fileUri?.let { safeExistingFile(it) }
                            val ext = localFile?.extension?.lowercase(Locale.US).orEmpty()
                            val mime = if (localFile != null) mimeForExtension(ext) else "text/html"
                            val viewKind = resolveViewKind(d.sourceKind, ext, localFile != null)
                            val thumbUrl = if (localFile != null && (viewKind == "pdf" || viewKind == "epub" || viewKind == "image")) {
                                "/api/thumb/doc/${d.id}"
                            } else ""
                            docsArr.put(
                                JSONObject()
                                    .put("id", d.id)
                                    .put("title", d.title)
                                    .put("category", d.category)
                                    .put("sourceKind", d.sourceKind)
                                    .put("license", d.license)
                                    .put("byteSize", localFile?.length() ?: d.byteSize)
                                    .put("isFile", localFile != null)
                                    .put("fileExt", ext)
                                    .put("mimeType", mime)
                                    .put("viewKind", viewKind)
                                    .put("thumbUrl", thumbUrl)
                                    .put("viewUrl", "/api/view/doc/${d.id}")
                                    .put("downloadUrl", "/api/download/doc/${d.id}")
                                    .put("hostName", activeConfig.serverName)
                            )
                        }
                        val packsArr = JSONArray()
                        for (p in packs) {
                            val f = p.localFilePath?.let { safeExistingFile(it) }
                            val encId = encodePathSegment(p.id)
                            packsArr.put(
                                JSONObject()
                                    .put("id", p.id)
                                    .put("title", p.name)
                                    .put("summary", p.summary)
                                    .put("license", p.license)
                                    .put("byteSize", f?.length() ?: (p.sizeMb * 1024L * 1024L))
                                    .put("viewUrl", "/zim/$encId/")
                                    .put("infoUrl", "/api/zim/$encId/info")
                                    .put("articlesUrl", "/api/zim/$encId/articles")
                                    .put("iconUrl", "/api/zim/$encId/icon")
                                    .put("downloadUrl", "/api/download/pack/$encId")
                                    .put("hostName", activeConfig.serverName)
                            )
                        }
                        val kolibriPacks = runBlockingSafe { dataBridge.getKolibriPacks() }.orEmpty()
                        val kolibriArr = JSONArray()
                        for (k in kolibriPacks) {
                            val f = k.localFilePath?.let { safeExistingFile(it) }
                            val encId = encodePathSegment(k.id)
                            kolibriArr.put(
                                JSONObject()
                                    .put("id", k.id)
                                    .put("title", k.name)
                                    .put("summary", k.summary)
                                    .put("license", k.license)
                                    .put("version", k.remoteVersion.orEmpty().ifBlank { "1" })
                                    .put("byteSize", f?.length() ?: (k.sizeMb * 1024L * 1024L))
                                    .put("nodesUrl", "/api/kolibri/$encId/nodes")
                                    .put("searchUrl", "/api/kolibri/$encId/search")
                                    .put("downloadUrl", "/api/download/kolibri/$encId")
                                    .put("hostName", activeConfig.serverName)
                            )
                        }
                        val resp = JSONObject()
                            .put("serverName", activeConfig.serverName)
                            .put("docs", docsArr)
                            .put("packs", packsArr)
                            .put("kolibriPacks", kolibriArr)
                        sendJson(output, 200, resp.toString())
                    }
                    method == "GET" && path == "/api/search" -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        handleGlobalSearch(output, queryMap)
                    }
                    (method == "GET" || isHead) && path.startsWith("/api/guide-figure/") -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val figKey = decodePercentPath(path.removePrefix("/api/guide-figure/")).trim()
                        if (!figKey.matches(Regex("^[a-zA-Z0-9_]+$"))) {
                            sendJson(output, 400, JSONObject().put("error", "Invalid figure key").toString())
                            return
                        }
                        val theme = queryMap["theme"]?.takeIf { it == "light" || it == "dark" }
                            ?: parseCookieValue(headers["cookie"], "nomad_theme")?.takeIf { it == "light" || it == "dark" }
                            ?: "dark"
                        val asset = FieldGuideDiagramRegistry.getAssetBytes(context, figKey, isDark = theme != "light")
                        if (asset == null) {
                            sendJson(output, 404, JSONObject().put("error", "Figure not found").toString())
                            return
                        }
                        val (mime, bytes) = asset
                        val extra = buildString {
                            append("Cache-Control: private, max-age=3600\r\n")
                            if (mime.contains("svg", ignoreCase = true)) {
                                append("Content-Security-Policy: $SANDBOX_ASSET_CSP\r\n")
                            }
                        }
                        sendSimple(output, 200, "OK", mime, bytes, extraHeaders = extra, headOnly = isHead)
                    }
                    method == "GET" && path.startsWith("/api/doc/") && path.endsWith("/pdf-info") -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val id = path.removePrefix("/api/doc/").removeSuffix("/pdf-info").toLongOrNull()
                        val doc = id?.let { target ->
                            runBlockingSafe { dataBridge.getDocs().firstOrNull { it.id == target } }
                        }
                        val localFile = doc?.fileUri?.let { safeExistingFile(it) }
                        if (doc == null || localFile == null) {
                            sendJson(output, 404, JSONObject().put("error", "PDF file not found").toString())
                            return
                        }
                        val info = getPdfInfo(localFile)
                        if (info == null) {
                            sendJson(output, 422, JSONObject().put("error", "Could not inspect PDF").toString())
                            return
                        }
                        val ratiosArr = JSONArray()
                        info.second.forEach { ratiosArr.put(it.toDouble()) }
                        val resp = JSONObject()
                            .put("id", doc.id)
                            .put("pageCount", info.first)
                            .put("aspectRatios", ratiosArr)
                        sendJson(output, 200, resp.toString())
                    }
                    (method == "GET" || isHead) && path.startsWith("/api/doc/") &&
                        (path.endsWith("/pdf-page") || path.endsWith("/pdf-thumb")) -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val isThumb = path.endsWith("/pdf-thumb")
                        val idStr = path.removePrefix("/api/doc/")
                            .let { if (isThumb) it.removeSuffix("/pdf-thumb") else it.removeSuffix("/pdf-page") }
                        val id = idStr.toLongOrNull()
                        val doc = id?.let { target ->
                            runBlockingSafe { dataBridge.getDocs().firstOrNull { it.id == target } }
                        }
                        val localFile = doc?.fileUri?.let { safeExistingFile(it) }
                        if (doc == null || localFile == null) {
                            sendJson(output, 404, JSONObject().put("error", "PDF file not found").toString())
                            return
                        }
                        val pageIdx = queryMap["page"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                        val targetWidth = if (isThumb) 200 else (queryMap["width"]?.toIntOrNull()?.coerceIn(480, 1440) ?: 1080)
                        val quality = if (isThumb) 82 else 88
                        val bytes = renderPdfPageBytes(localFile, pageIdx, targetWidth, quality)
                        if (bytes == null || bytes.isEmpty()) {
                            sendJson(output, 422, JSONObject().put("error", "Could not render PDF page").toString())
                            return
                        }
                        sendSimple(
                            output, 200, "OK", "image/jpeg", bytes,
                            extraHeaders = "Cache-Control: private, max-age=86400\r\n",
                            headOnly = isHead
                        )
                    }
                    method == "GET" && path.startsWith("/api/doc/") && path.endsWith("/epub") -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val id = path.removePrefix("/api/doc/").removeSuffix("/epub").toLongOrNull()
                        val doc = id?.let { target ->
                            runBlockingSafe { dataBridge.getDocs().firstOrNull { it.id == target } }
                        }
                        val localFile = doc?.fileUri?.let { safeExistingFile(it) }
                        if (doc == null || localFile == null) {
                            sendJson(output, 404, JSONObject().put("error", "EPUB file not found").toString())
                            return
                        }
                        val parsed = runBlockingSafe { BookDocumentProcessor.parseEpub(localFile, doc.title).getOrNull() }
                        if (parsed == null) {
                            sendJson(output, 422, JSONObject().put("error", "Could not parse EPUB chapters").toString())
                            return
                        }
                        val chArr = JSONArray()
                        parsed.chapters.forEachIndexed { idx, ch ->
                            chArr.put(
                                JSONObject()
                                    .put("index", idx)
                                    .put("title", ch.title)
                                    .put("text", ch.text)
                            )
                        }
                        val resp = JSONObject()
                            .put("id", doc.id)
                            .put("title", parsed.title)
                            .put("author", parsed.author.orEmpty())
                            .put("language", parsed.language.orEmpty())
                            .put("chapterCount", parsed.chapters.size)
                            .put("downloadUrl", "/api/download/doc/${doc.id}")
                            .put("chapters", chArr)
                        sendJson(output, 200, resp.toString())
                    }
                    method == "GET" && path.startsWith("/api/doc/") && path.endsWith("/search") -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val id = path.removePrefix("/api/doc/").removeSuffix("/search").toLongOrNull()
                        val doc = id?.let { target ->
                            runBlockingSafe { dataBridge.getDocs().firstOrNull { it.id == target } }
                        }
                        if (doc == null) {
                            sendJson(output, 404, JSONObject().put("error", "Document not found").toString())
                            return
                        }
                        val q = queryMap["q"].orEmpty().trim()
                        val limit = queryMap["limit"]?.toIntOrNull()?.coerceIn(1, 60) ?: 30
                        val hitsArr = JSONArray()
                        if (q.length >= 2) {
                            val chunks = runBlockingSafe { dataBridge.getChunksForDoc(doc.id) }.orEmpty()
                            val qLower = q.lowercase(Locale.US)
                            chunks.forEachIndexed { idx, c ->
                                if (hitsArr.length() >= limit) return@forEachIndexed
                                val inHead = c.heading.lowercase(Locale.US).contains(qLower)
                                val inBody = c.content.lowercase(Locale.US).contains(qLower)
                                if (inHead || inBody) {
                                    hitsArr.put(
                                        JSONObject()
                                            .put("index", idx)
                                            .put("heading", c.heading)
                                            .put("snippet", buildSearchSnippet(c.content, q))
                                    )
                                }
                            }
                        }
                        sendJson(
                            output,
                            200,
                            JSONObject().put("id", doc.id).put("query", q).put("hits", hitsArr).toString()
                        )
                    }
                    method == "GET" && path.startsWith("/api/doc/") -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val id = path.removePrefix("/api/doc/").toLongOrNull()
                        val allDocs = runBlockingSafe { dataBridge.getDocs() }.orEmpty()
                        val doc = id?.let { target -> allDocs.firstOrNull { it.id == target } }
                        if (doc == null) {
                            sendJson(output, 404, JSONObject().put("error", "Document not found").toString())
                            return
                        }
                        val localFile = doc.fileUri?.let { safeExistingFile(it) }
                        val ext = localFile?.extension?.lowercase(Locale.US).orEmpty()
                        val viewKind = resolveViewKind(doc.sourceKind, ext, localFile != null)
                        val requestedLang = queryMap["lang"]?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }
                        val isFieldGuide = doc.sourceKind == "FIELD_GUIDE"
                        val activeLangCode = if (isFieldGuide) {
                            requestedLang ?: FieldGuideLanguages.detectLanguageForTitle(doc.title)
                        } else "en"
                        val localizedGuide = if (isFieldGuide && requestedLang != null) {
                            FieldGuideLanguages.resolveGuideForServer(doc.title, activeLangCode)
                        } else null
                        val activeLangOpt = FieldGuideLanguages.optionFor(activeLangCode)

                        val resolvedTitle = localizedGuide?.title ?: doc.title
                        val resolvedCategory = localizedGuide?.category ?: doc.category

                        val dbChunks = runBlockingSafe { dataBridge.getChunksForDoc(doc.id) }.orEmpty()
                        val chunkPairs: List<Pair<String, String>> = if (localizedGuide != null && localizedGuide.sections.isNotEmpty()) {
                            localizedGuide.sections
                        } else {
                            dbChunks.map { it.heading to it.content }
                        }

                        val chunksArr = JSONArray()
                        val figuresObj = JSONObject()
                        val figureRegex = Regex("""\[figure:([a-zA-Z0-9_]+)\|([^\]]*)]""")
                        for ((heading, content) in chunkPairs) {
                            chunksArr.put(
                                JSONObject()
                                    .put("heading", heading)
                                    .put("content", content)
                            )
                            figureRegex.findAll(content).forEach { match ->
                                val key = match.groupValues[1]
                                if (!figuresObj.has(key)) {
                                    val spec = FieldGuideDiagramRegistry.resolve(key)
                                    if (spec != null) {
                                        figuresObj.put(
                                            key,
                                            JSONObject()
                                                .put("title", spec.title)
                                                .put("legend", spec.legend)
                                        )
                                    }
                                }
                            }
                        }

                        val relatedArr = JSONArray()
                        allDocs.filter { it.id != doc.id }
                            .sortedByDescending { other ->
                                val sameCat = if (other.category == doc.category) 2 else 0
                                val shared = other.title.lowercase(Locale.US).split(' ')
                                    .count { it.length >= 4 && doc.title.lowercase(Locale.US).contains(it) }
                                sameCat + shared
                            }
                            .take(3)
                            .forEach { rel ->
                                relatedArr.put(
                                    JSONObject()
                                        .put("id", rel.id)
                                        .put("title", rel.title)
                                        .put("category", rel.category)
                                )
                            }

                        val langOptJson = JSONObject()
                            .put("code", activeLangOpt.code)
                            .put("nativeName", activeLangOpt.nativeName)
                            .put("shortBadge", activeLangOpt.shortBadge)
                            .put("categoryLabel", activeLangOpt.categoryLabel)
                            .put("warningLabel", activeLangOpt.warningLabel)
                            .put("checklistLabel", activeLangOpt.checklistLabel)
                            .put("tipLabel", activeLangOpt.tipLabel)

                        val supportedLangsArr = JSONArray()
                        if (isFieldGuide && FieldGuideLanguages.findGuideKeyByTitle(doc.title) != null) {
                            FieldGuideLanguages.SUPPORTED.forEach { opt ->
                                supportedLangsArr.put(
                                    JSONObject()
                                        .put("code", opt.code)
                                        .put("nativeName", opt.nativeName)
                                        .put("englishName", opt.englishName)
                                        .put("shortBadge", opt.shortBadge)
                                )
                            }
                        }

                        val langQuerySuffix = if (isFieldGuide && localizedGuide != null) "?lang=${encodePathSegment(activeLangOpt.code)}" else ""
                        val resp = JSONObject()
                            .put("id", doc.id)
                            .put("title", resolvedTitle)
                            .put("category", resolvedCategory)
                            .put("sourceKind", doc.sourceKind)
                            .put("license", doc.license)
                            .put("sha256", doc.sha256.orEmpty())
                            .put("byteSize", localFile?.length() ?: doc.byteSize)
                            .put("readProgressPct", doc.readProgressPct)
                            .put("isFile", localFile != null)
                            .put("fileExt", ext)
                            .put("isPdf", viewKind == "pdf")
                            .put("viewKind", viewKind)
                            .put("viewUrl", "/api/view/doc/${doc.id}$langQuerySuffix")
                            .put("downloadUrl", "/api/download/doc/${doc.id}$langQuerySuffix")
                            .put("guideLanguageCode", activeLangOpt.code)
                            .put("langOption", langOptJson)
                            .put("supportedLanguages", supportedLangsArr)
                            .put("figures", figuresObj)
                            .put("relatedDocs", relatedArr)
                            .put("chunks", chunksArr)
                        sendJson(output, 200, resp.toString())
                    }
                    (method == "GET" || isHead) && path.startsWith("/api/thumb/doc/") -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val id = path.removePrefix("/api/thumb/doc/").toLongOrNull()
                        val doc = id?.let { target ->
                            runBlockingSafe { dataBridge.getDocs().firstOrNull { it.id == target } }
                        }
                        val thumbBytes = doc?.let { getOrBuildDocThumbnail(it) }
                        if (thumbBytes == null || thumbBytes.isEmpty()) {
                            sendJson(output, 404, JSONObject().put("error", "No thumbnail").toString())
                            return
                        }
                        sendSimple(
                            output, 200, "OK", "image/jpeg", thumbBytes,
                            extraHeaders = "Cache-Control: private, max-age=86400\r\n",
                            headOnly = isHead
                        )
                    }
                    (method == "GET" || isHead) && path.startsWith("/api/view/doc/") -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val id = path.removePrefix("/api/view/doc/").toLongOrNull()
                        val doc = id?.let { target ->
                            runBlockingSafe { dataBridge.getDocs().firstOrNull { it.id == target } }
                        }
                        if (doc == null) {
                            sendJson(output, 404, JSONObject().put("error", "Document not found").toString())
                            return
                        }
                        val localFile = doc.fileUri?.let { safeExistingFile(it) }
                        if (localFile != null) {
                            val ext = localFile.extension.lowercase(Locale.US)
                            val mime = mimeForExtension(ext)
                            val inlineName = sanitizeDownloadName(doc.title, ext.ifBlank { "bin" })
                            val extraHeaders = if (mime.contains("html") || mime.contains("svg") || mime.contains("xml")) {
                                "Content-Security-Policy: $SANDBOX_ASSET_CSP\r\n"
                            } else ""
                            sendFileWithRange(
                                out = output,
                                file = localFile,
                                mime = mime,
                                filename = inlineName,
                                rangeHeader = headers["range"],
                                inline = true,
                                headOnly = isHead,
                                extraHeaders = extraHeaders
                            )
                        } else {
                            val isLight = resolveRequestTheme(queryMap, headers) == "light"
                            val reqLang = queryMap["lang"]?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }
                            val isFieldGuide = doc.sourceKind == "FIELD_GUIDE"
                            val langCode = if (isFieldGuide) {
                                reqLang ?: FieldGuideLanguages.detectLanguageForTitle(doc.title)
                            } else "en"
                            val localized = if (isFieldGuide && reqLang != null) {
                                FieldGuideLanguages.resolveGuideForServer(doc.title, langCode)
                            } else null
                            val dbChunks = runBlockingSafe { dataBridge.getChunksForDoc(doc.id) }.orEmpty()
                            val sections = if (localized != null && localized.sections.isNotEmpty()) {
                                localized.sections
                            } else {
                                dbChunks.map { it.heading to it.content }
                            }
                            val html = buildStandaloneDocHtml(
                                title = localized?.title ?: doc.title,
                                category = localized?.category ?: doc.category,
                                license = doc.license,
                                sections = sections,
                                isLight = isLight,
                                guideLanguageCode = langCode,
                                searchQuery = queryMap["q"].orEmpty()
                            )
                            sendSimple(
                                out = output,
                                code = 200,
                                reason = "OK",
                                contentType = "text/html; charset=utf-8",
                                body = html.toByteArray(Charsets.UTF_8),
                                extraHeaders = "Content-Security-Policy: $SANDBOX_ASSET_CSP\r\n",
                                headOnly = isHead
                            )
                        }
                    }
                    (method == "GET" || isHead) && path.startsWith("/api/download/doc/") -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val id = path.removePrefix("/api/download/doc/").toLongOrNull()
                        val doc = id?.let { target ->
                            runBlockingSafe { dataBridge.getDocs().firstOrNull { it.id == target } }
                        }
                        if (doc == null) {
                            sendJson(output, 404, JSONObject().put("error", "Not found").toString())
                            return
                        }
                        val localFile = doc.fileUri?.let { safeExistingFile(it) }
                        if (localFile != null) {
                            val ext = localFile.extension.lowercase(Locale.US)
                            val mime = mimeForExtension(ext)
                            val dlName = sanitizeDownloadName(doc.title, ext.ifBlank { "bin" })
                            sendFileWithRange(output, localFile, mime, dlName, headers["range"], inline = false, headOnly = isHead)
                        } else {
                            val reqLang = queryMap["lang"]?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotEmpty() }
                            val localized = if (doc.sourceKind == "FIELD_GUIDE" && reqLang != null) {
                                FieldGuideLanguages.resolveGuideForServer(doc.title, reqLang)
                            } else null
                            val dlTitle = localized?.title ?: doc.title
                            val dlCat = localized?.category ?: doc.category
                            val sections = if (localized != null && localized.sections.isNotEmpty()) {
                                localized.sections
                            } else {
                                runBlockingSafe { dataBridge.getChunksForDoc(doc.id) }.orEmpty()
                                    .map { it.heading to it.content }
                            }
                            val md = buildString {
                                append("# $dlTitle\n")
                                append("Category: $dlCat | License: ${doc.license}\n\n")
                                sections.forEach { (heading, content) ->
                                    if (heading.isNotBlank()) append("## $heading\n\n")
                                    append(content.trim()).append("\n\n")
                                }
                            }.toByteArray(Charsets.UTF_8)
                            val dlName = sanitizeDownloadName(dlTitle, "md")
                            sendSimple(
                                output, 200, "OK", "text/markdown; charset=utf-8", md,
                                "Content-Disposition: attachment; filename=\"$dlName\"\r\n",
                                headOnly = isHead
                            )
                        }
                    }
                    (method == "GET" || isHead) && path.startsWith("/api/download/pack/") -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val packId = decodePercentPath(path.removePrefix("/api/download/pack/"))
                        val pack = runBlockingSafe { dataBridge.getZimPacks().firstOrNull { it.id == packId } }
                        val file = pack?.localFilePath?.let { safeExistingFile(it) }
                        if (pack == null || file == null) {
                            sendJson(output, 404, JSONObject().put("error", "Pack not found").toString())
                            return
                        }
                        val dlName = sanitizeDownloadName(pack.name, "zim")
                        sendFileWithRange(output, file, "application/octet-stream", dlName, headers["range"], inline = false, headOnly = isHead)
                    }
                    (method == "GET" || isHead) && path.startsWith("/api/download/kolibri/") -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        val packId = decodePercentPath(path.removePrefix("/api/download/kolibri/"))
                        val pack = runBlockingSafe { dataBridge.getKolibriPacks().firstOrNull { it.id == packId } }
                        val file = pack?.localFilePath?.let { safeExistingFile(it) }
                        if (pack == null || file == null) {
                            sendJson(output, 404, JSONObject().put("error", "Kolibri channel not found").toString())
                            return
                        }
                        val dlName = sanitizeDownloadName(pack.name, "sqlite3")
                        sendFileWithRange(output, file, "application/x-sqlite3", dlName, headers["range"], inline = false, headOnly = isHead)
                    }
                    (method == "GET" || isHead) && path.startsWith("/api/kolibri/") -> {
                        handleKolibriApi(output, path, queryMap, headers, isHead)
                    }
                    method == "GET" && path.startsWith("/api/zim/") -> {
                        handleZimApi(output, path, queryMap, headers)
                    }
                    (method == "GET" || isHead) && (path == "/zim" || path.startsWith("/zim/")) -> {
                        handleZimContent(output, path, queryMap, headers, isHead)
                    }
                    method == "POST" && path == "/api/upload" -> {
                        if (!isAuthorized(headers, queryMap)) {
                            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
                            return
                        }
                        if (!activeConfig.allowUploads) {
                            sendJson(output, 403, JSONObject().put("error", "Uploads are disabled by host").toString())
                            return
                        }
                        val maxBytes = 50L * 1024L * 1024L
                        val contentLen = headers["content-length"]?.toLongOrNull() ?: -1L
                        if (contentLen <= 0L || contentLen > maxBytes) {
                            sendJson(output, 413, JSONObject().put("error", "File must be between 1 byte and 50 MB").toString())
                            return
                        }
                        val rawName = headers["x-filename"]?.let {
                            runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)
                        }.orEmpty().ifBlank { "shared_document.txt" }
                        val safeBase = rawName.replace(Regex("[^a-zA-Z0-9._-]+"), "_").take(80).ifBlank { "shared_document.txt" }
                        val dir = File(context.cacheDir, "lan_incoming").apply { mkdirs() }
                        val tempFile = File(dir, safeBase)
                        FileOutputStream(tempFile).use { fos ->
                            var remaining = contentLen
                            val buf = ByteArray(16 * 1024)
                            while (remaining > 0L) {
                                val toRead = minOf(buf.size.toLong(), remaining).toInt()
                                val r = input.read(buf, 0, toRead)
                                if (r <= 0) break
                                fos.write(buf, 0, r)
                                remaining -= r
                            }
                        }
                        val imported = runBlockingSafe { dataBridge.onFileUploaded(tempFile, safeBase) }
                        runCatching { tempFile.delete() }
                        imported?.onSuccess { savedTitle ->
                            _status.value = _status.value.copy(
                                receivedFilesCount = _status.value.receivedFilesCount + 1
                            )
                            sendJson(output, 200, JSONObject().put("ok", true).put("title", savedTitle).toString())
                        }?.onFailure { err ->
                            sendJson(output, 400, JSONObject().put("error", err.message ?: "Import failed").toString())
                        } ?: sendJson(output, 500, JSONObject().put("error", "Upload failed").toString())
                    }
                    else -> sendJson(output, 404, JSONObject().put("error", "Not found").toString())
                }
            }.onFailure { err ->
                Log.d("NomadFieldServer", "Client closed: ${err.message}")
            }
        }
    }

    private fun handleZimApi(
        output: BufferedOutputStream,
        path: String,
        query: Map<String, String>,
        headers: Map<String, String>
    ) {
        if (!isAuthorized(headers, query)) {
            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
            return
        }
        val tail = path.removePrefix("/api/zim/")
        val rawPackId = tail.substringBefore('/')
        val action = tail.substringAfter('/', "")
        val packId = decodePercentPath(rawPackId)
        val pack = runBlockingSafe { dataBridge.getZimPacks().firstOrNull { it.id == packId } }
        val file = pack?.localFilePath?.let { safeExistingFile(it) }
        val reader = if (pack != null && file != null) getOrOpenZimReader(file) else null
        if (pack == null || file == null || reader == null) {
            sendJson(output, 404, JSONObject().put("error", "OpenZIM archive not found").toString())
            return
        }
        val encId = encodePathSegment(pack.id)

        when (action) {
            "info" -> {
                val main = runBlockingSafe { reader.getMainPage() }
                val indexUrl = "/zim/$encId/_index"
                val mainUrl = main?.let { "/zim/$encId/${it.namespace}/${encodeZimPath(it.url)}" }
                    ?: indexUrl
                val resp = JSONObject()
                    .put("id", pack.id)
                    .put("title", pack.name)
                    .put("summary", pack.summary)
                    .put("license", pack.license)
                    .put("byteSize", file.length())
                    .put("articleCount", reader.header.articleCount.toLong())
                    .put("clusterCount", reader.header.clusterCount.toLong())
                    .put("hasMainPage", main != null)
                    .put("mainTitle", main?.title.orEmpty())
                    .put("mainUrl", mainUrl)
                    .put("indexUrl", indexUrl)
                    .put("iconUrl", "/api/zim/$encId/icon")
                    .put("downloadUrl", "/api/download/pack/$encId")
                sendJson(output, 200, resp.toString())
            }
            "icon" -> {
                val bytes = runBlockingSafe { reader.getPackageIllustration() }
                if (bytes == null || bytes.isEmpty()) {
                    sendJson(output, 404, JSONObject().put("error", "No icon").toString())
                    return
                }
                val mime = detectImageMime(bytes)
                sendSimple(
                    output, 200, "OK", mime, bytes,
                    extraHeaders = "Cache-Control: private, max-age=86400\r\n"
                )
            }
            "article-thumb" -> {
                val entryIdx = query["entry"]?.toIntOrNull()
                val ns = query["ns"]?.firstOrNull()
                val artUrl = query["url"].orEmpty()
                val bytes = runBlockingSafe {
                    when {
                        entryIdx != null && entryIdx >= 0 -> reader.getArticleThumbnail(entryIdx)
                        ns != null && artUrl.isNotBlank() -> reader.getArticleThumbnailByPath(ns, artUrl)
                        else -> null
                    }
                }
                if (bytes == null || bytes.isEmpty()) {
                    sendJson(output, 404, JSONObject().put("error", "No article thumbnail").toString())
                    return
                }
                sendSimple(
                    output, 200, "OK", detectImageMime(bytes), bytes,
                    extraHeaders = "Cache-Control: private, max-age=86400\r\n"
                )
            }
            "articles" -> {
                val q = query["q"].orEmpty().trim()
                val limit = query["limit"]?.toIntOrNull()?.coerceIn(1, 120) ?: 60
                val arr = JSONArray()
                val seenIdx = HashSet<Int>()
                if (q.length >= 2) {
                    val ftsHits = runBlockingSafe { ZimFullTextIndex.search(context, file, q, limit) }.orEmpty()
                    for (hit in ftsHits) {
                        if (!seenIdx.add(hit.entryIndex)) continue
                        val viewUrl = "/zim/$encId/${hit.namespace}/${encodeZimPath(hit.url)}"
                        val thumbUrl = "/api/zim/$encId/article-thumb?entry=${hit.entryIndex}"
                        arr.put(
                            JSONObject()
                                .put("entryIndex", hit.entryIndex)
                                .put("namespace", hit.namespace.toString())
                                .put("url", hit.url)
                                .put("title", hit.title)
                                .put("mimeType", "text/html")
                                .put("snippet", hit.snippet)
                                .put("matchKind", hit.matchKind)
                                .put("viewUrl", viewUrl)
                                .put("thumbUrl", thumbUrl)
                        )
                    }
                }
                if (arr.length() < limit) {
                    val list = runBlockingSafe {
                        if (q.isEmpty()) reader.browseArticles(limit) else reader.searchArticles(q, limit)
                    }.orEmpty()
                    for (item in list) {
                        if (arr.length() >= limit) break
                        if (!seenIdx.add(item.entryIndex)) continue
                        val viewUrl = "/zim/$encId/${item.namespace}/${encodeZimPath(item.url)}"
                        val thumbUrl = "/api/zim/$encId/article-thumb?entry=${item.entryIndex}"
                        arr.put(
                            JSONObject()
                                .put("entryIndex", item.entryIndex)
                                .put("namespace", item.namespace.toString())
                                .put("url", item.url)
                                .put("title", item.title)
                                .put("mimeType", item.mimeType)
                                .put("snippet", "")
                                .put("matchKind", if (q.isNotEmpty()) "TITLE" else "")
                                .put("viewUrl", viewUrl)
                                .put("thumbUrl", thumbUrl)
                        )
                    }
                }
                val resp = JSONObject()
                    .put("id", pack.id)
                    .put("query", q)
                    .put("articles", arr)
                sendJson(output, 200, resp.toString())
            }
            else -> sendJson(output, 404, JSONObject().put("error", "Unknown ZIM endpoint").toString())
        }
    }

    private fun handleZimContent(
        output: BufferedOutputStream,
        path: String,
        query: Map<String, String>,
        headers: Map<String, String>,
        headOnly: Boolean
    ) {
        val reqTheme = resolveRequestTheme(query, headers)
        if (!isAuthorized(headers, query)) {
            val isLightErr = reqTheme == "light"
            val bg = if (isLightErr) "#f4efe4" else "#0e1113"
            val fg = if (isLightErr) "#1c1b18" else "#ecf0f2"
            val ac = if (isLightErr) "#b86b11" else "#e89d3c"
            sendSimple(
                output, 401, "Unauthorized", "text/html; charset=utf-8",
                "<!doctype html><html><body style='font-family:sans-serif;background:$bg;color:$fg;padding:24px'><h2>Authentication required</h2><p>Unlock the Campo Libre Server from the <a style='color:$ac' href='/'>library page</a> first.</p></body></html>"
                    .toByteArray(Charsets.UTF_8),
                headOnly = headOnly
            )
            return
        }
        val tail = path.removePrefix("/zim").trimStart('/')
        if (tail.isBlank()) {
            sendRedirect(output, "/")
            return
        }
        val rawPackId = tail.substringBefore('/')
        val subPathRaw = if (tail.contains('/')) tail.substringAfter('/') else ""
        val packId = decodePercentPath(rawPackId)
        val pack = runBlockingSafe { dataBridge.getZimPacks().firstOrNull { it.id == packId } }
        val file = pack?.localFilePath?.let { safeExistingFile(it) }
        val reader = if (pack != null && file != null) getOrOpenZimReader(file) else null
        if (pack == null || file == null || reader == null) {
            sendJson(output, 404, JSONObject().put("error", "OpenZIM archive not found").toString())
            return
        }
        val encId = encodePathSegment(pack.id)
        val qToken = query["token"]?.takeIf { it.isNotBlank() && validTokens.containsKey(it) }
        val tokenSuffix = if (qToken != null) "?token=${encodePathSegment(qToken)}" else ""
        val theme = reqTheme

        // Reject traversal segments or null bytes before touching the archive.
        val decodedSub = decodePercentPath(subPathRaw).trimStart('/')
        if (decodedSub.contains('\u0000') || decodedSub.split('/').any { it == ".." }) {
            sendJson(output, 400, JSONObject().put("error", "Invalid path").toString())
            return
        }

        // Synthesized Archive Directory Index (/zim/:packId/_index or bare fallback when mainPage missing)
        if (decodedSub == "_index") {
            val articles = runBlockingSafe { reader.browseArticles(120) }.orEmpty()
            val html = buildZimDirectoryIndexHtml(
                packTitle = pack.name,
                packSummary = pack.summary,
                articleCount = reader.header.articleCount.toLong(),
                encId = encId,
                articles = articles,
                tokenSuffix = tokenSuffix,
                isLight = theme == "light"
            )
            sendSimple(
                output, 200, "OK", "text/html; charset=utf-8",
                html.toByteArray(Charsets.UTF_8),
                extraHeaders = "Content-Security-Policy: $SANDBOX_ASSET_CSP\r\nCache-Control: no-cache\r\n",
                headOnly = headOnly
            )
            return
        }

        // Redirect bare /zim/:packId or /zim/:packId/ to the canonical main page URL, or serve index directory if none.
        if (decodedSub.isBlank()) {
            val main = runBlockingSafe { reader.getMainPage() }
            if (main == null) {
                val articles = runBlockingSafe { reader.browseArticles(120) }.orEmpty()
                val html = buildZimDirectoryIndexHtml(
                    packTitle = pack.name,
                    packSummary = pack.summary,
                    articleCount = reader.header.articleCount.toLong(),
                    encId = encId,
                    articles = articles,
                    tokenSuffix = tokenSuffix,
                    isLight = theme == "light"
                )
                sendSimple(
                    output, 200, "OK", "text/html; charset=utf-8",
                    html.toByteArray(Charsets.UTF_8),
                    extraHeaders = "Content-Security-Policy: $SANDBOX_ASSET_CSP\r\nCache-Control: no-cache\r\n",
                    headOnly = headOnly
                )
                return
            }
            sendRedirect(output, "/zim/$encId/${main.namespace}/${encodeZimPath(main.url)}$tokenSuffix")
            return
        }

        val blob = runBlockingSafe { reader.readByPath(decodedSub) }
        if (blob == null) {
            val isLightErr = theme == "light"
            val bg = if (isLightErr) "#f4efe4" else "#0e1113"
            val fg = if (isLightErr) "#1c1b18" else "#ecf0f2"
            val ac = if (isLightErr) "#b86b11" else "#e89d3c"
            sendSimple(
                output, 404, "Not Found", "text/html; charset=utf-8",
                "<!doctype html><html><body style='font-family:sans-serif;background:$bg;color:$fg;padding:24px'><h3>Entry not found</h3><p>This link could not be located inside the OpenZIM archive.</p><p><a style='color:$ac' href='/zim/$encId/_index$tokenSuffix'>Open Archive Index</a></p></body></html>"
                    .toByteArray(Charsets.UTF_8),
                headOnly = headOnly
            )
            return
        }

        val cleanMime = blob.mimeType.substringBefore(';').trim().ifBlank {
            mimeForExtension(blob.url.substringAfterLast('.', ""))
        }
        val isHtml = cleanMime.equals("text/html", ignoreCase = true) ||
            cleanMime.equals("application/xhtml+xml", ignoreCase = true)

        if (isHtml) {
            // If this entry resolved via an internal redirect to a different path, redirect the browser
            // so relative links (images/CSS/articles) always resolve from the canonical article directory.
            val canonicalPath = "${blob.namespace}/${blob.url}"
            if (decodedSub != canonicalPath) {
                sendRedirect(output, "/zim/$encId/${blob.namespace}/${encodeZimPath(blob.url)}$tokenSuffix")
                return
            }
            val injected = injectZimHtmlEnhancements(
                rawHtml = String(blob.bytes, Charsets.UTF_8),
                encId = encId,
                tokenSuffix = tokenSuffix,
                isLight = theme == "light"
            )
            val bytes = injected.toByteArray(Charsets.UTF_8)
            val extra = "Content-Security-Policy: $SANDBOX_ASSET_CSP\r\n" +
                "Cache-Control: no-cache\r\n"
            sendSimple(output, 200, "OK", "text/html; charset=utf-8", bytes, extra, headOnly = headOnly)
            return
        }

        val extra = buildString {
            append("Cache-Control: private, max-age=3600\r\n")
            if (cleanMime.contains("svg", ignoreCase = true) || cleanMime.contains("xml", ignoreCase = true)) {
                append("Content-Security-Policy: $SANDBOX_ASSET_CSP\r\n")
            }
        }
        sendSimple(output, 200, "OK", cleanMime, blob.bytes, extra, headOnly = headOnly)
    }

    private fun injectZimHtmlEnhancements(
        rawHtml: String,
        encId: String,
        tokenSuffix: String,
        isLight: Boolean
    ): String {
        val bg = if (isLight) "#fbf8f1" else "#111612"
        val fg = if (isLight) "#1c1b18" else "#eceee9"
        val muted = if (isLight) "#5e594f" else "#9aa7b0"
        val link = if (isLight) "#8e5e12" else "#9ec4a0"
        val border = if (isLight) "#d8ceba" else "#2b343a"
        val panel = if (isLight) "#f0e9da" else "#18201b"
        val headInject = """
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              html,body{background:$bg !important;color:$fg !important;font-family:Georgia,"Iowan Old Style","Palatino Linotype",serif;line-height:1.62;margin:0;padding:16px 20px 56px;max-width:960px;margin-left:auto;margin-right:auto;}
              h1,h2,h3,h4,h5,h6{color:$fg !important;line-height:1.25;}
              a{color:$link !important;}
              a:hover{text-decoration:underline;}
              img,video,svg{max-width:100%;height:auto;border-radius:6px;}
              table{display:block;overflow-x:auto;max-width:100%;border-collapse:collapse;background:$panel !important;color:$fg !important;}
              th,td{border-color:$border !important;color:$fg !important;}
              .infobox,.navbox,.thumbinner,.wikitable,.mw-content-ltr .toc{background:$panel !important;color:$fg !important;border-color:$border !important;}
              pre,code{background:$panel !important;color:$fg !important;border-radius:4px;}
              .mw-footer,.catlinks{color:$muted !important;border-color:$border !important;}
            </style>
        """.trimIndent()
        // Rewrite root-relative ZIM links (e.g. src="/I/foo.png" or href="/C/Bar" or href="/-/style.css") into /zim/:encId/...
        val rewritten = rawHtml.replace(
            Regex("""(\b(?:href|src)\s*=\s*["'])/(?!zim/|api/|/)([^"']+)["']""", RegexOption.IGNORE_CASE)
        ) { match ->
            val prefix = match.groupValues[1]
            val target = match.groupValues[2]
            val qChar = match.value.last()
            val extraToken = if (tokenSuffix.isNotEmpty() && !target.contains("token=")) {
                if (target.contains('?')) "&${tokenSuffix.removePrefix("?")}" else tokenSuffix
            } else ""
            "$prefix/zim/$encId/$target$extraToken$qChar"
        }
        return if (rewritten.contains("</head>", ignoreCase = true)) {
            rewritten.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$headInject</head>")
        } else {
            "<!DOCTYPE html><html><head><meta charset=\"utf-8\">$headInject</head><body>$rewritten</body></html>"
        }
    }

    private fun buildZimDirectoryIndexHtml(
        packTitle: String,
        packSummary: String,
        articleCount: Long,
        encId: String,
        articles: List<ZimArticleSummary>,
        tokenSuffix: String,
        isLight: Boolean
    ): String {
        val bg = if (isLight) "#fbf8f1" else "#111612"
        val fg = if (isLight) "#1c1b18" else "#eceee9"
        val accent = if (isLight) "#b86b11" else "#e89d3c"
        val muted = if (isLight) "#5e594f" else "#9aa7b0"
        val border = if (isLight) "#d8ceba" else "#2b343a"
        val card = if (isLight) "#f0e9da" else "#18201b"
        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\">")
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
        sb.append("<title>").append(escapeHtml(packTitle)).append(" · Index</title>")
        sb.append("<style>body{background:$bg;color:$fg;font-family:system-ui,-apple-system,sans-serif;max-width:920px;margin:0 auto;padding:20px 18px 48px;line-height:1.5}")
        sb.append("header{border-bottom:1px solid $border;padding-bottom:14px;margin-bottom:18px}")
        sb.append("h1{margin:0 0 6px;font-size:22px}.meta{color:$muted;font:12px monospace}")
        sb.append(".list{display:grid;grid-template-columns:repeat(auto-fill,minmax(250px,1fr));gap:10px}")
        sb.append("a.entry{display:flex;gap:10px;align-items:center;padding:10px 12px;background:$card;border:1px solid $border;border-radius:12px;color:$fg;text-decoration:none}")
        sb.append("a.entry:hover{border-color:$accent}.thumb{width:40px;height:40px;border-radius:8px;background:$bg;border:1px solid $border;display:grid;place-items:center;font-weight:700;color:$accent;position:relative;overflow:hidden;flex-shrink:0}")
        sb.append(".thumb img{position:absolute;inset:0;width:100%;height:100%;object-fit:cover}.t{font-weight:600;font-size:14px;line-height:1.3}.u{color:$muted;font:11px monospace;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}</style></head><body>")
        sb.append("<header><h1>").append(escapeHtml(packTitle)).append("</h1>")
        if (packSummary.isNotBlank()) sb.append("<p style='color:$muted;margin:4px 0 8px;font-size:13px'>").append(escapeHtml(packSummary)).append("</p>")
        sb.append("<div class='meta'>Archive Index · ").append(articleCount).append(" entries · Showing ").append(articles.size).append("</div></header>")
        if (articles.isEmpty()) {
            sb.append("<p style='color:$muted'>No readable HTML entries discovered in the leading index slice. Try searching by topic in the left sidebar.</p>")
        } else {
            sb.append("<div class='list'>")
            for (item in articles) {
                val href = "/zim/$encId/${item.namespace}/${encodeZimPath(item.url)}$tokenSuffix"
                val thumbJoiner = if (tokenSuffix.isNotEmpty()) "&${tokenSuffix.removePrefix("?")}" else ""
                val thumbUrl = "/api/zim/$encId/article-thumb?entry=${item.entryIndex}$thumbJoiner"
                val initial = item.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "•"
                sb.append("<a class='entry' href='").append(escapeHtml(href)).append("'>")
                sb.append("<div class='thumb'><span>").append(escapeHtml(initial)).append("</span>")
                sb.append("<img src='").append(escapeHtml(thumbUrl)).append("' alt='' loading='lazy' onerror='this.remove()' /></div>")
                sb.append("<div style='min-width:0;flex:1'><div class='t'>").append(escapeHtml(item.title)).append("</div>")
                sb.append("<div class='u'>").append(escapeHtml(item.url)).append("</div></div></a>")
            }
            sb.append("</div>")
        }
        sb.append("</body></html>")
        return sb.toString()
    }

    private fun detectImageMime(bytes: ByteArray): String = when {
        bytes.size >= 4 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() -> "image/png"
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "image/jpeg"
        bytes.size >= 4 && bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() -> "image/webp"
        else -> "image/png"
    }

    private fun getOrBuildDocThumbnail(doc: KnowledgeDocEntity): ByteArray? {
        val localFile = doc.fileUri?.let { safeExistingFile(it) } ?: return null
        val thumbDir = File(context.cacheDir, "library_thumbs").apply { if (!exists()) mkdirs() }
        val hash = doc.sha256?.take(16)?.takeIf { it.isNotBlank() } ?: "doc_${doc.id}"
        val cacheKey = "${doc.sourceKind.lowercase()}_$hash".replace(Regex("[^A-Za-z0-9._-]"), "_").take(64)
        val cachedFile = File(thumbDir, "$cacheKey.jpg")
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            return runCatching { cachedFile.readBytes() }.getOrNull()
        }
        val ext = localFile.extension.lowercase(Locale.US)
        val viewKind = resolveViewKind(doc.sourceKind, ext, isFile = true)
        val bitmap: Bitmap? = when (viewKind) {
            "pdf" -> runBlockingSafe { BookDocumentProcessor.renderPdfCoverBitmap(localFile, targetWidthPx = 240) }
            "epub" -> {
                val bytes = runBlockingSafe { BookDocumentProcessor.extractEpubCoverBytes(localFile) }
                bytes?.let { decodeSampledBitmap(it, maxDimPx = 280) }
            }
            "image" -> {
                val bytes = runCatching {
                    if (localFile.length() <= 12L * 1024L * 1024L) localFile.readBytes() else null
                }.getOrNull()
                bytes?.let { decodeSampledBitmap(it, maxDimPx = 280) }
            }
            else -> null
        }
        if (bitmap == null) return null
        val out = ByteArrayOutputStream(16 * 1024)
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        val jpegBytes = out.toByteArray()
        runCatching { FileOutputStream(cachedFile).use { it.write(jpegBytes) } }
        return jpegBytes
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDimPx: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while ((bounds.outWidth / sample) > maxDimPx * 2 || (bounds.outHeight / sample) > maxDimPx * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }.getOrNull()

    private fun getPdfInfo(file: File): Pair<Int, List<Float>>? {
        val cacheKey = "${file.canonicalPath}:${file.length()}:${file.lastModified()}"
        pdfInfoCache[cacheKey]?.let { return it }
        return synchronized(pdfRenderLock) {
            pdfInfoCache[cacheKey]?.let { return@synchronized it }
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = renderer.pageCount.coerceAtLeast(0)
                        val ratios = ArrayList<Float>(count)
                        for (i in 0 until count) {
                            renderer.openPage(i).use { page ->
                                val w = page.width.coerceAtLeast(1)
                                val h = page.height.coerceAtLeast(1)
                                ratios.add((w.toFloat() / h.toFloat()).coerceIn(0.45f, 1.8f))
                            }
                        }
                        val pair = count to ratios
                        if (pdfInfoCache.size > 24) pdfInfoCache.clear()
                        pdfInfoCache[cacheKey] = pair
                        pair
                    }
                }
            }.getOrNull()
        }
    }

    private fun renderPdfPageBytes(
        file: File,
        pageIndex: Int,
        targetWidth: Int,
        jpegQuality: Int
    ): ByteArray? {
        val pageDir = File(context.cacheDir, "web_pdf_pages").apply { if (!exists()) mkdirs() }
        val baseTag = file.nameWithoutExtension.replace(Regex("[^A-Za-z0-9]"), "_").take(24).ifBlank { "pdf" }
        val fileKey = "${baseTag}_${file.length()}_${file.lastModified()}_p${pageIndex}_w${targetWidth}.jpg"
        val cacheFile = File(pageDir, fileKey)
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            return runCatching { cacheFile.readBytes() }.getOrNull()
        }
        return synchronized(pdfRenderLock) {
            if (cacheFile.exists() && cacheFile.length() > 0L) {
                return@synchronized runCatching { cacheFile.readBytes() }.getOrNull()
            }
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val total = renderer.pageCount
                        if (total <= 0) return@runCatching null
                        val safeIdx = pageIndex.coerceIn(0, total - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val aspect = page.height.coerceAtLeast(1).toFloat() / page.width.coerceAtLeast(1).toFloat()
                            val bmpHeight = (targetWidth * aspect).toInt().coerceIn(80, 2400)
                            val bmp = Bitmap.createBitmap(targetWidth, bmpHeight, Bitmap.Config.ARGB_8888)
                            try {
                                bmp.eraseColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val out = ByteArrayOutputStream(24 * 1024)
                                bmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
                                val bytes = out.toByteArray()
                                runCatching { FileOutputStream(cacheFile).use { it.write(bytes) } }
                                bytes
                            } finally {
                                bmp.recycle()
                            }
                        }
                    }
                }
            }.getOrNull()
        }
    }

    private fun buildStandaloneDocHtml(
        title: String,
        category: String,
        license: String,
        sections: List<Pair<String, String>>,
        isLight: Boolean,
        guideLanguageCode: String = "en",
        searchQuery: String = ""
    ): String {
        val langOpt = FieldGuideLanguages.optionFor(guideLanguageCode)
        val htmlDir = if (langOpt.code == "ar") "rtl" else "ltr"
        val bg = if (isLight) "#fbf8f1" else "#111612"
        val fg = if (isLight) "#1c1b18" else "#eceee9"
        val accent = if (isLight) "#b86b11" else "#e89d3c"
        val muted = if (isLight) "#5e594f" else "#9aa7b0"
        val border = if (isLight) "#d8ceba" else "#2b343a"
        val card = if (isLight) "#f0e9da" else "#18201b"
        val markBg = if (isLight) "#f8dfbb" else "#573b12"
        val warnColor = if (isLight) "#b42318" else "#e46a5b"
        val okColor = if (isLight) "#236942" else "#6fb387"

        val figureRegex = Regex("""^\[figure:([a-zA-Z0-9_]+)\|([^\]]*)]$""")
        val stepRegex = Regex("""^(\d{1,2})\.\s+(.+)$""")
        val cleanQuery = searchQuery.trim()
        fun hi(rawEscaped: String): String {
            if (cleanQuery.length < 2) return rawEscaped
            val re = Regex(Regex.escape(escapeHtml(cleanQuery)), RegexOption.IGNORE_CASE)
            return re.replace(rawEscaped) { m -> "<mark>${m.value}</mark>" }
        }

        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html lang=\"").append(escapeHtml(langOpt.code)).append("\" dir=\"").append(htmlDir).append("\"><head><meta charset=\"utf-8\">")
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
        sb.append("<title>").append(escapeHtml(title)).append("</title>")
        sb.append("<style>body{background:$bg;color:$fg;font-family:Georgia,serif;line-height:1.72;max-width:780px;margin:0 auto;padding:24px 20px 64px;}")
        sb.append("header{border-bottom:1px solid $border;padding-bottom:14px;margin-bottom:22px;font-family:system-ui,sans-serif;}")
        sb.append("h1{margin:0 0 6px;font-size:24px;} .meta{color:$muted;font:12px monospace;}")
        sb.append("h2{color:$accent;font-family:system-ui,sans-serif;font-size:18px;margin:24px 0 10px;border-bottom:1px solid $border;padding-bottom:4px;}")
        sb.append("p{margin:8px 0 12px;} mark{background:$markBg;color:$fg;padding:0 3px;border-radius:3px;}")
        sb.append(".callout{margin:12px 0;padding:12px 14px;border-radius:10px;border:1px solid $border;background:$card;font-family:system-ui,sans-serif;font-size:14px;line-height:1.55;}")
        sb.append(".callout.warn{border-color:$warnColor;}.callout.ok{border-color:$okColor;}.callout.tip{border-color:$accent;}")
        sb.append(".callout-lbl{font:700 11px monospace;letter-spacing:.7px;margin-bottom:4px;}")
        sb.append(".step{display:flex;gap:10px;align-items:flex-start;margin:10px 0;}.step-n{flex-shrink:0;min-width:28px;height:24px;border-radius:7px;background:$card;border:1px solid $accent;color:$accent;font:700 12px/22px monospace;text-align:center;}</style></head><body>")
        sb.append("<header><h1>").append(hi(escapeHtml(title))).append("</h1>")
        sb.append("<div class=\"meta\">").append(escapeHtml(category)).append(" · ").append(escapeHtml(license)).append(" · ").append(escapeHtml(langOpt.shortBadge)).append("</div></header>")
        if (sections.isEmpty()) {
            sb.append("<p>No text content is stored for this item.</p>")
        } else {
            sections.forEach { (heading, content) ->
                if (heading.isNotBlank()) sb.append("<h2>").append(hi(escapeHtml(heading))).append("</h2>")
                val cleaned = content.replace(Regex("^#+\\s*.*\\n?", RegexOption.MULTILINE), "").trim().ifBlank { content }
                cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                    val fig = figureRegex.matchEntire(line)
                    if (fig != null) {
                        sb.append(FieldGuideDiagramRegistry.getWebFigureHtml(context, fig.groupValues[1], fig.groupValues[2], !isLight))
                    } else if (line.startsWith("WARNING:", ignoreCase = true)) {
                        val msg = line.substringAfter(':').trim()
                        sb.append("<div class=\"callout warn\"><div class=\"callout-lbl\" style=\"color:$warnColor\">").append(escapeHtml(langOpt.warningLabel)).append("</div><div>").append(hi(escapeHtml(msg))).append("</div></div>")
                    } else if (line.startsWith("CHECKLIST:", ignoreCase = true)) {
                        val msg = line.substringAfter(':').trim()
                        sb.append("<div class=\"callout ok\"><div class=\"callout-lbl\" style=\"color:$okColor\">").append(escapeHtml(langOpt.checklistLabel)).append("</div><div>").append(hi(escapeHtml(msg))).append("</div></div>")
                    } else if (line.startsWith("TIP:", ignoreCase = true)) {
                        val msg = line.substringAfter(':').trim()
                        sb.append("<div class=\"callout tip\"><div class=\"callout-lbl\" style=\"color:$accent\">").append(escapeHtml(langOpt.tipLabel)).append("</div><div>").append(hi(escapeHtml(msg))).append("</div></div>")
                    } else {
                        val step = stepRegex.matchEntire(line)
                        if (step != null) {
                            val num = step.groupValues[1].padStart(2, '0')
                            sb.append("<div class=\"step\"><span class=\"step-n\">").append(num).append("</span><div>").append(hi(escapeHtml(step.groupValues[2]))).append("</div></div>")
                        } else {
                            sb.append("<p>").append(hi(escapeHtml(line))).append("</p>")
                        }
                    }
                }
            }
        }
        sb.append("</body></html>")
        return sb.toString()
    }

    private fun resolveRequestTheme(query: Map<String, String>, headers: Map<String, String>): String {
        val fromQuery = query["theme"]?.trim()?.lowercase(Locale.US)
        if (fromQuery == "light" || fromQuery == "dark") return fromQuery
        val fromCookie = parseCookieValue(headers["cookie"], "nomad_theme")?.trim()?.lowercase(Locale.US)
        if (fromCookie == "light" || fromCookie == "dark") return fromCookie
        return if (dataBridge.preferLightTheme()) "light" else "dark"
    }

    private fun buildSearchSnippet(text: String, query: String, radius: Int = 90): String {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return ""
        val qLower = query.trim().lowercase(Locale.US)
        val idx = clean.lowercase(Locale.US).indexOf(qLower)
        if (idx < 0) return clean.take(radius * 2)
        val start = (idx - radius).coerceAtLeast(0)
        val end = (idx + qLower.length + radius).coerceAtMost(clean.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < clean.length) "…" else ""
        return prefix + clean.substring(start, end).trim() + suffix
    }

    private fun handleGlobalSearch(output: BufferedOutputStream, query: Map<String, String>) {
        val q = query["q"].orEmpty().trim()
        val limit = query["limit"]?.toIntOrNull()?.coerceIn(1, 80) ?: 30
        if (q.length < 2) {
            sendJson(
                output,
                200,
                JSONObject()
                    .put("query", q)
                    .put("docHits", JSONArray())
                    .put("zimHits", JSONArray())
                    .put("kolibriHits", JSONArray())
                    .toString()
            )
            return
        }
        val qLower = q.lowercase(Locale.US)

        // 1) Inside library documents (chunks)
        val docHits = JSONArray()
        val docs = runBlockingSafe { dataBridge.getDocs() }.orEmpty()
        for (d in docs) {
            if (docHits.length() >= limit) break
            val localFile = d.fileUri?.let { safeExistingFile(it) }
            val ext = localFile?.extension?.lowercase(Locale.US).orEmpty()
            val viewKind = resolveViewKind(d.sourceKind, ext, localFile != null)
            val chunks = runBlockingSafe { dataBridge.getChunksForDoc(d.id) }.orEmpty()
            val matched = chunks.firstOrNull {
                it.heading.lowercase(Locale.US).contains(qLower) ||
                    it.content.lowercase(Locale.US).contains(qLower)
            }
            if (matched != null) {
                docHits.put(
                    JSONObject()
                        .put("docId", d.id)
                        .put("title", d.title)
                        .put("category", d.category)
                        .put("viewKind", viewKind)
                        .put("heading", matched.heading)
                        .put("snippet", buildSearchSnippet(matched.content, q))
                )
            }
        }

        // 2) Inside OpenZIM archives (FTS4 body search + title fallback)
        val zimHits = JSONArray()
        val packs = runBlockingSafe { dataBridge.getZimPacks() }.orEmpty()
        val perPackLimit = (limit / packs.size.coerceAtLeast(1)).coerceAtLeast(6)
        for (p in packs) {
            if (zimHits.length() >= limit) break
            val file = p.localFilePath?.let { safeExistingFile(it) } ?: continue
            val encId = encodePathSegment(p.id)
            val seen = HashSet<Int>()
            val ftsHits = runBlockingSafe { ZimFullTextIndex.search(context, file, q, perPackLimit) }.orEmpty()
            for (h in ftsHits) {
                if (zimHits.length() >= limit || !seen.add(h.entryIndex)) continue
                zimHits.put(
                    JSONObject()
                        .put("packId", p.id)
                        .put("packTitle", p.name)
                        .put("entryIndex", h.entryIndex)
                        .put("title", h.title)
                        .put("url", h.url)
                        .put("snippet", h.snippet)
                        .put("matchKind", h.matchKind)
                        .put("viewUrl", "/zim/$encId/${h.namespace}/${encodeZimPath(h.url)}")
                )
            }
            if (seen.size < perPackLimit && zimHits.length() < limit) {
                val reader = getOrOpenZimReader(file)
                if (reader != null) {
                    val titleHits = runBlockingSafe { reader.searchArticles(q, perPackLimit) }.orEmpty()
                    for (item in titleHits) {
                        if (zimHits.length() >= limit || !seen.add(item.entryIndex)) continue
                        zimHits.put(
                            JSONObject()
                                .put("packId", p.id)
                                .put("packTitle", p.name)
                                .put("entryIndex", item.entryIndex)
                                .put("title", item.title)
                                .put("url", item.url)
                                .put("snippet", "")
                                .put("matchKind", "TITLE")
                                .put("viewUrl", "/zim/$encId/${item.namespace}/${encodeZimPath(item.url)}")
                        )
                    }
                }
            }
        }

        // 3) Inside Kolibri channels (topics + lessons)
        val kolibriHits = JSONArray()
        val kPacks = runBlockingSafe { dataBridge.getKolibriPacks() }.orEmpty()
        val perKolLimit = (limit / kPacks.size.coerceAtLeast(1)).coerceAtLeast(6)
        for (kp in kPacks) {
            if (kolibriHits.length() >= limit) break
            val dbPath = kp.localFilePath?.takeIf { safeExistingFile(it) != null } ?: continue
            val nodes = runBlockingSafe { KolibriArchiveReader.searchNodes(dbPath, q, perKolLimit).getOrNull() }.orEmpty()
            for (n in nodes) {
                if (kolibriHits.length() >= limit) break
                kolibriHits.put(
                    JSONObject()
                        .put("packId", kp.id)
                        .put("packTitle", kp.name)
                        .put("nodeId", n.id)
                        .put("title", n.title)
                        .put("kind", n.kind)
                        .put("description", buildSearchSnippet(n.description, q))
                        .put("ext", n.primaryExt.orEmpty())
                        .put("sizeLabel", n.sizeLabel)
                )
            }
        }

        sendJson(
            output,
            200,
            JSONObject()
                .put("query", q)
                .put("docHits", docHits)
                .put("zimHits", zimHits)
                .put("kolibriHits", kolibriHits)
                .toString()
        )
    }

    private fun handleKolibriApi(
        output: BufferedOutputStream,
        path: String,
        query: Map<String, String>,
        headers: Map<String, String>,
        headOnly: Boolean
    ) {
        if (!isAuthorized(headers, query)) {
            sendJson(output, 401, JSONObject().put("error", "Password required").toString())
            return
        }
        val tail = path.removePrefix("/api/kolibri/").trimStart('/')
        val rawPackId = tail.substringBefore('/')
        val rest = if (tail.contains('/')) tail.substringAfter('/') else ""
        val packId = decodePercentPath(rawPackId)
        val pack = runBlockingSafe { dataBridge.getKolibriPacks().firstOrNull { it.id == packId } }
        val dbFile = pack?.localFilePath?.let { safeExistingFile(it) }
        if (pack == null || dbFile == null) {
            sendJson(output, 404, JSONObject().put("error", "Kolibri channel not found").toString())
            return
        }
        val encId = encodePathSegment(pack.id)
        val action = rest.substringBefore('/')

        when (action) {
            "nodes" -> {
                val parentId = query["parentId"]?.trim()?.takeIf { it.isNotEmpty() }
                val res = runBlockingSafe { KolibriArchiveReader.listChildren(dbFile.absolutePath, parentId) }
                val pair = res?.getOrNull()
                if (pair == null) {
                    sendJson(output, 500, JSONObject().put("error", res?.exceptionOrNull()?.message ?: "Could not read Kolibri channel").toString())
                    return
                }
                val (effectiveParent, nodes) = pair
                sendJson(
                    output,
                    200,
                    JSONObject()
                        .put("packId", pack.id)
                        .put("parentId", effectiveParent ?: JSONObject.NULL)
                        .put("nodes", kolibriNodesToJson(nodes, encId))
                        .toString()
                )
            }
            "search" -> {
                val q = query["q"].orEmpty().trim()
                val limit = query["limit"]?.toIntOrNull()?.coerceIn(1, 100) ?: 60
                val nodes = runBlockingSafe { KolibriArchiveReader.searchNodes(dbFile.absolutePath, q, limit).getOrNull() }.orEmpty()
                sendJson(
                    output,
                    200,
                    JSONObject()
                        .put("packId", pack.id)
                        .put("query", q)
                        .put("nodes", kolibriNodesToJson(nodes, encId))
                        .toString()
                )
            }
            "node" -> {
                val nodeTail = rest.removePrefix("node/")
                val nodeId = decodePercentPath(nodeTail.substringBefore('/'))
                val sub = nodeTail.substringAfter('/', "")
                if (sub != "files" || nodeId.isBlank()) {
                    sendJson(output, 404, JSONObject().put("error", "Unknown Kolibri node endpoint").toString())
                    return
                }
                val files = runBlockingSafe { KolibriArchiveReader.resolvePrimaryFiles(dbFile.absolutePath, nodeId).getOrNull() }.orEmpty()
                val arr = JSONArray()
                for (a in files) {
                    val safeExt = a.extension.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").ifBlank { "bin" }
                    val cached = KolibriArchiveReader.isAssetCached(context, a)
                    val assetUrl = "/api/kolibri/$encId/asset/${encodePathSegment(a.localFileId)}.$safeExt"
                    val htmlUrl = if (safeExt == "zip") "/api/kolibri/$encId/html/${encodePathSegment(a.localFileId)}/" else ""
                    arr.put(
                        JSONObject()
                            .put("localFileId", a.localFileId)
                            .put("extension", safeExt)
                            .put("fileSize", a.fileSize)
                            .put("sizeLabel", a.sizeLabel)
                            .put("preset", a.preset)
                            .put("cached", cached)
                            .put("assetUrl", assetUrl)
                            .put("htmlUrl", htmlUrl)
                            .put("downloadUrl", "$assetUrl?download=1")
                    )
                }
                sendJson(output, 200, JSONObject().put("nodeId", nodeId).put("files", arr).toString())
            }
            "asset" -> {
                val fileToken = decodePercentPath(rest.removePrefix("asset/")).trim()
                val localFileId = fileToken.substringBeforeLast('.', "")
                val ext = fileToken.substringAfterLast('.', "").lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
                if (!localFileId.matches(Regex("^[a-fA-F0-9]{16,64}$")) || ext.isBlank()) {
                    sendJson(output, 400, JSONObject().put("error", "Invalid Kolibri asset id").toString())
                    return
                }
                val url = "https://studio.learningequality.org/content/storage/${localFileId[0]}/${localFileId[1]}/$localFileId.$ext"
                val asset = KolibriFileAsset(localFileId, ext, 0L, "", url)
                val cachedFile = KolibriArchiveReader.localAssetFile(context, asset)
                val finalFile = if (cachedFile.exists() && cachedFile.length() > 0L) {
                    cachedFile
                } else {
                    val dlRes = runBlockingSafe { KolibriArchiveReader.downloadNodeAsset(context, asset) {} }
                    dlRes?.getOrNull()
                }
                if (finalFile == null || !finalFile.exists()) {
                    sendJson(output, 502, JSONObject().put("error", "Could not fetch Kolibri lesson asset from CDN").toString())
                    return
                }
                val isDownload = query["download"] == "1"
                val mime = mimeForExtension(ext)
                val dlName = sanitizeDownloadName(query["name"].orEmpty().ifBlank { localFileId }, ext)
                val extraHeaders = if (!isDownload && (mime.contains("html") || mime.contains("svg") || mime.contains("xml"))) {
                    "Content-Security-Policy: $SANDBOX_ASSET_CSP\r\n"
                } else ""
                sendFileWithRange(
                    out = output,
                    file = finalFile,
                    mime = mime,
                    filename = dlName,
                    rangeHeader = headers["range"],
                    inline = !isDownload,
                    headOnly = headOnly,
                    extraHeaders = extraHeaders
                )
            }
            "html" -> {
                val htmlTail = rest.removePrefix("html/")
                val checksum = decodePercentPath(htmlTail.substringBefore('/')).trim()
                val innerPath = decodePercentPath(htmlTail.substringAfter('/', "")).trimStart('/')
                if (!checksum.matches(Regex("^[a-fA-F0-9]{16,64}$")) || innerPath.contains('\u0000') || innerPath.split('/').any { it == ".." }) {
                    sendJson(output, 400, JSONObject().put("error", "Invalid HTML5 package path").toString())
                    return
                }
                val zipAsset = KolibriFileAsset(
                    checksum,
                    "zip",
                    0L,
                    "",
                    "https://studio.learningequality.org/content/storage/${checksum[0]}/${checksum[1]}/$checksum.zip"
                )
                val zipFile = if (KolibriArchiveReader.isAssetCached(context, zipAsset)) {
                    KolibriArchiveReader.localAssetFile(context, zipAsset)
                } else {
                    runBlockingSafe { KolibriArchiveReader.downloadNodeAsset(context, zipAsset) {} }?.getOrNull()
                }
                if (zipFile == null || !zipFile.exists()) {
                    sendJson(output, 502, JSONObject().put("error", "Could not download HTML5 lesson package").toString())
                    return
                }
                val entryRes = runBlockingSafe { KolibriArchiveReader.extractHtml5Package(context, zipFile, checksum) }
                val entryFile = entryRes?.getOrNull()
                if (entryFile == null) {
                    sendJson(output, 422, JSONObject().put("error", entryRes?.exceptionOrNull()?.message ?: "Could not extract HTML5 package").toString())
                    return
                }
                val pkgRoot = File(context.cacheDir, "kolibri_html/$checksum")
                val targetFile = if (innerPath.isBlank()) entryFile else File(pkgRoot, innerPath)
                val rootCanon = pkgRoot.canonicalPath
                val targetCanon = runCatching { targetFile.canonicalPath }.getOrDefault("")
                if (!targetCanon.startsWith(rootCanon + File.separator) || !targetFile.exists() || !targetFile.isFile) {
                    sendJson(output, 404, JSONObject().put("error", "HTML5 asset not found").toString())
                    return
                }
                val mime = mimeForExtension(targetFile.extension)
                sendFileWithRange(
                    out = output,
                    file = targetFile,
                    mime = mime,
                    filename = targetFile.name,
                    rangeHeader = headers["range"],
                    inline = true,
                    headOnly = headOnly,
                    extraHeaders = "Cache-Control: private, max-age=3600\r\n"
                )
            }
            else -> sendJson(output, 404, JSONObject().put("error", "Unknown Kolibri endpoint").toString())
        }
    }

    private fun kolibriNodesToJson(nodes: List<KolibriContentNode>, encPackId: String): JSONArray {
        val arr = JSONArray()
        for (n in nodes) {
            val cached = !n.primaryLocalFileId.isNullOrBlank() && !n.primaryExt.isNullOrBlank() &&
                KolibriArchiveReader.isAssetCached(
                    context,
                    KolibriFileAsset(n.primaryLocalFileId, n.primaryExt, n.primarySizeBytes, "", "")
                )
            arr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("title", n.title)
                    .put("description", n.description)
                    .put("kind", n.kind)
                    .put("isTopic", n.isTopic)
                    .put("parentId", n.parentId ?: JSONObject.NULL)
                    .put("childCount", n.childCount)
                    .put("primaryExt", n.primaryExt.orEmpty())
                    .put("primarySizeBytes", n.primarySizeBytes)
                    .put("sizeLabel", n.sizeLabel)
                    .put("primaryLocalFileId", n.primaryLocalFileId.orEmpty())
                    .put("cached", cached)
                    .put("filesUrl", "/api/kolibri/$encPackId/node/${encodePathSegment(n.id)}/files")
            )
        }
        return arr
    }

    private fun resolveViewKind(sourceKind: String, ext: String, isFile: Boolean): String {
        if (!isFile) return "text"
        return when {
            sourceKind == "USER_PDF" || ext == "pdf" -> "pdf"
            sourceKind == "USER_EPUB" || ext == "epub" -> "epub"
            ext in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "svg") -> "image"
            ext in setOf("mp3", "m4a", "ogg", "wav", "aac", "flac") -> "audio"
            ext in setOf("mp4", "webm", "mov", "mkv") -> "video"
            ext in setOf("html", "htm") -> "html"
            ext in setOf("txt", "md", "csv", "json", "xml", "log") -> "text"
            else -> "file"
        }
    }

    private fun mimeForExtension(ext: String): String = when (ext.lowercase(Locale.US)) {
        "pdf" -> "application/pdf"
        "epub" -> "application/epub+zip"
        "txt", "log" -> "text/plain; charset=utf-8"
        "md" -> "text/markdown; charset=utf-8"
        "html", "htm" -> "text/html; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "js" -> "application/javascript; charset=utf-8"
        "json" -> "application/json; charset=utf-8"
        "csv" -> "text/csv; charset=utf-8"
        "xml" -> "application/xml; charset=utf-8"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "svg" -> "image/svg+xml"
        "ico" -> "image/x-icon"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "ogg" -> "audio/ogg"
        "wav" -> "audio/wav"
        "mp4" -> "video/mp4"
        "webm" -> "video/webm"
        "zim" -> "application/octet-stream"
        else -> "application/octet-stream"
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    private fun isAuthorized(headers: Map<String, String>, query: Map<String, String>): Boolean {
        if (!activeConfig.isPasswordLocked) return true
        val authHeader = headers["authorization"].orEmpty()
        val bearer = if (authHeader.startsWith("Bearer ", true)) authHeader.substring(7).trim() else ""
        if (bearer.isNotEmpty() && validTokens.containsKey(bearer)) return true
        val qToken = query["token"].orEmpty()
        if (qToken.isNotEmpty() && validTokens.containsKey(qToken)) return true
        val cookieToken = parseCookieValue(headers["cookie"], "nomad_session").orEmpty()
        return cookieToken.isNotEmpty() && validTokens.containsKey(cookieToken)
    }

    private fun parseCookieValue(cookieHeader: String?, name: String): String? {
        if (cookieHeader.isNullOrBlank()) return null
        val prefix = "$name="
        return cookieHeader.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith(prefix) }
            ?.substringAfter(prefix)
    }

    /**
     * Guards against path traversal by verifying served files reside strictly inside app-owned dirs.
     */
    private fun safeExistingFile(rawPath: String): File? {
        if (rawPath.startsWith("content://") || rawPath.startsWith("http")) return null
        val file = runCatching { File(rawPath).canonicalFile }.getOrNull() ?: return null
        if (!file.exists() || !file.isFile) return null
        val allowedRoots = buildList {
            add(context.filesDir)
            add(context.cacheDir)
            context.getExternalFilesDirs(null).filterNotNull().forEach { add(it) }
            context.externalCacheDirs.filterNotNull().forEach { add(it) }
        }.mapNotNull { runCatching { it.canonicalPath }.getOrNull() }.distinct()
        val fp = file.path
        return if (allowedRoots.any { fp == it || fp.startsWith(it + File.separator) }) file else null
    }

    private fun sanitizeDownloadName(title: String, ext: String): String {
        val base = title.replace(Regex("[^a-zA-Z0-9._ -]+"), " ")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(56)
            .ifBlank { "nomad_doc" }
        return "$base.$ext"
    }

    private fun encodePathSegment(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

    private fun encodeZimPath(zimPath: String): String =
        zimPath.split('/').joinToString("/") { seg -> encodePathSegment(seg) }

    /**
     * RFC-3986 percent-decoding that preserves literal '+' characters (unlike URLDecoder).
     */
    private fun decodePercentPath(raw: String): String {
        if (!raw.contains('%')) return raw
        val bytes = ByteArrayOutputStream(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '%' && i + 2 < raw.length) {
                val hi = raw[i + 1].digitToIntOrNull(16)
                val lo = raw[i + 2].digitToIntOrNull(16)
                if (hi != null && lo != null) {
                    bytes.write((hi shl 4) or lo)
                    i += 3
                    continue
                }
            }
            bytes.write(c.toString().toByteArray(Charsets.UTF_8))
            i++
        }
        return bytes.toString("UTF-8")
    }

    private fun sendRedirect(out: BufferedOutputStream, location: String) {
        val safeLoc = location.replace("\r", "").replace("\n", "")
        val hdr = "HTTP/1.1 302 Found\r\n" +
            "Location: $safeLoc\r\n" +
            "Content-Length: 0\r\n" +
            "Cache-Control: no-store\r\n" +
            "Connection: close\r\n\r\n"
        out.write(hdr.toByteArray(Charsets.US_ASCII))
        out.flush()
    }

    private fun sendFileWithRange(
        out: BufferedOutputStream,
        file: File,
        mime: String,
        filename: String,
        rangeHeader: String?,
        inline: Boolean = false,
        headOnly: Boolean = false,
        extraHeaders: String = ""
    ) {
        val disposition = if (inline) "inline" else "attachment"
        val total = file.length()
        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
            val spec = rangeHeader.removePrefix("bytes=").substringBefore(',')
            val startStr = spec.substringBefore('-')
            val endStr = spec.substringAfter('-', "")
            val (safeStart, safeEnd) = if (startStr.isBlank() && endStr.isNotBlank()) {
                val suffix = endStr.toLongOrNull() ?: 0L
                val s = (total - suffix).coerceAtLeast(0L)
                s to (total - 1L).coerceAtLeast(s)
            } else {
                val start = startStr.toLongOrNull() ?: 0L
                val end = endStr.toLongOrNull() ?: (total - 1L)
                val s = start.coerceIn(0L, (total - 1L).coerceAtLeast(0L))
                val e = end.coerceIn(s, (total - 1L).coerceAtLeast(s))
                s to e
            }
            val len = safeEnd - safeStart + 1L
            val hdr = "HTTP/1.1 206 Partial Content\r\n" +
                "Content-Type: $mime\r\n" +
                "Content-Length: $len\r\n" +
                "Content-Range: bytes $safeStart-$safeEnd/$total\r\n" +
                "Accept-Ranges: bytes\r\n" +
                "Content-Disposition: $disposition; filename=\"$filename\"\r\n" +
                "X-Content-Type-Options: nosniff\r\n" +
                extraHeaders +
                "Connection: close\r\n\r\n"
            out.write(hdr.toByteArray(Charsets.US_ASCII))
            if (!headOnly && total > 0L) {
                RandomAccessFile(file, "r").use { raf ->
                    raf.seek(safeStart)
                    val buf = ByteArray(32 * 1024)
                    var rem = len
                    while (rem > 0L) {
                        val r = raf.read(buf, 0, minOf(buf.size.toLong(), rem).toInt())
                        if (r <= 0) break
                        out.write(buf, 0, r)
                        rem -= r
                    }
                }
            }
            out.flush()
            return
        }
        val hdr = "HTTP/1.1 200 OK\r\n" +
            "Content-Type: $mime\r\n" +
            "Content-Length: $total\r\n" +
            "Accept-Ranges: bytes\r\n" +
            "Content-Disposition: $disposition; filename=\"$filename\"\r\n" +
            "X-Content-Type-Options: nosniff\r\n" +
            extraHeaders +
            "Connection: close\r\n\r\n"
        out.write(hdr.toByteArray(Charsets.US_ASCII))
        if (!headOnly) {
            FileInputStream(file).use { fis ->
                val buf = ByteArray(32 * 1024)
                while (true) {
                    val r = fis.read(buf)
                    if (r <= 0) break
                    out.write(buf, 0, r)
                }
            }
        }
        out.flush()
    }

    private fun sendJson(out: BufferedOutputStream, code: Int, json: String, extraHeaders: String = "") {
        val reason = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            413 -> "Payload Too Large"
            422 -> "Unprocessable Entity"
            else -> "Error"
        }
        sendSimple(out, code, reason, "application/json; charset=utf-8", json.toByteArray(Charsets.UTF_8), extraHeaders)
    }

    private fun sendSimple(
        out: BufferedOutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: ByteArray,
        extraHeaders: String = "",
        headOnly: Boolean = false
    ) {
        val hasCache = extraHeaders.contains("Cache-Control:", ignoreCase = true)
        val hdr = "HTTP/1.1 $code $reason\r\n" +
            "Content-Type: $contentType\r\n" +
            "Content-Length: ${body.size}\r\n" +
            (if (!hasCache) "Cache-Control: no-store\r\n" else "") +
            "X-Content-Type-Options: nosniff\r\n" +
            extraHeaders +
            "Connection: close\r\n\r\n"
        out.write(hdr.toByteArray(Charsets.US_ASCII))
        if (!headOnly && body.isNotEmpty()) out.write(body)
        out.flush()
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream(128)
        while (true) {
            val b = input.read()
            if (b == -1) return if (baos.size() == 0) null else baos.toString("US-ASCII")
            if (b == '\n'.code) break
            if (b != '\r'.code) baos.write(b)
            if (baos.size() > 8192) break
        }
        return baos.toString("US-ASCII")
    }

    private fun readFixedBytes(input: BufferedInputStream, len: Int): ByteArray {
        val buf = ByteArray(len)
        var offset = 0
        while (offset < len) {
            val r = input.read(buf, offset, len - offset)
            if (r <= 0) break
            offset += r
        }
        return if (offset == len) buf else buf.copyOf(offset)
    }

    private fun parseQuery(qs: String): Map<String, String> =
        qs.split("&").mapNotNull { pair ->
            if (pair.isBlank()) return@mapNotNull null
            val k = pair.substringBefore('=')
            val v = pair.substringAfter('=', "")
            runCatching { URLDecoder.decode(k, "UTF-8") to URLDecoder.decode(v, "UTF-8") }.getOrNull()
        }.toMap()

    private fun <T> runBlockingSafe(block: suspend () -> T): T? = runCatching {
        kotlinx.coroutines.runBlocking(Dispatchers.IO) { block() }
    }.getOrNull()

    private fun registerNsd(name: String, port: Int) {
        runCatching {
            val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
            val info = NsdServiceInfo().apply {
                serviceName = name.take(32)
                serviceType = NSD_SERVICE_TYPE
                setPort(port)
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo?) = Unit
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo?) = Unit
            }
            nsdManager = mgr
            nsdListener = listener
            mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun unregisterNsd() {
        runCatching {
            val listener = nsdListener
            if (listener != null) nsdManager?.unregisterService(listener)
        }
        nsdListener = null
    }

    companion object {
        const val NSD_SERVICE_TYPE = "_nomadfield._tcp."
        private const val SANDBOX_ASSET_CSP =
            "default-src 'self' data: blob:; script-src 'none'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; media-src 'self' data: blob:; object-src 'none'; base-uri 'self';"

        fun detectLocalIpv4(): String? = runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            var fallback: String? = null
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                val addrs = intf.inetAddresses
                for (addr in addrs) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.startsWith("192.168.") || ip.startsWith("10.")) return ip
                        if (fallback == null) fallback = ip
                    }
                }
            }
            fallback
        }.getOrNull()
    }
}
