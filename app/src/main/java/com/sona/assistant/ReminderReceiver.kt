package com.sona.assistant

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat

/** Runs at the reminder time: shows the reminder and removes it from the list. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = context.applicationContext
        val id = intent.getLongExtra(Reminders.EXTRA_ID, -1L)
        val message = intent.getStringExtra(Reminders.EXTRA_MESSAGE)?.takeIf { it.isNotBlank() } ?: "Reminder"
        try {
            if (id >= 0L) Reminders.delete(c, id)
        } catch (e: Exception) {
            Log.w(TAG, "could not remove reminder", e)
        }
        try {
            val manager = c.getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Sona reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Reminders you set with Sona"
                    setShowBadge(true)
                }
            )
            val open = PendingIntent.getActivity(
                c, 0,
                Intent(c, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            // The lock screen shows only a generic text, never the reminder itself.
            val public = NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_mic)
                .setContentTitle("Sona reminder")
                .setContentText("Unlock your phone to see your reminder.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            val notification = NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_mic)
                .setContentTitle("Reminder")
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(public)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            manager.notify(NOTIFICATION_BASE + (id % 1000).toInt(), notification)
        } catch (e: Exception) {
            Log.w(TAG, "could not show reminder", e)
        }
    }

    companion object {
        private const val TAG = "SonaReminder"
        private const val CHANNEL = "sona_reminders"
        private const val NOTIFICATION_BASE = 10000
        const val ACTION_FIRE = "com.sona.assistant.action.REMINDER"
    }
}

/** After a reboot, Android forgets alarms. This sets them again from the saved list. */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.MY_PACKAGE_REPLACED" ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            try {
                Reminders.rescheduleAll(context.applicationContext)
            } catch (_: Exception) {
            }
        }
    }
}
