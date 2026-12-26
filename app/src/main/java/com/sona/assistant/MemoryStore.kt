package com.sona.assistant

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Persists the last 8 conversation turns, encrypted with SecurePrefs. The old plaintext
 *  store (sona_memory) is read once and moved to the encrypted store. */
object MemoryStore {
    private const val KEY = "memory_turns_v1"
    private const val OLD_FILE = "sona_memory"
    private const val OLD_KEY = "turns_json"

    private fun oldSp(c: Context) = c.getSharedPreferences(OLD_FILE, Context.MODE_PRIVATE)

    private fun raw(c: Context): String {
        SecurePrefs.get(c, KEY)?.let { return it }
        val old = oldSp(c).getString(OLD_KEY, "") ?: ""
        if (old.isNotBlank() && SecurePrefs.put(c, KEY, old)) {
            oldSp(c).edit().remove(OLD_KEY).apply()
        }
        return old
    }

    fun turns(c: Context): List<MemoryTurn> {
        val raw = raw(c)
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<MemoryTurn>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val text = item.optString("text")
                val fromSona = item.optBoolean("sona", false)
                if (text.isNotBlank()) out.add(MemoryTurn(fromSona, text))
            }
            MemoryWindow.trim(out)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun historyText(c: Context): String = MemoryWindow.historyText(turns(c))

    fun append(c: Context, turn: MemoryTurn) {
        val next = MemoryWindow.append(turns(c), turn)
        val arr = JSONArray(next.map { t ->
            JSONObject().apply {
                put("text", t.text)
                put("sona", t.fromSona)
            }
        })
        val json = arr.toString()
        if (!SecurePrefs.put(c, KEY, json)) {
            // Keystore failed. Keep the old plaintext store so the chat memory still works.
            oldSp(c).edit().putString(OLD_KEY, json).apply()
        }
        oldSp(c).edit().putLong("last_turn_at", System.currentTimeMillis()).apply()
    }

    /** Time of the last saved turn. Follow-ups use it for the short memory window. */
    fun lastTurnAt(c: Context): Long = oldSp(c).getLong("last_turn_at", 0L)

    fun clear(c: Context) {
        SecurePrefs.remove(c, KEY)
        oldSp(c).edit().remove(OLD_KEY).remove("last_turn_at").apply()
    }
}
