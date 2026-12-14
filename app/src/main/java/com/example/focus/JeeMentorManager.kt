package com.example.focus

import com.example.data.StudySessionEntity

data class JeeDailySummary(
    val totalMinutesToday: Int,
    val completedSessionsCount: Int,
    val subjectBreakdown: Map<String, Int>,
    val weakAreaSuggestion: String
)

object JeeMentorContent {
    val subjects = listOf("Physics", "Chemistry", "Mathematics", "Revision")

    val krishnaQuotes = listOf(
        "Karmanye vadhikaraste ma phaleshu kadachana — focus deeply on this 45-minute problem set without worrying about rank anxiety.",
        "Uddhared atmanatmanam — discipline your attention right now; every solved PYQ builds unstoppable clarity.",
        "Yogastha kuru karmani — steady mind, zero Reels, pure conceptual mastery. Chanakya Shield is guarding your focus."
    )

    val hinglishMotivationalPrompts = listOf(
        "Boss, sirf 25 minute ka deep focus block—ek concept solid karo, baaki distraction Chanakya sambhal lega.",
        "Abhi phone side mein nahi, sirf JEE target par dhyan do. Electrostats aur Calculus ke 10 PYQs lagao!",
        "Har minute jo Reels se bachaoge, woh aapke JEE percentile mein seedha add hoga."
    )

    fun summarizeSessions(sessions: List<StudySessionEntity>, nowMs: Long = System.currentTimeMillis()): JeeDailySummary {
        val dayWindowMs = 24L * 60L * 60L * 1000L
        val recent = sessions.filter { nowMs - it.startedAt <= dayWindowMs && it.completed }
        val total = recent.sumOf { it.durationMinutes }
        val bySubject = recent.groupBy { it.subject }.mapValues { (_, list) -> list.sumOf { it.durationMinutes } }

        val minSubject = subjects.take(3).minByOrNull { bySubject[it] ?: 0 } ?: "Physics"
        val suggestion = if (total == 0) {
            "Start with a 45m $minSubject sprint + active recall."
        } else {
            "$minSubject has the lowest logged time today (${bySubject[minSubject] ?: 0}m) — schedule next sprint on $minSubject."
        }

        return JeeDailySummary(
            totalMinutesToday = total,
            completedSessionsCount = recent.size,
            subjectBreakdown = bySubject,
            weakAreaSuggestion = suggestion
        )
    }
}
