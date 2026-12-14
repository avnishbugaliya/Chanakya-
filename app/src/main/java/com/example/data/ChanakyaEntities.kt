package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.PrimaryKey

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "rowid")
    val id: Long = 0L,
    val title: String,
    val content: String,
    val category: String, // "FACT", "OCR_NOTE", "CORRECTION", "JEE_NOTE", "PREFERENCE"
    val searchTags: String,
    val isSensitive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Fts4(contentEntity = MemoryEntity::class)
@Entity(tableName = "memories_fts")
data class MemoryFtsEntity(
    val title: String,
    val category: String,
    val searchTags: String
)

@Entity(tableName = "conversation_turns")
data class ConversationTurnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val role: String, // "USER", "CHANAKYA", "SYSTEM_PLAN"
    val message: String,
    val intentName: String = "",
    val confidence: Float = 0f,
    val verifiedOutcome: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val triggerPhrase: String,
    val stepsSummary: String,
    val isApproved: Boolean = true,
    val runCount: Int = 0,
    val lastRunAt: Long = 0L
)

@Entity(tableName = "study_sessions")
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subject: String, // "Physics", "Chemistry", "Mathematics", "Revision"
    val topic: String,
    val durationMinutes: Int,
    val completed: Boolean,
    val startedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "distraction_events")
data class DistractionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val category: String, // "REELS_SHORTS", "ADULT_FILTER", "APP_LIMIT"
    val packageName: String,
    val reason: String,
    val actionTaken: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val actionName: String,
    val target: String,
    val riskLevel: String,
    val verified: Boolean,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
)
