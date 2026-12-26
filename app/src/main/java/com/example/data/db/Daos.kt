package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KnowledgeDao {
    @Query("SELECT * FROM knowledge_docs ORDER BY isBookmarked DESC, sourceKind ASC, createdAtMs DESC")
    fun observeDocs(): Flow<List<KnowledgeDocEntity>>

    @Query("SELECT * FROM knowledge_docs")
    suspend fun getAllDocs(): List<KnowledgeDocEntity>

    @Query("SELECT * FROM doc_chunks ORDER BY documentId ASC, chunkIndex ASC")
    suspend fun getAllChunks(): List<DocumentChunkEntity>

    @Query("SELECT * FROM doc_chunks WHERE documentId = :docId ORDER BY chunkIndex ASC")
    fun observeChunksForDoc(docId: Long): Flow<List<DocumentChunkEntity>>

    @Query("SELECT COUNT(*) FROM doc_chunks")
    fun observeChunkCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM knowledge_docs")
    suspend fun countDocs(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDoc(doc: KnowledgeDocEntity): Long

    @Update
    suspend fun updateDoc(doc: KnowledgeDocEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<DocumentChunkEntity>)

    @Query("DELETE FROM doc_chunks WHERE documentId = :docId")
    suspend fun deleteChunksForDoc(docId: Long)

    @Query("UPDATE knowledge_docs SET isBookmarked = :bookmarked WHERE id = :docId")
    suspend fun setBookmarked(docId: Long, bookmarked: Boolean)

    @Query("UPDATE knowledge_docs SET readProgressPct = :progressPct, lastReadAtMs = :timestampMs WHERE id = :docId")
    suspend fun updateReadProgress(docId: Long, progressPct: Int, timestampMs: Long)

    @Delete
    suspend fun deleteDoc(doc: KnowledgeDocEntity)

    @Query("DELETE FROM knowledge_docs WHERE sourceKind = 'ARCHITECTURE'")
    suspend fun deleteArchitectureDocs()

    @Query("SELECT sha256 FROM knowledge_docs WHERE sha256 IS NOT NULL AND sha256 != ''")
    suspend fun getAllDocSha256s(): List<String>
}

@Dao
interface PinDao {
    @Query("SELECT * FROM field_pins ORDER BY createdAtMs DESC")
    fun observePins(): Flow<List<FieldPinEntity>>

    @Query("SELECT * FROM field_pins ORDER BY createdAtMs DESC")
    suspend fun getAllPins(): List<FieldPinEntity>

    @Query("SELECT COUNT(*) FROM field_pins")
    suspend fun countPins(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPin(pin: FieldPinEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPins(pins: List<FieldPinEntity>)

    @Delete
    suspend fun deletePin(pin: FieldPinEntity)

    @Query(
        """DELETE FROM field_pins WHERE 
        (name = 'Ridge Basecamp' AND notes = 'Sheltered tree line camp; reliable morning radio window.') OR
        (name = 'Cold Spring Creek' AND notes = 'Year-round snowmelt feed. Filter + boil 1–3 min above 2,000 m.') OR
        (name = 'Timberline Cache' AND notes = 'Dry container 20 m north of cairn marker.') OR
        (name = 'Ranger Aid Post' AND notes = 'Seasonal station with trauma kit and heli LZ clearing.')"""
    )
    suspend fun deleteStarterPlaceholderPins()
}

@Dao
interface TrackDao {
    @Query("SELECT * FROM field_tracks ORDER BY finishedAtMs DESC")
    fun observeTracks(): Flow<List<FieldTrackEntity>>

    @Query("SELECT * FROM field_tracks ORDER BY finishedAtMs DESC")
    suspend fun getAllTracks(): List<FieldTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: FieldTrackEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracks(tracks: List<FieldTrackEntity>)

    @Delete
    suspend fun deleteTrack(track: FieldTrackEntity)
}

@Dao
interface PackDao {
    @Query("SELECT * FROM pack_entries ORDER BY minRamMb ASC, kind ASC")
    fun observePacks(): Flow<List<PackEntryEntity>>

    @Query("SELECT COUNT(*) FROM pack_entries")
    suspend fun countPacks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPacks(packs: List<PackEntryEntity>)

    @Update
    suspend fun updatePack(pack: PackEntryEntity)

    @Query("SELECT * FROM pack_entries")
    suspend fun getAllPacks(): List<PackEntryEntity>

    @Query("DELETE FROM pack_entries WHERE id = :id")
    suspend fun deletePackById(id: String)
}

@Dao
interface ChatSessionDao {
    @Query("SELECT * FROM chat_sessions ORDER BY updatedAtMs DESC")
    fun observeSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions ORDER BY updatedAtMs DESC")
    suspend fun getAllSessions(): List<ChatSessionEntity>

    @Query("SELECT * FROM chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): ChatSessionEntity?

    @Insert
    suspend fun insertSession(session: ChatSessionEntity): Long

    @Update
    suspend fun updateSession(session: ChatSessionEntity)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("DELETE FROM chat_sessions")
    suspend fun clearSessions()
}

@Dao
interface AskDao {
    @Query("SELECT * FROM ask_records ORDER BY createdAtMs DESC LIMIT 40")
    fun observeHistory(): Flow<List<AskRecordEntity>>

    @Query("SELECT * FROM ask_records WHERE sessionId = :sessionId ORDER BY createdAtMs DESC LIMIT 100")
    fun observeMessagesForSession(sessionId: Long): Flow<List<AskRecordEntity>>

    @Query("SELECT * FROM ask_records WHERE sessionId = :sessionId ORDER BY createdAtMs ASC")
    suspend fun getMessagesForSession(sessionId: Long): List<AskRecordEntity>

    @Query("SELECT * FROM ask_records ORDER BY createdAtMs ASC")
    suspend fun getAllAskRecords(): List<AskRecordEntity>

    @Query("SELECT COUNT(*) FROM ask_records WHERE sessionId = 0")
    suspend fun countLegacyMessages(): Int

    @Query("UPDATE ask_records SET sessionId = :newSessionId WHERE sessionId = 0")
    suspend fun assignLegacyMessagesToSession(newSessionId: Long)

    @Query("SELECT COUNT(*) FROM ask_records WHERE sessionId = :sessionId")
    suspend fun countMessagesForSession(sessionId: Long): Int

    @Query("SELECT * FROM ask_records WHERE sessionId = :sessionId ORDER BY createdAtMs ASC LIMIT 1")
    suspend fun getFirstMessageForSession(sessionId: Long): AskRecordEntity?

    @Query("SELECT * FROM ask_records WHERE sessionId = :sessionId ORDER BY createdAtMs DESC LIMIT 1")
    suspend fun getLatestMessageForSession(sessionId: Long): AskRecordEntity?

    @Insert
    suspend fun insertRecord(record: AskRecordEntity): Long

    @Query("DELETE FROM ask_records WHERE sessionId = :sessionId")
    suspend fun deleteMessagesForSession(sessionId: Long)

    @Query("DELETE FROM ask_records")
    suspend fun clearHistory()
}

@Dao
interface RoadmapDao {
    @Query("SELECT * FROM roadmap_tasks ORDER BY phaseIndex ASC, id ASC")
    fun observeTasks(): Flow<List<RoadmapTaskEntity>>

    @Query("SELECT COUNT(*) FROM roadmap_tasks")
    suspend fun countTasks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<RoadmapTaskEntity>)

    @Query("UPDATE roadmap_tasks SET isDone = :done WHERE id = :taskId")
    suspend fun setDone(taskId: String, done: Boolean)
}

@Dao
interface BenchmarkDao {
    @Query("SELECT * FROM benchmark_results ORDER BY ranAtMs DESC LIMIT 20")
    fun observeResults(): Flow<List<BenchmarkResultEntity>>

    @Insert
    suspend fun insertResults(results: List<BenchmarkResultEntity>)

    @Query("DELETE FROM benchmark_results")
    suspend fun clearResults()
}

@Dao
interface HighlightDao {
    @Query("SELECT * FROM article_highlights ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<ArticleHighlightEntity>>

    @Query("SELECT * FROM article_highlights ORDER BY createdAtMs DESC")
    suspend fun getAllHighlights(): List<ArticleHighlightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHighlight(highlight: ArticleHighlightEntity): Long

    @Delete
    suspend fun deleteHighlight(highlight: ArticleHighlightEntity)
}

@Dao
interface ChunkVectorDao {
    @Query("SELECT COUNT(*) FROM chunk_vectors WHERE modelPackId = :modelPackId")
    fun observeVectorCountForModel(modelPackId: String): Flow<Int>

    @Query("SELECT * FROM chunk_vectors WHERE modelPackId = :modelPackId")
    suspend fun getVectorsForModel(modelPackId: String): List<ChunkVectorEntity>

    @Query("SELECT chunkId FROM chunk_vectors WHERE modelPackId = :modelPackId")
    suspend fun getEmbeddedChunkIdsForModel(modelPackId: String): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVectors(vectors: List<ChunkVectorEntity>)

    @Query("DELETE FROM chunk_vectors WHERE modelPackId = :modelPackId")
    suspend fun deleteVectorsForModel(modelPackId: String)

    @Query("DELETE FROM chunk_vectors")
    suspend fun deleteAll()
}

@Dao
interface SitrepDao {
    @Query("SELECT * FROM field_sitreps ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<FieldSitrepEntity>>

    @Query("SELECT * FROM field_sitreps ORDER BY createdAtMs DESC")
    suspend fun getAll(): List<FieldSitrepEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sitrep: FieldSitrepEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sitreps: List<FieldSitrepEntity>)

    @Query("UPDATE field_sitreps SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Delete
    suspend fun delete(sitrep: FieldSitrepEntity)
}

@Dao
interface ChecklistDao {
    @Query("SELECT * FROM checklist_groups ORDER BY isBuiltIn DESC, createdAtMs ASC")
    fun observeGroups(): Flow<List<ChecklistGroupEntity>>

    @Query("SELECT * FROM checklist_items ORDER BY sortOrder ASC, id ASC")
    fun observeAllItems(): Flow<List<ChecklistItemEntity>>

    @Query("SELECT * FROM checklist_groups")
    suspend fun getAllGroups(): List<ChecklistGroupEntity>

    @Query("SELECT * FROM checklist_items")
    suspend fun getAllItems(): List<ChecklistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: ChecklistGroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ChecklistItemEntity>)

    @Query("UPDATE checklist_items SET isChecked = :checked WHERE id = :itemId")
    suspend fun setItemChecked(itemId: Long, checked: Boolean)

    @Query("UPDATE checklist_items SET isChecked = 0 WHERE groupId = :groupId")
    suspend fun resetGroup(groupId: Long)

    @Query("DELETE FROM checklist_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("DELETE FROM checklist_groups WHERE id = :groupId")
    suspend fun deleteGroupById(groupId: Long)
}


