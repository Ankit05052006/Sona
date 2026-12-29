package com.sona.assistant

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** After a restart, turn the wake word back on when the user had it on. */
class WakeBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = context.applicationContext
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        try {
            if (!Prefs.wakeEnabled(c) || !Permissions.granted(c, Manifest.permission.RECORD_AUDIO)) return
            // Try to start at once. Older Android allows it, and a default assistant is exempt.
            if (WakeService.start(c)) return
            // Android blocked it. Ask the user to tap the notification to turn the wake word on.
            WakeService.notifyRestartNeeded(c)
        } catch (e: Exception) {
            Log.w(TAG, "boot start failed", e)
            WakeService.notifyRestartNeeded(c)
        }
    }

    companion object {
        private const val TAG = "SonaWakeBoot"
    }
}
