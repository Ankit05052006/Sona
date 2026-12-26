package com.sona.assistant

import java.util.Locale

/** One user skill: say a phrase, and Sona opens a web link or an app. */
data class CustomSkill(val phrase: String, val target: String)

/**
 * Parses and stores simple user skills such as
 * "when I say morning news open https://news.example.com".
 * Pure Kotlin, so it has unit tests.
 */
object CustomSkills {

    private val CREATE = Regex(
        "^(?:when i say|if i say)\\s+(.+?)\\s+(?:then\\s+)?(?:open|go to|launch)\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val DELETE = Regex("^delete skill\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val LIST = Regex("^(?:my|list|show)(?:\\s+my)?\\s+skills?$", RegexOption.IGNORE_CASE)

    fun clean(s: String): String =
        s.lowercase(Locale.US)
            .map { ch -> if (ch.isLetterOrDigit()) ch else ' ' }
            .joinToString("")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun parse(raw: String): CustomSkill? {
        val t = raw.trim().trimEnd('.', '!')
        val m = CREATE.find(t) ?: return null
        val phrase = m.groupValues[1].trim()
        val target = m.groupValues[2].trim()
        if (phrase.isBlank() || target.isBlank()) return null
        if (phrase.length > 60 || target.length > 300) return null
        if (clean(phrase).isEmpty()) return null
        return CustomSkill(phrase, target)
    }

    fun parseDelete(raw: String): String? {
        val m = DELETE.find(raw.trim().trimEnd('.', '!')) ?: return null
        return m.groupValues[1].trim().ifBlank { null }
    }

    fun isList(raw: String): Boolean = LIST.matches(raw.trim())

    fun add(list: List<CustomSkill>, skill: CustomSkill): List<CustomSkill> {
        val key = clean(skill.phrase)
        val kept = list.filterNot { clean(it.phrase) == key }
        return (kept + skill).takeLast(50)
    }

    fun remove(list: List<CustomSkill>, phrase: String): List<CustomSkill> {
        val key = clean(phrase)
        return list.filterNot { clean(it.phrase) == key }
    }

    fun find(list: List<CustomSkill>, raw: String): CustomSkill? {
        val q = clean(raw.trim().trimEnd('.', '!', '?'))
        if (q.isEmpty()) return null
        return list.firstOrNull { clean(it.phrase) == q }
    }

    fun isUrl(target: String): Boolean =
        target.startsWith("http://", true) || target.startsWith("https://", true)

    fun encode(list: List<CustomSkill>): String =
        list.joinToString("\n") { it.phrase.replace("|", " ") + "|" + it.target.replace("\n", " ") }

    fun decode(raw: String): List<CustomSkill> =
        raw.split("\n").mapNotNull { line ->
            val bits = line.split("|", limit = 2)
            if (bits.size != 2) return@mapNotNull null
            val phrase = bits[0].trim()
            val target = bits[1].trim()
            if (phrase.isBlank() || target.isBlank()) null else CustomSkill(phrase, target)
        }
}
