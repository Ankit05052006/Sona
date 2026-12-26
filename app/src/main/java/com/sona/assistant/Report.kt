package com.sona.assistant

import android.content.Context
import android.os.Build
import android.speech.SpeechRecognizer

/** A short plain text report the user can send to you when something fails. */
object Report {

    fun build(c: Context): String {
        val lines = StringBuilder()
        lines.appendLine("Sona report")
        lines.appendLine("when: " + java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date()))
        lines.appendLine("app: " + BuildConfig.VERSION_NAME)
        lines.appendLine("android: " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")")
        lines.appendLine("phone: " + Build.MANUFACTURER + " " + Build.MODEL)
        lines.appendLine("licence id: " + Install.id(c))
        lines.appendLine()
        lines.appendLine("permissions")
        Permissions.all.forEach { (permission, label) ->
            lines.appendLine("  " + label + ": " + if (Permissions.granted(c, permission)) "on" else "off")
        }
        lines.appendLine()
        lines.appendLine("voice")
        lines.appendLine("  speech input: " + if (SpeechRecognizer.isRecognitionAvailable(c)) "available" else "missing")
        lines.appendLine("  voice engine: " + if (SpeechOut.isReady()) "ready" else "not ready")
        lines.appendLine("  language: " + Prefs.language(c))
        lines.appendLine()
        lines.appendLine("assistant")
        lines.appendLine("  default assistant: " + when (Permissions.assistantRoleHeld(c)) {
            true -> "on"
            false -> "off"
            null -> "not available"
        })
        lines.appendLine("  lock screen: " + if (LockPrivacy.isSecureLocked(c)) "locked" else "unlocked")
        lines.appendLine()
        lines.appendLine("brain")
        val providerId = Prefs.aiProvider(c)
        lines.appendLine("  ai service: " + AiProviders.byId(providerId).label)
        lines.appendLine("  model: " + AiProviders.modelFor(providerId, Prefs.aiModel(c)))
        lines.appendLine("  key in app file: no")
        lines.appendLine("  key in settings: " + if (Prefs.userApiKey(c).isBlank()) "no" else "yes")
        lines.appendLine("  server: " + if (Prefs.serverUrl(c).isBlank()) "not set" else Prefs.serverUrl(c))
        lines.appendLine()
        lines.appendLine("calls")
        lines.appendLine("  reject unknown: " + Prefs.rejectUnknown(c))
        lines.appendLine("  screening role: " + when (Permissions.screeningRoleHeld(c)) {
            true -> "on"
            false -> "off"
            null -> "not available"
        })
        lines.appendLine("  blocked numbers: " + CallRules.list(c).joinToString(", ").ifBlank { "none" })
        lines.appendLine()
        lines.appendLine("wake word")
        lines.appendLine("  enabled: " + Prefs.wakeEnabled(c))
        lines.appendLine("  open from background: " + if (Permissions.canOpenFromBackground(c)) "on" else "off")
        lines.appendLine("  battery optimisation off: " + if (Permissions.ignoresBatteryOptimisation(c)) "yes" else "no")
        lines.appendLine()
        lines.appendLine("more abilities")
        lines.appendLine("  notification access: " + if (Permissions.notificationListenerEnabled(c)) "on" else "off")
        lines.appendLine("  modify system settings: " + if (Permissions.canWriteSettings(c)) "on" else "off")
        lines.appendLine("  custom routines: " + Prefs.customRoutines(c).joinToString(", ").ifBlank { "none" })
        lines.appendLine()
        lines.appendLine("build")
        lines.appendLine("  edition: " + (if (BuildConfig.SCREEN_CONTROL) "direct" else "play"))
        lines.appendLine("  screen control consent: " + Prefs.screenAgentConsent(c))
        lines.appendLine("  action log lines: " + ActionLog.decode(Prefs.screenLog(c)).size)
        lines.appendLine()
        lines.appendLine("last error: " + Prefs.lastError(c).ifBlank { "none" })
        return lines.toString()
    }

    /** The id the licence server knows this install by. Add it to licenses.txt. */
    fun licenceId(c: Context): String = Install.id(c)
}
