package com.example.focus

enum class DistractionCategory {
    NONE,
    REELS_SHORTS,
    ADULT_CONTENT,
    DAILY_APP_LIMIT
}

data class DistractionVerdict(
    val isBlocked: Boolean,
    val category: DistractionCategory,
    val reason: String,
    val shouldNavigateBack: Boolean,
    val isEssentialBypassed: Boolean = false
)

/**
 * Pure, deterministic Accessibility & URL classifier fixing prior Chanakya Bugs #2 and #3:
 * - Detects short-form Reels/Shorts view-IDs and screen signatures without blocking core messaging or lecture videos.
 * - Detects adult-content domains and obfuscated search terms while allowlisting JEE/Biology/Educational keywords.
 * - Always keeps Emergency Dialer, Settings, and Chanakya accessible.
 */
object DistractionClassifier {

    private val essentialSafePackages = setOf(
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.phone",
        "com.android.settings",
        "com.android.systemui",
        "com.android.emergency",
        "com.example",
        "com.aistudio.chanakya.xtrayv"
    )

    private val educationalSafeAllowlist = listOf(
        "jee", "physics", "chemistry", "organic", "biology", "reproduction",
        "human anatomy", "genetics", "ncert", "khan academy", "allen", "resonance",
        "pw", "physics wallah", "unacademy", "calculus", "electrostatics"
    )

    private val youtubeShortsViewIdMarkers = listOf(
        "reel_watch_fragment",
        "reel_recycler",
        "shorts_player",
        "reel_player_page_container",
        "shorts_pivot_button"
    )

    private val instagramReelsViewIdMarkers = listOf(
        "clips_viewer",
        "reel_viewer",
        "clips_video_container",
        "reels_tray"
    )

    private val dedicatedShortFormPackages = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "in.mohalla.sharechat",
        "in.mohalla.video",
        "com.eterno.shortvideos"
    )

    private val adultDomainMarkers = listOf(
        "pornhub", "xvideos", "xnxx", "xhamster", "redtube", "youporn",
        "onlyfans", "chaturbate", "brazzers", "rule34", "hentai", "nsfw"
    )

    private val adultExplicitTokens = listOf(
        "porn", "xxx", "sex video", "nude", "hentai", "erotic", "camgirl",
        "adult video", "18+ video", "desisex", "bhabhi sex"
    )

    fun evaluateScreen(
        packageName: String,
        visibleTextSamples: List<String>,
        viewIds: List<String>,
        reelsShortsShieldEnabled: Boolean,
        adultFilterEnabled: Boolean
    ): DistractionVerdict {
        val pkg = packageName.lowercase().trim()
        if (pkg.isBlank() || pkg in essentialSafePackages || pkg.startsWith("com.aistudio.chanakya")) {
            return DistractionVerdict(
                isBlocked = false,
                category = DistractionCategory.NONE,
                reason = "Essential system/assistant package preserved",
                shouldNavigateBack = false,
                isEssentialBypassed = true
            )
        }

        val combinedText = visibleTextSamples.joinToString(" ").lowercase()
        val combinedIds = viewIds.joinToString(" ").lowercase()

        // 1. Adult-content check (runs even in browsers/search bars when enabled)
        if (adultFilterEnabled) {
            val hasEduAllow = educationalSafeAllowlist.any { combinedText.contains(it) }
            val domainHit = adultDomainMarkers.firstOrNull { marker ->
                combinedText.contains(marker) || combinedIds.contains(marker)
            }
            val tokenHit = if (!hasEduAllow) {
                adultExplicitTokens.firstOrNull { token ->
                    Regex("\\b${Regex.escape(token)}\\b").containsMatchIn(combinedText)
                }
            } else null

            if (domainHit != null || tokenHit != null) {
                return DistractionVerdict(
                    isBlocked = true,
                    category = DistractionCategory.ADULT_CONTENT,
                    reason = "Adult-content guardrail triggered (${domainHit ?: tokenHit})",
                    shouldNavigateBack = true
                )
            }
        }

        // 2. Reels & Shorts check (surgical feed detection so messaging & lectures keep working)
        if (reelsShortsShieldEnabled) {
            if (pkg in dedicatedShortFormPackages) {
                return DistractionVerdict(
                    isBlocked = true,
                    category = DistractionCategory.REELS_SHORTS,
                    reason = "Short-form video app blocked during Focus Shield ($pkg)",
                    shouldNavigateBack = true
                )
            }

            if (pkg == "com.google.android.youtube") {
                val isShortsView = youtubeShortsViewIdMarkers.any { combinedIds.contains(it) } ||
                    (combinedText.contains("shorts") && (combinedText.contains("remix") || combinedText.contains("subscribe") && combinedIds.contains("reel")))
                if (isShortsView) {
                    return DistractionVerdict(
                        isBlocked = true,
                        category = DistractionCategory.REELS_SHORTS,
                        reason = "YouTube Shorts feed detected (regular YouTube lectures stay open)",
                        shouldNavigateBack = true
                    )
                }
            }

            if (pkg == "com.instagram.android") {
                val isReelsView = instagramReelsViewIdMarkers.any { combinedIds.contains(it) } ||
                    (combinedText.contains("reels") && combinedText.contains("original audio"))
                if (isReelsView) {
                    return DistractionVerdict(
                        isBlocked = true,
                        category = DistractionCategory.REELS_SHORTS,
                        reason = "Instagram Reels feed detected (DMs remain accessible)",
                        shouldNavigateBack = true
                    )
                }
            }

            if (pkg == "com.snapchat.android" && (combinedIds.contains("spotlight") || combinedText.contains("spotlight"))) {
                return DistractionVerdict(
                    isBlocked = true,
                    category = DistractionCategory.REELS_SHORTS,
                    reason = "Snapchat Spotlight feed detected",
                    shouldNavigateBack = true
                )
            }
        }

        return DistractionVerdict(
            isBlocked = false,
            category = DistractionCategory.NONE,
            reason = "Screen clean",
            shouldNavigateBack = false
        )
    }
}
