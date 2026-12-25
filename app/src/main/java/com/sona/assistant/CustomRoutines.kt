package com.sona.assistant

import java.util.Locale

/** One routine the user made, for example "party mode" -> silent, flashlight off. */
data class CustomRoutine(val name: String, val steps: List<String>)

/**
 * Reads "when I say party mode do silent and flashlight off".
 * Pure Kotlin, so it has unit tests. Routines are stored as simple text lines.
 */
object CustomRoutines {
    const val MAX_ROUTINES = 20
    const val MAX_STEPS = 5
    private const val UNIT = "\u001F"
    private const val LINE = "\n"

    fun parseCreate(raw: String): CustomRoutine? {
        val text = raw.trim().trimEnd('.', '!')
        val m = Regex(
            "^(?:when i say|create (?:a )?routine|new routine|add routine)\\s+(.+?)" +
                "(?:\\s*,?\\s+do\\s+|\\s*:\\s*|\\s+for\\s+)(.+)$",
            RegexOption.IGNORE_CASE
        ).find(text) ?: return null
        val name = cleanName(m.groupValues[1])
        if (name.length < 2) return null
        val stepsText = m.groupValues[2].trim()
        if (stepsText.isBlank()) return null
        val split = MultiStep.split(stepsText).let { if (it.size >= 2) it else listOf(stepsText) }
        val steps = split.map { oneLine(it) }.filter { it.isNotBlank() }.take(MAX_STEPS)
        if (steps.isEmpty()) return null
        return CustomRoutine(name, steps)
    }

    /** "delete routine party mode" -> "party mode". */
    fun parseDelete(raw: String): String? {
        val m = Regex("^(?:delete|remove)\\s+routine\\s+(.+)$", RegexOption.IGNORE_CASE).find(raw.trim())
            ?: return null
        return cleanName(m.groupValues[1]).ifBlank { null }
    }

    fun isList(raw: String): Boolean {
        val t = raw.lowercase(Locale.US).trim().trimEnd('.', '!', '?')
        return t == "my routines" || t == "list routines" || t == "show routines" ||
            t == "what routines do i have" || t == "what are my routines"
    }

    fun cleanName(text: String): String = text
        .lowercase(Locale.US)
        .replace(Regex("[\\u001F\\r\\n\"]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(40)

    /** Finds a routine by its name, with "run", "start", "do" or "activate" in front. */
    fun find(list: List<CustomRoutine>, phrase: String): CustomRoutine? {
        val p = ContactMatch.norm(phrase)
        val bare = p
            .removePrefix("run ")
            .removePrefix("start ")
            .removePrefix("do ")
            .removePrefix("activate ")
            .trim()
        if (bare.isBlank()) return null
        return list.firstOrNull { ContactMatch.norm(it.name) == bare }
    }

    fun add(list: List<CustomRoutine>, routine: CustomRoutine): List<CustomRoutine> {
        val next = list.filterNot { ContactMatch.norm(it.name) == ContactMatch.norm(routine.name) } + routine
        return next.takeLast(MAX_ROUTINES)
    }

    fun remove(list: List<CustomRoutine>, name: String): List<CustomRoutine> {
        val key = ContactMatch.norm(name)
        return list.filterNot { ContactMatch.norm(it.name) == key }
    }

    fun encode(list: List<CustomRoutine>): String =
        list.takeLast(MAX_ROUTINES).joinToString(LINE) { routine ->
            (listOf(cleanName(routine.name)) + routine.steps.take(MAX_STEPS).map { oneLine(it) })
                .joinToString(UNIT)
        }

    fun decode(raw: String?): List<CustomRoutine> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(LINE).mapNotNull { row ->
            val parts = row.split(UNIT).map { it.trim() }.filter { it.isNotBlank() }
            if (parts.size < 2) return@mapNotNull null
            CustomRoutine(cleanName(parts[0]), parts.drop(1).take(MAX_STEPS))
        }.takeLast(MAX_ROUTINES)
    }

    private fun oneLine(text: String): String = text
        .replace(Regex("[\\u001F\\r\\n]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(120)
}
