package com.sona.assistant

import java.util.Locale

/** Reads simple time words from a tool call. Pure Kotlin, so it has unit tests. */
object TimeWords {

    /** "6:30 pm", "6 am", "18:00" or "6" -> hour and minute. Null when unclear. */
    fun alarm(text: String): Pair<Int, Int>? {
        val t = text.lowercase(Locale.US).trim()
        val m = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(a\\.?m\\.?|p\\.?m\\.?)?").find(t) ?: return null
        var hour = m.groupValues[1].toIntOrNull() ?: return null
        val minute = m.groupValues[2].toIntOrNull() ?: 0
        val suffix = m.groupValues[3].replace(".", "")
        if (minute > 59) return null
        if (suffix == "pm" && hour < 12) hour += 12
        if (suffix == "am" && hour == 12) hour = 0
        if (hour > 23) return null
        return hour to minute
    }

    /** "5 minutes", "1 hour 30 minutes" or "90 seconds" -> seconds. Null when unclear. */
    fun seconds(text: String): Int? {
        val t = text.lowercase(Locale.US)
        var total = 0
        var found = false
        Regex("(\\d+)\\s*(hours?|hrs?|h\\b|minutes?|mins?|m\\b|seconds?|secs?|s\\b)")
            .findAll(t).forEach { m ->
                val n = m.groupValues[1].toIntOrNull() ?: return@forEach
                val unit = m.groupValues[2]
                total += when {
                    unit.startsWith("h") -> n * 3600
                    unit.startsWith("m") -> n * 60
                    else -> n
                }
                found = true
            }
        return if (found && total > 0) total else null
    }
}
