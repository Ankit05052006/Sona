package com.sona.assistant

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What "remind me ..." means. Pure Kotlin, no Android, so it has unit tests. */
sealed class ReminderResult {
    /** A clear date and time. */
    data class Ok(val at: LocalDateTime, val message: String) : ReminderResult()

    /** 1 to 12 with no AM or PM. Ask the user morning or evening. */
    data class Ambiguous(val date: LocalDate, val hour12: Int, val minute: Int, val message: String) : ReminderResult()

    /** The user said "remind me" but gave no time. */
    data class NeedTime(val message: String) : ReminderResult()
}

/** Parses "remind me at 6pm to take medicine", "remind me in 20 minutes to call home",
 *  "remind me tomorrow at 8 am to pay rent". Also reads common Hindi and Bengali time words. */
object ReminderParser {

    fun isReminder(raw: String): Boolean {
        val t = raw.lowercase(Locale.US)
        return t.contains("remind me") || t.startsWith("remind ")
    }

    fun parseAt(raw: String, now: LocalDateTime = LocalDateTime.now()): ReminderResult? {
        if (!isReminder(raw)) return null
        val lower = raw.lowercase(Locale.US).trim()
        val message = messageOf(raw.trim(), lower)
        val n = normalizeWords(lower)
        val today = now.toLocalDate()

        // Relative time: "in 20 minutes", "in 2 hours", "in 30 seconds".
        Regex("""\bin\s+(\d{1,4})\s*(seconds?|secs?|minutes?|mins?|hours?|hrs?|मिनट|घंटे|घंटा|सेकंड|মিনিট|ঘন্টা|ঘণ্টা|সেকেন্ড)""")
            .find(n)?.let { m ->
                val value = m.groupValues[1].toLongOrNull() ?: return@let
                val unit = m.groupValues[2]
                val dur = when {
                    unit.startsWith("h") || unit.startsWith("घं") || unit.startsWith("ঘ") -> Duration.ofHours(value)
                    unit.startsWith("s") || unit.startsWith("से") || unit.startsWith("সে") -> Duration.ofSeconds(value)
                    else -> Duration.ofMinutes(value)
                }
                if (dur.isZero || dur.isNegative) return@let
                val at = now.plus(dur).withSecond(0).withNano(0)
                return ReminderResult.Ok(at, message)
            }

        val offsetDays = when {
            n.contains("in2days") -> 2
            n.contains("tomorrow") -> 1
            else -> 0
        }
        val date = today.plusDays(offsetDays.toLong())
        val timeText = n
            .replace("in2days", " ")
            .replace("tomorrow", " ")
            .replace("today", " ")
        val atRe = Regex("""\bat\s+(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)?(?![a-z])""")
        val suffixRe = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)(?![a-z])""")
        val colonRe = Regex("""\b(\d{1,2}):(\d{2})\s*(a\.?m\.?|p\.?m\.?)?""")
        val wordSuffix = when {
            Regex("""\b(am|morning)\b|सुबह|সকাল""").containsMatchIn(n) -> "am"
            Regex("""\b(pm|evening|afternoon|night)\b|शाम|रात|दोपहर|সন্ধ্যা|বিকাল|বিকেল""").containsMatchIn(n) -> "pm"
            else -> ""
        }
        val bareRe = Regex("""(\d{1,2})(?::(\d{2}))?""")
        val tm = atRe.find(timeText) ?: suffixRe.find(timeText) ?: colonRe.find(timeText)
            ?: (if (wordSuffix.isNotBlank()) bareRe.find(timeText) else null)
            ?: return ReminderResult.NeedTime(message)
        val hour = tm.groupValues[1].toIntOrNull() ?: return ReminderResult.NeedTime(message)
        val minute = tm.groupValues[2].toIntOrNull() ?: 0
        val found = tm.groupValues.getOrNull(3).orEmpty().replace(".", "").trim()
        val suffix = found.ifBlank { wordSuffix }
        if (minute > 59) return ReminderResult.NeedTime(message)

        val at: LocalDateTime = when (suffix) {
            "am" -> {
                if (hour !in 0..12) return ReminderResult.NeedTime(message)
                val h = if (hour == 12) 0 else hour
                date.atTime(h, minute)
            }
            "pm" -> {
                if (hour !in 0..12) return ReminderResult.NeedTime(message)
                val h = if (hour == 12) 12 else hour + 12
                date.atTime(h, minute)
            }
            else -> {
                when {
                    hour in 1..12 -> return ReminderResult.Ambiguous(date, hour, minute, message)
                    hour in 13..23 -> date.atTime(hour, minute)
                    hour == 0 -> date.atTime(0, minute)
                    else -> return ReminderResult.NeedTime(message)
                }
            }
        }
        var fixed = at
        // A time that already passed today means tomorrow.
        if (!fixed.isAfter(now)) fixed = fixed.plusDays(1)
        return ReminderResult.Ok(fixed, message)
    }

    /** True for PM (evening/night), false for AM (morning), null when the reply is not an answer. */
    fun resolveAmbiguous(reply: String): Boolean? {
        val t = normalizeWords(reply.lowercase(Locale.US))
        val pm = Regex("""\b(pm|evening|afternoon|night)\b|शाम|रात|दोपहर|सন্ধ्या|সন্ধ্যা|বিকাল|বিকেল""").containsMatchIn(t)
        val am = Regex("""\b(am|morning)\b|सुबह|সকাল""").containsMatchIn(t)
        return when {
            pm && !am -> true
            am && !pm -> false
            else -> null
        }
    }

    /** Builds the final time from an ambiguous hour. A time already passed today moves to tomorrow. */
    fun atFor(date: LocalDate, hour12: Int, minute: Int, pm: Boolean, now: LocalDateTime): LocalDateTime {
        val h = when {
            hour12 == 12 && pm -> 12
            hour12 == 12 -> 0
            pm -> hour12 + 12
            else -> hour12
        }
        var at = date.atTime(h, minute)
        if (!at.isAfter(now)) at = at.plusDays(1)
        return at
    }

    /** The spoken and shown read-back for a scheduled reminder. */
    fun replyText(at: LocalDateTime, message: String, now: LocalDateTime = LocalDateTime.now()): String {
        val time = at.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
        val day = when (at.toLocalDate()) {
            now.toLocalDate() -> "today"
            now.toLocalDate().plusDays(1) -> "tomorrow"
            else -> "on " + at.format(DateTimeFormatter.ofPattern("d MMMM", Locale.US))
        }
        return "Reminder set for $time $day: $message."
    }

    fun isNote(raw: String): Boolean = raw.trim().lowercase(Locale.US).startsWith("note:")

    fun noteText(raw: String): String =
        raw.trim().removePrefix("note:").removePrefix("Note:").trim()

    fun isExpense(raw: String): Boolean {
        val t = raw.lowercase(Locale.US)
        return t.startsWith("spent ") && Regex("""\d""").containsMatchIn(t)
    }

    fun expenseAmount(raw: String): Double? =
        Regex("""\d+(?:\.\d+)?""").find(raw)?.value?.toDoubleOrNull()

    fun expenseItem(raw: String): String {
        val t = raw.lowercase(Locale.US).removePrefix("spent").trim()
        val rest = t.replace(Regex("""^[\d.]+\s*(on|for)?\s*"""), "").trim()
        return rest.ifBlank { "expense" }.replaceFirstChar { it.titlecase(Locale.US) }
    }

    /** The words after " to ", or "Reminder" when there is no message. Keeps the original case. */
    private fun messageOf(original: String, lower: String): String {
        val idx = lower.indexOf(" to ")
        val text = if (idx >= 0 && idx + 4 <= original.length) original.substring(idx + 4) else "reminder"
        return text.trim().ifBlank { "Reminder" }.replaceFirstChar { it.titlecase(Locale.US) }
    }

    /** Rewrites Hindi and Bengali time words into English tokens used by the parser. */
    private fun normalizeWords(lower: String): String {
        var s = lower
        val pairs = listOf(
            "day after tomorrow" to " in2days ",
            "आगामी कल" to " tomorrow ",
            "परसों" to " in2days ",
            "পরশু" to " in2days ",
            "tomorrow" to " tomorrow ",
            "আগামীকাল" to " tomorrow ",
            "কাল" to " tomorrow ",
            "कल" to " tomorrow ",
            "kal" to " tomorrow ",
            "today" to " today ",
            "आज" to " today ",
            "আজ" to " today ",
            "aaj" to " today ",
            "morning" to " am ",
            "सुबह" to " am ",
            "সকাল" to " am ",
            "subah" to " am ",
            "evening" to " pm ",
            "afternoon" to " pm ",
            "night" to " pm ",
            "शाम" to " pm ",
            "रात" to " pm ",
            "दोपहर" to " pm ",
            "सন্ধ्या" to " pm ",
            "সন্ধ্যা" to " pm ",
            "বিকাল" to " pm ",
            "বিকেল" to " pm ",
            "shaam" to " pm ",
            "sham" to " pm "
        )
        // Longer words first, so "সকাল" (morning) is not eaten by "কাল" (tomorrow).
        pairs.sortedByDescending { it.first.length }.forEach { (from, to) -> s = s.replace(from, to) }
        return s
    }
}

/** A reminder waiting for the user's answer: morning/evening, or yes/no for delete. */
object PendingReminder {
    const val ALL = -1L

    sealed class Waiting {
        /** Morning or evening for a new reminder, or for a new time of reminder [editId]. */
        data class AskTime(
            val date: LocalDate,
            val hour12: Int,
            val minute: Int,
            val message: String,
            val editId: Long? = null
        ) : Waiting()

        /** Yes or no before deleting a reminder. [id] is [ALL] for every reminder. */
        data class ConfirmDelete(val id: Long, val message: String) : Waiting()
    }

    @Volatile
    private var waiting: Waiting? = null

    fun get(): Waiting? = waiting

    fun askTime(date: LocalDate, hour12: Int, minute: Int, message: String, editId: Long? = null) {
        waiting = Waiting.AskTime(date, hour12, minute, message, editId)
    }

    fun confirmDelete(id: Long, message: String) {
        waiting = Waiting.ConfirmDelete(id, message)
    }

    fun clear() {
        waiting = null
    }
}
