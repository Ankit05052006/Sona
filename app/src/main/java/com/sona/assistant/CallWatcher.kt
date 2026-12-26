package com.sona.assistant

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.app.NotificationCompat

/** Shows a Sona notification with a Reject button when the phone rings. */
class CallStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        if (intent.getStringExtra(TelephonyManager.EXTRA_STATE) != TelephonyManager.EXTRA_STATE_RINGING) return
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty()
        CallNotifier.show(context, number)
        CallNotifier.announce(context, number)
    }
}

/** Runs when the user taps Reject on the Sona call notification. */
class RejectActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reply = Actions.endCall(context)
        Log.i("SonaCall", reply)
        CallNotifier.cancel(context)
    }
}

object CallNotifier {
    const val CHANNEL = "sona_calls"
    private const val ID = 77

    fun show(c: Context, number: String) {
        val manager = c.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Lets Sona end a ringing call"
                setShowBadge(false)
            }
        )
        val reject = PendingIntent.getBroadcast(
            c, 1,
            Intent(c, RejectActionReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val who = if (number.isBlank()) "a private number" else number
        val notification = NotificationCompat.Builder(c, CHANNEL)
            .setContentTitle("Call from $who")
            .setContentText("Tap Reject to end it.")
            .setSmallIcon(R.drawable.ic_mic)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addAction(0, "Reject", reject)
            .build()
        try {
            manager.notify(ID, notification)
        } catch (e: Exception) {
            Log.w("SonaCall", "notify failed", e)
        }
    }

    fun cancel(c: Context) {
        c.getSystemService(NotificationManager::class.java)?.cancel(ID)
    }

    /** Ring broadcasts repeat; do not speak the same caller twice in this window. */
    private const val ANNOUNCE_GAP_MS = 8000L
    private var lastAnnounceAt = 0L
    private var lastAnnounceNumber = ""

    /** Speaks the caller name when the phone rings, unless the phone is locked or announce is off. */
    @Synchronized
    fun announce(c: Context, number: String) {
        try {
            if (!Prefs.callerAnnounce(c) || !Prefs.voiceOn(c)) return
            if (LockPrivacy.isSecureLocked(c)) return
            val now = SystemClock.elapsedRealtime()
            if (number == lastAnnounceNumber && now - lastAnnounceAt < ANNOUNCE_GAP_MS) return
            lastAnnounceNumber = number
            lastAnnounceAt = now
            val name = contactName(c, number)
            val who = name.ifBlank { if (number.isBlank()) "a private number" else number }
            Sona.init(c)
            SpeechOut.speak("Call from $who.", "en-US") {}
        } catch (e: Exception) {
            Log.w("SonaCall", "caller announce failed", e)
        }
    }

    private fun contactName(c: Context, number: String): String {
        if (number.isBlank()) return ""
        return try {
            c.contentResolver.query(
                Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { cur -> if (cur.moveToFirst()) cur.getString(0).orEmpty() else "" } ?: ""
        } catch (_: Exception) {
            ""
        }
    }
}

/** Route two for call reject: a screening role that drops calls from numbers not in contacts. */
class SonaScreeningService : CallScreeningService() {
    override fun onScreenCall(details: Call.Details) {
        // Before Android 10 only incoming calls reach a screening service.
        val incoming = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            details.callDirection == Call.Details.DIRECTION_INCOMING
        } else {
            true
        }
        val number = details.handle?.schemeSpecificPart.orEmpty()
        val blocked = CallRules.blocked(this, number)
        val reject = incoming && (blocked || (Prefs.rejectUnknown(this) && !isKnownContact(details.handle)))
        val builder = CallResponse.Builder()
            .setDisallowCall(reject)
            .setRejectCall(reject)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) builder.setSilenceCall(reject)
        val response = builder
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()
        respondToCall(details, response)
    }

    private fun isKnownContact(handle: Uri?): Boolean {
        val number = handle?.schemeSpecificPart ?: return false
        if (number.isBlank()) return false
        return try {
            contentResolver.query(
                Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
                arrayOf(ContactsContract.PhoneLookup._ID),
                null, null, null
            )?.use { it.moveToFirst() } ?: false
        } catch (e: Exception) {
            false
        }
    }
}
