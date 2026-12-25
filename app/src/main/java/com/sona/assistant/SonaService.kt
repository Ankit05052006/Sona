package com.sona.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/** Keeps the process alive, with a visible notification, while Sona listens. */
class SonaService : Service() {

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Sona listening", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shown while Sona uses the microphone"
                    setShowBadge(false)
                }
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("Sona is listening")
            .setContentText("Tap to open Sona")
            .setSmallIcon(R.drawable.ic_mic)
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        return try {
            startForeground(1, notification)
            START_NOT_STICKY
        } catch (e: Exception) {
            // Android may block a second microphone service started from the background.
            // The command still works because WakeService holds the microphone service alive.
            Log.w(TAG, "startForeground failed", e)
            stopSelf()
            START_NOT_STICKY
        }
    }

    override fun onDestroy() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "sona_listen"
        private const val TAG = "SonaService"

        fun start(c: Context) {
            try {
                ContextCompat.startForegroundService(c, Intent(c, SonaService::class.java))
            } catch (e: Exception) {
                // Android 12+ can block a new microphone service from the background.
                // The command still works because WakeService keeps the microphone open.
                Log.w(TAG, "could not start listening service", e)
            }
        }

        fun stop(c: Context) {
            val intent = Intent(c, SonaService::class.java)
            c.stopService(intent)
        }
    }
}
