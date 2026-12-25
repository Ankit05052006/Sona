package com.sona.assistant

/** A WhatsApp hand-off: who to message and the text to type in. */
data class MessageIntent(val contact: String, val text: String = "")

/**
 * Reads "message Mum I'm late", "message Mum saying I'm late" or "whatsapp Mum".
 * Pure Kotlin, so it has unit tests. Sona still never sends the message itself.
 */
object MessageParser {
    private val O = RegexOption.IGNORE_CASE

    fun parse(raw: String): MessageIntent? {
        val clean = raw.trim().trimEnd('.', '!', '?')
        val match = Regex("^(?:message|text|msg|whatsapp|wa)\\s+(.+)$", O).find(clean) ?: return null
        var rest = match.groupValues[1].trim()
        rest = rest.replace(Regex("\\s+(?:on|via)\\s+whatsapp$", O), "").trim()
        if (rest.isBlank()) return null
        Regex("^(.+?)\\s+(?:saying|that)\\s+(.+)$", O).find(rest)?.let {
            return MessageIntent(it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        val colon = rest.indexOf(':')
        if (colon > 0 && colon < rest.length - 1) {
            return MessageIntent(rest.substring(0, colon).trim(), rest.substring(colon + 1).trim())
        }
        // "message my mother I'm late" uses the saved relation as the contact.
        Regex("^(my\\s+\\w+)\\s+(.+)$", O).find(rest)?.let {
            return MessageIntent(it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        val words = rest.split(Regex("\\s+"))
        if (words.size == 1) return MessageIntent(rest, "")
        return MessageIntent(words[0], words.drop(1).joinToString(" "))
    }

    /** True when the sentence starts like a WhatsApp message command. */
    fun looksLikeMessage(raw: String): Boolean =
        Regex("^(?:message|text|msg|whatsapp|wa)\\b", O).containsMatchIn(raw.trim())
}
