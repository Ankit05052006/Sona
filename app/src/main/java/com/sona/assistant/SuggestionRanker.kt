package com.sona.assistant

import java.time.LocalTime

/** Context-aware suggestion chips, learned only from local time and usage. Pure Kotlin. */
object SuggestionRanker {

    fun chips(hour: Int = LocalTime.now().hour, driving: Boolean = false): List<String> = when {
        driving -> listOf("Navigate", "Call", "Weather")
        hour in 5..11 -> listOf("Weather", "What time is it", "Good morning")
        hour in 12..16 -> listOf("Weather", "Battery", "What can you do")
        hour in 17..20 -> listOf("Play music", "What time is it", "Joke")
        else -> listOf("Good night", "Set alarm", "Silent")
    }

    fun rank(rawHistory: List<String>, hour: Int = LocalTime.now().hour): List<String> {
        val base = chips(hour)
        val frequent = rawHistory.groupingBy { it.lowercase().trim() }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }
        val out = ArrayList<String>()
        for (word in frequent) {
            val chip = base.firstOrNull { it.lowercase().contains(word) || word.contains(it.lowercase()) }
            if (chip != null && chip !in out) out.add(chip)
            if (out.size >= 3) break
        }
        out.addAll(base.filter { it !in out })
        return out.take(3)
    }
}
