package com.example.core

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext

data class KolibriContentNode(
    val id: String,
    val title: String,
    val description: String,
    val kind: String,
    val parentId: String?,
    val childCount: Int = 0,
    val primaryExt: String? = null,
    val primarySizeBytes: Long = 0L,
    val primaryLocalFileId: String? = null
) {
    val isTopic: Boolean get() = kind.equals("topic", ignoreCase = true)

    val sizeLabel: String
        get() = when {
            primarySizeBytes >= 1_048_576L -> "%.1f MB".format(primarySizeBytes / 1_048_576f)
            primarySizeBytes >= 1024L -> "${primarySizeBytes / 1024L} KB"
            primarySizeBytes > 0L -> "$primarySizeBytes B"
            else -> ""
        }
}

data class KolibriFileAsset(
    val localFileId: String,
    val extension: String,
    val fileSize: Long,
    val preset: String,
    val downloadUrl: String
) {
    val sizeLabel: String
        get() = when {
            fileSize >= 1_048_576L -> "%.1f MB".format(fileSize / 1_048_576f)
            fileSize >= 1024L -> "${fileSize / 1024L} KB"
            fileSize > 0L -> "$fileSize B"
            else -> ""
        }
}

data class KolibriFolderItem(
    val nodeId: String,
    val title: String,
    val asset: KolibriFileAsset
)

data class KolibriFolderSummary(
    val topicId: String,
    val totalFiles: Int,
    val cachedFiles: Int,
    val totalBytes: Long,
    val remainingBytes: Long,
    val truncated: Boolean,
    val items: List<KolibriFolderItem>
) {
    val remainingFiles: Int get() = (totalFiles - cachedFiles).coerceAtLeast(0)
}

data class KolibriFolderProgress(
    val doneFiles: Int,
    val totalFiles: Int,
    val failedFiles: Int,
    val currentTitle: String,
    val downloadedBytes: Long,
    val totalBytes: Long
) {
    val fraction: Float
        get() = when {
            totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
            totalFiles > 0 -> (doneFiles.toFloat() / totalFiles).coerceIn(0f, 1f)
            else -> 0f
        }
}

data class KolibriFolderDownloadResult(
    val downloadedCount: Int,
    val skippedCachedCount: Int,
    val failedCount: Int
)

fun formatKolibriBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> "%.2f GB".format(bytes / 1_073_741_824f)
    bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576f)
    bytes >= 1024L -> "${bytes / 1024L} KB"
    bytes > 0L -> "$bytes B"
    else -> "0 MB"
}

/**
 * Reads Learning Equality Kolibri channel `.sqlite3` content databases locally and resolves/caches
 * individual openable assets (PDF, EPUB, HTML5 apps, MP4/WebM, MP3/OGG, images) from Kolibri CDN.
 */
object KolibriArchiveReader {
    private const val STUDIO_STORAGE_BASE = "https://studio.learningequality.org/content/storage"

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun isValidSqliteFile(file: File): Boolean {
        if (!file.exists() || file.length() < 16L) return false
        return runCatching {
            file.inputStream().use { inp ->
                val header = ByteArray(15)
                val read = inp.read(header)
                read == 15 && String(header, Charsets.US_ASCII) == "SQLite format 3"
            }
        }.getOrDefault(false)
    }

