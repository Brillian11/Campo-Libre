package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        KnowledgeDocEntity::class,
        DocumentChunkEntity::class,
        FieldPinEntity::class,
        FieldTrackEntity::class,
        PackEntryEntity::class,
        ChatSessionEntity::class,
        AskRecordEntity::class,
        RoadmapTaskEntity::class,
        BenchmarkResultEntity::class,
        ArticleHighlightEntity::class,
        ChunkVectorEntity::class,
        FieldSitrepEntity::class,
        ChecklistGroupEntity::class,
        ChecklistItemEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class NomadDatabase : RoomDatabase() {
    abstract fun knowledgeDao(): KnowledgeDao
    abstract fun pinDao(): PinDao
    abstract fun trackDao(): TrackDao
    abstract fun packDao(): PackDao
    abstract fun chatSessionDao(): ChatSessionDao
    abstract fun askDao(): AskDao
    abstract fun roadmapDao(): RoadmapDao
    abstract fun benchmarkDao(): BenchmarkDao
    abstract fun highlightDao(): HighlightDao
    abstract fun chunkVectorDao(): ChunkVectorDao
    abstract fun sitrepDao(): SitrepDao
    abstract fun checklistDao(): ChecklistDao

    companion object {
        @Volatile
        private var instance: NomadDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE knowledge_docs ADD COLUMN readProgressPct INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE knowledge_docs ADD COLUMN lastReadAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS article_highlights (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        documentId INTEGER NOT NULL,
                        docTitle TEXT NOT NULL,
                        heading TEXT NOT NULL,
                        excerpt TEXT NOT NULL,
                        note TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        FOREIGN KEY(documentId) REFERENCES knowledge_docs(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_article_highlights_documentId ON article_highlights(documentId)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pack_entries ADD COLUMN sourceKey TEXT")
                db.execSQL("ALTER TABLE pack_entries ADD COLUMN remoteVersion TEXT")
                db.execSQL("ALTER TABLE pack_entries ADD COLUMN remoteSizeBytes INTEGER")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        preview TEXT NOT NULL,
                        modelLabel TEXT NOT NULL,
                        messageCount INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE ask_records ADD COLUMN sessionId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ask_records ADD COLUMN userImagePath TEXT")
                db.execSQL("ALTER TABLE ask_records ADD COLUMN localImagesJson TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS field_tracks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        pointsJson TEXT NOT NULL,
                        pointCount INTEGER NOT NULL,
                        distanceKm REAL NOT NULL,
                        elevationGainM INTEGER NOT NULL,
                        durationSec INTEGER NOT NULL,
                        startedAtMs INTEGER NOT NULL,
                        finishedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE field_pins ADD COLUMN photoUrisJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE field_pins ADD COLUMN markerGlyph TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE field_pins ADD COLUMN markerColor TEXT NOT NULL DEFAULT '#E89D3C'")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chunk_vectors (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        chunkId INTEGER NOT NULL,
                        documentId INTEGER NOT NULL,
                        modelPackId TEXT NOT NULL,
                        dimensions INTEGER NOT NULL,
                        vectorBlob BLOB NOT NULL,
                        updatedAtMs INTEGER NOT NULL,
                        FOREIGN KEY(chunkId) REFERENCES doc_chunks(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_chunk_vectors_chunkId_modelPackId ON chunk_vectors(chunkId, modelPackId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_chunk_vectors_documentId ON chunk_vectors(documentId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_chunk_vectors_modelPackId ON chunk_vectors(modelPackId)"
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS field_sitreps (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        severity TEXT NOT NULL,
                        peopleAffected INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        mgrs TEXT NOT NULL,
                        elevationM INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        linkedPinId INTEGER,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS checklist_groups (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        key TEXT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        isBuiltIn INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS checklist_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        groupId INTEGER NOT NULL,
                        label TEXT NOT NULL,
                        isChecked INTEGER NOT NULL,
                        isCritical INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        FOREIGN KEY(groupId) REFERENCES checklist_groups(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_checklist_items_groupId ON checklist_items(groupId)"
                )
            }
        }

        fun getInstance(context: Context): NomadDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NomadDatabase::class.java,
                    "nomad_field_vault.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .build()
                    .also { instance = it }
            }
        }
    }
}

