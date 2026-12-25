package com.sona.assistant

/**
 * Saves and loads the chat lines in a simple text format.
 * Pure Kotlin, so it has unit tests. Lines are capped so the file stays small.
 */
object ChatHistory {
    const val MAX_LINES = 60
    private const val MAX_TEXT = 2000

    fun encode(lines: List<Line>): String = lines.takeLast(MAX_LINES).joinToString("\n") { line ->
        (if (line.fromSona) "S" else "U") + "\t" + oneLine(line.text)
    }

    fun decode(raw: String?): List<Line> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split("\n").mapNotNull { row ->
            val tab = row.indexOf('\t')
            if (tab <= 0) return@mapNotNull null
            val who = row.substring(0, tab)
            val text = row.substring(tab + 1).take(MAX_TEXT)
            if (text.isBlank()) return@mapNotNull null
            when (who) {
                "S" -> Line(true, text)
                "U" -> Line(false, text)
                else -> null
            }
        }.takeLast(MAX_LINES)
    }

    private fun oneLine(text: String): String =
        text.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(MAX_TEXT)
}
