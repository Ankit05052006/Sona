package com.sona.assistant

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.StatusBarNotification
import android.util.Log

/** Keeps a link to the notification listener and answers notification commands. */
object NotifyStore {
    private const val TAG = "SonaNotify"
    const val NEED_ACCESS =
        "Allow Notification access for Sona in Settings, then ask again."

    @Volatile
    private var service: SonaNotificationListener? = null

    fun attach(listener: SonaNotificationListener) {
        service = listener
    }

    fun detach(listener: SonaNotificationListener) {
        if (service === listener) service = null
    }

    fun available(): Boolean = service != null

    /** Newest first. Sona skips its own notifications and quiet ongoing ones. */
    fun recent(): List<NotifyItem> {
        val s = service ?: return emptyList()
        val active: Array<StatusBarNotification> = try {
            s.activeNotifications ?: emptyArray()
        } catch (e: Exception) {
            Log.w(TAG, "active notifications failed", e)
            return emptyList()
        }
        return active
            .filter { sbn ->
                sbn.packageName != "com.sona.assistant" &&
                    !sbn.isOngoing &&
                    (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
            }
            .sortedByDescending { it.postTime }
            .map { sbn -> itemOf(sbn) }
            .filter { it.title.isNotBlank() || it.text.isNotBlank() }
            .take(10)
    }

    private fun itemOf(sbn: StatusBarNotification): NotifyItem {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString().orEmpty()
        val canReply = sbn.notification.actions?.any { action ->
            action.remoteInputs?.isNotEmpty() == true
        } == true
        return NotifyItem(sbn.key, NotifyRules.appName(sbn.packageName), title.trim(), text.trim(), canReply)
    }

    fun readSummary(c: Context): String {
        if (Prefs.localOnly(c)) return NotifyRules.LOCAL_ONLY_READ
        if (!available()) return NEED_ACCESS
        return NotifyRules.summary(recent())
    }

    /** Finds the newest notification for a reply command. */
    fun findItem(who: String): NotifyItem? = NotifyRules.matchReply(recent(), who)

    /** Sends a reply through the notification's own reply button. */
    fun reply(c: Context, who: String, text: String): String {
        if (Prefs.localOnly(c)) return NotifyRules.LOCAL_ONLY_REPLY
        val s = service ?: return NEED_ACCESS
        if (text.isBlank()) return "What should I reply to $who?"
        val target = findItem(who) ?: return "I did not find a notification from $who."
        if (!target.canReply) return "That notification has no reply button, so I cannot reply to it."
        val sbn = try {
            s.activeNotifications?.firstOrNull { it.key == target.key }
        } catch (e: Exception) {
            Log.w(TAG, "reply lookup failed", e)
            null
        } ?: return "That notification is gone."
        val action = sbn.notification.actions?.firstOrNull { it.remoteInputs?.isNotEmpty() == true }
            ?: return "That notification has no reply button, so I cannot reply to it."
        return try {
            @Suppress("DEPRECATION")
            val intent = Intent()
            val bundle = Bundle()
            action.remoteInputs?.forEach { input ->
                bundle.putCharSequence(input.resultKey, text)
            }
            @Suppress("DEPRECATION")
            RemoteInput.addResultsToIntent(action.remoteInputs, intent, bundle)
            action.actionIntent.send(s, 0, intent)
            val name = target.title.ifBlank { target.app }
            "Reply sent to $name."
        } catch (e: Exception) {
            Log.w(TAG, "reply failed", e)
            "I could not send the reply."
        }
    }

}
