package com.sona.assistant

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.util.Base64

/** One scheduled reminder. Kept encrypted on the phone. */
data class Reminder(val id: Long, val atMillis: Long, val message: String)

/** Where the encoded reminder list is kept. Production uses encrypted storage only. */
interface ReminderStore {
    fun read(c: Context): String?
    fun write(c: Context, value: String): Boolean
    fun clear(c: Context)
}

/** Two encrypted slots: the primary store and an encrypted backup with its own Keystore key.
 *  No plaintext reminder data is ever written. */
object EncryptedReminderStore : ReminderStore {
    private const val PRIMARY = "reminders_v1"
    private const val BACKUP = "reminders_backup_v1"

    override fun read(c: Context): String? {
        SecurePrefs.get(c, PRIMARY)?.takeIf { it.isNotBlank() }?.let { return it }
        return SecurePrefs.getBackup(c, BACKUP)?.takeIf { it.isNotBlank() }
    }

    override fun write(c: Context, value: String): Boolean {
        val primaryOk = SecurePrefs.put(c, PRIMARY, value)
        val backupOk = SecurePrefs.putBackup(c, BACKUP, value)
        return primaryOk || backupOk
    }

    override fun clear(c: Context) {
        SecurePrefs.remove(c, PRIMARY)
        SecurePrefs.removeBackup(c, BACKUP)
    }
}

/** Stores reminders and asks Android to wake the phone at the right time. */
object Reminders {
    private const val TAG = "SonaReminders"
    private const val LEGACY_KEY = "reminders_json"
    const val EXTRA_ID = "reminder_id"
    const val EXTRA_MESSAGE = "reminder_message"

    /** Replaced with an in-memory store in unit tests. */
    @Volatile
    internal var store: ReminderStore = EncryptedReminderStore

    private fun prefs(c: Context) = c.getSharedPreferences("sona_prefs", Context.MODE_PRIVATE)

    /** Encrypted data first. If only old plaintext data exists, read it and move it to
     *  encrypted storage. If encryption fails, the old data stays readable and is not deleted. */
    private fun raw(c: Context): String {
        store.read(c)?.takeIf { it.isNotBlank() }?.let { return it }
        val legacy = prefs(c).getString(LEGACY_KEY, "") ?: ""
        if (legacy.isBlank()) return ""
        // Write in the current format, so old JSON lists become the normal encoded list too.
        val decoded = decode(legacy)
        if (decoded.isNotEmpty() && store.write(c, encode(decoded))) {
            prefs(c).edit().remove(LEGACY_KEY).apply()
        }
        return legacy
    }

    // One reminder per line: id<tab>time<tab>base64 text. Simple and safe for any text.
    private fun encode(list: List<Reminder>): String = list.joinToString("\n") { r ->
        val text = Base64.getEncoder().encodeToString(r.message.toByteArray(Charsets.UTF_8))
        "${r.id}\t${r.atMillis}\t$text"
    }

    private fun decode(raw: String): List<Reminder> {
        if (raw.isBlank()) return emptyList()
        val out = ArrayList<Reminder>()
        raw.split("\n").forEach { line ->
            val parts = line.split("\t")
            if (parts.size != 3) return@forEach
            val id = parts[0].toLongOrNull() ?: return@forEach
            val at = parts[1].toLongOrNull() ?: return@forEach
            val msg = try {
                String(Base64.getDecoder().decode(parts[2]), Charsets.UTF_8).trim()
            } catch (_: Exception) {
                ""
            }
            if (id >= 0 && at > 0 && msg.isNotBlank()) out.add(Reminder(id, at, msg))
        }
        if (out.isNotEmpty()) return out.sortedBy { it.atMillis }
        // Old plaintext data from early builds used a JSON list: [{"id":..,"at":..,"msg":".."}].
        return decodeOldJson(raw).sortedBy { it.atMillis }
    }

