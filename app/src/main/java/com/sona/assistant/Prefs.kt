package com.sona.assistant

import android.content.Context
import org.json.JSONArray

/** Small key-value store for Sona settings. */
object Prefs {
    private const val NOTES_ENC = "notes_v1"
    private const val EXPENSES_ENC = "expenses_v1"

    // Notes, expenses, and personal facts: local-only data, capped so the file stays small.
    // They are stored encrypted with SecurePrefs. Old plaintext data is moved on first read.
    fun notes(c: Context): List<String> {
        SecurePrefs.get(c, NOTES_ENC)?.let { return decodeNotes(it) }
        val old = sp(c).getStringSet("notes", emptySet())?.toList().orEmpty()
        if (old.isNotEmpty() && SecurePrefs.put(c, NOTES_ENC, encodeNotes(old))) {
            sp(c).edit().remove("notes").apply()
        }
        return old
    }

    private fun decodeNotes(raw: String): List<String> = try {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    } catch (_: Exception) {
        emptyList()
    }

    private fun encodeNotes(list: List<String>): String = JSONArray(list).toString()

    fun addNote(c: Context, text: String) {
        val next = (notes(c) + text).takeLast(100)
        if (!SecurePrefs.put(c, NOTES_ENC, encodeNotes(next))) {
            // Keystore failed. Keep a plaintext copy so the note is not lost.
            sp(c).edit().putStringSet("notes", next.toSet()).apply()
        }
    }

    fun expenses(c: Context): List<Pair<Double, String>> {
        val raw = SecurePrefs.get(c, EXPENSES_ENC) ?: run {
            val old = sp(c).getString("expenses", "") ?: ""
            if (old.isNotBlank() && SecurePrefs.put(c, EXPENSES_ENC, old)) {
                sp(c).edit().remove("expenses").apply()
            }
            old
        }
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { part ->
            val bits = part.split("|", limit = 2)
            val amount = bits.getOrNull(0)?.toDoubleOrNull() ?: return@mapNotNull null
            amount to bits.getOrNull(1).orEmpty()
        }
    }

    fun addExpense(c: Context, amount: Double, item: String) {
        val next = (expenses(c) + (amount to item)).takeLast(200)
        val raw = next.joinToString(";") { "${it.first}|${it.second}" }
        if (!SecurePrefs.put(c, EXPENSES_ENC, raw)) {
            sp(c).edit().putString("expenses", raw).apply()
        }
    }
    fun setFact(c: Context, relation: String, name: String) {
        // Encrypted store is the source. Plaintext fallback only if the Keystore fails.
        if (SecurePrefs.putFact(c, relation, name)) {
            sp(c).edit().remove("fact_$relation").apply()
        } else {
            sp(c).edit().putString("fact_$relation", name).apply()
        }
    }
    fun fact(c: Context, relation: String): String? {
        SecurePrefs.getFact(c, relation)?.let { return it }
        val plain = sp(c).getString("fact_$relation", null)?.takeIf { it.isNotBlank() } ?: return null
        // Migrate the old plaintext fact; keep it only if encryption fails.
        if (SecurePrefs.putFact(c, relation, plain)) {
            sp(c).edit().remove("fact_$relation").apply()
        }
        return plain
    }
    fun allFacts(c: Context): Map<String, String> {
        val out = mutableMapOf<String, String>()
        SecurePrefs.allFacts(c).forEach { (k, v) -> out["fact_$k"] = v }
        sp(c).all.filterKeys { it.startsWith("fact_") }.forEach { (k, v) ->
            out[k] = v?.toString().orEmpty()
        }
        return out
    }

    private const val FILE = "sona_prefs"
    const val LANG_EN = "en-US"
    const val LANG_HI = "hi-IN"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun userName(c: Context): String = sp(c).getString("user_name", "") ?: ""

    fun setUserName(c: Context, v: String) {
        sp(c).edit().putString("user_name", v).apply()
    }

    fun voiceOn(c: Context): Boolean = sp(c).getBoolean("voice_on", true)

    fun setVoiceOn(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("voice_on", v).apply()
    }

