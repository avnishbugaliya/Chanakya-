package com.example.operator

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

enum class TermuxRiskLevel(val label: String) {
    SAFE_READ("Safe Read-Only"),
    DEV_SERVER("Local Dev Server"),
    SYSTEM_WRITE("Requires Explicit Confirm")
}

data class TermuxCommandPlan(
    val title: String,
    val executablePath: String,
    val arguments: List<String>,
    val workingDir: String,
    val runInBackground: Boolean,
    val riskLevel: TermuxRiskLevel,
    val previewCommand: String
)

/**
 * Natural-language Termux workflow planner & validated RUN_COMMAND dispatcher.
 * Never auto-executes unrestricted model-generated shell commands; enforces path allowlisting,
 * argument sanitization, and preview-before-execution.
 */
object TermuxBridge {

    const val TERMUX_PACKAGE = "com.termux"
    const val TERMUX_RUN_COMMAND_SERVICE = "com.termux.app.RunCommandService"
    const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
    const val PERMISSION_RUN_COMMAND = "com.termux.permission.RUN_COMMAND"

    private const val TERMUX_BIN = "/data/data/com.termux/files/usr/bin"
    private const val TERMUX_HOME = "/data/data/com.termux/files/home"

    private val allowedExecutables = setOf(
        "$TERMUX_BIN/bash",
        "$TERMUX_BIN/sh",
        "$TERMUX_BIN/python3",
        "$TERMUX_BIN/node",
        "$TERMUX_BIN/git",
        "$TERMUX_BIN/pkg",
        "$TERMUX_BIN/ls",
        "$TERMUX_BIN/mkdir",
        "$TERMUX_BIN/cat"
    )

    private val dangerousShellTokens = listOf("rm -rf /", ":(){", "mkfs", "dd if=", "> /dev/", "chmod 777 /")

    fun isTermuxInstalled(context: Context): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(TERMUX_PACKAGE, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun planFromNaturalLanguage(goal: String): TermuxCommandPlan {
        val low = goal.lowercase().trim()
        val sanitizedGoal = goal.replace(Regex("[;&|`$]"), "").trim()

        return when {
            low.contains("python") && (low.contains("server") || low.contains("http")) -> TermuxCommandPlan(
                title = "Start Local Python HTTP Server (Port 8080)",
                executablePath = "$TERMUX_BIN/python3",
                arguments = listOf("-m", "http.server", "8080"),
                workingDir = "$TERMUX_HOME/projects",
                runInBackground = true,
                riskLevel = TermuxRiskLevel.DEV_SERVER,
                previewCommand = "python3 -m http.server 8080 (cwd: ~/projects)"
            )

            low.contains("git") && low.contains("status") -> TermuxCommandPlan(
                title = "Inspect Git Repository Status",
                executablePath = "$TERMUX_BIN/git",
                arguments = listOf("status", "-sb"),
                workingDir = "$TERMUX_HOME/projects",
                runInBackground = false,
                riskLevel = TermuxRiskLevel.SAFE_READ,
                previewCommand = "git status -sb (cwd: ~/projects)"
            )

            low.contains("pkg") || low.contains("install") -> {
                val pkgName = extractSafePackageName(sanitizedGoal) ?: "python"
                TermuxCommandPlan(
                    title = "Install Termux Package: $pkgName",
                    executablePath = "$TERMUX_BIN/pkg",
                    arguments = listOf("install", "-y", pkgName),
                    workingDir = TERMUX_HOME,
                    runInBackground = false,
                    riskLevel = TermuxRiskLevel.SYSTEM_WRITE,
                    previewCommand = "pkg install -y $pkgName"
                )
            }

            low.contains("script") || low.contains("project") || low.contains("file") -> {
                val folderName = extractSafePackageName(sanitizedGoal) ?: "xtray_project"
                TermuxCommandPlan(
                    title = "Create Termux Project Workspace: $folderName",
                    executablePath = "$TERMUX_BIN/mkdir",
                    arguments = listOf("-p", "$TERMUX_HOME/$folderName"),
                    workingDir = TERMUX_HOME,
                    runInBackground = false,
                    riskLevel = TermuxRiskLevel.SYSTEM_WRITE,
                    previewCommand = "mkdir -p ~/$folderName"
                )
            }

            else -> TermuxCommandPlan(
                title = "List Termux Home Workspace",
                executablePath = "$TERMUX_BIN/ls",
                arguments = listOf("-la"),
                workingDir = TERMUX_HOME,
                runInBackground = false,
                riskLevel = TermuxRiskLevel.SAFE_READ,
                previewCommand = "ls -la ~"
            )
        }
    }

    fun validatePlan(plan: TermuxCommandPlan): Boolean {
        if (plan.executablePath !in allowedExecutables) return false
        val joined = (listOf(plan.executablePath) + plan.arguments).joinToString(" ").lowercase()
        if (dangerousShellTokens.any { joined.contains(it) }) return false
        return plan.arguments.none { it.contains("&&") || it.contains(";") || it.contains("`") }
    }

    fun openTermuxApp(context: Context): ExecutionOutcome {
        val intent = context.packageManager.getLaunchIntentForPackage(TERMUX_PACKAGE)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return ExecutionOutcome(
                success = false,
                verified = true,
                summary = "Termux app device par install nahi hai (F-Droid / GitHub se install karein).",
                verificationDetail = "com.termux not found"
            )
        context.startActivity(intent)
        return ExecutionOutcome(true, true, "Termux open kar diya gaya hai.", "Launched com.termux")
    }

    fun executeApprovedPlan(context: Context, plan: TermuxCommandPlan): ExecutionOutcome {
        if (!validatePlan(plan)) {
            return ExecutionOutcome(
                success = false,
                verified = true,
                summary = "Security policy ne unsafe Termux command block kar diya.",
                verificationDetail = "Failed TermuxBridge.validatePlan"
            )
        }
        if (!isTermuxInstalled(context)) {
            return ExecutionOutcome(
                success = false,
                verified = true,
                summary = "Termux installed nahi mila. Pehle Termux (F-Droid build) install karke ~/.termux/termux.properties mein allow-external-apps=true set karein.",
                verificationDetail = "com.termux missing"
            )
        }

        val intent = Intent(ACTION_RUN_COMMAND).apply {
            setClassName(TERMUX_PACKAGE, TERMUX_RUN_COMMAND_SERVICE)
            putExtra("com.termux.RUN_COMMAND_PATH", plan.executablePath)
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", plan.arguments.toTypedArray())
            putExtra("com.termux.RUN_COMMAND_WORKDIR", plan.workingDir)
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", plan.runInBackground)
        }

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            ExecutionOutcome(
                success = true,
                verified = true,
                summary = "Termux command dispatch ho gaya: ${plan.previewCommand}",
                verificationDetail = "Sent RUN_COMMAND to RunCommandService"
            )
        }.getOrElse { err ->
            ExecutionOutcome(
                success = false,
                verified = false,
                summary = "Termux RUN_COMMAND permission ya allow-external-apps=true missing hai: ${err.localizedMessage}",
                verificationDetail = err.javaClass.simpleName
            )
        }
    }

    private fun extractSafePackageName(input: String): String? {
        val stopWords = setOf("termux", "mein", "install", "package", "pkg", "karo", "create", "project", "script", "file", "new", "naya", "banao", "in")
        return input.lowercase()
            .split(Regex("\\s+"))
            .map { it.replace(Regex("[^a-z0-9._-]"), "") }
            .firstOrNull { it.length >= 2 && it !in stopWords }
    }
}
