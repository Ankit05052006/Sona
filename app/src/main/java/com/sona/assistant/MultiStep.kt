package com.sona.assistant

/**
 * Splits one request into steps, for example
 * "message Mum I'm late and set an alarm for 6" -> two steps.
 * Pure Kotlin, so it has unit tests. It is careful with "and":
 * the next words must start an action, so "salt and pepper" stays one step.
 */
object MultiStep {
    private const val MAX_STEPS = 5

    private val ACTION_START = Regex(
        "^(?:set|call|dial|phone|message|text|msg|whatsapp|wa|remind|open|launch|start|turn|play|listen|" +
            "search|google|navigate|directions|timer|countdown|alarm|note|spent|remember|flashlight|torch|" +
            "volume|silent|mute|ringer|block|unblock|weather|forecast|joke|tell|calculate|what|where|battery|" +
            "time|date|stop|find|take|show|my|delete|remove|change|edit|rename|answer|reject|hang|end|good|" +
            "driving|movie|siri)\\b",
        RegexOption.IGNORE_CASE
    )

    fun split(raw: String): List<String> {
        val text = raw.trim()
        if (text.isBlank()) return emptyList()
        val parts = mutableListOf<String>()
        val pieces = text.split(
            Regex("\\s*(?:;|,?\\s+then\\s+|\\band\\s+then\\s+)\\s*", RegexOption.IGNORE_CASE)
        )
        for (piece in pieces) {
            parts.addAll(splitAnd(piece.trim()))
            if (parts.size > MAX_STEPS) return listOf(text)
        }
        val clean = parts.map { it.trim() }.filter { it.isNotBlank() }
        return if (clean.size >= 2) clean else listOf(text)
    }

    private fun splitAnd(piece: String): List<String> {
        if (piece.isBlank()) return emptyList()
        val out = mutableListOf<String>()
        var rest = piece
        while (true) {
            val m = Regex("\\s+and\\s+", RegexOption.IGNORE_CASE).find(rest) ?: break
            val left = rest.substring(0, m.range.first).trim()
            val right = rest.substring(m.range.last + 1).trim()
            if (left.isNotBlank() && ACTION_START.containsMatchIn(right)) {
                out.add(left)
                rest = right
            } else {
                break
            }
        }
        out.add(rest.trim())
        return out.filter { it.isNotBlank() }
    }
}