    /** Key typed in Settings for the chosen AI service. Empty when the user has not added one. */
    fun userApiKey(c: Context): String = userApiKeyFor(c, aiProvider(c))

    /** Key saved for one AI service. Each service keeps its own key. Falls back to the migrated plaintext slot. */
    fun userApiKeyFor(c: Context, providerId: String): String {
        SecurePrefs.get(c, "api_key_$providerId")?.takeIf { it.isNotBlank() }?.let { return it }
        val prefs = sp(c)
        val own = prefs.getString("api_key_$providerId", "") ?: ""
        if (own.isNotBlank()) {
            // Keep the plaintext copy if encrypted storage fails, so the key is never lost.
            if (SecurePrefs.put(c, "api_key_$providerId", own)) {
                prefs.edit().remove("api_key_$providerId").apply()
            }
            return own
        }
        // The old single key slot was always BytePlus.
        if (providerId == "byteplus") {
            val legacy = prefs.getString("api_key", "") ?: ""
            if (legacy.isNotBlank()) {
                // Read back what we wrote; keep the legacy plaintext only if storage failed.
                if (SecurePrefs.put(c, "api_key_byteplus", legacy)) {
                    val check = SecurePrefs.get(c, "api_key_byteplus")
                    if (check == legacy) prefs.edit().remove("api_key").apply() else return legacy
                }
            }
            return legacy
        }
        return ""
    }

    /** Saves the key under the chosen AI service, encrypted. Keeps the plaintext copy only if encryption fails. */
    fun setApiKey(c: Context, v: String) {
        val providerId = aiProvider(c)
        val encrypted = SecurePrefs.put(c, "api_key_$providerId", v)
        val edit = sp(c).edit()
        if (encrypted) {
            edit.remove("api_key_$providerId")
            if (providerId == "byteplus") edit.remove("api_key")
        } else {
            // Fallback: keep the plaintext so the user does not lose their key.
            edit.putString("api_key_$providerId", v)
            if (providerId == "byteplus") edit.putString("api_key", v)
        }
        edit.apply()
    }

    /** Key typed in Settings, or empty. No key is built into the APK. */
    fun apiKey(c: Context): String = userApiKeyFor(c, aiProvider(c)).trim()

    /**
     * Which AI service the key belongs to: gemini, groq, or byteplus.
     * A key saved before this setting existed stays on BytePlus, where it was made.
     */
    fun aiProvider(c: Context): String {
        val prefs = sp(c)
        val saved = prefs.getString("ai_provider", null)
        val legacyKey = prefs.getString("api_key", "") ?: ""
        val hasKey = legacyKey.isNotBlank()
        val provider = AiProviders.resolveProvider(saved, hasKey)
        if (saved == null) prefs.edit().putString("ai_provider", provider).apply()
        return provider
    }

    fun setAiProvider(c: Context, v: String) {
        sp(c).edit().putString("ai_provider", v).apply()
    }

    /** Model name typed in Settings. Empty means the provider's default. */
    fun aiModel(c: Context): String = sp(c).getString("ai_model", "") ?: ""

    fun setAiModel(c: Context, v: String) {
        sp(c).edit().putString("ai_model", v.trim()).apply()
    }

    /** Licence server address. When set, the app sends model calls through it. */
    fun serverUrl(c: Context): String = sp(c).getString("server_url", "") ?: ""

    fun setServerUrl(c: Context, v: String) {
        sp(c).edit().putString("server_url", v).apply()
    }

    fun language(c: Context): String = sp(c).getString("language", LANG_EN) ?: LANG_EN

    fun setLanguage(c: Context, v: String) {
        sp(c).edit().putString("language", v).apply()
    }

    /** True after the user has seen the microphone notice before the permission ask. */
    fun micNoticeShown(c: Context): Boolean = sp(c).getBoolean("mic_notice_shown", false)

    fun setMicNoticeShown(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("mic_notice_shown", v).apply()
    }

    /** True after the onboarding flow has been shown. Used to skip the notice on subsequent starts. */
    fun onboardingSeen(c: Context): Boolean = sp(c).getBoolean("onboarding_seen", false)

    fun setOnboardingSeen(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("onboarding_seen", v).apply()
    }

