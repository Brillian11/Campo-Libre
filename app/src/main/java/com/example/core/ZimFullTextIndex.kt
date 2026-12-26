package com.example.core

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class ZimFtsProgress(
    val indexedClusters: Int = 0,
    val totalClusters: Int = 0,
    val indexedArticles: Int = 0,
    val isComplete: Boolean = false
) {
    val fraction: Float
        get() = if (totalClusters > 0) (indexedClusters.toFloat() / totalClusters.toFloat()).coerceIn(0f, 1f) else 0f
}

data class ZimFtsHit(
    val entryIndex: Int,
    val namespace: Char,
    val url: String,
    val title: String,
    val snippet: String,
    val matchKind: String // "BODY", "TITLE", "FUZZY"
)

/**
 * Pure-Kotlin / Android-SQLite-FTS4 full-text indexer for downloaded OpenZIM (.zim) files.
 * Indexes text mentioned INSIDE HTML article bodies sequentially cluster-by-cluster into
 * a resumable on-device cache database, supporting instant prefix search, contextual snippets,
 * and typo-tolerant fuzzy fallback (e.g. "sadam" -> "Saddam").
 */
object ZimFullTextIndex {

    private const val INDEX_VERSION = 1
    private const val MAX_BODY_CHARS = 8_000
    private val dbLocks = ConcurrentHashMap<String, Mutex>()

    private fun lockFor(dbFile: File): Mutex = dbLocks.getOrPut(dbFile.absolutePath) { Mutex() }

