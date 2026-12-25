package com.sona.assistant

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/** After a restart, turn "Hey Sona" back on when the user had it on. */
class WakeBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = context.applicationContext
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        try {
            if (!Prefs.wakeEnabled(c) || !Permissions.granted(c, Manifest.permission.RECORD_AUDIO)) return
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                // Older Android lets the wake service start at boot.
                WakeService.start(c)
            } else {
                // Android 11 and newer block a microphone service from starting at boot.
                // Ask the user to tap a notification instead.
                WakeService.notifyRestartNeeded(c)
            }
        } catch (e: Exception) {
            Log.w(TAG, "boot start failed", e)
        }
    }

    companion object {
        private const val TAG = "SonaWakeBoot"
    }
}
