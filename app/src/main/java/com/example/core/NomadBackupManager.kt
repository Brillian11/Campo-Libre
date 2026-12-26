package com.example.core

import androidx.room.withTransaction
import com.example.data.PreferencesStore
import com.example.data.db.ArticleHighlightEntity
import com.example.data.db.AskRecordEntity
import com.example.data.db.ChatSessionEntity
import com.example.data.db.ChecklistGroupEntity
import com.example.data.db.ChecklistItemEntity
import com.example.data.db.DocumentChunkEntity
import com.example.data.db.FieldPinEntity
import com.example.data.db.FieldSitrepEntity
import com.example.data.db.FieldTrackEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.data.db.NomadDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupSummary(
    val version: Int,
    val exportedAtMs: Long,
    val docsCount: Int,
    val highlightsCount: Int,
    val chatSessionsCount: Int,
    val messagesCount: Int,
    val pinsCount: Int,
    val tracksCount: Int
)

/**
 * Full offline vault serializer and non-destructive merge restorer (.nomadbackup.json),
 * plus clean Markdown export for Ask AI conversations.
 */
object NomadBackupManager {

    const val BACKUP_VERSION = 1

    suspend fun exportFullBackupJson(
        db: NomadDatabase,
        prefs: PreferencesStore
    ): String = withContext(Dispatchers.IO) {
        val docs = db.knowledgeDao().getAllDocs()
        val chunks = db.knowledgeDao().getAllChunks().groupBy { it.documentId }
        val highlights = db.highlightDao().getAllHighlights()
        val sessions = db.chatSessionDao().getAllSessions()
        val asks = db.askDao().getAllAskRecords().groupBy { it.sessionId }
        val pins = db.pinDao().getAllPins()
        val tracks = db.trackDao().getAllTracks()
        val sitreps = db.sitrepDao().getAll()
        val checklistGroups = db.checklistDao().getAllGroups()
        val checklistItems = db.checklistDao().getAllItems().groupBy { it.groupId }

        val root = JSONObject()
            .put("nomadBackupVersion", BACKUP_VERSION)
            .put("exportedAtMs", System.currentTimeMillis())

        val prefsObj = JSONObject()
            .put("darkTheme", prefs.darkTheme.first())
            .put("measurementUnit", prefs.measurementUnit.first())
            .put("autoRecordNavTrack", prefs.autoRecordNavTrack.first())
            .put("offlineLlmProfile", prefs.offlineLlmProfile.first())
            .put("aiMaxMode", prefs.aiMaxMode.first())
            .put("serverName", prefs.serverName.first())
            .put("serverPort", prefs.serverPort.first())
            .put("serverAllowUploads", prefs.serverAllowUploads.first())
            .put("appLanguageFollowSystem", prefs.appLanguageFollowSystem.first())
            .put("appLanguageCode", prefs.appLanguageCode.first())
            .put("iceProfileJson", prefs.iceProfileJson.first())
            .put("nightVisionEnabled", prefs.nightVisionEnabled.first())
            .put("expeditionPowerModeEnabled", prefs.expeditionPowerModeEnabled.first())
        root.put("preferences", prefsObj)

        val docsArr = JSONArray()
        for (doc in docs) {
            val dObj = JSONObject()
                .put("title", doc.title)
                .put("category", doc.category)
                .put("sourceKind", doc.sourceKind)
                .put("license", doc.license)
                .put("fileUri", doc.fileUri ?: "")
                .put("byteSize", doc.byteSize)
                .put("sha256", doc.sha256 ?: "")
                .put("isBookmarked", doc.isBookmarked)
                .put("readProgressPct", doc.readProgressPct)
                .put("lastReadAtMs", doc.lastReadAtMs)
                .put("createdAtMs", doc.createdAtMs)
            // Persist full chunk text for non-binary docs/notes/articles so restore works 100% offline
            val includeChunks = doc.sourceKind !in setOf("USER_PDF", "USER_EPUB")
            if (includeChunks) {
                val cArr = JSONArray()
                for (c in chunks[doc.id].orEmpty()) {
                    cArr.put(
                        JSONObject()
                            .put("chunkIndex", c.chunkIndex)
                            .put("heading", c.heading)
                            .put("content", c.content)
                            .put("tokenCount", c.tokenCount)
                    )
                }
                dObj.put("chunks", cArr)
            }
            docsArr.put(dObj)
        }
        root.put("docs", docsArr)

        val hlArr = JSONArray()
        for (h in highlights) {
            hlArr.put(
                JSONObject()
                    .put("docTitle", h.docTitle)
                    .put("heading", h.heading)
                    .put("excerpt", h.excerpt)
                    .put("note", h.note)
                    .put("createdAtMs", h.createdAtMs)
            )
        }
        root.put("highlights", hlArr)

        val sessArr = JSONArray()
        for (s in sessions) {
            val mArr = JSONArray()
            for (m in asks[s.id].orEmpty()) {
                mArr.put(
                    JSONObject()
                        .put("query", m.query)
                        .put("responseSummary", m.responseSummary)
                        .put("citationsJson", m.citationsJson)
                        .put("retrievalMs", m.retrievalMs)
                        .put("chunksScanned", m.chunksScanned)
                        .put("engineUsed", m.engineUsed)
                        .put("createdAtMs", m.createdAtMs)
                        .put("localImagesJson", m.localImagesJson)
                )
            }
            sessArr.put(
                JSONObject()
                    .put("title", s.title)
                    .put("preview", s.preview)
                    .put("modelLabel", s.modelLabel)
                    .put("messageCount", s.messageCount)
                    .put("createdAtMs", s.createdAtMs)
                    .put("updatedAtMs", s.updatedAtMs)
                    .put("messages", mArr)
            )
        }
        root.put("chatSessions", sessArr)

        val pinsArr = JSONArray()
        for (p in pins) {
            pinsArr.put(
                JSONObject()
                    .put("name", p.name)
                    .put("category", p.category)
                    .put("latitude", p.latitude)
                    .put("longitude", p.longitude)
                    .put("elevationM", p.elevationM)
                    .put("notes", p.notes)
                    .put("photoUrisJson", p.photoUrisJson)
                    .put("markerGlyph", p.markerGlyph)
                    .put("markerColor", p.markerColor)
                    .put("createdAtMs", p.createdAtMs)
            )
        }
        root.put("pins", pinsArr)

        val tracksArr = JSONArray()
        for (t in tracks) {
            tracksArr.put(
                JSONObject()
                    .put("name", t.name)
                    .put("pointsJson", t.pointsJson)
                    .put("pointCount", t.pointCount)
                    .put("distanceKm", t.distanceKm)
                    .put("elevationGainM", t.elevationGainM)
                    .put("durationSec", t.durationSec)
                    .put("startedAtMs", t.startedAtMs)
                    .put("finishedAtMs", t.finishedAtMs)
            )
        }
        root.put("tracks", tracksArr)

        val sitrepsArr = JSONArray()
        for (sr in sitreps) {
            sitrepsArr.put(
                JSONObject()
                    .put("title", sr.title)
                    .put("category", sr.category)
                    .put("severity", sr.severity)
                    .put("peopleAffected", sr.peopleAffected)
                    .put("status", sr.status)
                    .put("latitude", sr.latitude)
                    .put("longitude", sr.longitude)
                    .put("mgrs", sr.mgrs)
                    .put("elevationM", sr.elevationM)
                    .put("notes", sr.notes)
                    .put("createdAtMs", sr.createdAtMs)
            )
        }
        root.put("sitreps", sitrepsArr)

        val checklistsArr = JSONArray()
        for (grp in checklistGroups) {
            val itemsArr = JSONArray()
            for (item in checklistItems[grp.id].orEmpty()) {
                itemsArr.put(
                    JSONObject()
                        .put("label", item.label)
                        .put("isChecked", item.isChecked)
                        .put("isCritical", item.isCritical)
                        .put("sortOrder", item.sortOrder)
                )
            }
            checklistsArr.put(
                JSONObject()
                    .put("key", grp.key)
                    .put("title", grp.title)
                    .put("category", grp.category)
                    .put("isBuiltIn", grp.isBuiltIn)
                    .put("createdAtMs", grp.createdAtMs)
                    .put("items", itemsArr)
            )
        }
        root.put("checklists", checklistsArr)

        root.toString(2)
    }

