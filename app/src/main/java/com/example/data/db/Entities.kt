package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "knowledge_docs")
data class KnowledgeDocEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val sourceKind: String, // "FIELD_GUIDE", "USER_IMPORT", "USER_PDF", "USER_EPUB"
    val license: String,
    val fileUri: String? = null,
    val byteSize: Long = 0,
    val sha256: String? = null,
    val isBookmarked: Boolean = false,
    val readProgressPct: Int = 0,
    val lastReadAtMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "doc_chunks",
    foreignKeys = [
        ForeignKey(
            entity = KnowledgeDocEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("documentId")]
)
data class DocumentChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val chunkIndex: Int,
    val heading: String,
    val content: String,
    val tokenCount: Int
)

@Entity(tableName = "field_pins")
data class FieldPinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String, // "WATER", "SHELTER", "MEDICAL", "CACHE", "BASECAMP"
    val latitude: Double,
    val longitude: Double,
    val elevationM: Int = 0,
    val notes: String = "",
    val photoUrisJson: String = "[]",
    val markerGlyph: String = "",
    val markerColor: String = "#E89D3C",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "field_tracks")
data class FieldTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val pointsJson: String, // JSON array of TrackPoint
    val pointCount: Int = 0,
    val distanceKm: Double = 0.0,
    val elevationGainM: Int = 0,
    val durationSec: Long = 0L,
    val startedAtMs: Long = System.currentTimeMillis(),
    val finishedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "pack_entries")
data class PackEntryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String, // "LLM", "EMBED", "ZIM", "PMTILES"
    val sizeMb: Int,
    val minRamMb: Int,
    val license: String,
    val licenseWarning: Boolean = false,
    val recommendedTier: String, // "4GB", "8GB"
    val summary: String,
    val expectedExtension: String, // "gguf", "zim", "pmtiles"
    val localFilePath: String? = null,
    val localSha256: String? = null,
    val headerValid: Boolean? = null,
    val importedAtMs: Long? = null,
    val sourceKey: String? = null,
    val remoteVersion: String? = null,
    val remoteSizeBytes: Long? = null
)

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val preview: String = "",
    val modelLabel: String = "",
    val messageCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "ask_records")
data class AskRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val responseSummary: String,
    val citationsJson: String, // Lightweight pipe-delimited serialized citations
    val retrievalMs: Long,
    val chunksScanned: Int,
    val engineUsed: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val sessionId: Long = 0L,
    val userImagePath: String? = null,
    val localImagesJson: String = ""
)

@Entity(tableName = "roadmap_tasks")
data class RoadmapTaskEntity(
    @PrimaryKey val id: String,
    val phaseIndex: Int,
    val phaseTitle: String,
    val taskTitle: String,
    val exitCriteria: String,
    val isDone: Boolean = false
)

@Entity(tableName = "benchmark_results")
data class BenchmarkResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val metricValue: String,
    val detail: String,
    val deviceTier: String,
    val ranAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "article_highlights",
    foreignKeys = [
        ForeignKey(
            entity = KnowledgeDocEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("documentId")]
)
data class ArticleHighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val docTitle: String,
    val heading: String,
    val excerpt: String,
    val note: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chunk_vectors",
    foreignKeys = [
        ForeignKey(
            entity = DocumentChunkEntity::class,
            parentColumns = ["id"],
            childColumns = ["chunkId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["chunkId", "modelPackId"], unique = true),
        Index(value = ["documentId"]),
        Index(value = ["modelPackId"])
    ]
)
data class ChunkVectorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chunkId: Long,
    val documentId: Long,
    val modelPackId: String,
    val dimensions: Int,
    val vectorBlob: ByteArray,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ChunkVectorEntity) return false
        return id == other.id &&
            chunkId == other.chunkId &&
            documentId == other.documentId &&
            modelPackId == other.modelPackId &&
            dimensions == other.dimensions &&
            vectorBlob.contentEquals(other.vectorBlob)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + chunkId.hashCode()
        result = 31 * result + documentId.hashCode()
        result = 31 * result + modelPackId.hashCode()
        result = 31 * result + dimensions
        result = 31 * result + vectorBlob.contentHashCode()
        return result
    }
}

@Entity(tableName = "field_sitreps")
data class FieldSitrepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String, // "SAR", "MEDICAL", "HAZARD", "INFRASTRUCTURE", "SHELTER", "SUPPLY"
    val severity: String, // "LOW", "MODERATE", "HIGH", "CRITICAL"
    val peopleAffected: Int = 0,
    val status: String = "OPEN", // "OPEN", "ASSISTED", "RESOLVED"
    val latitude: Double,
    val longitude: Double,
    val mgrs: String = "",
    val elevationM: Int = 0,
    val notes: String = "",
    val linkedPinId: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "checklist_groups")
data class ChecklistGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val key: String, // stable seed key or custom uuid
    val title: String,
    val category: String, // "EMERGENCY", "SAR", "TRAVEL", "CAMP", "CUSTOM"
    val isBuiltIn: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "checklist_items",
    foreignKeys = [
        ForeignKey(
            entity = ChecklistGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("groupId")]
)
data class ChecklistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val label: String,
    val isChecked: Boolean = false,
    val isCritical: Boolean = false,
    val sortOrder: Int = 0
)


