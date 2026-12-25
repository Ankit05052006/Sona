package com.sona.assistant

import android.content.Context

/** Rules for blocking callers, used by the call screening service and by voice commands. */
object CallRules {

    fun blocked(c: Context, number: String): Boolean {
        val digits = number.filter { it.isDigit() }
        if (digits.isEmpty()) return false
        return Prefs.blockedPrefixes(c).any { prefix ->
            val p = prefix.filter { it.isDigit() }
            p.isNotEmpty() && digits.startsWith(p)
        }
    }

    fun block(c: Context, numberOrPrefix: String): String {
        val digits = numberOrPrefix.filter { it.isDigit() }
        if (digits.length < 3) return "Give me at least three digits to block."
        val current = Prefs.blockedPrefixes(c)
        if (current.contains(digits)) return "$digits is already blocked."
        Prefs.setBlockedPrefixes(c, current + digits)
        return "Blocking calls that start with $digits."
    }

    fun unblock(c: Context, numberOrPrefix: String): String {
        val digits = numberOrPrefix.filter { it.isDigit() }
        val current = Prefs.blockedPrefixes(c)
        if (!current.contains(digits)) return "$digits is not blocked."
        Prefs.setBlockedPrefixes(c, current - digits)
        return "$digits is no longer blocked."
    }

    fun clear(c: Context): String {
        Prefs.setBlockedPrefixes(c, emptySet())
        return "All blocked numbers are cleared."
    }

    fun list(c: Context): List<String> = Prefs.blockedPrefixes(c).sorted()
}
