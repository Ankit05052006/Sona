package com.sona.assistant

import java.util.Locale

/** One turn in the conversation memory. */
data class MemoryTurn(val fromSona: Boolean, val text: String)

/**
 * Keeps the last 8 turns of conversation so follow-up questions work.
 * Pure Kotlin, so it has unit tests.
 */
object MemoryWindow {

    const val MAX_TURNS = 8

    /** Keep only the last [MAX_TURNS] turns, newest last. */
    fun trim(turns: List<MemoryTurn>): List<MemoryTurn> =
        if (turns.size <= MAX_TURNS) turns else turns.takeLast(MAX_TURNS)

    /** Append a turn, trimming to the last 8. */
    fun append(turns: List<MemoryTurn>, turn: MemoryTurn): List<MemoryTurn> =
        trim(turns + turn)

    /** Format turns for the AI model: user and assistant alternating. */
    fun formatForModel(turns: List<MemoryTurn>): String {
        val trimmed = trim(turns)
        val parts = trimmed.map { turn ->
            if (turn.fromSona) "Assistant: " + turn.text else "User: " + turn.text
        }
        return parts.joinToString("\n")
    }

    /** Empty when there is no memory to send. */
    fun historyText(turns: List<MemoryTurn>): String {
        val t = trim(turns)
        return if (t.isEmpty()) "" else formatForModel(t)
    }
}

/** Follow-up memory is short: a reply minutes later should not reuse an old topic. */
object FollowUpWindow {
    const val WINDOW_MS = 10 * 60 * 1000L

    fun within(lastTurnAt: Long, now: Long, windowMs: Long = WINDOW_MS): Boolean =
        lastTurnAt > 0L && now >= lastTurnAt && now - lastTurnAt <= windowMs
}

/** Resolves follow-up phrases like "call him", "what about tomorrow?", "make it 8 instead". */
object FollowUpResolver {

    private val pronounWords = setOf(
        "him", "her", "them", "it", "that", "this", "one", "there"
    )

    private val tomorrowWords = setOf("tomorrow", "next day", "kal")

    /** True when the text looks like a follow-up that needs earlier context. */
    fun isFollowUp(raw: String): Boolean {
        val t = raw.lowercase(Locale.US)
        val words = t.split(Regex("\\s+")).map { w ->
            w.trim { ch -> ch == '.' || ch == '!' || ch == '?' || ch == ',' || ch == ':' }
        }
        if (words.any { w -> w in pronounWords }) return true
        if (tomorrowWords.any { w -> t.contains(w) }) return true
        if (t.startsWith("what about ") || t.startsWith("and ")) return true
        if (t.contains("instead") || t.contains("same")) return true
        return false
    }

    /** The last person name mentioned in the turns, for "call him/them". */
    fun lastPersonName(turns: List<MemoryTurn>): String? {
        for (turn in turns.reversed()) {
            if (turn.fromSona) continue
            val text = turn.text
            val callIdx = text.lowercase(Locale.US).indexOf("call ")
            if (callIdx >= 0) {
                val after = text.substring(callIdx + 5).trim()
                val name = after.split(Regex("\\s+"))[0].trim { ch ->
                    ch == '.' || ch == ',' || ch == '?' || ch == '!'
                }
                // Skip pronouns so "call him" does not hide the real name earlier.
                if (name.isNotBlank() && name.lowercase(Locale.US) !in pronounWords) return name
            }
        }
        return null
    }

    /** Expand a follow-up question with the last topic from memory. */
    fun expandFollowUp(raw: String, turns: List<MemoryTurn>): String {
        if (!isFollowUp(raw)) return raw
        val lastTopic = turns.lastOrNull { t -> !t.fromSona }?.text.orEmpty()
        if (lastTopic.isBlank()) return raw
        // "call him" → "call <last name>"
        if (raw.contains("him") || raw.contains("her") || raw.contains("them")) {
            val name = lastPersonName(turns)
            if (name != null) {
                // Simple case-insensitive replacement using Regex with IGNORE_CASE
                val pattern = Regex("\\b(him|her|them)\\b", RegexOption.IGNORE_CASE)
                return pattern.replace(raw, name)
            }
        }
        val lower = raw.lowercase(Locale.US).trim()
        val shortened = raw.trim()
            .replaceFirst(Regex("^(?:what about|and)\\s+", RegexOption.IGNORE_CASE), "")
            .trim().trimEnd('?', '.')
        if (lower.startsWith("what about ") || lower.startsWith("and ")) {
            val shortLower = shortened.lowercase(Locale.US)
            if (shortLower == "tomorrow" || shortLower == "kal") {
                val moved = lastTopic
                    .replace(Regex("\\btoday\\b", RegexOption.IGNORE_CASE), "tomorrow")
                    .replace(Regex("\\btonight\\b", RegexOption.IGNORE_CASE), "tomorrow night")
                return if (moved != lastTopic) moved else "$lastTopic tomorrow"
            }
            val topicLower = lastTopic.lowercase(Locale.US)
            if ((topicLower.contains("weather") || topicLower.contains("mausam")) && shortened.isNotBlank()) {
                return "weather in $shortened"
            }
        }
        return "$lastTopic — follow-up: $raw"
    }
}