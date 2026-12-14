package com.example.nlu

enum class IntentCategory(
    val displayName: String,
    val defaultRiskLevel: ActionRisk
) {
    OPEN_APP("Launch Application", ActionRisk.LOW),
    MEDIA_CONTROL("Media Playback Control", ActionRisk.LOW),
    VOLUME_CONTROL("Volume Adjustment", ActionRisk.LOW),
    DEVICE_SETTING("Device Settings & Connectivity", ActionRisk.LOW),
    ALARM_TIMER("Alarm, Timer & Reminder", ActionRisk.LOW),
    WEB_OR_APP_SEARCH("Search Apps & Browser", ActionRisk.LOW),
    CALL_CONTACT("Contact Lookup & Call", ActionRisk.CONFIRM_REQUIRED),
    DRAFT_MESSAGE("Draft Message", ActionRisk.CONFIRM_REQUIRED),
    SCREEN_READ("Read Visible Screen Content", ActionRisk.LOW),
    UI_INTERACT("Accessibility Tap / Scroll / Navigate", ActionRisk.MEDIUM),
    MANAGE_FILES("Authorized Local File Manager", ActionRisk.LOW),
    APP_UNINSTALL("App Settings / Uninstall Flow", ActionRisk.CONFIRM_REQUIRED),
    TERMUX_WORKFLOW("Termux Developer Workflow", ActionRisk.CONFIRM_REQUIRED),
    MEMORY_SAVE("Save Long-Term Memory", ActionRisk.LOW),
    MEMORY_RECALL("Semantic Memory Search & Recall", ActionRisk.LOW),
    JEE_FOCUS_START("Start JEE Study & Focus Shield", ActionRisk.LOW),
    JEE_FOCUS_STOP("End Focus Session & Show Summary", ActionRisk.LOW),
    JEE_REPORT("JEE Study Progress Report", ActionRisk.LOW),
    ROUTINE_RUN("Execute Saved Routine", ActionRisk.LOW),
    CANCEL_ABORT("Cancel / Stop Active Operation", ActionRisk.LOW),
    CONVERSATIONAL_QUERY("Conversational / Knowledge Query", ActionRisk.LOW),
    AMBIGUOUS_OR_UNKNOWN("Clarification Needed", ActionRisk.LOW)
}

enum class ActionRisk {
    LOW,
    MEDIUM,
    CONFIRM_REQUIRED
}

data class WorkingMemoryContext(
    val lastIntent: IntentCategory? = null,
    val lastTargetApp: String? = null,
    val lastVolumeDirection: String? = null,
    val lastSubject: String? = null,
    val lastContactName: String? = null,
    val lastSearchQuery: String? = null,
    val sessionActiveUntilMs: Long = 0L,
    val activeWakeWordDetected: Boolean = false
)

data class ActionStep(
    val stepIndex: Int,
    val intent: IntentCategory,
    val description: String,
    val slots: Map<String, String>,
    val risk: ActionRisk
)

data class NluAnalysisResult(
    val rawUtterance: String,
    val normalizedUtterance: String,
    val primaryIntent: IntentCategory,
    val confidence: Double,
    val slots: Map<String, String>,
    val planSteps: List<ActionStep>,
    val requiresConfirmation: Boolean,
    val ambiguityCandidates: List<Pair<IntentCategory, Double>>,
    val resolvedFromContext: Boolean,
    val rationale: String
)