    private fun decodeOldJson(raw: String): List<Reminder> {
        if (!raw.trimStart().startsWith("[")) return emptyList()
        val out = ArrayList<Reminder>()
        Regex("""\{[^{}]*\}""").findAll(raw).forEach { m ->
            val obj = m.value
            val id = Regex(""""id"\s*:\s*(\d+)""").find(obj)?.groupValues?.get(1)?.toLongOrNull() ?: return@forEach
            val at = Regex(""""at"\s*:\s*(\d+)""").find(obj)?.groupValues?.get(1)?.toLongOrNull() ?: return@forEach
            val msgRaw = Regex(""""msg"\s*:\s*"((?:[^"\\]|\\.)*)"""").find(obj)?.groupValues?.get(1) ?: return@forEach
            val msg = msgRaw.replace("\\\"", "\"").replace("\\\\", "\\").replace("\\/", "/").trim()
            if (at > 0 && msg.isNotBlank()) out.add(Reminder(id, at, msg))
        }
        return out
    }

    /** Saves to encrypted storage only. Returns false when encryption is not available. */
    private fun save(c: Context, list: List<Reminder>): Boolean {
        val ok = if (list.isEmpty()) {
            store.clear(c)
            true
        } else {
            store.write(c, encode(list))
        }
        if (ok && prefs(c).contains(LEGACY_KEY)) {
            prefs(c).edit().remove(LEGACY_KEY).apply()
        }
        return ok
    }

    /** All reminders, sorted by time. */
    fun all(c: Context): List<Reminder> = decode(raw(c))

    /** Adds a reminder and sets the alarm. False when it could not be saved. */
    fun add(c: Context, atMillis: Long, message: String): Boolean {
        val list = all(c)
        val id = (list.maxOfOrNull { it.id } ?: 0L) + 1L
        val r = Reminder(id, atMillis, message.trim().ifBlank { "Reminder" })
        if (!save(c, list + r)) return false
        schedule(c, r)
        return true
    }

    /** Changes the time or text of a reminder and sets the alarm again. */
    fun update(c: Context, id: Long, atMillis: Long, message: String): Boolean {
        val list = all(c)
        val next = list.map {
            if (it.id == id) Reminder(id, atMillis, message.trim().ifBlank { "Reminder" }) else it
        }
        if (!save(c, next)) return false
        next.firstOrNull { it.id == id }?.let { schedule(c, it) }
        return true
    }

    fun delete(c: Context, id: Long): Boolean {
        val list = all(c)
        if (list.none { it.id == id }) return true
        if (!save(c, list.filterNot { it.id == id })) return false
        cancel(c, id)
        return true
    }

    /** Sets alarms again for every saved reminder. Used after a reboot or an app update. */
    fun rescheduleAll(c: Context) {
        all(c).forEach { schedule(c, it) }
    }

    private fun pendingIntent(c: Context, r: Reminder): PendingIntent {
        val intent = Intent(c, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FIRE
            putExtra(EXTRA_ID, r.id)
            putExtra(EXTRA_MESSAGE, r.message)
        }
        return PendingIntent.getBroadcast(
            c, r.id.toInt(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    fun schedule(c: Context, r: Reminder) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        try {
            val pi = pendingIntent(c, r)
            // A reminder that became overdue (for example after a reboot) still fires soon.
            val at = ReminderRules.alarmTime(r.atMillis, System.currentTimeMillis())
            val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (exactAllowed) {
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                    return
                } catch (e: SecurityException) {
                    Log.w(TAG, "exact alarm refused, using inexact", e)
                }
            }
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: Exception) {
            Log.w(TAG, "could not set reminder alarm", e)
        }
    }

    fun cancel(c: Context, id: Long) {
        try {
            val pi = PendingIntent.getBroadcast(
                c, id.toInt(),
                Intent(c, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FIRE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            c.getSystemService(AlarmManager::class.java)?.cancel(pi)
            pi.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "could not cancel reminder alarm", e)
        }
    }
}
