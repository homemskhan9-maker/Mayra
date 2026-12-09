package com.example.ai

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.util.Log
import com.example.data.MyraLanguage
import com.example.smartlock.LockExecutionResult
import com.example.smartlock.SmartLockManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "DeviceCommandExecutor"

sealed interface CommandOutcome {
    data object NotLocalCommand : CommandOutcome
    data class Handled(
        val spokenMessage: String,
        val actionBadge: String,
        val requiresDeviceAdminPrompt: Boolean = false
    ) : CommandOutcome
}

class DeviceCommandExecutor(
    private val context: Context,
    private val smartLockManager: SmartLockManager
) {
    private var torchEnabled = false

    fun tryExecuteUserUtterance(
        utterance: String,
        language: MyraLanguage
    ): CommandOutcome {
        val lower = utterance.trim().lowercase(Locale.ROOT)
        if (lower.isEmpty()) return CommandOutcome.NotLocalCommand

        // 1. Smart Lock Screen commands
        if (isLockCommand(lower)) {
            return executeLockScreen(language)
        }

        // 2. Date & Time fast-path
        if (isTimeOrDateQuery(lower)) {
            return tellDateTime(lower, language)
        }

        // 3. Flashlight ON/OFF
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("फ्लैशलाइट")) {
            val turnOn = !lower.contains("off") && !lower.contains("band") && !lower.contains("बंद")
            return toggleFlashlight(turnOn, language)
        }

        // 4. Volume controls
        if (lower.contains("volume up") || lower.contains("increase volume") || lower.contains("आवाज़ बढ़ा") || lower.contains("volume badha")) {
            return adjustVolume(AudioManager.ADJUST_RAISE, language)
        }
        if (lower.contains("volume down") || lower.contains("decrease volume") || lower.contains("आवाज़ कम") || lower.contains("volume kam")) {
            return adjustVolume(AudioManager.ADJUST_LOWER, language)
        }

        // 5. Open Settings panels
        if (lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("वाईफाई")) {
            if (lower.contains("open") || lower.contains("setting") || lower.contains("turn") || lower.contains("खोलो") || lower.contains("on") || lower.contains("off")) {
                return openSystemSettings(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings", language)
            }
        }
        if (lower.contains("bluetooth") || lower.contains("ब्लूटूथ")) {
            if (lower.contains("open") || lower.contains("setting") || lower.contains("turn") || lower.contains("खोलो") || lower.contains("on") || lower.contains("off")) {
                return openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings", language)
            }
        }
        if (lower.contains("display setting") || lower.contains("brightness setting") || lower.contains("screen setting")) {
            return openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS, "Display Settings", language)
        }
        if (lower.contains("sound setting")) {
            return openSystemSettings(Settings.ACTION_SOUND_SETTINGS, "Sound Settings", language)
        }
        if (lower.contains("open settings") || lower == "settings" || lower.contains("सेटिंग्स खोलो")) {
            return openSystemSettings(Settings.ACTION_SETTINGS, "Device Settings", language)
        }

        // 6. Open installed apps ("open youtube", "launch whatsapp", "youtube kholo")
        val appTarget = extractAppName(lower)
        if (appTarget != null) {
            return openInstalledApp(appTarget, language)
        }

        // 7. Reminder ("remind me in 5 minutes to ...", "set alarm for ...")
        if (lower.startsWith("remind me") || lower.contains("set a reminder") || lower.contains("reminder lagao") || lower.contains("याद दिला")) {
            return scheduleQuickReminder(utterance, language)
        }
        if (lower.startsWith("set alarm") || lower.startsWith("set an alarm") || lower.contains("अलार्म लगा")) {
            return openClockAlarm(language)
        }

        return CommandOutcome.NotLocalCommand
    }

    fun executeStructuredTag(tagPayload: String, language: MyraLanguage): CommandOutcome {
        val parts = tagPayload.split("|", limit = 2)
        val cmd = parts[0].trim().uppercase(Locale.ROOT)
        val arg = parts.getOrNull(1)?.trim().orEmpty()
        return when (cmd) {
            "LOCK_SCREEN" -> executeLockScreen(language)
            "OPEN_APP" -> openInstalledApp(arg, language)
            "WIFI_SETTINGS" -> openSystemSettings(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings", language)
            "BLUETOOTH_SETTINGS" -> openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings", language)
            "DISPLAY_SETTINGS" -> openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS, "Display Settings", language)
            "SOUND_SETTINGS" -> openSystemSettings(Settings.ACTION_SOUND_SETTINGS, "Sound Settings", language)
            "DEVICE_SETTINGS" -> openSystemSettings(Settings.ACTION_SETTINGS, "Device Settings", language)
            "TORCH_ON" -> toggleFlashlight(true, language)
            "TORCH_OFF" -> toggleFlashlight(false, language)
            "VOLUME_UP" -> adjustVolume(AudioManager.ADJUST_RAISE, language)
            "VOLUME_DOWN" -> adjustVolume(AudioManager.ADJUST_LOWER, language)
            "SET_REMINDER" -> scheduleQuickReminder(arg.ifBlank { "MYRA Reminder" }, language)
            else -> CommandOutcome.NotLocalCommand
        }
    }

    fun getInstalledAppNamesSummary(): String {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(intent, 0)
            .mapNotNull { it.loadLabel(pm)?.toString() }
            .distinct()
            .take(25)
        return apps.joinToString(", ")
    }

    private fun isLockCommand(lower: String): Boolean {
        val triggers = listOf(
            "lock my phone",
            "lock the phone",
            "lock phone",
            "lock my screen",
            "lock the screen",
            "lock screen",
            "phone lock",
            "screen lock",
            "फ़ोन लॉक",
            "फोन लॉक",
            "स्क्रीन लॉक",
            "lock karo",
            "lock kar do"
        )
        return triggers.any { lower.contains(it) } && !lower.contains("smart lock setting")
    }

    private fun executeLockScreen(language: MyraLanguage): CommandOutcome {
        return when (val result = smartLockManager.lockScreenNow()) {
            is LockExecutionResult.Locked -> {
                val msg = when (language) {
                    MyraLanguage.HINDI -> "जी, मैं अभी आपका फ़ोन लॉक कर रही हूँ।"
                    MyraLanguage.HINGLISH -> "Ji, main abhi aapka phone lock kar rahi hoon. Stay safe!"
                    MyraLanguage.ENGLISH -> "Locking your POCO F7 screen now."
                }
                CommandOutcome.Handled(spokenMessage = msg, actionBadge = "SCREEN LOCKED")
            }
            is LockExecutionResult.AdminPermissionRequired -> {
                val msg = when (language) {
                    MyraLanguage.HINDI -> "फ़ोन लॉक करने के लिए पहले Smart Lock की Device Admin अनुमति दें।"
                    MyraLanguage.HINGLISH -> "Phone lock karne ke liye pehle Smart Lock permission enable kijiye. Main setup screen open kar rahi hoon."
                    MyraLanguage.ENGLISH -> "Please enable Device Admin permission in Smart Lock first so I can lock your screen securely."
                }
                CommandOutcome.Handled(
                    spokenMessage = msg,
                    actionBadge = "ADMIN PERMISSION NEEDED",
                    requiresDeviceAdminPrompt = true
                )
            }
            is LockExecutionResult.Failed -> {
                CommandOutcome.Handled(
                    spokenMessage = "I couldn't lock the screen right now: ${result.reason}",
                    actionBadge = "LOCK ERROR"
                )
            }
        }
    }

    private fun isTimeOrDateQuery(lower: String): Boolean {
        val asksTime = lower.contains("what time") || lower.contains("what's the time") ||
            lower.contains("current time") || lower.contains("kitne baje") ||
            lower.contains("time kya") || lower.contains("समय क्या") || lower.contains("कितने बजे")
        val asksDate = lower.contains("what date") || lower.contains("what's the date") ||
            lower.contains("today's date") || lower.contains("what day is") ||
            lower.contains("aaj kya date") || lower.contains("aaj konsa din") ||
            lower.contains("आज क्या तारीख") || lower.contains("आज कौन सा दिन")
        return asksTime || asksDate
    }

    private fun tellDateTime(lower: String, language: MyraLanguage): CommandOutcome {
        val now = Date()
        val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
        val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(now)
        val msg = when (language) {
            MyraLanguage.HINDI -> "अभी समय $timeStr है, और आज $dateStr है।"
            MyraLanguage.HINGLISH -> "Abhi $timeStr ho rahe hain, aur aaj $dateStr hai."
            MyraLanguage.ENGLISH -> "It is currently $timeStr on $dateStr."
        }
        return CommandOutcome.Handled(spokenMessage = msg, actionBadge = timeStr)
    }

    private fun toggleFlashlight(turnOn: Boolean, language: MyraLanguage): CommandOutcome {
        return try {
            val camManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            val cameraId = camManager?.cameraIdList?.firstOrNull { id ->
                camManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (camManager != null && cameraId != null) {
                camManager.setTorchMode(cameraId, turnOn)
                torchEnabled = turnOn
                val msg = when (language) {
                    MyraLanguage.HINDI -> if (turnOn) "फ्लैशलाइट चालू कर दी गई है।" else "फ्लैशलाइट बंद कर दी गई है।"
                    MyraLanguage.HINGLISH -> if (turnOn) "Flashlight on kar di hai." else "Flashlight band kar di hai."
                    MyraLanguage.ENGLISH -> if (turnOn) "Flashlight turned on." else "Flashlight turned off."
                }
                CommandOutcome.Handled(
                    spokenMessage = msg,
                    actionBadge = if (turnOn) "TORCH ON" else "TORCH OFF"
                )
            } else {
                CommandOutcome.Handled(
                    spokenMessage = "Flashlight hardware is unavailable on this device.",
                    actionBadge = "TORCH UNAVAILABLE"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Torch toggle failed", e)
            CommandOutcome.Handled(
                spokenMessage = "Could not toggle the flashlight right now.",
                actionBadge = "TORCH ERROR"
            )
        }
    }

    private fun adjustVolume(direction: Int, language: MyraLanguage): CommandOutcome {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )
        val raised = direction == AudioManager.ADJUST_RAISE
        val msg = when (language) {
            MyraLanguage.HINDI -> if (raised) "मैंने आवाज़ बढ़ा दी है।" else "मैंने आवाज़ कम कर दी है।"
            MyraLanguage.HINGLISH -> if (raised) "Maine media volume badha di hai." else "Maine media volume kam kar di hai."
            MyraLanguage.ENGLISH -> if (raised) "Volume increased." else "Volume lowered."
        }
        return CommandOutcome.Handled(
            spokenMessage = msg,
            actionBadge = if (raised) "VOLUME +" else "VOLUME -"
        )
    }

    private fun openSystemSettings(
        action: String,
        label: String,
        language: MyraLanguage
    ): CommandOutcome {
        return try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val msg = when (language) {
                MyraLanguage.HINDI -> "$label खोल रही हूँ।"
                MyraLanguage.HINGLISH -> "$label open kar rahi hoon."
                MyraLanguage.ENGLISH -> "Opening $label."
            }
            CommandOutcome.Handled(spokenMessage = msg, actionBadge = label.uppercase())
        } catch (e: Exception) {
            CommandOutcome.Handled(
                spokenMessage = "Could not open $label.",
                actionBadge = "SETTINGS ERROR"
            )
        }
    }

    private fun extractAppName(lower: String): String? {
        val prefixes = listOf("open ", "launch ", "start ")
        for (p in prefixes) {
            if (lower.startsWith(p)) {
                val target = lower.removePrefix(p).trim()
                if (target.isNotEmpty() && !target.contains("settings")) return target
            }
        }
        val hindiMatch = Regex("(.+?)\\s+(?:kholo|open karo|chalu karo|खोलो)$").find(lower)
        if (hindiMatch != null) {
            return hindiMatch.groupValues[1].trim()
        }
        return null
    }

    private fun openInstalledApp(query: String, language: MyraLanguage): CommandOutcome {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val activities = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        val normalizedQuery = query.lowercase(Locale.ROOT).trim()

        val matched = activities.firstOrNull { resolveInfo ->
            val label = resolveInfo.loadLabel(pm)?.toString()?.lowercase(Locale.ROOT).orEmpty()
            label == normalizedQuery
        } ?: activities.firstOrNull { resolveInfo ->
            val label = resolveInfo.loadLabel(pm)?.toString()?.lowercase(Locale.ROOT).orEmpty()
            label.contains(normalizedQuery) || normalizedQuery.contains(label)
        }

        if (matched != null) {
            val pkg = matched.activityInfo.packageName
            val appLabel = matched.loadLabel(pm).toString()
            val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent != null) {
                context.startActivity(launchIntent)
                val msg = when (language) {
                    MyraLanguage.HINDI -> "$appLabel खोल रही हूँ।"
                    MyraLanguage.HINGLISH -> "$appLabel open kar rahi hoon."
                    MyraLanguage.ENGLISH -> "Opening $appLabel."
                }
                return CommandOutcome.Handled(
                    spokenMessage = msg,
                    actionBadge = "OPENED ${appLabel.uppercase()}"
                )
            }
        }

        val notFoundMsg = when (language) {
            MyraLanguage.HINDI -> "मुझे आपके फोन में $query ऐप नहीं मिला।"
            MyraLanguage.HINGLISH -> "Mujhe aapke phone mein $query app installed nahi mila."
            MyraLanguage.ENGLISH -> "I couldn't find $query installed on your device."
        }
        return CommandOutcome.Handled(spokenMessage = notFoundMsg, actionBadge = "APP NOT FOUND")
    }

    private fun scheduleQuickReminder(rawText: String, language: MyraLanguage): CommandOutcome {
        val minutesMatch = Regex("(\\d+)\\s*(?:min|minute|minutes|मिनट)").find(rawText.lowercase())
        val minutes = minutesMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 1440) ?: 5
        val triggerAtMillis = System.currentTimeMillis() + minutes * 60_000L

        val reminderNote = rawText
            .replace(Regex("(?i)remind me( in \\d+ \\w+)?( to)?"), "")
            .trim()
            .ifBlank { "Scheduled reminder from MYRA" }

        return try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            val intent = Intent(context, MyraReminderReceiver::class.java).apply {
                putExtra(MyraReminderReceiver.EXTRA_REMINDER_TEXT, reminderNote)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                (System.currentTimeMillis() % 10000).toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (alarmManager != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                }
            }

            val msg = when (language) {
                MyraLanguage.HINDI -> "ठीक है, मैंने $minutes मिनट बाद के लिए रिमाइंडर सेट कर दिया है।"
                MyraLanguage.HINGLISH -> "Done! Maine $minutes minutes baad ka reminder set kar diya hai."
                MyraLanguage.ENGLISH -> "Reminder set for $minutes minutes from now: $reminderNote."
            }
            CommandOutcome.Handled(
                spokenMessage = msg,
                actionBadge = "REMINDER IN ${minutes}M"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule reminder", e)
            openClockAlarm(language)
        }
    }

    private fun openClockAlarm(language: MyraLanguage): CommandOutcome {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val msg = when (language) {
                MyraLanguage.HINDI -> "अलार्म सेट करने के लिए घड़ी खोल रही हूँ।"
                MyraLanguage.HINGLISH -> "Alarm set karne ke liye Clock app open kar rahi hoon."
                MyraLanguage.ENGLISH -> "Opening Clock to set your alarm."
            }
            CommandOutcome.Handled(spokenMessage = msg, actionBadge = "ALARM SETUP")
        } catch (e: Exception) {
            CommandOutcome.Handled(
                spokenMessage = "Alarm app could not be opened directly.",
                actionBadge = "ALARM UNAVAILABLE"
            )
        }
    }
}
