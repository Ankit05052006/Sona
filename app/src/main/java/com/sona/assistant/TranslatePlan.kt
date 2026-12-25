package com.sona.assistant

import java.util.Locale

/** One translation request: text and the target language. */
data class TranslateAsk(val text: String, val language: String, val code: String)

/**
 * Reads "translate good morning to Hindi" and "how do you say thank you in Bengali".
 * Pure Kotlin, so it has unit tests. The model does the actual translation.
 */
object TranslatePlan {
    private val O = RegexOption.IGNORE_CASE

    fun parse(raw: String): TranslateAsk? {
        val t = raw.trim().trimEnd('.', '!', '?')
        val m = Regex("^translate\\s+(.+?)\\s+(?:to|into|in)\\s+([A-Za-z]+)$", O).find(t)
            ?: Regex("^how do (?:i|you) say\\s+(.+?)\\s+in\\s+([A-Za-z]+)$", O).find(t)
            ?: return null
        return askFor(m.groupValues[1].trim().trim('"', '\''), m.groupValues[2].trim())
    }

    /** Builds a request from a text and a language name or code. Null for an unknown language. */
    fun askFor(text: String, language: String): TranslateAsk? {
        val body = text.trim()
        if (body.isBlank()) return null
        val want = language.trim().lowercase(Locale.US)
        if (want.isBlank()) return null
        val lang = Languages.all.firstOrNull {
            it.name.equals(want, true) || it.native.equals(want, true) ||
                it.code.equals(want, true) || it.code.substringBefore('-').equals(want, true)
        } ?: return null
        return TranslateAsk(body, lang.name, lang.code)
    }

    fun system(): String =
        "You translate text between languages. Reply with only the translation. " +
            "No quotes, no notes, no markdown."

    fun prompt(ask: TranslateAsk): String =
        "Translate this text into ${ask.language}: ${ask.text}"
}
