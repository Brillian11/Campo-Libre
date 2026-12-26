package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.BookDocumentProcessor
import com.example.core.BookFormat
import com.example.core.GgufHeaderInfo
import com.example.core.GgufInspector
import com.example.core.HfGgufFile
import com.example.core.LocalEmbeddingEngine
import com.example.core.LocalRetriever
import com.example.core.ModelRoleClassifier
import com.example.core.PackDownloader
import com.example.core.ScannedBookCandidate
import com.example.core.ScoredChunk
import com.example.core.ZimHeaderInfo
import com.example.core.ZimInspector
import com.example.data.db.ArticleHighlightEntity
import com.example.data.db.AskRecordEntity
import com.example.data.db.BenchmarkResultEntity
import com.example.data.db.ChatSessionEntity
import com.example.data.db.ChecklistGroupEntity
import com.example.data.db.ChecklistItemEntity
import com.example.data.db.ChunkVectorEntity
import com.example.data.db.DocumentChunkEntity
import com.example.data.db.FieldPinEntity
import com.example.data.db.FieldSitrepEntity
import com.example.data.db.FieldTrackEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.NomadDatabase
import com.example.data.db.PackEntryEntity
import com.example.data.db.RoadmapTaskEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class CitationRef(
    val index: Int,
    val docId: Long,
    val docTitle: String,
    val heading: String,
    val excerpt: String,
    val score: Double
) {
    fun serialize(): String {
        val cleanTitle = docTitle.replace("|", " ").replace(";", " ")
        val cleanHeading = heading.replace("|", " ").replace(";", " ")
        val cleanExcerpt = excerpt.replace("|", " ").replace(";", " ").replace("\n", " ").take(520)
        return "$index|$docId|$cleanTitle|$cleanHeading|$cleanExcerpt|${"%.2f".format(score)}"
    }

    companion object {
        fun deserializeList(raw: String): List<CitationRef> {
            if (raw.isBlank()) return emptyList()
            return raw.split(";").mapNotNull { entry ->
                val p = entry.split("|")
                if (p.size < 6) return@mapNotNull null
                CitationRef(
                    index = p[0].toIntOrNull() ?: return@mapNotNull null,
                    docId = p[1].toLongOrNull() ?: return@mapNotNull null,
                    docTitle = p[2],
                    heading = p[3],
                    excerpt = p[4],
                    score = p[5].toDoubleOrNull() ?: 0.0
                )
            }
        }
    }
}

data class LocalImageRef(
    val zimFilePath: String,
    val packName: String,
    val entryIndex: Int,
    val namespace: Char,
    val url: String,
    val articleTitle: String,
    val hasThumbnail: Boolean = true,
    val snippet: String = ""
) {
    companion object {
        fun serializeList(list: List<LocalImageRef>): String {
            if (list.isEmpty()) return ""
            val arr = JSONArray()
            for (item in list) {
                arr.put(
                    JSONObject()
                        .put("path", item.zimFilePath)
                        .put("pack", item.packName)
                        .put("idx", item.entryIndex)
                        .put("ns", item.namespace.toString())
                        .put("url", item.url)
                        .put("title", item.articleTitle)
                        .put("hasThumb", item.hasThumbnail)
                        .put("snippet", item.snippet)
                )
            }
            return arr.toString()
        }

        fun deserializeList(raw: String): List<LocalImageRef> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                val out = ArrayList<LocalImageRef>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("path")
                    val url = obj.optString("url")
                    if (path.isBlank() || url.isBlank()) continue
                    val nsStr = obj.optString("ns", "C")
                    out.add(
                        LocalImageRef(
                            zimFilePath = path,
                            packName = obj.optString("pack", "Offline Archive"),
                            entryIndex = obj.optInt("idx", -1),
                            namespace = nsStr.firstOrNull() ?: 'C',
                            url = url,
                            articleTitle = obj.optString("title", url.replace('_', ' ')),
                            hasThumbnail = obj.optBoolean("hasThumb", true),
                            snippet = obj.optString("snippet", "")
                        )
                    )
                }
                out
            }.getOrDefault(emptyList())
        }
    }
}

data class SemanticSearchOutcome(
    val hits: List<ScoredChunk>,
    val elapsedMs: Long,
    val chunksScanned: Int,
    val usedDenseVectors: Boolean,
    val fallbackReason: String? = null
)

data class PackImportOutcome(
    val packName: String,
    val bytesCopied: Long,
    val sha256: String,
    val headerValid: Boolean,
    val headerNote: String
)