    private fun indexFileFor(context: Context, zimFile: File): File {
        val safeName = zimFile.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val key = "${safeName}_${zimFile.length()}_v$INDEX_VERSION.db"
        val dir = File(context.applicationContext.cacheDir, "zim_fts")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, key)
    }

    private fun openOrCreateDb(dbFile: File): SQLiteDatabase {
        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS index_meta (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS indexed_clusters (
                cluster_num INTEGER PRIMARY KEY
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS articles_fts USING fts4(
                entry_index,
                namespace,
                url,
                title,
                body,
                tokenize=unicode61
            )
            """.trimIndent()
        )
        return db
    }

    suspend fun getProgress(context: Context, zimFile: File): ZimFtsProgress =
        withContext(Dispatchers.IO) {
            val dbFile = indexFileFor(context, zimFile)
            if (!dbFile.exists()) return@withContext ZimFtsProgress()
            lockFor(dbFile).withLock {
                runCatching {
                    openOrCreateDb(dbFile).use { db ->
                        readProgressLocked(db)
                    }
                }.getOrDefault(ZimFtsProgress())
            }
        }

    suspend fun buildIndex(
        context: Context,
        reader: ZimArchiveReader,
        onProgress: (ZimFtsProgress) -> Unit = {}
    ): ZimFtsProgress = withContext(Dispatchers.IO) {
        val dbFile = indexFileFor(context, reader.file)
        val mutex = lockFor(dbFile)

        val existing = mutex.withLock {
            openOrCreateDb(dbFile).use { readProgressLocked(it) }
        }
        if (existing.isComplete) {
            onProgress(existing)
            return@withContext existing
        }

        val grouped = reader.collectHtmlArticlesByCluster()
        val clusterNumbers = grouped.keys.sorted()
        val totalClusters = clusterNumbers.size

        if (totalClusters == 0) {
            val done = ZimFtsProgress(0, 0, 0, isComplete = true)
            mutex.withLock {
                openOrCreateDb(dbFile).use { db ->
                    putMeta(db, "total_clusters", "0")
                    putMeta(db, "is_complete", "1")
                }
            }
            onProgress(done)
            return@withContext done
        }

        val alreadyDoneClusters = mutex.withLock {
            openOrCreateDb(dbFile).use { db ->
                putMeta(db, "total_clusters", totalClusters.toString())
                buildSet {
                    db.rawQuery("SELECT cluster_num FROM indexed_clusters", null).use { c ->
                        while (c.moveToNext()) add(c.getInt(0))
                    }
                }
            }
        }

        var indexedClusters = alreadyDoneClusters.size
        var indexedArticles = existing.indexedArticles
        onProgress(ZimFtsProgress(indexedClusters, totalClusters, indexedArticles, isComplete = false))

        for (clusterNum in clusterNumbers) {
            currentCoroutineContext().ensureActive()
            if (clusterNum in alreadyDoneClusters) continue
            val targets = grouped[clusterNum].orEmpty()
            val extracted = try {
                reader.readClusterHtmlTexts(clusterNum, targets)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }

            mutex.withLock {
                openOrCreateDb(dbFile).use { db ->
                    db.beginTransaction()
                    try {
                        val insertStmt = db.compileStatement(
                            "INSERT INTO articles_fts (entry_index, namespace, url, title, body) VALUES (?, ?, ?, ?, ?)"
                        )
                        for ((target, rawHtml) in extracted) {
                            val plain = stripHtmlForIndex(rawHtml)
                            if (plain.isNotEmpty() || target.title.isNotBlank()) {
                                insertStmt.clearBindings()
                                insertStmt.bindLong(1, target.entryIndex.toLong())
                                insertStmt.bindString(2, target.namespace.toString())
                                insertStmt.bindString(3, target.url)
                                insertStmt.bindString(4, target.title)
                                insertStmt.bindString(5, plain)
                                insertStmt.executeInsert()
                                indexedArticles++
                            }
                        }
                        db.execSQL("INSERT OR REPLACE INTO indexed_clusters (cluster_num) VALUES (?)", arrayOf(clusterNum))
                        indexedClusters++
                        putMeta(db, "indexed_articles", indexedArticles.toString())
                        if (indexedClusters >= totalClusters) {
                            putMeta(db, "is_complete", "1")
                        }
                        db.setTransactionSuccessful()
                    } finally {
                        db.endTransaction()
                    }
                }
            }

            if (indexedClusters == totalClusters || indexedClusters % 2 == 0 || indexedClusters == 1) {
                onProgress(
                    ZimFtsProgress(
                        indexedClusters = indexedClusters,
                        totalClusters = totalClusters,
                        indexedArticles = indexedArticles,
                        isComplete = indexedClusters >= totalClusters
                    )
                )
            }
        }

        val finalState = ZimFtsProgress(
            indexedClusters = totalClusters,
            totalClusters = totalClusters,
            indexedArticles = indexedArticles,
            isComplete = true
        )
        onProgress(finalState)
        finalState
    }

    /**
     * Queries the on-device FTS4 index for matches in article title OR body text.
     * Falls back to substring and 1-edit typo tolerance (e.g. "sadam" -> "Saddam") when needed.
     */
    suspend fun search(
        context: Context,
        zimFile: File,
        rawQuery: String,
        limit: Int = 40
    ): List<ZimFtsHit> = withContext(Dispatchers.IO) {
        val clean = rawQuery.trim()
        if (clean.length < 2) return@withContext emptyList()
        val dbFile = indexFileFor(context, zimFile)
        if (!dbFile.exists()) return@withContext emptyList()

        val terms = clean.lowercase()
            .split(Regex("[^a-z0-9\\u00C0-\\u024F]+"))
            .filter { it.length >= 2 }
            .distinct()
            .take(5)
        if (terms.isEmpty()) return@withContext emptyList()

        lockFor(dbFile).withLock {
            runCatching {
                openOrCreateDb(dbFile).use { db ->
                    val results = mutableListOf<ZimFtsHit>()
                    val seen = hashSetOf<Int>()

                    // 1) Fast FTS4 MATCH query (supports exact words & prefixes across title + body)
                    val ftsExpr = terms.joinToString(" AND ") { "${escapeFtsTerm(it)}*" }
                    runCatching {
                        db.rawQuery(
                            """
                            SELECT entry_index, namespace, url, title, body
                            FROM articles_fts
                            WHERE articles_fts MATCH ?
                            LIMIT ?
                            """.trimIndent(),
                            arrayOf(ftsExpr, (limit * 2).toString())
                        ).use { c ->
                            while (c.moveToNext() && results.size < limit) {
                                val idx = c.getInt(0)
                                if (!seen.add(idx)) continue
                                val ns = c.getString(1)?.firstOrNull() ?: 'C'
                                val url = c.getString(2).orEmpty()
                                val title = c.getString(3).orEmpty()
                                val body = c.getString(4).orEmpty()
                                val titleMatched = terms.any { title.lowercase().contains(it) }
                                results.add(
                                    ZimFtsHit(
                                        entryIndex = idx,
                                        namespace = ns,
                                        url = url,
                                        title = title.ifBlank { url.replace('_', ' ') },
                                        snippet = buildSnippet(body, terms.first(), clean),
                                        matchKind = if (titleMatched) "TITLE" else "BODY"
                                    )
                                )
                            }
                        }
                    }

                    // 2) If FTS returned few matches and query is a multi-word phrase, try OR-match
                    if (results.size < limit / 2 && terms.size > 1) {
                        val orExpr = terms.joinToString(" OR ") { "${escapeFtsTerm(it)}*" }
                        runCatching {
                            db.rawQuery(
                                """
                                SELECT entry_index, namespace, url, title, body
                                FROM articles_fts
                                WHERE articles_fts MATCH ?
                                LIMIT ?
                                """.trimIndent(),
                                arrayOf(orExpr, (limit * 2).toString())
                            ).use { c ->
                                while (c.moveToNext() && results.size < limit) {
                                    val idx = c.getInt(0)
                                    if (!seen.add(idx)) continue
                                    val ns = c.getString(1)?.firstOrNull() ?: 'C'
                                    val url = c.getString(2).orEmpty()
                                    val title = c.getString(3).orEmpty()
                                    val body = c.getString(4).orEmpty()
                                    val matchedTerm = terms.firstOrNull { body.lowercase().contains(it) } ?: terms.first()
                                    results.add(
                                        ZimFtsHit(
                                            entryIndex = idx,
                                            namespace = ns,
                                            url = url,
                                            title = title.ifBlank { url.replace('_', ' ') },
                                            snippet = buildSnippet(body, matchedTerm, clean),
                                            matchKind = if (terms.any { title.lowercase().contains(it) }) "TITLE" else "BODY"
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // 3) Typo-tolerant fallback (e.g. "sadam" -> "saddam", "wikipdia" -> "wikipedia")
                    if (results.size < 8 && clean.length >= 4 && !clean.contains(' ')) {
                        val q = terms.first()
                        val fuzzyVariants = buildFuzzyPrefixPatterns(q)
                        for (pattern in fuzzyVariants) {
                            if (results.size >= limit) break
                            runCatching {
                                db.rawQuery(
                                    """
                                    SELECT entry_index, namespace, url, title, body
                                    FROM articles_fts
                                    WHERE lower(title) LIKE ? OR lower(body) LIKE ?
                                    LIMIT ?
                                    """.trimIndent(),
                                    arrayOf(pattern, pattern, "25")
                                ).use { c ->
                                    while (c.moveToNext() && results.size < limit) {
                                        val idx = c.getInt(0)
                                        if (!seen.add(idx)) continue
                                        val ns = c.getString(1)?.firstOrNull() ?: 'C'
                                        val url = c.getString(2).orEmpty()
                                        val title = c.getString(3).orEmpty()
                                        val body = c.getString(4).orEmpty()
                                        val fuzzyWord = findFuzzyTokenMatch(title + " " + body, q) ?: continue
                                        results.add(
                                            ZimFtsHit(
                                                entryIndex = idx,
                                                namespace = ns,
                                                url = url,
                                                title = title.ifBlank { url.replace('_', ' ') },
                                                snippet = buildSnippet(body, fuzzyWord, fuzzyWord),
                                                matchKind = "FUZZY"
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    results
                }
            }.getOrDefault(emptyList())
        }
    }

    private fun readProgressLocked(db: SQLiteDatabase): ZimFtsProgress {
        var totalClusters = 0
        var indexedArticles = 0
        var isComplete = false
        db.rawQuery("SELECT key, value FROM index_meta", null).use { c ->
            while (c.moveToNext()) {
                when (c.getString(0)) {
                    "total_clusters" -> totalClusters = c.getString(1)?.toIntOrNull() ?: 0
                    "indexed_articles" -> indexedArticles = c.getString(1)?.toIntOrNull() ?: 0
                    "is_complete" -> isComplete = c.getString(1) == "1"
                }
            }
        }
        val indexedClusters = db.rawQuery("SELECT COUNT(*) FROM indexed_clusters", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
        return ZimFtsProgress(indexedClusters, totalClusters, indexedArticles, isComplete)
    }

    private fun putMeta(db: SQLiteDatabase, key: String, value: String) {
        db.execSQL("INSERT OR REPLACE INTO index_meta (key, value) VALUES (?, ?)", arrayOf(key, value))
    }

    private fun escapeFtsTerm(term: String): String = term.replace("\"", "")

    private fun buildFuzzyPrefixPatterns(query: String): List<String> {
        val out = linkedSetOf<String>()
        // Common single-letter omission/double-letter check (e.g. "sadam" -> "%sad%am%", "%sadd%")
        if (query.length >= 4) {
            out.add("%${query.take(3)}%${query.takeLast(2)}%")
            val mid = query.length / 2
            val doubled = query.substring(0, mid) + query[mid] + query.substring(mid)
            out.add("%$doubled%")
            if (mid > 0) {
                val doubledPrev = query.substring(0, mid) + query[mid - 1] + query.substring(mid)
                out.add("%$doubledPrev%")
            }
        }
        return out.toList()
    }

    private fun findFuzzyTokenMatch(text: String, query: String): String? {
        val maxDist = if (query.length >= 7) 2 else 1
        val tokens = text.split(Regex("[^a-zA-Z0-9]+"))
        for (tok in tokens) {
            if (tok.length < query.length - maxDist || tok.length > query.length + maxDist) continue
            val low = tok.lowercase()
            if (low == query) return tok
            if (low.firstOrNull() != query.firstOrNull()) continue
            if (editDistanceBounded(low, query, maxDist) <= maxDist) return tok
        }
        return null
    }

    private fun editDistanceBounded(a: String, b: String, maxDist: Int): Int {
        if (kotlin.math.abs(a.length - b.length) > maxDist) return maxDist + 1
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            var rowMin = curr[0]
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                val ins = curr[j - 1] + 1
                val del = prev[j] + 1
                val sub = prev[j - 1] + cost
                curr[j] = minOf(ins, del, sub)
                if (curr[j] < rowMin) rowMin = curr[j]
            }
            if (rowMin > maxDist) return maxDist + 1
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[b.length]
    }

    internal fun buildSnippet(body: String, needle: String, fullQuery: String): String {
        if (body.isBlank()) return ""
        val lowerBody = body.lowercase()
        val idx = lowerBody.indexOf(fullQuery.lowercase()).takeIf { it >= 0 }
            ?: lowerBody.indexOf(needle.lowercase()).takeIf { it >= 0 }
            ?: 0
        val start = (idx - 55).coerceAtLeast(0)
        val end = (idx + needle.length + 95).coerceAtMost(body.length)
        val raw = body.substring(start, end).replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < body.length) "…" else ""
        return "$prefix$raw$suffix"
    }

    internal fun stripHtmlForIndex(rawHtml: String): String {
        val cleaned = rawHtml
            .replace(Regex("<!--.*?-->", setOf(RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<(script|style|head|nav|footer|noscript)[^>]*>.*?</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
            .replace(Regex("</(p|div|li|h[1-6]|tr|br)>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleaned.length > MAX_BODY_CHARS) cleaned.take(MAX_BODY_CHARS) else cleaned
    }

    fun deleteIndexForFile(context: Context, zimFile: File) {
        runCatching {
            val dbFile = indexFileFor(context, zimFile)
            if (dbFile.exists()) dbFile.delete()
        }
    }
}
