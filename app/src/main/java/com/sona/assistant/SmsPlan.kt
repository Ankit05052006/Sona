package com.sona.assistant

/** A text message hand-off: who to message and the text to type in. */
data class SmsIntent(val contact: String, val text: String = "")

/**
 * Reads "send sms to Mum I'm late", "send a text to Mum saying I'm late",
 * "sms Mum I'm late". Sona opens the message app with the text typed in and
 * never taps send. Pure Kotlin, so it has unit tests.
 */
object SmsPlan {
    private val O = RegexOption.IGNORE_CASE

    private val PREFIX = Regex(
        "^(?:send\\s+(?:an?\\s+)?(?:sms|text(?:\\s+message)?)\\s+to|sms)\\s+(.+)$", O
    )

    fun looksLikeSms(raw: String): Boolean = PREFIX.containsMatchIn(raw.trim())

    fun parse(raw: String): SmsIntent? {
        val clean = raw.trim().trimEnd('.', '!', '?')
        val m = PREFIX.find(clean) ?: return null
        val rest = m.groupValues[1].trim()
        if (rest.isBlank()) return null
        Regex("^(.+?)\\s+(?:saying|that)\\s+(.+)$", O).find(rest)?.let {
            return SmsIntent(it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        val colon = rest.indexOf(':')
        if (colon > 0 && colon < rest.length - 1) {
            return SmsIntent(rest.substring(0, colon).trim(), rest.substring(colon + 1).trim())
        }
        Regex("^(my\\s+\\w+)\\s+(.+)$", O).find(rest)?.let {
            return SmsIntent(it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        val words = rest.split(Regex("\\s+"))
        if (words.size == 1) return SmsIntent(rest, "")
        return SmsIntent(words[0], words.drop(1).joinToString(" "))
    }

    /** The tool arguments for one SMS hand-off. */
    fun callFor(intent: SmsIntent): ToolCall {
        val args = mutableMapOf("contact" to intent.contact)
        if (intent.text.isNotBlank()) args["message"] = intent.text
        return ToolCall("send_sms", args)
    }
}
