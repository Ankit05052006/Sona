package com.sona.assistant

/** One line in the local screen-agent action log. */
data class ActionLogEntry(val atMillis: Long, val action: String, val allowed: Boolean)

/**
 * The local action log for the screen agent. It stays on the phone.
 * Pure Kotlin, so it has unit tests.
 */
object ActionLog {
    const val MAX = 100

    fun append(list: List<ActionLogEntry>, entry: ActionLogEntry): List<ActionLogEntry> =
        (list + entry).takeLast(MAX)

    fun encode(list: List<ActionLogEntry>): String = list.takeLast(MAX).joinToString("\n") { e ->
        "${e.atMillis}|${if (e.allowed) 1 else 0}|${oneLine(e.action)}"
    }

    fun decode(raw: String?): List<ActionLogEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split("\n").mapNotNull { row ->
            val parts = row.split("|", limit = 3)
            if (parts.size < 3) return@mapNotNull null
            val at = parts[0].toLongOrNull() ?: return@mapNotNull null
            val ok = when (parts[1]) {
                "1" -> true
                "0" -> false
                else -> return@mapNotNull null
            }
            val action = parts[2].trim()
            if (action.isBlank()) return@mapNotNull null
            ActionLogEntry(at, action, ok)
        }.takeLast(MAX)
    }

    private fun oneLine(text: String): String = text
        .replace(Regex("[\\r\\n]+"), " ")
        .replace("|", "/")
        .trim()
        .take(200)
}
