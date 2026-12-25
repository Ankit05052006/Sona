package com.sona.assistant

import java.util.Locale

/** One web answer with its source. */
data class WebResult(val answer: String, val source: String, val url: String)

/**
 * Reads the DuckDuckGo instant answer JSON and adds the source.
 * Pure Kotlin, so it has unit tests. The answer text is data only.
 */
object WebAnswer {

    /** "look up <words>" or "web answer <words>". Null when it is not a look-up. */
    fun lookUp(raw: String): String? {
        val m = Regex(
            "^(?:look up|web answer|find online|search web for answer(?: to)?)\\s+(.+)$",
            RegexOption.IGNORE_CASE
        ).find(raw.trim()) ?: return null
        return m.groupValues[1].trim().ifBlank { null }
    }

    fun parseJson(json: String): WebResult? {
        if (json.isBlank()) return null
        val abstract = field(json, "AbstractText")
        val answer = field(json, "Answer")
        val heading = field(json, "Heading")
        val source = field(json, "AbstractSource")
        val url = field(json, "AbstractURL")
        if (abstract.isNotBlank()) {
            return WebResult(abstract, source.ifBlank { heading.ifBlank { sourceName(url) } }, url)
        }
        if (answer.isNotBlank()) {
            return WebResult(answer, source.ifBlank { "DuckDuckGo" }, url)
        }
        val related = firstRelated(json) ?: return null
        val text = related.second
        val link = related.first
        if (text.isBlank() || link.isBlank()) return null
        return WebResult(text, sourceName(link), link)
    }

    /** One spoken line with the source at the end. */
    fun format(result: WebResult): String {
        val clean = Untrusted.clean(result.answer, 300)
        if (clean.isBlank()) return "I did not find a quick answer."
        val answer = if (clean.endsWith(".") || clean.endsWith("!") || clean.endsWith("?")) clean
        else "$clean."
        val source = result.source.trim().ifBlank { sourceName(result.url) }
        return if (source.isBlank()) answer else "$answer Source: $source."
    }

    /** "en.wikipedia.org" from "https://en.wikipedia.org/wiki/...". */
    fun sourceName(url: String): String {
        val clean = url.trim()
        if (clean.isBlank()) return ""
        val noScheme = clean.replace(Regex("^[a-zA-Z]+://"), "")
        return noScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .removePrefix("www.")
            .lowercase(Locale.US)
    }

    private fun field(json: String, name: String): String {
        val m = Regex("\"$name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json) ?: return ""
        return unescape(m.groupValues[1]).trim()
    }

    private fun firstRelated(json: String): Pair<String, String>? {
        val m = Regex(
            "\"FirstURL\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"[\\s\\S]{0,400}?" +
                "\"Text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\""
        ).find(json) ?: return null
        return unescape(m.groupValues[1]).trim() to unescape(m.groupValues[2]).trim()
    }

    private fun unescape(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '\\' && i + 1 < text.length) {
                when (val next = text[i + 1]) {
                    'n', 'r', 't' -> out.append(' ')
                    '"' -> out.append('"')
                    '\\' -> out.append('\\')
                    '/' -> out.append('/')
                    'u' -> {
                        val hex = text.substring(i + 2, minOf(i + 6, text.length))
                        val code = hex.toIntOrNull(16)
                        if (code != null) {
                            out.append(code.toChar())
                            i += 4
                        }
                    }
                    else -> out.append(next)
                }
                i += 2
            } else {
                out.append(ch)
                i++
            }
        }
        return out.toString()
    }
}
