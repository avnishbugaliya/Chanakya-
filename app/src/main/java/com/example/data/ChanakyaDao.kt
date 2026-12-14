package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChanakyaDao {

    @Query("SELECT * FROM memories ORDER BY createdAt DESC")
    fun observeAllMemories(): Flow<List<MemoryEntity>>

    @Query(
        """
        SELECT memories.* FROM memories
        JOIN memories_fts ON memories.rowid = memories_fts.rowid
        WHERE memories_fts MATCH :ftsQuery
        ORDER BY memories.createdAt DESC
        """
    )
    suspend fun searchMemoriesFts(ftsQuery: String): List<MemoryEntity>

    @Query("SELECT * FROM memories ORDER BY createdAt DESC")
    suspend fun getAllMemoriesOnce(): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity): Long

    @Query("DELETE FROM memories WHERE rowid = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("SELECT * FROM conversation_turns ORDER BY timestamp ASC LIMIT 120")
    fun observeConversationTurns(): Flow<List<ConversationTurnEntity>>

    @Insert
    suspend fun insertTurn(turn: ConversationTurnEntity): Long

    @Query("DELETE FROM conversation_turns")
    suspend fun clearConversation()

    @Query("SELECT * FROM routines ORDER BY runCount DESC, id ASC")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines")
    suspend fun getRoutinesOnce(): List<RoutineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(routine: RoutineEntity): Long

    @Query("UPDATE routines SET runCount = runCount + 1, lastRunAt = :timestamp WHERE id = :id")
    suspend fun markRoutineExecuted(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutine(id: Long)

    @Query("SELECT * FROM study_sessions ORDER BY startedAt DESC")
    fun observeStudySessions(): Flow<List<StudySessionEntity>>

    @Insert
    suspend fun insertStudySession(session: StudySessionEntity): Long

    @Query("SELECT * FROM distraction_events ORDER BY timestamp DESC LIMIT 100")
    fun observeDistractionEvents(): Flow<List<DistractionEventEntity>>

    @Insert
    suspend fun insertDistractionEvent(event: DistractionEventEntity): Long

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insertAuditLog(log: AuditLogEntity): Long
}