    fun inspectBackupJson(rawJson: String): Result<BackupSummary> = runCatching {
        val root = JSONObject(rawJson)
        val version = root.optInt("nomadBackupVersion", -1)
        require(version == BACKUP_VERSION) { "Unsupported or unrecognized Campo Libre backup file (v$version)" }
        val docs = root.optJSONArray("docs") ?: JSONArray()
        val highlights = root.optJSONArray("highlights") ?: JSONArray()
        val sessions = root.optJSONArray("chatSessions") ?: JSONArray()
        var msgCount = 0
        for (i in 0 until sessions.length()) {
            msgCount += sessions.optJSONObject(i)?.optJSONArray("messages")?.length() ?: 0
        }
        val pins = root.optJSONArray("pins") ?: JSONArray()
        val tracks = root.optJSONArray("tracks") ?: JSONArray()
        BackupSummary(
            version = version,
            exportedAtMs = root.optLong("exportedAtMs", 0L),
            docsCount = docs.length(),
            highlightsCount = highlights.length(),
            chatSessionsCount = sessions.length(),
            messagesCount = msgCount,
            pinsCount = pins.length(),
            tracksCount = tracks.length()
        )
    }

    suspend fun restoreBackupMerge(
        rawJson: String,
        db: NomadDatabase,
        prefs: PreferencesStore
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(rawJson)
            val version = root.optInt("nomadBackupVersion", -1)
            require(version == BACKUP_VERSION) { "Unsupported backup version: $version" }

            var addedDocs = 0
            var addedHighlights = 0
            var addedChats = 0
            var addedPins = 0
            var addedTracks = 0

            db.withTransaction {
                val existingDocs = db.knowledgeDao().getAllDocs()
                val docIdByTitle = existingDocs.associate { it.title to it.id }.toMutableMap()
                val existingDocKeys = existingDocs.map { "${it.title}|${it.sha256.orEmpty()}" }.toMutableSet()

                val docsArr = root.optJSONArray("docs") ?: JSONArray()
                for (i in 0 until docsArr.length()) {
                    val o = docsArr.optJSONObject(i) ?: continue
                    val title = o.optString("title").trim()
                    if (title.isBlank()) continue
                    val sha = o.optString("sha256").takeIf { it.isNotBlank() }
                    val key = "$title|${sha.orEmpty()}"
                    val existingMatch = existingDocs.firstOrNull {
                        (sha != null && it.sha256 == sha) || it.title.equals(title, ignoreCase = true)
                    }
                    if (existingMatch != null) {
                        // Sync bookmark / reading progress non-destructively
                        if (o.optBoolean("isBookmarked", false) && !existingMatch.isBookmarked) {
                            db.knowledgeDao().setBookmarked(existingMatch.id, true)
                        }
                        val pct = o.optInt("readProgressPct", 0)
                        if (pct > existingMatch.readProgressPct) {
                            db.knowledgeDao().updateReadProgress(existingMatch.id, pct, o.optLong("lastReadAtMs", System.currentTimeMillis()))
                        }
                        continue
                    }
                    if (!existingDocKeys.add(key)) continue
                    val cArr = o.optJSONArray("chunks") ?: JSONArray()
                    val sourceKind = o.optString("sourceKind", "USER_IMPORT")
                    if (cArr.length() == 0 && sourceKind in setOf("USER_PDF", "USER_EPUB")) continue

                    val docId = db.knowledgeDao().insertDoc(
                        KnowledgeDocEntity(
                            title = title,
                            category = o.optString("category", "Imported"),
                            sourceKind = sourceKind,
                            license = o.optString("license", "Restored"),
                            fileUri = o.optString("fileUri").takeIf { it.isNotBlank() },
                            byteSize = o.optLong("byteSize", 0L),
                            sha256 = sha,
                            isBookmarked = o.optBoolean("isBookmarked", false),
                            readProgressPct = o.optInt("readProgressPct", 0),
                            lastReadAtMs = o.optLong("lastReadAtMs", 0L),
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                    docIdByTitle[title] = docId
                    val chunks = buildList {
                        for (cIdx in 0 until cArr.length()) {
                            val c = cArr.optJSONObject(cIdx) ?: continue
                            add(
                                DocumentChunkEntity(
                                    documentId = docId,
                                    chunkIndex = c.optInt("chunkIndex", cIdx),
                                    heading = c.optString("heading"),
                                    content = c.optString("content"),
                                    tokenCount = c.optInt("tokenCount", 0)
                                )
                            )
                        }
                    }
                    if (chunks.isNotEmpty()) db.knowledgeDao().insertChunks(chunks)
                    addedDocs++
                }

                // Highlights
                val existingHighlights = db.highlightDao().getAllHighlights()
                    .map { "${it.docTitle}|${it.excerpt}|${it.note}" }.toMutableSet()
                val hlArr = root.optJSONArray("highlights") ?: JSONArray()
                for (i in 0 until hlArr.length()) {
                    val o = hlArr.optJSONObject(i) ?: continue
                    val docTitle = o.optString("docTitle")
                    val excerpt = o.optString("excerpt")
                    val note = o.optString("note")
                    val docId = docIdByTitle[docTitle] ?: docIdByTitle.values.firstOrNull() ?: continue
                    if (!existingHighlights.add("$docTitle|$excerpt|$note")) continue
                    db.highlightDao().insertHighlight(
                        ArticleHighlightEntity(
                            documentId = docId,
                            docTitle = docTitle,
                            heading = o.optString("heading"),
                            excerpt = excerpt,
                            note = note,
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                    addedHighlights++
                }

                // Chat sessions & messages
                val existingSessions = db.chatSessionDao().getAllSessions()
                    .map { "${it.title}|${it.createdAtMs}" }.toMutableSet()
                val sessArr = root.optJSONArray("chatSessions") ?: JSONArray()
                for (i in 0 until sessArr.length()) {
                    val s = sessArr.optJSONObject(i) ?: continue
                    val title = s.optString("title", "Restored Chat")
                    val createdAt = s.optLong("createdAtMs", System.currentTimeMillis())
                    if (!existingSessions.add("$title|$createdAt")) continue
                    val msgs = s.optJSONArray("messages") ?: JSONArray()
                    val newSessionId = db.chatSessionDao().insertSession(
                        ChatSessionEntity(
                            title = title,
                            preview = s.optString("preview"),
                            modelLabel = s.optString("modelLabel", "Offline"),
                            messageCount = msgs.length(),
                            createdAtMs = createdAt,
                            updatedAtMs = s.optLong("updatedAtMs", createdAt)
                        )
                    )
                    for (j in 0 until msgs.length()) {
                        val m = msgs.optJSONObject(j) ?: continue
                        db.askDao().insertRecord(
                            AskRecordEntity(
                                query = m.optString("query"),
                                responseSummary = m.optString("responseSummary"),
                                citationsJson = m.optString("citationsJson"),
                                retrievalMs = m.optLong("retrievalMs", 0L),
                                chunksScanned = m.optInt("chunksScanned", 0),
                                engineUsed = m.optString("engineUsed", "Offline"),
                                createdAtMs = m.optLong("createdAtMs", createdAt),
                                sessionId = newSessionId,
                                localImagesJson = m.optString("localImagesJson")
                            )
                        )
                    }
                    addedChats++
                }

                // Pins
                val existingPins = db.pinDao().getAllPins()
                    .map { "${it.name}|${"%.4f".format(Locale.US, it.latitude)}|${"%.4f".format(Locale.US, it.longitude)}" }
                    .toMutableSet()
                val pinsArr = root.optJSONArray("pins") ?: JSONArray()
                val newPins = mutableListOf<FieldPinEntity>()
                for (i in 0 until pinsArr.length()) {
                    val p = pinsArr.optJSONObject(i) ?: continue
                    val name = p.optString("name", "Field Pin")
                    val lat = p.optDouble("latitude", 0.0)
                    val lon = p.optDouble("longitude", 0.0)
                    val key = "$name|${"%.4f".format(Locale.US, lat)}|${"%.4f".format(Locale.US, lon)}"
                    if (!existingPins.add(key)) continue
                    newPins.add(
                        FieldPinEntity(
                            name = name,
                            category = p.optString("category", "BASECAMP"),
                            latitude = lat,
                            longitude = lon,
                            elevationM = p.optInt("elevationM", 0),
                            notes = p.optString("notes"),
                            photoUrisJson = p.optString("photoUrisJson", "[]"),
                            markerGlyph = p.optString("markerGlyph"),
                            markerColor = p.optString("markerColor", "#E89D3C"),
                            createdAtMs = p.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
                if (newPins.isNotEmpty()) {
                    db.pinDao().insertPins(newPins)
                    addedPins = newPins.size
                }

                // Tracks
                val existingTracks = db.trackDao().getAllTracks()
                    .map { "${it.name}|${it.startedAtMs}" }.toMutableSet()
                val tracksArr = root.optJSONArray("tracks") ?: JSONArray()
                val newTracks = mutableListOf<FieldTrackEntity>()
                for (i in 0 until tracksArr.length()) {
                    val t = tracksArr.optJSONObject(i) ?: continue
                    val name = t.optString("name", "Restored Track")
                    val startedAt = t.optLong("startedAtMs", 0L)
                    if (!existingTracks.add("$name|$startedAt")) continue
                    newTracks.add(
                        FieldTrackEntity(
                            name = name,
                            pointsJson = t.optString("pointsJson", "[]"),
                            pointCount = t.optInt("pointCount", 0),
                            distanceKm = t.optDouble("distanceKm", 0.0),
                            elevationGainM = t.optInt("elevationGainM", 0),
                            durationSec = t.optLong("durationSec", 0L),
                            startedAtMs = startedAt,
                            finishedAtMs = t.optLong("finishedAtMs", startedAt)
                        )
                    )
                }
                if (newTracks.isNotEmpty()) {
                    db.trackDao().insertTracks(newTracks)
                    addedTracks = newTracks.size
                }

                // SITREPs
                val existingSitreps = db.sitrepDao().getAll()
                    .map { "${it.title}|${it.createdAtMs}" }.toMutableSet()
                val sitrepsArr = root.optJSONArray("sitreps") ?: JSONArray()
                val newSitreps = mutableListOf<FieldSitrepEntity>()
                for (i in 0 until sitrepsArr.length()) {
                    val o = sitrepsArr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "SITREP")
                    val ts = o.optLong("createdAtMs", 0L)
                    if (!existingSitreps.add("$title|$ts")) continue
                    newSitreps.add(
                        FieldSitrepEntity(
                            title = title,
                            category = o.optString("category", "HAZARD"),
                            severity = o.optString("severity", "MODERATE"),
                            peopleAffected = o.optInt("peopleAffected", 0),
                            status = o.optString("status", "OPEN"),
                            latitude = o.optDouble("latitude", 0.0),
                            longitude = o.optDouble("longitude", 0.0),
                            mgrs = o.optString("mgrs"),
                            elevationM = o.optInt("elevationM", 0),
                            notes = o.optString("notes"),
                            createdAtMs = ts
                        )
                    )
                }
                if (newSitreps.isNotEmpty()) {
                    db.sitrepDao().insertAll(newSitreps)
                }

                // Checklists
                val existingGroups = db.checklistDao().getAllGroups().associateBy { it.key }
                val checklistsArr = root.optJSONArray("checklists") ?: JSONArray()
                for (i in 0 until checklistsArr.length()) {
                    val gObj = checklistsArr.optJSONObject(i) ?: continue
                    val key = gObj.optString("key").ifBlank { "restored_${i}_${System.currentTimeMillis()}" }
                    if (key in existingGroups) continue
                    val grpId = db.checklistDao().insertGroup(
                        ChecklistGroupEntity(
                            key = key,
                            title = gObj.optString("title", "Restored Kit"),
                            category = gObj.optString("category", "CUSTOM"),
                            isBuiltIn = gObj.optBoolean("isBuiltIn", false),
                            createdAtMs = gObj.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                    val itemsArr = gObj.optJSONArray("items") ?: JSONArray()
                    val newItems = buildList {
                        for (j in 0 until itemsArr.length()) {
                            val itObj = itemsArr.optJSONObject(j) ?: continue
                            add(
                                ChecklistItemEntity(
                                    groupId = grpId,
                                    label = itObj.optString("label"),
                                    isChecked = itObj.optBoolean("isChecked", false),
                                    isCritical = itObj.optBoolean("isCritical", false),
                                    sortOrder = itObj.optInt("sortOrder", j)
                                )
                            )
                        }
                    }
                    if (newItems.isNotEmpty()) db.checklistDao().insertItems(newItems)
                }
            }

            // Preferences (optional)
            root.optJSONObject("preferences")?.let { p ->
                if (p.has("darkTheme")) prefs.setDarkTheme(p.optBoolean("darkTheme", true))
                if (p.has("measurementUnit")) prefs.setMeasurementUnit(p.optString("measurementUnit", "METRIC"))
                if (p.has("autoRecordNavTrack")) prefs.setAutoRecordNavTrack(p.optBoolean("autoRecordNavTrack", false))
                if (p.has("offlineLlmProfile")) prefs.setOfflineLlmProfile(p.optString("offlineLlmProfile", "BALANCED"))
                if (p.has("aiMaxMode")) prefs.setAiMaxMode(p.optBoolean("aiMaxMode", false))
                if (p.has("serverName")) prefs.setServerName(p.optString("serverName", "Campo Libre Hub"))
                if (p.has("serverPort")) prefs.setServerPort(p.optInt("serverPort", 8765))
                if (p.has("serverAllowUploads")) prefs.setServerAllowUploads(p.optBoolean("serverAllowUploads", true))
                if (p.has("appLanguageFollowSystem")) prefs.setAppLanguageFollowSystem(p.optBoolean("appLanguageFollowSystem", true))
                if (p.has("appLanguageCode")) prefs.setAppLanguageCode(p.optString("appLanguageCode", "en"))
                if (p.has("iceProfileJson")) {
                    val ice = p.optString("iceProfileJson")
                    if (ice.isNotBlank()) prefs.setIceProfileJson(ice)
                }
                if (p.has("nightVisionEnabled")) prefs.setNightVisionEnabled(p.optBoolean("nightVisionEnabled", false))
                if (p.has("expeditionPowerModeEnabled")) prefs.setExpeditionPowerModeEnabled(p.optBoolean("expeditionPowerModeEnabled", false))
            }

            "Restored $addedDocs docs, $addedHighlights highlights, $addedChats chats, $addedPins pins & $addedTracks tracks."
        }
    }

    fun formatChatSessionMarkdown(
        session: ChatSessionEntity,
        messages: List<AskRecordEntity>
    ): String = buildString {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        append("# ${session.title.ifBlank { "Campo Libre Chat" }}\n")
        append("Exported: ${dateFmt.format(Date(session.updatedAtMs))} · Model: ${session.modelLabel.ifBlank { "Offline" }}\n\n---\n\n")
        for (msg in messages.sortedBy { it.createdAtMs }) {
            append("## Question\n${msg.query.trim()}\n\n")
            append("### Answer (${msg.engineUsed})\n${msg.responseSummary.trim()}\n\n")
            val citations = com.example.data.CitationRef.deserializeList(msg.citationsJson)
            if (citations.isNotEmpty()) {
                append("**Sources:**\n")
                for (c in citations) {
                    append("- ${c.docTitle} (${c.heading})\n")
                }
                append("\n")
            }
            append("---\n\n")
        }
    }
}
