package com.example.core

import com.github.luben.zstd.ZstdInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.tukaani.xz.XZInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.LinkedHashMap

data class ZimArticleSummary(
    val entryIndex: Int,
    val namespace: Char,
    val url: String,
    val title: String,
    val mimeType: String,
    val snippet: String? = null,
    val matchKind: String = "TITLE" // "TITLE", "BODY", "FUZZY"
)

data class ZimIndexTarget(
    val entryIndex: Int,
    val clusterNumber: Int,
    val blobNumber: Int,
    val namespace: Char,
    val url: String,
    val title: String
)

data class ZimBlobContent(
    val mimeType: String,
    val title: String,
    val url: String,
    val namespace: Char,
    val bytes: ByteArray
)

/**
 * Pure-Kotlin OpenZIM v5 / v6.x archive reader supporting:
 * - Uncompressed (0/1), XZ/LZMA2 (4), and Zstandard (5) clusters
 * - Standard (4-byte) and extended (8-byte) cluster blob offset tables
 * - Redirect chain resolution
 * - Binary search over the sorted urlPtrPos table for O(log N) lookups
 * - Fast article listing & title search (works even when titlePtrPos == -1 on ZIM v6.3)
 * - LRU cluster cache for instant WebView asset/article serving
 */
class ZimArchiveReader private constructor(
    val file: File,
    val header: ZimHeaderInfo,
    private val raf: RandomAccessFile,
    private val mimeTypes: List<String>
) : Closeable {

    private val mutex = Mutex()
    private val clusterCache = object : LinkedHashMap<Int, DecodedCluster>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, DecodedCluster>?): Boolean {
            return size > 4
        }
    }

    private data class DirEntry(
        val index: Int,
        val mimeIndex: Int,
        val mimeType: String,
        val namespace: Char,
        val url: String,
        val title: String,
        val redirectIndex: Int?,
        val clusterNumber: Int,
        val blobNumber: Int
    ) {
        val isRedirect: Boolean get() = mimeIndex == 0xFFFF
        val isLinkTarget: Boolean get() = mimeIndex == 0xFFFE
        val isDeleted: Boolean get() = mimeIndex == 0xFFFD
    }

    private data class DecodedCluster(
        val isExtended: Boolean,
        val data: ByteArray,
        val blobCount: Int
    ) {
        fun getBlob(blobIndex: Int): ByteArray? {
            if (blobIndex < 0 || blobIndex >= blobCount) return null
            val offsetSize = if (isExtended) 8 else 4
            val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
            val start = if (isExtended) buf.getLong(blobIndex * offsetSize).toInt() else buf.getInt(blobIndex * offsetSize)
            val end = if (isExtended) buf.getLong((blobIndex + 1) * offsetSize).toInt() else buf.getInt((blobIndex + 1) * offsetSize)
            if (start < 0 || end < start || end > data.size) return null
            return data.copyOfRange(start, end)
        }
    }

    private var cachedContentRange: Pair<Int, Int>? = null
    private var cachedSampleArticles: List<ZimArticleSummary>? = null
    private var illustrationChecked = false
    private var cachedIllustration: ByteArray? = null
    private val articleThumbCache = object : LinkedHashMap<Int, ByteArray>(48, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, ByteArray>?): Boolean {
            return size > 64
        }
    }

    suspend fun getPackageIllustration(): ByteArray? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (illustrationChecked) return@withLock cachedIllustration
            illustrationChecked = true
            val candidates = listOf(
                'X' to "illustration/96x96@1",
                'X' to "illustration/48x48@1",
                'X' to "illustration/48x48@1.png",
                'M' to "Illustration_96x96@1",
                'M' to "Illustration_48x48@1",
                '-' to "favicon",
                '-' to "favicon.png",
                'I' to "favicon.png",
                '-' to "icon.png",
                'I' to "logo.png"
            )
            for ((ns, url) in candidates) {
                val idx = exactLookupUrlLocked(ns, url)
                if (idx != null) {
                    val blob = readEntryBlobLocked(idx)
                    if (blob != null && blob.bytes.isNotEmpty() && blob.bytes.size <= 2 * 1024 * 1024) {
                        cachedIllustration = blob.bytes
                        return@withLock blob.bytes
                    }
                }
            }
            // Fallback 1: check X / M / - metadata namespaces for any raster illustration/icon
            val total = totalEntryCount()
            for (ns in listOf('X', 'M', '-')) {
                val lo = lowerBoundNamespaceLocked(ns, total)
                val hi = if (lo < total) upperBoundNamespaceLocked(ns, lo, total).coerceAtMost(lo + 60) else lo
                for (idx in lo until hi) {
                    val entry = readDirEntryLocked(idx) ?: continue
                    if (entry.mimeType.startsWith("image/", ignoreCase = true) &&
                        !entry.mimeType.contains("svg", ignoreCase = true) &&
                        (entry.url.contains("illustration", ignoreCase = true) ||
                            entry.url.contains("icon", ignoreCase = true) ||
                            entry.url.contains("favicon", ignoreCase = true) ||
                            entry.url.contains("logo", ignoreCase = true))
                    ) {
                        val blob = readEntryBlobLocked(idx)
                        if (blob != null && blob.bytes.size in 100..(2 * 1024 * 1024)) {
                            cachedIllustration = blob.bytes
                            return@withLock blob.bytes
                        }
                    }
                }
            }
            // Fallback 2: extract hero image from first main/sample HTML article
            val (cStart, cEnd) = findContentNamespaceRangeLocked()
            var checkedArticles = 0
            for (idx in cStart until cEnd.coerceAtMost(cStart + 400)) {
                val entry = readDirEntryLocked(idx) ?: continue
                if (!isHtmlArticle(entry)) continue
                val imgBytes = extractArticleThumbnailLocked(idx)
                if (imgBytes != null && imgBytes.isNotEmpty()) {
                    cachedIllustration = imgBytes
                    return@withLock imgBytes
                }
                checkedArticles++
                if (checkedArticles >= 6) break
            }
            null
        }
    }

    suspend fun getArticleThumbnail(entryIndex: Int): ByteArray? = withContext(Dispatchers.IO) {
        mutex.withLock {
            extractArticleThumbnailLocked(entryIndex)
        }
    }

    private fun extractArticleThumbnailLocked(entryIndex: Int): ByteArray? {
        val cached = articleThumbCache[entryIndex]
        if (cached != null) return cached.takeIf { it.isNotEmpty() }

        val article = readEntryBlobLocked(entryIndex) ?: run {
            articleThumbCache[entryIndex] = ByteArray(0)
            return null
        }
        if (!article.mimeType.contains("html", ignoreCase = true)) {
            articleThumbCache[entryIndex] = ByteArray(0)
            return null
        }
        val html = article.bytes.toString(Charsets.UTF_8).take(45_000)
        val srcMatches = ImgTagRegex.findAll(html).take(14)
        for (match in srcMatches) {
            val rawTag = match.value
            val rawSrc = match.groupValues[1].trim()
            if (shouldSkipThumbnailSrc(rawTag, rawSrc)) continue
            val resolved = resolveRelativeZimPath(article.namespace, article.url, rawSrc) ?: continue
            val imgBlob = readByPathLocked(resolved)
            if (imgBlob != null &&
                imgBlob.mimeType.startsWith("image/", ignoreCase = true) &&
                !imgBlob.mimeType.contains("svg", ignoreCase = true) &&
                imgBlob.bytes.size in 400..(3 * 1024 * 1024)
            ) {
                articleThumbCache[entryIndex] = imgBlob.bytes
                return imgBlob.bytes
            }
        }
        articleThumbCache[entryIndex] = ByteArray(0)
        return null
    }

    suspend fun getArticleThumbnailByPath(namespace: Char, url: String): ByteArray? = withContext(Dispatchers.IO) {
        val idx = mutex.withLock {
            exactLookupUrlLocked(namespace, url)
        } ?: return@withContext null
        getArticleThumbnail(idx)
    }

    suspend fun getMainPage(): ZimBlobContent? = withContext(Dispatchers.IO) {
        mutex.withLock {
            findMainPageLocked()
        }
    }

    private fun findMainPageLocked(): ZimBlobContent? {
        val mainIdx = header.mainPageIndex.toInt()
        if (mainIdx != -1 && mainIdx in 0 until totalEntryCount()) {
            readEntryBlobLocked(mainIdx)?.let { return it }
        }
        val (start, end) = findContentNamespaceRangeLocked()
        val contentNs = detectContentNamespaceLocked(start, end)
        val indexCandidates = listOf(
            "index.html",
            "index.htm",
            "index",
            "main.html",
            "Main_Page",
            "home.html",
            "start.html",
            "A/index.html"
        )
        for (ns in listOf(contentNs, 'C', 'A', '-').distinct()) {
            for (u in indexCandidates) {
                val idx = exactLookupUrlLocked(ns, u)
                if (idx != null) {
                    readEntryBlobLocked(idx)?.let { return it }
                }
            }
        }
        // Scan first 2500 content entries for an explicit index page, else first readable HTML article.
        var firstHtmlIdx: Int? = null
        val scanLimit = (start + 2500).coerceAtMost(end)
        for (i in start until scanLimit) {
            val entry = readDirEntryLocked(i) ?: continue
            if (!isReadableOrRedirectHtml(entry)) continue
            val lowerUrl = entry.url.lowercase()
            if (lowerUrl == "index.html" || lowerUrl.endsWith("/index.html") || lowerUrl == "index" || lowerUrl == "main.html") {
                readEntryBlobLocked(i)?.let { return it }
            }
            if (firstHtmlIdx == null && isHtmlArticle(entry)) {
                firstHtmlIdx = i
            }
        }
        if (firstHtmlIdx != null) {
            readEntryBlobLocked(firstHtmlIdx)?.let { return it }
        }
        // Global fallback scan if content namespace differed
        val globalLimit = totalEntryCount().coerceAtMost(1500)
        for (i in 0 until globalLimit) {
            val entry = readDirEntryLocked(i) ?: continue
            if (isHtmlArticle(entry)) {
                readEntryBlobLocked(i)?.let { return it }
            }
        }
        return null
    }

    suspend fun browseArticles(limit: Int = 60): List<ZimArticleSummary> = withContext(Dispatchers.IO) {
        mutex.withLock {
            cachedSampleArticles?.let { return@withLock it.take(limit) }
            val (start, end) = findContentNamespaceRangeLocked()
            val out = ArrayList<ZimArticleSummary>(limit)
            val seen = HashSet<String>()
            val maxScan = (end - start).coerceAtMost(8000)
            val step = if (maxScan > limit * 25) (maxScan / (limit * 6)).coerceAtLeast(1) else 1
            var i = start
            while (i < end && out.size < limit) {
                val entry = readDirEntryLocked(i)
                if (entry != null && isHtmlArticle(entry) && seen.add("${entry.namespace}/${entry.url}")) {
                    out.add(
                        ZimArticleSummary(
                            entryIndex = i,
                            namespace = entry.namespace,
                            url = entry.url,
                            title = entry.title.ifBlank { entry.url.substringAfterLast('/').replace('_', ' ') },
                            mimeType = entry.mimeType
                        )
                    )
                }
                i += step
            }
            // Top up via sequential scan if stride skipped HTML articles (common when assets/redirects dominate early entries)
            if (out.size < limit) {
                val seqEnd = end.coerceAtMost(start + 6000)
                for (idx in start until seqEnd) {
                    val entry = readDirEntryLocked(idx) ?: continue
                    if (isHtmlArticle(entry) && seen.add("${entry.namespace}/${entry.url}")) {
                        out.add(
                            ZimArticleSummary(
                                entryIndex = idx,
                                namespace = entry.namespace,
                                url = entry.url,
                                title = entry.title.ifBlank { entry.url.substringAfterLast('/').replace('_', ' ') },
                                mimeType = entry.mimeType
                            )
                        )
                        if (out.size >= limit) break
                    }
                }
            }
            // Last resort: scan across all entries if archive uses non-standard namespace or redirect-heavy directory
            if (out.isEmpty()) {
                val globalEnd = totalEntryCount().coerceAtMost(4000)
                for (idx in 0 until globalEnd) {
                    val entry = readDirEntryLocked(idx) ?: continue
                    if (isReadableOrRedirectHtml(entry) && seen.add("${entry.namespace}/${entry.url}")) {
                        out.add(
                            ZimArticleSummary(
                                entryIndex = idx,
                                namespace = entry.namespace,
                                url = entry.url,
                                title = entry.title.ifBlank { entry.url.substringAfterLast('/').replace('_', ' ') },
                                mimeType = if (entry.isRedirect) "text/html" else entry.mimeType
                            )
                        )
                        if (out.size >= limit) break
                    }
                }
            }
            // Promote index/main pages to top so users always see index files immediately
            val sorted = out.sortedWith(
                compareByDescending<ZimArticleSummary> { item ->
                    val u = item.url.lowercase()
                    when {
                        u == "index.html" || u == "index.htm" || u == "index" || u == "main_page" -> 3
                        u.endsWith("/index.html") || u == "main.html" || u == "home.html" -> 2
                        else -> 0
                    }
                }
            )
            cachedSampleArticles = sorted
            sorted
        }
    }

    suspend fun searchArticles(query: String, limit: Int = 40): List<ZimArticleSummary> =
        withContext(Dispatchers.IO) {
            val clean = query.trim()
            if (clean.isEmpty()) return@withContext browseArticles(limit)
            val needle = clean.lowercase()
            val needleUnderscore = needle.replace(' ', '_')
            val poolCap = (limit * 4).coerceAtLeast(36)
            mutex.withLock {
                val out = mutableListOf<ZimArticleSummary>()
                val seenUrls = hashSetOf<String>()
                val (start, end) = findContentNamespaceRangeLocked()

                // 1) Try fast binary-search jump around matching URL prefixes (capitalized, title-case, & raw)
                val ns = detectContentNamespaceLocked(start, end)
                val titleCase = clean.split(Regex("\\s+")).joinToString("_") { w ->
                    w.replaceFirstChar { it.uppercaseChar() }
                }
                val prefixes = linkedSetOf(
                    clean,
                    clean.replace(' ', '_'),
                    titleCase,
                    clean.replaceFirstChar { it.uppercaseChar() },
                    clean.replaceFirstChar { it.uppercaseChar() }.replace(' ', '_'),
                    clean.lowercase().replace(' ', '_')
                )
                for (prefix in prefixes) {
                    val hitIdx = lowerBoundUrlLocked(start, end, ns, prefix)
                    val scanEnd = (hitIdx + 60).coerceAtMost(end)
                    for (i in hitIdx until scanEnd) {
                        val entry = readDirEntryLocked(i) ?: continue
                        val urlLower = entry.url.lowercase()
                        val titleLower = entry.title.lowercase()
                        if (!urlLower.startsWith(prefix.lowercase().take(2)) && i > hitIdx + 5) break
                        if (isReadableOrRedirectHtml(entry) &&
                            (titleLower.contains(needle) || urlLower.contains(needleUnderscore))
                        ) {
                            if (seenUrls.add(entry.url)) {
                                out.add(
                                    ZimArticleSummary(
                                        entryIndex = i,
                                        namespace = entry.namespace,
                                        url = entry.url,
                                        title = entry.title.ifBlank { entry.url.replace('_', ' ') },
                                        mimeType = if (entry.isRedirect) "text/html" else entry.mimeType
                                    )
                                )
                            }
                        }
                        if (out.size >= poolCap) break
                    }
                    if (out.size >= poolCap) break
                }

                // 2) Scan content entries broadly if prefix jump found few matches
                if (out.size < limit) {
                    val maxEntriesToScan = (end - start).coerceAtMost(12000)
                    val stride = if ((end - start) > maxEntriesToScan) (end - start) / maxEntriesToScan else 1
                    var i = start
                    while (i < end && out.size < poolCap) {
                        val entry = readDirEntryLocked(i)
                        if (entry != null && isReadableOrRedirectHtml(entry)) {
                            val tLower = entry.title.lowercase()
                            val uLower = entry.url.lowercase()
                            if (tLower.contains(needle) || uLower.contains(needleUnderscore)) {
                                if (seenUrls.add(entry.url)) {
                                    out.add(
                                        ZimArticleSummary(
                                            entryIndex = i,
                                            namespace = entry.namespace,
                                            url = entry.url,
                                            title = entry.title.ifBlank { entry.url.replace('_', ' ') },
                                            mimeType = if (entry.isRedirect) "text/html" else entry.mimeType
                                        )
                                    )
                                }
                            }
                        }
                        i += stride
                    }
                }

                out.sortedByDescending { item ->
                    val tLower = item.title.trim().lowercase()
                    val uLeaf = item.url.substringAfterLast('/').trim().lowercase()
                    val isDerivative = tLower.contains("'") || tLower.contains("’") ||
                        tLower.contains("(") || tLower.contains("list of ") ||
                        tLower.contains("disambiguation")
                    when {
                        tLower == needle -> 100_000
                        uLeaf == needleUnderscore -> 90_000
                        tLower.startsWith(needle) && !isDerivative -> 40_000 - (tLower.length * 20)
                        tLower.startsWith(needle) -> 12_000 - (tLower.length * 20)
                        !isDerivative -> 5_000 - (tLower.length * 10)
                        else -> 1_000 - (tLower.length * 10)
                    }
                }.take(limit)
            }
        }

    suspend fun collectHtmlArticlesByCluster(): Map<Int, List<ZimIndexTarget>> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val (start, end) = findContentNamespaceRangeLocked()
                val grouped = LinkedHashMap<Int, MutableList<ZimIndexTarget>>()
                for (i in start until end) {
                    val entry = readDirEntryLocked(i) ?: continue
                    if (!isHtmlArticle(entry)) continue
                    val list = grouped.getOrPut(entry.clusterNumber) { mutableListOf() }
                    list.add(
                        ZimIndexTarget(
                            entryIndex = i,
                            clusterNumber = entry.clusterNumber,
                            blobNumber = entry.blobNumber,
                            namespace = entry.namespace,
                            url = entry.url,
                            title = entry.title.ifBlank { entry.url.replace('_', ' ') }
                        )
                    )
                }
                grouped
            }
        }

    suspend fun readClusterHtmlTexts(
        clusterNumber: Int,
        targets: List<ZimIndexTarget>
    ): List<Pair<ZimIndexTarget, String>> = withContext(Dispatchers.IO) {
        if (targets.isEmpty()) return@withContext emptyList()
        mutex.withLock {
            val cluster = readClusterLocked(clusterNumber) ?: return@withLock emptyList()
            val out = ArrayList<Pair<ZimIndexTarget, String>>(targets.size)
            for (target in targets) {
                val bytes = cluster.getBlob(target.blobNumber) ?: continue
                if (bytes.isEmpty() || bytes.size > 2 * 1024 * 1024) continue
                out.add(target to String(bytes, Charsets.UTF_8))
            }
            out
        }
    }

    suspend fun readByIndex(entryIndex: Int): ZimBlobContent? = withContext(Dispatchers.IO) {
        mutex.withLock {
            readEntryBlobLocked(entryIndex)
        }
    }

    suspend fun readByPath(rawPath: String): ZimBlobContent? = withContext(Dispatchers.IO) {
        mutex.withLock {
            readByPathLocked(rawPath)
        }
    }

    private fun readByPathLocked(rawPath: String): ZimBlobContent? {
        val rawClean = decodePercentPreservePlus(
            rawPath.substringBefore('#').substringBefore('?')
        ).trimStart('/')
        val segs = mutableListOf<String>()
        for (part in rawClean.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (segs.isNotEmpty()) segs.removeAt(segs.lastIndex)
                else -> segs.add(part)
            }
        }
        val cleaned = segs.joinToString("/")
        if (cleaned.isBlank()) {
            return findMainPageLocked()
        }

        // Try direct namespace-prefixed path first (e.g. "C/Water", "A/Water", "-/mw/style.css", "I/foo.jpg")
        val candidates = linkedSetOf<Pair<Char, String>>()
        if (cleaned.length >= 2 && cleaned[1] == '/') {
            val outerNs = cleaned[0]
            val innerPath = cleaned.substring(2)
            candidates.add(outerNs to innerPath)
            // Handle relative paths like "C/I/img.png" or "A/-/style.css" emitted inside HTML articles
            if (innerPath.length >= 2 && innerPath[1] == '/' &&
                innerPath[0] in listOf('C', 'A', 'I', '-', 'X', 'M')
            ) {
                candidates.add(innerPath[0] to innerPath.substring(2))
            }
        }
        val (start, end) = findContentNamespaceRangeLocked()
        val contentNs = detectContentNamespaceLocked(start, end)
        candidates.add(contentNs to cleaned)
        if (contentNs != 'C') candidates.add('C' to cleaned)
        if (contentNs != 'A') candidates.add('A' to cleaned)
        candidates.add('I' to cleaned)
        candidates.add('-' to cleaned)
        candidates.add('X' to cleaned)
        candidates.add('M' to cleaned)
        if (rawClean.endsWith("/") && !cleaned.endsWith(".html", ignoreCase = true)) {
            candidates.add(contentNs to "$cleaned/index.html")
            candidates.add('C' to "$cleaned/index.html")
            candidates.add('A' to "$cleaned/index.html")
        }

        for ((ns, url) in candidates) {
            val idx = exactLookupUrlLocked(ns, url)
            if (idx != null) {
                readEntryBlobLocked(idx)?.let { return it }
            }
        }
        return null
    }

    private fun decodePercentPreservePlus(raw: String): String {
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

    private fun shouldSkipThumbnailSrc(tag: String, src: String): Boolean {
        val lower = src.lowercase()
        val tagLower = tag.lowercase()
        if (lower.isEmpty() || lower.startsWith("data:") || lower.startsWith("http://") || lower.startsWith("https://")) return true
        if (lower.endsWith(".svg") || lower.endsWith(".ico") || lower.contains(".svg?")) return true
        if (listOf("icon", "logo", "button", "star", "padlock", "ambox", "disambig", "commons-logo", "wikidata", "wikibooks", "wiktionary", "speaker", "edit", "chevron", "arrow", "flag_of_").any { it in lower }) {
            return true
        }
        val widthMatch = WidthAttrRegex.find(tagLower)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (widthMatch != null && widthMatch < 40) return true
        return false
    }

    private fun resolveRelativeZimPath(articleNs: Char, articleUrl: String, rawSrc: String): String? {
        val cleanSrc = rawSrc.substringBefore('#').substringBefore('?')
        if (cleanSrc.isBlank()) return null
        if (cleanSrc.startsWith("/")) return cleanSrc.trimStart('/')
        val baseDir = articleUrl.substringBeforeLast('/', missingDelimiterValue = "")
        val baseSegments = mutableListOf<String>()
        baseSegments.add(articleNs.toString())
        if (baseDir.isNotEmpty()) {
            baseDir.split('/').filter { it.isNotEmpty() }.forEach { baseSegments.add(it) }
        }
        for (part in cleanSrc.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (baseSegments.isNotEmpty()) baseSegments.removeAt(baseSegments.lastIndex)
                else -> baseSegments.add(part)
            }
        }
        return baseSegments.joinToString("/").takeIf { it.isNotBlank() }
    }

    private fun totalEntryCount(): Int = header.articleCount.toLong().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    private fun readEntryBlobLocked(startIndex: Int): ZimBlobContent? {
        var currentIdx = startIndex
        val visited = hashSetOf<Int>()
        for (hop in 0 until 8) {
            if (!visited.add(currentIdx)) return null
            val entry = readDirEntryLocked(currentIdx) ?: return null
            if (entry.isDeleted || entry.isLinkTarget) return null
            if (entry.isRedirect) {
                currentIdx = entry.redirectIndex ?: return null
                continue
            }
            val cluster = readClusterLocked(entry.clusterNumber) ?: return null
            val bytes = cluster.getBlob(entry.blobNumber) ?: return null
            return ZimBlobContent(
                mimeType = entry.mimeType.ifBlank { "application/octet-stream" },
                title = entry.title.ifBlank { entry.url.substringAfterLast('/').replace('_', ' ') },
                url = entry.url,
                namespace = entry.namespace,
                bytes = bytes
            )
        }
        return null
    }

    private fun findContentNamespaceRangeLocked(): Pair<Int, Int> {
        cachedContentRange?.let { return it }
        val total = totalEntryCount()
        if (total <= 0) return 0 to 0

        // ZIM v6 uses namespace 'C'; older ZIM v5 uses 'A'.
        for (ns in listOf('C', 'A')) {
            val lo = lowerBoundNamespaceLocked(ns, total)
            if (lo < total) {
                val entry = readDirEntryLocked(lo)
                if (entry != null && entry.namespace == ns) {
                    val hi = upperBoundNamespaceLocked(ns, lo, total)
                    val pair = lo to hi
                    cachedContentRange = pair
                    return pair
                }
            }
        }
        val fallback = 0 to total
        cachedContentRange = fallback
        return fallback
    }

    private fun detectContentNamespaceLocked(start: Int, end: Int): Char {
        if (start >= end) return 'C'
        return readDirEntryLocked(start)?.namespace ?: 'C'
    }

    private fun lowerBoundNamespaceLocked(ns: Char, total: Int): Int {
        var lo = 0
        var hi = total
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            val entry = readDirEntryLocked(mid)
            if (entry == null || entry.namespace.code < ns.code) {
                lo = mid + 1
            } else {
                hi = mid
            }
        }
        return lo
    }

    private fun upperBoundNamespaceLocked(ns: Char, startLo: Int, total: Int): Int {
        var lo = startLo
        var hi = total
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            val entry = readDirEntryLocked(mid)
            if (entry != null && entry.namespace.code <= ns.code) {
                lo = mid + 1
            } else {
                hi = mid
            }
        }
        return lo
    }

    private fun lowerBoundUrlLocked(start: Int, end: Int, ns: Char, prefix: String): Int {
        var lo = start
        var hi = end
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            val entry = readDirEntryLocked(mid)
            val cmp = when {
                entry == null -> -1
                entry.namespace != ns -> entry.namespace.code.compareTo(ns.code)
                else -> compareUnsignedUtf8(entry.url, prefix)
            }
            if (cmp < 0) lo = mid + 1 else hi = mid
        }
        return lo
    }

    private fun exactLookupUrlLocked(ns: Char, url: String): Int? {
        val total = totalEntryCount()
        var lo = 0
        var hi = total - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val entry = readDirEntryLocked(mid) ?: break
            val cmp = if (entry.namespace != ns) {
                entry.namespace.code.compareTo(ns.code)
            } else {
                compareUnsignedUtf8(entry.url, url)
            }
            when {
                cmp < 0 -> lo = mid + 1
                cmp > 0 -> hi = mid - 1
                else -> return mid
            }
        }
        return null
    }

    private fun compareUnsignedUtf8(a: String, b: String): Int {
        val ab = a.toByteArray(Charsets.UTF_8)
        val bb = b.toByteArray(Charsets.UTF_8)
        val len = minOf(ab.size, bb.size)
        for (i in 0 until len) {
            val diff = (ab[i].toInt() and 0xFF) - (bb[i].toInt() and 0xFF)
            if (diff != 0) return diff
        }
        return ab.size - bb.size
    }

    private fun isHtmlArticle(entry: DirEntry): Boolean {
        if (entry.isRedirect || entry.isDeleted || entry.isLinkTarget) return false
        if (!entry.mimeType.startsWith("text/html", ignoreCase = true)) return false
        val u = entry.url
        if (u.startsWith("_") || u.startsWith("-/")) return false
        return true
    }

    private fun isReadableOrRedirectHtml(entry: DirEntry): Boolean {
        if (entry.isDeleted || entry.isLinkTarget) return false
        val u = entry.url
        if (u.startsWith("_") || u.startsWith("-/") || u.endsWith(".css") || u.endsWith(".js") ||
            u.endsWith(".png") || u.endsWith(".jpg") || u.endsWith(".jpeg") ||
            u.endsWith(".webp") || u.endsWith(".svg") || u.endsWith(".woff2")
        ) return false
        return entry.isRedirect || entry.mimeType.startsWith("text/html", ignoreCase = true)
    }

    private fun readUrlPtrLocked(index: Int): Long {
        if (index < 0 || index >= totalEntryCount()) return -1L
        val pos = header.urlPtrPos + index.toLong() * 8L
        raf.seek(pos)
        return readLittleEndianLong()
    }

    private fun readClusterPtrLocked(clusterNumber: Int): Long {
        if (clusterNumber < 0 || clusterNumber.toUInt() >= header.clusterCount) return -1L
        val pos = header.clusterPtrPos + clusterNumber.toLong() * 8L
        raf.seek(pos)
        return readLittleEndianLong()
    }

    private fun readDirEntryLocked(index: Int): DirEntry? {
        val ptr = readUrlPtrLocked(index)
        if (ptr <= 0L || ptr >= raf.length()) return null
        return runCatching {
            raf.seek(ptr)
            val raw = ByteArray(512.coerceAtMost((raf.length() - ptr).toInt()))
            val read = raf.read(raw)
            if (read < 10) return null
            val buf = ByteBuffer.wrap(raw, 0, read).order(ByteOrder.LITTLE_ENDIAN)
            val mimeIndex = buf.short.toInt() and 0xFFFF
            buf.get() // parameter length
            val namespace = (buf.get().toInt() and 0xFF).toChar()
            buf.int // revision

            val redirectIdx: Int?
            val clusterNum: Int
            val blobNum: Int
            when (mimeIndex) {
                0xFFFF -> {
                    redirectIdx = buf.int
                    clusterNum = 0
                    blobNum = 0
                }
                0xFFFE, 0xFFFD -> {
                    redirectIdx = null
                    clusterNum = 0
                    blobNum = 0
                }
                else -> {
                    redirectIdx = null
                    clusterNum = buf.int
                    blobNum = buf.int
                }
            }

            val urlStart = buf.position()
            var cursor = urlStart
            while (cursor < read && raw[cursor] != 0.toByte()) cursor++
            val url = if (cursor < read) {
                String(raw, urlStart, cursor - urlStart, Charsets.UTF_8)
            } else {
                // Rare extra-long URL fallback directly from raf
                readNullTerminatedString(ptr + urlStart)
            }
            val titleStart = cursor + 1
            var titleEnd = titleStart
            while (titleEnd < read && raw[titleEnd] != 0.toByte()) titleEnd++
            val title = if (titleStart < read && titleEnd <= read) {
                String(raw, titleStart, titleEnd - titleStart, Charsets.UTF_8)
            } else ""

            val mimeStr = when {
                mimeIndex in mimeTypes.indices -> mimeTypes[mimeIndex]
                mimeIndex == 0xFFFF -> "redirect"
                else -> ""
            }
            DirEntry(
                index = index,
                mimeIndex = mimeIndex,
                mimeType = mimeStr,
                namespace = namespace,
                url = url,
                title = title,
                redirectIndex = redirectIdx,
                clusterNumber = clusterNum,
                blobNumber = blobNum
            )
        }.getOrNull()
    }

    private fun readClusterLocked(clusterNumber: Int): DecodedCluster? {
        clusterCache[clusterNumber]?.let { return it }
        val startOffset = readClusterPtrLocked(clusterNumber)
        if (startOffset <= 0L || startOffset >= raf.length()) return null
        val nextOffset = if (clusterNumber + 1 < header.clusterCount.toInt()) {
            readClusterPtrLocked(clusterNumber + 1).takeIf { it > startOffset } ?: header.checksumPos
        } else {
            header.checksumPos.takeIf { it > startOffset } ?: raf.length()
        }
        val compressedLen = (nextOffset - startOffset - 1L).coerceIn(0L, 48L * 1024L * 1024L).toInt()
        if (compressedLen <= 0) return null

        return runCatching {
            raf.seek(startOffset)
            val infoByte = raf.readUnsignedByte()
            val compression = infoByte and 0x0F
            val isExtended = (infoByte and 0x10) != 0

            val compressedBytes = ByteArray(compressedLen)
            raf.readFully(compressedBytes)

            val rawCluster = when (compression) {
                0, 1 -> compressedBytes
                4 -> XZInputStream(ByteArrayInputStream(compressedBytes)).use { readBounded(it) }
                5 -> ZstdInputStream(ByteArrayInputStream(compressedBytes)).use { readBounded(it) }
                else -> error("Unsupported OpenZIM cluster compression code: $compression")
            }

            val offsetSize = if (isExtended) 8 else 4
            if (rawCluster.size < offsetSize) return null
            val firstOffset = ByteBuffer.wrap(rawCluster, 0, offsetSize)
                .order(ByteOrder.LITTLE_ENDIAN)
                .let { if (isExtended) it.long.toInt() else it.int }
            val blobCount = (firstOffset / offsetSize) - 1
            if (blobCount <= 0) return null

            DecodedCluster(isExtended = isExtended, data = rawCluster, blobCount = blobCount)
                .also { clusterCache[clusterNumber] = it }
        }.getOrNull()
    }

    private fun readBounded(stream: java.io.InputStream, maxBytes: Int = 32 * 1024 * 1024): ByteArray {
        val out = ByteArrayOutputStream(64 * 1024)
        val buf = ByteArray(32 * 1024)
        var total = 0
        while (true) {
            val r = stream.read(buf)
            if (r <= 0) break
            total += r
            if (total > maxBytes) error("Cluster exceeded safe decompression cap")
            out.write(buf, 0, r)
        }
        return out.toByteArray()
    }

    private fun readLittleEndianLong(): Long {
        val b = ByteArray(8)
        raf.readFully(b)
        return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).long
    }

    private fun readNullTerminatedString(offset: Long): String {
        raf.seek(offset)
        val out = ByteArrayOutputStream(64)
        for (i in 0 until 1024) {
            val c = raf.read()
            if (c <= 0) break
            out.write(c)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    override fun close() {
        runCatching { raf.close() }
    }

    companion object {
        private val ImgTagRegex = Regex("""<img\b[^>]*?\bsrc\s*=\s*["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
        private val WidthAttrRegex = Regex("""\bwidth\s*=\s*["']?(\d+)""", RegexOption.IGNORE_CASE)

        suspend fun open(file: File): Result<ZimArchiveReader> = withContext(Dispatchers.IO) {
            runCatching {
                require(file.exists() && file.isFile) { "ZIM file not found on disk: ${file.name}" }
                val header = ZimInspector.inspectFile(file)
                check(header.isValid) { header.note }
                val raf = RandomAccessFile(file, "r")
                try {
                    raf.seek(header.mimeListPos)
                    val mimeBytes = ByteArray(4096.coerceAtMost((raf.length() - header.mimeListPos).toInt()))
                    val read = raf.read(mimeBytes)
                    val mimes = mutableListOf<String>()
                    var start = 0
                    for (i in 0 until read) {
                        if (mimeBytes[i] == 0.toByte()) {
                            if (i == start) break
                            mimes.add(String(mimeBytes, start, i - start, Charsets.UTF_8))
                            start = i + 1
                        }
                    }
                    ZimArchiveReader(file, header, raf, mimes)
                } catch (e: Exception) {
                    runCatching { raf.close() }
                    throw e
                }
            }
        }
    }
}
