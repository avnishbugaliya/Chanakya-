package com.example.data

import com.example.core.security.KeystoreCryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.sqrt

data class DecryptedMemory(
    val id: Long,
    val title: String,
    val content: String,
    val category: String,
    val searchTags: String,
    val isSensitive: Boolean,
    val createdAt: Long,
    val relevanceScore: Double = 0.0
)

class MemoryRepository(
    private val dao: ChanakyaDao,
    private val crypto: KeystoreCryptoManager
) {
    val allMemories: Flow<List<DecryptedMemory>> = dao.observeAllMemories().map { list ->
        list.map { decryptEntity(it) }
    }

    val conversationTurns: Flow<List<ConversationTurnEntity>> = dao.observeConversationTurns()
    val routines: Flow<List<RoutineEntity>> = dao.observeRoutines()
    val studySessions: Flow<List<StudySessionEntity>> = dao.observeStudySessions()
    val distractionEvents: Flow<List<DistractionEventEntity>> = dao.observeDistractionEvents()
    val auditLogs: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()

    suspend fun saveMemory(
        title: String,
        content: String,
        category: String,
        tags: String = "",
        isSensitive: Boolean = false
    ): Long {
        val storedContent = if (isSensitive) crypto.encrypt(content) else content
        val normalizedTags = (tags.ifBlank { "$title $category" }).trim()
        return dao.insertMemory(
            MemoryEntity(
                title = title.trim(),
                content = storedContent,
                category = category,
                searchTags = normalizedTags,
                isSensitive = isSensitive
            )
        )
    }

    suspend fun deleteMemory(id: Long) = dao.deleteMemoryById(id)

    /**
     * Combines Room FTS4 prefix matching with character/token cosine semantic similarity
     * so Hinglish queries retrieve relevant Hindi/English OCR notes & memories even without exact matches.
     */
    suspend fun semanticSearch(query: String, limit: Int = 8): List<DecryptedMemory> {
        val cleanTerms = query.lowercase()
            .replace(Regex("[^a-z0-9\\u0900-\\u097f\\s]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }

        if (cleanTerms.isEmpty()) {
            return dao.getAllMemoriesOnce().take(limit).map { decryptEntity(it) }
        }

        val ftsCandidates = try {
            val ftsQuery = cleanTerms.joinToString(" OR ") { "${it}*" }
            dao.searchMemoriesFts(ftsQuery)
        } catch (_: Throwable) {
            emptyList()
        }

        val all = dao.getAllMemoriesOnce()
        val queryVec = toTokenVector(cleanTerms.joinToString(" "))
        val ftsIds = ftsCandidates.map { it.id }.toSet()

        return all.map { entity ->
            val decrypted = decryptEntity(entity)
            val docText = "${decrypted.title} ${decrypted.category} ${decrypted.searchTags} " +
                if (!decrypted.isSensitive) decrypted.content else ""
            val cosine = cosineSimilarity(queryVec, toTokenVector(docText))
            val ftsBoost = if (entity.id in ftsIds) 0.35 else 0.0
            decrypted.copy(relevanceScore = (cosine + ftsBoost).coerceAtMost(1.0))
        }
            .filter { it.relevanceScore > 0.08 }
            .sortedByDescending { it.relevanceScore }
            .take(limit)
    }

    suspend fun appendTurn(
        role: String,
        message: String,
        intentName: String = "",
        confidence: Float = 0f,
        verifiedOutcome: String = ""
    ) {
        dao.insertTurn(
            ConversationTurnEntity(
                role = role,
                message = message,
                intentName = intentName,
                confidence = confidence,
                verifiedOutcome = verifiedOutcome
            )
        )
    }

    suspend fun clearConversation() = dao.clearConversation()

    suspend fun logAudit(action: String, target: String, riskLevel: String, verified: Boolean, detail: String) {
        dao.insertAuditLog(
            AuditLogEntity(
                actionName = action,
                target = target,
                riskLevel = riskLevel,
                verified = verified,
                detail = detail
            )
        )
    }

    suspend fun logStudySession(subject: String, topic: String, durationMinutes: Int, completed: Boolean) {
        dao.insertStudySession(
            StudySessionEntity(
                subject = subject,
                topic = topic,
                durationMinutes = durationMinutes,
                completed = completed
            )
        )
    }

    suspend fun logDistraction(category: String, packageName: String, reason: String, actionTaken: String) {
        dao.insertDistractionEvent(
            DistractionEventEntity(
                category = category,
                packageName = packageName,
                reason = reason,
                actionTaken = actionTaken
            )
        )
    }

    suspend fun saveRoutine(name: String, triggerPhrase: String, stepsSummary: String) {
        dao.insertRoutine(RoutineEntity(name = name, triggerPhrase = triggerPhrase, stepsSummary = stepsSummary))
    }

    suspend fun markRoutineRun(id: Long) = dao.markRoutineExecuted(id)
    suspend fun deleteRoutine(id: Long) = dao.deleteRoutine(id)

    private fun decryptEntity(entity: MemoryEntity): DecryptedMemory {
        val plain = if (entity.isSensitive) {
            runCatching { crypto.decrypt(entity.content) }.getOrDefault("[Locked Keystore Payload]")
        } else {
            entity.content
        }
        return DecryptedMemory(
            id = entity.id,
            title = entity.title,
            content = plain,
            category = entity.category,
            searchTags = entity.searchTags,
            isSensitive = entity.isSensitive,
            createdAt = entity.createdAt
        )
    }

    private fun toTokenVector(text: String): Map<String, Double> {
        val counts = HashMap<String, Double>()
        val words = text.lowercase()
            .replace(Regex("[^a-z0-9\\u0900-\\u097f\\s]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        for (w in words) {
            counts[w] = (counts[w] ?: 0.0) + 1.0
            if (w.length >= 3) {
                for (i in 0..w.length - 3) {
                    val tri = w.substring(i, i + 3)
                    counts[tri] = (counts[tri] ?: 0.0) + 0.45
                }
            }
        }
        return counts
    }

    private fun cosineSimilarity(a: Map<String, Double>, b: Map<String, Double>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for ((k, v) in a) {
            magA += v * v
            b[k]?.let { dot += v * it }
        }
        for (v in b.values) magB += v * v
        if (magA == 0.0 || magB == 0.0) return 0.0
        return dot / (sqrt(magA) * sqrt(magB))
    }
}
