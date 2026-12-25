package com.sona.assistant

import java.util.Locale

/** Parses "remember that my mother is Rina" and relationship calls. Pure Kotlin. */
object PersonalFacts {

    data class Fact(val relation: String, val name: String)

    private val relations = setOf(
        "mother", "mom", "mum", "father", "dad", "brother", "sister",
        "wife", "husband", "son", "daughter", "friend"
    )

    fun parse(raw: String): Fact? {
        val t = raw.trim()
        val lower = t.lowercase(Locale.US)
        if (!lower.contains("remember")) return null
        val rel = relations.firstOrNull { lower.contains("my $it is") || lower.contains("my $it") } ?: return null
        val idx = lower.indexOf(" is ")
        if (idx < 0) return null
        val name = t.substring(idx + 4).trim().trim('.', '!')
            .split(Regex("\\s+")).firstOrNull()?.trim() ?: return null
        if (name.length < 2) return null
        return Fact(rel, name.replaceFirstChar { it.uppercase(Locale.US) })
    }

    fun relationIn(raw: String): String? {
        val lower = raw.lowercase(Locale.US)
        return relations.firstOrNull { lower.contains("my $it") }
    }

    fun isRecall(raw: String): Boolean = raw.lowercase(Locale.US).contains("call my ")
}