class NomadRepository(
    private val context: Context,
    private val db: NomadDatabase
) {
    val docs: Flow<List<KnowledgeDocEntity>> = db.knowledgeDao().observeDocs()
    val chunkCount: Flow<Int> = db.knowledgeDao().observeChunkCount()
    val pins: Flow<List<FieldPinEntity>> = db.pinDao().observePins()
    val tracks: Flow<List<FieldTrackEntity>> = db.trackDao().observeTracks()
    val packs: Flow<List<PackEntryEntity>> = db.packDao().observePacks()
    val chatSessions: Flow<List<ChatSessionEntity>> = db.chatSessionDao().observeSessions()
    val askHistory: Flow<List<AskRecordEntity>> = db.askDao().observeHistory()
    val roadmapTasks: Flow<List<RoadmapTaskEntity>> = db.roadmapDao().observeTasks()
    val benchmarks: Flow<List<BenchmarkResultEntity>> = db.benchmarkDao().observeResults()
    val highlights: Flow<List<ArticleHighlightEntity>> = db.highlightDao().observeAll()
    val sitreps: Flow<List<FieldSitrepEntity>> = db.sitrepDao().observeAll()
    val checklistGroups: Flow<List<ChecklistGroupEntity>> = db.checklistDao().observeGroups()
    val checklistItems: Flow<List<ChecklistItemEntity>> = db.checklistDao().observeAllItems()

    fun observeMessagesForSession(sessionId: Long): Flow<List<AskRecordEntity>> =
        db.askDao().observeMessagesForSession(sessionId)

    fun observeChunksForDoc(docId: Long): Flow<List<DocumentChunkEntity>> =
        db.knowledgeDao().observeChunksForDoc(docId)

    suspend fun ensureSeeded(languageCode: String = "en") = withContext(Dispatchers.IO) {
        // Purge removed developer/architecture docs on existing installations.
        db.knowledgeDao().deleteArchitectureDocs()
        upsertFieldGuides(languageCode)

        val existingPackIds = db.packDao().getAllPacks().map { it.id }.toSet()
        val missingStarterPacks = SeedContent.starterPacks.filter { it.id !in existingPackIds }
        if (missingStarterPacks.isNotEmpty()) {
            db.packDao().insertPacks(missingStarterPacks)
        }
        db.pinDao().deleteStarterPlaceholderPins()
        if (db.roadmapDao().countTasks() == 0) {
            db.roadmapDao().insertTasks(SeedContent.roadmapTasks)
        }
        ensureChecklistsSeeded()
    }

    private suspend fun ensureChecklistsSeeded() {
        val existingKeys = db.checklistDao().getAllGroups().map { it.key }.toSet()
        val templates = listOf(
            Triple("gobag_72h", "72h Disaster Go-Bag", "EMERGENCY") to listOf(
                "Water (3L/person) + purification tablets or filter" to true,
                "Non-perishable rations (3 days)" to true,
                "Trauma first-aid kit, tourniquet & daily meds" to true,
                "Power bank (20,000 mAh) + rugged cables" to true,
                "Headlamp / flashlight + spare batteries" to true,
                "Whistle, dust/N95 masks & emergency blanket" to false,
                "Cash (small bills), waterproof ID & ICE copy" to true,
                "Rain poncho, spare socks & work gloves" to false
            ),
            Triple("sar_shift", "Search & Rescue Field Shift", "SAR") to listOf(
                "Download offline regional map + weather bundle" to true,
                "Verify ICE Medical Card & check-in safety timer" to true,
                "VHF/UHF radio charged + spare antenna/battery" to true,
                "PPE: helmet, eye protection, hi-vis vest, boots" to true,
                "Paracord, flagging tape & triage tags" to false,
                "Hydration pack + electrolyte sachets" to false,
                "Log basecamp pin & verify GNSS 3D lock" to true
            ),
            Triple("travel_transit", "International & Dead-Zone Travel", "TRAVEL") to listOf(
                "Passport, visas & offline encrypted photo scans" to true,
                "Universal travel plug adapter & voltage check" to true,
                "Local currency cash + backup bank card" to true,
                "Download destination ZIM pack & translator lexicon" to false,
                "Save country emergency numbers & embassy details" to true,
                "Update offline currency FX rates while on Wi-Fi" to false
            ),
            Triple("camp_monsoon", "Remote Field & Monsoon Camp", "CAMP") to listOf(
                "Tarp/shelter, stakes & dry-bag electronics pouch" to true,
                "Fire starter, waterproof matches & stove fuel" to true,
                "Insect repellent, blister care & rehydration salts" to false,
                "Solar panel / charge controller check" to false,
                "Switch Night-Vision Filter ready for low-light ops" to false
            )
        )
        for ((meta, items) in templates) {
            val (key, title, cat) = meta
            if (key in existingKeys) continue
            val groupId = db.checklistDao().insertGroup(
                ChecklistGroupEntity(
                    key = key,
                    title = title,
                    category = cat,
                    isBuiltIn = true
                )
            )
            db.checklistDao().insertItems(
                items.mapIndexed { idx, (label, critical) ->
                    ChecklistItemEntity(
                        groupId = groupId,
                        label = label,
                        isChecked = false,
                        isCritical = critical,
                        sortOrder = idx
                    )
                }
            )
        }
    }

    suspend fun syncFieldGuideLanguage(languageCode: String) = withContext(Dispatchers.IO) {
        upsertFieldGuides(languageCode)
    }

    private suspend fun upsertFieldGuides(languageCode: String) {
        val articles = FieldGuideLanguages.resolveArticles(languageCode)
        val existingFieldGuides = db.knowledgeDao().getAllDocs()
            .filter { it.sourceKind == "FIELD_GUIDE" }
            .toMutableList()

        for (article in articles) {
            val targetByteSize = article.body.toByteArray().size.toLong()
            val matchedIndex = existingFieldGuides.indexOfFirst { existing ->
                existing.title == article.title || existing.title in article.legacyTitles
            }
            val matched = if (matchedIndex >= 0) existingFieldGuides.removeAt(matchedIndex) else null
            if (matched == null) {
                val docId = db.knowledgeDao().insertDoc(
                    KnowledgeDocEntity(
                        title = article.title,
                        category = article.category,
                        sourceKind = article.sourceKind,
                        license = article.license,
                        byteSize = targetByteSize
                    )
                )
                db.knowledgeDao().insertChunks(buildFieldGuideChunks(docId, article.body))
            } else if (
                matched.title != article.title ||
                matched.category != article.category ||
                matched.byteSize != targetByteSize
            ) {
                db.knowledgeDao().updateDoc(
                    matched.copy(
                        title = article.title,
                        category = article.category,
                        license = article.license,
                        byteSize = targetByteSize
                    )
                )
                db.knowledgeDao().deleteChunksForDoc(matched.id)
                db.knowledgeDao().insertChunks(buildFieldGuideChunks(matched.id, article.body))
            }
        }
    }

    private fun buildFieldGuideChunks(docId: Long, rawBody: String): List<DocumentChunkEntity> {
        val sections = rawBody.replace("\r\n", "\n")
            .split(Regex("(?m)^(?=#\\s+)"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (sections.size <= 1) {
            return LocalRetriever.chunkText(docId, rawBody)
        }
        return sections.mapIndexed { idx, section ->
            val heading = section.lineSequence().firstOrNull()?.trim()
                ?.trimStart('#', ' ')
                ?.take(64)
                .orEmpty()
                .ifBlank { "Section ${idx + 1}" }
            DocumentChunkEntity(
                documentId = docId,
                chunkIndex = idx,
                heading = heading,
                content = section,
                tokenCount = LocalRetriever.tokenize(section, dropStopWords = false).size
            )
        }
    }

    suspend fun searchLocalCorpus(query: String, topK: Int = 4): Triple<List<ScoredChunk>, Long, Int> =
        withContext(Dispatchers.IO) {
            val startNs = System.nanoTime()
            val allDocs = db.knowledgeDao().getAllDocs()
            val allChunks = db.knowledgeDao().getAllChunks()
            val metaMap = allDocs.associate { it.id to (it.title to it.category) }
            val hits = LocalRetriever.searchHybrid(query, allChunks, metaMap, topK = topK)
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            Triple(hits, elapsedMs, allChunks.size)
        }

    fun observeVectorCountForModel(modelPackId: String): Flow<Int> =
        db.chunkVectorDao().observeVectorCountForModel(modelPackId)

    suspend fun getVectorCountForModel(modelPackId: String): Int = withContext(Dispatchers.IO) {
        db.chunkVectorDao().getEmbeddedChunkIdsForModel(modelPackId).size
    }

    suspend fun indexMissingChunksForModel(
        pack: PackEntryEntity,
        threads: Int = 2,
        forceRebuild: Boolean = false,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val path = pack.localFilePath?.takeIf { it.isNotBlank() && File(it).exists() }
                ?: error("Embedding model file is missing from storage.")
            LocalEmbeddingEngine.loadModel(modelPath = path, threads = threads).getOrThrow()
            if (forceRebuild) {
                db.chunkVectorDao().deleteVectorsForModel(pack.id)
            }
            val allChunks = db.knowledgeDao().getAllChunks()
            if (allChunks.isEmpty()) {
                onProgress(0, 0)
                return@runCatching 0
            }
            val existingIds = if (forceRebuild) emptySet() else {
                db.chunkVectorDao().getEmbeddedChunkIdsForModel(pack.id).toHashSet()
            }
            val missing = allChunks.filter { it.id !in existingIds }
            var completed = allChunks.size - missing.size
            onProgress(completed, allChunks.size)
            if (missing.isEmpty()) return@runCatching 0

            var newlyEmbedded = 0
            for (batch in missing.chunked(10)) {
                val entities = ArrayList<ChunkVectorEntity>(batch.size)
                val now = System.currentTimeMillis()
                for (chunk in batch) {
                    val snippet = "${chunk.heading}\n${chunk.content}"
                        .replace(Regex("""\[figure:[^\]]*]"""), " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                        .take(1200)
                    if (snippet.isNotBlank()) {
                        val vec = LocalEmbeddingEngine.embed(snippet).getOrNull()
                        if (vec != null && vec.isNotEmpty()) {
                            entities.add(
                                ChunkVectorEntity(
                                    chunkId = chunk.id,
                                    documentId = chunk.documentId,
                                    modelPackId = pack.id,
                                    dimensions = vec.size,
                                    vectorBlob = LocalEmbeddingEngine.floatArrayToBlob(vec),
                                    updatedAtMs = now
                                )
                            )
                            newlyEmbedded++
                        }
                    }
                    completed++
                }
                if (entities.isNotEmpty()) {
                    db.chunkVectorDao().upsertVectors(entities)
                }
                onProgress(completed, allChunks.size)
            }
            newlyEmbedded
        }
    }

    suspend fun searchSemanticLibrary(
        query: String,
        embeddingPack: PackEntryEntity,
        threads: Int = 2,
        topK: Int = 4,
        onIndexProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): SemanticSearchOutcome = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        val allDocs = db.knowledgeDao().getAllDocs()
        val allChunks = db.knowledgeDao().getAllChunks()
        val metaMap = allDocs.associate { it.id to (it.title to it.category) }

        val indexedRes = indexMissingChunksForModel(
            pack = embeddingPack,
            threads = threads,
            forceRebuild = false,
            onProgress = onIndexProgress
        )
        var fallbackReason: String? = indexedRes.exceptionOrNull()?.message

        val queryEmbedRes = if (indexedRes.isSuccess) {
            LocalEmbeddingEngine.embed(query)
        } else {
            null
        }
        if (queryEmbedRes != null && queryEmbedRes.isFailure) {
            fallbackReason = queryEmbedRes.exceptionOrNull()?.message ?: "Query embedding failed"
        }
        val queryVec = queryEmbedRes?.getOrNull()

        val chunkVectors = if (queryVec != null && queryVec.isNotEmpty()) {
            val vectorRows = db.chunkVectorDao().getVectorsForModel(embeddingPack.id)
            val map = HashMap<Long, FloatArray>(vectorRows.size)
            for (row in vectorRows) {
                if (row.dimensions == queryVec.size) {
                    val vec = LocalEmbeddingEngine.blobToFloatArray(row.vectorBlob)
                    if (vec.size == queryVec.size) {
                        map[row.chunkId] = vec
                    }
                }
            }
            if (map.isEmpty()) {
                fallbackReason = "No dense passage vectors available for this model"
            }
            map
        } else {
            emptyMap()
        }

        val usedDense = queryVec != null && queryVec.isNotEmpty() && chunkVectors.isNotEmpty()
        val hits = if (usedDense) {
            LocalRetriever.searchHybridWithDenseVectors(
                query = query,
                queryVector = queryVec!!,
                chunks = allChunks,
                denseVectorsByChunkId = chunkVectors,
                docMetaById = metaMap,
                topK = topK
            )
        } else {
            if (fallbackReason.isNullOrBlank()) {
                fallbackReason = "Dense embeddings unavailable"
            }
            LocalRetriever.searchHybrid(query, allChunks, metaMap, topK = topK)
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        SemanticSearchOutcome(
            hits = hits,
            elapsedMs = elapsedMs,
            chunksScanned = allChunks.size,
            usedDenseVectors = usedDense,
            fallbackReason = fallbackReason
        )
    }

    suspend fun migrateLegacyHistoryIfNeeded() = withContext(Dispatchers.IO) {
        val legacyCount = db.askDao().countLegacyMessages()
        if (legacyCount > 0) {
            val now = System.currentTimeMillis()
            val sessionId = db.chatSessionDao().insertSession(
                ChatSessionEntity(
                    title = "Previous Conversation",
                    preview = "$legacyCount saved message${if (legacyCount == 1) "" else "s"}",
                    modelLabel = "Saved",
                    messageCount = legacyCount,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
            db.askDao().assignLegacyMessagesToSession(sessionId)
            val first = db.askDao().getFirstMessageForSession(sessionId)
            val latest = db.askDao().getLatestMessageForSession(sessionId)
            if (first != null && latest != null) {
                db.chatSessionDao().updateSession(
                    ChatSessionEntity(
                        id = sessionId,
                        title = first.query.trim().replace("\n", " ").take(48).ifBlank { "Previous Conversation" },
                        preview = latest.responseSummary.replace(Regex("[#*>`]+"), "").trim().take(90),
                        modelLabel = latest.engineUsed.substringBefore(" · "),
                        messageCount = legacyCount,
                        createdAtMs = first.createdAtMs,
                        updatedAtMs = latest.createdAtMs
                    )
                )
            }
        }
    }

    suspend fun createChatSession(title: String, modelLabel: String): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.chatSessionDao().insertSession(
            ChatSessionEntity(
                title = title.trim().replace("\n", " ").take(54).ifBlank { "New Chat" },
                preview = "",
                modelLabel = modelLabel,
                messageCount = 0,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
    }

    suspend fun recordAsk(
        query: String,
        summary: String,
        citations: List<CitationRef>,
        retrievalMs: Long,
        chunksScanned: Int,
        engineUsed: String = "Local BM25",
        sessionId: Long = 0L,
        userImagePath: String? = null,
        localImages: List<LocalImageRef> = emptyList()
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val effectiveSessionId = if (sessionId > 0L && db.chatSessionDao().getSessionById(sessionId) != null) {
            sessionId
        } else {
            db.chatSessionDao().insertSession(
                ChatSessionEntity(
                    title = query.trim().replace("\n", " ").take(54).ifBlank { "Image question" },
                    preview = summary.replace(Regex("[#*>`]+"), "").trim().take(90),
                    modelLabel = engineUsed.substringBefore(" · "),
                    messageCount = 0,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
        }
        db.askDao().insertRecord(
            AskRecordEntity(
                query = query,
                responseSummary = summary,
                citationsJson = citations.joinToString(";") { it.serialize() },
                retrievalMs = retrievalMs,
                chunksScanned = chunksScanned,
                engineUsed = engineUsed,
                createdAtMs = now,
                sessionId = effectiveSessionId,
                userImagePath = userImagePath,
                localImagesJson = LocalImageRef.serializeList(localImages)
            )
        )
        val count = db.askDao().countMessagesForSession(effectiveSessionId)
        val existing = db.chatSessionDao().getSessionById(effectiveSessionId)
        if (existing != null) {
            val cleanPreview = summary.replace(Regex("[#*>`]+"), "").replace("\n", " ").trim().take(96)
            db.chatSessionDao().updateSession(
                existing.copy(
                    title = existing.title.ifBlank { query.trim().take(54) },
                    preview = cleanPreview,
                    modelLabel = engineUsed.substringBefore(" · "),
                    messageCount = count,
                    updatedAtMs = now
                )
            )
        }
        effectiveSessionId
    }

    suspend fun deleteChatSession(sessionId: Long) = withContext(Dispatchers.IO) {
        db.askDao().deleteMessagesForSession(sessionId)
        db.chatSessionDao().deleteSessionById(sessionId)
    }

    suspend fun clearAskHistory() = withContext(Dispatchers.IO) {
        db.askDao().clearHistory()
        db.chatSessionDao().clearSessions()
    }

    suspend fun toggleBookmark(doc: KnowledgeDocEntity) = withContext(Dispatchers.IO) {
        db.knowledgeDao().setBookmarked(doc.id, !doc.isBookmarked)
    }

    suspend fun updateReadProgress(docId: Long, progressPct: Int) = withContext(Dispatchers.IO) {
        db.knowledgeDao().updateReadProgress(
            docId = docId,
            progressPct = progressPct.coerceIn(0, 100),
            timestampMs = System.currentTimeMillis()
        )
    }

    suspend fun saveHighlight(
        docId: Long,
        docTitle: String,
        heading: String,
        excerpt: String,
        note: String
    ) = withContext(Dispatchers.IO) {
        db.highlightDao().insertHighlight(
            ArticleHighlightEntity(
                documentId = docId,
                docTitle = docTitle,
                heading = heading,
                excerpt = excerpt.trim().take(480),
                note = note.trim()
            )
        )
    }

    suspend fun deleteHighlight(highlight: ArticleHighlightEntity) = withContext(Dispatchers.IO) {
        db.highlightDao().deleteHighlight(highlight)
    }

    suspend fun inspectZimPack(pack: PackEntryEntity): ZimHeaderInfo {
        val file = pack.localFilePath?.let { File(it) }
            ?: return ZimInspector.parseHeader(pack.name, 0L, ByteArray(0), 0)
        return ZimInspector.inspectFile(file)
    }

    suspend fun inspectZimUri(uri: Uri): ZimHeaderInfo {
        val name = resolveDisplayName(uri) ?: "archive.zim"
        return ZimInspector.inspectUri(context, uri, name)
    }

    suspend fun inspectGgufPack(pack: PackEntryEntity): GgufHeaderInfo {
        val file = pack.localFilePath?.let { File(it) }
            ?: return GgufInspector.parseStream(pack.name, 0L, ByteArray(0).inputStream())
        return GgufInspector.inspectFile(file)
    }

    suspend fun deleteDoc(doc: KnowledgeDocEntity) = withContext(Dispatchers.IO) {
        if (doc.sourceKind in setOf("USER_PDF", "USER_EPUB") &&
            BookDocumentProcessor.isInsideBooksDir(context, doc.fileUri)
        ) {
            runCatching { File(doc.fileUri!!).delete() }
        }
        db.knowledgeDao().deleteDoc(doc)
    }

    suspend fun getExistingDocSha256s(): Set<String> = withContext(Dispatchers.IO) {
        db.knowledgeDao().getAllDocSha256s().toSet()
    }

    suspend fun scanFolderForBooks(treeUri: Uri): List<ScannedBookCandidate> =
        BookDocumentProcessor.scanDocumentTree(context, treeUri)

    suspend fun scanAppStorageForBooks(): List<ScannedBookCandidate> =
        BookDocumentProcessor.scanAppOwnedDirs(context)

    suspend fun importBookFromLocalFile(file: File): Result<Pair<String, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val copied = BookDocumentProcessor.copyBookFromLocalFile(context, file).getOrThrow()
            persistCopiedBook(copied)
        }
    }

    suspend fun getDocsSnapshot(): List<KnowledgeDocEntity> = withContext(Dispatchers.IO) {
        db.knowledgeDao().getAllDocs()
    }

    suspend fun getChunksForDocSnapshot(docId: Long): List<DocumentChunkEntity> = withContext(Dispatchers.IO) {
        db.knowledgeDao().observeChunksForDoc(docId).first()
    }

    suspend fun getZimPacksSnapshot(): List<PackEntryEntity> = withContext(Dispatchers.IO) {
        db.packDao().getAllPacks().filter {
            it.kind == "ZIM" && !it.localFilePath.isNullOrBlank() && File(it.localFilePath!!).exists()
        }
    }

    suspend fun getKolibriPacksSnapshot(): List<PackEntryEntity> = withContext(Dispatchers.IO) {
        db.packDao().getAllPacks().filter {
            it.kind == "KOLIBRI" && !it.localFilePath.isNullOrBlank() && File(it.localFilePath!!).exists()
        }
    }

    suspend fun importSharedLocalFile(
        file: File,
        originalName: String,
        hostLabel: String = "Wi-Fi Peer"
    ): Result<Pair<String, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = originalName.substringAfterLast('.', "").lowercase()
            val header = ByteArray(16)
            val headerLen = file.inputStream().use { it.read(header) }
            val bookFormat = BookDocumentProcessor.detectFormat(originalName, null, header, headerLen)
            if (bookFormat != null) {
                val copied = BookDocumentProcessor.copyBookFromLocalFile(context, file).getOrThrow()
                val res = persistCopiedBook(copied)
                // Tag newly inserted doc's license as Shared so it displays the corner shared badge
                val latest = db.knowledgeDao().getAllDocs().firstOrNull { it.sha256 == copied.sha256 }
                if (latest != null && !latest.license.startsWith("Shared ·")) {
                    db.knowledgeDao().insertDoc(latest.copy(license = "Shared · $hostLabel"))
                }
                return@runCatching res
            }
            val rawBytes = file.readBytes()
            require(rawBytes.size <= 16 * 1024 * 1024) { "Text file exceeds 16 MB limit" }
            val rawText = rawBytes.toString(Charsets.UTF_8)
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("[ \\t]+"), " ")
                .trim()
            require(rawText.isNotEmpty()) { "Uploaded file contains no readable text" }
            val title = originalName.substringBeforeLast('.').replace('_', ' ').trim().ifBlank { "Shared Document" }
            val sha = sha256Hex(rawBytes)
            val existing = db.knowledgeDao().getAllDocs().firstOrNull { it.sha256 == sha }
            if (existing != null) return@runCatching "${existing.title} (already saved)" to 0
            val docId = db.knowledgeDao().insertDoc(
                KnowledgeDocEntity(
                    title = title,
                    category = if (ext == "md") "Shared Guide" else "Shared",
                    sourceKind = "LAN_SHARED",
                    license = "Shared · $hostLabel",
                    fileUri = null,
                    byteSize = rawBytes.size.toLong(),
                    sha256 = sha
                )
            )
            val chunks = LocalRetriever.chunkText(docId, rawText)
            db.knowledgeDao().insertChunks(chunks)
            title to chunks.size
        }
    }

    suspend fun importDocumentFromUri(uri: Uri): Result<Pair<String, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri) ?: "Imported Document"
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            val header = ByteArray(16)
            val headerLen = context.contentResolver.openInputStream(uri)?.use { it.read(header) } ?: 0
            val bookFormat = BookDocumentProcessor.detectFormat(displayName, mimeType, header, headerLen)
            if (bookFormat != null) {
                val copied = BookDocumentProcessor.copyBookFromUri(context, uri, displayName, mimeType).getOrThrow()
                return@runCatching persistCopiedBook(copied)
            }

            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Unable to open selected document")
            require(rawBytes.size <= 8 * 1024 * 1024) { "File exceeds 8 MB text preview cap" }
            val sha = sha256Hex(rawBytes)
            val rawText = rawBytes.toString(Charsets.UTF_8)
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("[ \\t]+"), " ")
                .trim()
            require(rawText.isNotEmpty()) { "Selected file contains no readable UTF-8 text" }

            val docId = db.knowledgeDao().insertDoc(
                KnowledgeDocEntity(
                    title = displayName.substringBeforeLast('.').ifBlank { displayName },
                    category = "Imported",
                    sourceKind = "USER_IMPORT",
                    license = "User-Supplied",
                    fileUri = uri.toString(),
                    byteSize = rawBytes.size.toLong(),
                    sha256 = sha
                )
            )
            val chunks = LocalRetriever.chunkText(docId, rawText)
            db.knowledgeDao().insertChunks(chunks)
            displayName to chunks.size
        }
    }

    private suspend fun persistCopiedBook(copied: com.example.core.CopiedBookFile): Pair<String, Int> {
        val existingShas = db.knowledgeDao().getAllDocSha256s()
        if (copied.sha256 in existingShas) {
            return "${copied.displayName} (already saved)" to 0
        }
        val cleanFallbackTitle = copied.displayName.substringBeforeLast('.').ifBlank { copied.displayName }
        return when (copied.format) {
            BookFormat.PDF -> {
                val pageCount = BookDocumentProcessor.getPdfPageCount(copied.file).getOrDefault(0)
                val sizeLabel = if (copied.byteSize >= 1024L * 1024L) {
                    "%.1f MB".format(copied.byteSize / (1024f * 1024f))
                } else {
                    "${(copied.byteSize / 1024L).coerceAtLeast(1)} KB"
                }
                val docId = db.knowledgeDao().insertDoc(
                    KnowledgeDocEntity(
                        title = cleanFallbackTitle,
                        category = "PDF",
                        sourceKind = "USER_PDF",
                        license = "Local PDF",
                        fileUri = copied.file.absolutePath,
                        byteSize = copied.byteSize,
                        sha256 = copied.sha256
                    )
                )
                val summaryBody = buildString {
                    append("Offline PDF document stored locally on this device.\n")
                    if (pageCount > 0) append("Pages: $pageCount\n")
                    append("File size: $sizeLabel")
                }
                db.knowledgeDao().insertChunks(
                    listOf(
                        DocumentChunkEntity(
                            documentId = docId,
                            chunkIndex = 0,
                            heading = "PDF Overview",
                            content = summaryBody,
                            tokenCount = summaryBody.split(Regex("\\s+")).size
                        )
                    )
                )
                cleanFallbackTitle to pageCount
            }
            BookFormat.EPUB -> {
                val parsed = BookDocumentProcessor.parseEpub(copied.file, cleanFallbackTitle).getOrThrow()
                val docId = db.knowledgeDao().insertDoc(
                    KnowledgeDocEntity(
                        title = parsed.title,
                        category = "EPUB",
                        sourceKind = "USER_EPUB",
                        license = parsed.author?.takeIf { it.isNotBlank() }?.take(36) ?: "Local EPUB",
                        fileUri = copied.file.absolutePath,
                        byteSize = copied.byteSize,
                        sha256 = copied.sha256
                    )
                )
                val allChunks = ArrayList<DocumentChunkEntity>()
                var chunkIndex = 0
                for (chapter in parsed.chapters) {
                    val chapterChunks = LocalRetriever.chunkText(docId, "# ${chapter.title}\n${chapter.text}")
                    for (c in chapterChunks) {
                        allChunks.add(
                            c.copy(
                                chunkIndex = chunkIndex++,
                                heading = chapter.title
                            )
                        )
                        if (allChunks.size >= 400) break
                    }
                    if (allChunks.size >= 400) break
                }
                if (allChunks.isNotEmpty()) {
                    db.knowledgeDao().insertChunks(allChunks)
                }
                parsed.title to allChunks.size
            }
        }
    }

    suspend fun saveWikipediaArticle(title: String, extract: String, url: String): Pair<Long, Int> =
        withContext(Dispatchers.IO) {
            val bytes = extract.toByteArray(Charsets.UTF_8)
            val sha = sha256Hex(bytes)
            val docId = db.knowledgeDao().insertDoc(
                KnowledgeDocEntity(
                    title = title,
                    category = "Wikipedia",
                    sourceKind = "USER_IMPORT",
                    license = "CC BY-SA 4.0",
                    fileUri = url,
                    byteSize = bytes.size.toLong(),
                    sha256 = sha
                )
            )
            val chunks = LocalRetriever.chunkText(docId, extract)
            db.knowledgeDao().insertChunks(chunks)
            docId to chunks.size
        }

    suspend fun registerDownloadedZim(
        entryId: String,
        title: String,
        summary: String,
        file: File,
        sha256: String,
        headerValid: Boolean,
        sourceKey: String? = null,
        remoteVersion: String? = null,
        remoteSizeBytes: Long? = null
    ) = withContext(Dispatchers.IO) {
        val sizeMb = (file.length() / (1024L * 1024L)).toInt().coerceAtLeast(1)
        val safeId = "zim_${entryId.hashCode().toUInt()}"
        // Remove any previous release of the same ZIM series so updates replace cleanly instead of duplicating.
        if (!sourceKey.isNullOrBlank()) {
            val superseded = db.packDao().getAllPacks().filter { existing ->
                existing.id != safeId &&
                    existing.kind == "ZIM" &&
                    (existing.sourceKey == sourceKey ||
                        (existing.sourceKey == null && existing.name.equals(title, ignoreCase = true)))
            }
            superseded.forEach { old ->
                old.localFilePath?.takeIf { it != file.absolutePath }?.let { path ->
                    runCatching { File(path).delete() }
                }
                db.packDao().deletePackById(old.id)
            }
        }
        db.packDao().insertPacks(
            listOf(
                PackEntryEntity(
                    id = safeId,
                    name = title,
                    kind = "ZIM",
                    sizeMb = sizeMb,
                    minRamMb = 150,
                    license = "OpenZIM / Kiwix",
                    licenseWarning = false,
                    recommendedTier = if (sizeMb > 1200) "8GB" else "4GB",
                    summary = summary.take(220),
                    expectedExtension = "zim",
                    localFilePath = file.absolutePath,
                    localSha256 = sha256,
                    headerValid = headerValid,
                    importedAtMs = System.currentTimeMillis(),
                    sourceKey = sourceKey,
                    remoteVersion = remoteVersion?.takeIf { it.isNotBlank() },
                    remoteSizeBytes = remoteSizeBytes?.takeIf { it > 0L } ?: file.length()
                )
            )
        )
    }

    suspend fun registerDownloadedKolibri(
        channelId: String,
        title: String,
        summary: String,
        file: File,
        sha256: String,
        headerValid: Boolean,
        version: Int,
        totalResources: Int
    ) = withContext(Dispatchers.IO) {
        val sizeMb = (file.length() / (1024L * 1024L)).toInt().coerceAtLeast(1)
        val safeId = "kolibri_$channelId"
        val cleanSummary = if (totalResources > 0) {
            "$totalResources resources · ${summary.take(180)}"
        } else {
            summary.take(220)
        }
        db.packDao().insertPacks(
            listOf(
                PackEntryEntity(
                    id = safeId,
                    name = title,
                    kind = "KOLIBRI",
                    sizeMb = sizeMb,
                    minRamMb = 96,
                    license = "Kolibri Studio / CC",
                    licenseWarning = false,
                    recommendedTier = "4GB",
                    summary = cleanSummary,
                    expectedExtension = "sqlite3",
                    localFilePath = file.absolutePath,
                    localSha256 = sha256,
                    headerValid = headerValid,
                    importedAtMs = System.currentTimeMillis(),
                    sourceKey = "kolibri:$channelId",
                    remoteVersion = "v$version",
                    remoteSizeBytes = file.length()
                )
            )
        )
    }

    suspend fun registerDownloadedGguf(
        repoId: String,
        modelFile: HfGgufFile,
        file: File,
        sha256: String,
        header: GgufHeaderInfo
    ) = withContext(Dispatchers.IO) {
        val sizeMb = (file.length() / (1024L * 1024L)).toInt().coerceAtLeast(1)
        val estRamMb = (sizeMb * 1.35f).toInt() + 180
        val safeId = "gguf_${(repoId + "/" + modelFile.fileName).hashCode().toUInt()}"
        val displayTitle = "${repoId.substringAfter('/')} (${modelFile.quantHint})"
        val archNote = header.architecture?.let { " · arch: $it" }.orEmpty()
        val resolvedKind = ModelRoleClassifier.resolvePackKind(repoId, modelFile.fileName)
        db.packDao().insertPacks(
            listOf(
                PackEntryEntity(
                    id = safeId,
                    name = displayTitle,
                    kind = resolvedKind,
                    sizeMb = sizeMb,
                    minRamMb = estRamMb,
                    license = "Hugging Face (${repoId.substringBefore('/')})",
                    licenseWarning = repoId.lowercase().contains("gemma") || repoId.lowercase().contains("llama"),
                    recommendedTier = if (estRamMb > 1800) "8GB" else "4GB",
                    summary = "Downloaded from $repoId · ${modelFile.fileName}$archNote · ${header.tensorCount} tensors",
                    expectedExtension = "gguf",
                    localFilePath = file.absolutePath,
                    localSha256 = sha256,
                    headerValid = header.isValid,
                    importedAtMs = System.currentTimeMillis(),
                    sourceKey = modelFile.sourceKey,
                    remoteVersion = modelFile.remoteSha256 ?: sha256,
                    remoteSizeBytes = modelFile.sizeBytes.takeIf { it > 0L } ?: file.length()
                )
            )
        )
    }

    suspend fun importPackFromUri(pack: PackEntryEntity, uri: Uri): Result<PackImportOutcome> =
        withContext(Dispatchers.IO) {
            runCatching {
                val packsDir = PackDownloader.resolveWritablePacksDir(context, pack.kind.lowercase())
                val safeFileName = "${pack.id}.${pack.expectedExtension}"
                val stagingFile = File(packsDir, "$safeFileName.part")
                val targetFile = File(packsDir, safeFileName)

                val digest = MessageDigest.getInstance("SHA-256")
                var totalBytes = 0L
                val header = ByteArray(16)
                var headerLen = 0

                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(stagingFile).use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            if (headerLen < header.size) {
                                val toCopy = (header.size - headerLen).coerceAtMost(read)
                                System.arraycopy(buf, 0, header, headerLen, toCopy)
                                headerLen += toCopy
                            }
                            digest.update(buf, 0, read)
                            output.write(buf, 0, read)
                            totalBytes += read
                        }
                        output.flush()
                        runCatching { output.fd.sync() }
                    }
                } ?: error("Cannot read selected pack stream")

                val sha = digest.digest().joinToString("") { "%02x".format(it) }
                val (valid, note) = validatePackHeader(pack.expectedExtension, header, headerLen)

                if (targetFile.exists()) targetFile.delete()
                if (!stagingFile.renameTo(targetFile) || !targetFile.exists()) {
                    stagingFile.inputStream().use { input ->
                        FileOutputStream(targetFile).use { output ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                            output.flush()
                            runCatching { output.fd.sync() }
                        }
                    }
                    stagingFile.delete()
                }
                check(targetFile.exists() && targetFile.length() > 0L) { "Failed to commit imported pack file" }

                db.packDao().updatePack(
                    pack.copy(
                        localFilePath = targetFile.absolutePath,
                        localSha256 = sha,
                        headerValid = valid,
                        importedAtMs = System.currentTimeMillis()
                    )
                )
                PackImportOutcome(pack.name, totalBytes, sha, valid, note)
            }
        }

    suspend fun exportPackToUri(pack: PackEntryEntity, destUri: Uri): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val srcFile = pack.localFilePath?.let { File(it) }
                    ?: error("No local file found for ${pack.name}")
                check(srcFile.exists() && srcFile.length() > 0L) {
                    "Pack file missing from app storage"
                }
                var written = 0L
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    srcFile.inputStream().use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val r = input.read(buf)
                            if (r <= 0) break
                            out.write(buf, 0, r)
                            written += r
                        }
                        out.flush()
                    }
                } ?: error("Could not open destination file for writing")
                written
            }
        }

    suspend fun removeImportedPack(pack: PackEntryEntity) = withContext(Dispatchers.IO) {
        if (ModelRoleClassifier.isEmbeddingModel(pack)) {
            db.chunkVectorDao().deleteVectorsForModel(pack.id)
        }
        pack.localFilePath?.let { path ->
            runCatching { File(path).delete() }
        }
        db.packDao().updatePack(
            pack.copy(
                localFilePath = null,
                localSha256 = null,
                headerValid = null,
                importedAtMs = null
            )
        )
    }

    suspend fun reverifyPack(pack: PackEntryEntity): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val file = pack.localFilePath?.let { File(it) } ?: error("Pack file not imported")
            check(file.exists()) { "Pack file missing from disk" }
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                }
            }
            val currentSha = digest.digest().joinToString("") { "%02x".format(it) }
            currentSha == pack.localSha256
        }
    }

    suspend fun savePin(pin: FieldPinEntity) = withContext(Dispatchers.IO) {
        db.pinDao().insertPin(pin)
    }

    suspend fun deletePin(pin: FieldPinEntity) = withContext(Dispatchers.IO) {
        db.pinDao().deletePin(pin)
    }

    suspend fun saveTrack(track: FieldTrackEntity): Long = withContext(Dispatchers.IO) {
        db.trackDao().insertTrack(track)
    }

    suspend fun deleteTrack(track: FieldTrackEntity) = withContext(Dispatchers.IO) {
        db.trackDao().deleteTrack(track)
    }

    suspend fun importMapData(
        pins: List<FieldPinEntity>,
        tracks: List<FieldTrackEntity>
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        if (pins.isNotEmpty()) {
            db.pinDao().insertPins(pins.map { it.copy(id = 0) })
        }
        if (tracks.isNotEmpty()) {
            db.trackDao().insertTracks(tracks.map { it.copy(id = 0) })
        }
        pins.size to tracks.size
    }

    suspend fun toggleRoadmapTask(task: RoadmapTaskEntity) = withContext(Dispatchers.IO) {
        db.roadmapDao().setDone(task.id, !task.isDone)
    }

    suspend fun saveBenchmarks(results: List<BenchmarkResultEntity>) = withContext(Dispatchers.IO) {
        db.benchmarkDao().insertResults(results)
    }

    suspend fun clearBenchmarks() = withContext(Dispatchers.IO) {
        db.benchmarkDao().clearResults()
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: uri.lastPathSegment
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun validatePackHeader(ext: String, header: ByteArray, len: Int): Pair<Boolean, String> {
        val ascii = String(header, 0, len.coerceAtLeast(0), Charsets.US_ASCII)
        return when (ext.lowercase()) {
            "gguf" -> {
                if (len >= 4 && ascii.startsWith("GGUF")) true to "Valid GGUF magic header"
                else false to "Missing GGUF magic bytes (got '${ascii.take(4)}')"
            }
            "zim" -> {
                if (len >= 4 && header[0] == 'Z'.code.toByte() && header[1] == 'I'.code.toByte() && header[2] == 'M'.code.toByte()) {
                    true to "Valid ZIM archive header"
                } else false to "Missing ZIM magic bytes"
            }
            "pmtiles" -> {
                if (len >= 7 && ascii.startsWith("PMTiles")) true to "Valid PMTiles v3 header"
                else false to "Missing PMTiles magic bytes"
            }
            "sqlite3", "sqlite", "db" -> {
                if (len >= 15 && ascii.startsWith("SQLite format 3")) true to "Valid SQLite 3 database header"
                else false to "Missing SQLite 3 magic header"
            }
            else -> (len > 0) to "Binary blob stored (${len}B header checked)"
        }
    }

    suspend fun saveSitrep(sitrep: FieldSitrepEntity): Long = withContext(Dispatchers.IO) {
        db.sitrepDao().insert(sitrep)
    }

    suspend fun updateSitrepStatus(id: Long, status: String) = withContext(Dispatchers.IO) {
        db.sitrepDao().updateStatus(id, status)
    }

    suspend fun deleteSitrep(sitrep: FieldSitrepEntity) = withContext(Dispatchers.IO) {
        db.sitrepDao().delete(sitrep)
    }

    suspend fun toggleChecklistItem(item: ChecklistItemEntity) = withContext(Dispatchers.IO) {
        db.checklistDao().setItemChecked(item.id, !item.isChecked)
    }

    suspend fun addChecklistItem(groupId: Long, label: String, isCritical: Boolean = false) = withContext(Dispatchers.IO) {
        val clean = label.trim()
        if (clean.isEmpty()) return@withContext
        val maxOrder = db.checklistDao().getAllItems().filter { it.groupId == groupId }.maxOfOrNull { it.sortOrder } ?: 0
        db.checklistDao().insertItems(
            listOf(
                ChecklistItemEntity(
                    groupId = groupId,
                    label = clean,
                    isChecked = false,
                    isCritical = isCritical,
                    sortOrder = maxOrder + 1
                )
            )
        )
    }

    suspend fun addChecklistGroup(title: String, category: String = "CUSTOM"): Long = withContext(Dispatchers.IO) {
        db.checklistDao().insertGroup(
            ChecklistGroupEntity(
                key = "custom_${System.currentTimeMillis()}",
                title = title.trim().ifBlank { "Custom Field Kit" },
                category = category,
                isBuiltIn = false
            )
        )
    }

    suspend fun deleteChecklistItem(itemId: Long) = withContext(Dispatchers.IO) {
        db.checklistDao().deleteItemById(itemId)
    }

    suspend fun deleteChecklistGroup(groupId: Long) = withContext(Dispatchers.IO) {
        db.checklistDao().deleteGroupById(groupId)
    }

    suspend fun resetChecklistGroup(groupId: Long) = withContext(Dispatchers.IO) {
        db.checklistDao().resetGroup(groupId)
    }

    suspend fun exportFullBackupJson(prefs: PreferencesStore): String =
        com.example.core.NomadBackupManager.exportFullBackupJson(db, prefs)

    suspend fun restoreFullBackupJson(rawJson: String, prefs: PreferencesStore): Result<String> =
        com.example.core.NomadBackupManager.restoreBackupMerge(rawJson, db, prefs)

    suspend fun exportChatSessionMarkdown(sessionId: Long): String? = withContext(Dispatchers.IO) {
        val session = db.chatSessionDao().getSessionById(sessionId) ?: return@withContext null
        val messages = db.askDao().getMessagesForSession(sessionId)
        com.example.core.NomadBackupManager.formatChatSessionMarkdown(session, messages)
    }
}
