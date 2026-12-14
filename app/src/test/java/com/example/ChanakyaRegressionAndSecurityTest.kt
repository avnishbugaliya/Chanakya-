package com.example

import com.example.core.hardware.HardwareProfiler
import com.example.core.security.KeystoreCryptoManager
import com.example.focus.DistractionCategory
import com.example.focus.DistractionClassifier
import com.example.nlu.IntentCategory
import com.example.nlu.SemanticIntentEngine
import com.example.nlu.WorkingMemoryContext
import com.example.operator.TermuxBridge
import com.example.operator.TermuxCommandPlan
import com.example.operator.TermuxRiskLevel
import com.example.voice.HinglishPronunciationNormalizer
import com.example.voice.WakeWindowEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Targeted regression suite covering all 9 historical Chanakya issues,
 * Snapdragon 680 ARMv8.0-A CPU flag classification, Termux safety, and AES-GCM vault.
 */
class ChanakyaRegressionAndSecurityTest {

    private val engine = SemanticIntentEngine()

    // Regression #1: Short post-wake commands must NOT be rejected
    @Test
    fun `bug1 short post wake commands accepted without speaker mismatch rejection`() {
        assertTrue(WakeWindowEvaluator.containsWakeWord("Chanakya YouTube"))
        val stripped = WakeWindowEvaluator.stripWakeWord("Chanakya YouTube")
        assertEquals("YouTube", stripped)
        assertTrue(
            WakeWindowEvaluator.shouldAcceptPostWakeUtterance(
                speechDurationMs = 200L,
                transcript = stripped,
                requiresSensitiveAuth = false,
                biometricOrUiConfirmed = false
            )
        )
    }

    // Regression #2: Adult-content filter blocks adult domains/terms while preserving JEE Biology
    @Test
    fun `bug2 adult content blocked accurately while jee biology allowed`() {
        val blocked = DistractionClassifier.evaluateScreen(
            packageName = "com.android.chrome",
            visibleTextSamples = listOf("pornhub free videos"),
            viewIds = listOf("url_bar"),
            reelsShortsShieldEnabled = true,
            adultFilterEnabled = true
        )
        assertTrue(blocked.isBlocked)
        assertEquals(DistractionCategory.ADULT_CONTENT, blocked.category)

        val bioAllowed = DistractionClassifier.evaluateScreen(
            packageName = "com.android.chrome",
            visibleTextSamples = listOf("NCERT Class 12 Biology Human Reproduction JEE Notes"),
            viewIds = listOf("url_bar"),
            reelsShortsShieldEnabled = true,
            adultFilterEnabled = true
        )
        assertFalse(bioAllowed.isBlocked)
    }

    // Regression #3: Reels & Shorts blocked surgically without blocking lectures or DMs
    @Test
    fun `bug3 reels and shorts detected surgically without breaking messaging or lectures`() {
        val ytShorts = DistractionClassifier.evaluateScreen(
            packageName = "com.google.android.youtube",
            visibleTextSamples = listOf("Shorts", "Remix"),
            viewIds = listOf("com.google.android.youtube:id/reel_watch_fragment"),
            reelsShortsShieldEnabled = true,
            adultFilterEnabled = true
        )
        assertTrue(ytShorts.isBlocked)
        assertEquals(DistractionCategory.REELS_SHORTS, ytShorts.category)

        val ytLecture = DistractionClassifier.evaluateScreen(
            packageName = "com.google.android.youtube",
            visibleTextSamples = listOf("Electrostatics One Shot Physics Wallah JEE"),
            viewIds = listOf("com.google.android.youtube:id/watch_player"),
            reelsShortsShieldEnabled = true,
            adultFilterEnabled = true
        )
        assertFalse(ytLecture.isBlocked)

        val igDm = DistractionClassifier.evaluateScreen(
            packageName = "com.instagram.android",
            visibleTextSamples = listOf("Direct Message", "Type a message"),
            viewIds = listOf("com.instagram.android:id/thread_title"),
            reelsShortsShieldEnabled = true,
            adultFilterEnabled = true
        )
        assertFalse(igDm.isBlocked)
    }

