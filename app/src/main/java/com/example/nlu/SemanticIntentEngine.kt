package com.example.nlu

import kotlin.math.ln
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Offline Semantic Intent & Multi-Step Planning Engine.
 * Uses TF-IDF weighted character/word/bigram cosine similarity over multilingual
 * Hindi, English, and Hinglish semantic prototypes plus contextual anaphora resolution.
 */
class SemanticIntentEngine(
    private val knownAppNames: List<String> = DEFAULT_KNOWN_APPS
) {

    private data class PrototypeEntry(
        val intent: IntentCategory,
        val normalizedSample: String,
        val vector: Map<String, Double>
    )

    private val idfWeights: Map<String, Double>
    private val prototypes: List<PrototypeEntry>

    init {
        val rawSamples = buildPrototypeBank()
        val rawEntries = rawSamples.flatMap { (intent, utterances) ->
            utterances.map { text ->
                val norm = HinglishNormalizer.normalize(text)
                Triple(intent, norm, HinglishNormalizer.buildFeatureVector(norm))
            }
        }
        val df = HashMap<String, Int>()
        for ((_, _, vec) in rawEntries) {
            for (k in vec.keys) {
                df[k] = (df[k] ?: 0) + 1
            }
        }
        val nDocs = rawEntries.size.toDouble().coerceAtLeast(1.0)
        idfWeights = df.mapValues { (_, count) ->
            ln((nDocs + 1.0) / (count + 1.0)) + 1.0
        }
        prototypes = rawEntries.map { (intent, norm, vec) ->
            PrototypeEntry(intent, norm, applyIdf(vec))
        }
    }

    fun analyze(
        utterance: String,
        context: WorkingMemoryContext = WorkingMemoryContext(),
        availableApps: List<String> = knownAppNames
    ): NluAnalysisResult {
        val trimmed = utterance.trim()
        if (trimmed.isEmpty()) {
            return NluAnalysisResult(
                rawUtterance = utterance,
                normalizedUtterance = "",
                primaryIntent = IntentCategory.AMBIGUOUS_OR_UNKNOWN,
                confidence = 0.0,
                slots = emptyMap(),
                planSteps = emptyList(),
                requiresConfirmation = false,
                ambiguityCandidates = emptyList(),
                resolvedFromContext = false,
                rationale = "Empty utterance"
            )
        }

        val clauses = splitCompoundClauses(trimmed)
        val steps = mutableListOf<ActionStep>()
        var primaryResult: SingleClauseMatch? = null

        clauses.forEachIndexed { idx, clause ->
            val match = classifySingleClause(clause, context, availableApps)
            if (idx == 0) primaryResult = match
            steps.add(
                ActionStep(
                    stepIndex = idx + 1,
                    intent = match.intent,
                    description = buildStepDescription(match.intent, match.slots),
                    slots = match.slots,
                    risk = computeStepRisk(match.intent, match.slots, match.confidence)
                )
            )
        }

        val primary = primaryResult!!
        val requiresConfirmation = steps.any { it.risk == ActionRisk.CONFIRM_REQUIRED } ||
            primary.intent == IntentCategory.AMBIGUOUS_OR_UNKNOWN

        return NluAnalysisResult(
            rawUtterance = utterance,
            normalizedUtterance = primary.normalized,
            primaryIntent = primary.intent,
            confidence = primary.confidence,
            slots = primary.slots,
            planSteps = steps,
            requiresConfirmation = requiresConfirmation,
            ambiguityCandidates = primary.topCandidates,
            resolvedFromContext = primary.fromContext,
            rationale = primary.rationale
        )
    }

    private data class SingleClauseMatch(
        val normalized: String,
        val intent: IntentCategory,
        val confidence: Double,
        val slots: MutableMap<String, String>,
        val topCandidates: List<Pair<IntentCategory, Double>>,
        val fromContext: Boolean,
        val rationale: String
    )

    private fun classifySingleClause(
        clause: String,
        context: WorkingMemoryContext,
        availableApps: List<String>
    ): SingleClauseMatch {
        val norm = HinglishNormalizer.normalize(clause)
        val rawLower = clause.lowercase()

        // 1. Contextual follow-up resolution without repeating wake word or object
        resolveFollowUp(norm, rawLower, context)?.let { followUp ->
            return followUp
        }

        // 2. Semantic TF-IDF cosine scoring across all prototypes
        val queryVec = applyIdf(HinglishNormalizer.buildFeatureVector(norm))
        val bestPerIntent = HashMap<IntentCategory, Double>()

        for (proto in prototypes) {
            val sim = cosine(queryVec, proto.vector)
            val prev = bestPerIntent[proto.intent] ?: 0.0
            if (sim > prev) bestPerIntent[proto.intent] = sim
        }

        // Semantic concept priors to disambiguate short utterances
        applySemanticPriors(norm, rawLower, bestPerIntent, availableApps)

        val ranked = bestPerIntent.entries
            .sortedByDescending { it.value }
            .map { it.key to it.value.coerceIn(0.0, 0.99) }

        val top = ranked.firstOrNull()
        val chosenIntent = if (top != null && top.second >= 0.24) {
            top.first
        } else {
            IntentCategory.CONVERSATIONAL_QUERY
        }
        val confidence = top?.second ?: 0.2

        val slots = extractSlots(chosenIntent, clause, norm, availableApps, context)

        // Refine intent if OPEN_APP matched an app cleanly or if Termux keywords appeared with app
        val finalIntent = refineIntentWithSlots(chosenIntent, norm, rawLower, slots)

        return SingleClauseMatch(
            normalized = norm,
            intent = finalIntent,
            confidence = confidence,
            slots = slots,
            topCandidates = ranked.take(3),
            fromContext = false,
            rationale = "Semantic cosine=${"%.2f".format(confidence)} over Hinglish vector space"
        )
    }

    private fun resolveFollowUp(
        norm: String,
        rawLower: String,
        context: WorkingMemoryContext
    ): SingleClauseMatch? {
        val last = context.lastIntent ?: return null
        val shortTokens = norm.split(" ").filter { it.isNotBlank() }

        // Volume follow-ups: "thoda aur", "aur badha", "aur kam kar", "mute it"
        if (last == IntentCategory.VOLUME_CONTROL && shortTokens.size <= 4) {
            val dir = when {
                norm.contains("increase") || norm.contains("up") || (norm.contains("aur") && context.lastVolumeDirection == "UP") -> "UP"
                norm.contains("decrease") || norm.contains("down") || (norm.contains("aur") && context.lastVolumeDirection == "DOWN") -> "DOWN"
                norm.contains("mute") -> "MUTE"
                else -> null
            }
            if (dir != null) {
                return SingleClauseMatch(
                    normalized = norm,
                    intent = IntentCategory.VOLUME_CONTROL,
                    confidence = 0.91,
                    slots = mutableMapOf("direction" to dir, "delta" to "2"),
                    topCandidates = listOf(IntentCategory.VOLUME_CONTROL to 0.91),
                    fromContext = true,
                    rationale = "Resolved follow-up from active volume context ($dir)"
                )
            }
        }

        // Contextual app stop/close or cancel
        if (shortTokens.size <= 3 && (norm == "cancel" || norm == "stop" || norm.contains("abort"))) {
            return SingleClauseMatch(
                normalized = norm,
                intent = IntentCategory.CANCEL_ABORT,
                confidence = 0.93,
                slots = mutableMapOf("target" to (context.lastTargetApp ?: "active_task")),
                topCandidates = listOf(IntentCategory.CANCEL_ABORT to 0.93),
                fromContext = true,
                rationale = "Resolved immediate cancellation from conversational turn"
            )
        }

        // Contextual follow-up for memory/search: "iska matlab batao", "remember this"
        if (rawLower.contains("iske baare mein") || rawLower.contains("explain that") || rawLower.contains("aur detail")) {
            return SingleClauseMatch(
                normalized = norm,
                intent = IntentCategory.CONVERSATIONAL_QUERY,
                confidence = 0.86,
                slots = mutableMapOf("topic" to (context.lastSearchQuery ?: context.lastSubject ?: rawLower)),
                topCandidates = listOf(IntentCategory.CONVERSATIONAL_QUERY to 0.86),
                fromContext = true,
                rationale = "Resolved follow-up topic from working memory"
            )
        }

        return null
    }

    private fun applySemanticPriors(
        norm: String,
        rawLower: String,
        scores: MutableMap<IntentCategory, Double>,
        availableApps: List<String>
    ) {
        fun boost(intent: IntentCategory, delta: Double) {
            scores[intent] = (scores[intent] ?: 0.0) + delta
        }

        val isTermux = norm.contains("termux") || rawLower.contains("python server") ||
            rawLower.contains("shell script") || rawLower.contains("pkg install") ||
            rawLower.contains("git status") || rawLower.contains("npm ")

        val isConversationalQuestion = rawLower.startsWith("what is") ||
            rawLower.startsWith("explain") ||
            rawLower.startsWith("how to") ||
            rawLower.startsWith("how should") ||
            rawLower.startsWith("who are") ||
            rawLower.contains("motivate") ||
            rawLower.contains("advice") ||
            rawLower.contains("strategy") ||
            rawLower.contains("tum kaun") ||
            rawLower.contains("kar sakte ho")

        val isMemoryRecallQuery = norm.contains("recall") ||
            rawLower.contains("what did i") ||
            rawLower.contains("remembered") ||
            rawLower.contains("kya saved") ||
            rawLower.contains("maine kya") ||
            rawLower.contains("kaunsa") ||
            rawLower.contains("save kiya") ||
            rawLower.contains("note kiya") ||
            rawLower.contains("yaad rakhne ko") ||
            ((rawLower.contains("memory") || rawLower.contains("saved") || rawLower.contains("notes")) &&
                (norm.contains("search") || norm.contains("find") || norm.contains("show") ||
                    rawLower.contains("check") || rawLower.contains("dhundo") || rawLower.contains("dikhao")))

        val isMemorySaveIntent = !isMemoryRecallQuery && (
            rawLower.contains("yaad rakh") ||
                rawLower.contains("remember") ||
                rawLower.contains("save memory") ||
                rawLower.contains("save this") ||
                rawLower.contains("save to") ||
                rawLower.contains("note kar") ||
                rawLower.contains("note this")
            )

        val isRoutine = norm.contains("routine") || rawLower.contains("revision mode")
        val isUninstall = norm.contains("uninstall") || norm.contains("remove") || rawLower.contains("app hatao")

        val matchedApp = findBestAppMatch(rawLower, availableApps)
        val hasSearchIntent = (norm.contains("search") || rawLower.contains("dhundo") || rawLower.contains("khojo") || rawLower.contains("find ")) &&
            !isMemoryRecallQuery && !norm.contains("files") && !isTermux

        if (isConversationalQuestion) {
            boost(IntentCategory.CONVERSATIONAL_QUERY, 0.42)
        }
        if (matchedApp != null &&
            !matchedApp.equals("Settings", ignoreCase = true) &&
            !matchedApp.equals("Files", ignoreCase = true) &&
            !matchedApp.equals("Termux", ignoreCase = true) &&
            !hasSearchIntent && !isUninstall && !isMemoryRecallQuery &&
            (norm.contains("open") || norm.contains("play") || norm.contains("go") ||
                norm.contains("show") || norm.contains("launch") || norm.contains("start"))
        ) {
            boost(IntentCategory.OPEN_APP, 0.30)
        }
        if (isTermux) {
            boost(IntentCategory.TERMUX_WORKFLOW, 0.52)
        }
        if (isRoutine) {
            boost(IntentCategory.ROUTINE_RUN, 0.48)
        }
        if (!isTermux && !isRoutine && !isConversationalQuestion && !isMemoryRecallQuery && !isMemorySaveIntent) {
            if (norm.contains("report") || norm.contains("progress") || rawLower.contains("analytics") ||
                rawLower.contains("kitna") || rawLower.contains("kitni") ||
                rawLower.contains("how many hours") || rawLower.contains("how much did i study")
            ) {
                boost(IntentCategory.JEE_REPORT, 0.44)
            } else if (norm.contains("jee") || norm.contains("study") || norm.contains("focus") ||
                norm.contains("pomodoro") || norm.contains("reels") || norm.contains("shorts") ||
                norm.contains("revision") || norm.contains("krishna") ||
                norm.contains("distraction") || norm.contains("shield") || norm.contains("blocker")
            ) {
                if (norm.contains("stop") || norm.contains("end") || norm.contains("finish") ||
                    norm.contains("pause") || norm.contains("off") || rawLower.contains("band") ||
                    rawLower.contains("khatam") || rawLower.contains("roko")
                ) {
                    boost(IntentCategory.JEE_FOCUS_STOP, 0.44)
                } else {
                    boost(IntentCategory.JEE_FOCUS_START, 0.42)
                }
            }
        }
        if ((norm.contains("pause") || norm.contains("next") || norm.contains("previous") || norm.contains("music") || norm.contains("song")) &&
            !norm.contains("volume") && !isTermux && !rawLower.contains("server") &&
            !norm.contains("timer") && !norm.contains("focus") && !norm.contains("jee") && !norm.contains("study")
        ) {
            boost(IntentCategory.MEDIA_CONTROL, 0.38)
        }
        if (norm.contains("volume") || norm.contains("mute") || norm.contains("unmute") || rawLower.contains("louder") || rawLower.contains("quieter")) {
            boost(IntentCategory.VOLUME_CONTROL, 0.36)
        }
        if (norm.contains("wifi") || norm.contains("hotspot") || norm.contains("bluetooth") || norm.contains("brightness") ||
            norm.contains("settings") || norm.contains("do not disturb") || norm.contains("flashlight")
        ) {
            if (!isUninstall && !isTermux) {
                boost(IntentCategory.DEVICE_SETTING, 0.38)
            }
        }
        if ((norm.contains("alarm") || norm.contains("timer") || rawLower.contains("wake me") ||
                (norm.contains("remind") && norm.contains("minutes")) ||
                Regex("\\b\\d{1,2}:\\d{2}\\b").containsMatchIn(rawLower)) &&
            !norm.contains("focus") && !norm.contains("study") && !norm.contains("jee") &&
            !isMemorySaveIntent && !isMemoryRecallQuery && !isTermux
        ) {
            boost(IntentCategory.ALARM_TIMER, 0.42)
        }
        if (isMemorySaveIntent) {
            boost(IntentCategory.MEMORY_SAVE, 0.44)
        }
        if (isMemoryRecallQuery) {
            boost(IntentCategory.MEMORY_RECALL, 0.46)
        }
        if (isUninstall) {
            boost(IntentCategory.APP_UNINSTALL, 0.48)
        }
        if ((norm.contains("screen") && (norm.contains("read") || rawLower.contains("likha") || rawLower.contains("sunao") ||
                rawLower.contains("padho") || rawLower.contains("on screen") || rawLower.contains("my screen"))) ||
            ((rawLower.contains("visible") || rawLower.contains("selected text") || rawLower.contains("window text")) &&
                (norm.contains("read") || rawLower.contains("sunao")))
        ) {
            boost(IntentCategory.SCREEN_READ, 0.44)
        }
        if ((norm.contains("files") || norm.contains("document")) && !isTermux) {
            boost(IntentCategory.MANAGE_FILES, 0.42)
        }
        if (norm.contains("scroll") || rawLower.contains("tap ") || rawLower.contains("click ") ||
            rawLower.contains("go back") || rawLower.contains("piche") || rawLower.contains("button")
        ) {
            boost(IntentCategory.UI_INTERACT, 0.36)
        }
        if (norm.contains("call") && !norm.contains("recall")) {
            boost(IntentCategory.CALL_CONTACT, 0.34)
        }
        if (norm.contains("message") || rawLower.contains("whatsapp bhejo") || rawLower.contains("sms")) {
            boost(IntentCategory.DRAFT_MESSAGE, 0.34)
        }
        if (hasSearchIntent) {
            boost(IntentCategory.WEB_OR_APP_SEARCH, 0.40)
        }
        if ((norm.contains("cancel") || norm.contains("abort") || rawLower.contains("rehne") ||
                rawLower.contains("chhodo") || rawLower.contains("stop listening") ||
                rawLower.contains("stop command") || rawLower.contains("stop it") ||
                rawLower.contains("stop right now") || rawLower.contains("band karo yeh")) &&
            !isTermux && !norm.contains("focus") && !norm.contains("study") && !norm.contains("music")
        ) {
            boost(IntentCategory.CANCEL_ABORT, 0.44)
        }
    }

    private fun refineIntentWithSlots(
        intent: IntentCategory,
        norm: String,
        rawLower: String,
        slots: Map<String, String>
    ): IntentCategory {
        if (intent == IntentCategory.OPEN_APP && slots["app"]?.equals("Termux", ignoreCase = true) == true) {
            return IntentCategory.TERMUX_WORKFLOW
        }
        if (intent == IntentCategory.OPEN_APP && rawLower.contains("settings") &&
            (norm.contains("wifi") || norm.contains("hotspot") || norm.contains("bluetooth") || norm.contains("system") || norm.contains("display"))
        ) {
            return IntentCategory.DEVICE_SETTING
        }
        return intent
    }

    private fun extractSlots(
        intent: IntentCategory,
        raw: String,
        norm: String,
        availableApps: List<String>,
        context: WorkingMemoryContext
    ): MutableMap<String, String> {
        val slots = mutableMapOf<String, String>()
        val lower = raw.lowercase()

        when (intent) {
            IntentCategory.OPEN_APP, IntentCategory.APP_UNINSTALL -> {
                val app = findBestAppMatch(lower, availableApps) ?: context.lastTargetApp ?: extractFallbackNoun(raw)
                if (app.isNotBlank()) slots["app"] = app
            }

            IntentCategory.VOLUME_CONTROL -> {
                val dir = when {
                    norm.contains("mute") -> "MUTE"
                    norm.contains("decrease") || norm.contains("down") || lower.contains("kam") -> "DOWN"
                    else -> "UP"
                }
                slots["direction"] = dir
                HinglishNormalizer.extractNumberMinutes(raw)?.let { slots["level"] = it.toString() }
            }

            IntentCategory.MEDIA_CONTROL -> {
                val cmd = when {
                    norm.contains("next") || lower.contains("agla") -> "NEXT"
                    norm.contains("previous") || lower.contains("pichla") -> "PREVIOUS"
                    norm.contains("pause") || norm.contains("stop") || lower.contains("rok") -> "PAUSE"
                    else -> "PLAY"
                }
                slots["media_action"] = cmd
            }

            IntentCategory.DEVICE_SETTING -> {
                val setting = when {
                    norm.contains("hotspot") -> "HOTSPOT"
                    norm.contains("wifi") -> "WIFI"
                    norm.contains("bluetooth") -> "BLUETOOTH"
                    norm.contains("do not disturb") -> "DND"
                    norm.contains("brightness") -> "BRIGHTNESS"
                    else -> "SYSTEM_SETTINGS"
                }
                slots["setting"] = setting
                slots["state"] = if (norm.contains("off") || norm.contains("stop") || lower.contains("band")) "OFF" else "ON"
            }

            IntentCategory.ALARM_TIMER -> {
                slots["kind"] = if (norm.contains("alarm") || lower.contains("baje")) "ALARM" else "TIMER"
                val mins = HinglishNormalizer.extractNumberMinutes(raw) ?: 15
                slots["minutes"] = mins.toString()
                Regex("(\\d{1,2}:\\d{2})").find(raw)?.let { slots["time"] = it.groupValues[1] }
            }

            IntentCategory.WEB_OR_APP_SEARCH -> {
                val cleanedQuery = raw
                    .replace(Regex("(?i)(search|google|youtube|find|dhundo|khojo|ke baare mein|batao|karo|par|mein|chanakya)"), " ")
                    .trim()
                    .replace(Regex("\\s+"), " ")
                slots["query"] = cleanedQuery.ifBlank { raw }
                findBestAppMatch(lower, availableApps)?.let { slots["target_app"] = it }
            }

            IntentCategory.CALL_CONTACT, IntentCategory.DRAFT_MESSAGE -> {
                val target = extractEntityAfterPreposition(raw) ?: context.lastContactName ?: "Contact"
                slots["contact"] = target
                if (intent == IntentCategory.DRAFT_MESSAGE) {
                    slots["body"] = raw
                }
            }

            IntentCategory.UI_INTERACT -> {
                val action = when {
                    norm.contains("down") -> "SCROLL_DOWN"
                    norm.contains("up") -> "SCROLL_UP"
                    lower.contains("back") || lower.contains("piche") -> "BACK"
                    else -> "CLICK_TARGET"
                }
                slots["ui_action"] = action
                slots["target_text"] = extractFallbackNoun(raw)
            }

            IntentCategory.TERMUX_WORKFLOW -> {
                slots["goal"] = raw.trim()
            }

            IntentCategory.MEMORY_SAVE -> {
                slots["fact"] = raw
                    .replace(Regex("(?i)^(hey\\s+|ok\\s+)?chanakya[,:\\s]*"), "")
                    .replace(Regex("(?i)(yaad rakhna|yaad rakho|remember that|remember|save memory|save this|note kar lo)"), "")
                    .trim()
                    .ifBlank { raw }
            }

            IntentCategory.MEMORY_RECALL -> {
                slots["query"] = raw.trim()
            }

            IntentCategory.JEE_FOCUS_START -> {
                val subject = when {
                    lower.contains("phys") || lower.contains("electro") || lower.contains("mech") -> "Physics"
                    lower.contains("chem") || lower.contains("organic") -> "Chemistry"
                    lower.contains("math") || lower.contains("calc") || lower.contains("algebra") -> "Mathematics"
                    else -> context.lastSubject ?: "Physics"
                }
                slots["subject"] = subject
                slots["minutes"] = (HinglishNormalizer.extractNumberMinutes(raw) ?: 45).toString()
            }

            IntentCategory.ROUTINE_RUN -> {
                slots["routine_query"] = raw.trim()
            }

            else -> {
                slots["utterance"] = raw.trim()
            }
        }
        return slots
    }

    private fun computeStepRisk(intent: IntentCategory, slots: Map<String, String>, confidence: Double): ActionRisk {
        if (confidence < 0.34 && intent != IntentCategory.CONVERSATIONAL_QUERY) {
            return ActionRisk.CONFIRM_REQUIRED
        }
        if (intent == IntentCategory.TERMUX_WORKFLOW) {
            val goal = slots["goal"].orEmpty().lowercase()
            return if (goal.contains("status") || goal.contains("check") || goal.contains("open") || goal.contains("list")) {
                ActionRisk.CONFIRM_REQUIRED
            } else {
                ActionRisk.CONFIRM_REQUIRED
            }
        }
        return intent.defaultRiskLevel
    }

    private fun buildStepDescription(intent: IntentCategory, slots: Map<String, String>): String {
        return when (intent) {
            IntentCategory.OPEN_APP -> "Open ${slots["app"] ?: "application"}"
            IntentCategory.VOLUME_CONTROL -> "Adjust volume (${slots["direction"] ?: "UP"})"
            IntentCategory.MEDIA_CONTROL -> "Media: ${slots["media_action"] ?: "PLAY"}"
            IntentCategory.DEVICE_SETTING -> "Open/Toggle ${slots["setting"] ?: "Settings"}"
            IntentCategory.ALARM_TIMER -> "Set ${slots["kind"] ?: "Timer"} (${slots["time"] ?: "${slots["minutes"] ?: "15"}m"})"
            IntentCategory.WEB_OR_APP_SEARCH -> "Search: \"${slots["query"] ?: ""}\""
            IntentCategory.CALL_CONTACT -> "Lookup & confirm call to ${slots["contact"] ?: "contact"}"
            IntentCategory.DRAFT_MESSAGE -> "Draft message for ${slots["contact"] ?: "contact"}"
            IntentCategory.SCREEN_READ -> "Read visible screen text via Accessibility"
            IntentCategory.UI_INTERACT -> "Perform UI action (${slots["ui_action"] ?: "INTERACT"})"
            IntentCategory.MANAGE_FILES -> "Open local files manager"
            IntentCategory.APP_UNINSTALL -> "Open uninstall/info flow for ${slots["app"] ?: "app"}"
            IntentCategory.TERMUX_WORKFLOW -> "Preview & confirm Termux workflow: ${slots["goal"] ?: ""}"
            IntentCategory.MEMORY_SAVE -> "Save encrypted/local memory: \"${slots["fact"] ?: ""}\""
            IntentCategory.MEMORY_RECALL -> "Search local Room FTS memory"
            IntentCategory.JEE_FOCUS_START -> "Start ${slots["minutes"] ?: "45"}m JEE ${slots["subject"] ?: ""} Focus & Shield"
            IntentCategory.JEE_FOCUS_STOP -> "Stop active JEE focus session"
            IntentCategory.JEE_REPORT -> "Generate JEE daily study & distraction report"
            IntentCategory.ROUTINE_RUN -> "Run saved routine"
            IntentCategory.CANCEL_ABORT -> "Cancel & reset active task"
            IntentCategory.CONVERSATIONAL_QUERY -> "Respond conversationally offline / offer cloud escalation"
            IntentCategory.AMBIGUOUS_OR_UNKNOWN -> "Ask brief clarification"
        }
    }

    private fun splitCompoundClauses(utterance: String): List<String> {
        val hardParts = utterance.split(Regex("(?i)\\s+(?:then|phir|fir|uske baad)\\s+|[,;]+"))
            .map { it.trim() }
            .filter { it.length >= 3 }

        val actionVerbs = Regex(
            "(?i)\\b(open|kholo|khol|chala|chalao|launch|start|stop|end|band|pause|play|resume|" +
                "increase|decrease|badhao|badha|kam|mute|set|lagao|call|send|bhejo|draft|likho|" +
                "search|dhundo|khojo|block|read|padho|scroll|tap|click|run|check|show|dikhao|" +
                "turn|enable|disable|save|recall|uninstall|hatao|remove)\\b"
        )

        val result = mutableListOf<String>()
        for (segment in hardParts) {
            val conjParts = segment.split(Regex("(?i)\\s+(?:aur|and)\\s+"))
                .map { it.trim() }
                .filter { it.length >= 3 }
            if (conjParts.size >= 2 && conjParts.all { actionVerbs.containsMatchIn(it) }) {
                result.addAll(conjParts)
            } else {
                result.add(segment)
            }
        }
        return if (result.isEmpty()) listOf(utterance) else result.take(4)
    }

    private fun findBestAppMatch(rawLower: String, apps: List<String>): String? {
        val normalized = HinglishNormalizer.normalize(rawLower)
        // Exact token or substring match first
        for (app in apps) {
            val appLow = app.lowercase()
            if (rawLower.contains(appLow) || normalized.contains(appLow)) {
                return app
            }
        }
        // Fuzzy Levenshtein match for ASR typos ("youtbe", "whatsap", "instgram", "termax")
        val words = (rawLower + " " + normalized).split(Regex("\\s+")).filter { it.length >= 4 }
        var bestApp: String? = null
        var bestDist = Int.MAX_VALUE
        for (word in words) {
            for (app in apps) {
                val appLow = app.lowercase()
                val dist = levenshtein(word, appLow)
                val threshold = if (appLow.length <= 5) 1 else 2
                if (dist <= threshold && dist < bestDist) {
                    bestDist = dist
                    bestApp = app
                }
            }
        }
        return bestApp
    }

    private fun extractEntityAfterPreposition(raw: String): String? {
        val match = Regex("(?i)(?:call|dial|message|msg|bhejo|to|ko)\\s+([a-zA-Z0-9_\\s]{2,24})").find(raw)
        return match?.groupValues?.getOrNull(1)
            ?.replace(Regex("(?i)\\b(karo|kar|de|ko|pe|par|please|zara)\\b"), "")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    private fun extractFallbackNoun(raw: String): String {
        return raw.replace(Regex("(?i)(open|kholo|chala|tap|click|on|par|pe|uninstall|hatao|karo|de|chanakya)"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
    }

    private fun applyIdf(vec: Map<String, Double>): Map<String, Double> {
        return vec.mapValues { (k, tf) -> tf * (idfWeights[k] ?: 1.0) }
    }

    private fun cosine(a: Map<String, Double>, b: Map<String, Double>): Double {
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

    private fun levenshtein(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
            }
        }
        return dp[a.length][b.length]
    }

    private fun buildPrototypeBank(): Map<IntentCategory, List<String>> = mapOf(
        IntentCategory.OPEN_APP to listOf(
            "open youtube", "youtube kholo", "yaar youtube chala de", "mujhe youtube par jaana hai",
            "launch whatsapp", "instagram open karo", "spotify chala do", "chrome khol de",
            "camera start karo", "calculator open", "open telegram", "settings app kholo",
            "यूट्यूब खोलो", "व्हाट्सएप चलाओ", "मुझे क्रोम पर जाना है"
        ),
        IntentCategory.VOLUME_CONTROL to listOf(
            "increase volume", "volume badhao", "awaaz tez karo", "sound thoda badha de",
            "decrease volume", "volume kam karo", "awaaz dheemi karo", "lower the sound",
            "mute audio", "volume mute kar do", "silent media volume", "आवाज़ बढ़ाओ", "वॉल्यूम कम करो"
        ),
        IntentCategory.MEDIA_CONTROL to listOf(
            "pause music", "gaana roko", "play song", "resume playback",
            "next track", "agla gaana lagao", "previous song", "pichla track chalao", "stop music"
        ),
        IntentCategory.DEVICE_SETTING to listOf(
            "open wifi settings", "wifi settings kholo", "turn on hotspot", "hotspot chala do",
            "bluetooth settings open karo", "do not disturb on karo", "open device settings",
            "brightness adjust settings", "वाईफाई खोलो", "हॉटस्पॉट चालू करो"
        ),
        IntentCategory.ALARM_TIMER to listOf(
            "set alarm for 6:30 am", "subah 6 baje ka alarm lagao", "set a timer for 25 minutes",
            "15 minute ka timer lagao", "remind me in 10 minutes", "pachis minute timer start"
        ),
        IntentCategory.WEB_OR_APP_SEARCH to listOf(
            "search electrostatics notes on google", "youtube par rotational motion search karo",
            "google search jee mains syllabus", "find quantum mechanics video", "search browser for kotlin coroutines"
        ),
        IntentCategory.CALL_CONTACT to listOf(
            "call mom", "papa ko call lagao", "phone rahul", "dial doctor",
            "look up contact aman", "मम्मी को कॉल करो"
        ),
        IntentCategory.DRAFT_MESSAGE to listOf(
            "draft a message to rahul", "whatsapp message likho", "send sms to mom",
            "rahul ko message bhejo main padh raha hoon", "prepare message draft"
        ),
        IntentCategory.SCREEN_READ to listOf(
            "read screen", "screen par kya likha hai", "read selected text",
            "what is on my screen", "screen padho", "summarize visible screen text"
        ),
        IntentCategory.UI_INTERACT to listOf(
            "scroll down", "neeche scroll karo", "scroll up", "go back",
            "tap submit button", "click next button", "piche jao"
        ),
        IntentCategory.MANAGE_FILES to listOf(
            "open files", "file manager kholo", "check downloads folder", "manage local documents"
        ),
        IntentCategory.APP_UNINSTALL to listOf(
            "uninstall instagram", "instagram app hatao", "open app info for instagram",
            "remove app from tablet", "app settings aur uninstall kholo"
        ),
        IntentCategory.TERMUX_WORKFLOW to listOf(
            "open termux", "termux kholo", "start python server in termux",
            "termux mein local dev server chalao", "create shell script in termux",
            "install package in termux", "check git status in termux", "diagnose server error in termux",
            "नया पाइथन प्रोजेक्ट बनाओ टर्मक्स में"
        ),
        IntentCategory.MEMORY_SAVE to listOf(
            "remember my jee exam is in january", "yaad rakhna mera physics weak topic optics hai",
            "save this note to memory", "note kar lo kal mock test hai", "यह बात याद रखो"
        ),
        IntentCategory.MEMORY_RECALL to listOf(
            "what did i ask you to remember", "maine kya notes save kiye the",
            "search my memory for optics", "recall saved formulas", "mere saved reminders dikhao"
        ),
        IntentCategory.JEE_FOCUS_START to listOf(
            "start jee focus session", "padhai shuru kar", "focus mode on karo",
            "block reels and shorts", "45 minute physics study timer lagao",
            "activate krishna focus mode", "पढ़ाई शुरू करो", "रील्स ब्लॉक करो"
        ),
        IntentCategory.JEE_FOCUS_STOP to listOf(
            "stop focus session", "padhai khatam ho gayi", "end jee timer", "turn off focus mode"
        ),
        IntentCategory.JEE_REPORT to listOf(
            "show jee study report", "aaj ki padhai ki report dikhao",
            "how many hours did i study", "daily distraction and study progress"
        ),
        IntentCategory.ROUTINE_RUN to listOf(
            "run coding setup routine", "revision mode lagao", "execute night routine",
            "mera study routine chalao"
        ),
        IntentCategory.CANCEL_ABORT to listOf(
            "cancel", "stop listening", "abort command", "rehne do cancel karo", "band karo yeh", "रुको"
        ),
        IntentCategory.CONVERSATIONAL_QUERY to listOf(
            "who are you", "tum kaun ho", "explain newton second law",
            "motivate me for jee", "tell me a strategy", "aaj ka plan kya hai"
        )
    )

    companion object {
        val DEFAULT_KNOWN_APPS = listOf(
            "YouTube", "WhatsApp", "Instagram", "Telegram", "Chrome", "Spotify",
            "Termux", "Settings", "Camera", "Calculator", "Calendar", "Clock",
            "Maps", "Gmail", "Files", "Phone", "Messages", "Play Store", "Notes"
        )
    }
}
