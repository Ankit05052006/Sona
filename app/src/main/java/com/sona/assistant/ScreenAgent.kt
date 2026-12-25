package com.sona.assistant

import android.content.Context
import android.util.Log

/**
 * The bridge to the optional screen agent. The agent service exists only in the
 * direct build flavor, so the play build cannot use it at all.
 */
object ScreenAgent {
    private const val TAG = "SonaScreenAgent"

    private fun serviceClass(): Class<*>? = try {
        Class.forName("com.sona.assistant.ScreenAgentService")
    } catch (_: Throwable) {
        null
    }

    /** Runs one screen command after the user said yes. */
    fun run(c: Context, raw: String): String {
        if (!BuildConfig.SCREEN_CONTROL) return "This build does not have screen control."
        if (!Prefs.screenAgentConsent(c)) return "Turn on Screen control in Settings first."
        val cls = serviceClass() ?: return "This build does not have screen control."
        return try {
            val method = cls.getMethod("runCommand", Context::class.java, String::class.java)
            method.invoke(null, c, raw) as? String ?: "I could not do that."
        } catch (e: Exception) {
            Log.w(TAG, "screen command failed", e)
            "I could not control the screen."
        }
    }

    /** Adds one line to the local action log. It never leaves the phone. */
    fun log(c: Context, action: String, allowed: Boolean) {
        val old = ActionLog.decode(Prefs.screenLog(c))
        val next = ActionLog.append(old, ActionLogEntry(System.currentTimeMillis(), action, allowed))
        Prefs.setScreenLog(c, ActionLog.encode(next))
    }
}