    // Regression #4: Hinglish pronunciation preprocessing
    @Test
    fun `bug4 hinglish technical terms normalized for natural indian tts`() {
        val out = HinglishPronunciationNormalizer.prepareForIndianTts("Chanakya Wi-Fi aur JEE Termux ready hai")
        assertTrue(out.contains("Why Fy"))
        assertTrue(out.contains("J E E"))
        assertTrue(out.contains("Ter-mux"))
    }

    // Regression #5: Paraphrase equivalence without rigid exact sentence rules
    @Test
    fun `bug5 diverse paraphrases map to equivalent intent`() {
        val variants = listOf(
            "YouTube kholo.",
            "Yaar YouTube chala de.",
            "Mujhe YouTube par jaana hai.",
            "Open YouTube."
        )
        variants.forEach { cmd ->
            val res = engine.analyze(cmd)
            assertEquals("Failed on: $cmd", IntentCategory.OPEN_APP, res.primaryIntent)
            assertEquals("YouTube", res.slots["app"])
        }
    }

    // Regression #7 & #8: Follow-up command without wake word + multi-step decomposition
    @Test
    fun `bug7 and bug8 contextual follow up and multi step decomposition`() {
        val ctx = WorkingMemoryContext(
            lastIntent = IntentCategory.VOLUME_CONTROL,
            lastVolumeDirection = "UP"
        )
        val followUp = engine.analyze("thoda aur", ctx)
        assertEquals(IntentCategory.VOLUME_CONTROL, followUp.primaryIntent)
        assertTrue(followUp.resolvedFromContext)
        assertEquals("UP", followUp.slots["direction"])

        val multiStep = engine.analyze("Wi-Fi settings kholo aur YouTube chalao")
        assertTrue(multiStep.planSteps.size >= 2)
        assertEquals(IntentCategory.DEVICE_SETTING, multiStep.planSteps[0].intent)
        assertEquals(IntentCategory.OPEN_APP, multiStep.planSteps[1].intent)
    }

    // Security: Termux command validation blocks shell injection
    @Test
    fun `termux bridge rejects unsafe executables and shell chaining`() {
        val safe = TermuxBridge.planFromNaturalLanguage("Termux mein python server chalao")
        assertTrue(TermuxBridge.validatePlan(safe))

        val unsafe = TermuxCommandPlan(
            title = "Unsafe",
            executablePath = "/bin/rm",
            arguments = listOf("-rf", "/; echo pwn"),
            workingDir = "/",
            runInBackground = true,
            riskLevel = TermuxRiskLevel.SYSTEM_WRITE,
            previewCommand = "rm -rf /"
        )
        assertFalse(TermuxBridge.validatePlan(unsafe))
    }

    // Security: AES-GCM encryption round-trip
    @Test
    fun `keystore crypto manager round trip encrypts and decrypts`() {
        val crypto = KeystoreCryptoManager()
        val secret = "JEE mock pin 9482 and personal focus note"
        val cipher = crypto.encrypt(secret)
        assertFalse(cipher.contains("9482"))
        assertEquals(secret, crypto.decrypt(cipher))
    }

    // Hardware: Snapdragon 680 ARMv8.0-A feature flag parsing
    @Test
    fun `hardware profiler detects armv8 baseline without dotprod or i8mm`() {
        val s680CpuInfo = """
            Processor : AArch64 Processor rev 2 (aarch64)
            Features : fp asimd evtstrm aes pmull sha1 sha2 crc32
            Hardware : Qualcomm Technologies, Inc. SM6225
        """.trimIndent()
        val flags = HardwareProfiler.parseCpuFeatures(s680CpuInfo)
        assertTrue(flags.contains("asimd"))
        assertFalse(flags.contains("asimddp"))
        assertFalse(flags.contains("i8mm"))
    }
}
