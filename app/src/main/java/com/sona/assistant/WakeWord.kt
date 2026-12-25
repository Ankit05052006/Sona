package com.sona.assistant

import java.util.Locale

/** Decides if heard words contain the wake word "Sona". Pure Kotlin, so it has unit tests. */
object WakeWord {

    /** True when the text says "Sona" as a word, for example "hey Sona" or "Sona, what time is it". */
    fun isWake(text: String): Boolean {
        val clean = text.lowercase(Locale.US)
            .map { ch -> if (ch.isLetter()) ch else ' ' }
            .joinToString("")
        return clean.split(Regex("\\s+")).any { it == "sona" }
    }
}
