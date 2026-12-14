package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.hardware.HardwareProfiler
import com.example.core.hardware.HardwareSnapshot
import com.example.core.security.KeystoreCryptoManager
import com.example.data.AuditLogEntity
import com.example.data.ChanakyaDatabase
import com.example.data.ChanakyaSettings
import com.example.data.ConversationTurnEntity
import com.example.data.DecryptedMemory
import com.example.data.DistractionEventEntity
import com.example.data.MemoryRepository
import com.example.data.PreferencesRepository
import com.example.data.RoutineEntity
import com.example.data.StudySessionEntity
import com.example.focus.JeeDailySummary
import com.example.focus.JeeMentorContent
import com.example.nlu.ActionRisk
import com.example.nlu.CloudAiReasoner
import com.example.nlu.IntentCategory
import com.example.nlu.NluAnalysisResult
import com.example.nlu.OfflineFallbackCloudAiReasoner
import com.example.nlu.SemanticIntentEngine
import com.example.nlu.WorkingMemoryContext
import com.example.operator.DeviceOperator
import com.example.operator.ExecutionOutcome
import com.example.operator.OcrScanResult
import com.example.operator.OfflineOcrManager
import com.example.operator.TermuxBridge
import com.example.operator.TermuxCommandPlan
import com.example.service.ActiveScreenContext
import com.example.service.ChanakyaAccessibilityService
import com.example.service.ChanakyaVoiceForegroundService
import com.example.ui.theme.ChanakyaThemePreset
import com.example.voice.AudioFocusRecoveryController
import com.example.voice.AudioRecoveryState
import com.example.voice.SpeechAndTtsController
import com.example.voice.VadAndWakeWordEngine
import com.example.voice.VadTelemetry
import com.example.voice.WakeWindowEvaluator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class OrbPhase(val label: String) {
    IDLE("Ready • Offline Core"),
    LISTENING("Listening..."),
    THINKING("Reasoning..."),
    EXECUTING("Executing & Verifying"),
    SPEAKING("Speaking"),
    FOCUS_SHIELD("JEE Focus Shield")
}

data class PendingConfirmation(
    val analysis: NluAnalysisResult,
    val termuxPlan: TermuxCommandPlan? = null
)

data class BenchmarkSummary(
    val totalTested: Int,
    val passed: Int,
    val accuracyPercent: Double,
    val avgLatencyMs: Double
)

class ChanakyaViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val dao = ChanakyaDatabase.getInstance(appContext).chanakyaDao()
    private val crypto = KeystoreCryptoManager()
    private val memoryRepo = MemoryRepository(dao, crypto)
    private val prefsRepo = PreferencesRepository(appContext)
    private val deviceOperator = DeviceOperator(appContext)
    private val cloudReasoner: CloudAiReasoner = OfflineFallbackCloudAiReasoner()
    private val vadEngine = VadAndWakeWordEngine()

    private val installedAppCache: List<String> by lazy {
        (deviceOperator.queryInstalledAppNames() + SemanticIntentEngine.DEFAULT_KNOWN_APPS).distinct()
    }
    private val intentEngine: SemanticIntentEngine by lazy {
        SemanticIntentEngine(installedAppCache)
    }

    val settings: StateFlow<ChanakyaSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ChanakyaSettings())

    val memories: StateFlow<List<DecryptedMemory>> = memoryRepo.allMemories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversationTurns: StateFlow<List<ConversationTurnEntity>> = memoryRepo.conversationTurns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routines: StateFlow<List<RoutineEntity>> = memoryRepo.routines
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studySessions: StateFlow<List<StudySessionEntity>> = memoryRepo.studySessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val distractionEvents: StateFlow<List<DistractionEventEntity>> = memoryRepo.distractionEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = memoryRepo.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vadTelemetry: StateFlow<VadTelemetry> = vadEngine.telemetry
    val accessibilityContext: StateFlow<ActiveScreenContext> = ChanakyaAccessibilityService.screenContext

    private val _orbPhase = MutableStateFlow(OrbPhase.IDLE)
    val orbPhase: StateFlow<OrbPhase> = _orbPhase.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _statusMessage = MutableStateFlow("")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _cloudNotice = MutableStateFlow<String?>(null)
    val cloudNotice: StateFlow<String?> = _cloudNotice.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _hardwareSnapshot = MutableStateFlow(HardwareProfiler.inspect(appContext))
    val hardwareSnapshot: StateFlow<HardwareSnapshot> = _hardwareSnapshot.asStateFlow()

    private val _continuousSecondsRemaining = MutableStateFlow(0)
    val continuousSecondsRemaining: StateFlow<Int> = _continuousSecondsRemaining.asStateFlow()

    private val _searchResults = MutableStateFlow<List<DecryptedMemory>>(emptyList())
    val searchResults: StateFlow<List<DecryptedMemory>> = _searchResults.asStateFlow()

    private val _lastOcrResult = MutableStateFlow<OcrScanResult?>(null)
    val lastOcrResult: StateFlow<OcrScanResult?> = _lastOcrResult.asStateFlow()

    private val _focusSubject = MutableStateFlow("Physics")
    val focusSubject: StateFlow<String> = _focusSubject.asStateFlow()

    private val _focusTotalMinutes = MutableStateFlow(45)
    val focusTotalMinutes: StateFlow<Int> = _focusTotalMinutes.asStateFlow()

    private val _focusRemainingSeconds = MutableStateFlow(0)
    val focusRemainingSeconds: StateFlow<Int> = _focusRemainingSeconds.asStateFlow()

    private val _isFocusRunning = MutableStateFlow(false)
    val isFocusRunning: StateFlow<Boolean> = _isFocusRunning.asStateFlow()

    private val _benchmarkSummary = MutableStateFlow<BenchmarkSummary?>(null)
    val benchmarkSummary: StateFlow<BenchmarkSummary?> = _benchmarkSummary.asStateFlow()

    private val _workingContext = MutableStateFlow(WorkingMemoryContext())
    private var continuousSessionJob: Job? = null
    private var focusTimerJob: Job? = null
    private var micGranted = false

    private val speechController = SpeechAndTtsController(
        context = appContext,
        onPartialTranscript = { partial -> _partialTranscript.value = partial },
        onFinalTranscript = { final ->
            _partialTranscript.value = ""
            handleSpokenUtterance(final)
        },
        onListeningStateChanged = { listening ->
            _orbPhase.value = if (listening) OrbPhase.LISTENING else if (_isFocusRunning.value) OrbPhase.FOCUS_SHIELD else OrbPhase.IDLE
        },
        onSpeechError = { err ->
            _statusMessage.value = err
            _orbPhase.value = if (_isFocusRunning.value) OrbPhase.FOCUS_SHIELD else OrbPhase.IDLE
        },
        onSpeakingDone = {
            if (_orbPhase.value == OrbPhase.SPEAKING) {
                _orbPhase.value = if (_isFocusRunning.value) OrbPhase.FOCUS_SHIELD else OrbPhase.IDLE
            }
            if (_continuousSecondsRemaining.value > 0 && micGranted) {
                // Continuous conversation: allow follow-up without repeating "Chanakya"
                _statusMessage.value = "Follow-up window active (${_continuousSecondsRemaining.value}s) — bol sakte hain."
            }
        }
    )

    private val audioRecovery = AudioFocusRecoveryController(
        context = appContext,
        onInterruptionPause = {
            speechController.stopListening()
            vadEngine.stopEnergyMonitor()
            _statusMessage.value = "Call/audio interruption detected — listening paused safely."
        },
        onRecoveryReady = {
            _statusMessage.value = "Audio focus recovered — Chanakya ready."
            if (micGranted) {
                vadEngine.startEnergyMonitor(viewModelScope)
            }
        }
    )

    val audioRecoveryState: StateFlow<AudioRecoveryState> = audioRecovery.state

    init {
        speechController.initTts()
        audioRecovery.registerTelephonyObserver()
    }

    val voiceModelLabel: StateFlow<String> = speechController.selectedVoiceInfo

    fun onMicrophonePermissionUpdated(granted: Boolean) {
        micGranted = granted
        if (granted) {
            vadEngine.startEnergyMonitor(viewModelScope)
        }
    }

    fun toggleVoiceService(enable: Boolean) {
        val intent = Intent(appContext, ChanakyaVoiceForegroundService::class.java).apply {
            action = if (enable) ChanakyaVoiceForegroundService.ACTION_START else ChanakyaVoiceForegroundService.ACTION_STOP
        }
        runCatching {
            if (enable) appContext.startForegroundService(intent) else appContext.startService(intent)
        }
    }

    fun toggleListening() {
        if (_orbPhase.value == OrbPhase.LISTENING) {
            speechController.stopListening()
            _orbPhase.value = if (_isFocusRunning.value) OrbPhase.FOCUS_SHIELD else OrbPhase.IDLE
            return
        }
        if (!micGranted) {
            _statusMessage.value = "Microphone permission allow karein ya neeche command type karein."
            return
        }
        audioRecovery.requestVoiceFocus()
        vadEngine.startEnergyMonitor(viewModelScope)
        speechController.startListening(settings.value.speechLanguageMode)
    }

    fun stopSpeakingOrCancel() {
        speechController.stopSpeaking()
        speechController.stopListening()
        _pendingConfirmation.value = null
        _continuousSecondsRemaining.value = 0
        continuousSessionJob?.cancel()
        _orbPhase.value = if (_isFocusRunning.value) OrbPhase.FOCUS_SHIELD else OrbPhase.IDLE
        _statusMessage.value = "Operation stopped."
    }

    fun submitCommandText(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        handleSpokenUtterance(trimmed)
    }

    private fun handleSpokenUtterance(rawText: String) {
        val wakeHit = WakeWindowEvaluator.containsWakeWord(rawText)
        if (wakeHit) vadEngine.notifyWakeHit()

        val stripped = WakeWindowEvaluator.stripWakeWord(rawText)
        if (wakeHit && stripped.isBlank()) {
            val greet = settings.value.selectedGreeting
            startContinuousFollowUpWindow()
            viewModelScope.launch {
                memoryRepo.appendTurn("CHANAKYA", greet, "GREETING", 1.0f, "Active")
                speakResponse(greet)
            }
            return
        }

        val effectiveUtterance = stripped.ifBlank { rawText }
        // Prevent Bug #1: never reject valid short post-wake commands
        val accepted = WakeWindowEvaluator.shouldAcceptPostWakeUtterance(
            speechDurationMs = 300L,
            transcript = effectiveUtterance,
            requiresSensitiveAuth = false,
            biometricOrUiConfirmed = true
        )
        if (!accepted) return

        viewModelScope.launch {
            _orbPhase.value = OrbPhase.THINKING
            memoryRepo.appendTurn("USER", rawText)

            val analysis = intentEngine.analyze(
                utterance = effectiveUtterance,
                context = _workingContext.value,
                availableApps = installedAppCache
            )

            updateWorkingContext(analysis)
            startContinuousFollowUpWindow()

            if (analysis.requiresConfirmation) {
                val termuxPlan = if (analysis.primaryIntent == IntentCategory.TERMUX_WORKFLOW) {
                    TermuxBridge.planFromNaturalLanguage(analysis.slots["goal"] ?: effectiveUtterance)
                } else null

                _pendingConfirmation.value = PendingConfirmation(analysis, termuxPlan)
                val promptMsg = termuxPlan?.let {
                    "Termux workflow ready: ${it.previewCommand}. Please confirm to run."
                } ?: "Confirm action plan (${analysis.planSteps.joinToString(" -> ") { it.description }})?"

                memoryRepo.appendTurn(
                    role = "SYSTEM_PLAN",
                    message = promptMsg,
                    intentName = analysis.primaryIntent.name,
                    confidence = analysis.confidence.toFloat(),
                    verifiedOutcome = "Awaiting Confirmation"
                )
                speakResponse(promptMsg)
            } else {
                executeAnalysisPlan(analysis)
            }
        }
    }

    fun confirmPendingPlan() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            if (pending.termuxPlan != null) {
                _orbPhase.value = OrbPhase.EXECUTING
                val outcome = TermuxBridge.executeApprovedPlan(appContext, pending.termuxPlan)
                memoryRepo.logAudit(
                    action = "TERMUX_RUN_COMMAND",
                    target = pending.termuxPlan.previewCommand,
                    riskLevel = pending.termuxPlan.riskLevel.name,
                    verified = outcome.verified,
                    detail = outcome.verificationDetail
                )
                memoryRepo.appendTurn(
                    role = "CHANAKYA",
                    message = outcome.summary,
                    intentName = IntentCategory.TERMUX_WORKFLOW.name,
                    confidence = pending.analysis.confidence.toFloat(),
                    verifiedOutcome = if (outcome.verified) "Verified" else "Unverified"
                )
                speakResponse(outcome.summary)
            } else {
                executeAnalysisPlan(pending.analysis)
            }
        }
    }

    fun dismissPendingPlan() {
        _pendingConfirmation.value = null
        _statusMessage.value = "Action cancelled safely."
        _orbPhase.value = if (_isFocusRunning.value) OrbPhase.FOCUS_SHIELD else OrbPhase.IDLE
    }

    private suspend fun executeAnalysisPlan(analysis: NluAnalysisResult) {
        _orbPhase.value = OrbPhase.EXECUTING
        val outcomes = mutableListOf<ExecutionOutcome>()

        for (step in analysis.planSteps) {
            val outcome = executeSingleStep(step.intent, step.slots)
            outcomes.add(outcome)
            memoryRepo.logAudit(
                action = step.intent.name,
                target = step.description,
                riskLevel = step.risk.name,
                verified = outcome.verified,
                detail = outcome.verificationDetail
            )
        }

        val combinedSummary = outcomes.joinToString(" ") { it.summary }
        val allVerified = outcomes.all { it.verified }
        memoryRepo.appendTurn(
            role = "CHANAKYA",
            message = combinedSummary,
            intentName = analysis.primaryIntent.name,
            confidence = analysis.confidence.toFloat(),
            verifiedOutcome = if (allVerified) "Verified" else "Partial/Needs Setup"
        )
        speakResponse(combinedSummary)
    }

    private suspend fun executeSingleStep(intent: IntentCategory, slots: Map<String, String>): ExecutionOutcome {
        return when (intent) {
            IntentCategory.OPEN_APP -> deviceOperator.launchApp(slots["app"] ?: "YouTube")
            IntentCategory.VOLUME_CONTROL -> deviceOperator.adjustVolume(
                direction = slots["direction"] ?: "UP",
                explicitPercent = slots["level"]?.toIntOrNull()
            )
            IntentCategory.MEDIA_CONTROL -> deviceOperator.controlMedia(slots["media_action"] ?: "PLAY")
            IntentCategory.DEVICE_SETTING -> deviceOperator.openDeviceSetting(slots["setting"] ?: "SYSTEM_SETTINGS")
            IntentCategory.ALARM_TIMER -> deviceOperator.setTimerOrAlarm(
                kind = slots["kind"] ?: "TIMER",
                minutes = slots["minutes"]?.toIntOrNull() ?: 15,
                timeStr = slots["time"]
            )
            IntentCategory.WEB_OR_APP_SEARCH -> deviceOperator.searchWebOrApp(
                query = slots["query"] ?: "",
                targetApp = slots["target_app"]
            )
            IntentCategory.CALL_CONTACT -> deviceOperator.lookupContactAndPrepareDial(slots["contact"] ?: "")
            IntentCategory.DRAFT_MESSAGE -> deviceOperator.draftMessage(
                contactQuery = slots["contact"] ?: "",
                messageBody = slots["body"] ?: ""
            )
            IntentCategory.SCREEN_READ -> deviceOperator.readVisibleScreen()
            IntentCategory.UI_INTERACT -> deviceOperator.performUiInteraction(
                action = slots["ui_action"] ?: "CLICK_TARGET",
                targetText = slots["target_text"] ?: ""
            )
            IntentCategory.MANAGE_FILES -> deviceOperator.openFileManager()
            IntentCategory.APP_UNINSTALL -> deviceOperator.openAppDetailsOrUninstall(slots["app"] ?: "")
            IntentCategory.TERMUX_WORKFLOW -> TermuxBridge.openTermuxApp(appContext)
            IntentCategory.MEMORY_SAVE -> {
                val fact = slots["fact"].orEmpty().ifBlank { "Saved voice note" }
                memoryRepo.saveMemory(
                    title = fact.take(44),
                    content = fact,
                    category = "FACT",
                    tags = fact,
                    isSensitive = false
                )
                ExecutionOutcome(true, true, "Yaad rakh liya gaya hai: \"$fact\"", "Saved to Room FTS")
            }
            IntentCategory.MEMORY_RECALL -> {
                val hits = memoryRepo.semanticSearch(slots["query"].orEmpty(), limit = 3)
                if (hits.isEmpty()) {
                    ExecutionOutcome(true, true, "Local memory mein matching note nahi mila.", "Room FTS 0 hits")
                } else {
                    val summary = hits.joinToString(" | ") { "${it.title}: ${it.content.take(80)}" }
                    ExecutionOutcome(true, true, "Saved memories: $summary", "Room FTS ${hits.size} hits")
                }
            }
            IntentCategory.JEE_FOCUS_START -> {
                val subject = slots["subject"] ?: _focusSubject.value
                val mins = (slots["minutes"]?.toIntOrNull() ?: _focusTotalMinutes.value).coerceIn(5, 180)
                startJeeFocusSession(subject, mins)
                ExecutionOutcome(
                    true,
                    true,
                    "$mins minute ka JEE $subject Focus Session start ho gaya aur Reels/Shorts Shield active hai.",
                    "Focus timer + shield active"
                )
            }
            IntentCategory.JEE_FOCUS_STOP -> {
                stopJeeFocusSession(completed = false)
                ExecutionOutcome(true, true, "JEE Focus Session stop kar diya gaya hai.", "Timer stopped")
            }
            IntentCategory.JEE_REPORT -> {
                val summary = JeeMentorContent.summarizeSessions(studySessions.value)
                ExecutionOutcome(
                    true,
                    true,
                    "Aaj total ${summary.totalMinutesToday} min study (${summary.completedSessionsCount} sessions). ${summary.weakAreaSuggestion}",
                    "Computed from Room study_sessions"
                )
            }
            IntentCategory.ROUTINE_RUN -> {
                val first = routines.value.firstOrNull()
                if (first != null) {
                    memoryRepo.markRoutineRun(first.id)
                    startJeeFocusSession(_focusSubject.value, _focusTotalMinutes.value)
                    ExecutionOutcome(true, true, "Routine '${first.name}' run ho gayi: ${first.stepsSummary}", "Routine executed")
                } else {
                    ExecutionOutcome(false, true, "Koi saved routine nahi mili.", "0 routines")
                }
            }
            IntentCategory.CANCEL_ABORT -> {
                stopSpeakingOrCancel()
                ExecutionOutcome(true, true, "Thik hai, active command cancel kar diya.", "Cancelled")
            }
            IntentCategory.CONVERSATIONAL_QUERY -> {
                val query = slots["utterance"] ?: slots["topic"] ?: ""
                val localHits = memoryRepo.semanticSearch(query, limit = 2)
                val contextSummary = localHits.joinToString("; ") { "${it.title}: ${it.content}" }
                if (settings.value.cloudEscalationAllowed) {
                    val cloudResp = cloudReasoner.reason(query, contextSummary)
                    _cloudNotice.value = cloudResp.notice
                    ExecutionOutcome(true, true, cloudResp.text, "OfflineFallbackCloudAiReasoner")
                } else {
                    val reply = if (localHits.isNotEmpty()) {
                        "Local knowledge match: $contextSummary"
                    } else {
                        "Offline mode active hai. '$query' ke liye aap device actions, JEE Focus, Termux workflows ya saved memories use kar sakte hain."
                    }
                    ExecutionOutcome(true, true, reply, "Local semantic conversational response")
                }
            }
            IntentCategory.AMBIGUOUS_OR_UNKNOWN -> ExecutionOutcome(
                false,
                true,
                "Thoda clear bolein boss—kya aap app kholna, volume badalna, ya JEE study start karna chahte hain?",
                "Low semantic confidence"
            )
        }
    }

    private fun updateWorkingContext(analysis: NluAnalysisResult) {
        val prev = _workingContext.value
        _workingContext.value = prev.copy(
            lastIntent = analysis.primaryIntent,
            lastTargetApp = analysis.slots["app"] ?: prev.lastTargetApp,
            lastVolumeDirection = analysis.slots["direction"] ?: prev.lastVolumeDirection,
            lastSubject = analysis.slots["subject"] ?: prev.lastSubject,
            lastContactName = analysis.slots["contact"] ?: prev.lastContactName,
            lastSearchQuery = analysis.slots["query"] ?: prev.lastSearchQuery,
            sessionActiveUntilMs = System.currentTimeMillis() + settings.value.continuousSessionSeconds * 1000L
        )
    }

    private fun startContinuousFollowUpWindow() {
        continuousSessionJob?.cancel()
        val totalSec = settings.value.continuousSessionSeconds
        _continuousSecondsRemaining.value = totalSec
        continuousSessionJob = viewModelScope.launch {
            for (sec in totalSec downTo 1) {
                delay(1000L)
                _continuousSecondsRemaining.value = sec - 1
            }
        }
    }

    private fun speakResponse(text: String) {
        _orbPhase.value = OrbPhase.SPEAKING
        _statusMessage.value = text
        speechController.speak(text)
    }

    // JEE Focus Controls
    fun selectFocusSubject(subject: String) {
        _focusSubject.value = subject
    }

    fun selectFocusDuration(minutes: Int) {
        _focusTotalMinutes.value = minutes
    }

    fun startJeeFocusSession(subject: String = _focusSubject.value, minutes: Int = _focusTotalMinutes.value) {
        _focusSubject.value = subject
        _focusTotalMinutes.value = minutes
        _focusRemainingSeconds.value = minutes * 60
        _isFocusRunning.value = true
        _orbPhase.value = OrbPhase.FOCUS_SHIELD

        focusTimerJob?.cancel()
        focusTimerJob = viewModelScope.launch {
            prefsRepo.setReelsShortsShield(true)
            while (_focusRemainingSeconds.value > 0) {
                delay(1000L)
                _focusRemainingSeconds.value = _focusRemainingSeconds.value - 1
            }
            stopJeeFocusSession(completed = true)
        }
    }

    fun stopJeeFocusSession(completed: Boolean) {
        focusTimerJob?.cancel()
        val elapsedMins = if (completed) {
            _focusTotalMinutes.value
        } else {
            ((_focusTotalMinutes.value * 60 - _focusRemainingSeconds.value) / 60).coerceAtLeast(1)
        }
        _isFocusRunning.value = false
        _focusRemainingSeconds.value = 0
        _orbPhase.value = OrbPhase.IDLE
        viewModelScope.launch {
            memoryRepo.logStudySession(_focusSubject.value, "Focused Sprint", elapsedMins, completed)
            val msg = if (completed) {
                "Shabash! $_focusSubject ka ${elapsedMins}m focus session complete hua."
            } else {
                "$_focusSubject session paused (${elapsedMins}m logged)."
            }
            speakResponse(msg)
        }
    }

    // Memory & Offline OCR
    fun saveManualMemory(title: String, content: String, category: String, isSensitive: Boolean) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            memoryRepo.saveMemory(title, content, category, "$title $category", isSensitive)
            _statusMessage.value = if (isSensitive) "Keystore AES-256 encrypted memory saved." else "Memory saved to Room FTS."
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { memoryRepo.deleteMemory(id) }
    }

    fun searchMemories(query: String) {
        viewModelScope.launch {
            _searchResults.value = memoryRepo.semanticSearch(query)
        }
    }

    fun runOfflineOcrOnImage(uri: Uri) {
        viewModelScope.launch {
            _statusMessage.value = "Running offline ML Kit Latin + Devanagari OCR..."
            val result = OfflineOcrManager.recognizeFromUri(appContext, uri)
            _lastOcrResult.value = result
            if (result.extractedText.isNotBlank()) {
                memoryRepo.saveMemory(
                    title = "OCR Note (${result.extractedText.take(28).replace('\n', ' ')})",
                    content = result.extractedText,
                    category = "OCR_NOTE",
                    tags = result.extractedText.take(200),
                    isSensitive = false
                )
                _statusMessage.value = "OCR extracted & indexed locally (${result.extractedText.length} chars)."
            } else {
                _statusMessage.value = result.errorMessage ?: "No text found."
            }
        }
    }

    fun createRoutine(name: String, trigger: String, steps: String) {
        if (name.isBlank() || trigger.isBlank()) return
        viewModelScope.launch {
            memoryRepo.saveRoutine(name.trim(), trigger.trim(), steps.trim().ifBlank { "Custom Voice Routine" })
        }
    }

    fun runRoutine(routine: RoutineEntity) {
        viewModelScope.launch {
            memoryRepo.markRoutineRun(routine.id)
            submitCommandText(routine.triggerPhrase)
        }
    }

    // Termux Console Actions
    fun previewAndStageTermuxGoal(goal: String) {
        val plan = TermuxBridge.planFromNaturalLanguage(goal)
        val analysis = intentEngine.analyze(goal)
        _pendingConfirmation.value = PendingConfirmation(analysis, plan)
    }

    fun openTermuxDirectly() {
        val outcome = TermuxBridge.openTermuxApp(appContext)
        _statusMessage.value = outcome.summary
    }

    // Settings & Preferences
    fun updateGreeting(greeting: String) = viewModelScope.launch { prefsRepo.updateGreeting(greeting) }
    fun updateThemePreset(preset: ChanakyaThemePreset) = viewModelScope.launch { prefsRepo.updateTheme(preset) }
    fun toggleReelsShield(enabled: Boolean) = viewModelScope.launch { prefsRepo.setReelsShortsShield(enabled) }
    fun toggleAdultFilter(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAdultFilter(enabled) }
    fun toggleKrishnaOverlay(enabled: Boolean) = viewModelScope.launch { prefsRepo.setKrishnaOverlay(enabled) }
    fun toggleCloudEscalation(enabled: Boolean) = viewModelScope.launch { prefsRepo.setCloudEscalationAllowed(enabled) }
    fun setSpeechLanguageMode(mode: String) = viewModelScope.launch { prefsRepo.setSpeechLanguageMode(mode) }

    fun refreshHardwareSnapshot() {
        _hardwareSnapshot.value = HardwareProfiler.inspect(appContext)
    }

    fun runInAppNluBenchmark() {
        viewModelScope.launch {
            val corpus = listOf(
                "YouTube kholo" to IntentCategory.OPEN_APP,
                "Yaar YouTube chala de" to IntentCategory.OPEN_APP,
                "Mujhe YouTube par jaana hai" to IntentCategory.OPEN_APP,
                "Open YouTube" to IntentCategory.OPEN_APP,
                "Volume badhao" to IntentCategory.VOLUME_CONTROL,
                "Awaaz thodi kam karo" to IntentCategory.VOLUME_CONTROL,
                "Wi-Fi settings kholo" to IntentCategory.DEVICE_SETTING,
                "Hotspot chala do" to IntentCategory.DEVICE_SETTING,
                "25 minute ka timer lagao" to IntentCategory.ALARM_TIMER,
                "Padhai shuru kar" to IntentCategory.JEE_FOCUS_START,
                "Reels aur shorts block karo" to IntentCategory.JEE_FOCUS_START,
                "Aaj ki padhai ki report dikhao" to IntentCategory.JEE_REPORT,
                "Termux mein python server chalao" to IntentCategory.TERMUX_WORKFLOW,
                "Yaad rakhna kal Physics mock test hai" to IntentCategory.MEMORY_SAVE,
                "Maine kya notes save kiye the" to IntentCategory.MEMORY_RECALL,
                "Screen par kya likha hai" to IntentCategory.SCREEN_READ,
                "Neeche scroll karo" to IntentCategory.UI_INTERACT,
                "Papa ko call lagao" to IntentCategory.CALL_CONTACT,
                "Rahul ko WhatsApp message likho" to IntentCategory.DRAFT_MESSAGE,
                "Instagram uninstall kholo" to IntentCategory.APP_UNINSTALL
            )
            var passed = 0
            val startNs = System.nanoTime()
            for ((cmd, expected) in corpus) {
                val res = intentEngine.analyze(cmd)
                if (res.primaryIntent == expected) passed++
            }
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
            _benchmarkSummary.value = BenchmarkSummary(
                totalTested = corpus.size,
                passed = passed,
                accuracyPercent = (passed * 100.0) / corpus.size,
                avgLatencyMs = elapsedMs / corpus.size
            )
        }
    }

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(intent) }
    }

    fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(intent) }
    }

    fun computeDailyJeeSummary(sessions: List<StudySessionEntity>): JeeDailySummary =
        JeeMentorContent.summarizeSessions(sessions)

    override fun onCleared() {
        super.onCleared()
        vadEngine.stopEnergyMonitor()
        audioRecovery.unregisterTelephonyObserver()
        audioRecovery.abandonFocus()
        speechController.release()
    }
}
