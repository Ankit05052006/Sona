package com.sona.assistant

import java.util.Locale

/** Spoken reminder actions: list, edit and delete. Pure Kotlin, so it has unit tests. */
sealed class ReminderCommand {
    object ListAll : ReminderCommand()
    data class Delete(val index: Int?, val text: String?, val all: Boolean) : ReminderCommand()
    data class Edit(val index: Int?, val rest: String) : ReminderCommand()
}

object ReminderCommands {

    fun parse(raw: String): ReminderCommand? {
        val t = raw.lowercase(Locale.US).trim().trim('.', '!', '?', ',')
        if (t.isBlank()) return null
        val actionStart = Regex("""^(?:delete|remove|cancel|clear|edit|change|update|rename|move|remind)\b""").containsMatchIn(t)
        val listWord = Regex("""\b(list|show|see|what|tell me)\b.*\breminders?\b""").containsMatchIn(t)
        val plainList = t == "reminders" || t == "my reminders" || t == "the reminders" || t == "reminder list"
        if (!actionStart && (plainList || listWord)) {
            return ReminderCommand.ListAll
        }

        Regex("""^(?:delete|remove|cancel|clear)\s+(?:all\s+)?(?:my\s+|the\s+)?reminders?\b(.*)$""").find(t)?.let { m ->
            val rest = m.groupValues[1].trim()
            if (Regex("""\ball\b""").containsMatchIn(t)) return ReminderCommand.Delete(null, null, true)
            val num = Regex("""^(?:number\s+|no\.?\s*|#\s*)?(\d+)$""").find(rest)
            if (num != null) return ReminderCommand.Delete(num.groupValues[1].toIntOrNull(), null, false)
            val text = rest.removePrefix("to ").removePrefix("about ").removePrefix("for ").trim()
            return ReminderCommand.Delete(null, text.ifBlank { null }, false)
        }

        Regex("""^(?:edit|change|update|rename|move)\s+(?:my\s+|the\s+)?reminders?\b(.*)$""").find(t)?.let { m ->
            var rest = m.groupValues[1].trim()
            var index: Int? = null
            Regex("""^(?:number\s+|no\.?\s*|#\s*)?(\d+)\b\s*(.*)$""").find(rest)?.let { n ->
                index = n.groupValues[1].toIntOrNull()
                rest = n.groupValues[2].trim()
            }
            rest = rest
                .removePrefix("time ")
                .removePrefix("message ")
                .removePrefix("text ")
                .removePrefix("name ")
                .trim()
                .removePrefix("to ")
                .trim()
            return ReminderCommand.Edit(index, rest)
        }

        return null
    }
}
