package com.example.core.hardware

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import java.io.File

enum class HardwareTier(
    val displayName: String,
    val maxActiveModelBudgetMb: Int,
    val allowHeavyLocalLlm: Boolean,
    val recommendedSpeechMode: String
) {
    LOW_MEM_ARMV8_BASELINE(
        displayName = "4 GB RAM • ARMv8.0 Baseline Guard",
        maxActiveModelBudgetMb = 220,
        allowHeavyLocalLlm = false,
        recommendedSpeechMode = "Semantic Vector NLU + On-Device Android/Sherpa Fallback"
    ),
    MID_MEM_BALANCED(
        displayName = "6-8 GB RAM • Balanced Edge",
        maxActiveModelBudgetMb = 550,
        allowHeavyLocalLlm = true,
        recommendedSpeechMode = "Semantic Vector NLU + Optional Quantized 270M Tool Model"
    ),
    HIGH_MEM_PERFORMANCE(
        displayName = "8+ GB RAM • Full Local Stack",
        maxActiveModelBudgetMb = 1200,
        allowHeavyLocalLlm = true,
        recommendedSpeechMode = "Semantic Vector NLU + Local LiteRT-LM / Cactus Engine"
    )
}

data class HardwareSnapshot(
    val deviceModel: String,
    val socHardware: String,
    val primaryAbi: String,
    val supportedAbis: List<String>,
    val cpuCores: Int,
    val totalPhysicalRamMb: Long,
    val availableRamMb: Long,
    val isLowRamDevice: Boolean,
    val hasNeon: Boolean,
    val hasDotProd: Boolean,
    val hasFp16: Boolean,
    val hasI8mm: Boolean,
    val thermalStatusLabel: String,
    val tier: HardwareTier,
    val activeEngineStack: List<String>,
    val warnings: List<String>
)

object HardwareProfiler {

    fun inspect(context: Context): HardwareSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availRamMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val isLowRam = am?.isLowRamDevice ?: (totalRamMb <= 4200L)

        val cpuInfoText = readCpuInfoSafe()
        val flags = parseCpuFeatures(cpuInfoText)
        val abis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        val primaryAbi = abis.firstOrNull() ?: "unknown"

        val hasNeon = flags.contains("asimd") || flags.contains("neon") || primaryAbi == "arm64-v8a"
        val hasDotProd = flags.contains("asimddp") || flags.contains("dotprod")
        val hasFp16 = flags.contains("fphp") || flags.contains("asimdhp")
        val hasI8mm = flags.contains("i8mm")

        val tier = when {
            totalRamMb <= 4500L || !hasDotProd -> HardwareTier.LOW_MEM_ARMV8_BASELINE
            totalRamMb <= 7500L -> HardwareTier.MID_MEM_BALANCED
            else -> HardwareTier.HIGH_MEM_PERFORMANCE
        }

        val thermalLabel = inspectThermalStatus(context)
        val warnings = buildList {
            if (totalRamMb <= 4500L) {
                add("4 GB physical RAM profile active: heavy resident LLMs disabled to avoid LMKD background kills.")
            }
            if (!hasDotProd || !hasI8mm) {
                add("ARMv8.0-A baseline detected (no DotProd/I8MM flags): native kernels requiring ARMv8.2+ are bypassed safely.")
            }
            if (availRamMb in 1..650) {
                add("Low free RAM (${availRamMb} MB): lazy model eviction armed.")
            }
        }

        val activeStack = listOf(
            "NLU: Offline Hinglish Semantic Vector Engine (~18 MB RAM)",
            "VAD/KWS: Energy + ZCR Streaming Guard (< 5 MB RAM)",
            "OCR: Bundled ML Kit Latin + Devanagari (Lazy Loaded)",
            "TTS: Indian English & Hindi Offline Engine"
        )

        return HardwareSnapshot(
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            socHardware = extractHardwareField(cpuInfoText) ?: Build.HARDWARE.orEmpty().ifBlank { "Qualcomm/ARM64" },
            primaryAbi = primaryAbi,
            supportedAbis = abis,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            totalPhysicalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            isLowRamDevice = isLowRam,
            hasNeon = hasNeon,
            hasDotProd = hasDotProd,
            hasFp16 = hasFp16,
            hasI8mm = hasI8mm,
            thermalStatusLabel = thermalLabel,
            tier = tier,
            activeEngineStack = activeStack,
            warnings = warnings
        )
    }

    internal fun parseCpuFeatures(cpuInfo: String): Set<String> {
        val line = cpuInfo.lineSequence()
            .firstOrNull { it.startsWith("Features", ignoreCase = true) || it.startsWith("Flags", ignoreCase = true) }
            ?: return emptySet()
        return line.substringAfter(":", "")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .map { it.lowercase() }
            .toSet()
    }

    private fun extractHardwareField(cpuInfo: String): String? {
        return cpuInfo.lineSequence()
            .firstOrNull { it.startsWith("Hardware", ignoreCase = true) }
            ?.substringAfter(":", "")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    private fun readCpuInfoSafe(): String {
        return try {
            val f = File("/proc/cpuinfo")
            if (f.canRead()) f.readText() else ""
        } catch (_: Throwable) {
            ""
        }
    }

    private fun inspectThermalStatus(context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "Nominal"
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return "Nominal"
        return when (pm.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE,
            PowerManager.THERMAL_STATUS_LIGHT -> "Nominal"
            PowerManager.THERMAL_STATUS_MODERATE -> "Warm (Throttling Optional Tasks)"
            PowerManager.THERMAL_STATUS_SEVERE,
            PowerManager.THERMAL_STATUS_CRITICAL,
            PowerManager.THERMAL_STATUS_EMERGENCY,
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Hot (Minimal Footprint Mode)"
            else -> "Nominal"
        }
    }
}