    suspend fun getChannelTitle(dbPath: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            openReadOnly(dbPath).use { db ->
                db.rawQuery("SELECT name FROM content_channelmetadata LIMIT 1", null).use { cur ->
                    if (cur.moveToFirst()) cur.getString(0)?.takeIf { it.isNotBlank() } else null
                }
            }
        }.getOrNull()
    }

    suspend fun listChildren(
        dbPath: String,
        parentId: String?
    ): Result<Pair<String?, List<KolibriContentNode>>> = withContext(Dispatchers.IO) {
        runCatching {
            openReadOnly(dbPath).use { db ->
                var effectiveParent = parentId
                if (effectiveParent == null) {
                    val roots = queryNodesByParent(db, null)
                    if (roots.size == 1 && roots.first().isTopic) {
                        effectiveParent = roots.first().id
                    } else {
                        return@use null to roots
                    }
                }
                effectiveParent to queryNodesByParent(db, effectiveParent)
            }
        }
    }

    suspend fun searchNodes(
        dbPath: String,
        query: String,
        limit: Int = 60
    ): Result<List<KolibriContentNode>> = withContext(Dispatchers.IO) {
        runCatching {
            val q = query.trim()
            if (q.isBlank()) return@runCatching emptyList()
            openReadOnly(dbPath).use { db ->
                val cols = tableColumns(db, "content_contentnode")
                val availClause = if ("available" in cols) "AND (available IS NULL OR available != 0)" else ""
                val descExpr = if ("description" in cols) "COALESCE(description, '')" else "''"
                val parentExpr = if ("parent_id" in cols) "parent_id" else "NULL"
                val kindExpr = if ("kind" in cols) "COALESCE(kind, 'document')" else "'document'"
                val like = "%$q%"
                val sql = """
                    SELECT id, COALESCE(title, ''), $descExpr, $kindExpr, $parentExpr
                    FROM content_contentnode
                    WHERE (title LIKE ? COLLATE NOCASE OR $descExpr LIKE ? COLLATE NOCASE)
                    $availClause
                    ORDER BY CASE WHEN $kindExpr = 'topic' THEN 1 ELSE 0 END, title COLLATE NOCASE
                    LIMIT ?
                """.trimIndent()
                val nodes = mutableListOf<KolibriContentNode>()
                db.rawQuery(sql, arrayOf(like, like, limit.toString())).use { cur ->
                    while (cur.moveToNext()) {
                        val id = cur.getString(0) ?: continue
                        val title = cur.getString(1).orEmpty().ifBlank { "Untitled" }
                        val desc = cur.getString(2).orEmpty()
                        val kind = cur.getString(3).orEmpty().ifBlank { "document" }
                        val pid = if (cur.isNull(4)) null else cur.getString(4)
                        nodes.add(
                            enrichNode(
                                db = db,
                                id = id,
                                title = title,
                                description = desc,
                                kind = kind,
                                parentId = pid,
                                hasAvailableCol = "available" in cols
                            )
                        )
                    }
                }
                nodes
            }
        }
    }

    suspend fun resolvePrimaryFiles(
        dbPath: String,
        nodeId: String
    ): Result<List<KolibriFileAsset>> = withContext(Dispatchers.IO) {
        runCatching {
            openReadOnly(dbPath).use { db ->
                queryFilesForNode(db, nodeId)
            }
        }
    }

    fun localAssetFile(context: Context, asset: KolibriFileAsset): File {
        val dir = File(context.filesDir, "kolibri_assets").apply { if (!exists()) mkdirs() }
        val safeExt = asset.extension.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "bin" }
        return File(dir, "${asset.localFileId}.$safeExt")
    }

    fun isAssetCached(context: Context, asset: KolibriFileAsset): Boolean {
        val f = localAssetFile(context, asset)
        return f.exists() && f.length() > 0L
    }

    suspend fun downloadNodeAsset(
        context: Context,
        asset: KolibriFileAsset,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val target = localAssetFile(context, asset)
            if (target.exists() && target.length() > 0L) {
                onProgress(1f)
                return@runCatching target
            }
            val part = File(target.parentFile, "${target.name}.part")
            val req = Request.Builder()
                .url(asset.downloadUrl)
                .header("User-Agent", "CampoLibreAndroid/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Kolibri asset HTTP ${resp.code}")
                val total = (resp.body?.contentLength() ?: -1L).takeIf { it > 0L } ?: asset.fileSize
                val stream = resp.body?.byteStream() ?: error("Empty asset stream")
                FileOutputStream(part).use { out ->
                    val buf = ByteArray(32 * 1024)
                    var written = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = stream.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        written += read
                        if (total > 0L) {
                            onProgress((written.toFloat() / total).coerceIn(0f, 0.99f))
                        }
                    }
                    out.flush()
                }
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.inputStream().use { inp -> target.outputStream().use { out -> inp.copyTo(out) } }
                part.delete()
            }
            onProgress(1f)
            target
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    suspend fun extractHtml5Package(
        context: Context,
        zipFile: File,
        checksum: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val safeDirName = checksum.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { zipFile.nameWithoutExtension }
            val destDir = File(context.cacheDir, "kolibri_html/$safeDirName").apply { mkdirs() }
            val canonicalRoot = destDir.canonicalPath
            val existingIndex = findHtmlEntry(destDir)
            if (existingIndex != null) return@runCatching existingIndex

            ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                val buf = ByteArray(32 * 1024)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val outFile = File(destDir, entry.name)
                    val outCanonical = outFile.canonicalPath
                    require(outCanonical == canonicalRoot || outCanonical.startsWith(canonicalRoot + File.separator)) {
                        "Unsafe zip entry path: ${entry.name}"
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { out ->
                            while (true) {
                                val r = zis.read(buf)
                                if (r <= 0) break
                                out.write(buf, 0, r)
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
            findHtmlEntry(destDir) ?: error("No index.html or HTML entry found inside package.")
        }
    }

    private val preferredExtensions = setOf(
        "pdf", "epub", "zip", "h5p", "mp4", "webm", "mkv",
        "mp3", "ogg", "m4a", "wav", "png", "jpg", "jpeg", "webp", "gif", "txt", "md", "html"
    )

    /**
     * Walks a Kolibri topic folder recursively using batched SQL queries to collect every
     * unique downloadable primary lesson asset, computing cached vs remaining counts and sizes.
     */
    suspend fun inspectFolderAssets(
        context: Context,
        dbPath: String,
        topicId: String,
        maxFiles: Int = 2500
    ): Result<KolibriFolderSummary> = withContext(Dispatchers.IO) {
        runCatching {
            openReadOnly(dbPath).use { db ->
                val nodeCols = tableColumns(db, "content_contentnode")
                val availClause = if ("available" in nodeCols) "AND (available IS NULL OR available != 0)" else ""
                val kindExpr = if ("kind" in nodeCols) "COALESCE(kind, 'document')" else "'document'"
                val sortExpr = if ("sort_order" in nodeCols) "COALESCE(sort_order, 0)" else "0"

                val visitedTopics = HashSet<String>()
                var frontier = listOf(topicId)
                visitedTopics.add(topicId)

                val leafNodes = ArrayList<Pair<String, String>>() // nodeId to title
                var truncated = false

                while (frontier.isNotEmpty() && !truncated) {
                    coroutineContext.ensureActive()
                    val nextFrontier = ArrayList<String>()
                    for (batch in frontier.chunked(350)) {
                        val placeholders = batch.joinToString(",") { "?" }
                        val sql = """
                            SELECT id, COALESCE(title, ''), $kindExpr
                            FROM content_contentnode
                            WHERE parent_id IN ($placeholders) $availClause
                            ORDER BY $sortExpr, title COLLATE NOCASE
                        """.trimIndent()
                        db.rawQuery(sql, batch.toTypedArray()).use { cur ->
                            while (cur.moveToNext()) {
                                val id = cur.getString(0) ?: continue
                                val title = cur.getString(1).orEmpty().ifBlank { "Untitled" }
                                val kind = cur.getString(2).orEmpty()
                                if (kind.equals("topic", ignoreCase = true)) {
                                    if (visitedTopics.add(id)) nextFrontier.add(id)
                                } else {
                                    leafNodes.add(id to title)
                                    if (leafNodes.size >= maxFiles) {
                                        truncated = true
                                        break
                                    }
                                }
                            }
                        }
                        if (truncated) break
                    }
                    frontier = nextFrontier
                }

                // Batch-query all content_file rows for collected leaf nodes
                val assetsByNode = HashMap<String, MutableList<KolibriFileAsset>>(leafNodes.size)
                if (leafNodes.isNotEmpty()) {
                    val fileCols = tableColumns(db, "content_file")
                    val thumbExpr = if ("thumbnail" in fileCols) "COALESCE(f.thumbnail, 0)" else "0"
                    val suppExpr = if ("supplementary" in fileCols) "COALESCE(f.supplementary, 0)" else "0"
                    val presetExpr = if ("preset" in fileCols) "COALESCE(f.preset, '')" else "''"
                    val extExpr = if ("extension" in fileCols) "COALESCE(lf.extension, f.extension, '')" else "COALESCE(lf.extension, '')"

                    val nodeIds = leafNodes.map { it.first }
                    for (batch in nodeIds.chunked(350)) {
                        coroutineContext.ensureActive()
                        val placeholders = batch.joinToString(",") { "?" }
                        val sql = """
                            SELECT f.contentnode_id, lf.id, $extExpr, COALESCE(lf.file_size, 0), $presetExpr
                            FROM content_file f
                            JOIN content_localfile lf ON f.local_file_id = lf.id
                            WHERE f.contentnode_id IN ($placeholders) AND $thumbExpr = 0
                            ORDER BY $suppExpr ASC, COALESCE(lf.file_size, 0) DESC
                        """.trimIndent()
                        db.rawQuery(sql, batch.toTypedArray()).use { cur ->
                            while (cur.moveToNext()) {
                                val nid = cur.getString(0) ?: continue
                                val lfId = cur.getString(1)?.trim().orEmpty()
                                val ext = cur.getString(2)?.trim().orEmpty().lowercase()
                                val size = cur.getLong(3)
                                val preset = cur.getString(4)?.trim().orEmpty()
                                if (lfId.length >= 2 && ext.isNotBlank()) {
                                    val url = "$STUDIO_STORAGE_BASE/${lfId[0]}/${lfId[1]}/$lfId.$ext"
                                    assetsByNode.getOrPut(nid) { ArrayList(2) }
                                        .add(KolibriFileAsset(lfId, ext, size, preset, url))
                                }
                            }
                        }
                    }
                }

                val seenLocalIds = HashSet<String>()
                val items = ArrayList<KolibriFolderItem>()
                var cachedCount = 0
                var totalBytes = 0L
                var remainingBytes = 0L

                for ((nid, title) in leafNodes) {
                    val candidates = assetsByNode[nid] ?: continue
                    val primary = candidates.firstOrNull { it.extension in preferredExtensions }
                        ?: candidates.firstOrNull()
                        ?: continue
                    if (!seenLocalIds.add(primary.localFileId)) continue
                    items.add(KolibriFolderItem(nid, title, primary))
                    val size = primary.fileSize.coerceAtLeast(0L)
                    totalBytes += size
                    if (isAssetCached(context, primary)) {
                        cachedCount++
                    } else {
                        remainingBytes += size
                    }
                }

                KolibriFolderSummary(
                    topicId = topicId,
                    totalFiles = items.size,
                    cachedFiles = cachedCount,
                    totalBytes = totalBytes,
                    remainingBytes = remainingBytes,
                    truncated = truncated,
                    items = items
                )
            }
        }
    }

    /**
     * Downloads all uncached assets in a Kolibri folder sequentially, continuing past individual
     * file errors and reporting smooth combined file + byte progress.
     */
    suspend fun downloadFolderAssets(
        context: Context,
        items: List<KolibriFolderItem>,
        onProgress: (KolibriFolderProgress) -> Unit
    ): KolibriFolderDownloadResult = withContext(Dispatchers.IO) {
        val totalFiles = items.size
        val totalBytes = items.sumOf { it.asset.fileSize.coerceAtLeast(0L) }
        var doneFiles = 0
        var downloadedCount = 0
        var skippedCachedCount = 0
        var failedCount = 0
        var completedBytes = 0L

        for (item in items) {
            coroutineContext.ensureActive()
            val assetSize = item.asset.fileSize.coerceAtLeast(0L)
            if (isAssetCached(context, item.asset)) {
                doneFiles++
                skippedCachedCount++
                completedBytes += assetSize
                onProgress(
                    KolibriFolderProgress(
                        doneFiles = doneFiles,
                        totalFiles = totalFiles,
                        failedFiles = failedCount,
                        currentTitle = item.title,
                        downloadedBytes = completedBytes,
                        totalBytes = totalBytes
                    )
                )
                continue
            }

            onProgress(
                KolibriFolderProgress(
                    doneFiles = doneFiles,
                    totalFiles = totalFiles,
                    failedFiles = failedCount,
                    currentTitle = item.title,
                    downloadedBytes = completedBytes,
                    totalBytes = totalBytes
                )
            )

            var lastEmitMs = 0L
            val res = downloadNodeAsset(context, item.asset) { frac ->
                val now = System.currentTimeMillis()
                if (now - lastEmitMs >= 160L || frac >= 1f) {
                    lastEmitMs = now
                    val estCurrentBytes = if (assetSize > 0L) (assetSize * frac).toLong() else 0L
                    onProgress(
                        KolibriFolderProgress(
                            doneFiles = doneFiles,
                            totalFiles = totalFiles,
                            failedFiles = failedCount,
                            currentTitle = item.title,
                            downloadedBytes = completedBytes + estCurrentBytes,
                            totalBytes = totalBytes
                        )
                    )
                }
            }
            if (res.isSuccess) {
                downloadedCount++
            } else {
                val err = res.exceptionOrNull()
                if (err is CancellationException) throw err
                failedCount++
            }
            doneFiles++
            completedBytes += assetSize
            onProgress(
                KolibriFolderProgress(
                    doneFiles = doneFiles,
                    totalFiles = totalFiles,
                    failedFiles = failedCount,
                    currentTitle = item.title,
                    downloadedBytes = completedBytes,
                    totalBytes = totalBytes
                )
            )
        }

        KolibriFolderDownloadResult(
            downloadedCount = downloadedCount,
            skippedCachedCount = skippedCachedCount,
            failedCount = failedCount
        )
    }

    private fun findHtmlEntry(root: File): File? {
        val direct = File(root, "index.html")
        if (direct.exists() && direct.isFile) return direct
        return root.walkTopDown()
            .filter { it.isFile && (it.extension.equals("html", true) || it.extension.equals("htm", true)) }
            .minByOrNull { it.absolutePath.length }
    }

    private fun openReadOnly(dbPath: String): SQLiteDatabase =
        SQLiteDatabase.openDatabase(
            dbPath,
            null,
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        )

    private fun tableColumns(db: SQLiteDatabase, table: String): Set<String> {
        val cols = mutableSetOf<String>()
        runCatching {
            db.rawQuery("PRAGMA table_info($table)", null).use { cur ->
                while (cur.moveToNext()) {
                    cur.getString(1)?.let { cols.add(it.lowercase()) }
                }
            }
        }
        return cols
    }

    private fun queryNodesByParent(db: SQLiteDatabase, parentId: String?): List<KolibriContentNode> {
        val cols = tableColumns(db, "content_contentnode")
        val hasAvail = "available" in cols
        val availClause = if (hasAvail) "AND (available IS NULL OR available != 0)" else ""
        val descExpr = if ("description" in cols) "COALESCE(description, '')" else "''"
        val kindExpr = if ("kind" in cols) "COALESCE(kind, 'document')" else "'document'"
        val sortExpr = if ("sort_order" in cols) "COALESCE(sort_order, 0)" else "0"
        val whereParent = if (parentId == null) "parent_id IS NULL" else "parent_id = ?"
        val args = if (parentId == null) null else arrayOf(parentId)
        val sql = """
            SELECT id, COALESCE(title, ''), $descExpr, $kindExpr, parent_id
            FROM content_contentnode
            WHERE $whereParent $availClause
            ORDER BY CASE WHEN $kindExpr = 'topic' THEN 0 ELSE 1 END, $sortExpr, title COLLATE NOCASE
        """.trimIndent()
        val out = mutableListOf<KolibriContentNode>()
        db.rawQuery(sql, args).use { cur ->
            while (cur.moveToNext()) {
                val id = cur.getString(0) ?: continue
                val title = cur.getString(1).orEmpty().ifBlank { "Untitled" }
                val desc = cur.getString(2).orEmpty()
                val kind = cur.getString(3).orEmpty().ifBlank { "document" }
                val pid = if (cur.isNull(4)) null else cur.getString(4)
                out.add(enrichNode(db, id, title, desc, kind, pid, hasAvail))
            }
        }
        return out
    }

    private fun enrichNode(
        db: SQLiteDatabase,
        id: String,
        title: String,
        description: String,
        kind: String,
        parentId: String?,
        hasAvailableCol: Boolean
    ): KolibriContentNode {
        var childCount = 0
        var primaryExt: String? = null
        var primarySize = 0L
        var primaryLocalId: String? = null
        if (kind.equals("topic", ignoreCase = true)) {
            val avail = if (hasAvailableCol) "AND (available IS NULL OR available != 0)" else ""
            runCatching {
                db.rawQuery(
                    "SELECT COUNT(*) FROM content_contentnode WHERE parent_id = ? $avail",
                    arrayOf(id)
                ).use { c ->
                    if (c.moveToFirst()) childCount = c.getInt(0)
                }
            }
        } else {
            val first = queryFilesForNode(db, id).firstOrNull()
            if (first != null) {
                primaryExt = first.extension
                primarySize = first.fileSize
                primaryLocalId = first.localFileId
            }
        }
        return KolibriContentNode(
            id = id,
            title = title,
            description = description,
            kind = kind,
            parentId = parentId,
            childCount = childCount,
            primaryExt = primaryExt,
            primarySizeBytes = primarySize,
            primaryLocalFileId = primaryLocalId
        )
    }

    private fun queryFilesForNode(db: SQLiteDatabase, nodeId: String): List<KolibriFileAsset> {
        val fileCols = tableColumns(db, "content_file")
        val thumbExpr = if ("thumbnail" in fileCols) "COALESCE(f.thumbnail, 0)" else "0"
        val suppExpr = if ("supplementary" in fileCols) "COALESCE(f.supplementary, 0)" else "0"
        val presetExpr = if ("preset" in fileCols) "COALESCE(f.preset, '')" else "''"
        val extExpr = if ("extension" in fileCols) "COALESCE(lf.extension, f.extension, '')" else "COALESCE(lf.extension, '')"

        val sql = """
            SELECT lf.id, $extExpr, COALESCE(lf.file_size, 0), $presetExpr
            FROM content_file f
            JOIN content_localfile lf ON f.local_file_id = lf.id
            WHERE f.contentnode_id = ? AND $thumbExpr = 0
            ORDER BY $suppExpr ASC, COALESCE(lf.file_size, 0) DESC
        """.trimIndent()
        val assets = mutableListOf<KolibriFileAsset>()
        runCatching {
            db.rawQuery(sql, arrayOf(nodeId)).use { cur ->
                while (cur.moveToNext()) {
                    val lfId = cur.getString(0)?.trim().orEmpty()
                    val ext = cur.getString(1)?.trim().orEmpty().lowercase()
                    val size = cur.getLong(2)
                    val preset = cur.getString(3)?.trim().orEmpty()
                    if (lfId.length >= 2 && ext.isNotBlank()) {
                        val url = "$STUDIO_STORAGE_BASE/${lfId[0]}/${lfId[1]}/$lfId.$ext"
                        assets.add(KolibriFileAsset(lfId, ext, size, preset, url))
                    }
                }
            }
        }
        return assets
    }
}