    /** Last city used for weather, so "what is the weather" works after "weather in Delhi". */
    fun lastCity(c: Context): String = sp(c).getString("last_city", "") ?: ""

    fun setLastCity(c: Context, v: String) {
        sp(c).edit().putString("last_city", v.trim().take(60)).apply()
    }

    /** True when the user turned on the "Hey Sona" wake word. Off by default. */
    fun wakeEnabled(c: Context): Boolean = sp(c).getBoolean("wake_enabled", false)

    fun setWakeEnabled(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("wake_enabled", v).apply()
    }

    fun rejectUnknown(c: Context): Boolean = sp(c).getBoolean("reject_unknown", false)

    fun setRejectUnknown(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("reject_unknown", v).apply()
    }

    /** Blocked number prefixes, comma separated: "+92,080". */
    fun blockedPrefixes(c: Context): Set<String> =
        (sp(c).getString("blocked_prefixes", "") ?: "")
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    fun setBlockedPrefixes(c: Context, values: Set<String>) {
        sp(c).edit().putString("blocked_prefixes", values.joinToString(",")).apply()
    }

    /** True when local-only mode is on: no network calls, all device commands still work. */
    fun localOnly(c: Context): Boolean = sp(c).getBoolean("local_only", false)

    fun setLocalOnly(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("local_only", v).apply()
    }

    /** True when the user asked Sona to swap orb motion for static colour. */
    fun reduceMotion(c: Context): Boolean = sp(c).getBoolean("reduce_motion", false)

    fun setReduceMotion(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("reduce_motion", v).apply()
    }

    /** Last problem the app saw, for the report screen. */
    fun lastError(c: Context): String = sp(c).getString("last_error", "") ?: ""

    fun setLastError(c: Context, v: String) {
        sp(c).edit().putString("last_error", v.take(300)).apply()
    }

    /** Alarm volume saved before find-my-phone raises it to max. -1 = none saved. */
    fun findSavedVolume(c: Context): Int = sp(c).getInt("find_saved_volume", -1)

    fun setFindSavedVolume(c: Context, v: Int) {
        sp(c).edit().putInt("find_saved_volume", v).apply()
    }

    /** True when the user asked for larger text on screen. */
    fun largeText(c: Context): Boolean = sp(c).getBoolean("large_text", false)

    fun setLargeText(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("large_text", v).apply()
    }

    /** True when the user opted in to the direct build's screen agent. Off by default. */
    fun screenAgentConsent(c: Context): Boolean = sp(c).getBoolean("screen_agent_consent", false)

    fun setScreenAgentConsent(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("screen_agent_consent", v).apply()
    }

    /** Local action log for the screen agent. It stays on the phone. */
    fun screenLog(c: Context): String = sp(c).getString("screen_log", "") ?: ""

    fun setScreenLog(c: Context, v: String) {
        sp(c).edit().putString("screen_log", v.take(20000)).apply()
    }

    /** Recent chat lines, encrypted when the Keystore works. */
    fun chatHistory(c: Context): String =
        SecurePrefs.get(c, "chat_history") ?: sp(c).getString("chat_history", "") ?: ""

    fun setChatHistory(c: Context, v: String) {
        if (v.isBlank()) {
            SecurePrefs.remove(c, "chat_history")
            sp(c).edit().remove("chat_history").apply()
            return
        }
        if (SecurePrefs.put(c, "chat_history", v)) {
            sp(c).edit().remove("chat_history").apply()
        } else {
            sp(c).edit().putString("chat_history", v.take(20000)).apply()
        }
    }

    /** Routines the user made, encrypted when the Keystore works. */
    fun customRoutines(c: Context): List<CustomRoutine> {
        val raw = SecurePrefs.get(c, "custom_routines")
            ?: sp(c).getString("custom_routines", "")
            ?: ""
        return CustomRoutines.decode(raw)
    }

    fun setCustomRoutines(c: Context, list: List<CustomRoutine>) {
        val raw = CustomRoutines.encode(list)
        if (SecurePrefs.put(c, "custom_routines", raw)) {
            sp(c).edit().remove("custom_routines").apply()
        } else {
            sp(c).edit().putString("custom_routines", raw).apply()
        }
    }
}
