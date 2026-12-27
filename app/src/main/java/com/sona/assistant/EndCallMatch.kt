package com.sona.assistant

/**
 * Finds the End call control on a phone or WhatsApp call screen. Pure Kotlin, so it has unit tests.
 * Word match is exact on whole words, so "Send message" does not count as "End".
 */
object EndCallMatch {

    /** Button labels, most specific first. */
    private val keywords = listOf(
        "end call", "end call button", "hang up", "hangup", "disconnect call", "disconnect",
        "decline call", "reject call", "leave call", "stop call", "cut call",
        "decline", "reject", "end"
    )

    /** Short words must be the whole label. This stops a tap on text like "End-to-end encrypted". */
    private val exactOnly = setOf("end", "decline", "reject", "hangup")

    private fun clean(text: String): String =
        text.lowercase().replace(Regex("[^a-z]+"), " ").replace(Regex("\\s+"), " ").trim()

    /** True when the whole phrase [want] is in [text] as whole words. */
    fun matchesLabel(text: String, want: String): Boolean {
        val cleanText = clean(text)
        val cleanWant = clean(want)
        if (cleanText.isBlank() || cleanWant.isBlank()) return false
        if (cleanWant in exactOnly) return cleanText == cleanWant
        return Regex("(^| )" + Regex.escape(cleanWant) + "( |$)").containsMatchIn(cleanText)
    }

    /** True when a button label or content description means End call. */
    fun isEndLabel(text: String): Boolean = keywords.any { matchesLabel(text, it) }

    /** True when an Android view id belongs to an End call button. */
    fun isEndId(id: String): Boolean {
        val cleanId = id.lowercase()
        if (cleanId.isBlank()) return false
        return listOf("end_call", "endcall", "hang_up", "hangup", "decline", "reject", "disconnect")
            .any { cleanId.contains(it) }
    }

    /**
     * Index of the best End call node, or null when there is none.
     * [labels] and [ids] are in the same node order. Specific labels win over the short word "end".
     */
    fun bestIndex(labels: List<String>, ids: List<String>): Int? {
        for (want in keywords) {
            val index = labels.indexOfFirst { matchesLabel(it, want) }
            if (index >= 0) return index
        }
        val byId = ids.indexOfFirst { isEndId(it) }
        return if (byId >= 0) byId else null
    }

    /** True on an emergency call screen. Sona must never tap End there. */
    fun isEmergency(text: String): Boolean = text.lowercase().contains("emergency")
}
