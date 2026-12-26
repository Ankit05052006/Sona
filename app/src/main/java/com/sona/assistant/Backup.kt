package com.sona.assistant

import android.content.Context

/** Result of a restore attempt. [ok] is true only when the file was opened and applied. */
data class BackupRestoreResult(val message: String, val ok: Boolean)

/** Saves and restores local Sona data to a file. API keys are never included. */
object Backup {

    /** [password] empty saves plain text. Non-empty encrypts the file with AES-GCM. */
    fun export(c: Context, password: String = ""): String {
        val settings = linkedMapOf(
            "user_name" to Prefs.userName(c),
            "language" to Prefs.language(c),
            "speech_rate" to Prefs.speechRate(c).toString(),
            "whisper_mode" to Prefs.whisperMode(c).toString(),
            "caller_announce" to Prefs.callerAnnounce(c).toString(),
            "simple_mode" to Prefs.simpleMode(c).toString(),
            "local_only" to Prefs.localOnly(c).toString(),
            "reduce_motion" to Prefs.reduceMotion(c).toString(),
            "large_text" to Prefs.largeText(c).toString(),
            "prefer_offline_speech" to Prefs.preferOfflineSpeech(c).toString(),
            "ai_provider" to Prefs.aiProvider(c),
            "ai_model" to Prefs.aiModel(c),
            "server_url" to Prefs.serverUrl(c)
        )
        val facts = LinkedHashMap<String, String>()
        Prefs.allFacts(c).forEach { (k, v) -> facts[k.removePrefix("fact_")] = v }
        val reminders = Reminders.all(c).map { BackupReminder(it.atMillis, it.message) }
        val data = BackupData(
            settings = BackupRules.safeSettings(settings),
            notes = Prefs.notes(c),
            expenses = Prefs.expenses(c),
            facts = facts,
            aliases = Prefs.contactAliases(c),
            favourites = Prefs.favourites(c),
            skills = Prefs.customSkills(c),
            reminders = reminders
        )
        return if (password.isEmpty()) BackupCodec.encode(data)
        else BackupCodec.encodeLocked(data, password)
    }

    /** Applies a backup file. Old reminders are skipped so they do not all ring at once. */
    fun restore(c: Context, raw: String, password: String = ""): String =
        restoreResult(c, raw, password).message

    fun restoreResult(c: Context, raw: String, password: String = ""): BackupRestoreResult {
        val data = when (val opened = BackupCodec.open(raw, password.ifEmpty { null })) {
            is BackupOpen.Ok -> opened.data
            BackupOpen.NeedPassword -> return BackupRestoreResult(
                "This backup is locked. Type its password in the backup password box, then restore again.", false
            )
            BackupOpen.WrongPassword -> return BackupRestoreResult(
                "Wrong backup password. Nothing was changed.", false
            )
            BackupOpen.BadFile -> return BackupRestoreResult("That file is not a Sona backup.", false)
        }
        val validProviders = AiProviders.all.map { it.id }.toSet()
        val s = BackupRules.safeSettings(data.settings)
        if (s.containsKey("user_name")) Prefs.setUserName(c, s["user_name"].orEmpty())
        if (s.containsKey("language")) {
            Prefs.setLanguage(c, s["language"].orEmpty().ifBlank { Prefs.LANG_EN })
            SpeechOut.setLanguage(Prefs.language(c))
        }
        s["speech_rate"]?.toFloatOrNull()?.let { Prefs.setSpeechRate(c, it) }
        s["whisper_mode"]?.toBooleanStrictOrNull()?.let { Prefs.setWhisperMode(c, it) }
        s["caller_announce"]?.toBooleanStrictOrNull()?.let { Prefs.setCallerAnnounce(c, it) }
        s["simple_mode"]?.toBooleanStrictOrNull()?.let { Prefs.setSimpleMode(c, it) }
        s["local_only"]?.toBooleanStrictOrNull()?.let { Prefs.setLocalOnly(c, it) }
        s["reduce_motion"]?.toBooleanStrictOrNull()?.let { Prefs.setReduceMotion(c, it) }
        s["large_text"]?.toBooleanStrictOrNull()?.let { Prefs.setLargeText(c, it) }
        s["prefer_offline_speech"]?.toBooleanStrictOrNull()?.let { Prefs.setPreferOfflineSpeech(c, it) }
        BackupRules.providerOrNull(s["ai_provider"], validProviders)?.let { Prefs.setAiProvider(c, it) }
        if (s.containsKey("ai_model")) Prefs.setAiModel(c, s["ai_model"].orEmpty())
        if (s.containsKey("server_url")) Prefs.setServerUrl(c, s["server_url"].orEmpty())

        Prefs.setNotes(c, data.notes)
        Prefs.setExpenses(c, data.expenses)
        // Restore replaces the whole fact list; old facts that are not in the backup are removed.
        Prefs.replaceFacts(c, data.facts)
        Prefs.setContactAliases(c, data.aliases)
        Prefs.setFavourites(c, data.favourites.take(Favourites.MAX))
        Prefs.setCustomSkills(c, data.skills)

        val now = System.currentTimeMillis()
        val plan = BackupRules.planRestore(data, now, validProviders)
        Reminders.all(c).forEach { Reminders.delete(c, it.id) }
        var added = 0
        plan.reminders.forEach { r ->
            if (Reminders.add(c, r.atMillis, r.message)) added++
        }
        val skipped = plan.skippedOld
        val reminderText = when {
            added == 0 && skipped == 0 -> ""
            skipped > 0 -> " $added reminders restored. $skipped old reminders were skipped."
            else -> " $added reminders restored."
        }
        return BackupRestoreResult(
            "Backup restored. Close and reopen Sona to see all changes.$reminderText", true
        )
    }
}
