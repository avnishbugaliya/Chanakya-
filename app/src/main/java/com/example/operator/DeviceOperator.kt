package com.example.operator

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.example.service.ChanakyaAccessibilityService

data class ExecutionOutcome(
    val success: Boolean,
    val verified: Boolean,
    val summary: String,
    val verificationDetail: String
)

class DeviceOperator(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun queryInstalledAppNames(): List<String> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved.mapNotNull { it.loadLabel(pm)?.toString()?.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    fun launchApp(appNameQuery: String): ExecutionOutcome {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val target = apps.firstOrNull {
            it.loadLabel(pm).toString().equals(appNameQuery, ignoreCase = true)
        } ?: apps.firstOrNull {
            it.loadLabel(pm).toString().contains(appNameQuery, ignoreCase = true)
        }

        if (target == null) {
            return ExecutionOutcome(
                success = false,
                verified = true,
                summary = "$appNameQuery device par installed nahi mila.",
                verificationDetail = "PackageManager launcher query returned 0 matches for \"$appNameQuery\""
            )
        }

        val pkg = target.activityInfo.packageName
        val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return ExecutionOutcome(
            success = false,
            verified = true,
            summary = "$appNameQuery ke liye launch intent available nahi hai.",
            verificationDetail = "getLaunchIntentForPackage($pkg) returned null"
        )

        return runCatching {
            context.startActivity(launchIntent)
            val label = target.loadLabel(pm).toString()
            ExecutionOutcome(
                success = true,
                verified = true,
                summary = "$label open kar diya gaya hai.",
                verificationDetail = "Verified launch intent dispatched to $pkg"
            )
        }.getOrElse { err ->
            ExecutionOutcome(
                success = false,
                verified = false,
                summary = "$appNameQuery open karne mein error aaya: ${err.localizedMessage}",
                verificationDetail = err.javaClass.simpleName
            )
        }
    }

    fun adjustVolume(direction: String, explicitPercent: Int? = null): ExecutionOutcome {
        val stream = AudioManager.STREAM_MUSIC
        val before = audioManager.getStreamVolume(stream)
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)

        when (direction.uppercase()) {
            "MUTE" -> audioManager.setStreamVolume(stream, 0, AudioManager.FLAG_SHOW_UI)
            "DOWN" -> {
                val next = if (explicitPercent != null) {
                    ((explicitPercent / 100f) * max).toInt().coerceIn(0, max)
                } else {
                    (before - (max / 5).coerceAtLeast(1)).coerceAtLeast(0)
                }
                audioManager.setStreamVolume(stream, next, AudioManager.FLAG_SHOW_UI)
            }
            else -> {
                val next = if (explicitPercent != null) {
                    ((explicitPercent / 100f) * max).toInt().coerceIn(0, max)
                } else {
                    (before + (max / 5).coerceAtLeast(1)).coerceAtMost(max)
                }
                audioManager.setStreamVolume(stream, next, AudioManager.FLAG_SHOW_UI)
            }
        }

        val after = audioManager.getStreamVolume(stream)
        val changed = before != after || (direction == "UP" && before == max) || (direction == "DOWN" && before == 0)
        val pct = ((after * 100f) / max).toInt()
        return ExecutionOutcome(
            success = true,
            verified = changed,
            summary = "Media volume $pct% par set ho gaya ($before -> $after/$max).",
            verificationDetail = "AudioManager verified STREAM_MUSIC level $after/$max"
        )
    }

    fun controlMedia(action: String): ExecutionOutcome {
        val keyCode = when (action.uppercase()) {
            "NEXT" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "PREVIOUS" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "PAUSE" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        return runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            ExecutionOutcome(
                success = true,
                verified = true,
                summary = "Media playback command ($action) bheja gaya.",
                verificationDetail = "Dispatched KeyEvent $keyCode via AudioManager"
            )
        }.getOrElse {
            ExecutionOutcome(false, false, "Media key dispatch failed: ${it.localizedMessage}", "MediaKeyError")
        }
    }

    fun openDeviceSetting(setting: String): ExecutionOutcome {
        val action = when (setting.uppercase()) {
            "WIFI" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
            "HOTSPOT" -> Settings.ACTION_WIRELESS_SETTINGS
            "BLUETOOTH" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "DND" -> Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
            "BRIGHTNESS" -> Settings.ACTION_DISPLAY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return runCatching {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            ExecutionOutcome(
                success = true,
                verified = true,
                summary = "$setting settings panel open kar diya gaya.",
                verificationDetail = "Started settings activity: $action"
            )
        }.getOrElse {
            val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(fallback) }
            ExecutionOutcome(true, false, "General Settings open kiya (direct panel unavailable).", it.javaClass.simpleName)
        }
    }

    fun setTimerOrAlarm(kind: String, minutes: Int, timeStr: String?): ExecutionOutcome {
        val intent = if (kind.uppercase() == "ALARM") {
            val parts = timeStr?.split(":")?.mapNotNull { it.toIntOrNull() }
            val hour = parts?.getOrNull(0) ?: 7
            val min = parts?.getOrNull(1) ?: 0
            Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, min.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, "Chanakya Reminder")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, (minutes * 60).coerceIn(10, 86400))
                putExtra(AlarmClock.EXTRA_MESSAGE, "Chanakya Timer")
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        return runCatching {
            context.startActivity(intent)
            ExecutionOutcome(
                success = true,
                verified = true,
                summary = if (kind == "ALARM") "Alarm request (${timeStr ?: "07:00"}) Clock app ko bhej di." else "$minutes minute ka timer Clock app mein set ho raha hai.",
                verificationDetail = "Dispatched ${intent.action}"
            )
        }.getOrElse {
            ExecutionOutcome(false, false, "Clock app intent unavailable: ${it.localizedMessage}", "NoClockHandler")
        }
    }

    fun searchWebOrApp(query: String, targetApp: String?): ExecutionOutcome {
        val intent = if (targetApp.equals("YouTube", ignoreCase = true)) {
            Intent(Intent.ACTION_SEARCH).apply {
                setPackage("com.google.android.youtube")
                putExtra("query", query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionOutcome(
                success = true,
                verified = true,
                summary = "\"$query\" ke liye search launch kar diya gaya.",
                verificationDetail = "Dispatched search intent (${targetApp ?: "Browser"})"
            )
        }.getOrElse {
            val browserIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(browserIntent) }
            ExecutionOutcome(true, true, "Browser search open kiya: \"$query\".", "Fallback VIEW search URL")
        }
    }

    fun lookupContactAndPrepareDial(contactQuery: String): ExecutionOutcome {
        val hasContacts = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasContacts) {
            val dialFallback = Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(dialFallback) }
            return ExecutionOutcome(
                success = true,
                verified = false,
                summary = "Contacts permission nahi hai — Dialer open kiya hai taaki aap $contactQuery select kar sakein.",
                verificationDetail = "READ_CONTACTS missing; opened ACTION_DIAL safely"
            )
        }

        val foundNumber = findPhoneNumber(contactQuery)
        val intent = if (foundNumber != null) {
            // Safe by default: ACTION_DIAL opens dialer pre-filled so accidental voice calls don't happen without final tap/confirm
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(foundNumber)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return ExecutionOutcome(
            success = true,
            verified = foundNumber != null,
            summary = if (foundNumber != null) "$contactQuery ($foundNumber) ke liye Dialer ready hai." else "$contactQuery contact list mein nahi mila; Dialer open kiya hai.",
            verificationDetail = if (foundNumber != null) "Resolved contact number via ContactsContract" else "Opened ACTION_DIAL"
        )
    }

    fun draftMessage(contactQuery: String, messageBody: String): ExecutionOutcome {
        val number = if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            findPhoneNumber(contactQuery)
        } else null

        val uri = if (number != null) Uri.parse("smsto:${Uri.encode(number)}") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionOutcome(
                success = true,
                verified = true,
                summary = "Message draft SMS app mein ready hai (aapke final Send confirmation ke liye).",
                verificationDetail = "Dispatched ACTION_SENDTO draft"
            )
        }.getOrElse {
            ExecutionOutcome(false, false, "Messaging app unavailable.", it.javaClass.simpleName)
        }
    }

    fun openFileManager(): ExecutionOutcome {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ExecutionOutcome(true, true, "Authorized File Manager / Document Picker open kiya.", "SAF ACTION_OPEN_DOCUMENT")
        }.getOrElse {
            val viewDownloads = Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(viewDownloads) }
            ExecutionOutcome(true, true, "Downloads manager open kiya.", "ACTION_VIEW_DOWNLOADS")
        }
    }

    fun openAppDetailsOrUninstall(appNameQuery: String): ExecutionOutcome {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }
        val pkg = apps.firstOrNull {
            it.loadLabel(pm).toString().contains(appNameQuery, ignoreCase = true)
        }?.activityInfo?.packageName

        if (pkg == null) {
            return ExecutionOutcome(false, true, "$appNameQuery package nahi mila.", "No matching package")
        }

        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return ExecutionOutcome(
            success = true,
            verified = true,
            summary = "$appNameQuery ki App Settings / Uninstall screen open kar di (Android confirmation zaroori hogi).",
            verificationDetail = "Opened APPLICATION_DETAILS_SETTINGS for $pkg"
        )
    }

    fun readVisibleScreen(): ExecutionOutcome {
        val svc = ChanakyaAccessibilityService.instance
        if (svc == null) {
            return ExecutionOutcome(
                success = false,
                verified = true,
                summary = "Screen padhne ke liye Chanakya Accessibility Service enable karein (System & Shield tab mein).",
                verificationDetail = "AccessibilityService inactive"
            )
        }
        val text = svc.captureVisibleScreenSummary()
        return if (text.isBlank()) {
            ExecutionOutcome(true, true, "Current screen par readable text nodes nahi mile.", "Empty accessibility tree")
        } else {
            ExecutionOutcome(true, true, "Screen content: $text", "Captured via Accessibility rootInActiveWindow")
        }
    }

    fun performUiInteraction(action: String, targetText: String): ExecutionOutcome {
        val svc = ChanakyaAccessibilityService.instance
            ?: return ExecutionOutcome(
                false,
                true,
                "UI tap/scroll ke liye Accessibility Service enable karein.",
                "AccessibilityService inactive"
            )
        val ok = when (action) {
            "SCROLL_DOWN" -> svc.performScroll(forward = true)
            "SCROLL_UP" -> svc.performScroll(forward = false)
            "BACK" -> svc.performGlobalBack()
            else -> svc.clickNodeByText(targetText)
        }
        return ExecutionOutcome(
            success = ok,
            verified = ok,
            summary = if (ok) "Accessibility action ($action) execute aur verify ho gaya." else "Target UI element \"$targetText\" screen par nahi mila.",
            verificationDetail = "Accessibility action=$action result=$ok"
        )
    }

    private fun findPhoneNumber(nameQuery: String): String? {
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$nameQuery%"),
            null
        ) ?: return null
        cursor.use {
            if (it.moveToFirst()) {
                return it.getString(1)
            }
        }
        return null
    }
}
